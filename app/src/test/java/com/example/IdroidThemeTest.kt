package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AudioEngineBus
import com.example.audio.WalkmanSfxEngine
import com.example.data.StatsSummary
import com.example.data.StatsTimeRange
import com.example.model.AudioTrack
import com.example.model.DspConfig
import com.example.model.NeoThemeMode
import com.example.ui.components.CyberPanel
import com.example.ui.components.IdroidBootFlashOverlay
import com.example.ui.components.IdroidDiamondCrest
import com.example.ui.components.IdroidHologramBackdrop
import com.example.ui.components.NowPlayingCardRenderer
import com.example.ui.components.StatsCardRenderer
import com.example.ui.theme.DynamicPaletteExtractor
import com.example.ui.theme.KuroDeckTheme
import com.example.ui.theme.NeoPalettes
import com.example.ui.theme.NeoThemeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IdroidThemeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun idroidThemeMode_metadataAndLookupAreValid() {
        val mode = NeoThemeMode.fromId("idroid_mgsv")
        assertEquals(NeoThemeMode.IDROID_MGSV, mode)
        assertEquals("iDROID", mode.shortTag)
        assertFalse(mode.isLightTheme)
        assertTrue(NeoThemeMode.entries.contains(NeoThemeMode.IDROID_MGSV))
    }

    @Test
    fun idroidPalette_resolvesAndSupportsOledPureBlack() {
        val standard = NeoPalettes.resolve(NeoThemeMode.IDROID_MGSV, null, oledPureBlack = false)
        assertEquals(NeoPalettes.IdroidMgsv, standard)

        val oled = NeoPalettes.resolve(NeoThemeMode.IDROID_MGSV, null, oledPureBlack = true)
        assertEquals(Color(0xFF000000), oled.voidBlack)
        assertEquals(Color(0xFF000000), oled.chassisDark)
        assertEquals(NeoPalettes.IdroidMgsv.cyberYellow, oled.cyberYellow)
        assertEquals(NeoPalettes.IdroidMgsv.neonCyan, oled.neonCyan)
    }

    @Test
    fun idroidPalette_meetsWcagContrastStandards() {
        val p = NeoPalettes.IdroidMgsv
        val surfaces = listOf(p.voidBlack, p.panelSlate, p.panelElevated)

        surfaces.forEach { bg ->
            assertTrue(
                "boneWhite on $bg",
                DynamicPaletteExtractor.contrastRatio(p.boneWhite, bg) >= 4.5
            )
            assertTrue(
                "cyberYellow on $bg",
                DynamicPaletteExtractor.contrastRatio(p.cyberYellow, bg) >= 4.5
            )
            assertTrue(
                "neonCyan on $bg",
                DynamicPaletteExtractor.contrastRatio(p.neonCyan, bg) >= 4.5
            )
            assertTrue(
                "signalGreen on $bg",
                DynamicPaletteExtractor.contrastRatio(p.signalGreen, bg) >= 4.5
            )
            assertTrue(
                "mutedSteel on $bg",
                DynamicPaletteExtractor.contrastRatio(p.mutedSteel, bg) >= 4.5
            )
        }

        // Inverted button labels (voidBlack ink on primary cyan / secondary ice-blue)
        assertTrue(
            "voidBlack on cyberYellow",
            DynamicPaletteExtractor.contrastRatio(p.voidBlack, p.cyberYellow) >= 4.5
        )
        assertTrue(
            "voidBlack on neonCyan",
            DynamicPaletteExtractor.contrastRatio(p.voidBlack, p.neonCyan) >= 4.5
        )

        // Authentic iDroid has no yellow/gold/amber tones (blue dominates over red on all UI roles except alert red)
        val nonAlertColors = listOf(
            "cyberYellow" to p.cyberYellow,
            "neonCyan" to p.neonCyan,
            "phosphorAmber" to p.phosphorAmber,
            "signalGreen" to p.signalGreen,
            "boneWhite" to p.boneWhite,
            "mutedSteel" to p.mutedSteel,
            "steelBorder" to p.steelBorder,
            "steelBorderBright" to p.steelBorderBright
        )
        nonAlertColors.forEach { (name, color) ->
            assertTrue(
                "$name must stay cool cyan/blue (no yellow): r=${color.red}, b=${color.blue}",
                color.blue >= color.red
            )
        }
    }

    @Test
    fun kuroDeckTheme_togglesIdroidModeFlag() {
        var mode by mutableStateOf(NeoThemeMode.IDROID_MGSV)

        composeRule.setContent {
            KuroDeckTheme(themeMode = mode) {
                CyberPanel(modifier = Modifier.testTag("idroid_test_panel")) {
                    Text("MOTHER BASE OS")
                }
            }
        }
        composeRule.waitForIdle()
        assertTrue(NeoThemeState.isIdroidMode)
        assertTrue(AudioEngineBus.idroidSfxMode)
        composeRule.onNodeWithTag("idroid_test_panel").assertIsDisplayed()

        composeRule.runOnIdle { mode = NeoThemeMode.CYBERPUNK }
        composeRule.waitForIdle()
        assertFalse(NeoThemeState.isIdroidMode)
        assertFalse(AudioEngineBus.idroidSfxMode)
    }

    @Test
    fun idroidHologramBackdropAndCrest_composeCleanly() {
        composeRule.setContent {
            KuroDeckTheme(themeMode = NeoThemeMode.IDROID_MGSV) {
                Box(modifier = Modifier.size(360.dp, 640.dp)) {
                    IdroidHologramBackdrop(chronosActive = false, oledPureBlack = false)
                    IdroidBootFlashOverlay(oledPureBlack = false)
                    IdroidDiamondCrest(modifier = Modifier.size(48.dp).testTag("idroid_diamond_crest"))
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("idroid_hologram_backdrop").assertIsDisplayed()
        composeRule.onNodeWithTag("idroid_diamond_crest").assertIsDisplayed()
    }

    @Test
    fun idroidSfxBank_synthesizesDistinctBoundedWaveforms() {
        WalkmanSfxEngine.SfxType.entries.forEach { type ->
            val analog = WalkmanSfxEngine.synthesizePcm(type, idroidMode = false)
            val idroid = WalkmanSfxEngine.synthesizePcm(type, idroidMode = true)
            assertTrue("idroid $type must be non-empty", idroid.isNotEmpty())
            assertTrue("idroid $type must have audible peak", idroid.maxOf { kotlin.math.abs(it.toInt()) } > 2500)
            assertFalse(
                "idroid $type must differ from analog cassette foley",
                analog.contentEquals(idroid)
            )
        }
    }

    @Test
    fun idroidShareCards_renderCoolCyanWithoutYellow() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val track = AudioTrack(
            id = "t1",
            title = "Quiet's Theme",
            artist = "Stefanie Joosten",
            album = "MGSV Soundtrack",
            uri = "content://media/t1",
            durationMs = 240_000L,
            formatLabel = "FLAC",
            sampleRateHz = 96_000,
            bitDepth = 24,
            bitrateKbps = 2400,
            isLossless = true
        )
        val p = NeoPalettes.IdroidMgsv
        val poster = NowPlayingCardRenderer.renderBitmap(
            context = context,
            track = track,
            dspConfig = DspConfig(),
            momentaryLufs = -14.2f,
            palette = NowPlayingCardRenderer.PosterPalette(
                bg = p.voidBlack,
                panel = p.panelSlate,
                primary = p.cyberYellow,
                secondary = p.neonCyan,
                text = p.boneWhite,
                muted = p.mutedSteel,
                border = p.steelBorder,
                idroidStyle = true
            )
        )
        assertEquals(1080, poster.width)
        assertEquals(1350, poster.height)
        poster.recycle()

        val summary = StatsSummary(
            range = StatsTimeRange.ALL,
            totalMs = 3_600_000L,
            totalPlays = 12,
            losslessPct = 100,
            topTracks = emptyList(),
            topArtists = emptyList(),
            topAlbums = emptyList(),
            recent = emptyList()
        )
        val statsBmp = Bitmap.createBitmap(1080, 1350, Bitmap.Config.ARGB_8888)
        StatsCardRenderer.drawCard(Canvas(statsBmp), summary, idroidMode = true)
        val cornerPx = statsBmp.getPixel(36, 36)
        assertTrue(
            "Stats card in iDroid mode must use cool cyan/blue instead of yellow",
            android.graphics.Color.blue(cornerPx) >= android.graphics.Color.red(cornerPx)
        )
        statsBmp.recycle()
    }
}
