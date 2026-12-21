package com.example.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Dual-stage ITU-R BS.1770 K-Weighting filter for accurate momentary & integrated LUFS metering.
 * Stage 1: Acoustic head-related pre-filter (High-Shelf ~+4 dB @ 1681.97 Hz, Q = 0.707175)
 * Stage 2: Revised Low-frequency B-weighting (RLB) High-Pass (@ 38.13547 Hz, Q = 0.500327)
 */
class KWeightingFilter(sampleRateHz: Int = 48_000) {
    private var s1b0 = 1.0
    private var s1b1 = 0.0
    private var s1b2 = 0.0
    private var s1a1 = 0.0
    private var s1a2 = 0.0

    private var s2b0 = 1.0
    private var s2b1 = 0.0
    private var s2b2 = 0.0
    private var s2a1 = 0.0
    private var s2a2 = 0.0

    private var s1z1 = 0.0
    private var s1z2 = 0.0
    private var s2z1 = 0.0
    private var s2z2 = 0.0

    private var configuredRate = 0

    init {
        configure(sampleRateHz)
    }

    fun configure(sampleRateHz: Int) {
        val sr = sampleRateHz.coerceIn(8_000, 384_000)
        if (sr == configuredRate) return
        configuredRate = sr
        val fs = sr.toDouble()

        // Stage 1: Pre-filter high-shelf (ITU-R BS.1770-4 analog prototype bilinear transform)
        val f0Shelf = 1681.974450955533
        val gainDb = 3.999843853973347
        val qShelf = 0.7071752369554196
        val k1 = tan(PI * f0Shelf / fs)
        val vh = 10.0.pow(gainDb / 20.0)
        val vb = vh.pow(0.4996667741545416)
        val a0Shelf = 1.0 + k1 / qShelf + k1 * k1
        s1b0 = (vh + vb * k1 / qShelf + k1 * k1) / a0Shelf
        s1b1 = 2.0 * (k1 * k1 - vh) / a0Shelf
        s1b2 = (vh - vb * k1 / qShelf + k1 * k1) / a0Shelf
        s1a1 = 2.0 * (k1 * k1 - 1.0) / a0Shelf
        s1a2 = (1.0 - k1 / qShelf + k1 * k1) / a0Shelf

        // Stage 2: RLB High-pass weighting filter
        val f0Hp = 38.13547087602444
        val qHp = 0.5003270373238773
        val k2 = tan(PI * f0Hp / fs)
        val a0Hp = 1.0 + k2 / qHp + k2 * k2
        s2b0 = 1.0 / a0Hp
        s2b1 = -2.0 / a0Hp
        s2b2 = 1.0 / a0Hp
        s2a1 = 2.0 * (k2 * k2 - 1.0) / a0Hp
        s2a2 = (1.0 - k2 / qHp + k2 * k2) / a0Hp
    }

    fun reset() {
        s1z1 = 0.0
        s1z2 = 0.0
        s2z1 = 0.0
        s2z2 = 0.0
    }

    fun process(sample: Float): Float {
        val x = sample.toDouble()
        val y1 = s1b0 * x + s1z1
        s1z1 = s1b1 * x - s1a1 * y1 + s1z2
        s1z2 = s1b2 * x - s1a2 * y1

        val y2 = s2b0 * y1 + s2z1
        s2z1 = s2b1 * y1 - s2a1 * y2 + s2z2
        s2z2 = s2b2 * y1 - s2a2 * y2
        return y2.toFloat()
    }

    companion object {
        fun meanSquareToLufs(meanSquareSum: Double): Float {
            if (meanSquareSum <= 1e-10) return -70f
            return (-0.691 + 10.0 * log10(meanSquareSum)).toFloat().coerceIn(-70f, 0f)
        }
    }
}

/**
 * 4x oversampled Catmull-Rom Hermite cubic inter-sample True-Peak detector.
 * Accurately detects inter-sample overshoots that exceed sample-domain peaks by up to +3 dB
 * on loud masters and Bluetooth AAC/SBC streams. Zero heap allocations per sample.
 */
class HermiteTruePeakDetector {
    private var x0 = 0f
    private var x1 = 0f
    private var x2 = 0f

    fun reset() {
        x0 = 0f
        x1 = 0f
        x2 = 0f
    }

    /**
     * Pushes sample [x3] and returns the maximum absolute amplitude among the sample
     * and 3 cubic-interpolated sub-samples (t = 0.25, 0.50, 0.75) between x1 and x2.
     */
    fun pushAndPeak(x3: Float): Float {
        val a0 = -0.5f * x0 + 1.5f * x1 - 1.5f * x2 + 0.5f * x3
        val a1 = x0 - 2.5f * x1 + 2.0f * x2 - 0.5f * x3
        val a2 = -0.5f * x0 + 0.5f * x2
        val a3 = x1

        val y25 = abs(((a0 * 0.25f + a1) * 0.25f + a2) * 0.25f + a3)
        val y50 = abs(((a0 * 0.50f + a1) * 0.50f + a2) * 0.50f + a3)
        val y75 = abs(((a0 * 0.75f + a1) * 0.75f + a2) * 0.75f + a3)

        val peak = max(max(abs(x2), abs(x3)), max(y25, max(y50, y75)))
        x0 = x1
        x1 = x2
        x2 = x3
        return peak
    }
}

/**
 * Equal-power crossfade curve helper guaranteeing constant perceived acoustic power:
 * `fadeOutGain^2 + fadeInGain^2 == 1.0` across the entire transition window.
 */
object DualCrossfadeEngine {
    fun equalPowerOutGain(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return cos(p * (PI * 0.5)).toFloat()
    }

    fun equalPowerInGain(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return sin(p * (PI * 0.5)).toFloat()
    }

    fun estimateCrestFactorDb(peaks: List<Float>): Float? {
        if (peaks.size < 8) return null
        var maxPeak = 0f
        var sumSq = 0.0
        var count = 0
        for (p in peaks) {
            val a = abs(p).coerceIn(0f, 1f)
            if (a > 0.01f) {
                if (a > maxPeak) maxPeak = a
                sumSq += (a * a).toDouble()
                count++
            }
        }
        if (count < 4 || maxPeak <= 0.02f) return null
        val rms = sqrt(sumSq / count.toDouble())
        if (rms <= 1e-4) return null
        return (20.0 * log10(maxPeak.toDouble() / rms)).toFloat().coerceIn(0f, 24f)
    }
}
