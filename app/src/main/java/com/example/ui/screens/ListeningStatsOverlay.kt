package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import com.example.ui.icons.WalkmanIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AudioTrack
import com.example.model.TrackPlayStat
import com.example.ui.components.CyberBadge
import com.example.ui.components.CyberPanel
import com.example.ui.components.rememberCyberHaptics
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
import java.util.Locale

/**
 * Cyberpunk Terminal Listening Telemetry & Statistics Overlay.
 * Displays total listening hours/minutes, lossless percentage, top played tracks, and top artists.
 */
@Composable
fun ListeningStatsOverlay(
    tracks: List<AudioTrack>,
    playStats: Map<String, TrackPlayStat>,
    onPlayTrack: (AudioTrack) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberCyberHaptics()

    val summary = remember(tracks, playStats) {
        val byId = tracks.associateBy { it.id }
        val totalMs = playStats.values.sumOf { it.totalListenedMs }
        val totalPlays = playStats.values.sumOf { it.playCount }
        val losslessCount = tracks.count { it.isLossless }
        val losslessPct = if (tracks.isEmpty()) 0 else (losslessCount * 100 / tracks.size)

        val topTracks = playStats.values
            .filter { it.playCount > 0 || it.totalListenedMs > 0L }
            .sortedWith(compareByDescending<TrackPlayStat> { it.playCount }.thenByDescending { it.totalListenedMs })
            .mapNotNull { stat -> byId[stat.trackId]?.let { it to stat } }
            .take(10)

        val topArtists = playStats.values
            .mapNotNull { stat -> byId[stat.trackId]?.let { it.artist to stat } }
            .groupBy({ it.first }, { it.second })
            .map { (artist, list) ->
                Triple(artist, list.sumOf { it.playCount }, list.sumOf { it.totalListenedMs })
            }
            .sortedByDescending { it.third }
            .take(6)

        val recent = playStats.values
            .filter { it.lastPlayedEpochMs > 0L }
            .sortedByDescending { it.lastPlayedEpochMs }
            .mapNotNull { stat -> byId[stat.trackId] }
            .take(8)

        StatsViewData(totalMs, totalPlays, losslessPct, topTracks, topArtists, recent)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                            color = BoneWhite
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

            // KPI Summary Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatKpiCard(
                    label = "LISTEN TIME",
                    value = formatTotalDuration(summary.totalMs),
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
                        CyberPanel(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = NeonCyan.copy(alpha = 0.5f)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.stats_top_artists),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NeonCyan
                                )
                                val maxMs = summary.topArtists.first().third.coerceAtLeast(1L)
                                summary.topArtists.forEach { (artist, plays, listenMs) ->
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = artist.uppercase(),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = BoneWhite,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "${plays}X // ${formatTotalDuration(listenMs)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CyberYellow
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { (listenMs.toFloat() / maxMs.toFloat()).coerceIn(0.05f, 1f) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp),
                                            color = CyberYellow,
                                            trackColor = SteelBorder,
                                            gapSize = 0.dp,
                                            drawStopIndicator = {}
                                        )
                                    }
                                }
                            }
                        }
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
                                    text = "${track.artist} // ${formatTotalDuration(stat.totalListenedMs)}",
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
private fun StatKpiCard(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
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

private data class StatsViewData(
    val totalMs: Long,
    val totalPlays: Int,
    val losslessPct: Int,
    val topTracks: List<Pair<AudioTrack, TrackPlayStat>>,
    val topArtists: List<Triple<String, Int, Long>>,
    val recent: List<AudioTrack>
)

private fun formatTotalDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return when {
        hrs > 0L -> "${hrs}H ${mins}M"
        mins > 0L -> "${mins}M ${secs}S"
        else -> "${secs}S"
    }
}
