package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.ui.icons.WalkmanIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.example.R
import com.example.model.AudioTrack
import com.example.ui.components.AnimatedMiniEqBars
import com.example.ui.components.CyberBadge
import com.example.ui.components.CyberMarqueeText
import com.example.ui.components.CyberModalDialog
import com.example.ui.components.CyberPanel
import com.example.ui.components.QueueHistorySection
import com.example.ui.components.cyberCutShape
import com.example.ui.components.formatDurationShort
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.DimSteel
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack

@Composable
fun QueueScreen(
    queue: List<AudioTrack>,
    currentTrackId: String?,
    isPlaying: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    onJumpToTrack: (AudioTrack) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onEditTrackTags: (AudioTrack) -> Unit = {},
    onToggleShuffle: () -> Unit,
    onReshuffleQueue: () -> Unit = {},
    onCycleRepeat: () -> Unit,
    undoRemovedTitle: String? = null,
    onUndoRemove: () -> Unit = {},
    onDismissUndo: () -> Unit = {},
    recentTracks: List<AudioTrack> = emptyList(),
    clearedQueueCount: Int = 0,
    onClearQueue: () -> Unit = {},
    onRestoreClearedQueue: () -> Unit = {},
    onSaveQueueAsPlaylist: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activeIdx = queue.indexOfFirst { it.id == currentTrackId }
    var showSavePlaylistDialog by remember { mutableStateOf(false) }
    var savePlaylistName by remember { mutableStateOf("") }
    var queueSearchQuery by remember { mutableStateOf("") }
    val filteredQueueEntries = remember(queue, queueSearchQuery) {
        val q = queueSearchQuery.trim()
        queue.mapIndexed { idx, track -> idx to track }
            .filter { (_, t) ->
                q.isEmpty() ||
                    t.title.contains(q, ignoreCase = true) ||
                    t.artist.contains(q, ignoreCase = true) ||
                    t.album.contains(q, ignoreCase = true)
            }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val compactWidth = maxWidth < 420.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .padding(horizontal = if (compactWidth) 10.dp else 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val queueHeaderActions: @Composable () -> Unit = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (compactWidth) Arrangement.End else Arrangement.Start
                ) {
                    if (shuffleEnabled) {
                        IconButton(
                            onClick = onReshuffleQueue,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("queue_reshuffle_button")
                        ) {
                            Icon(
                                imageVector = WalkmanIcons.Refresh,
                                contentDescription = stringResource(R.string.cd_reshuffle),
                                tint = CyberYellow
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggleShuffle,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("queue_shuffle_button")
                    ) {
                        Icon(
                            imageVector = WalkmanIcons.Shuffle,
                            contentDescription = stringResource(R.string.cd_shuffle),
                            tint = if (shuffleEnabled) NeonCyan else MutedSteel
                        )
                    }
                    IconButton(
                        onClick = onCycleRepeat,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("queue_repeat_button")
                    ) {
                        Icon(
                            imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) {
                                WalkmanIcons.RepeatOne
                            } else {
                                WalkmanIcons.Repeat
                            },
                            contentDescription = stringResource(R.string.cd_repeat),
                            tint = if (repeatMode != Player.REPEAT_MODE_OFF) CyberYellow else MutedSteel
                        )
                    }
                    if (queue.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                savePlaylistName = ""
                                showSavePlaylistDialog = true
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("queue_save_playlist_button")
                        ) {
                            Icon(
                                imageVector = WalkmanIcons.PlaylistAdd,
                                contentDescription = stringResource(R.string.queue_save_as_playlist),
                                tint = NeonCyan
                            )
                        }
                    }
                    if (queue.size > 1) {
                        IconButton(
                            onClick = onClearQueue,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("queue_clear_button")
                        ) {
                            Icon(
                                imageVector = WalkmanIcons.DeleteOutline,
                                contentDescription = stringResource(R.string.queue_clear_cd),
                                tint = KatanaCrimson
                            )
                        }
                    }
                }
            }

            if (compactWidth) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.queue_title),
                        style = MaterialTheme.typography.headlineLarge.copy(fontSize = 20.sp),
                        color = CyberYellow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        CyberMarqueeText(
                            text = "${stringResource(R.string.queue_subtitle)} // ${queue.size} ITEMS",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        queueHeaderActions()
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.queue_title),
                            style = MaterialTheme.typography.headlineLarge.copy(fontSize = 24.sp),
                            color = CyberYellow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        CyberMarqueeText(
                            text = "${stringResource(R.string.queue_subtitle)} // ${queue.size} ITEMS",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan
                        )
                    }
                    queueHeaderActions()
                }
            }

            QueueHistorySection(
                canRestoreClearedQueue = clearedQueueCount > 0,
                clearedQueueCount = clearedQueueCount,
                recentTracks = recentTracks,
                onRestoreClearedQueue = onRestoreClearedQueue,
                onPlayRecent = onJumpToTrack
            )

            // Compact Queue Search/Filter bar
            if (queue.size >= 4 || queueSearchQuery.isNotEmpty()) {
                OutlinedTextField(
                    value = queueSearchQuery,
                    onValueChange = { queueSearchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("queue_search_input"),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.queue_search_placeholder),
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSteel
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = WalkmanIcons.Search,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (queueSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { queueSearchQuery = "" }) {
                                Icon(
                                    imageVector = WalkmanIcons.Close,
                                    contentDescription = stringResource(R.string.action_close),
                                    tint = MutedSteel,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = BoneWhite),
                    shape = cyberCutShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyberYellow,
                        unfocusedBorderColor = SteelBorder,
                        focusedContainerColor = ChassisDark,
                        unfocusedContainerColor = ChassisDark,
                        cursorColor = CyberYellow
                    )
                )
            }

            val listState = rememberLazyListState()
            val listScope = rememberCoroutineScope()
            val haptics = LocalHapticFeedback.current
            val rowStepPx = with(LocalDensity.current) { 82.dp.toPx() }
            var draggingIndex by remember { mutableIntStateOf(-1) }
            var dragOffsetY by remember { mutableFloatStateOf(0f) }

            val activeVisibleInFiltered = remember(filteredQueueEntries, activeIdx) {
                filteredQueueEntries.indexOfFirst { it.first == activeIdx }
            }
            val showJumpToCurrent by remember(activeVisibleInFiltered, listState) {
                derivedStateOf {
                    if (activeVisibleInFiltered < 0) return@derivedStateOf false
                    val visible = listState.layoutInfo.visibleItemsInfo
                    if (visible.isEmpty()) return@derivedStateOf false
                    val first = visible.first().index
                    val last = visible.last().index
                    activeVisibleInFiltered < first || activeVisibleInFiltered > last
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = if (showJumpToCurrent) 64.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                itemsIndexed(
                    items = filteredQueueEntries,
                    key = { _, entry -> "${entry.second.id}_${entry.first}" },
                    contentType = { _, _ -> "queue_item" }
                ) { _, (index, track) ->
                    val isCurrent = track.id == currentTrackId
                    val isUpNext = activeIdx >= 0 && index == activeIdx + 1
                    val isDragging = draggingIndex == index
                    var swipeOffsetX by remember(track.id, index) { mutableFloatStateOf(0f) }
                    val animatedSwipeX by animateFloatAsState(
                        targetValue = swipeOffsetX,
                        label = "queue_swipe_x"
                    )
                    val swipeThresholdPx = with(LocalDensity.current) { 88.dp.toPx() }
                    val canMoveNext = !isCurrent && !isUpNext && activeIdx >= 0
                    val canRemove = queue.size > 1

                    Box(
                        modifier = Modifier
                            .then(if (isDragging) Modifier else Modifier.animateItem())
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 10f else 0f)
                    ) {
                        if (kotlin.math.abs(animatedSwipeX) > 4f) {
                            val swipingRight = animatedSwipeX > 0f
                            val bgTint = if (swipingRight) NeonCyan.copy(alpha = 0.24f) else KatanaCrimson.copy(alpha = 0.24f)
                            val borderTint = if (swipingRight) NeonCyan else KatanaCrimson
                            Row(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clip(cyberCutShape(8.dp))
                                    .background(bgTint)
                                    .border(1.dp, borderTint.copy(alpha = 0.7f), cyberCutShape(8.dp))
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = if (swipingRight) Arrangement.Start else Arrangement.End
                            ) {
                                Icon(
                                    imageVector = if (swipingRight) WalkmanIcons.QueueMusic else WalkmanIcons.DeleteOutline,
                                    contentDescription = if (swipingRight) "Play Next" else "Remove from Queue",
                                    tint = borderTint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        CyberPanel(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    translationX = animatedSwipeX
                                    if (isDragging) {
                                        translationY = dragOffsetY
                                        scaleX = 1.025f
                                        scaleY = 1.025f
                                        shadowElevation = 18f
                                    }
                                }
                                .pointerInput(index, activeIdx, queue.size, isCurrent) {
                                    detectHorizontalDragGestures(
                                        onDragEnd = {
                                            if (swipeOffsetX <= -swipeThresholdPx && canRemove) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onRemoveFromQueue(index)
                                            } else if (swipeOffsetX >= swipeThresholdPx && canMoveNext) {
                                                val targetIdx = if (index < activeIdx) activeIdx else (activeIdx + 1)
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onMoveQueueItem(index, targetIdx.coerceIn(0, queue.lastIndex))
                                            }
                                            swipeOffsetX = 0f
                                        },
                                        onDragCancel = { swipeOffsetX = 0f },
                                        onHorizontalDrag = { change, dragAmount ->
                                            val next = swipeOffsetX + dragAmount
                                            if ((next < 0f && canRemove) || (next > 0f && canMoveNext)) {
                                                change.consume()
                                                swipeOffsetX = next.coerceIn(-swipeThresholdPx * 1.4f, swipeThresholdPx * 1.4f)
                                            }
                                        }
                                    )
                                }
                            .pointerInput(queue.size) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        draggingIndex = index
                                        dragOffsetY = 0f
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDragEnd = {
                                        draggingIndex = -1
                                        dragOffsetY = 0f
                                    },
                                    onDragCancel = {
                                        draggingIndex = -1
                                        dragOffsetY = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        if (draggingIndex < 0) return@detectDragGesturesAfterLongPress
                                        dragOffsetY += dragAmount.y
                                        if (dragOffsetY > rowStepPx && draggingIndex < queue.lastIndex) {
                                            val from = draggingIndex
                                            val to = from + 1
                                            onMoveQueueItem(from, to)
                                            draggingIndex = to
                                            dragOffsetY -= rowStepPx
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        } else if (dragOffsetY < -rowStepPx && draggingIndex > 0) {
                                            val from = draggingIndex
                                            val to = from - 1
                                            onMoveQueueItem(from, to)
                                            draggingIndex = to
                                            dragOffsetY += rowStepPx
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                )
                            }
                            .clickable { onJumpToTrack(track) }
                            .testTag("queue_item_$index"),
                        borderColor = when {
                            isDragging -> NeonCyan
                            isCurrent -> CyberYellow
                            isUpNext -> NeonCyan.copy(alpha = 0.7f)
                            else -> SteelBorder
                        },
                        glowAccent = if (isDragging) NeonCyan else if (isCurrent) CyberYellow else null,
                        pulseBorder = isCurrent && isPlaying && !isDragging,
                        cutSize = 8.dp
                    ) {
                        var showRowMenu by remember(track.id, index) { mutableStateOf(false) }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Subtle 3-bar tactical drag handle cue (long-press row to reorder)
                            Canvas(
                                modifier = Modifier
                                    .size(width = 10.dp, height = 18.dp)
                            ) {
                                val lineColor = if (isDragging) NeonCyan else DimSteel.copy(alpha = 0.85f)
                                val sw = 1.6.dp.toPx()
                                listOf(0.2f, 0.5f, 0.8f).forEach { frac ->
                                    val y = size.height * frac
                                    drawLine(
                                        color = lineColor,
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = sw,
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                            Text(
                                text = String.format(java.util.Locale.US, "%02d", index + 1),
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
                                color = if (isCurrent) CyberYellow else if (isUpNext) NeonCyan else MutedSteel,
                                modifier = Modifier.width(20.dp),
                                maxLines = 1,
                                softWrap = false
                            )

                            Box(
                                modifier = Modifier
                                    .size(if (compactWidth) 44.dp else 48.dp)
                                    .clip(cyberCutShape(6.dp))
                                    .border(1.dp, if (isCurrent) CyberYellow else SteelBorder, cyberCutShape(6.dp))
                            ) {
                                if (track.artworkUri != null) {
                                    val ctx = LocalContext.current
                                    val req = remember(track.artworkUri) {
                                        ImageRequest.Builder(ctx)
                                            .data(track.artworkUri)
                                            .size(160)
                                            .build()
                                    }
                                    AsyncImage(
                                        model = req,
                                        contentDescription = stringResource(R.string.cd_album_art),
                                        error = painterResource(id = R.drawable.img_walkman_cover_thumb),
                                        placeholder = painterResource(id = R.drawable.img_walkman_cover_thumb),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_walkman_cover_thumb),
                                        contentDescription = stringResource(R.string.cd_album_art),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                if (isCurrent) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(VoidBlack.copy(alpha = 0.55f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AnimatedMiniEqBars(isPlaying = isPlaying, accentColor = CyberYellow)
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                CyberMarqueeText(
                                    text = track.title.uppercase(),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = if (compactWidth) 13.5.sp else 14.5.sp
                                    ),
                                    color = if (isCurrent) CyberYellow else BoneWhite
                                )
                                CyberMarqueeText(
                                    text = track.artist,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontSize = if (compactWidth) 11.5.sp else 12.sp
                                    ),
                                    color = if (isCurrent) BoneWhite.copy(alpha = 0.85f) else MutedSteel
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isUpNext) {
                                        CyberBadge(label = "NEXT", accentColor = NeonCyan, filled = true)
                                    }
                                    CyberBadge(
                                        label = if (track.isCueChapter) "${track.formatLabel} CUE" else track.formatLabel,
                                        accentColor = if (track.isLossless) NeonCyan else CyberYellow
                                    )
                                    Text(
                                        text = formatDurationShort(track.durationMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedSteel,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                }
                            }

                            // Single clean 48.dp overflow button keeps title/artist spacious and readable
                            Box {
                                IconButton(
                                    onClick = { showRowMenu = true },
                                    modifier = Modifier.testTag("queue_item_menu_$index")
                                ) {
                                    Icon(
                                        imageVector = WalkmanIcons.MoreVert,
                                        contentDescription = stringResource(R.string.cd_track_options),
                                        tint = if (isCurrent) CyberYellow else BoneWhite,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showRowMenu,
                                    onDismissRequest = { showRowMenu = false },
                                    containerColor = ChassisDark,
                                    modifier = Modifier.border(
                                        1.dp,
                                        CyberYellow.copy(alpha = 0.65f),
                                        CutCornerShape(6.dp)
                                    )
                                ) {
                                    DropdownMenuItem(
                                        enabled = index > 0,
                                        text = {
                                            Text(
                                                text = stringResource(R.string.cd_move_up),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (index > 0) BoneWhite else DimSteel
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = WalkmanIcons.KeyboardArrowUp,
                                                contentDescription = null,
                                                tint = if (index > 0) BoneWhite else DimSteel,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        onClick = {
                                            showRowMenu = false
                                            onMoveQueueItem(index, index - 1)
                                        },
                                        modifier = Modifier.testTag("queue_up_$index")
                                    )
                                    DropdownMenuItem(
                                        enabled = index < queue.lastIndex,
                                        text = {
                                            Text(
                                                text = stringResource(R.string.cd_move_down),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (index < queue.lastIndex) BoneWhite else DimSteel
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = WalkmanIcons.KeyboardArrowDown,
                                                contentDescription = null,
                                                tint = if (index < queue.lastIndex) BoneWhite else DimSteel,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        onClick = {
                                            showRowMenu = false
                                            onMoveQueueItem(index, index + 1)
                                        },
                                        modifier = Modifier.testTag("queue_down_$index")
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = stringResource(R.string.cd_edit_tags),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = NeonCyan
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = WalkmanIcons.Edit,
                                                contentDescription = null,
                                                tint = NeonCyan,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        onClick = {
                                            showRowMenu = false
                                            onEditTrackTags(track)
                                        },
                                        modifier = Modifier.testTag("queue_edit_tags_$index")
                                    )
                                    DropdownMenuItem(
                                        enabled = queue.size > 1,
                                        text = {
                                            Text(
                                                text = stringResource(R.string.cd_remove_queue),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (queue.size > 1) KatanaCrimson else DimSteel
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = WalkmanIcons.DeleteOutline,
                                                contentDescription = null,
                                                tint = if (queue.size > 1) KatanaCrimson else DimSteel,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        onClick = {
                                            showRowMenu = false
                                            onRemoveFromQueue(index)
                                        },
                                        modifier = Modifier.testTag("queue_remove_$index")
                                    )
                                }
                            }
                        }
                    }
                    }
                }
            }

            // Floating Jump-to-Current chip when active track is scrolled out of view
            androidx.compose.animation.AnimatedVisibility(
                visible = showJumpToCurrent,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 4.dp, bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(40.dp)
                        .clip(cyberCutShape(8.dp))
                        .background(CyberYellow)
                        .border(1.2.dp, BoneWhite, cyberCutShape(8.dp))
                        .clickable {
                            if (activeVisibleInFiltered >= 0) {
                                listScope.launch {
                                    listState.animateScrollToItem(activeVisibleInFiltered)
                                }
                            }
                        }
                        .padding(horizontal = 12.dp)
                        .testTag("queue_jump_current_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = WalkmanIcons.PlayArrow,
                        contentDescription = null,
                        tint = VoidBlack,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.queue_jump_current),
                        style = MaterialTheme.typography.labelMedium,
                        color = VoidBlack,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            }

            AnimatedVisibility(
                visible = undoRemovedTitle != null,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 }
            ) {
                undoRemovedTitle?.let { removedTitle ->
                    CyberPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("queue_undo_banner"),
                        borderColor = NeonCyan,
                        glowAccent = NeonCyan,
                        cutSize = 8.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "$removedTitle • ${stringResource(R.string.undo_removed_queue)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = BoneWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onUndoRemove,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("queue_undo_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.undo_action),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CyberYellow
                                )
                            }
                            IconButton(
                                onClick = onDismissUndo,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("queue_undo_dismiss")
                            ) {
                                Icon(
                                    imageVector = WalkmanIcons.Close,
                                    contentDescription = stringResource(R.string.action_close),
                                    tint = MutedSteel,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showSavePlaylistDialog) {
            CyberModalDialog(
                onDismissRequest = { showSavePlaylistDialog = false },
                accentColor = NeonCyan,
                secondaryAccent = CyberYellow,
                title = {
                    Text(
                        text = stringResource(R.string.queue_save_playlist_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = NeonCyan
                    )
                },
                content = {
                    OutlinedTextField(
                        value = savePlaylistName,
                        onValueChange = { savePlaylistName = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.queue_save_as_playlist)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("queue_save_playlist_input")
                    )
                },
                confirmButton = {
                    TextButton(
                        enabled = savePlaylistName.isNotBlank(),
                        onClick = {
                            onSaveQueueAsPlaylist(savePlaylistName)
                            showSavePlaylistDialog = false
                        },
                        modifier = Modifier.testTag("queue_save_playlist_confirm")
                    ) {
                        Text(stringResource(R.string.dsp_slot_save), color = CyberYellow)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showSavePlaylistDialog = false }) {
                        Text(stringResource(R.string.dialog_cancel), color = MutedSteel)
                    }
                }
            )
        }
    }
}
