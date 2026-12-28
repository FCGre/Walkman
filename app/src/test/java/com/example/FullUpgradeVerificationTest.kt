package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AnalogMicroRamp
import com.example.audio.DeEsserStage
import com.example.audio.LoudnessContourStage
import com.example.audio.ReplayGainSelector
import com.example.data.AppSettings
import com.example.data.SmartPlaylistEngine
import com.example.data.SmartPlaylistKind
import com.example.data.WalkmanAutoBackup
import com.example.data.WalkmanBackupManager
import com.example.data.WalkmanBackupPayload
import com.example.model.AudioTrack
import com.example.model.DspConfig
import com.example.model.LyricLine
import com.example.model.NeoThemeMode
import com.example.model.ReplayGainMode
import com.example.model.TrackPlayStat
import com.example.ui.components.LyricsTerminalSheet
import com.example.ui.screens.QueueScreen
import com.example.ui.theme.KuroDeckTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FullUpgradeVerificationTest {

    @Suppress("DEPRECATION")
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `ReplayGainSelector honors TRACK ALBUM and AUTO modes`() {
        assertEquals(-4.5f, ReplayGainSelector.resolveGainDb(ReplayGainMode.TRACK, -4.5f, -2.0f, true))
        assertEquals(-2.0f, ReplayGainSelector.resolveGainDb(ReplayGainMode.ALBUM, -4.5f, -2.0f, false))
        assertEquals(-2.0f, ReplayGainSelector.resolveGainDb(ReplayGainMode.AUTO, -4.5f, -2.0f, true))
        assertEquals(-4.5f, ReplayGainSelector.resolveGainDb(ReplayGainMode.AUTO, -4.5f, -2.0f, false))
        assertEquals(-4.5f, ReplayGainSelector.resolveGainDb(ReplayGainMode.ALBUM, -4.5f, null, false))
    }

    @Test
    fun `LoudnessContourStage boosts low volume and stays flat at normal volume`() {
        val stage = LoudnessContourStage(48_000)
        assertEquals(0f, stage.computeBoostFactor(0.95f), 0.001f)
        assertEquals(0f, stage.computeBoostFactor(0.70f), 0.001f)
        assertTrue(stage.computeBoostFactor(0.20f) > 0.70f)

        // At low volume (0.20), 80 Hz sine must gain measurable energy
        stage.updateForVolume(0.20f)
        var inSq = 0.0
        var outSq = 0.0
        for (i in 0 until 4800) {
            val x = (0.3 * sin(2.0 * PI * 80.0 * i / 48_000.0)).toFloat()
            val y = stage.processLeft(x)
            if (i >= 1200) {
                inSq += x * x
                outSq += y * y
            }
        }
        assertTrue("Expected low-volume bass boost (outSq=$outSq > inSq=$inSq)", outSq > inSq * 1.25)
    }

    @Test
    fun `DeEsserStage attenuates harsh 6_5kHz sibilance when enabled`() {
        val deEsser = DeEsserStage(48_000)
        val out = FloatArray(2)
        var inPeak = 0f
        var outPeak = 0f
        for (i in 0 until 2400) {
            val s = (0.65 * sin(2.0 * PI * 6_500.0 * i / 48_000.0)).toFloat()
            deEsser.processStereo(s, s, amount = 0.9f, outPair = out)
            if (i >= 1200) {
                inPeak = maxOf(inPeak, abs(s))
                outPeak = maxOf(outPeak, abs(out[0]))
            }
        }
        assertTrue("Expected De-Esser to reduce 6.5kHz energy ($outPeak < $inPeak)", outPeak < inPeak * 0.85f)
    }

    @Test
    fun `AnalogMicroRamp ramps smoothly from zero to unity`() {
        val ramp = AnalogMicroRamp(sampleRateHz = 48_000, rampMs = 10f)
        ramp.triggerFadeInFromZero()
        val first = ramp.nextGain()
        assertTrue(first in 0f..0.05f)
        repeat(600) { ramp.nextGain() }
        assertEquals(1.0f, ramp.nextGain(), 0.001f)
    }

    @Test
    fun `SmartPlaylistEngine filters smart lists and ranks offline Radio Seed`() {
        val now = System.currentTimeMillis()
        val t1 = track("1", "Neon A", artist = "Kuro", genre = "Synth", sr = 96_000, bits = 24, lossless = true)
        val t2 = track("2", "Neon B", artist = "Kuro", genre = "Synth", sr = 44_100, bits = 16, lossless = true)
        val t3 = track("3", "Acoustic", artist = "Folk", genre = "Folk", sr = 44_100, bits = 16, lossless = false)
        val all = listOf(t1, t2, t3)
        val stats = mapOf(
            "1" to TrackPlayStat(trackId = "1", playCount = 5, totalListenedMs = 900_000L, lastPlayedEpochMs = now - 1000L),
            "3" to TrackPlayStat(trackId = "3", playCount = 1, totalListenedMs = 180_000L, lastPlayedEpochMs = now - 100_000_000_000L)
        )

        assertEquals(listOf("2"), SmartPlaylistEngine.filter(SmartPlaylistKind.UNPLAYED, all, stats, now).map { it.id })
        assertEquals("1", SmartPlaylistEngine.filter(SmartPlaylistKind.TOP_WEEK, all, stats, now).first().id)
        assertEquals(listOf("1", "2"), SmartPlaylistEngine.filter(SmartPlaylistKind.HI_RES_LOSSLESS, all, stats, now).map { it.id })

        val radio = SmartPlaylistEngine.generateRadioQueue(t1, all, stats)
        assertEquals("1", radio[0].id)
        assertEquals("2", radio[1].id) // Same artist + genre ranked above Folk
    }

    @Test
    fun `WalkmanAutoBackup rotates snapshots at max 5 and preserves DSP config JSON`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dir = WalkmanAutoBackup.snapshotDir(context)
        dir.listFiles()?.forEach { it.delete() }

        val payload = WalkmanBackupPayload(
            dspConfig = DspConfig(
                replayGainMode = ReplayGainMode.ALBUM,
                loudnessContourEnabled = true,
                deEsserAmount = 0.42f
            ),
            themeMode = NeoThemeMode.REPLACED_EMBER,
            appSettings = AppSettings(),
            favoriteIds = setOf("fav_1"),
            playlists = emptyList(),
            bookmarks = emptyList(),
            tagOverrides = emptyMap(),
            excludedFolders = emptySet(),
            minTrackDurationSec = 0
        )

        repeat(7) { idx ->
            WalkmanAutoBackup.saveSnapshot(context, payload, "test_$idx")
        }

        val kept = WalkmanAutoBackup.listSnapshots(context)
        assertTrue("Expected at most 5 snapshots, got ${kept.size}", kept.size <= WalkmanAutoBackup.MAX_SNAPSHOTS)

        val restored = WalkmanAutoBackup.loadLatestPayload(context)
        assertNotNull(restored)
        assertEquals(ReplayGainMode.ALBUM, restored!!.dspConfig.replayGainMode)
        assertTrue(restored.dspConfig.loudnessContourEnabled)
        assertEquals(0.42f, restored.dspConfig.deEsserAmount, 0.01f)
    }

    @Test
    fun `QueueScreen shows Undo banner and triggers undo callback`() {
        var undoClicked = false
        val t1 = track("q1", "First Song", artist = "A", genre = "Pop", sr = 44_100, bits = 16, lossless = false)
        val t2 = track("q2", "Second Song", artist = "B", genre = "Rock", sr = 48_000, bits = 24, lossless = true)

        composeRule.setContent {
            KuroDeckTheme(themeMode = NeoThemeMode.REPLACED_EMBER) {
                QueueScreen(
                    queue = listOf(t1, t2),
                    currentTrackId = "q1",
                    isPlaying = false,
                    shuffleEnabled = false,
                    repeatMode = 0,
                    onJumpToTrack = {},
                    onMoveQueueItem = { _, _ -> },
                    onRemoveFromQueue = {},
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                    undoRemovedTitle = "REMOVED TRACK",
                    onUndoRemove = { undoClicked = true }
                )
            }
        }
        composeRule.onNodeWithTag("queue_undo_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("queue_undo_button").performClick()
        assertTrue(undoClicked)
    }

    @Test
    fun `LyricsTerminalSheet font size and contrast controls render cleanly`() {
        val pos = MutableStateFlow(5_000L)
        val sampleTrack = track("l1", "Night Drive", artist = "Kuro", genre = "Synth", sr = 48_000, bits = 24, lossless = true)
        val lines = listOf(
            LyricLine(timeMs = 1_000L, text = "Hello cyberpunk world"),
            LyricLine(timeMs = 4_000L, text = "Tap any line to copy")
        )
        composeRule.setContent {
            KuroDeckTheme(themeMode = NeoThemeMode.REPLACED_EMBER) {
                LyricsTerminalSheet(
                    track = sampleTrack,
                    lyrics = lines,
                    positionMsFlow = pos,
                    onSeekTo = {},
                    onImportLrcClick = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("lyrics_font_larger").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("lyrics_font_smaller").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("lyrics_contrast_toggle").assertIsDisplayed().performClick()
    }

    private fun track(
        id: String,
        title: String,
        artist: String,
        genre: String,
        sr: Int,
        bits: Int,
        lossless: Boolean
    ) = AudioTrack(
        id = id,
        title = title,
        artist = artist,
        album = "Album",
        uri = "content://media/external/audio/media/$id",
        durationMs = 180_000L,
        formatLabel = if (lossless) "FLAC" else "MP3",
        sampleRateHz = sr,
        bitDepth = bits,
        bitrateKbps = if (lossless) 1411 else 320,
        isLossless = lossless,
        genre = genre
    )
}
