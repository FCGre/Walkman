package com.example.util

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

enum class PerformanceMode(val id: String, val label: String) {
    AUTO("auto", "AUTO"),
    ULTRA("ultra", "ULTRA"),
    BALANCED("balanced", "BALANCED"),
    ECO("eco", "ECO");

    companion object {
        fun fromId(id: String?): PerformanceMode = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class PerformanceTier(val label: String) {
    ULTRA("ULTRA"),
    BALANCED("BALANCED"),
    ECO("ECO")
}

enum class OemFamily(
    val id: String,
    val badgeLabel: String,
    val tuningSummary: String
) {
    SAMSUNG(
        id = "samsung",
        badgeLabel = "SAMSUNG ONE UI",
        tuningSummary = "48kHz UHQ alignment, One UI buffer & thermal guard"
    ),
    XIAOMI(
        id = "xiaomi",
        badgeLabel = "XIAOMI HYPEROS",
        tuningSummary = "MIUI/HyperOS audio buffer floor & Mi Sound headroom guard"
    ),
    GENERIC(
        id = "generic",
        badgeLabel = "ANDROID NATIVE",
        tuningSummary = "Standard low-latency PCM & thermal adaptation"
    )
}

@Immutable
data class HardwareProfileState(
    val userMode: PerformanceMode = PerformanceMode.AUTO,
    val detectedTier: PerformanceTier = PerformanceTier.BALANCED,
    val effectiveTier: PerformanceTier = PerformanceTier.BALANCED,
    val totalRamGb: Float = 6.0f,
    val cpuCores: Int = 8,
    val isLowRamDevice: Boolean = false,
    val isPowerSaveActive: Boolean = false,
    val isThermalThrottled: Boolean = false,
    val isSevereThermal: Boolean = false,
    val isIgnoringBatteryOptimizations: Boolean = false,
    val oemFamily: OemFamily = OemFamily.GENERIC
) {
    val telemetryIntervalMs: Long
        get() = when (effectiveTier) {
            PerformanceTier.ULTRA -> 10L
            PerformanceTier.BALANCED -> 14L
            PerformanceTier.ECO -> 20L
        }

    val enableCrtScanlines: Boolean
        get() = effectiveTier != PerformanceTier.ECO

    val enablePulseAnimations: Boolean
        get() = effectiveTier != PerformanceTier.ECO

    val useLightweightResampler: Boolean
        get() = when (effectiveTier) {
            PerformanceTier.ULTRA -> false
            PerformanceTier.ECO -> true
            PerformanceTier.BALANCED -> cpuCores <= 4
        }

    val ioParallelism: Int
        get() = when {
            effectiveTier == PerformanceTier.ULTRA -> 4
            isLowRamDevice || cpuCores <= 4 || effectiveTier == PerformanceTier.ECO -> 2
            else -> 3
        }

    val coilMemoryPercent: Double
        get() = when {
            isLowRamDevice || totalRamGb <= 3.5f -> 0.12
            totalRamGb >= 8.0f -> 0.22
            else -> 0.17
        }

    val preferRgb565Thumbnails: Boolean
        get() = isLowRamDevice || totalRamGb <= 4.5f

    /**
     * OEM-calibrated PCM AudioTrack minimum buffer duration (microseconds).
     * - Samsung One UI: 160ms/220ms prevents screen-off & Doze audio clicks on Exynos/Snapdragon.
     * - Xiaomi MIUI/HyperOS: 180ms/240ms guards against aggressive background CPU scheduler jitter.
     * - Generic Android: 140ms standard / 200ms ECO.
     */
    val pcmMinBufferUs: Int
        get() {
            val constrained = isLowRamDevice || cpuCores <= 4 || effectiveTier == PerformanceTier.ECO
            return when (oemFamily) {
                OemFamily.SAMSUNG -> if (constrained) 220_000 else 160_000
                OemFamily.XIAOMI -> if (constrained) 240_000 else 180_000
                OemFamily.GENERIC -> if (constrained) 200_000 else 140_000
            }
        }

    val pcmMaxBufferUs: Int
        get() = when (oemFamily) {
            OemFamily.SAMSUNG -> 500_000
            OemFamily.XIAOMI -> 520_000
            OemFamily.GENERIC -> 450_000
        }

    /**
     * Subtle OEM mixer headroom guard (dB) to prevent inter-sample clipping and compressor pumping
     * inside Samsung UHQ/Dolby Atmos (-0.3 dB) and Xiaomi Mi Sound Enhancer / HyperOS (-0.6 dB).
     */
    val oemHeadroomGuardDb: Float
        get() = when (oemFamily) {
            OemFamily.SAMSUNG -> -0.3f
            OemFamily.XIAOMI -> -0.6f
            OemFamily.GENERIC -> 0f
        }

    val exoMaxBufferMs: Int
        get() = when (oemFamily) {
            OemFamily.XIAOMI -> if (isLowRamDevice || totalRamGb <= 3.5f) 36_000 else 65_000
            else -> if (isLowRamDevice || totalRamGb <= 3.5f) 30_000 else 60_000
        }
}

/**
 * Hardware-adaptive runtime monitor that inspects RAM, CPU core count, Android Media Performance Class,
 * OEM platform (Samsung One UI, Xiaomi MIUI/HyperOS), Battery Saver mode, and live Thermal Throttling
 * state to tune audio buffers, DSP headroom, Coil memory, I/O concurrency, and animations automatically.
 */
object HardwareProfile {

    private val initialized = AtomicBoolean(false)
    private val _state = MutableStateFlow(HardwareProfileState())
    val state: StateFlow<HardwareProfileState> = _state.asStateFlow()

    @Volatile
    var current: HardwareProfileState = HardwareProfileState()
        private set

    private var appContext: Context? = null
    private var thermalListener: Any? = null

    fun detectOemFamily(
        manufacturer: String = Build.MANUFACTURER.orEmpty(),
        brand: String = Build.BRAND.orEmpty()
    ): OemFamily {
        val m = manufacturer.lowercase()
        val b = brand.lowercase()
        return when {
            m.contains("samsung") || b.contains("samsung") -> OemFamily.SAMSUNG
            m.contains("xiaomi") || b.contains("xiaomi") ||
                m.contains("redmi") || b.contains("redmi") ||
                m.contains("poco") || b.contains("poco") ||
                m.contains("blackshark") || b.contains("blackshark") -> OemFamily.XIAOMI
            else -> OemFamily.GENERIC
        }
    }

    internal fun resolveEffectiveTier(raw: HardwareProfileState): PerformanceTier {
        // Explicit user selections (ULTRA / BALANCED / ECO) are ALWAYS honored directly so OEM thermal
        // sensor quirks (e.g. Samsung/Exynos warm states) never hijack manual ULTRA mode.
        return when (raw.userMode) {
            PerformanceMode.ULTRA -> PerformanceTier.ULTRA
            PerformanceMode.BALANCED -> PerformanceTier.BALANCED
            PerformanceMode.ECO -> PerformanceTier.ECO
            PerformanceMode.AUTO -> when {
                raw.isPowerSaveActive || raw.isSevereThermal -> PerformanceTier.ECO
                raw.isThermalThrottled -> {
                    // Samsung Exynos/Snapdragon Galaxy phones routinely emit THERMAL_STATUS_MODERATE
                    // during normal charging or 120Hz music playback; cap smoothly at BALANCED
                    // instead of dropping abruptly to ECO so animations stay fluid.
                    if (raw.oemFamily == OemFamily.SAMSUNG && raw.detectedTier == PerformanceTier.ULTRA) {
                        PerformanceTier.BALANCED
                    } else if (raw.oemFamily == OemFamily.SAMSUNG) {
                        raw.detectedTier
                    } else {
                        PerformanceTier.ECO
                    }
                }
                else -> raw.detectedTier
            }
        }
    }

    fun init(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        val appCtx = context.applicationContext
        appContext = appCtx

        val oemFamily = detectOemFamily()
        val am = appCtx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        try { am?.getMemoryInfo(memInfo) } catch (_: Throwable) {}
        val totalRamGb = if (memInfo.totalMem > 0L) {
            (memInfo.totalMem.toDouble() / (1024.0 * 1024.0 * 1024.0)).toFloat()
        } else {
            6.0f
        }
        val isLowRam = runCatching { am?.isLowRamDevice == true }.getOrDefault(false)
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val perfClass = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.VERSION.MEDIA_PERFORMANCE_CLASS
        } else 0

        val detected = when {
            isLowRam || totalRamGb < 3.5f || cores <= 4 -> PerformanceTier.ECO
            perfClass >= Build.VERSION_CODES.TIRAMISU || (totalRamGb >= 6.8f && cores >= 8) -> PerformanceTier.ULTRA
            else -> PerformanceTier.BALANCED
        }

        val pm = appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val powerSave = runCatching { pm?.isPowerSaveMode == true }.getOrDefault(false)
        val thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && pm != null) {
            runCatching { pm.currentThermalStatus }.getOrDefault(PowerManager.THERMAL_STATUS_NONE)
        } else PowerManager.THERMAL_STATUS_NONE
        val thermalThrottled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
        } else false
        val severeThermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE
        } else false
        val ignoringBattery = checkBatteryWhitelist(appCtx, pm)

        publishState(
            _state.value.copy(
                detectedTier = detected,
                totalRamGb = totalRamGb,
                cpuCores = cores,
                isLowRamDevice = isLowRam,
                isPowerSaveActive = powerSave,
                isThermalThrottled = thermalThrottled,
                isSevereThermal = severeThermal,
                isIgnoringBatteryOptimizations = ignoringBattery,
                oemFamily = oemFamily
            )
        )

        // Observe live Battery Saver changes
        try {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    refreshPowerAndThermalState()
                }
            }
            val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appCtx.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                appCtx.registerReceiver(receiver, filter)
            }
        } catch (_: Throwable) {
        }

        // Observe live Thermal Status changes (API 29+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && pm != null) {
            try {
                val listener = PowerManager.OnThermalStatusChangedListener { status ->
                    val throttled = status >= PowerManager.THERMAL_STATUS_MODERATE
                    val severe = status >= PowerManager.THERMAL_STATUS_SEVERE
                    publishState(
                        _state.value.copy(
                            isThermalThrottled = throttled,
                            isSevereThermal = severe
                        )
                    )
                }
                thermalListener = listener
                pm.addThermalStatusListener(listener)
            } catch (_: Throwable) {
            }
        }
    }

    fun setUserMode(mode: PerformanceMode) {
        publishState(_state.value.copy(userMode = mode))
    }

    fun refreshPowerAndThermalState() {
        val ctx = appContext ?: return
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val powerSave = runCatching { pm?.isPowerSaveMode == true }.getOrDefault(false)
        val thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && pm != null) {
            runCatching { pm.currentThermalStatus }.getOrDefault(PowerManager.THERMAL_STATUS_NONE)
        } else PowerManager.THERMAL_STATUS_NONE
        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
        } else false
        val severe = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE
        } else false
        val ignoringBattery = checkBatteryWhitelist(ctx, pm)
        publishState(
            _state.value.copy(
                isPowerSaveActive = powerSave,
                isThermalThrottled = thermal,
                isSevereThermal = severe,
                isIgnoringBatteryOptimizations = ignoringBattery
            )
        )
    }

    private fun checkBatteryWhitelist(context: Context, pm: PowerManager?): Boolean {
        return runCatching {
            pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        }.getOrDefault(false)
    }

    private fun publishState(raw: HardwareProfileState) {
        val effective = resolveEffectiveTier(raw)
        val finalState = raw.copy(effectiveTier = effective)
        current = finalState
        _state.value = finalState
    }
}
