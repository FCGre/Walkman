package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.example.audio.AudioEngineBus
import com.example.data.DspPresetCodec
import com.example.data.ListeningStatsCalculator
import com.example.data.StatsTimeRange
import com.example.model.AudioTrack
import com.example.model.DspConfig
import com.example.model.ParametricBand
import com.example.model.ReplayGainMode
import com.example.model.TrackPlayStat
import com.example.ui.components.StatsCardRenderer
import com.example.ui.components.computeFastScrollFraction
import com.example.ui.components.computeFractionFromPointerY
import com.example.ui.screens.DeskStandByOverlay
import com.example.ui.screens.QueueScreen
import com.example.ui.screens.VaultBrowseMode
import com.example.ui.screens.VaultQueryEngine
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.KuroDeckTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class VersionTwoUpgradeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun tearDown() {
        AudioEngineBus.clearParametricAudition()
    }

    private fun track(
        id: String,
        title: String,
        artist: String = "Artist $id",
        album: String = "Album A",
        favorite: Boolean = false
    ) = AudioTrack(
        id = id,
        title = title,
        artist = artist,
        album = album,
        uri = "content://media/$id",
        durationMs = 180_000L,
        formatLabel = "FLAC",
        sampleRateHz = 96_000,
        bitDepth = 24,
        bitrateKbps = 2200,
        isLossless = true,
        isFavorite = favorite
    )

    @Test
    fun fastScrollMath_clampsAndComputesProperly() {
        assertEquals(0f, computeFastScrollFraction(0, 10, 10), 0.001f)
        assertEquals(0f, computeFastScrollFraction(0, 10, 50), 0.001f)
        assertEquals(0.5f, computeFastScrollFraction(20, 10, 50), 0.001f)
        assertEquals(1f, computeFastScrollFraction(40, 10, 50), 0.001f)
        assertEquals(1f, computeFastScrollFraction(99, 10, 50), 0.001f)

        // Pointer clamping accounts for thumb height
        assertEquals(0f, computeFractionFromPointerY(0f, 500f, 40f), 0.001f)
        assertEquals(0.5f, computeFractionFromPointerY(250f, 500f, 40f), 0.001f)
        assertEquals(1f, computeFractionFromPointerY(500f, 500f, 40f), 0.001f)
    }

    @Test
    fun dspPresetCodec_roundtripAndClampingAndInvalidRejection() {
        val original = DspConfig(
            eqEnabled = true,
            preampDb = -3.5f,
            bandGainsDb = listOf(4f, 2f, 0f, -1f, -2f, 1f, 2.5f, 3f, 1f, 0f),
            parametricEnabled = true,
            autoEqProfileId = "qcy_t13_pro",
            parametricBands = listOf(
                ParametricBand(60f, 3.5f, 0.9f, true),
                ParametricBand(1200f, -2.0f, 1.8f, false)
            ),
            stereoWidth = 1.35f,
            channelBalance = -0.25f,
            midSideBalance = 0.4f,
            bassMonoEnabled = true,
            tapeWarmth = 0.55f,
            subBassExciter = 0.2f,
            sideHighShelfDb = 2.0f,
            crossfeedAmount = 0.3f,
            deEsserAmount = 0.45f,
            loudnessContourEnabled = true,
            subSonicFilterEnabled = true,
            softClipLimiter = true,
            nightModeDrc = true,
            replayGainMode = ReplayGainMode.ALBUM
        )

        val json = DspPresetCodec.encode(original, "Night Studio")
        val decoded = DspPresetCodec.decode(json)
        assertNotNull(decoded)
        assertEquals("Night Studio", decoded!!.name)
        assertEquals(-3.5f, decoded.config.preampDb, 0.01f)
        assertEquals(1.35f, decoded.config.stereoWidth, 0.01f)
        assertEquals(0.4f, decoded.config.midSideBalance, 0.01f)
        assertTrue(decoded.config.bassMonoEnabled)
        assertTrue(decoded.config.loudnessContourEnabled)
        assertTrue(decoded.config.subSonicFilterEnabled)
        assertEquals(ReplayGainMode.ALBUM, decoded.config.replayGainMode)
        assertEquals(2, decoded.config.parametricBands.size)
        assertFalse(decoded.config.parametricBands[1].enabled)

        // Malformed / wrong schema rejected safely
        assertNull(DspPresetCodec.decode("not json"))
        assertNull(DspPresetCodec.decode("{\"schema\":\"other_app\",\"preampDb\":-2}"))
        assertNull(DspPresetCodec.decode("{}"))
    }

    @Test
    fun parametricSoloMute_nonDestructiveBitmaskLogic() {
        assertTrue(DspPresetCodec.isParametricBandActive(0, true, soloMask = 0, muteMask = 0))
        assertFalse(DspPresetCodec.isParametricBandActive(0, false, soloMask = 0, muteMask = 0))

        // Mute suppresses only the muted band
        assertFalse(DspPresetCodec.isParametricBandActive(1, true, soloMask = 0, muteMask = 1 shl 1))
        assertTrue(DspPresetCodec.isParametricBandActive(0, true, soloMask = 0, muteMask = 1 shl 1))

        // Solo isolates soloed band(s) and overrides mute for non-soloed bands
        assertTrue(DspPresetCodec.isParametricBandActive(2, true, soloMask = 1 shl 2, muteMask = 0))
        assertFalse(DspPresetCodec.isParametricBandActive(0, true, soloMask = 1 shl 2, muteMask = 0))

        AudioEngineBus.toggleParametricSolo(2)
        assertEquals(1 shl 2, AudioEngineBus.parametricSoloMask)
        AudioEngineBus.toggleParametricMute(0)
        assertEquals(1 shl 0, AudioEngineBus.parametricMuteMask)
        AudioEngineBus.clearParametricAudition()
        assertEquals(0, AudioEngineBus.parametricSoloMask)
        assertEquals(0, AudioEngineBus.parametricMuteMask)
    }

    @Test
    fun listeningStatsCalculator_filtersByRangeAndRanksAlbums() {
        val now = 1_700_000_000_000L
        val day = 24L * 60L * 60L * 1000L
        val tracks = listOf(
            track("1", "Track 1", "Alpha", "Album One"),
            track("2", "Track 2", "Alpha", "Album One"),
            track("3", "Track 3", "Beta", "Album Two")
        )
        val stats = mapOf(
            "1" to TrackPlayStat("1", playCount = 5, totalListenedMs = 500_000L, lastPlayedEpochMs = now - 2 * day),
            "2" to TrackPlayStat("2", playCount = 2, totalListenedMs = 200_000L, lastPlayedEpochMs = now - 15 * day),
            "3" to TrackPlayStat("3", playCount = 10, totalListenedMs = 900_000L, lastPlayedEpochMs = now - 60 * day)
        )

        val week = ListeningStatsCalculator.calculate(tracks, stats, StatsTimeRange.WEEK, nowMs = now)
        assertEquals(5, week.totalPlays)
        assertEquals(1, week.topAlbums.size)
        assertEquals("Album One", week.topAlbums.first().name)

        val month = ListeningStatsCalculator.calculate(tracks, stats, StatsTimeRange.MONTH, nowMs = now)
        assertEquals(7, month.totalPlays)
        assertEquals(700_000L, month.topAlbums.first().totalListenedMs)

        val all = ListeningStatsCalculator.calculate(tracks, stats, StatsTimeRange.ALL, nowMs = now)
        assertEquals(17, all.totalPlays)
        assertEquals("Album Two", all.topAlbums.first().name)

        // Ensure offscreen card rendering runs cleanly
        val bmp = Bitmap.createBitmap(1080, 1350, Bitmap.Config.ARGB_8888)
        StatsCardRenderer.drawCard(Canvas(bmp), all)
        bmp.recycle()
    }

    @Test
    fun vaultFavoritesTab_promotesFavoritesAndHandlesEmptyAndPopulatedStates() {
        assertEquals(VaultBrowseMode.FAVORITES, VaultBrowseMode.entries[1])
        val tracks = (1..4).map { idx ->
            track("$idx", "Song $idx", favorite = idx <= 2)
        }
        assertTrue(VaultQueryEngine.buildGroups(tracks, emptyList(), tracks, emptyMap(), VaultBrowseMode.FAVORITES).isEmpty())

        composeRule.setContent {
            KuroDeckTheme {
                Box(Modifier.size(400.dp, 800.dp)) {
                    VaultScreen(
                        tracks = tracks,
                        playlists = emptyList(),
                        currentTrackId = "1",
                        isPlaying = false,
                        isScanning = false,
                        hasStoragePermission = true,
                        statusBanner = null,
                        onSelectTrack = {},
                        onSelectTrackFromSubset = { _, _ -> },
                        onPlayNext = {},
                        onAddToQueue = {},
                        onToggleFavorite = {},
                        onRemoveImportedTrack = {},
                        onCreatePlaylist = {},
                        onDeletePlaylist = {},
                        onAddTrackToPlaylist = { _, _ -> },
                        onRemoveTrackFromPlaylist = { _, _ -> },
                        onAttachLrcForTrack = {},
                        onRequestStorageOrRescan = {},
                        onImportFilesClick = {},
                        onScanFolderClick = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("vault_quick_favorites_button").performClick()
        composeRule.onNodeWithTag("vault_favorites_header").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_favorites_play_all").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_favorites_shuffle").assertIsDisplayed()
    }

    @Test
    fun deskStandByOverlay_showsOledBurnInProtectionToggles() {
        val pos = MutableStateFlow(45_000L)
        composeRule.setContent {
            KuroDeckTheme {
                Box(Modifier.size(400.dp, 800.dp)) {
                    DeskStandByOverlay(
                        track = track("1", "Night Drive"),
                        isPlaying = false,
                        chronosActive = false,
                        playbackSpeed = 1f,
                        positionMsFlow = pos,
                        durationMs = 180_000L,
                        onTogglePlayPause = {},
                        onSkipPrevious = {},
                        onSkipNext = {},
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("desk_standby_pixel_shift_toggle").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("desk_standby_oled_dim_toggle").assertIsDisplayed().performClick()
    }

    @Test
    fun queueScreen_filtersItemsWithSearchInput() {
        val queue = listOf(
            track("1", "Midnight City", "M83"),
            track("2", "Solar Drift", "Tycho"),
            track("3", "Neon Echo", "Synthwave"),
            track("4", "Velvet Tape", "Analog")
        )
        composeRule.setContent {
            KuroDeckTheme {
                Box(Modifier.size(400.dp, 800.dp)) {
                    QueueScreen(
                        queue = queue,
                        currentTrackId = "1",
                        isPlaying = false,
                        shuffleEnabled = false,
                        repeatMode = Player.REPEAT_MODE_OFF,
                        onJumpToTrack = {},
                        onMoveQueueItem = { _, _ -> },
                        onRemoveFromQueue = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("queue_search_input").assertIsDisplayed().performTextInput("Tycho")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("queue_item_1").assertIsDisplayed()
    }
}
