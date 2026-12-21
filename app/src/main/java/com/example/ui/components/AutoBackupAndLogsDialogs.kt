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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.WalkmanAutoBackup
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.DimSteel
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import com.example.util.ServiceLifecycleLog
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Dialog listing rotating local JSON auto-backup snapshots with 1-tap restore.
 */
@Composable
fun AutoBackupRestoreDialog(
    onRestoreSnapshot: (File) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptics = rememberCyberHaptics()
    var snapshots by remember { mutableStateOf(WalkmanAutoBackup.listSnapshots(context)) }
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US) }

    CyberModalDialog(
        onDismissRequest = onDismiss,
        accentColor = SignalGreen,
        secondaryAccent = NeonCyan,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.auto_backup_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = SignalGreen,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${snapshots.size}/${WalkmanAutoBackup.MAX_SNAPSHOTS}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSteel
                )
            }
        },
        content = {
            if (snapshots.isEmpty()) {
                Text(
                    text = stringResource(R.string.auto_backup_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSteel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(snapshots, key = { it.name }) { file ->
                        val reason = file.nameWithoutExtension
                            .substringAfterLast('_', "auto")
                            .uppercase(Locale.US)
                        val sizeKb = String.format(Locale.US, "%.1f KB", file.length() / 1024f)
                        val ts = dateFmt.format(Date(file.lastModified()))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CutCornerShape(6.dp))
                                .background(PanelElevated)
                                .border(1.dp, SteelBorder, CutCornerShape(6.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = reason,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = BoneWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$ts · $sizeKb",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    color = DimSteel,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CutCornerShape(4.dp))
                                    .background(SignalGreen.copy(alpha = 0.16f))
                                    .border(1.dp, SignalGreen.copy(alpha = 0.72f), CutCornerShape(4.dp))
                                    .clickable {
                                        haptics.confirm()
                                        onRestoreSnapshot(file)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("auto_backup_restore_${file.nameWithoutExtension}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.auto_backup_restore_btn),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = SignalGreen,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    haptics.click()
                    snapshots = WalkmanAutoBackup.listSnapshots(context)
                },
                modifier = Modifier.testTag("auto_backup_refresh_btn")
            ) {
                Text(stringResource(R.string.service_log_refresh), color = NeonCyan)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptics.click()
                    onDismiss()
                },
                modifier = Modifier.testTag("auto_backup_close_btn")
            ) {
                Text(stringResource(R.string.action_close), color = MutedSteel)
            }
        }
    )
}

/**
 * Live tail viewer dialog for [ServiceLifecycleLog] playback, route, and crossfade events.
 */
@Composable
fun ServiceLifecycleLogDialog(
    onDismiss: () -> Unit
) {
    val haptics = rememberCyberHaptics()
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var lines by remember { mutableStateOf(ServiceLifecycleLog.snapshot().asReversed()) }
    var copiedFeedback by remember { mutableStateOf(false) }

    CyberModalDialog(
        onDismissRequest = onDismiss,
        accentColor = NeonCyan,
        secondaryAccent = CyberYellow,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.service_log_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = NeonCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${lines.size} EVT",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSteel
                )
            }
        },
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (lines.isEmpty()) {
                    Text(
                        text = stringResource(R.string.service_log_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSteel,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .clip(CutCornerShape(6.dp))
                            .background(VoidBlack)
                            .border(1.dp, SteelBorder, CutCornerShape(6.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(lines) { entry ->
                            val color = when {
                                entry.contains("ERR") || entry.contains("FAIL") -> KatanaCrimson
                                entry.contains("DEVICE_") -> CyberYellow
                                entry.contains("XFADE_") || entry.contains("AUTO_BACKUP") -> SignalGreen
                                else -> BoneWhite.copy(alpha = 0.9f)
                            }
                            Text(
                                text = entry,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.5.sp,
                                    lineHeight = 13.sp
                                ),
                                color = color
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TextButton(
                        onClick = {
                            haptics.click()
                            lines = ServiceLifecycleLog.snapshot().asReversed()
                            copiedFeedback = false
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("service_log_refresh_btn")
                    ) {
                        Text(stringResource(R.string.service_log_refresh), color = NeonCyan, maxLines = 1)
                    }
                    TextButton(
                        onClick = {
                            haptics.confirm()
                            clipboard.setText(AnnotatedString(lines.joinToString("\n")))
                            copiedFeedback = true
                        },
                        enabled = lines.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("service_log_copy_btn")
                    ) {
                        Text(
                            text = stringResource(
                                if (copiedFeedback) R.string.service_log_copied else R.string.service_log_copy
                            ),
                            color = if (lines.isNotEmpty()) SignalGreen else DimSteel,
                            maxLines = 1
                        )
                    }
                    TextButton(
                        onClick = {
                            haptics.warning()
                            ServiceLifecycleLog.clear()
                            lines = emptyList()
                            copiedFeedback = false
                        },
                        enabled = lines.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("service_log_clear_btn")
                    ) {
                        Text(
                            text = stringResource(R.string.service_log_clear),
                            color = if (lines.isNotEmpty()) KatanaCrimson else DimSteel,
                            maxLines = 1
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    haptics.click()
                    onDismiss()
                },
                modifier = Modifier.testTag("service_log_close_btn")
            ) {
                Text(stringResource(R.string.action_close), color = CyberYellow)
            }
        },
        dismissButton = {}
    )
}
