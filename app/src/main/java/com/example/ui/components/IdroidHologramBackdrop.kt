package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SteelBorderBright
import com.example.util.HardwareProfile
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Full-screen atmospheric holographic projection backdrop for the MGSV iDroid theme.
 * Draws a subtle tactical Mother Base wireframe grid, intersection crosshairs,
 * concentric radar/compass arcs, fine scanlines, and a slow holographic sweep beam
 * strictly behind foreground UI panels.
 */
@Composable
fun IdroidHologramBackdrop(
    chronosActive: Boolean = false,
    oledPureBlack: Boolean = false,
    modifier: Modifier = Modifier
) {
    val holoCyan = if (chronosActive) KatanaCrimson else CyberYellow
    val iceHighlight = NeonCyan
    val gridColor = if (oledPureBlack) holoCyan.copy(alpha = 0.055f) else SteelBorderBright.copy(alpha = 0.14f)
    val tickColor = holoCyan.copy(alpha = if (oledPureBlack) 0.10f else 0.22f)
    val animate = HardwareProfile.current.enablePulseAnimations

    val sweepProgressState = if (animate) {
        val transition = rememberInfiniteTransition(label = "idroid_holo_transition")
        transition.animateFloat(
            initialValue = -0.15f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "idroid_holo_sweep"
        )
    } else {
        null
    }

    val radarAngleState = if (animate) {
        val transition = rememberInfiniteTransition(label = "idroid_radar_transition")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "idroid_radar_angle"
        )
    } else {
        null
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("idroid_hologram_backdrop")
            .drawWithCache {
                val cellPx = 44.dp.toPx()
                val majorEvery = 3
                val tickHalf = 4.dp.toPx()
                val scanStep = 4.dp.toPx()
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                val arcStroke = Stroke(width = 1.1.dp.toPx())
                val dashStroke = Stroke(width = 1.dp.toPx(), pathEffect = dashEffect)
                val center = Offset(size.width * 0.78f, size.height * 0.19f)
                val outerR = min(size.width, size.height) * 0.36f
                val hexPath = Path().apply {
                    for (i in 0..5) {
                        val angle = (i * 60.0 - 30.0) * (PI / 180.0)
                        val px = center.x + (outerR * 0.42f) * cos(angle).toFloat()
                        val py = center.y + (outerR * 0.42f) * sin(angle).toFloat()
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                val diamondPath = Path().apply {
                    val dR = outerR * 0.14f
                    moveTo(center.x, center.y - dR)
                    lineTo(center.x + dR * 0.78f, center.y)
                    lineTo(center.x, center.y + dR)
                    lineTo(center.x - dR * 0.78f, center.y)
                    close()
                }

                onDrawBehind {
                    val w = size.width
                    val h = size.height

                    // 1. Ambient holographic corner glows
                    if (!oledPureBlack) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(holoCyan.copy(alpha = 0.08f), Color.Transparent),
                                center = Offset(w * 0.12f, h * 0.08f),
                                radius = w * 0.7f
                            ),
                            radius = w * 0.7f,
                            center = Offset(w * 0.12f, h * 0.08f)
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(iceHighlight.copy(alpha = 0.04f), Color.Transparent),
                                center = Offset(w * 0.86f, h * 0.82f),
                                radius = w * 0.65f
                            ),
                            radius = w * 0.65f,
                            center = Offset(w * 0.86f, h * 0.82f)
                        )
                    }

                    // 2. Fine tactical orthographic grid + crosshair ticks
                    var col = 0
                    var x = 0f
                    while (x <= w) {
                        val isMajor = col % majorEvery == 0
                        drawLine(
                            color = if (isMajor) gridColor.copy(alpha = gridColor.alpha * 1.35f) else gridColor,
                            start = Offset(x, 0f),
                            end = Offset(x, h),
                            strokeWidth = if (isMajor) 1.dp.toPx() else 0.55.dp.toPx()
                        )
                        x += cellPx
                        col++
                    }
                    var row = 0
                    var y = 0f
                    while (y <= h) {
                        val isMajor = row % majorEvery == 0
                        drawLine(
                            color = if (isMajor) gridColor.copy(alpha = gridColor.alpha * 1.35f) else gridColor,
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = if (isMajor) 1.dp.toPx() else 0.55.dp.toPx()
                        )
                        y += cellPx
                        row++
                    }
                    var gx = 0f
                    var gCol = 0
                    while (gx <= w) {
                        if (gCol % majorEvery == 0) {
                            var gy = 0f
                            var gRow = 0
                            while (gy <= h) {
                                if (gRow % majorEvery == 0) {
                                    drawLine(tickColor, Offset(gx - tickHalf, gy), Offset(gx + tickHalf, gy), 1.dp.toPx())
                                    drawLine(tickColor, Offset(gx, gy - tickHalf), Offset(gx, gy + tickHalf), 1.dp.toPx())
                                }
                                gy += cellPx
                                gRow++
                            }
                        }
                        gx += cellPx
                        gCol++
                    }

                    // 3. Mother Base holographic radar & compass ring (top-right depth accent)
                    drawCircle(
                        color = holoCyan.copy(alpha = 0.11f),
                        radius = outerR,
                        center = center,
                        style = dashStroke
                    )
                    drawCircle(
                        color = holoCyan.copy(alpha = 0.08f),
                        radius = outerR * 0.72f,
                        center = center,
                        style = arcStroke
                    )
                    drawArc(
                        color = iceHighlight.copy(alpha = 0.24f),
                        startAngle = -35f,
                        sweepAngle = 52f,
                        useCenter = false,
                        topLeft = Offset(center.x - outerR * 0.86f, center.y - outerR * 0.86f),
                        size = Size(outerR * 1.72f, outerR * 1.72f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Butt)
                    )
                    drawPath(hexPath, color = holoCyan.copy(alpha = 0.11f), style = arcStroke)
                    drawPath(diamondPath, color = iceHighlight.copy(alpha = 0.16f), style = arcStroke)

                    // Azimuth cardinal ticks around radar ring
                    for (deg in 0 until 360 step 30) {
                        val rad = deg * (PI / 180.0)
                        val innerTick = if (deg % 90 == 0) outerR * 0.90f else outerR * 0.95f
                        drawLine(
                            color = if (deg % 90 == 0) iceHighlight.copy(alpha = 0.22f) else holoCyan.copy(alpha = 0.12f),
                            start = Offset(center.x + innerTick * cos(rad).toFloat(), center.y + innerTick * sin(rad).toFloat()),
                            end = Offset(center.x + outerR * cos(rad).toFloat(), center.y + outerR * sin(rad).toFloat()),
                            strokeWidth = if (deg % 90 == 0) 1.5.dp.toPx() else 0.8.dp.toPx()
                        )
                    }

                    // 4. Fine holographic scanlines
                    var sy = 0f
                    val scanColor = Color.Black.copy(alpha = if (oledPureBlack) 0.10f else 0.065f)
                    while (sy < h) {
                        drawLine(scanColor, Offset(0f, sy), Offset(w, sy), 1f)
                        sy += scanStep
                    }
                }
            }
    ) {
        // Animated radar sweep line & horizontal hologram beam read ONLY inside DrawScope
        val angle = radarAngleState?.value ?: 38f
        val sweepFrac = sweepProgressState?.value ?: 0.35f
        val w = size.width
        val h = size.height
        val center = Offset(w * 0.78f, h * 0.19f)
        val outerR = min(w, h) * 0.36f

        if (animate) {
            rotate(degrees = angle, pivot = center) {
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, holoCyan.copy(alpha = 0.24f)),
                        start = center,
                        end = Offset(center.x + outerR, center.y)
                    ),
                    start = center,
                    end = Offset(center.x + outerR, center.y),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = iceHighlight.copy(alpha = 0.50f),
                    radius = 2.5.dp.toPx(),
                    center = Offset(center.x + outerR, center.y)
                )
            }

            val sweepY = sweepFrac * h
            val beamH = 96.dp.toPx()
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        holoCyan.copy(alpha = if (oledPureBlack) 0.03f else 0.055f),
                        holoCyan.copy(alpha = if (oledPureBlack) 0.07f else 0.11f),
                        Color.Transparent
                    ),
                    startY = sweepY - beamH,
                    endY = sweepY + 12.dp.toPx()
                ),
                topLeft = Offset(0f, sweepY - beamH),
                size = Size(w, beamH + 12.dp.toPx())
            )
            drawLine(
                color = holoCyan.copy(alpha = if (oledPureBlack) 0.12f else 0.20f),
                start = Offset(0f, sweepY),
                end = Offset(w, sweepY),
                strokeWidth = 1.dp.toPx()
            )
        }
    }
}

/**
 * Compact geometric tactical diamond-chevron crest echoing the MGSV iDroid / Diamond Dogs motif.
 */
@Composable
fun IdroidDiamondCrest(
    primaryColor: Color = CyberYellow,
    accentColor: Color = NeonCyan,
    modifier: Modifier = Modifier
) {
    val rotateAnim = if (HardwareProfile.current.enablePulseAnimations) {
        val transition = rememberInfiniteTransition(label = "idroid_crest_anim")
        transition.animateFloat(
            initialValue = 0.72f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "idroid_crest_alpha"
        )
    } else {
        null
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val rx = w * 0.42f
        val ry = h * 0.46f
        val glowAlpha = rotateAnim?.value ?: 1f

        val outerDiamond = Path().apply {
            moveTo(cx, cy - ry)
            lineTo(cx + rx, cy)
            lineTo(cx, cy + ry)
            lineTo(cx - rx, cy)
            close()
        }
        drawPath(
            path = outerDiamond,
            color = primaryColor.copy(alpha = 0.16f * glowAlpha)
        )
        drawPath(
            path = outerDiamond,
            color = primaryColor.copy(alpha = glowAlpha),
            style = Stroke(width = 1.6.dp.toPx())
        )

        val innerDiamond = Path().apply {
            val irx = rx * 0.54f
            val iry = ry * 0.54f
            moveTo(cx, cy - iry)
            lineTo(cx + irx, cy)
            lineTo(cx, cy + iry)
            lineTo(cx - irx, cy)
            close()
        }
        drawPath(
            path = innerDiamond,
            color = accentColor.copy(alpha = 0.9f),
            style = Stroke(width = 1.3.dp.toPx())
        )

        // Horizontal targeting wing ticks
        drawLine(accentColor, Offset(cx - rx * 1.15f, cy), Offset(cx - rx * 0.65f, cy), 1.4.dp.toPx())
        drawLine(accentColor, Offset(cx + rx * 0.65f, cy), Offset(cx + rx * 1.15f, cy), 1.4.dp.toPx())
        drawCircle(color = accentColor, radius = 2.2.dp.toPx(), center = Offset(cx, cy))
    }
}

/**
 * Brief one-shot holographic scanline boot flash played when entering the MGSV iDroid theme.
 * Honors [HardwareProfile.current.enablePulseAnimations] so ECO mode stays instant and crisp.
 */
@Composable
fun IdroidBootFlashOverlay(
    oledPureBlack: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (!HardwareProfile.current.enablePulseAnimations) return
    val progress = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 480, easing = LinearEasing)
        )
    }
    if (progress.value >= 0.995f) return

    val holoCyan = CyberYellow
    val iceBlue = NeonCyan
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("idroid_boot_flash_overlay")
    ) {
        val p = progress.value
        val w = size.width
        val h = size.height
        val scanY = p * h
        val fade = (1f - p).coerceIn(0f, 1f)
        val bandH = 68.dp.toPx()

        drawRect(
            color = holoCyan.copy(alpha = (if (oledPureBlack) 0.05f else 0.09f) * fade)
        )
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    holoCyan.copy(alpha = 0.24f * fade),
                    iceBlue.copy(alpha = 0.36f * fade),
                    Color.Transparent
                ),
                startY = scanY - bandH,
                endY = scanY + 12.dp.toPx()
            ),
            topLeft = Offset(0f, scanY - bandH),
            size = Size(w, bandH + 12.dp.toPx())
        )
        drawLine(
            color = iceBlue.copy(alpha = 0.72f * fade),
            start = Offset(0f, scanY),
            end = Offset(w, scanY),
            strokeWidth = 2.dp.toPx()
        )
    }
}

