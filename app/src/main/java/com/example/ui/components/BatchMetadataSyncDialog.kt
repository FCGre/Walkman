package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MetadataSourceFilter
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import com.example.viewmodel.BatchSyncProgress

/**
 * Theme-matched backdrop-blurred modal for batch online cover art & tag syncing
 * across missing-art or multi-selected tracks using Tidal, Spotify, and iTunes.
 */
@Composable
fun BatchMetadataSyncDialog(
    targetCount: Int,
    missingCount: Int,
    progress: BatchSyncProgress,
    onStartSync: (source: MetadataSourceFilter, onlyMissingCoverOrArtist: Boolean) -> Unit,
    onCancelSync: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedSource by remember { mutableStateOf(MetadataSourceFilter.ALL) }
    var onlyMissing by remember { mutableStateOf(true) }

    CyberModalDialog(
        onDismissRequest = { if (!progress.isRunning) onDismiss() },
        accentColor = NeonCyan,
        secondaryAccent = CyberYellow,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.batch_sync_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = NeonCyan
                )
                Text(
                    text = "${if (onlyMissing) missingCount else targetCount} TRK",
                    style = MaterialTheme.typography.labelMedium,
                    color = CyberYellow
                )
            }
        },
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

            if (!progress.isRunning && !progress.isDone) {
                Text(
                    text = stringResource(R.string.batch_sync_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSteel
                )

                // Source provider chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MetadataSourceFilter.entries.forEach { src ->
                        val active = selectedSource == src
                        val accent = when (src) {
                            MetadataSourceFilter.TIDAL -> NeonCyan
                            MetadataSourceFilter.SPOTIFY -> SignalGreen
                            MetadataSourceFilter.ITUNES -> CyberYellow
                            MetadataSourceFilter.ALL -> BoneWhite
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .background(
                                    if (active) accent.copy(alpha = 0.2f) else PanelElevated,
                                    CutCornerShape(5.dp)
                                )
                                .border(
                                    1.dp,
                                    if (active) accent else SteelBorder,
                                    CutCornerShape(5.dp)
                                )
                                .clickable { selectedSource = src }
                                .testTag("batch_sync_src_${src.id.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = src.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = if (active) accent else MutedSteel,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Only missing cover/artist switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PanelElevated, CutCornerShape(6.dp))
                        .border(1.dp, SteelBorder, CutCornerShape(6.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.batch_sync_only_missing),
                            style = MaterialTheme.typography.labelLarge,
                            color = BoneWhite
                        )
                        Text(
                            text = stringResource(R.string.batch_sync_missing_count, missingCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSteel
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = onlyMissing,
                        onCheckedChange = { onlyMissing = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = VoidBlack,
                            checkedTrackColor = NeonCyan,
                            uncheckedThumbColor = MutedSteel,
                            uncheckedTrackColor = ChassisDark
                        ),
                        modifier = Modifier.testTag("batch_sync_only_missing_switch")
                    )
                }
            } else {
                // Live sync progress panel
                val fraction = if (progress.total > 0) {
                    (progress.processed.toFloat() / progress.total.toFloat()).coerceIn(0f, 1f)
                } else 1f

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PanelElevated, CutCornerShape(6.dp))
                        .border(1.dp, if (progress.isDone) SignalGreen else NeonCyan, CutCornerShape(6.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (progress.isDone) {
                            stringResource(R.string.batch_sync_done)
                        } else {
                            "${progress.processed} / ${progress.total} // ${progress.currentTitle}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (progress.isDone) SignalGreen else NeonCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = if (progress.isDone) SignalGreen else CyberYellow,
                        trackColor = ChassisDark,
                        gapSize = 0.dp,
                        drawStopIndicator = {}
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.batch_sync_stat_updated, progress.updated),
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalGreen
                        )
                        Text(
                            text = stringResource(R.string.batch_sync_stat_skipped, progress.skipped),
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSteel
                        )
                        Text(
                            text = stringResource(R.string.batch_sync_stat_failed, progress.failed),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (progress.failed > 0) KatanaCrimson else MutedSteel
                        )
                    }
                }
            }

            }
        },
        confirmButton = {
            if (progress.isRunning) {
                CyberTacticalButton(
                    onClick = onCancelSync,
                    modifier = Modifier
                        .height(44.dp)
                        .widthIn(min = 116.dp),
                    containerColor = PanelElevated,
                    borderColor = KatanaCrimson,
                    contentPadding = PaddingValues(horizontal = 22.dp),
                    testTag = "batch_sync_cancel_button"
                ) {
                    Text(
                        text = stringResource(R.string.batch_sync_cancel),
                        style = MaterialTheme.typography.labelLarge,
                        color = KatanaCrimson,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            } else if (progress.isDone) {
                CyberTacticalButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .height(44.dp)
                        .widthIn(min = 116.dp),
                    containerColor = SignalGreen,
                    borderColor = BoneWhite,
                    contentPadding = PaddingValues(horizontal = 22.dp),
                    testTag = "batch_sync_close_button"
                ) {
                    Text(
                        text = stringResource(R.string.batch_sync_close),
                        style = MaterialTheme.typography.labelLarge,
                        color = VoidBlack,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            } else {
                CyberTacticalButton(
                    onClick = { onStartSync(selectedSource, onlyMissing) },
                    modifier = Modifier
                        .height(44.dp)
                        .widthIn(min = 132.dp),
                    containerColor = NeonCyan,
                    borderColor = BoneWhite,
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    testTag = "batch_sync_start_button"
                ) {
                    Text(
                        text = stringResource(R.string.batch_sync_start),
                        style = MaterialTheme.typography.labelLarge,
                        color = VoidBlack,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        },
        dismissButton = if (!progress.isRunning && !progress.isDone) {
            {
                CyberTacticalButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .height(44.dp)
                        .widthIn(min = 104.dp),
                    containerColor = PanelElevated,
                    borderColor = SteelBorder,
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    testTag = "batch_sync_dismiss_button"
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        style = MaterialTheme.typography.labelLarge,
                        color = BoneWhite,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        } else {
            null
        }
    )
}
