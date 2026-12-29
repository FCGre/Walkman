package com.example.ui.theme

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.AudioEngineBus
import com.example.model.NeoThemeMode

private val KuroDeckShapes = Shapes(
    extraSmall = CutCornerShape(2.dp),
    small = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
    medium = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp),
    large = CutCornerShape(topEnd = 16.dp, bottomStart = 16.dp),
    extraLarge = CutCornerShape(topEnd = 20.dp, bottomStart = 20.dp)
)

@Composable
fun KuroDeckTheme(
    themeMode: NeoThemeMode = NeoThemeMode.REPLACED_EMBER,
    dynamicColors: ExtractedNeonColors? = null,
    oledPureBlack: Boolean = false,
    content: @Composable () -> Unit
) {
    val configuration = LocalConfiguration.current
    val appLocaleTags = runCatching {
        AppCompatDelegate.getApplicationLocales().toLanguageTags()
    }.getOrDefault("")
    val configLocale = if (!configuration.locales.isEmpty) configuration.locales[0] else null
    val isPersian = appLocaleTags.startsWith("fa", ignoreCase = true) ||
        (appLocaleTags.isBlank() && configLocale?.language?.equals("fa", ignoreCase = true) == true)
    val persianFontStyle = AudioEngineBus.persianFontStyle.collectAsStateWithLifecycle().value

    val target = NeoPalettes.resolve(themeMode, dynamicColors, oledPureBlack)
    val animSpec = tween<androidx.compose.ui.graphics.Color>(durationMillis = 420)

    val voidBlack = animateColorAsState(target.voidBlack, animSpec, label = "tVoid").value
    val chassisDark = animateColorAsState(target.chassisDark, animSpec, label = "tChassis").value
    val panelSlate = animateColorAsState(target.panelSlate, animSpec, label = "tPanel").value
    val panelElevated = animateColorAsState(target.panelElevated, animSpec, label = "tPanelEl").value
    val steelBorder = animateColorAsState(target.steelBorder, animSpec, label = "tBorder").value
    val steelBorderBright = animateColorAsState(target.steelBorderBright, animSpec, label = "tBorderBr").value
    val cyberYellow = animateColorAsState(target.cyberYellow, animSpec, label = "tPrimary").value
    val cyberYellowDim = animateColorAsState(target.cyberYellowDim, animSpec, label = "tPrimaryDim").value
    val neonCyan = animateColorAsState(target.neonCyan, animSpec, label = "tSecondary").value
    val neonCyanDim = animateColorAsState(target.neonCyanDim, animSpec, label = "tSecondaryDim").value
    val katanaCrimson = animateColorAsState(target.katanaCrimson, animSpec, label = "tCrimson").value
    val katanaCrimsonDim = animateColorAsState(target.katanaCrimsonDim, animSpec, label = "tCrimsonDim").value
    val phosphorAmber = animateColorAsState(target.phosphorAmber, animSpec, label = "tAmber").value
    val signalGreen = animateColorAsState(target.signalGreen, animSpec, label = "tSignal").value
    val boneWhite = animateColorAsState(target.boneWhite, animSpec, label = "tBone").value
    val mutedSteel = animateColorAsState(target.mutedSteel, animSpec, label = "tMuted").value
    val dimSteel = animateColorAsState(target.dimSteel, animSpec, label = "tDim").value

    NeoThemeState.voidBlack = voidBlack
    NeoThemeState.chassisDark = chassisDark
    NeoThemeState.panelSlate = panelSlate
    NeoThemeState.panelElevated = panelElevated
    NeoThemeState.steelBorder = steelBorder
    NeoThemeState.steelBorderBright = steelBorderBright
    NeoThemeState.cyberYellow = cyberYellow
    NeoThemeState.cyberYellowDim = cyberYellowDim
    NeoThemeState.neonCyan = neonCyan
    NeoThemeState.neonCyanDim = neonCyanDim
    NeoThemeState.katanaCrimson = katanaCrimson
    NeoThemeState.katanaCrimsonDim = katanaCrimsonDim
    NeoThemeState.phosphorAmber = phosphorAmber
    NeoThemeState.signalGreen = signalGreen
    NeoThemeState.boneWhite = boneWhite
    NeoThemeState.mutedSteel = mutedSteel
    NeoThemeState.dimSteel = dimSteel
    NeoThemeState.isIdroidMode = (themeMode == NeoThemeMode.IDROID_MGSV)
    AudioEngineBus.idroidSfxMode = NeoThemeState.isIdroidMode

    val colorScheme = if (themeMode.isLightTheme) {
        lightColorScheme(
            primary = cyberYellow,
            onPrimary = voidBlack,
            primaryContainer = cyberYellowDim,
            onPrimaryContainer = boneWhite,
            secondary = neonCyan,
            onSecondary = voidBlack,
            secondaryContainer = neonCyanDim,
            onSecondaryContainer = boneWhite,
            tertiary = katanaCrimson,
            onTertiary = voidBlack,
            tertiaryContainer = katanaCrimsonDim,
            onTertiaryContainer = boneWhite,
            background = voidBlack,
            onBackground = boneWhite,
            surface = chassisDark,
            onSurface = boneWhite,
            surfaceVariant = panelSlate,
            onSurfaceVariant = mutedSteel,
            surfaceContainerLowest = panelElevated,
            surfaceContainerLow = chassisDark,
            surfaceContainer = panelSlate,
            surfaceContainerHigh = panelElevated,
            outline = steelBorder,
            outlineVariant = steelBorderBright,
            error = katanaCrimson,
            onError = voidBlack
        )
    } else {
        darkColorScheme(
            primary = cyberYellow,
            onPrimary = voidBlack,
            primaryContainer = cyberYellowDim,
            onPrimaryContainer = boneWhite,
            secondary = neonCyan,
            onSecondary = voidBlack,
            secondaryContainer = neonCyanDim,
            onSecondaryContainer = boneWhite,
            tertiary = katanaCrimson,
            onTertiary = boneWhite,
            tertiaryContainer = katanaCrimsonDim,
            onTertiaryContainer = boneWhite,
            background = voidBlack,
            onBackground = boneWhite,
            surface = chassisDark,
            onSurface = boneWhite,
            surfaceVariant = panelSlate,
            onSurfaceVariant = mutedSteel,
            surfaceContainerLowest = voidBlack,
            surfaceContainerLow = chassisDark,
            surfaceContainer = panelSlate,
            surfaceContainerHigh = panelElevated,
            outline = steelBorder,
            outlineVariant = steelBorderBright,
            error = katanaCrimson,
            onError = boneWhite
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = kuroDeckTypography(isPersian, persianFontStyle),
        shapes = KuroDeckShapes,
        content = content
    )
}
