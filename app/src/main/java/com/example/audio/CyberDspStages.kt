package com.example.audio

import com.example.model.ReplayGainMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Selects the effective ReplayGain adjustment according to [ReplayGainMode].
 * In AUTO mode, Album Gain is used during sequential album playback so intentional
 * quiet-vs-loud song dynamics inside the same album remain intact.
 */
object ReplayGainSelector {
    fun resolveGainDb(
        mode: ReplayGainMode,
        trackGainDb: Float?,
        albumGainDb: Float?,
        isSequentialSameAlbum: Boolean
    ): Float? {
        val validTrack = trackGainDb?.takeIf { it.isFinite() }
        val validAlbum = albumGainDb?.takeIf { it.isFinite() }
        return when (mode) {
            ReplayGainMode.TRACK -> validTrack ?: validAlbum
            ReplayGainMode.ALBUM -> validAlbum ?: validTrack
            ReplayGainMode.AUTO -> if (isSequentialSameAlbum) (validAlbum ?: validTrack) else (validTrack ?: validAlbum)
        }
    }
}

/**
 * Fletcher-Munson inspired dynamic loudness contour for low-volume listening.
 * Gently boosts 80 Hz low-shelf (up to +5.5 dB) and 10 kHz high-shelf (up to +3.5 dB)
 * as software fine volume falls below 0.70, keeping bass and air balanced at night.
 */
class LoudnessContourStage(sampleRateHz: Int = 48_000) {
    private var sr = sampleRateHz.coerceAtLeast(8_000)
    private var lowShelfL = ShelfBiquad()
    private var lowShelfR = ShelfBiquad()
    private var highShelfL = ShelfBiquad()
    private var highShelfR = ShelfBiquad()
    private var lastBoostFactor = -1f

    fun configure(sampleRateHz: Int) {
        val safeSr = sampleRateHz.coerceAtLeast(8_000)
        if (safeSr != sr) {
            sr = safeSr
            lastBoostFactor = -1f
        }
    }

    /** Returns normalized boost strength (0f..1f) for a given software volume gain (0.05..1.0). */
    fun computeBoostFactor(fineVolumeGain: Float): Float {
        val v = fineVolumeGain.coerceIn(0.05f, 1.0f)
        if (v >= 0.70f) return 0f
        return ((0.70f - v) / 0.65f).coerceIn(0f, 1f)
    }

    fun updateForVolume(fineVolumeGain: Float) {
        val factor = computeBoostFactor(fineVolumeGain)
        if (abs(factor - lastBoostFactor) < 0.015f) return
        lastBoostFactor = factor
        val lowDb = factor * 5.5
        val highDb = factor * 3.5
        lowShelfL.configureLowShelf(sr.toDouble(), 80.0, lowDb)
        lowShelfR.configureLowShelf(sr.toDouble(), 80.0, lowDb)
        highShelfL.configureHighShelf(sr.toDouble(), 10_000.0, highDb)
        highShelfR.configureHighShelf(sr.toDouble(), 10_000.0, highDb)
    }

    fun processLeft(x: Float): Float =
        if (lastBoostFactor <= 0.005f) x else highShelfL.process(lowShelfL.process(x))

    fun processRight(x: Float): Float =
        if (lastBoostFactor <= 0.005f) x else highShelfR.process(lowShelfR.process(x))

    fun reset() {
        lowShelfL.reset()
        lowShelfR.reset()
        highShelfL.reset()
        highShelfR.reset()
    }

    private class ShelfBiquad {
        private var b0 = 1.0
        private var b1 = 0.0
        private var b2 = 0.0
        private var a1 = 0.0
        private var a2 = 0.0
        private var z1 = 0.0
        private var z2 = 0.0

        fun configureLowShelf(sr: Double, freqHz: Double, gainDb: Double) {
            if (abs(gainDb) < 0.02) {
                b0 = 1.0; b1 = 0.0; b2 = 0.0; a1 = 0.0; a2 = 0.0
                return
            }
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * (freqHz / sr).coerceIn(0.001, 0.45)
            val cosW = cos(w0)
            val alpha = sin(w0) / 2.0 * sqrt(2.0)
            val sqrtA2Alpha = 2.0 * sqrt(a) * alpha
            val invA0 = 1.0 / ((a + 1.0) + (a - 1.0) * cosW + sqrtA2Alpha)
            b0 = a * ((a + 1.0) - (a - 1.0) * cosW + sqrtA2Alpha) * invA0
            b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW) * invA0
            b2 = a * ((a + 1.0) - (a - 1.0) * cosW - sqrtA2Alpha) * invA0
            a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW) * invA0
            a2 = ((a + 1.0) + (a - 1.0) * cosW - sqrtA2Alpha) * invA0
        }

        fun configureHighShelf(sr: Double, freqHz: Double, gainDb: Double) {
            if (abs(gainDb) < 0.02) {
                b0 = 1.0; b1 = 0.0; b2 = 0.0; a1 = 0.0; a2 = 0.0
                return
            }
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * (freqHz / sr).coerceIn(0.001, 0.45)
            val cosW = cos(w0)
            val alpha = sin(w0) / 2.0 * sqrt(2.0)
            val sqrtA2Alpha = 2.0 * sqrt(a) * alpha
            val invA0 = 1.0 / ((a + 1.0) - (a - 1.0) * cosW + sqrtA2Alpha)
            b0 = a * ((a + 1.0) + (a - 1.0) * cosW + sqrtA2Alpha) * invA0
            b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW) * invA0
            b2 = a * ((a + 1.0) + (a - 1.0) * cosW - sqrtA2Alpha) * invA0
            a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW) * invA0
            a2 = ((a + 1.0) - (a - 1.0) * cosW - sqrtA2Alpha) * invA0
        }

        fun process(x: Float): Float {
            val xd = x.toDouble()
            val y = b0 * xd + z1
            z1 = b1 * xd - a1 * y + z2
            z2 = b2 * xd - a2 * y
            return y.toFloat()
        }

        fun reset() {
            z1 = 0.0
            z2 = 0.0
        }
    }
}

/**
 * Dynamic sibilance controller (De-Esser) centered at 6.5 kHz.
 * Tracks harsh high-frequency energy using a lightweight 1-pole high-pass sidechain
 * and smoothly reduces excessive "s/sh/t" spikes without dulling the rest of the mix.
 */
class DeEsserStage(sampleRateHz: Int = 48_000) {
    private var sr = sampleRateHz.coerceAtLeast(8_000)
    private var hpCoeff = 0.0f
    private var prevInL = 0f
    private var prevInR = 0f
    private var hpL = 0f
    private var hpR = 0f
    private var env = 0f
    private var gainReduction = 1f
    private var attack = 0.1f
    private var release = 0.005f

    init {
        configure(sampleRateHz)
    }

    fun configure(sampleRateHz: Int) {
        sr = sampleRateHz.coerceAtLeast(8_000)
        hpCoeff = exp(-2.0 * PI * 5_800.0 / sr).toFloat().coerceIn(0.2f, 0.92f)
        attack = (1.0 - exp(-1.0 / (0.002 * sr))).toFloat().coerceIn(0.01f, 0.6f)
        release = (1.0 - exp(-1.0 / (0.045 * sr))).toFloat().coerceIn(0.0005f, 0.05f)
    }

    fun processStereo(l: Float, r: Float, amount: Float, outPair: FloatArray) {
        val amt = amount.coerceIn(0f, 1f)
        if (amt <= 0.005f) {
            outPair[0] = l
            outPair[1] = r
            return
        }
        hpL = hpCoeff * (hpL + l - prevInL)
        hpR = hpCoeff * (hpR + r - prevInR)
        prevInL = l
        prevInR = r

        val sideEnergy = 0.5f * (abs(hpL) + abs(hpR))
        val coeff = if (sideEnergy > env) attack else release
        env += (sideEnergy - env) * coeff

        val threshold = 0.16f - amt * 0.11f // lower threshold as amount rises
        val targetGain = if (env > threshold) {
            val excess = (env - threshold) / (threshold + 0.08f)
            (1f - excess * amt * 0.55f).coerceIn(0.45f, 1f)
        } else 1f
        gainReduction += (targetGain - gainReduction) * (if (targetGain < gainReduction) 0.25f else 0.02f)

        val attenuation = 1f - gainReduction
        outPair[0] = l - hpL * attenuation
        outPair[1] = r - hpR * attenuation
    }

    fun reset() {
        prevInL = 0f
        prevInR = 0f
        hpL = 0f
        hpR = 0f
        env = 0f
        gainReduction = 1f
    }
}

/**
 * Analog-style 80ms micro-ramp for smooth Play/Pause/Seek transitions.
 * Strictly bypassed when Pure Direct mode is active.
 */
class AnalogMicroRamp(sampleRateHz: Int = 48_000, rampMs: Float = 80f) {
    private var currentGain = 1.0f
    private var targetGain = 1.0f
    private var step = 1.0f / (sampleRateHz.coerceAtLeast(8_000) * (rampMs / 1000f)).coerceAtLeast(16f)

    fun configure(sampleRateHz: Int, rampMs: Float = 80f) {
        step = 1.0f / (sampleRateHz.coerceAtLeast(8_000) * (rampMs / 1000f)).coerceAtLeast(16f)
    }

    fun triggerFadeInFromZero() {
        currentGain = 0.0f
        targetGain = 1.0f
    }

    fun setTarget(target: Float) {
        targetGain = target.coerceIn(0f, 1f)
    }

    fun nextGain(): Float {
        if (abs(targetGain - currentGain) <= step) {
            currentGain = targetGain
        } else if (currentGain < targetGain) {
            currentGain += step
        } else {
            currentGain -= step
        }
        return currentGain
    }

    fun reset() {
        currentGain = 1.0f
        targetGain = 1.0f
    }
}
