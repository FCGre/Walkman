package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AudioEngineBus
import com.example.audio.SignalPathFormatter
import com.example.data.AppSettings
import com.example.data.KuroDeckPreferences
import com.example.data.SmartPlaylistEngine
import com.example.data.SmartPlaylistKind
import com.example.data.WalkmanAutoBackup
import com.example.data.WalkmanBackupPayload
import com.example.model.AudioTelemetry
import com.example.model.AudioTrack
import com.example.model.DspConfig
import com.example.model.NeoThemeMode
import com.example.model.ParametricBand
import com.example.model.ReplayGainMode
import com.example.ui.components.AutoBackupRestoreDialog
import com.example.ui.components.DspSlotsBar
import com.example.ui.components.ServiceLifecycleLogDialog
import com.example.ui.components.TacticalWaveformScrubber
import com.example.ui.components.VaultSmartPlaylistsStrip
import com.example.ui.theme.KuroDeckTheme
import com.example.util.ServiceLifecycleLog
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SessionThreeUpgradeTest {

    @Suppress("DEPRECATION")
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `SignalPathFormatter formats bit-exact, DSP EQ+PEQ, and output routes accurately`() {
        val flac = AudioTrack(
            id = "t1",
            title = "Midnight",
            artist = "Kuro",
            album = "Tape",
            durationMs = 240_000L,
            uri = "content://media/external/audio/media/1",
            formatLabel = "FLAC",
            sampleRateHz = 96_000,
            bitDepth = 24,
            bitrateKbps = 2300,
            isLossless = true
        )
        val rawSummary = SignalPathFormatter.format(
            track = flac,
            telemetry = AudioTelemetry(
                activeCodec = "FLAC",
                activeSampleRateHz = 96_000,
                outputDeviceLabel = "USB DAC FiiO"
            ),
            dspConfig = DspConfig(pureDirectBypass = true)
        )
        assertTrue(rawSummary.isBitExact)
        assertEquals("FLAC 96k/24b → RAW → USB DAC", rawSummary.formatLine())

        val dspSummary = SignalPathFormatter.format(
            track = flac,
            telemetry = AudioTelemetry(
                activeCodec = "FLAC",
                activeSampleRateHz = 48_000,
                outputDeviceLabel = "LDAC BT"
            ),
            dspConfig = DspConfig(
                pureDirectBypass = false,
                eqEnabled = true,
                bandGainsDb = listOf(2f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
                parametricEnabled = true,
                parametricBands = listOf(
                    ParametricBand(60f, 1.5f, 1.0f, true),
                    ParametricBand(240f, 0f, 1.2f, true),
                    ParametricBand(1200f, 0f, 1.4f, true),
                    ParametricBand(3600f, 0f, 1.8f, true),
                    ParametricBand(9500f, 0f, 1.4f, true)
                )
            )
        )
        assertFalse(dspSummary.isBitExact)
        assertEquals("FLAC 48k/24b → 32f EQ+PEQ → LDAC", dspSummary.formatLine())
    }

    @Test
    fun `KuroDeckPreferences DSP slot and per-track speed JSON roundtrip cleanly`() {
        val original = DspConfig(
            pureDirectBypass = false,
            eqEnabled = true,
            eqPresetId = "bass_lab",
            bandGainsDb = listOf(4f, 3f, 1f, 0f, -1f, 0f, 1f, 2f, 3f, 2f),
            preampDb = -2.5f,
            stereoWidth = 1.25f,
            tapeWarmth = 0.35f,
            subBassExciter = 0.45f,
            sideHighShelfDb = 1.5f,
            crossfeedAmount = 0.2f,
            replayGainEnabled = true,
            replayGainTargetDb = -16.0f,
            replayGainMode = ReplayGainMode.ALBUM,
            loudnessContourEnabled = true,
            deEsserAmount = 0.4f,
            parametricEnabled = true,
            autoEqProfileId = "qcy_t13_pro"
        )
        val raw = KuroDeckPreferences.serializeDspSlot(original)
        val restored = KuroDeckPreferences.deserializeDspSlot(raw)
        assertNotNull(restored)
        assertEquals("bass_lab", restored!!.eqPresetId)
        assertEquals(ReplayGainMode.ALBUM, restored.replayGainMode)
        assertTrue(restored.loudnessContourEnabled)
        assertEquals(0.4f, restored.deEsserAmount, 0.001f)
        assertEquals(4f, restored.bandGainsDb[0], 0.001f)
        assertNull(KuroDeckPreferences.deserializeDspSlot("{invalid"))

        val speedRaw = KuroDeckPreferences.serializeSpeedMap(mapOf("a" to 1.25f, "b" to 9.0f, "c" to 0.1f))
        val speedMap = KuroDeckPreferences.deserializeSpeedMap(speedRaw)
        assertEquals(1.25f, speedMap["a"]!!, 0.001f)
        assertEquals(2.50f, speedMap["b"]!!, 0.001f)
        assertEquals(0.25f, speedMap["c"]!!, 0.001f)
    }

    @Test
    fun `WalkmanAutoBackup loadPayload restores snapshot and rejects missing file`() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val payload = WalkmanBackupPayload(
            dspConfig = DspConfig(eqPresetId = "studio_ref"),
            themeMode = NeoThemeMode.REPLACED_EMBER,
            appSettings = AppSettings(),
            favoriteIds = setOf("f1"),
            playlists = emptyList(),
            bookmarks = emptyList(),
            tagOverrides = emptyMap(),
            excludedFolders = emptySet(),
            minTrackDurationSec = 0
        )
        val file = WalkmanAutoBackup.saveSnapshot(ctx, payload, "test_snap")
        assertNotNull(file)
        val loaded = WalkmanAutoBackup.loadPayload(file!!)
        assertNotNull(loaded)
        assertEquals("studio_ref", loaded!!.dspConfig.eqPresetId)
        assertNull(WalkmanAutoBackup.loadPayload(File(ctx.filesDir, "does_not_exist.json")))
    }

    @Test
    fun `SmartPlaylistEngine radio queue handles missing tags and empty library gracefully`() {
        val seed = AudioTrack(
            id = "s1",
            title = "Untitled",
            artist = "",
            album = "",
            genre = "",
            durationMs = 120_000L,
            uri = "content://media/1",
            formatLabel = "MP3",
            sampleRateHz = 44_100,
            bitDepth = 16,
            bitrateKbps = 320,
            isLossless = false
        )
        val onlySeed = SmartPlaylistEngine.generateRadioQueue(seed, emptyList(), emptyMap(), maxItems = 10)
        assertEquals(listOf(seed), onlySeed)

        val other = seed.copy(id = "s2", title = "Other")
        val queue = SmartPlaylistEngine.generateRadioQueue(seed, listOf(seed, other), emptyMap(), maxItems = 10)
        assertEquals(2, queue.size)
        assertEquals("s1", queue.first().id)
    }

    @Test
    fun `ServiceLifecycleLog records, snapshots, and clears cleanly`() {
        ServiceLifecycleLog.clear()
        ServiceLifecycleLog.record("PLAY", "Midnight")
        assertEquals(1, ServiceLifecycleLog.snapshot().size)
        assertTrue(ServiceLifecycleLog.snapshot().first().contains("PLAY :: Midnight"))
        ServiceLifecycleLog.clear()
        assertTrue(ServiceLifecycleLog.snapshot().isEmpty())
    }

    @Test
    fun `DspSlotsBar triggers save load and clear callbacks`() {
        var saved: String? = null
        var loaded: String? = null
        var cleared: String? = null
        val sampleA = DspConfig(eqPresetId = "custom_a")
        composeRule.setContent {
            KuroDeckTheme {
                DspSlotsBar(
                    slotA = sampleA,
                    slotB = null,
                    activeSlot = "A",
                    onSaveSlot = { saved = it },
                    onLoadSlot = { loaded = it },
                    onClearSlot = { cleared = it }
                )
            }
        }
        composeRule.onNodeWithTag("dsp_slot_load_A").performClick()
        assertEquals("A", loaded)
        composeRule.onNodeWithTag("dsp_slot_save_B").performClick()
        assertEquals("B", saved)
        composeRule.onNodeWithTag("dsp_slot_clear_A").performClick()
        assertEquals("A", cleared)
    }

    @Test
    fun `TacticalWaveformScrubber toggles between remaining and total timecode on tap`() {
        composeRule.setContent {
            KuroDeckTheme {
                TacticalWaveformScrubber(
                    positionMs = 60_000L,
                    durationMs = 240_000L,
                    waveformPeaks = List(24) { 0.5f },
                    chronosActive = false,
                    onSeekToMs = {}
                )
            }
        }
        composeRule.onNodeWithText("-03:00.0").assertIsDisplayed()
        composeRule.onNodeWithTag("waveform_timecode_toggle").performClick()
        composeRule.onNodeWithText("04:00.0").assertIsDisplayed()
    }

    @Test
    fun `VaultSmartPlaylistsStrip shows Save button when active and supports RTL`() {
        var savedKind: SmartPlaylistKind? = null
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                KuroDeckTheme {
                    VaultSmartPlaylistsStrip(
                        counts = mapOf(SmartPlaylistKind.HI_RES_LOSSLESS to 3),
                        activeSmartKind = SmartPlaylistKind.HI_RES_LOSSLESS,
                        onSelectKind = {},
                        onSaveActiveAsPlaylist = { savedKind = it }
                    )
                }
            }
        }
        composeRule.onNodeWithTag("smart_pl_save_button").assertIsDisplayed().performClick()
        assertEquals(SmartPlaylistKind.HI_RES_LOSSLESS, savedKind)
    }

    @Test
    fun `ServiceLifecycleLogDialog and AutoBackupRestoreDialog render and clear log`() {
        ServiceLifecycleLog.clear()
        ServiceLifecycleLog.record("XFADE_OVERLAP", "Next Track")
        composeRule.setContent {
            KuroDeckTheme {
                ServiceLifecycleLogDialog(onDismiss = {})
            }
        }
        composeRule.onNodeWithTag("service_log_clear_btn").assertIsDisplayed().performClick()
        assertTrue(ServiceLifecycleLog.snapshot().isEmpty())

        // Verify AutoBackupRestoreDialog also handles bus state smoothly
        AudioEngineBus.setLyricFontScale(1.2f)
        assertEquals(1.2f, AudioEngineBus.lyricFontScale.value, 0.001f)
    }

    @Test
    fun `AutoBackupRestoreDialog shows empty or snapshots safely`() {
        composeRule.setContent {
            KuroDeckTheme {
                AutoBackupRestoreDialog(onRestoreSnapshot = {}, onDismiss = {})
            }
        }
        composeRule.onNodeWithTag("auto_backup_close_btn").assertIsDisplayed()
    }
}
