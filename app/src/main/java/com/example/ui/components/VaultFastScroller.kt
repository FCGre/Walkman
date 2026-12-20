package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import kotlin.math.roundToInt

/**
 * Tactical draggable Fast-Scroller rail with a floating section-letter bubble
 * for smooth navigation inside large audio libraries (1,000+ tracks).
 */
@Composable
fun VaultFastScroller(
    itemCount: Int,
    labelAtIndex: (Int) -> String,
    onJumpToIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (itemCount < 20) return

    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    var trackHeightPx by remember { mutableIntStateOf(1) }
    var isDragging by remember { mutableStateOf(false) }
    var thumbFraction by remember { mutableFloatStateOf(0f) }
    var lastIndex by remember { mutableIntStateOf(-1) }
    var bubbleLabel by remember { mutableStateOf("#") }

    fun handlePointerY(y: Float) {
        val frac = (y / trackHeightPx.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        thumbFraction = frac
        val targetIdx = (frac * (itemCount - 1)).roundToInt().coerceIn(0, itemCount - 1)
        if (targetIdx != lastIndex) {
            val newLabel = labelAtIndex(targetIdx).ifBlank { "#" }.take(1).uppercase()
            if (newLabel != bubbleLabel) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            bubbleLabel = newLabel
            lastIndex = targetIdx
            onJumpToIndex(targetIdx)
        }
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(36.dp)
            .onSizeChanged { trackHeightPx = it.height.coerceAtLeast(1) }
            .pointerInput(itemCount) {
                detectTapGestures { offset ->
                    isDragging = true
                    handlePointerY(offset.y)
                    isDragging = false
                }
            }
            .pointerInput(itemCount) {
                detectDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        handlePointerY(offset.y)
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onDrag = { change, _ ->
                        change.consume()
                        handlePointerY(change.position.y)
                    }
                )
            }
            .testTag("vault_fast_scroller")
    ) {
        // Vertical rail line
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 6.dp, top = 14.dp, bottom = 14.dp)
                .fillMaxHeight()
                .width(2.dp)
                .background(if (isDragging) NeonCyan.copy(alpha = 0.65f) else SteelBorder.copy(alpha = 0.55f))
        )

        val thumbPx = with(density) { 26.dp.toPx() }
        val usablePx = (trackHeightPx - thumbPx).coerceAtLeast(0f)
        val thumbOffsetY = (thumbFraction * usablePx).roundToInt()

        // Draggable neon handle
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(x = 0, y = thumbOffsetY) }
                .padding(end = 2.dp)
                .size(width = 10.dp, height = 26.dp)
                .clip(CutCornerShape(3.dp))
                .background(if (isDragging) CyberYellow else NeonCyan.copy(alpha = 0.72f))
                .border(0.75.dp, BoneWhite.copy(alpha = 0.7f), CutCornerShape(3.dp))
        )

        // Floating section letter bubble while dragging
        AnimatedVisibility(
            visible = isDragging,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset {
                    IntOffset(
                        x = with(density) { -42.dp.roundToPx() },
                        y = (thumbOffsetY - with(density) { 8.dp.roundToPx() }).coerceAtLeast(0)
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CutCornerShape(8.dp))
                    .background(PanelElevated)
                    .border(1.4.dp, CyberYellow, CutCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = bubbleLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = CyberYellow
                )
            }
        }
    }
}
