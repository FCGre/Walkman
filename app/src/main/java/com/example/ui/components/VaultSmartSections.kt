package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.SmartPlaylistKind
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack

/**
 * Extracted modular Smart Playlists chip strip for VaultScreen.
 */
@Composable
fun VaultSmartPlaylistsStrip(
    counts: Map<SmartPlaylistKind, Int>,
    activeSmartKind: SmartPlaylistKind?,
    onSelectKind: (SmartPlaylistKind?) -> Unit,
    onSaveActiveAsPlaylist: ((SmartPlaylistKind) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val shape = CutCornerShape(5.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SmartPlaylistKind.entries.forEach { kind ->
            val selected = activeSmartKind == kind
            val labelRes = when (kind) {
                SmartPlaylistKind.UNPLAYED -> R.string.smart_pl_unplayed
                SmartPlaylistKind.TOP_WEEK -> R.string.smart_pl_top_week
                SmartPlaylistKind.HI_RES_LOSSLESS -> R.string.smart_pl_hires
                SmartPlaylistKind.MISSING_META -> R.string.smart_pl_missing
            }
            val count = counts[kind] ?: 0
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(34.dp)
                    .clip(shape)
                    .background(if (selected) NeonCyan else PanelElevated)
                    .border(
                        1.dp,
                        if (selected) BoneWhite else SteelBorder,
                        shape
                    )
                    .clickable { onSelectKind(if (selected) null else kind) }
                    .padding(horizontal = 10.dp)
                    .testTag("smart_pl_chip_${kind.id}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${stringResource(labelRes)} ($count)",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = if (selected) VoidBlack else if (count > 0) NeonCyan else MutedSteel,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        val activeKind = activeSmartKind
        if (activeKind != null && (counts[activeKind] ?: 0) > 0 && onSaveActiveAsPlaylist != null) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(34.dp)
                    .clip(shape)
                    .background(CyberYellow.copy(alpha = 0.20f))
                    .border(1.dp, CyberYellow, shape)
                    .clickable { onSaveActiveAsPlaylist(activeKind) }
                    .padding(horizontal = 10.dp)
                    .testTag("smart_pl_save_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.smart_pl_save),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = CyberYellow,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Compact ReplayGain mode selector row (TRACK / ALBUM / AUTO) with accessible touch targets.
 */
@Composable
fun ReplayGainModeSelectorRow(
    selectedMode: com.example.model.ReplayGainMode,
    enabled: Boolean,
    onSelectMode: (com.example.model.ReplayGainMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = CutCornerShape(4.dp)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        com.example.model.ReplayGainMode.entries.forEach { mode ->
            val selected = selectedMode == mode
            val labelRes = when (mode) {
                com.example.model.ReplayGainMode.TRACK -> R.string.dsp_rg_track
                com.example.model.ReplayGainMode.ALBUM -> R.string.dsp_rg_album
                com.example.model.ReplayGainMode.AUTO -> R.string.dsp_rg_auto
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .height(34.dp)
                    .clip(shape)
                    .background(if (selected) CyberYellow else PanelElevated)
                    .border(
                        1.dp,
                        if (selected) BoneWhite else SteelBorder,
                        shape
                    )
                    .clickable(enabled = enabled) { onSelectMode(mode) }
                    .testTag("dsp_rg_mode_${mode.id}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(labelRes),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (selected) VoidBlack else if (enabled) BoneWhite else MutedSteel,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
