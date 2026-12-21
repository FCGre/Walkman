package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.audio.DualCrossfadeEngine
import com.example.audio.HermiteTruePeakDetector
import com.example.audio.KWeightingFilter
import com.example.audio.ReplayGainScanner
import com.example.data.KuroDeckPreferences
import com.example.data.db.WalkmanDatabase
import com.example.data.db.WalkmanLibraryRepository
import com.example.model.AudioTrack
import com.example.util.ServiceLifecycleLog
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.PI
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AudioAndInfraUpgradeTest {

    @Test
    fun `HermiteTruePeakDetector catches inter-sample peak above sample peak`() {
        val detector = HermiteTruePeakDetector()
        // Fs/4 sine phase-shifted by 45 deg: sample peaks are ~0.7071, true peak between samples is 1.0
        val samples = FloatArray(16) { i ->
            sin(2.0 * PI * i / 4.0 + PI / 4.0).toFloat()
        }
        var maxSample = 0f
        var maxTruePeak = 0f
        for (s in samples) {
            maxSample = maxOf(maxSample, kotlin.math.abs(s))
            maxTruePeak = maxOf(maxTruePeak, detector.pushAndPeak(s))
        }
        assertTrue("Expected true peak ($maxTruePeak) > sample peak ($maxSample)", maxTruePeak > maxSample + 0.15f)
        // 4-point Catmull-Rom cubic peak for Fs/4 (+45 deg) is 1.25 * 0.7071 ~= 0.8839
        assertTrue("Expected Catmull-Rom true peak in 0.86..1.05, got $maxTruePeak", maxTruePeak in 0.86f..1.05f)
    }

    @Test
    fun `KWeightingFilter follows ITU-R BS1770 high-shelf and RLB high-pass response`() {
        fun measureRmsDb(freqHz: Double, sr: Int = 48_000): Double {
            val filter = KWeightingFilter(sr)
            var sumSq = 0.0
            val total = sr / 2
            val skip = sr / 4
            for (i in 0 until total) {
                val x = (sin(2.0 * PI * freqHz * i / sr)).toFloat()
                val y = filter.process(x)
                if (i >= skip) sumSq += (y * y).toDouble()
            }
            val meanSq = (sumSq / (total - skip)).coerceAtLeast(1e-12)
            return KWeightingFilter.meanSquareToLufs(meanSq).toDouble()
        }

        val db20Hz = measureRmsDb(20.0)
        val db1kHz = measureRmsDb(1000.0)
        val db4kHz = measureRmsDb(4000.0)
        assertTrue("Sub-bass 20Hz ($db20Hz) should be attenuated vs 1kHz ($db1kHz)", db20Hz < db1kHz - 6.0)
        assertTrue("Upper-mid 4kHz ($db4kHz) should be boosted vs 1kHz ($db1kHz)", db4kHz > db1kHz + 2.5)
    }

    @Test
    fun `ReplayGainScanner computeAlbumGainByKey energy-averages loudness and skips invalid values`() {
        val result = ReplayGainScanner.computeAlbumGainByKey(
            albumTracksLufs = mapOf(
                "artist::album" to listOf(-10f, -20f, Float.NaN, -70f),
                "empty::album" to listOf(-80f, Float.POSITIVE_INFINITY)
            ),
            referenceLufs = -14.0
        )
        assertNull(result["empty::album"])
        val album = result["artist::album"]
        assertNotNull(album)
        assertEquals(2, album!!.trackCount)
        // Energy average of -10 and -20 dB is closer to -10 dB (~ -12.6 dB), NOT arithmetic mean (-15 dB)
        assertTrue("Expected energy-averaged LUFS > -14f, got ${album.integratedLufs}", album.integratedLufs > -13.5f)
        assertEquals(-14.0f - album.integratedLufs, album.albumGainDb, 0.05f)
    }

    @Test
    fun `DualCrossfadeEngine equal-power preserves constant acoustic power and estimates crest factor`() {
        for (step in 0..20) {
            val p = step / 20f
            val outG = DualCrossfadeEngine.equalPowerOutGain(p)
            val inG = DualCrossfadeEngine.equalPowerInGain(p)
            val powerSum = outG * outG + inG * inG
            assertEquals("Power sum drifted at p=$p", 1.0f, powerSum, 0.001f)
        }

        val dynamicPeaks = List(32) { i -> if (i % 8 == 0) 0.95f else 0.12f }
        val flatPeaks = List(32) { 0.85f }
        val dynCrest = DualCrossfadeEngine.estimateCrestFactorDb(dynamicPeaks)
        val flatCrest = DualCrossfadeEngine.estimateCrestFactorDb(flatPeaks)
        assertNotNull(dynCrest)
        assertNotNull(flatCrest)
        assertTrue("Dynamic crest ($dynCrest) should exceed flat crest ($flatCrest)", dynCrest!! > flatCrest!! + 6f)
        assertNull(DualCrossfadeEngine.estimateCrestFactorDb(listOf(0.5f, 0.5f)))
    }

    @Test
    fun `ServiceLifecycleLog caps ring buffer at 64 entries and keeps newest records`() {
        ServiceLifecycleLog.clear()
        try {
            for (i in 1..80) {
                ServiceLifecycleLog.record("EVT_$i", "detail_$i")
            }
            val snap = ServiceLifecycleLog.snapshot()
            assertEquals(64, snap.size)
            assertTrue(snap.first().contains("EVT_17"))
            assertTrue(snap.last().contains("EVT_80"))
        } finally {
            ServiceLifecycleLog.clear()
        }
    }

    @Test
    fun `syncCachedTracksDelta inserts updates and deletes tracks accurately in Room`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, WalkmanDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = WalkmanLibraryRepository(db.walkmanDao(), KuroDeckPreferences(context))
            val t1 = sampleTrack("id_1", "Original One")
            val t2 = sampleTrack("id_2", "Original Two")

            repo.syncCachedTracksDelta(listOf(t1, t2))
            assertEquals(listOf("id_1", "id_2"), db.walkmanDao().getAllCachedTracks().map { it.id }.sorted())

            // Update t1 title, keep t2 removed, add t3
            val t1Updated = t1.copy(title = "Updated One")
            val t3 = sampleTrack("id_3", "New Three")
            repo.syncCachedTracksDelta(listOf(t1Updated, t3))

            val after = db.walkmanDao().getAllCachedTracks().associateBy { it.id }
            assertEquals(setOf("id_1", "id_3"), after.keys)
            assertEquals("Updated One", after["id_1"]?.title)
            assertNull(after["id_2"])
        } finally {
            db.close()
        }
    }

    private fun sampleTrack(id: String, title: String) = AudioTrack(
        id = id,
        title = title,
        artist = "Artist",
        album = "Album",
        uri = "content://media/external/audio/media/$id",
        durationMs = 180_000L,
        formatLabel = "FLAC",
        sampleRateHz = 48_000,
        bitDepth = 24,
        bitrateKbps = 1411,
        isLossless = true
    )
}
