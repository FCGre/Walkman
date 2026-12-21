package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.AudioEngineBus
import com.example.audio.EqResponseCurveMath
import com.example.audio.VisualizerStyle
import com.example.model.DspConfig
import com.example.model.ParametricBand
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.DimSteel
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelSlate
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun PixelLedSpectrumVisualizer(
    bands: List<Float>,
    peaks: List<Float>,
    chronosActive: Boolean,
    barHeight: Dp = 46.dp,
    isPlaying: Boolean = true,
    useLiveBus: Boolean = false,
    style: VisualizerStyle = VisualizerStyle.LED_MATRIX,
    modifier: Modifier = Modifier
) {
    val displayBands = remember { FloatArray(32) }
    val displayPeaks = remember { FloatArray(32) }
    val peakHoldTimer = remember { FloatArray(32) }
    val peakVelocity = remember { FloatArray(32) }
    val frameTick = remember { mutableLongStateOf(0L) }
    val wavePath = remember { Path() }
    val waveFillPath = remember { Path() }
    val isAudioStreaming by AudioEngineBus.audioStreamingFlow.collectAsStateWithLifecycle()
    val effectiveLive = isPlaying || isAudioStreaming

    LaunchedEffect(useLiveBus, effectiveLive) {
        if (!useLiveBus) return@LaunchedEffect
        var lastNanos = 0L
        while (isActive) {
            var anyActive = false
            var signalLive = false
            withFrameNanos { now ->
                val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
                lastNanos = now

                signalLive = effectiveLive || AudioEngineBus.isLiveSignalFresh()
                // Studio RTA ballistics: near-instant transient attack + smooth exponential release
                val attackAlpha = (1f - exp(-dt * 88f)).coerceIn(0.28f, 1f)
                val releaseAlpha = (1f - exp(-dt * 15.5f)).coerceIn(0.05f, 0.85f)
                val targets = AudioEngineBus.liveSpectrumTargets

                for (i in 0 until 32) {
                    val target = if (signalLive) targets[i].coerceIn(0f, 1f) else 0f
                    val cur = displayBands[i]
                    val next = if (target > cur) {
                        cur + (target - cur) * attackAlpha
                    } else {
                        cur + (target - cur) * releaseAlpha
                    }
                    val clamped = if (next < 0.002f) 0f else next
                    displayBands[i] = clamped

                    val curPeak = displayPeaks[i]
                    if (clamped >= curPeak) {
                        displayPeaks[i] = clamped
                        peakHoldTimer[i] = 0.22f
                        peakVelocity[i] = 0f
                    } else if (peakHoldTimer[i] > 0f) {
                        peakHoldTimer[i] = (peakHoldTimer[i] - dt).coerceAtLeast(0f)
                    } else {
                        // Gravity-accelerated peak-hold drop (mimics real hardware LED meters)
                        val vel = (peakVelocity[i] + dt * 2.1f).coerceAtMost(2.4f)
                        peakVelocity[i] = vel
                        val nextPeak = max(clamped, curPeak - dt * vel)
                        displayPeaks[i] = if (nextPeak < 0.003f) 0f else nextPeak
                    }

                    if (clamped > 0.002f || displayPeaks[i] > 0.003f) {
                        anyActive = true
                    }
                }
                frameTick.longValue = frameTick.longValue + 1L
            }
            if (!signalLive && !anyActive) break
        }
    }

    val themeCyan = NeonCyan
    val themeYellow = CyberYellow
    val themeCrimson = KatanaCrimson
    val themeBone = BoneWhite
    val themeBorder = SteelBorder

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
    ) {
        // Observable non-dead branch guarantees R8 release minifier preserves Snapshot state read
        val epoch = if (useLiveBus) frameTick.longValue else 0L
        if (useLiveBus && epoch < 0L) return@Canvas

        val count = if (useLiveBus) 32 else bands.size.coerceAtLeast(1)
        val showPeakHold = AudioEngineBus.visualizerPeakHold

        val lowColor = if (chronosActive) themeCrimson else themeCyan
        val midColor = if (chronosActive) themeCyan else themeYellow
        val highColor = if (chronosActive) themeBone else themeCrimson

        when (style) {
            VisualizerStyle.LED_MATRIX -> {
                val gapX = 1.6.dp.toPx()
                val barWidth = ((size.width - gapX * (count - 1)) / count).coerceAtLeast(2f)
                val segments = 14
                val gapY = 1.2.dp.toPx()
                val segHeight = ((size.height - gapY * (segments - 1)) / segments).coerceAtLeast(1.5f)
                val unlitColor = themeBorder.copy(alpha = 0.20f)

                for (i in 0 until count) {
                    val mag = if (useLiveBus) displayBands[i].coerceIn(0f, 1f) else bands.getOrElse(i) { 0f }.coerceIn(0f, 1f)
                    val peak = if (useLiveBus) displayPeaks[i].coerceIn(0f, 1f) else peaks.getOrElse(i) { 0f }.coerceIn(0f, 1f)

                    val x = i * (barWidth + gapX)
                    val exactLit = mag * segments
                    val fullLit = exactLit.toInt().coerceIn(0, segments)
                    val topFrac = (exactLit - fullLit).coerceIn(0f, 1f)
                    val peakSeg = (peak * (segments - 1)).roundToInt().coerceIn(0, segments - 1)

                    // Subtle ambient phosphor column bloom behind energetic bars
                    if (mag > 0.14f) {
                        val glowH = size.height * mag
                        drawRect(
                            color = (if (mag > 0.72f) highColor else midColor).copy(alpha = 0.08f * mag),
                            topLeft = Offset(x - 0.5f, size.height - glowH),
                            size = Size(barWidth + 1f, glowH)
                        )
                    }

                    for (s in 0 until segments) {
                        val y = size.height - (s + 1) * segHeight - s * gapY
                        val ratio = s.toFloat() / (segments - 1)
                        val segColor = when {
                            ratio > 0.74f -> highColor
                            ratio > 0.34f -> midColor
                            else -> lowColor
                        }
                        val isPeakCap = showPeakHold && peak > 0.035f && s == peakSeg

                        when {
                            isPeakCap -> {
                                drawRect(
                                    color = themeBone,
                                    topLeft = Offset(x, y),
                                    size = Size(barWidth, segHeight)
                                )
                            }
                            s < fullLit -> {
                                drawRect(
                                    color = segColor,
                                    topLeft = Offset(x, y),
                                    size = Size(barWidth, segHeight)
                                )
                            }
                            s == fullLit && topFrac > 0.05f -> {
                                drawRect(
                                    color = unlitColor,
                                    topLeft = Offset(x, y),
                                    size = Size(barWidth, segHeight)
                                )
                                drawRect(
                                    color = segColor.copy(alpha = (0.18f + topFrac * 0.82f).coerceIn(0f, 1f)),
                                    topLeft = Offset(x, y),
                                    size = Size(barWidth, segHeight)
                                )
                            }
                            else -> {
                                drawRect(
                                    color = unlitColor,
                                    topLeft = Offset(x, y),
                                    size = Size(barWidth, segHeight)
                                )
                            }
                        }
                    }
                }
            }

            VisualizerStyle.NEON_BARS -> {
                val gapX = 2.dp.toPx()
                val barWidth = ((size.width - gapX * (count - 1)) / count).coerceAtLeast(2.2f)
                val horizonY = size.height * 0.78f
                val reflMaxH = size.height - horizonY - 1.5.dp.toPx()
                val corner = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                val barBrush = Brush.verticalGradient(
                    0.0f to highColor,
                    0.35f to midColor,
                    1.0f to lowColor,
                    startY = 0f,
                    endY = horizonY
                )

                // Subtle horizon baseline
                drawLine(
                    color = lowColor.copy(alpha = 0.35f),
                    start = Offset(0f, horizonY),
                    end = Offset(size.width, horizonY),
                    strokeWidth = 1.dp.toPx()
                )

                for (i in 0 until count) {
                    val mag = if (useLiveBus) displayBands[i].coerceIn(0f, 1f) else bands.getOrElse(i) { 0f }.coerceIn(0f, 1f)
                    val peak = if (useLiveBus) displayPeaks[i].coerceIn(0f, 1f) else peaks.getOrElse(i) { 0f }.coerceIn(0f, 1f)
                    val x = i * (barWidth + gapX)

                    // Faint background track slot
                    drawRoundRect(
                        color = themeBorder.copy(alpha = 0.14f),
                        topLeft = Offset(x, 0f),
                        size = Size(barWidth, horizonY - 1f),
                        cornerRadius = corner
                    )

                    val h = (mag * (horizonY - 2f)).coerceAtLeast(if (mag > 0.01f) 2f else 0f)
                    if (h > 0f) {
                        val topY = horizonY - h
                        // Main gradient neon bar
                        drawRoundRect(
                            brush = barBrush,
                            topLeft = Offset(x, topY),
                            size = Size(barWidth, h),
                            cornerRadius = corner
                        )
                        // Bright luminous top cap
                        drawRect(
                            color = themeBone.copy(alpha = 0.85f),
                            topLeft = Offset(x, topY),
                            size = Size(barWidth, 1.8.dp.toPx().coerceAtMost(h))
                        )
                        // Subtle mirrored floor reflection
                        val reflH = (mag * reflMaxH).coerceAtLeast(1f)
                        drawRect(
                            color = lowColor.copy(alpha = 0.26f * mag),
                            topLeft = Offset(x, horizonY + 1.5.dp.toPx()),
                            size = Size(barWidth, reflH)
                        )
                    }

                    // Floating peak hold pin
                    if (showPeakHold && peak > 0.04f) {
                        val peakY = (horizonY - peak * (horizonY - 2f)).coerceIn(1f, horizonY - 2f)
                        drawRect(
                            color = themeBone,
                            topLeft = Offset(x, peakY - 1.5.dp.toPx()),
                            size = Size(barWidth, 1.8.dp.toPx())
                        )
                    }
                }
            }

            VisualizerStyle.SPECTRUM_WAVE -> {
                // Subtle calibration grid
                for (r in 1..3) {
                    val gy = size.height * (r / 4f)
                    drawLine(
                        color = themeBorder.copy(alpha = 0.18f),
                        start = Offset(0f, gy),
                        end = Offset(size.width, gy),
                        strokeWidth = 0.8.dp.toPx()
                    )
                }

                val stepX = size.width / (count - 1).coerceAtLeast(1)
                val padTop = 3.dp.toPx()
                val usableH = (size.height - padTop - 2.dp.toPx()).coerceAtLeast(4f)

                wavePath.reset()
                var prevX = 0f
                var prevY = size.height - 1.dp.toPx()
                for (i in 0 until count) {
                    val mag = if (useLiveBus) displayBands[i].coerceIn(0f, 1f) else bands.getOrElse(i) { 0f }.coerceIn(0f, 1f)
                    val x = i * stepX
                    val y = size.height - 1.dp.toPx() - mag * usableH
                    if (i == 0) {
                        wavePath.moveTo(x, y)
                    } else {
                        val midX = (prevX + x) * 0.5f
                        wavePath.cubicTo(midX, prevY, midX, y, x, y)
                    }
                    prevX = x
                    prevY = y
                }

                waveFillPath.reset()
                waveFillPath.addPath(wavePath)
                waveFillPath.lineTo(size.width, size.height)
                waveFillPath.lineTo(0f, size.height)
                waveFillPath.close()

                drawPath(
                    path = waveFillPath,
                    brush = Brush.verticalGradient(
                        0.0f to highColor.copy(alpha = 0.42f),
                        0.45f to midColor.copy(alpha = 0.28f),
                        1.0f to lowColor.copy(alpha = 0.04f)
                    )
                )
                // Soft outer neon bloom
                drawPath(
                    path = wavePath,
                    brush = Brush.horizontalGradient(listOf(lowColor, midColor, highColor)),
                    alpha = 0.34f,
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                // Crisp inner phosphor trace
                drawPath(
                    path = wavePath,
                    brush = Brush.horizontalGradient(listOf(lowColor, midColor, themeBone)),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Floating peak hold dots along the harmonic peaks
                if (showPeakHold) {
                    for (i in 0 until count step 2) {
                        val peak = if (useLiveBus) displayPeaks[i].coerceIn(0f, 1f) else peaks.getOrElse(i) { 0f }.coerceIn(0f, 1f)
                        if (peak > 0.08f) {
                            val px = i * stepX
                            val py = size.height - 1.dp.toPx() - peak * usableH
                            drawCircle(
                                color = themeBone.copy(alpha = 0.85f),
                                radius = 1.6.dp.toPx(),
                                center = Offset(px, py)
                            )
                        }
                    }
                }
            }

            VisualizerStyle.MIRROR_PULSE -> {
                val gapX = 1.8.dp.toPx()
                val barWidth = ((size.width - gapX * (count - 1)) / count).coerceAtLeast(2f)
                val midY = size.height * 0.5f
                val maxHalfH = (midY - 2.dp.toPx()).coerceAtLeast(2f)

                // Central glowing laser horizon
                drawLine(
                    color = lowColor.copy(alpha = 0.45f),
                    start = Offset(0f, midY),
                    end = Offset(size.width, midY),
                    strokeWidth = 1.dp.toPx()
                )

                for (i in 0 until count) {
                    val mag = if (useLiveBus) displayBands[i].coerceIn(0f, 1f) else bands.getOrElse(i) { 0f }.coerceIn(0f, 1f)
                    val peak = if (useLiveBus) displayPeaks[i].coerceIn(0f, 1f) else peaks.getOrElse(i) { 0f }.coerceIn(0f, 1f)
                    val x = i * (barWidth + gapX)
                    val halfH = (mag * maxHalfH).coerceAtLeast(if (mag > 0.01f) 1.5f else 0f)

                    if (halfH > 0f) {
                        val barColor = when {
                            mag > 0.72f -> highColor
                            mag > 0.36f -> midColor
                            else -> lowColor
                        }
                        // Outer soft glow
                        drawRect(
                            color = barColor.copy(alpha = 0.22f),
                            topLeft = Offset(x - 0.8f, midY - halfH - 1f),
                            size = Size(barWidth + 1.6f, halfH * 2f + 2f)
                        )
                        // Symmetrical crisp core bar
                        drawRect(
                            color = barColor,
                            topLeft = Offset(x, midY - halfH),
                            size = Size(barWidth, halfH * 2f)
                        )
                        // Bright white center spark
                        val coreH = (halfH * 0.28f).coerceAtLeast(1.2f)
                        drawRect(
                            color = themeBone.copy(alpha = 0.75f),
                            topLeft = Offset(x, midY - coreH),
                            size = Size(barWidth, coreH * 2f)
                        )
                    } else {
                        drawRect(
                            color = themeBorder.copy(alpha = 0.25f),
                            topLeft = Offset(x, midY - 1f),
                            size = Size(barWidth, 2f)
                        )
                    }

                    if (showPeakHold && peak > 0.05f) {
                        val peakOffset = peak * maxHalfH
                        drawRect(
                            color = themeBone,
                            topLeft = Offset(x, (midY - peakOffset - 1.5f).coerceAtLeast(0f)),
                            size = Size(barWidth, 1.5.dp.toPx())
                        )
                        drawRect(
                            color = themeBone.copy(alpha = 0.65f),
                            topLeft = Offset(x, (midY + peakOffset).coerceAtMost(size.height - 2f)),
                            size = Size(barWidth, 1.5.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DualStereoVuBar(
    vuLeft: Float,
    vuRight: Float,
    clipLeft: Boolean,
    clipRight: Boolean,
    isPlaying: Boolean = true,
    useLiveBus: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (!useLiveBus) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            SingleChannelVuRow(label = "L", level = vuLeft, clipping = clipLeft)
            SingleChannelVuRow(label = "R", level = vuRight, clipping = clipRight)
        }
        return
    }

    val liveVuL = remember { mutableFloatStateOf(0f) }
    val liveVuR = remember { mutableFloatStateOf(0f) }
    val livePeakL = remember { mutableFloatStateOf(0f) }
    val livePeakR = remember { mutableFloatStateOf(0f) }
    val clipLatchL = remember { mutableStateOf(false) }
    val clipLatchR = remember { mutableStateOf(false) }
    val isAudioStreaming by AudioEngineBus.audioStreamingFlow.collectAsStateWithLifecycle()
    val effectiveLive = isPlaying || isAudioStreaming

    LaunchedEffect(effectiveLive) {
        var lastNanos = 0L
        var clipTimerL = 0f
        var clipTimerR = 0f
        while (isActive) {
            var active = false
            var signalLive = false
            withFrameNanos { now ->
                val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
                lastNanos = now

                signalLive = effectiveLive || AudioEngineBus.isLiveSignalFresh()
                val attack = (1f - exp(-dt * 56f)).coerceIn(0.16f, 1f)
                val release = (1f - exp(-dt * 14f)).coerceIn(0.05f, 0.85f)

                val targetL = if (signalLive) AudioEngineBus.liveVuLeft.coerceIn(0f, 1f) else 0f
                val targetR = if (signalLive) AudioEngineBus.liveVuRight.coerceIn(0f, 1f) else 0f

                val curL = liveVuL.floatValue
                val nextL = if (targetL > curL) curL + (targetL - curL) * attack else curL + (targetL - curL) * release
                val clampedL = if (nextL < 0.002f) 0f else nextL
                liveVuL.floatValue = clampedL

                val curR = liveVuR.floatValue
                val nextR = if (targetR > curR) curR + (targetR - curR) * attack else curR + (targetR - curR) * release
                val clampedR = if (nextR < 0.002f) 0f else nextR
                liveVuR.floatValue = clampedR

                val nextPeakL = if (clampedL >= livePeakL.floatValue) clampedL else max(clampedL, livePeakL.floatValue - dt * 0.65f)
                val nextPeakR = if (clampedR >= livePeakR.floatValue) clampedR else max(clampedR, livePeakR.floatValue - dt * 0.65f)
                livePeakL.floatValue = if (nextPeakL < 0.003f) 0f else nextPeakL
                livePeakR.floatValue = if (nextPeakR < 0.003f) 0f else nextPeakR

                if (signalLive && AudioEngineBus.liveClipLeft) clipTimerL = 0.35f else clipTimerL = (clipTimerL - dt).coerceAtLeast(0f)
                if (signalLive && AudioEngineBus.liveClipRight) clipTimerR = 0.35f else clipTimerR = (clipTimerR - dt).coerceAtLeast(0f)
                if (clipLatchL.value != (clipTimerL > 0f)) clipLatchL.value = clipTimerL > 0f
                if (clipLatchR.value != (clipTimerR > 0f)) clipLatchR.value = clipTimerR > 0f

                active = clampedL > 0.002f || clampedR > 0.002f || livePeakL.floatValue > 0.003f || livePeakR.floatValue > 0.003f || clipTimerL > 0f || clipTimerR > 0f
            }
            if (!signalLive && !active) break
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        LiveSingleChannelVuRow(
            label = "L",
            readLevel = { liveVuL.floatValue },
            readPeak = { livePeakL.floatValue },
            clipping = clipLatchL.value
        )
        LiveSingleChannelVuRow(
            label = "R",
            readLevel = { liveVuR.floatValue },
            readPeak = { livePeakR.floatValue },
            clipping = clipLatchR.value
        )
    }
}

@Composable
private fun LiveSingleChannelVuRow(
    label: String,
    readLevel: () -> Float,
    readPeak: () -> Float,
    clipping: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = NeonCyan,
            modifier = Modifier.width(12.dp)
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
        ) {
            val segments = 32
            val gap = 1.6.dp.toPx()
            val segW = ((size.width - gap * (segments - 1)) / segments).coerceAtLeast(2f)
            val level = readLevel().coerceIn(0f, 1f)
            val peak = readPeak().coerceIn(0f, 1f)
            val exactLit = level * segments
            val fullLit = exactLit.toInt().coerceIn(0, segments)
            val leadFrac = (exactLit - fullLit).coerceIn(0f, 1f)
            val peakIdx = (peak * (segments - 1)).roundToInt().coerceIn(0, segments - 1)
            val unlit = SteelBorder.copy(alpha = 0.30f)

            for (i in 0 until segments) {
                val frac = i.toFloat() / segments
                val c = when {
                    frac > 0.84f -> KatanaCrimson
                    frac > 0.58f -> CyberYellow
                    else -> SignalGreen
                }
                val isPeak = peak > 0.04f && i == peakIdx
                val x = i * (segW + gap)
                when {
                    isPeak -> drawRect(color = BoneWhite, topLeft = Offset(x, 0f), size = Size(segW, size.height))
                    i < fullLit -> drawRect(color = c, topLeft = Offset(x, 0f), size = Size(segW, size.height))
                    i == fullLit && leadFrac > 0.06f -> {
                        drawRect(color = unlit, topLeft = Offset(x, 0f), size = Size(segW, size.height))
                        drawRect(
                            color = c.copy(alpha = (0.2f + leadFrac * 0.8f).coerceIn(0f, 1f)),
                            topLeft = Offset(x, 0f),
                            size = Size(segW, size.height)
                        )
                    }
                    else -> drawRect(color = unlit, topLeft = Offset(x, 0f), size = Size(segW, size.height))
                }
            }
        }
        Text(
            text = if (clipping) "CLIP" else "NOM",
            style = MaterialTheme.typography.labelSmall,
            color = if (clipping) KatanaCrimson else DimSteel,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 42.dp)
        )
    }
}

@Composable
private fun SingleChannelVuRow(
    label: String,
    level: Float,
    clipping: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = NeonCyan,
            modifier = Modifier.width(12.dp)
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
        ) {
            val segments = 28
            val gap = 2.dp.toPx()
            val segW = ((size.width - gap * (segments - 1)) / segments).coerceAtLeast(2f)
            val litCount = (level.coerceIn(0f, 1f) * segments).roundToInt()

            for (i in 0 until segments) {
                val frac = i.toFloat() / segments
                val c = when {
                    frac > 0.84f -> KatanaCrimson
                    frac > 0.58f -> CyberYellow
                    else -> SignalGreen
                }
                drawRect(
                    color = if (i < litCount) c else SteelBorder.copy(alpha = 0.35f),
                    topLeft = Offset(i * (segW + gap), 0f),
                    size = Size(segW, size.height)
                )
            }
        }
        Text(
            text = if (clipping) "CLIP" else "NOM",
            style = MaterialTheme.typography.labelSmall,
            color = if (clipping) KatanaCrimson else DimSteel,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 42.dp)
        )
    }
}

@Composable
fun TacticalWaveformScrubber(
    positionMs: Long,
    durationMs: Long,
    waveformPeaks: List<Float>,
    chronosActive: Boolean,
    onSeekToMs: (Long) -> Unit,
    compact: Boolean = false,
    loopPointAMs: Long? = null,
    loopPointBMs: Long? = null,
    bookmarkPositionsMs: List<Long> = emptyList(),
    modifier: Modifier = Modifier
) {
    val cyberHaptics = rememberCyberHaptics()
    var draggingFraction by remember { mutableStateOf<Float?>(null) }
    var lastHapticBucket by remember { mutableStateOf(-1) }
    val isDragging = draggingFraction != null
    val safeDuration = durationMs.coerceAtLeast(1L)
    val progress = draggingFraction ?: (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val displayPositionMs = (progress * safeDuration).toLong()
    val progressPct = (progress * 100f).roundToInt().coerceIn(0, 100)
    val peaks = remember(waveformPeaks) {
        if (waveformPeaks.size >= 16) waveformPeaks else List(64) { 0.30f + ((it * 7 + 3) % 9) * 0.075f }
    }
    val railShape = remember { CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp, topStart = 2.dp, bottomEnd = 2.dp) }
    val hudShape = remember { CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp) }
    val diamondPath = remember { Path() }

    val themeCyan = NeonCyan
    val themeYellow = CyberYellow
    val themeCrimson = KatanaCrimson
    val themeBone = BoneWhite
    val themeBorder = SteelBorder
    val themeAmber = PhosphorAmber
    val themeGreen = SignalGreen
    val activeAccent = if (chronosActive) themeCrimson else themeYellow
    val hasActiveLoop = loopPointAMs != null && loopPointBMs != null && loopPointBMs > loopPointAMs

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val containerWidth = maxWidth
            val railHeight = if (compact) 36.dp else 44.dp

            // Floating Live Scrubbing HUD Bubble above the finger while dragging
            if (isDragging) {
                val bubbleW = 104.dp
                val rawX = (containerWidth - bubbleW) * progress
                val clampedX = rawX.coerceIn(0.dp, (containerWidth - bubbleW).coerceAtLeast(0.dp))
                Box(
                    modifier = Modifier
                        .offset(x = clampedX, y = (-22).dp)
                        .width(bubbleW)
                        .clip(hudShape)
                        .background(VoidBlack.copy(alpha = 0.94f))
                        .border(1.dp, activeAccent, hudShape)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${formatTimecode(displayPositionMs)} · $progressPct%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = activeAccent,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Recessed Cyber-Tape Deck Waveform Rail
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(railHeight)
                    .clip(railShape)
                    .background(ChassisDark.copy(alpha = 0.72f))
                    .border(
                        width = if (isDragging) 1.2.dp else 0.85.dp,
                        color = if (isDragging) activeAccent.copy(alpha = 0.85f) else themeBorder.copy(alpha = 0.55f),
                        shape = railShape
                    )
                    .testTag("waveform_scrubber")
                    .pointerInput(safeDuration) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            cyberHaptics.tick()
                            onSeekToMs((frac * safeDuration).toLong())
                        }
                    }
                    .pointerInput(safeDuration) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                draggingFraction = frac
                                lastHapticBucket = (frac * 28f).toInt()
                                cyberHaptics.tick()
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                draggingFraction = frac
                                val bucket = (frac * 28f).toInt()
                                if (bucket != lastHapticBucket) {
                                    lastHapticBucket = bucket
                                    cyberHaptics.tick()
                                }
                            },
                            onDragEnd = {
                                draggingFraction?.let { frac ->
                                    cyberHaptics.click()
                                    onSeekToMs((frac * safeDuration).toLong())
                                }
                                draggingFraction = null
                                lastHapticBucket = -1
                            },
                            onDragCancel = {
                                draggingFraction = null
                                lastHapticBucket = -1
                            }
                        )
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compact) 26.dp else 34.dp)
                ) {
                    val count = peaks.size
                    val w = size.width
                    val h = size.height
                    val waveH = h - 5.dp.toPx()
                    val midY = waveH * 0.5f
                    val gap = 1.8.dp.toPx()
                    val barW = ((w - gap * (count - 1)) / count).coerceAtLeast(1.8f)
                    val corner = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx())
                    val playheadX = (progress * w).coerceIn(0f, w)

                    val playedBrush = Brush.horizontalGradient(
                        0.0f to themeCyan.copy(alpha = 0.88f),
                        0.55f to activeAccent,
                        1.0f to if (chronosActive) themeBone else activeAccent,
                        startX = 0f,
                        endX = max(playheadX, 12f)
                    )
                    val unplayedColor = themeBorder.copy(alpha = 0.42f)

                    // Subtle magnetic center tape-bias rail
                    drawLine(
                        color = themeBorder.copy(alpha = 0.28f),
                        start = Offset(0f, midY),
                        end = Offset(w, midY),
                        strokeWidth = 0.8.dp.toPx()
                    )
                    // Glowing played magnetic track core line
                    if (playheadX > 1f) {
                        drawLine(
                            color = activeAccent.copy(alpha = 0.48f),
                            start = Offset(0f, midY),
                            end = Offset(playheadX, midY),
                            strokeWidth = 1.4.dp.toPx()
                        )
                    }

                    // Active A-B Loop Highlight Zone
                    if (loopPointAMs != null && loopPointBMs != null && loopPointBMs > loopPointAMs) {
                        val xA = (loopPointAMs.toFloat() / safeDuration).coerceIn(0f, 1f) * w
                        val xB = (loopPointBMs.toFloat() / safeDuration).coerceIn(0f, 1f) * w
                        drawRect(
                            color = themeCyan.copy(alpha = 0.16f),
                            topLeft = Offset(xA, 0f),
                            size = Size((xB - xA).coerceAtLeast(2f), waveH)
                        )
                        drawLine(
                            color = themeCyan.copy(alpha = 0.72f),
                            start = Offset(xA, 0.5f),
                            end = Offset(xB, 0.5f),
                            strokeWidth = 1.5.dp.toPx()
                        )
                    }

                    // Sculpted Waveform Bars with Magnetic Playhead Magnification Wave
                    val focusRadius = if (isDragging) barW * 6.5f else barW * 3.8f
                    for (i in 0 until count) {
                        val x = i * (barW + gap)
                        val barCenterX = x + barW * 0.5f
                        val dist = abs(barCenterX - playheadX)
                        val proximity = if (dist < focusRadius) {
                            (1f - dist / focusRadius).coerceIn(0f, 1f)
                        } else 0f
                        val boost = 1f + proximity * (if (isDragging) 0.34f else 0.16f)

                        val baseAmp = peaks[i].coerceIn(0.16f, 0.96f)
                        val barH = (waveH * baseAmp * boost).coerceIn(3f, waveH)
                        val top = midY - barH * 0.5f
                        val isPlayed = barCenterX <= playheadX

                        if (isPlayed) {
                            if (proximity > 0.25f) {
                                drawRoundRect(
                                    color = activeAccent.copy(alpha = 0.24f * proximity),
                                    topLeft = Offset(x - 0.8f, (top - 1f).coerceAtLeast(0f)),
                                    size = Size(barW + 1.6f, (barH + 2f).coerceAtMost(waveH)),
                                    cornerRadius = corner
                                )
                            }
                            drawRoundRect(
                                brush = playedBrush,
                                topLeft = Offset(x, top),
                                size = Size(barW, barH),
                                cornerRadius = corner
                            )
                            // Crisp phosphor specular cap on high-energy played peaks
                            if (baseAmp > 0.45f || proximity > 0.35f) {
                                drawRect(
                                    color = themeBone.copy(alpha = 0.45f + proximity * 0.45f),
                                    topLeft = Offset(x, top),
                                    size = Size(barW, 1.4.dp.toPx().coerceAtMost(barH))
                                )
                            }
                        } else {
                            drawRoundRect(
                                color = if (proximity > 0.2f) {
                                    activeAccent.copy(alpha = 0.24f + proximity * 0.32f)
                                } else {
                                    unplayedColor
                                },
                                topLeft = Offset(x, top),
                                size = Size(barW, barH),
                                cornerRadius = corner
                            )
                        }
                    }

                    // Bottom Studio Calibration Micro-Ruler Ticks (every 5%, major at 25%)
                    val rulerY = h - 0.5.dp.toPx()
                    val ticks = 20
                    for (t in 0..ticks) {
                        val tx = (w / ticks) * t
                        val isMajor = t % 5 == 0
                        val tickH = if (isMajor) 3.4.dp.toPx() else 1.8.dp.toPx()
                        val tickColor = if (tx <= playheadX) {
                            activeAccent.copy(alpha = if (isMajor) 0.85f else 0.45f)
                        } else {
                            themeBorder.copy(alpha = if (isMajor) 0.60f else 0.30f)
                        }
                        drawLine(
                            color = tickColor,
                            start = Offset(tx, rulerY - tickH),
                            end = Offset(tx, rulerY),
                            strokeWidth = if (isMajor) 1.2.dp.toPx() else 0.8.dp.toPx()
                        )
                    }

                    // Bookmark Markers
                    bookmarkPositionsMs.forEach { bmPos ->
                        val bx = (bmPos.toFloat() / safeDuration).coerceIn(0f, 1f) * w
                        drawLine(
                            color = themeAmber,
                            start = Offset(bx, 0f),
                            end = Offset(bx, waveH),
                            strokeWidth = 1.4.dp.toPx()
                        )
                        drawCircle(
                            color = themeAmber,
                            radius = 2.dp.toPx(),
                            center = Offset(bx, 2.dp.toPx())
                        )
                    }

                    // A-B Loop Pin Flags
                    loopPointAMs?.let { aMs ->
                        val xA = (aMs.toFloat() / safeDuration).coerceIn(0f, 1f) * w
                        drawLine(
                            color = themeCyan,
                            start = Offset(xA, 0f),
                            end = Offset(xA, waveH),
                            strokeWidth = 2.dp.toPx()
                        )
                    }
                    loopPointBMs?.let { bMs ->
                        val xB = (bMs.toFloat() / safeDuration).coerceIn(0f, 1f) * w
                        drawLine(
                            color = themeGreen,
                            start = Offset(xB, 0f),
                            end = Offset(xB, waveH),
                            strokeWidth = 2.dp.toPx()
                        )
                    }

                    // Luminous Laser Playhead Beam + Precision Diamond Reticle
                    val beamW = if (isDragging) 14.dp.toPx() else 9.dp.toPx()
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.0f to Color.Transparent,
                            0.5f to activeAccent.copy(alpha = if (isDragging) 0.42f else 0.26f),
                            1.0f to Color.Transparent,
                            startX = playheadX - beamW * 0.5f,
                            endX = playheadX + beamW * 0.5f
                        ),
                        topLeft = Offset(playheadX - beamW * 0.5f, 0f),
                        size = Size(beamW, waveH)
                    )
                    drawLine(
                        color = if (isDragging) themeBone else themeCrimson,
                        start = Offset(playheadX, 0f),
                        end = Offset(playheadX, waveH),
                        strokeWidth = if (isDragging) 2.4.dp.toPx() else 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    // Top precision chevron marker
                    val chev = 3.2.dp.toPx()
                    diamondPath.reset()
                    diamondPath.moveTo(playheadX, chev)
                    diamondPath.lineTo(playheadX - chev, 0f)
                    diamondPath.lineTo(playheadX + chev, 0f)
                    diamondPath.close()
                    drawPath(path = diamondPath, color = themeBone)

                    // Center glowing diamond reticle
                    val retR = if (isDragging) 4.dp.toPx() else 3.dp.toPx()
                    diamondPath.reset()
                    diamondPath.moveTo(playheadX, midY - retR)
                    diamondPath.lineTo(playheadX + retR, midY)
                    diamondPath.lineTo(playheadX, midY + retR)
                    diamondPath.lineTo(playheadX - retR, midY)
                    diamondPath.close()
                    drawPath(path = diamondPath, color = themeBone)
                }
            }
        }

        // Precision Timecode Telemetry Footer (ELAPSED // PCT or SCRUB or A-B // -REMAINING)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatTimecode(displayPositionMs),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = activeAccent,
                maxLines = 1,
                softWrap = false
            )

            Box(
                modifier = Modifier
                    .clip(hudShape)
                    .background(
                        when {
                            isDragging -> activeAccent.copy(alpha = 0.20f)
                            hasActiveLoop -> themeCyan.copy(alpha = 0.16f)
                            else -> PanelSlate.copy(alpha = 0.72f)
                        }
                    )
                    .border(
                        width = 0.8.dp,
                        color = when {
                            isDragging -> activeAccent.copy(alpha = 0.8f)
                            hasActiveLoop -> themeCyan.copy(alpha = 0.7f)
                            else -> themeBorder.copy(alpha = 0.45f)
                        },
                        shape = hudShape
                    )
                    .padding(horizontal = 7.dp, vertical = 1.5.dp)
            ) {
                Text(
                    text = when {
                        isDragging -> "SEEK // $progressPct%"
                        hasActiveLoop -> "A⇄B LOOP // $progressPct%"
                        else -> "TAPE // $progressPct%"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                    color = when {
                        isDragging -> activeAccent
                        hasActiveLoop -> themeCyan
                        else -> MutedSteel
                    },
                    maxLines = 1,
                    softWrap = false
                )
            }

            var showRemainingTime by remember { mutableStateOf(true) }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CutCornerShape(3.dp))
                    .clickable { showRemainingTime = !showRemainingTime }
                    .padding(horizontal = 2.dp, vertical = 2.dp)
                    .testTag("waveform_timecode_toggle"),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(
                    text = if (showRemainingTime) {
                        "-${formatTimecode((safeDuration - displayPositionMs).coerceAtLeast(0L))}"
                    } else {
                        formatTimecode(safeDuration)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (showRemainingTime) MutedSteel else activeAccent.copy(alpha = 0.85f),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun AnimatedMiniEqBars(
    isPlaying: Boolean,
    accentColor: Color = CyberYellow,
    modifier: Modifier = Modifier
) {
    // Kept as State<Float> read STRICTLY inside Canvas DrawScope (0 Compose recompositions/sec!)
    val b1State = if (isPlaying) {
        val infinite = rememberInfiniteTransition(label = "mini_eq")
        infinite.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(320), RepeatMode.Reverse),
            label = "b1"
        )
    } else null
    val b2State = if (isPlaying) {
        val infinite = rememberInfiniteTransition(label = "mini_eq_2")
        infinite.animateFloat(
            initialValue = 0.85f,
            targetValue = 0.2f,
            animationSpec = infiniteRepeatable(tween(240), RepeatMode.Reverse),
            label = "b2"
        )
    } else null
    val b3State = if (isPlaying) {
        val infinite = rememberInfiniteTransition(label = "mini_eq_3")
        infinite.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(390), RepeatMode.Reverse),
            label = "b3"
        )
    } else null

    Canvas(
        modifier = modifier
            .width(13.dp)
            .height(16.dp)
    ) {
        val barW = 3.dp.toPx()
        val gap = 2.dp.toPx()
        val h1 = (if (isPlaying) b1State?.value ?: 0.35f else 0.35f).coerceIn(0.12f, 1f) * size.height
        val h2 = (if (isPlaying) b2State?.value ?: 0.55f else 0.55f).coerceIn(0.12f, 1f) * size.height
        val h3 = (if (isPlaying) b3State?.value ?: 0.35f else 0.35f).coerceIn(0.12f, 1f) * size.height
        drawRect(color = accentColor, topLeft = Offset(0f, size.height - h1), size = Size(barW, h1))
        drawRect(color = accentColor, topLeft = Offset(barW + gap, size.height - h2), size = Size(barW, h2))
        drawRect(color = accentColor, topLeft = Offset((barW + gap) * 2f, size.height - h3), size = Size(barW, h3))
    }
}

/**
 * Interactive 20 Hz–20 kHz logarithmic combined 10-Band GEQ + 5-Band Parametric AutoEQ response curve.
 * Supports touch/drag directly on the frequency graph to sculpt GEQ band gains in real time.
 */
@Composable
fun EqResponseCurveCanvas(
    bandGainsDb: List<Float>,
    enabled: Boolean,
    pureDirectBypass: Boolean,
    parametricEnabled: Boolean = false,
    parametricBands: List<ParametricBand> = emptyList(),
    onBandDrag: ((Int, Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptics = rememberCyberHaptics()
    val animatedBands = List(10) { idx ->
        animateFloatAsState(
            targetValue = bandGainsDb.getOrElse(idx) { 0f },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "eq_curve_band_$idx"
        )
    }
    var activeDragBand by remember { mutableIntStateOf(-1) }
    val curvePath = remember { Path() }
    val fillPath = remember { Path() }
    val peqPath = remember { Path() }
    val peqDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f) }

    val canInteract = !pureDirectBypass && enabled && onBandDrag != null

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CutCornerShape(5.dp))
                .background(VoidBlack.copy(alpha = 0.55f))
                .border(
                    1.dp,
                    if (activeDragBand >= 0) CyberYellow.copy(alpha = 0.7f) else SteelBorder.copy(alpha = 0.6f),
                    CutCornerShape(5.dp)
                )
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .pointerInput(canInteract) {
                        if (!canInteract) return@pointerInput
                        detectTapGestures { offset ->
                            val normX = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val bandIdx = EqResponseCurveMath.nearestGeqBandIndex(normX)
                            val normY = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val gain = ((0.5f - normY) * 28f).coerceIn(-12f, 12f)
                            val snapped = (gain * 2f).toInt() / 2f
                            haptics.tick()
                            onBandDrag(bandIdx, snapped)
                        }
                    }
                    .pointerInput(canInteract) {
                        if (!canInteract) return@pointerInput
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                val normX = (startOffset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                activeDragBand = EqResponseCurveMath.nearestGeqBandIndex(normX)
                                haptics.click()
                            },
                            onDragEnd = { activeDragBand = -1 },
                            onDragCancel = { activeDragBand = -1 },
                            onDrag = { change, _ ->
                                change.consume()
                                val pos = change.position
                                val normX = (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val normY = (pos.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val bandIdx = EqResponseCurveMath.nearestGeqBandIndex(normX)
                                if (bandIdx != activeDragBand) {
                                    activeDragBand = bandIdx
                                    haptics.tick()
                                }
                                val gain = ((0.5f - normY) * 28f).coerceIn(-12f, 12f)
                                val snapped = (gain * 2f).toInt() / 2f
                                onBandDrag(bandIdx, snapped)
                            }
                        )
                    }
            ) {
                // Horizontal dB grid (+12, +6, 0 dB center, -6, -12)
                for (r in 0..4) {
                    val y = size.height * (r.toFloat() / 4f)
                    drawLine(
                        color = if (r == 2) NeonCyan.copy(alpha = 0.42f) else SteelBorder.copy(alpha = 0.30f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = if (r == 2) 1.4.dp.toPx() else 0.9.dp.toPx()
                    )
                }

                // Vertical logarithmic decade lines (50, 200, 1k, 4k, 16k)
                listOf(50f, 200f, 1000f, 4000f, 16000f).forEach { gridHz ->
                    val gx = size.width * EqResponseCurveMath.freqHzToNorm(gridHz)
                    drawLine(
                        color = SteelBorder.copy(alpha = 0.25f),
                        start = Offset(gx, 0f),
                        end = Offset(gx, size.height),
                        strokeWidth = 0.8.dp.toPx()
                    )
                }

                val currentGains = List(10) { animatedBands[it].value }
                val sampleCount = 72
                val combinedPoints = ArrayList<Offset>(sampleCount)
                val peqPoints = ArrayList<Offset>(sampleCount)

                for (s in 0 until sampleCount) {
                    val normX = s.toFloat() / (sampleCount - 1)
                    val freq = EqResponseCurveMath.normToFreqHz(normX)
                    val combinedDb = EqResponseCurveMath.evaluateCombinedDb(
                        freqHz = freq,
                        bandGainsDb = currentGains,
                        eqEnabled = enabled,
                        parametricBands = parametricBands,
                        parametricEnabled = parametricEnabled
                    )
                    val cy = (0.5f - (combinedDb.coerceIn(-14f, 14f) / 28f)) * size.height
                    combinedPoints.add(Offset(normX * size.width, cy))

                    if (parametricEnabled) {
                        val peqDb = EqResponseCurveMath.evaluateParametricDb(
                            freqHz = freq,
                            parametricBands = parametricBands,
                            parametricEnabled = true
                        )
                        val py = (0.5f - (peqDb.coerceIn(-14f, 14f) / 28f)) * size.height
                        peqPoints.add(Offset(normX * size.width, py))
                    }
                }

                // Secondary AutoEQ dashed overlay when Parametric is active
                if (parametricEnabled && peqPoints.isNotEmpty() && !pureDirectBypass) {
                    peqPath.reset()
                    peqPath.moveTo(peqPoints.first().x, peqPoints.first().y)
                    for (i in 1 until peqPoints.size) {
                        peqPath.lineTo(peqPoints[i].x, peqPoints[i].y)
                    }
                    drawPath(
                        path = peqPath,
                        color = NeonCyan.copy(alpha = 0.72f),
                        style = Stroke(width = 1.6.dp.toPx(), pathEffect = peqDashEffect, cap = StrokeCap.Round)
                    )
                }

                // Primary combined response curve + gradient fill
                curvePath.reset()
                curvePath.moveTo(combinedPoints.first().x, combinedPoints.first().y)
                for (i in 0 until combinedPoints.lastIndex) {
                    val p0 = combinedPoints[i]
                    val p1 = combinedPoints[i + 1]
                    val midX = (p0.x + p1.x) * 0.5f
                    curvePath.cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                }

                fillPath.reset()
                fillPath.addPath(curvePath)
                fillPath.lineTo(size.width, size.height * 0.5f)
                fillPath.lineTo(0f, size.height * 0.5f)
                fillPath.close()

                val strokeColor = when {
                    pureDirectBypass -> DimSteel
                    enabled || parametricEnabled -> CyberYellow
                    else -> MutedSteel
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            strokeColor.copy(alpha = if (pureDirectBypass) 0.05f else 0.28f),
                            Color.Transparent
                        )
                    )
                )
                drawPath(
                    path = curvePath,
                    color = strokeColor,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Draggable control nodes positioned accurately at log(EQ_FREQUENCIES_HZ)
                DspConfig.EQ_FREQUENCIES_HZ.forEachIndexed { idx, fc ->
                    val nodeX = size.width * EqResponseCurveMath.freqHzToNorm(fc.toFloat())
                    val gain = currentGains.getOrElse(idx) { 0f }
                    val nodeY = (0.5f - (gain.coerceIn(-14f, 14f) / 28f)) * size.height
                    val center = Offset(nodeX, nodeY)
                    val isDragging = idx == activeDragBand
                    drawCircle(
                        color = VoidBlack,
                        radius = if (isDragging) 6.5.dp.toPx() else 4.2.dp.toPx(),
                        center = center
                    )
                    drawCircle(
                        color = when {
                            pureDirectBypass -> DimSteel
                            isDragging -> CyberYellow
                            else -> NeonCyan
                        },
                        radius = if (isDragging) 4.4.dp.toPx() else 2.6.dp.toPx(),
                        center = center
                    )
                }
            }

            if (activeDragBand in DspConfig.EQ_LABELS.indices) {
                val freqLbl = DspConfig.EQ_LABELS[activeDragBand]
                val g = bandGainsDb.getOrElse(activeDragBand) { 0f }
                Text(
                    text = String.format(java.util.Locale.US, "%s HZ // %+.1f dB", freqLbl, g),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = VoidBlack,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .clip(CutCornerShape(3.dp))
                        .background(CyberYellow)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("20HZ", "200HZ", "1KHZ", "4KHZ", "20KHZ").forEach { tick ->
                Text(
                    text = tick,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = MutedSteel
                )
            }
        }
    }
}
