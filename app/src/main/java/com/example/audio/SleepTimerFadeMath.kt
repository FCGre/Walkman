package com.example.audio

import kotlin.math.pow

enum class SleepFadeCurve(val id: String, val label: String) {
    LINEAR("linear", "LINEAR"),
    LOGARITHMIC("log", "LOG");

    companion object {
        fun fromId(id: String?): SleepFadeCurve =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: LOGARITHMIC
    }
}

/**
 * Computes normalized sleep-timer fade-out gain (0f..1f) from remaining ratio.
 * LOGARITHMIC uses a perceptual dB-like curve (progress^2.2) that feels far smoother to human ears.
 */
object SleepTimerFadeMath {
    fun computeGain(remainingRatio: Float, curve: SleepFadeCurve): Float {
        val r = remainingRatio.coerceIn(0f, 1f)
        if (r <= 0f) return 0f
        if (r >= 1f) return 1f
        return when (curve) {
            SleepFadeCurve.LINEAR -> r
            SleepFadeCurve.LOGARITHMIC -> r.toDouble().pow(2.2).toFloat().coerceIn(0f, 1f)
        }
    }
}
