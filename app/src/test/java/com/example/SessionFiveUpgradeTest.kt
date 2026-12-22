package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.audio.BassMonoAndMidSideStage
import com.example.data.AppSettings
import com.example.data.SmartPlaylistEngine
import com.example.data.SmartPlaylistKind
import com.example.data.WalkmanBackupManager
import com.example.data.WalkmanBackupPayload
import com.example.model.AudioTelemetry
import com.example.model.AudioTrack
import com.example.model.DspConfig
import com.example.model.NeoThemeMode
import com.example.model.TrackPlayStat
import com.example.ui.components.TrackOverrideSummaryItem
import com.example.ui.components.TrackOverridesManagerDialog
import com.example.ui.components.WaterfallSpectrogramCanvas
import com.example.ui.components.buildOverrideSummaryItems
import com.example.viewmodel.WalkmanShuffleEngine
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SessionFiveUpgradeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleTrack(
        id: String,
        title: String = "Track $id",
        artist: String = "Artist $id",
        album: String = "Album $id",
        genre: String = "Synthwave",
        folderName: String = "Music",
        isLossless: Boolean = true,
        sampleRateHz: Int = 96_000,
        bitDepth: Int = 24,
        artworkUri: String? = "content://art/$id"
    ) = AudioTrack(
        id = id,
        title = title,
        artist = artist,
        album = album,
        uri = "content://media/$id",
        durationMs = 200_000L,
        formatLabel = if (isLossless) "FLAC" else "MP3",
        sampleRateHz = sampleRateHz,
        bitDepth = bitDepth,
        bitrateKbps = if (isLossless) 2400 else 320,
        isLossless = isLossless,
        artworkUri = artworkUri,
        genre = genre,
        folderName = folderName
    )

    @Test
    fun bassMono_attenuatesSubBassSideButPreservesHighs() {
        val sr = 48_000
        val stageLow = BassMonoAndMidSideStage(sr)
        val stageHigh = BassMonoAndMidSideStage(sr)
        val out = FloatArray(2)

        var lowSideRmsSq = 0.0
        var highSideRmsSq = 0.0
        val frames = 4096

        for (i in 0 until frames) {
            val sLow = sin(2.0 * PI * 50.0 * i / sr).toFloat()
            val sHigh = sin(2.0 * PI * 4000.0 * i / sr).toFloat()

            // Opposite-phase stereo (pure Side)
            stageLow.processStereo(sLow, -sLow, bassMonoEnabled = true, midSideBalance = 0f, outLR = out)
            if (i > 1024) {
                val side = (out[0] - out[1]) * 0.5
                lowSideRmsSq += side * side
            }

            stageHigh.processStereo(sHigh, -sHigh, bassMonoEnabled = true, midSideBalance = 0f, outLR = out)
            if (i > 1024) {
                val side = (out[0] - out[1]) * 0.5
                highSideRmsSq += side * side
            }
        }

        val lowRms = kotlin.math.sqrt(lowSideRmsSq / (frames - 1024))
        val highRms = kotlin.math.sqrt(highSideRmsSq / (frames - 1024))
        assertTrue("Expected 50 Hz Side energy strongly attenuated, got $lowRms", lowRms < 0.25)
        assertTrue("Expected 4 kHz Side energy preserved, got $highRms", highRms > 0.65)
    }

    @Test
    fun midSideBalance_tiltsCenterVsSide_andHandlesNaNInf() {
        val stage = BassMonoAndMidSideStage(48_000)
        val out = FloatArray(2)

        // L=1.0, R=0.0 => Mid=0.5, Side=0.5
        stage.processStereo(1.0f, 0.0f, bassMonoEnabled = false, midSideBalance = -1.0f, outLR = out)
        val midFocused = abs((out[0] + out[1]) * 0.5f)
        val sideFocused = abs((out[0] - out[1]) * 0.5f)
        assertTrue("Expected Mid > Side when balance=-1, got mid=$midFocused side=$sideFocused", midFocused > sideFocused * 3f)

        stage.processStereo(1.0f, 0.0f, bassMonoEnabled = false, midSideBalance = 1.0f, outLR = out)
        val midWide = abs((out[0] + out[1]) * 0.5f)
        val sideWide = abs((out[0] - out[1]) * 0.5f)
        assertTrue("Expected Side > Mid when balance=+1, got mid=$midWide side=$sideWide", sideWide > midWide * 2f)

        stage.processStereo(Float.NaN, Float.POSITIVE_INFINITY, bassMonoEnabled = true, midSideBalance = Float.NaN, outLR = out)
        assertTrue(out[0].isFinite() && out[1].isFinite())
    }

    @Test
    fun backupV4_roundTripAndV3BackwardCompatibility() {
        val payload = WalkmanBackupPayload(
            dspConfig = DspConfig(bassMonoEnabled = true, midSideBalance = 0.42f, eqPresetId = "rock"),
            themeMode = NeoThemeMode.CYBERPUNK,
            appSettings = AppSettings(),
            favoriteIds = setOf("t1"),
            playlists = emptyList(),
            bookmarks = emptyList(),
            tagOverrides = emptyMap(),
            excludedFolders = emptySet(),
            minTrackDurationSec = 0,
            shuffleEnabled = true,
            repeatMode = 2,
            perAlbumPresetMap = mapOf("night city" to "bass"),
            recentlyPlayedIds = listOf("t3", "t1", "t2")
        )

        val json = WalkmanBackupManager.serialize(payload)
        val parsedRoot = JSONObject(json)
        assertEquals(4, parsedRoot.getInt("formatVersion"))

        val restored = WalkmanBackupManager.deserialize(json)
        assertNotNull(restored)
        assertTrue(restored!!.dspConfig.bassMonoEnabled)
        assertEquals(0.42f, restored.dspConfig.midSideBalance, 0.01f)
        assertEquals(mapOf("night city" to "bass"), restored.perAlbumPresetMap)
        assertEquals(listOf("t3", "t1", "t2"), restored.recentlyPlayedIds)

        // Simulate v3 backup without v4 fields
        parsedRoot.put("formatVersion", 3)
        parsedRoot.remove("perAlbumPresetMap")
        parsedRoot.remove("recentlyPlayedIds")
        parsedRoot.getJSONObject("dsp").remove("bassMonoEnabled")
        parsedRoot.getJSONObject("dsp").remove("midSideBalance")
        val legacyRestored = WalkmanBackupManager.deserialize(parsedRoot.toString())
        assertNotNull(legacyRestored)
        assertFalse(legacyRestored!!.dspConfig.bassMonoEnabled)
        assertEquals(0f, legacyRestored.dspConfig.midSideBalance, 0.001f)
        assertTrue(legacyRestored.perAlbumPresetMap.isEmpty())
        assertTrue(legacyRestored.recentlyPlayedIds.isEmpty())
    }

    @Test
    fun overrideSummaryAndDialog_emitRemoveAndClearCallbacks() {
        val summary = buildOverrideSummaryItems(
            titleById = { id -> "Song $id" },
            speedMap = mapOf("t1" to 1.25f),
            trackPresetMap = mapOf("t2" to "vocal"),
            albumPresetMap = mapOf("midnight" to "bass"),
            savedLoops = mapOf("t3" to (10_000L to 25_000L))
        )
        assertEquals(4, summary.size)

        var removedItem: TrackOverrideSummaryItem? = null
        var cleared = false

        composeRule.setContent {
            TrackOverridesManagerDialog(
                itemsList = summary,
                onRemoveItem = { removedItem = it },
                onClearAll = { cleared = true },
                onDismiss = {}
            )
        }

        composeRule.onNodeWithTag("override_remove_SPEED_t1").assertIsDisplayed().performClick()
        assertEquals("t1", removedItem?.key)
        assertEquals(TrackOverrideSummaryItem.Kind.SPEED, removedItem?.kind)

        composeRule.onNodeWithTag("overrides_clear_all_btn").assertIsDisplayed().performClick()
        assertTrue(cleared)
    }

    @Test
    fun waterfallSpectrogramCanvas_rendersWithLiveSpectrum() {
        val flow = MutableStateFlow(
            AudioTelemetry(spectrumBands = List(32) { idx -> (idx / 31f).coerceIn(0f, 1f) })
        )
        composeRule.setContent {
            Box(modifier = Modifier.size(320.dp, 180.dp)) {
                WaterfallSpectrogramCanvas(telemetryFlow = flow, frozen = false)
            }
        }
        composeRule.onNodeWithTag("crt_waterfall_canvas").assertIsDisplayed()
    }

    @Test
    fun walkmanShuffleEngine_preservesBijectionAnchorAndSpreadsArtists() {
        val library = listOf(
            sampleTrack("a1", artist = "Alpha"),
            sampleTrack("a2", artist = "Alpha"),
            sampleTrack("a3", artist = "Alpha"),
            sampleTrack("b1", artist = "Beta"),
            sampleTrack("b2", artist = "Beta"),
            sampleTrack("c1", artist = "Gamma"),
            sampleTrack("c2", artist = "Gamma"),
            sampleTrack("d1", artist = "Delta"),
            sampleTrack("d2", artist = "Delta")
        )
        val shuffled = WalkmanShuffleEngine.generateBalancedShuffle(
            tracks = library,
            anchorTrackId = "a1",
            recentTrackIds = setOf("b1", "c1"),
            random = Random(42)
        )
        assertEquals(library.size, shuffled.size)
        assertEquals(library.map { it.id }.toSet(), shuffled.map { it.id }.toSet())
        assertEquals("a1", shuffled.first().id)
        val adjacentSameArtist = shuffled.zipWithNext().count { (x, y) -> x.artist == y.artist }
        assertEquals(0, adjacentSameArtist)
    }

    @Test
    fun smartPlaylistEngine_filtersKindsAndRanksRadioQueue() {
        val now = 1_000_000_000L
        val t1 = sampleTrack("1", artist = "Kuro", genre = "Cyber", isLossless = true, bitDepth = 24, sampleRateHz = 96_000)
        val t2 = sampleTrack("2", artist = "Kuro", genre = "Cyber", isLossless = false, bitDepth = 16, sampleRateHz = 44_100, artworkUri = null)
        val t3 = sampleTrack("3", artist = "Other", genre = "Jazz", isLossless = false, bitDepth = 16, sampleRateHz = 44_100)
        val lib = listOf(t1, t2, t3)
        val stats = mapOf(
            "1" to TrackPlayStat(trackId = "1", playCount = 5, lastPlayedEpochMs = now - 10_000L, totalListenedMs = 500_000L),
            "3" to TrackPlayStat(trackId = "3", playCount = 1, lastPlayedEpochMs = now - 50_000L, totalListenedMs = 100_000L)
        )

        assertEquals(listOf("2"), SmartPlaylistEngine.filter(SmartPlaylistKind.UNPLAYED, lib, stats, now).map { it.id })
        assertEquals(listOf("1", "3"), SmartPlaylistEngine.filter(SmartPlaylistKind.TOP_WEEK, lib, stats, now).map { it.id })
        assertEquals(listOf("1"), SmartPlaylistEngine.filter(SmartPlaylistKind.HI_RES_LOSSLESS, lib, stats, now).map { it.id })
        assertEquals(listOf("2"), SmartPlaylistEngine.filter(SmartPlaylistKind.MISSING_META, lib, stats, now).map { it.id })

        val radio = SmartPlaylistEngine.generateRadioQueue(seed = t1, library = lib, playStats = stats)
        assertEquals("1", radio[0].id)
        assertEquals("2", radio[1].id) // Same artist + genre ranked before unrelated track
    }
}
