package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CutCornerShape
import com.example.ui.icons.WalkmanIcons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.LrcLyricsParser
import com.example.model.AudioTrack
import com.example.model.LyricLine
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.DimSteel
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelSlate
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Replaced-style CRT Terminal Synced Lyrics Viewer.
 * Highlights active .LRC line, auto-scrolls smoothly, supports tap-to-seek,
 * online LRCLIB auto-fetch, per-track ±timing sync offset, Cyber Lyrics Card sharing,
 * and manual .LRC import.
 */
@Composable
fun LyricsTerminalSheet(
    track: AudioTrack?,
    lyrics: List<LyricLine>,
    positionMsFlow: StateFlow<Long>,
    lyricsOffsetMs: Long = 0L,
    isFetchingOnline: Boolean = false,
    onSeekTo: (Long) -> Unit,
    onFetchOnlineClick: () -> Unit = {},
    onAdjustOffset: (Long) -> Unit = {},
    onResetOffset: () -> Unit = {},
    onImportLrcClick: () -> Unit,
    onFontScaleChange: (Float) -> Unit = { com.example.audio.AudioEngineBus.setLyricFontScale(it) },
    onHighContrastChange: (Boolean) -> Unit = { com.example.audio.AudioEngineBus.setLyricHighContrast(it) },
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val adjustedPosMs = (positionMs + lyricsOffsetMs).coerceAtLeast(0L)
    val activeIdx = LrcLyricsParser.findActiveLineIndex(lyrics, adjustedPosMs)
    val hasSyncedTimestamps = lyrics.any { it.timeMs >= 0L }

    var cardSelectMode by remember { mutableStateOf(false) }
    var selectedLineIndices by remember(track?.id, lyrics.size) { mutableStateOf<Set<Int>>(emptySet()) }
    var isRenderingCard by remember { mutableStateOf(false) }
    var copiedLyricIndex by remember { mutableStateOf<Int?>(null) }
    val lyricFontScale by com.example.audio.AudioEngineBus.lyricFontScale.collectAsStateWithLifecycle()
    val highContrastMode by com.example.audio.AudioEngineBus.lyricHighContrast.collectAsStateWithLifecycle()
    var autoScrollLocked by remember(track?.id) { mutableStateOf(false) }
    val haptics = rememberCyberHaptics()

    LaunchedEffect(copiedLyricIndex) {
        if (copiedLyricIndex != null) {
            kotlinx.coroutines.delay(1500L)
            copiedLyricIndex = null
        }
    }

    val cardBg = VoidBlack
    val cardPanel = ChassisDark
    val cardPrimary = CyberYellow
    val cardSecondary = NeonCyan
    val cardText = BoneWhite
    val cardMuted = MutedSteel
    val cardBorder = SteelBorder

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress && hasSyncedTimestamps && !cardSelectMode) {
            autoScrollLocked = true
        }
    }

    LaunchedEffect(activeIdx, lyrics.size, cardSelectMode, autoScrollLocked) {
        if (!cardSelectMode && !autoScrollLocked && activeIdx >= 0 && activeIdx < lyrics.size) {
            val target = (activeIdx - 2).coerceAtLeast(0)
            listState.animateScrollToItem(target)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.96f))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Terminal Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(if (cardSelectMode) R.string.lyrics_header_select_card else R.string.lyrics_header_subtitle),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = if (cardSelectMode) SignalGreen else CyberYellow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    CyberMarqueeText(
                        text = track?.title?.uppercase() ?: stringResource(R.string.lyrics_no_active_signal),
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        color = BoneWhite
                    )
                    Text(
                        text = track?.artist?.uppercase() ?: "—",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSteel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val headerChipHeight = 34.dp
                    val chipShape = CutCornerShape(4.dp)

                    if (lyrics.isNotEmpty() && track != null) {
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable {
                                    cardSelectMode = !cardSelectMode
                                    if (cardSelectMode && selectedLineIndices.isEmpty()) {
                                        val start = if (activeIdx in lyrics.indices) activeIdx else 0
                                        selectedLineIndices = (start until minOf(start + 3, lyrics.size)).toSet()
                                    }
                                }
                                .testTag("lyrics_card_mode_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(headerChipHeight)
                                    .clip(chipShape)
                                    .background(if (cardSelectMode) SignalGreen else PanelSlate)
                                    .border(1.dp, SignalGreen.copy(alpha = 0.8f), chipShape)
                                    .padding(horizontal = 9.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = WalkmanIcons.Share,
                                    contentDescription = stringResource(R.string.cd_share_lyrics_card),
                                    tint = if (cardSelectMode) VoidBlack else SignalGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stringResource(R.string.lyrics_btn_card),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = if (cardSelectMode) VoidBlack else SignalGreen,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    // Online LRCLIB Synced Fetch Button
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clickable(enabled = !isFetchingOnline && track != null, onClick = onFetchOnlineClick)
                            .testTag("fetch_online_lyrics_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .height(headerChipHeight)
                                .clip(chipShape)
                                .background(if (isFetchingOnline) CyberYellow.copy(alpha = 0.22f) else PanelSlate)
                                .border(1.dp, CyberYellow.copy(alpha = 0.78f), chipShape)
                                .padding(horizontal = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isFetchingOnline) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    color = CyberYellow,
                                    strokeWidth = 1.6.dp
                                )
                            } else {
                                Icon(
                                    imageVector = WalkmanIcons.CloudDownload,
                                    contentDescription = stringResource(R.string.cd_fetch_online_lyrics),
                                    tint = CyberYellow,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = if (isFetchingOnline) stringResource(R.string.lyrics_btn_syncing) else stringResource(R.string.lyrics_btn_online),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = CyberYellow,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clickable(onClick = onImportLrcClick)
                            .testTag("import_lrc_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .height(headerChipHeight)
                                .clip(chipShape)
                                .background(PanelSlate)
                                .border(1.dp, NeonCyan.copy(alpha = 0.7f), chipShape)
                                .padding(horizontal = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = WalkmanIcons.FileOpen,
                                contentDescription = stringResource(R.string.cd_import_lrc),
                                tint = NeonCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = ".LRC",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = NeonCyan,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clickable(onClick = onDismiss)
                            .testTag("close_lyrics_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 44.dp, height = headerChipHeight)
                                .clip(chipShape)
                                .background(PanelSlate)
                                .border(1.dp, SteelBorder, chipShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = WalkmanIcons.Close,
                                contentDescription = stringResource(R.string.cd_close_lyrics),
                                tint = BoneWhite,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Cyber Lyrics Card Share Bar (visible when CARD mode is active)
            if (cardSelectMode && track != null && lyrics.isNotEmpty()) {
                val chosen = selectedLineIndices.sorted().mapNotNull { lyrics.getOrNull(it)?.text }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CutCornerShape(5.dp))
                        .background(SignalGreen.copy(alpha = 0.12f))
                        .border(1.dp, SignalGreen.copy(alpha = 0.75f), CutCornerShape(5.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.lyrics_lines_selected, chosen.size),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = SignalGreen,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .clip(CutCornerShape(4.dp))
                            .background(if (chosen.isNotEmpty() && !isRenderingCard) SignalGreen else PanelElevated)
                            .border(1.dp, if (chosen.isNotEmpty()) BoneWhite else SteelBorder, CutCornerShape(4.dp))
                            .clickable(enabled = chosen.isNotEmpty() && !isRenderingCard) {
                                isRenderingCard = true
                                scope.launch {
                                    LyricsCardRenderer.renderAndShareCard(
                                        context = context,
                                        track = track,
                                        selectedLines = chosen,
                                        palette = LyricsCardRenderer.CardPalette(
                                            bg = cardBg,
                                            panel = cardPanel,
                                            primary = cardPrimary,
                                            secondary = cardSecondary,
                                            text = cardText,
                                            muted = cardMuted,
                                            border = cardBorder
                                        )
                                    )
                                    isRenderingCard = false
                                    cardSelectMode = false
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("lyrics_share_card_confirm_button")
                    ) {
                        Text(
                            text = stringResource(if (isRenderingCard) R.string.lyrics_rendering else R.string.lyrics_share_png_card),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (chosen.isNotEmpty() && !isRenderingCard) VoidBlack else MutedSteel
                        )
                    }
                }
            }

            // Precision Timing Offset Calibration Strip (visible when synced lyrics are loaded)
            if (hasSyncedTimestamps && !cardSelectMode) {
                val offsetSec = lyricsOffsetMs / 1000.0
                val offsetLabel = String.format(Locale.US, "%+.1fs", offsetSec)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CutCornerShape(5.dp))
                        .background(PanelSlate.copy(alpha = 0.88f))
                        .border(1.dp, SteelBorder, CutCornerShape(5.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = stringResource(R.string.lyrics_sync_label),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = MutedSteel
                    )
                    LyricsOffsetChip("-0.5s", { onAdjustOffset(-500L) }, "lyrics_offset_m500")
                    LyricsOffsetChip("-0.2s", { onAdjustOffset(-200L) }, "lyrics_offset_m200")
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CutCornerShape(4.dp))
                            .background(if (lyricsOffsetMs != 0L) SignalGreen.copy(alpha = 0.16f) else VoidBlack.copy(alpha = 0.4f))
                            .border(1.dp, if (lyricsOffsetMs != 0L) SignalGreen else SteelBorder, CutCornerShape(4.dp))
                            .clickable(onClick = onResetOffset)
                            .padding(vertical = 4.dp)
                            .testTag("lyrics_offset_reset"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = offsetLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (lyricsOffsetMs != 0L) SignalGreen else BoneWhite
                        )
                    }
                    LyricsOffsetChip("+0.2s", { onAdjustOffset(200L) }, "lyrics_offset_p200")
                    LyricsOffsetChip("+0.5s", { onAdjustOffset(500L) }, "lyrics_offset_p500")
                }
            }

            if (lyrics.isNotEmpty() && !cardSelectMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.lyrics_tap_copy_hint),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                        color = DimSteel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    LyricsOffsetChip(
                        label = stringResource(R.string.lyrics_font_smaller),
                        onClick = {
                            haptics.tick()
                            onFontScaleChange((lyricFontScale - 0.1f).coerceIn(0.85f, 1.45f))
                        },
                        tag = "lyrics_font_smaller"
                    )
                    LyricsOffsetChip(
                        label = stringResource(R.string.lyrics_font_larger),
                        onClick = {
                            haptics.tick()
                            onFontScaleChange((lyricFontScale + 0.1f).coerceIn(0.85f, 1.45f))
                        },
                        tag = "lyrics_font_larger"
                    )
                    Box(
                        modifier = Modifier
                            .clip(CutCornerShape(4.dp))
                            .background(if (highContrastMode) CyberYellow else PanelElevated)
                            .border(1.dp, if (highContrastMode) BoneWhite else SteelBorder, CutCornerShape(4.dp))
                            .clickable {
                                haptics.tick()
                                onHighContrastChange(!highContrastMode)
                            }
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                            .testTag("lyrics_contrast_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.lyrics_contrast_high),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = if (highContrastMode) VoidBlack else NeonCyan
                        )
                    }
                }
            }

            // Terminal Body
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp))
                    .background(ChassisDark)
                    .border(1.dp, SteelBorder, CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp))
            ) {
                if (lyrics.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(if (isFetchingOnline) R.string.lyrics_empty_fetching else R.string.lyrics_empty_none),
                            style = MaterialTheme.typography.titleMedium,
                            color = CyberYellow
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.lyrics_empty_hint),
                            style = MaterialTheme.typography.labelMedium,
                            color = MutedSteel
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CyberTacticalButton(
                                onClick = onFetchOnlineClick,
                                modifier = Modifier
                                    .height(46.dp)
                                    .testTag("empty_fetch_online_lyrics_button"),
                                containerColor = CyberYellow,
                                borderColor = BoneWhite,
                                cutSize = 8.dp
                            ) {
                                Text(
                                    text = stringResource(if (isFetchingOnline) R.string.lyrics_btn_fetching else R.string.lyrics_btn_fetch_online),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = VoidBlack,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }
                            CyberTacticalButton(
                                onClick = onImportLrcClick,
                                modifier = Modifier
                                    .height(46.dp)
                                    .testTag("empty_import_lrc_button"),
                                containerColor = PanelElevated,
                                borderColor = NeonCyan,
                                cutSize = 8.dp
                            ) {
                                Text(
                                    text = stringResource(R.string.lyrics_btn_import_lrc),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NeonCyan,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(lyrics) { idx, line ->
                            val isActive = idx == activeIdx
                            val isSynced = line.timeMs >= 0L
                            val isSelectedForCard = cardSelectMode && idx in selectedLineIndices
                            val isRecentlyCopied = copiedLyricIndex == idx
                            val textColor by animateColorAsState(
                                targetValue = when {
                                    isSelectedForCard -> SignalGreen
                                    isActive -> CyberYellow
                                    highContrastMode -> BoneWhite
                                    idx < activeIdx -> MutedSteel.copy(alpha = 0.6f)
                                    else -> BoneWhite.copy(alpha = 0.72f)
                                },
                                animationSpec = tween(220),
                                label = "lyricCol"
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CutCornerShape(4.dp))
                                    .background(
                                        when {
                                            isRecentlyCopied -> SignalGreen.copy(alpha = 0.22f)
                                            isSelectedForCard -> SignalGreen.copy(alpha = 0.16f)
                                            isActive -> CyberYellow.copy(alpha = 0.12f)
                                            else -> VoidBlack.copy(alpha = 0.25f)
                                        }
                                    )
                                    .border(
                                        width = if (isRecentlyCopied || isSelectedForCard || isActive) 1.dp else 0.5.dp,
                                        color = when {
                                            isRecentlyCopied -> SignalGreen
                                            isSelectedForCard -> SignalGreen
                                            isActive -> CyberYellow.copy(alpha = 0.7f)
                                            else -> SteelBorder.copy(alpha = 0.35f)
                                        },
                                        shape = CutCornerShape(4.dp)
                                    )
                                    .clickable {
                                        if (cardSelectMode) {
                                            selectedLineIndices = if (idx in selectedLineIndices) {
                                                selectedLineIndices - idx
                                            } else if (selectedLineIndices.size < 4) {
                                                selectedLineIndices + idx
                                            } else {
                                                selectedLineIndices
                                            }
                                        } else {
                                            val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                            cm?.setPrimaryClip(android.content.ClipData.newPlainText("Lyric Line", line.text))
                                            haptics.click()
                                            copiedLyricIndex = idx
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                if (cardSelectMode) {
                                    Text(
                                        text = if (isSelectedForCard) "[✓]" else "[ ]",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = if (isSelectedForCard) SignalGreen else MutedSteel
                                    )
                                } else if (isSynced) {
                                    Text(
                                        text = formatLyricTimestamp(line.timeMs),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = if (isActive) NeonCyan else DimSteel,
                                        modifier = Modifier
                                            .clip(CutCornerShape(3.dp))
                                            .clickable {
                                                haptics.tick()
                                                onSeekTo((line.timeMs - lyricsOffsetMs).coerceAtLeast(0L))
                                            }
                                            .padding(horizontal = 2.dp, vertical = 1.dp)
                                    )
                                }
                                Text(
                                    text = if (!cardSelectMode && isActive) ">_ ${line.text}" else line.text,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = ((if (isActive || isSelectedForCard) 15f else 13f) * lyricFontScale).sp,
                                        fontWeight = if (isActive || isSelectedForCard || highContrastMode) FontWeight.Bold else FontWeight.Normal,
                                        lineHeight = (20f * lyricFontScale).sp
                                    ),
                                    color = if (isRecentlyCopied) SignalGreen else textColor,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isRecentlyCopied) {
                                    Text(
                                        text = stringResource(R.string.lyrics_copied_toast),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                        color = SignalGreen,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
                CrtScanlineOverlay(chronosActive = false, bassEnergy = 0.15f)
                if (autoScrollLocked && hasSyncedTimestamps && !cardSelectMode && activeIdx in lyrics.indices) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                            .clip(CutCornerShape(6.dp))
                            .background(CyberYellow)
                            .border(1.dp, BoneWhite, CutCornerShape(6.dp))
                            .clickable {
                                haptics.click()
                                autoScrollLocked = false
                                scope.launch {
                                    listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("lyrics_sync_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = ">> ${stringResource(R.string.lyrics_sync_resume)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = VoidBlack,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsOffsetChip(
    label: String,
    onClick: () -> Unit,
    tag: String
) {
    Box(
        modifier = Modifier
            .clip(CutCornerShape(4.dp))
            .background(PanelElevated)
            .border(1.dp, SteelBorder, CutCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 4.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = NeonCyan
        )
    }
}

private fun formatLyricTimestamp(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "[%02d:%02d]", mins, secs)
}
