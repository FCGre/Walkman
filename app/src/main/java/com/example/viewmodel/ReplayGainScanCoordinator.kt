package com.example.viewmodel

import android.content.Context
import com.example.audio.ReplayGainScanner
import com.example.data.db.WalkmanLibraryRepository
import com.example.model.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

data class ReplayGainScanProgress(
    val isRunning: Boolean = false,
    val total: Int = 0,
    val processed: Int = 0,
    val updated: Int = 0,
    val failed: Int = 0,
    val currentTitle: String = "",
    val isDone: Boolean = false
)

/**
 * Modular background coordinator scanning tracks with [ReplayGainScanner],
 * caching computed ReplayGain dB values into Room (`cached_tracks.replayGainDb`),
 * and streaming live scan progress to the UI.
 */
internal class ReplayGainScanCoordinator(
    private val context: Context,
    private val libraryRepository: WalkmanLibraryRepository
) {
    suspend fun scanTracks(
        tracks: List<AudioTrack>,
        onlyMissing: Boolean = true,
        onProgress: (ReplayGainScanProgress) -> Unit,
        onTrackScanned: (trackId: String, replayGainDb: Float) -> Unit
    ): ReplayGainScanProgress = withContext(Dispatchers.IO) {
        val eligible = tracks.filter { t ->
            !t.isCueChapter && (!onlyMissing || t.replayGainDb == null)
        }
        if (eligible.isEmpty()) {
            val done = ReplayGainScanProgress(
                isRunning = false,
                total = 0,
                processed = 0,
                updated = 0,
                failed = 0,
                isDone = true
            )
            onProgress(done)
            return@withContext done
        }

        var processed = 0
        var updated = 0
        var failed = 0

        onProgress(
            ReplayGainScanProgress(
                isRunning = true,
                total = eligible.size,
                processed = 0,
                currentTitle = eligible.first().title
            )
        )

        for (track in eligible) {
            coroutineContext.ensureActive()
            onProgress(
                ReplayGainScanProgress(
                    isRunning = true,
                    total = eligible.size,
                    processed = processed,
                    updated = updated,
                    failed = failed,
                    currentTitle = track.title
                )
            )
            try {
                val result = ReplayGainScanner.scanTrackUri(context, track.uri)
                if (result != null) {
                    val patched = track.copy(replayGainDb = result.replayGainDb)
                    libraryRepository.patchCachedTrack(patched)
                    onTrackScanned(track.id, result.replayGainDb)
                    updated++
                } else {
                    failed++
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                failed++
            }
            processed++
        }

        val finalState = ReplayGainScanProgress(
            isRunning = false,
            total = eligible.size,
            processed = processed,
            updated = updated,
            failed = failed,
            isDone = true
        )
        onProgress(finalState)
        finalState
    }
}
