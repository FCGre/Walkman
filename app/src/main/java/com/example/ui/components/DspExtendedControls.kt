package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import com.example.ui.icons.WalkmanIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.AutoEqProfile
import com.example.model.DspConfig
import com.example.model.ParametricBand
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelSlate
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import com.example.util.HardwareProfileState
import com.example.util.PerformanceMode
import com.example.util.PerformanceTier
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Playback & Transition Engine Panel:
 * - Gapless / Crossfade (0..10s)
 * - Skip Silence toggle
 * - Fine Night Volume Control (5%..100% with 1% step triggers)
 */
@Composable
fun DspPlaybackEngineCard(
    dspConfig: DspConfig,
    onCrossfadeChange: (Int) -> Unit,
    onToggleSkipSilence: () -> Unit,
    onFineVolumeChange: (Float) -> Unit,
    onStepFineVolume: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberCyberHaptics()
    val crossfadeLabel = if (dspConfig.crossfadeSeconds == 0) {
        "GAPLESS (0S)"
    } else {
        "${dspConfig.crossfadeSeconds}S FADE"
    }

    CyberPanel(
        modifier = modifier.fillMaxWidth(),
        borderColor = if (dspConfig.crossfadeSeconds > 0 || dspConfig.skipSilenceEnabled) {
            NeonCyan.copy(alpha = 0.65f)
        } else {
            SteelBorder
        }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.dsp_ext_playback_title),
                style = MaterialTheme.typography.titleMedium,
                color = NeonCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Crossfade Slider (0 = Gapless .. 10s)
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.dsp_ext_gapless_crossfade),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoneWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = crossfadeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (dspConfig.crossfadeSeconds > 0) CyberYellow else NeonCyan,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                WalkmanSlider(
                    value = dspConfig.crossfadeSeconds.toFloat(),
                    onValueChange = { raw ->
                        val next = raw.roundToInt().coerceIn(0, 10)
                        if (next != dspConfig.crossfadeSeconds) {
                            haptics.tick()
                            onCrossfadeChange(next)
                        }
                    },
                    valueRange = 0f..10f,
                    steps = 9,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dsp_crossfade_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = CyberYellow,
                        activeTrackColor = CyberYellow,
                        inactiveTrackColor = SteelBorder
                    )
                )
            }

            // Skip Silence Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.dsp_ext_skip_silence),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoneWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.dsp_ext_skip_silence_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSteel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = dspConfig.skipSilenceEnabled,
                    onCheckedChange = {
                        haptics.heavyToggle()
                        onToggleSkipSilence()
                    },
                    modifier = Modifier.testTag("dsp_skip_silence_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VoidBlack,
                        checkedTrackColor = NeonCyan
                    )
                )
            }

            // Fine Software Volume Control (1% steps)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.dsp_ext_fine_volume),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoneWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    FineStepMiniButton(
                        label = "-1%",
                        tag = "dsp_fine_vol_minus",
                        onClick = {
                            haptics.tick()
                            onStepFineVolume(-0.01f)
                        }
                    )
                    Text(
                        text = "${(dspConfig.fineVolumeGain * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = PhosphorAmber,
                        maxLines = 1,
                        softWrap = false
                    )
                    FineStepMiniButton(
                        label = "+1%",
                        tag = "dsp_fine_vol_plus",
                        onClick = {
                            haptics.tick()
                            onStepFineVolume(0.01f)
                        }
                    )
                }
                WalkmanSlider(
                    value = dspConfig.fineVolumeGain,
                    onValueChange = onFineVolumeChange,
                    valueRange = 0.05f..1.0f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dsp_fine_volume_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = PhosphorAmber,
                        activeTrackColor = PhosphorAmber,
                        inactiveTrackColor = SteelBorder
                    )
                )
            }
        }
    }
}

@Composable
private fun FineStepMiniButton(
    label: String,
    tag: String,
    onClick: () -> Unit
) {
    val shape = CutCornerShape(4.dp)
    Box(
        modifier = Modifier
            .height(28.dp)
            .clip(shape)
            .background(PanelElevated)
            .border(1.dp, SteelBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = BoneWhite,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Stereo Calibration Card:
 * - L/R Channel Balance (-100L .. CENTER .. +100R) with tap-to-center reset
 * - Mono Downmix switch
 */
@Composable
fun DspStereoCalibrationCard(
    dspConfig: DspConfig,
    onBalanceChange: (Float) -> Unit,
    onToggleMonoDownmix: () -> Unit,
    onToggleBassMono: () -> Unit = {},
    onMidSideBalanceChange: (Float) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptics = rememberCyberHaptics()
    val dimAlpha = if (dspConfig.pureDirectBypass) 0.45f else 1f
    val balPct = (dspConfig.channelBalance * 100f).roundToInt()
    val balanceLabel = when {
        balPct == 0 -> "CENTER"
        balPct < 0 -> "L ${abs(balPct)}%"
        else -> "R $balPct%"
    }
    val msPct = (dspConfig.midSideBalance * 100f).roundToInt()
    val msLabel = when {
        msPct == 0 -> "NEUTRAL"
        msPct < 0 -> "MID ${abs(msPct)}%"
        else -> "SIDE $msPct%"
    }

    CyberPanel(
        modifier = modifier
            .fillMaxWidth()
            .alpha(dimAlpha),
        borderColor = if ((balPct != 0 || msPct != 0 || dspConfig.monoDownmix || dspConfig.bassMonoEnabled) && !dspConfig.pureDirectBypass) {
            CyberYellow.copy(alpha = 0.65f)
        } else {
            SteelBorder
        }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.dsp_ext_stereo_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = CyberYellow,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (balPct != 0 && !dspConfig.pureDirectBypass) {
                    CyberBadge(
                        label = "CENTER",
                        accentColor = NeonCyan,
                        modifier = Modifier
                            .clickable {
                                haptics.click()
                                onBalanceChange(0f)
                            }
                            .testTag("dsp_balance_reset")
                    )
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.dsp_ext_lr_balance),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoneWhite
                    )
                    Text(
                        text = balanceLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (balPct == 0) NeonCyan else CyberYellow,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                WalkmanSlider(
                    value = dspConfig.channelBalance,
                    onValueChange = onBalanceChange,
                    valueRange = -1f..1f,
                    enabled = !dspConfig.pureDirectBypass,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dsp_balance_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = CyberYellow,
                        activeTrackColor = CyberYellow,
                        inactiveTrackColor = SteelBorder
                    )
                )
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.dsp_mid_side_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoneWhite
                    )
                    Text(
                        text = msLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (msPct == 0) NeonCyan else CyberYellow,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                WalkmanSlider(
                    value = dspConfig.midSideBalance,
                    onValueChange = onMidSideBalanceChange,
                    valueRange = -1f..1f,
                    enabled = !dspConfig.pureDirectBypass && !dspConfig.monoDownmix,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dsp_mid_side_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = NeonCyan,
                        activeTrackColor = NeonCyan,
                        inactiveTrackColor = SteelBorder
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.dsp_bass_mono_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoneWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.dsp_bass_mono_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSteel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = dspConfig.bassMonoEnabled,
                    onCheckedChange = {
                        haptics.heavyToggle()
                        onToggleBassMono()
                    },
                    enabled = !dspConfig.pureDirectBypass && !dspConfig.monoDownmix,
                    modifier = Modifier.testTag("dsp_bass_mono_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VoidBlack,
                        checkedTrackColor = NeonCyan
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.dsp_ext_mono_downmix),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoneWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.dsp_ext_mono_downmix_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSteel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = dspConfig.monoDownmix,
                    onCheckedChange = {
                        haptics.heavyToggle()
                        onToggleMonoDownmix()
                    },
                    enabled = !dspConfig.pureDirectBypass,
                    modifier = Modifier.testTag("dsp_mono_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VoidBlack,
                        checkedTrackColor = CyberYellow
                    )
                )
            }
        }
    }
}

/**
 * Audiophile Tone & Loudness Card:
 * - ReplayGain Mode selector (TRACK / ALBUM / AUTO)
 * - Dynamic Loudness Contour (Fletcher-Munson night-volume compensation)
 * - De-Esser (6.5 kHz dynamic sibilance controller)
 */
@Composable
fun DspTonePrecisionCard(
    dspConfig: DspConfig,
    onSelectReplayGainMode: (com.example.model.ReplayGainMode) -> Unit,
    onToggleLoudnessContour: () -> Unit,
    onToggleSubSonicFilter: () -> Unit = {},
    onDeEsserChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberCyberHaptics()
    val dimAlpha = if (dspConfig.pureDirectBypass) 0.45f else 1f
    val active = !dspConfig.pureDirectBypass &&
        (dspConfig.loudnessContourEnabled || dspConfig.subSonicFilterEnabled || dspConfig.deEsserAmount > 0.01f || dspConfig.replayGainEnabled)

    CyberPanel(
        modifier = modifier
            .fillMaxWidth()
            .alpha(dimAlpha),
        borderColor = if (active) NeonCyan.copy(alpha = 0.65f) else SteelBorder
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.dsp_rg_mode_title),
                style = MaterialTheme.typography.titleMedium,
                color = NeonCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            ReplayGainModeSelectorRow(
                selectedMode = dspConfig.replayGainMode,
                enabled = !dspConfig.pureDirectBypass,
                onSelectMode = { mode ->
                    haptics.tick()
                    onSelectReplayGainMode(mode)
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.dsp_loudness_contour),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoneWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.dsp_loudness_contour_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSteel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = dspConfig.loudnessContourEnabled,
                    onCheckedChange = {
                        haptics.heavyToggle()
                        onToggleLoudnessContour()
                    },
                    enabled = !dspConfig.pureDirectBypass,
                    modifier = Modifier.testTag("dsp_loudness_contour_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VoidBlack,
                        checkedTrackColor = CyberYellow
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.dsp_sub_sonic_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoneWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.dsp_sub_sonic_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSteel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = dspConfig.subSonicFilterEnabled,
                    onCheckedChange = {
                        haptics.heavyToggle()
                        onToggleSubSonicFilter()
                    },
                    enabled = !dspConfig.pureDirectBypass,
                    modifier = Modifier.testTag("dsp_sub_sonic_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VoidBlack,
                        checkedTrackColor = NeonCyan
                    )
                )
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dsp_de_esser),
                            style = MaterialTheme.typography.bodyMedium,
                            color = BoneWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.dsp_de_esser_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSteel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${(dspConfig.deEsserAmount * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (dspConfig.deEsserAmount > 0.01f) CyberYellow else MutedSteel,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                WalkmanSlider(
                    value = dspConfig.deEsserAmount,
                    onValueChange = onDeEsserChange,
                    valueRange = 0f..1f,
                    enabled = !dspConfig.pureDirectBypass,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dsp_de_esser_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = NeonCyan,
                        activeTrackColor = NeonCyan,
                        inactiveTrackColor = SteelBorder
                    )
                )
            }
        }
    }
}

/**
 * 5-Band Parametric EQ & AutoEQ Headphone Calibration Panel:
 * - Built-in headphone target presets (Harman IEM, Sony XM5, Galaxy Buds2 Pro, AirPods Pro 2, HD 650, DT 770, Aria)
 * - EqualizerAPO / AutoEQ `.txt` file importer
 * - Expandable 5-band Parametric editor (Frequency Hz, Gain dB, Q Factor, Enable)
 */
@Composable
fun DspParametricAutoEqCard(
    dspConfig: DspConfig,
    onToggleParametric: () -> Unit,
    onSelectAutoEqProfile: (AutoEqProfile) -> Unit,
    onUpdateParametricBand: (Int, ParametricBand) -> Unit,
    onImportAutoEqClick: () -> Unit,
    onExportDspJsonClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptics = rememberCyberHaptics()
    val dimAlpha = if (dspConfig.pureDirectBypass) 0.45f else 1f
    var showEditor by remember { mutableStateOf(false) }
    var selectedBandIndex by remember { mutableIntStateOf(0) }

    val activeProfileName = DspConfig.AUTO_EQ_PROFILES
        .firstOrNull { it.id == dspConfig.autoEqProfileId }
        ?.name
        ?: when (dspConfig.autoEqProfileId) {
            "imported" -> "IMPORTED .TXT"
            "custom" -> "CUSTOM PEQ"
            else -> "MANUAL"
        }

    CyberPanel(
        modifier = modifier
            .fillMaxWidth()
            .alpha(dimAlpha),
        borderColor = if (dspConfig.parametricEnabled && !dspConfig.pureDirectBypass) {
            SignalGreen.copy(alpha = 0.7f)
        } else {
            SteelBorder
        }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = WalkmanIcons.Headphones,
                    contentDescription = null,
                    tint = SignalGreen,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.dsp_ext_parametric_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (dspConfig.parametricEnabled) SignalGreen else BoneWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "5-Band 64-bit PEQ // $activeProfileName",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSteel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = dspConfig.parametricEnabled,
                    onCheckedChange = {
                        haptics.heavyToggle()
                        onToggleParametric()
                    },
                    enabled = !dspConfig.pureDirectBypass,
                    modifier = Modifier.testTag("dsp_parametric_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VoidBlack,
                        checkedTrackColor = SignalGreen
                    )
                )
            }

            // Live Bluetooth Accessory Auto-Detection Chip (QCY T13 Pro / QCY TWS / Supported BT)
            val detectedId by com.example.audio.AudioEngineBus.detectedAutoEqProfileId.collectAsStateWithLifecycle()
            val detectedProfile = remember(detectedId) { DspConfig.findAutoEqProfile(detectedId) }
            if (detectedProfile != null) {
                val isApplied = dspConfig.parametricEnabled && dspConfig.autoEqProfileId == detectedProfile.id
                val badgeShape = remember { CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(badgeShape)
                        .background(if (isApplied) SignalGreen.copy(alpha = 0.14f) else NeonCyan.copy(alpha = 0.12f))
                        .border(
                            1.dp,
                            if (isApplied) SignalGreen.copy(alpha = 0.7f) else NeonCyan.copy(alpha = 0.65f),
                            badgeShape
                        )
                        .clickable(enabled = !dspConfig.pureDirectBypass && !isApplied) {
                            haptics.confirm()
                            onSelectAutoEqProfile(detectedProfile)
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("dsp_detected_accessory_banner"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isApplied) {
                            "LOCKED // ${detectedProfile.name} + BT AAC GUARD"
                        } else {
                            "DETECTED // ${detectedProfile.name} (TAP TO TUNE)"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = if (isApplied) SignalGreen else NeonCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    CyberBadge(
                        label = if (isApplied) "ACTIVE" else "APPLY",
                        accentColor = if (isApplied) SignalGreen else NeonCyan,
                        filled = isApplied
                    )
                }
            }

            // Headphone AutoEQ Preset Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DspConfig.AUTO_EQ_PROFILES.forEach { profile ->
                    val selected = dspConfig.autoEqProfileId == profile.id
                    val shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp)
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(shape)
                            .background(if (selected) SignalGreen else PanelElevated)
                            .border(1.dp, if (selected) BoneWhite else SteelBorder, shape)
                            .clickable(enabled = !dspConfig.pureDirectBypass) {
                                haptics.click()
                                onSelectAutoEqProfile(profile)
                            }
                            .padding(horizontal = 10.dp)
                            .testTag("autoeq_${profile.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (selected) VoidBlack else BoneWhite,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Action Row: Import AutoEQ .txt + Expand 5-Band Parametric Editor
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CyberTacticalButton(
                    onClick = onImportAutoEqClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp),
                    containerColor = PanelElevated,
                    borderColor = NeonCyan.copy(alpha = 0.7f),
                    cutSize = 6.dp,
                    testTag = "dsp_import_autoeq_button"
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 6.dp)
                    ) {
                        Icon(
                            imageVector = WalkmanIcons.FileUpload,
                            contentDescription = stringResource(R.string.cd_import_autoeq),
                            tint = NeonCyan,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = stringResource(R.string.dsp_ext_import_txt),
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                CyberTacticalButton(
                    onClick = { showEditor = !showEditor },
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp),
                    containerColor = if (showEditor) SignalGreen.copy(alpha = 0.2f) else PanelElevated,
                    borderColor = if (showEditor) SignalGreen else SteelBorder,
                    cutSize = 6.dp,
                    testTag = "dsp_toggle_peq_editor"
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 6.dp)
                    ) {
                        Text(
                            text = if (showEditor) "HIDE 5-BAND" else "EDIT 5-BAND",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (showEditor) SignalGreen else BoneWhite,
                            maxLines = 1,
                            softWrap = false
                        )
                        Icon(
                            imageVector = if (showEditor) WalkmanIcons.ExpandLess else WalkmanIcons.ExpandMore,
                            contentDescription = null,
                            tint = if (showEditor) SignalGreen else BoneWhite,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Full DSP Preset JSON Export (all EQ, analog, stereo M/S & dynamics settings)
            CyberTacticalButton(
                onClick = onExportDspJsonClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp),
                containerColor = PanelElevated,
                borderColor = CyberYellow.copy(alpha = 0.7f),
                cutSize = 6.dp,
                testTag = "dsp_export_json_button"
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 6.dp)
                ) {
                    Icon(
                        imageVector = WalkmanIcons.Share,
                        contentDescription = stringResource(R.string.dsp_export_json),
                        tint = CyberYellow,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.dsp_export_json),
                        style = MaterialTheme.typography.labelSmall,
                        color = CyberYellow,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Compact Expandable 5-Band Parametric Editor
            AnimatedVisibility(visible = showEditor) {
                val bands = dspConfig.parametricBands
                val safeIdx = selectedBandIndex.coerceIn(0, (bands.size - 1).coerceAtLeast(0))
                val activeBand = bands.getOrElse(safeIdx) { ParametricBand(1000f, 0f, 1.4f) }
                val soloMask by com.example.audio.AudioEngineBus.parametricSoloMaskFlow.collectAsStateWithLifecycle()
                val muteMask by com.example.audio.AudioEngineBus.parametricMuteMaskFlow.collectAsStateWithLifecycle()
                val isBandSolo = (soloMask and (1 shl safeIdx)) != 0
                val isBandMute = (muteMask and (1 shl safeIdx)) != 0
                val anyAudition = soloMask != 0 || muteMask != 0

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CutCornerShape(6.dp))
                        .background(PanelSlate.copy(alpha = 0.7f))
                        .border(1.dp, SteelBorder, CutCornerShape(6.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Band selector pills B1..B5
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        bands.forEachIndexed { idx, band ->
                            val isSel = idx == safeIdx
                            val bSolo = (soloMask and (1 shl idx)) != 0
                            val bMute = (muteMask and (1 shl idx)) != 0
                            val suffix = when {
                                bSolo -> "•S"
                                bMute -> "•M"
                                else -> ""
                            }
                            val shape = CutCornerShape(4.dp)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .height(34.dp)
                                    .clip(shape)
                                    .background(
                                        when {
                                            bSolo -> CyberYellow
                                            bMute -> KatanaCrimson.copy(alpha = 0.35f)
                                            isSel -> SignalGreen
                                            else -> PanelElevated
                                        }
                                    )
                                    .border(
                                        1.dp,
                                        if (isSel) BoneWhite else if (band.enabled) SignalGreen.copy(alpha = 0.5f) else SteelBorder,
                                        shape
                                    )
                                    .clickable {
                                        haptics.click()
                                        selectedBandIndex = idx
                                    }
                                    .testTag("peq_band_tab_$idx"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "B${idx + 1}$suffix",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = if (bSolo || isSel) VoidBlack else if (band.enabled) BoneWhite else MutedSteel,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    // Active Band Enable + Solo/Mute Auditioning + Readout
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "B${safeIdx + 1} // ${formatFreqHz(activeBand.freqHz)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = SignalGreen,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        val chipShape = CutCornerShape(4.dp)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(width = 34.dp, height = 30.dp)
                                .clip(chipShape)
                                .background(if (isBandSolo) CyberYellow else PanelElevated)
                                .border(1.dp, if (isBandSolo) BoneWhite else SteelBorder, chipShape)
                                .clickable(enabled = !dspConfig.pureDirectBypass) {
                                    haptics.tick()
                                    com.example.audio.AudioEngineBus.toggleParametricSolo(safeIdx)
                                }
                                .testTag("peq_band_solo_$safeIdx"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "S",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isBandSolo) VoidBlack else CyberYellow
                            )
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(width = 34.dp, height = 30.dp)
                                .clip(chipShape)
                                .background(if (isBandMute) KatanaCrimson else PanelElevated)
                                .border(1.dp, if (isBandMute) BoneWhite else SteelBorder, chipShape)
                                .clickable(enabled = !dspConfig.pureDirectBypass) {
                                    haptics.tick()
                                    com.example.audio.AudioEngineBus.toggleParametricMute(safeIdx)
                                }
                                .testTag("peq_band_mute_$safeIdx"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "M",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isBandMute) BoneWhite else KatanaCrimson
                            )
                        }
                        Switch(
                            checked = activeBand.enabled,
                            onCheckedChange = { checked ->
                                haptics.click()
                                onUpdateParametricBand(safeIdx, activeBand.copy(enabled = checked))
                            },
                            enabled = !dspConfig.pureDirectBypass,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VoidBlack,
                                checkedTrackColor = SignalGreen
                            )
                        )
                    }

                    if (anyAudition) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.dsp_peq_audition_active),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = CyberYellow,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = stringResource(R.string.dsp_peq_audition_clear),
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        haptics.click()
                                        com.example.audio.AudioEngineBus.clearParametricAudition()
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .testTag("peq_audition_clear")
                            )
                        }
                    }

                    // Log-Scale Frequency Slider (20Hz .. 18000Hz)
                    val minLog = ln(20.0)
                    val maxLog = ln(18000.0)
                    val normFreq = ((ln(activeBand.freqHz.toDouble().coerceIn(20.0, 18000.0)) - minLog) / (maxLog - minLog))
                        .toFloat().coerceIn(0f, 1f)

                    ParametricCompactSlider(
                        label = "FREQ",
                        valueText = formatFreqHz(activeBand.freqHz),
                        value = normFreq,
                        valueRange = 0f..1f,
                        accent = NeonCyan,
                        enabled = !dspConfig.pureDirectBypass && activeBand.enabled,
                        onValueChange = { norm ->
                            val hz = exp(minLog + norm * (maxLog - minLog)).toFloat().coerceIn(20f, 18000f)
                            onUpdateParametricBand(safeIdx, activeBand.copy(freqHz = hz))
                        }
                    )

                    ParametricCompactSlider(
                        label = "GAIN",
                        valueText = String.format(Locale.US, "%+.1f dB", activeBand.gainDb),
                        value = activeBand.gainDb,
                        valueRange = -12f..12f,
                        accent = CyberYellow,
                        enabled = !dspConfig.pureDirectBypass && activeBand.enabled,
                        onValueChange = { g ->
                            onUpdateParametricBand(safeIdx, activeBand.copy(gainDb = g))
                        }
                    )

                    ParametricCompactSlider(
                        label = "Q FACTOR",
                        valueText = String.format(Locale.US, "%.2f", activeBand.q),
                        value = activeBand.q,
                        valueRange = 0.3f..8.0f,
                        accent = PhosphorAmber,
                        enabled = !dspConfig.pureDirectBypass && activeBand.enabled,
                        onValueChange = { q ->
                            onUpdateParametricBand(safeIdx, activeBand.copy(q = q))
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ParametricCompactSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accent: Color,
    enabled: Boolean,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = BoneWhite
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        }
        WalkmanSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = SteelBorder
            )
        )
    }
}

private fun formatFreqHz(hz: Float): String {
    return if (hz >= 1000f) {
        String.format(Locale.US, "%.2f KHZ", hz / 1000f)
    } else {
        "${hz.roundToInt()} HZ"
    }
}

/**
 * Hardware-Adaptive Performance Engine & OEM Background Resilience Panel:
 * - Shows live RAM, CPU cores, active graphics/DSP tier, and thermal/power-save guard status
 * - Lets user choose AUTO / ULTRA / BALANCED / ECO performance tier
 * - Displays zero-permission battery whitelist status with 1-tap system Battery Optimization shortcut
 */
@Composable
fun DspHardwareEngineCard(
    hardwareProfile: HardwareProfileState,
    onSelectPerformanceMode: (PerformanceMode) -> Unit,
    onOpenBatterySettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberCyberHaptics()
    val tierColor = when (hardwareProfile.effectiveTier) {
        PerformanceTier.ULTRA -> NeonCyan
        PerformanceTier.BALANCED -> CyberYellow
        PerformanceTier.ECO -> SignalGreen
    }
    val isManualUltraWarm = hardwareProfile.userMode == PerformanceMode.ULTRA && hardwareProfile.isSevereThermal
    val guardLabel = when {
        isManualUltraWarm -> "WARM DEVICE"
        hardwareProfile.userMode == PerformanceMode.AUTO && hardwareProfile.isThermalThrottled -> "THERMAL GUARD"
        hardwareProfile.userMode == PerformanceMode.AUTO && hardwareProfile.isPowerSaveActive -> "POWER SAVE"
        else -> null
    }
    val hudHz = (1000L / hardwareProfile.telemetryIntervalMs.coerceAtLeast(16L)).toInt()
    val specsText = buildString {
        append(String.format(Locale.US, "%.1fGB", hardwareProfile.totalRamGb))
        append(" // ")
        append("${hardwareProfile.cpuCores}C")
        append(" // ")
        append(if (hardwareProfile.useLightweightResampler) "LINEAR" else "HERMITE 4PT")
        append(" // ")
        append("${hudHz}HZ")
    }

    CyberPanel(
        modifier = modifier.fillMaxWidth(),
        borderColor = tierColor.copy(alpha = 0.65f)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = WalkmanIcons.Memory,
                    contentDescription = null,
                    tint = tierColor,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.dsp_ext_hardware_engine),
                        style = MaterialTheme.typography.titleMedium,
                        color = tierColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = specsText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSteel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                CyberBadge(
                    label = hardwareProfile.effectiveTier.label,
                    accentColor = tierColor,
                    filled = true
                )
            }

            // OEM-Specific Audio & Thermal Tuning Banner (Samsung One UI / Xiaomi MIUI & HyperOS)
            if (hardwareProfile.oemFamily != com.example.util.OemFamily.GENERIC) {
                val oemColor = if (hardwareProfile.oemFamily == com.example.util.OemFamily.SAMSUNG) {
                    NeonCyan
                } else {
                    CyberYellow
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CyberBadge(
                        label = hardwareProfile.oemFamily.badgeLabel,
                        accentColor = oemColor,
                        filled = false
                    )
                    Text(
                        text = hardwareProfile.oemFamily.tuningSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = BoneWhite.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (guardLabel != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CyberBadge(
                        label = guardLabel,
                        accentColor = if (isManualUltraWarm) PhosphorAmber else KatanaCrimson,
                        filled = false
                    )
                    Text(
                        text = if (isManualUltraWarm) {
                            "ULTRA locked by user — switch to AUTO/ECO if warm"
                        } else {
                            "Auto-throttled FX & telemetry to prevent drop-outs"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = PhosphorAmber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 4-chip Performance Tier Selector (fits cleanly on Note 10 / 360dp widths)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                PerformanceMode.entries.forEach { mode ->
                    val selected = hardwareProfile.userMode == mode
                    val shape = CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(shape)
                            .background(if (selected) tierColor else PanelElevated)
                            .border(1.dp, if (selected) BoneWhite else SteelBorder, shape)
                            .clickable {
                                haptics.confirm()
                                onSelectPerformanceMode(mode)
                            }
                            .testTag("perf_mode_${mode.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (mode == PerformanceMode.BALANCED) "BAL" else mode.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (selected) VoidBlack else BoneWhite,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // OEM Background Playback Resilience Row (zero restricted permissions)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = WalkmanIcons.BatteryChargingFull,
                    contentDescription = null,
                    tint = if (hardwareProfile.isIgnoringBatteryOptimizations) SignalGreen else PhosphorAmber,
                    modifier = Modifier.size(16.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.dsp_ext_bg_playback),
                            style = MaterialTheme.typography.labelMedium,
                            color = BoneWhite,
                            maxLines = 1,
                            softWrap = false
                        )
                        CyberBadge(
                            label = if (hardwareProfile.isIgnoringBatteryOptimizations) "UNRESTRICTED" else "OPTIMIZED",
                            accentColor = if (hardwareProfile.isIgnoringBatteryOptimizations) SignalGreen else PhosphorAmber,
                            filled = hardwareProfile.isIgnoringBatteryOptimizations
                        )
                    }
                    val oemBatteryHint = when (hardwareProfile.oemFamily) {
                        com.example.util.OemFamily.XIAOMI -> "Set No Restrictions + Autostart in MIUI/HyperOS"
                        com.example.util.OemFamily.SAMSUNG -> "Set Unrestricted in Galaxy Battery settings"
                        com.example.util.OemFamily.GENERIC -> "Set Unrestricted in Android Battery settings"
                    }
                    Text(
                        text = if (hardwareProfile.isIgnoringBatteryOptimizations) {
                            "Protected from OEM background audio kills"
                        } else {
                            oemBatteryHint
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSteel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                CyberTacticalButton(
                    onClick = onOpenBatterySettings,
                    modifier = Modifier.height(36.dp),
                    containerColor = PanelElevated,
                    borderColor = if (hardwareProfile.isIgnoringBatteryOptimizations) SignalGreen.copy(alpha = 0.6f) else PhosphorAmber,
                    cutSize = 5.dp,
                    testTag = "dsp_battery_settings_button"
                ) {
                    Text(
                        text = stringResource(R.string.dsp_ext_battery),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (hardwareProfile.isIgnoringBatteryOptimizations) SignalGreen else PhosphorAmber,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }
        }
    }
}

