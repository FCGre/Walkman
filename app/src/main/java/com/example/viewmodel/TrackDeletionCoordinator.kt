package com.example.viewmodel

import android.content.Context
import androidx.media3.session.MediaController
import com.example.data.KuroDeckPreferences
import com.example.data.db.WalkmanLibraryRepository
import com.example.model.AudioTrack
import com.example.model.UserPlaylist
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class TrackDeletionResult(
    val remainingTracks: List<AudioTrack>,
    val remainingQueueIds: List<String>,
    val remainingPlaylists: List<UserPlaylist>,
    val remainingBookmarks: List<com.example.model.TrackBookmark>,
    val remainingTagOverrides: Map<String, com.example.model.TrackTagOverride>,
    val nextCurrentTrackId: String?
)

/**
 * Modular coordinator extracted from [KuroDeckViewModel] that removes deleted audio files
 * across Room FTS4 cache, playlists, bookmarks, tag overrides, favorites, and active queue.
 */
internal class TrackDeletionCoordinator(
    private val prefs: KuroDeckPreferences,
    private val libraryRepository: WalkmanLibraryRepository,
    private val queueWindow: PlaybackQueueWindowManager
) {
    suspend fun purgeDeletedTracks(
        state: KuroDeckUiState,
        deletedTracks: List<AudioTrack>
    ): TrackDeletionResult = withContext(Dispatchers.IO) {
        val deletedIds = deletedTracks.mapTo(HashSet(deletedTracks.size)) { it.id }

        // Remove imported SAF URIs + favorite flags
        for (track in deletedTracks) {
            try {
                prefs.removeImportedUri(track.uri)
            } catch (_: Throwable) {
            }
        }
        val favs = state.tracks.filter { it.isFavorite && it.id in deletedIds }.map { it.id }
        for (id in favs) {
            try {
                prefs.toggleFavorite(id)
            } catch (_: Throwable) {
            }
        }

        // Prune deleted IDs from playlists and persist changed playlists
        val updatedPlaylists = state.playlists.map { pl ->
            val filtered = pl.trackIds.filterNot { it in deletedIds }
            if (filtered.size != pl.trackIds.size) {
                val nextPl = pl.copy(trackIds = filtered)
                libraryRepository.upsertPlaylist(nextPl)
                nextPl
            } else pl
        }

        // Prune bookmarks & tag overrides belonging to deleted tracks
        val deletedBookmarks = state.bookmarks.filter { it.trackId in deletedIds }
        deletedBookmarks.forEach { bm -> libraryRepository.deleteBookmark(bm.id) }
        val remainingBookmarks = state.bookmarks.filterNot { it.trackId in deletedIds }

        val deletedOverrideIds = state.tagOverrides.keys.filter { it in deletedIds }
        deletedOverrideIds.forEach { tid -> libraryRepository.clearTagOverride(tid) }
        val remainingTagOverrides = state.tagOverrides - deletedIds

        // Prune cached tracks + FTS4 index
        libraryRepository.deleteCachedTracksByIds(deletedIds.toList())

        val remainingTracks = state.tracks.filterNot { it.id in deletedIds }
        val remainingTrackIdsSet = remainingTracks.mapTo(HashSet(remainingTracks.size)) { it.id }
        val remainingQueueIds = state.queueTrackIds
            .filter { it !in deletedIds && it in remainingTrackIdsSet }
            .ifEmpty { remainingTracks.map { it.id } }

        val nextCurrentId = if (state.currentTrackId in deletedIds) {
            val oldIdx = state.queueTrackIds.indexOf(state.currentTrackId)
            val fallbackId = if (oldIdx >= 0) {
                state.queueTrackIds.drop(oldIdx + 1).firstOrNull { it !in deletedIds && it in remainingTrackIdsSet }
                    ?: state.queueTrackIds.take(oldIdx).lastOrNull { it !in deletedIds && it in remainingTrackIdsSet }
            } else null
            fallbackId ?: remainingQueueIds.firstOrNull()
        } else {
            state.currentTrackId
        }

        TrackDeletionResult(
            remainingTracks = remainingTracks,
            remainingQueueIds = remainingQueueIds,
            remainingPlaylists = updatedPlaylists,
            remainingBookmarks = remainingBookmarks,
            remainingTagOverrides = remainingTagOverrides,
            nextCurrentTrackId = nextCurrentId
        )
    }

    fun syncControllerAfterDeletion(
        controller: MediaController?,
        resolvedQueue: List<AudioTrack>,
        nextTrackId: String?,
        wasPlaying: Boolean,
        activeTrackDeleted: Boolean
    ) {
        if (resolvedQueue.isEmpty()) {
            queueWindow.clear(controller)
        } else if (activeTrackDeleted) {
            queueWindow.syncWindow(
                controller = controller,
                tracks = resolvedQueue,
                startTrackId = nextTrackId,
                autoPlay = wasPlaying,
                startPositionMs = 0L,
                forceReset = true
            )
        } else {
            val curPos = controller?.currentPosition?.coerceAtLeast(0L) ?: 0L
            queueWindow.syncWindow(
                controller = controller,
                tracks = resolvedQueue,
                startTrackId = nextTrackId,
                autoPlay = wasPlaying,
                startPositionMs = curPos,
                forceReset = true
            )
        }
    }
}
