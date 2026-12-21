package com.example.data

import com.example.model.AudioTrack
import com.example.model.TrackPlayStat

/**
 * Offline built-in smart playlists computed instantaneously from local metadata & play stats.
 */
enum class SmartPlaylistKind(val id: String) {
    UNPLAYED("unplayed"),
    TOP_WEEK("top_week"),
    HI_RES_LOSSLESS("hires"),
    MISSING_META("missing_meta")
}

object SmartPlaylistEngine {

    private const val WEEK_MS = 7L * 24L * 60L * 60L * 1000L

    fun filter(
        kind: SmartPlaylistKind,
        tracks: List<AudioTrack>,
        playStats: Map<String, TrackPlayStat>,
        nowMs: Long = System.currentTimeMillis()
    ): List<AudioTrack> = when (kind) {
        SmartPlaylistKind.UNPLAYED -> tracks.filter { (playStats[it.id]?.playCount ?: 0) == 0 }
        SmartPlaylistKind.TOP_WEEK -> {
            val cutoff = nowMs - WEEK_MS
            tracks
                .filter { stat ->
                    val s = playStats[stat.id]
                    s != null && s.playCount > 0 && s.lastPlayedEpochMs >= cutoff
                }
                .sortedByDescending { playStats[it.id]?.totalListenedMs ?: 0L }
                .ifEmpty {
                    tracks
                        .filter { (playStats[it.id]?.playCount ?: 0) > 0 }
                        .sortedByDescending { playStats[it.id]?.playCount ?: 0 }
                }
        }
        SmartPlaylistKind.HI_RES_LOSSLESS -> tracks
            .filter { it.isLossless || it.sampleRateHz >= 48_000 || it.bitDepth >= 24 }
            .sortedWith(compareByDescending<AudioTrack> { it.bitDepth }.thenByDescending { it.sampleRateHz })
        SmartPlaylistKind.MISSING_META -> tracks.filter {
            it.artworkUri == null ||
                it.artist.isBlank() ||
                it.artist.equals("Unknown Artist", ignoreCase = true) ||
                it.artist.equals("UNKNOWN ARTIST", ignoreCase = true) ||
                it.genre.isBlank()
        }
    }

    /**
     * Purely offline Smart Queue / Radio Seed generator.
     * Ranks library tracks by affinity to [seed] using genre, artist, album artist,
     * folder, lossless/format similarity, and play history.
     */
    fun generateRadioQueue(
        seed: AudioTrack,
        library: List<AudioTrack>,
        playStats: Map<String, TrackPlayStat> = emptyMap(),
        maxItems: Int = 50
    ): List<AudioTrack> {
        if (library.isEmpty()) return listOf(seed)
        val seedGenre = seed.genre.trim().lowercase()
        val seedArtist = seed.artist.trim().lowercase()
        val seedAlbumArtist = seed.albumArtist.trim().lowercase()
        val seedAlbum = seed.album.trim().lowercase()
        val seedFolder = seed.folderName.trim().lowercase()

        val scored = library
            .asSequence()
            .filter { it.id != seed.id }
            .map { t ->
                var score = 0
                val g = t.genre.trim().lowercase()
                val a = t.artist.trim().lowercase()
                val aa = t.albumArtist.trim().lowercase()
                val alb = t.album.trim().lowercase()
                val f = t.folderName.trim().lowercase()

                if (seedGenre.isNotEmpty() && g == seedGenre) score += 45
                if (seedArtist.isNotEmpty() && a == seedArtist) score += 35
                if (seedAlbumArtist.isNotEmpty() && aa == seedAlbumArtist) score += 20
                if (seedAlbum.isNotEmpty() && alb == seedAlbum) score += 10
                if (seedFolder.isNotEmpty() && f == seedFolder) score += 12
                if (t.isLossless == seed.isLossless) score += 6
                val srDiff = kotlin.math.abs(t.sampleRateHz - seed.sampleRateHz)
                if (srDiff <= 4_000) score += 4

                // Small popularity nudge from local play stats
                val plays = (playStats[t.id]?.playCount ?: 0).coerceAtMost(20)
                score += (plays / 2)

                t to score
            }
            .sortedWith(compareByDescending<Pair<AudioTrack, Int>> { it.second }.thenBy { it.first.title.lowercase() })
            .take((maxItems - 1).coerceAtLeast(0))
            .map { it.first }
            .toList()

        return listOf(seed) + scored
    }
}
