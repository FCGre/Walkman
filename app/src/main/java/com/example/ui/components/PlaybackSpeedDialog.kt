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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import com.example.ui.icons.WalkmanIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelSlate
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

private val SPEED_PRESETS_ROW_1 = listOf(0.50f, 0.75f, 0.85f, 1.00f)
private val SPEED_PRESETS_ROW_2 = listOf(1.15f, 1.25f, 1.50f, 2.00f)

/**
 * Tactile precision Playback Speed & Pitch Selector Dialog.
 * Supports quick presets, +/-0.05x fine steppers, continuous slider (0.25x - 2.50x),
 * and direct exact numeric entry.
 */
@Composable
fun PlaybackSpeedDialog(
    currentSpeed: Float,
    currentPitch: Float,
    onSpeedChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberCyberHaptics()
    var exactSpeedInput by remember { mutableStateOf(String.format(Locale.US, "%.2f", currentSpeed)) }
    var inputError by remember { mutableStateOf(false) }

    LaunchedEffect(currentSpeed) {
        val formatted = String.format(Locale.US, "%.2f", currentSpeed)
        val parsed = exactSpeedInput.replace(',', '.').toFloatOrNull()
        if (parsed == null || abs(parsed - currentSpeed) > 0.009f) {
            exactSpeedInput = formatted
            inputError = false
        }
    }

    val isCustomSpeed = abs(currentSpeed - 1.0f) > 0.01f
    val accent = if (isCustomSpeed) KatanaCrimson else CyberYellow

    fun applyExactInput() {
        val parsed = exactSpeedInput.trim().replace(',', '.').toFloatOrNull()
        if (parsed != null && parsed in 0.25f..2.50f) {
            inputError = false
            haptics.heavyToggle()
            onSpeedChange(parsed)
        } else {
            inputError = true
        }
    }

    CyberModalDialog(
        onDismissRequest = onDismiss,
        accentColor = accent,
        secondaryAccent = NeonCyan,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.dialog_speed_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = accent
                    )
                    Text(
                        text = stringResource(R.string.dialog_speed_sub),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = NeonCyan
                    )
                }
                CyberBadge(
                    label = String.format(Locale.US, "%.2fX", currentSpeed),
                    accentColor = accent,
                    filled = isCustomSpeed
                )
            }
        },
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live Chronos Time-Warp Oscilloscope & Rotating Chronometer Dial
                ChronosWarpHeaderCanvas(
                    playbackSpeed = currentSpeed,
                    playbackPitch = currentPitch
                )

                // Fine Stepper + Big Readout
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CutCornerShape(6.dp))
                        .background(PanelSlate)
                        .border(1.dp, accent.copy(alpha = 0.65f), CutCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CyberTacticalButton(
                        onClick = {
                            haptics.click()
                            val next = (round((currentSpeed - 0.05f) * 100f) / 100f).coerceIn(0.25f, 2.50f)
                            onSpeedChange(next)
                        },
                        modifier = Modifier.size(48.dp),
                        borderColor = SteelBorder,
                        cutSize = 6.dp,
                        enableDefaultHaptic = false,
                        testTag = "speed_step_down_button"
                    ) {
                        Icon(
                            imageVector = WalkmanIcons.Remove,
                            contentDescription = stringResource(R.string.cd_decrease_speed),
                            tint = BoneWhite
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = String.format(Locale.US, "%.2fX", currentSpeed),
                            style = MaterialTheme.typography.headlineMedium,
                            color = accent,
                            modifier = Modifier.testTag("speed_current_readout")
                        )
                        Text(
                            text = if (isCustomSpeed) "CUSTOM TEMPO" else "NORMAL TEMPO",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = MutedSteel
                        )
                    }

                    CyberTacticalButton(
                        onClick = {
                            haptics.click()
                            val next = (round((currentSpeed + 0.05f) * 100f) / 100f).coerceIn(0.25f, 2.50f)
                            onSpeedChange(next)
                        },
                        modifier = Modifier.size(48.dp),
                        borderColor = SteelBorder,
                        cutSize = 6.dp,
                        enableDefaultHaptic = false,
                        testTag = "speed_step_up_button"
                    ) {
                        Icon(
                            imageVector = WalkmanIcons.Add,
                            contentDescription = stringResource(R.string.cd_increase_speed),
                            tint = BoneWhite
                        )
                    }
                }

                // Continuous Precision Slider
                Column(modifier = Modifier.fillMaxWidth()) {
                    WalkmanSlider(
                        value = currentSpeed.coerceIn(0.25f, 2.50f),
                        onValueChange = { next ->
                            val snapped = round(next * 20f) / 20f
                            if (abs(snapped - currentSpeed) >= 0.04f) {
                                haptics.tick()
                            }
                            onSpeedChange(snapped)
                        },
                        valueRange = 0.25f..2.50f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("speed_dialog_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = SteelBorder
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("0.25X", style = MaterialTheme.typography.labelSmall, color = MutedSteel)
                        Text("1.00X", style = MaterialTheme.typography.labelSmall, color = CyberYellow)
                        Text("2.50X", style = MaterialTheme.typography.labelSmall, color = MutedSteel)
                    }
                }

                // Exact Custom Value Input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = exactSpeedInput,
                        onValueChange = { raw ->
                            exactSpeedInput = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(5)
                            inputError = false
                        },
                        singleLine = true,
                        isError = inputError,
                        label = { Text(stringResource(R.string.speed_exact_label)) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { applyExactInput() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = SteelBorder,
                            errorBorderColor = KatanaCrimson,
                            focusedTextColor = BoneWhite,
                            unfocusedTextColor = BoneWhite,
                            focusedLabelColor = NeonCyan,
                            unfocusedLabelColor = MutedSteel
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("speed_exact_input")
                    )

                    CyberTacticalButton(
                        onClick = { applyExactInput() },
                        modifier = Modifier.height(52.dp),
                        containerColor = NeonCyan,
                        borderColor = BoneWhite,
                        cutSize = 6.dp,
                        enableDefaultHaptic = false,
                        testTag = "speed_exact_apply_button"
                    ) {
                        Text(
                            text = stringResource(R.string.speed_btn_set),
                            style = MaterialTheme.typography.labelLarge,
                            color = VoidBlack,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                }

                if (inputError) {
                    Text(
                        text = stringResource(R.string.speed_error_range),
                        style = MaterialTheme.typography.labelSmall,
                        color = KatanaCrimson
                    )
                }

                // Quick Preset Chips (2 crisp 4-column rows)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.speed_quick_presets),
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSteel
                    )
                    SpeedPresetRow(
                        presets = SPEED_PRESETS_ROW_1,
                        currentSpeed = currentSpeed,
                        onSelect = { preset ->
                            haptics.heavyToggle()
                            onSpeedChange(preset)
                        }
                    )
                    SpeedPresetRow(
                        presets = SPEED_PRESETS_ROW_2,
                        currentSpeed = currentSpeed,
                        onSelect = { preset ->
                            haptics.heavyToggle()
                            onSpeedChange(preset)
                        }
                    )
                }

                // Pitch Fine Control
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.speed_pitch_shift),
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSteel
                        )
                        Text(
                            text = String.format(Locale.US, "%.2fX", currentPitch),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (abs(currentPitch - 1.0f) > 0.01f) NeonCyan else MutedSteel
                        )
                    }
                    WalkmanSlider(
                        value = currentPitch.coerceIn(0.50f, 2.00f),
                        onValueChange = { next ->
                            val snapped = round(next * 20f) / 20f
                            onPitchChange(snapped)
                        },
                        valueRange = 0.50f..2.00f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("speed_dialog_pitch_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = NeonCyan,
                            activeTrackColor = NeonCyan,
                            inactiveTrackColor = SteelBorder
                        )
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("speed_dialog_done_button")
            ) {
                Text(stringResource(R.string.dialog_done), color = CyberYellow, style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptics.heavyToggle()
                    onReset()
                },
                modifier = Modifier.testTag("speed_dialog_reset_button")
            ) {
                Text(stringResource(R.string.speed_reset_btn), color = NeonCyan, style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}

@Composable
private fun SpeedPresetRow(
    presets: List<Float>,
    currentSpeed: Float,
    onSelect: (Float) -> Unit
) {
    val shape = CutCornerShape(4.dp)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        presets.forEach { preset ->
            val selected = abs(currentSpeed - preset) < 0.015f
            val chipAccent = if (abs(preset - 1.0f) < 0.01f) CyberYellow else KatanaCrimson
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(shape)
                    .background(if (selected) chipAccent else PanelElevated)
                    .border(1.dp, if (selected) BoneWhite else SteelBorder, shape)
                    .clickable { onSelect(preset) }
                    .testTag("speed_preset_${String.format(Locale.US, "%.2f", preset)}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = String.format(Locale.US, "%.2fX", preset),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (selected) VoidBlack else BoneWhite,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
