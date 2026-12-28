package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import kotlin.math.roundToInt

/**
 * Pure helper computing normalized scroll progress [0f..1f] from LazyListState metrics.
 */
internal fun computeFastScrollFraction(
    firstVisibleIndex: Int,
    visibleItemCount: Int,
    totalItemCount: Int
): Float {
    val scrollableRange = (totalItemCount - visibleItemCount).coerceAtLeast(1)
    if (totalItemCount <= visibleItemCount) return 0f
    return (firstVisibleIndex.toFloat() / scrollableRange.toFloat()).coerceIn(0f, 1f)
}

/**
 * Pure helper mapping a pointer Y coordinate inside the scroller track to [0f..1f],
 * accounting for the thumb's own height so the thumb stays clamped under the finger.
 */
internal fun computeFractionFromPointerY(
    pointerY: Float,
    trackHeightPx: Float,
    thumbHeightPx: Float
): Float {
    val usable = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
    return ((pointerY - thumbHeightPx * 0.5f) / usable).coerceIn(0f, 1f)
}

/**
 * Tactical draggable Fast-Scroller rail with bidirectional LazyListState sync,
 * unified tap-and-drag gesture handling, 48.dp touch target, and floating section bubble.
 */
@Composable
fun VaultFastScroller(
    itemCount: Int,
    listState: LazyListState? = null,
    minItemsToShow: Int = 10,
    labelAtIndex: (Int) -> String,
    onJumpToIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (itemCount < minItemsToShow) return

    val canScroll by remember(listState, itemCount) {
        derivedStateOf {
            if (listState == null) itemCount >= minItemsToShow
            else listState.canScrollForward || listState.canScrollBackward
        }
    }
    if (!canScroll) return

    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    var trackHeightPx by remember { mutableIntStateOf(1) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var lastIndex by remember { mutableIntStateOf(-1) }
    var bubbleLabel by remember { mutableStateOf("#") }

    val listFraction by remember(listState, itemCount) {
        derivedStateOf {
            if (listState == null) 0f
            else {
                val layout = listState.layoutInfo
                computeFastScrollFraction(
                    firstVisibleIndex = listState.firstVisibleItemIndex,
                    visibleItemCount = layout.visibleItemsInfo.size.coerceAtLeast(1),
                    totalItemCount = layout.totalItemsCount.coerceAtLeast(itemCount)
                )
            }
        }
    }
    val thumbFraction = if (isDragging) dragFraction else listFraction
    val isScrolling = listState?.isScrollInProgress == true
    val isActive = isDragging || isScrolling

    val railAlpha by animateFloatAsState(
        targetValue = if (isActive) 1f else 0.55f,
        animationSpec = tween(durationMillis = if (isActive) 110 else 360),
        label = "fast_scroller_alpha"
    )

    val thumbHeightDp = if (isDragging) 34.dp else 28.dp
    val thumbWidthDp = if (isDragging) 12.dp else 8.dp
    val thumbPx = with(density) { thumbHeightDp.toPx() }
    val bubbleSizePx = with(density) { 44.dp.toPx() }
    val latestLabelAtIndex by rememberUpdatedState(labelAtIndex)
    val latestOnJumpToIndex by rememberUpdatedState(onJumpToIndex)
    val latestItemCount by rememberUpdatedState(itemCount)

    fun handlePointerY(y: Float) {
        val count = latestItemCount
        if (count <= 1) return
        val frac = computeFractionFromPointerY(
            pointerY = y,
            trackHeightPx = trackHeightPx.coerceAtLeast(1).toFloat(),
            thumbHeightPx = thumbPx
        )
        dragFraction = frac
        val targetIdx = (frac * (count - 1)).roundToInt().coerceIn(0, count - 1)
        if (targetIdx != lastIndex) {
            val newLabel = latestLabelAtIndex(targetIdx).trim().ifBlank { "#" }.take(1).uppercase()
            if (newLabel != bubbleLabel) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            bubbleLabel = newLabel
            lastIndex = targetIdx
            latestOnJumpToIndex(targetIdx)
        }
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(48.dp)
            .alpha(railAlpha)
            .onSizeChanged { trackHeightPx = it.height.coerceAtLeast(1) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isDragging = true
                    handlePointerY(down.position.y)
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                        if (change != null && change.pressed) {
                            change.consume()
                            handlePointerY(change.position.y)
                        }
                    } while (event.changes.any { it.pressed })
                    isDragging = false
                    lastIndex = -1
                }
            }
            .testTag("vault_fast_scroller")
    ) {
        // Vertical rail line
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 6.dp, top = 12.dp, bottom = 12.dp)
                .fillMaxHeight()
                .width(if (isDragging) 3.dp else 2.dp)
                .background(if (isActive) NeonCyan.copy(alpha = 0.7f) else SteelBorder.copy(alpha = 0.6f))
        )

        val usablePx = (trackHeightPx - thumbPx).coerceAtLeast(0f)
        val thumbOffsetY = (thumbFraction * usablePx).roundToInt()

        // Draggable neon handle
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(x = 0, y = thumbOffsetY) }
                .padding(end = 2.dp)
                .size(width = thumbWidthDp, height = thumbHeightDp)
                .clip(CutCornerShape(3.dp))
                .background(if (isDragging) CyberYellow else NeonCyan.copy(alpha = 0.85f))
                .border(0.75.dp, BoneWhite.copy(alpha = 0.8f), CutCornerShape(3.dp))
                .testTag("vault_fast_scroller_thumb")
        )

        // Floating section letter bubble while dragging (clamped inside track bounds)
        val maxBubbleY = (trackHeightPx - bubbleSizePx).coerceAtLeast(0f).roundToInt()
        val bubbleY = (thumbOffsetY + ((thumbPx - bubbleSizePx) * 0.5f).roundToInt()).coerceIn(0, maxBubbleY)

        AnimatedVisibility(
            visible = isDragging,
            enter = fadeIn(tween(80)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset {
                    IntOffset(
                        x = with(density) { -48.dp.roundToPx() },
                        y = bubbleY
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CutCornerShape(8.dp))
                    .background(PanelElevated)
                    .border(1.5.dp, CyberYellow, CutCornerShape(8.dp))
                    .testTag("vault_fast_scroller_bubble"),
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
