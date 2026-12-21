package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import com.example.model.DspConfig
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.DimSteel
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack

/**
 * Snapshot A/B slot switcher bar for comparing two full EQ/DSP configurations instantaneously
 * (independent of the loudness-matched A/B RAW bypass toggle).
 */
@Composable
fun DspSlotsBar(
    slotA: DspConfig?,
    slotB: DspConfig?,
    activeSlot: String?,
    onSaveSlot: (String) -> Unit,
    onLoadSlot: (String) -> Unit,
    onClearSlot: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberCyberHaptics()
    CyberPanel(
        modifier = modifier.fillMaxWidth(),
        borderColor = SteelBorder
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.dsp_slots_title),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = NeonCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.dsp_slots_hint),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                    color = DimSteel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DspSlotCard(
                    slotId = "A",
                    label = stringResource(R.string.dsp_slot_a),
                    savedConfig = slotA,
                    isActive = activeSlot == "A",
                    accentColor = CyberYellow,
                    onSave = {
                        haptics.confirm()
                        onSaveSlot("A")
                    },
                    onLoad = {
                        haptics.heavyToggle()
                        onLoadSlot("A")
                    },
                    onClear = {
                        haptics.click()
                        onClearSlot("A")
                    },
                    modifier = Modifier.weight(1f)
                )
                DspSlotCard(
                    slotId = "B",
                    label = stringResource(R.string.dsp_slot_b),
                    savedConfig = slotB,
                    isActive = activeSlot == "B",
                    accentColor = SignalGreen,
                    onSave = {
                        haptics.confirm()
                        onSaveSlot("B")
                    },
                    onLoad = {
                        haptics.heavyToggle()
                        onLoadSlot("B")
                    },
                    onClear = {
                        haptics.click()
                        onClearSlot("B")
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DspSlotCard(
    slotId: String,
    label: String,
    savedConfig: DspConfig?,
    isActive: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    onSave: () -> Unit,
    onLoad: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = CutCornerShape(5.dp)
    val hasData = savedConfig != null
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (isActive && hasData) accentColor.copy(alpha = 0.16f) else PanelElevated)
            .border(
                1.dp,
                when {
                    isActive && hasData -> accentColor
                    hasData -> accentColor.copy(alpha = 0.48f)
                    else -> SteelBorder
                },
                shape
            )
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .height(34.dp)
                .clip(CutCornerShape(4.dp))
                .clickable(enabled = hasData, onClick = onLoad)
                .testTag("dsp_slot_load_$slotId"),
            contentAlignment = Alignment.CenterStart
        ) {
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (hasData) accentColor else MutedSteel,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = if (hasData) {
                        savedConfig.eqPresetId.uppercase().take(10)
                    } else {
                        stringResource(R.string.dsp_slot_empty)
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = if (isActive && hasData) BoneWhite else DimSteel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(32.dp)
                .clip(CutCornerShape(4.dp))
                .background(accentColor.copy(alpha = 0.18f))
                .border(0.8.dp, accentColor.copy(alpha = 0.7f), CutCornerShape(4.dp))
                .clickable(onClick = onSave)
                .padding(horizontal = 7.dp)
                .testTag("dsp_slot_save_$slotId"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.dsp_slot_save),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                color = accentColor,
                maxLines = 1,
                softWrap = false
            )
        }

        if (hasData) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(32.dp)
                    .clip(CutCornerShape(4.dp))
                    .background(VoidBlack.copy(alpha = 0.4f))
                    .border(0.8.dp, SteelBorder, CutCornerShape(4.dp))
                    .clickable(onClick = onClear)
                    .padding(horizontal = 5.dp)
                    .testTag("dsp_slot_clear_$slotId"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "×",
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedSteel,
                    maxLines = 1
                )
            }
        }
    }
}
