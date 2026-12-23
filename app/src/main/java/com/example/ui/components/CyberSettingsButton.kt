package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.icons.WalkmanIcons
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.PanelElevated

/**
 * Machined cyber-tactical Settings keycap with guaranteed 48.dp touch target,
 * metallic gradient housing, beveled accent border, corner LED indicator,
 * subtle radial ambient glow, and spring press scale + gear rotation feedback.
 */
@Composable
fun CyberSettingsButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = CyberYellow,
    keycapSize: Dp = 36.dp,
    iconSize: Dp = 19.dp,
    cutSize: Dp = 7.dp,
    testTag: String? = null
) {
    val haptics = rememberCyberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 560f),
        label = "settings_btn_scale"
    )
    val gearRotation by animateFloatAsState(
        targetValue = if (pressed) 42f else 0f,
        animationSpec = spring(dampingRatio = 0.66f, stiffness = 420f),
        label = "settings_gear_rot"
    )
    val borderColor by animateColorAsState(
        targetValue = if (pressed) accentColor else accentColor.copy(alpha = 0.72f),
        animationSpec = tween(durationMillis = 150),
        label = "settings_btn_border"
    )

    val shape = remember(cutSize) { cyberCutShape(cutSize) }
    val keycapBrush = remember(accentColor) {
        Brush.verticalGradient(
            colors = listOf(
                PanelElevated,
                ChassisDark
            )
        )
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = accentColor),
                role = Role.Button,
                onClick = {
                    haptics.click()
                    onClick()
                }
            )
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(keycapSize)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(shape)
                .background(keycapBrush)
                .drawWithCache {
                    val glow = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (pressed) 0.34f else 0.16f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                        radius = size.maxDimension * 0.68f
                    )
                    onDrawBehind {
                        drawRect(brush = glow)
                    }
                }
                .border(1.2.dp, borderColor, shape),
            contentAlignment = Alignment.Center
        ) {
            // Subtle top specular hairline for machined keycap depth
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = cutSize * 0.6f, vertical = 1.dp)
                    .height(1.dp)
                    .background(BoneWhite.copy(alpha = 0.18f))
            )

            // Micro status LED dot in top-start corner
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 4.dp, top = 4.dp)
                    .size(3.5.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = if (pressed) 1f else 0.78f))
            )

            Icon(
                imageVector = WalkmanIcons.Settings,
                contentDescription = stringResource(R.string.cd_settings),
                tint = accentColor,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        rotationZ = gearRotation
                    }
            )
        }
    }
}
