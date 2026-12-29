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
import com.example.model.NeoThemeMode
import com.example.ui.components.CyberPanel
import com.example.ui.components.IdroidDiamondCrest
import com.example.ui.components.IdroidHologramBackdrop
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
        composeRule.onNodeWithTag("idroid_test_panel").assertIsDisplayed()

        composeRule.runOnIdle { mode = NeoThemeMode.CYBERPUNK }
        composeRule.waitForIdle()
        assertFalse(NeoThemeState.isIdroidMode)
    }

    @Test
    fun idroidHologramBackdropAndCrest_composeCleanly() {
        composeRule.setContent {
            KuroDeckTheme(themeMode = NeoThemeMode.IDROID_MGSV) {
                Box(modifier = Modifier.size(360.dp, 640.dp)) {
                    IdroidHologramBackdrop(chronosActive = false, oledPureBlack = false)
                    IdroidDiamondCrest(modifier = Modifier.size(48.dp).testTag("idroid_diamond_crest"))
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("idroid_hologram_backdrop").assertIsDisplayed()
        composeRule.onNodeWithTag("idroid_diamond_crest").assertIsDisplayed()
    }
}
