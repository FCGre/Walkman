package com.example.viewmodel

import com.example.audio.AudioEngineBus
import com.example.data.KuroDeckPreferences
import com.example.model.AudioOutputRoute
import com.example.model.DspConfig
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Manages live DSP configuration updates, per-output-device EQ profile auto-switching,
 * and debounced DataStore persistence (350ms) so continuous slider drags never flood disk I/O.
 */
class DspProfileManager(
    private val prefs: KuroDeckPreferences,
    private val scope: CoroutineScope
) {
    private var persistJob: Job? = null
    private var lastInitializedRoute: AudioOutputRoute? = null

    fun updateAndPersistDebounced(
        activeRoute: AudioOutputRoute,
        immediateDiskSave: Boolean = false,
        transform: (DspConfig) -> DspConfig
    ): DspConfig {
        AudioEngineBus.updateDspConfig(transform)
        val snapshot = AudioEngineBus.currentConfigSnapshot
        schedulePersist(snapshot, activeRoute, immediateDiskSave)
        return snapshot
    }

    private val persistErrorHandler = CoroutineExceptionHandler { _, err ->
        com.example.util.WalkmanDiagnostics.log("DSP_CFG", "Persist error: ${err.message}")
    }

    private fun schedulePersist(
        snapshot: DspConfig,
        route: AudioOutputRoute,
        immediate: Boolean
    ) {
        persistJob?.cancel()
        persistJob = scope.launch(persistErrorHandler) {
            if (!immediate) {
                delay(350L)
            }
            prefs.saveDspConfig(snapshot)
            if (snapshot.autoDeviceProfiles) {
                prefs.saveDeviceProfile(route, snapshot)
            }
        }
    }

    /**
     * Switches DSP profile automatically when audio output route changes (e.g. Speaker -> BT / USB DAC).
     * When a supported Bluetooth earbud (such as QCY T13 Pro / QCY TWS) connects and no custom BT profile
     * overrides it, automatically engages its calibrated 5-band AutoEQ + gentle TWS stage crossfeed.
     * Returns an optional HUD status banner message.
     */
    suspend fun handleOutputRouteChange(
        route: AudioOutputRoute,
        matchedAutoEqId: String? = null
    ): String? {
        val prev = lastInitializedRoute
        lastInitializedRoute = route
        val currentCfg = AudioEngineBus.currentConfigSnapshot
        if (!currentCfg.autoDeviceProfiles) return null

        // Allow first-time auto-apply when a known Bluetooth TWS/headphone connects at launch
        val isInitialAccessoryConnect = prev == null &&
            route == AudioOutputRoute.BLUETOOTH &&
            matchedAutoEqId != null &&
            currentCfg.autoEqProfileId == "none"

        if (!isInitialAccessoryConnect && (prev == null || prev == route)) return null

        val savedProfile = prefs.loadDeviceProfile(route, currentCfg)
        if (route == AudioOutputRoute.BLUETOOTH && matchedAutoEqId != null) {
            val matchedProfile = DspConfig.findAutoEqProfile(matchedAutoEqId)
            val shouldAutoApplyAccessory = savedProfile == null ||
                savedProfile.autoEqProfileId == "none" ||
                isInitialAccessoryConnect
            if (shouldAutoApplyAccessory && matchedProfile != null) {
                val base = savedProfile ?: currentCfg
                val tuned = base.copy(
                    parametricEnabled = true,
                    autoEqProfileId = matchedProfile.id,
                    parametricBands = matchedProfile.bands,
                    preampDb = matchedProfile.preampDb,
                    crossfeedAmount = if (base.crossfeedAmount <= 0.01f) 0.15f else base.crossfeedAmount
                )
                AudioEngineBus.setDspConfig(tuned)
                prefs.saveDspConfig(tuned)
                prefs.saveDeviceProfile(route, tuned)
                return "${matchedProfile.name} TUNING ACTIVE // BT AAC GUARD"
            }
        }

        return if (savedProfile != null) {
            AudioEngineBus.setDspConfig(savedProfile)
            prefs.saveDspConfig(savedProfile)
            "AUTO EQ LOADED // ${route.displayLabel}"
        } else {
            prefs.saveDeviceProfile(route, currentCfg)
            "OUTPUT LOCKED // ${route.displayLabel}"
        }
    }

    fun cancel() {
        persistJob?.cancel()
    }
}
