package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ListeningStatsCalculator
import com.example.data.StatsTimeRange
import com.example.data.TopGroupStat
import com.example.model.AudioTrack
import com.example.model.TrackPlayStat
import com.example.ui.components.CyberBadge
import com.example.ui.components.CyberPanel
import com.example.ui.components.StatsCardRenderer
import com.example.ui.components.rememberCyberHaptics
import com.example.ui.icons.WalkmanIcons
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelSlate
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Cyberpunk Terminal Listening Telemetry & Statistics Overlay.
 * Supports 7D / 30D / ALL time-range filtering, Top Artists, Top Albums, Top Tracks,
 * and sharing a 1080×1350 PNG telemetry report via FileProvider.
 */
@Composable
fun ListeningStatsOverlay(
    tracks: List<AudioTrack>,
    playStats: Map<String, TrackPlayStat>,
    onPlayTrack: (AudioTrack) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberCyberHaptics()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedRange by remember { mutableStateOf(StatsTimeRange.ALL) }
    var isSharing by remember { mutableStateOf(false) }

    val summary = remember(tracks, playStats, selectedRange) {
        ListeningStatsCalculator.calculate(tracks, playStats, selectedRange)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("listening_stats_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = WalkmanIcons.BarChart,
                        contentDescription = null,
                        tint = CyberYellow
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.stats_subtitle),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = NeonCyan
                        )
                        Text(
                            text = stringResource(R.string.stats_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = BoneWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clickable(enabled = !isSharing) {
                                haptics.confirm()
                                isSharing = true
                                scope.launch {
                                    StatsCardRenderer.renderAndShare(
                                        context = context,
                                        summary = summary,
                                        idroidMode = com.example.ui.theme.NeoThemeState.isIdroidMode
                                    )
                                    isSharing = false
                                }
                            }
                            .testTag("stats_share_card_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CutCornerShape(6.dp))
                                .background(PanelElevated)
                                .border(1.dp, NeonCyan.copy(alpha = 0.7f), CutCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = WalkmanIcons.Share,
                                contentDescription = stringResource(R.string.stats_share_card),
                                tint = NeonCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clickable {
                                haptics.click()
                                onDismiss()
                            }
                            .testTag("close_stats_button"),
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
                            Icon(
                                imageVector = WalkmanIcons.Close,
                                contentDescription = stringResource(R.string.cd_close_stats),
                                tint = BoneWhite
                            )
                        }
                    }
                }
            }

            // Time-range selector (7D / 30D / ALL)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatsTimeRange.entries.forEach { range ->
                    val active = selectedRange == range
                    val shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .height(36.dp)
                            .clip(shape)
                            .background(if (active) CyberYellow else PanelElevated)
                            .border(1.dp, if (active) BoneWhite else SteelBorder, shape)
                            .clickable {
                                haptics.tick()
                                selectedRange = range
                            }
                            .testTag("stats_range_${range.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when (range) {
                                StatsTimeRange.WEEK -> stringResource(R.string.stats_range_week)
                                StatsTimeRange.MONTH -> stringResource(R.string.stats_range_month)
                                StatsTimeRange.ALL -> stringResource(R.string.stats_range_all)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) VoidBlack else BoneWhite,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // KPI Summary Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatKpiCard(
                    label = "LISTEN TIME",
                    value = ListeningStatsCalculator.formatTotalDuration(summary.totalMs),
                    accent = CyberYellow,
                    modifier = Modifier.weight(1f)
                )
                StatKpiCard(
                    label = "PLAYS",
                    value = summary.totalPlays.toString(),
                    accent = NeonCyan,
                    modifier = Modifier.weight(1f)
                )
                StatKpiCard(
                    label = "LOSSLESS",
                    value = "${summary.losslessPct}%",
                    accent = SignalGreen,
                    modifier = Modifier.weight(1f)
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (summary.topArtists.isNotEmpty()) {
                    item {
                        TopGroupCard(
                            title = stringResource(R.string.stats_top_artists),
                            entries = summary.topArtists,
                            accent = NeonCyan,
                            barColor = CyberYellow,
                            testTag = "stats_top_artists_card"
                        )
                    }
                }

                if (summary.topAlbums.isNotEmpty()) {
                    item {
                        TopGroupCard(
                            title = stringResource(R.string.stats_top_albums),
                            entries = summary.topAlbums,
                            accent = CyberYellow,
                            barColor = NeonCyan,
                            testTag = "stats_top_albums_card"
                        )
                    }
                }

                item {
                    Text(
                        text = stringResource(R.string.stats_most_played),
                        style = MaterialTheme.typography.labelLarge,
                        color = CyberYellow,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                if (summary.topTracks.isEmpty()) {
                    item {
                        CyberPanel(modifier = Modifier.fillMaxWidth(), borderColor = SteelBorder) {
                            Text(
                                text = stringResource(R.string.stats_empty_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSteel,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    itemsIndexed(summary.topTracks) { idx, (track, stat) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CutCornerShape(6.dp))
                                .background(PanelSlate)
                                .border(1.dp, SteelBorder, CutCornerShape(6.dp))
                                .clickable {
                                    haptics.click()
                                    onPlayTrack(track)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = String.format(Locale.US, "%02d", idx + 1),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                                color = if (idx == 0) KatanaCrimson else CyberYellow
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title.uppercase(),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = BoneWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${track.artist} // ${ListeningStatsCalculator.formatTotalDuration(stat.totalListenedMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSteel,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            CyberBadge(label = "${stat.playCount}X", accentColor = NeonCyan)
                            Icon(
                                imageVector = WalkmanIcons.PlayArrow,
                                contentDescription = stringResource(R.string.cd_play_track),
                                tint = CyberYellow,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopGroupCard(
    title: String,
    entries: List<TopGroupStat>,
    accent: Color,
    barColor: Color,
    testTag: String
) {
    CyberPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        borderColor = accent.copy(alpha = 0.55f)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = accent
            )
            val maxMs = entries.first().totalListenedMs.coerceAtLeast(1L)
            entries.forEach { entry ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.name.uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = BoneWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (entry.subtitle.isNotBlank()) {
                                Text(
                                    text = entry.subtitle,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = MutedSteel,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = "${entry.playCount}X // ${ListeningStatsCalculator.formatTotalDuration(entry.totalListenedMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberYellow
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (entry.totalListenedMs.toFloat() / maxMs.toFloat()).coerceIn(0.05f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp),
                        color = barColor,
                        trackColor = SteelBorder,
                        gapSize = 0.dp,
                        drawStopIndicator = {}
                    )
                }
            }
        }
    }
}

@Composable
private fun StatKpiCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp))
            .background(PanelElevated)
            .border(1.dp, accent.copy(alpha = 0.6f), CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
            color = MutedSteel,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, fontWeight = FontWeight.Black),
            color = accent,
            maxLines = 1
        )
    }
}
