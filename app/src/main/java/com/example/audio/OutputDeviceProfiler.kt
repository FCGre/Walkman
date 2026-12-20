package com.example.audio

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.model.AudioOutputRoute
import com.example.model.DspConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class OutputRouteSnapshot(
    val route: AudioOutputRoute,
    val accessoryName: String? = null,
    val matchedAutoEqId: String? = null,
    val batteryPercent: Int? = null
)

/**
 * Hardware audio output monitor using Android AudioDeviceCallback + Bluetooth battery listener.
 * Detects Speaker, Wired Headphones, Bluetooth A2DP/LE Audio (including live earbuds battery %),
 * and USB-C DACs in real time so Walkman can auto-switch per-device DSP/EQ profiles cleanly.
 */
class OutputDeviceProfiler(context: Context) {

    companion object {
        const val ACTION_BATTERY_LEVEL_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        const val EXTRA_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"

        fun hasBluetoothConnectPermission(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.BLUETOOTH_CONNECT
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        }
    }

    private val appContext = context.applicationContext
    private val audioManager: AudioManager? =
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    @Volatile
    private var lastBroadcastBattery: Int? = null

    private var batteryReceiverRegistered = false
    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action != ACTION_BATTERY_LEVEL_CHANGED) return
            val level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
            lastBroadcastBattery = level.takeIf { it in 0..100 }
            refreshRoute()
        }
    }

    private val initialSnapshot = detectActiveSnapshot()
    private val _currentRoute = MutableStateFlow(initialSnapshot.route)
    val currentRoute: StateFlow<AudioOutputRoute> = _currentRoute.asStateFlow()

    private val _routeSnapshot = MutableStateFlow(initialSnapshot)
    val routeSnapshot: StateFlow<OutputRouteSnapshot> = _routeSnapshot.asStateFlow()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshRoute()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshRoute()
        }
    }

    fun start() {
        refreshRoute()
        try {
            audioManager?.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
        } catch (_: Exception) {
        }
        registerBatteryReceiver()
    }

    fun stop() {
        try {
            audioManager?.unregisterAudioDeviceCallback(deviceCallback)
        } catch (_: Exception) {
        }
        if (batteryReceiverRegistered) {
            try { appContext.unregisterReceiver(batteryReceiver) } catch (_: Throwable) {}
            batteryReceiverRegistered = false
        }
    }

    fun refreshNow() {
        refreshRoute()
    }

    private fun registerBatteryReceiver() {
        if (batteryReceiverRegistered) return
        try {
            val filter = IntentFilter(ACTION_BATTERY_LEVEL_CHANGED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(batteryReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                appContext.registerReceiver(batteryReceiver, filter)
            }
            batteryReceiverRegistered = true
        } catch (_: Throwable) {}
    }

    private fun refreshRoute() {
        val snap = detectActiveSnapshot()
        _currentRoute.value = snap.route
        _routeSnapshot.value = snap

        val isQcy = snap.matchedAutoEqId?.startsWith("qcy_") == true
        val btHeadroomDb = when {
            snap.route == AudioOutputRoute.BLUETOOTH && isQcy -> -0.8f
            snap.route == AudioOutputRoute.BLUETOOTH -> -0.4f
            else -> 0f
        }
        AudioEngineBus.publishDetectedAccessory(
            accessoryName = snap.accessoryName,
            autoEqProfileId = snap.matchedAutoEqId,
            btHeadroomDb = btHeadroomDb,
            batteryPercent = snap.batteryPercent
        )

        val displayLabel = when {
            snap.route == AudioOutputRoute.BLUETOOTH && !snap.accessoryName.isNullOrBlank() -> {
                val batSuffix = snap.batteryPercent?.let { " $it%" } ?: ""
                "BT // ${snap.accessoryName.uppercase().take(14)}$batSuffix"
            }
            snap.route == AudioOutputRoute.BLUETOOTH && snap.batteryPercent != null -> {
                "BT // ${snap.batteryPercent}%"
            }
            else -> snap.route.displayLabel
        }
        AudioEngineBus.publishOutputDevice(displayLabel)
        com.example.util.WalkmanDiagnostics.log(
            "AUDIO_ROUTE",
            "Active output=$displayLabel, autoEq=${snap.matchedAutoEqId ?: "none"}, bat=${snap.batteryPercent ?: -1}%, btGuard=${btHeadroomDb}dB, usbRates=${AudioEngineBus.supportedUsbDacRates.joinToString(",")}"
        )
    }

    @SuppressLint("MissingPermission")
    private fun queryBluetoothBatteryPercent(preferredName: String?): Int? {
        if (!hasBluetoothConnectPermission(appContext)) return lastBroadcastBattery
        return runCatching {
            val btManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter: BluetoothAdapter? = btManager?.adapter
            if (adapter == null || !adapter.isEnabled) return@runCatching null

            val connected = runCatching {
                btManager.getConnectedDevices(BluetoothProfile.A2DP)
            }.getOrDefault(emptyList())

            val candidates = if (connected.isNotEmpty()) {
                connected
            } else {
                adapter.bondedDevices?.toList().orEmpty()
            }

            val prioritized: List<BluetoothDevice> = if (!preferredName.isNullOrBlank()) {
                candidates.sortedByDescending { dev ->
                    runCatching { dev.name?.equals(preferredName, ignoreCase = true) == true }.getOrDefault(false)
                }
            } else {
                candidates
            }

            val getBatteryMethod = BluetoothDevice::class.java.getMethod("getBatteryLevel")
            for (device in prioritized) {
                val isConnected = if (connected.isNotEmpty()) {
                    true
                } else {
                    runCatching {
                        val m = BluetoothDevice::class.java.getMethod("isConnected")
                        m.invoke(device) as? Boolean == true
                    }.getOrDefault(false)
                }
                if (!isConnected) continue
                val level = runCatching { getBatteryMethod.invoke(device) as? Int }.getOrNull()
                if (level != null && level in 0..100) {
                    return@runCatching level
                }
            }
            lastBroadcastBattery
        }.getOrElse { lastBroadcastBattery }
    }

    private fun detectActiveSnapshot(): OutputRouteSnapshot {
        val manager = audioManager ?: run {
            AudioEngineBus.supportedUsbDacRates = IntArray(0)
            return OutputRouteSnapshot(AudioOutputRoute.SPEAKER)
        }
        val outputs = try {
            manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        } catch (_: Exception) {
            AudioEngineBus.supportedUsbDacRates = IntArray(0)
            return OutputRouteSnapshot(AudioOutputRoute.SPEAKER)
        }

        var hasUsbDac = false
        var hasBluetooth = false
        var hasWired = false
        var btProductName: String? = null
        val usbRates = LinkedHashSet<Int>()

        for (dev in outputs) {
            when (dev.type) {
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_ACCESSORY -> {
                    hasUsbDac = true
                    dev.sampleRates
                        .filter { it in 44100..192000 }
                        .forEach { usbRates.add(it) }
                }

                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> {
                    hasBluetooth = true
                    val candidate = dev.productName?.toString()?.trim()?.takeIf {
                        it.isNotBlank() && !it.equals(Build.MODEL, ignoreCase = true)
                    }
                    if (dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP && candidate != null) {
                        btProductName = candidate
                    } else if (btProductName == null && candidate != null) {
                        btProductName = candidate
                    }
                }

                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_LINE_ANALOG,
                AudioDeviceInfo.TYPE_AUX_LINE -> hasWired = true

                else -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        (dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET || dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
                    ) {
                        hasBluetooth = true
                        val candidate = dev.productName?.toString()?.trim()?.takeIf {
                            it.isNotBlank() && !it.equals(Build.MODEL, ignoreCase = true)
                        }
                        if (btProductName == null && candidate != null) {
                            btProductName = candidate
                        }
                    }
                }
            }
        }

        AudioEngineBus.supportedUsbDacRates = usbRates.sorted().toIntArray()

        val route = when {
            hasUsbDac -> AudioOutputRoute.USB_DAC
            hasWired -> AudioOutputRoute.WIRED_HEADSET
            hasBluetooth -> AudioOutputRoute.BLUETOOTH
            else -> AudioOutputRoute.SPEAKER
        }
        val accessory = if (route == AudioOutputRoute.BLUETOOTH) btProductName else null
        val matchedAutoEq = if (route == AudioOutputRoute.BLUETOOTH) {
            DspConfig.matchAccessoryAutoEqId(accessory)
        } else null
        val batteryPct = if (route == AudioOutputRoute.BLUETOOTH) {
            queryBluetoothBatteryPercent(accessory)
        } else {
            lastBroadcastBattery = null
            null
        }
        return OutputRouteSnapshot(
            route = route,
            accessoryName = accessory,
            matchedAutoEqId = matchedAutoEq,
            batteryPercent = batteryPct
        )
    }
}
