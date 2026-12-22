package com.example.viewmodel

import com.example.audio.AudioEngineBus
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Isolated sleep timer controller with smooth 15-second hardware gain fade-out.
 * Exposes its own StateFlows ticking at 1Hz so countdown updates never mutate or recompose KuroDeckUiState.
 */
class SleepTimerController(
    private val scope: CoroutineScope
) {
    private companion object {
        const val SLEEP_FADE_DURATION_MS = 15_000L
    }

    private val _remainingMs = MutableStateFlow<Long?>(null)
    val remainingMs: StateFlow<Long?> = _remainingMs.asStateFlow()

    private val _selectedMinutes = MutableStateFlow<Int?>(null)
    val selectedMinutes: StateFlow<Int?> = _selectedMinutes.asStateFlow()

    private val _endOfTrackArmed = MutableStateFlow(false)
    val endOfTrackArmed: StateFlow<Boolean> = _endOfTrackArmed.asStateFlow()

    private var timerJob: Job? = null

    private val timerErrorHandler = CoroutineExceptionHandler { _, err ->
        com.example.util.WalkmanDiagnostics.log("SLEEP", "Sleep timer error: ${err.message}")
    }

    fun setMinutes(
        minutes: Int?,
        onPausePlayback: () -> Unit,
        onStatusMessage: (String) -> Unit
    ) {
        timerJob?.cancel()
        AudioEngineBus.sleepFadeGain = 1.0f
        _endOfTrackArmed.value = false

        if (minutes == null || minutes <= 0) {
            _remainingMs.value = null
            _selectedMinutes.value = null
            onStatusMessage("SLEEP TIMER // DISARMED")
            return
        }

        val totalMs = minutes * 60_000L
        _remainingMs.value = totalMs
        _selectedMinutes.value = minutes
        onStatusMessage("SLEEP TIMER ARMED // ${minutes}M WITH 15S FADE")

        timerJob = scope.launch(timerErrorHandler) {
            val endTime = System.currentTimeMillis() + totalMs
            var lastUiSecond = -1L

            while (isActive) {
                val remaining = (endTime - System.currentTimeMillis()).coerceAtLeast(0L)
                if (remaining <= SLEEP_FADE_DURATION_MS) {
                    val ratio = remaining.toFloat() / SLEEP_FADE_DURATION_MS.toFloat()
                    AudioEngineBus.sleepFadeGain = com.example.audio.SleepTimerFadeMath.computeGain(
                        remainingRatio = ratio,
                        curve = AudioEngineBus.sleepFadeCurve.value
                    )
                } else {
                    AudioEngineBus.sleepFadeGain = 1.0f
                }

                if (remaining <= 0L) {
                    onPausePlayback()
                    delay(120L)
                    AudioEngineBus.sleepFadeGain = 1.0f
                    _remainingMs.value = null
                    _selectedMinutes.value = null
                    onStatusMessage("SLEEP TIMER COMPLETE // DECK PAUSED")
                    break
                }

                val wholeSecond = remaining / 1000L
                if (wholeSecond != lastUiSecond) {
                    lastUiSecond = wholeSecond
                    _remainingMs.value = remaining
                }

                // 100ms precision during final 15s fade-out; gentle 500ms sleep otherwise
                delay(if (remaining <= SLEEP_FADE_DURATION_MS) 100L else 500L)
            }
        }
    }

    fun setEndOfTrack(onStatusMessage: (String) -> Unit) {
        timerJob?.cancel()
        AudioEngineBus.sleepFadeGain = 1.0f
        _remainingMs.value = null
        _selectedMinutes.value = null
        _endOfTrackArmed.value = true
        onStatusMessage("SLEEP TIMER ARMED // PAUSE AT END OF TRACK")
    }

    fun consumeEndOfTrackTrigger(
        onPausePlayback: () -> Unit,
        onStatusMessage: (String) -> Unit
    ): Boolean {
        if (!_endOfTrackArmed.value) return false
        _endOfTrackArmed.value = false
        onPausePlayback()
        onStatusMessage("SLEEP TIMER // PAUSED AT END OF TRACK")
        return true
    }

    fun clear() {
        timerJob?.cancel()
        _endOfTrackArmed.value = false
        AudioEngineBus.sleepFadeGain = 1.0f
    }
}
