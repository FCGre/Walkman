package com.example.data.db

import android.content.Context
import com.example.data.KuroDeckPreferences
import com.example.data.RealWaveformExtractor
import com.example.data.TrackIndexCache
import com.example.data.WalkmanBackupPayload
import com.example.model.AudioTrack
import com.example.model.TrackBookmark
import com.example.model.TrackPlayStat
import com.example.model.TrackTagOverride
import com.example.model.UserPlaylist
import com.example.util.WalkmanDiagnostics
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Unified local Room SQLite repository for structured Walkman library data
 * (playlists, bookmarks, tag overrides, listening stats, and cached LRCLIB lyrics).
 * Automatically migrates legacy DataStore string-sets on first run with zero data loss.
 */
class WalkmanLibraryRepository(
    private val dao: WalkmanDao,
    private val legacyPrefs: KuroDeckPreferences? = null
) {

    val playlistsFlow: Flow<List<UserPlaylist>> =
        dao.observePlaylists().map { list -> list.map { it.toDomain() } }

    val bookmarksFlow: Flow<List<TrackBookmark>> =
        dao.observeBookmarks().map { list -> list.map { it.toDomain() } }

    val tagOverridesFlow: Flow<Map<String, TrackTagOverride>> =
        dao.observeTagOverrides().map { list -> list.associate { it.trackId to it.toDomain() } }

    val playStatsFlow: Flow<Map<String, TrackPlayStat>> =
        dao.observePlayStats().map { list -> list.associate { it.trackId to it.toDomain() } }

    suspend fun migrateFromDataStoreIfNeeded() {
        val prefs = legacyPrefs ?: return
        if (prefs.isRoomMigrationCompleted()) return

        runCatching {
            val legacyPlaylists = prefs.userPlaylistsFlow.first()
            if (legacyPlaylists.isNotEmpty() && dao.getAllPlaylists().isEmpty()) {
                dao.upsertPlaylists(legacyPlaylists.map(UserPlaylistEntity::fromDomain))
            }

            val legacyBookmarks = prefs.bookmarksFlow.first()
            if (legacyBookmarks.isNotEmpty() && dao.getAllBookmarks().isEmpty()) {
                dao.upsertBookmarks(legacyBookmarks.map(TrackBookmarkEntity::fromDomain))
            }

            val legacyOverrides = prefs.tagOverridesFlow.first().values.toList()
            if (legacyOverrides.isNotEmpty() && dao.getAllTagOverrides().isEmpty()) {
                dao.upsertTagOverrides(legacyOverrides.map(TrackTagOverrideEntity::fromDomain))
            }

            val legacyStats = prefs.playStatsFlow.first().values.toList()
            if (legacyStats.isNotEmpty() && dao.getAllPlayStats().isEmpty()) {
                dao.upsertPlayStats(legacyStats.map(TrackPlayStatEntity::fromDomain))
            }

            prefs.markRoomMigrationCompleted()
            WalkmanDiagnostics.log(
                "ROOM",
                "Migrated legacy DataStore -> SQLite (${legacyPlaylists.size} playlists, ${legacyBookmarks.size} bookmarks, ${legacyOverrides.size} tags, ${legacyStats.size} stats)"
            )
        }.onFailure { err ->
            WalkmanDiagnostics.log("ROOM", "Migration warning: ${err.message}")
        }
    }

    suspend fun getAllPlaylists(): List<UserPlaylist> =
        runCatching { dao.getAllPlaylists().map { it.toDomain() } }
            .onFailure { WalkmanDiagnostics.log("ROOM", "getAllPlaylists failed: ${it.message}") }
            .getOrDefault(emptyList())

    suspend fun saveAllPlaylists(playlists: List<UserPlaylist>) {
        runCatching { dao.replaceAllPlaylists(playlists.map(UserPlaylistEntity::fromDomain)) }
            .onFailure { WalkmanDiagnostics.log("ROOM", "saveAllPlaylists failed: ${it.message}") }
    }

    suspend fun upsertPlaylist(playlist: UserPlaylist) {
        runCatching { dao.upsertPlaylist(UserPlaylistEntity.fromDomain(playlist)) }
            .onFailure { WalkmanDiagnostics.log("ROOM", "upsertPlaylist failed: ${it.message}") }
    }

    suspend fun deletePlaylist(playlistId: String) {
        runCatching { dao.deletePlaylist(playlistId) }
            .onFailure { WalkmanDiagnostics.log("ROOM", "deletePlaylist failed: ${it.message}") }
    }

    suspend fun getAllBookmarks(): List<TrackBookmark> =
        runCatching { dao.getAllBookmarks().map { it.toDomain() } }
            .onFailure { WalkmanDiagnostics.log("ROOM", "getAllBookmarks failed: ${it.message}") }
            .getOrDefault(emptyList())

    suspend fun saveAllBookmarks(bookmarks: List<TrackBookmark>) {
        runCatching { dao.replaceAllBookmarks(bookmarks.map(TrackBookmarkEntity::fromDomain)) }
            .onFailure { WalkmanDiagnostics.log("ROOM", "saveAllBookmarks failed: ${it.message}") }
    }

    suspend fun upsertBookmark(bookmark: TrackBookmark) {
        runCatching { dao.upsertBookmark(TrackBookmarkEntity.fromDomain(bookmark)) }
            .onFailure { WalkmanDiagnostics.log("ROOM", "upsertBookmark failed: ${it.message}") }
    }

    suspend fun deleteBookmark(bookmarkId: String) {
        runCatching { dao.deleteBookmark(bookmarkId) }
            .onFailure { WalkmanDiagnostics.log("ROOM", "deleteBookmark failed: ${it.message}") }
    }

    suspend fun getAllTagOverrides(): Map<String, TrackTagOverride> =
        runCatching { dao.getAllTagOverrides().associate { it.trackId to it.toDomain() } }
            .onFailure { WalkmanDiagnostics.log("ROOM", "getAllTagOverrides failed: ${it.message}") }
            .getOrDefault(emptyMap())

    suspend fun saveTagOverride(override: TrackTagOverride) {
        runCatching { dao.upsertTagOverride(TrackTagOverrideEntity.fromDomain(override)) }
            .onFailure { WalkmanDiagnostics.log("ROOM", "saveTagOverride failed: ${it.message}") }
    }

    suspend fun clearTagOverride(trackId: String) {
        runCatching { dao.deleteTagOverride(trackId) }
            .onFailure { WalkmanDiagnostics.log("ROOM", "clearTagOverride failed: ${it.message}") }
    }

    suspend fun getAllPlayStats(): Map<String, TrackPlayStat> =
        runCatching { dao.getAllPlayStats().associate { it.trackId to it.toDomain() } }
            .onFailure { WalkmanDiagnostics.log("ROOM", "getAllPlayStats failed: ${it.message}") }
            .getOrDefault(emptyMap())

    suspend fun recordTrackPlayStat(
        trackId: String,
        incrementPlay: Boolean,
        addListenedMs: Long
    ): TrackPlayStat {
        val prev = runCatching { dao.getPlayStat(trackId)?.toDomain() }.getOrNull()
            ?: TrackPlayStat(trackId = trackId)
        val updated = prev.copy(
            playCount = prev.playCount + if (incrementPlay) 1 else 0,
            totalListenedMs = prev.totalListenedMs + addListenedMs.coerceAtLeast(0L),
            lastPlayedEpochMs = if (incrementPlay || prev.lastPlayedEpochMs == 0L) {
                System.currentTimeMillis()
            } else {
                prev.lastPlayedEpochMs
            }
        )
        runCatching { dao.upsertPlayStat(TrackPlayStatEntity.fromDomain(updated)) }
            .onFailure { WalkmanDiagnostics.log("ROOM", "recordTrackPlayStat failed: ${it.message}") }
        return updated
    }

    suspend fun getCachedLyrics(trackId: String): CachedLyricsEntity? =
        runCatching { dao.getCachedLyrics(trackId) }
            .onFailure { WalkmanDiagnostics.log("ROOM", "getCachedLyrics failed: ${it.message}") }
            .getOrNull()

    suspend fun saveCachedLyrics(trackId: String, rawLrc: String, sourceLabel: String) {
        runCatching {
            dao.upsertCachedLyrics(
                CachedLyricsEntity(
                    trackId = trackId,
                    rawLrc = rawLrc,
                    sourceLabel = sourceLabel,
                    fetchedAtEpochMs = System.currentTimeMillis()
                )
            )
        }.onFailure { WalkmanDiagnostics.log("ROOM", "saveCachedLyrics failed: ${it.message}") }
    }

    suspend fun clearCachedLyrics() {
        runCatching { dao.clearCachedLyrics() }
            .onFailure { WalkmanDiagnostics.log("ROOM", "clearCachedLyrics failed: ${it.message}") }
    }

    suspend fun loadCachedTracks(context: Context): List<AudioTrack> {
        return runCatching {
            RealWaveformExtractor.ensureLoaded(context)
            val fromRoom = dao.getAllCachedTracks()
            if (fromRoom.isNotEmpty()) {
                return@runCatching fromRoom.map { it.toDomain() }
            }
            val legacy = TrackIndexCache.loadCachedTracks(context)
            if (legacy.isNotEmpty()) {
                dao.replaceAllCachedTracks(
                    legacy.filter { !it.isCueChapter }.take(5000).map { CachedTrackEntity.fromDomain(it) }
                )
                TrackIndexCache.clear(context)
                WalkmanDiagnostics.log("ROOM", "Migrated ${legacy.size} tracks from binary cache -> SQLite FTS4")
            }
            legacy
        }.getOrElse { TrackIndexCache.loadCachedTracks(context) }
    }

    suspend fun saveCachedTracks(tracks: List<AudioTrack>) {
        try {
            val entities = tracks
                .asSequence()
                .filter { !it.isCueChapter }
                .take(5000)
                .map { CachedTrackEntity.fromDomain(it) }
                .toList()
            dao.replaceAllCachedTracks(entities)
        } catch (_: Throwable) {}
    }

    /**
     * Incrementally syncs Room cached tracks and FTS4 index by deleting only removed IDs
     * and upserting only added or modified track rows.
     */
    suspend fun syncCachedTracksDelta(tracks: List<AudioTrack>) {
        try {
            val desired = tracks
                .asSequence()
                .filter { !it.isCueChapter }
                .take(5000)
                .map { CachedTrackEntity.fromDomain(it) }
                .toList()
            val desiredById = desired.associateBy { it.id }
            val existingById = dao.getAllCachedTracks().associateBy { it.id }

            val removedIds = existingById.keys.filter { it !in desiredById }
            if (removedIds.isNotEmpty()) {
                removedIds.chunked(500).forEach { chunk ->
                    dao.deleteCachedTracksByIds(chunk)
                }
            }
            val changed = desired.filter { row -> existingById[row.id] != row }
            if (changed.isNotEmpty()) {
                changed.chunked(500).forEach { chunk ->
                    dao.upsertCachedTracks(chunk)
                }
            }
        } catch (_: Throwable) {}
    }

    suspend fun patchCachedTrack(track: AudioTrack) {
        if (track.isCueChapter) return
        try {
            dao.upsertCachedTrack(CachedTrackEntity.fromDomain(track))
        } catch (_: Throwable) {}
    }

    suspend fun searchCachedTracksFts(query: String): List<AudioTrack> {
        val tokens = query.trim()
            .split(Regex("\\s+"))
            .map { token -> token.replace(Regex("[^\\p{L}\\p{N}_]"), "") }
            .filter { it.length >= 2 }
        if (tokens.isEmpty()) return emptyList()
        val ftsExpr = tokens.joinToString(" AND ") { "$it*" }
        return runCatching {
            dao.searchCachedTracksFts(ftsExpr).map { it.toDomain() }
        }.getOrDefault(emptyList())
    }

    suspend fun deleteCachedTracksByIds(trackIds: List<String>) {
        if (trackIds.isEmpty()) return
        try {
            trackIds.chunked(200).forEach { chunk ->
                dao.deleteCachedTracksByIds(chunk)
            }
        } catch (_: Throwable) {
        }
    }

    suspend fun clearCachedTracks() {
        try {
            dao.clearCachedTracks()
        } catch (_: Throwable) {
        }
    }

    suspend fun restoreFromBackup(payload: WalkmanBackupPayload) {
        runCatching {
            dao.replaceAllPlaylists(payload.playlists.map(UserPlaylistEntity::fromDomain))
            dao.replaceAllBookmarks(payload.bookmarks.map(TrackBookmarkEntity::fromDomain))
            dao.replaceAllTagOverrides(payload.tagOverrides.values.map(TrackTagOverrideEntity::fromDomain))
        }.onFailure { WalkmanDiagnostics.log("ROOM", "restoreFromBackup failed: ${it.message}") }
    }
}
