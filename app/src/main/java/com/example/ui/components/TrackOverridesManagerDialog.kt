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
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.DimSteel
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder
import java.util.Locale

data class TrackOverrideSummaryItem(
    val key: String,
    val title: String,
    val detail: String,
    val kind: Kind
) {
    enum class Kind { SPEED, TRACK_PRESET, ALBUM_PRESET, AB_LOOP }
}

/**
 * Unified manager dialog displaying all saved per-track speeds, track/album bound DSP presets,
 * and persistent A-B loops with one-tap removal or clear-all.
 */
@Composable
fun TrackOverridesManagerDialog(
    itemsList: List<TrackOverrideSummaryItem>,
    onRemoveItem: (TrackOverrideSummaryItem) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberCyberHaptics()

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
                    text = stringResource(R.string.overrides_mgr_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = NeonCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${itemsList.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (itemsList.isNotEmpty()) CyberYellow else SignalGreen
                )
            }
        },
        content = {
            if (itemsList.isEmpty()) {
                Text(
                    text = stringResource(R.string.overrides_mgr_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = DimSteel,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(itemsList, key = { "${it.kind.name}_${it.key}" }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CutCornerShape(5.dp))
                                .background(PanelElevated)
                                .border(1.dp, SteelBorder, CutCornerShape(5.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = BoneWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.detail,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = when (item.kind) {
                                        TrackOverrideSummaryItem.Kind.SPEED -> CyberYellow
                                        TrackOverrideSummaryItem.Kind.TRACK_PRESET -> NeonCyan
                                        TrackOverrideSummaryItem.Kind.ALBUM_PRESET -> SignalGreen
                                        TrackOverrideSummaryItem.Kind.AB_LOOP -> BoneWhite
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CutCornerShape(4.dp))
                                    .border(0.8.dp, KatanaCrimson.copy(alpha = 0.7f), CutCornerShape(4.dp))
                                    .clickable {
                                        haptics.click()
                                        onRemoveItem(item)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                    .testTag("override_remove_${item.kind.name}_${item.key}"),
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
        },
        confirmButton = {
            if (itemsList.isNotEmpty()) {
                TextButton(
                    onClick = {
                        haptics.warning()
                        onClearAll()
                    },
                    modifier = Modifier.testTag("overrides_clear_all_btn")
                ) {
                    Text(stringResource(R.string.overrides_mgr_clear_all), color = KatanaCrimson)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptics.click()
                    onDismiss()
                },
                modifier = Modifier.testTag("overrides_close_btn")
            ) {
                Text(stringResource(R.string.action_close), color = NeonCyan)
            }
        }
    )
}

fun buildOverrideSummaryItems(
    titleById: (String) -> String,
    speedMap: Map<String, Float>,
    trackPresetMap: Map<String, String>,
    albumPresetMap: Map<String, String>,
    savedLoops: Map<String, Pair<Long, Long>>
): List<TrackOverrideSummaryItem> = buildList {
    speedMap.forEach { (id, sp) ->
        add(
            TrackOverrideSummaryItem(
                key = id,
                title = titleById(id),
                detail = String.format(Locale.US, "SPEED %.2fx", sp),
                kind = TrackOverrideSummaryItem.Kind.SPEED
            )
        )
    }
    trackPresetMap.forEach { (id, presetId) ->
        add(
            TrackOverrideSummaryItem(
                key = id,
                title = titleById(id),
                detail = "PRESET // ${presetId.uppercase()}",
                kind = TrackOverrideSummaryItem.Kind.TRACK_PRESET
            )
        )
    }
    albumPresetMap.forEach { (albumKey, presetId) ->
        add(
            TrackOverrideSummaryItem(
                key = albumKey,
                title = albumKey.uppercase(),
                detail = "ALBUM PRESET // ${presetId.uppercase()}",
                kind = TrackOverrideSummaryItem.Kind.ALBUM_PRESET
            )
        )
    }
    savedLoops.forEach { (id, pair) ->
        add(
            TrackOverrideSummaryItem(
                key = id,
                title = titleById(id),
                detail = "LOOP ${formatTimecode(pair.first)}–${formatTimecode(pair.second)}",
                kind = TrackOverrideSummaryItem.Kind.AB_LOOP
            )
        )
    }
}
