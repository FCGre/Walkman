package com.example.data

import com.example.model.AudioTrack
import com.example.model.TrackPlayStat

enum class StatsTimeRange(val label: String, val windowMs: Long?) {
    WEEK("7D", 7L * 24L * 60L * 60L * 1000L),
    MONTH("30D", 30L * 24L * 60L * 60L * 1000L),
    ALL("ALL", null)
}

data class TopGroupStat(
    val name: String,
    val subtitle: String,
    val playCount: Int,
    val totalListenedMs: Long
)

data class StatsSummary(
    val range: StatsTimeRange,
    val totalMs: Long,
    val totalPlays: Int,
    val losslessPct: Int,
    val topTracks: List<Pair<AudioTrack, TrackPlayStat>>,
    val topArtists: List<TopGroupStat>,
    val topAlbums: List<TopGroupStat>,
    val recent: List<AudioTrack>
)

/**
 * Pure statistics aggregation engine supporting time-window filtering (7D / 30D / ALL),
 * Top Tracks, Top Artists, and Top Albums.
 */
object ListeningStatsCalculator {

    fun calculate(
        tracks: List<AudioTrack>,
        playStats: Map<String, TrackPlayStat>,
        range: StatsTimeRange,
        nowMs: Long = System.currentTimeMillis()
    ): StatsSummary {
        val byId = tracks.associateBy { it.id }
        val cutoffMs = range.windowMs?.let { nowMs - it } ?: 0L

        val filteredStats = if (cutoffMs > 0L) {
            playStats.values.filter { it.lastPlayedEpochMs >= cutoffMs }
        } else {
            playStats.values.toList()
        }

        val totalMs = filteredStats.sumOf { it.totalListenedMs }
        val totalPlays = filteredStats.sumOf { it.playCount }
        val losslessCount = tracks.count { it.isLossless }
        val losslessPct = if (tracks.isEmpty()) 0 else (losslessCount * 100 / tracks.size)

        val topTracks = filteredStats
            .filter { it.playCount > 0 || it.totalListenedMs > 0L }
            .sortedWith(
                compareByDescending<TrackPlayStat> { it.playCount }
                    .thenByDescending { it.totalListenedMs }
            )
            .mapNotNull { stat -> byId[stat.trackId]?.let { it to stat } }
            .take(10)

        val topArtists = filteredStats
            .mapNotNull { stat -> byId[stat.trackId]?.let { it.artist to stat } }
            .groupBy({ it.first }, { it.second })
            .map { (artist, list) ->
                TopGroupStat(
                    name = artist,
                    subtitle = "${list.size} TRK",
                    playCount = list.sumOf { it.playCount },
                    totalListenedMs = list.sumOf { it.totalListenedMs }
                )
            }
            .sortedWith(compareByDescending<TopGroupStat> { it.totalListenedMs }.thenByDescending { it.playCount })
            .take(6)

        val topAlbums = filteredStats
            .mapNotNull { stat -> byId[stat.trackId]?.let { it to stat } }
            .groupBy { (track, _) -> track.album.ifBlank { "Single / Unknown" } }
            .map { (album, pairs) ->
                val leadArtist = pairs.firstOrNull()?.first?.artist.orEmpty()
                TopGroupStat(
                    name = album,
                    subtitle = leadArtist,
                    playCount = pairs.sumOf { it.second.playCount },
                    totalListenedMs = pairs.sumOf { it.second.totalListenedMs }
                )
            }
            .sortedWith(compareByDescending<TopGroupStat> { it.totalListenedMs }.thenByDescending { it.playCount })
            .take(6)

        val recent = filteredStats
            .filter { it.lastPlayedEpochMs > 0L }
            .sortedByDescending { it.lastPlayedEpochMs }
            .mapNotNull { stat -> byId[stat.trackId] }
            .take(8)

        return StatsSummary(
            range = range,
            totalMs = totalMs,
            totalPlays = totalPlays,
            losslessPct = losslessPct,
            topTracks = topTracks,
            topArtists = topArtists,
            topAlbums = topAlbums,
            recent = recent
        )
    }

    fun formatTotalDuration(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val hrs = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return when {
            hrs > 0L -> "${hrs}H ${mins}M"
            mins > 0L -> "${mins}M ${secs}S"
            else -> "${secs}S"
        }
    }
}
