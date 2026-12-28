package com.example.audio

import android.os.Process
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.model.DspConfig
import com.example.util.HardwareProfile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Audiophile 32-bit Floating-Point / 64-bit Double Internal DSP AudioProcessor for Media3.
 *
 * Key audio integrity & performance features:
 * - Pre-allocated, power-of-two aligned 32-bit Float DSP working buffers (zero per-block GC stalls)
 * - Optional native AudioTrack sample-rate alignment (e.g., 48000 Hz) using a 2-pole Butterworth
 *   anti-aliasing filter + 4-point Hermite cubic interpolator with continuous cross-buffer state
 * - Residual partial-frame byte buffering so 16/24/32-bit PCM alignment can never drift
 * - Stereo-linked true-peak brickwall limiter + asymptotic soft-knee preventing clipping/screeching
 * - Zero-gain EQ band skipping, Pure Direct fast-path, and lifecycle-gated FFT/oscilloscope telemetry
 */
@OptIn(UnstableApi::class)
class CyberDspAudioProcessor(
    @Volatile private var preferFloatOutput: Boolean = false,
    @Volatile private var targetOutputSampleRateHz: Int = 0,
    preferredBlockFrames: Int = 2048,
    @Volatile private var preserveStandardRates: Boolean = false
) : BaseAudioProcessor() {

    companion object {
        private const val MAX_LOOKAHEAD_SAMPLES = 512
    }

    @Volatile
    private var audioThreadBoosted = false

    @Volatile
    private var supportedHardwareRates: IntArray = IntArray(0)

    fun updateTargetOutputSampleRate(rateHz: Int) {
        if (rateHz == 0 || rateHz in 44100..192000) {
            targetOutputSampleRateHz = rateHz
        }
    }

    fun updateOutputCapabilities(
        targetRateHz: Int,
        hardwareRates: IntArray,
        preferFloat: Boolean
    ) {
        if (targetRateHz == 0 || targetRateHz in 44100..192000) {
            targetOutputSampleRateHz = targetRateHz
        }
        supportedHardwareRates = hardwareRates.copyOf()
        preferFloatOutput = preferFloat
    }

    private val numBands = DspConfig.EQ_FREQUENCIES_HZ.size
    private val leftFilters = Array(numBands) { BiquadFilter() }
    private val rightFilters = Array(numBands) { BiquadFilter() }
    private val activeBandIndices = IntArray(numBands)
    private var activeBandCount = 0
    private var maxEqBoostDb = 0f

    // 5-band 64-bit Parametric / AutoEQ headphone calibration filters
    private val maxParametricBands = 5
    private val paraLeftFilters = Array(maxParametricBands) { BiquadFilter() }
    private val paraRightFilters = Array(maxParametricBands) { BiquadFilter() }
    private val activeParaIndices = IntArray(maxParametricBands)
    private var activeParaCount = 0
    private var maxParaBoostDb = 0f
    private var lastConfiguredParaBands: List<com.example.model.ParametricBand> = emptyList()
    private var lastConfiguredSoloMask: Int = 0
    private var lastConfiguredMuteMask: Int = 0

    // 2-pole Butterworth anti-aliasing low-pass filters for clean downsampling (e.g., 96/192kHz -> 48kHz)
    private val antiAliasL = BiquadFilter()
    private val antiAliasR = BiquadFilter()

    private var lastConfiguredGains: List<Float> = emptyList()
    private var inputSampleRate: Int = 48000
    private var outputSampleRate: Int = 48000
    private var outputEncoding: Int = C.ENCODING_PCM_16BIT

    // Aligned 32-bit Float DSP working buffers (power-of-two sized, reused across blocks)
    // 7 history frames [0..6] + decoded frames [7..7+frameCount) for 8-tap Blackman-Harris sinc
    private var initialFloatCapacity = nextPowerOfTwo(preferredBlockFrames.coerceIn(512, 16384))
    private var paddedInL = FloatArray(initialFloatCapacity + 8)
    private var paddedInR = FloatArray(initialFloatCapacity + 8)
    private var workL = FloatArray(initialFloatCapacity)
    private var workR = FloatArray(initialFloatCapacity)

    // 3ms stereo-linked Look-Ahead True-Peak Limiter ring buffer (zero per-block allocation)
    private val lookAheadL = FloatArray(MAX_LOOKAHEAD_SAMPLES)
    private val lookAheadR = FloatArray(MAX_LOOKAHEAD_SAMPLES)
    private val lookAheadPeak = FloatArray(MAX_LOOKAHEAD_SAMPLES)
    private var lookAheadLen = 144
    private var lookAheadIdx = 0
    private var lookAheadMaxPeak = 0f
    private var prevLimiterInL = 0f
    private var prevLimiterInR = 0f

    // Night Mode Dynamic Range Compressor (DRC) state: smooth RMS follower + upward/downward gain
    private var drcEnvSq = 0.0005f
    private var drcGain = 1.0f

    // Exact rational phase accumulator for drift-free windowed sinc / Hermite sample-rate alignment
    private var resamplePhaseNum: Long = 0L
    private var resampleInStep: Long = 1L
    private var resampleOutDenom: Long = 1L

    // Residual byte guard for unaligned incoming PCM chunks (max 8 ch * 4 bytes = 32 bytes)
    private val residualBytes = ByteArray(64)
    private var residualByteCount = 0
    private val residualScratch = ByteBuffer.allocate(64).order(ByteOrder.nativeOrder())

    // BS2B / Bauer crossfeed state: low-pass shelf + ~260µs interaural time delay (ITD) ring buffer
    private val crossfeedDelayCap = 64
    private val crossfeedDelayL = FloatArray(crossfeedDelayCap)
    private val crossfeedDelayR = FloatArray(crossfeedDelayCap)
    private var crossfeedDelayIdx = 0
    private var crossfeedLpL = 0f
    private var crossfeedLpR = 0f

    // Fast LCG + 2nd-order noise-shaping feedback state for TPDF dithering (PCM_16BIT)
    private var ditherSeed = 0x1234567
    private var ditherErrL1 = 0f
    private var ditherErrL2 = 0f
    private var ditherErrR1 = 0f
    private var ditherErrR2 = 0f

    // 5 Hz DC-offset blocker + optional 20 Hz Butterworth sub-sonic rumble HPF (NaN/Inf guarded)
    private val dcAndSubSonic = DcBlockerAndSubSonicStage(48_000)

    // Bass Mono (< 120 Hz Side HPF) + Mid/Side tilt stage (NaN/Inf guarded)
    private val bassMonoMidSide = BassMonoAndMidSideStage(48_000)
    private val bassMonoOut = FloatArray(2)
    private var currentMidSideBalance = 0f

    // 2x oversampling previous-sample history for anti-aliased tape warmth saturation
    private var prevWarmthInL = 0f
    private var prevWarmthInR = 0f

    // Psychoacoustic Sub-Bass Harmonic Exciter state (< 95 Hz tap -> soft harmonics -> clean blend)
    private var exciterLpL = 0f
    private var exciterLpR = 0f
    private var currentSubBassExciter = 0f

    // Mid-Side Stereo Air/Presence High-Shelf EQ (6.5 kHz on Side channel only)
    private val sideHighShelf = BiquadFilter()
    private var lastConfiguredSideShelfDb = 0f

    // Dual-stage ITU-R BS.1770 K-Weighting filters & 4x Hermite cubic true-peak detectors
    private val kWeightL = KWeightingFilter(48_000)
    private val kWeightR = KWeightingFilter(48_000)
    private val truePeakL = HermiteTruePeakDetector()
    private val truePeakR = HermiteTruePeakDetector()
    private var smoothedLufs = -60f
    private var abMatchGain = 1.0f
    private var lastDspGainEstimate = 1.0f
    private var lastKWeightSr = 48_000

    private val loudnessContour = LoudnessContourStage(48_000)
    private val deEsser = DeEsserStage(48_000)
    private val deEsserOut = FloatArray(2)
    private val microRamp = AnalogMicroRamp(48_000, rampMs = 80f)

    private val fft = RealTimeFft(fftSize = 2048, bandCount = 32)
    private val fftRingL = FloatArray(2048)
    private val fftRingR = FloatArray(2048)
    private val fftOrderedL = FloatArray(2048)
    private val fftOrderedR = FloatArray(2048)
    private val liveBandScratch = FloatArray(32)
    private val livePeakScratch = FloatArray(32)
    private var fftWriteIndex = 0

    // Real-time stereo oscilloscope capture rings (512 samples for rock-steady zero-crossing trigger)
    private val oscRingL = FloatArray(512)
    private val oscRingR = FloatArray(512)
    private val liveOscLScratch = FloatArray(AudioEngineBus.LIVE_OSC_SAMPLES)
    private val liveOscRScratch = FloatArray(AudioEngineBus.LIVE_OSC_SAMPLES)
    private var oscWriteIndex = 0
    private var oscDecimCounter = 0

    private var lastLivePublishNs = 0L
    private var lastFlowPublishNs = 0L

    private var smoothedVuL = 0f
    private var smoothedVuR = 0f

    // Smooth DSP parameter followers to eliminate zipper noise during live slider adjustments
    private var currentPreamp = 1f
    private var currentWidth = 1f
    private var currentWarmth = 0f
    private var currentReplayGainLinear = 1f
    private var currentReplayGainDb = 0f
    private var adaptiveRmsEnvelope = 0.18f
    private var currentSleepFade = 1f
    private var currentCrossfade = 1f
    private var currentFineVolume = 1f
    private var currentBalance = 0f
    private var limiterGain = 1f
    private var smoothedPhaseCorr = 1f
    private var flushFadeTotal = 0
    private var flushFadePos = 0

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.sampleRate <= 0 || inputAudioFormat.channelCount <= 0) {
            return AudioFormat.NOT_SET
        }
        val encoding = inputAudioFormat.encoding
        if (encoding != C.ENCODING_PCM_8BIT &&
            encoding != C.ENCODING_PCM_16BIT &&
            encoding != C.ENCODING_PCM_24BIT &&
            encoding != C.ENCODING_PCM_24BIT_BIG_ENDIAN &&
            encoding != C.ENCODING_PCM_32BIT &&
            encoding != C.ENCODING_PCM_32BIT_BIG_ENDIAN &&
            encoding != C.ENCODING_PCM_FLOAT
        ) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }

        val newInputRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        val dacRates = supportedHardwareRates
        val newOutputRate = when {
            inputAudioFormat.channelCount != 2 -> newInputRate
            AudioEngineBus.usbDacDirectRateEnabled && dacRates.isNotEmpty() -> {
                when {
                    newInputRate in dacRates -> newInputRate
                    else -> dacRates.firstOrNull { it >= newInputRate } ?: dacRates.last()
                }
            }
            preserveStandardRates && (newInputRate == 44100 || newInputRate == 48000) -> newInputRate
            targetOutputSampleRateHz > 0 -> targetOutputSampleRateHz.coerceIn(44100, 192000)
            else -> newInputRate
        }

        if (newInputRate != inputSampleRate || newOutputRate != outputSampleRate) {
            inputSampleRate = newInputRate
            outputSampleRate = newOutputRate
            lookAheadLen = (outputSampleRate * 0.003).roundToInt().coerceIn(32, MAX_LOOKAHEAD_SAMPLES)
            val g = DspResampler.gcd(inputSampleRate.toLong(), outputSampleRate.toLong())
            resampleInStep = inputSampleRate.toLong() / g
            resampleOutDenom = outputSampleRate.toLong() / g
            resetProcessingState()
        } else {
            lookAheadLen = (outputSampleRate * 0.003).roundToInt().coerceIn(32, MAX_LOOKAHEAD_SAMPLES)
            val g = DspResampler.gcd(inputSampleRate.toLong(), outputSampleRate.toLong())
            resampleInStep = inputSampleRate.toLong() / g
            resampleOutDenom = outputSampleRate.toLong() / g
        }

        if (inputSampleRate > outputSampleRate) {
            val aaCutoff = outputSampleRate * 0.44
            antiAliasL.configure(BiquadFilter.FilterType.LOW_PASS, inputSampleRate.toDouble(), aaCutoff, 0.0, 0.70710678)
            antiAliasR.configure(BiquadFilter.FilterType.LOW_PASS, inputSampleRate.toDouble(), aaCutoff, 0.0, 0.70710678)
        } else {
            antiAliasL.reset()
            antiAliasR.reset()
        }

        recomputeFilters(AudioEngineBus.currentConfigSnapshot, force = true)

        outputEncoding = if (preferFloatOutput) C.ENCODING_PCM_FLOAT else C.ENCODING_PCM_16BIT
        return AudioFormat(
            outputSampleRate,
            inputAudioFormat.channelCount,
            outputEncoding
        )
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!audioThreadBoosted) {
            audioThreadBoosted = true
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            } catch (_: Throwable) {
            }
        }
        val encoding = inputAudioFormat.encoding
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val bytesPerSample = when (encoding) {
            C.ENCODING_PCM_8BIT -> 1
            C.ENCODING_PCM_16BIT -> 2
            C.ENCODING_PCM_24BIT, C.ENCODING_PCM_24BIT_BIG_ENDIAN -> 3
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_32BIT_BIG_ENDIAN, C.ENCODING_PCM_FLOAT -> 4
            else -> {
                inputBuffer.position(inputBuffer.limit())
                return
            }
        }

        val remainingBytes = inputBuffer.remaining()
        if (remainingBytes <= 0) return

        val frameSizeBytes = bytesPerSample * channels
        val totalAvailableBytes = residualByteCount + remainingBytes
        val frameCount = totalAvailableBytes / frameSizeBytes
        if (frameCount <= 0) {
            if (residualByteCount + remainingBytes <= residualBytes.size) {
                inputBuffer.get(residualBytes, residualByteCount, remainingBytes)
                residualByteCount += remainingBytes
            } else {
                inputBuffer.position(inputBuffer.limit())
            }
            return
        }

        val config = AudioEngineBus.currentConfigSnapshot
        recomputeFilters(config, force = false)

        if (channels == 2) {
            processStereoAligned(inputBuffer, encoding, frameSizeBytes, frameCount, config)
        } else {
            processMultiOrMonoChannel(inputBuffer, encoding, channels, frameSizeBytes, frameCount, config)
        }
    }

    private fun processStereoAligned(
        inputBuffer: ByteBuffer,
        encoding: Int,
        frameSizeBytes: Int,
        frameCount: Int,
        config: DspConfig
    ) {
        val needsResample = inputSampleRate != outputSampleRate
        val maxOutFrames = if (needsResample) {
            ceil(frameCount.toDouble() * outputSampleRate.toDouble() / inputSampleRate.toDouble()).toInt() + 4
        } else {
            frameCount
        }
        ensureFloatBuffers(frameCount, maxOutFrames)

        // Stage 1: Decode PCM (16/24/32-bit/Float) into aligned 32-bit Float buffer [7 .. 7+frameCount)
        val decodeOffset = 7
        var framesDecoded = 0

        if (residualByteCount > 0) {
            val needed = frameSizeBytes - residualByteCount
            if (needed in 1..inputBuffer.remaining() && frameSizeBytes <= residualBytes.size) {
                inputBuffer.get(residualBytes, residualByteCount, needed)
                residualScratch.order(inputBuffer.order())
                residualScratch.clear()
                residualScratch.put(residualBytes, 0, frameSizeBytes)
                residualScratch.flip()
                paddedInL[decodeOffset] = sanitize(readNormalizedFloat(residualScratch, encoding))
                paddedInR[decodeOffset] = sanitize(readNormalizedFloat(residualScratch, encoding))
                framesDecoded = 1
            }
            residualByteCount = 0
        }

        val downsampleAa = inputSampleRate > outputSampleRate
        for (f in framesDecoded until frameCount) {
            val rawL = sanitize(readNormalizedFloat(inputBuffer, encoding))
            val rawR = sanitize(readNormalizedFloat(inputBuffer, encoding))
            paddedInL[decodeOffset + f] = rawL
            paddedInR[decodeOffset + f] = rawR
        }

        // Preserve any trailing partial-frame bytes cleanly for the next buffer
        val leftover = inputBuffer.remaining()
        if (leftover > 0 && leftover < frameSizeBytes && leftover <= residualBytes.size) {
            inputBuffer.get(residualBytes, 0, leftover)
            residualByteCount = leftover
        } else if (leftover > 0) {
            inputBuffer.position(inputBuffer.limit())
        }

        // Apply Butterworth anti-aliasing filter prior to downsampling (block-cached zero-volatile loop)
        if (downsampleAa) {
            antiAliasL.processBlock(paddedInL, decodeOffset, frameCount)
            antiAliasR.processBlock(paddedInR, decodeOffset, frameCount)
        }

        // Stage 2: Exact rational sample-rate alignment into 32-bit float DSP buffer `workL`/`workR`
        var outFrames = 0
        if (needsResample) {
            DspResampler.resampleStereo(
                paddedInL = paddedInL,
                paddedInR = paddedInR,
                workL = workL,
                workR = workR,
                frameCount = frameCount,
                decodeOffset = decodeOffset,
                phaseNum = resamplePhaseNum,
                inStep = resampleInStep,
                outDenom = resampleOutDenom,
                lightweight = HardwareProfile.current.useLightweightResampler
            ) { produced, nextPhase ->
                outFrames = produced
                resamplePhaseNum = nextPhase
            }
        } else {
            System.arraycopy(paddedInL, decodeOffset, workL, 0, frameCount)
            System.arraycopy(paddedInR, decodeOffset, workR, 0, frameCount)
            outFrames = frameCount
        }

        if (outFrames <= 0) return

        // Stage 3: 32-bit Float / 64-bit Double DSP processing + 3ms Look-Ahead True-Peak Limiter
        val abRaw = AudioEngineBus.abRawCompareSnapshot
        val bypass = config.pureDirectBypass || abRaw
        val eqOn = !bypass && config.eqEnabled && activeBandCount > 0
        val paraOn = !bypass && config.parametricEnabled && activeParaCount > 0
        val targetPreamp = if (bypass) 1f else 10.0.pow(config.preampDb / 20.0).toFloat()
        val targetWidth = if (bypass) 1f else config.stereoWidth.coerceIn(0f, 1.8f)
        val targetWarmth = if (bypass) 0f else config.tapeWarmth.coerceIn(0f, 1f)
        val targetExciter = if (bypass) 0f else config.subBassExciter.coerceIn(0f, 1f)
        val sideShelfActive = !bypass && abs(config.sideHighShelfDb) > 0.05f
        val targetBalance = if (bypass) 0f else config.channelBalance.coerceIn(-1f, 1f)
        val bassMonoOn = !bypass && config.bassMonoEnabled
        val targetMidSide = if (bypass) 0f else config.midSideBalance.coerceIn(-1f, 1f)
        val monoDownmix = !bypass && config.monoDownmix
        val targetFineVol = config.fineVolumeGain.coerceIn(0.05f, 1f)
        val crossfeed = if (bypass) 0f else config.crossfeedAmount.coerceIn(0f, 1f)
        val limiter = !bypass && config.softClipLimiter
        val nightDrc = !bypass && config.nightModeDrc
        val drcAttack = (1.0 - exp(-1.0 / (0.016 * outputSampleRate))).toFloat().coerceIn(0.0005f, 0.08f)
        val drcRelease = (1.0 - exp(-1.0 / (0.095 * outputSampleRate))).toFloat().coerceIn(0.0001f, 0.03f)
        val replayGainOn = !bypass && config.replayGainEnabled
        val explicitRgDb = ReplayGainSelector.resolveGainDb(
            mode = config.replayGainMode,
            trackGainDb = AudioEngineBus.activeTrackReplayGainDb,
            albumGainDb = AudioEngineBus.activeTrackAlbumReplayGainDb,
            isSequentialSameAlbum = AudioEngineBus.isSequentialSameAlbum
        )
        val loudnessContourOn = !bypass && config.loudnessContourEnabled
        val deEsserAmt = if (bypass) 0f else config.deEsserAmount.coerceIn(0f, 1f)
        if (!bypass && AudioEngineBus.pendingMicroRampFadeIn) {
            AudioEngineBus.pendingMicroRampFadeIn = false
            microRamp.triggerFadeInFromZero()
        } else if (bypass && AudioEngineBus.pendingMicroRampFadeIn) {
            AudioEngineBus.pendingMicroRampFadeIn = false
        }
        val targetSleepFade = AudioEngineBus.sleepFadeGain.coerceIn(0f, 1f)
        val targetCrossfade = AudioEngineBus.crossfadeGain.coerceIn(0f, 1f)
        val scopeOn = AudioEngineBus.oscilloscopeActive
        val telemetryOn = AudioEngineBus.uiTelemetryActive || scopeOn
        val outputFloat = outputEncoding == C.ENCODING_PCM_FLOAT

        val targetRgDb = if (!replayGainOn) {
            0f
        } else if (explicitRgDb != null) {
            (explicitRgDb + (config.replayGainTargetDb + 14.0f)).coerceIn(-10f, 6f)
        } else {
            val envDb = (20.0 * log10(adaptiveRmsEnvelope.coerceAtLeast(0.004f).toDouble())).toFloat()
            // Cap automatic boost to +3 dB so quiet intros never slam +8 dB into loud drops
            (config.replayGainTargetDb - envDb).coerceIn(-8f, 3f)
        }
        val targetRgLinear = if (replayGainOn) 10.0.pow(targetRgDb / 20.0).toFloat() else 1f

        val isLossyTrack = AudioEngineBus.activeTrackIsLossy
        val lossyIspHeadroom = if (!bypass && isLossyTrack && AudioEngineBus.lossyHeadroomGuard) 0.93325f else 1.0f // -0.6 dB ISP guard for MP3/lossy masters
        val oemAndBtGuardDb = if (!bypass) {
            (com.example.util.HardwareProfile.current.oemHeadroomGuardDb +
                AudioEngineBus.bluetoothHeadroomGuardDb +
                AudioEngineBus.dolbyAtmosHeadroomGuardDb)
                .coerceIn(-1.8f, 0f)
        } else 0f
        // Automatic EQ + AutoEQ positive boost headroom protection prevents heavy Bass/V-Shape + AutoEQ
        // stacking from slamming loud 0 dBFS masters into distortion/crackling.
        val stackedBoostDb = if (!bypass && limiter) {
            val eqBoost = if (eqOn) maxEqBoostDb else 0f
            val paraBoost = if (paraOn) maxParaBoostDb else 0f
            (eqBoost + paraBoost).coerceAtLeast(0f)
        } else 0f
        val autoEqHeadroomDb = if (stackedBoostDb > 1.0f) {
            (-stackedBoostDb * 0.45f).coerceAtLeast(-5.0f)
        } else 0f
        val totalGuardDb = oemAndBtGuardDb + autoEqHeadroomDb
        val oemAndBtHeadroom = if (totalGuardDb < -0.01f) {
            10.0.pow(totalGuardDb / 20.0).toFloat()
        } else 1.0f
        val combinedProtectionHeadroom = lossyIspHeadroom * oemAndBtHeadroom
        if (!abRaw && !config.pureDirectBypass) {
            lastDspGainEstimate = (targetPreamp * targetRgLinear * combinedProtectionHeadroom).coerceIn(0.35f, 1.0f)
        }
        val targetAbMatch = if (abRaw) lastDspGainEstimate else 1.0f
        val lpAlpha = (4398.0 / (outputSampleRate + 4398.0)).toFloat().coerceIn(0.02f, 0.35f)
        val rampStep = 0.008f
        val rgRampStep = 0.0008f
        val laLen = lookAheadLen.coerceIn(32, MAX_LOOKAHEAD_SAMPLES)
        val limiterAttack = (1.0 - exp(-1.0 / (laLen * 0.20))).toFloat().coerceIn(0.03f, 0.55f)
        val limiterRelease = (1.0 - exp(-1.0 / (0.085 * outputSampleRate))).toFloat().coerceIn(0.0001f, 0.01f)
        val limiterCeiling = 0.94f
        val oscDecimFactor = (outputSampleRate / 22050).coerceIn(1, 4)

        var sumSqIn = 0f
        var sumSqL = 0f
        var sumSqR = 0f
        var sumProdLR = 0f
        var kSumSq = 0.0
        var peakL = 0f
        var peakR = 0f

        // Stage 3A: Pre-EQ gain staging (Pre-Amp, ReplayGain, MP3 ISP + OEM/BT AAC Headroom Guard) + Biquad EQ
        if (!bypass) {
            for (i in 0 until outFrames) {
                currentPreamp += (targetPreamp - currentPreamp) * rampStep
                currentReplayGainLinear += (targetRgLinear - currentReplayGainLinear) * rgRampStep
                currentReplayGainDb += (targetRgDb - currentReplayGainDb) * rgRampStep
                val l0 = workL[i]
                val r0 = workR[i]
                if (replayGainOn && explicitRgDb == null) {
                    sumSqIn += 0.5f * (l0 * l0 + r0 * r0)
                }
                val combinedGain = currentPreamp * currentReplayGainLinear * combinedProtectionHeadroom
                workL[i] = l0 * combinedGain
                workR[i] = r0 * combinedGain
            }

            if (eqOn) {
                for (idx in 0 until activeBandCount) {
                    val b = activeBandIndices[idx]
                    leftFilters[b].processBlock(workL, 0, outFrames)
                    rightFilters[b].processBlock(workR, 0, outFrames)
                }
            }

            if (paraOn) {
                for (idx in 0 until activeParaCount) {
                    val b = activeParaIndices[idx]
                    paraLeftFilters[b].processBlock(workL, 0, outFrames)
                    paraRightFilters[b].processBlock(workR, 0, outFrames)
                }
            }
        }

        val subSonicOn = config.subSonicFilterEnabled
        val exciterLpAlpha = (1.0 - exp(-2.0 * Math.PI * 95.0 / outputSampleRate.coerceAtLeast(8000))).toFloat().coerceIn(0.002f, 0.2f)

        // Stage 3B: Stereo field, Mid-Side air EQ, Sub-Bass exciter, DC blocker, 2x oversampled warmth, 3ms Look-Ahead Limiter
        for (i in 0 until outFrames) {
            currentWidth += (targetWidth - currentWidth) * rampStep
            currentWarmth += (targetWarmth - currentWarmth) * rampStep
            currentSubBassExciter += (targetExciter - currentSubBassExciter) * rampStep
            currentBalance += (targetBalance - currentBalance) * rampStep
            currentMidSideBalance += (targetMidSide - currentMidSideBalance) * rampStep
            currentFineVolume += (targetFineVol - currentFineVolume) * rampStep
            currentSleepFade += (targetSleepFade - currentSleepFade) * 0.004f
            currentCrossfade += (targetCrossfade - currentCrossfade) * 0.006f
            abMatchGain += (targetAbMatch - abMatchGain) * 0.008f

            var l = workL[i]
            var r = workR[i]

            if (!bypass) {
                if (monoDownmix) {
                    val m = (l + r) * 0.5f
                    l = m
                    r = m
                } else {
                    if (crossfeed > 0.005f) {
                        val itdSamples = (outputSampleRate * 0.00026).roundToInt().coerceIn(8, crossfeedDelayCap - 1)
                        val readDelayIdx = (crossfeedDelayIdx - itdSamples + crossfeedDelayCap) and (crossfeedDelayCap - 1)
                        crossfeedLpL += lpAlpha * (l - crossfeedLpL)
                        crossfeedLpR += lpAlpha * (r - crossfeedLpR)
                        crossfeedDelayL[crossfeedDelayIdx] = crossfeedLpL
                        crossfeedDelayR[crossfeedDelayIdx] = crossfeedLpR
                        val delayedCrossL = crossfeedDelayL[readDelayIdx]
                        val delayedCrossR = crossfeedDelayR[readDelayIdx]
                        crossfeedDelayIdx = (crossfeedDelayIdx + 1) and (crossfeedDelayCap - 1)
                        val blend = crossfeed * 0.30f
                        val directAtten = 1f - blend * 0.42f
                        val newL = l * directAtten + delayedCrossR * blend
                        val newR = r * directAtten + delayedCrossL * blend
                        l = newL
                        r = newR
                    }

                    if (sideShelfActive || abs(currentWidth - 1f) > 0.005f) {
                        val mid = (l + r) * 0.5f
                        var side = (l - r) * 0.5f * currentWidth
                        if (sideShelfActive) {
                            side = sideHighShelf.process(side)
                        }
                        l = mid + side
                        r = mid - side
                    }

                    if (bassMonoOn || abs(currentMidSideBalance) > 0.005f) {
                        bassMonoMidSide.processStereo(l, r, bassMonoOn, currentMidSideBalance, bassMonoOut)
                        l = bassMonoOut[0]
                        r = bassMonoOut[1]
                    }
                }

                // Psychoacoustic Sub-Bass Harmonic Exciter: generates crisp 2nd/3rd harmonics from <95 Hz
                if (currentSubBassExciter > 0.005f) {
                    exciterLpL += exciterLpAlpha * (l - exciterLpL)
                    exciterLpR += exciterLpAlpha * (r - exciterLpR)
                    val drive = 1.0f + currentSubBassExciter * 3.0f
                    val harmL = fastTanh(exciterLpL * drive) - exciterLpL
                    val harmR = fastTanh(exciterLpR * drive) - exciterLpR
                    val blend = currentSubBassExciter * 0.42f
                    l += harmL * blend
                    r += harmR * blend
                }

                // 5 Hz DC-offset blocker + optional 20 Hz Butterworth sub-sonic rumble filter
                l = dcAndSubSonic.processLeft(l, subSonicOn)
                r = dcAndSubSonic.processRight(r, subSonicOn)

                if (abs(currentBalance) > 0.005f) {
                    // Equal-power / smooth channel balance (-1 = Left, +1 = Right)
                    val gainL = if (currentBalance > 0f) (1f - currentBalance).coerceIn(0f, 1f) else 1f
                    val gainR = if (currentBalance < 0f) (1f + currentBalance).coerceIn(0f, 1f) else 1f
                    l *= gainL
                    r *= gainR
                }

                if (currentWarmth > 0.005f) {
                    // 2x oversampled asymmetric tape saturation to reduce high-frequency aliasing harmonics
                    val drive = 1.0f + currentWarmth * 2.4f
                    val normTanh = 1.0f / fastTanh(drive)
                    val bias = 0.04f * currentWarmth
                    val dcOffset = fastTanh(bias) * normTanh

                    val midL = (prevWarmthInL + l) * 0.5f
                    val midR = (prevWarmthInR + r) * 0.5f
                    prevWarmthInL = l
                    prevWarmthInR = r

                    val satL0 = fastTanh(midL * drive + bias) * normTanh - dcOffset
                    val satL1 = fastTanh(l * drive + bias) * normTanh - dcOffset
                    val satR0 = fastTanh(midR * drive + bias) * normTanh - dcOffset
                    val satR1 = fastTanh(r * drive + bias) * normTanh - dcOffset
                    val satL = (satL0 + satL1) * 0.5f
                    val satR = (satR0 + satR1) * 0.5f

                    val mix = currentWarmth * 0.65f
                    val invMix = 1f - mix
                    l = l * invMix + satL * mix
                    r = r * invMix + satR * mix
                } else {
                    prevWarmthInL = l
                    prevWarmthInR = r
                }

                if (loudnessContourOn) {
                    loudnessContour.updateForVolume(currentFineVolume)
                    l = loudnessContour.processLeft(l)
                    r = loudnessContour.processRight(r)
                }

                if (deEsserAmt > 0.005f) {
                    deEsser.processStereo(l, r, deEsserAmt, deEsserOut)
                    l = deEsserOut[0]
                    r = deEsserOut[1]
                }

                if (nightDrc) {
                    // Night Mode Dynamic Range Compressor (DRC):
                    // Smoothly lifts quiet whispers (+4.5 dB max) and tames sudden loud transients (-14 dBFS, 3.2:1)
                    val instSq = 0.5f * (l * l + r * r)
                    val coeff = if (instSq > drcEnvSq) drcAttack else drcRelease
                    drcEnvSq += (instSq - drcEnvSq) * coeff
                    val rms = kotlin.math.sqrt(drcEnvSq.coerceAtLeast(1e-7f))
                    val rmsDb = (20.0 * log10(rms.toDouble())).toFloat()
                    val targetGainDb = when {
                        rmsDb > -14f -> -((rmsDb + 14f) * (1f - 1f / 3.2f))
                        rmsDb in -54f..-26f -> ((-26f - rmsDb) * 0.24f).coerceIn(0f, 4.5f)
                        else -> 0f
                    }
                    val targetDrcGain = 10.0.pow(targetGainDb / 20.0).toFloat().coerceIn(0.35f, 1.68f)
                    val gStep = if (targetDrcGain < drcGain) drcAttack else drcRelease
                    drcGain += (targetDrcGain - drcGain) * gStep
                    l *= drcGain
                    r *= drcGain
                } else if (abs(drcGain - 1f) > 0.001f) {
                    drcGain += (1f - drcGain) * 0.005f
                    l *= drcGain
                    r *= drcGain
                }

                if (limiter) {
                    // 3ms Stereo-Linked Look-Ahead True-Peak Limiter (4x Hermite cubic inter-sample peak detection)
                    val ispL = truePeakL.pushAndPeak(l)
                    val ispR = truePeakR.pushAndPeak(r)
                    val truePeak = max(ispL, ispR)
                    prevLimiterInL = l
                    prevLimiterInR = r

                    val readIdx = (lookAheadIdx + 1) % laLen
                    val delayedL = lookAheadL[readIdx]
                    val delayedR = lookAheadR[readIdx]
                    val evictedPeak = lookAheadPeak[lookAheadIdx]

                    lookAheadL[lookAheadIdx] = l
                    lookAheadR[lookAheadIdx] = r
                    lookAheadPeak[lookAheadIdx] = truePeak
                    lookAheadIdx = readIdx

                    if (truePeak >= lookAheadMaxPeak) {
                        lookAheadMaxPeak = truePeak
                    } else if (evictedPeak >= lookAheadMaxPeak - 1e-6f) {
                        var m = 0f
                        for (k in 0 until laLen) {
                            val pk = lookAheadPeak[k]
                            if (pk > m) m = pk
                        }
                        lookAheadMaxPeak = m
                    }

                    val targetLimGain = if (lookAheadMaxPeak > limiterCeiling) {
                        limiterCeiling / lookAheadMaxPeak
                    } else {
                        1f
                    }
                    limiterGain = if (targetLimGain < limiterGain) {
                        limiterGain + (targetLimGain - limiterGain) * limiterAttack
                    } else {
                        limiterGain + (targetLimGain - limiterGain) * limiterRelease
                    }
                    // Monotone downward latch prevents per-sample gain jumping (zero intermod crackling)
                    val delayedPeak = max(abs(delayedL), abs(delayedR))
                    if (delayedPeak * limiterGain > limiterCeiling && delayedPeak > 1e-6f) {
                        val instantGain = (limiterCeiling / delayedPeak).coerceIn(0.05f, 1f)
                        if (instantGain < limiterGain) {
                            limiterGain = instantGain
                        }
                    }
                    l = softKneeGuard(delayedL * limiterGain)
                    r = softKneeGuard(delayedR * limiterGain)
                } else {
                    limiterGain = 1f
                    l = l.coerceIn(-1f, 1f)
                    r = r.coerceIn(-1f, 1f)
                }
            } else {
                limiterGain = 1f
                l = l.coerceIn(-1f, 1f)
                r = r.coerceIn(-1f, 1f)
            }

            // Smooth 4ms anti-click fade-in after flush/seek when DSP is active (skipped in bit-exact Pure Direct)
            val fadeGain = if (!bypass && flushFadePos < flushFadeTotal && flushFadeTotal > 0) {
                val g = flushFadePos.toFloat() / flushFadeTotal.toFloat()
                flushFadePos++
                g
            } else {
                1f
            }

            val microRampGain = if (bypass) 1f else microRamp.nextGain()
            val masterEnv = currentSleepFade * currentCrossfade * currentFineVolume * fadeGain * microRampGain *
                (if (abRaw || abMatchGain < 0.9995f) abMatchGain else 1f)
            if (masterEnv < 0.9995f) {
                l = sanitize(l * masterEnv)
                r = sanitize(r * masterEnv)
            }

            workL[i] = l
            workR[i] = r

            if (telemetryOn) {
                val absL = abs(l)
                val absR = abs(r)
                if (absL > peakL) peakL = absL
                if (absR > peakR) peakR = absR
                sumSqL += l * l
                sumSqR += r * r
                sumProdLR += l * r
                val kwL = kWeightL.process(l)
                val kwR = kWeightR.process(r)
                kSumSq += (kwL * kwL + kwR * kwR).toDouble()

                fftRingL[fftWriteIndex] = l
                fftRingR[fftWriteIndex] = r
                fftWriteIndex = (fftWriteIndex + 1) and 2047

                if (scopeOn) {
                    oscDecimCounter++
                    if (oscDecimCounter >= oscDecimFactor) {
                        oscDecimCounter = 0
                        oscRingL[oscWriteIndex] = l
                        oscRingR[oscWriteIndex] = r
                        oscWriteIndex = (oscWriteIndex + 1) and 511
                    }
                }
            }
        }

        // Stage 4: Write cleanly to Media3 output ByteBuffer (exact outFrames * 2 * outBytesPerSample)
        val outBytesPerSample = if (outputFloat) 4 else 2
        val outputBuffer = replaceOutputBuffer(outFrames * 2 * outBytesPerSample)
        val bitExactPassThrough = !outputFloat && !needsResample && bypass &&
            encoding == C.ENCODING_PCM_16BIT &&
            currentSleepFade >= 0.9995f &&
            currentCrossfade >= 0.9995f &&
            currentFineVolume >= 0.9995f &&
            !abRaw &&
            abMatchGain >= 0.9995f

        if (outputFloat) {
            for (i in 0 until outFrames) {
                outputBuffer.putFloat(workL[i])
                outputBuffer.putFloat(workR[i])
            }
        } else if (bitExactPassThrough) {
            for (i in 0 until outFrames) {
                outputBuffer.putShort((workL[i] * 32768f).roundToInt().coerceIn(-32768, 32767).toShort())
                outputBuffer.putShort((workR[i] * 32768f).roundToInt().coerceIn(-32768, 32767).toShort())
            }
        } else {
            for (i in 0 until outFrames) {
                outputBuffer.putShort(floatToPcm16NoiseShaped(workL[i], isLeft = true))
                outputBuffer.putShort(floatToPcm16NoiseShaped(workR[i], isLeft = false))
            }
        }
        outputBuffer.flip()

        if (replayGainOn && explicitRgDb == null) {
            val blockInRms = sqrt((sumSqIn / outFrames).coerceAtLeast(0f))
            if (blockInRms > 0.012f) {
                val envAlpha = if (blockInRms > adaptiveRmsEnvelope) 0.035f else 0.008f
                adaptiveRmsEnvelope = (adaptiveRmsEnvelope + envAlpha * (blockInRms - adaptiveRmsEnvelope))
                    .coerceIn(0.015f, 0.95f)
            }
        }

        if (telemetryOn) {
            val kMeanSq = (kSumSq / outFrames.coerceAtLeast(1)).coerceAtLeast(1e-10)
            val instLufs = KWeightingFilter.meanSquareToLufs(kMeanSq).coerceIn(-60f, 0f)
            smoothedLufs = smoothedLufs * 0.80f + instLufs * 0.20f
            AudioEngineBus.publishMomentaryLufs(smoothedLufs)

            val denom = sqrt((sumSqL * sumSqR).coerceAtLeast(0f))
            val rawCorr = if (denom > 1e-6f) (sumProdLR / denom).coerceIn(-1f, 1f) else 1f
            smoothedPhaseCorr = (smoothedPhaseCorr * 0.72f + rawCorr * 0.28f).coerceIn(-1f, 1f)
            AudioEngineBus.publishPhaseCorrelation(smoothedPhaseCorr)
            publishTelemetryThrottled(
                config = config,
                channels = 2,
                frameCount = outFrames,
                sumSqL = sumSqL,
                sumSqR = sumSqR,
                peakL = peakL,
                peakR = peakR,
                replayGainOn = replayGainOn,
                scopeOn = scopeOn,
                outputFloat = outputFloat,
                phaseCorrelation = smoothedPhaseCorr
            )
        }
    }

    private fun processMultiOrMonoChannel(
        inputBuffer: ByteBuffer,
        encoding: Int,
        channels: Int,
        frameSizeBytes: Int,
        frameCount: Int,
        config: DspConfig
    ) {
        val bypass = config.pureDirectBypass
        val eqOn = !bypass && channels == 1 && config.eqEnabled && activeBandCount > 0
        val paraOn = !bypass && channels == 1 && config.parametricEnabled && activeParaCount > 0
        val targetPreamp = if (bypass) 1f else 10.0.pow(config.preampDb / 20.0).toFloat()
        val targetFineVol = config.fineVolumeGain.coerceIn(0.05f, 1f)
        val targetCrossfade = AudioEngineBus.crossfadeGain.coerceIn(0f, 1f)
        val limiter = !bypass && config.softClipLimiter
        val replayGainOn = !bypass && config.replayGainEnabled
        val explicitRgDb = AudioEngineBus.activeTrackReplayGainDb
        val targetSleepFade = AudioEngineBus.sleepFadeGain.coerceIn(0f, 1f)
        val scopeOn = AudioEngineBus.oscilloscopeActive
        val telemetryOn = AudioEngineBus.uiTelemetryActive || scopeOn
        val outputFloat = outputEncoding == C.ENCODING_PCM_FLOAT

        val targetRgDb = if (!replayGainOn) {
            0f
        } else if (explicitRgDb != null) {
            (explicitRgDb + (config.replayGainTargetDb + 14.0f)).coerceIn(-10f, 6f)
        } else {
            val envDb = (20.0 * log10(adaptiveRmsEnvelope.coerceAtLeast(0.004f).toDouble())).toFloat()
            (config.replayGainTargetDb - envDb).coerceIn(-8f, 3f)
        }
        val targetRgLinear = if (replayGainOn) 10.0.pow(targetRgDb / 20.0).toFloat() else 1f
        val isLossyTrack = AudioEngineBus.activeTrackIsLossy
        val lossyIspHeadroom = if (!bypass && isLossyTrack && AudioEngineBus.lossyHeadroomGuard) 0.93325f else 1.0f
        val oemAndBtGuardDb = if (!bypass) {
            (com.example.util.HardwareProfile.current.oemHeadroomGuardDb +
                AudioEngineBus.bluetoothHeadroomGuardDb +
                AudioEngineBus.dolbyAtmosHeadroomGuardDb)
                .coerceIn(-1.8f, 0f)
        } else 0f
        val stackedBoostDb = if (!bypass && limiter && channels == 1) {
            ((if (eqOn) maxEqBoostDb else 0f) + (if (paraOn) maxParaBoostDb else 0f)).coerceAtLeast(0f)
        } else 0f
        val autoEqHeadroomDb = if (stackedBoostDb > 1.0f) (-stackedBoostDb * 0.45f).coerceAtLeast(-5.0f) else 0f
        val totalGuardDb = oemAndBtGuardDb + autoEqHeadroomDb
        val protectionHeadroom = lossyIspHeadroom * if (totalGuardDb < -0.01f) {
            10.0.pow(totalGuardDb / 20.0).toFloat()
        } else 1.0f

        val limiterRelease = (1.0 - exp(-1.0 / (0.085 * outputSampleRate))).toFloat().coerceIn(0.0001f, 0.01f)
        val limiterCeiling = 0.94f
        val oscDecimFactor = (outputSampleRate / 22050).coerceIn(1, 4)

        val outBytesPerSample = if (outputFloat) 4 else 2
        val outputBuffer = replaceOutputBuffer(frameCount * channels * outBytesPerSample)

        var sumSqIn = 0f
        var sumSqL = 0f
        var peakL = 0f
        var hasResidualFrame = false

        if (residualByteCount > 0) {
            val needed = frameSizeBytes - residualByteCount
            if (needed in 1..inputBuffer.remaining() && frameSizeBytes <= residualBytes.size) {
                inputBuffer.get(residualBytes, residualByteCount, needed)
                residualScratch.order(inputBuffer.order())
                residualScratch.clear()
                residualScratch.put(residualBytes, 0, frameSizeBytes)
                residualScratch.flip()
                hasResidualFrame = true
            }
            residualByteCount = 0
        }

        val frameSamples = FloatArray(channels)
        for (frame in 0 until frameCount) {
            val srcBuf = if (frame == 0 && hasResidualFrame) residualScratch else inputBuffer
            currentPreamp += (targetPreamp - currentPreamp) * 0.008f
            currentReplayGainLinear += (targetRgLinear - currentReplayGainLinear) * 0.0008f
            currentReplayGainDb += (targetRgDb - currentReplayGainDb) * 0.0008f
            currentFineVolume += (targetFineVol - currentFineVolume) * 0.008f
            currentSleepFade += (targetSleepFade - currentSleepFade) * 0.004f
            currentCrossfade += (targetCrossfade - currentCrossfade) * 0.006f

            val fadeGain = if (!bypass && flushFadePos < flushFadeTotal && flushFadeTotal > 0) {
                val g = flushFadePos.toFloat() / flushFadeTotal.toFloat()
                flushFadePos++
                g
            } else {
                1f
            }
            val combinedGain = currentPreamp * currentReplayGainLinear * protectionHeadroom
            val masterEnv = currentSleepFade * currentCrossfade * currentFineVolume * fadeGain

            var framePeak = 0f
            for (ch in 0 until channels) {
                val raw = sanitize(readNormalizedFloat(srcBuf, encoding))
                if (ch == 0 && replayGainOn && explicitRgDb == null) sumSqIn += raw * raw
                var s = raw
                if (!bypass) {
                    s *= combinedGain
                    if (eqOn) {
                        for (idx in 0 until activeBandCount) {
                            s = leftFilters[activeBandIndices[idx]].process(s)
                        }
                    }
                    if (paraOn) {
                        for (idx in 0 until activeParaCount) {
                            s = paraLeftFilters[activeParaIndices[idx]].process(s)
                        }
                    }
                    s = sanitize(s)
                }
                val ax = abs(s)
                if (ax > framePeak) framePeak = ax
                frameSamples[ch] = s
            }

            if (!bypass && limiter) {
                if (framePeak * limiterGain > limiterCeiling && framePeak > 1e-6f) {
                    val instantGain = (limiterCeiling / framePeak).coerceIn(0.05f, 1f)
                    if (instantGain < limiterGain) limiterGain = instantGain
                } else {
                    limiterGain += (1f - limiterGain) * limiterRelease
                }
            } else {
                limiterGain = 1f
            }

            var monoSum = 0f
            for (ch in 0 until channels) {
                var s = frameSamples[ch]
                s = if (!bypass && limiter) {
                    softKneeGuard(s * limiterGain)
                } else {
                    s.coerceIn(-1f, 1f)
                }
                if (masterEnv < 0.9995f) {
                    s = sanitize(s * masterEnv)
                }
                if (outputFloat) {
                    outputBuffer.putFloat(s)
                } else {
                    outputBuffer.putShort(floatToPcm16Dithered(s))
                }
                monoSum += s
            }
            if (telemetryOn) {
                val mono = monoSum / channels
                val absM = abs(mono)
                if (absM > peakL) peakL = absM
                sumSqL += mono * mono
                fftRingL[fftWriteIndex] = mono
                fftRingR[fftWriteIndex] = mono
                fftWriteIndex = (fftWriteIndex + 1) and 2047

                if (scopeOn) {
                    oscDecimCounter++
                    if (oscDecimCounter >= oscDecimFactor) {
                        oscDecimCounter = 0
                        oscRingL[oscWriteIndex] = mono
                        oscRingR[oscWriteIndex] = mono
                        oscWriteIndex = (oscWriteIndex + 1) and 511
                    }
                }
            }
        }

        if (inputBuffer.hasRemaining()) {
            val leftover = inputBuffer.remaining()
            if (leftover < frameSizeBytes && leftover <= residualBytes.size) {
                inputBuffer.get(residualBytes, 0, leftover)
                residualByteCount = leftover
            } else {
                inputBuffer.position(inputBuffer.limit())
            }
        }
        outputBuffer.flip()

        if (replayGainOn && explicitRgDb == null) {
            val blockInRms = sqrt((sumSqIn / frameCount).coerceAtLeast(0f))
            if (blockInRms > 0.012f) {
                val envAlpha = if (blockInRms > adaptiveRmsEnvelope) 0.035f else 0.008f
                adaptiveRmsEnvelope = (adaptiveRmsEnvelope + envAlpha * (blockInRms - adaptiveRmsEnvelope))
                    .coerceIn(0.015f, 0.95f)
            }
        }

        if (telemetryOn) {
            publishTelemetryThrottled(
                config = config,
                channels = channels,
                frameCount = frameCount,
                sumSqL = sumSqL,
                sumSqR = sumSqL,
                peakL = peakL,
                peakR = peakL,
                replayGainOn = replayGainOn,
                scopeOn = scopeOn,
                outputFloat = outputFloat
            )
        }
    }

    private fun publishTelemetryThrottled(
        config: DspConfig,
        channels: Int,
        frameCount: Int,
        sumSqL: Float,
        sumSqR: Float,
        peakL: Float,
        peakR: Float,
        replayGainOn: Boolean,
        scopeOn: Boolean,
        outputFloat: Boolean,
        phaseCorrelation: Float = 1f
    ) {
        val nowNs = System.nanoTime()
        val hwIntervalMs = HardwareProfile.current.telemetryIntervalMs
        val liveIntervalNs = (if (scopeOn) minOf(hwIntervalMs, 14L) else hwIntervalMs) * 1_000_000L
        if (lastLivePublishNs != 0L && nowNs >= lastLivePublishNs && (nowNs - lastLivePublishNs) < liveIntervalNs) return
        lastLivePublishNs = nowNs

        try {
            val rmsL = sqrt((sumSqL / frameCount).coerceAtLeast(0f)).coerceIn(0f, 1f)
            val rmsR = sqrt((sumSqR / frameCount).coerceAtLeast(0f)).coerceIn(0f, 1f)
            val meterL = max(rmsL * 1.48f, peakL * 0.88f).coerceIn(0f, 1f)
            val meterR = max(rmsR * 1.48f, peakR * 0.88f).coerceIn(0f, 1f)
            smoothedVuL = (if (meterL > smoothedVuL) meterL else smoothedVuL * 0.62f + meterL * 0.38f).coerceIn(0f, 1f)
            smoothedVuR = (if (meterR > smoothedVuR) meterR else smoothedVuR * 0.62f + meterR * 0.38f).coerceIn(0f, 1f)

            val tailLen = 2048 - fftWriteIndex
            System.arraycopy(fftRingL, fftWriteIndex, fftOrderedL, 0, tailLen)
            System.arraycopy(fftRingR, fftWriteIndex, fftOrderedR, 0, tailLen)
            if (fftWriteIndex > 0) {
                System.arraycopy(fftRingL, 0, fftOrderedL, tailLen, fftWriteIndex)
                System.arraycopy(fftRingR, 0, fftOrderedR, tailLen, fftWriteIndex)
            }
            val vizSens = AudioEngineBus.visualizerSensitivity.coerceIn(0.6f, 1.5f)
            val bass = fft.analyzeFastStereo(
                leftSamples = fftOrderedL,
                rightSamples = fftOrderedR,
                sampleRateHz = outputSampleRate,
                sensitivity = vizSens,
                outBands = liveBandScratch,
                outPeaks = livePeakScratch
            ).coerceIn(0f, 1f)

            val clipL = peakL >= 0.985f
            val clipR = peakR >= 0.985f
            AudioEngineBus.publishDspClip(clipL || clipR)

            // Immediate zero-allocation live feed for 60-120fps VSync Canvas visualizers
            AudioEngineBus.publishLiveFast(
                bands = liveBandScratch,
                peaks = livePeakScratch,
                vuLeft = smoothedVuL,
                vuRight = smoothedVuR,
                clipLeft = clipL,
                clipRight = clipR,
                bassEnergy = bass
            )

            // Zero-allocation live stereo oscilloscope feed at full 60-90Hz when CRT Scope is open
            if (scopeOn) {
                extractTriggeredOscilloscopeFast(liveOscLScratch, liveOscRScratch)
                AudioEngineBus.publishLiveOscilloscope(
                    left = liveOscLScratch,
                    right = liveOscRScratch,
                    phaseCorrelation = phaseCorrelation
                )
            }

            // Throttle StateFlow emissions (~48ms) so non-Canvas Compose badges stay lightweight
            val flowIntervalNs = 48L * 1_000_000L
            if (lastFlowPublishNs != 0L && nowNs >= lastFlowPublishNs && (nowNs - lastFlowPublishNs) < flowIntervalNs) return
            lastFlowPublishNs = nowNs

            val bands = ArrayList<Float>(liveBandScratch.size)
            val peaks = ArrayList<Float>(livePeakScratch.size)
            for (i in liveBandScratch.indices) {
                bands.add(liveBandScratch[i])
                peaks.add(livePeakScratch[i])
            }
            val oscPair = if (scopeOn) {
                val outL = ArrayList<Float>(liveOscLScratch.size)
                val outR = ArrayList<Float>(liveOscRScratch.size)
                for (i in liveOscLScratch.indices) {
                    outL.add(liveOscLScratch[i])
                    outR.add(liveOscRScratch[i])
                }
                outL to outR
            } else {
                null
            }

            val pathLabel = when {
                config.pureDirectBypass && outputFloat -> "DIRECT FLOAT32"
                config.pureDirectBypass -> "PURE DIRECT"
                abs(config.playbackSpeed - 1.0f) > 0.01f -> String.format(java.util.Locale.US, "SPEED %.2fX", config.playbackSpeed)
                config.nightModeDrc -> "NIGHT DRC + F32"
                config.parametricEnabled -> "AUTOEQ + F32"
                config.replayGainEnabled -> "FLOAT32 + RG"
                outputFloat -> "HI-RES FLOAT32"
                else -> "FLOAT32 DSP"
            }

            AudioEngineBus.publishAnalysis(
                spectrum = bands,
                peaks = peaks,
                oscLeft = oscPair?.first,
                oscRight = oscPair?.second,
                vuLeft = smoothedVuL,
                vuRight = smoothedVuR,
                clipLeft = clipL,
                clipRight = clipR,
                bassEnergy = bass,
                sampleRateHz = inputSampleRate,
                channels = channels,
                processingPath = pathLabel,
                appliedReplayGainDb = if (replayGainOn) currentReplayGainDb else 0f,
                phaseCorrelation = phaseCorrelation
            )
        } catch (_: Exception) {
            // Never allow telemetry failure to interrupt audio rendering
        }
    }

    private fun ensureFloatBuffers(inFrames: Int, maxOutFrames: Int) {
        val requiredPadded = inFrames + 8
        if (paddedInL.size < requiredPadded) {
            val nextSize = nextPowerOfTwo(requiredPadded)
            val newL = FloatArray(nextSize)
            val newR = FloatArray(nextSize)
            System.arraycopy(paddedInL, 0, newL, 0, 7)
            System.arraycopy(paddedInR, 0, newR, 0, 7)
            paddedInL = newL
            paddedInR = newR
        }
        if (workL.size < maxOutFrames) {
            val nextSize = nextPowerOfTwo(maxOutFrames)
            workL = FloatArray(nextSize)
            workR = FloatArray(nextSize)
        }
    }

    private fun nextPowerOfTwo(n: Int): Int {
        var v = n.coerceAtLeast(256) - 1
        v = v or (v shr 1)
        v = v or (v shr 2)
        v = v or (v shr 4)
        v = v or (v shr 8)
        v = v or (v shr 16)
        return v + 1
    }

    /**
     * Zero-allocation rising zero-crossing triggered stereo oscilloscope extractor with hysteresis
     * so CRT waveforms lock rock-steady without horizontal jitter.
     */
    private fun extractTriggeredOscilloscopeFast(outL: FloatArray, outR: FloatArray) {
        val sampleCount = minOf(outL.size, outR.size)
        val searchLimit = 512 - sampleCount
        var triggerOffset = -1
        var armed = false
        for (i in 0 until searchLimit) {
            val idx = (oscWriteIndex + i) and 511
            val s = (oscRingL[idx] + oscRingR[idx]) * 0.5f
            if (s <= -0.008f) {
                armed = true
            } else if (armed && s > 0.008f) {
                triggerOffset = i
                break
            }
        }
        if (triggerOffset < 0) {
            triggerOffset = 0
            for (i in 1 until searchLimit) {
                val prevIdx = (oscWriteIndex + i - 1) and 511
                val currIdx = (oscWriteIndex + i) and 511
                if (oscRingL[prevIdx] <= 0f && oscRingL[currIdx] > 0f) {
                    triggerOffset = i
                    break
                }
            }
        }
        for (k in 0 until sampleCount) {
            val idx = (oscWriteIndex + triggerOffset + k) and 511
            outL[k] = oscRingL[idx]
            outR[k] = oscRingR[idx]
        }
    }

    private fun readNormalizedFloat(buf: ByteBuffer, encoding: Int): Float {
        return when (encoding) {
            C.ENCODING_PCM_8BIT -> (((buf.get().toInt() and 0xFF) - 128).toFloat()) * (1f / 128f)
            C.ENCODING_PCM_16BIT -> buf.short.toFloat() * (1f / 32768f)
            C.ENCODING_PCM_24BIT -> {
                val b0 = buf.get().toInt() and 0xFF
                val b1 = buf.get().toInt() and 0xFF
                val b2 = buf.get().toInt()
                val sample24 = (b2 shl 16) or (b1 shl 8) or b0
                sample24.toFloat() * (1f / 8388608f)
            }
            C.ENCODING_PCM_24BIT_BIG_ENDIAN -> {
                val b2 = buf.get().toInt()
                val b1 = buf.get().toInt() and 0xFF
                val b0 = buf.get().toInt() and 0xFF
                val sample24 = (b2 shl 16) or (b1 shl 8) or b0
                sample24.toFloat() * (1f / 8388608f)
            }
            C.ENCODING_PCM_32BIT -> buf.int.toFloat() * (1f / 2147483648f)
            C.ENCODING_PCM_32BIT_BIG_ENDIAN -> {
                val b3 = buf.get().toInt()
                val b2 = buf.get().toInt() and 0xFF
                val b1 = buf.get().toInt() and 0xFF
                val b0 = buf.get().toInt() and 0xFF
                val sample32 = (b3 shl 24) or (b2 shl 16) or (b1 shl 8) or b0
                sample32.toFloat() * (1f / 2147483648f)
            }
            C.ENCODING_PCM_FLOAT -> buf.float
            else -> 0f
        }
    }

    private fun floatToPcm16Dithered(sample: Float): Short {
        ditherSeed = ditherSeed * 1664525 + 1013904223
        val r1 = ((ditherSeed ushr 16) and 0x7FFF) * (1f / 32768f)
        ditherSeed = ditherSeed * 1664525 + 1013904223
        val r2 = ((ditherSeed ushr 16) and 0x7FFF) * (1f / 32768f)
        val tpdf = (r1 - r2) * 0.5f
        val scaled = (sample * 32767f + tpdf).roundToInt().coerceIn(-32768, 32767)
        return scaled.toShort()
    }

    /**
     * 2nd-order E-weighted noise-shaped TPDF dither for PCM_16BIT output.
     * Pushes quantization noise energy smoothly out of the sensitive 1-5 kHz ear band.
     */
    internal fun floatToPcm16NoiseShaped(sample: Float, isLeft: Boolean): Short {
        val e1 = if (isLeft) ditherErrL1 else ditherErrR1
        val e2 = if (isLeft) ditherErrL2 else ditherErrR2
        val shaped = sample * 32767f + (1.2f * e1 - 0.35f * e2)
        ditherSeed = ditherSeed * 1664525 + 1013904223
        val r1 = ((ditherSeed ushr 16) and 0x7FFF) * (1f / 32768f)
        ditherSeed = ditherSeed * 1664525 + 1013904223
        val r2 = ((ditherSeed ushr 16) and 0x7FFF) * (1f / 32768f)
        val tpdf = (r1 - r2) * 0.5f
        val quant = (shaped + tpdf).roundToInt().coerceIn(-32768, 32767)
        val err = (shaped - quant.toFloat()).coerceIn(-1.5f, 1.5f)
        if (isLeft) {
            ditherErrL2 = e1
            ditherErrL1 = err
        } else {
            ditherErrR2 = e1
            ditherErrR1 = err
        }
        return quant.toShort()
    }

    private fun sanitize(x: Float): Float = if (x.isFinite()) x else 0f

    private fun fastTanh(x: Float): Float {
        if (x < -3f) return -1f
        if (x > 3f) return 1f
        val x2 = x * x
        return x * (27f + x2) / (27f + 9f * x2)
    }

    /**
     * Smooth asymptotic soft-knee safety clipper strictly bounded within [-0.995f, +0.995f].
     * Unlike hard clamps, has continuous first derivative and never produces flat-top aliasing screech.
     */
    private fun softKneeGuard(x: Float): Float {
        val threshold = 0.93f
        val ceiling = 0.992f
        val headroom = ceiling - threshold
        val ax = abs(x)
        if (ax <= threshold) return x
        val excess = ax - threshold
        val shaped = threshold + headroom * (excess / (excess + headroom))
        return if (x >= 0f) shaped else -shaped
    }

    private fun recomputeFilters(config: DspConfig, force: Boolean) {
        val gains = config.bandGainsDb
        val sr = outputSampleRate.toDouble()
        if (force || gains != lastConfiguredGains) {
            lastConfiguredGains = gains
            var activeCount = 0
            var peakBoost = 0f
            for (i in 0 until numBands) {
                val freq = DspConfig.EQ_FREQUENCIES_HZ[i].toDouble()
                val gainF = gains.getOrElse(i) { 0f }
                val gain = gainF.toDouble()
                val type = when (i) {
                    0 -> BiquadFilter.FilterType.LOW_SHELF
                    numBands - 1 -> BiquadFilter.FilterType.HIGH_SHELF
                    else -> BiquadFilter.FilterType.PEAKING
                }
                val q = if (i == 0 || i == numBands - 1) 0.72 else 1.41
                leftFilters[i].configure(type, sr, freq, gain, q)
                rightFilters[i].configure(type, sr, freq, gain, q)
                if (abs(gain) > 0.05 && freq < sr * 0.46) {
                    activeBandIndices[activeCount++] = i
                    if (gainF > peakBoost) peakBoost = gainF
                }
            }
            activeBandCount = activeCount
            maxEqBoostDb = peakBoost
        }

        val pBands = config.parametricBands
        val soloMask = AudioEngineBus.parametricSoloMask
        val muteMask = AudioEngineBus.parametricMuteMask
        if (force || pBands != lastConfiguredParaBands || soloMask != lastConfiguredSoloMask || muteMask != lastConfiguredMuteMask) {
            lastConfiguredParaBands = pBands
            lastConfiguredSoloMask = soloMask
            lastConfiguredMuteMask = muteMask
            var pCount = 0
            var peakParaBoost = 0f
            for (i in 0 until maxParametricBands) {
                val band = pBands.getOrNull(i)
                val bandActive = band != null && com.example.data.DspPresetCodec.isParametricBandActive(
                    bandIndex = i,
                    bandEnabled = band.enabled,
                    soloMask = soloMask,
                    muteMask = muteMask
                )
                if (bandActive && abs(band.gainDb) > 0.05f && band.freqHz.toDouble() < sr * 0.46) {
                    paraLeftFilters[i].configure(
                        BiquadFilter.FilterType.PEAKING,
                        sr,
                        band.freqHz.toDouble(),
                        band.gainDb.toDouble(),
                        band.q.toDouble()
                    )
                    paraRightFilters[i].configure(
                        BiquadFilter.FilterType.PEAKING,
                        sr,
                        band.freqHz.toDouble(),
                        band.gainDb.toDouble(),
                        band.q.toDouble()
                    )
                    activeParaIndices[pCount++] = i
                    if (band.gainDb > peakParaBoost) peakParaBoost = band.gainDb
                } else {
                    paraLeftFilters[i].configure(BiquadFilter.FilterType.PEAKING, sr, 1000.0, 0.0, 1.41)
                    paraRightFilters[i].configure(BiquadFilter.FilterType.PEAKING, sr, 1000.0, 0.0, 1.41)
                }
            }
            activeParaCount = pCount
            maxParaBoostDb = peakParaBoost
        }

        if (force || outputSampleRate != lastKWeightSr) {
            lastKWeightSr = outputSampleRate
            kWeightL.configure(outputSampleRate)
            kWeightR.configure(outputSampleRate)
        }
        val sideGainDb = config.sideHighShelfDb.coerceIn(-6f, 6f)
        if (force || abs(sideGainDb - lastConfiguredSideShelfDb) > 0.01f) {
            lastConfiguredSideShelfDb = sideGainDb
            if (abs(sideGainDb) > 0.05f && 6500.0 < sr * 0.46) {
                sideHighShelf.configure(BiquadFilter.FilterType.HIGH_SHELF, sr, 6500.0, sideGainDb.toDouble(), 0.72)
            } else {
                sideHighShelf.configure(BiquadFilter.FilterType.HIGH_SHELF, sr, 6500.0, 0.0, 0.72)
            }
        }
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        resetProcessingState()
    }

    private fun resetProcessingState() {
        for (i in 0 until numBands) {
            leftFilters[i].reset()
            rightFilters[i].reset()
        }
        for (i in 0 until maxParametricBands) {
            paraLeftFilters[i].reset()
            paraRightFilters[i].reset()
        }
        antiAliasL.reset()
        antiAliasR.reset()
        for (i in 0 until 7) {
            paddedInL[i] = 0f
            paddedInR[i] = 0f
        }
        lookAheadL.fill(0f)
        lookAheadR.fill(0f)
        lookAheadPeak.fill(0f)
        lookAheadIdx = 0
        lookAheadMaxPeak = 0f
        prevLimiterInL = 0f
        prevLimiterInR = 0f
        resamplePhaseNum = 0L
        residualByteCount = 0
        crossfeedLpL = 0f
        crossfeedLpR = 0f
        crossfeedDelayL.fill(0f)
        crossfeedDelayR.fill(0f)
        crossfeedDelayIdx = 0
        ditherErrL1 = 0f
        ditherErrL2 = 0f
        ditherErrR1 = 0f
        ditherErrR2 = 0f
        dcAndSubSonic.configure(outputSampleRate)
        dcAndSubSonic.reset()
        bassMonoMidSide.configure(outputSampleRate)
        bassMonoMidSide.reset()
        currentMidSideBalance = 0f
        prevWarmthInL = 0f
        prevWarmthInR = 0f
        exciterLpL = 0f
        exciterLpR = 0f
        sideHighShelf.reset()
        kWeightL.reset()
        kWeightR.reset()
        truePeakL.reset()
        truePeakR.reset()
        smoothedLufs = -60f
        abMatchGain = 1.0f
        lastDspGainEstimate = 1.0f
        loudnessContour.configure(outputSampleRate)
        loudnessContour.reset()
        deEsser.configure(outputSampleRate)
        deEsser.reset()
        microRamp.configure(outputSampleRate, rampMs = 80f)
        microRamp.reset()
        AudioEngineBus.publishDspClip(false)
        limiterGain = 1f
        drcEnvSq = 0.0005f
        drcGain = 1f
        lastLivePublishNs = 0L
        lastFlowPublishNs = 0L
        flushFadeTotal = (outputSampleRate * 0.004).roundToInt().coerceIn(32, 384)
        flushFadePos = 0
    }

    override fun onReset() {
        resetProcessingState()
        fftRingL.fill(0f)
        fftRingR.fill(0f)
        oscRingL.fill(0f)
        oscRingR.fill(0f)
        fftWriteIndex = 0
        oscWriteIndex = 0
        oscDecimCounter = 0
        smoothedVuL = 0f
        smoothedVuR = 0f
        adaptiveRmsEnvelope = 0.18f
        currentSleepFade = 1f
        currentCrossfade = 1f
        smoothedPhaseCorr = 1f
        AudioEngineBus.clearLiveFast()
    }
}
