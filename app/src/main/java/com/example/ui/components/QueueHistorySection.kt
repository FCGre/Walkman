package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.DimSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack

/**
 * Compact queue recovery & recently played history strip for QueueScreen.
 */
@Composable
fun QueueHistorySection(
    canRestoreClearedQueue: Boolean,
    clearedQueueCount: Int,
    recentTracks: List<AudioTrack>,
    onRestoreClearedQueue: () -> Unit,
    onPlayRecent: (AudioTrack) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!canRestoreClearedQueue && recentTracks.isEmpty()) return
    val shape = CutCornerShape(5.dp)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (canRestoreClearedQueue && clearedQueueCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(CyberYellow.copy(alpha = 0.14f))
                    .border(1.dp, CyberYellow.copy(alpha = 0.72f), shape)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.queue_restore_cleared_label, clearedQueueCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = BoneWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CutCornerShape(4.dp))
                        .background(CyberYellow)
                        .clickable(onClick = onRestoreClearedQueue)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("queue_restore_cleared_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.undo_action),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = VoidBlack,
                        maxLines = 1
                    )
                }
            }
        }

        if (recentTracks.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.queue_recent_title),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = DimSteel
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    recentTracks.forEach { tr ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(shape)
                                .background(PanelElevated)
                                .border(0.8.dp, SteelBorder, shape)
                                .clickable { onPlayRecent(tr) }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                .testTag("queue_recent_${tr.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tr.title,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = NeonCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
