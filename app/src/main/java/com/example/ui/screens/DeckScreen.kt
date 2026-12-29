package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.example.ui.icons.WalkmanIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.LinearEasing
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.example.R
import com.example.audio.AudioEngineBus
import com.example.model.AudioTelemetry
import com.example.model.AudioTrack
import com.example.model.DspConfig
import com.example.ui.components.CyberAnimatedPlayPauseButton
import com.example.ui.components.CyberGlitchText
import com.example.ui.components.CyberMarqueeText
import com.example.ui.components.CyberPanel
import com.example.ui.components.CyberPixelHeartButton
import com.example.ui.components.CyberTacticalButton
import com.example.ui.components.CyberTransportSkipButton
import com.example.ui.components.DualStereoVuBar
import com.example.ui.components.HoloCassetteArtwork
import com.example.ui.components.PixelLedSpectrumVisualizer
import com.example.ui.components.TacticalWaveformScrubber
import com.example.ui.components.formatTimecode
import com.example.ui.components.rememberCyberHaptics
import com.example.ui.theme.ArcadePixelFontFamily
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.util.Locale

@Composable
fun DeckScreen(
    currentTrack: AudioTrack?,
    trackIndex: Int,
    totalTracks: Int,
    trackChangeDirection: Int,
    isPlaying: Boolean,
    positionMsFlow: StateFlow<Long>,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    hasStoragePermission: Boolean,
    hasLyrics: Boolean,
    loopPointAMs: Long? = null,
    loopPointBMs: Long? = null,
    trackBookmarkPositionsMs: List<Long> = emptyList(),
    sleepTimerRemainingMsFlow: StateFlow<Long?>,
    sleepTimerEndOfTrack: Boolean = false,
    deckCassetteView: Boolean = false,
    dspConfig: DspConfig,
    telemetryFlow: StateFlow<AudioTelemetry>,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleCassetteView: () -> Unit = {},
    onStepFineVolume: (Float) -> Unit = {},
    onOpenSpeedPicker: () -> Unit,
    onEditCurrentTrackTags: (AudioTrack) -> Unit,
    onShareCurrentTrackPoster: (AudioTrack) -> Unit = {},
    onOpenTrackDetails: (AudioTrack) -> Unit = {},
    onTogglePureDirect: () -> Unit,
    onOpenDspCore: () -> Unit,
    onOpenScope: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenAbBookmarks: () -> Unit,
    onOpenCarHud: () -> Unit,
    onOpenDeskStandBy: () -> Unit = {},
    onOpenStats: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenSettings: () -> Unit,
    onCycleAbLoop: () -> Unit = {},
    onClearAbLoop: () -> Unit = {},
    seekStepSeconds: Int = 10,
    onSeekBySeconds: (Int) -> Unit = {},
    onRequestStoragePermission: () -> Unit,
    onImportFiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor by animateColorAsState(
        targetValue = when {
            dspConfig.chronosActive -> KatanaCrimson
            !dspConfig.pureDirectBypass -> NeonCyan
            else -> CyberYellow
        },
        animationSpec = tween(240),
        label = "deck_accent"
    )

    val ambientCover by AudioEngineBus.ambientCoverColor.collectAsStateWithLifecycle()
    val coverTint by animateColorAsState(
        targetValue = ambientCover ?: Color.Transparent,
        animationSpec = tween(650),
        label = "deck_ambient_cover_tint"
    )
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    colors = listOf(coverTint.copy(alpha = 0.14f), Color.Transparent)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        // 420.dp catches Galaxy Note 10 (360dp–411dp logical width) cleanly
        val isCompactWidth = maxWidth < 420.dp
        val isCompactHeight = maxHeight < 660.dp
        val isWideLandscape = maxWidth >= 600.dp && maxHeight < 540.dp

        if (isWideLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.44f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DeckHeaderBar(
                        telemetryFlow = telemetryFlow,
                        isPlaying = isPlaying,
                        trackIndex = trackIndex,
                        totalTracks = totalTracks,
                        accentColor = accentColor,
                        compactWidth = true,
                        onOpenSettings = onOpenSettings
                    )
                    DeckHudUtilityStrip(
                        hasTrack = currentTrack != null,
                        hasLyrics = hasLyrics,
                        loopPointAMs = loopPointAMs,
                        loopPointBMs = loopPointBMs,
                        hasBookmarks = trackBookmarkPositionsMs.isNotEmpty(),
                        sleepTimerRemainingMsFlow = sleepTimerRemainingMsFlow,
                        sleepTimerEndOfTrack = sleepTimerEndOfTrack,
                        compactHeight = true,
                        onOpenScope = onOpenScope,
                        onOpenLyrics = onOpenLyrics,
                        onEditTags = { currentTrack?.let(onEditCurrentTrackTags) },
                        onSharePoster = { currentTrack?.let(onShareCurrentTrackPoster) },
                        onOpenDetails = { currentTrack?.let(onOpenTrackDetails) },
                        onCycleAbLoop = onCycleAbLoop,
                        onClearAbLoop = onClearAbLoop,
                        onOpenAbBookmarks = onOpenAbBookmarks,
                        onOpenCarHud = onOpenCarHud,
                        onOpenDeskStandBy = onOpenDeskStandBy,
                        onOpenStats = onOpenStats,
                        onOpenSleepTimer = onOpenSleepTimer
                    )
                    DeckArtworkArea(
                        currentTrack = currentTrack,
                        trackIndex = trackIndex,
                        trackChangeDirection = trackChangeDirection,
                        isPlaying = isPlaying,
                        telemetryFlow = telemetryFlow,
                        chronosActive = dspConfig.chronosActive,
                        playbackSpeed = dspConfig.playbackSpeed,
                        deckCassetteView = deckCassetteView,
                        onToggleCassetteView = onToggleCassetteView,
                        onStepFineVolume = onStepFineVolume,
                        hasStoragePermission = hasStoragePermission,
                        onNext = onNext,
                        onPrevious = onPrevious,
                        seekStepSeconds = seekStepSeconds,
                        onSeekBySeconds = onSeekBySeconds,
                        onRequestStoragePermission = onRequestStoragePermission,
                        onImportFiles = onImportFiles,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(0.56f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    DeckTitleAndFavoriteRow(
                        currentTrack = currentTrack,
                        chronosActive = dspConfig.chronosActive,
                        compact = true,
                        onToggleFavorite = onToggleFavorite
                    )
                    DeckFftPanel(
                        currentTrack = currentTrack,
                        telemetryFlow = telemetryFlow,
                        dspConfig = dspConfig,
                        isPlaying = isPlaying,
                        accentColor = accentColor,
                        compactWidth = false,
                        compactHeight = true,
                        onOpenDspCore = onOpenDspCore
                    )
                    DeckWaveformSection(
                        positionMsFlow = positionMsFlow,
                        durationMs = durationMs.takeIf { it > 0L } ?: (currentTrack?.durationMs ?: 1000L),
                        waveformPeaks = currentTrack?.waveformPeaks.orEmpty(),
                        chronosActive = dspConfig.chronosActive,
                        loopPointAMs = loopPointAMs,
                        loopPointBMs = loopPointBMs,
                        bookmarkPositionsMs = trackBookmarkPositionsMs,
                        onSeekTo = onSeekTo,
                        compact = true
                    )
                    DeckTransportRow(
                        isPlaying = isPlaying,
                        shuffleEnabled = shuffleEnabled,
                        repeatMode = repeatMode,
                        accentColor = accentColor,
                        telemetryFlow = telemetryFlow,
                        compact = true,
                        onToggleShuffle = onToggleShuffle,
                        onPrevious = onPrevious,
                        onPlayPause = onPlayPause,
                        onNext = onNext,
                        onCycleRepeat = onCycleRepeat
                    )
                    DeckQuickSwitchesRow(
                        dspConfig = dspConfig,
                        compactWidth = false,
                        compactHeight = true,
                        onOpenSpeedPicker = onOpenSpeedPicker,
                        onTogglePureDirect = onTogglePureDirect,
                        onOpenDspCore = onOpenDspCore
                    )
                }
            }
        } else {
            val spacing = if (isCompactHeight) 5.dp else 7.dp
            val horizontalPad = if (isCompactWidth) 10.dp else 14.dp
            val verticalPad = if (isCompactHeight) 4.dp else 7.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = horizontalPad, vertical = verticalPad),
                verticalArrangement = Arrangement.spacedBy(spacing)
            ) {
                // 1. Clean Tactical Header (Title + Codec/Route + Track Counter — zero crowding on Note 10)
                DeckHeaderBar(
                    telemetryFlow = telemetryFlow,
                    isPlaying = isPlaying,
                    trackIndex = trackIndex,
                    totalTracks = totalTracks,
                    accentColor = accentColor,
                    compactWidth = isCompactWidth,
                    onOpenSettings = onOpenSettings
                )

                // 2. Horizontally Scrollable Tactical HUD Utility Strip (zero crowding on Note 10)
                DeckHudUtilityStrip(
                    hasTrack = currentTrack != null,
                    hasLyrics = hasLyrics,
                    loopPointAMs = loopPointAMs,
                    loopPointBMs = loopPointBMs,
                    hasBookmarks = trackBookmarkPositionsMs.isNotEmpty(),
                    sleepTimerRemainingMsFlow = sleepTimerRemainingMsFlow,
                    sleepTimerEndOfTrack = sleepTimerEndOfTrack,
                    compactHeight = isCompactHeight,
                    onOpenScope = onOpenScope,
                    onOpenLyrics = onOpenLyrics,
                    onEditTags = { currentTrack?.let(onEditCurrentTrackTags) },
                    onSharePoster = { currentTrack?.let(onShareCurrentTrackPoster) },
                    onOpenDetails = { currentTrack?.let(onOpenTrackDetails) },
                    onCycleAbLoop = onCycleAbLoop,
                    onClearAbLoop = onClearAbLoop,
                    onOpenAbBookmarks = onOpenAbBookmarks,
                    onOpenCarHud = onOpenCarHud,
                    onOpenDeskStandBy = onOpenDeskStandBy,
                    onOpenStats = onOpenStats,
                    onOpenSleepTimer = onOpenSleepTimer
                )

                // 3. Flexible Center Artwork (exact square clamp prevents cutoffs across all aspect ratios)
                DeckArtworkArea(
                    currentTrack = currentTrack,
                    trackIndex = trackIndex,
                    trackChangeDirection = trackChangeDirection,
                    isPlaying = isPlaying,
                    telemetryFlow = telemetryFlow,
                    chronosActive = dspConfig.chronosActive,
                    playbackSpeed = dspConfig.playbackSpeed,
                    deckCassetteView = deckCassetteView,
                    onToggleCassetteView = onToggleCassetteView,
                    onStepFineVolume = onStepFineVolume,
                    hasStoragePermission = hasStoragePermission,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    seekStepSeconds = seekStepSeconds,
                    onSeekBySeconds = onSeekBySeconds,
                    onRequestStoragePermission = onRequestStoragePermission,
                    onImportFiles = onImportFiles,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )

                // 4. Track Title & Artist (Michroma + glitch + delayed marquee scrolling) + Pixel Heart Favorite
                DeckTitleAndFavoriteRow(
                    currentTrack = currentTrack,
                    chronosActive = dspConfig.chronosActive,
                    compact = isCompactHeight,
                    onToggleFavorite = onToggleFavorite
                )

                // 5. Compact Live 32-Band FFT + Dual Stereo VU Panel (isolated telemetry collector)
                DeckFftPanel(
                    currentTrack = currentTrack,
                    telemetryFlow = telemetryFlow,
                    dspConfig = dspConfig,
                    isPlaying = isPlaying,
                    accentColor = accentColor,
                    compactWidth = isCompactWidth,
                    compactHeight = isCompactHeight,
                    onOpenDspCore = onOpenDspCore
                )

                // 6. Clean Full-Width Interactive Waveform Scrubber (isolated position collector + A-B & bookmark markers)
                DeckWaveformSection(
                    positionMsFlow = positionMsFlow,
                    durationMs = durationMs.takeIf { it > 0L } ?: (currentTrack?.durationMs ?: 1000L),
                    waveformPeaks = currentTrack?.waveformPeaks.orEmpty(),
                    chronosActive = dspConfig.chronosActive,
                    loopPointAMs = loopPointAMs,
                    loopPointBMs = loopPointBMs,
                    bookmarkPositionsMs = trackBookmarkPositionsMs,
                    onSeekTo = onSeekTo,
                    compact = isCompactHeight
                )

                // 7. Mechanical Transport Deck Controls
                DeckTransportRow(
                    isPlaying = isPlaying,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    accentColor = accentColor,
                    telemetryFlow = telemetryFlow,
                    compact = isCompactHeight,
                    onToggleShuffle = onToggleShuffle,
                    onPrevious = onPrevious,
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    onCycleRepeat = onCycleRepeat
                )

                // 8. Hardware Quick Switches (responsive single-line Minecraft Pixel labels)
                DeckQuickSwitchesRow(
                    dspConfig = dspConfig,
                    compactWidth = isCompactWidth,
                    compactHeight = isCompactHeight,
                    onOpenSpeedPicker = onOpenSpeedPicker,
                    onTogglePureDirect = onTogglePureDirect,
                    onOpenDspCore = onOpenDspCore
                )
            }
        }
    }
}

@Composable
private fun DeckHeaderBar(
    telemetryFlow: StateFlow<AudioTelemetry>,
    isPlaying: Boolean,
    trackIndex: Int,
    totalTracks: Int,
    accentColor: Color,
    compactWidth: Boolean,
    onOpenSettings: () -> Unit
) {
    // Keep LED pulse as State<Float> applied strictly in GPU graphicsLayer (0 recompositions/sec!)
    val ledAlphaState = if (isPlaying) {
        val infinite = rememberInfiniteTransition(label = "deck_live_led")
        infinite.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
            label = "deck_led_alpha"
        )
    } else {
        null
    }

    val counterLabel = if (totalTracks > 0 && trackIndex >= 0) {
        String.format(Locale.US, "%02d/%02d", trackIndex + 1, totalTracks)
    } else {
        "IDLE"
    }
    val pillShape = remember { CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WalkmanInteractiveBrandBlock(
            telemetryFlow = telemetryFlow,
            isPlaying = isPlaying,
            compactWidth = compactWidth,
            modifier = Modifier.weight(1f)
        )

        Row(
            modifier = Modifier
                .height(32.dp)
                .clip(pillShape)
                .background(PanelElevated)
                .border(1.dp, if (isPlaying) accentColor.copy(alpha = 0.78f) else SteelBorder, pillShape)
                .padding(horizontal = 9.dp)
                .testTag("deck_track_counter"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .graphicsLayer {
                        alpha = if (isPlaying) (ledAlphaState?.value ?: 1f).coerceIn(0f, 1f) else 0.45f
                    }
                    .clip(CircleShape)
                    .background(if (isPlaying) accentColor else MutedSteel)
            )
            Text(
                text = counterLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
                color = if (isPlaying) BoneWhite else MutedSteel,
                maxLines = 1,
                softWrap = false
            )
        }

        com.example.ui.components.CyberSettingsButton(
            onClick = onOpenSettings,
            accentColor = CyberYellow,
            keycapSize = 36.dp,
            iconSize = 19.dp,
            cutSize = 7.dp,
            testTag = "deck_open_settings_button"
        )
    }
}

@Composable
private fun WalkmanInteractiveBrandBlock(
    telemetryFlow: StateFlow<AudioTelemetry>,
    isPlaying: Boolean,
    compactWidth: Boolean,
    modifier: Modifier = Modifier
) {
    val haptics = rememberCyberHaptics()
    val isIdroidBrand = com.example.ui.theme.NeoThemeState.isIdroidMode
    val taglines = remember(isIdroidBrand) {
        if (isIdroidBrand) {
            listOf(
                "iDROID // AUDIO LOG",
                "MOTHER BASE SIGNAL CORE",
                "ZERO-CLIP HOLOGRAM PATH",
                "32-BIT FLOAT TELEMETRY"
            )
        } else {
            listOf(
                "WALKMAN // 64B FLOAT DSP",
                "HI-RES TAPE ENGINE",
                "ZERO-CLIP ANALOG PATH",
                "FCGRE SIGNAL CORE"
            )
        }
    }
    var tapCount by remember { mutableIntStateOf(0) }
    var glitchShift by remember { mutableFloatStateOf(0f) }
    var showTaglineOverride by remember { mutableIntStateOf(0) }

    LaunchedEffect(tapCount) {
        if (tapCount > 0) {
            showTaglineOverride = tapCount
            glitchShift = 4.5f
            delay(50)
            glitchShift = -3.2f
            delay(42)
            glitchShift = 1.8f
            delay(40)
            glitchShift = 0f
            delay(2100)
            if (showTaglineOverride == tapCount) {
                showTaglineOverride = 0
            }
        }
    }

    val tracePhaseState = if (isPlaying) {
        val infinite = rememberInfiniteTransition(label = "walkman_brand_trace")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "walkman_signal_dot"
        )
    } else {
        null
    }

    val brandStyle = MaterialTheme.typography.headlineMedium.copy(
        fontFamily = ArcadePixelFontFamily,
        fontSize = if (compactWidth) 14.5.sp else 16.5.sp,
        letterSpacing = if (compactWidth) 1.6.sp else 2.2.sp
    )

    Column(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    haptics.heavyToggle()
                    tapCount++
                }
            )
            .testTag("deck_walkman_brand_interactive"),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(contentAlignment = Alignment.CenterStart) {
            val shiftPx = glitchShift.roundToInt()
            val brandLabel = if (isIdroidBrand) "iDROID" else "WALKMAN"
            Text(
                text = brandLabel,
                style = brandStyle,
                color = NeonCyan.copy(alpha = if (isIdroidBrand) 0.44f else 0.56f),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.offset { IntOffset(-2 - shiftPx, 0) }
            )
            if (!isIdroidBrand) {
                Text(
                    text = brandLabel,
                    style = brandStyle,
                    color = KatanaCrimson.copy(alpha = 0.60f),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.offset { IntOffset(2 + shiftPx, 0) }
                )
            }
            Text(
                text = brandLabel,
                style = brandStyle,
                color = CyberYellow,
                maxLines = 1,
                softWrap = false
            )
        }

        // Subtle animated PCB signal rail under WALKMAN monogram (0 recompositions/sec)
        Canvas(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .height(3.dp)
        ) {
            val y = size.height * 0.5f
            drawLine(
                color = SteelBorder.copy(alpha = 0.55f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx()
            )
            val phase = tracePhaseState?.value ?: 0.15f
            val dotX = phase * size.width
            drawCircle(
                color = if (tapCount % 2 == 0) CyberYellow else NeonCyan,
                radius = 1.8.dp.toPx(),
                center = Offset(dotX, y)
            )
        }

        if (showTaglineOverride > 0) {
            Text(
                text = taglines[(showTaglineOverride - 1) % taglines.size],
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = if (compactWidth) 9.5.sp else 10.5.sp
                ),
                color = NeonCyan,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            DeckHeaderCodecSubtitle(
                telemetryFlow = telemetryFlow,
                compactWidth = compactWidth
            )
        }
    }
}

@Composable
private fun DeckHeaderCodecSubtitle(
    telemetryFlow: StateFlow<AudioTelemetry>,
    compactWidth: Boolean
) {
    val telemetry by telemetryFlow.collectAsStateWithLifecycle()
    val btBattery by AudioEngineBus.bluetoothBatteryPercent.collectAsStateWithLifecycle()
    val rateKhz = String.format(Locale.US, "%.1f", telemetry.activeSampleRateHz / 1000.0)
    val btSuffix = if (btBattery != null && !telemetry.outputDeviceLabel.contains("%")) {
        " // $btBattery%"
    } else ""
    val isIdroidSubtitle = com.example.ui.theme.NeoThemeState.isIdroidMode
    val isClipping = telemetry.peakClipLeft || telemetry.peakClipRight
    val subtitleText = if (isIdroidSubtitle) {
        val statusPrefix = if (isClipping) "CLIP // " else "SIGNAL // "
        "$statusPrefix${telemetry.activeCodec} ${rateKhz}KHZ // ${telemetry.outputDeviceLabel}$btSuffix"
    } else {
        "${telemetry.activeCodec} // ${rateKhz}KHZ // ${telemetry.outputDeviceLabel}$btSuffix"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        CyberMarqueeText(
            text = subtitleText,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = if (compactWidth) 9.5.sp else 10.5.sp
            ),
            color = if (isIdroidSubtitle && isClipping) KatanaCrimson else MutedSteel
        )
        if (AudioEngineBus.usbDacDirectRateEnabled && AudioEngineBus.supportedUsbDacRates.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .background(NeonCyan.copy(alpha = 0.16f), CutCornerShape(3.dp))
                    .border(0.75.dp, NeonCyan.copy(alpha = 0.72f), CutCornerShape(3.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
                    .testTag("deck_usb_bitperfect_badge")
            ) {
                Text(
                    text = stringResource(R.string.deck_usb_bit),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                    color = NeonCyan,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        val activeRg = AudioEngineBus.activeTrackReplayGainDb
        if (activeRg != null) {
            val rgText = String.format(Locale.US, "RG %+.1f", activeRg)
            Box(
                modifier = Modifier
                    .background(CyberYellow.copy(alpha = 0.14f), CutCornerShape(3.dp))
                    .border(0.75.dp, CyberYellow.copy(alpha = 0.65f), CutCornerShape(3.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
                    .testTag("deck_replaygain_badge")
            ) {
                Text(
                    text = rgText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                    color = CyberYellow,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        if (btBattery != null) {
            val batColor = when {
                btBattery!! <= 20 -> KatanaCrimson
                btBattery!! <= 45 -> PhosphorAmber
                else -> SignalGreen
            }
            Box(
                modifier = Modifier
                    .background(batColor.copy(alpha = 0.16f), CutCornerShape(3.dp))
                    .border(0.75.dp, batColor.copy(alpha = 0.7f), CutCornerShape(3.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
                    .testTag("deck_bt_battery_badge")
            ) {
                Text(
                    text = "BT ${btBattery}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                    color = batColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun DeckHudUtilityStrip(
    hasTrack: Boolean,
    hasLyrics: Boolean,
    loopPointAMs: Long?,
    loopPointBMs: Long?,
    hasBookmarks: Boolean,
    sleepTimerRemainingMsFlow: StateFlow<Long?>,
    sleepTimerEndOfTrack: Boolean = false,
    compactHeight: Boolean,
    onOpenScope: () -> Unit,
    onOpenLyrics: () -> Unit,
    onEditTags: () -> Unit,
    onSharePoster: () -> Unit = {},
    onOpenDetails: () -> Unit = {},
    onCycleAbLoop: () -> Unit,
    onClearAbLoop: () -> Unit,
    onOpenAbBookmarks: () -> Unit,
    onOpenCarHud: () -> Unit,
    onOpenDeskStandBy: () -> Unit = {},
    onOpenStats: () -> Unit,
    onOpenSleepTimer: () -> Unit
) {
    val sleepTimerRemainingMs by sleepTimerRemainingMsFlow.collectAsStateWithLifecycle()
    val sleepActive = sleepTimerRemainingMs != null || sleepTimerEndOfTrack
    val sleepEndTrkLabel = stringResource(R.string.deck_end_trk)
    val sleepIdleLabel = stringResource(R.string.deck_sleep)
    val sleepLabel = when {
        sleepTimerEndOfTrack -> sleepEndTrkLabel
        sleepTimerRemainingMs != null -> {
            val totalSec = ((sleepTimerRemainingMs ?: 0L) / 1000L).coerceAtLeast(0L)
            String.format(Locale.US, "%02d:%02d", totalSec / 60L, totalSec % 60L)
        }
        else -> sleepIdleLabel
    }
    val stripHeight = if (compactHeight) 28.dp else 31.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (hasTrack) {
            DeckHudUtilityChip(
                label = stringResource(R.string.deck_edit_tags),
                icon = WalkmanIcons.Edit,
                accentColor = CyberYellow,
                highlighted = false,
                height = stripHeight,
                testTag = "deck_edit_tags_button",
                onClick = onEditTags
            )
            DeckHudUtilityChip(
                label = stringResource(R.string.deck_share_poster),
                icon = WalkmanIcons.Share,
                accentColor = NeonCyan,
                highlighted = false,
                height = stripHeight,
                testTag = "deck_share_poster_button",
                onClick = onSharePoster
            )
            DeckHudUtilityChip(
                label = stringResource(R.string.deck_details),
                icon = WalkmanIcons.Info,
                accentColor = SignalGreen,
                highlighted = false,
                height = stripHeight,
                testTag = "deck_details_button",
                onClick = onOpenDetails
            )
        }
        DeckHudUtilityChip(
            label = stringResource(R.string.deck_scope),
            icon = WalkmanIcons.ShowChart,
            accentColor = NeonCyan,
            highlighted = false,
            height = stripHeight,
            testTag = "deck_open_scope_button",
            onClick = onOpenScope
        )
        DeckHudUtilityChip(
            label = stringResource(R.string.deck_lyrics),
            icon = WalkmanIcons.Lyrics,
            accentColor = if (hasLyrics) CyberYellow else MutedSteel,
            highlighted = hasLyrics,
            height = stripHeight,
            testTag = "deck_open_lyrics_button",
            onClick = onOpenLyrics
        )
        DeckHeaderAbLoopSection(
            loopPointAMs = loopPointAMs,
            loopPointBMs = loopPointBMs,
            hasBookmarks = hasBookmarks,
            height = stripHeight,
            onCycleAbLoop = onCycleAbLoop,
            onClearAbLoop = onClearAbLoop,
            onOpenAbBookmarks = onOpenAbBookmarks
        )
        DeckHudUtilityChip(
            label = stringResource(R.string.deck_car_hud),
            icon = WalkmanIcons.DirectionsCar,
            accentColor = CyberYellow,
            highlighted = false,
            height = stripHeight,
            testTag = "deck_car_hud_button",
            onClick = onOpenCarHud
        )
        DeckHudUtilityChip(
            label = stringResource(R.string.deck_desk),
            icon = WalkmanIcons.Schedule,
            accentColor = NeonCyan,
            highlighted = false,
            height = stripHeight,
            testTag = "deck_desk_standby_button",
            onClick = onOpenDeskStandBy
        )
        DeckHudUtilityChip(
            label = stringResource(R.string.deck_stats),
            icon = WalkmanIcons.BarChart,
            accentColor = NeonCyan,
            highlighted = false,
            height = stripHeight,
            testTag = "deck_stats_button",
            onClick = onOpenStats
        )
        DeckHudUtilityChip(
            label = sleepLabel,
            icon = WalkmanIcons.Bedtime,
            accentColor = if (sleepActive) KatanaCrimson else MutedSteel,
            highlighted = sleepActive,
            height = stripHeight,
            testTag = "deck_sleep_timer_button",
            onClick = onOpenSleepTimer
        )
    }
}

@Composable
private fun DeckHudUtilityChip(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    highlighted: Boolean,
    height: androidx.compose.ui.unit.Dp,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp)
    Row(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(if (highlighted) accentColor.copy(alpha = 0.16f) else PanelElevated)
            .border(
                width = 1.dp,
                color = if (highlighted) accentColor else accentColor.copy(alpha = 0.45f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accentColor,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = " $label",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = if (highlighted) accentColor else BoneWhite.copy(alpha = 0.85f),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Unified A-B Loop & Bookmarks header module:
 * - Left segment: instant one-tap A-B Loop toggle (A-B -> SET B -> A↔B) with inline clear icon
 * - Right segment: opens the full A-B Loop & Timestamped Bookmarks console
 */
@Composable
private fun DeckHeaderAbLoopSection(
    loopPointAMs: Long?,
    loopPointBMs: Long?,
    hasBookmarks: Boolean,
    height: androidx.compose.ui.unit.Dp,
    onCycleAbLoop: () -> Unit,
    onClearAbLoop: () -> Unit,
    onOpenAbBookmarks: () -> Unit
) {
    val shape = remember { CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp) }
    val abActive = loopPointAMs != null
    val abAccent = when {
        loopPointBMs != null -> SignalGreen
        loopPointAMs != null -> CyberYellow
        hasBookmarks -> SignalGreen
        else -> MutedSteel
    }
    val abLabel = when {
        loopPointAMs == null -> "A-B"
        loopPointBMs == null -> "SET B (${formatTimecode(loopPointAMs)})"
        else -> "${formatTimecode(loopPointAMs)}↔${formatTimecode(loopPointBMs)}"
    }
    val borderAccent = if (abActive || hasBookmarks) abAccent else abAccent.copy(alpha = 0.45f)

    Row(
        modifier = Modifier
            .height(height)
            .clip(shape)
            .background(if (abActive || hasBookmarks) abAccent.copy(alpha = 0.14f) else PanelElevated)
            .border(1.dp, borderAccent, shape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Quick one-tap A-B cycle inside its own header section
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .clickable(onClick = onCycleAbLoop)
                .padding(horizontal = 7.dp)
                .testTag("deck_quick_ab_loop_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = abLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = if (abActive) abAccent else BoneWhite.copy(alpha = 0.88f),
                maxLines = 1,
                softWrap = false
            )
            if (abActive) {
                Icon(
                    imageVector = WalkmanIcons.Close,
                    contentDescription = stringResource(R.string.cd_clear_ab_loop),
                    tint = abAccent,
                    modifier = Modifier
                        .size(13.dp)
                        .clickable(onClick = onClearAbLoop)
                        .testTag("deck_clear_ab_loop_button")
                )
            }
        }

        // Crisp vertical divider separating A-B quick toggle from Bookmarks drawer
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight(0.58f)
                .background(borderAccent.copy(alpha = 0.55f))
        )

        // Bookmarks & precision A-B dialog launcher
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .clickable(onClick = onOpenAbBookmarks)
                .padding(horizontal = 6.dp)
                .testTag("deck_ab_bookmarks_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = WalkmanIcons.Bookmark,
                contentDescription = stringResource(R.string.cd_ab_bookmarks),
                tint = if (hasBookmarks) SignalGreen else abAccent,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = stringResource(R.string.deck_bm_chip),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = if (hasBookmarks) SignalGreen else BoneWhite.copy(alpha = 0.85f),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun DeckArtworkArea(
    currentTrack: AudioTrack?,
    trackIndex: Int = -1,
    trackChangeDirection: Int,
    isPlaying: Boolean,
    telemetryFlow: StateFlow<AudioTelemetry>,
    chronosActive: Boolean,
    playbackSpeed: Float,
    deckCassetteView: Boolean,
    onToggleCassetteView: () -> Unit,
    onStepFineVolume: (Float) -> Unit,
    hasStoragePermission: Boolean,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    seekStepSeconds: Int,
    onSeekBySeconds: (Int) -> Unit,
    onRequestStoragePermission: () -> Unit,
    onImportFiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        if (currentTrack != null) {
            val artSize = minOf(maxWidth, maxHeight, 296.dp).coerceAtLeast(108.dp)
            Box(modifier = Modifier.size(artSize)) {
                DeckReactiveArtwork(
                    track = currentTrack,
                    direction = trackChangeDirection,
                    isPlaying = isPlaying,
                    telemetryFlow = telemetryFlow,
                    chronosActive = chronosActive,
                    playbackSpeed = playbackSpeed,
                    deckCassetteView = deckCassetteView,
                    onToggleCassetteView = onToggleCassetteView,
                    onStepFineVolume = onStepFineVolume,
                    onSwipeNext = onNext,
                    onSwipePrevious = onPrevious,
                    seekStepSeconds = seekStepSeconds,
                    onDoubleTapSeek = onSeekBySeconds,
                    modifier = Modifier.fillMaxSize()
                )
                if (com.example.ui.theme.NeoThemeState.isIdroidMode) {
                    val tapeNum = if (trackIndex >= 0) (trackIndex + 1).coerceAtMost(99) else 1
                    val tapeShape = CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .clip(tapeShape)
                            .background(VoidBlack.copy(alpha = 0.78f))
                            .border(1.dp, CyberYellow.copy(alpha = 0.85f), tapeShape)
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                            .testTag("idroid_deck_tape_badge")
                    ) {
                        Text(
                            text = String.format(Locale.US, "TAPE %02d", tapeNum),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.sp),
                            color = NeonCyan,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        } else {
            CyberPanel(
                modifier = Modifier.fillMaxWidth(),
                borderColor = CyberYellow.copy(alpha = 0.7f),
                glowAccent = KatanaCrimson,
                pulseBorder = true
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(
                            if (hasStoragePermission) R.string.deck_empty_title_perm
                            else R.string.deck_empty_title_locked
                        ),
                        style = MaterialTheme.typography.headlineMedium,
                        color = CyberYellow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (hasStoragePermission) {
                            "Add MP3, FLAC, or WAV files to internal storage or import manually."
                        } else {
                            "Grant internal audio permission to load your music library."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSteel,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CyberTacticalButton(
                            onClick = onRequestStoragePermission,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            containerColor = CyberYellow,
                            borderColor = BoneWhite,
                            testTag = "deck_grant_storage_button"
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 6.dp)
                            ) {
                                Icon(
                                    imageVector = WalkmanIcons.Refresh,
                                    contentDescription = null,
                                    tint = VoidBlack,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = stringResource(
                                        if (hasStoragePermission) R.string.deck_rescan else R.string.deck_grant
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = VoidBlack,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        CyberTacticalButton(
                            onClick = onImportFiles,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            containerColor = PanelElevated,
                            borderColor = NeonCyan,
                            testTag = "deck_import_flac_button"
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 6.dp)
                            ) {
                                Icon(
                                    imageVector = WalkmanIcons.AudioFile,
                                    contentDescription = null,
                                    tint = NeonCyan,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = stringResource(R.string.deck_import),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NeonCyan,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeckReactiveArtwork(
    track: AudioTrack,
    direction: Int,
    isPlaying: Boolean,
    @Suppress("UNUSED_PARAMETER") telemetryFlow: StateFlow<AudioTelemetry>,
    chronosActive: Boolean,
    playbackSpeed: Float,
    deckCassetteView: Boolean,
    onToggleCassetteView: () -> Unit,
    onStepFineVolume: (Float) -> Unit,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit,
    seekStepSeconds: Int,
    onDoubleTapSeek: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    // HoloCassetteArtwork reads AudioEngineBus.liveBassEnergy directly at VSync in GPU DrawScope (0 recompositions!)
    HoloCassetteArtwork(
        track = track,
        direction = direction,
        isPlaying = isPlaying,
        bassEnergy = 0f,
        chronosActive = chronosActive,
        playbackSpeed = playbackSpeed,
        showCassetteView = deckCassetteView,
        onToggleCassetteView = onToggleCassetteView,
        onSwipeNext = onSwipeNext,
        onSwipePrevious = onSwipePrevious,
        seekStepSeconds = seekStepSeconds,
        onDoubleTapSeek = onDoubleTapSeek,
        onStepFineVolume = onStepFineVolume,
        modifier = modifier
    )
}

@Composable
private fun DeckTitleAndFavoriteRow(
    currentTrack: AudioTrack?,
    chronosActive: Boolean,
    compact: Boolean,
    onToggleFavorite: (String) -> Unit
) {
    val subtitleText = if (currentTrack != null) {
        buildList {
            add(currentTrack.artist)
            add(currentTrack.album)
            if (currentTrack.genre.isNotBlank()) add(currentTrack.genre.uppercase())
            if (currentTrack.year.isNotBlank()) add(currentTrack.year)
        }.joinToString("  //  ")
    } else {
        "LOAD TRACKS FROM INTERNAL STORAGE"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            CyberGlitchText(
                text = currentTrack?.title?.uppercase() ?: "STANDBY // EMPTY DECK",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = if (compact) 14.5.sp else 16.sp
                ),
                color = BoneWhite,
                chronosActive = chronosActive,
                maxLines = 1,
                enableMarquee = true
            )
            CyberMarqueeText(
                text = subtitleText,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = if (compact) 10.sp else 11.sp
                ),
                color = MutedSteel
            )
        }

        if (currentTrack != null) {
            CyberPixelHeartButton(
                isFavorite = currentTrack.isFavorite,
                onClick = { onToggleFavorite(currentTrack.id) },
                heartSize = 24.dp,
                touchSize = 48.dp,
                testTag = "deck_favorite_button"
            )
        }
    }
}

@Composable
private fun DeckFftPanel(
    currentTrack: AudioTrack? = null,
    telemetryFlow: StateFlow<AudioTelemetry>,
    dspConfig: DspConfig,
    isPlaying: Boolean,
    accentColor: Color,
    compactWidth: Boolean,
    compactHeight: Boolean,
    onOpenDspCore: () -> Unit
) {
    val haptics = rememberCyberHaptics()
    // Only observe processingPath & visualizerStyle & codec/route changes so DeckFftPanel NEVER recomposes on 60-120fps FFT/VU ticks!
    val signalSnapshot by remember(telemetryFlow, currentTrack, dspConfig) {
        telemetryFlow.map { t ->
            com.example.audio.SignalPathFormatter.format(currentTrack, t, dspConfig)
        }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(
        initialValue = com.example.audio.SignalPathFormatter.format(currentTrack, telemetryFlow.value, dspConfig)
    )
    val processingPath by remember(telemetryFlow) {
        telemetryFlow.map { it.processingPath }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = telemetryFlow.value.processingPath)
    val vizStyle by AudioEngineBus.visualizerStyle.collectAsStateWithLifecycle()
    val dolbyState by AudioEngineBus.dolbySpatialState.collectAsStateWithLifecycle()

    CyberPanel(
        modifier = Modifier.fillMaxWidth(),
        borderColor = accentColor.copy(alpha = 0.58f),
        glowAccent = accentColor,
        pulseBorder = isPlaying,
        cutSize = 8.dp
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (compactWidth) 8.dp else 10.dp,
                vertical = if (compactHeight) 5.dp else 7.dp
            ),
            verticalArrangement = Arrangement.spacedBy(if (compactHeight) 4.dp else 5.dp)
        ) {
            val activePresetName = DspConfig.PRESETS
                .firstOrNull { it.id == dspConfig.eqPresetId }
                ?.name
                ?: if (dspConfig.eqPresetId == "custom") "CUSTOM" else null
            val customSpeedActive = kotlin.math.abs(dspConfig.playbackSpeed - 1.0f) > 0.01f
            val pureDirectBadge = stringResource(R.string.deck_pure_direct_badge)
            val engineStatusLabel = when {
                dspConfig.pureDirectBypass -> pureDirectBadge
                customSpeedActive -> String.format(Locale.US, "SPEED %.2fX", dspConfig.playbackSpeed)
                !compactWidth && dspConfig.eqEnabled && activePresetName != null -> "DSP // $activePresetName"
                else -> processingPath
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Visualizer Style Switcher Pill (LED / BARS / WAVE / MIRROR)
                Box(
                    modifier = Modifier
                        .clip(CutCornerShape(3.dp))
                        .background(NeonCyan.copy(alpha = 0.14f))
                        .border(0.8.dp, NeonCyan.copy(alpha = 0.65f), CutCornerShape(3.dp))
                        .clickable {
                            haptics.tick()
                            AudioEngineBus.cycleVisualizerStyle()
                        }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("deck_viz_style_chip")
                ) {
                    Text(
                        text = "VIZ // ${vizStyle.shortLabel}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compactWidth) 8.5.sp else 9.sp),
                        color = NeonCyan,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                if (dolbyState.isActiveForPlayback) {
                    Box(
                        modifier = Modifier
                            .clip(CutCornerShape(3.dp))
                            .background(accentColor.copy(alpha = 0.16f))
                            .border(0.8.dp, accentColor.copy(alpha = 0.65f), CutCornerShape(3.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                            .testTag("deck_atmos_active_badge")
                    ) {
                        Text(
                            text = if (dolbyState.hasDolbyAtmosEngine) "ATMOS" else "SPATIAL",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compactWidth) 8.sp else 8.5.sp),
                            color = accentColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                Text(
                    text = engineStatusLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compactWidth) 8.5.sp else 9.5.sp),
                    color = accentColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clickable { onOpenDspCore() }
                        .testTag("deck_dsp_path_label")
                )
            }

            // Concise Signal-Path Telemetry Readout (SRC -> DSP -> OUT)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = signalSnapshot.formatLine(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (compactWidth) 8.sp else 8.8.sp
                    ),
                    color = if (signalSnapshot.isBitExact) NeonCyan else MutedSteel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenDspCore() }
                        .testTag("deck_signal_path_hud")
                )
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(verticalArrangement = Arrangement.spacedBy(if (compactHeight) 4.dp else 5.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                haptics.tick()
                                AudioEngineBus.cycleVisualizerStyle()
                            }
                            .testTag("deck_visualizer_canvas")
                    ) {
                        PixelLedSpectrumVisualizer(
                            bands = emptyList(),
                            peaks = emptyList(),
                            chronosActive = dspConfig.chronosActive,
                            barHeight = if (compactHeight) 36.dp else 48.dp,
                            isPlaying = isPlaying,
                            useLiveBus = true,
                            style = vizStyle
                        )
                    }

                    DualStereoVuBar(
                        vuLeft = 0f,
                        vuRight = 0f,
                        clipLeft = false,
                        clipRight = false,
                        isPlaying = isPlaying,
                        useLiveBus = true
                    )
                }
            }
        }
    }
}

@Composable
private fun DeckWaveformSection(
    positionMsFlow: StateFlow<Long>,
    durationMs: Long,
    waveformPeaks: List<Float>,
    chronosActive: Boolean,
    loopPointAMs: Long?,
    loopPointBMs: Long?,
    bookmarkPositionsMs: List<Long>,
    onSeekTo: (Long) -> Unit,
    compact: Boolean
) {
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        TacticalWaveformScrubber(
            positionMs = positionMs,
            durationMs = durationMs,
            waveformPeaks = waveformPeaks,
            chronosActive = chronosActive,
            loopPointAMs = loopPointAMs,
            loopPointBMs = loopPointBMs,
            bookmarkPositionsMs = bookmarkPositionsMs,
            onSeekToMs = onSeekTo,
            compact = compact
        )
    }
}

@Composable
private fun DeckTransportRow(
    isPlaying: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    accentColor: Color,
    telemetryFlow: StateFlow<AudioTelemetry>,
    compact: Boolean,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit
) {
    val haptics = rememberCyberHaptics()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = {
                haptics.heavyToggle()
                onToggleShuffle()
            },
            modifier = Modifier
                .size(48.dp)
                .testTag("transport_shuffle_button")
        ) {
            Icon(
                imageVector = WalkmanIcons.Shuffle,
                contentDescription = stringResource(R.string.cd_shuffle),
                tint = if (shuffleEnabled) NeonCyan else MutedSteel
            )
        }

        CyberTransportSkipButton(
            direction = -1,
            icon = WalkmanIcons.SkipPrevious,
            contentDescriptionText = stringResource(R.string.cd_previous),
            accentColor = accentColor,
            onClick = onPrevious,
            modifier = Modifier.size(if (compact) 48.dp else 50.dp),
            testTag = "transport_prev_button"
        )

        DeckPlayPauseButton(
            isPlaying = isPlaying,
            accentColor = accentColor,
            telemetryFlow = telemetryFlow,
            compact = compact,
            onPlayPause = {
                haptics.transportSnap()
                onPlayPause()
            }
        )

        CyberTransportSkipButton(
            direction = 1,
            icon = WalkmanIcons.SkipNext,
            contentDescriptionText = stringResource(R.string.cd_next),
            accentColor = accentColor,
            onClick = onNext,
            modifier = Modifier.size(if (compact) 48.dp else 50.dp),
            testTag = "transport_next_button"
        )

        IconButton(
            onClick = {
                haptics.heavyToggle()
                onCycleRepeat()
            },
            modifier = Modifier
                .size(48.dp)
                .testTag("transport_repeat_button")
        ) {
            val repeatIcon = if (repeatMode == Player.REPEAT_MODE_ONE) {
                WalkmanIcons.RepeatOne
            } else {
                WalkmanIcons.Repeat
            }
            Icon(
                imageVector = repeatIcon,
                contentDescription = stringResource(R.string.cd_repeat),
                tint = if (repeatMode != Player.REPEAT_MODE_OFF) CyberYellow else MutedSteel
            )
        }
    }
}

@Composable
private fun DeckPlayPauseButton(
    isPlaying: Boolean,
    accentColor: Color,
    @Suppress("UNUSED_PARAMETER") telemetryFlow: StateFlow<AudioTelemetry>,
    compact: Boolean,
    onPlayPause: () -> Unit
) {
    CyberAnimatedPlayPauseButton(
        isPlaying = isPlaying,
        accentColor = accentColor,
        readBassEnergy = { AudioEngineBus.liveBassEnergy },
        contentDescriptionText = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play),
        compact = compact,
        onClick = onPlayPause,
        testTag = "transport_play_pause_button"
    )
}

@Composable
private fun DeckQuickSwitchesRow(
    dspConfig: DspConfig,
    compactWidth: Boolean,
    compactHeight: Boolean,
    onOpenSpeedPicker: () -> Unit,
    onTogglePureDirect: () -> Unit,
    onOpenDspCore: () -> Unit
) {
    val haptics = rememberCyberHaptics()
    val btnHeight = if (compactHeight) 38.dp else 43.dp
    val labelSize = if (compactWidth) 10.sp else 11.5.sp
    val labelSpacing = if (compactWidth) 0.1.sp else 0.3.sp
    val iconSize = if (compactWidth) 14.dp else 15.dp
    val customSpeedActive = dspConfig.chronosActive || kotlin.math.abs(dspConfig.playbackSpeed - 1.0f) > 0.01f
    val customDspActive = !dspConfig.pureDirectBypass
    val eqEngineLit = customDspActive && (dspConfig.eqEnabled || dspConfig.parametricEnabled)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (compactWidth) 6.dp else 8.dp)
    ) {
        CyberTacticalButton(
            onClick = {
                haptics.heavyToggle()
                onOpenSpeedPicker()
            },
            modifier = Modifier
                .weight(1f)
                .height(btnHeight),
            containerColor = if (customSpeedActive) KatanaCrimson else PanelElevated,
            borderColor = if (customSpeedActive) BoneWhite else KatanaCrimson.copy(alpha = 0.6f),
            cutSize = 7.dp,
            pulseGlowColor = KatanaCrimson,
            pulseIntensity = if (customSpeedActive) 0.65f else 0f,
            enableDefaultHaptic = false,
            testTag = "deck_speed_button"
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                Icon(
                    imageVector = WalkmanIcons.Speed,
                    contentDescription = null,
                    tint = if (customSpeedActive) VoidBlack else KatanaCrimson,
                    modifier = Modifier.size(iconSize)
                )
                Text(
                    text = if (customSpeedActive) {
                        String.format(Locale.US, "%.2fX", dspConfig.playbackSpeed)
                    } else {
                        stringResource(R.string.deck_speed_label)
                    },
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = labelSize,
                        letterSpacing = labelSpacing
                    ),
                    color = if (customSpeedActive) VoidBlack else KatanaCrimson,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Visual Swap: resting neutral chassis in Custom DSP (default); glowing Cyan when Pure Direct is engaged
        val directActive = dspConfig.pureDirectBypass
        CyberTacticalButton(
            onClick = {
                haptics.heavyToggle()
                onTogglePureDirect()
            },
            modifier = Modifier
                .weight(1f)
                .height(btnHeight),
            containerColor = if (directActive) NeonCyan else PanelElevated,
            borderColor = if (directActive) BoneWhite else SteelBorder,
            cutSize = 7.dp,
            pulseGlowColor = NeonCyan,
            pulseIntensity = if (directActive) 0.60f else 0f,
            enableDefaultHaptic = false,
            testTag = "deck_direct_button"
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                Icon(
                    imageVector = WalkmanIcons.GraphicEq,
                    contentDescription = null,
                    tint = if (directActive) VoidBlack else BoneWhite,
                    modifier = Modifier.size(iconSize)
                )
                Text(
                    text = stringResource(
                        if (directActive) R.string.deck_mode_direct
                        else R.string.deck_mode_custom
                    ),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = labelSize,
                        letterSpacing = labelSpacing
                    ),
                    color = if (directActive) VoidBlack else BoneWhite,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        CyberTacticalButton(
            onClick = onOpenDspCore,
            modifier = Modifier
                .weight(1f)
                .height(btnHeight),
            containerColor = if (eqEngineLit) CyberYellow else PanelElevated,
            borderColor = if (eqEngineLit) BoneWhite else CyberYellow.copy(alpha = 0.65f),
            cutSize = 7.dp,
            testTag = "deck_open_dsp_button"
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                Icon(
                    imageVector = WalkmanIcons.Equalizer,
                    contentDescription = null,
                    tint = if (eqEngineLit) VoidBlack else CyberYellow,
                    modifier = Modifier.size(iconSize)
                )
                Text(
                    text = stringResource(R.string.deck_eq_10b),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = labelSize,
                        letterSpacing = labelSpacing
                    ),
                    color = if (eqEngineLit) VoidBlack else CyberYellow,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
