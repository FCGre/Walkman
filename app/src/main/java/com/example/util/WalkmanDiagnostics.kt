package com.example.util

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import com.example.audio.AudioEngineBus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight thread-safe diagnostic ring buffer for audio engine, DAC routing,
 * MediaSession, lyrics, and backup/restore telemetry export.
 */
object WalkmanDiagnostics {

    private const val MAX_EVENTS = 220
    private val lock = Any()
    private val ring = ArrayDeque<String>(MAX_EVENTS)

    fun log(tag: String, message: String) {
        val ts = formatTimestamp(System.currentTimeMillis())
        val entry = "[$ts] [$tag] $message"
        synchronized(lock) {
            if (ring.size >= MAX_EVENTS) {
                ring.removeFirst()
            }
            ring.addLast(entry)
        }
    }

    fun recentEvents(): List<String> = synchronized(lock) { ring.toList() }

    fun clear() = synchronized(lock) { ring.clear() }

    fun buildReport(context: Context): String {
        val hw = HardwareProfile.current
        val dsp = AudioEngineBus.currentConfigSnapshot
        val telemetry = AudioEngineBus.telemetry.value
        val events = recentEvents()

        return buildString(4096) {
            appendLine("====================================================")
            appendLine("WALKMAN DIAGNOSTIC REPORT")
            appendLine("====================================================")
            appendLine("Generated: ${formatTimestamp(System.currentTimeMillis())}")
            appendLine("App Version: ${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("OEM Profile: ${hw.oemFamily.badgeLabel} (pcmBuf=${hw.pcmMinBufferUs / 1000}..${hw.pcmMaxBufferUs / 1000}ms, oemGuard=${hw.oemHeadroomGuardDb}dB)")
            appendLine("Hardware Tier: ${hw.effectiveTier.name} (Mode: ${hw.userMode.id})")
            appendLine("Active Route: ${telemetry.outputDeviceLabel}")
            appendLine("BT Accessory: ${AudioEngineBus.connectedAccessoryName ?: "none"} (autoEq=${AudioEngineBus.detectedAutoEqProfileId.value ?: "none"}, btGuard=${AudioEngineBus.bluetoothHeadroomGuardDb}dB)")
            appendLine("Active Codec: ${telemetry.activeCodec} @ ${telemetry.activeSampleRateHz}Hz (${telemetry.activeChannels}ch)")
            appendLine("Processing Path: ${telemetry.processingPath}")
            appendLine("Float32 Output Pref: ${AudioEngineBus.floatOutputEnabled}")
            appendLine("USB DAC Direct Rate: ${AudioEngineBus.usbDacDirectRateEnabled}")
            appendLine("USB DAC Supported Rates: ${AudioEngineBus.supportedUsbDacRates.joinToString(", ").ifBlank { "none" }}")
            appendLine("DSP Config: pureDirect=${dsp.pureDirectBypass}, eq=${dsp.eqEnabled} (${dsp.eqPresetId}), para=${dsp.parametricEnabled} (${dsp.autoEqProfileId}), limiter=${dsp.softClipLimiter}, rg=${dsp.replayGainEnabled}, speed=${dsp.playbackSpeed}x, pitch=${dsp.playbackPitch}x")
            appendLine("Hardware Offload Pref: ${AudioEngineBus.hardwareOffloadEnabled}, Lossy ISP Guard: ${AudioEngineBus.lossyHeadroomGuard}")
            appendLine("----------------------------------------------------")
            appendLine("RECENT ENGINE EVENTS (${events.size}):")
            appendLine("----------------------------------------------------")
            if (events.isEmpty()) {
                appendLine("(No events recorded in this session)")
            } else {
                events.forEach { appendLine(it) }
            }
            val lifecycle = ServiceLifecycleLog.snapshot()
            appendLine("----------------------------------------------------")
            appendLine("SERVICE LIFECYCLE LOG (${lifecycle.size}):")
            appendLine("----------------------------------------------------")
            if (lifecycle.isEmpty()) {
                appendLine("(No service lifecycle transitions recorded)")
            } else {
                lifecycle.forEach { appendLine(it) }
            }
            appendLine("====================================================")
            appendLine("Package: ${context.packageName}")
        }
    }

    private fun formatTimestamp(epochMs: Long): String {
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date(epochMs))
    }
}
