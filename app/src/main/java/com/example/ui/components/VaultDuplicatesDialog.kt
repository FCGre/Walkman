package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.DuplicateTrackGroup
import com.example.model.AudioTrack
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.DimSteel
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder

/**
 * Dialog presenting detected duplicate tracks grouped by title/artist/duration
 * with quality ranking and one-tap deletion of lower-quality extras.
 */
@Composable
fun VaultDuplicatesDialog(
    groups: List<DuplicateTrackGroup>,
    onDeleteExtras: (List<AudioTrack>) -> Unit,
    onPlayTrack: (AudioTrack) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberCyberHaptics()
    val allExtras = groups.flatMap { it.duplicates }

    CyberModalDialog(
        onDismissRequest = onDismiss,
        accentColor = CyberYellow,
        secondaryAccent = KatanaCrimson,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.vault_dups_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = CyberYellow,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${allExtras.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (allExtras.isNotEmpty()) KatanaCrimson else SignalGreen
                )
            }
        },
        content = {
            if (groups.isEmpty()) {
                Text(
                    text = stringResource(R.string.vault_dups_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = SignalGreen,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(groups, key = { it.key }) { group ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CutCornerShape(6.dp))
                                .background(PanelElevated)
                                .border(1.dp, SteelBorder, CutCornerShape(6.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPlayTrack(group.bestTrack) },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${group.bestTrack.title} · ${group.bestTrack.formatLabel}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = BoneWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = stringResource(R.string.vault_dups_keep),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    color = SignalGreen
                                )
                            }
                            group.duplicates.forEach { dup ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${dup.formatLabel} · ${dup.bitrateKbps} kbps · ${formatDurationShort(dup.durationMs)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = DimSteel,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(CutCornerShape(4.dp))
                                            .border(0.8.dp, KatanaCrimson.copy(alpha = 0.7f), CutCornerShape(4.dp))
                                            .clickable {
                                                haptics.warning()
                                                onDeleteExtras(listOf(dup))
                                            }
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                            .testTag("dup_delete_${dup.id}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = stringResource(R.string.action_delete),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                            color = KatanaCrimson
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (allExtras.isNotEmpty()) {
                TextButton(
                    onClick = {
                        haptics.warning()
                        onDeleteExtras(allExtras)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("vault_dups_delete_all_btn")
                ) {
                    Text(
                        text = stringResource(R.string.vault_dups_clean_all, allExtras.size),
                        color = KatanaCrimson
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptics.click()
                    onDismiss()
                },
                modifier = Modifier.testTag("vault_dups_close_btn")
            ) {
                Text(stringResource(R.string.action_close), color = NeonCyan)
            }
        }
    )
}
