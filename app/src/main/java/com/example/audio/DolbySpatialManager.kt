package com.example.audio

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes as PlatformAudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat as PlatformAudioFormat
import android.media.AudioManager
import android.media.Spatializer
import android.media.audiofx.AudioEffect
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.util.WalkmanDiagnostics
import java.util.Locale

data class DolbySpatialState(
    val hardwareSupported: Boolean = false,
    val hasDolbyAtmosEngine: Boolean = false,
    val hasAndroidSpatializer: Boolean = false,
    val systemSpatializerEnabled: Boolean = false,
    val headTrackingAvailable: Boolean = false,
    val hasSystemFxPanel: Boolean = false,
    val activeRouteLabel: String = "SPEAKER",
    val isActiveForPlayback: Boolean = false,
    val statusBadge: String = "STANDARD",
    val detailLabel: String = "Checking audio spatializer..."
)

/**
 * Hardware-aware Dolby Atmos & Android Spatial Audio manager for Bluetooth earbuds/headphones
 * and built-in stereo speakers.
 *
 * - Probes system AudioEffect descriptors for OEM Dolby Atmos / DAX / DAP engines (Samsung One UI,
 *   Xiaomi HyperOS/MIUI, OnePlus, Motorola, Sony) without requiring extra permissions.
 * - Integrates with Android 12L+ (API 32+) [Spatializer] API and registers a live state listener.
 * - Broadcasts [AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION] /
 *   [AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION] for ExoPlayer's live audioSessionId so
 *   Samsung & Xiaomi system Dolby Atmos engines hook directly into playback on Speaker & Bluetooth.
 */
class DolbySpatialManager(private val context: Context) {

    companion object {
        // Known Dolby Atmos / DAX / DAP AudioEffect UUIDs across Samsung, Xiaomi, Qualcomm & Dolby HALs
        private val DOLBY_EFFECT_UUIDS = setOf(
            "9d4921da-8225-4f29-aefa-39537a04bcaa", // Dolby DAX3 / Atmos
            "46d279d9-9be7-453d-9d7c-ef937f675587", // Dolby Atmos DAP
            "ec7178ec-e5e1-4432-a3f4-4657e6795210", // Dolby Atmos Legacy/Mobile
            "3783c334-d3a0-4d13-874f-0032e5fb80e2", // Dolby DS2 / Atmos
            "41d3c987-e6cf-11e3-a88a-11aba5d5c51b"  // Dolby Audio Processing
        )

        /**
         * Builds an Intent to open the device's native Dolby Atmos / System Audio Effects panel
         * bound to Walkman's active ExoPlayer audio session, or returns null if the device has
         * no system audio effects panel.
         */
        fun createSystemFxPanelIntent(context: Context, audioSessionId: Int): Intent? {
            return runCatching {
                val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                    if (audioSessionId > 0) {
                        putExtra(AudioEffect.EXTRA_AUDIO_SESSION, audioSessionId)
                    }
                    putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                    putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                }
                if (context.packageManager.resolveActivity(intent, 0) != null) intent else null
            }.getOrNull()
        }
    }

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var spatializerListener: Spatializer.OnSpatializerStateChangedListener? = null
    private var openEffectSessionId: Int = 0
    private var currentSessionId: Int = 0

    @Volatile
    private var lastPureDirectBypass: Boolean = false

    fun start(pureDirectBypass: Boolean) {
        lastPureDirectBypass = pureDirectBypass
        registerSpatializerListener()
        refreshState(pureDirectBypass)
    }

    fun refreshState(pureDirectBypass: Boolean = lastPureDirectBypass): DolbySpatialState {
        lastPureDirectBypass = pureDirectBypass
        val hasDolbyEffect = detectDolbyAtmosEffect()
        val hasSystemFxPanel = createSystemFxPanelIntent(context, currentSessionId) != null

        var hasSpatializer = false
        var spatializerEnabled = false
        var spatializerAvailable = false
        var headTracking = false
        var canSpatializeStereoOrMulti = false

        val am = audioManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2 && am != null) {
            try {
                val sp = am.spatializer
                hasSpatializer = sp.immersiveAudioLevel != Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_NONE
                spatializerAvailable = sp.isAvailable
                spatializerEnabled = sp.isEnabled
                headTracking = sp.isHeadTrackerAvailable
                if (hasSpatializer) {
                    val attrs = PlatformAudioAttributes.Builder()
                        .setUsage(PlatformAudioAttributes.USAGE_MEDIA)
                        .setContentType(PlatformAudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                    val multiFmt = PlatformAudioFormat.Builder()
                        .setEncoding(PlatformAudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(48000)
                        .setChannelMask(PlatformAudioFormat.CHANNEL_OUT_5POINT1)
                        .build()
                    val stereoFmt = PlatformAudioFormat.Builder()
                        .setEncoding(PlatformAudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(48000)
                        .setChannelMask(PlatformAudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                    canSpatializeStereoOrMulti = sp.canBeSpatialized(attrs, multiFmt) ||
                        sp.canBeSpatialized(attrs, stereoFmt)
                }
            } catch (_: Throwable) {
            }
        }

        val routeLabel = detectActiveRouteLabel()
        val hardwareSupported = hasDolbyEffect || hasSpatializer
        val userEnabled = AudioEngineBus.dolbyAtmosEnabled
        val isBtOrSpeaker = routeLabel == "BT" || routeLabel == "SPEAKER" || routeLabel == "WIRED" || routeLabel == "USB"
        val activeForPlayback = hardwareSupported && userEnabled && !pureDirectBypass && isBtOrSpeaker

        val statusBadge = when {
            !hardwareSupported -> "NOT SUPPORTED"
            pureDirectBypass -> "BYPASSED // DIRECT"
            !userEnabled -> "ATMOS OFF"
            hasDolbyEffect -> "DOLBY ATMOS // $routeLabel"
            spatializerEnabled && spatializerAvailable -> "SPATIAL // $routeLabel"
            hasSpatializer -> "SPATIAL READY // $routeLabel"
            else -> "ATMOS READY"
        }

        val detail = when {
            !hardwareSupported -> "No Dolby Atmos or Spatializer DSP detected on this device"
            pureDirectBypass -> "Pure Direct bypasses system Dolby Atmos & Spatializer"
            !userEnabled -> "Disabled — stereo PCM bypasses system Dolby Atmos virtualization"
            hasDolbyEffect && hasSpatializer -> {
                val ht = if (headTracking) " + Head Tracking" else ""
                "Dolby Atmos + Android Spatializer active on $routeLabel$ht"
            }
            hasDolbyEffect -> "Hardware Dolby Atmos audio session attached for Bluetooth & Speaker ($routeLabel)"
            spatializerEnabled && canSpatializeStereoOrMulti -> "Android Spatializer active for Bluetooth & Speaker ($routeLabel)"
            hasSpatializer -> "Android Spatializer ready — enable Spatial Audio in system sound settings"
            else -> "Ready on $routeLabel"
        }

        val state = DolbySpatialState(
            hardwareSupported = hardwareSupported,
            hasDolbyAtmosEngine = hasDolbyEffect,
            hasAndroidSpatializer = hasSpatializer,
            systemSpatializerEnabled = spatializerEnabled,
            headTrackingAvailable = headTracking,
            hasSystemFxPanel = hasSystemFxPanel,
            activeRouteLabel = routeLabel,
            isActiveForPlayback = activeForPlayback,
            statusBadge = statusBadge,
            detailLabel = detail
        )

        AudioEngineBus.publishDolbySpatialState(state)
        AudioEngineBus.dolbyAtmosHeadroomGuardDb = if (activeForPlayback) -0.5f else 0f
        syncAudioEffectSession(currentSessionId, activeForPlayback)
        return state
    }

    fun syncAudioEffectSession(audioSessionId: Int, shouldAttach: Boolean) {
        if (audioSessionId > 0) {
            currentSessionId = audioSessionId
        }
        val targetSession = currentSessionId
        if (!shouldAttach || targetSession <= 0) {
            closeOpenSessionIfNeeded()
            return
        }
        if (openEffectSessionId == targetSession) return

        closeOpenSessionIfNeeded()
        try {
            val openIntent = Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, targetSession)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            }
            context.sendBroadcast(openIntent)
            openEffectSessionId = targetSession
            WalkmanDiagnostics.log("ATMOS", "Opened system Dolby/AudioEffect session=$targetSession")
        } catch (_: Throwable) {
        }
    }

    fun release() {
        unregisterSpatializerListener()
        closeOpenSessionIfNeeded()
        AudioEngineBus.dolbyAtmosHeadroomGuardDb = 0f
    }

    private fun closeOpenSessionIfNeeded() {
        val prev = openEffectSessionId
        if (prev <= 0) return
        openEffectSessionId = 0
        try {
            val closeIntent = Intent(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, prev)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
            }
            context.sendBroadcast(closeIntent)
            WalkmanDiagnostics.log("ATMOS", "Closed system Dolby/AudioEffect session=$prev")
        } catch (_: Throwable) {
        }
    }

    private fun detectDolbyAtmosEffect(): Boolean {
        return runCatching {
            val descriptors = AudioEffect.queryEffects() ?: return false
            descriptors.any { desc ->
                val typeUuid = desc.type?.toString()?.lowercase(Locale.US).orEmpty()
                val implUuid = desc.uuid?.toString()?.lowercase(Locale.US).orEmpty()
                val name = desc.name?.lowercase(Locale.US).orEmpty()
                val implementor = desc.implementor?.lowercase(Locale.US).orEmpty()
                typeUuid in DOLBY_EFFECT_UUIDS ||
                    implUuid in DOLBY_EFFECT_UUIDS ||
                    name.contains("dolby") ||
                    name.contains("atmos") ||
                    name.contains("dax") ||
                    implementor.contains("dolby")
            }
        }.getOrDefault(false)
    }

    private fun detectActiveRouteLabel(): String {
        return runCatching {
            val devices = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS) ?: return "SPEAKER"
            when {
                devices.any {
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
                } -> "BT"
                devices.any {
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                        it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                        it.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
                } -> "USB"
                devices.any {
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                        it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
                } -> "WIRED"
                else -> "SPEAKER"
            }
        }.getOrDefault("SPEAKER")
    }

    private fun registerSpatializerListener() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S_V2) return
        if (spatializerListener != null) return
        try {
            val listener = object : Spatializer.OnSpatializerStateChangedListener {
                override fun onSpatializerEnabledChanged(spat: Spatializer, enabled: Boolean) {
                    refreshState(lastPureDirectBypass)
                }

                override fun onSpatializerAvailableChanged(spat: Spatializer, available: Boolean) {
                    refreshState(lastPureDirectBypass)
                }
            }
            am.spatializer.addOnSpatializerStateChangedListener(
                ContextCompat.getMainExecutor(context),
                listener
            )
            spatializerListener = listener
        } catch (_: Throwable) {
        }
    }

    private fun unregisterSpatializerListener() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S_V2) return
        val listener = spatializerListener ?: return
        spatializerListener = null
        try {
            am.spatializer.removeOnSpatializerStateChangedListener(listener)
        } catch (_: Throwable) {
        }
    }
}
