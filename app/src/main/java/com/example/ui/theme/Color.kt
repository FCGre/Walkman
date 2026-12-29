package com.example.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.example.model.NeoThemeMode

data class NeoThemeSpec(
    val voidBlack: Color,
    val chassisDark: Color,
    val panelSlate: Color,
    val panelElevated: Color,
    val steelBorder: Color,
    val steelBorderBright: Color,
    val cyberYellow: Color,
    val cyberYellowDim: Color,
    val neonCyan: Color,
    val neonCyanDim: Color,
    val katanaCrimson: Color,
    val katanaCrimsonDim: Color,
    val phosphorAmber: Color,
    val signalGreen: Color,
    val boneWhite: Color,
    val mutedSteel: Color,
    val dimSteel: Color
)

object NeoPalettes {
    // 1. REPLACED EMBER (Signature Sodium-Vapor Orange & Dystopian Crimson)
    val ReplacedEmber = NeoThemeSpec(
        voidBlack = Color(0xFF0B0706),
        chassisDark = Color(0xFF140C0A),
        panelSlate = Color(0xFF1D120F),
        panelElevated = Color(0xFF2A1914),
        steelBorder = Color(0xFF4D2B21),
        steelBorderBright = Color(0xFF784231),
        cyberYellow = Color(0xFFFF6A00),
        cyberYellowDim = Color(0xFF803300),
        neonCyan = Color(0xFFFFB020),
        neonCyanDim = Color(0xFF7A4B00),
        katanaCrimson = Color(0xFFFF2424),
        katanaCrimsonDim = Color(0xFF780E0E),
        phosphorAmber = Color(0xFFFF8800),
        signalGreen = Color(0xFFFF9500),
        boneWhite = Color(0xFFFFF1E6),
        mutedSteel = Color(0xFFB89688),
        dimSteel = Color(0xFF73584E)
    )

    // 2. CYBERPUNK (Iconic Night City Yellow #FCEE0A & Electric Cyan-Blue #00F0FF)
    val Cyberpunk = NeoThemeSpec(
        voidBlack = Color(0xFF070910),
        chassisDark = Color(0xFF0D111C),
        panelSlate = Color(0xFF141B2B),
        panelElevated = Color(0xFF1C263B),
        steelBorder = Color(0xFF2B3E5E),
        steelBorderBright = Color(0xFF3E618F),
        cyberYellow = Color(0xFFFCEE0A),
        cyberYellowDim = Color(0xFF7D7505),
        neonCyan = Color(0xFF00F0FF),
        neonCyanDim = Color(0xFF005C6B),
        katanaCrimson = Color(0xFFFF003C),
        katanaCrimsonDim = Color(0xFF6E001A),
        phosphorAmber = Color(0xFF2EA8FF),
        signalGreen = Color(0xFF00F0FF),
        boneWhite = Color(0xFFF4F8FF),
        mutedSteel = Color(0xFF8EA8CC),
        dimSteel = Color(0xFF536988)
    )

    // 3. KATANA CYAN (Katana Zero Neon Magenta & Electric Cyan Rain)
    val KatanaCyan = NeoThemeSpec(
        voidBlack = Color(0xFF06070D),
        chassisDark = Color(0xFF0C0F1A),
        panelSlate = Color(0xFF131829),
        panelElevated = Color(0xFF1C233A),
        steelBorder = Color(0xFF2D395C),
        steelBorderBright = Color(0xFF465B8F),
        cyberYellow = Color(0xFF00F0FF),
        cyberYellowDim = Color(0xFF005B66),
        neonCyan = Color(0xFFFF2E93),
        neonCyanDim = Color(0xFF6B1040),
        katanaCrimson = Color(0xFFFF1E56),
        katanaCrimsonDim = Color(0xFF6E0A26),
        phosphorAmber = Color(0xFF7B61FF),
        signalGreen = Color(0xFF00FFC6),
        boneWhite = Color(0xFFEAF7FF),
        mutedSteel = Color(0xFF8CA4C4),
        dimSteel = Color(0xFF546885)
    )

    // 4. CRT PHOSPHOR (Vintage Oscilloscope Green & Military Tactical Terminal)
    val CrtPhosphor = NeoThemeSpec(
        voidBlack = Color(0xFF040A05),
        chassisDark = Color(0xFF09140B),
        panelSlate = Color(0xFF102013),
        panelElevated = Color(0xFF18301C),
        steelBorder = Color(0xFF295231),
        steelBorderBright = Color(0xFF407D4C),
        cyberYellow = Color(0xFF39FF14),
        cyberYellowDim = Color(0xFF156108),
        neonCyan = Color(0xFFB8FF42),
        neonCyanDim = Color(0xFF476912),
        katanaCrimson = Color(0xFFFF5E1A),
        katanaCrimsonDim = Color(0xFF732506),
        phosphorAmber = Color(0xFF7AFF5C),
        signalGreen = Color(0xFF00FF85),
        boneWhite = Color(0xFFE8FFE9),
        mutedSteel = Color(0xFF89B890),
        dimSteel = Color(0xFF527357)
    )

    // 5. AMOLED VOID (True #000000 OLED Black for Samsung Galaxy Note 10 Power Saving + High-Contrast Neon)
    val AmoledVoid = NeoThemeSpec(
        voidBlack = Color(0xFF000000),
        chassisDark = Color(0xFF050507),
        panelSlate = Color(0xFF0A0A0E),
        panelElevated = Color(0xFF121218),
        steelBorder = Color(0xFF282834),
        steelBorderBright = Color(0xFF424256),
        cyberYellow = Color(0xFFFF6A00),
        cyberYellowDim = Color(0xFF662A00),
        neonCyan = Color(0xFF00F0FF),
        neonCyanDim = Color(0xFF00525C),
        katanaCrimson = Color(0xFFFF1F4B),
        katanaCrimsonDim = Color(0xFF630A1C),
        phosphorAmber = Color(0xFFFFB020),
        signalGreen = Color(0xFF00FF85),
        boneWhite = Color(0xFFFFFFFF),
        mutedSteel = Color(0xFF9E9EB0),
        dimSteel = Color(0xFF5C5C6E)
    )

    // 6. CLASSIC SILVER (Daylight Walkman Brushed Aluminum & Anodized Copper-Orange / Teal)
    val ClassicSilver = NeoThemeSpec(
        voidBlack = Color(0xFFE9EEF4),
        chassisDark = Color(0xFFF5F8FC),
        panelSlate = Color(0xFFDDE4EE),
        panelElevated = Color(0xFFFFFFFF),
        steelBorder = Color(0xFFB3C0D1),
        steelBorderBright = Color(0xFF7D8FA6),
        cyberYellow = Color(0xFFC23D00),
        cyberYellowDim = Color(0xFFE8B49A),
        neonCyan = Color(0xFF00617A),
        neonCyanDim = Color(0xFFA7D4DF),
        katanaCrimson = Color(0xFFB5162E),
        katanaCrimsonDim = Color(0xFFEAB3BC),
        phosphorAmber = Color(0xFF9C4700),
        signalGreen = Color(0xFF006B47),
        boneWhite = Color(0xFF101722),
        mutedSteel = Color(0xFF47556B),
        dimSteel = Color(0xFF6B798F)
    )

    // 7. iDROID MGSV (Metal Gear Solid V: The Phantom Pain Holographic Tactical OS)
    // Authentic monochrome holographic aqua-cyan & ice-blue wireframe projection
    // over deep oceanic slate surfaces, with red reserved strictly for alert status.
    val IdroidMgsv = NeoThemeSpec(
        voidBlack = Color(0xFF03090E),
        chassisDark = Color(0xFF061119),
        panelSlate = Color(0xFF091A25),
        panelElevated = Color(0xFF0F2736),
        steelBorder = Color(0xFF194960),
        steelBorderBright = Color(0xFF2D8AB0),
        cyberYellow = Color(0xFF5CE4FF),      // Primary: iDroid Holographic Aqua-Cyan
        cyberYellowDim = Color(0xFF134E63),
        neonCyan = Color(0xFFB8F4FF),         // Secondary: Hologram Ice-Blue Highlight
        neonCyanDim = Color(0xFF1E5C70),
        katanaCrimson = Color(0xFFFF3B30),    // Alert / Hostile Status Red
        katanaCrimsonDim = Color(0xFF6B1713),
        phosphorAmber = Color(0xFF42B8F5),    // Sonar Telemetry Sky-Blue
        signalGreen = Color(0xFF5CF2D6),      // Intel Verified / S-Rank Seafoam
        boneWhite = Color(0xFFE6F9FF),        // Cold Hologram Ice-White
        mutedSteel = Color(0xFF7EB5CC),       // Tactical Readout Blue-Gray
        dimSteel = Color(0xFF3F687B)          // Subdued Crosshair Slate
    )

    fun resolve(
        mode: NeoThemeMode,
        extracted: ExtractedNeonColors?,
        oledPureBlack: Boolean = false
    ): NeoThemeSpec {
        val base = when (mode) {
            NeoThemeMode.REPLACED_EMBER -> ReplacedEmber
            NeoThemeMode.CYBERPUNK -> Cyberpunk
            NeoThemeMode.KATANA_CYAN -> KatanaCyan
            NeoThemeMode.CRT_PHOSPHOR -> CrtPhosphor
            NeoThemeMode.AMOLED_VOID -> AmoledVoid
            NeoThemeMode.CLASSIC_SILVER -> ClassicSilver
            NeoThemeMode.IDROID_MGSV -> IdroidMgsv
            NeoThemeMode.DYNAMIC_COVER -> {
                when {
                    extracted == null -> ReplacedEmber
                    extracted.isMonochrome -> NeoThemeSpec(
                        voidBlack = Color(0xFF060608),
                        chassisDark = extracted.darkTint,
                        panelSlate = Color(0xFF131519),
                        panelElevated = Color(0xFF1D2026),
                        steelBorder = Color(0xFF3E444E),
                        steelBorderBright = Color(0xFF6B7380),
                        cyberYellow = extracted.primary,
                        cyberYellowDim = Color(0xFF4A4F57),
                        neonCyan = extracted.secondary,
                        neonCyanDim = Color(0xFF3A4048),
                        katanaCrimson = Color(0xFFE8ECF2),
                        katanaCrimsonDim = Color(0xFF4B515B),
                        phosphorAmber = Color(0xFFD4DBE3),
                        signalGreen = Color(0xFFFFFFFF),
                        boneWhite = Color(0xFFFAFAFC),
                        mutedSteel = Color(0xFF9EA6B2),
                        dimSteel = Color(0xFF636A75)
                    )
                    else -> {
                        val tint = extracted.darkTint
                        val surfaceBase = Color(
                            red = (tint.red * 1.38f + 0.025f).coerceAtMost(0.19f),
                            green = (tint.green * 1.38f + 0.025f).coerceAtMost(0.19f),
                            blue = (tint.blue * 1.38f + 0.025f).coerceAtMost(0.19f)
                        )
                        val elevatedBase = Color(
                            red = (tint.red * 1.92f + 0.045f).coerceAtMost(0.25f),
                            green = (tint.green * 1.92f + 0.045f).coerceAtMost(0.25f),
                            blue = (tint.blue * 1.92f + 0.045f).coerceAtMost(0.25f)
                        )
                        val blendedBorder = Color(
                            red = (tint.red * 1.6f + extracted.primary.red * 0.24f + 0.08f).coerceIn(0.12f, 0.56f),
                            green = (tint.green * 1.6f + extracted.primary.green * 0.24f + 0.08f).coerceIn(0.12f, 0.56f),
                            blue = (tint.blue * 1.6f + extracted.primary.blue * 0.24f + 0.08f).coerceIn(0.12f, 0.56f)
                        )
                        val blendedBorderBright = Color(
                            red = (blendedBorder.red * 1.35f + extracted.secondary.red * 0.14f).coerceIn(0.18f, 0.78f),
                            green = (blendedBorder.green * 1.35f + extracted.secondary.green * 0.14f).coerceIn(0.18f, 0.78f),
                            blue = (blendedBorder.blue * 1.35f + extracted.secondary.blue * 0.14f).coerceIn(0.18f, 0.78f)
                        )
                        val tintedBone = DynamicPaletteExtractor.ensureMinContrast(
                            foreground = Color(
                                red = (0.93f + extracted.primary.red * 0.06f).coerceIn(0.90f, 0.99f),
                                green = (0.93f + extracted.primary.green * 0.06f).coerceIn(0.90f, 0.99f),
                                blue = (0.93f + extracted.primary.blue * 0.06f).coerceIn(0.90f, 0.99f)
                            ),
                            background = elevatedBase,
                            minRatio = 7.0
                        )
                        val tintedMuted = DynamicPaletteExtractor.ensureMinContrast(
                            foreground = Color(
                                red = (0.58f + extracted.primary.red * 0.14f + extracted.secondary.red * 0.06f).coerceIn(0.52f, 0.78f),
                                green = (0.58f + extracted.primary.green * 0.14f + extracted.secondary.green * 0.06f).coerceIn(0.52f, 0.78f),
                                blue = (0.58f + extracted.primary.blue * 0.14f + extracted.secondary.blue * 0.06f).coerceIn(0.52f, 0.78f)
                            ),
                            background = elevatedBase,
                            minRatio = 4.5
                        )
                        val safePrimary = DynamicPaletteExtractor.ensureMinContrast(extracted.primary, elevatedBase, 4.5)
                        val safeSecondary = DynamicPaletteExtractor.ensureMinContrast(extracted.secondary, elevatedBase, 4.5)
                        val safeAccent = DynamicPaletteExtractor.ensureMinContrast(extracted.accent, elevatedBase, 4.5)
                        val tintedDim = Color(
                            red = (0.34f + extracted.primary.red * 0.12f).coerceIn(0.30f, 0.52f),
                            green = (0.34f + extracted.primary.green * 0.12f).coerceIn(0.30f, 0.52f),
                            blue = (0.34f + extracted.primary.blue * 0.12f).coerceIn(0.30f, 0.52f)
                        )
                        NeoThemeSpec(
                            voidBlack = Color(
                                red = (tint.red * 0.52f).coerceIn(0.02f, 0.075f),
                                green = (tint.green * 0.52f).coerceIn(0.02f, 0.075f),
                                blue = (tint.blue * 0.52f).coerceIn(0.02f, 0.075f)
                            ),
                            chassisDark = tint,
                            panelSlate = surfaceBase,
                            panelElevated = elevatedBase,
                            steelBorder = blendedBorder,
                            steelBorderBright = blendedBorderBright,
                            cyberYellow = safePrimary,
                            cyberYellowDim = safePrimary.copy(alpha = 0.42f),
                            neonCyan = safeSecondary,
                            neonCyanDim = safeSecondary.copy(alpha = 0.42f),
                            katanaCrimson = safeAccent,
                            katanaCrimsonDim = safeAccent.copy(alpha = 0.42f),
                            phosphorAmber = safeSecondary,
                            signalGreen = safeAccent,
                            boneWhite = tintedBone,
                            mutedSteel = tintedMuted,
                            dimSteel = tintedDim
                        )
                    }
                }
            }
        }
        return if (oledPureBlack && !mode.isLightTheme) {
            base.copy(
                voidBlack = Color(0xFF000000),
                chassisDark = Color(0xFF000000),
                panelSlate = Color(0xFF070709),
                panelElevated = Color(0xFF101014)
            )
        } else {
            base
        }
    }
}

/**
 * Live Compose-observable color state animated inside KuroDeckTheme so every HUD widget,
 * spectrum canvas, and panel morphs smoothly across all 4 cyberpunk palettes.
 */
object NeoThemeState {
    var voidBlack by mutableStateOf(NeoPalettes.ReplacedEmber.voidBlack)
    var chassisDark by mutableStateOf(NeoPalettes.ReplacedEmber.chassisDark)
    var panelSlate by mutableStateOf(NeoPalettes.ReplacedEmber.panelSlate)
    var panelElevated by mutableStateOf(NeoPalettes.ReplacedEmber.panelElevated)
    var steelBorder by mutableStateOf(NeoPalettes.ReplacedEmber.steelBorder)
    var steelBorderBright by mutableStateOf(NeoPalettes.ReplacedEmber.steelBorderBright)
    var cyberYellow by mutableStateOf(NeoPalettes.ReplacedEmber.cyberYellow)
    var cyberYellowDim by mutableStateOf(NeoPalettes.ReplacedEmber.cyberYellowDim)
    var neonCyan by mutableStateOf(NeoPalettes.ReplacedEmber.neonCyan)
    var neonCyanDim by mutableStateOf(NeoPalettes.ReplacedEmber.neonCyanDim)
    var katanaCrimson by mutableStateOf(NeoPalettes.ReplacedEmber.katanaCrimson)
    var katanaCrimsonDim by mutableStateOf(NeoPalettes.ReplacedEmber.katanaCrimsonDim)
    var phosphorAmber by mutableStateOf(NeoPalettes.ReplacedEmber.phosphorAmber)
    var signalGreen by mutableStateOf(NeoPalettes.ReplacedEmber.signalGreen)
    var boneWhite by mutableStateOf(NeoPalettes.ReplacedEmber.boneWhite)
    var mutedSteel by mutableStateOf(NeoPalettes.ReplacedEmber.mutedSteel)
    var dimSteel by mutableStateOf(NeoPalettes.ReplacedEmber.dimSteel)
    var isIdroidMode by mutableStateOf(false)
}

val VoidBlack: Color get() = NeoThemeState.voidBlack
val ChassisDark: Color get() = NeoThemeState.chassisDark
val PanelSlate: Color get() = NeoThemeState.panelSlate
val PanelElevated: Color get() = NeoThemeState.panelElevated
val SteelBorder: Color get() = NeoThemeState.steelBorder
val SteelBorderBright: Color get() = NeoThemeState.steelBorderBright

val CyberYellow: Color get() = NeoThemeState.cyberYellow
val CyberYellowDim: Color get() = NeoThemeState.cyberYellowDim

val NeonCyan: Color get() = NeoThemeState.neonCyan
val NeonCyanDim: Color get() = NeoThemeState.neonCyanDim

val KatanaCrimson: Color get() = NeoThemeState.katanaCrimson
val KatanaCrimsonDim: Color get() = NeoThemeState.katanaCrimsonDim

val PhosphorAmber: Color get() = NeoThemeState.phosphorAmber
val SignalGreen: Color get() = NeoThemeState.signalGreen

val BoneWhite: Color get() = NeoThemeState.boneWhite
val MutedSteel: Color get() = NeoThemeState.mutedSteel
val DimSteel: Color get() = NeoThemeState.dimSteel
