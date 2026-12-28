package com.example.viewmodel

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil3.SingletonImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.example.R
import com.example.audio.AudioEngineBus
import com.example.audio.CyberPlaybackService
import com.example.audio.DualCrossfadeEngine
import com.example.audio.OutputDeviceProfiler
import com.example.audio.RealTimeFft
import com.example.audio.ReplayGainScanner
import com.example.audio.WalkmanSfxEngine
import com.example.data.KuroDeckPreferences
import com.example.data.LocalLibraryScanner
import com.example.data.LrcLyricsParser
import com.example.data.MediaStoreAudioLoader
import com.example.data.RealWaveformExtractor
import com.example.model.AudioOutputRoute
import com.example.model.AudioTelemetry
import com.example.model.AudioTrack
import com.example.model.AutoEqProfile
import com.example.model.DspConfig
import com.example.model.EqPreset
import com.example.model.LyricLine
import com.example.model.NeoThemeMode
import com.example.model.ParametricBand
import com.example.model.TrackBookmark
import com.example.model.TrackPlayStat
import com.example.model.TrackTagOverride
import com.example.model.UserPlaylist
import com.example.ui.theme.DynamicPaletteExtractor
import com.example.ui.theme.ExtractedNeonColors
import com.example.audio.WalkmanQuickTileService
import com.example.widget.NeoPlayerWidgetProvider
import com.example.widget.WalkmanCompactWidgetProvider
import com.example.widget.WalkmanExpandedWidgetProvider
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Immutable UI state with precomputed [currentTrack] and [queueTracks] so Compose
 * reads are strictly O(1) with zero HashMap or List allocations during recomposition.
 */
@Immutable
data class KuroDeckUiState(
    val tracks: List<AudioTrack> = emptyList(),
    val queueTrackIds: List<String> = emptyList(),
    val queueTracks: List<AudioTrack> = emptyList(),
    val playlists: List<UserPlaylist> = emptyList(),
    val currentTrackId: String? = null,
    val currentTrack: AudioTrack? = null,
    val trackChangeDirection: Int = 1,
    val isPlaying: Boolean = false,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_ALL,
    val isScanning: Boolean = false,
    val hasStoragePermission: Boolean = false,
    val statusBanner: String? = null,
    val themeMode: NeoThemeMode = NeoThemeMode.REPLACED_EMBER,
    val dynamicPalette: ExtractedNeonColors? = null,
    val activeOutputRoute: AudioOutputRoute = AudioOutputRoute.SPEAKER,
    val activeLyrics: List<LyricLine> = emptyList(),
    val lyricsOffsetMs: Long = 0L,
    val isFetchingOnlineLyrics: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val hapticStrength: com.example.ui.components.HapticStrength = com.example.ui.components.HapticStrength.MEDIUM,
    val mechanicalSfxEnabled: Boolean = true,
    val crtScanlinesEnabled: Boolean = true,
    val keepScreenOn: Boolean = false,
    val pauseOnHeadsetDisconnect: Boolean = true,
    val autoResumeOnHeadsetConnect: Boolean = false,
    val resumeLastPosition: Boolean = true,
    val hardwareOffloadEnabled: Boolean = true,
    val lossyHeadroomGuard: Boolean = true,
    val floatOutputEnabled: Boolean = false,
    val usbDacDirectRateEnabled: Boolean = true,
    val dolbyAtmosEnabled: Boolean = true,
    val visualizerPeakHold: Boolean = true,
    val visualizerSensitivity: Float = 1.0f,
    val hideShortClips: Boolean = false,
    val minTrackDurationSec: Int = 0,
    val excludedFolders: Set<String> = emptySet(),
    val allDiscoveredFolders: List<String> = emptyList(),
    val seekStepSeconds: Int = 10,
    val loopPointAMs: Long? = null,
    val loopPointBMs: Long? = null,
    val oledPureBlack: Boolean = false,
    val deckCassetteView: Boolean = false,
    val volumeLongPressSkip: Boolean = false,
    val customEqPresets: List<EqPreset> = emptyList(),
    val bookmarks: List<TrackBookmark> = emptyList(),
    val playStats: Map<String, TrackPlayStat> = emptyMap(),
    val tagOverrides: Map<String, TrackTagOverride> = emptyMap(),
    val undoRemovedQueueTitle: String? = null,
    val recentlyPlayedIds: List<String> = emptyList(),
    val clearedQueueCount: Int = 0,
    val resetDspUndoAvailable: Boolean = false,
    val trackOverridesVersion: Int = 0
)

@OptIn(ExperimentalCoroutinesApi::class)
class KuroDeckViewModel(
    application: Application,
    private val savedStateHandle: androidx.lifecycle.SavedStateHandle
) : AndroidViewModel(application) {

    constructor(application: Application) : this(application, androidx.lifecycle.SavedStateHandle())

    private val startupExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        com.example.util.WalkmanDiagnostics.log(
            "VM_COROUTINE",
            "Recovered async error: ${throwable.javaClass.simpleName}: ${throwable.message}"
        )
        _uiState.update { it.copy(isScanning = false) }
    }
    private val safeScope = viewModelScope + startupExceptionHandler

    private val appContainer: com.example.di.WalkmanAppContainer? =
        (application as? com.example.NeoPlayerApplication)?.let { app ->
            runCatching { app.container }.getOrNull()
        }
    private val prefs = appContainer?.preferences ?: KuroDeckPreferences(application)
    private val libraryRepository = appContainer?.libraryRepository
        ?: com.example.data.db.WalkmanLibraryRepository(
            dao = com.example.data.db.WalkmanDatabase.getInstance(application).walkmanDao(),
            legacyPrefs = prefs
        )
    private val metadataCoordinator = TrackMetadataCoordinator(application, libraryRepository)
    private val batchSyncCoordinator = appContainer?.batchMetadataSyncCoordinator
        ?: BatchMetadataSyncCoordinator(application, libraryRepository)
    private val _batchSyncProgress = MutableStateFlow(BatchSyncProgress())
    val batchSyncProgress: StateFlow<BatchSyncProgress> = _batchSyncProgress.asStateFlow()
    private var batchSyncJob: Job? = null
    private val replayGainScanCoordinator = appContainer?.replayGainScanCoordinator
        ?: ReplayGainScanCoordinator(application, libraryRepository)
    private val _replayGainScanProgress = MutableStateFlow(ReplayGainScanProgress())
    val replayGainScanProgress: StateFlow<ReplayGainScanProgress> = _replayGainScanProgress.asStateFlow()
    private var replayGainLibraryScanJob: Job? = null
    private data class RemovedQueueSnapshot(val trackId: String, val index: Int, val title: String)
    private var lastRemovedQueueEntry: RemovedQueueSnapshot? = null
    private var undoBannerJob: Job? = null
    private var mediaStoreObserver: android.database.ContentObserver? = null
    private val deviceProfiler = OutputDeviceProfiler(application)
    private val dspManager = DspProfileManager(prefs, safeScope)
    private val sleepTimer = SleepTimerController(safeScope)
    private val queueWindow = PlaybackQueueWindowManager()

    private val _uiState = MutableStateFlow(
        KuroDeckUiState(
            isScanning = true,
            hasStoragePermission = checkAudioPermission(application),
            activeOutputRoute = deviceProfiler.currentRoute.value
        )
    )
    val uiState: StateFlow<KuroDeckUiState> = _uiState.asStateFlow()

    // Isolated high-frequency and independent flows (never trigger full-screen state copies)
    private val _playbackPositionMs = MutableStateFlow(0L)
    val playbackPositionMs: StateFlow<Long> = _playbackPositionMs.asStateFlow()

    val sleepTimerRemainingMs: StateFlow<Long?> = sleepTimer.remainingMs
    val sleepTimerTotalMin: StateFlow<Int?> = sleepTimer.selectedMinutes
    val sleepTimerEndOfTrack: StateFlow<Boolean> = sleepTimer.endOfTrackArmed
    val dspConfig: StateFlow<DspConfig> = AudioEngineBus.dspConfig
    val telemetry: StateFlow<AudioTelemetry> = AudioEngineBus.telemetry
    val hardwareProfile: StateFlow<com.example.util.HardwareProfileState> = com.example.util.HardwareProfile.state

    // Event-driven playback signal so the position polling loop fully suspends (0% CPU) when paused
    private val playbackRunningSignal = MutableStateFlow(false)
    private val _pendingShortcutAction = MutableStateFlow<String?>(null)
    val pendingShortcutAction: StateFlow<String?> = _pendingShortcutAction.asStateFlow()
    private var appliedPerTrackSpeedTrackId: String? = null
    private var appliedPerTrackPresetTrackId: String? = null
    private var preBindPresetSnapshot: EqPreset? = null
    private var lastClearedQueueIds: List<String> = emptyList()
    private var lastResetDspSnapshot: DspConfig? = null
    private var resetDspUndoJob: Job? = null

    fun submitShortcutAction(action: String?) {
        if (!action.isNullOrBlank()) {
            _pendingShortcutAction.value = action
        }
    }

    fun consumeShortcutAction() {
        _pendingShortcutAction.value = null
    }

    companion object {
        const val CLEAR_ARTWORK_SENTINEL = com.example.data.TrackTagOverrideHelper.CLEAR_ARTWORK_SENTINEL
    }

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var isConnectingController: Boolean = false
    private var pendingPlayOnConnect: Boolean = false
    private var pendingPlayTrackId: String? = null
    private var pendingSkipDelta: Int = 0
    private val deletionCoordinator = TrackDeletionCoordinator(prefs, libraryRepository, queueWindow)
    private var unshuffledQueueTrackIds: List<String> = emptyList()
    private val recentShuffleHistoryIds = ArrayDeque<String>(16)

    private fun recordRecentShuffleTrack(trackId: String?) {
        if (trackId.isNullOrBlank()) return
        recentShuffleHistoryIds.remove(trackId)
        recentShuffleHistoryIds.addLast(trackId)
        while (recentShuffleHistoryIds.size > 14) {
            recentShuffleHistoryIds.removeFirst()
        }
    }

    private fun currentRecentShuffleCooldownSet(): Set<String> {
        val recent = LinkedHashSet<String>(recentShuffleHistoryIds)
        _uiState.value.playStats.values
            .asSequence()
            .filter { it.lastPlayedEpochMs > 0L }
            .sortedByDescending { it.lastPlayedEpochMs }
            .take(8)
            .forEach { recent.add(it.trackId) }
        return recent
    }
    private val idleDecayFft = RealTimeFft()
    private var lastPersistedPositionMs: Long = 0L
    private var lastPositionSaveMs: Long = 0L
    private var lastStatsFlushMs: Long = 0L
    private var accumulatedListenMs: Long = 0L
    private var currentTrackPlayCountedId: String? = null
    private var paletteJob: Job? = null
    private var lyricsJob: Job? = null
    private var waveformJob: Job? = null
    private var replayGainJob: Job? = null
    private var losslessInspectJob: Job? = null
    private var assetPrewarmJob: Job? = null
    @Volatile
    private var playbackModesLoadedFromPrefs: Boolean = false

    private val controllerListener = object : MediaController.Listener {
        override fun onDisconnected(controller: MediaController) {
            if (mediaController === controller) {
                mediaController = null
            }
            isConnectingController = false
            playbackRunningSignal.value = false
            com.example.util.WalkmanDiagnostics.log("SESSION", "MediaController disconnected")
            _uiState.update { it.copy(isPlaying = false) }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            playbackRunningSignal.value = isPlaying
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (!isPlaying) {
                val pos = mediaController?.currentPosition?.coerceAtLeast(0L) ?: return
                lastPersistedPositionMs = pos
                safeScope.launch { prefs.saveLastPositionMs(pos) }
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            val ctrl = mediaController ?: return
            val effectivePlaying = ctrl.isPlaying || (playWhenReady && ctrl.playbackState == Player.STATE_BUFFERING)
            if (_uiState.value.isPlaying != effectivePlaying) {
                _uiState.update { it.copy(isPlaying = effectivePlaying) }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                sleepTimer.consumeEndOfTrackTrigger(
                    onPausePlayback = { mediaController?.pause() },
                    onStatusMessage = { msg -> _uiState.update { it.copy(statusBanner = msg) } }
                )
            }
            val id = mediaItem?.mediaId ?: return
            currentTrackPlayCountedId = null
            accumulatedListenMs = 0L
            AudioEngineBus.crossfadeGain = 1.0f
            safeScope.launch { prefs.saveLastTrackId(id) }
            val currentState = _uiState.value
            val track = currentState.tracks.firstOrNull { it.id == id }
            if (track != null) {
                AudioEngineBus.publishCodecInfo(
                    codecLabel = track.formatLabel,
                    sampleRateHz = track.sampleRateHz,
                    channels = track.channels,
                    replayGainDb = track.replayGainDb
                )
                refreshActiveTrackAssets(track)
            }
            val resolvedDuration = mediaController?.duration?.takeIf { it > 0L } ?: (track?.durationMs ?: 0L)
            if (currentState.currentTrackId != id || currentState.currentTrack?.id != track?.id || currentState.durationMs != resolvedDuration || currentState.loopPointAMs != null) {
                _uiState.update { state ->
                    state.copy(
                        currentTrackId = id,
                        currentTrack = track ?: state.tracks.firstOrNull(),
                        durationMs = resolvedDuration,
                        loopPointAMs = null,
                        loopPointBMs = null
                    )
                }
            }
            queueWindow.maybeSlideWindow(mediaController, _uiState.value.queueTracks, id)
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            // Walkman owns fixed balanced shuffle order in queueTracks; keep Media3 native shuffle OFF.
            if (shuffleModeEnabled) {
                activeControllerOrNull()?.shuffleModeEnabled = false
            }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            val changed = _uiState.value.repeatMode != repeatMode
            _uiState.update { it.copy(repeatMode = repeatMode) }
            if (playbackModesLoadedFromPrefs && changed) {
                safeScope.launch { prefs.saveRepeatMode(repeatMode) }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                sleepTimer.consumeEndOfTrackTrigger(
                    onPausePlayback = { mediaController?.pause() },
                    onStatusMessage = { msg -> _uiState.update { it.copy(statusBanner = msg) } }
                )
            }
            val dur = mediaController?.duration?.takeIf { it > 0L }
            if (dur != null && dur != _uiState.value.durationMs) {
                _uiState.update { it.copy(durationMs = dur) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            com.example.util.WalkmanDiagnostics.log("VM_ERR", "${error.errorCodeName}: ${error.message}")
            _uiState.update {
                it.copy(statusBanner = "AUDIO ERR // ${error.errorCodeName}")
            }
        }
    }

    // All background ViewModel coroutines inherit startupExceptionHandler via safeScope.

    init {
        try { WalkmanSfxEngine.init(application) } catch (_: Throwable) {}
        try { deviceProfiler.start() } catch (_: Throwable) {}
        try {
            com.example.audio.DolbySpatialManager(application)
                .refreshState(AudioEngineBus.currentConfigSnapshot.pureDirectBypass)
        } catch (_: Throwable) {}
        if (checkAudioPermission(application)) {
            mediaStoreObserver = try {
                MediaStoreAudioLoader.registerAudioStoreObserver(application) {
                    if (!_uiState.value.isScanning) {
                        refreshDeviceLibrary(silentBackground = true)
                    }
                }
            } catch (_: Throwable) {
                null
            }
        }
        observeOutputDeviceChanges()
        observeExternalServiceEvents()
        try { connectMediaSession() } catch (_: Throwable) {}
        bootstrapLibraryAndPreferences()
        startEventDrivenPositionLoop()
    }

    private fun observeExternalServiceEvents() {
        safeScope.launch(startupExceptionHandler) {
            AudioEngineBus.notificationShuffleToggleEvents.collect {
                applyBalancedShuffleState(enabled = AudioEngineBus.shuffleEnabled, persistToPrefs = false)
            }
        }
        safeScope.launch(startupExceptionHandler) {
            AudioEngineBus.widgetFavoriteToggleEvents.collect { trackId ->
                val savedFavs = runCatching { prefs.favoriteIdsFlow.first() }.getOrDefault(emptySet())
                AudioEngineBus.cachedFavoriteIds = savedFavs
                _uiState.update { state ->
                    val updatedTracks = state.tracks.map { t ->
                        if (t.id == trackId) t.copy(isFavorite = t.id in savedFavs) else t
                    }
                    state.copy(
                        tracks = updatedTracks,
                        queueTracks = resolveQueueTracks(updatedTracks, state.queueTrackIds),
                        currentTrack = updatedTracks.firstOrNull { it.id == state.currentTrackId }
                            ?: updatedTracks.firstOrNull()
                    )
                }
            }
        }
    }

    private fun observeOutputDeviceChanges() {
        safeScope.launch(startupExceptionHandler) {
            deviceProfiler.routeSnapshot.collect { snap ->
                _uiState.update { it.copy(activeOutputRoute = snap.route) }
                try {
                    com.example.audio.DolbySpatialManager(getApplication())
                        .refreshState(AudioEngineBus.currentConfigSnapshot.pureDirectBypass)
                } catch (_: Throwable) {
                }
                val banner = dspManager.handleOutputRouteChange(snap.route, snap.matchedAutoEqId)
                if (banner != null) {
                    _uiState.update { it.copy(statusBanner = banner) }
                }
            }
        }
    }

    private fun checkAudioPermission(app: Application): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(app, perm) == PackageManager.PERMISSION_GRANTED
    }

    private fun connectMediaSession(forceReconnect: Boolean = false) {
        val existing = mediaController
        if (!forceReconnect && existing != null && existing.isConnected) return
        if (isConnectingController && !forceReconnect) return

        if (forceReconnect) {
            existing?.removeListener(playerListener)
            mediaController = null
            controllerFuture?.let { MediaController.releaseFuture(it) }
            controllerFuture = null
        }

        isConnectingController = true
        val context = getApplication<Application>()
        val token = SessionToken(context, ComponentName(context, CyberPlaybackService::class.java))
        val future = MediaController.Builder(context, token)
            .setListener(controllerListener)
            .buildAsync()
        controllerFuture = future
        future.addListener(
            {
                isConnectingController = false
                try {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    if (playbackModesLoadedFromPrefs) {
                        controller.repeatMode = _uiState.value.repeatMode
                        controller.shuffleModeEnabled = false
                    }
                    applyPlaybackParameters(AudioEngineBus.currentConfigSnapshot)
                    com.example.util.WalkmanDiagnostics.log("SESSION", "MediaController connected (items=${controller.mediaItemCount})")

                    val state = _uiState.value
                    val activeQueue = state.queueTracks.ifEmpty { state.tracks }
                    val wantAutoPlay = pendingPlayOnConnect || pendingPlayTrackId != null
                    val targetTrackId = pendingPlayTrackId ?: state.currentTrackId
                    val skipDelta = pendingSkipDelta
                    pendingPlayOnConnect = false
                    pendingPlayTrackId = null
                    pendingSkipDelta = 0

                    if (activeQueue.isNotEmpty() && (controller.mediaItemCount == 0 || wantAutoPlay)) {
                        val startPos = if (wantAutoPlay && targetTrackId != state.currentTrackId) 0L else _playbackPositionMs.value
                        queueWindow.syncWindow(
                            controller = controller,
                            tracks = activeQueue,
                            startTrackId = targetTrackId,
                            autoPlay = wantAutoPlay,
                            startPositionMs = startPos,
                            forceReset = wantAutoPlay && (controller.mediaItemCount == 0 || controller.currentMediaItem?.mediaId != targetTrackId)
                        )
                        if (wantAutoPlay && !controller.isPlaying) {
                            AudioEngineBus.sleepFadeGain = 1.0f
                            AudioEngineBus.crossfadeGain = 1.0f
                            if (controller.playbackState == Player.STATE_ENDED) {
                                controller.seekTo(0L)
                            } else if (controller.playbackState == Player.STATE_IDLE) {
                                controller.prepare()
                            }
                            controller.play()
                        }
                        if (skipDelta > 0) skipNext() else if (skipDelta < 0) skipPrevious()
                    } else if (controller.currentMediaItem != null) {
                        val curId = controller.currentMediaItem?.mediaId
                        val pos = controller.currentPosition.coerceAtLeast(0L)
                        val track = state.tracks.firstOrNull { it.id == curId }
                        _playbackPositionMs.value = pos
                        playbackRunningSignal.value = controller.isPlaying
                        _uiState.update {
                            it.copy(
                                currentTrackId = curId,
                                currentTrack = track ?: it.tracks.firstOrNull(),
                                isPlaying = controller.isPlaying,
                                durationMs = controller.duration.coerceAtLeast(0L),
                                repeatMode = controller.repeatMode
                            )
                        }
                        track?.let { refreshActiveTrackAssets(it) }
                    }
                } catch (_: Exception) {
                    mediaController = null
                    pendingPlayOnConnect = false
                    pendingPlayTrackId = null
                    pendingSkipDelta = 0
                    _uiState.update { it.copy(statusBanner = "AUDIO ENGINE RECONNECTING // TAP PLAY") }
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private fun activeControllerOrNull(): MediaController? {
        val ctrl = mediaController
        return if (ctrl != null && ctrl.isConnected) ctrl else null
    }

    private fun bootstrapLibraryAndPreferences() {
        safeScope.launch(startupExceptionHandler) {
            val context = getApplication<Application>()

            withContext(Dispatchers.IO) {
                runCatching {
                    val legacyDir = File(context.filesDir, "kurodeck_reference_v1")
                    if (legacyDir.exists()) legacyDir.deleteRecursively()
                }
            }

            withContext(Dispatchers.IO) {
                runCatching { libraryRepository.migrateFromDataStoreIfNeeded() }
            }

            val startupPrefs = runCatching { prefs.loadStartupPreferencesSnapshot() }
                .getOrDefault(com.example.data.KuroDeckPreferences.StartupPreferencesSnapshot())
            val savedDsp = startupPrefs.dspConfig
            val savedTheme = startupPrefs.themeMode
            val savedPersianFontId = startupPrefs.persianFontStyleId
            val savedAppSettings = startupPrefs.appSettings
            val savedPerfMode = startupPrefs.performanceMode
            val savedShuffle = startupPrefs.shuffleEnabled
            val savedRepeat = startupPrefs.repeatMode
            val savedCustomPresets = startupPrefs.customEqPresets
            val savedExcludedFolders = startupPrefs.excludedFolders
            val savedMinDurationSec = startupPrefs.minTrackDurationSec
            val savedPlaylists = withContext(Dispatchers.IO) { libraryRepository.getAllPlaylists() }
            val savedBookmarks = withContext(Dispatchers.IO) { libraryRepository.getAllBookmarks() }
            val savedPlayStats = withContext(Dispatchers.IO) { libraryRepository.getAllPlayStats() }
            val savedTagOverrides = withContext(Dispatchers.IO) { libraryRepository.getAllTagOverrides() }
            val activeRoute = deviceProfiler.currentRoute.value
            val effectiveDsp = if (savedDsp.autoDeviceProfiles) {
                runCatching { prefs.loadDeviceProfile(activeRoute, savedDsp) }.getOrNull() ?: savedDsp
            } else {
                savedDsp
            }

            com.example.util.HardwareProfile.setUserMode(savedPerfMode)
            AudioEngineBus.setPersianFontStyle(com.example.ui.theme.PersianFontStyle.fromId(savedPersianFontId))
            AudioEngineBus.publishDspSlots(startupPrefs.dspSlotA, startupPrefs.dspSlotB, startupPrefs.activeDspSlot)
            AudioEngineBus.setLyricFontScale(startupPrefs.lyricFontScale)
            AudioEngineBus.setLyricHighContrast(startupPrefs.lyricHighContrast)
            AudioEngineBus.perTrackSpeedMap = startupPrefs.perTrackSpeedMap
            AudioEngineBus.perTrackPresetMap = startupPrefs.perTrackPresetMap
            AudioEngineBus.perAlbumPresetMap = startupPrefs.perAlbumPresetMap
            AudioEngineBus.savedAbLoops = startupPrefs.savedAbLoops
            AudioEngineBus.setSleepFadeCurve(com.example.audio.SleepFadeCurve.fromId(startupPrefs.sleepFadeCurveId))
            AudioEngineBus.shuffleEnabled = savedShuffle
            syncAppSettingsToBus(savedAppSettings)
            AudioEngineBus.setDspConfig(effectiveDsp)
            applyPlaybackParameters(effectiveDsp)
            playbackModesLoadedFromPrefs = true
            activeControllerOrNull()?.let { ctrl ->
                ctrl.shuffleModeEnabled = false
                ctrl.repeatMode = savedRepeat
            }
            _uiState.update {
                it.copy(
                    themeMode = savedTheme,
                    shuffleEnabled = savedShuffle,
                    repeatMode = savedRepeat,
                    playlists = savedPlaylists,
                    hapticsEnabled = savedAppSettings.hapticStrength != com.example.ui.components.HapticStrength.OFF,
                    hapticStrength = savedAppSettings.hapticStrength,
                    mechanicalSfxEnabled = savedAppSettings.mechanicalSfxEnabled,
                    crtScanlinesEnabled = savedAppSettings.crtScanlinesEnabled,
                    keepScreenOn = savedAppSettings.keepScreenOn,
                    pauseOnHeadsetDisconnect = savedAppSettings.pauseOnHeadsetDisconnect,
                    autoResumeOnHeadsetConnect = savedAppSettings.autoResumeOnHeadsetConnect,
                    resumeLastPosition = savedAppSettings.resumeLastPosition,
                    hardwareOffloadEnabled = savedAppSettings.hardwareOffloadEnabled,
                    lossyHeadroomGuard = savedAppSettings.lossyHeadroomGuard,
                    floatOutputEnabled = savedAppSettings.floatOutputEnabled,
                    usbDacDirectRateEnabled = savedAppSettings.usbDacDirectRateEnabled,
                    dolbyAtmosEnabled = savedAppSettings.dolbyAtmosEnabled,
                    visualizerPeakHold = savedAppSettings.visualizerPeakHold,
                    visualizerSensitivity = savedAppSettings.visualizerSensitivity,
                    hideShortClips = savedMinDurationSec >= 30 || savedAppSettings.hideShortClips,
                    minTrackDurationSec = savedMinDurationSec,
                    excludedFolders = savedExcludedFolders,
                    seekStepSeconds = savedAppSettings.seekStepSeconds,
                    oledPureBlack = savedAppSettings.oledPureBlack,
                    deckCassetteView = savedAppSettings.deckCassetteView,
                    volumeLongPressSkip = savedAppSettings.volumeLongPressSkip,
                    customEqPresets = savedCustomPresets,
                    bookmarks = savedBookmarks,
                    playStats = savedPlayStats,
                    tagOverrides = savedTagOverrides,
                    recentlyPlayedIds = startupPrefs.recentlyPlayedIds
                )
            }

            // Cold-start fast path: hydrate Deck & Vault instantly from SQLite/binary cache (<40ms)
            // so the user sees their last scanned library and can press Play immediately,
            // followed by a silent background auto-rescan for newly added/removed audio files.
            var loadedFromCache = false
            val cachedTracks = withContext(Dispatchers.IO) {
                runCatching { libraryRepository.loadCachedTracks(context) }.getOrDefault(emptyList())
            }
            if (cachedTracks.isNotEmpty() && _uiState.value.tracks.isEmpty()) {
                val savedFavs = startupPrefs.favoriteIds
                AudioEngineBus.cachedFavoriteIds = savedFavs
                val lastId = startupPrefs.lastTrackId
                val lastPos = startupPrefs.lastPositionMs
                val minDurMs = savedMinDurationSec * 1000L
                val cachedFolders = cachedTracks.map { it.folderName }.filter { it.isNotBlank() }.distinct().sorted()
                val filteredCache = cachedTracks.filter { t ->
                    (minDurMs <= 0L || t.durationMs >= minDurMs) && t.folderName !in savedExcludedFolders
                }
                val patched = filteredCache.map { t ->
                    applyTagOverride(
                        track = t.copy(isFavorite = t.id in savedFavs),
                        override = savedTagOverrides[t.id]
                    )
                }
                if (cachedFolders.isNotEmpty()) {
                    _uiState.update { it.copy(allDiscoveredFolders = cachedFolders) }
                }
                if (patched.isNotEmpty()) {
                    loadedFromCache = true
                    val active = patched.firstOrNull { it.id == lastId } ?: patched.firstOrNull()
                    val pos = if (savedAppSettings.resumeLastPosition && active != null && active.id == lastId) {
                        lastPos.coerceIn(0L, (active.durationMs - 1500L).coerceAtLeast(0L))
                    } else 0L
                    _playbackPositionMs.value = pos
                    unshuffledQueueTrackIds = patched.map { tr -> tr.id }
                    val initialQueue = if (savedShuffle) {
                        WalkmanShuffleEngine.generateBalancedShuffle(
                            tracks = patched,
                            anchorTrackId = active?.id,
                            recentTrackIds = currentRecentShuffleCooldownSet()
                        )
                    } else {
                        patched
                    }
                    recomputeAlbumReplayGains(patched)
                    _uiState.update {
                        it.copy(
                            tracks = patched,
                            queueTrackIds = initialQueue.map { tr -> tr.id },
                            queueTracks = initialQueue,
                            currentTrackId = active?.id,
                            currentTrack = active,
                            durationMs = active?.durationMs ?: 0L,
                            isScanning = false
                        )
                    }
                    if (active != null) {
                        AudioEngineBus.publishCodecInfo(
                            codecLabel = active.formatLabel,
                            sampleRateHz = active.sampleRateHz,
                            channels = active.channels,
                            replayGainDb = active.replayGainDb
                        )
                        refreshActiveTrackAssets(active)
                        try {
                            syncAllWidgetsAndTile(context, active, _uiState.value.isPlaying)
                        } catch (_: Throwable) {
                        }
                    }
                    val ctrl = activeControllerOrNull()
                    if (ctrl != null && ctrl.mediaItemCount == 0) {
                        queueWindow.syncWindow(
                            controller = ctrl,
                            tracks = initialQueue,
                            startTrackId = active?.id,
                            autoPlay = pendingPlayOnConnect,
                            startPositionMs = pos
                        )
                        pendingPlayOnConnect = false
                    }
                }
            }

            // Silent background auto-rescan when cached tracks are already ready on deck
            refreshDeviceLibrary(silentBackground = loadedFromCache)
        }
    }

    private fun applyTagOverride(track: AudioTrack, override: TrackTagOverride?): AudioTrack =
        com.example.data.TrackTagOverrideHelper.applyTagOverride(track, override)

    fun setPerformanceMode(mode: com.example.util.PerformanceMode) {
        com.example.util.HardwareProfile.setUserMode(mode)
        _uiState.update { it.copy(statusBanner = "HARDWARE TIER // ${mode.label}") }
        safeScope.launch { prefs.savePerformanceMode(mode) }
    }

    @OptIn(ExperimentalCoilApi::class)
    fun clearAppCaches(onComplete: (String) -> Unit = {}) {
        safeScope.launch {
            val ctx = getApplication<Application>()
            val summary = withContext(Dispatchers.IO) {
                val artDir = File(ctx.cacheDir, "neo_artwork_cache")
                val beforeBytes = artDir.walkTopDown().filter { it.isFile }.sumOf { it.length() } +
                    File(ctx.cacheDir, "neo_track_index_v1.bin").length() +
                    File(ctx.cacheDir, "neo_flac_meta_v1.bin").length()
                try {
                    val loader = SingletonImageLoader.get(ctx)
                    loader.memoryCache?.clear()
                    loader.diskCache?.clear()
                } catch (_: Throwable) {
                }
                com.example.data.TrackIndexCache.clear(ctx)
                libraryRepository.clearCachedTracks()
                com.example.data.FlacMetadataCache.clear(ctx)
                RealWaveformExtractor.trimMemoryCache()
                val freedMb = beforeBytes / (1024.0 * 1024.0)
                if (freedMb >= 0.1) {
                    String.format(java.util.Locale.US, "PURGED %.1f MB CACHE", freedMb)
                } else {
                    "CACHES PURGED"
                }
            }
            _uiState.update { it.copy(statusBanner = summary) }
            onComplete(summary)
        }
    }

    fun resetAllSettings() {
        safeScope.launch {
            try {
                val payload = buildCurrentBackupPayload()
                com.example.data.WalkmanAutoBackup.saveSnapshot(getApplication(), payload, "before_reset")
            } catch (_: Throwable) {
            }
        }
        resetDspFlat()
        setPerformanceMode(com.example.util.PerformanceMode.AUTO)
        setSleepTimerMinutes(null)
        val defaults = com.example.data.AppSettings()
        syncAppSettingsToBus(defaults)
        _uiState.update {
            it.copy(
                hapticsEnabled = true,
                hapticStrength = defaults.hapticStrength,
                mechanicalSfxEnabled = defaults.mechanicalSfxEnabled,
                crtScanlinesEnabled = defaults.crtScanlinesEnabled,
                keepScreenOn = defaults.keepScreenOn,
                pauseOnHeadsetDisconnect = defaults.pauseOnHeadsetDisconnect,
                autoResumeOnHeadsetConnect = defaults.autoResumeOnHeadsetConnect,
                resumeLastPosition = defaults.resumeLastPosition,
                hardwareOffloadEnabled = defaults.hardwareOffloadEnabled,
                lossyHeadroomGuard = defaults.lossyHeadroomGuard,
                floatOutputEnabled = defaults.floatOutputEnabled,
                usbDacDirectRateEnabled = defaults.usbDacDirectRateEnabled,
                dolbyAtmosEnabled = defaults.dolbyAtmosEnabled,
                visualizerPeakHold = defaults.visualizerPeakHold,
                visualizerSensitivity = defaults.visualizerSensitivity,
                hideShortClips = defaults.hideShortClips,
                seekStepSeconds = defaults.seekStepSeconds,
                oledPureBlack = defaults.oledPureBlack,
                deckCassetteView = defaults.deckCassetteView,
                volumeLongPressSkip = defaults.volumeLongPressSkip,
                themeMode = com.example.model.NeoThemeMode.REPLACED_EMBER,
                statusBanner = "ALL SETTINGS RESTORED TO DEFAULT"
            )
        }
        safeScope.launch {
            prefs.saveAppSettings(defaults)
            prefs.saveThemeMode(com.example.model.NeoThemeMode.REPLACED_EMBER)
        }
    }

    private fun resolveActiveWidgetLyricLine(
        lyrics: List<LyricLine> = _uiState.value.activeLyrics,
        positionMs: Long = _playbackPositionMs.value,
        offsetMs: Long = _uiState.value.lyricsOffsetMs
    ): String {
        if (lyrics.isEmpty()) return ""
        val idx = LrcLyricsParser.findActiveLineIndex(lyrics, positionMs + offsetMs)
        return if (idx in lyrics.indices) {
            lyrics[idx].text.trim()
        } else {
            lyrics.firstOrNull()?.text?.trim().orEmpty()
        }
    }

    private fun syncAllWidgetsAndTile(
        context: android.content.Context,
        track: AudioTrack?,
        isPlaying: Boolean
    ) {
        val title = track?.title ?: "WALKMAN"
        val artist = track?.artist ?: "TAP DECK TO LOAD"
        val spec = track?.techSpecSummary ?: "FLOAT32 DSP"
        val state = _uiState.value
        val activeLyric = if (track?.id == state.currentTrackId) {
            resolveActiveWidgetLyricLine(state.activeLyrics, _playbackPositionMs.value, state.lyricsOffsetMs)
        } else ""
        AudioEngineBus.lastWidgetTrackId = track?.id
        AudioEngineBus.lastWidgetTitle = title
        AudioEngineBus.lastWidgetArtist = artist
        AudioEngineBus.lastWidgetIsPlaying = isPlaying
        AudioEngineBus.lastWidgetLyricLine = activeLyric
        AudioEngineBus.lastWidgetRepeatMode = state.repeatMode
        NeoPlayerWidgetProvider.updateAllWidgets(
            context = context,
            title = title,
            artist = artist,
            spec = spec,
            isPlaying = isPlaying
        )
        WalkmanCompactWidgetProvider.updateAllWidgets(
            context = context,
            title = title,
            artist = artist,
            artworkUri = track?.artworkUri,
            isPlaying = isPlaying,
            isFavorite = track?.isFavorite == true
        )
        WalkmanExpandedWidgetProvider.updateAllWidgets(
            context = context,
            title = title,
            artist = artist,
            spec = spec,
            lyricLine = activeLyric,
            artworkUri = track?.artworkUri,
            isPlaying = isPlaying,
            isFavorite = track?.isFavorite == true,
            shuffleEnabled = state.shuffleEnabled,
            repeatMode = state.repeatMode
        )
        WalkmanQuickTileService.requestTileUpdate(context)
    }

    private fun syncAppSettingsToBus(settings: com.example.data.AppSettings) {
        AudioEngineBus.hapticsEnabled = settings.hapticStrength != com.example.ui.components.HapticStrength.OFF
        AudioEngineBus.hapticStrength = settings.hapticStrength
        AudioEngineBus.mechanicalSfxEnabled = settings.mechanicalSfxEnabled
        AudioEngineBus.pauseOnHeadsetDisconnect = settings.pauseOnHeadsetDisconnect
        AudioEngineBus.autoResumeOnHeadsetConnect = settings.autoResumeOnHeadsetConnect
        AudioEngineBus.hardwareOffloadEnabled = settings.hardwareOffloadEnabled
        AudioEngineBus.lossyHeadroomGuard = settings.lossyHeadroomGuard
        AudioEngineBus.floatOutputEnabled = settings.floatOutputEnabled
        AudioEngineBus.usbDacDirectRateEnabled = settings.usbDacDirectRateEnabled
        AudioEngineBus.dolbyAtmosEnabled = settings.dolbyAtmosEnabled
        AudioEngineBus.visualizerPeakHold = settings.visualizerPeakHold
        AudioEngineBus.visualizerSensitivity = settings.visualizerSensitivity
        AudioEngineBus.hideShortClips = settings.hideShortClips
        AudioEngineBus.notifyServiceSettingsChanged()
        com.example.audio.DolbySpatialManager(getApplication())
            .refreshState(AudioEngineBus.currentConfigSnapshot.pureDirectBypass)
    }

    private fun currentAppSettings(): com.example.data.AppSettings {
        val s = _uiState.value
        return com.example.data.AppSettings(
            hapticStrength = s.hapticStrength,
            crtScanlinesEnabled = s.crtScanlinesEnabled,
            keepScreenOn = s.keepScreenOn,
            pauseOnHeadsetDisconnect = s.pauseOnHeadsetDisconnect,
            autoResumeOnHeadsetConnect = s.autoResumeOnHeadsetConnect,
            resumeLastPosition = s.resumeLastPosition,
            hardwareOffloadEnabled = s.hardwareOffloadEnabled,
            lossyHeadroomGuard = s.lossyHeadroomGuard,
            visualizerPeakHold = s.visualizerPeakHold,
            visualizerSensitivity = s.visualizerSensitivity,
            hideShortClips = s.hideShortClips,
            seekStepSeconds = s.seekStepSeconds,
            mechanicalSfxEnabled = s.mechanicalSfxEnabled,
            floatOutputEnabled = s.floatOutputEnabled,
            usbDacDirectRateEnabled = s.usbDacDirectRateEnabled,
            dolbyAtmosEnabled = s.dolbyAtmosEnabled,
            oledPureBlack = s.oledPureBlack,
            deckCassetteView = s.deckCassetteView,
            volumeLongPressSkip = s.volumeLongPressSkip
        )
    }

    private fun updateAppSettings(
        rescanLibraryAfter: Boolean = false,
        transform: (com.example.data.AppSettings) -> com.example.data.AppSettings
    ) {
        val next = transform(currentAppSettings())
        syncAppSettingsToBus(next)
        _uiState.update {
            it.copy(
                hapticsEnabled = next.hapticStrength != com.example.ui.components.HapticStrength.OFF,
                hapticStrength = next.hapticStrength,
                mechanicalSfxEnabled = next.mechanicalSfxEnabled,
                crtScanlinesEnabled = next.crtScanlinesEnabled,
                keepScreenOn = next.keepScreenOn,
                pauseOnHeadsetDisconnect = next.pauseOnHeadsetDisconnect,
                autoResumeOnHeadsetConnect = next.autoResumeOnHeadsetConnect,
                resumeLastPosition = next.resumeLastPosition,
                hardwareOffloadEnabled = next.hardwareOffloadEnabled,
                lossyHeadroomGuard = next.lossyHeadroomGuard,
                floatOutputEnabled = next.floatOutputEnabled,
                usbDacDirectRateEnabled = next.usbDacDirectRateEnabled,
                dolbyAtmosEnabled = next.dolbyAtmosEnabled,
                visualizerPeakHold = next.visualizerPeakHold,
                visualizerSensitivity = next.visualizerSensitivity,
                hideShortClips = next.hideShortClips,
                seekStepSeconds = next.seekStepSeconds,
                oledPureBlack = next.oledPureBlack,
                deckCassetteView = next.deckCassetteView,
                volumeLongPressSkip = next.volumeLongPressSkip
            )
        }
        safeScope.launch { prefs.saveAppSettings(next) }
        if (rescanLibraryAfter) {
            refreshDeviceLibrary()
        }
    }

    fun setHapticStrength(strength: com.example.ui.components.HapticStrength) {
        updateAppSettings { it.copy(hapticStrength = strength) }
    }

    fun toggleMechanicalSfx() {
        val enabling = !_uiState.value.mechanicalSfxEnabled
        updateAppSettings { it.copy(mechanicalSfxEnabled = enabling) }
        if (enabling) {
            WalkmanSfxEngine.switchClick()
        }
    }

    fun toggleCrtScanlines() {
        updateAppSettings { it.copy(crtScanlinesEnabled = !it.crtScanlinesEnabled) }
    }

    fun toggleOledPureBlack() {
        val next = !_uiState.value.oledPureBlack
        updateAppSettings { it.copy(oledPureBlack = next) }
        _uiState.update {
            it.copy(statusBanner = if (next) "OLED PURE BLACK // #000000" else "OLED PURE BLACK // OFF")
        }
    }

    fun toggleDeckCassetteView() {
        WalkmanSfxEngine.switchClick()
        updateAppSettings { it.copy(deckCassetteView = !it.deckCassetteView) }
    }

    fun toggleVolumeLongPressSkip() {
        val next = !_uiState.value.volumeLongPressSkip
        updateAppSettings { it.copy(volumeLongPressSkip = next) }
        _uiState.update {
            it.copy(statusBanner = if (next) "VOL LONG-PRESS SKIP // ENABLED" else "VOL LONG-PRESS SKIP // OFF")
        }
    }

    fun toggleKeepScreenOn() {
        updateAppSettings { it.copy(keepScreenOn = !it.keepScreenOn) }
    }

    fun togglePauseOnHeadsetDisconnect() {
        updateAppSettings { it.copy(pauseOnHeadsetDisconnect = !it.pauseOnHeadsetDisconnect) }
    }

    fun toggleAutoResumeOnHeadsetConnect() {
        updateAppSettings { it.copy(autoResumeOnHeadsetConnect = !it.autoResumeOnHeadsetConnect) }
    }

    fun toggleResumeLastPosition() {
        updateAppSettings { it.copy(resumeLastPosition = !it.resumeLastPosition) }
    }

    fun toggleHardwareOffload() {
        updateAppSettings { it.copy(hardwareOffloadEnabled = !it.hardwareOffloadEnabled) }
    }

    fun toggleLossyHeadroomGuard() {
        updateAppSettings { it.copy(lossyHeadroomGuard = !it.lossyHeadroomGuard) }
    }

    fun toggleFloatOutput() {
        val next = !_uiState.value.floatOutputEnabled
        updateAppSettings { it.copy(floatOutputEnabled = next) }
        com.example.util.WalkmanDiagnostics.log("DSP", "32-bit Float Output -> $next")
        _uiState.update {
            it.copy(statusBanner = if (next) "32-BIT FLOAT OUTPUT // ENABLED" else "16-BIT TPDF DITHER OUTPUT // ENABLED")
        }
    }

    fun toggleUsbDacDirectRate() {
        val next = !_uiState.value.usbDacDirectRateEnabled
        updateAppSettings { it.copy(usbDacDirectRateEnabled = next) }
        com.example.util.WalkmanDiagnostics.log("DAC", "USB DAC Direct Sample Rate -> $next")
        _uiState.update {
            it.copy(statusBanner = if (next) "USB DAC NATIVE RATE // ENABLED" else "USB DAC NATIVE RATE // STANDARD")
        }
    }

    fun toggleDolbyAtmos() {
        val next = !_uiState.value.dolbyAtmosEnabled
        updateAppSettings { it.copy(dolbyAtmosEnabled = next) }
        com.example.util.WalkmanDiagnostics.log("ATMOS", "Dolby Atmos / Spatial Audio -> $next")
        val state = AudioEngineBus.dolbySpatialState.value
        _uiState.update {
            it.copy(
                statusBanner = when {
                    !state.hardwareSupported -> "DOLBY ATMOS // NOT SUPPORTED ON THIS DEVICE"
                    next -> "DOLBY ATMOS // ENABLED (${state.activeRouteLabel})"
                    else -> "DOLBY ATMOS // BYPASSED"
                }
            )
        }
    }

    fun exportDiagnosticsToUri(destinationUri: Uri) {
        safeScope.launch {
            val ctx = getApplication<Application>()
            val report = withContext(Dispatchers.Default) {
                com.example.util.WalkmanDiagnostics.buildReport(ctx)
            }
            val ok = metadataCoordinator.writeUtf8TextToUri(destinationUri, report)
            com.example.util.WalkmanDiagnostics.log("DIAG", "Export diagnostics -> ok=$ok")
            _uiState.update {
                it.copy(statusBanner = if (ok) "DIAGNOSTICS LOG EXPORTED (.TXT)" else "DIAGNOSTICS EXPORT FAILED")
            }
        }
    }

    fun toggleVisualizerPeakHold() {
        updateAppSettings { it.copy(visualizerPeakHold = !it.visualizerPeakHold) }
    }

    fun setVisualizerSensitivity(sensitivity: Float) {
        updateAppSettings { it.copy(visualizerSensitivity = sensitivity.coerceIn(0.6f, 1.5f)) }
    }

    fun toggleHideShortClips() {
        val nextSec = if (_uiState.value.minTrackDurationSec >= 30 || _uiState.value.hideShortClips) 0 else 30
        setMinTrackDurationSec(nextSec)
    }

    fun setMinTrackDurationSec(seconds: Int) {
        val clamped = seconds.coerceIn(0, 300)
        _uiState.update {
            it.copy(
                minTrackDurationSec = clamped,
                hideShortClips = clamped >= 30,
                statusBanner = if (clamped == 0) "MIN DURATION FILTER // OFF" else "HIDING TRACKS UNDER ${clamped}S"
            )
        }
        AudioEngineBus.hideShortClips = clamped >= 30
        safeScope.launch {
            prefs.saveMinTrackDurationSec(clamped)
            refreshDeviceLibrary()
        }
    }

    fun toggleExcludedFolder(folderName: String) {
        val next = _uiState.value.excludedFolders.toMutableSet()
        val removed = !next.add(folderName)
        if (removed) next.remove(folderName)
        _uiState.update {
            it.copy(
                excludedFolders = next,
                statusBanner = if (removed) "FOLDER RESTORED // ${folderName.uppercase()}" else "FOLDER HIDDEN // ${folderName.uppercase()}"
            )
        }
        safeScope.launch {
            prefs.saveExcludedFolders(next)
            refreshDeviceLibrary()
        }
    }

    fun setSeekStepSeconds(seconds: Int) {
        updateAppSettings { it.copy(seekStepSeconds = seconds.coerceIn(5, 30)) }
    }

    fun onStoragePermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasStoragePermission = granted) }
        if (granted) {
            refreshDeviceLibrary()
        }
    }

    /**
     * Two-phase instant library loader:
     * 1) Loads full MediaStore index + cached FLAC headers in <100ms for immediate UI readiness.
     * 2) When [silentBackground] is true (cold start with cached library already loaded), runs
     *    silently in the background to detect newly added/removed files without interrupting
     *    active playback or showing blocking scan UI.
     */
    fun refreshDeviceLibrary(silentBackground: Boolean = false) {
        losslessInspectJob?.cancel()
        safeScope.launch(startupExceptionHandler) {
            val context = getApplication<Application>()
            val hasPerm = checkAudioPermission(context)
            val previousTracks = _uiState.value.tracks
            val previousTrackIds = previousTracks.mapTo(HashSet()) { it.id }

            if (!silentBackground) {
                val isFa = java.util.Locale.getDefault().language.equals("fa", ignoreCase = true)
                _uiState.update {
                    it.copy(
                        hasStoragePermission = hasPerm,
                        isScanning = true,
                        statusBanner = if (hasPerm) {
                            if (isFa) "در حال بررسی فایل‌های صوتی جدید..." else "SCANNING INTERNAL STORAGE..."
                        } else null
                    )
                }
                // On manual rescan, nudge MediaScanner so newly downloaded/copied tracks are indexed immediately
                if (hasPerm) {
                    MediaStoreAudioLoader.triggerMediaRescan(context)
                }
            } else {
                _uiState.update { it.copy(hasStoragePermission = hasPerm) }
            }
            if (hasPerm && mediaStoreObserver == null) {
                mediaStoreObserver = try {
                    MediaStoreAudioLoader.registerAudioStoreObserver(context) {
                        if (!_uiState.value.isScanning) {
                            refreshDeviceLibrary(silentBackground = true)
                        }
                    }
                } catch (_: Throwable) {
                    null
                }
            }

            val savedFavorites = runCatching { prefs.favoriteIdsFlow.first() }.getOrDefault(emptySet())
            AudioEngineBus.cachedFavoriteIds = savedFavorites
            val savedUriStrings = runCatching { prefs.importedUrisFlow.first() }.getOrDefault(emptySet())
            val lastSavedTrackId = runCatching { prefs.lastTrackIdFlow.first() }.getOrNull()
            val lastSavedPositionMs = runCatching { prefs.lastPositionMsFlow.first() }.getOrDefault(0L)
            val excludedFolders = _uiState.value.excludedFolders
            val minDurationMs = (_uiState.value.minTrackDurationSec.takeIf { it > 0 }
                ?: if (_uiState.value.hideShortClips) 30 else 0) * 1000L

            val fastScan = if (hasPerm) {
                runCatching { MediaStoreAudioLoader.loadDeviceAudioFast(context) }
                    .getOrDefault(com.example.data.DeviceLibraryScanResult(emptyList(), emptyList()))
            } else {
                com.example.data.DeviceLibraryScanResult(emptyList(), emptyList())
            }

            val importedUris = savedUriStrings.mapNotNull { runCatching { it.toUri() }.getOrNull() }
            val importedTracks = if (importedUris.isNotEmpty()) {
                runCatching { LocalLibraryScanner.importAudioUris(context, importedUris) }
                    .getOrDefault(emptyList())
            } else {
                emptyList()
            }

            val existingCueTracks = _uiState.value.tracks.filter { it.isCueChapter }
            val overrides = _uiState.value.tagOverrides
            val allDistinct = (existingCueTracks + fastScan.tracks + importedTracks)
                .distinctBy { if (it.isCueChapter) it.id else it.uri }

            val discoveredFolders = (allDistinct.map { it.folderName } + excludedFolders)
                .filter { it.isNotBlank() }
                .distinct()
                .sorted()

            val rawMerged = allDistinct
                .filter { track ->
                    (minDurationMs <= 0L || track.durationMs >= minDurationMs) &&
                        track.folderName !in excludedFolders
                }
                .map { track ->
                    applyTagOverride(
                        track = track.copy(isFavorite = track.id in savedFavorites),
                        override = overrides[track.id]
                    )
                }

            // If permission was not granted yet and no new tracks were found, preserve cached list if any
            val merged = if (rawMerged.isEmpty() && !hasPerm && _uiState.value.tracks.isNotEmpty()) {
                _uiState.value.tracks
            } else {
                rawMerged
            }

            val newTrackIds = merged.mapTo(HashSet(merged.size)) { it.id }
            val scanDelta = LibraryRefreshCoordinator.computeDelta(previousTracks, merged)
            val addedCount = scanDelta.addedCount
            val removedCount = scanDelta.removedCount
            val libraryChanged = scanDelta.hasChanges

            val stateNow = _uiState.value
            val isInitialRestore = stateNow.currentTrackId == null
            val preferredId = stateNow.currentTrackId
                ?: savedStateHandle.get<String>("active_track_id")
                ?: lastSavedTrackId
            val activeTrack = merged.firstOrNull { it.id == preferredId }
                ?: merged.firstOrNull()
            if (activeTrack != null) {
                savedStateHandle["active_track_id"] = activeTrack.id
            }
            val restoredPos = if (isInitialRestore && activeTrack != null && activeTrack.id == lastSavedTrackId && stateNow.resumeLastPosition) {
                lastSavedPositionMs.coerceIn(0L, (activeTrack.durationMs - 1500L).coerceAtLeast(0L))
            } else {
                _playbackPositionMs.value
            }

            val ctrl = activeControllerOrNull()
            val isActivelyPlaying = ctrl != null && (ctrl.isPlaying || ctrl.playWhenReady)

            if (activeTrack != null && (!silentBackground || stateNow.currentTrack?.id != activeTrack.id)) {
                AudioEngineBus.publishCodecInfo(
                    codecLabel = activeTrack.formatLabel,
                    sampleRateHz = activeTrack.sampleRateHz,
                    channels = activeTrack.channels,
                    replayGainDb = activeTrack.replayGainDb
                )
                refreshActiveTrackAssets(activeTrack)
            }

            val validExistingQueue = stateNow.queueTrackIds.filter { id -> id in newTrackIds }
            if (unshuffledQueueTrackIds.isEmpty() || validExistingQueue.isEmpty()) {
                unshuffledQueueTrackIds = merged.map { it.id }
            } else {
                val filteredUnshuffled = unshuffledQueueTrackIds.filter { it in newTrackIds }
                val existingSet = filteredUnshuffled.toHashSet()
                unshuffledQueueTrackIds = if (addedCount > 0 && filteredUnshuffled.size == (previousTrackIds.size - removedCount).coerceAtLeast(0)) {
                    filteredUnshuffled + merged.map { it.id }.filter { it !in existingSet }
                } else {
                    filteredUnshuffled.ifEmpty { merged.map { it.id } }
                }
            }

            val resolvedQueue = if (validExistingQueue.isEmpty()) {
                if (stateNow.shuffleEnabled) {
                    WalkmanShuffleEngine.generateBalancedShuffle(
                        tracks = merged,
                        anchorTrackId = activeTrack?.id,
                        recentTrackIds = currentRecentShuffleCooldownSet()
                    )
                } else {
                    merged
                }
            } else {
                val updatedIds = LibraryRefreshCoordinator.buildUpdatedQueueIds(
                    existingQueueIds = stateNow.queueTrackIds,
                    previousTracks = previousTracks,
                    mergedTracks = merged,
                    delta = scanDelta
                )
                resolveQueueTracks(merged, updatedIds)
            }
            val nextQueueIds = resolvedQueue.map { it.id }

            if (!isActivelyPlaying) {
                _playbackPositionMs.value = restoredPos
            }

            val isFa = java.util.Locale.getDefault().language.equals("fa", ignoreCase = true)
            val nextBanner = LibraryRefreshCoordinator.buildStatusBanner(
                delta = scanDelta,
                totalTracks = merged.size,
                hasPermission = hasPerm,
                silentBackground = silentBackground,
                currentBanner = stateNow.statusBanner,
                isPersian = isFa
            )

            _uiState.update {
                it.copy(
                    tracks = merged,
                    allDiscoveredFolders = discoveredFolders,
                    queueTrackIds = nextQueueIds,
                    queueTracks = resolvedQueue,
                    currentTrackId = activeTrack?.id,
                    currentTrack = activeTrack,
                    durationMs = if (isActivelyPlaying && it.durationMs > 0L) it.durationMs else (activeTrack?.durationMs ?: 0L),
                    isScanning = false,
                    statusBanner = nextBanner
                )
            }

            if (ctrl == null || ctrl.mediaItemCount == 0) {
                syncAllWidgetsAndTile(context, activeTrack, _uiState.value.isPlaying)
            }

            // CRITICAL: Never reset or pause an actively playing controller during background auto-rescan!
            if (resolvedQueue.isNotEmpty() && !isActivelyPlaying && ctrl != null) {
                if (ctrl.mediaItemCount == 0 || libraryChanged || !silentBackground) {
                    queueWindow.syncWindow(
                        controller = ctrl,
                        tracks = resolvedQueue,
                        startTrackId = activeTrack?.id,
                        autoPlay = false,
                        startPositionMs = restoredPos
                    )
                }
            }

            if (merged.isNotEmpty()) {
                safeScope.launch(Dispatchers.IO) {
                    libraryRepository.syncCachedTracksDelta(merged)
                }
            }

            // Phase 2: Hydrate any uncached FLAC/WAV headers concurrently without blocking startup
            if (fastScan.uncachedLosslessJobs.isNotEmpty()) {
                losslessInspectJob = safeScope.launch {
                    val inspected = MediaStoreAudioLoader.inspectUncachedLosslessParallel(
                        context = context,
                        jobs = fastScan.uncachedLosslessJobs
                    )
                    if (inspected.isNotEmpty()) {
                        _uiState.update { state ->
                            val hydratedTracks = MediaStoreAudioLoader.applyLosslessMetadata(state.tracks, inspected)
                            val hydratedQueue = resolveQueueTracks(hydratedTracks, state.queueTrackIds)
                            val hydratedCurrent = hydratedTracks.firstOrNull { it.id == state.currentTrackId }
                                ?: hydratedTracks.firstOrNull()
                            state.copy(
                                tracks = hydratedTracks,
                                queueTracks = hydratedQueue,
                                currentTrack = hydratedCurrent
                            )
                        }
                        safeScope.launch(Dispatchers.IO) {
                            libraryRepository.syncCachedTracksDelta(_uiState.value.tracks)
                        }
                        _uiState.value.currentTrack?.let { cur ->
                            if (cur.id in inspected) {
                                AudioEngineBus.publishCodecInfo(
                                    codecLabel = cur.formatLabel,
                                    sampleRateHz = cur.sampleRateHz,
                                    channels = cur.channels,
                                    replayGainDb = cur.replayGainDb
                                )
                                if (cur.embeddedLyrics != null && _uiState.value.activeLyrics.isEmpty()) {
                                    refreshLyricsOnly(cur)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun refreshActiveTrackAssets(track: AudioTrack) {
        val albumKey = "${track.albumArtist.ifBlank { track.artist }}::${track.album}".lowercase(java.util.Locale.ROOT)
        AudioEngineBus.activeTrackAlbumReplayGainDb = AudioEngineBus.albumReplayGainMap[albumKey]
        val q = _uiState.value.queueTracks
        val qIdx = q.indexOfFirst { it.id == track.id }
        val prevSame = qIdx > 0 && q[qIdx - 1].album.equals(track.album, ignoreCase = true)
        val nextSame = qIdx in 0 until q.lastIndex && q[qIdx + 1].album.equals(track.album, ignoreCase = true)
        AudioEngineBus.isSequentialSameAlbum = !_uiState.value.shuffleEnabled && (prevSame || nextSame)

        // Defer adjacent cover pre-warming by 240ms so the active 175ms slide animation runs
        // with 100% GPU/CPU headroom and rapid multi-taps cancel obsolete prewarms cleanly.
        assetPrewarmJob?.cancel()
        assetPrewarmJob = safeScope.launch {
            delay(240L)
            prewarmAdjacentArtwork(track)
        }

        // Defer heavy background asset extraction by 220ms so the cassette slide & skip button
        // animations run at locked 60-120fps on frame 0 with zero disk/CPU contention.
        paletteJob?.cancel()
        paletteJob = safeScope.launch {
            delay(220L)
            val extracted = DynamicPaletteExtractor.extractFromTrack(
                context = getApplication(),
                artworkUri = track.artworkUri,
                fallbackResId = track.coverResId ?: R.drawable.img_walkman_cover_notif
            )
            AudioEngineBus.publishAmbientCoverColor(extracted?.darkTint)
            if (extracted != null && _uiState.value.themeMode == NeoThemeMode.DYNAMIC_COVER) {
                _uiState.update { it.copy(dynamicPalette = extracted) }
            }
        }

        refreshLyricsOnly(track)

        // Multi-format ReplayGain extraction (MP3 ID3v2 TXXX, Ogg/Opus R128, MP4/M4A)
        if (track.replayGainDb == null) {
            replayGainJob?.cancel()
            replayGainJob = safeScope.launch {
                delay(200L)
                val rgDb = withContext(Dispatchers.IO) {
                    com.example.data.ReplayGainTagParser.extractReplayGainDb(
                        context = getApplication(),
                        uriString = track.uri,
                        formatLabel = track.formatLabel
                    )
                }
                if (rgDb != null) {
                    com.example.util.WalkmanDiagnostics.log("RG", "Extracted ${track.formatLabel} ReplayGain ${String.format(java.util.Locale.US, "%+.2f", rgDb)} dB")
                    _uiState.update { state ->
                        val updatedTracks = state.tracks.map { t ->
                            if (t.id == track.id) t.copy(replayGainDb = rgDb) else t
                        }
                        val updatedCurrent = updatedTracks.firstOrNull { it.id == state.currentTrackId } ?: state.currentTrack
                        state.copy(
                            tracks = updatedTracks,
                            queueTracks = resolveQueueTracks(updatedTracks, state.queueTrackIds),
                            currentTrack = updatedCurrent
                        )
                    }
                    if (_uiState.value.currentTrackId == track.id) {
                        AudioEngineBus.publishCodecInfo(
                            codecLabel = track.formatLabel,
                            sampleRateHz = track.sampleRateHz,
                            channels = track.channels,
                            replayGainDb = rgDb
                        )
                    }
                }
            }
        }

        // Lazily compute & cache real musical waveform envelope for the active track
        if (RealWaveformExtractor.getCached(track.uri) == null) {
            waveformJob?.cancel()
            waveformJob = safeScope.launch {
                delay(240L)
                val peaks = RealWaveformExtractor.extractOrGet(
                    context = getApplication(),
                    uriString = track.uri,
                    durationMs = track.durationMs
                )
                if (peaks != null) {
                    _uiState.update { state ->
                        val updatedTracks = state.tracks.map { t ->
                            if (t.uri == track.uri) t.copy(waveformPeaks = peaks) else t
                        }
                        val updatedQueue = resolveQueueTracks(updatedTracks, state.queueTrackIds)
                        val updatedCurrent = updatedTracks.firstOrNull { it.id == state.currentTrackId }
                            ?: state.currentTrack
                        state.copy(
                            tracks = updatedTracks,
                            queueTracks = updatedQueue,
                            currentTrack = updatedCurrent
                        )
                    }
                }
            }
        }
    }

    private fun prewarmAdjacentArtwork(current: AudioTrack) {
        val queue = _uiState.value.queueTracks
        if (queue.size < 2) return
        val idx = queue.indexOfFirst { it.id == current.id }
        if (idx < 0) return
        val ctx = getApplication<Application>()
        val loader = SingletonImageLoader.get(ctx)
        val neighbors = listOf(
            queue[(idx + 1) % queue.size],
            queue[(idx - 1 + queue.size) % queue.size]
        )
        neighbors.forEach { neighbor ->
            val uri = neighbor.artworkUri ?: return@forEach
            val key = "deck_art_512_$uri"
            val req = ImageRequest.Builder(ctx)
                .data(uri)
                .size(512)
                .memoryCacheKey(key)
                .allowHardware(true)
                .build()
            loader.enqueue(req)
        }
    }

    private fun refreshLyricsOnly(track: AudioTrack) {
        lyricsJob?.cancel()
        lyricsJob = safeScope.launch {
            delay(180L)
            val cachedRoom = withContext(Dispatchers.IO) { libraryRepository.getCachedLyrics(track.id) }
            val customRaw = cachedRoom?.rawLrc ?: prefs.loadCustomLyrics(track.id)
            val savedOffset = prefs.loadLyricsOffsetMs(track.id)
            val rawLyrics = customRaw ?: track.embeddedLyrics
            val parsed = if (!rawLyrics.isNullOrBlank()) {
                withContext(Dispatchers.Default) { LrcLyricsParser.parse(rawLyrics) }
            } else {
                emptyList()
            }
            _uiState.update {
                it.copy(
                    activeLyrics = parsed,
                    lyricsOffsetMs = savedOffset,
                    isFetchingOnlineLyrics = false
                )
            }
            if (_uiState.value.currentTrackId == track.id) {
                syncAllWidgetsAndTile(getApplication(), _uiState.value.currentTrack ?: track, _uiState.value.isPlaying)
            }
        }
    }

    /**
     * Event-driven loop: polls position at 110ms ONLY while actively playing.
     * On pause, decays VU/FFT smoothly to zero and then completely suspends (0% idle CPU).
     */
    private fun startEventDrivenPositionLoop() {
        safeScope.launch {
            playbackRunningSignal.collectLatest { playing ->
                if (playing) {
                    lastStatsFlushMs = System.currentTimeMillis()
                    while (isActive) {
                        val controller = mediaController
                        if (controller != null && controller.isPlaying) {
                            val pos = controller.currentPosition.coerceAtLeast(0L)
                            _playbackPositionMs.value = pos
                            val dur = controller.duration.takeIf { it > 0L } ?: _uiState.value.durationMs
                            if (dur > 0L && dur != _uiState.value.durationMs) {
                                _uiState.update { it.copy(durationMs = dur) }
                            }

                            // 1. A-B Loop enforcement
                            val stateSnap = _uiState.value
                            val loopA = stateSnap.loopPointAMs
                            val loopB = stateSnap.loopPointBMs
                            if (loopA != null && loopB != null && loopB > loopA + 300L && pos >= loopB) {
                                controller.seekTo(loopA)
                                _playbackPositionMs.value = loopA
                            }

                            // 2. Smooth Equal-Power Crossfade envelope (0s = pure gapless)
                            val xfadeSec = AudioEngineBus.currentConfigSnapshot.crossfadeSeconds
                            if (xfadeSec > 0 && dur > (xfadeSec * 2500L) && loopB == null) {
                                val fadeMs = xfadeSec * 1000L
                                val remaining = (dur - pos).coerceAtLeast(0L)
                                val fadeInMs = (fadeMs / 2L).coerceIn(500L, 2500L)
                                AudioEngineBus.crossfadeGain = when {
                                    remaining < fadeMs -> {
                                        val outProgress = (1f - (remaining.toFloat() / fadeMs.toFloat())).coerceIn(0f, 1f)
                                        DualCrossfadeEngine.equalPowerOutGain(outProgress).coerceAtLeast(0.05f)
                                    }
                                    pos < fadeInMs -> {
                                        val inProgress = (pos.toFloat() / fadeInMs.toFloat()).coerceIn(0f, 1f)
                                        DualCrossfadeEngine.equalPowerInGain(inProgress).coerceAtLeast(0.15f)
                                    }
                                    else -> 1.0f
                                }
                            } else if (AudioEngineBus.crossfadeGain != 1.0f) {
                                AudioEngineBus.crossfadeGain = 1.0f
                            }

                            // 3. Position persistence & Listening Stats tracking
                            val now = System.currentTimeMillis()
                            accumulatedListenMs += 110L
                            val activeId = stateSnap.currentTrackId
                            if (activeId != null && now - lastStatsFlushMs >= 5000L) {
                                val deltaMs = accumulatedListenMs
                                accumulatedListenMs = 0L
                                lastStatsFlushMs = now
                                val shouldCountPlay = currentTrackPlayCountedId != activeId && pos >= 6000L
                                if (shouldCountPlay) {
                                    currentTrackPlayCountedId = activeId
                                }
                                safeScope.launch {
                                    val updatedStat = withContext(Dispatchers.IO) {
                                        libraryRepository.recordTrackPlayStat(activeId, shouldCountPlay, deltaMs)
                                    }
                                    _uiState.update { it.copy(playStats = it.playStats + (activeId to updatedStat)) }
                                }
                            }

                            if (now - lastPositionSaveMs >= 4500L && kotlin.math.abs(pos - lastPersistedPositionMs) >= 1500L) {
                                lastPositionSaveMs = now
                                lastPersistedPositionMs = pos
                                prefs.saveLastPositionMs(pos)
                            }

                            // 4. Expanded 4x2 Home Widget active lyric line sync (only pushes on line change)
                            if (stateSnap.activeLyrics.isNotEmpty()) {
                                val nextLyric = resolveActiveWidgetLyricLine(
                                    lyrics = stateSnap.activeLyrics,
                                    positionMs = pos,
                                    offsetMs = stateSnap.lyricsOffsetMs
                                )
                                if (nextLyric != AudioEngineBus.lastWidgetLyricLine) {
                                    AudioEngineBus.lastWidgetLyricLine = nextLyric
                                    val tr = stateSnap.currentTrack
                                    WalkmanExpandedWidgetProvider.updateAllWidgets(
                                        context = getApplication(),
                                        title = tr?.title ?: "WALKMAN",
                                        artist = tr?.artist ?: "TAP DECK TO LOAD",
                                        spec = tr?.techSpecSummary ?: "FLOAT32 DSP",
                                        lyricLine = nextLyric,
                                        artworkUri = tr?.artworkUri,
                                        isPlaying = true,
                                        isFavorite = tr?.isFavorite == true,
                                        shuffleEnabled = stateSnap.shuffleEnabled,
                                        repeatMode = stateSnap.repeatMode
                                    )
                                }
                            }
                        }
                        delay(110L)
                    }
                } else {
                    AudioEngineBus.crossfadeGain = 1.0f
                    // Smooth decay to zero, then suspend completely until next Play event
                    while (isActive) {
                        val cur = AudioEngineBus.telemetry.value
                        val stillActive = cur.vuLeft > 0.01f || cur.vuRight > 0.01f ||
                            cur.spectrumBands.any { it > 0.01f }
                        if (!stillActive) break
                        val (bands, peaks, _) = idleDecayFft.decayToIdle()
                        AudioEngineBus.publishIdleDecay(bands, peaks)
                        delay(60L)
                    }
                }
            }
        }
    }

    private fun resolveQueueTracks(
        tracks: List<AudioTrack>,
        queueIds: List<String>
    ): List<AudioTrack> {
        if (queueIds.isEmpty()) return tracks
        val byId = tracks.associateBy { it.id }
        return queueIds.mapNotNull { byId[it] }.ifEmpty { tracks }
    }

    // --- Track Selection & Queue Navigation ---

    fun selectAndPlayTrack(track: AudioTrack) {
        val queue = _uiState.value.queueTracks
        val inQueue = queue.any { it.id == track.id }
        if (!inQueue) {
            playTrackList(_uiState.value.tracks, track)
            return
        }
        playWithinActiveQueue(queue, track)
    }

    fun playTrackList(subset: List<AudioTrack>, startTrack: AudioTrack) {
        if (subset.isEmpty()) return
        unshuffledQueueTrackIds = subset.map { it.id }
        val activeList = if (_uiState.value.shuffleEnabled) {
            WalkmanShuffleEngine.generateBalancedShuffle(
                tracks = subset,
                anchorTrackId = startTrack.id,
                recentTrackIds = currentRecentShuffleCooldownSet()
            )
        } else {
            subset
        }
        val newQueueIds = activeList.map { it.id }
        _uiState.update {
            it.copy(
                queueTrackIds = newQueueIds,
                queueTracks = activeList
            )
        }
        playWithinActiveQueue(activeList, startTrack, forceResync = true)
    }

    private fun playWithinActiveQueue(
        queue: List<AudioTrack>,
        track: AudioTrack,
        forceResync: Boolean = false
    ) {
        val targetFullIdx = queue.indexOfFirst { it.id == track.id }
        if (targetFullIdx < 0) return
        val prevFullIdx = queue.indexOfFirst { it.id == _uiState.value.currentTrackId }
        val direction = if (prevFullIdx < 0 || targetFullIdx >= prevFullIdx) 1 else -1

        WalkmanSfxEngine.playEngage()
        AudioEngineBus.sleepFadeGain = 1.0f
        AudioEngineBus.crossfadeGain = 1.0f
        AudioEngineBus.publishCodecInfo(
            codecLabel = track.formatLabel,
            sampleRateHz = track.sampleRateHz,
            channels = track.channels,
            replayGainDb = track.replayGainDb
        )
        refreshActiveTrackAssets(track)
        safeScope.launch { prefs.saveLastTrackId(track.id) }

        val savedTrackSpeed = AudioEngineBus.perTrackSpeedMap[track.id]
        if (savedTrackSpeed != null) {
            appliedPerTrackSpeedTrackId = track.id
            val updated = dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) { cur ->
                val isCustom = kotlin.math.abs(savedTrackSpeed - 1.0f) > 0.01f || kotlin.math.abs(cur.playbackPitch - 1.0f) > 0.01f
                cur.copy(playbackSpeed = savedTrackSpeed, chronosActive = isCustom)
            }
            applyPlaybackParameters(updated)
        } else if (appliedPerTrackSpeedTrackId != null && appliedPerTrackSpeedTrackId != track.id) {
            appliedPerTrackSpeedTrackId = null
            val updated = dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) { cur ->
                val isCustom = kotlin.math.abs(cur.playbackPitch - 1.0f) > 0.01f
                cur.copy(playbackSpeed = 1.0f, chronosActive = isCustom)
            }
            applyPlaybackParameters(updated)
        }

        // Per-track (priority) or per-album bound DSP preset auto-apply & restore
        val normalizedAlbumKey = track.album.trim().lowercase()
        val boundPresetId = AudioEngineBus.perTrackPresetMap[track.id]
            ?: normalizedAlbumKey.takeIf { it.isNotEmpty() }?.let { AudioEngineBus.perAlbumPresetMap[it] }
        val allPresets = DspConfig.PRESETS + _uiState.value.customEqPresets
        if (boundPresetId != null) {
            val targetPreset = allPresets.firstOrNull { it.id == boundPresetId }
            if (targetPreset != null) {
                if (appliedPerTrackPresetTrackId == null) {
                    val curDsp = AudioEngineBus.currentConfigSnapshot
                    preBindPresetSnapshot = EqPreset(
                        id = curDsp.eqPresetId,
                        name = "PREV",
                        tag = "PREV",
                        bandsDb = curDsp.bandGainsDb,
                        preampDb = curDsp.preampDb,
                        stereoWidth = curDsp.stereoWidth,
                        tapeWarmth = curDsp.tapeWarmth
                    )
                }
                appliedPerTrackPresetTrackId = track.id
                dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) { cur ->
                    cur.copy(
                        pureDirectBypass = false,
                        eqEnabled = true,
                        eqPresetId = targetPreset.id,
                        bandGainsDb = targetPreset.bandsDb,
                        preampDb = targetPreset.preampDb,
                        stereoWidth = targetPreset.stereoWidth,
                        tapeWarmth = targetPreset.tapeWarmth
                    )
                }
            }
        } else if (appliedPerTrackPresetTrackId != null && appliedPerTrackPresetTrackId != track.id) {
            val restore = preBindPresetSnapshot
            appliedPerTrackPresetTrackId = null
            preBindPresetSnapshot = null
            if (restore != null) {
                dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) { cur ->
                    cur.copy(
                        eqPresetId = restore.id,
                        bandGainsDb = restore.bandsDb,
                        preampDb = restore.preampDb,
                        stereoWidth = restore.stereoWidth,
                        tapeWarmth = restore.tapeWarmth
                    )
                }
            }
        }

        val restoredLoop = AudioEngineBus.savedAbLoops[track.id]
            ?.takeIf { (a, b) -> b > a + 300L && b <= track.durationMs }

        _playbackPositionMs.value = 0L
        val nextRecent = (listOf(track.id) + _uiState.value.recentlyPlayedIds.filterNot { id -> id == track.id }).take(20)
        _uiState.update {
            it.copy(
                currentTrackId = track.id,
                currentTrack = track,
                trackChangeDirection = direction,
                durationMs = track.durationMs,
                loopPointAMs = restoredLoop?.first,
                loopPointBMs = restoredLoop?.second,
                recentlyPlayedIds = nextRecent
            )
        }
        safeScope.launch { prefs.saveRecentlyPlayedIds(nextRecent) }

        val ctrl = activeControllerOrNull()
        if (ctrl == null) {
            pendingPlayOnConnect = true
            pendingPlayTrackId = track.id
            connectMediaSession(forceReconnect = true)
            return
        }

        queueWindow.playOrSyncTrack(
            controller = ctrl,
            queue = queue,
            trackId = track.id,
            forceResync = forceResync
        )
        recordRecentShuffleTrack(track.id)
    }

    // --- Queue Management (Play Next, Append, Reorder, Remove) ---

    fun playNext(track: AudioTrack) {
        val state = _uiState.value
        val currentQueue = state.queueTrackIds.ifEmpty { state.tracks.map { it.id } }.toMutableList()
        val curId = state.currentTrackId
        if (track.id == curId) {
            _uiState.update { it.copy(statusBanner = "ALREADY ACTIVE ON DECK") }
            return
        }

        currentQueue.remove(track.id)
        val curIdx = currentQueue.indexOf(curId)
        val insertIdx = if (curIdx >= 0) (curIdx + 1).coerceAtMost(currentQueue.size) else 0
        currentQueue.add(insertIdx, track.id)

        _uiState.update {
            it.copy(
                queueTrackIds = currentQueue,
                queueTracks = resolveQueueTracks(it.tracks, currentQueue),
                statusBanner = "QUEUED NEXT // ${track.title.uppercase()}"
            )
        }
        queueWindow.applyPlayNext(mediaController, curId, track)
    }

    fun addToQueue(track: AudioTrack) {
        val state = _uiState.value
        val currentQueue = state.queueTrackIds.ifEmpty { state.tracks.map { it.id } }.toMutableList()
        if (track.id in currentQueue) {
            _uiState.update { it.copy(statusBanner = "ALREADY IN QUEUE") }
            return
        }
        currentQueue.add(track.id)
        _uiState.update {
            it.copy(
                queueTrackIds = currentQueue,
                queueTracks = resolveQueueTracks(it.tracks, currentQueue),
                statusBanner = "ADDED TO QUEUE // ${track.title.uppercase()}"
            )
        }
        queueWindow.applyAppend(mediaController, track)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val state = _uiState.value
        val currentQueue = state.queueTrackIds.ifEmpty { state.tracks.map { it.id } }.toMutableList()
        if (fromIndex !in currentQueue.indices || toIndex !in currentQueue.indices || fromIndex == toIndex) return
        val movedId = currentQueue.removeAt(fromIndex)
        currentQueue.add(toIndex, movedId)
        _uiState.update {
            it.copy(
                queueTrackIds = currentQueue,
                queueTracks = resolveQueueTracks(it.tracks, currentQueue)
            )
        }
        val neighborAfterId = if (toIndex < currentQueue.lastIndex) currentQueue[toIndex + 1] else null
        queueWindow.applyMove(mediaController, movedId, neighborAfterId)
    }

    fun removeFromQueue(index: Int) {
        val state = _uiState.value
        val currentQueue = state.queueTrackIds.ifEmpty { state.tracks.map { it.id } }.toMutableList()
        if (index !in currentQueue.indices || currentQueue.size <= 1) return
        val removedId = currentQueue.removeAt(index)
        val removedTrack = state.tracks.firstOrNull { it.id == removedId }
        val removedTitle = removedTrack?.title?.uppercase() ?: "TRACK"
        lastRemovedQueueEntry = RemovedQueueSnapshot(trackId = removedId, index = index, title = removedTitle)
        undoBannerJob?.cancel()
        _uiState.update {
            it.copy(
                queueTrackIds = currentQueue,
                queueTracks = resolveQueueTracks(it.tracks, currentQueue),
                undoRemovedQueueTitle = removedTitle,
                statusBanner = "REMOVED FROM QUEUE // $removedTitle"
            )
        }
        queueWindow.applyRemove(mediaController, removedId)
        undoBannerJob = safeScope.launch {
            delay(5000L)
            dismissUndoRemoveFromQueue()
        }
    }

    fun undoRemoveFromQueue() {
        val entry = lastRemovedQueueEntry ?: return
        lastRemovedQueueEntry = null
        undoBannerJob?.cancel()
        undoBannerJob = null
        val state = _uiState.value
        val track = state.tracks.firstOrNull { it.id == entry.trackId } ?: run {
            _uiState.update { it.copy(undoRemovedQueueTitle = null) }
            return
        }
        val currentQueue = state.queueTrackIds.ifEmpty { state.tracks.map { it.id } }.toMutableList()
        if (entry.trackId !in currentQueue) {
            val insertAt = entry.index.coerceIn(0, currentQueue.size)
            currentQueue.add(insertAt, entry.trackId)
            val neighborAfterId = if (insertAt < currentQueue.lastIndex) currentQueue[insertAt + 1] else null
            _uiState.update {
                it.copy(
                    queueTrackIds = currentQueue,
                    queueTracks = resolveQueueTracks(it.tracks, currentQueue),
                    undoRemovedQueueTitle = null
                )
            }
            queueWindow.applyAppend(mediaController, track)
            queueWindow.applyMove(mediaController, track.id, neighborAfterId)
        } else {
            _uiState.update { it.copy(undoRemovedQueueTitle = null) }
        }
    }

    fun dismissUndoRemoveFromQueue() {
        lastRemovedQueueEntry = null
        undoBannerJob?.cancel()
        undoBannerJob = null
        if (_uiState.value.undoRemovedQueueTitle != null) {
            _uiState.update { it.copy(undoRemovedQueueTitle = null) }
        }
    }

    fun clearQueueKeepCurrent() {
        val state = _uiState.value
        val curId = state.currentTrackId ?: return
        val oldIds = state.queueTrackIds.ifEmpty { state.tracks.map { it.id } }
        if (oldIds.size <= 1) return
        lastClearedQueueIds = oldIds
        val kept = listOf(curId)
        val keptTracks = resolveQueueTracks(state.tracks, kept)
        _uiState.update {
            it.copy(
                queueTrackIds = kept,
                queueTracks = keptTracks,
                clearedQueueCount = oldIds.size,
                statusBanner = "QUEUE CLEARED (${oldIds.size})"
            )
        }
        val ctrl = activeControllerOrNull()
        if (ctrl != null && keptTracks.isNotEmpty()) {
            queueWindow.syncWindow(
                controller = ctrl,
                tracks = keptTracks,
                startTrackId = curId,
                autoPlay = state.isPlaying,
                startPositionMs = _playbackPositionMs.value
            )
        }
    }

    fun restoreClearedQueue() {
        val savedIds = lastClearedQueueIds
        if (savedIds.isEmpty()) return
        lastClearedQueueIds = emptyList()
        val state = _uiState.value
        val restoredTracks = resolveQueueTracks(state.tracks, savedIds)
        if (restoredTracks.isEmpty()) {
            _uiState.update { it.copy(clearedQueueCount = 0) }
            return
        }
        _uiState.update {
            it.copy(
                queueTrackIds = restoredTracks.map { t -> t.id },
                queueTracks = restoredTracks,
                clearedQueueCount = 0,
                statusBanner = "QUEUE RESTORED (${restoredTracks.size})"
            )
        }
        val ctrl = activeControllerOrNull()
        if (ctrl != null) {
            queueWindow.syncWindow(
                controller = ctrl,
                tracks = restoredTracks,
                startTrackId = state.currentTrackId ?: restoredTracks.first().id,
                autoPlay = state.isPlaying,
                startPositionMs = _playbackPositionMs.value
            )
        }
    }

    // --- Custom Playlists CRUD ---

    fun createPlaylist(rawName: String) {
        val clean = rawName.trim()
        if (clean.isEmpty()) return
        val newPlaylist = UserPlaylist(
            id = "pl_${UUID.randomUUID().toString().take(8)}",
            name = clean,
            trackIds = emptyList()
        )
        val updated = (_uiState.value.playlists + newPlaylist).sortedBy { it.name.lowercase() }
        _uiState.update {
            it.copy(
                playlists = updated,
                statusBanner = "PLAYLIST CREATED // ${clean.uppercase()}"
            )
        }
        safeScope.launch(Dispatchers.IO) { libraryRepository.upsertPlaylist(newPlaylist) }
    }

    fun saveQueueAsPlaylist(rawName: String) {
        val clean = rawName.trim()
        val queueIds = _uiState.value.queueTrackIds
        if (clean.isEmpty() || queueIds.isEmpty()) return
        val newPlaylist = UserPlaylist(
            id = "pl_${UUID.randomUUID().toString().take(8)}",
            name = clean,
            trackIds = queueIds
        )
        val updated = (_uiState.value.playlists + newPlaylist).sortedBy { it.name.lowercase() }
        _uiState.update {
            it.copy(
                playlists = updated,
                statusBanner = "QUEUE SAVED // ${clean.uppercase()} (${queueIds.size})"
            )
        }
        safeScope.launch(Dispatchers.IO) { libraryRepository.upsertPlaylist(newPlaylist) }
    }

    fun saveSmartPlaylistAsPlaylist(kind: com.example.data.SmartPlaylistKind, subset: List<AudioTrack>) {
        if (subset.isEmpty()) return
        val baseTitle = when (kind) {
            com.example.data.SmartPlaylistKind.UNPLAYED -> "Unplayed"
            com.example.data.SmartPlaylistKind.TOP_WEEK -> "Top Week"
            com.example.data.SmartPlaylistKind.HI_RES_LOSSLESS -> "Hi-Res"
            com.example.data.SmartPlaylistKind.MISSING_META -> "Missing Info"
        }
        val cleanName = "Smart // $baseTitle"
        val newPlaylist = UserPlaylist(
            id = "pl_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            trackIds = subset.map { it.id }
        )
        val updated = (_uiState.value.playlists + newPlaylist).sortedBy { it.name.lowercase() }
        _uiState.update {
            it.copy(
                playlists = updated,
                statusBanner = "SAVED SMART PLAYLIST // ${baseTitle.uppercase()} (${subset.size})"
            )
        }
        safeScope.launch(Dispatchers.IO) { libraryRepository.upsertPlaylist(newPlaylist) }
    }

    fun deletePlaylist(playlistId: String) {
        val updated = _uiState.value.playlists.filterNot { it.id == playlistId }
        _uiState.update {
            it.copy(
                playlists = updated,
                statusBanner = "PLAYLIST DELETED"
            )
        }
        safeScope.launch(Dispatchers.IO) { libraryRepository.deletePlaylist(playlistId) }
    }

    fun addTrackToPlaylist(playlistId: String, trackId: String) {
        var targetUpdated: UserPlaylist? = null
        val updated = _uiState.value.playlists.map { pl ->
            if (pl.id == playlistId && trackId !in pl.trackIds) {
                pl.copy(trackIds = pl.trackIds + trackId).also { targetUpdated = it }
            } else pl
        }
        val plName = updated.firstOrNull { it.id == playlistId }?.name?.uppercase() ?: "PLAYLIST"
        _uiState.update {
            it.copy(
                playlists = updated,
                statusBanner = "SAVED TO $plName"
            )
        }
        targetUpdated?.let { pl ->
            safeScope.launch(Dispatchers.IO) { libraryRepository.upsertPlaylist(pl) }
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        var targetUpdated: UserPlaylist? = null
        val updated = _uiState.value.playlists.map { pl ->
            if (pl.id == playlistId) {
                pl.copy(trackIds = pl.trackIds.filterNot { it == trackId }).also { targetUpdated = it }
            } else pl
        }
        _uiState.update { it.copy(playlists = updated) }
        targetUpdated?.let { pl ->
            safeScope.launch(Dispatchers.IO) { libraryRepository.upsertPlaylist(pl) }
        }
    }

    // --- Synced .LRC Lyrics ---

    fun attachLrcFile(trackId: String, uri: Uri) {
        safeScope.launch {
            val context = getApplication<Application>()
            val text = withContext(Dispatchers.IO) {
                LocalLibraryScanner.readTextFromUri(context, uri)
            }
            if (text.isNullOrBlank()) {
                _uiState.update { it.copy(statusBanner = "FAILED TO READ .LRC FILE") }
                return@launch
            }
            withContext(Dispatchers.IO) {
                libraryRepository.saveCachedLyrics(trackId, text, "LOCAL LRC")
            }
            val parsed = withContext(Dispatchers.Default) { LrcLyricsParser.parse(text) }
            if (_uiState.value.currentTrackId == trackId) {
                _uiState.update {
                    it.copy(
                        activeLyrics = parsed,
                        statusBanner = "LRC SYNCED // ${parsed.size} LINES LOADED"
                    )
                }
            } else {
                _uiState.update { it.copy(statusBanner = "LRC ATTACHED TO TRACK") }
            }
        }
    }

    fun fetchOnlineLyricsForCurrentTrack() {
        val track = _uiState.value.currentTrack ?: return
        if (_uiState.value.isFetchingOnlineLyrics) return
        _uiState.update {
            it.copy(
                isFetchingOnlineLyrics = true,
                statusBanner = "QUERYING LRCLIB // ${track.title.uppercase()}"
            )
        }
        safeScope.launch {
            val cached = withContext(Dispatchers.IO) { libraryRepository.getCachedLyrics(track.id) }
            if (cached != null && cached.rawLrc.isNotBlank() && _uiState.value.activeLyrics.isEmpty()) {
                val parsedCached = withContext(Dispatchers.Default) { LrcLyricsParser.parse(cached.rawLrc) }
                if (parsedCached.isNotEmpty() && _uiState.value.currentTrackId == track.id) {
                    com.example.util.WalkmanDiagnostics.log("LYRICS", "Loaded cached lyrics from Room for ${track.title}")
                    _uiState.update {
                        it.copy(
                            activeLyrics = parsedCached,
                            isFetchingOnlineLyrics = false,
                            statusBanner = "${cached.sourceLabel} // ${parsedCached.size} LINES (CACHED)"
                        )
                    }
                    return@launch
                }
            }
            val fetched = com.example.data.LrcLibOnlineFetcher.fetchLyrics(track)
            if (fetched == null) {
                com.example.util.WalkmanDiagnostics.log("LYRICS", "LRCLIB miss for ${track.artist} - ${track.title}")
                _uiState.update {
                    it.copy(
                        isFetchingOnlineLyrics = false,
                        statusBanner = "NO ONLINE LYRICS FOUND ON LRCLIB"
                    )
                }
                return@launch
            }
            withContext(Dispatchers.IO) {
                libraryRepository.saveCachedLyrics(track.id, fetched.rawLrc, fetched.sourceLabel)
            }
            com.example.util.WalkmanDiagnostics.log("LYRICS", "LRCLIB hit (${fetched.sourceLabel}) cached to Room")
            val parsed = withContext(Dispatchers.Default) { LrcLyricsParser.parse(fetched.rawLrc) }
            if (_uiState.value.currentTrackId == track.id) {
                _uiState.update {
                    it.copy(
                        activeLyrics = parsed,
                        isFetchingOnlineLyrics = false,
                        statusBanner = "${fetched.sourceLabel} // ${parsed.size} LINES CACHED"
                    )
                }
            } else {
                _uiState.update { it.copy(isFetchingOnlineLyrics = false) }
            }
        }
    }

    fun adjustLyricsOffset(deltaMs: Long) {
        val trackId = _uiState.value.currentTrackId ?: return
        val next = (_uiState.value.lyricsOffsetMs + deltaMs).coerceIn(-15_000L, 15_000L)
        _uiState.update { it.copy(lyricsOffsetMs = next) }
        safeScope.launch { prefs.saveLyricsOffsetMs(trackId, next) }
    }

    fun resetLyricsOffset() {
        val trackId = _uiState.value.currentTrackId ?: return
        _uiState.update { it.copy(lyricsOffsetMs = 0L) }
        safeScope.launch { prefs.saveLyricsOffsetMs(trackId, 0L) }
    }

    // --- Batch Multi-Select Operations (Vault Pro Library Management) ---

    fun addTracksToQueue(tracksToAdd: List<AudioTrack>) {
        if (tracksToAdd.isEmpty()) return
        val state = _uiState.value
        val currentQueue = state.queueTrackIds.ifEmpty { state.tracks.map { it.id } }.toMutableList()
        val existingSet = currentQueue.toHashSet()
        var addedCount = 0
        tracksToAdd.forEach { tr ->
            if (existingSet.add(tr.id)) {
                currentQueue.add(tr.id)
                queueWindow.applyAppend(mediaController, tr)
                addedCount++
            }
        }
        _uiState.update {
            it.copy(
                queueTrackIds = currentQueue,
                queueTracks = resolveQueueTracks(it.tracks, currentQueue),
                statusBanner = if (addedCount > 0) "QUEUED +$addedCount TRACK(S)" else "ALL SELECTED TRACKS ALREADY IN QUEUE"
            )
        }
    }

    fun addTracksToPlaylist(playlistId: String, trackIds: List<String>) {
        if (trackIds.isEmpty()) return
        var targetUpdated: UserPlaylist? = null
        val updated = _uiState.value.playlists.map { pl ->
            if (pl.id == playlistId) {
                val mergedIds = (pl.trackIds + trackIds).distinct()
                pl.copy(trackIds = mergedIds).also { targetUpdated = it }
            } else pl
        }
        val plName = updated.firstOrNull { it.id == playlistId }?.name?.uppercase() ?: "PLAYLIST"
        _uiState.update {
            it.copy(
                playlists = updated,
                statusBanner = "ADDED ${trackIds.size} TRACK(S) TO $plName"
            )
        }
        targetUpdated?.let { pl ->
            safeScope.launch(Dispatchers.IO) { libraryRepository.upsertPlaylist(pl) }
        }
    }

    fun favoriteTracks(trackIds: List<String>) {
        if (trackIds.isEmpty()) return
        val idSet = trackIds.toSet()
        safeScope.launch {
            prefs.addFavorites(idSet)
            _uiState.update { state ->
                val updatedTracks = state.tracks.map { t ->
                    if (t.id in idSet) t.copy(isFavorite = true) else t
                }
                state.copy(
                    tracks = updatedTracks,
                    queueTracks = resolveQueueTracks(updatedTracks, state.queueTrackIds),
                    currentTrack = updatedTracks.firstOrNull { it.id == state.currentTrackId }
                        ?: updatedTracks.firstOrNull(),
                    statusBanner = "MARKED ${idSet.size} TRACK(S) AS FAVORITE"
                )
            }
        }
    }

    // --- M3U8 Playlist Import/Export & Full JSON Backup/Restore ---

    fun exportPlaylistToM3u8Uri(playlistId: String, destinationUri: Uri) {
        val state = _uiState.value
        val pl = state.playlists.firstOrNull { it.id == playlistId } ?: return
        val byId = state.tracks.associateBy { it.id }
        val plTracks = pl.trackIds.mapNotNull { byId[it] }
        val m3u8Text = com.example.data.M3u8PlaylistCodec.encode(pl.name, plTracks)
        safeScope.launch {
            val ok = metadataCoordinator.writeUtf8TextToUri(destinationUri, m3u8Text)
            _uiState.update {
                it.copy(
                    statusBanner = if (ok) "EXPORTED ${pl.name.uppercase()}.M3U8 (${plTracks.size})" else "M3U8 EXPORT FAILED"
                )
            }
        }
    }

    fun importM3u8FromUri(sourceUri: Uri) {
        safeScope.launch {
            val ctx = getApplication<Application>()
            val raw = withContext(Dispatchers.IO) {
                LocalLibraryScanner.readTextFromUri(ctx, sourceUri)
            }
            if (raw.isNullOrBlank()) {
                _uiState.update { it.copy(statusBanner = "FAILED TO READ .M3U8 FILE") }
                return@launch
            }
            val fallbackName = sourceUri.lastPathSegment ?: "IMPORTED M3U8"
            val result = withContext(Dispatchers.Default) {
                com.example.data.M3u8PlaylistCodec.decodeAndMatch(raw, fallbackName, _uiState.value.tracks)
            }
            val newPl = UserPlaylist(
                id = "pl_${UUID.randomUUID().toString().take(8)}",
                name = result.playlistName,
                trackIds = result.matchedTrackIds
            )
            val updated = (_uiState.value.playlists + newPl).sortedBy { it.name.lowercase() }
            _uiState.update {
                it.copy(
                    playlists = updated,
                    statusBanner = "IMPORTED ${result.playlistName.uppercase()} (${result.matchedTrackIds.size}/${result.totalEntries} MATCHED)"
                )
            }
            withContext(Dispatchers.IO) { libraryRepository.upsertPlaylist(newPl) }
        }
    }

    private suspend fun buildCurrentBackupPayload(): com.example.data.WalkmanBackupPayload {
        val state = _uiState.value
        return com.example.data.WalkmanBackupPayload(
            dspConfig = AudioEngineBus.currentConfigSnapshot,
            themeMode = state.themeMode,
            appSettings = currentAppSettings(),
            favoriteIds = prefs.favoriteIdsFlow.first(),
            playlists = state.playlists,
            bookmarks = state.bookmarks,
            tagOverrides = state.tagOverrides,
            excludedFolders = state.excludedFolders,
            minTrackDurationSec = state.minTrackDurationSec,
            shuffleEnabled = state.shuffleEnabled,
            repeatMode = state.repeatMode,
            dspSlotA = AudioEngineBus.dspSlotA.value,
            dspSlotB = AudioEngineBus.dspSlotB.value,
            activeDspSlot = AudioEngineBus.activeDspSlot.value,
            perTrackSpeedMap = AudioEngineBus.perTrackSpeedMap,
            perTrackPresetMap = AudioEngineBus.perTrackPresetMap,
            perAlbumPresetMap = AudioEngineBus.perAlbumPresetMap,
            lyricFontScale = AudioEngineBus.lyricFontScale.value,
            lyricHighContrast = AudioEngineBus.lyricHighContrast.value,
            savedAbLoops = AudioEngineBus.savedAbLoops,
            sleepFadeCurveId = AudioEngineBus.sleepFadeCurve.value.id,
            recentlyPlayedIds = state.recentlyPlayedIds
        )
    }

    fun exportFullBackupToUri(destinationUri: Uri) {
        safeScope.launch {
            val state = _uiState.value
            val payload = buildCurrentBackupPayload()
            val json = withContext(Dispatchers.Default) {
                com.example.data.WalkmanBackupManager.serialize(payload)
            }
            val ok = metadataCoordinator.writeUtf8TextToUri(destinationUri, json)
            com.example.util.WalkmanDiagnostics.log("BACKUP", "Export JSON -> ok=$ok (${state.playlists.size} playlists)")
            _uiState.update {
                it.copy(
                    statusBanner = if (ok) "WALKMAN BACKUP SAVED (${state.playlists.size} PLAYLISTS)" else "BACKUP EXPORT FAILED"
                )
            }
        }
    }

    private suspend fun applyRestoredBackupPayload(payload: com.example.data.WalkmanBackupPayload, sourceLabel: String) {
        prefs.restoreFromBackup(payload)
        withContext(Dispatchers.IO) { libraryRepository.restoreFromBackup(payload) }
        AudioEngineBus.publishDspSlots(payload.dspSlotA, payload.dspSlotB, payload.activeDspSlot)
        AudioEngineBus.perTrackSpeedMap = payload.perTrackSpeedMap
        AudioEngineBus.perTrackPresetMap = payload.perTrackPresetMap
        AudioEngineBus.perAlbumPresetMap = payload.perAlbumPresetMap
        AudioEngineBus.setLyricFontScale(payload.lyricFontScale)
        AudioEngineBus.setLyricHighContrast(payload.lyricHighContrast)
        AudioEngineBus.savedAbLoops = payload.savedAbLoops
        AudioEngineBus.setSleepFadeCurve(com.example.audio.SleepFadeCurve.fromId(payload.sleepFadeCurveId))
        AudioEngineBus.shuffleEnabled = payload.shuffleEnabled
        syncAppSettingsToBus(payload.appSettings)
        AudioEngineBus.setDspConfig(payload.dspConfig)
        applyPlaybackParameters(payload.dspConfig)
        activeControllerOrNull()?.let { ctrl ->
            ctrl.shuffleModeEnabled = false
            ctrl.repeatMode = payload.repeatMode
        }
        com.example.util.WalkmanDiagnostics.log("BACKUP", "Restored $sourceLabel (${payload.playlists.size} playlists, shuffle=${payload.shuffleEnabled}, repeat=${payload.repeatMode})")

        _uiState.update {
            it.copy(
                themeMode = payload.themeMode,
                shuffleEnabled = payload.shuffleEnabled,
                repeatMode = payload.repeatMode,
                playlists = payload.playlists,
                bookmarks = payload.bookmarks,
                tagOverrides = payload.tagOverrides,
                excludedFolders = payload.excludedFolders,
                minTrackDurationSec = payload.minTrackDurationSec,
                hideShortClips = payload.minTrackDurationSec >= 30 || payload.appSettings.hideShortClips,
                hapticsEnabled = payload.appSettings.hapticStrength != com.example.ui.components.HapticStrength.OFF,
                hapticStrength = payload.appSettings.hapticStrength,
                mechanicalSfxEnabled = payload.appSettings.mechanicalSfxEnabled,
                crtScanlinesEnabled = payload.appSettings.crtScanlinesEnabled,
                keepScreenOn = payload.appSettings.keepScreenOn,
                pauseOnHeadsetDisconnect = payload.appSettings.pauseOnHeadsetDisconnect,
                autoResumeOnHeadsetConnect = payload.appSettings.autoResumeOnHeadsetConnect,
                resumeLastPosition = payload.appSettings.resumeLastPosition,
                hardwareOffloadEnabled = payload.appSettings.hardwareOffloadEnabled,
                lossyHeadroomGuard = payload.appSettings.lossyHeadroomGuard,
                floatOutputEnabled = payload.appSettings.floatOutputEnabled,
                usbDacDirectRateEnabled = payload.appSettings.usbDacDirectRateEnabled,
                dolbyAtmosEnabled = payload.appSettings.dolbyAtmosEnabled,
                visualizerPeakHold = payload.appSettings.visualizerPeakHold,
                visualizerSensitivity = payload.appSettings.visualizerSensitivity,
                seekStepSeconds = payload.appSettings.seekStepSeconds,
                oledPureBlack = payload.appSettings.oledPureBlack,
                deckCassetteView = payload.appSettings.deckCassetteView,
                volumeLongPressSkip = payload.appSettings.volumeLongPressSkip,
                recentlyPlayedIds = payload.recentlyPlayedIds,
                statusBanner = "$sourceLabel // ${payload.playlists.size} PLAYLISTS & DSP"
            )
        }
        refreshDeviceLibrary(silentBackground = true)
    }

    fun restoreFullBackupFromUri(sourceUri: Uri) {
        safeScope.launch {
            val payload = metadataCoordinator.readBackupFromUri(sourceUri)
            if (payload == null) {
                _uiState.update { it.copy(statusBanner = "INVALID WALKMAN BACKUP FILE") }
                return@launch
            }
            applyRestoredBackupPayload(payload, "BACKUP RESTORED")
        }
    }

    fun restoreAutoBackupSnapshot(file: File) {
        safeScope.launch {
            val payload = withContext(Dispatchers.IO) {
                com.example.data.WalkmanAutoBackup.loadPayload(file)
            }
            if (payload == null) {
                _uiState.update { it.copy(statusBanner = "AUTO-BACKUP READ FAILED") }
                return@launch
            }
            applyRestoredBackupPayload(payload, "SNAPSHOT RESTORED")
        }
    }

    // --- Theme Switcher ---

    fun setThemeMode(mode: NeoThemeMode) {
        _uiState.update {
            it.copy(
                themeMode = mode,
                statusBanner = "VISUAL MODE // ${mode.label}"
            )
        }
        safeScope.launch { prefs.saveThemeMode(mode) }
        if (mode == NeoThemeMode.DYNAMIC_COVER) {
            _uiState.value.currentTrack?.let { refreshActiveTrackAssets(it) }
        }
    }

    fun setPersianFontStyle(style: com.example.ui.theme.PersianFontStyle) {
        AudioEngineBus.setPersianFontStyle(style)
        safeScope.launch { prefs.savePersianFontStyle(style.id) }
    }

    fun refreshBluetoothBattery() {
        try {
            deviceProfiler.refreshNow()
        } catch (_: Throwable) {
        }
    }

    // --- Sleep Timer ---

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimer.setMinutes(
            minutes = minutes,
            onPausePlayback = { mediaController?.pause() },
            onStatusMessage = { msg -> _uiState.update { it.copy(statusBanner = msg) } }
        )
    }

    fun setSleepTimerEndOfTrack() {
        sleepTimer.setEndOfTrack(
            onStatusMessage = { msg -> _uiState.update { it.copy(statusBanner = msg) } }
        )
    }

    fun setSleepFadeCurve(curve: com.example.audio.SleepFadeCurve) {
        AudioEngineBus.setSleepFadeCurve(curve)
        safeScope.launch { prefs.saveSleepFadeCurve(curve.id) }
    }

    // --- Transport Controls ---

    fun togglePlayPause() {
        val state = _uiState.value
        val queue = state.queueTracks.ifEmpty { state.tracks }
        if (queue.isEmpty()) {
            _uiState.update { it.copy(statusBanner = "NO TRACKS LOADED // IMPORT OR SCAN AUDIO") }
            return
        }

        val controller = activeControllerOrNull()
        if (controller == null) {
            WalkmanSfxEngine.playEngage()
            pendingPlayOnConnect = true
            pendingPlayTrackId = state.currentTrackId ?: queue.first().id
            connectMediaSession(forceReconnect = true)
            return
        }

        val activelyPlaying = controller.isPlaying ||
            (controller.playWhenReady && controller.playbackState == Player.STATE_BUFFERING)
        if (activelyPlaying) {
            WalkmanSfxEngine.stopRelease()
            controller.pause()
            return
        }

        WalkmanSfxEngine.playEngage()
        AudioEngineBus.sleepFadeGain = 1.0f
        AudioEngineBus.crossfadeGain = 1.0f
        applyPlaybackParameters(AudioEngineBus.currentConfigSnapshot)

        val desiredTrackId = state.currentTrackId ?: queue.first().id
        val needsResync = controller.mediaItemCount == 0 ||
            controller.playerError != null ||
            controller.currentMediaItem?.mediaId != desiredTrackId

        if (needsResync) {
            queueWindow.syncWindow(
                controller = controller,
                tracks = queue,
                startTrackId = desiredTrackId,
                autoPlay = true,
                startPositionMs = _playbackPositionMs.value,
                forceReset = true
            )
            return
        }

        when (controller.playbackState) {
            Player.STATE_ENDED -> {
                controller.seekTo(0L)
                _playbackPositionMs.value = 0L
                controller.play()
            }
            Player.STATE_IDLE -> {
                controller.prepare()
                controller.play()
            }
            else -> {
                controller.play()
            }
        }
    }

    fun skipNext() {
        val state = _uiState.value
        val queue = state.queueTracks.ifEmpty { state.tracks }
        if (queue.isEmpty()) return
        WalkmanSfxEngine.skipNext()
        val controller = activeControllerOrNull()
        if (controller == null) {
            pendingPlayOnConnect = true
            pendingSkipDelta = 1
            connectMediaSession(forceReconnect = true)
            return
        }
        if (controller.mediaItemCount == 0) {
            val curIdx = queue.indexOfFirst { it.id == state.currentTrackId }
            val nextTrack = queue[(curIdx + 1) % queue.size]
            _uiState.update {
                it.copy(
                    trackChangeDirection = 1,
                    currentTrackId = nextTrack.id,
                    currentTrack = nextTrack,
                    durationMs = nextTrack.durationMs,
                    loopPointAMs = null,
                    loopPointBMs = null
                )
            }
            _playbackPositionMs.value = 0L
            queueWindow.syncWindow(controller, queue, nextTrack.id, autoPlay = true, forceReset = true)
            return
        }
        // Optimistic zero-latency UI update using Media3's live Timeline (accurate even with Shuffle ON)
        val targetIndex = if (controller.hasNextMediaItem()) controller.nextMediaItemIndex else 0
        val optimisticTrack = if (targetIndex in 0 until controller.mediaItemCount) {
            val nextId = controller.getMediaItemAt(targetIndex).mediaId
            state.tracks.firstOrNull { it.id == nextId }
        } else null

        _uiState.update { cur ->
            if (optimisticTrack != null) {
                cur.copy(
                    trackChangeDirection = 1,
                    currentTrackId = optimisticTrack.id,
                    currentTrack = optimisticTrack,
                    durationMs = optimisticTrack.durationMs,
                    loopPointAMs = null,
                    loopPointBMs = null
                )
            } else {
                cur.copy(trackChangeDirection = 1)
            }
        }
        if (optimisticTrack != null) {
            _playbackPositionMs.value = 0L
        }

        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        } else {
            controller.seekToDefaultPosition(0)
        }
        AudioEngineBus.sleepFadeGain = 1.0f
        AudioEngineBus.crossfadeGain = 1.0f
        if (controller.playbackState == Player.STATE_IDLE) controller.prepare()
        controller.play()
    }

    fun skipPrevious() {
        val state = _uiState.value
        val queue = state.queueTracks.ifEmpty { state.tracks }
        if (queue.isEmpty()) return
        WalkmanSfxEngine.skipPrevious()
        val controller = activeControllerOrNull()
        if (controller == null) {
            pendingPlayOnConnect = true
            pendingSkipDelta = -1
            connectMediaSession(forceReconnect = true)
            return
        }
        if (controller.mediaItemCount == 0) {
            val curIdx = queue.indexOfFirst { it.id == state.currentTrackId }.coerceAtLeast(0)
            val prevTrack = queue[(curIdx - 1 + queue.size) % queue.size]
            _uiState.update {
                it.copy(
                    trackChangeDirection = -1,
                    currentTrackId = prevTrack.id,
                    currentTrack = prevTrack,
                    durationMs = prevTrack.durationMs,
                    loopPointAMs = null,
                    loopPointBMs = null
                )
            }
            _playbackPositionMs.value = 0L
            queueWindow.syncWindow(controller, queue, prevTrack.id, autoPlay = true, forceReset = true)
            return
        }
        if (controller.currentPosition > 3500L) {
            _uiState.update { it.copy(trackChangeDirection = -1) }
            _playbackPositionMs.value = 0L
            controller.seekTo(0L)
        } else {
            val targetIndex = if (controller.hasPreviousMediaItem()) {
                controller.previousMediaItemIndex
            } else {
                controller.mediaItemCount - 1
            }
            val optimisticTrack = if (targetIndex in 0 until controller.mediaItemCount) {
                val prevId = controller.getMediaItemAt(targetIndex).mediaId
                state.tracks.firstOrNull { it.id == prevId }
            } else null

            _uiState.update { cur ->
                if (optimisticTrack != null) {
                    cur.copy(
                        trackChangeDirection = -1,
                        currentTrackId = optimisticTrack.id,
                        currentTrack = optimisticTrack,
                        durationMs = optimisticTrack.durationMs,
                        loopPointAMs = null,
                        loopPointBMs = null
                    )
                } else {
                    cur.copy(trackChangeDirection = -1)
                }
            }
            if (optimisticTrack != null) {
                _playbackPositionMs.value = 0L
            }

            if (controller.hasPreviousMediaItem()) {
                controller.seekToPreviousMediaItem()
            } else {
                controller.seekToDefaultPosition(controller.mediaItemCount - 1)
            }
        }
        AudioEngineBus.sleepFadeGain = 1.0f
        AudioEngineBus.crossfadeGain = 1.0f
        if (controller.playbackState == Player.STATE_IDLE) controller.prepare()
        controller.play()
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        _playbackPositionMs.value = clamped
        val controller = activeControllerOrNull() ?: return
        if (controller.mediaItemCount > 0) {
            controller.seekTo(clamped)
        }
    }

    fun seekBySeconds(deltaSeconds: Int) {
        val controller = activeControllerOrNull() ?: return
        val duration = controller.duration.takeIf { it > 0L } ?: _uiState.value.durationMs
        val target = (controller.currentPosition + deltaSeconds * 1000L)
            .coerceIn(0L, duration.coerceAtLeast(0L))
        controller.seekTo(target)
        _playbackPositionMs.value = target
    }

    fun toggleShuffle() {
        WalkmanSfxEngine.switchClick()
        applyBalancedShuffleState(enabled = !_uiState.value.shuffleEnabled, persistToPrefs = true)
    }

    fun reshuffleQueue() {
        WalkmanSfxEngine.switchClick()
        applyBalancedShuffleState(enabled = true, persistToPrefs = true)
    }

    /**
     * Applies Walkman's fixed, non-repeating balanced shuffle (Fisher-Yates + Martin Fiedler
     * artist-spread + recency cooldown + multi-attribute diversity pass) to the active queue while
     * keeping Media3's native random shuffle OFF.
     * Turning shuffle OFF restores the exact original linear queue order seamlessly.
     */
    private fun applyBalancedShuffleState(enabled: Boolean, persistToPrefs: Boolean) {
        val state = _uiState.value
        val activeId = state.currentTrackId
        val ctrl = activeControllerOrNull()
        val wasPlaying = ctrl?.isPlaying == true
        val currentPosMs = ctrl?.currentPosition?.coerceAtLeast(0L) ?: _playbackPositionMs.value

        AudioEngineBus.shuffleEnabled = enabled
        ctrl?.shuffleModeEnabled = false

        val nextQueue: List<AudioTrack> = if (enabled) {
            val baseQueue = state.queueTracks.ifEmpty { state.tracks }
            if (unshuffledQueueTrackIds.isEmpty()) {
                unshuffledQueueTrackIds = baseQueue.map { it.id }
            }
            WalkmanShuffleEngine.generateBalancedShuffle(
                tracks = baseQueue,
                anchorTrackId = activeId,
                recentTrackIds = currentRecentShuffleCooldownSet()
            )
        } else {
            val linearIds = unshuffledQueueTrackIds.ifEmpty { state.tracks.map { it.id } }
            val restored = resolveQueueTracks(state.tracks, linearIds)
            if (restored.isNotEmpty()) restored else state.tracks
        }

        val nextIds = nextQueue.map { it.id }
        _uiState.update {
            it.copy(
                shuffleEnabled = enabled,
                queueTrackIds = nextIds,
                queueTracks = nextQueue,
                statusBanner = if (enabled) {
                    "BALANCED SHUFFLE // ${nextQueue.size} TRACKS LOCKED"
                } else {
                    "LINEAR QUEUE RESTORED"
                }
            )
        }

        if (ctrl != null && nextQueue.isNotEmpty()) {
            queueWindow.syncWindow(
                controller = ctrl,
                tracks = nextQueue,
                startTrackId = activeId ?: nextQueue.first().id,
                autoPlay = wasPlaying,
                startPositionMs = currentPosMs,
                forceReset = true
            )
        }

        AudioEngineBus.notifyServiceSettingsChanged()
        syncAllWidgetsAndTile(getApplication(), _uiState.value.currentTrack, _uiState.value.isPlaying)
        if (persistToPrefs) {
            safeScope.launch { prefs.saveShuffleEnabled(enabled) }
        }
    }

    fun cycleRepeatMode() {
        WalkmanSfxEngine.switchClick()
        val cur = activeControllerOrNull()?.repeatMode ?: _uiState.value.repeatMode
        val next = when (cur) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        _uiState.update { it.copy(repeatMode = next) }
        activeControllerOrNull()?.repeatMode = next
        syncAllWidgetsAndTile(getApplication(), _uiState.value.currentTrack, _uiState.value.isPlaying)
        safeScope.launch { prefs.saveRepeatMode(next) }
    }

    fun toggleFavorite(trackId: String) {
        safeScope.launch {
            prefs.toggleFavorite(trackId)
            val latestFavs = runCatching { prefs.favoriteIdsFlow.first() }.getOrDefault(emptySet())
            AudioEngineBus.cachedFavoriteIds = latestFavs
            var updatedCurrentTrack: AudioTrack? = null
            _uiState.update { state ->
                val updatedTracks = state.tracks.map { t ->
                    if (t.id == trackId) t.copy(isFavorite = t.id in latestFavs) else t
                }
                val cur = updatedTracks.firstOrNull { it.id == state.currentTrackId }
                    ?: updatedTracks.firstOrNull()
                updatedCurrentTrack = cur
                state.copy(
                    tracks = updatedTracks,
                    queueTracks = resolveQueueTracks(updatedTracks, state.queueTrackIds),
                    currentTrack = cur
                )
            }
            if (updatedCurrentTrack?.id == trackId) {
                syncAllWidgetsAndTile(getApplication(), updatedCurrentTrack, _uiState.value.isPlaying)
            }
        }
    }

    // --- Local SAF Import (Audio + CUE Chapters + Sibling LRC) ---

    fun importAudioFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        safeScope.launch {
            val context = getApplication<Application>()
            _uiState.update { it.copy(isScanning = true, statusBanner = "INSPECTING FLAC / AUDIO HEADERS...") }

            uris.forEach { uri ->
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Throwable) {
                }
            }

            val scanned = LocalLibraryScanner.importAudioUris(context, uris)
            if (scanned.isNotEmpty()) {
                prefs.addImportedUris(scanned.map { it.uri })
                val favorites = prefs.favoriteIdsFlow.first()
                val updatedList = (scanned + _uiState.value.tracks)
                    .distinctBy { if (it.isCueChapter) it.id else it.uri }
                    .map { it.copy(isFavorite = it.id in favorites) }

                val firstNew = scanned.first()
                val newQueueIds = updatedList.map { t -> t.id }
                _uiState.update {
                    it.copy(
                        tracks = updatedList,
                        queueTrackIds = newQueueIds,
                        queueTracks = updatedList,
                        isScanning = false,
                        statusBanner = "IMPORTED ${scanned.size} TRACK(S) // READY"
                    )
                }
                safeScope.launch(Dispatchers.IO) {
                    libraryRepository.saveCachedTracks(updatedList)
                }
                selectAndPlayTrack(firstNew)
            } else {
                _uiState.update {
                    it.copy(isScanning = false, statusBanner = "NO COMPATIBLE AUDIO DETECTED")
                }
            }
        }
    }

    fun importAudioFolder(treeUri: Uri) {
        safeScope.launch {
            val context = getApplication<Application>()
            _uiState.update { it.copy(isScanning = true, statusBanner = "SCANNING FOLDER (FLAC / CUE / LRC)...") }

            try {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Throwable) {
            }

            val scanned = LocalLibraryScanner.scanFolderTree(context, treeUri)
            if (scanned.isNotEmpty()) {
                prefs.addImportedUris(scanned.filterNot { it.isCueChapter }.map { it.uri })
                val favorites = prefs.favoriteIdsFlow.first()
                val updatedList = (scanned + _uiState.value.tracks)
                    .distinctBy { if (it.isCueChapter) it.id else it.uri }
                    .map { it.copy(isFavorite = it.id in favorites) }

                val cueCount = scanned.count { it.isCueChapter }
                val banner = if (cueCount > 0) {
                    "INDEXED ${scanned.size} TRACKS ($cueCount CUE CHAPTERS)"
                } else {
                    "INDEXED ${scanned.size} AUDIO FILES FROM FOLDER"
                }

                val nextCurrentId = _uiState.value.currentTrackId ?: updatedList.firstOrNull()?.id
                _uiState.update {
                    it.copy(
                        tracks = updatedList,
                        queueTrackIds = updatedList.map { t -> t.id },
                        queueTracks = updatedList,
                        currentTrackId = nextCurrentId,
                        currentTrack = updatedList.firstOrNull { t -> t.id == nextCurrentId },
                        isScanning = false,
                        statusBanner = banner
                    )
                }
                if (!_uiState.value.isPlaying) {
                    queueWindow.syncWindow(mediaController, updatedList, nextCurrentId, autoPlay = false)
                }
            } else {
                _uiState.update {
                    it.copy(isScanning = false, statusBanner = "NO AUDIO FILES FOUND IN SELECTED FOLDER")
                }
            }
        }
    }

    fun removeImportedTrack(track: AudioTrack) {
        finalizeDeletedTracks(listOf(track), failedCount = 0)
    }

    fun finalizeDeletedTracks(deletedTracks: List<AudioTrack>, failedCount: Int = 0) {
        if (deletedTracks.isEmpty()) {
            if (failedCount > 0) {
                _uiState.update { it.copy(statusBanner = "DELETE FAILED ($failedCount FILE(S))") }
            }
            return
        }
        safeScope.launch {
            val stateBefore = _uiState.value
            val deletedIds = deletedTracks.mapTo(HashSet(deletedTracks.size)) { it.id }
            val activeDeleted = stateBefore.currentTrackId in deletedIds
            val ctrl = activeControllerOrNull()
            val wasPlaying = ctrl?.isPlaying == true || stateBefore.isPlaying

            try {
                com.example.data.WalkmanAutoBackup.saveSnapshot(
                    getApplication(),
                    buildCurrentBackupPayload(),
                    "before_delete"
                )
            } catch (_: Throwable) {
            }
            try {
                com.example.data.WalkmanAutoBackup.saveSnapshot(
                    getApplication(),
                    buildCurrentBackupPayload(),
                    "before_delete"
                )
            } catch (_: Throwable) {
            }
            unshuffledQueueTrackIds = unshuffledQueueTrackIds.filterNot { it in deletedIds }
            val result = deletionCoordinator.purgeDeletedTracks(stateBefore, deletedTracks)
            val resolvedQueue = resolveQueueTracks(result.remainingTracks, result.remainingQueueIds)
            val nextTrack = result.remainingTracks.firstOrNull { it.id == result.nextCurrentTrackId }

            _uiState.update {
                it.copy(
                    tracks = result.remainingTracks,
                    queueTrackIds = result.remainingQueueIds,
                    queueTracks = resolvedQueue,
                    playlists = result.remainingPlaylists,
                    bookmarks = result.remainingBookmarks,
                    tagOverrides = result.remainingTagOverrides,
                    currentTrackId = result.nextCurrentTrackId,
                    currentTrack = nextTrack,
                    durationMs = nextTrack?.durationMs ?: 0L,
                    isPlaying = if (resolvedQueue.isEmpty()) false else it.isPlaying,
                    statusBanner = if (deletedTracks.size == 1) {
                        "DELETED // ${deletedTracks.first().title.uppercase()}"
                    } else {
                        "DELETED ${deletedTracks.size} TRACKS"
                    }
                )
            }

            deletionCoordinator.syncControllerAfterDeletion(
                controller = ctrl,
                resolvedQueue = resolvedQueue,
                nextTrackId = result.nextCurrentTrackId,
                wasPlaying = wasPlaying,
                activeTrackDeleted = activeDeleted
            )
            if (activeDeleted && nextTrack != null) {
                refreshActiveTrackAssets(nextTrack)
            }
            syncAllWidgetsAndTile(
                context = getApplication(),
                track = nextTrack,
                isPlaying = wasPlaying && nextTrack != null
            )
        }
    }

    // --- 32-Bit Float DSP Controls (instant audio update, debounced disk I/O) ---

    fun togglePureDirect() {
        WalkmanSfxEngine.switchClick()
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(pureDirectBypass = !it.pureDirectBypass)
        }
    }

    fun toggleEqEnabled() {
        WalkmanSfxEngine.switchClick()
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(eqEnabled = !it.eqEnabled)
        }
    }

    fun toggleReplayGain() {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(replayGainEnabled = !it.replayGainEnabled)
        }
    }

    fun updateReplayGainTarget(db: Float) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) {
            it.copy(replayGainTargetDb = db.coerceIn(-20f, -8f))
        }
    }

    fun toggleAutoDeviceProfiles() {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(autoDeviceProfiles = !it.autoDeviceProfiles)
        }
    }

    fun selectPreset(preset: EqPreset) {
        WalkmanSfxEngine.switchClick()
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(
                pureDirectBypass = false,
                eqEnabled = true,
                eqPresetId = preset.id,
                bandGainsDb = preset.bandsDb,
                preampDb = preset.preampDb,
                stereoWidth = preset.stereoWidth,
                tapeWarmth = preset.tapeWarmth
            )
        }
    }

    fun updateEqBand(index: Int, gainDb: Float) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) { config ->
            val updated = config.bandGainsDb.toMutableList()
            if (index in updated.indices) {
                updated[index] = gainDb.coerceIn(-12f, 12f)
            }
            config.copy(
                eqPresetId = "custom",
                bandGainsDb = updated
            )
        }
    }

    fun updatePreamp(db: Float) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) {
            it.copy(preampDb = db.coerceIn(-12f, 6f))
        }
    }

    fun updateStereoWidth(width: Float) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) {
            it.copy(stereoWidth = width.coerceIn(0f, 1.8f))
        }
    }

    fun updateTapeWarmth(warmth: Float) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) {
            it.copy(tapeWarmth = warmth.coerceIn(0f, 1f))
        }
    }

    fun updateSubBassExciter(amount: Float) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) {
            it.copy(subBassExciter = amount.coerceIn(0f, 1f))
        }
    }

    fun updateSideHighShelfDb(db: Float) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) {
            it.copy(sideHighShelfDb = db.coerceIn(-6f, 6f))
        }
    }

    fun updateCrossfeed(amount: Float) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) {
            it.copy(crossfeedAmount = amount.coerceIn(0f, 1f))
        }
    }

    fun toggleSoftClipLimiter() {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(softClipLimiter = !it.softClipLimiter)
        }
    }

    fun toggleNightModeDrc() {
        WalkmanSfxEngine.switchClick()
        val updated = dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(nightModeDrc = !it.nightModeDrc)
        }
        _uiState.update {
            it.copy(
                statusBanner = if (updated.nightModeDrc) {
                    "NIGHT MODE DRC // QUIET DETAIL BOOSTED"
                } else {
                    "NIGHT MODE DRC // OFF"
                }
            )
        }
    }

    fun saveCustomEqPreset(rawName: String) {
        val cleanName = rawName.trim().uppercase().take(22)
        if (cleanName.isBlank()) return
        val cfg = AudioEngineBus.currentConfigSnapshot
        val id = "user_${UUID.randomUUID().toString().take(8)}"
        val newPreset = EqPreset(
            id = id,
            name = cleanName,
            tag = "USR",
            bandsDb = cfg.bandGainsDb.toList(),
            preampDb = cfg.preampDb,
            stereoWidth = cfg.stereoWidth,
            tapeWarmth = cfg.tapeWarmth,
            isCustom = true
        )
        val nextList = (_uiState.value.customEqPresets.filterNot { it.name.equals(cleanName, ignoreCase = true) } + newPreset).takeLast(16)
        _uiState.update {
            it.copy(
                customEqPresets = nextList,
                statusBanner = "PRESET SAVED // $cleanName"
            )
        }
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(eqPresetId = id)
        }
        safeScope.launch { prefs.saveCustomEqPresets(nextList) }
    }

    fun deleteCustomEqPreset(presetId: String) {
        val nextList = _uiState.value.customEqPresets.filterNot { it.id == presetId }
        _uiState.update {
            it.copy(
                customEqPresets = nextList,
                statusBanner = "CUSTOM PRESET REMOVED"
            )
        }
        safeScope.launch { prefs.saveCustomEqPresets(nextList) }
    }

    fun buildAutoEqExportText(): String {
        return DspConfig.exportAutoEqText(AudioEngineBus.currentConfigSnapshot)
    }

    fun buildDspPresetJson(presetName: String = "Walkman DSP Preset"): String {
        return com.example.data.DspPresetCodec.encode(AudioEngineBus.currentConfigSnapshot, presetName)
    }

    fun updateSpeed(speed: Float) {
        val rounded = (kotlin.math.round(speed.coerceIn(0.25f, 2.50f) * 100f) / 100f)
        val snapped = if (kotlin.math.abs(rounded - 1.0f) < 0.005f) 1.0f else rounded
        val updated = dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) { current ->
            val isCustom = kotlin.math.abs(snapped - 1.0f) > 0.01f || kotlin.math.abs(current.playbackPitch - 1.0f) > 0.01f
            current.copy(playbackSpeed = snapped, chronosActive = isCustom)
        }
        applyPlaybackParameters(updated)
        val trackId = _uiState.value.currentTrackId
        if (!trackId.isNullOrBlank()) {
            val nextMap = AudioEngineBus.perTrackSpeedMap.toMutableMap()
            if (kotlin.math.abs(snapped - 1.0f) < 0.01f) {
                nextMap.remove(trackId)
                if (appliedPerTrackSpeedTrackId == trackId) appliedPerTrackSpeedTrackId = null
            } else {
                nextMap[trackId] = snapped
                appliedPerTrackSpeedTrackId = trackId
            }
            AudioEngineBus.perTrackSpeedMap = nextMap
            safeScope.launch { prefs.savePerTrackSpeedMap(nextMap) }
        }
    }

    fun updatePitch(pitch: Float) {
        val rounded = (kotlin.math.round(pitch.coerceIn(0.50f, 2.00f) * 100f) / 100f)
        val snapped = if (kotlin.math.abs(rounded - 1.0f) < 0.005f) 1.0f else rounded
        val updated = dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) { current ->
            val isCustom = kotlin.math.abs(current.playbackSpeed - 1.0f) > 0.01f || kotlin.math.abs(snapped - 1.0f) > 0.01f
            current.copy(playbackPitch = snapped, chronosActive = isCustom)
        }
        applyPlaybackParameters(updated)
    }

    fun resetPlaybackSpeed() {
        WalkmanSfxEngine.switchClick()
        val updated = dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) { current ->
            current.copy(playbackSpeed = 1.0f, playbackPitch = 1.0f, chronosActive = false)
        }
        applyPlaybackParameters(updated)
        val trackId = _uiState.value.currentTrackId
        if (!trackId.isNullOrBlank() && AudioEngineBus.perTrackSpeedMap.containsKey(trackId)) {
            val nextMap = AudioEngineBus.perTrackSpeedMap.toMutableMap().apply { remove(trackId) }
            AudioEngineBus.perTrackSpeedMap = nextMap
            appliedPerTrackSpeedTrackId = null
            safeScope.launch { prefs.savePerTrackSpeedMap(nextMap) }
        }
        _uiState.update { it.copy(statusBanner = "PLAYBACK SPEED // 1.00X NORMAL") }
    }

    fun saveDspSlot(slotId: String) {
        val normalized = if (slotId == "B") "B" else "A"
        val snap = AudioEngineBus.currentConfigSnapshot
        if (normalized == "A") {
            AudioEngineBus.publishDspSlots(snap, AudioEngineBus.dspSlotB.value, "A")
        } else {
            AudioEngineBus.publishDspSlots(AudioEngineBus.dspSlotA.value, snap, "B")
        }
        safeScope.launch { prefs.saveDspSlot(normalized, snap) }
        _uiState.update { it.copy(statusBanner = "DSP SLOT $normalized SAVED // ${snap.eqPresetId.uppercase()}") }
    }

    fun loadDspSlot(slotId: String) {
        val normalized = if (slotId == "B") "B" else "A"
        val target = if (normalized == "A") AudioEngineBus.dspSlotA.value else AudioEngineBus.dspSlotB.value
        if (target == null) return
        val updated = dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) { cur ->
            target.copy(
                playbackSpeed = cur.playbackSpeed,
                playbackPitch = cur.playbackPitch,
                chronosActive = cur.chronosActive,
                crossfadeSeconds = cur.crossfadeSeconds,
                skipSilenceEnabled = cur.skipSilenceEnabled,
                fineVolumeGain = cur.fineVolumeGain,
                autoDeviceProfiles = cur.autoDeviceProfiles
            )
        }
        AudioEngineBus.setActiveDspSlot(normalized)
        safeScope.launch { prefs.saveActiveDspSlot(normalized) }
        applyPlaybackParameters(updated)
        _uiState.update { it.copy(statusBanner = "DSP SLOT $normalized ACTIVE // ${target.eqPresetId.uppercase()}") }
    }

    fun clearDspSlot(slotId: String) {
        val normalized = if (slotId == "B") "B" else "A"
        val nextA = if (normalized == "A") null else AudioEngineBus.dspSlotA.value
        val nextB = if (normalized == "B") null else AudioEngineBus.dspSlotB.value
        val nextActive = if (AudioEngineBus.activeDspSlot.value == normalized) null else AudioEngineBus.activeDspSlot.value
        AudioEngineBus.publishDspSlots(nextA, nextB, nextActive)
        safeScope.launch { prefs.clearDspSlot(normalized) }
        _uiState.update { it.copy(statusBanner = "DSP SLOT $normalized CLEARED") }
    }

    fun setLyricFontScale(scale: Float) {
        val clamped = scale.coerceIn(0.85f, 1.45f)
        AudioEngineBus.setLyricFontScale(clamped)
        safeScope.launch { prefs.saveLyricFontScale(clamped) }
    }

    fun setLyricHighContrast(enabled: Boolean) {
        AudioEngineBus.setLyricHighContrast(enabled)
        safeScope.launch { prefs.saveLyricHighContrast(enabled) }
    }

    fun dismissStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun resetDspFlat() {
        val snapshotBefore = AudioEngineBus.currentConfigSnapshot
        lastResetDspSnapshot = snapshotBefore
        resetDspUndoJob?.cancel()
        _uiState.update { it.copy(resetDspUndoAvailable = true) }
        resetDspUndoJob = safeScope.launch {
            delay(5000L)
            lastResetDspSnapshot = null
            _uiState.update { it.copy(resetDspUndoAvailable = false) }
        }
        val reset = dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) { current ->
            DspConfig(
                pureDirectBypass = true,
                eqEnabled = true,
                eqPresetId = "flat",
                bandGainsDb = DspConfig.FLAT_BANDS,
                preampDb = 0f,
                stereoWidth = 1.0f,
                tapeWarmth = 0f,
                crossfeedAmount = 0f,
                softClipLimiter = true,
                replayGainEnabled = current.replayGainEnabled,
                replayGainTargetDb = current.replayGainTargetDb,
                autoDeviceProfiles = current.autoDeviceProfiles,
                playbackSpeed = 1.0f,
                playbackPitch = 1.0f,
                chronosActive = false,
                channelBalance = 0f,
                monoDownmix = false,
                bassMonoEnabled = false,
                midSideBalance = 0f,
                crossfadeSeconds = current.crossfadeSeconds,
                skipSilenceEnabled = current.skipSilenceEnabled,
                fineVolumeGain = 1.0f,
                parametricEnabled = false,
                autoEqProfileId = "none",
                parametricBands = DspConfig.DEFAULT_PARAMETRIC_BANDS
            )
        }
        applyPlaybackParameters(reset)
    }

    fun undoResetDspFlat() {
        val restore = lastResetDspSnapshot ?: return
        lastResetDspSnapshot = null
        resetDspUndoJob?.cancel()
        resetDspUndoJob = null
        val restored = dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            restore
        }
        applyPlaybackParameters(restored)
        _uiState.update { it.copy(resetDspUndoAvailable = false, statusBanner = "DSP RESTORED") }
    }

    // --- New Audiophile DSP, AutoEQ, Balance, Crossfade, Fine Volume & Haptics Controls ---

    fun updateChannelBalance(balance: Float) {
        val snapped = if (kotlin.math.abs(balance) < 0.04f) 0f else balance.coerceIn(-1f, 1f)
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) {
            it.copy(channelBalance = snapped)
        }
    }

    fun toggleMonoDownmix() {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(monoDownmix = !it.monoDownmix)
        }
    }

    fun updateReplayGainMode(mode: com.example.model.ReplayGainMode) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(replayGainMode = mode)
        }
    }

    fun toggleLoudnessContour() {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(loudnessContourEnabled = !it.loudnessContourEnabled)
        }
    }

    fun toggleSubSonicFilter() {
        WalkmanSfxEngine.switchClick()
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(subSonicFilterEnabled = !it.subSonicFilterEnabled)
        }
    }

    fun toggleBassMono() {
        WalkmanSfxEngine.switchClick()
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(bassMonoEnabled = !it.bassMonoEnabled)
        }
    }

    fun updateMidSideBalance(balance: Float) {
        val snapped = if (kotlin.math.abs(balance) < 0.04f) 0f else balance.coerceIn(-1f, 1f)
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) {
            it.copy(midSideBalance = snapped)
        }
    }

    fun bindCurrentPresetToCurrentTrack() {
        val track = _uiState.value.currentTrack ?: return
        val presetId = AudioEngineBus.currentConfigSnapshot.eqPresetId
        val existing = AudioEngineBus.perTrackPresetMap[track.id]
        val nextMap = if (existing == presetId) {
            AudioEngineBus.perTrackPresetMap - track.id
        } else {
            AudioEngineBus.perTrackPresetMap + (track.id to presetId)
        }
        AudioEngineBus.perTrackPresetMap = nextMap
        appliedPerTrackPresetTrackId = if (existing == presetId) null else track.id
        _uiState.update {
            it.copy(
                trackOverridesVersion = it.trackOverridesVersion + 1,
                statusBanner = if (existing == presetId) "PRESET UNBOUND" else "PRESET BOUND // ${presetId.uppercase()}"
            )
        }
        safeScope.launch { prefs.savePerTrackPresetMap(nextMap) }
    }

    fun bindCurrentPresetToCurrentAlbum() {
        val track = _uiState.value.currentTrack ?: return
        val albumKey = track.album.trim().lowercase()
        if (albumKey.isEmpty()) return
        val presetId = AudioEngineBus.currentConfigSnapshot.eqPresetId
        val existing = AudioEngineBus.perAlbumPresetMap[albumKey]
        val nextMap = if (existing == presetId) {
            AudioEngineBus.perAlbumPresetMap - albumKey
        } else {
            AudioEngineBus.perAlbumPresetMap + (albumKey to presetId)
        }
        AudioEngineBus.perAlbumPresetMap = nextMap
        _uiState.update {
            it.copy(
                trackOverridesVersion = it.trackOverridesVersion + 1,
                statusBanner = if (existing == presetId) {
                    "ALBUM PRESET UNBOUND"
                } else {
                    "ALBUM BOUND // ${presetId.uppercase()}"
                }
            )
        }
        safeScope.launch { prefs.savePerAlbumPresetMap(nextMap) }
    }

    fun removeTrackOverrideItem(item: com.example.ui.components.TrackOverrideSummaryItem) {
        when (item.kind) {
            com.example.ui.components.TrackOverrideSummaryItem.Kind.SPEED -> {
                val nextMap = AudioEngineBus.perTrackSpeedMap - item.key
                AudioEngineBus.perTrackSpeedMap = nextMap
                if (appliedPerTrackSpeedTrackId == item.key) appliedPerTrackSpeedTrackId = null
                safeScope.launch { prefs.savePerTrackSpeedMap(nextMap) }
            }
            com.example.ui.components.TrackOverrideSummaryItem.Kind.TRACK_PRESET -> {
                val nextMap = AudioEngineBus.perTrackPresetMap - item.key
                AudioEngineBus.perTrackPresetMap = nextMap
                if (appliedPerTrackPresetTrackId == item.key) appliedPerTrackPresetTrackId = null
                safeScope.launch { prefs.savePerTrackPresetMap(nextMap) }
            }
            com.example.ui.components.TrackOverrideSummaryItem.Kind.ALBUM_PRESET -> {
                val nextMap = AudioEngineBus.perAlbumPresetMap - item.key
                AudioEngineBus.perAlbumPresetMap = nextMap
                safeScope.launch { prefs.savePerAlbumPresetMap(nextMap) }
            }
            com.example.ui.components.TrackOverrideSummaryItem.Kind.AB_LOOP -> {
                val nextMap = AudioEngineBus.savedAbLoops - item.key
                AudioEngineBus.savedAbLoops = nextMap
                if (_uiState.value.currentTrackId == item.key) {
                    _uiState.update { it.copy(loopPointAMs = null, loopPointBMs = null) }
                }
                safeScope.launch { prefs.saveSavedAbLoops(nextMap) }
            }
        }
        _uiState.update { it.copy(trackOverridesVersion = it.trackOverridesVersion + 1) }
    }

    fun clearAllTrackOverrides() {
        AudioEngineBus.perTrackSpeedMap = emptyMap()
        AudioEngineBus.perTrackPresetMap = emptyMap()
        AudioEngineBus.perAlbumPresetMap = emptyMap()
        AudioEngineBus.savedAbLoops = emptyMap()
        appliedPerTrackSpeedTrackId = null
        appliedPerTrackPresetTrackId = null
        preBindPresetSnapshot = null
        _uiState.update {
            it.copy(
                loopPointAMs = null,
                loopPointBMs = null,
                trackOverridesVersion = it.trackOverridesVersion + 1,
                statusBanner = "ALL TRACK OVERRIDES CLEARED"
            )
        }
        safeScope.launch {
            prefs.savePerTrackSpeedMap(emptyMap())
            prefs.savePerTrackPresetMap(emptyMap())
            prefs.savePerAlbumPresetMap(emptyMap())
            prefs.saveSavedAbLoops(emptyMap())
        }
    }

    fun updateDeEsserAmount(amount: Float) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) {
            it.copy(deEsserAmount = amount.coerceIn(0f, 1f))
        }
    }

    fun startSmartRadioFromTrack(seedTrack: AudioTrack) {
        val state = _uiState.value
        val radioQueue = com.example.data.SmartPlaylistEngine.generateRadioQueue(
            seed = seedTrack,
            library = state.tracks,
            playStats = state.playStats,
            maxItems = 60
        )
        val radioIds = radioQueue.map { it.id }
        _uiState.update {
            it.copy(
                queueTrackIds = radioIds,
                queueTracks = radioQueue,
                currentTrackId = seedTrack.id,
                currentTrack = seedTrack,
                durationMs = seedTrack.durationMs,
                statusBanner = "SMART RADIO // ${seedTrack.title.uppercase()} (${radioQueue.size} TRK)"
            )
        }
        AudioEngineBus.isSequentialSameAlbum = false
        val albumKey = "${seedTrack.albumArtist.ifBlank { seedTrack.artist }}::${seedTrack.album}".lowercase(java.util.Locale.ROOT)
        AudioEngineBus.activeTrackAlbumReplayGainDb = AudioEngineBus.albumReplayGainMap[albumKey]
        selectAndPlayTrack(seedTrack)
    }

    fun updateCrossfadeSeconds(seconds: Int) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(crossfadeSeconds = seconds.coerceIn(0, 10))
        }
    }

    fun toggleSkipSilence() {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(skipSilenceEnabled = !it.skipSilenceEnabled)
        }
    }

    fun updateFineVolume(gain: Float) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) {
            it.copy(fineVolumeGain = gain.coerceIn(0.05f, 1.0f))
        }
    }

    fun stepFineVolume(delta: Float) {
        val cur = AudioEngineBus.currentConfigSnapshot.fineVolumeGain
        updateFineVolume((cur + delta).coerceIn(0.05f, 1.0f))
    }

    fun toggleParametricEq() {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
            it.copy(parametricEnabled = !it.parametricEnabled)
        }
    }

    fun selectAutoEqProfile(profile: AutoEqProfile) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) { current ->
            val enable = profile.id != "none"
            current.copy(
                pureDirectBypass = false,
                parametricEnabled = enable,
                autoEqProfileId = profile.id,
                parametricBands = profile.bands,
                preampDb = if (enable) profile.preampDb else current.preampDb
            )
        }
        _uiState.update { it.copy(statusBanner = "AUTOEQ // ${profile.name}") }
    }

    fun updateParametricBand(index: Int, updatedBand: ParametricBand) {
        dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute) { current ->
            val list = current.parametricBands.toMutableList()
            if (index in list.indices) {
                list[index] = updatedBand.copy(
                    freqHz = updatedBand.freqHz.coerceIn(20f, 18000f),
                    gainDb = updatedBand.gainDb.coerceIn(-12f, 12f),
                    q = updatedBand.q.coerceIn(0.3f, 8.0f)
                )
            }
            current.copy(
                parametricEnabled = true,
                autoEqProfileId = "custom",
                parametricBands = list
            )
        }
    }

    fun importAutoEqFile(uri: Uri) {
        safeScope.launch {
            val context = getApplication<Application>()
            val raw = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
            if (raw.isNullOrBlank()) {
                _uiState.update { it.copy(statusBanner = "PRESET / AUTOEQ IMPORT FAILED") }
                return@launch
            }
            val decodedJson = com.example.data.DspPresetCodec.decode(raw, AudioEngineBus.currentConfigSnapshot)
            if (decodedJson != null) {
                AudioEngineBus.clearParametricAudition()
                dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) {
                    decodedJson.config
                }
                _uiState.update { it.copy(statusBanner = "DSP PRESET IMPORTED // ${decodedJson.name.uppercase()}") }
                return@launch
            }
            val (parsedPreamp, parsedBands) = DspConfig.parseAutoEqText(raw)
            AudioEngineBus.clearParametricAudition()
            dspManager.updateAndPersistDebounced(_uiState.value.activeOutputRoute, immediateDiskSave = true) { current ->
                current.copy(
                    pureDirectBypass = false,
                    parametricEnabled = true,
                    autoEqProfileId = "imported",
                    parametricBands = parsedBands,
                    preampDb = parsedPreamp ?: current.preampDb
                )
            }
            _uiState.update { it.copy(statusBanner = "AUTOEQ PROFILE IMPORTED (5 BANDS)") }
        }
    }

    fun toggleHaptics() {
        val nextStrength = if (_uiState.value.hapticsEnabled) {
            com.example.ui.components.HapticStrength.OFF
        } else {
            com.example.ui.components.HapticStrength.MEDIUM
        }
        setHapticStrength(nextStrength)
    }

    // --- A-B Loop & Timestamped Bookmarks ---

    fun setLoopPointA() {
        val pos = _playbackPositionMs.value
        _uiState.update { state ->
            val nextB = state.loopPointBMs?.takeIf { it > pos + 300L }
            state.copy(loopPointAMs = pos, loopPointBMs = nextB)
        }
        persistCurrentAbLoop()
    }

    fun setLoopPointB() {
        val pos = _playbackPositionMs.value
        _uiState.update { state ->
            val currentA = state.loopPointAMs ?: 0L
            if (pos > currentA + 300L) {
                state.copy(loopPointAMs = currentA, loopPointBMs = pos)
            } else {
                state.copy(statusBanner = "SET POINT B AFTER POINT A")
            }
        }
        persistCurrentAbLoop()
    }

    fun clearAbLoop() {
        _uiState.update { it.copy(loopPointAMs = null, loopPointBMs = null) }
        persistCurrentAbLoop()
    }

    private fun persistCurrentAbLoop() {
        val state = _uiState.value
        val trackId = state.currentTrackId ?: return
        val a = state.loopPointAMs
        val b = state.loopPointBMs
        val nextMap = if (a != null && b != null && b > a + 300L) {
            AudioEngineBus.savedAbLoops + (trackId to (a to b))
        } else {
            AudioEngineBus.savedAbLoops - trackId
        }
        if (nextMap != AudioEngineBus.savedAbLoops) {
            AudioEngineBus.savedAbLoops = nextMap
            safeScope.launch { prefs.saveSavedAbLoops(nextMap) }
        }
    }

    fun saveCurrentAbLoopAsBookmark() {
        val state = _uiState.value
        val track = state.currentTrack ?: return
        val a = state.loopPointAMs ?: return
        val b = state.loopPointBMs ?: return
        if (b <= a + 300L) return
        val label = "LOOP ${com.example.ui.components.formatTimecode(a)}–${com.example.ui.components.formatTimecode(b)}"
        val bm = TrackBookmark(
            id = UUID.randomUUID().toString(),
            trackId = track.id,
            positionMs = a,
            label = label
        )
        val updated = (state.bookmarks + bm).sortedBy { it.positionMs }
        _uiState.update { it.copy(bookmarks = updated, statusBanner = "LOOP BOOKMARKED // $label") }
        safeScope.launch(Dispatchers.IO) { libraryRepository.upsertBookmark(bm) }
    }

    /**
     * One-tap A-B loop state machine directly from the Deck waveform:
     * Tap 1 (none) -> Mark A; Tap 2 (A set) -> Mark B & start looping; Tap 3 (A-B active) -> Clear.
     */
    fun cycleAbLoopAtCurrentPosition() {
        WalkmanSfxEngine.switchClick()
        val state = _uiState.value
        when {
            state.loopPointAMs == null -> {
                setLoopPointA()
                _uiState.update { it.copy(statusBanner = "A-B LOOP // POINT A LOCKED") }
            }
            state.loopPointBMs == null -> {
                val pos = _playbackPositionMs.value
                if (pos > state.loopPointAMs + 300L) {
                    setLoopPointB()
                    _uiState.update { it.copy(statusBanner = "A-B LOOP // ACTIVE") }
                } else {
                    clearAbLoop()
                    _uiState.update { it.copy(statusBanner = "A-B LOOP CLEARED") }
                }
            }
            else -> {
                clearAbLoop()
                _uiState.update { it.copy(statusBanner = "A-B LOOP CLEARED") }
            }
        }
    }

    fun addBookmarkAtCurrentPosition(customLabel: String? = null) {
        val track = _uiState.value.currentTrack ?: return
        val pos = _playbackPositionMs.value
        val existingCount = _uiState.value.bookmarks.count { it.trackId == track.id }
        val label = customLabel?.trim()?.takeIf { it.isNotBlank() } ?: "MARK #${existingCount + 1}"
        val bm = TrackBookmark(
            id = UUID.randomUUID().toString(),
            trackId = track.id,
            positionMs = pos,
            label = label
        )
        val updated = (_uiState.value.bookmarks + bm).sortedBy { it.positionMs }
        _uiState.update { it.copy(bookmarks = updated, statusBanner = "BOOKMARK SAVED // $label") }
        safeScope.launch(Dispatchers.IO) { libraryRepository.upsertBookmark(bm) }
    }

    fun deleteBookmark(bookmarkId: String) {
        val updated = _uiState.value.bookmarks.filterNot { it.id == bookmarkId }
        _uiState.update { it.copy(bookmarks = updated) }
        safeScope.launch(Dispatchers.IO) { libraryRepository.deleteBookmark(bookmarkId) }
    }

    // --- Tag & Cover Editor (Persistent Local Cover Storage + Instant MediaSession Sync) ---

    fun saveTagOverride(
        trackId: String,
        title: String,
        artist: String,
        album: String,
        customArtworkUri: String?,
        clearCover: Boolean = false,
        albumArtist: String = "",
        genre: String = "",
        year: String = "",
        trackNumber: String = "",
        composer: String = "",
        comment: String = ""
    ) {
        val context = getApplication<Application>()
        safeScope.launch {
            val override = withContext(Dispatchers.IO) {
                metadataCoordinator.buildSingleOverride(
                    trackId = trackId,
                    title = title,
                    artist = artist,
                    album = album,
                    customArtworkUri = customArtworkUri,
                    existingCoverUri = _uiState.value.tagOverrides[trackId]?.customArtworkUri,
                    clearCover = clearCover,
                    albumArtist = albumArtist,
                    genre = genre,
                    year = year,
                    trackNumber = trackNumber,
                    composer = composer,
                    comment = comment
                ).also { metadataCoordinator.saveSingleOverride(it) }
            }
            val nextOverrides = _uiState.value.tagOverrides + (trackId to override)

            var updatedTargetTrack: AudioTrack? = null
            _uiState.update { state ->
                val updatedTracks = state.tracks.map { t ->
                    if (t.id == trackId) {
                        applyTagOverride(t, override).also { updatedTargetTrack = it }
                    } else t
                }
                val updatedQueue = resolveQueueTracks(updatedTracks, state.queueTrackIds)
                val updatedCurrent = updatedTracks.firstOrNull { it.id == state.currentTrackId }
                state.copy(
                    tracks = updatedTracks,
                    queueTracks = updatedQueue,
                    currentTrack = updatedCurrent,
                    tagOverrides = nextOverrides,
                    statusBanner = "TAGS UPDATED // ${override.title.uppercase()}"
                )
            }

            val finalTrack = updatedTargetTrack
            if (finalTrack != null) {
                queueWindow.updateTrackMetadataInWindow(activeControllerOrNull(), finalTrack)
                if (_uiState.value.currentTrackId == trackId) {
                    refreshActiveTrackAssets(finalTrack)
                    syncAllWidgetsAndTile(context, finalTrack, _uiState.value.isPlaying)
                }
                withContext(Dispatchers.IO) { libraryRepository.patchCachedTrack(finalTrack) }
            }
        }
    }

    fun publishTagWriteStatus(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    fun applyBatchTagOverride(
        tracks: List<AudioTrack>,
        artist: String?,
        album: String?,
        genre: String?,
        year: String?,
        customArtworkUri: String?
    ) {
        if (tracks.isEmpty()) return
        val context = getApplication<Application>()
        safeScope.launch {
            val newOverrides = metadataCoordinator.applyBatchOverrides(
                tracks = tracks,
                existingOverrides = _uiState.value.tagOverrides,
                artist = artist,
                album = album,
                genre = genre,
                year = year,
                customArtworkUri = customArtworkUri
            )
            val targetIds = tracks.mapTo(HashSet(tracks.size)) { it.id }

            _uiState.update { state ->
                val updatedTracks = state.tracks.map { t ->
                    if (t.id in targetIds) applyTagOverride(t, newOverrides[t.id]) else t
                }
                val updatedQueue = resolveQueueTracks(updatedTracks, state.queueTrackIds)
                val updatedCurrent = updatedTracks.firstOrNull { it.id == state.currentTrackId }
                state.copy(
                    tracks = updatedTracks,
                    queueTracks = updatedQueue,
                    currentTrack = updatedCurrent,
                    tagOverrides = newOverrides,
                    statusBanner = "BATCH TAGS APPLIED // ${tracks.size} TRACKS"
                )
            }

            val updatedCurrent = _uiState.value.currentTrack
            if (updatedCurrent != null && updatedCurrent.id in targetIds) {
                queueWindow.updateTrackMetadataInWindow(activeControllerOrNull(), updatedCurrent)
                refreshActiveTrackAssets(updatedCurrent)
                syncAllWidgetsAndTile(context, updatedCurrent, _uiState.value.isPlaying)
            }

            val tracksSnapshot = _uiState.value.tracks
            if (tracksSnapshot.isNotEmpty()) {
                withContext(Dispatchers.IO) { libraryRepository.saveCachedTracks(tracksSnapshot) }
            }
        }
    }

    fun resetTagOverride(trackId: String) {
        safeScope.launch {
            metadataCoordinator.resetOverride(trackId)
            _uiState.update {
                it.copy(
                    tagOverrides = it.tagOverrides - trackId,
                    statusBanner = "TAGS RESET TO ORIGINAL"
                )
            }
            refreshDeviceLibrary(silentBackground = true)
        }
    }

    suspend fun searchLibraryFts(query: String): List<AudioTrack> =
        withContext(Dispatchers.IO) { libraryRepository.searchCachedTracksFts(query) }

    private fun applyPlaybackParameters(config: DspConfig) {
        activeControllerOrNull()?.setPlaybackParameters(
            PlaybackParameters(config.playbackSpeed, config.playbackPitch)
        )
    }

    fun countTracksNeedingOnlineMetadata(targets: List<AudioTrack>): Int =
        targets.count { batchSyncCoordinator.needsArtworkOrMetadata(it) }

    fun startBatchOnlineMetadataSync(
        targets: List<AudioTrack>,
        sourceFilter: com.example.data.MetadataSourceFilter,
        onlyMissingCoverOrArtist: Boolean
    ) {
        batchSyncJob?.cancel()
        batchSyncJob = safeScope.launch {
            val result = batchSyncCoordinator.syncTracks(
                targets = targets,
                existingOverrides = _uiState.value.tagOverrides,
                sourceFilter = sourceFilter,
                onlyMissingCoverOrArtist = onlyMissingCoverOrArtist,
                onProgress = { prog -> _batchSyncProgress.value = prog },
                onTrackUpdated = { merged ->
                    _uiState.update { state ->
                        val nextOverrides = state.tagOverrides + (merged.trackId to merged)
                        val updatedTracks = state.tracks.map { tr ->
                            if (tr.id == merged.trackId) applyTagOverride(tr, merged) else tr
                        }
                        val updatedQueue = resolveQueueTracks(updatedTracks, state.queueTrackIds)
                        val updatedCurrent = updatedTracks.firstOrNull { it.id == state.currentTrackId }
                            ?: state.currentTrack
                        state.copy(
                            tagOverrides = nextOverrides,
                            tracks = updatedTracks,
                            queueTracks = updatedQueue,
                            currentTrack = updatedCurrent
                        )
                    }
                }
            )
            if (result.updated > 0) {
                safeScope.launch(Dispatchers.IO) {
                    libraryRepository.saveCachedTracks(_uiState.value.tracks)
                }
                _uiState.value.currentTrack?.let { cur ->
                    syncAllWidgetsAndTile(getApplication(), cur, _uiState.value.isPlaying)
                }
            }
        }
    }

    fun cancelBatchOnlineMetadataSync() {
        batchSyncJob?.cancel()
        batchSyncJob = null
        _batchSyncProgress.update { it.copy(isRunning = false, isDone = true) }
    }

    fun resetBatchOnlineMetadataSyncState() {
        batchSyncJob?.cancel()
        batchSyncJob = null
        _batchSyncProgress.value = BatchSyncProgress()
    }

    private fun recomputeAlbumReplayGains(tracks: List<AudioTrack>) {
        val grouped = LinkedHashMap<String, MutableList<Float>>()
        for (t in tracks) {
            val rg = t.replayGainDb ?: continue
            if (!rg.isFinite()) continue
            val key = "${t.albumArtist.ifBlank { t.artist }}::${t.album}".lowercase(java.util.Locale.ROOT)
            val estLufs = (ReplayGainScanner.DEFAULT_REFERENCE_LUFS - rg.toDouble()).toFloat()
            grouped.getOrPut(key) { ArrayList() }.add(estLufs)
        }
        val computed = ReplayGainScanner.computeAlbumGainByKey(grouped)
        AudioEngineBus.albumReplayGainMap.clear()
        for ((k, res) in computed) {
            AudioEngineBus.albumReplayGainMap[k] = res.albumGainDb
        }
    }

    fun startReplayGainLibraryScan(onlyMissing: Boolean = true) {
        val snapshotTracks = _uiState.value.tracks
        if (snapshotTracks.isEmpty()) return
        replayGainLibraryScanJob?.cancel()
        replayGainLibraryScanJob = safeScope.launch {
            replayGainScanCoordinator.scanTracks(
                tracks = snapshotTracks,
                onlyMissing = onlyMissing,
                onProgress = { prog -> _replayGainScanProgress.value = prog },
                onTrackScanned = { trackId, gainDb ->
                    _uiState.update { state ->
                        val updatedTracks = state.tracks.map { t ->
                            if (t.id == trackId) t.copy(replayGainDb = gainDb) else t
                        }
                        val updatedQueue = resolveQueueTracks(updatedTracks, state.queueTrackIds)
                        val updatedCurrent = state.currentTrack?.let { cur ->
                            if (cur.id == trackId) {
                                AudioEngineBus.activeTrackReplayGainDb = gainDb
                                cur.copy(replayGainDb = gainDb)
                            } else cur
                        }
                        state.copy(
                            tracks = updatedTracks,
                            queueTracks = updatedQueue,
                            currentTrack = updatedCurrent
                        )
                    }
                }
            )
            recomputeAlbumReplayGains(_uiState.value.tracks)
        }
    }

    fun cancelReplayGainLibraryScan() {
        replayGainLibraryScanJob?.cancel()
        replayGainLibraryScanJob = null
        _replayGainScanProgress.update { it.copy(isRunning = false, isDone = true) }
    }

    override fun onCleared() {
        undoBannerJob?.cancel()
        batchSyncJob?.cancel()
        replayGainLibraryScanJob?.cancel()
        mediaStoreObserver?.let { obs ->
            try {
                getApplication<Application>().contentResolver.unregisterContentObserver(obs)
            } catch (_: Throwable) {
            }
        }
        mediaStoreObserver = null
        sleepTimer.clear()
        dspManager.cancel()
        paletteJob?.cancel()
        lyricsJob?.cancel()
        waveformJob?.cancel()
        replayGainJob?.cancel()
        losslessInspectJob?.cancel()
        deviceProfiler.stop()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
