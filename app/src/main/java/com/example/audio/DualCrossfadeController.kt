package com.example.audio

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.util.ServiceLifecycleLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Lightweight secondary ExoPlayer overlap controller for true equal-power dual-deck crossfading.
 * Only allocates the tail player during the final [crossfadeSeconds] window of a track and
 * releases it immediately after the overlap completes so RAM/battery overhead is zero when idle
 * or when crossfade is set to Gapless (0s).
 */
@OptIn(UnstableApi::class)
class DualCrossfadeController(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private var tailPlayer: ExoPlayer? = null
    private var fadeJob: Job? = null
    private var lastTriggeredMediaId: String? = null

    fun checkAndTriggerOverlap(
        primary: ExoPlayer,
        audioAttributes: AudioAttributes,
        crossfadeSeconds: Int,
        pureDirect: Boolean
    ) {
        if (pureDirect || crossfadeSeconds <= 0 || !primary.isPlaying) return
        if (!primary.hasNextMediaItem()) return
        val curItem = primary.currentMediaItem ?: return
        val curId = curItem.mediaId
        if (curId == lastTriggeredMediaId) return

        val dur = primary.duration
        val pos = primary.currentPosition
        if (dur <= 0L || dur < crossfadeSeconds * 2_500L) return

        val remainingMs = dur - pos
        val fadeMs = crossfadeSeconds * 1_000L
        if (remainingMs in 350L..fadeMs) {
            lastTriggeredMediaId = curId
            startOverlap(primary, curItem, pos, remainingMs.coerceAtMost(fadeMs), audioAttributes)
        }
    }

    private fun startOverlap(
        primary: ExoPlayer,
        outgoingItem: MediaItem,
        outgoingStartMs: Long,
        overlapDurationMs: Long,
        audioAttributes: AudioAttributes
    ) {
        val resolved = CyberPlaybackService.resolveMediaItem(outgoingItem)
        val outgoingUri = resolved.localConfiguration?.uri ?: return

        releaseTail()
        ServiceLifecycleLog.record("XFADE_OVERLAP", "start ${outgoingItem.mediaId} (${overlapDurationMs}ms)")

        val outgoing = try {
            ExoPlayer.Builder(context)
                .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ false)
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .build()
        } catch (_: Throwable) {
            return
        }

        tailPlayer = outgoing
        outgoing.setMediaItem(resolved.buildUpon().setUri(outgoingUri).build())
        outgoing.seekTo(outgoingStartMs)
        outgoing.volume = 1.0f
        outgoing.prepare()
        outgoing.play()

        // Advance primary seamlessly to the incoming track and ramp both with equal-power sine/cosine curves
        AudioEngineBus.crossfadeGain = 0.05f
        primary.seekToNextMediaItem()
        primary.play()

        fadeJob = scope.launch {
            val steps = 28
            val stepDelay = (overlapDurationMs / steps).coerceAtLeast(25L)
            try {
                for (i in 1..steps) {
                    val progress = i.toFloat() / steps.toFloat()
                    val outGain = DualCrossfadeEngine.equalPowerOutGain(progress)
                    val inGain = DualCrossfadeEngine.equalPowerInGain(progress)
                    outgoing.volume = outGain.coerceIn(0f, 1f)
                    AudioEngineBus.crossfadeGain = inGain.coerceIn(0.05f, 1f)
                    delay(stepDelay)
                }
            } finally {
                AudioEngineBus.crossfadeGain = 1.0f
                releaseTail()
                ServiceLifecycleLog.record("XFADE_OVERLAP", "complete")
            }
        }
    }

    fun onTrackTransitionManual() {
        lastTriggeredMediaId = null
        releaseTail()
        AudioEngineBus.crossfadeGain = 1.0f
    }

    fun releaseTail() {
        fadeJob?.cancel()
        fadeJob = null
        tailPlayer?.let { p ->
            try {
                p.stop()
                p.release()
            } catch (_: Throwable) {
            }
        }
        tailPlayer = null
    }
}
