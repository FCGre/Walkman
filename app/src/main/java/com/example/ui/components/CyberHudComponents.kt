package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioEngineBus
import com.example.ui.theme.BilingualTextRole
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.rememberBilingualStyle
import com.example.ui.theme.rememberBilingualText
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.DimSteel
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeoThemeState
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelSlate
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelBorderBright
import com.example.ui.theme.VoidBlack
import com.example.util.HardwareProfile
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

fun cyberCutShape(cut: Dp = 10.dp) = CutCornerShape(
    topStart = 2.dp,
    topEnd = cut,
    bottomEnd = 2.dp,
    bottomStart = cut
)

@Composable
fun CyberPanel(
    modifier: Modifier = Modifier,
    borderColor: Color = SteelBorder,
    cutSize: Dp = 10.dp,
    glowAccent: Color? = null,
    pulseBorder: Boolean = false,
    backgroundColor: Color = PanelSlate,
    content: @Composable BoxScope.() -> Unit
) {
    val allowPulse = pulseBorder && HardwareProfile.current.enablePulseAnimations
    // Keep pulse as State<Float> read ONLY inside DrawScope so panel children never recompose per frame!
    val pulseState = if (allowPulse) {
        val infinite = rememberInfiniteTransition(label = "panel_pulse")
        infinite.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "border_pulse"
        )
    } else {
        null
    }

    val shape = remember(cutSize) { cyberCutShape(cutSize) }
    val bgBrush = remember(backgroundColor, ChassisDark) {
        Brush.verticalGradient(
            colors = listOf(
                backgroundColor.copy(alpha = 0.96f),
                ChassisDark.copy(alpha = 0.98f)
            )
        )
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .then(
                if (glowAccent != null) {
                    Modifier.drawWithCache {
                        val r = (size.maxDimension * 0.9f).coerceAtLeast(1f)
                        val cachedBrush = Brush.radialGradient(
                            colors = listOf(glowAccent, Color.Transparent),
                            center = Offset(size.width * 0.5f, 0f),
                            radius = r
                        )
                        onDrawBehind {
                            val p = pulseState?.value ?: 1f
                            val glowAlpha = (if (allowPulse) 0.14f + p * 0.08f else 0.16f).coerceIn(0f, 1f)
                            drawRect(brush = cachedBrush, alpha = glowAlpha)
                        }
                    }
                } else Modifier
            )
            .drawWithCache {
                val outline = shape.createOutline(size, layoutDirection, this)
                val strokeW = (if (allowPulse) 1.4.dp else 1.dp).toPx()
                val strokeStyle = Stroke(width = strokeW)
                val bracketLen = 10.dp.toPx()
                val bracketStroke = 1.6.dp.toPx()
                val inset = 2.dp.toPx()
                val topSheenBrush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, CyberYellow.copy(alpha = 0.42f), NeonCyan.copy(alpha = 0.25f), Color.Transparent)
                )
                onDrawWithContent {
                    drawContent()
                    val alpha = (if (allowPulse) (pulseState?.value ?: 1f) else 1f).coerceIn(0f, 1f)
                    drawOutline(
                        outline = outline,
                        color = borderColor.copy(alpha = borderColor.alpha * alpha),
                        style = strokeStyle
                    )
                    if (NeoThemeState.isIdroidMode) {
                        // Subtle holographic projection sheen along top edge
                        drawLine(
                            brush = topSheenBrush,
                            start = Offset(bracketLen, 0.8.dp.toPx()),
                            end = Offset((size.width - cutSize.toPx()).coerceAtLeast(bracketLen), 0.8.dp.toPx()),
                            strokeWidth = 1.2.dp.toPx()
                        )
                        // Iconic MGSV L-shaped targeting corner reticles (top-left & bottom-right)
                        val reticleCyan = SteelBorderBright.copy(alpha = 0.92f * alpha)
                        val reticleHighlight = NeonCyan.copy(alpha = 0.85f * alpha)
                        // Top-left L bracket
                        drawLine(reticleCyan, Offset(inset, inset), Offset(inset + bracketLen, inset), bracketStroke)
                        drawLine(reticleCyan, Offset(inset, inset), Offset(inset, inset + bracketLen), bracketStroke)
                        // Bottom-right L bracket (hologram ice-blue highlight)
                        val brX = size.width - inset
                        val brY = size.height - inset
                        drawLine(reticleHighlight, Offset(brX - bracketLen, brY), Offset(brX, brY), bracketStroke)
                        drawLine(reticleHighlight, Offset(brX, brY - bracketLen), Offset(brX, brY), bracketStroke)
                    }
                }
            },
        content = content
    )
}

@Composable
fun CyberTacticalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = PanelElevated,
    borderColor: Color = SteelBorder,
    cutSize: Dp = 8.dp,
    pulseGlowColor: Color? = null,
    pulseIntensity: Float = 0f,
    enableDefaultHaptic: Boolean = true,
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(0.dp),
    testTag: String? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val cyberHaptics = rememberCyberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = 620f
        ),
        label = "btn_scale"
    )
    val animatedContainer by animateColorAsState(
        targetValue = containerColor,
        animationSpec = tween(170, easing = FastOutSlowInEasing),
        label = "btn_bg"
    )
    val animatedBorder by animateColorAsState(
        targetValue = borderColor,
        animationSpec = tween(170, easing = FastOutSlowInEasing),
        label = "btn_border"
    )
    val shape = remember(cutSize) { cyberCutShape(cutSize) }
    val safePulse = pulseIntensity.coerceIn(0f, 1f)

    Surface(
        modifier = modifier
            .then(
                if (pulseGlowColor != null && safePulse > 0.02f && HardwareProfile.current.enablePulseAnimations) {
                    val glowAlpha = (0.18f + safePulse * 0.32f).coerceIn(0f, 1f)
                    Modifier.drawWithCache {
                        val r = (size.maxDimension * 0.85f).coerceAtLeast(1f)
                        val cachedGlow = Brush.radialGradient(
                            colors = listOf(pulseGlowColor, Color.Transparent),
                            radius = r
                        )
                        val corner = CornerRadius(14f, 14f)
                        onDrawBehind {
                            drawRoundRect(
                                brush = cachedGlow,
                                cornerRadius = corner,
                                alpha = glowAlpha
                            )
                        }
                    }
                } else Modifier
            )
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        shape = shape,
        color = animatedContainer,
        border = BorderStroke(1.2.dp, animatedBorder),
        onClick = {
            if (enableDefaultHaptic) cyberHaptics.click()
            onClick()
        },
        interactionSource = interactionSource
    ) {
        Box(
            modifier = Modifier.padding(contentPadding),
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

/**
 * Rugged, harsh Replaced-style mechanical hardware bottom navigation bar with
 * GPU-accelerated sliding neon ember rail, zero-recomposition blinking LED, and silky spring physics.
 */
@Immutable
data class TacticalNavItem(
    val id: String,
    val code: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun ReplacedTacticalNavBar(
    items: List<TacticalNavItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    isAudioPlaying: Boolean = false,
    modifier: Modifier = Modifier
) {
    val cyberHaptics = rememberCyberHaptics()
    val selectedIndex = items.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    // Kept as State<Float> and read strictly inside Canvas/DrawScope — ZERO recompositions during slide or idle blink!
    val animatedTabIndexState = animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = 460f
        ),
        label = "sliding_rail_idx"
    )
    val ledBlinkState = if (HardwareProfile.current.enablePulseAnimations) {
        val infinite = rememberInfiniteTransition(label = "nav_led")
        infinite.animateFloat(
            initialValue = 0.48f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(720, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "led_blink"
        )
    } else {
        null
    }

    val selectedBgBrush = remember(CyberYellow, NeonCyan) {
        Brush.verticalGradient(
            colors = listOf(
                CyberYellow,
                NeonCyan.copy(alpha = 0.88f)
            )
        )
    }
    val unselectedBgBrush = remember(PanelSlate, ChassisDark) {
        Brush.verticalGradient(
            colors = listOf(PanelSlate, ChassisDark)
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(ChassisDark)
            .navigationBarsPadding()
    ) {
        val compact = maxWidth < 390.dp
        val navHeight = if (compact) 52.dp else 56.dp
        val cutDp = if (compact) 7.dp else 9.dp
        val labelFontSize = if (compact) 10.sp else 11.5.sp
        val labelSpacing = if (compact) 0.1.sp else 0.3.sp
        val switchShape = remember(cutDp) {
            CutCornerShape(
                topStart = 2.dp,
                topEnd = cutDp,
                bottomEnd = 2.dp,
                bottomStart = cutDp
            )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
            ) {
                drawRect(color = SteelBorder.copy(alpha = 0.45f))
                val count = items.size.coerceAtLeast(1)
                val segW = size.width / count
                val activeX = animatedTabIndexState.value * segW
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            CyberYellow.copy(alpha = 0.35f),
                            Color.Transparent
                        ),
                        startX = (activeX - segW * 0.25f).coerceAtLeast(0f),
                        endX = (activeX + segW * 1.25f).coerceAtMost(size.width)
                    ),
                    topLeft = Offset(0f, 0f),
                    size = size
                )
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(KatanaCrimson, CyberYellow, NeonCyan, CyberYellow, KatanaCrimson),
                        startX = activeX,
                        endX = activeX + segW
                    ),
                    topLeft = Offset(activeX, 0f),
                    size = Size(segW, size.height)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (compact) 6.dp else 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    val selected = item.id == selectedId
                    val interactionSource = remember(item.id) { MutableInteractionSource() }
                    val pressed by interactionSource.collectIsPressedAsState()

                    val scaleState = animateFloatAsState(
                        targetValue = when {
                            pressed -> 0.92f
                            selected -> 1.018f
                            else -> 0.985f
                        },
                        animationSpec = spring(
                            dampingRatio = 0.70f,
                            stiffness = 620f
                        ),
                        label = "nav_scale_${item.id}"
                    )
                    val liftState = animateFloatAsState(
                        targetValue = when {
                            pressed -> 2.0f
                            selected -> -1.2f
                            else -> 0f
                        },
                        animationSpec = spring(
                            dampingRatio = 0.74f,
                            stiffness = 560f
                        ),
                        label = "nav_lift_${item.id}"
                    )
                    val selectFillState = animateFloatAsState(
                        targetValue = if (selected) 1f else 0f,
                        animationSpec = tween(durationMillis = 185, easing = FastOutSlowInEasing),
                        label = "nav_fill_${item.id}"
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (selected) VoidBlack else MutedSteel,
                        animationSpec = tween(165, easing = FastOutSlowInEasing),
                        label = "nav_icon_tint_${item.id}"
                    )
                    val labelColor by animateColorAsState(
                        targetValue = if (selected) VoidBlack else BoneWhite.copy(alpha = 0.88f),
                        animationSpec = tween(165, easing = FastOutSlowInEasing),
                        label = "nav_label_color_${item.id}"
                    )
                    val codeColor by animateColorAsState(
                        targetValue = if (selected) VoidBlack.copy(alpha = 0.78f) else DimSteel,
                        animationSpec = tween(165, easing = FastOutSlowInEasing),
                        label = "nav_code_color_${item.id}"
                    )
                    val isDeckPlayingLed = !selected && item.id == "deck" && isAudioPlaying

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(navHeight)
                            .graphicsLayer {
                                val s = scaleState.value
                                scaleX = s
                                scaleY = s
                                translationY = liftState.value.dp.toPx()
                            }
                            .clip(switchShape)
                            .drawWithCache {
                                val outline = switchShape.createOutline(size, layoutDirection, this)
                                val ledH = 2.5.dp.toPx()
                                val thinStroke = Stroke(width = 1.dp.toPx())
                                val boldStroke = Stroke(width = 1.5.dp.toPx())
                                onDrawWithContent {
                                    val fillAlpha = selectFillState.value.coerceIn(0f, 1f)
                                    drawRect(brush = unselectedBgBrush)
                                    if (fillAlpha > 0.01f) {
                                        drawRect(brush = selectedBgBrush, alpha = fillAlpha)
                                    }
                                    drawContent()

                                    val blink = (ledBlinkState?.value ?: 1f).coerceIn(0f, 1f)
                                    val ledW = size.width * 0.46f
                                    val ledX = (size.width - ledW) * 0.5f
                                    val ledColor = when {
                                        selected -> VoidBlack.copy(alpha = blink)
                                        isDeckPlayingLed -> KatanaCrimson.copy(alpha = blink)
                                        else -> SteelBorder.copy(alpha = 0.5f)
                                    }
                                    drawRect(
                                        color = ledColor,
                                        topLeft = Offset(ledX, 0f),
                                        size = Size(ledW, ledH)
                                    )

                                    drawOutline(
                                        outline = outline,
                                        color = SteelBorder,
                                        style = thinStroke
                                    )
                                    if (fillAlpha > 0.01f) {
                                        drawOutline(
                                            outline = outline,
                                            color = BoneWhite.copy(alpha = 0.90f * fillAlpha),
                                            style = boldStroke
                                        )
                                    }
                                }
                            }
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null
                            ) {
                                cyberHaptics.tick()
                                onSelect(item.id)
                            }
                            .testTag("nav_${item.id}")
                    ) {
                        Text(
                            text = item.code,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = if (compact) 7.5.sp else 8.5.sp
                            ),
                            color = codeColor,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 4.dp, top = 2.dp)
                        )

                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(top = 5.dp, start = 4.dp, end = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = iconTint,
                                modifier = Modifier.size(if (compact) 16.dp else 18.dp)
                            )
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = labelFontSize,
                                    letterSpacing = labelSpacing
                                ),
                                color = labelColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Ultra-subtle atmospheric CRT scanline veil + whisper-soft phosphor refresh glide.
 * Designed to add delicate retro depth without ever distracting from cover art, typography,
 * or controls. Rendered strictly inside GPU `drawWithCache` / `onDrawBehind` (0 recompositions/sec).
 */
@Composable
fun CrtScanlineOverlay(
    chronosActive: Boolean,
    @Suppress("UNUSED_PARAMETER") bassEnergy: Float = 0f,
    playbackSpeed: Float = 1.0f,
    isBackgroundLayer: Boolean = false,
    modifier: Modifier = Modifier
) {
    val safeSpeed = playbackSpeed.coerceIn(0.50f, 1.80f)
    val beamColor = if (chronosActive) KatanaCrimson else CyberYellow
    val secondaryBeamColor = if (chronosActive) CyberYellow else NeonCyan
    val vigColor = if (chronosActive) KatanaCrimson.copy(alpha = 0.08f) else VoidBlack.copy(alpha = 0.13f)

    // Calm, infrequent ambient CRT phosphor glide:
    // Spans -0.14f .. 4.30f over ~24s (~5.5s soft downward pass, ~18.5s quiet rest off-screen).
    // Read strictly inside GPU onDrawBehind (0 Compose recompositions/sec).
    val baseCycleMs = if (chronosActive) 17500f else 24000f
    val cycleMs = (baseCycleMs / safeSpeed).toInt().coerceIn(12000, 32000)
    val infiniteTransition = rememberInfiniteTransition(label = "crt_scan")
    val sweepYState = infiniteTransition.animateFloat(
        initialValue = -0.14f,
        targetValue = 4.30f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = cycleMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scan_sweep"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val lineSpacing = if (isBackgroundLayer) 6.dp.toPx() else 5.dp.toPx()
                val strokeW = 0.75.dp.toPx()
                val lineAlpha = when {
                    isBackgroundLayer && chronosActive -> 0.036f
                    isBackgroundLayer -> 0.026f
                    chronosActive -> 0.034f
                    else -> 0.022f
                }
                val scanPath = Path().apply {
                    var y = 0f
                    while (y < size.height) {
                        moveTo(0f, y)
                        lineTo(size.width, y)
                        y += lineSpacing
                    }
                }
                val vigRadius = (size.maxDimension * 0.90f).coerceAtLeast(1f)
                val vignetteBrush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, vigColor),
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    radius = vigRadius
                )
                val trailH = if (isBackgroundLayer) 88.dp.toPx() else 68.dp.toPx()
                val coreLineH = 1.dp.toPx()

                onDrawBehind {
                    drawPath(
                        path = scanPath,
                        color = if (isBackgroundLayer) secondaryBeamColor.copy(alpha = lineAlpha) else Color.Black.copy(alpha = lineAlpha),
                        style = Stroke(width = strokeW)
                    )
                    val sweepY = sweepYState.value
                    // Only paint the gentle phosphor veil while actively crossing the viewport
                    if (sweepY in -0.16f..1.16f) {
                        val liveBass = AudioEngineBus.liveBassEnergy.coerceIn(0f, 1f)
                        val beamY = sweepY * size.height
                        val bandAlpha = if (isBackgroundLayer) {
                            if (chronosActive) {
                                (0.052f + liveBass * 0.022f).coerceIn(0f, 0.080f)
                            } else {
                                (0.040f + liveBass * 0.018f).coerceIn(0f, 0.065f)
                            }
                        } else {
                            if (chronosActive) {
                                (0.042f + liveBass * 0.018f).coerceIn(0f, 0.068f)
                            } else {
                                (0.030f + liveBass * 0.014f).coerceIn(0f, 0.050f)
                            }
                        }

                        // Softly feathered ambient phosphor trail (no harsh glaring bar)
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    secondaryBeamColor.copy(alpha = bandAlpha * 0.32f),
                                    beamColor.copy(alpha = bandAlpha * 0.72f),
                                    beamColor.copy(alpha = bandAlpha * 0.38f),
                                    Color.Transparent
                                ),
                                startY = beamY - trailH,
                                endY = beamY + trailH * 0.35f
                            ),
                            topLeft = Offset(0f, beamY - trailH),
                            size = Size(size.width, trailH * 1.35f)
                        )
                        // Hairline delicate phosphor edge
                        drawRect(
                            color = beamColor.copy(alpha = (bandAlpha * 1.25f).coerceIn(0f, 0.095f)),
                            topLeft = Offset(0f, beamY - coreLineH * 0.5f),
                            size = Size(size.width, coreLineH)
                        )
                    }
                    if (!isBackgroundLayer) {
                        drawRect(brush = vignetteBrush)
                    }
                }
            }
    )
}

/**
 * Single-line text that pauses naturally so the user can read the start, then smoothly
 * glides horizontally (marquee) ONLY when it overflows its container bounds.
 */
@Composable
fun CyberMarqueeText(
    text: String,
    style: TextStyle,
    color: Color = BoneWhite,
    textAlign: TextAlign? = null,
    velocity: Dp = 28.dp,
    initialDelayMillis: Int = 2800,
    repeatDelayMillis: Int = 2600,
    modifier: Modifier = Modifier
) {
    val bilingualText = rememberBilingualText(text = text, role = BilingualTextRole.TITLE)
    val resolvedStyle = rememberBilingualStyle(baseStyle = style, text = text, role = BilingualTextRole.TITLE)
    Text(
        text = bilingualText,
        style = resolvedStyle,
        color = color,
        textAlign = textAlign,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        modifier = modifier.basicMarquee(
            iterations = Int.MAX_VALUE,
            repeatDelayMillis = repeatDelayMillis,
            initialDelayMillis = initialDelayMillis,
            spacing = MarqueeSpacing(44.dp),
            velocity = velocity
        )
    )
}

@Composable
fun CyberGlitchText(
    text: String,
    style: TextStyle,
    color: Color = BoneWhite,
    chronosActive: Boolean = false,
    maxLines: Int = 1,
    enableMarquee: Boolean = true,
    modifier: Modifier = Modifier
) {
    var glitchIntensity by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(text, chronosActive) {
        glitchIntensity = 1f
        delay(55)
        glitchIntensity = -0.65f
        delay(45)
        glitchIntensity = 0.35f
        delay(45)
        glitchIntensity = 0f
    }

    val chromaticShift = if (chronosActive) 2.0f + kotlin.math.abs(glitchIntensity) * 5f else glitchIntensity * 6.5f
    val marqueeModifier = if (enableMarquee && maxLines == 1) {
        Modifier.basicMarquee(
            iterations = Int.MAX_VALUE,
            repeatDelayMillis = 2600,
            initialDelayMillis = 2800,
            spacing = MarqueeSpacing(44.dp),
            velocity = 28.dp
        )
    } else {
        Modifier
    }

    Box(modifier = modifier) {
        if (kotlin.math.abs(chromaticShift) > 0.2f) {
            Text(
                text = text,
                style = style,
                color = NeonCyan.copy(alpha = if (chronosActive) 0.55f else 0.72f),
                maxLines = maxLines,
                softWrap = maxLines > 1,
                overflow = if (enableMarquee && maxLines == 1) TextOverflow.Clip else TextOverflow.Ellipsis,
                modifier = marqueeModifier.offset { IntOffset(-chromaticShift.roundToInt(), 0) }
            )
            Text(
                text = text,
                style = style,
                color = KatanaCrimson.copy(alpha = if (chronosActive) 0.68f else 0.72f),
                maxLines = maxLines,
                softWrap = maxLines > 1,
                overflow = if (enableMarquee && maxLines == 1) TextOverflow.Clip else TextOverflow.Ellipsis,
                modifier = marqueeModifier.offset { IntOffset(chromaticShift.roundToInt(), 0) }
            )
        }
        Text(
            text = text,
            style = style,
            color = color,
            maxLines = maxLines,
            softWrap = maxLines > 1,
            overflow = if (enableMarquee && maxLines == 1) TextOverflow.Clip else TextOverflow.Ellipsis,
            modifier = marqueeModifier
        )
    }
}

@Composable
fun CyberBadge(
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = false
) {
    val shape = remember { CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp) }
    val badgeStyle = rememberBilingualStyle(
        baseStyle = MaterialTheme.typography.labelSmall,
        text = label,
        role = BilingualTextRole.LABEL
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (filled) accentColor else accentColor.copy(alpha = 0.14f))
            .border(1.dp, accentColor.copy(alpha = if (filled) 1f else 0.75f), shape)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = badgeStyle,
            color = if (filled) VoidBlack else accentColor,
            maxLines = 1,
            softWrap = false
        )
    }
}
