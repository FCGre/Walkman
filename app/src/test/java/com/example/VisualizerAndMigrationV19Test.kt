package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AudioEngineBus
import com.example.audio.CyberDspAudioProcessor
import com.example.audio.RealTimeFft
import com.example.data.db.WalkmanDatabase
import com.example.model.DspConfig
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VisualizerAndMigrationV19Test {

    @After
    fun tearDown() {
        AudioEngineBus.setDspConfig(DspConfig())
        WalkmanDatabase.resetInstanceForTests()
    }

    @Test
    fun `real time 2048-pt Blackman-Harris FFT locates 100Hz 1kHz and 10kHz sine waves accurately`() {
        val sampleRate = 48_000
        val fftSize = 2048
        val bandCount = 32
        val testFreqs = listOf(100.0, 1000.0, 10_000.0)

        for (freq in testFreqs) {
            val fft = RealTimeFft(fftSize = fftSize, bandCount = bandCount)
            val samples = FloatArray(fftSize) { i ->
                (0.75 * sin(2.0 * PI * freq * i / sampleRate)).toFloat()
            }
            val bands = FloatArray(bandCount)
            val peaks = FloatArray(bandCount)

            fft.analyzeFast(
                monoSamples = samples,
                sampleRateHz = sampleRate,
                sensitivity = 1.0f,
                outBands = bands,
                outPeaks = peaks,
                applyPerceptualTilt = false
            )

            val peakBand = bands.indices.maxByOrNull { bands[it] } ?: -1
            assertTrue("Expected positive peak for $freq Hz", peakBand >= 0 && bands[peakBand] > 0.7f)

            val (loHz, hiHz) = fft.bandFrequencyRange(peakBand, sampleRate)
            assertTrue(
                "Peak band $peakBand ($loHz..$hiHz Hz) should contain $freq Hz",
                freq in (loHz * 0.85)..(hiHz * 1.15)
            )
        }
    }

    @Test
    fun `hermitian stereo FFT detects out-of-phase wide stereo signal without cancellation`() {
        val sampleRate = 48_000
        val fftSize = 2048
        val fft = RealTimeFft(fftSize = fftSize, bandCount = 32)
        val left = FloatArray(fftSize) { i -> (0.7 * sin(2.0 * PI * 1000.0 * i / sampleRate)).toFloat() }
        val right = FloatArray(fftSize) { i -> -left[i] } // 180° out of phase (mono sum is exactly 0!)
        val bands = FloatArray(32)
        val peaks = FloatArray(32)

        fft.analyzeFastStereo(
            leftSamples = left,
            rightSamples = right,
            sampleRateHz = sampleRate,
            sensitivity = 1.0f,
            outBands = bands,
            outPeaks = peaks,
            applyPerceptualTilt = false
        )

        val maxBandEnergy = bands.maxOrNull() ?: 0f
        assertTrue(
            "Out-of-phase stereo 1 kHz wave must NOT cancel to zero in stereo FFT (got $maxBandEnergy)",
            maxBandEnergy > 0.75f
        )
    }

    @Test
    @androidx.annotation.OptIn(UnstableApi::class)
    fun `sub-bass harmonic exciter adds finite harmonic energy without clipping`() {
        val processor = CyberDspAudioProcessor(preferFloatOutput = true)
        processor.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)

        val frames = 2048
        fun renderWithExciter(exciter: Float): FloatArray {
            processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
            AudioEngineBus.setDspConfig(
                DspConfig(
                    pureDirectBypass = false,
                    eqEnabled = false,
                    softClipLimiter = false,
                    subBassExciter = exciter
                )
            )
            val input = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.nativeOrder())
            for (i in 0 until frames) {
                val s = (sin(2.0 * PI * 60.0 * i / 48_000.0) * 14000.0).toInt().toShort()
                input.putShort(s)
                input.putShort(s)
            }
            input.flip()
            processor.queueInput(input)
            val out = processor.output
            val samples = FloatArray(out.remaining() / 4)
            var idx = 0
            while (out.hasRemaining()) {
                samples[idx++] = out.float
            }
            return samples
        }

        val dry = renderWithExciter(0f)
        val wet = renderWithExciter(0.85f)
        assertTrue(wet.isNotEmpty() && wet.size == dry.size)

        var diffEnergy = 0.0
        for (i in frames / 2 until wet.size) {
            assertTrue("Non-finite sample detected", wet[i].isFinite())
            assertTrue("Clipped sample detected: ${wet[i]}", abs(wet[i]) <= 1.001f)
            val d = (wet[i] - dry[i]).toDouble()
            diffEnergy += d * d
        }
        assertTrue("Exciter should measurably add harmonic energy (rms=${sqrt(diffEnergy)})", sqrt(diffEnergy) > 0.05)
    }

    @Test
    @androidx.annotation.OptIn(UnstableApi::class)
    fun `mid-side high shelf boosts wide stereo side energy while keeping mono unchanged`() {
        val processor = CyberDspAudioProcessor(preferFloatOutput = true)
        processor.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))

        fun rmsOfOutput(outOfPhase: Boolean, sideGainDb: Float): Double {
            processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
            AudioEngineBus.setDspConfig(
                DspConfig(
                    pureDirectBypass = false,
                    eqEnabled = false,
                    softClipLimiter = false,
                    sideHighShelfDb = sideGainDb
                )
            )
            val frames = 2048
            val input = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.nativeOrder())
            for (i in 0 until frames) {
                val s = (sin(2.0 * PI * 10_000.0 * i / 48_000.0) * 10000.0).toInt().toShort()
                input.putShort(s)
                input.putShort(if (outOfPhase) (-s.toInt()).toShort() else s)
            }
            input.flip()
            processor.queueInput(input)
            val out = processor.output
            var sumSq = 0.0
            var count = 0
            while (out.hasRemaining()) {
                val f = out.float
                if (count >= 1024) {
                    sumSq += f * f
                }
                count++
            }
            return sqrt(sumSq / (count - 1024).coerceAtLeast(1))
        }

        val monoDry = rmsOfOutput(outOfPhase = false, sideGainDb = 0f)
        val monoBoosted = rmsOfOutput(outOfPhase = false, sideGainDb = 6f)
        assertEquals("Pure mono signal must be unaffected by Side EQ", monoDry, monoBoosted, 0.002)

        val sideDry = rmsOfOutput(outOfPhase = true, sideGainDb = 0f)
        val sideBoosted = rmsOfOutput(outOfPhase = true, sideGainDb = 6f)
        assertTrue("Wide stereo 10kHz side energy must increase with +6dB Side High-Shelf", sideBoosted > sideDry * 1.45)
    }

    @Test
    fun `room v1 to v3 migration preserves user playlists bookmarks and tag overrides`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        WalkmanDatabase.resetInstanceForTests()
        context.deleteDatabase(WalkmanDatabase.DB_NAME)

        val dbFile = context.getDatabasePath(WalkmanDatabase.DB_NAME)
        dbFile.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { sql ->
            sql.execSQL("CREATE TABLE `user_playlists` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `trackIdsCsv` TEXT NOT NULL, PRIMARY KEY(`id`))")
            sql.execSQL("CREATE TABLE `track_bookmarks` (`id` TEXT NOT NULL, `trackId` TEXT NOT NULL, `positionMs` INTEGER NOT NULL, `label` TEXT NOT NULL, PRIMARY KEY(`id`))")
            sql.execSQL("CREATE TABLE `track_tag_overrides` (`trackId` TEXT NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT NOT NULL, `customArtworkUri` TEXT, `albumArtist` TEXT NOT NULL, `genre` TEXT NOT NULL, `year` TEXT NOT NULL, `trackNumber` TEXT NOT NULL, `composer` TEXT NOT NULL, `comment` TEXT NOT NULL, PRIMARY KEY(`trackId`))")
            sql.execSQL("CREATE TABLE `track_play_stats` (`trackId` TEXT NOT NULL, `playCount` INTEGER NOT NULL, `totalListenedMs` INTEGER NOT NULL, `lastPlayedEpochMs` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
            sql.execSQL("CREATE TABLE `cached_lyrics` (`trackId` TEXT NOT NULL, `rawLrc` TEXT NOT NULL, `sourceLabel` TEXT NOT NULL, `fetchedAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
            sql.execSQL("INSERT INTO `user_playlists` VALUES ('p1', 'Night Drive', 't1,t2')")
            sql.execSQL("INSERT INTO `track_bookmarks` VALUES ('b1', 't1', 42000, 'Drop')")
            sql.execSQL("INSERT INTO `track_tag_overrides` VALUES ('t1', 'Custom Title', 'Artist', 'Album', NULL, '', 'Synth', '2026', '1', '', '')")
            sql.version = 1
        }

        val db = WalkmanDatabase.getInstance(context)
        try {
            assertEquals("Night Drive", db.walkmanDao().getAllPlaylists().first().name)
            assertEquals("Drop", db.walkmanDao().getAllBookmarks().first().label)
            assertEquals("Custom Title", db.walkmanDao().getAllTagOverrides().first().title)
        } finally {
            WalkmanDatabase.resetInstanceForTests()
            context.deleteDatabase(WalkmanDatabase.DB_NAME)
        }
    }
}
