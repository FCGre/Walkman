package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.AudioEngineBus
import com.example.ui.icons.WalkmanIcons
import com.example.ui.theme.PersianFontStyle
import com.example.util.WalkmanCrashReporter
import com.example.BuildConfig
import com.example.R
import com.example.model.AudioOutputRoute
import com.example.model.AudioTelemetry
import com.example.model.DspConfig
import com.example.model.NeoThemeMode
import com.example.ui.components.CyberBadge
import com.example.ui.components.CyberMarqueeText
import com.example.ui.components.CyberModalDialog
import com.example.ui.components.CyberPanel
import com.example.ui.components.CyberTacticalButton
import com.example.ui.components.DspHardwareEngineCard
import com.example.ui.components.DspPlaybackEngineCard
import com.example.ui.components.HapticStrength
import com.example.ui.components.rememberCyberHaptics
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import com.example.util.HardwareProfileState
import com.example.util.PerformanceMode
import kotlinx.coroutines.flow.StateFlow

/**
 * Full-screen Frosted-Glass System Configuration & Maintenance Terminal for Neo Player.
 * Renders over a live GPU-blurred backdrop (API 31+) with a deep frosted obsidian scrim and sticky
 * top header so every setting has crisp contrast with zero background bleed-through.
 */
@Composable
fun SettingsScreen(
    dspConfig: DspConfig,
    telemetryFlow: StateFlow<AudioTelemetry>,
    themeMode: NeoThemeMode,
    hapticStrength: HapticStrength,
    mechanicalSfxEnabled: Boolean,
    crtScanlinesEnabled: Boolean,
    oledPureBlack: Boolean = false,
    keepScreenOn: Boolean,
    pauseOnHeadsetDisconnect: Boolean,
    autoResumeOnHeadsetConnect: Boolean,
    volumeLongPressSkip: Boolean = false,
    resumeLastPosition: Boolean,
    hardwareOffloadEnabled: Boolean,
    lossyHeadroomGuard: Boolean,
    floatOutputEnabled: Boolean = false,
    usbDacDirectRateEnabled: Boolean = true,
    dolbyAtmosEnabled: Boolean = true,
    visualizerPeakHold: Boolean,
    visualizerSensitivity: Float,
    hideShortClips: Boolean,
    minTrackDurationSec: Int = 0,
    excludedFolders: Set<String> = emptySet(),
    allDiscoveredFolders: List<String> = emptyList(),
    seekStepSeconds: Int,
    hardwareProfile: HardwareProfileState,
    activeOutputRoute: AudioOutputRoute,
    trackCount: Int,
    losslessCount: Int,
    playlistCount: Int,
    hasStoragePermission: Boolean,
    sleepTimerRemainingMsFlow: StateFlow<Long?>,
    sleepTimerTotalMinFlow: StateFlow<Int?>,
    sleepTimerEndOfTrackFlow: StateFlow<Boolean>? = null,
    onSelectThemeMode: (NeoThemeMode) -> Unit,
    onSelectHapticStrength: (HapticStrength) -> Unit,
    onToggleMechanicalSfx: () -> Unit,
    onToggleCrtScanlines: () -> Unit,
    onToggleOledPureBlack: () -> Unit = {},
    onToggleKeepScreenOn: () -> Unit,
    onSelectPerformanceMode: (PerformanceMode) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onCrossfadeChange: (Int) -> Unit,
    onToggleSkipSilence: () -> Unit,
    onFineVolumeChange: (Float) -> Unit,
    onStepFineVolume: (Float) -> Unit,
    onToggleResumeLastPosition: () -> Unit,
    onTogglePauseOnDisconnect: () -> Unit,
    onToggleAutoResumeHeadset: () -> Unit,
    onToggleVolumeLongPressSkip: () -> Unit = {},
    onSelectSeekStepSeconds: (Int) -> Unit,
    onToggleAutoDeviceProfiles: () -> Unit,
    onToggleReplayGain: () -> Unit,
    onReplayGainTargetChange: (Float) -> Unit,
    onToggleHardwareOffload: () -> Unit,
    onToggleLossyHeadroomGuard: () -> Unit,
    onToggleFloatOutput: () -> Unit = {},
    onToggleUsbDacDirectRate: () -> Unit = {},
    onToggleDolbyAtmos: () -> Unit = {},
    onToggleVisualizerPeakHold: () -> Unit,
    onSelectVisualizerSensitivity: (Float) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onSetSleepEndOfTrack: () -> Unit = {},
    onToggleHideShortClips: () -> Unit,
    onSelectMinTrackDurationSec: (Int) -> Unit = {},
    onToggleExcludedFolder: (String) -> Unit = {},
    onExportBackup: () -> Unit = {},
    onRestoreBackup: () -> Unit = {},
    onRestoreAutoBackupSnapshot: (java.io.File) -> Unit = {},
    onExportDiagnostics: () -> Unit = {},
    onRescanLibrary: () -> Unit,
    onImportFiles: () -> Unit,
    onScanFolder: () -> Unit,
    onClearCaches: ((String) -> Unit) -> Unit,
    onResetAllSettings: () -> Unit,
    onSelectPersianFontStyle: (PersianFontStyle) -> Unit = {},
    onRefreshBluetoothBattery: () -> Unit = {},
    replayGainScanProgressFlow: StateFlow<com.example.viewmodel.ReplayGainScanProgress>? = null,
    onStartReplayGainScan: () -> Unit = {},
    onCancelReplayGainScan: () -> Unit = {},
    overrideSummaryItems: List<com.example.ui.components.TrackOverrideSummaryItem> = emptyList(),
    onRemoveOverrideItem: (com.example.ui.components.TrackOverrideSummaryItem) -> Unit = {},
    onClearAllOverrides: () -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {

    val context = LocalContext.current
    val haptics = rememberCyberHaptics()
    var cacheFeedback by remember { mutableStateOf<String?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showAutoBackupDialog by remember { mutableStateOf(false) }
    var showServiceLogDialog by remember { mutableStateOf(false) }
    var showOverridesDialog by remember { mutableStateOf(false) }
    var settingsQuery by remember { mutableStateOf("") }
    var crashReportText by remember { mutableStateOf(WalkmanCrashReporter.readLastCrash(context)) }
    val persianFontStyle by AudioEngineBus.persianFontStyle.collectAsStateWithLifecycle()
    val btBattery by AudioEngineBus.bluetoothBatteryPercent.collectAsStateWithLifecycle()
    var hasBtConnectPerm by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val btPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasBtConnectPerm = granted || Build.VERSION.SDK_INT < Build.VERSION_CODES.S
        if (granted) onRefreshBluetoothBattery()
    }
    val q = settingsQuery.trim().lowercase()
    fun matchesSection(vararg keywords: String): Boolean {
        if (q.isEmpty()) return true
        return keywords.any { it.contains(q) }
    }

    // Deep frosted scrim: lets blurred ambient glow breathe on API 31+ while staying 100% legible on all Android versions
    val scrimAlpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.84f else 0.96f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = scrimAlpha))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        CyberYellow.copy(alpha = 0.14f),
                        ChassisDark.copy(alpha = 0.34f),
                        Color.Transparent,
                        VoidBlack.copy(alpha = 0.45f)
                    )
                )
            )
            // Absorb stray taps so nothing behind the blurred overlay can be clicked
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            val compactWidth = maxWidth < 420.dp
            val screenPad = if (compactWidth) 12.dp else 16.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
            ) {
                // Sticky Frosted Obsidian Top Header Bar (zero overlap with scrolling cards)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ChassisDark.copy(alpha = 0.92f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = screenPad, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CyberTacticalButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(44.dp),
                            containerColor = PanelElevated,
                            borderColor = NeonCyan.copy(alpha = 0.75f),
                            cutSize = 7.dp,
                            testTag = "settings_back_button"
                        ) {
                            Icon(
                                imageVector = WalkmanIcons.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = NeonCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_title),
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontSize = if (compactWidth) 19.5.sp else 23.sp
                                ),
                                color = CyberYellow,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            CyberMarqueeText(
                                text = stringResource(R.string.settings_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan
                            )
                        }
                        CyberBadge(
                            label = "v${BuildConfig.VERSION_NAME}",
                            accentColor = CyberYellow,
                            filled = false
                        )
                    }
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = SteelBorder.copy(alpha = 0.75f)
                    )
                }

                // Scrollable Settings Modules
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = screenPad, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Settings Search Bar
                    OutlinedTextField(
                        value = settingsQuery,
                        onValueChange = { settingsQuery = it },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_search_input"),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.settings_search_placeholder),
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSteel
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = WalkmanIcons.Search,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (settingsQuery.isNotEmpty()) {
                                IconButton(onClick = { settingsQuery = "" }) {
                                    Icon(
                                        imageVector = WalkmanIcons.Close,
                                        contentDescription = stringResource(R.string.dialog_close),
                                        tint = MutedSteel,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = SteelBorder,
                            focusedTextColor = BoneWhite,
                            unfocusedTextColor = BoneWhite,
                            cursorColor = CyberYellow,
                            focusedContainerColor = ChassisDark.copy(alpha = 0.7f),
                            unfocusedContainerColor = ChassisDark.copy(alpha = 0.45f)
                        ),
                        shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp)
                    )

                    // 1. Display, HUD Palette, CRT Scanlines & Keep Screen On
                    if (matchesSection("display", "hud", "theme", "palette", "language", "font", "persian", "pixel", "oled", "crt", "screen", "awake", "زبان", "فونت", "پیکسل", "پوسته", "تم", "نمایشگر", "مشکی")) {
                    CyberPanel(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = CyberYellow.copy(alpha = 0.55f)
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
                                    imageVector = WalkmanIcons.Tune,
                                    contentDescription = null,
                                    tint = CyberYellow,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.settings_display_hud),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CyberYellow,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                CyberBadge(label = themeMode.shortTag, accentColor = NeonCyan)
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                NeoThemeMode.entries.forEach { mode ->
                                    val selected = mode == themeMode
                                    val chipShape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp)
                                    val previewSpec = remember(mode) { com.example.ui.theme.NeoPalettes.resolve(mode, null) }
                                    Row(
                                        modifier = Modifier
                                            .height(38.dp)
                                            .clip(chipShape)
                                            .background(if (selected) CyberYellow else PanelElevated)
                                            .border(
                                                width = if (mode == NeoThemeMode.IDROID_MGSV && !selected) 1.2.dp else 1.dp,
                                                color = when {
                                                    selected -> BoneWhite
                                                    mode == NeoThemeMode.IDROID_MGSV -> previewSpec.cyberYellow.copy(alpha = 0.72f)
                                                    else -> SteelBorder
                                                },
                                                shape = chipShape
                                            )
                                            .clickable {
                                                haptics.confirm()
                                                onSelectThemeMode(mode)
                                            }
                                            .padding(horizontal = 10.dp)
                                            .testTag("theme_mode_${mode.id}"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CutCornerShape(2.dp))
                                                .background(if (selected) VoidBlack else previewSpec.cyberYellow)
                                        )
                                        if (mode == NeoThemeMode.IDROID_MGSV) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CutCornerShape(2.dp))
                                                    .background(previewSpec.neonCyan)
                                            )
                                        }
                                        Text(
                                            text = mode.shortTag,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = if (selected) VoidBlack else BoneWhite,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(visible = themeMode == NeoThemeMode.IDROID_MGSV) {
                                val idroidShape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(idroidShape)
                                        .background(PanelElevated.copy(alpha = 0.85f))
                                        .border(1.dp, CyberYellow.copy(alpha = 0.65f), idroidShape)
                                        .padding(10.dp)
                                        .testTag("idroid_theme_preview_card"),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        com.example.ui.components.IdroidDiamondCrest(
                                            primaryColor = CyberYellow,
                                            accentColor = NeonCyan,
                                            modifier = Modifier.size(34.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(R.string.theme_idroid_badge),
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.2.sp),
                                                color = NeonCyan,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = stringResource(R.string.theme_idroid_title),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = CyberYellow,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = stringResource(R.string.theme_idroid_desc),
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                                                color = MutedSteel,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        val swatches = listOf(
                                            stringResource(R.string.theme_idroid_swatch_holo) to CyberYellow,
                                            stringResource(R.string.theme_idroid_swatch_dd) to NeonCyan,
                                            stringResource(R.string.theme_idroid_swatch_alert) to KatanaCrimson,
                                            stringResource(R.string.theme_idroid_swatch_rank) to SignalGreen
                                        )
                                        swatches.forEach { (label, color) ->
                                            val swShape = CutCornerShape(4.dp)
                                            Row(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(swShape)
                                                    .background(VoidBlack.copy(alpha = 0.6f))
                                                    .border(0.8.dp, color.copy(alpha = 0.65f), swShape)
                                                    .padding(horizontal = 5.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CutCornerShape(2.dp))
                                                        .background(color)
                                                )
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                                    color = BoneWhite,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Per-App Language Switcher (AUTO / ENG / فارسی) powered by AppCompat
                            val activeLocaleTags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
                            val selectedLangTag = when {
                                activeLocaleTags.startsWith("fa", ignoreCase = true) -> "fa"
                                activeLocaleTags.startsWith("en", ignoreCase = true) -> "en"
                                else -> ""
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = WalkmanIcons.Language,
                                        contentDescription = null,
                                        tint = NeonCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.settings_language_title),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = BoneWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = stringResource(R.string.settings_language_subtitle),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MutedSteel,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val langOptions = listOf(
                                        Triple("", R.string.settings_lang_auto, "lang_auto"),
                                        Triple("en", R.string.settings_lang_en, "lang_en"),
                                        Triple("fa", R.string.settings_lang_fa, "lang_fa")
                                    )
                                    langOptions.forEach { (tag, labelRes, testId) ->
                                        val isSel = selectedLangTag == tag
                                        val chipShape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(34.dp)
                                                .clip(chipShape)
                                                .background(if (isSel) NeonCyan else PanelElevated)
                                                .border(1.dp, if (isSel) BoneWhite else SteelBorder, chipShape)
                                                .clickable {
                                                    haptics.confirm()
                                                    val locales = if (tag.isEmpty()) {
                                                        LocaleListCompat.getEmptyLocaleList()
                                                    } else {
                                                        LocaleListCompat.forLanguageTags(tag)
                                                    }
                                                    AppCompatDelegate.setApplicationLocales(locales)
                                                }
                                                .testTag(testId),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = stringResource(labelRes),
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = if (isSel) VoidBlack else BoneWhite,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }

                            // Persian Font Style Selector (HYBRID / PIXEL / MODERN)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Column {
                                    Text(
                                        text = stringResource(R.string.settings_persian_font_title),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = BoneWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_persian_font_sub),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedSteel,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val fontOpts = listOf(
                                        Triple(PersianFontStyle.AUTO, R.string.settings_font_auto, "settings_font_auto"),
                                        Triple(PersianFontStyle.PIXEL, R.string.settings_font_pixel, "settings_font_pixel"),
                                        Triple(PersianFontStyle.MODERN, R.string.settings_font_modern, "settings_font_modern")
                                    )
                                    fontOpts.forEach { (styleOpt, labelRes, tag) ->
                                        val isSel = persianFontStyle == styleOpt
                                        val chipShape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(34.dp)
                                                .clip(chipShape)
                                                .background(if (isSel) CyberYellow else PanelElevated)
                                                .border(1.dp, if (isSel) BoneWhite else SteelBorder, chipShape)
                                                .clickable {
                                                    haptics.confirm()
                                                    onSelectPersianFontStyle(styleOpt)
                                                }
                                                .testTag(tag),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = stringResource(labelRes),
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = if (isSel) VoidBlack else BoneWhite,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }

                            SettingsToggleRow(
                                title = stringResource(R.string.settings_oled_title),
                                subtitle = stringResource(R.string.settings_oled_sub),
                                checked = oledPureBlack,
                                onToggle = onToggleOledPureBlack,
                                accentColor = BoneWhite,
                                testTag = "settings_oled_pure_black_switch"
                            )

                            SettingsToggleRow(
                                title = stringResource(R.string.settings_crt_title),
                                subtitle = stringResource(R.string.settings_crt_sub),
                                checked = crtScanlinesEnabled,
                                onToggle = onToggleCrtScanlines,
                                accentColor = NeonCyan,
                                testTag = "settings_crt_scanlines_switch"
                            )

                            SettingsToggleRow(
                                title = stringResource(R.string.settings_keep_awake_title),
                                subtitle = stringResource(R.string.settings_keep_awake_sub),
                                checked = keepScreenOn,
                                onToggle = onToggleKeepScreenOn,
                                accentColor = CyberYellow,
                                testTag = "settings_keep_screen_on_switch"
                            )
                        }
                    }
                    }

                    // 2. Pro Haptic Feedback Engine (4 Intensity Profiles + Tactile Test Pads)
                    if (matchesSection("haptic", "vibrate", "vibration", "feedback", "ویبره", "لمس")) {
                        SettingsProHapticsCard(
                            hapticStrength = hapticStrength,
                            onSelectHapticStrength = onSelectHapticStrength
                        )
                    }

                    // 2b. Walkman Mechanical Cassette Sound Effects Toggle + Foley Preview Pads
                    if (matchesSection("sfx", "sound", "mechanical", "cassette", "click", "صدا", "مکانیکی", "کاست")) {
                        SettingsMechanicalSfxCard(
                            mechanicalSfxEnabled = mechanicalSfxEnabled,
                            onToggleMechanicalSfx = onToggleMechanicalSfx
                        )
                    }

                    // 2c. Live Bluetooth Earbuds Battery % Card
                    if (matchesSection("battery", "earbuds", "bluetooth", "buds", "charge", "شارژ", "بادز", "بلوتوث", "باتری")) {
                        CyberPanel(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = SignalGreen.copy(alpha = 0.55f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = WalkmanIcons.Bluetooth,
                                    contentDescription = null,
                                    tint = if (btBattery != null) SignalGreen else NeonCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.settings_bt_battery_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = BoneWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val subText = when {
                                        btBattery != null -> stringResource(R.string.settings_bt_battery_connected, btBattery!!)
                                        !hasBtConnectPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                                            stringResource(R.string.settings_bt_battery_grant)
                                        else -> stringResource(R.string.settings_bt_battery_none)
                                    }
                                    Text(
                                        text = subText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (btBattery != null) SignalGreen else MutedSteel,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (!hasBtConnectPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    CyberTacticalButton(
                                        onClick = {
                                            haptics.confirm()
                                            btPermLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                                        },
                                        modifier = Modifier.height(34.dp),
                                        containerColor = NeonCyan,
                                        borderColor = BoneWhite,
                                        cutSize = 5.dp,
                                        testTag = "settings_bt_battery_enable_btn"
                                    ) {
                                        Text(
                                            text = stringResource(R.string.settings_bt_battery_grant_btn),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VoidBlack,
                                            modifier = Modifier.padding(horizontal = 8.dp)
                                        )
                                    }
                                } else {
                                    CyberTacticalButton(
                                        onClick = {
                                            haptics.click()
                                            onRefreshBluetoothBattery()
                                        },
                                        modifier = Modifier.height(34.dp),
                                        containerColor = PanelElevated,
                                        borderColor = SignalGreen.copy(alpha = 0.7f),
                                        cutSize = 5.dp,
                                        testTag = "settings_bt_battery_refresh_btn"
                                    ) {
                                        Text(
                                            text = stringResource(R.string.settings_bt_battery_refresh_btn),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SignalGreen,
                                            modifier = Modifier.padding(horizontal = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3. Hardware-Adaptive Performance Engine & OEM Battery Protection
                    if (matchesSection("hardware", "performance", "cpu", "battery", "oem", "سخت‌افزار", "عملکرد", "باتری")) {
                        DspHardwareEngineCard(
                            hardwareProfile = hardwareProfile,
                            onSelectPerformanceMode = onSelectPerformanceMode,
                            onOpenBatterySettings = onOpenBatterySettings
                        )
                    }

                    // 4. Playback & Transition Engine (Gapless/Crossfade, Skip Silence, Fine Volume)
                    if (matchesSection("playback", "crossfade", "gapless", "silence", "volume", "پخش", "کراس", "سکوت", "ولوم")) {
                        DspPlaybackEngineCard(
                            dspConfig = dspConfig,
                            onCrossfadeChange = onCrossfadeChange,
                            onToggleSkipSilence = onToggleSkipSilence,
                            onFineVolumeChange = onFineVolumeChange,
                            onStepFineVolume = onStepFineVolume
                        )
                    }

                    // 5. Headset Automation, Session Resume & Seek Step
                    if (matchesSection("headset", "resume", "seek", "volume", "button", "هدفون", "ادامه", "جستجو")) {
                        SettingsHeadsetAndSeekCard(
                            resumeLastPosition = resumeLastPosition,
                            pauseOnHeadsetDisconnect = pauseOnHeadsetDisconnect,
                            autoResumeOnHeadsetConnect = autoResumeOnHeadsetConnect,
                            volumeLongPressSkip = volumeLongPressSkip,
                            seekStepSeconds = seekStepSeconds,
                            onToggleResumeLastPosition = onToggleResumeLastPosition,
                            onTogglePauseOnDisconnect = onTogglePauseOnDisconnect,
                            onToggleAutoResumeHeadset = onToggleAutoResumeHeadset,
                            onToggleVolumeLongPressSkip = onToggleVolumeLongPressSkip,
                            onSelectSeekStepSeconds = onSelectSeekStepSeconds
                        )
                    }

                    // 6. Audio Output Auto-EQ, ReplayGain, MP3 ISP Guard, Float32, USB DAC & Hardware Offload
                    SettingsOutputAndLoudnessCard(
                        dspConfig = dspConfig,
                        telemetryFlow = telemetryFlow,
                        activeOutputRoute = activeOutputRoute,
                        hardwareOffloadEnabled = hardwareOffloadEnabled,
                        lossyHeadroomGuard = lossyHeadroomGuard,
                        floatOutputEnabled = floatOutputEnabled,
                        usbDacDirectRateEnabled = usbDacDirectRateEnabled,
                        dolbyAtmosEnabled = dolbyAtmosEnabled,
                        onToggleAutoDeviceProfiles = onToggleAutoDeviceProfiles,
                        onToggleReplayGain = onToggleReplayGain,
                        onReplayGainTargetChange = onReplayGainTargetChange,
                        onToggleHardwareOffload = onToggleHardwareOffload,
                        onToggleLossyHeadroomGuard = onToggleLossyHeadroomGuard,
                        onToggleFloatOutput = onToggleFloatOutput,
                        onToggleUsbDacDirectRate = onToggleUsbDacDirectRate,
                        onToggleDolbyAtmos = onToggleDolbyAtmos,
                        replayGainScanProgressFlow = replayGainScanProgressFlow,
                        onStartReplayGainScan = onStartReplayGainScan,
                        onCancelReplayGainScan = onCancelReplayGainScan
                    )

                    // 7. Spectrum Visualizer & Metering Settings
                    SettingsVisualizerCard(
                        visualizerPeakHold = visualizerPeakHold,
                        visualizerSensitivity = visualizerSensitivity,
                        onToggleVisualizerPeakHold = onToggleVisualizerPeakHold,
                        onSelectVisualizerSensitivity = onSelectVisualizerSensitivity
                    )

                    // 8. Sleep Timer with 15s Smooth Gain Fade-Out & End-of-Track Mode
                    SettingsSleepTimerCard(
                        sleepTimerRemainingMsFlow = sleepTimerRemainingMsFlow,
                        sleepTimerTotalMinFlow = sleepTimerTotalMinFlow,
                        sleepTimerEndOfTrackFlow = sleepTimerEndOfTrackFlow,
                        onSetSleepTimer = onSetSleepTimer,
                        onSetSleepEndOfTrack = onSetSleepEndOfTrack
                    )

                    // 9. Library Storage, Short-Clip Filter, Cache Maintenance & Factory Reset
                    CyberPanel(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = NeonCyan.copy(alpha = 0.55f)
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
                                        text = stringResource(R.string.settings_library_maint),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = NeonCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$trackCount TRACKS // $losslessCount LOSSLESS // $playlistCount PLAYLISTS",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedSteel,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                CyberBadge(
                                    label = if (hasStoragePermission) "ACCESS OK" else "LOCKED",
                                    accentColor = if (hasStoragePermission) SignalGreen else KatanaCrimson,
                                    filled = hasStoragePermission
                                )
                            }

                            // Minimum Track Duration Filter (0s / 15s / 30s / 60s)
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_min_dur_filter),
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                        color = BoneWhite
                                    )
                                    Text(
                                        text = if (minTrackDurationSec == 0) "ALL CLIPS" else ">= ${minTrackDurationSec}S",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonCyan
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(0 to "OFF", 15 to "15S", 30 to "30S", 60 to "60S").forEach { (sec, lbl) ->
                                        val selected = minTrackDurationSec == sec || (sec == 30 && hideShortClips && minTrackDurationSec == 0)
                                        val chipShape = CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(32.dp)
                                                .clip(chipShape)
                                                .background(if (selected) NeonCyan else PanelElevated)
                                                .border(1.dp, if (selected) BoneWhite else SteelBorder, chipShape)
                                                .clickable {
                                                    haptics.click()
                                                    onSelectMinTrackDurationSec(sec)
                                                }
                                                .testTag("settings_min_dur_$sec"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = lbl,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = if (selected) VoidBlack else BoneWhite,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            // Folder Blacklist (hide ringtones, WhatsApp Voice Notes, Recordings, etc.)
                            if (allDiscoveredFolders.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = WalkmanIcons.FolderOff,
                                                contentDescription = null,
                                                tint = KatanaCrimson,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.settings_folder_blacklist),
                                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.5.sp),
                                                color = BoneWhite
                                            )
                                        }
                                        if (excludedFolders.isNotEmpty()) {
                                            CyberBadge(
                                                label = "${excludedFolders.size} HIDDEN",
                                                accentColor = KatanaCrimson,
                                                filled = false
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        allDiscoveredFolders.forEach { folder ->
                                            val hidden = folder in excludedFolders
                                            val fShape = CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp)
                                            Box(
                                                modifier = Modifier
                                                    .height(30.dp)
                                                    .clip(fShape)
                                                    .background(if (hidden) KatanaCrimson.copy(alpha = 0.22f) else PanelElevated)
                                                    .border(
                                                        1.dp,
                                                        if (hidden) KatanaCrimson else SteelBorder,
                                                        fShape
                                                    )
                                                    .clickable {
                                                        haptics.click()
                                                        onToggleExcludedFolder(folder)
                                                    }
                                                    .padding(horizontal = 9.dp)
                                                    .testTag("settings_blacklist_folder_$folder"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = if (hidden) "✕ ${folder.uppercase()}" else folder.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                                    color = if (hidden) KatanaCrimson else BoneWhite,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Full JSON Backup & Restore (DSP, EQ, Playlists, Favorites, Bookmarks, Tags)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CyberTacticalButton(
                                    onClick = {
                                        haptics.confirm()
                                        onExportBackup()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp),
                                    containerColor = PanelElevated,
                                    borderColor = SignalGreen.copy(alpha = 0.75f),
                                    cutSize = 6.dp,
                                    enableDefaultHaptic = false,
                                    testTag = "settings_export_backup_button"
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = WalkmanIcons.Backup,
                                            contentDescription = null,
                                            tint = SignalGreen,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.settings_btn_backup),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SignalGreen,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }

                                CyberTacticalButton(
                                    onClick = {
                                        haptics.confirm()
                                        onRestoreBackup()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp),
                                    containerColor = PanelElevated,
                                    borderColor = CyberYellow.copy(alpha = 0.75f),
                                    cutSize = 6.dp,
                                    enableDefaultHaptic = false,
                                    testTag = "settings_restore_backup_button"
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = WalkmanIcons.Restore,
                                            contentDescription = null,
                                            tint = CyberYellow,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.settings_btn_restore),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyberYellow,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            // Auto-Backup Snapshots & Live Service Lifecycle Log
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CyberTacticalButton(
                                    onClick = {
                                        haptics.click()
                                        showAutoBackupDialog = true
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp),
                                    containerColor = PanelElevated,
                                    borderColor = SignalGreen.copy(alpha = 0.6f),
                                    cutSize = 6.dp,
                                    enableDefaultHaptic = false,
                                    testTag = "settings_auto_backup_button"
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_btn_auto_backup),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SignalGreen,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }

                                CyberTacticalButton(
                                    onClick = {
                                        haptics.click()
                                        showServiceLogDialog = true
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp),
                                    containerColor = PanelElevated,
                                    borderColor = NeonCyan.copy(alpha = 0.6f),
                                    cutSize = 6.dp,
                                    enableDefaultHaptic = false,
                                    testTag = "settings_service_log_button"
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_btn_service_log),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonCyan,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            CyberTacticalButton(
                                onClick = {
                                    haptics.click()
                                    showOverridesDialog = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp),
                                containerColor = PanelElevated,
                                borderColor = CyberYellow.copy(alpha = 0.65f),
                                cutSize = 6.dp,
                                enableDefaultHaptic = false,
                                testTag = "settings_overrides_mgr_button"
                            ) {
                                Text(
                                    text = "${stringResource(R.string.settings_btn_overrides)} (${overrideSummaryItems.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyberYellow,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CyberTacticalButton(
                                    onClick = onRescanLibrary,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp),
                                    containerColor = PanelElevated,
                                    borderColor = CyberYellow.copy(alpha = 0.7f),
                                    cutSize = 6.dp,
                                    testTag = "settings_rescan_button"
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = WalkmanIcons.Refresh,
                                            contentDescription = null,
                                            tint = CyberYellow,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.settings_btn_rescan),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyberYellow,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }

                                CyberTacticalButton(
                                    onClick = onImportFiles,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp),
                                    containerColor = PanelElevated,
                                    borderColor = NeonCyan.copy(alpha = 0.7f),
                                    cutSize = 6.dp,
                                    testTag = "settings_import_files_button"
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = WalkmanIcons.AudioFile,
                                            contentDescription = null,
                                            tint = NeonCyan,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.settings_btn_files),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NeonCyan,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }

                                CyberTacticalButton(
                                    onClick = onScanFolder,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp),
                                    containerColor = PanelElevated,
                                    borderColor = SteelBorder,
                                    cutSize = 6.dp,
                                    testTag = "settings_scan_folder_button"
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = WalkmanIcons.FolderOpen,
                                            contentDescription = null,
                                            tint = BoneWhite,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.settings_btn_folder),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BoneWhite,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CyberTacticalButton(
                                    onClick = {
                                        haptics.confirm()
                                        onClearCaches { msg -> cacheFeedback = msg }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp),
                                    containerColor = PanelElevated,
                                    borderColor = PhosphorAmber.copy(alpha = 0.75f),
                                    cutSize = 6.dp,
                                    enableDefaultHaptic = false,
                                    testTag = "settings_clear_cache_button"
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = WalkmanIcons.CleaningServices,
                                            contentDescription = null,
                                            tint = PhosphorAmber,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.settings_btn_purge_cache),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PhosphorAmber,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }

                                CyberTacticalButton(
                                    onClick = {
                                        haptics.warning()
                                        showResetConfirm = true
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp),
                                    containerColor = KatanaCrimson.copy(alpha = 0.14f),
                                    borderColor = KatanaCrimson.copy(alpha = 0.8f),
                                    cutSize = 6.dp,
                                    enableDefaultHaptic = false,
                                    testTag = "settings_reset_all_button"
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = WalkmanIcons.RestartAlt,
                                            contentDescription = null,
                                            tint = KatanaCrimson,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.settings_reset_all_btn),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = KatanaCrimson,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            CyberTacticalButton(
                                onClick = {
                                    haptics.confirm()
                                    onExportDiagnostics()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp),
                                containerColor = PanelElevated,
                                borderColor = NeonCyan.copy(alpha = 0.65f),
                                cutSize = 6.dp,
                                enableDefaultHaptic = false,
                                testTag = "settings_export_diagnostics_button"
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = WalkmanIcons.BugReport,
                                        contentDescription = null,
                                        tint = NeonCyan,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_export_diag_btn),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonCyan,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            cacheFeedback?.let { feedback ->
                                Text(
                                    text = ">> $feedback",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SignalGreen,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // 9b. On-Device Crash Tombstone Viewer
                    if (matchesSection("crash", "log", "tombstone", "error", "bug", "کرش", "خطا", "گزارش")) {
                        CyberPanel(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = if (crashReportText != null) KatanaCrimson.copy(alpha = 0.65f) else SteelBorder
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.settings_crash_log_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (crashReportText != null) KatanaCrimson else BoneWhite
                                        )
                                        Text(
                                            text = stringResource(R.string.settings_crash_log_sub),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MutedSteel,
                                            maxLines = 2
                                        )
                                    }
                                    if (crashReportText != null) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            TextButton(
                                                onClick = {
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    cm?.setPrimaryClip(ClipData.newPlainText("Walkman Crash", crashReportText))
                                                    cacheFeedback = "CRASH LOG COPIED"
                                                }
                                            ) {
                                                Text(stringResource(R.string.settings_crash_log_copy), color = NeonCyan, style = MaterialTheme.typography.labelSmall)
                                            }
                                            TextButton(
                                                onClick = {
                                                    WalkmanCrashReporter.clearLastCrash(context)
                                                    crashReportText = null
                                                    cacheFeedback = "CRASH LOG CLEARED"
                                                }
                                            ) {
                                                Text(stringResource(R.string.settings_crash_log_clear), color = KatanaCrimson, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = crashReportText?.lineSequence()?.take(8)?.joinToString("\n")
                                        ?: stringResource(R.string.settings_crash_log_clean),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = if (crashReportText != null) BoneWhite.copy(alpha = 0.85f) else SignalGreen,
                                    maxLines = 8,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // 10. Creative Cyberpunk Motherboard Signature Footer: FCGRE
                    FcgreCreatorSignatureFooter(
                        enableAnimations = hardwareProfile.enablePulseAnimations
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                }
            }
        }
    }

    if (showResetConfirm) {
        CyberModalDialog(
            onDismissRequest = { showResetConfirm = false },
            accentColor = KatanaCrimson,
            secondaryAccent = CyberYellow,
            title = {
                Text(
                    text = stringResource(R.string.settings_factory_reset_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = KatanaCrimson
                )
            },
            content = {
                Text(
                    text = stringResource(R.string.settings_factory_reset_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = BoneWhite
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        haptics.warning()
                        showResetConfirm = false
                        onResetAllSettings()
                    }
                ) {
                    Text(stringResource(R.string.dialog_restore), color = KatanaCrimson, style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        haptics.click()
                        showResetConfirm = false
                    }
                ) {
                    Text(stringResource(R.string.dialog_cancel), color = MutedSteel, style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }

    if (showAutoBackupDialog) {
        com.example.ui.components.AutoBackupRestoreDialog(
            onRestoreSnapshot = onRestoreAutoBackupSnapshot,
            onDismiss = { showAutoBackupDialog = false }
        )
    }

    if (showServiceLogDialog) {
        com.example.ui.components.ServiceLifecycleLogDialog(
            onDismiss = { showServiceLogDialog = false }
        )
    }

    if (showOverridesDialog) {
        com.example.ui.components.TrackOverridesManagerDialog(
            itemsList = overrideSummaryItems,
            onRemoveItem = onRemoveOverrideItem,
            onClearAll = onClearAllOverrides,
            onDismiss = { showOverridesDialog = false }
        )
    }
}
