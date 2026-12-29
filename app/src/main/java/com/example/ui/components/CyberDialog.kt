package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeoThemeState
import com.example.ui.theme.PanelSlate
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import com.example.util.HardwareProfile

/**
 * Reference-counted backdrop blur state so opening ANY popup dialog or menu anywhere in Walkman
 * blurs the underlying screen smoothly at 22.dp (API 31+) with zero manual wiring per screen.
 */
@Stable
class DialogBlurController {
    private var activeCount by mutableIntStateOf(0)

    val hasActiveDialog: Boolean
        get() = activeCount > 0

    fun acquire() {
        activeCount++
    }

    fun release() {
        activeCount = (activeCount - 1).coerceAtLeast(0)
    }
}

val LocalDialogBlurController = staticCompositionLocalOf<DialogBlurController?> { null }

@Composable
fun TrackBackdropBlurEffect(active: Boolean = true) {
    val controller = LocalDialogBlurController.current
    DisposableEffect(controller, active) {
        if (active && controller != null) {
            controller.acquire()
            onDispose { controller.release() }
        } else {
            onDispose { }
        }
    }
}

/**
 * Walkman theme-matched tactical cut-corner frosted modal dialog with glowing HUD frame
 * and automatic backdrop blur behind the dialog window.
 */
@Composable
fun CyberModalDialog(
    onDismissRequest: () -> Unit,
    accentColor: Color = CyberYellow,
    secondaryAccent: Color = NeonCyan,
    cutSize: Dp = 14.dp,
    maxWidth: Dp = 440.dp,
    title: @Composable BoxScope.() -> Unit,
    content: @Composable () -> Unit,
    confirmButton: (@Composable RowScope.() -> Unit)? = null,
    dismissButton: (@Composable RowScope.() -> Unit)? = null
) {
    TrackBackdropBlurEffect(active = true)

    val maxBodyHeight = (LocalConfiguration.current.screenHeightDp * 0.62f).coerceIn(240f, 520f).dp
    val shape = remember(cutSize) { cyberCutShape(cutSize) }
    val scrimAlpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.56f else 0.78f
    val chassisBg = remember(PanelSlate, ChassisDark) {
        Brush.verticalGradient(
            colors = listOf(
                PanelSlate.copy(alpha = 0.96f),
                ChassisDark.copy(alpha = 0.98f)
            )
        )
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        val isIdroid = NeoThemeState.isIdroidMode
        val revealProgress = remember { Animatable(if (isIdroid && HardwareProfile.current.enablePulseAnimations) 0f else 1f) }
        LaunchedEffect(isIdroid) {
            if (isIdroid && HardwareProfile.current.enablePulseAnimations) {
                revealProgress.snapTo(0f)
                revealProgress.animateTo(1f, tween(durationMillis = 200, easing = FastOutSlowInEasing))
            } else {
                revealProgress.snapTo(1f)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(VoidBlack.copy(alpha = scrimAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismissRequest
                )
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = maxWidth)
                    .graphicsLayer {
                        if (isIdroid) {
                            val p = revealProgress.value
                            alpha = p
                            scaleY = 0.86f + 0.14f * p
                            scaleX = 0.97f + 0.03f * p
                        }
                    }
                    .clip(shape)
                    .background(chassisBg)
                    .drawWithCache {
                        val outline = shape.createOutline(size, layoutDirection, this)
                        val stroke = Stroke(width = 1.5.dp.toPx())
                        val glowBrush = Brush.radialGradient(
                            colors = listOf(accentColor.copy(alpha = 0.14f), Color.Transparent),
                            center = Offset(size.width * 0.5f, 0f),
                            radius = (size.maxDimension * 0.85f).coerceAtLeast(1f)
                        )
                        val bLen = 14.dp.toPx()
                        val bInset = 3.dp.toPx()
                        val bStroke = 2.dp.toPx()
                        onDrawWithContent {
                            drawRect(brush = glowBrush)
                            drawContent()
                            drawOutline(
                                outline = outline,
                                color = accentColor.copy(alpha = 0.78f),
                                style = stroke
                            )
                            if (isIdroid) {
                                // Iconic MGSV L-shaped targeting reticles on modal corners
                                drawLine(secondaryAccent, Offset(bInset, bInset), Offset(bInset + bLen, bInset), bStroke)
                                drawLine(secondaryAccent, Offset(bInset, bInset), Offset(bInset, bInset + bLen), bStroke)
                                val brX = size.width - bInset
                                val brY = size.height - bInset
                                drawLine(secondaryAccent, Offset(brX - bLen, brY), Offset(brX, brY), bStroke)
                                drawLine(secondaryAccent, Offset(brX, brY - bLen), Offset(brX, brY), bStroke)
                            }
                        }
                    }
                    // Prevent clicks inside the dialog surface from dismissing via scrim
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                // Top tactical gradient rail matching active palette
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                ) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                secondaryAccent.copy(alpha = 0.75f),
                                accentColor,
                                secondaryAccent.copy(alpha = 0.75f)
                            )
                        ),
                        size = Size(size.width, size.height)
                    )
                }

                // Header slot
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
                    content = title
                )

                HorizontalDivider(
                    thickness = 1.dp,
                    color = SteelBorder.copy(alpha = 0.7f)
                )

                // Body slot
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxBodyHeight)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    content()
                }

                // Actions footer
                if (confirmButton != null || dismissButton != null) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = SteelBorder.copy(alpha = 0.55f)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(VoidBlack.copy(alpha = 0.35f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        dismissButton?.invoke(this)
                        confirmButton?.invoke(this)
                    }
                }
            }
        }
    }
}
