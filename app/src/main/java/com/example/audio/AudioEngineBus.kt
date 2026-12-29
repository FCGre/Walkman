package com.example.audio

import com.example.model.AudioTelemetry
import com.example.model.DspConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicInteger

enum class VisualizerStyle(val shortLabel: String, val displayName: String) {
    LED_MATRIX("LED", "LED MATRIX"),
    NEON_BARS("BARS", "NEON BARS"),
    SPECTRUM_WAVE("WAVE", "GLOW WAVE"),
    MIRROR_PULSE("MIRROR", "MIRROR PULSE");

    fun next(): VisualizerStyle {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

/**
 * Lock-free process-wide bridge between the Media3 AudioProcessor / PlaybackService
 * and the Compose UI layer.
 */
object AudioEngineBus {

    const val LIVE_OSC_SAMPLES = 128

    private val _dspConfig = MutableStateFlow(DspConfig())
    val dspConfig: StateFlow<DspConfig> = _dspConfig.asStateFlow()

    private val _telemetry = MutableStateFlow(AudioTelemetry())
    val telemetry: StateFlow<AudioTelemetry> = _telemetry.asStateFlow()

    private val _visualizerStyle = MutableStateFlow(VisualizerStyle.LED_MATRIX)
    val visualizerStyle: StateFlow<VisualizerStyle> = _visualizerStyle.asStateFlow()

    fun setVisualizerStyle(style: VisualizerStyle) {
        _visualizerStyle.value = style
    }

    fun cycleVisualizerStyle(): VisualizerStyle {
        val next = _visualizerStyle.value.next()
        _visualizerStyle.value = next
        return next
    }

    @Volatile
    var currentConfigSnapshot: DspConfig = DspConfig()
        private set

    @Volatile
    var activeTrackReplayGainDb: Float? = null

    @Volatile
    var activeTrackAlbumReplayGainDb: Float? = null

    @Volatile
    var isSequentialSameAlbum: Boolean = false

    @Volatile
    var activeTrackIsLossy: Boolean = false

    @Volatile
    var sleepFadeGain: Float = 1.0f

    @Volatile
    var crossfadeGain: Float = 1.0f

    @Volatile
    var pendingMicroRampFadeIn: Boolean = false

    fun requestMicroRampFadeIn() {
        pendingMicroRampFadeIn = true
    }

    @Volatile
    var hapticsEnabled: Boolean = true

    @Volatile
    var hapticStrength: com.example.ui.components.HapticStrength = com.example.ui.components.HapticStrength.MEDIUM

    @Volatile
    var mechanicalSfxEnabled: Boolean = true

    @Volatile
    var idroidSfxMode: Boolean = false

    @Volatile
    var pauseOnHeadsetDisconnect: Boolean = true

    @Volatile
    var autoResumeOnHeadsetConnect: Boolean = false

    @Volatile
    var hardwareOffloadEnabled: Boolean = true

    @Volatile
    var lossyHeadroomGuard: Boolean = true

    @Volatile
    var visualizerPeakHold: Boolean = true

    @Volatile
    var visualizerSensitivity: Float = 1.0f

    @Volatile
    var hideShortClips: Boolean = false

    /**
     * Controls whether AudioTrack output uses PCM_FLOAT (wired/USB DAC) vs TPDF-dithered PCM_16BIT.
     * Defaults to false because many OEM AudioFlinger & Bluetooth A2DP HALs crackle with PCM_FLOAT;
     * internal EQ, AutoEQ, Warmth, Crossfeed, and Limiter always run in 32-bit Float / 64-bit Double.
     */
    @Volatile
    var floatOutputEnabled: Boolean = false

    @Volatile
    var usbDacDirectRateEnabled: Boolean = true

    @Volatile
    var supportedUsbDacRates: IntArray = IntArray(0)

    /**
     * Bluetooth AAC/SBC inter-sample headroom guard (dB) applied automatically when Bluetooth
     * earbuds (especially QCY TWS) are connected so BT encoders never clip on loud masters.
     */
    @Volatile
    var bluetoothHeadroomGuardDb: Float = 0f

    @Volatile
    var dolbyAtmosEnabled: Boolean = true

    @Volatile
    var dolbyAtmosHeadroomGuardDb: Float = 0f

    @Volatile
    var activeAudioSessionId: Int = 0

    private val _dolbySpatialState = MutableStateFlow(DolbySpatialState())
    val dolbySpatialState: StateFlow<DolbySpatialState> = _dolbySpatialState.asStateFlow()

    fun publishDolbySpatialState(state: DolbySpatialState) {
        _dolbySpatialState.value = state
    }

    @Volatile
    var connectedAccessoryName: String? = null

    @Volatile
    var cachedFavoriteIds: Set<String> = emptySet()

    private val _bluetoothBatteryPercent = MutableStateFlow<Int?>(null)
    val bluetoothBatteryPercent: StateFlow<Int?> = _bluetoothBatteryPercent.asStateFlow()

    fun publishBluetoothBattery(percent: Int?) {
        val valid = percent?.takeIf { it in 0..100 }
        _bluetoothBatteryPercent.value = valid
    }

    private val _momentaryLufs = MutableStateFlow(-60f)
    val momentaryLufs: StateFlow<Float> = _momentaryLufs.asStateFlow()

    fun publishMomentaryLufs(lufs: Float) {
        if (lufs.isFinite()) {
            _momentaryLufs.value = lufs.coerceIn(-60f, 0f)
        }
    }

    private val _persianFontStyle = MutableStateFlow(com.example.ui.theme.PersianFontStyle.AUTO)
    val persianFontStyle: StateFlow<com.example.ui.theme.PersianFontStyle> = _persianFontStyle.asStateFlow()

    fun setPersianFontStyle(style: com.example.ui.theme.PersianFontStyle) {
        _persianFontStyle.value = style
    }

    private val _ambientCoverColor = MutableStateFlow<androidx.compose.ui.graphics.Color?>(null)
    val ambientCoverColor: StateFlow<androidx.compose.ui.graphics.Color?> = _ambientCoverColor.asStateFlow()

    fun publishAmbientCoverColor(color: androidx.compose.ui.graphics.Color?) {
        _ambientCoverColor.value = color
    }

    private val _dspSlotA = MutableStateFlow<DspConfig?>(null)
    val dspSlotA: StateFlow<DspConfig?> = _dspSlotA.asStateFlow()

    private val _dspSlotB = MutableStateFlow<DspConfig?>(null)
    val dspSlotB: StateFlow<DspConfig?> = _dspSlotB.asStateFlow()

    private val _activeDspSlot = MutableStateFlow<String?>(null)
    val activeDspSlot: StateFlow<String?> = _activeDspSlot.asStateFlow()

    fun publishDspSlots(slotA: DspConfig?, slotB: DspConfig?, activeSlot: String? = _activeDspSlot.value) {
        _dspSlotA.value = slotA
        _dspSlotB.value = slotB
        _activeDspSlot.value = activeSlot
    }

    fun setActiveDspSlot(slot: String?) {
        _activeDspSlot.value = slot
    }

    private val _lyricFontScale = MutableStateFlow(1.0f)
    val lyricFontScale: StateFlow<Float> = _lyricFontScale.asStateFlow()

    private val _lyricHighContrast = MutableStateFlow(false)
    val lyricHighContrast: StateFlow<Boolean> = _lyricHighContrast.asStateFlow()

    fun setLyricFontScale(scale: Float) {
        _lyricFontScale.value = scale.coerceIn(0.85f, 1.45f)
    }

    fun setLyricHighContrast(enabled: Boolean) {
        _lyricHighContrast.value = enabled
    }

    @Volatile
    var perTrackSpeedMap: Map<String, Float> = emptyMap()

    @Volatile
    var perTrackPresetMap: Map<String, String> = emptyMap()

    @Volatile
    var perAlbumPresetMap: Map<String, String> = emptyMap()

    @Volatile
    var savedAbLoops: Map<String, Pair<Long, Long>> = emptyMap()

    private val _phaseCorrelation = MutableStateFlow(0f)
    val phaseCorrelation: StateFlow<Float> = _phaseCorrelation.asStateFlow()

    fun publishPhaseCorrelation(value: Float) {
        if (value.isFinite()) {
            _phaseCorrelation.value = value.coerceIn(-1f, 1f)
        }
    }

    private val _sleepFadeCurve = MutableStateFlow(SleepFadeCurve.LOGARITHMIC)
    val sleepFadeCurve: StateFlow<SleepFadeCurve> = _sleepFadeCurve.asStateFlow()

    fun setSleepFadeCurve(curve: SleepFadeCurve) {
        _sleepFadeCurve.value = curve
    }

    private val _abRawCompareActive = MutableStateFlow(false)
    val abRawCompareActive: StateFlow<Boolean> = _abRawCompareActive.asStateFlow()

    @Volatile
    var abRawCompareSnapshot: Boolean = false
        private set

    fun setAbRawCompareActive(active: Boolean) {
        abRawCompareSnapshot = active
        _abRawCompareActive.value = active
    }

    private val _dspClipActive = MutableStateFlow(false)
    val dspClipActive: StateFlow<Boolean> = _dspClipActive.asStateFlow()

    fun publishDspClip(clipping: Boolean) {
        if (_dspClipActive.value != clipping) {
            _dspClipActive.value = clipping
        }
    }

    val albumReplayGainMap = java.util.concurrent.ConcurrentHashMap<String, Float>()

    /**
     * Authoritative Walkman fixed-shuffle flag read by CyberPlaybackService notification controls
     * while Media3's native shuffleModeEnabled stays false (preventing random reshuffles).
     */
    @Volatile
    var shuffleEnabled: Boolean = false

    @Volatile
    var lastWidgetTrackId: String? = null

    @Volatile
    var lastWidgetTitle: String = "WALKMAN"

    @Volatile
    var lastWidgetArtist: String = "TAP DECK TO LOAD"

    @Volatile
    var lastWidgetIsPlaying: Boolean = false

    @Volatile
    var lastWidgetLyricLine: String = ""

    @Volatile
    var lastWidgetRepeatMode: Int = 0

    val notificationShuffleToggleEvents = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 4)

    val widgetFavoriteToggleEvents = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 4)

    private val _detectedAutoEqProfileId = MutableStateFlow<String?>(null)
    val detectedAutoEqProfileId: StateFlow<String?> = _detectedAutoEqProfileId.asStateFlow()

    fun publishDetectedAccessory(
        accessoryName: String?,
        autoEqProfileId: String?,
        btHeadroomDb: Float,
        batteryPercent: Int? = _bluetoothBatteryPercent.value
    ) {
        connectedAccessoryName = accessoryName
        bluetoothHeadroomGuardDb = btHeadroomDb
        _detectedAutoEqProfileId.value = autoEqProfileId
        publishBluetoothBattery(if (accessoryName != null || btHeadroomDb < 0f) batteryPercent else null)
    }

    private val _serviceSettingsRevision = MutableStateFlow(0)
    val serviceSettingsRevision: StateFlow<Int> = _serviceSettingsRevision.asStateFlow()

    fun notifyServiceSettingsChanged() {
        _serviceSettingsRevision.update { it + 1 }
    }

    // Non-destructive live auditioning bitmasks for the 5-band Parametric EQ (not saved to presets).
    private val _parametricSoloMask = MutableStateFlow(0)
    val parametricSoloMaskFlow: StateFlow<Int> = _parametricSoloMask.asStateFlow()

    private val _parametricMuteMask = MutableStateFlow(0)
    val parametricMuteMaskFlow: StateFlow<Int> = _parametricMuteMask.asStateFlow()

    @Volatile
    var parametricSoloMask: Int = 0
        private set

    @Volatile
    var parametricMuteMask: Int = 0
        private set

    fun toggleParametricSolo(bandIndex: Int) {
        if (bandIndex !in 0..4) return
        val bit = 1 shl bandIndex
        val next = parametricSoloMask xor bit
        parametricSoloMask = next
        _parametricSoloMask.value = next
    }

    fun toggleParametricMute(bandIndex: Int) {
        if (bandIndex !in 0..4) return
        val bit = 1 shl bandIndex
        val next = parametricMuteMask xor bit
        parametricMuteMask = next
        _parametricMuteMask.value = next
    }

    fun clearParametricAudition() {
        parametricSoloMask = 0
        parametricMuteMask = 0
        _parametricSoloMask.value = 0
        _parametricMuteMask.value = 0
    }

    /**
     * Reference-counted UI foreground telemetry state so Activity recreation / config changes
     * can never leave uiTelemetryActive stuck at false while the app is visible.
     */
    private val foregroundActivityCount = AtomicInteger(0)

    private val _uiTelemetryActiveFlow = MutableStateFlow(true)
    val uiTelemetryActiveFlow: StateFlow<Boolean> = _uiTelemetryActiveFlow.asStateFlow()

    @Volatile
    var uiTelemetryActive: Boolean = true
        set(value) {
            field = value
            _uiTelemetryActiveFlow.value = value
        }

    fun onUiForegrounded() {
        foregroundActivityCount.incrementAndGet()
        uiTelemetryActive = true
        notifyServiceSettingsChanged()
    }

    fun onUiBackgrounded() {
        val remaining = foregroundActivityCount.decrementAndGet().coerceAtLeast(0)
        if (remaining == 0) {
            foregroundActivityCount.set(0)
            uiTelemetryActive = false
            notifyServiceSettingsChanged()
        }
    }

    private val _oscilloscopeActiveFlow = MutableStateFlow(false)
    val oscilloscopeActiveFlow: StateFlow<Boolean> = _oscilloscopeActiveFlow.asStateFlow()

    /**
     * Enabled only while the full-screen CRT Oscilloscope overlay is visible.
     * Setting this true also wakes CyberPlaybackService to disable hardware offload immediately.
     */
    @Volatile
    var oscilloscopeActive: Boolean = false
        set(value) {
            field = value
            _oscilloscopeActiveFlow.value = value
            if (value) {
                notifyServiceSettingsChanged()
            }
        }

    fun updateDspConfig(transform: (DspConfig) -> DspConfig) {
        _dspConfig.update { prev ->
            val next = transform(prev)
            currentConfigSnapshot = next
            next
        }
    }

    fun setDspConfig(config: DspConfig) {
        currentConfigSnapshot = config
        _dspConfig.value = config
    }

    /**
     * Zero-allocation lock-free live telemetry buffers read directly by 60-120fps VSync Canvas
     * visualizers, VU meters, and CRT Oscilloscope without causing Jetpack Compose recompositions.
     */
    val liveSpectrumTargets: FloatArray = FloatArray(32)
    val livePeakTargets: FloatArray = FloatArray(32)

    val liveOscLeft: FloatArray = FloatArray(LIVE_OSC_SAMPLES)
    val liveOscRight: FloatArray = FloatArray(LIVE_OSC_SAMPLES)

    @Volatile
    var liveOscPhaseCorrelation: Float = 1f

    @Volatile
    var liveOscSequence: Long = 0L

    @Volatile
    var liveVuLeft: Float = 0f

    @Volatile
    var liveVuRight: Float = 0f

    @Volatile
    var liveClipLeft: Boolean = false

    @Volatile
    var liveClipRight: Boolean = false

    @Volatile
    var liveBassEnergy: Float = 0f

    @Volatile
    var liveAnalysisSequence: Long = 0L

    @Volatile
    var lastLivePublishElapsedNs: Long = 0L

    private val _audioStreamingFlow = MutableStateFlow(false)
    val audioStreamingFlow: StateFlow<Boolean> = _audioStreamingFlow.asStateFlow()

    fun setAudioStreaming(active: Boolean) {
        if (_audioStreamingFlow.value != active) {
            _audioStreamingFlow.value = active
        }
    }

    /**
     * Checks whether live PCM telemetry arrived recently. Tolerates small negative VSync clock skew
     * between Choreographer frame timestamps and audio-thread `System.nanoTime()` calls.
     */
    fun isLiveSignalFresh(nowNs: Long = System.nanoTime(), windowMs: Long = 280L): Boolean {
        val last = lastLivePublishElapsedNs
        if (last == 0L) return false
        val delta = nowNs - last
        val windowNs = windowMs * 1_000_000L
        return delta in -150_000_000L..windowNs
    }

    fun publishLiveFast(
        bands: FloatArray,
        peaks: FloatArray,
        vuLeft: Float,
        vuRight: Float,
        clipLeft: Boolean,
        clipRight: Boolean,
        bassEnergy: Float
    ) {
        val count = minOf(bands.size, liveSpectrumTargets.size)
        for (i in 0 until count) {
            liveSpectrumTargets[i] = bands[i]
            livePeakTargets[i] = peaks[i]
        }
        liveVuLeft = vuLeft
        liveVuRight = vuRight
        liveClipLeft = clipLeft
        liveClipRight = clipRight
        liveBassEnergy = bassEnergy
        lastLivePublishElapsedNs = System.nanoTime()
        liveAnalysisSequence += 1L
        setAudioStreaming(true)
    }

    fun publishLiveOscilloscope(
        left: FloatArray,
        right: FloatArray,
        phaseCorrelation: Float
    ) {
        val count = minOf(left.size, right.size, LIVE_OSC_SAMPLES)
        System.arraycopy(left, 0, liveOscLeft, 0, count)
        System.arraycopy(right, 0, liveOscRight, 0, count)
        liveOscPhaseCorrelation = phaseCorrelation.coerceIn(-1f, 1f)
        lastLivePublishElapsedNs = System.nanoTime()
        liveOscSequence += 1L
        setAudioStreaming(true)
    }

    fun clearLiveFast() {
        for (i in liveSpectrumTargets.indices) {
            liveSpectrumTargets[i] = 0f
            livePeakTargets[i] = 0f
        }
        liveOscLeft.fill(0f)
        liveOscRight.fill(0f)
        liveOscPhaseCorrelation = 1f
        liveVuLeft = 0f
        liveVuRight = 0f
        liveClipLeft = false
        liveClipRight = false
        liveBassEnergy = 0f
        lastLivePublishElapsedNs = 0L
        liveAnalysisSequence += 1L
        liveOscSequence += 1L
        setAudioStreaming(false)
    }

    fun publishAnalysis(
        spectrum: List<Float>,
        peaks: List<Float>,
        oscLeft: List<Float>?,
        oscRight: List<Float>?,
        vuLeft: Float,
        vuRight: Float,
        clipLeft: Boolean,
        clipRight: Boolean,
        bassEnergy: Float,
        sampleRateHz: Int,
        channels: Int,
        processingPath: String,
        appliedReplayGainDb: Float,
        phaseCorrelation: Float = 1f
    ) {
        _telemetry.update { current ->
            current.copy(
                spectrumBands = spectrum,
                peakHoldBands = peaks,
                oscilloscopeLeft = oscLeft ?: current.oscilloscopeLeft,
                oscilloscopeRight = oscRight ?: current.oscilloscopeRight,
                vuLeft = vuLeft,
                vuRight = vuRight,
                peakClipLeft = clipLeft,
                peakClipRight = clipRight,
                bassEnergy = bassEnergy,
                activeSampleRateHz = sampleRateHz,
                activeChannels = channels,
                processingPath = processingPath,
                activeReplayGainDb = appliedReplayGainDb,
                phaseCorrelation = phaseCorrelation
            )
        }
    }

    fun publishCodecInfo(
        codecLabel: String,
        sampleRateHz: Int? = null,
        channels: Int? = null,
        replayGainDb: Float? = null
    ) {
        if (replayGainDb != null || codecLabel != "ERR") {
            activeTrackReplayGainDb = replayGainDb
        }
        _telemetry.update { current ->
            current.copy(
                activeCodec = codecLabel,
                activeSampleRateHz = sampleRateHz?.takeIf { it > 0 } ?: current.activeSampleRateHz,
                activeChannels = channels?.takeIf { it > 0 } ?: current.activeChannels
            )
        }
    }

    fun publishOutputDevice(deviceLabel: String) {
        _telemetry.update { it.copy(outputDeviceLabel = deviceLabel) }
    }

    fun publishIdleDecay(spectrum: List<Float>, peaks: List<Float>) {
        val count = minOf(spectrum.size, liveSpectrumTargets.size)
        for (i in 0 until count) {
            liveSpectrumTargets[i] = spectrum[i]
            livePeakTargets[i] = peaks.getOrElse(i) { 0f }
        }
        for (i in 0 until LIVE_OSC_SAMPLES) {
            val l = liveOscLeft[i] * 0.72f
            val r = liveOscRight[i] * 0.72f
            liveOscLeft[i] = if (kotlin.math.abs(l) > 0.004f) l else 0f
            liveOscRight[i] = if (kotlin.math.abs(r) > 0.004f) r else 0f
        }
        liveVuLeft = (liveVuLeft * 0.72f).takeIf { it > 0.008f } ?: 0f
        liveVuRight = (liveVuRight * 0.72f).takeIf { it > 0.008f } ?: 0f
        liveClipLeft = false
        liveClipRight = false
        liveBassEnergy = (liveBassEnergy * 0.72f).takeIf { it > 0.008f } ?: 0f
        liveAnalysisSequence += 1L
        liveOscSequence += 1L
        if (liveVuLeft == 0f && liveVuRight == 0f && liveBassEnergy == 0f) {
            setAudioStreaming(false)
        }

        _telemetry.update { current ->
            val decayedOscL = if (oscilloscopeActive) {
                current.oscilloscopeLeft.map { if (kotlin.math.abs(it) > 0.005f) it * 0.72f else 0f }
            } else {
                current.oscilloscopeLeft
            }
            val decayedOscR = if (oscilloscopeActive) {
                current.oscilloscopeRight.map { if (kotlin.math.abs(it) > 0.005f) it * 0.72f else 0f }
            } else {
                current.oscilloscopeRight
            }
            current.copy(
                spectrumBands = spectrum,
                peakHoldBands = peaks,
                oscilloscopeLeft = decayedOscL,
                oscilloscopeRight = decayedOscR,
                vuLeft = (current.vuLeft * 0.8f).takeIf { it > 0.01f } ?: 0f,
                vuRight = (current.vuRight * 0.8f).takeIf { it > 0.01f } ?: 0f,
                peakClipLeft = false,
                peakClipRight = false,
                bassEnergy = (current.bassEnergy * 0.8f).takeIf { it > 0.01f } ?: 0f
            )
        }
    }
}
