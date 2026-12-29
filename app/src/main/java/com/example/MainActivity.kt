package com.example

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.app.Activity
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CutCornerShape
import com.example.ui.icons.WalkmanIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.example.audio.AudioEngineBus
import com.example.data.InFileTagWriter
import com.example.data.TrackDeletionHelper
import com.example.model.AudioTrack
import com.example.ui.components.AbLoopAndBookmarksDialog
import com.example.ui.components.CassetteSpindleIcon
import com.example.ui.components.CrtScanlineOverlay
import com.example.ui.components.CyberMarqueeText
import com.example.ui.components.CyberModalDialog
import com.example.ui.components.CyberPanel
import com.example.ui.components.DialogBlurController
import com.example.ui.components.LocalDialogBlurController
import com.example.ui.components.LyricsTerminalSheet
import com.example.ui.components.PlaybackSpeedDialog
import com.example.ui.components.ReplacedTacticalNavBar
import com.example.ui.components.TacticalNavItem
import com.example.ui.components.BatchMetadataSyncDialog
import com.example.ui.components.BatchTagEditorDialog
import com.example.ui.components.NowPlayingCardRenderer
import com.example.ui.components.TagAndCoverEditorDialog
import com.example.ui.components.TrackDetailsDialog
import com.example.ui.components.WalkmanPredictiveBackContainer
import com.example.ui.components.cyberCutShape
import com.example.ui.navigation.WalkmanDialog
import com.example.ui.navigation.WalkmanOverlay
import com.example.ui.navigation.rememberWalkmanOverlayState
import com.example.ui.screens.CarHudOverlay
import com.example.ui.screens.CrtScopeOverlay
import com.example.ui.screens.DeckScreen
import com.example.ui.screens.DeskStandByOverlay
import com.example.ui.screens.DspConsoleScreen
import com.example.ui.screens.ListeningStatsOverlay
import com.example.ui.screens.QueueScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.ChassisDark
import com.example.ui.theme.CyberYellow
import com.example.ui.theme.KatanaCrimson
import com.example.ui.theme.KuroDeckTheme
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidBlack
import com.example.util.HardwareProfile
import com.example.viewmodel.KuroDeckViewModel
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

private enum class KuroTab(
    val route: String,
    val code: String,
    val labelRes: Int,
    val icon: ImageVector
) {
    DECK("deck", "01", R.string.nav_deck, WalkmanIcons.Album),
    VAULT("vault", "02", R.string.nav_library, WalkmanIcons.LibraryMusic),
    DSP("dsp", "03", R.string.nav_dsp, WalkmanIcons.Equalizer),
    QUEUE("queue", "04", R.string.nav_queue, WalkmanIcons.QueueMusic)
}

class MainActivity : AppCompatActivity() {

    private val deckViewModel: KuroDeckViewModel by viewModels()
    private val keyHandler = Handler(Looper.getMainLooper())
    private var pendingVolumeLongPress: Runnable? = null
    private var volumeLongPressConsumed: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleShortcutIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            NeoPlayerApp(viewModel = deckViewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcutIntent(intent)
    }

    private fun handleShortcutIntent(intent: Intent?) {
        if (intent?.action == "com.example.walkman.SHORTCUT") {
            val action = intent.getStringExtra("walkman_shortcut_action")
            deckViewModel.submitShortcutAction(action)
        }
    }

    override fun onStart() {
        super.onStart()
        AudioEngineBus.onUiForegrounded()
        HardwareProfile.refreshPowerAndThermalState()
    }

    override fun onStop() {
        cancelPendingVolumeSkip()
        AudioEngineBus.onUiBackgrounded()
        super.onStop()
    }

    override fun onDestroy() {
        cancelPendingVolumeSkip()
        super.onDestroy()
    }

    private fun cancelPendingVolumeSkip() {
        pendingVolumeLongPress?.let { keyHandler.removeCallbacks(it) }
        pendingVolumeLongPress = null
    }

    /**
     * Google Play-compliant hardware volume long-press track skipping (no AccessibilityService).
     * When enabled in Settings: hold Vol+ (~450ms) to skip Next, hold Vol- to skip Previous;
     * short presses behave normally and adjust media volume with system HUD.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        val isVolKey = code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN
        if (isVolKey && deckViewModel.uiState.value.volumeLongPressSkip) {
            when (event.action) {
                KeyEvent.ACTION_DOWN -> {
                    if (event.repeatCount == 0) {
                        cancelPendingVolumeSkip()
                        volumeLongPressConsumed = false
                        val runnable = Runnable {
                            volumeLongPressConsumed = true
                            if (code == KeyEvent.KEYCODE_VOLUME_UP) {
                                deckViewModel.skipNext()
                            } else {
                                deckViewModel.skipPrevious()
                            }
                        }
                        pendingVolumeLongPress = runnable
                        keyHandler.postDelayed(runnable, 450L)
                    }
                    return true
                }
                KeyEvent.ACTION_UP -> {
                    cancelPendingVolumeSkip()
                    if (!volumeLongPressConsumed) {
                        val audioManager = getSystemService(AUDIO_SERVICE) as? AudioManager
                        val dir = if (code == KeyEvent.KEYCODE_VOLUME_UP) {
                            AudioManager.ADJUST_RAISE
                        } else {
                            AudioManager.ADJUST_LOWER
                        }
                        audioManager?.adjustStreamVolume(
                            AudioManager.STREAM_MUSIC,
                            dir,
                            AudioManager.FLAG_SHOW_UI
                        )
                    }
                    volumeLongPressConsumed = false
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}

@Composable
private fun NeoPlayerApp(
    viewModel: KuroDeckViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val dspConfig by viewModel.dspConfig.collectAsStateWithLifecycle()
    val hardwareProfile by viewModel.hardwareProfile.collectAsStateWithLifecycle()
    var detailsTrack by remember { mutableStateOf<AudioTrack?>(null) }
    val appContext = LocalContext.current

    DisposableEffect(appContext, uiState.keepScreenOn) {
        val window = (appContext as? Activity)?.window
        if (uiState.keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val isLightTheme = uiState.themeMode.isLightTheme
    var lastAppliedLightBar by remember { mutableStateOf(false) }
    DisposableEffect(appContext, isLightTheme) {
        if (isLightTheme != lastAppliedLightBar) {
            lastAppliedLightBar = isLightTheme
            try {
                val componentActivity = appContext as? AppCompatActivity
                if (componentActivity != null) {
                    val barStyle = if (isLightTheme) {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    }
                    componentActivity.enableEdgeToEdge(
                        statusBarStyle = barStyle,
                        navigationBarStyle = barStyle
                    )
                }
            } catch (_: Throwable) {
            }
        }
        onDispose {}
    }

    val openBatterySettings: () -> Unit = remember(appContext) {
        {
            val opened = runCatching {
                val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(intent)
                true
            }.getOrDefault(false)
            if (!opened) {
                try {
                    val fallback = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", appContext.packageName, null)
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(fallback)
                } catch (_: Throwable) {
                }
            }
        }
    }

    var currentTab by rememberSaveable { mutableStateOf(KuroTab.DECK) }
    val pendingShortcutAction by viewModel.pendingShortcutAction.collectAsStateWithLifecycle()
    LaunchedEffect(pendingShortcutAction, uiState.tracks.isNotEmpty()) {
        val action = pendingShortcutAction ?: return@LaunchedEffect
        when (action) {
            "RESUME" -> {
                currentTab = KuroTab.DECK
                if (!uiState.isPlaying) {
                    viewModel.togglePlayPause()
                }
                viewModel.consumeShortcutAction()
            }
            "DSP_CORE" -> {
                currentTab = KuroTab.DSP
                viewModel.consumeShortcutAction()
            }
            "HIRES" -> {
                currentTab = KuroTab.VAULT
                val hiRes = uiState.tracks.filter {
                    com.example.data.SmartPlaylistEngine.filter(
                        com.example.data.SmartPlaylistKind.HI_RES_LOSSLESS,
                        listOf(it),
                        uiState.playStats
                    ).isNotEmpty()
                }
                if (hiRes.isNotEmpty()) {
                    viewModel.playTrackList(hiRes, hiRes.first())
                }
                viewModel.consumeShortcutAction()
            }
            "SMART_RADIO" -> {
                val seed = uiState.currentTrack ?: uiState.tracks.firstOrNull()
                if (seed != null) {
                    viewModel.startSmartRadioFromTrack(seed)
                    currentTab = KuroTab.DECK
                    viewModel.consumeShortcutAction()
                } else if (!uiState.isScanning) {
                    viewModel.consumeShortcutAction()
                }
            }
            else -> viewModel.consumeShortcutAction()
        }
    }
    val overlayState = rememberWalkmanOverlayState()
    var pendingLrcTrackId by remember { mutableStateOf<String?>(null) }
    var pendingExportPlaylistId by remember { mutableStateOf<String?>(null) }
    val uiActionExceptionHandler = remember {
        CoroutineExceptionHandler { _, err ->
            com.example.util.WalkmanDiagnostics.log("UI_ACT", "Recovered UI coroutine error: ${err.message}")
        }
    }
    val mainScope = rememberCoroutineScope { uiActionExceptionHandler }
    var pendingDeleteConsentTracks by remember { mutableStateOf<List<AudioTrack>>(emptyList()) }
    var pendingAlreadyDeletedTracks by remember { mutableStateOf<List<AudioTrack>>(emptyList()) }
    var pendingFileTagWrite by remember {
        mutableStateOf<Triple<String, String, InFileTagWriter.TagWritePayload>?>(null)
    }
    var batchSyncTargets by remember { mutableStateOf<List<AudioTrack>>(emptyList()) }
    val batchSyncProgress by viewModel.batchSyncProgress.collectAsStateWithLifecycle()

    val writeTagConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val pending = pendingFileTagWrite
        pendingFileTagWrite = null
        if (result.resultCode == Activity.RESULT_OK && pending != null) {
            mainScope.launch(uiActionExceptionHandler) {
                when (val retry = InFileTagWriter.writeTags(appContext, pending.first, pending.second, pending.third)) {
                    is InFileTagWriter.WriteOutcome.Success ->
                        viewModel.publishTagWriteStatus("TAGS WRITTEN TO ${retry.format} FILE")
                    is InFileTagWriter.WriteOutcome.UnsupportedOrFailed ->
                        viewModel.publishTagWriteStatus("FILE TAG WRITE FAILED // ${retry.reason.uppercase()}")
                    is InFileTagWriter.WriteOutcome.RequiresSystemConsent ->
                        viewModel.publishTagWriteStatus("FILE WRITE PERMISSION DENIED")
                }
            }
        }
    }

    val deleteConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val consented = if (result.resultCode == Activity.RESULT_OK) {
            pendingDeleteConsentTracks
        } else {
            emptyList()
        }
        val deletedAll = pendingAlreadyDeletedTracks + consented
        val failedCount = if (result.resultCode == Activity.RESULT_OK) 0 else pendingDeleteConsentTracks.size
        pendingDeleteConsentTracks = emptyList()
        pendingAlreadyDeletedTracks = emptyList()
        if (deletedAll.isNotEmpty() || failedCount > 0) {
            viewModel.finalizeDeletedTracks(deletedAll, failedCount = failedCount)
        }
    }

    val triggerDeleteTracks: (List<AudioTrack>) -> Unit = { targets ->
        if (targets.isNotEmpty()) {
            mainScope.launch {
                when (val outcome = TrackDeletionHelper.deleteTracks(appContext, targets)) {
                    is TrackDeletionHelper.DeleteOutcome.Completed -> {
                        viewModel.finalizeDeletedTracks(outcome.deletedTracks, outcome.failedCount)
                    }
                    is TrackDeletionHelper.DeleteOutcome.RequiresSystemConsent -> {
                        pendingDeleteConsentTracks = outcome.pendingConsentTracks
                        pendingAlreadyDeletedTracks = outcome.alreadyDeletedTracks
                        deleteConsentLauncher.launch(
                            IntentSenderRequest.Builder(outcome.intentSender).build()
                        )
                    }
                }
            }
        }
    }

    // Sub-tab back gestures are handled by WalkmanPredictiveBackContainer inside NeoTabContent.

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val audioGranted = results[audioPermission] == true
        viewModel.onStoragePermissionResult(audioGranted)
    }

    val requestStorageOrRescan: () -> Unit = {
        if (uiState.hasStoragePermission) {
            viewModel.refreshDeviceLibrary()
        } else {
            val perms = buildList {
                add(audioPermission)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }.toTypedArray()
            try {
                permissionsLauncher.launch(perms)
            } catch (_: Throwable) {
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!uiState.hasStoragePermission) {
            val perms = buildList {
                add(audioPermission)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }.toTypedArray()
            try {
                permissionsLauncher.launch(perms)
            } catch (_: Throwable) {
            }
        }
    }

    val fileImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importAudioFiles(uris)
        }
    }

    val folderScanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.importAudioFolder(treeUri)
        }
    }

    val lrcImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val targetId = pendingLrcTrackId ?: uiState.currentTrack?.id
        if (uri != null && targetId != null) {
            viewModel.attachLrcFile(targetId, uri)
        }
        pendingLrcTrackId = null
    }

    val autoEqImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importAutoEqFile(uri)
        }
    }

    // Zero-permission Android Photo Picker for Track Cover Art editing (Google Play compliant)
    val coverArtPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            overlayState.setPickedCoverUri(uri.toString())
        }
    }

    val launchAudioPicker = {
        fileImportLauncher.launch(
            arrayOf(
                "audio/*",
                "audio/flac",
                "audio/x-flac",
                "audio/wav",
                "audio/x-wav",
                "application/ogg"
            )
        )
    }

    val launchLrcPicker: (String?) -> Unit = { trackId ->
        pendingLrcTrackId = trackId ?: uiState.currentTrack?.id
        lrcImportLauncher.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
    }

    val launchAutoEqPicker = {
        autoEqImportLauncher.launch(arrayOf("application/json", "text/plain", "text/*", "*/*"))
    }

    val m3u8ImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importM3u8FromUri(uri)
        }
    }

    val m3u8ExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/x-mpegurl")
    ) { uri ->
        val plId = pendingExportPlaylistId
        if (uri != null && plId != null) {
            viewModel.exportPlaylistToM3u8Uri(plId, uri)
        }
        pendingExportPlaylistId = null
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportFullBackupToUri(uri)
        }
    }

    val backupRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.restoreFullBackupFromUri(uri)
        }
    }

    val diagnosticsExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            viewModel.exportDiagnosticsToUri(uri)
        }
    }

    val launchM3u8Import = {
        m3u8ImportLauncher.launch(arrayOf("audio/x-mpegurl", "application/vnd.apple.mpegurl", "text/*", "*/*"))
    }

    val launchM3u8Export: (com.example.model.UserPlaylist) -> Unit = { playlist ->
        pendingExportPlaylistId = playlist.id
        val safeName = playlist.name.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "walkman_playlist" }
        m3u8ExportLauncher.launch("$safeName.m3u8")
    }

    val launchBackupExport = {
        backupExportLauncher.launch("walkman_backup_v160.json")
    }

    val launchBackupRestore = {
        backupRestoreLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
    }

    val launchDiagnosticsExport = {
        diagnosticsExportLauncher.launch("walkman_diagnostics.txt")
    }

    val shareAutoEqExport: () -> Unit = remember(appContext, viewModel) {
        {
            val exportText = viewModel.buildAutoEqExportText()
            try {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Walkman AutoEQ Profile")
                    putExtra(Intent.EXTRA_TEXT, exportText)
                }
                appContext.startActivity(
                    Intent.createChooser(shareIntent, "Export AutoEQ Text").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Throwable) {
            }
        }
    }

    val shareDspJsonExport: () -> Unit = remember(appContext, viewModel) {
        {
            val exportJson = viewModel.buildDspPresetJson()
            try {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = com.example.data.DspPresetCodec.MIME_TYPE
                    putExtra(Intent.EXTRA_SUBJECT, "Walkman DSP Preset (.json)")
                    putExtra(Intent.EXTRA_TEXT, exportJson)
                }
                appContext.startActivity(
                    Intent.createChooser(shareIntent, "Share DSP Preset JSON").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Throwable) {
            }
        }
    }

    val dialogBlurController = remember { DialogBlurController() }

    KuroDeckTheme(
        themeMode = uiState.themeMode,
        dynamicColors = uiState.dynamicPalette,
        oledPureBlack = uiState.oledPureBlack
    ) {
        CompositionLocalProvider(LocalDialogBlurController provides dialogBlurController) {
            val posterBg = VoidBlack
            val posterPanel = PanelElevated
            val posterPrimary = CyberYellow
            val posterSecondary = NeonCyan
            val posterText = BoneWhite
            val posterMuted = MutedSteel
            val posterBorder = SteelBorder
            val shareTrackPoster: (AudioTrack) -> Unit = remember(
                appContext,
                dspConfig,
                posterBg,
                posterPanel,
                posterPrimary,
                posterSecondary,
                posterText,
                posterMuted,
                posterBorder
            ) {
                { track ->
                    val palette = NowPlayingCardRenderer.PosterPalette(
                        bg = posterBg,
                        panel = posterPanel,
                        primary = posterPrimary,
                        secondary = posterSecondary,
                        text = posterText,
                        muted = posterMuted,
                        border = posterBorder,
                        idroidStyle = uiState.themeMode == com.example.model.NeoThemeMode.IDROID_MGSV
                    )
                    mainScope.launch {
                        val shared = NowPlayingCardRenderer.renderAndSharePoster(
                            context = appContext,
                            track = track,
                            dspConfig = dspConfig,
                            momentaryLufs = AudioEngineBus.momentaryLufs.value,
                            palette = palette
                        )
                        if (!shared) {
                            viewModel.publishTagWriteStatus("POSTER EXPORT FAILED")
                        }
                    }
                }
            }
            val openBatchOnlineSync: (List<AudioTrack>) -> Unit = remember(viewModel) {
                { targets ->
                    viewModel.resetBatchOnlineMetadataSyncState()
                    batchSyncTargets = targets
                }
            }
            val navLabels = KuroTab.entries.map { stringResource(it.labelRes) }
            val navItems = remember(navLabels) {
                KuroTab.entries.mapIndexed { idx, tab ->
                    TacticalNavItem(
                        id = tab.route,
                        code = tab.code,
                        label = navLabels[idx],
                        icon = tab.icon
                    )
                }
            }

            val hasBackdropBlurOverlay = overlayState.needsBackdropBlur || dialogBlurController.hasActiveDialog
            val backdropBlurRadius by animateDpAsState(
                targetValue = if (hasBackdropBlurOverlay) 22.dp else 0.dp,
                animationSpec = tween(200),
                label = "backdrop_blur_radius"
            )
        val isAmoled = uiState.themeMode == com.example.model.NeoThemeMode.AMOLED_VOID
        val isCyberpunk = uiState.themeMode == com.example.model.NeoThemeMode.CYBERPUNK
        val isIdroid = uiState.themeMode == com.example.model.NeoThemeMode.IDROID_MGSV
        val targetTopGlow = when {
            uiState.themeMode.isLightTheme -> ChassisDark
            uiState.oledPureBlack -> VoidBlack
            dspConfig.chronosActive -> KatanaCrimson.copy(alpha = if (isAmoled) 0.14f else 0.24f)
            isAmoled -> CyberYellow.copy(alpha = 0.08f)
            isIdroid -> CyberYellow.copy(alpha = 0.16f)
            isCyberpunk -> CyberYellow.copy(alpha = 0.16f)
            else -> CyberYellow.copy(alpha = 0.18f)
        }
        val targetMidGlow = when {
            uiState.themeMode.isLightTheme -> VoidBlack
            uiState.oledPureBlack -> VoidBlack
            dspConfig.chronosActive -> CyberYellow.copy(alpha = 0.06f)
            isAmoled -> VoidBlack
            isIdroid -> androidx.compose.ui.graphics.Color(0xFF0A2230)
            isCyberpunk -> NeonCyan.copy(alpha = 0.13f)
            else -> NeonCyan.copy(alpha = 0.07f)
        }
        val animatedTopGlow by animateColorAsState(
            targetValue = targetTopGlow,
            animationSpec = tween(durationMillis = 480),
            label = "ambient_top_glow"
        )
        val animatedMidGlow by animateColorAsState(
            targetValue = targetMidGlow,
            animationSpec = tween(durationMillis = 520),
            label = "ambient_mid_glow"
        )
        val rootBackdropBrush = remember(
            uiState.themeMode,
            uiState.oledPureBlack,
            animatedTopGlow,
            animatedMidGlow,
            CyberYellow,
            ChassisDark,
            VoidBlack
        ) {
            if (uiState.themeMode.isLightTheme) {
                Brush.verticalGradient(
                    colors = listOf(
                        animatedTopGlow,
                        animatedMidGlow,
                        CyberYellow.copy(alpha = 0.06f),
                        VoidBlack
                    )
                )
            } else if (uiState.oledPureBlack) {
                Brush.verticalGradient(colors = listOf(VoidBlack, VoidBlack))
            } else {
                Brush.verticalGradient(
                    colors = listOf(
                        animatedTopGlow,
                        animatedMidGlow,
                        if (isAmoled) VoidBlack else ChassisDark.copy(alpha = 0.48f),
                        VoidBlack
                    )
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(rootBackdropBrush)
        ) {
            // MGSV iDroid Holographic Tactical Projection Backdrop (active ONLY in IDROID_MGSV mode)
            if (isIdroid) {
                com.example.ui.components.IdroidHologramBackdrop(
                    chronosActive = dspConfig.chronosActive,
                    oledPureBlack = uiState.oledPureBlack
                )
                com.example.ui.components.IdroidBootFlashOverlay(
                    oledPureBlack = uiState.oledPureBlack
                )
            }

            // Background CRT scanline & slow phosphor sweep sits BEHIND cover art, panels, and buttons
            if (uiState.crtScanlinesEnabled) {
                CrtScanlineOverlay(
                    chronosActive = dspConfig.chronosActive,
                    playbackSpeed = dspConfig.playbackSpeed,
                    isBackgroundLayer = true
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (backdropBlurRadius > 0.dp) Modifier.blur(backdropBlurRadius) else Modifier)
            ) {
                val useNavRail = maxWidth >= 680.dp

                if (useNavRail) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    ) {
                        NavigationRail(
                            containerColor = ChassisDark,
                            contentColor = BoneWhite,
                            modifier = Modifier
                                .fillMaxHeight()
                                .border(1.dp, SteelBorder)
                        ) {
                            KuroTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (currentTab != tab && isIdroid) {
                                            com.example.audio.WalkmanSfxEngine.switchClick()
                                        }
                                        currentTab = tab
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = VoidBlack,
                                        selectedTextColor = CyberYellow,
                                        indicatorColor = CyberYellow,
                                        unselectedIconColor = MutedSteel,
                                        unselectedTextColor = MutedSteel
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            NeoTabContent(
                                currentTab = currentTab,
                                uiState = uiState,
                                dspConfig = dspConfig,
                                telemetryFlow = viewModel.telemetry,
                                positionMsFlow = viewModel.playbackPositionMs,
                                viewModel = viewModel,
                                bottomClearanceForMiniBar = uiState.currentTrack != null,
                                onNavigateToTab = { currentTab = it },
                                onOpenScope = { overlayState.openOverlay(WalkmanOverlay.SCOPE) },
                                onOpenLyrics = { overlayState.openOverlay(WalkmanOverlay.LYRICS) },
                                onOpenAbBookmarks = { overlayState.openDialog(WalkmanDialog.AB_BOOKMARKS) },
                                onOpenCarHud = { overlayState.openOverlay(WalkmanOverlay.CAR_HUD) },
                                onOpenDeskStandBy = { overlayState.openOverlay(WalkmanOverlay.DESK_STANDBY) },
                                onOpenStats = { overlayState.openOverlay(WalkmanOverlay.STATS) },
                                onOpenSleepTimer = { overlayState.openDialog(WalkmanDialog.SLEEP_TIMER) },
                                onOpenSpeedPicker = { overlayState.openDialog(WalkmanDialog.SPEED_PITCH) },
                                onOpenSettings = { overlayState.openOverlay(WalkmanOverlay.SETTINGS) },
                                onEditTrackTags = { track -> overlayState.openTagEditor(track) },
                                onBatchEditTags = { tracks -> overlayState.openBatchTagEditor(tracks) },
                                onImportAutoEq = launchAutoEqPicker,
                                onExportAutoEqText = shareAutoEqExport,
                                onExportDspPresetJson = shareDspJsonExport,
                                onImportM3u8 = launchM3u8Import,
                                onExportPlaylistM3u8 = launchM3u8Export,
                                onAttachLrcForTrack = { track -> launchLrcPicker(track.id) },
                                onRequestStorageOrRescan = requestStorageOrRescan,
                                onImportFiles = launchAudioPicker,
                                onScanFolder = { folderScanLauncher.launch(null) },
                                onDeleteTracks = triggerDeleteTracks,
                                hasFullScreenOverlay = overlayState.hasFullScreenOverlay,
                                onShareCurrentTrackPoster = shareTrackPoster,
                                onOpenBatchOnlineSync = openBatchOnlineSync,
                                onOpenTrackDetails = { detailsTrack = it }
                            )
                            androidx.compose.animation.AnimatedVisibility(
                                visible = currentTab != KuroTab.DECK && uiState.currentTrack != null,
                                enter = slideInVertically(tween(180)) { it } + fadeIn(tween(150)),
                                exit = slideOutVertically(tween(150)) { it } + fadeOut(tween(120)),
                                modifier = Modifier.align(Alignment.BottomCenter)
                            ) {
                                uiState.currentTrack?.let { track ->
                                    MiniDeckBar(
                                        track = track,
                                        isPlaying = uiState.isPlaying,
                                        positionMsFlow = viewModel.playbackPositionMs,
                                        durationMs = uiState.durationMs.takeIf { it > 0L } ?: track.durationMs,
                                        chronosActive = dspConfig.chronosActive,
                                        playbackSpeed = dspConfig.playbackSpeed,
                                        onTapExpand = { currentTab = KuroTab.DECK },
                                        onPlayPause = viewModel::togglePlayPause,
                                        onNext = viewModel::skipNext
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Scaffold(
                        containerColor = androidx.compose.ui.graphics.Color.Transparent,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        bottomBar = {
                            // Keep Scaffold bottomBar height 100% constant across all tabs so DeckScreen
                            // never resizes or zooms when MiniDeckBar appears/disappears!
                            ReplacedTacticalNavBar(
                                items = navItems,
                                selectedId = currentTab.route,
                                onSelect = { id ->
                                    KuroTab.entries.firstOrNull { it.route == id }?.let {
                                        if (currentTab != it && isIdroid) {
                                            com.example.audio.WalkmanSfxEngine.switchClick()
                                        }
                                        currentTab = it
                                    }
                                },
                                isAudioPlaying = uiState.isPlaying
                            )
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            NeoTabContent(
                                currentTab = currentTab,
                                uiState = uiState,
                                dspConfig = dspConfig,
                                telemetryFlow = viewModel.telemetry,
                                positionMsFlow = viewModel.playbackPositionMs,
                                viewModel = viewModel,
                                bottomClearanceForMiniBar = uiState.currentTrack != null,
                                onNavigateToTab = { currentTab = it },
                                onOpenScope = { overlayState.openOverlay(WalkmanOverlay.SCOPE) },
                                onOpenLyrics = { overlayState.openOverlay(WalkmanOverlay.LYRICS) },
                                onOpenAbBookmarks = { overlayState.openDialog(WalkmanDialog.AB_BOOKMARKS) },
                                onOpenCarHud = { overlayState.openOverlay(WalkmanOverlay.CAR_HUD) },
                                onOpenDeskStandBy = { overlayState.openOverlay(WalkmanOverlay.DESK_STANDBY) },
                                onOpenStats = { overlayState.openOverlay(WalkmanOverlay.STATS) },
                                onOpenSleepTimer = { overlayState.openDialog(WalkmanDialog.SLEEP_TIMER) },
                                onOpenSpeedPicker = { overlayState.openDialog(WalkmanDialog.SPEED_PITCH) },
                                onOpenSettings = { overlayState.openOverlay(WalkmanOverlay.SETTINGS) },
                                onEditTrackTags = { track -> overlayState.openTagEditor(track) },
                                onBatchEditTags = { tracks -> overlayState.openBatchTagEditor(tracks) },
                                onImportAutoEq = launchAutoEqPicker,
                                onExportAutoEqText = shareAutoEqExport,
                                onExportDspPresetJson = shareDspJsonExport,
                                onImportM3u8 = launchM3u8Import,
                                onExportPlaylistM3u8 = launchM3u8Export,
                                onAttachLrcForTrack = { track -> launchLrcPicker(track.id) },
                                onRequestStorageOrRescan = requestStorageOrRescan,
                                onImportFiles = launchAudioPicker,
                                onScanFolder = { folderScanLauncher.launch(null) },
                                onDeleteTracks = triggerDeleteTracks,
                                hasFullScreenOverlay = overlayState.hasFullScreenOverlay,
                                onShareCurrentTrackPoster = shareTrackPoster,
                                onOpenBatchOnlineSync = openBatchOnlineSync,
                                onOpenTrackDetails = { detailsTrack = it }
                            )

                            AnimatedVisibility(
                                visible = currentTab != KuroTab.DECK && uiState.currentTrack != null,
                                enter = slideInVertically(tween(180)) { it } + fadeIn(tween(150)),
                                exit = slideOutVertically(tween(150)) { it } + fadeOut(tween(120)),
                                modifier = Modifier.align(Alignment.BottomCenter)
                            ) {
                                uiState.currentTrack?.let { track ->
                                    MiniDeckBar(
                                        track = track,
                                        isPlaying = uiState.isPlaying,
                                        positionMsFlow = viewModel.playbackPositionMs,
                                        durationMs = uiState.durationMs.takeIf { it > 0L } ?: track.durationMs,
                                        chronosActive = dspConfig.chronosActive,
                                        playbackSpeed = dspConfig.playbackSpeed,
                                        onTapExpand = { currentTab = KuroTab.DECK },
                                        onPlayPause = viewModel::togglePlayPause,
                                        onNext = viewModel::skipNext
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Full-Screen CRT Oscilloscope & Vectorscope Overlay
            AnimatedVisibility(
                visible = overlayState.activeOverlay == WalkmanOverlay.SCOPE,
                enter = fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.95f),
                exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.96f)
            ) {
                WalkmanPredictiveBackContainer(
                    enabled = true,
                    onDismiss = overlayState::dismissOverlay
                ) {
                    CrtScopeOverlay(
                        track = uiState.currentTrack,
                        telemetryFlow = viewModel.telemetry,
                        isPlaying = uiState.isPlaying,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onSkipPrevious = viewModel::skipPrevious,
                        onSkipNext = viewModel::skipNext,
                        onDismiss = overlayState::dismissOverlay
                    )
                }
            }

            // Replaced-Style Synced CRT Lyrics Terminal Overlay
            AnimatedVisibility(
                visible = overlayState.activeOverlay == WalkmanOverlay.LYRICS,
                enter = slideInVertically { it / 2 } + fadeIn(tween(220)),
                exit = slideOutVertically { it / 2 } + fadeOut(tween(180))
            ) {
                WalkmanPredictiveBackContainer(
                    enabled = true,
                    onDismiss = overlayState::dismissOverlay
                ) {
                    LyricsTerminalSheet(
                        track = uiState.currentTrack,
                        lyrics = uiState.activeLyrics,
                        positionMsFlow = viewModel.playbackPositionMs,
                        lyricsOffsetMs = uiState.lyricsOffsetMs,
                        isFetchingOnline = uiState.isFetchingOnlineLyrics,
                        onSeekTo = viewModel::seekTo,
                        onFetchOnlineClick = viewModel::fetchOnlineLyricsForCurrentTrack,
                        onAdjustOffset = viewModel::adjustLyricsOffset,
                        onResetOffset = viewModel::resetLyricsOffset,
                        onImportLrcClick = { launchLrcPicker(uiState.currentTrack?.id) },
                        onFontScaleChange = viewModel::setLyricFontScale,
                        onHighContrastChange = viewModel::setLyricHighContrast,
                        onDismiss = overlayState::dismissOverlay
                    )
                }
            }

            // Full-Screen Gesture-Driven Car / Cyber HUD Mode
            AnimatedVisibility(
                visible = overlayState.activeOverlay == WalkmanOverlay.CAR_HUD,
                enter = fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.96f),
                exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.96f)
            ) {
                WalkmanPredictiveBackContainer(
                    enabled = true,
                    onDismiss = overlayState::dismissOverlay
                ) {
                    CarHudOverlay(
                        track = uiState.currentTrack,
                        isPlaying = uiState.isPlaying,
                        positionMsFlow = viewModel.playbackPositionMs,
                        durationMs = uiState.durationMs.takeIf { it > 0L } ?: (uiState.currentTrack?.durationMs ?: 1000L),
                        fineVolumeGain = dspConfig.fineVolumeGain,
                        hasActiveLoop = uiState.loopPointAMs != null && uiState.loopPointBMs != null,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onPrevious = viewModel::skipPrevious,
                        onNext = viewModel::skipNext,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onStepFineVolume = viewModel::stepFineVolume,
                        onDismiss = overlayState::dismissOverlay
                    )
                }
            }

            // Full-Screen Desk / StandBy Retro Tape Deck & Bedside Clock Mode
            AnimatedVisibility(
                visible = overlayState.activeOverlay == WalkmanOverlay.DESK_STANDBY,
                enter = fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.97f),
                exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.97f)
            ) {
                WalkmanPredictiveBackContainer(
                    enabled = true,
                    onDismiss = overlayState::dismissOverlay
                ) {
                    DeskStandByOverlay(
                        track = uiState.currentTrack,
                        isPlaying = uiState.isPlaying,
                        chronosActive = dspConfig.chronosActive,
                        playbackSpeed = dspConfig.playbackSpeed,
                        positionMsFlow = viewModel.playbackPositionMs,
                        durationMs = uiState.durationMs.takeIf { it > 0L } ?: (uiState.currentTrack?.durationMs ?: 1000L),
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onSkipPrevious = viewModel::skipPrevious,
                        onSkipNext = viewModel::skipNext,
                        onDismiss = overlayState::dismissOverlay
                    )
                }
            }

            // Full-Screen Cyberpunk Listening Telemetry & Statistics Terminal
            AnimatedVisibility(
                visible = overlayState.activeOverlay == WalkmanOverlay.STATS,
                enter = slideInVertically { it / 2 } + fadeIn(tween(220)),
                exit = slideOutVertically { it / 2 } + fadeOut(tween(180))
            ) {
                WalkmanPredictiveBackContainer(
                    enabled = true,
                    onDismiss = overlayState::dismissOverlay
                ) {
                    ListeningStatsOverlay(
                        tracks = uiState.tracks,
                        playStats = uiState.playStats,
                        onPlayTrack = { track ->
                            viewModel.selectAndPlayTrack(track)
                            currentTab = KuroTab.DECK
                        },
                        onDismiss = overlayState::dismissOverlay
                    )
                }
            }

            // Full-Screen Frosted System Settings & Maintenance Terminal (with FCGRE Creator Plate)
            AnimatedVisibility(
                visible = overlayState.activeOverlay == WalkmanOverlay.SETTINGS,
                enter = slideInVertically { it / 4 } + fadeIn(tween(190)),
                exit = slideOutVertically { it / 4 } + fadeOut(tween(150))
            ) {
                val losslessCount = remember(uiState.tracks) {
                    uiState.tracks.count { it.isLossless }
                }
                WalkmanPredictiveBackContainer(
                    enabled = true,
                    onDismiss = overlayState::dismissOverlay
                ) {
                    SettingsScreen(
                        dspConfig = dspConfig,
                        telemetryFlow = viewModel.telemetry,
                        themeMode = uiState.themeMode,
                        hapticStrength = uiState.hapticStrength,
                        mechanicalSfxEnabled = uiState.mechanicalSfxEnabled,
                        crtScanlinesEnabled = uiState.crtScanlinesEnabled,
                        oledPureBlack = uiState.oledPureBlack,
                        keepScreenOn = uiState.keepScreenOn,
                        pauseOnHeadsetDisconnect = uiState.pauseOnHeadsetDisconnect,
                        autoResumeOnHeadsetConnect = uiState.autoResumeOnHeadsetConnect,
                        volumeLongPressSkip = uiState.volumeLongPressSkip,
                        resumeLastPosition = uiState.resumeLastPosition,
                        hardwareOffloadEnabled = uiState.hardwareOffloadEnabled,
                        lossyHeadroomGuard = uiState.lossyHeadroomGuard,
                        floatOutputEnabled = uiState.floatOutputEnabled,
                        usbDacDirectRateEnabled = uiState.usbDacDirectRateEnabled,
                        dolbyAtmosEnabled = uiState.dolbyAtmosEnabled,
                        visualizerPeakHold = uiState.visualizerPeakHold,
                        visualizerSensitivity = uiState.visualizerSensitivity,
                        hideShortClips = uiState.hideShortClips,
                        minTrackDurationSec = uiState.minTrackDurationSec,
                        excludedFolders = uiState.excludedFolders,
                        allDiscoveredFolders = uiState.allDiscoveredFolders,
                        seekStepSeconds = uiState.seekStepSeconds,
                        hardwareProfile = hardwareProfile,
                        activeOutputRoute = uiState.activeOutputRoute,
                        trackCount = uiState.tracks.size,
                        losslessCount = losslessCount,
                        playlistCount = uiState.playlists.size,
                        hasStoragePermission = uiState.hasStoragePermission,
                        sleepTimerRemainingMsFlow = viewModel.sleepTimerRemainingMs,
                        sleepTimerTotalMinFlow = viewModel.sleepTimerTotalMin,
                        sleepTimerEndOfTrackFlow = viewModel.sleepTimerEndOfTrack,
                        replayGainScanProgressFlow = viewModel.replayGainScanProgress,
                        onStartReplayGainScan = { viewModel.startReplayGainLibraryScan(onlyMissing = true) },
                        onCancelReplayGainScan = viewModel::cancelReplayGainLibraryScan,
                        onSelectThemeMode = viewModel::setThemeMode,
                        onSelectHapticStrength = viewModel::setHapticStrength,
                        onToggleMechanicalSfx = viewModel::toggleMechanicalSfx,
                        onToggleCrtScanlines = viewModel::toggleCrtScanlines,
                        onToggleOledPureBlack = viewModel::toggleOledPureBlack,
                        onToggleKeepScreenOn = viewModel::toggleKeepScreenOn,
                        onSelectPerformanceMode = viewModel::setPerformanceMode,
                        onOpenBatterySettings = openBatterySettings,
                        onCrossfadeChange = viewModel::updateCrossfadeSeconds,
                        onToggleSkipSilence = viewModel::toggleSkipSilence,
                        onFineVolumeChange = viewModel::updateFineVolume,
                        onStepFineVolume = viewModel::stepFineVolume,
                        onToggleResumeLastPosition = viewModel::toggleResumeLastPosition,
                        onTogglePauseOnDisconnect = viewModel::togglePauseOnHeadsetDisconnect,
                        onToggleAutoResumeHeadset = viewModel::toggleAutoResumeOnHeadsetConnect,
                        onToggleVolumeLongPressSkip = viewModel::toggleVolumeLongPressSkip,
                        onSelectSeekStepSeconds = viewModel::setSeekStepSeconds,
                        onToggleAutoDeviceProfiles = viewModel::toggleAutoDeviceProfiles,
                        onToggleReplayGain = viewModel::toggleReplayGain,
                        onReplayGainTargetChange = viewModel::updateReplayGainTarget,
                        onToggleHardwareOffload = viewModel::toggleHardwareOffload,
                        onToggleLossyHeadroomGuard = viewModel::toggleLossyHeadroomGuard,
                        onToggleFloatOutput = viewModel::toggleFloatOutput,
                        onToggleUsbDacDirectRate = viewModel::toggleUsbDacDirectRate,
                        onToggleDolbyAtmos = viewModel::toggleDolbyAtmos,
                        onToggleVisualizerPeakHold = viewModel::toggleVisualizerPeakHold,
                        onSelectVisualizerSensitivity = viewModel::setVisualizerSensitivity,
                        onSetSleepTimer = viewModel::setSleepTimerMinutes,
                        onSetSleepEndOfTrack = viewModel::setSleepTimerEndOfTrack,
                        onToggleHideShortClips = viewModel::toggleHideShortClips,
                        onSelectMinTrackDurationSec = viewModel::setMinTrackDurationSec,
                        onToggleExcludedFolder = viewModel::toggleExcludedFolder,
                        onExportBackup = launchBackupExport,
                        onRestoreBackup = launchBackupRestore,
                        onRestoreAutoBackupSnapshot = viewModel::restoreAutoBackupSnapshot,
                        onExportDiagnostics = launchDiagnosticsExport,
                        onRescanLibrary = requestStorageOrRescan,
                        onImportFiles = launchAudioPicker,
                        onScanFolder = { folderScanLauncher.launch(null) },
                        onClearCaches = viewModel::clearAppCaches,
                        onResetAllSettings = viewModel::resetAllSettings,
                        onSelectPersianFontStyle = viewModel::setPersianFontStyle,
                        onRefreshBluetoothBattery = viewModel::refreshBluetoothBattery,
                        overrideSummaryItems = remember(
                            uiState.tracks,
                            uiState.trackOverridesVersion
                        ) {
                            val titleById = uiState.tracks.associate { it.id to it.title }
                            com.example.ui.components.buildOverrideSummaryItems(
                                titleById = { id -> titleById[id] ?: id },
                                speedMap = com.example.audio.AudioEngineBus.perTrackSpeedMap,
                                trackPresetMap = com.example.audio.AudioEngineBus.perTrackPresetMap,
                                albumPresetMap = com.example.audio.AudioEngineBus.perAlbumPresetMap,
                                savedLoops = com.example.audio.AudioEngineBus.savedAbLoops
                            )
                        },
                        onRemoveOverrideItem = viewModel::removeTrackOverrideItem,
                        onClearAllOverrides = viewModel::clearAllTrackOverrides,
                        onDismiss = overlayState::dismissOverlay
                    )
                }
            }

            // A-B Loop & Timestamped Bookmarks Console Dialog
            if (overlayState.activeDialog == WalkmanDialog.AB_BOOKMARKS) {
                val posMs by viewModel.playbackPositionMs.collectAsStateWithLifecycle()
                AbLoopAndBookmarksDialog(
                    track = uiState.currentTrack,
                    currentPositionMs = posMs,
                    loopPointAMs = uiState.loopPointAMs,
                    loopPointBMs = uiState.loopPointBMs,
                    bookmarks = uiState.bookmarks,
                    onSetA = viewModel::setLoopPointA,
                    onSetB = viewModel::setLoopPointB,
                    onClearLoop = viewModel::clearAbLoop,
                    onSaveLoopAsBookmark = viewModel::saveCurrentAbLoopAsBookmark,
                    onAddBookmark = viewModel::addBookmarkAtCurrentPosition,
                    onJumpToMs = viewModel::seekTo,
                    onDeleteBookmark = viewModel::deleteBookmark,
                    onDismiss = overlayState::dismissDialog
                )
            }

            // Non-Destructive Tag & Cover Art Editor Dialog
            overlayState.editingTagsTrack?.let { targetTrack ->
                TagAndCoverEditorDialog(
                    track = targetTrack,
                    pickedCoverUri = overlayState.pickedTagCoverUri,
                    onPickCoverArt = {
                        coverArtPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onSave = { title, artist, album, coverUri, clearCover, albumArtist, genre, year, trackNumber, composer, comment, writeToFile ->
                        viewModel.saveTagOverride(
                            trackId = targetTrack.id,
                            title = title,
                            artist = artist,
                            album = album,
                            customArtworkUri = coverUri,
                            clearCover = clearCover,
                            albumArtist = albumArtist,
                            genre = genre,
                            year = year,
                            trackNumber = trackNumber,
                            composer = composer,
                            comment = comment
                        )
                        if (writeToFile) {
                            mainScope.launch {
                                val effectiveCover = if (clearCover) null else (coverUri ?: targetTrack.artworkUri)
                                val artBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    InFileTagWriter.loadArtworkBytes(appContext, effectiveCover)
                                }
                                val payload = InFileTagWriter.TagWritePayload(
                                    title = title,
                                    artist = artist,
                                    album = album,
                                    albumArtist = albumArtist,
                                    genre = genre,
                                    year = year,
                                    trackNumber = trackNumber,
                                    composer = composer,
                                    comment = comment,
                                    artworkBytes = artBytes
                                )
                                when (val out = InFileTagWriter.writeTags(appContext, targetTrack.uri, targetTrack.formatLabel, payload)) {
                                    is InFileTagWriter.WriteOutcome.Success ->
                                        viewModel.publishTagWriteStatus("TAGS WRITTEN TO ${out.format} FILE")
                                    is InFileTagWriter.WriteOutcome.RequiresSystemConsent -> {
                                        pendingFileTagWrite = Triple(targetTrack.uri, targetTrack.formatLabel, payload)
                                        writeTagConsentLauncher.launch(
                                            IntentSenderRequest.Builder(out.intentSender).build()
                                        )
                                    }
                                    is InFileTagWriter.WriteOutcome.UnsupportedOrFailed ->
                                        viewModel.publishTagWriteStatus("FILE TAG WRITE FAILED // ${out.reason.uppercase()}")
                                }
                            }
                        }
                        overlayState.dismissTagEditor()
                    },
                    onResetOriginal = {
                        viewModel.resetTagOverride(targetTrack.id)
                        overlayState.dismissTagEditor()
                    },
                    onDismiss = overlayState::dismissTagEditor
                )
            }

            // Batch Tag & Shared Cover Art Editor Dialog (Vault Multi-Select)
            if (overlayState.batchEditingTracks.isNotEmpty()) {
                val batchTargets = overlayState.batchEditingTracks
                BatchTagEditorDialog(
                    selectedCount = batchTargets.size,
                    pickedCoverUri = overlayState.pickedTagCoverUri,
                    onPickCoverArt = {
                        coverArtPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onApplyBatch = { artist, album, genre, year, artworkUri ->
                        viewModel.applyBatchTagOverride(
                            tracks = batchTargets,
                            artist = artist,
                            album = album,
                            genre = genre,
                            year = year,
                            customArtworkUri = artworkUri
                        )
                        overlayState.dismissBatchTagEditor()
                    },
                    onDismiss = overlayState::dismissBatchTagEditor
                )
            }

            // Precision User-Selectable Playback Speed & Pitch Dialog
            if (overlayState.activeDialog == WalkmanDialog.SPEED_PITCH) {
                PlaybackSpeedDialog(
                    currentSpeed = dspConfig.playbackSpeed,
                    currentPitch = dspConfig.playbackPitch,
                    onSpeedChange = viewModel::updateSpeed,
                    onPitchChange = viewModel::updatePitch,
                    onReset = viewModel::resetPlaybackSpeed,
                    onDismiss = overlayState::dismissDialog
                )
            }

            // Quick Sleep Timer Modal Dialog (triggered from Deck header)
            if (overlayState.activeDialog == WalkmanDialog.SLEEP_TIMER) {
                SleepTimerQuickDialog(
                    remainingMsFlow = viewModel.sleepTimerRemainingMs,
                    selectedMinFlow = viewModel.sleepTimerTotalMin,
                    endOfTrackFlow = viewModel.sleepTimerEndOfTrack,
                    fadeCurveFlow = com.example.audio.AudioEngineBus.sleepFadeCurve,
                    onSelectFadeCurve = viewModel::setSleepFadeCurve,
                    onSelectMinutes = { mins ->
                        viewModel.setSleepTimerMinutes(mins)
                        overlayState.dismissDialog()
                    },
                    onSelectEndOfTrack = {
                        viewModel.setSleepTimerEndOfTrack()
                        overlayState.dismissDialog()
                    },
                    onDismiss = overlayState::dismissDialog
                )
            }

            // Frosted Full-Spec Track Details Modal
            detailsTrack?.let { target ->
                TrackDetailsDialog(
                    track = target,
                    playStat = uiState.playStats[target.id],
                    onDismiss = { detailsTrack = null }
                )
            }

            // Batch Online Cover Art & Metadata Sync Modal Dialog
            if (batchSyncTargets.isNotEmpty()) {
                val missingCount = remember(batchSyncTargets) {
                    viewModel.countTracksNeedingOnlineMetadata(batchSyncTargets)
                }
                BatchMetadataSyncDialog(
                    targetCount = batchSyncTargets.size,
                    missingCount = missingCount,
                    progress = batchSyncProgress,
                    onStartSync = { source, onlyMissing ->
                        viewModel.startBatchOnlineMetadataSync(
                            targets = batchSyncTargets,
                            sourceFilter = source,
                            onlyMissingCoverOrArtist = onlyMissing
                        )
                    },
                    onCancelSync = viewModel::cancelBatchOnlineMetadataSync,
                    onDismiss = {
                        viewModel.cancelBatchOnlineMetadataSync()
                        viewModel.resetBatchOnlineMetadataSyncState()
                        batchSyncTargets = emptyList()
                    }
                )
            }
        }
        }
    }
}

@Composable
private fun SleepTimerQuickDialog(
    remainingMsFlow: StateFlow<Long?>,
    selectedMinFlow: StateFlow<Int?>,
    endOfTrackFlow: StateFlow<Boolean>,
    fadeCurveFlow: StateFlow<com.example.audio.SleepFadeCurve> = com.example.audio.AudioEngineBus.sleepFadeCurve,
    onSelectFadeCurve: (com.example.audio.SleepFadeCurve) -> Unit = {},
    onSelectMinutes: (Int?) -> Unit,
    onSelectEndOfTrack: () -> Unit,
    onDismiss: () -> Unit
) {
    val remainingMs by remainingMsFlow.collectAsStateWithLifecycle()
    val selectedMin by selectedMinFlow.collectAsStateWithLifecycle()
    val endOfTrack by endOfTrackFlow.collectAsStateWithLifecycle()
    val fadeCurve by fadeCurveFlow.collectAsStateWithLifecycle()
    var customMinutes by remember { mutableStateOf(25) }
    val activeLabel = when {
        endOfTrack -> "ARMED // WILL PAUSE AFTER CURRENT TRACK"
        remainingMs != null -> {
            val s = ((remainingMs ?: 0L) / 1000L).coerceAtLeast(0L)
            String.format(Locale.US, "ACTIVE // %02d:%02d REMAINING", s / 60L, s % 60L)
        }
        else -> "AUTO-PAUSE WITH SMOOTH 15S GAIN FADE-OUT"
    }

    CyberModalDialog(
        onDismissRequest = onDismiss,
        accentColor = KatanaCrimson,
        secondaryAccent = CyberYellow,
        title = {
            Text(
                text = stringResource(R.string.dialog_sleep_timer),
                style = MaterialTheme.typography.headlineSmall,
                color = CyberYellow
            )
        },
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = activeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (remainingMs != null || endOfTrack) KatanaCrimson else MutedSteel
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val options = listOf(null to "OFF", 15 to "15M", 30 to "30M", 45 to "45M", 60 to "60M")
                    options.forEach { (mins, label) ->
                        val active = (mins == null && remainingMs == null && !endOfTrack) ||
                            (mins != null && selectedMin == mins && remainingMs != null)
                        val shape = CutCornerShape(4.dp)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(shape)
                                .background(if (active) KatanaCrimson else PanelElevated)
                                .border(1.dp, if (active) BoneWhite else SteelBorder, shape)
                                .clickable { onSelectMinutes(mins) }
                                .testTag("dialog_sleep_${mins ?: 0}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                color = if (active) VoidBlack else BoneWhite,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                val eotShape = CutCornerShape(4.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(eotShape)
                        .background(if (endOfTrack) KatanaCrimson else PanelElevated)
                        .border(1.dp, if (endOfTrack) BoneWhite else SteelBorder, eotShape)
                        .clickable(onClick = onSelectEndOfTrack)
                        .testTag("dialog_sleep_end_of_track"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (endOfTrack) "END OF TRACK // ARMED" else "PAUSE AT END OF CURRENT TRACK",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                        color = if (endOfTrack) VoidBlack else BoneWhite,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                // Custom Minutes Stepper
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val stepShape = CutCornerShape(4.dp)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .clip(stepShape)
                            .background(PanelElevated)
                            .border(1.dp, SteelBorder, stepShape)
                            .clickable { customMinutes = (customMinutes - 5).coerceAtLeast(5) }
                            .testTag("dialog_sleep_custom_minus"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("-5", style = MaterialTheme.typography.labelMedium, color = BoneWhite)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .height(40.dp)
                            .clip(stepShape)
                            .background(PanelElevated)
                            .border(1.dp, NeonCyan.copy(alpha = 0.65f), stepShape)
                            .clickable { onSelectMinutes(customMinutes) }
                            .testTag("dialog_sleep_custom_apply"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.sleep_custom_apply, customMinutes),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                            color = NeonCyan,
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .clip(stepShape)
                            .background(PanelElevated)
                            .border(1.dp, SteelBorder, stepShape)
                            .clickable { customMinutes = (customMinutes + 5).coerceAtMost(180) }
                            .testTag("dialog_sleep_custom_plus"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("+5", style = MaterialTheme.typography.labelMedium, color = BoneWhite)
                    }
                }

                // Fade-Out Curve Selector (LINEAR vs LOG)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.sleep_fade_curve_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSteel,
                        modifier = Modifier.weight(1f)
                    )
                    com.example.audio.SleepFadeCurve.entries.forEach { curve ->
                        val activeCurve = fadeCurve == curve
                        val cShape = CutCornerShape(4.dp)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(cShape)
                                .background(if (activeCurve) NeonCyan else PanelElevated)
                                .border(1.dp, if (activeCurve) BoneWhite else SteelBorder, cShape)
                                .clickable { onSelectFadeCurve(curve) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("dialog_sleep_curve_${curve.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = curve.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (activeCurve) VoidBlack else BoneWhite,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_close), color = MutedSteel, style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}

@Composable
private fun NeoTabContent(
    currentTab: KuroTab,
    uiState: com.example.viewmodel.KuroDeckUiState,
    dspConfig: com.example.model.DspConfig,
    telemetryFlow: StateFlow<com.example.model.AudioTelemetry>,
    positionMsFlow: StateFlow<Long>,
    viewModel: KuroDeckViewModel,
    bottomClearanceForMiniBar: Boolean,
    onNavigateToTab: (KuroTab) -> Unit,
    onOpenScope: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenAbBookmarks: () -> Unit,
    onOpenCarHud: () -> Unit,
    onOpenDeskStandBy: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenSpeedPicker: () -> Unit,
    onOpenSettings: () -> Unit,
    onEditTrackTags: (AudioTrack) -> Unit,
    onBatchEditTags: (List<AudioTrack>) -> Unit,
    onImportAutoEq: () -> Unit,
    onExportAutoEqText: () -> Unit,
    onExportDspPresetJson: () -> Unit = {},
    onImportM3u8: () -> Unit,
    onExportPlaylistM3u8: (com.example.model.UserPlaylist) -> Unit,
    onAttachLrcForTrack: (AudioTrack) -> Unit,
    onRequestStorageOrRescan: () -> Unit,
    onImportFiles: () -> Unit,
    onScanFolder: () -> Unit,
    onDeleteTracks: (List<AudioTrack>) -> Unit,
    hasFullScreenOverlay: Boolean,
    onShareCurrentTrackPoster: (AudioTrack) -> Unit,
    onOpenBatchOnlineSync: (List<AudioTrack>) -> Unit,
    onOpenTrackDetails: (AudioTrack) -> Unit
) {
    val nonDeckBottomPad = if (bottomClearanceForMiniBar) 74.dp else 0.dp
    WalkmanPredictiveBackContainer(
        enabled = currentTab != KuroTab.DECK && !hasFullScreenOverlay,
        onDismiss = { onNavigateToTab(KuroTab.DECK) }
    ) {
    val isIdroidTabMode = com.example.ui.theme.NeoThemeState.isIdroidMode
    AnimatedContent(
        targetState = currentTab,
        transitionSpec = {
            if (isIdroidTabMode) {
                (slideInVertically(tween(180)) { it / 16 } + fadeIn(tween(160))) togetherWith
                    (slideOutVertically(tween(120)) { -it / 24 } + fadeOut(tween(100)))
            } else {
                fadeIn(tween(150)) togetherWith fadeOut(tween(110))
            }
        },
        label = "tab_content"
    ) { tab ->
        when (tab) {
            KuroTab.DECK -> {
                val activeQueue = uiState.queueTracks
                val activeIndex = activeQueue.indexOfFirst { it.id == uiState.currentTrack?.id }
                val activeBookmarks = remember(uiState.bookmarks, uiState.currentTrackId) {
                    val id = uiState.currentTrackId ?: return@remember emptyList<Long>()
                    uiState.bookmarks.filter { it.trackId == id }.map { it.positionMs }
                }
                val sleepEndOfTrack by viewModel.sleepTimerEndOfTrack.collectAsStateWithLifecycle()
                DeckScreen(
                    currentTrack = uiState.currentTrack,
                    trackIndex = activeIndex,
                    totalTracks = activeQueue.size,
                    trackChangeDirection = uiState.trackChangeDirection,
                    isPlaying = uiState.isPlaying,
                    positionMsFlow = positionMsFlow,
                    durationMs = uiState.durationMs,
                    shuffleEnabled = uiState.shuffleEnabled,
                    repeatMode = uiState.repeatMode,
                    hasStoragePermission = uiState.hasStoragePermission,
                    hasLyrics = uiState.activeLyrics.isNotEmpty(),
                    loopPointAMs = uiState.loopPointAMs,
                    loopPointBMs = uiState.loopPointBMs,
                    trackBookmarkPositionsMs = activeBookmarks,
                    sleepTimerRemainingMsFlow = viewModel.sleepTimerRemainingMs,
                    sleepTimerEndOfTrack = sleepEndOfTrack,
                    deckCassetteView = uiState.deckCassetteView,
                    dspConfig = dspConfig,
                    telemetryFlow = telemetryFlow,
                    onPlayPause = viewModel::togglePlayPause,
                    onPrevious = viewModel::skipPrevious,
                    onNext = viewModel::skipNext,
                    onSeekTo = viewModel::seekTo,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onToggleCassetteView = viewModel::toggleDeckCassetteView,
                    onStepFineVolume = viewModel::stepFineVolume,
                    onOpenSpeedPicker = onOpenSpeedPicker,
                    onEditCurrentTrackTags = onEditTrackTags,
                    onTogglePureDirect = viewModel::togglePureDirect,
                    onOpenDspCore = { onNavigateToTab(KuroTab.DSP) },
                    onOpenScope = onOpenScope,
                    onOpenLyrics = onOpenLyrics,
                    onOpenAbBookmarks = onOpenAbBookmarks,
                    onOpenCarHud = onOpenCarHud,
                    onOpenDeskStandBy = onOpenDeskStandBy,
                    onOpenStats = onOpenStats,
                    onOpenSleepTimer = onOpenSleepTimer,
                    onOpenSettings = onOpenSettings,
                    onCycleAbLoop = viewModel::cycleAbLoopAtCurrentPosition,
                    onClearAbLoop = viewModel::clearAbLoop,
                    seekStepSeconds = uiState.seekStepSeconds,
                    onSeekBySeconds = viewModel::seekBySeconds,
                    onRequestStoragePermission = onRequestStorageOrRescan,
                    onImportFiles = onImportFiles,
                    onShareCurrentTrackPoster = onShareCurrentTrackPoster,
                    onOpenTrackDetails = onOpenTrackDetails
                )
            }

            KuroTab.VAULT -> VaultScreen(
                tracks = uiState.tracks,
                playlists = uiState.playlists,
                playStats = uiState.playStats,
                currentTrackId = uiState.currentTrackId,
                isPlaying = uiState.isPlaying,
                isScanning = uiState.isScanning,
                hasStoragePermission = uiState.hasStoragePermission,
                statusBanner = uiState.statusBanner,
                onDismissStatusBanner = viewModel::dismissStatusBanner,
                onSearchFts = viewModel::searchLibraryFts,
                onSelectTrack = { track ->
                    viewModel.selectAndPlayTrack(track)
                    onNavigateToTab(KuroTab.DECK)
                },
                onSelectTrackFromSubset = { subset, startTrack ->
                    viewModel.playTrackList(subset, startTrack)
                    onNavigateToTab(KuroTab.DECK)
                },
                onPlayNext = viewModel::playNext,
                onAddToQueue = viewModel::addToQueue,
                onToggleFavorite = viewModel::toggleFavorite,
                onRemoveImportedTrack = viewModel::removeImportedTrack,
                onDeleteTracks = onDeleteTracks,
                onCreatePlaylist = viewModel::createPlaylist,
                onDeletePlaylist = viewModel::deletePlaylist,
                onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                onAddTracksToQueue = viewModel::addTracksToQueue,
                onAddTracksToPlaylist = viewModel::addTracksToPlaylist,
                onFavoriteTracks = viewModel::favoriteTracks,
                onBatchEditTags = onBatchEditTags,
                onImportM3u8Click = onImportM3u8,
                onExportPlaylistM3u8 = onExportPlaylistM3u8,
                onAttachLrcForTrack = onAttachLrcForTrack,
                onEditTrackTags = onEditTrackTags,
                onOpenStats = onOpenStats,
                onRequestStorageOrRescan = onRequestStorageOrRescan,
                onImportFilesClick = onImportFiles,
                onScanFolderClick = onScanFolder,
                onOpenBatchOnlineSync = onOpenBatchOnlineSync,
                onOpenTrackDetails = onOpenTrackDetails,
                onStartSmartRadio = viewModel::startSmartRadioFromTrack,
                onSaveSmartPlaylist = viewModel::saveSmartPlaylistAsPlaylist,
                modifier = Modifier.padding(bottom = nonDeckBottomPad)
            )

            KuroTab.DSP -> DspConsoleScreen(
                dspConfig = dspConfig,
                customEqPresets = uiState.customEqPresets,
                telemetryFlow = telemetryFlow,
                isPlaying = uiState.isPlaying,
                onChannelBalanceChange = viewModel::updateChannelBalance,
                onToggleMonoDownmix = viewModel::toggleMonoDownmix,
                onToggleBassMono = viewModel::toggleBassMono,
                onMidSideBalanceChange = viewModel::updateMidSideBalance,
                onToggleParametricEq = viewModel::toggleParametricEq,
                onSelectAutoEqProfile = viewModel::selectAutoEqProfile,
                onUpdateParametricBand = viewModel::updateParametricBand,
                onImportAutoEqClick = onImportAutoEq,
                onExportAutoEqText = onExportAutoEqText,
                onExportDspPresetJson = onExportDspPresetJson,
                onTogglePureDirect = viewModel::togglePureDirect,
                onToggleEqEnabled = viewModel::toggleEqEnabled,
                onSelectPreset = viewModel::selectPreset,
                onSaveCustomEqPreset = viewModel::saveCustomEqPreset,
                onDeleteCustomEqPreset = viewModel::deleteCustomEqPreset,
                onBandGainChange = viewModel::updateEqBand,
                onPreampChange = viewModel::updatePreamp,
                onStereoWidthChange = viewModel::updateStereoWidth,
                onTapeWarmthChange = viewModel::updateTapeWarmth,
                onSubBassExciterChange = viewModel::updateSubBassExciter,
                onSideHighShelfDbChange = viewModel::updateSideHighShelfDb,
                onCrossfeedChange = viewModel::updateCrossfeed,
                onToggleLimiter = viewModel::toggleSoftClipLimiter,
                onToggleNightModeDrc = viewModel::toggleNightModeDrc,
                onSelectReplayGainMode = viewModel::updateReplayGainMode,
                onToggleLoudnessContour = viewModel::toggleLoudnessContour,
                onToggleSubSonicFilter = viewModel::toggleSubSonicFilter,
                onDeEsserChange = viewModel::updateDeEsserAmount,
                onOpenSpeedPicker = onOpenSpeedPicker,
                onResetSpeed = viewModel::resetPlaybackSpeed,
                onSpeedChange = viewModel::updateSpeed,
                onPitchChange = viewModel::updatePitch,
                onResetFlat = viewModel::resetDspFlat,
                resetDspUndoAvailable = uiState.resetDspUndoAvailable,
                onUndoResetFlat = viewModel::undoResetDspFlat,
                onOpenSettings = onOpenSettings,
                onSaveDspSlot = viewModel::saveDspSlot,
                onLoadDspSlot = viewModel::loadDspSlot,
                onClearDspSlot = viewModel::clearDspSlot,
                hasActiveTrackForBind = uiState.currentTrack != null,
                isCurrentPresetBoundToTrack = remember(uiState.currentTrack?.id, dspConfig.eqPresetId, uiState.trackOverridesVersion) {
                    uiState.currentTrack?.id?.let {
                        com.example.audio.AudioEngineBus.perTrackPresetMap[it] == dspConfig.eqPresetId
                    } == true
                },
                onBindPresetToTrack = viewModel::bindCurrentPresetToCurrentTrack,
                hasActiveAlbumForBind = !uiState.currentTrack?.album.isNullOrBlank(),
                isCurrentPresetBoundToAlbum = remember(uiState.currentTrack?.album, dspConfig.eqPresetId, uiState.trackOverridesVersion) {
                    uiState.currentTrack?.album?.trim()?.lowercase()?.let {
                        it.isNotEmpty() && com.example.audio.AudioEngineBus.perAlbumPresetMap[it] == dspConfig.eqPresetId
                    } == true
                },
                onBindPresetToAlbum = viewModel::bindCurrentPresetToCurrentAlbum,
                modifier = Modifier.padding(bottom = nonDeckBottomPad)
            )

            KuroTab.QUEUE -> {
                val recentTracks = remember(uiState.recentlyPlayedIds, uiState.tracks) {
                    val map = uiState.tracks.associateBy { it.id }
                    uiState.recentlyPlayedIds.mapNotNull { map[it] }.take(12)
                }
                QueueScreen(
                    queue = uiState.queueTracks,
                    currentTrackId = uiState.currentTrackId,
                    isPlaying = uiState.isPlaying,
                    shuffleEnabled = uiState.shuffleEnabled,
                    repeatMode = uiState.repeatMode,
                    onJumpToTrack = { track ->
                        viewModel.selectAndPlayTrack(track)
                        onNavigateToTab(KuroTab.DECK)
                    },
                    onMoveQueueItem = viewModel::moveQueueItem,
                    onRemoveFromQueue = viewModel::removeFromQueue,
                    onEditTrackTags = onEditTrackTags,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onReshuffleQueue = viewModel::reshuffleQueue,
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    undoRemovedTitle = uiState.undoRemovedQueueTitle,
                    onUndoRemove = viewModel::undoRemoveFromQueue,
                    onDismissUndo = viewModel::dismissUndoRemoveFromQueue,
                    recentTracks = recentTracks,
                    clearedQueueCount = uiState.clearedQueueCount,
                    onClearQueue = viewModel::clearQueueKeepCurrent,
                    onRestoreClearedQueue = viewModel::restoreClearedQueue,
                    onSaveQueueAsPlaylist = viewModel::saveQueueAsPlaylist,
                    modifier = Modifier.padding(bottom = nonDeckBottomPad)
                )
            }
        }
    }
    }
}

@Composable
private fun MiniDeckBar(
    track: AudioTrack,
    isPlaying: Boolean,
    positionMsFlow: StateFlow<Long>,
    durationMs: Long,
    chronosActive: Boolean,
    playbackSpeed: Float = 1.0f,
    onTapExpand: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    val accent = if (chronosActive) KatanaCrimson else CyberYellow
    val safeSpeed = playbackSpeed.coerceIn(0.25f, 2.50f)
    val spinDurationMs = (2400f / safeSpeed).toInt().coerceIn(700, 6500)
    // Keep State<Float> read STRICTLY inside CassetteSpindleIcon Canvas DrawScope (0 recompositions/sec!)
    val reelDegState = if (isPlaying) {
        val infinite = rememberInfiniteTransition(label = "mini_reel")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(spinDurationMs, easing = LinearEasing), RepeatMode.Restart),
            label = "mini_reel_deg"
        )
    } else {
        null
    }

    val ambientCover by AudioEngineBus.ambientCoverColor.collectAsStateWithLifecycle()
    val tintedBg by androidx.compose.animation.animateColorAsState(
        targetValue = ambientCover?.copy(alpha = 0.22f) ?: androidx.compose.ui.graphics.Color.Transparent,
        animationSpec = tween(550),
        label = "mini_deck_ambient_bg"
    )
    CyberPanel(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .clickable(onClick = onTapExpand)
            .testTag("mini_deck_bar"),
        borderColor = accent.copy(alpha = 0.78f),
        backgroundColor = PanelElevated,
        pulseBorder = isPlaying,
        cutSize = 8.dp
    ) {
        Column(
            modifier = Modifier.background(
                Brush.horizontalGradient(
                    colors = listOf(tintedBg, androidx.compose.ui.graphics.Color.Transparent)
                )
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(cyberCutShape(6.dp))
                        .border(1.dp, accent, cyberCutShape(6.dp))
                ) {
                    if (track.artworkUri != null) {
                        val ctx = LocalContext.current
                        val req = remember(track.artworkUri) {
                            ImageRequest.Builder(ctx)
                                .data(track.artworkUri)
                                .size(160)
                                .build()
                        }
                        AsyncImage(
                            model = req,
                            contentDescription = stringResource(R.string.cd_album_art),
                            error = painterResource(id = R.drawable.img_walkman_cover_thumb),
                            placeholder = painterResource(id = R.drawable.img_walkman_cover_thumb),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.img_walkman_cover_thumb),
                            contentDescription = stringResource(R.string.cd_album_art),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    CyberMarqueeText(
                        text = track.title.uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = BoneWhite
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        CassetteSpindleIcon(
                            rotationDeg = 0f,
                            readRotationDeg = { reelDegState?.value ?: 0f },
                            accentColor = accent,
                            modifier = Modifier.size(12.dp)
                        )
                        CyberMarqueeText(
                            text = "${track.artist} // ${track.formatLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                com.example.ui.components.CyberMiniPlayPauseButton(
                    isPlaying = isPlaying,
                    accentColor = accent,
                    contentDescriptionText = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play),
                    onClick = onPlayPause,
                    testTag = "mini_play_pause_button"
                )

                IconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("mini_next_button")
                ) {
                    Icon(
                        imageVector = WalkmanIcons.SkipNext,
                        contentDescription = stringResource(R.string.cd_next),
                        tint = BoneWhite
                    )
                }
            }

            MiniDeckProgressBar(
                positionMsFlow = positionMsFlow,
                durationMs = durationMs,
                accent = accent
            )
        }
    }
}

@Composable
private fun MiniDeckProgressBar(
    positionMsFlow: StateFlow<Long>,
    durationMs: Long,
    accent: androidx.compose.ui.graphics.Color
) {
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()
    val progress = (positionMs.toFloat() / durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier
            .fillMaxWidth()
            .height(2.5.dp),
        color = accent,
        trackColor = SteelBorder,
        gapSize = 0.dp,
        drawStopIndicator = {}
    )
}
