package com.example.audio

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.mp3.Mp3Extractor
import androidx.media3.session.CacheBitmapLoader
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.MainActivity
import com.example.R
import com.example.util.HardwareProfile
import com.example.widget.NeoPlayerWidgetProvider
import com.example.widget.WalkmanCompactWidgetProvider
import com.example.widget.WalkmanExpandedWidgetProvider
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Background audiophile playback service powered by Jetpack Media3 ExoPlayer & MediaSessionService.
 * Aligns AudioTrack output to the device's native hardware sample rate (typically 48 kHz) and configures
 * generous PCM buffer sizes + aligned 32-bit float DSP buffers to eliminate clipping, screeching, and underruns.
 */
@OptIn(UnstableApi::class)
class CyberPlaybackService : MediaSessionService() {

    companion object {
        const val ACTION_WIDGET_PLAY_PAUSE = "com.example.neoplayer.action.WIDGET_PLAY_PAUSE"
        const val ACTION_WIDGET_NEXT = "com.example.neoplayer.action.WIDGET_NEXT"
        const val ACTION_WIDGET_PREV = "com.example.neoplayer.action.WIDGET_PREV"
        const val ACTION_WIDGET_FAVORITE = "com.example.neoplayer.action.WIDGET_FAVORITE"
        const val ACTION_WIDGET_SHUFFLE = "com.example.neoplayer.action.WIDGET_SHUFFLE"
        const val ACTION_WIDGET_REPEAT = "com.example.neoplayer.action.WIDGET_REPEAT"
        const val EXTRA_MEDIA_URI = "com.example.walkman.extra.MEDIA_URI"

        private const val TAG = "WalkmanPlayback"
        private const val ACTION_NOTIF_TOGGLE_SHUFFLE = "com.example.walkman.action.TOGGLE_SHUFFLE"
        private const val ACTION_NOTIF_CYCLE_REPEAT = "com.example.walkman.action.CYCLE_REPEAT"
        private val COMMAND_TOGGLE_SHUFFLE = SessionCommand(ACTION_NOTIF_TOGGLE_SHUFFLE, Bundle.EMPTY)
        private val COMMAND_CYCLE_REPEAT = SessionCommand(ACTION_NOTIF_CYCLE_REPEAT, Bundle.EMPTY)

        /**
         * Media3 intentionally strips [MediaItem.localConfiguration] (including the audio URI)
         * when a [androidx.media3.session.MediaController] sends MediaItems across Binder IPC to
         * a [MediaSession]. Reconstruct the playable URI from [MediaItem.requestMetadata] so
         * ExoPlayer always receives a valid content/file URI.
         */
        internal fun resolveMediaItem(item: MediaItem): MediaItem {
            if (item.localConfiguration != null) return item
            val resolvedUri = item.requestMetadata.mediaUri
                ?: item.requestMetadata.extras?.getString(EXTRA_MEDIA_URI)?.let { raw ->
                    try { raw.toUri() } catch (_: Exception) { null }
                }
            return if (resolvedUri != null) {
                item.buildUpon()
                    .setUri(resolvedUri)
                    .build()
            } else {
                item
            }
        }
    }

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null
    private var dspProcessor: CyberDspAudioProcessor? = null
    private var dualCrossfadeController: DualCrossfadeController? = null
    private var dolbySpatialManager: DolbySpatialManager? = null
    private var audioDeviceCallback: AudioDeviceCallback? = null
    private val serviceExceptionHandler = CoroutineExceptionHandler { _, err ->
        Log.e(TAG, "Recovered service coroutine error: ${err.message}", err)
        com.example.util.WalkmanDiagnostics.log("SERVICE_ERR", "Async error: ${err.message}")
    }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + serviceExceptionHandler)
    private var consecutiveErrors = 0

    override fun onCreate() {
        super.onCreate()
        HardwareProfile.init(this)
        val hw = HardwareProfile.current

        val nativeSampleRateHz = resolveNativeAudioTrackSampleRate()
        val usbDacRates = resolveUsbDacSupportedRates()
        AudioEngineBus.supportedUsbDacRates = usbDacRates
        val preferFloat = shouldAllowFloatTrackOutput()
        val preferredDspBlockFrames = resolveAlignedDspBlockFrames()
        val activeDsp = CyberDspAudioProcessor(
            preferFloatOutput = preferFloat,
            targetOutputSampleRateHz = nativeSampleRateHz,
            preferredBlockFrames = preferredDspBlockFrames,
            preserveStandardRates = true
        ).apply {
            updateOutputCapabilities(
                targetRateHz = nativeSampleRateHz,
                hardwareRates = usbDacRates,
                preferFloat = preferFloat
            )
        }
        dspProcessor = activeDsp
        val processorChain = WalkmanAudioProcessorChain(dspProcessor = activeDsp)
        com.example.util.WalkmanDiagnostics.log(
            "SERVICE",
            "AudioSink init: oem=${hw.oemFamily.badgeLabel}, float32=$preferFloat, nativeRate=${nativeSampleRateHz}Hz, pcmBuf=${hw.pcmMinBufferUs / 1000}..${hw.pcmMaxBufferUs / 1000}ms, usbRates=${usbDacRates.joinToString(",")}, block=$preferredDspBlockFrames"
        )

        @Suppress("DEPRECATION")
        val bufferSizeProvider = DefaultAudioTrackBufferSizeProvider.Builder()
            .setMinPcmBufferDurationUs(hw.pcmMinBufferUs) // OEM-calibrated floor (Samsung 160ms, Xiaomi 180ms, Generic 140ms)
            .setMaxPcmBufferDurationUs(hw.pcmMaxBufferUs) // OEM headroom for Hi-Res FLAC & Bluetooth TWS
            .setPcmBufferMultiplicationFactor(2)          // 2x hardware minBufferSize margin
            .build()

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                // CRITICAL: Always pass enableFloatOutput=false to DefaultAudioSink!
                // In Media3 1.11+, DefaultAudioSink.setEnableFloatOutput(true) short-circuits
                // audioProcessorChain completely on 24-bit/32-bit/Float PCM streams, silently
                // disabling EQ, Limiter, Visualizer, and Oscilloscope. Our custom
                // WalkmanAudioProcessorChain runs CyberDspAudioProcessor LAST so it processes
                // 100% of streams in 32-bit Float / 64-bit Double internally and cleanly controls
                // the final AudioTrack PCM format.
                @Suppress("DEPRECATION")
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(false)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioTrackBufferSizeProvider(bufferSizeProvider)
                    .setAudioProcessorChain(processorChain)
                    .build()
            }
        }

        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setMp3ExtractorFlags(Mp3Extractor.FLAG_ENABLE_INDEX_SEEKING)

        val dolbyManager = DolbySpatialManager(this)
        dolbySpatialManager = dolbyManager
        val initialDolbyState = dolbyManager.refreshState(AudioEngineBus.currentConfigSnapshot.pureDirectBypass)
        dolbyManager.start(AudioEngineBus.currentConfigSnapshot.pureDirectBypass)

        val audioAttributes = buildWalkmanAudioAttributes(allowSpatial = initialDolbyState.isActiveForPlayback)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                15_000,            // minBufferMs: smooth headroom for 24-bit/192kHz FLAC
                hw.exoMaxBufferMs, // RAM-scaled maxBufferMs (30s Low-RAM / 60s standard)
                600,               // bufferForPlaybackMs: snappy start & track skip
                1_200              // bufferForPlaybackAfterRebufferMs
            )
            .build()

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this, extractorsFactory))
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(AudioEngineBus.pauseOnHeadsetDisconnect)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        val initialSessionId = player.audioSessionId
        if (initialSessionId > 0) {
            AudioEngineBus.activeAudioSessionId = initialSessionId
            dolbyManager.syncAudioEffectSession(initialSessionId, initialDolbyState.isActiveForPlayback)
        }

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (audioSessionId > 0) {
                    AudioEngineBus.activeAudioSessionId = audioSessionId
                    val state = dolbySpatialManager?.refreshState(AudioEngineBus.currentConfigSnapshot.pureDirectBypass)
                    dolbySpatialManager?.syncAudioEffectSession(audioSessionId, state?.isActiveForPlayback == true)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    consecutiveErrors = 0
                }
                syncHomeWidget(player)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                com.example.util.ServiceLifecycleLog.record(if (isPlaying) "PLAY" else "PAUSE")
                if (isPlaying) {
                    if (!AudioEngineBus.currentConfigSnapshot.pureDirectBypass) {
                        AudioEngineBus.requestMicroRampFadeIn()
                    }
                } else {
                    AudioEngineBus.setAudioStreaming(false)
                }
                syncHomeWidget(player)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) {
                    dualCrossfadeController?.onTrackTransitionManual()
                }
                com.example.util.ServiceLifecycleLog.record("TRACK", mediaItem?.mediaId.orEmpty())
                syncHomeWidget(player)
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                refreshNotificationMediaButtons(player)
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                refreshNotificationMediaButtons(player)
            }

            override fun onTracksChanged(tracks: Tracks) {
                for (group in tracks.groups) {
                    if (group.type == C.TRACK_TYPE_AUDIO && group.isSelected) {
                        val format = group.getTrackFormat(0)
                        val baseCodec = mapMimeToCodec(format.sampleMimeType)
                        val isLossy = baseCodec in setOf("MP3", "AAC", "OGG", "OPUS")
                        AudioEngineBus.activeTrackIsLossy = isLossy
                        val kbps = (format.bitrate / 1000).takeIf { it in 32..512 }
                        val codecLabel = if (baseCodec == "MP3" && kbps != null) {
                            "MP3 ${kbps}K"
                        } else {
                            baseCodec
                        }
                        AudioEngineBus.publishCodecInfo(
                            codecLabel = codecLabel,
                            sampleRateHz = format.sampleRate.takeIf { it > 0 },
                            channels = format.channelCount.takeIf { it > 0 }
                        )
                        syncHomeWidget(player)
                        break
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.e(TAG, "Playback error [${error.errorCodeName}]: ${error.message}", error)
                com.example.util.WalkmanDiagnostics.log("PLAYER_ERR", "${error.errorCodeName}: ${error.message}")
                com.example.util.ServiceLifecycleLog.record("PLAYER_ERR", "${error.errorCodeName}: ${error.message.orEmpty()}")
                AudioEngineBus.publishCodecInfo(codecLabel = "ERR")
                consecutiveErrors++
                if (consecutiveErrors <= 3 && player.hasNextMediaItem()) {
                    player.seekToNextMediaItem()
                    player.prepare()
                    player.play()
                }
            }
        })

        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        exoPlayer = player
        val xfadeCtrl = DualCrossfadeController(this, serviceScope)
        dualCrossfadeController = xfadeCtrl
        player.skipSilenceEnabled = AudioEngineBus.currentConfigSnapshot.skipSilenceEnabled
        applyAudioOffloadPreference(player, canUseHardwareOffload(AudioEngineBus.currentConfigSnapshot))
        serviceScope.launch {
            while (true) {
                val cfg = AudioEngineBus.currentConfigSnapshot
                if (cfg.crossfadeSeconds > 0 && !cfg.pureDirectBypass && player.isPlaying) {
                    xfadeCtrl.checkAndTriggerOverlap(player, audioAttributes, cfg.crossfadeSeconds, cfg.pureDirectBypass)
                }
                kotlinx.coroutines.delay(250L)
            }
        }
        serviceScope.launch {
            combine(
                AudioEngineBus.dspConfig,
                AudioEngineBus.uiTelemetryActiveFlow,
                AudioEngineBus.oscilloscopeActiveFlow
            ) { cfg, uiActive, scopeActive ->
                Triple(cfg.skipSilenceEnabled, canUseHardwareOffload(cfg) && !uiActive && !scopeActive, cfg.pureDirectBypass)
            }
                .distinctUntilChanged()
                .collect { (skipSilence, offloadAllowed, pureDirect) ->
                    exoPlayer?.let { p ->
                        p.skipSilenceEnabled = skipSilence
                        applyAudioOffloadPreference(p, offloadAllowed)
                        syncDolbySpatialRouting(p, pureDirect)
                    }
                }
        }
        serviceScope.launch {
            AudioEngineBus.serviceSettingsRevision.collect {
                val updatedUsbRates = resolveUsbDacSupportedRates()
                AudioEngineBus.supportedUsbDacRates = updatedUsbRates
                dspProcessor?.updateOutputCapabilities(
                    targetRateHz = resolveNativeAudioTrackSampleRate(),
                    hardwareRates = updatedUsbRates,
                    preferFloat = shouldAllowFloatTrackOutput()
                )
                exoPlayer?.let { p ->
                    p.setHandleAudioBecomingNoisy(AudioEngineBus.pauseOnHeadsetDisconnect)
                    applyAudioOffloadPreference(p, canUseHardwareOffload(AudioEngineBus.currentConfigSnapshot))
                    syncDolbySpatialRouting(p, AudioEngineBus.currentConfigSnapshot.pureDirectBypass)
                    refreshNotificationMediaButtons(p)
                }
            }
        }

        registerDynamicAudioRouteWatcher()

        val sessionCallback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                    .buildUpon()
                    .add(COMMAND_TOGGLE_SHUFFLE)
                    .add(COMMAND_CYCLE_REPEAT)
                    .build()
                val playerCommands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS
                    .buildUpon()
                    .addAllCommands()
                    .build()
                @Suppress("DEPRECATION")
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailablePlayerCommands(playerCommands)
                    .setAvailableSessionCommands(sessionCommands)
                    .setMediaButtonPreferences(buildNotificationMediaButtons(player))
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                when (customCommand.customAction) {
                    ACTION_NOTIF_TOGGLE_SHUFFLE -> {
                        val nextShuffle = !AudioEngineBus.shuffleEnabled
                        AudioEngineBus.shuffleEnabled = nextShuffle
                        player.shuffleModeEnabled = false
                        AudioEngineBus.notificationShuffleToggleEvents.tryEmit(Unit)
                        serviceScope.launch {
                            com.example.data.KuroDeckPreferences(applicationContext).saveShuffleEnabled(nextShuffle)
                        }
                        com.example.util.WalkmanDiagnostics.log("NOTIF", "Balanced shuffle toggled -> $nextShuffle")
                        refreshNotificationMediaButtons(player)
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_NOTIF_CYCLE_REPEAT -> {
                        val nextRepeat = when (player.repeatMode) {
                            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                            else -> Player.REPEAT_MODE_OFF
                        }
                        player.repeatMode = nextRepeat
                        serviceScope.launch {
                            com.example.data.KuroDeckPreferences(applicationContext).saveRepeatMode(nextRepeat)
                        }
                        com.example.util.WalkmanDiagnostics.log("NOTIF", "Repeat cycled -> $nextRepeat")
                        refreshNotificationMediaButtons(player)
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                }
                return super.onCustomCommand(session, controller, customCommand, args)
            }

            override fun onAddMediaItems(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo,
                mediaItems: MutableList<MediaItem>
            ): ListenableFuture<MutableList<MediaItem>> {
                val resolved = mediaItems.map(::resolveMediaItem).toMutableList()
                return Futures.immediateFuture(resolved)
            }

            override fun onSetMediaItems(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo,
                mediaItems: MutableList<MediaItem>,
                startIndex: Int,
                startPositionMs: Long
            ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
                val resolved = mediaItems.map(::resolveMediaItem)
                return Futures.immediateFuture(
                    MediaSession.MediaItemsWithStartPosition(resolved, startIndex, startPositionMs)
                )
            }
        }

        try {
            setMediaNotificationProvider(buildWalkmanNotificationProvider())
        } catch (err: Exception) {
            Log.e(TAG, "Failed to install custom notification provider", err)
        }

        mediaSession = try {
            MediaSession.Builder(this, player)
                .setSessionActivity(sessionActivityPendingIntent)
                .setBitmapLoader(CacheBitmapLoader(WalkmanBitmapLoader(this)))
                .setCallback(sessionCallback)
                .setMediaButtonPreferences(buildNotificationMediaButtons(player))
                .build()
        } catch (err: Exception) {
            Log.e(TAG, "MediaSession init fallback", err)
            try {
                MediaSession.Builder(this, player)
                    .setSessionActivity(sessionActivityPendingIntent)
                    .setCallback(sessionCallback)
                    .build()
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun buildWalkmanNotificationProvider(): DefaultMediaNotificationProvider {
        return object : DefaultMediaNotificationProvider(this) {
            override fun getMediaButtons(
                session: MediaSession,
                playerCommands: Player.Commands,
                mediaButtonPreferences: ImmutableList<CommandButton>,
                showPauseButton: Boolean
            ): ImmutableList<CommandButton> {
                val base = super.getMediaButtons(
                    session,
                    playerCommands,
                    mediaButtonPreferences,
                    showPauseButton
                )
                val styled = ImmutableList.builder<CommandButton>()
                for (btn in base) {
                    val customIcon = when (btn.playerCommand) {
                        Player.COMMAND_PLAY_PAUSE -> {
                            if (showPauseButton) R.drawable.ic_walkman_notif_pause
                            else R.drawable.ic_walkman_notif_play
                        }
                        Player.COMMAND_SEEK_TO_PREVIOUS,
                        Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> R.drawable.ic_walkman_notif_prev
                        Player.COMMAND_SEEK_TO_NEXT,
                        Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> R.drawable.ic_walkman_notif_next
                        else -> null
                    }
                    if (customIcon != null) {
                        styled.add(
                            CommandButton.Builder(CommandButton.ICON_UNDEFINED)
                                .setPlayerCommand(btn.playerCommand)
                                .setDisplayName(btn.displayName)
                                .setCustomIconResId(customIcon)
                                .setEnabled(btn.isEnabled)
                                .setSlots(*btn.slots.toArray())
                                .setExtras(btn.extras)
                                .build()
                        )
                    } else {
                        styled.add(btn)
                    }
                }
                return styled.build()
            }
        }.apply {
            setSmallIcon(R.drawable.ic_walkman_notif_small)
        }
    }

    private fun buildNotificationMediaButtons(player: Player): List<CommandButton> {
        val isShuffled = AudioEngineBus.shuffleEnabled
        val shuffleIconRes = if (isShuffled) {
            R.drawable.ic_walkman_notif_shuffle_on
        } else {
            R.drawable.ic_walkman_notif_shuffle_off
        }
        val shuffleLabel = getString(
            if (isShuffled) R.string.notif_shuffle_on else R.string.notif_shuffle_off
        )
        val shuffleButton = CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setCustomIconResId(shuffleIconRes)
            .setDisplayName(shuffleLabel)
            .setSessionCommand(COMMAND_TOGGLE_SHUFFLE)
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .setEnabled(true)
            .build()

        val (repeatIconRes, repeatLabelRes) = when (player.repeatMode) {
            Player.REPEAT_MODE_ONE -> R.drawable.ic_walkman_notif_repeat_one to R.string.notif_repeat_one
            Player.REPEAT_MODE_ALL -> R.drawable.ic_walkman_notif_repeat_all to R.string.notif_repeat_all
            else -> R.drawable.ic_walkman_notif_repeat_off to R.string.notif_repeat_off
        }
        val repeatButton = CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setCustomIconResId(repeatIconRes)
            .setDisplayName(getString(repeatLabelRes))
            .setSessionCommand(COMMAND_CYCLE_REPEAT)
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .setEnabled(true)
            .build()

        return listOf(shuffleButton, repeatButton)
    }

    private fun refreshNotificationMediaButtons(player: Player) {
        mediaSession?.setMediaButtonPreferences(buildNotificationMediaButtons(player))
    }

    private fun canUseHardwareOffload(cfg: com.example.model.DspConfig): Boolean {
        // Offload only when enabled in Settings, Pure Direct bypass is active, speed/pitch are unity, and no software gain/crossfade is needed
        val unityTempo = kotlin.math.abs(cfg.playbackSpeed - 1.0f) < 0.01f &&
            kotlin.math.abs(cfg.playbackPitch - 1.0f) < 0.01f
        return AudioEngineBus.hardwareOffloadEnabled &&
            cfg.pureDirectBypass &&
            unityTempo &&
            cfg.crossfadeSeconds == 0 &&
            cfg.fineVolumeGain >= 0.99f &&
            !cfg.skipSilenceEnabled &&
            !AudioEngineBus.uiTelemetryActive &&
            !AudioEngineBus.oscilloscopeActive
    }

    private fun applyAudioOffloadPreference(player: ExoPlayer, allowOffload: Boolean) {
        try {
            val offloadMode = if (allowOffload) {
                TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
            } else {
                TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
            }
            val prefs = TrackSelectionParameters.AudioOffloadPreferences.Builder()
                .setAudioOffloadMode(offloadMode)
                .setIsGaplessSupportRequired(true)
                .build()
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setAudioOffloadPreferences(prefs)
                .build()
        } catch (_: Exception) {
        }
    }

    private fun registerDynamicAudioRouteWatcher() {
        try {
            val audioManager = getSystemService(AUDIO_SERVICE) as? AudioManager ?: return
            var initialized = false
            val callback = object : AudioDeviceCallback() {
                override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                    val usbRates = resolveUsbDacSupportedRates()
                    AudioEngineBus.supportedUsbDacRates = usbRates
                    dspProcessor?.updateOutputCapabilities(
                        targetRateHz = resolveNativeAudioTrackSampleRate(),
                        hardwareRates = usbRates,
                        preferFloat = shouldAllowFloatTrackOutput()
                    )
                    exoPlayer?.let { p ->
                        syncDolbySpatialRouting(p, AudioEngineBus.currentConfigSnapshot.pureDirectBypass)
                    }
                    if (!initialized) {
                        initialized = true
                        return
                    }
                    com.example.util.ServiceLifecycleLog.record(
                        "DEVICE_ADD",
                        addedDevices?.joinToString(",") { it.productName?.toString().orEmpty().ifBlank { "type=${it.type}" } }.orEmpty()
                    )
                    val headsetAdded = addedDevices?.any { dev ->
                        dev.isSink && (
                            dev.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                                dev.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                                dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                                dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                                dev.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                                dev.type == AudioDeviceInfo.TYPE_USB_DEVICE
                            )
                    } == true
                    if (headsetAdded && AudioEngineBus.autoResumeOnHeadsetConnect) {
                        exoPlayer?.let { p ->
                            if (p.mediaItemCount > 0 && !p.isPlaying) {
                                AudioEngineBus.sleepFadeGain = 1.0f
                                if (p.playbackState == Player.STATE_IDLE) p.prepare()
                                p.play()
                            }
                        }
                    }
                }

                override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                    val usbRates = resolveUsbDacSupportedRates()
                    AudioEngineBus.supportedUsbDacRates = usbRates
                    dspProcessor?.updateOutputCapabilities(
                        targetRateHz = resolveNativeAudioTrackSampleRate(),
                        hardwareRates = usbRates,
                        preferFloat = shouldAllowFloatTrackOutput()
                    )
                    exoPlayer?.let { p ->
                        syncDolbySpatialRouting(p, AudioEngineBus.currentConfigSnapshot.pureDirectBypass)
                    }
                    com.example.util.ServiceLifecycleLog.record(
                        "DEVICE_REMOVE",
                        removedDevices?.joinToString(",") { it.productName?.toString().orEmpty().ifBlank { "type=${it.type}" } }.orEmpty()
                    )
                }
            }
            audioDeviceCallback = callback
            audioManager.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
        } catch (_: Exception) {
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val player = exoPlayer
        when (intent?.action) {
            ACTION_WIDGET_PLAY_PAUSE -> {
                if (player == null || player.mediaItemCount == 0) {
                    launchMainActivity()
                } else if (player.isPlaying) {
                    player.pause()
                } else {
                    AudioEngineBus.sleepFadeGain = 1.0f
                    if (player.playbackState == Player.STATE_ENDED) {
                        player.seekTo(0L)
                    } else if (player.playbackState == Player.STATE_IDLE) {
                        player.prepare()
                    }
                    player.play()
                }
                player?.let { syncHomeWidget(it) }
            }
            ACTION_WIDGET_NEXT -> {
                if (player != null && player.mediaItemCount > 0) {
                    if (player.hasNextMediaItem()) {
                        player.seekToNextMediaItem()
                    } else {
                        player.seekToDefaultPosition(0)
                    }
                    player.play()
                    syncHomeWidget(player)
                } else {
                    launchMainActivity()
                }
            }
            ACTION_WIDGET_PREV -> {
                if (player != null && player.mediaItemCount > 0) {
                    if (player.currentPosition > 3500L) {
                        player.seekTo(0L)
                    } else if (player.hasPreviousMediaItem()) {
                        player.seekToPreviousMediaItem()
                    } else {
                        player.seekToDefaultPosition(player.mediaItemCount - 1)
                    }
                    player.play()
                    syncHomeWidget(player)
                } else {
                    launchMainActivity()
                }
            }
            ACTION_WIDGET_FAVORITE -> {
                val trackId = player?.currentMediaItem?.mediaId
                    ?.takeIf { it.isNotBlank() }
                    ?: AudioEngineBus.lastWidgetTrackId
                if (!trackId.isNullOrBlank()) {
                    serviceScope.launch(Dispatchers.IO) {
                        val prefs = com.example.data.KuroDeckPreferences(applicationContext)
                        prefs.toggleFavorite(trackId)
                        val favSet = prefs.favoriteIdsFlow.first()
                        AudioEngineBus.cachedFavoriteIds = favSet
                        val nowFav = favSet.contains(trackId)
                        AudioEngineBus.widgetFavoriteToggleEvents.tryEmit(trackId)
                        kotlinx.coroutines.withContext(Dispatchers.Main.immediate) {
                            exoPlayer?.let { syncHomeWidget(it, forcedFavorite = nowFav) }
                        }
                    }
                } else {
                    launchMainActivity()
                }
            }
            ACTION_WIDGET_SHUFFLE -> {
                val nextShuffle = !AudioEngineBus.shuffleEnabled
                AudioEngineBus.shuffleEnabled = nextShuffle
                player?.shuffleModeEnabled = false
                AudioEngineBus.notificationShuffleToggleEvents.tryEmit(Unit)
                serviceScope.launch(Dispatchers.IO) {
                    com.example.data.KuroDeckPreferences(applicationContext).saveShuffleEnabled(nextShuffle)
                }
                player?.let {
                    refreshNotificationMediaButtons(it)
                    syncHomeWidget(it)
                }
            }
            ACTION_WIDGET_REPEAT -> {
                if (player != null) {
                    val nextRepeat = when (player.repeatMode) {
                        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                        else -> Player.REPEAT_MODE_OFF
                    }
                    player.repeatMode = nextRepeat
                    AudioEngineBus.lastWidgetRepeatMode = nextRepeat
                    serviceScope.launch(Dispatchers.IO) {
                        com.example.data.KuroDeckPreferences(applicationContext).saveRepeatMode(nextRepeat)
                    }
                    refreshNotificationMediaButtons(player)
                    syncHomeWidget(player)
                } else {
                    launchMainActivity()
                }
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun launchMainActivity() {
        try {
            val openIntent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(openIntent)
        } catch (_: Exception) {
        }
    }

    private fun syncHomeWidget(player: ExoPlayer, forcedFavorite: Boolean? = null) {
        val mediaItem = player.currentMediaItem
        val trackId = mediaItem?.mediaId?.takeIf { it.isNotBlank() }
        val meta = mediaItem?.mediaMetadata
        val title = meta?.title?.toString()?.takeIf { it.isNotBlank() } ?: "WALKMAN"
        val artist = meta?.artist?.toString()?.takeIf { it.isNotBlank() } ?: "TAP DECK TO LOAD"
        val artworkUri = meta?.artworkUri?.toString()
        val isPlaying = player.isPlaying
        val t = AudioEngineBus.telemetry.value
        val spec = "${t.activeCodec} // ${t.activeSampleRateHz / 1000}KHZ"

        AudioEngineBus.lastWidgetTrackId = trackId
        AudioEngineBus.lastWidgetTitle = title
        AudioEngineBus.lastWidgetArtist = artist
        AudioEngineBus.lastWidgetIsPlaying = isPlaying
        AudioEngineBus.lastWidgetRepeatMode = player.repeatMode

        NeoPlayerWidgetProvider.updateAllWidgets(
            context = this,
            title = title,
            artist = artist,
            spec = spec,
            isPlaying = isPlaying
        )
        WalkmanQuickTileService.requestTileUpdate(this)

        if (forcedFavorite != null) {
            WalkmanCompactWidgetProvider.updateAllWidgets(
                context = this,
                title = title,
                artist = artist,
                artworkUri = artworkUri,
                isPlaying = isPlaying,
                isFavorite = forcedFavorite
            )
            WalkmanExpandedWidgetProvider.updateAllWidgets(
                context = this,
                title = title,
                artist = artist,
                spec = spec,
                lyricLine = AudioEngineBus.lastWidgetLyricLine,
                artworkUri = artworkUri,
                isPlaying = isPlaying,
                isFavorite = forcedFavorite,
                shuffleEnabled = AudioEngineBus.shuffleEnabled,
                repeatMode = player.repeatMode
            )
        } else {
            val fav = trackId != null && AudioEngineBus.cachedFavoriteIds.contains(trackId)
            val repeatMode = player.repeatMode
            serviceScope.launch(Dispatchers.IO) {
                WalkmanCompactWidgetProvider.updateAllWidgets(
                    context = this@CyberPlaybackService,
                    title = title,
                    artist = artist,
                    artworkUri = artworkUri,
                    isPlaying = isPlaying,
                    isFavorite = fav
                )
                WalkmanExpandedWidgetProvider.updateAllWidgets(
                    context = this@CyberPlaybackService,
                    title = title,
                    artist = artist,
                    spec = spec,
                    lyricLine = AudioEngineBus.lastWidgetLyricLine,
                    artworkUri = artworkUri,
                    isPlaying = isPlaying,
                    isFavorite = fav,
                    shuffleEnabled = AudioEngineBus.shuffleEnabled,
                    repeatMode = repeatMode
                )
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        dualCrossfadeController?.releaseTail()
        dualCrossfadeController = null
        serviceScope.cancel()
        dolbySpatialManager?.release()
        dolbySpatialManager = null
        AudioEngineBus.activeAudioSessionId = 0
        audioDeviceCallback?.let { cb ->
            try {
                val audioManager = getSystemService(AUDIO_SERVICE) as? AudioManager
                audioManager?.unregisterAudioDeviceCallback(cb)
            } catch (_: Exception) {
            }
        }
        audioDeviceCallback = null
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        exoPlayer = null
        dspProcessor = null
        super.onDestroy()
    }

    private fun buildWalkmanAudioAttributes(allowSpatial: Boolean): AudioAttributes {
        return AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setSpatializationBehavior(
                if (allowSpatial) C.SPATIALIZATION_BEHAVIOR_AUTO
                else C.SPATIALIZATION_BEHAVIOR_NEVER
            )
            .setIsContentSpatialized(false)
            .build()
    }

    private fun syncDolbySpatialRouting(player: ExoPlayer, pureDirectBypass: Boolean) {
        val manager = dolbySpatialManager ?: return
        val state = manager.refreshState(pureDirectBypass)
        val allowSpatial = state.isActiveForPlayback
        val targetBehavior = if (allowSpatial) {
            C.SPATIALIZATION_BEHAVIOR_AUTO
        } else {
            C.SPATIALIZATION_BEHAVIOR_NEVER
        }
        if (player.audioAttributes.spatializationBehavior != targetBehavior) {
            try {
                player.setAudioAttributes(buildWalkmanAudioAttributes(allowSpatial), true)
            } catch (_: Exception) {
            }
        }
        val sessionId = player.audioSessionId
        if (sessionId > 0) {
            AudioEngineBus.activeAudioSessionId = sessionId
            manager.syncAudioEffectSession(sessionId, allowSpatial)
        }
        val cfg = AudioEngineBus.currentConfigSnapshot
        val wantBitPerfect = AudioEngineBus.usbDacDirectRateEnabled && cfg.pureDirectBypass && !allowSpatial
        val platformAttrs = android.media.AudioAttributes.Builder()
            .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        UsbBitPerfectHelper.syncBitPerfectMixer(
            context = this,
            enableBitPerfect = wantBitPerfect,
            targetSampleRateHz = AudioEngineBus.supportedUsbDacRates.firstOrNull() ?: resolveNativeAudioTrackSampleRate(),
            audioAttributes = platformAttrs
        )
    }

    /**
     * Float32 AudioTrack output is only permitted when explicitly enabled AND no Bluetooth A2DP/BLE
     * device is active. Many OEM Bluetooth stacks & speaker HALs exhibit severe static/crackling
     * when fed PCM_FLOAT directly, whereas TPDF-dithered PCM_16BIT is universally artifact-free.
     */
    private fun shouldAllowFloatTrackOutput(): Boolean {
        if (!AudioEngineBus.floatOutputEnabled) return false
        return !isBluetoothOutputConnected()
    }

    private fun isBluetoothOutputConnected(): Boolean {
        return try {
            val audioManager = getSystemService(AUDIO_SERVICE) as? AudioManager ?: return false
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { dev ->
                dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                    dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveUsbDacSupportedRates(): IntArray {
        return try {
            val audioManager = getSystemService(AUDIO_SERVICE) as? AudioManager ?: return IntArray(0)
            audioManager
                .getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .filter { dev ->
                    dev.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                        dev.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                        dev.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
                }
                .flatMap { it.sampleRates.asList() }
                .filter { it in 44100..192000 }
                .distinct()
                .sorted()
                .toIntArray()
        } catch (_: Exception) {
            IntArray(0)
        }
    }

    /**
     * Queries Android's hardware mixer native sample rate (typically 48000 Hz) so ExoPlayer's
     * AudioTrack avoids AudioFlinger resampling glitches across devices when no direct USB DAC is active.
     */
    private fun resolveNativeAudioTrackSampleRate(): Int {
        return try {
            val audioManager = getSystemService(AUDIO_SERVICE) as? AudioManager
            val propRate = audioManager
                ?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)
                ?.toIntOrNull()
            val candidate = propRate
                ?.takeIf { it > 0 }
                ?: AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC)
            when {
                candidate == 44100 -> 44100
                candidate in 47000..49000 -> 48000
                else -> 48000
            }
        } catch (_: Exception) {
            48000
        }
    }

    /**
     * Aligns internal 32-bit float DSP buffer sizing to a safe multiple (8x, min 2048 frames)
     * of the device's hardware burst size to prevent audio-thread reallocations and underruns.
     */
    private fun resolveAlignedDspBlockFrames(): Int {
        return try {
            val audioManager = getSystemService(AUDIO_SERVICE) as? AudioManager
            val framesPerBurst = audioManager
                ?.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)
                ?.toIntOrNull()
                ?.coerceIn(64, 2048)
                ?: 256
            (framesPerBurst * 8).coerceIn(2048, 8192)
        } catch (_: Exception) {
            2048
        }
    }

    private fun mapMimeToCodec(mime: String?): String {
        return when (mime) {
            MimeTypes.AUDIO_FLAC -> "FLAC"
            MimeTypes.AUDIO_RAW -> "PCM WAV"
            MimeTypes.AUDIO_ALAC -> "ALAC"
            MimeTypes.AUDIO_OPUS -> "OPUS"
            MimeTypes.AUDIO_VORBIS -> "OGG"
            MimeTypes.AUDIO_MPEG -> "MP3"
            MimeTypes.AUDIO_AAC -> "AAC"
            else -> mime?.substringAfter("/")?.uppercase() ?: "AUDIO"
        }
    }
}
