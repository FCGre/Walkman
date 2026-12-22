package com.example.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mastering-grade Bass Mono (< 120 Hz) + Mid/Side balance stage.
 * - When [bassMonoEnabled] is true, filters the Side channel through a 2nd-order
 *   Butterworth high-pass filter at 120 Hz so sub-bass & kick energy stays perfectly
 *   centered (phase-safe on headphones, cars, and subwoofers) while highs keep full width.
 * - [midSideBalance] (-1f..+1f) smoothly tilts energy between Mid (center) and Side (stereo).
 * - Strictly NaN/Inf safe and allocation-free on the real-time audio thread.
 */
class BassMonoAndMidSideStage(sampleRateHz: Int = 48_000) {
    private var b0 = 1.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var a1 = 0.0
    private var a2 = 0.0
    private var z1Side = 0.0
    private var z2Side = 0.0
    private val outScratch = FloatArray(2)

    init {
        configure(sampleRateHz)
    }

    fun configure(sampleRateHz: Int, cutoffHz: Double = 120.0) {
        val sr = sampleRateHz.coerceAtLeast(8_000).toDouble()
        val fc = cutoffHz.coerceIn(40.0, 260.0)
        val w0 = 2.0 * PI * fc / sr
        val cosW = cos(w0)
        val sinW = sin(w0)
        val alpha = sinW / sqrt(2.0) // Butterworth Q = 0.7071
        val invA0 = 1.0 / (1.0 + alpha)
        b0 = ((1.0 + cosW) * 0.5) * invA0
        b1 = (-(1.0 + cosW)) * invA0
        b2 = ((1.0 + cosW) * 0.5) * invA0
        a1 = (-2.0 * cosW) * invA0
        a2 = (1.0 - alpha) * invA0
    }

    fun processStereo(
        rawL: Float,
        rawR: Float,
        bassMonoEnabled: Boolean,
        midSideBalance: Float,
        outLR: FloatArray = outScratch
    ): FloatArray {
        val l = if (rawL.isFinite()) rawL else 0f
        val r = if (rawR.isFinite()) rawR else 0f
        val ms = if (midSideBalance.isFinite()) midSideBalance.coerceIn(-1f, 1f) else 0f

        if (!bassMonoEnabled && abs(ms) < 0.005f) {
            outLR[0] = l
            outLR[1] = r
            return outLR
        }

        var mid = (l + r) * 0.5f
        var side = (l - r) * 0.5f

        if (bassMonoEnabled) {
            val xd = side.toDouble()
            var filteredSide = b0 * xd + z1Side
            z1Side = b1 * xd - a1 * filteredSide + z2Side
            z2Side = b2 * xd - a2 * filteredSide
            if (!filteredSide.isFinite() || !z1Side.isFinite() || !z2Side.isFinite()) {
                z1Side = 0.0
                z2Side = 0.0
                filteredSide = 0.0
            }
            side = filteredSide.toFloat()
        }

        if (abs(ms) >= 0.005f) {
            // Smooth complementary M/S tilt (-1 = focus center, +1 = open stereo)
            val midGain = if (ms > 0f) (1f - ms * 0.35f) else (1f - ms * 0.25f)
            val sideGain = if (ms >= 0f) (1f + ms * 0.55f) else (1f + ms * 0.85f)
            mid *= midGain
            side *= sideGain
        }

        val outL = mid + side
        val outR = mid - side
        outLR[0] = if (outL.isFinite()) outL else 0f
        outLR[1] = if (outR.isFinite()) outR else 0f
        return outLR
    }

    fun reset() {
        z1Side = 0.0
        z2Side = 0.0
    }
}
