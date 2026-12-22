package com.example.ui.components

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.example.audio.AudioEngineBus
import kotlin.math.roundToInt

/**
 * Calibrated tactile intensity profiles for Neo Player's hardware haptic engine.
 */
enum class HapticStrength(val id: String, val label: String, val scale: Float) {
    OFF("off", "OFF", 0f),
    LIGHT("light", "CRISP", 0.48f),
    MEDIUM("medium", "TACTILE", 0.78f),
    HEAVY("heavy", "MECH", 1.0f);

    companion object {
        fun fromId(id: String?): HapticStrength = entries.firstOrNull { it.id == id } ?: MEDIUM
    }
}

/**
 * Audiophile hardware haptic feedback engine:
 * - Uses Android 11+ (API 30+) [VibrationEffect.Composition] hardware primitives (`PRIMITIVE_CLICK`,
 *   `PRIMITIVE_TICK`, `PRIMITIVE_LOW_TICK`, `PRIMITIVE_THUD`, `PRIMITIVE_QUICK_RISE`) when supported.
 * - Falls back to amplitude-calibrated [VibrationEffect.createWaveform] / [VibrationEffect.createOneShot]
 *   envelopes on API 26–29 and standard [View.performHapticFeedback] on legacy/non-vibrator devices.
 * - Throttles continuous slider/waveform scrub detents so dragging feels like a precision analog encoder.
 */
class CyberHapticController(
    context: Context,
    private val view: View
) {
    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Exception) {
        null
    }

    private val hasHardwareVibrator: Boolean = try {
        vibrator?.hasVibrator() == true
    } catch (_: Exception) {
        false
    }

    private val hasAmplitudeControl: Boolean = try {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && vibrator?.hasAmplitudeControl() == true
    } catch (_: Exception) {
        false
    }

    private val supportsClickPrimitive: Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && hasHardwareVibrator && try {
            vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK) == true
        } catch (_: Exception) {
            false
        }

    private val supportsTickPrimitive: Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && hasHardwareVibrator && try {
            vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK) == true
        } catch (_: Exception) {
            false
        }

    private val supportsSwitchPrimitives: Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hasHardwareVibrator && try {
            vibrator?.areAllPrimitivesSupported(
                VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                VibrationEffect.Composition.PRIMITIVE_CLICK
            ) == true
        } catch (_: Exception) {
            false
        }

    private val supportsThudPrimitive: Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hasHardwareVibrator && try {
            vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_THUD) == true
        } catch (_: Exception) {
            false
        }

    private var lastTickMs: Long = 0L

    private fun activeScale(): Float {
        if (!AudioEngineBus.hapticsEnabled) return 0f
        return AudioEngineBus.hapticStrength.scale
    }

    /** Crisp mechanical micro-switch tap (buttons, chips, skip next/prev). */
    fun click() {
        val scale = activeScale()
        if (scale <= 0f) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsClickPrimitive) {
            vibrateEffect(
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, (0.72f * scale).coerceIn(0.15f, 1f))
                    .compose()
            )
            return
        }
        if (vibrateOneShot(durationMs = 11L, amplitude = scaleAmp(155, scale))) return
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    /** Ultra-sharp rotary encoder detent (sliders, waveform scrubbing, tab selection). */
    fun tick() {
        val scale = activeScale()
        if (scale <= 0f) return
        val now = SystemClock.uptimeMillis()
        if (now - lastTickMs < 26L) return
        lastTickMs = now

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsTickPrimitive) {
            vibrateEffect(
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, (0.58f * scale).coerceIn(0.12f, 1f))
                    .compose()
            )
            return
        }
        if (vibrateOneShot(durationMs = 7L, amplitude = scaleAmp(105, scale))) return
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    /** Two-stage tactile cassette toggle switch snap (switches, Chronos, Pure Direct). */
    fun heavyToggle() {
        val scale = activeScale()
        if (scale <= 0f) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supportsSwitchPrimitives) {
            vibrateEffect(
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, (0.55f * scale).coerceIn(0.15f, 1f))
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, (0.95f * scale).coerceIn(0.25f, 1f), 18)
                    .compose()
            )
            return
        }
        if (vibrateWaveform(
                timings = longArrayOf(0L, 10L, 20L, 16L),
                amplitudes = intArrayOf(0, scaleAmp(120, scale), 0, scaleAmp(220, scale))
            )
        ) return
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    /** Punchy cassette deck transport thunk (Play/Pause, artwork swipe track change). */
    fun transportSnap() {
        val scale = activeScale()
        if (scale <= 0f) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supportsThudPrimitive && supportsClickPrimitive) {
            vibrateEffect(
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, (0.68f * scale).coerceIn(0.2f, 1f))
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, (0.88f * scale).coerceIn(0.25f, 1f), 14)
                    .compose()
            )
            return
        }
        if (vibrateWaveform(
                timings = longArrayOf(0L, 14L, 16L, 12L),
                amplitudes = intArrayOf(0, scaleAmp(175, scale), 0, scaleAmp(215, scale))
            )
        ) return
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    /** Authentic lub-dub double heartbeat pulse (Pixel Heart favorite activation). */
    fun heartBeat() {
        val scale = activeScale()
        if (scale <= 0f) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supportsThudPrimitive && supportsClickPrimitive) {
            vibrateEffect(
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, (0.62f * scale).coerceIn(0.2f, 1f))
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, (1.0f * scale).coerceIn(0.3f, 1f), 72)
                    .compose()
            )
            return
        }
        if (vibrateWaveform(
                timings = longArrayOf(0L, 16L, 68L, 24L),
                amplitudes = intArrayOf(0, scaleAmp(155, scale), 0, scaleAmp(245, scale))
            )
        ) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        }
    }

    /** Ascending confirmation double-tap (EQ preset applied, cache purged, settings saved). */
    fun confirm() {
        val scale = activeScale()
        if (scale <= 0f) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsTickPrimitive && supportsClickPrimitive) {
            vibrateEffect(
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, (0.55f * scale).coerceIn(0.15f, 1f))
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, (0.90f * scale).coerceIn(0.25f, 1f), 38)
                    .compose()
            )
            return
        }
        if (vibrateWaveform(
                timings = longArrayOf(0L, 9L, 36L, 14L),
                amplitudes = intArrayOf(0, scaleAmp(125, scale), 0, scaleAmp(215, scale))
            )
        ) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        }
    }

    /** Heavy mechanical double-thud (Factory Reset, Reset Flat, destructive action). */
    fun warning() {
        val scale = activeScale()
        if (scale <= 0f) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supportsThudPrimitive) {
            vibrateEffect(
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, (0.85f * scale).coerceIn(0.25f, 1f))
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, (0.95f * scale).coerceIn(0.3f, 1f), 55)
                    .compose()
            )
            return
        }
        if (vibrateWaveform(
                timings = longArrayOf(0L, 22L, 48L, 26L),
                amplitudes = intArrayOf(0, scaleAmp(210, scale), 0, scaleAmp(245, scale))
            )
        ) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.performHapticFeedback(HapticFeedbackConstants.REJECT)
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
    }

    private fun scaleAmp(base: Int, scale: Float): Int {
        return (base * scale).roundToInt().coerceIn(28, 255)
    }

    private fun vibrateEffect(effect: VibrationEffect): Boolean {
        if (!hasHardwareVibrator || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return try {
            vibrator?.vibrate(effect)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun vibrateOneShot(durationMs: Long, amplitude: Int): Boolean {
        if (!hasHardwareVibrator || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val amp = if (hasAmplitudeControl) amplitude else VibrationEffect.DEFAULT_AMPLITUDE
        return vibrateEffect(VibrationEffect.createOneShot(durationMs, amp))
    }

    private fun vibrateWaveform(timings: LongArray, amplitudes: IntArray): Boolean {
        if (!hasHardwareVibrator || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val effect = if (hasAmplitudeControl) {
            VibrationEffect.createWaveform(timings, amplitudes, -1)
        } else {
            VibrationEffect.createWaveform(timings, -1)
        }
        return vibrateEffect(effect)
    }
}

@Composable
fun rememberCyberHaptics(): CyberHapticController {
    val context = LocalContext.current
    val view = LocalView.current
    return remember(context, view) { CyberHapticController(context.applicationContext, view) }
}
