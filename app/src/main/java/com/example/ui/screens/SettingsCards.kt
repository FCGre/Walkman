package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import com.example.ui.icons.WalkmanIcons
import androidx.compose.material3.Icon
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.audio.AudioEngineBus
import com.example.audio.DolbySpatialManager
import com.example.audio.WalkmanSfxEngine
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import com.example.viewmodel.ReplayGainScanProgress
import com.example.ui.components.CyberTacticalButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AudioOutputRoute
import com.example.model.AudioTelemetry
import com.example.model.DspConfig
import com.example.ui.components.CyberBadge
import com.example.ui.components.CyberPanel
import com.example.ui.components.HapticStrength
import com.example.ui.components.WalkmanSlider
import com.example.ui.components.rememberCyberHaptics
import com.example.ui.theme.ArcadePixelFontFamily
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.DimSteel
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PanelSlate
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit,
    accentColor: Color = CyberYellow,
    enabled: Boolean = true,
    testTag: String
) {
    val haptics = rememberCyberHaptics()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) BoneWhite else MutedSteel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MutedSteel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = {
                haptics.heavyToggle()
                onToggle()
            },
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = VoidBlack,
                checkedTrackColor = accentColor
            )
        )
    }
}

/**
 * Pro Haptic Feedback Engine configuration card with 4 calibrated intensity levels
 * and interactive tactile preview pads (CLICK / SWITCH / HEART / THUD).
 */
@Composable
internal fun SettingsProHapticsCard(
    hapticStrength: HapticStrength,
    onSelectHapticStrength: (HapticStrength) -> Unit
) {
    val haptics = rememberCyberHaptics()
    val isActive = hapticStrength != HapticStrength.OFF

    CyberPanel(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (isActive) CyberYellow.copy(alpha = 0.65f) else SteelBorder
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
                    imageVector = WalkmanIcons.Vibration,
                    contentDescription = null,
                    tint = if (isActive) CyberYellow else MutedSteel,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_haptic_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isActive) CyberYellow else BoneWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.settings_haptic_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSteel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                CyberBadge(
                    label = hapticStrength.label,
                    accentColor = if (isActive) CyberYellow else MutedSteel,
                    filled = isActive
                )
            }

            // 4-Level Intensity Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                HapticStrength.entries.forEach { level ->
                    val selected = level == hapticStrength
                    val shape = CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(shape)
                            .background(if (selected) CyberYellow else PanelElevated)
                            .border(1.dp, if (selected) BoneWhite else SteelBorder, shape)
                            .clickable {
                                onSelectHapticStrength(level)
                                if (level != HapticStrength.OFF) {
                                    haptics.confirm()
                                }
                            }
                            .testTag("haptic_level_${level.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = level.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (selected) VoidBlack else BoneWhite,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Interactive Tactile Preview Pads
            if (isActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_btn_test),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = MutedSteel,
                        maxLines = 1,
                        softWrap = false
                    )
                    HapticPreviewChip("CLICK", NeonCyan, "haptic_test_click", Modifier.weight(1f)) {
                        haptics.click()
                    }
                    HapticPreviewChip("SWITCH", CyberYellow, "haptic_test_switch", Modifier.weight(1f)) {
                        haptics.heavyToggle()
                    }
                    HapticPreviewChip("HEART", KatanaCrimson, "haptic_test_heart", Modifier.weight(1f)) {
                        haptics.heartBeat()
                    }
                    HapticPreviewChip("THUD", PhosphorAmber, "haptic_test_thud", Modifier.weight(1f)) {
                        haptics.warning()
                    }
                }
            }
        }
    }
}

/**
 * Walkman / Replaced-inspired mechanical cassette transport sound effects card
 * with master ON/OFF toggle and live foley audition buttons (PLAY / STOP / PREV / NEXT).
 */
@Composable
internal fun SettingsMechanicalSfxCard(
    mechanicalSfxEnabled: Boolean,
    onToggleMechanicalSfx: () -> Unit
) {
    val haptics = rememberCyberHaptics()

    CyberPanel(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (mechanicalSfxEnabled) NeonCyan.copy(alpha = 0.65f) else SteelBorder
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
                    imageVector = if (mechanicalSfxEnabled) {
                        WalkmanIcons.VolumeUp
                    } else {
                        WalkmanIcons.VolumeOff
                    },
                    contentDescription = null,
                    tint = if (mechanicalSfxEnabled) NeonCyan else MutedSteel,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_mechanical_sfx_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (mechanicalSfxEnabled) NeonCyan else BoneWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.settings_mechanical_sfx_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSteel,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = mechanicalSfxEnabled,
                    onCheckedChange = {
                        haptics.heavyToggle()
                        onToggleMechanicalSfx()
                    },
                    modifier = Modifier.testTag("settings_mechanical_sfx_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VoidBlack,
                        checkedTrackColor = NeonCyan
                    )
                )
            }

            if (mechanicalSfxEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (com.example.ui.theme.NeoThemeState.isIdroidMode) {
                            stringResource(R.string.sfx_idroid_mode_hint)
                        } else {
                            stringResource(R.string.settings_badge_sfx)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = if (com.example.ui.theme.NeoThemeState.isIdroidMode) CyberYellow else MutedSteel,
                        maxLines = 1,
                        softWrap = false
                    )
                    HapticPreviewChip("PLAY", CyberYellow, "sfx_test_play", Modifier.weight(1f)) {
                        haptics.transportSnap()
                        WalkmanSfxEngine.play(WalkmanSfxEngine.SfxType.PLAY_ENGAGE)
                    }
                    HapticPreviewChip("STOP", KatanaCrimson, "sfx_test_stop", Modifier.weight(1f)) {
                        haptics.click()
                        WalkmanSfxEngine.play(WalkmanSfxEngine.SfxType.STOP_RELEASE)
                    }
                    HapticPreviewChip("PREV", NeonCyan, "sfx_test_prev", Modifier.weight(1f)) {
                        haptics.click()
                        WalkmanSfxEngine.play(WalkmanSfxEngine.SfxType.SKIP_PREV)
                    }
                    HapticPreviewChip("NEXT", PhosphorAmber, "sfx_test_next", Modifier.weight(1f)) {
                        haptics.click()
                        WalkmanSfxEngine.play(WalkmanSfxEngine.SfxType.SKIP_NEXT)
                    }
                }
            }
        }
    }
}

@Composable
private fun HapticPreviewChip(
    label: String,
    accent: Color,
    tag: String,
    modifier: Modifier = Modifier,
    onTap: () -> Unit
) {
    val shape = CutCornerShape(4.dp)
    Box(
        modifier = modifier
            .height(30.dp)
            .clip(shape)
            .background(accent.copy(alpha = 0.12f))
            .border(1.dp, accent.copy(alpha = 0.55f), shape)
            .clickable(onClick = onTap)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = accent,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Headset & Playback Automation Card:
 * - Resume Last Position
 * - Pause On Headset Disconnect
 * - Auto-Resume On Headset Connect
 * - Quick Seek Step Duration (5S / 10S / 15S / 30S)
 */
@Composable
internal fun SettingsHeadsetAndSeekCard(
    resumeLastPosition: Boolean,
    pauseOnHeadsetDisconnect: Boolean,
    autoResumeOnHeadsetConnect: Boolean,
    volumeLongPressSkip: Boolean = false,
    seekStepSeconds: Int,
    onToggleResumeLastPosition: () -> Unit,
    onTogglePauseOnDisconnect: () -> Unit,
    onToggleAutoResumeHeadset: () -> Unit,
    onToggleVolumeLongPressSkip: () -> Unit = {},
    onSelectSeekStepSeconds: (Int) -> Unit
) {
    val haptics = rememberCyberHaptics()

    CyberPanel(
        modifier = Modifier.fillMaxWidth(),
        borderColor = NeonCyan.copy(alpha = 0.5f)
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
                    tint = NeonCyan,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.settings_headset_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = NeonCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                CyberBadge(label = "${seekStepSeconds}S STEP", accentColor = CyberYellow)
            }

            SettingsToggleRow(
                title = "RESUME LAST POSITION",
                subtitle = "Restore exact track & timestamp on launch",
                checked = resumeLastPosition,
                onToggle = onToggleResumeLastPosition,
                accentColor = NeonCyan,
                testTag = "settings_resume_position_switch"
            )

            SettingsToggleRow(
                title = "PAUSE ON DISCONNECT",
                subtitle = "Auto-pause when wired or BT audio unplugs",
                checked = pauseOnHeadsetDisconnect,
                onToggle = onTogglePauseOnDisconnect,
                accentColor = CyberYellow,
                testTag = "settings_pause_disconnect_switch"
            )

            SettingsToggleRow(
                title = "AUTO-RESUME ON HEADSET",
                subtitle = "Start playing when headphones or DAC connect",
                checked = autoResumeOnHeadsetConnect,
                onToggle = onToggleAutoResumeHeadset,
                accentColor = SignalGreen,
                testTag = "settings_auto_resume_headset_switch"
            )

            SettingsToggleRow(
                title = "VOLUME LONG-PRESS SKIP",
                subtitle = "Hold Vol+ / Vol- (450ms) in app to skip Next / Prev",
                checked = volumeLongPressSkip,
                onToggle = onToggleVolumeLongPressSkip,
                accentColor = CyberYellow,
                testTag = "settings_volume_long_press_skip_switch"
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.settings_quick_seek),
                    style = MaterialTheme.typography.labelMedium,
                    color = BoneWhite
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    listOf(5, 10, 15, 30).forEach { secs ->
                        val selected = seekStepSeconds == secs
                        val shape = CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clip(shape)
                                .background(if (selected) NeonCyan else PanelElevated)
                                .border(1.dp, if (selected) BoneWhite else SteelBorder, shape)
                                .clickable {
                                    haptics.click()
                                    onSelectSeekStepSeconds(secs)
                                }
                                .testTag("settings_seek_step_$secs"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${secs}S",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = if (selected) VoidBlack else BoneWhite,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Audio Engine, Output Profiles, ReplayGain, Hardware Offload & Lossy MP3 Headroom Guard.
 */
@Composable
internal fun SettingsOutputAndLoudnessCard(
    dspConfig: DspConfig,
    telemetryFlow: StateFlow<AudioTelemetry>,
    activeOutputRoute: AudioOutputRoute,
    hardwareOffloadEnabled: Boolean,
    lossyHeadroomGuard: Boolean,
    floatOutputEnabled: Boolean,
    usbDacDirectRateEnabled: Boolean,
    dolbyAtmosEnabled: Boolean = true,
    onToggleAutoDeviceProfiles: () -> Unit,
    onToggleReplayGain: () -> Unit,
    onReplayGainTargetChange: (Float) -> Unit,
    onToggleHardwareOffload: () -> Unit,
    onToggleLossyHeadroomGuard: () -> Unit,
    onToggleFloatOutput: () -> Unit,
    onToggleUsbDacDirectRate: () -> Unit,
    onToggleDolbyAtmos: () -> Unit = {},
    replayGainScanProgressFlow: StateFlow<ReplayGainScanProgress>? = null,
    onStartReplayGainScan: () -> Unit = {},
    onCancelReplayGainScan: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptics = rememberCyberHaptics()
    val telemetry by telemetryFlow.collectAsStateWithLifecycle()
    val dolbyState by AudioEngineBus.dolbySpatialState.collectAsStateWithLifecycle()
    val safeGain = if (telemetry.activeReplayGainDb.isFinite()) telemetry.activeReplayGainDb else 0f

    CyberPanel(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (dspConfig.replayGainEnabled || dspConfig.autoDeviceProfiles) {
            NeonCyan.copy(alpha = 0.6f)
        } else SteelBorder
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_auto_eq_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = BoneWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CyberBadge(
                            label = activeOutputRoute.displayLabel,
                            accentColor = NeonCyan,
                            filled = true
                        )
                        Text(
                            text = stringResource(R.string.settings_auto_eq_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSteel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Switch(
                    checked = dspConfig.autoDeviceProfiles,
                    onCheckedChange = {
                        haptics.heavyToggle()
                        onToggleAutoDeviceProfiles()
                    },
                    modifier = Modifier.testTag("dsp_auto_device_switch"),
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
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_rg_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (dspConfig.replayGainEnabled) CyberYellow else BoneWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (dspConfig.replayGainEnabled) {
                            CyberBadge(
                                label = String.format(Locale.US, "%+.1f dB", safeGain),
                                accentColor = CyberYellow
                            )
                        }
                        Text(
                            text = stringResource(R.string.settings_rg_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSteel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Switch(
                    checked = dspConfig.replayGainEnabled,
                    onCheckedChange = {
                        haptics.heavyToggle()
                        onToggleReplayGain()
                    },
                    enabled = !dspConfig.pureDirectBypass,
                    modifier = Modifier.testTag("dsp_replaygain_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VoidBlack,
                        checkedTrackColor = CyberYellow
                    )
                )
            }

            if (dspConfig.replayGainEnabled) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.settings_rg_target),
                            style = MaterialTheme.typography.bodyMedium,
                            color = BoneWhite
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f dB", dspConfig.replayGainTargetDb),
                            style = MaterialTheme.typography.labelMedium,
                            color = CyberYellow
                        )
                    }
                    WalkmanSlider(
                        value = dspConfig.replayGainTargetDb,
                        onValueChange = { next ->
                            if (abs(next - dspConfig.replayGainTargetDb) >= 0.5f) {
                                haptics.tick()
                            }
                            onReplayGainTargetChange(next)
                        },
                        valueRange = -20f..-8f,
                        enabled = !dspConfig.pureDirectBypass,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dsp_replaygain_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = CyberYellow,
                            activeTrackColor = CyberYellow,
                            inactiveTrackColor = SteelBorder
                        )
                    )
                }
            }

            // Library-Wide ReplayGain RMS Scan Card Row
            val scanState = replayGainScanProgressFlow?.collectAsStateWithLifecycle()?.value
            val isRgScanning = scanState?.isRunning == true
            val rgTotal = (scanState?.total ?: 0).coerceAtLeast(1)
            val rgFraction = if (scanState != null && scanState.total > 0) {
                (scanState.processed.toFloat() / rgTotal.toFloat()).coerceIn(0f, 1f)
            } else 0f
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelElevated, CutCornerShape(6.dp))
                    .border(
                        1.dp,
                        if (isRgScanning) CyberYellow.copy(alpha = 0.7f) else SteelBorder,
                        CutCornerShape(6.dp)
                    )
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.replaygain_scan_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isRgScanning) CyberYellow else BoneWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (scanState != null && (scanState.isRunning || scanState.processed > 0)) {
                                stringResource(R.string.replaygain_scan_progress, scanState.processed, scanState.total)
                            } else {
                                stringResource(R.string.replaygain_scan_idle)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSteel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    CyberTacticalButton(
                        onClick = {
                            haptics.confirm()
                            if (isRgScanning) onCancelReplayGainScan() else onStartReplayGainScan()
                        },
                        modifier = Modifier.height(36.dp),
                        containerColor = if (isRgScanning) KatanaCrimson.copy(alpha = 0.18f) else PanelSlate,
                        borderColor = if (isRgScanning) KatanaCrimson else CyberYellow,
                        cutSize = 5.dp,
                        testTag = if (isRgScanning) "replaygain_scan_stop_btn" else "replaygain_scan_start_btn"
                    ) {
                        Text(
                            text = stringResource(if (isRgScanning) R.string.replaygain_stop_btn else R.string.replaygain_scan_btn),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isRgScanning) KatanaCrimson else CyberYellow,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        )
                    }
                }
                if (isRgScanning || (scanState != null && scanState.total > 0 && scanState.processed > 0)) {
                    LinearProgressIndicator(
                        progress = { rgFraction },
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

            SettingsToggleRow(
                title = stringResource(R.string.settings_lossy_guard_title),
                subtitle = stringResource(R.string.settings_lossy_guard_sub),
                checked = lossyHeadroomGuard,
                onToggle = onToggleLossyHeadroomGuard,
                accentColor = SignalGreen,
                testTag = "settings_lossy_guard_switch"
            )

            SettingsToggleRow(
                title = stringResource(R.string.settings_float_out_title),
                subtitle = stringResource(R.string.settings_float_out_sub),
                checked = floatOutputEnabled,
                onToggle = onToggleFloatOutput,
                accentColor = CyberYellow,
                testTag = "settings_float_output_switch"
            )

            SettingsToggleRow(
                title = "USB DAC DIRECT SAMPLE RATE",
                subtitle = "Pass native track rate to USB DAC without resampling",
                checked = usbDacDirectRateEnabled,
                onToggle = onToggleUsbDacDirectRate,
                accentColor = SignalGreen,
                testTag = "settings_usb_dac_direct_switch"
            )

            SettingsToggleRow(
                title = "HARDWARE AUDIO OFFLOAD",
                subtitle = "Use DSP chip offload in Pure Direct when screen is off",
                checked = hardwareOffloadEnabled,
                onToggle = onToggleHardwareOffload,
                accentColor = NeonCyan,
                testTag = "settings_hw_offload_switch"
            )

            // Dolby Atmos & Android Spatial Audio (Bluetooth & Built-in Speakers)
            val dolbyAccent = when {
                !dolbyState.hardwareSupported -> MutedSteel
                dolbyState.isActiveForPlayback -> NeonCyan
                else -> CyberYellow
            }
            val dolbyBoxShape = CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(dolbyBoxShape)
                    .background(
                        if (dolbyState.isActiveForPlayback) {
                            NeonCyan.copy(alpha = 0.08f)
                        } else {
                            PanelElevated.copy(alpha = 0.65f)
                        }
                    )
                    .border(
                        width = 1.dp,
                        color = if (dolbyState.isActiveForPlayback) {
                            NeonCyan.copy(alpha = 0.65f)
                        } else {
                            SteelBorder
                        },
                        shape = dolbyBoxShape
                    )
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = WalkmanIcons.SurroundSound,
                        contentDescription = null,
                        tint = dolbyAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "DOLBY ATMOS // SPATIAL",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (dolbyState.hardwareSupported) BoneWhite else MutedSteel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        CyberBadge(
                            label = dolbyState.statusBadge,
                            accentColor = dolbyAccent,
                            filled = dolbyState.isActiveForPlayback
                        )
                    }
                    Switch(
                        checked = dolbyAtmosEnabled && dolbyState.hardwareSupported,
                        enabled = dolbyState.hardwareSupported && !dspConfig.pureDirectBypass,
                        onCheckedChange = {
                            haptics.heavyToggle()
                            onToggleDolbyAtmos()
                        },
                        modifier = Modifier.testTag("settings_dolby_atmos_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = VoidBlack,
                            checkedTrackColor = NeonCyan
                        )
                    )
                }

                Text(
                    text = dolbyState.detailLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSteel,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (dolbyState.hasSystemFxPanel) {
                    val fxShape = CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .clip(fxShape)
                            .background(NeonCyan.copy(alpha = 0.14f))
                            .border(1.dp, NeonCyan.copy(alpha = 0.65f), fxShape)
                            .clickable {
                                haptics.confirm()
                                val intent = DolbySpatialManager.createSystemFxPanelIntent(
                                    context = context,
                                    audioSessionId = AudioEngineBus.activeAudioSessionId
                                )
                                if (intent != null) {
                                    try {
                                        context.startActivity(intent)
                                    } catch (_: Throwable) {
                                    }
                                }
                            }
                            .testTag("settings_open_dolby_panel_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (dolbyState.hasDolbyAtmosEngine) {
                                "OPEN DOLBY ATMOS / SYSTEM FX"
                            } else {
                                "OPEN SYSTEM SPATIAL & AUDIO FX"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = NeonCyan,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

/**
 * Spectrum Visualizer & Metering preferences (Peak Hold Caps + FFT Sensitivity Boost).
 */
@Composable
internal fun SettingsVisualizerCard(
    visualizerPeakHold: Boolean,
    visualizerSensitivity: Float,
    onToggleVisualizerPeakHold: () -> Unit,
    onSelectVisualizerSensitivity: (Float) -> Unit
) {
    val haptics = rememberCyberHaptics()

    CyberPanel(
        modifier = Modifier.fillMaxWidth(),
        borderColor = PhosphorAmber.copy(alpha = 0.55f)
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
                    imageVector = WalkmanIcons.Equalizer,
                    contentDescription = null,
                    tint = PhosphorAmber,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.settings_viz_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = PhosphorAmber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val sensLabel = when {
                    visualizerSensitivity < 0.85f -> "LOW"
                    visualizerSensitivity > 1.15f -> "HIGH"
                    else -> "STD"
                }
                CyberBadge(label = "FFT $sensLabel", accentColor = PhosphorAmber)
            }

            SettingsToggleRow(
                title = "SPECTRUM PEAK HOLD CAPS",
                subtitle = "Floating white peak markers above 32-band LED bars",
                checked = visualizerPeakHold,
                onToggle = onToggleVisualizerPeakHold,
                accentColor = PhosphorAmber,
                testTag = "settings_peak_hold_switch"
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.settings_fft_gain),
                    style = MaterialTheme.typography.labelMedium,
                    color = BoneWhite
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val options = listOf(0.75f to "LOW (0.75X)", 1.0f to "STD (1.0X)", 1.35f to "HIGH (1.35X)")
                    options.forEach { (value, label) ->
                        val selected = abs(visualizerSensitivity - value) < 0.1f
                        val shape = CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clip(shape)
                                .background(if (selected) PhosphorAmber else PanelElevated)
                                .border(1.dp, if (selected) BoneWhite else SteelBorder, shape)
                                .clickable {
                                    haptics.click()
                                    onSelectVisualizerSensitivity(value)
                                }
                                .testTag("settings_fft_sens_${(value * 100).roundToInt()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = if (selected) VoidBlack else BoneWhite,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsSleepTimerCard(
    sleepTimerRemainingMsFlow: StateFlow<Long?>,
    sleepTimerTotalMinFlow: StateFlow<Int?>,
    sleepTimerEndOfTrackFlow: StateFlow<Boolean>? = null,
    onSetSleepTimer: (Int?) -> Unit,
    onSetSleepEndOfTrack: () -> Unit = {}
) {
    val haptics = rememberCyberHaptics()
    val sleepTimerRemainingMs by sleepTimerRemainingMsFlow.collectAsStateWithLifecycle()
    val sleepTimerTotalMin by sleepTimerTotalMinFlow.collectAsStateWithLifecycle()
    val endOfTrackArmed = sleepTimerEndOfTrackFlow?.collectAsStateWithLifecycle()?.value ?: false
    val isActive = sleepTimerRemainingMs != null || endOfTrackArmed

    CyberPanel(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (isActive) KatanaCrimson else SteelBorder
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_sleep_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isActive) KatanaCrimson else BoneWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (endOfTrackArmed) {
                            "Will pause cleanly when the active track finishes"
                        } else {
                            "Smooth 15s gain fade-out or End-of-Track pause"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSteel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val badgeText = when {
                    endOfTrackArmed -> "END TRK"
                    sleepTimerRemainingMs != null -> {
                        val s = ((sleepTimerRemainingMs ?: 0L) / 1000L).coerceAtLeast(0L)
                        String.format(Locale.US, "%02d:%02d", s / 60L, s % 60L)
                    }
                    else -> "OFF"
                }
                CyberBadge(
                    label = badgeText,
                    accentColor = if (isActive) KatanaCrimson else MutedSteel,
                    filled = isActive
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val options = listOf(null to "OFF", 15 to "15M", 30 to "30M", 45 to "45M", 60 to "60M", 90 to "90M")
                options.forEach { (mins, label) ->
                    val selected = (mins == null && !isActive) ||
                        (mins != null && !endOfTrackArmed && sleepTimerTotalMin == mins && sleepTimerRemainingMs != null)
                    val shape = CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(shape)
                            .background(if (selected) KatanaCrimson else PanelElevated)
                            .border(1.dp, if (selected) BoneWhite else SteelBorder, shape)
                            .clickable {
                                if (mins == null) haptics.click() else haptics.confirm()
                                onSetSleepTimer(mins)
                            }
                            .testTag("sleep_opt_${mins ?: 0}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = if (selected) VoidBlack else BoneWhite,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            val endShape = CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clip(endShape)
                    .background(if (endOfTrackArmed) KatanaCrimson else PanelElevated)
                    .border(1.dp, if (endOfTrackArmed) BoneWhite else KatanaCrimson.copy(alpha = 0.55f), endShape)
                    .clickable {
                        haptics.confirm()
                        if (endOfTrackArmed) onSetSleepTimer(null) else onSetSleepEndOfTrack()
                    }
                    .testTag("sleep_opt_end_of_track"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (endOfTrackArmed) "✓ PAUSE AT END OF CURRENT TRACK (ARMED)" else "END OF CURRENT TRACK",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = if (endOfTrackArmed) VoidBlack else KatanaCrimson,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Interactive Cyberpunk PCB Hardware Plate Signature Footer crediting Creator: FCGRE.
 * Tap the monogram plate for a tactile chromatic glitch pulse and rotating creator signature motto!
 */
@Composable
internal fun FcgreCreatorSignatureFooter(
    enableAnimations: Boolean
) {
    val haptics = rememberCyberHaptics()
    val mottos = remember {
        listOf(
            "CRAFTED BY FCGRE // SIGNAL ARCHITECT",
            "FCGRE // ZERO-CLIP AUDIO ENGINE",
            "FCGRE // 64-BIT FLOAT SYNTHESIS",
            "FCGRE // BIT-PERFECT BY OBSESSION"
        )
    }
    var tapCount by remember { mutableIntStateOf(0) }
    var glitchShift by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(tapCount) {
        if (tapCount > 0) {
            glitchShift = 5f
            delay(55)
            glitchShift = -3.5f
            delay(45)
            glitchShift = 2f
            delay(45)
            glitchShift = 0f
        }
    }

    val signalPos = if (enableAnimations) {
        val infinite = rememberInfiniteTransition(label = "fcgre_pcb_pulse")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
            label = "fcgre_trace"
        ).value
    } else {
        0.5f
    }

    val plateShape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp, topEnd = 3.dp, bottomStart = 3.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(plateShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        PanelSlate,
                        ChassisDark,
                        KatanaCrimson.copy(alpha = 0.16f)
                    )
                )
            )
            .border(1.2.dp, CyberYellow.copy(alpha = 0.55f), plateShape)
            .clickable {
                haptics.heavyToggle()
                tapCount++
            }
            .testTag("settings_fcgre_footer")
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val traceColor = SteelBorder.copy(alpha = 0.45f)
            val stroke = 1.dp.toPx()

            val leftPath = Path().apply {
                moveTo(0f, size.height * 0.30f)
                lineTo(size.width * 0.14f, size.height * 0.30f)
                lineTo(size.width * 0.20f, size.height * 0.46f)
            }
            drawPath(leftPath, color = traceColor, style = Stroke(width = stroke))
            drawCircle(color = NeonCyan.copy(alpha = 0.65f), radius = 2.2.dp.toPx(), center = Offset(size.width * 0.20f, size.height * 0.46f))

            val rightPath = Path().apply {
                moveTo(size.width, size.height * 0.70f)
                lineTo(size.width * 0.86f, size.height * 0.70f)
                lineTo(size.width * 0.80f, size.height * 0.54f)
            }
            drawPath(rightPath, color = traceColor, style = Stroke(width = stroke))
            drawCircle(color = CyberYellow.copy(alpha = 0.7f), radius = 2.2.dp.toPx(), center = Offset(size.width * 0.80f, size.height * 0.54f))

            val yBar = size.height - 3.dp.toPx()
            drawLine(
                color = SteelBorder.copy(alpha = 0.4f),
                start = Offset(12.dp.toPx(), yBar),
                end = Offset(size.width - 12.dp.toPx(), yBar),
                strokeWidth = 1.5.dp.toPx()
            )
            val pulseX = 12.dp.toPx() + signalPos * (size.width - 24.dp.toPx())
            drawCircle(
                color = if (tapCount % 2 == 0) CyberYellow else NeonCyan,
                radius = 2.6.dp.toPx(),
                center = Offset(pulseX, yBar)
            )

            val boltInset = 7.dp.toPx()
            val boltR = 1.6.dp.toPx()
            drawCircle(DimSteel, boltR, Offset(boltInset, boltInset))
            drawCircle(DimSteel, boltR, Offset(size.width - boltInset, boltInset))
            drawCircle(DimSteel, boltR, Offset(boltInset, size.height - boltInset))
            drawCircle(DimSteel, boltR, Offset(size.width - boltInset, size.height - boltInset))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_engineered_by),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    letterSpacing = 1.8.sp
                ),
                color = MutedSteel,
                maxLines = 1
            )

            Box(contentAlignment = Alignment.Center) {
                val shiftPx = glitchShift.roundToInt()
                Text(
                    text = "FCGRE",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = ArcadePixelFontFamily,
                        fontSize = 22.sp,
                        letterSpacing = 4.sp
                    ),
                    color = NeonCyan.copy(alpha = 0.55f),
                    modifier = Modifier.offset { IntOffset(-2 - shiftPx, 0) }
                )
                Text(
                    text = "FCGRE",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = ArcadePixelFontFamily,
                        fontSize = 22.sp,
                        letterSpacing = 4.sp
                    ),
                    color = KatanaCrimson.copy(alpha = 0.62f),
                    modifier = Modifier.offset { IntOffset(2 + shiftPx, 0) }
                )
                Text(
                    text = "FCGRE",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = ArcadePixelFontFamily,
                        fontSize = 22.sp,
                        letterSpacing = 4.sp
                    ),
                    color = CyberYellow
                )
            }

            Text(
                text = mottos[tapCount % mottos.size],
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                color = NeonCyan,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CyberBadge(label = "WALKMAN", accentColor = CyberYellow, filled = false)
                CyberBadge(label = "64B DSP", accentColor = NeonCyan, filled = false)
                CyberBadge(label = "TAP PULSE", accentColor = KatanaCrimson, filled = false)
            }
        }
    }
}
