package com.example.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.shape.CutCornerShape
import com.example.ui.icons.WalkmanIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.AudioEngineBus
import com.example.model.AudioTrack
import com.example.ui.components.CyberAnimatedPlayPauseButton
import com.example.ui.components.CyberBadge
import com.example.ui.components.CyberMarqueeText
import com.example.ui.components.CyberTransportSkipButton
import com.example.ui.components.DualStereoVuBar
import com.example.ui.components.PixelLedSpectrumVisualizer
import com.example.ui.components.formatTimecode
import com.example.ui.theme.ArcadePixelFontFamily
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelSlate
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Full-Screen Desk / StandBy Tape Deck Mode.
 * Transforms the phone into a glowing retro Walkman bedside / desk clock & live dual-reel
 * cassette monitor in both portrait and landscape orientations, keeping the screen awake while open.
 */
@Composable
fun DeskStandByOverlay(
    track: AudioTrack?,
    isPlaying: Boolean,
    chronosActive: Boolean,
    playbackSpeed: Float,
    positionMsFlow: StateFlow<Long>,
    durationMs: Long,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onDismiss: () -> Unit
) {

    val context = LocalContext.current
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (isActive) {
            val now = System.currentTimeMillis()
            nowEpochMs = now
            val nextTickDelay = (1000L - (now % 1000L) + 16L).coerceIn(100L, 1016L)
            delay(nextTickDelay)
        }
    }

    var showControls by remember { mutableStateOf(true) }
    var oledDimEnabled by remember { mutableStateOf(true) }
    var pixelShiftEnabled by remember { mutableStateOf(true) }
    var shiftStep by remember { mutableIntStateOf(0) }

    // 9-point ±6dp OLED burn-in protection drift cycling every 45 seconds
    LaunchedEffect(pixelShiftEnabled) {
        if (!pixelShiftEnabled) {
            shiftStep = 0
            return@LaunchedEffect
        }
        while (isActive) {
            delay(45_000L)
            shiftStep = (shiftStep + 1) % 9
        }
    }

    val density = LocalDensity.current
    val shiftPx = with(density) { 6.dp.roundToPx() }
    val targetShift = remember(pixelShiftEnabled, shiftStep, shiftPx) {
        if (!pixelShiftEnabled) {
            IntOffset.Zero
        } else {
            val offsets = arrayOf(
                IntOffset(0, 0),
                IntOffset(shiftPx, 0),
                IntOffset(shiftPx, shiftPx),
                IntOffset(0, shiftPx),
                IntOffset(-shiftPx, shiftPx),
                IntOffset(-shiftPx, 0),
                IntOffset(-shiftPx, -shiftPx),
                IntOffset(0, -shiftPx),
                IntOffset(shiftPx, -shiftPx)
            )
            offsets[shiftStep % offsets.size]
        }
    }
    val animatedShift by animateIntOffsetAsState(
        targetValue = targetShift,
        animationSpec = tween(durationMillis = 1200),
        label = "oled_pixel_shift"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (!showControls && oledDimEnabled) 0.56f else 1f,
        animationSpec = tween(durationMillis = 600),
        label = "oled_idle_dim"
    )

    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.US) }
    val secFormatter = remember { SimpleDateFormat("ss", Locale.US) }
    val dateFormatter = remember { SimpleDateFormat("EEE // dd MMM yyyy", Locale.US) }

    val dateObj = remember(nowEpochMs) { Date(nowEpochMs) }
    val hhmm = timeFormatter.format(dateObj)
    val secStr = secFormatter.format(dateObj)
    val dateStr = dateFormatter.format(dateObj).uppercase(Locale.US)

    val accent = if (chronosActive) KatanaCrimson else CyberYellow
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()
    val safeDuration = (if (durationMs > 0L) durationMs else track?.durationMs ?: 1L).coerceAtLeast(1L)
    val progress = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    val bgBrush = remember(VoidBlack, ChassisDark, accent) {
        Brush.radialGradient(
            colors = listOf(
                accent.copy(alpha = 0.14f),
                ChassisDark,
                VoidBlack
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .background(bgBrush)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { showControls = !showControls }
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("desk_standby_overlay")
    ) {
        if (com.example.ui.theme.NeoThemeState.isIdroidMode) {
            com.example.ui.components.IdroidHologramBackdrop(
                chronosActive = chronosActive,
                oledPureBlack = true,
                modifier = Modifier.alpha(if (!showControls && oledDimEnabled) 0.42f else 0.72f)
            )
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .offset { animatedShift }
                .alpha(contentAlpha)
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            val isLandscape = maxWidth > maxHeight

            if (isLandscape) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        DeskClockBlock(hhmm = hhmm, secStr = secStr, dateStr = dateStr, accent = accent, compact = true)
                        Spacer(modifier = Modifier.height(14.dp))
                        DeskTrackInfoBlock(track = track, positionMs = positionMs, durationMs = safeDuration, accent = accent)
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        DeskTapeCassetteDeck(
                            isPlaying = isPlaying,
                            playbackSpeed = playbackSpeed,
                            progress = progress,
                            accent = accent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                        )
                        DualStereoVuBar(
                            vuLeft = 0f,
                            vuRight = 0f,
                            clipLeft = false,
                            clipRight = false,
                            isPlaying = isPlaying,
                            useLiveBus = true
                        )
                        AnimatedVisibility(visible = showControls, enter = fadeIn(), exit = fadeOut()) {
                            DeskTransportBar(
                                isPlaying = isPlaying,
                                accent = accent,
                                onPrev = onSkipPrevious,
                                onPlayPause = onTogglePlayPause,
                                onNext = onSkipNext
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CyberBadge(
                                label = if (pixelShiftEnabled) "OLED SHIFT" else "SHIFT OFF",
                                accentColor = if (pixelShiftEnabled) NeonCyan else MutedSteel,
                                filled = pixelShiftEnabled,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { pixelShiftEnabled = !pixelShiftEnabled }
                                    .testTag("desk_standby_pixel_shift_toggle")
                            )
                            CyberBadge(
                                label = if (oledDimEnabled) "DIM" else "FULL",
                                accentColor = if (oledDimEnabled) accent else MutedSteel,
                                filled = oledDimEnabled,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { oledDimEnabled = !oledDimEnabled }
                                    .testTag("desk_standby_oled_dim_toggle")
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clickable(onClick = onDismiss)
                                .testTag("close_desk_standby_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CutCornerShape(6.dp))
                                    .background(PanelSlate)
                                    .border(1.dp, SteelBorder, CutCornerShape(6.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(WalkmanIcons.Close, contentDescription = stringResource(R.string.cd_exit_desk), tint = BoneWhite)
                            }
                        }
                    }

                    DeskClockBlock(hhmm = hhmm, secStr = secStr, dateStr = dateStr, accent = accent, compact = false)

                    DeskTapeCassetteDeck(
                        isPlaying = isPlaying,
                        playbackSpeed = playbackSpeed,
                        progress = progress,
                        accent = accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(185.dp)
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val deskVizStyle by AudioEngineBus.visualizerStyle.collectAsStateWithLifecycle()
                        PixelLedSpectrumVisualizer(
                            bands = emptyList(),
                            peaks = emptyList(),
                            chronosActive = chronosActive,
                            barHeight = 38.dp,
                            isPlaying = isPlaying,
                            useLiveBus = true,
                            style = deskVizStyle
                        )
                        DualStereoVuBar(
                            vuLeft = 0f,
                            vuRight = 0f,
                            clipLeft = false,
                            clipRight = false,
                            isPlaying = isPlaying,
                            useLiveBus = true
                        )
                    }

                    DeskTrackInfoBlock(track = track, positionMs = positionMs, durationMs = safeDuration, accent = accent)

                    AnimatedVisibility(visible = showControls, enter = fadeIn(), exit = fadeOut()) {
                        DeskTransportBar(
                            isPlaying = isPlaying,
                            accent = accent,
                            onPrev = onSkipPrevious,
                            onPlayPause = onTogglePlayPause,
                            onNext = onSkipNext
                        )
                    }
                }
            }

            if (isLandscape) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp)
                        .clickable(onClick = onDismiss)
                        .testTag("close_desk_standby_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CutCornerShape(6.dp))
                            .background(PanelSlate.copy(alpha = 0.85f))
                            .border(1.dp, SteelBorder, CutCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(WalkmanIcons.Close, contentDescription = stringResource(R.string.cd_exit_desk), tint = BoneWhite)
                    }
                }
            }
        }
    }
}

@Composable
private fun DeskClockBlock(
    hhmm: String,
    secStr: String,
    dateStr: String,
    accent: Color,
    compact: Boolean
) {
    val secBadgeShape = remember { CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp) }
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val availW = maxWidth.value.coerceAtLeast(240f)
        val mainFontSp = if (compact) {
            (availW * 0.132f).coerceIn(30f, 42f).sp
        } else {
            (availW * 0.128f).coerceIn(36f, 50f).sp
        }
        val secFontSp = (mainFontSp.value * 0.38f).coerceIn(14f, 19f).sp

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (com.example.ui.theme.NeoThemeState.isIdroidMode) {
                Text(
                    text = stringResource(R.string.idroid_standby_badge),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, letterSpacing = 1.6.sp),
                    color = NeonCyan.copy(alpha = 0.85f),
                    maxLines = 1,
                    softWrap = false
                )
            }
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                Text(
                    text = hhmm,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = ArcadePixelFontFamily,
                        fontSize = mainFontSp,
                        lineHeight = mainFontSp,
                        letterSpacing = 2.sp
                    ),
                    color = accent,
                    maxLines = 1,
                    softWrap = false
                )
                Box(
                    modifier = Modifier
                        .padding(bottom = if (compact) 4.dp else 6.dp)
                        .clip(secBadgeShape)
                        .background(PanelSlate.copy(alpha = 0.82f))
                        .border(1.dp, NeonCyan.copy(alpha = 0.65f), secBadgeShape)
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                        .testTag("desk_clock_seconds_badge"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = secStr,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = ArcadePixelFontFamily,
                            fontSize = secFontSp,
                            lineHeight = secFontSp,
                            letterSpacing = 1.sp
                        ),
                        color = NeonCyan,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Text(
                text = dateStr,
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.sp),
                color = MutedSteel,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun DeskTrackInfoBlock(
    track: AudioTrack?,
    positionMs: Long,
    durationMs: Long,
    accent: Color
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        CyberMarqueeText(
            text = track?.title?.uppercase() ?: "NO CASSETTE LOADED",
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp),
            color = BoneWhite
        )
        Text(
            text = track?.let { "${it.artist.uppercase()} // ${it.formatLabel}" } ?: "WALKMAN STANDBY",
            style = MaterialTheme.typography.labelMedium,
            color = NeonCyan,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${formatTimecode(positionMs)} / ${formatTimecode(durationMs)}",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
            color = accent,
            maxLines = 1
        )
    }
}

@Composable
private fun DeskTransportBar(
    isPlaying: Boolean,
    accent: Color,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CyberTransportSkipButton(
            direction = -1,
            icon = WalkmanIcons.SkipPrevious,
            contentDescriptionText = "Previous",
            accentColor = accent,
            onClick = onPrev,
            modifier = Modifier.size(52.dp),
            testTag = "desk_prev_button"
        )
        CyberAnimatedPlayPauseButton(
            isPlaying = isPlaying,
            accentColor = accent,
            readBassEnergy = { AudioEngineBus.liveBassEnergy },
            contentDescriptionText = if (isPlaying) "Pause" else "Play",
            compact = false,
            onClick = onPlayPause,
            testTag = "desk_play_pause_button"
        )
        CyberTransportSkipButton(
            direction = 1,
            icon = WalkmanIcons.SkipNext,
            contentDescriptionText = "Next",
            accentColor = accent,
            onClick = onNext,
            modifier = Modifier.size(52.dp),
            testTag = "desk_next_button"
        )
    }
}

/**
 * Pure GPU-animated Walkman Dual-Reel Cassette Mechanism Canvas (0 recompositions/sec).
 */
@Composable
private fun DeskTapeCassetteDeck(
    isPlaying: Boolean,
    playbackSpeed: Float,
    progress: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val reelAngleState = remember { mutableFloatStateOf(0f) }
    val safeSpeed = playbackSpeed.coerceIn(0.25f, 2.5f)

    LaunchedEffect(isPlaying, safeSpeed) {
        var lastNanos = 0L
        var vel = if (isPlaying) 0.5f else 1f
        while (isActive) {
            var keep = isPlaying
            withFrameNanos { now ->
                val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
                lastNanos = now
                val target = if (isPlaying) safeSpeed else 0f
                vel += (target - vel) * (1f - exp(-dt * 8f))
                if (vel > 0.008f) {
                    reelAngleState.floatValue = (reelAngleState.floatValue + dt * 150f * vel) % 360f
                    keep = true
                }
            }
            if (!keep) break
        }
    }

    val shape = remember { CutCornerShape(topEnd = 16.dp, bottomStart = 16.dp, topStart = 4.dp, bottomEnd = 4.dp) }
    Box(
        modifier = modifier
            .clip(shape)
            .background(PanelSlate.copy(alpha = 0.88f))
            .border(1.4.dp, accent.copy(alpha = 0.62f), shape)
            .padding(10.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val angleDeg = reelAngleState.floatValue
            val bass = AudioEngineBus.liveBassEnergy.coerceIn(0f, 1f)

            // Outer recessed window frame
            val winLeft = w * 0.08f
            val winTop = h * 0.14f
            val winW = w * 0.84f
            val winH = h * 0.62f
            drawRoundRect(
                color = VoidBlack.copy(alpha = 0.9f),
                topLeft = Offset(winLeft, winTop),
                size = Size(winW, winH),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
            )
            drawRoundRect(
                color = SteelBorder.copy(alpha = 0.75f),
                topLeft = Offset(winLeft, winTop),
                size = Size(winW, winH),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                style = Stroke(width = 1.4.dp.toPx())
            )

            // Dual cassette reels with dynamic tape pack radius reflecting playback progress!
            val leftCenter = Offset(w * 0.30f, winTop + winH * 0.5f)
            val rightCenter = Offset(w * 0.70f, winTop + winH * 0.5f)
            val hubR = (winH * 0.22f).coerceAtLeast(14f)
            val leftPackR = hubR + (winH * 0.24f) * (1f - progress * 0.72f)
            val rightPackR = hubR + (winH * 0.24f) * (0.28f + progress * 0.72f)

            // Magnetic tape ribbon connecting left & right packs
            drawLine(
                color = accent.copy(alpha = 0.45f + bass * 0.35f),
                start = Offset(leftCenter.x, leftCenter.y + leftPackR * 0.82f),
                end = Offset(rightCenter.x, rightCenter.y + rightPackR * 0.82f),
                strokeWidth = 2.dp.toPx()
            )
            drawLine(
                color = NeonCyan.copy(alpha = 0.32f),
                start = Offset(leftCenter.x, leftCenter.y - leftPackR * 0.72f),
                end = Offset(rightCenter.x, rightCenter.y - rightPackR * 0.72f),
                strokeWidth = 1.4.dp.toPx()
            )

            // Tape packs
            drawCircle(color = PanelElevated, radius = leftPackR, center = leftCenter)
            drawCircle(color = accent.copy(alpha = 0.35f), radius = leftPackR, center = leftCenter, style = Stroke(2.dp.toPx()))
            drawCircle(color = PanelElevated, radius = rightPackR, center = rightCenter)
            drawCircle(color = NeonCyan.copy(alpha = 0.35f), radius = rightPackR, center = rightCenter, style = Stroke(2.dp.toPx()))

            // Spinning 6-tooth hubs
            val centers = arrayOf(leftCenter, rightCenter)
            for (c in centers) {
                drawCircle(color = ChassisDark, radius = hubR, center = c)
                drawCircle(color = accent, radius = hubR, center = c, style = Stroke(2.dp.toPx()))
                for (tooth in 0 until 6) {
                    val rad = Math.toRadians((angleDeg + tooth * 60.0))
                    val ix = c.x + cos(rad).toFloat() * (hubR * 0.38f)
                    val iy = c.y + sin(rad).toFloat() * (hubR * 0.38f)
                    val ox = c.x + cos(rad).toFloat() * (hubR * 0.88f)
                    val oy = c.y + sin(rad).toFloat() * (hubR * 0.88f)
                    drawLine(
                        color = BoneWhite.copy(alpha = 0.9f),
                        start = Offset(ix, iy),
                        end = Offset(ox, oy),
                        strokeWidth = 2.2.dp.toPx()
                    )
                }
                drawCircle(color = VoidBlack, radius = hubR * 0.32f, center = c)
            }

            // Bottom progress track bar on cassette shell
            val barTop = h * 0.86f
            val barW = w * 0.84f
            drawRect(
                color = SteelBorder.copy(alpha = 0.45f),
                topLeft = Offset(winLeft, barTop),
                size = Size(barW, 4.dp.toPx())
            )
            drawRect(
                color = accent,
                topLeft = Offset(winLeft, barTop),
                size = Size(barW * progress, 4.dp.toPx())
            )
        }
    }
}
