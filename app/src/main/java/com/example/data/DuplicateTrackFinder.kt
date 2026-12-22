package com.example.data

import com.example.model.AudioTrack
import java.util.Locale
import kotlin.math.abs

data class DuplicateTrackGroup(
    val key: String,
    val bestTrack: AudioTrack,
    val duplicates: List<AudioTrack>
) {
    val allTracks: List<AudioTrack> get() = listOf(bestTrack) + duplicates
}

/**
 * Detects exact and near-duplicate tracks in the library by matching normalized
 * title + artist (when present) and duration within ±3,000 ms.
 * Automatically picks the highest audio-quality file as [DuplicateTrackGroup.bestTrack].
 */
object DuplicateTrackFinder {
    const val DURATION_TOLERANCE_MS = 3_000L

    fun findGroups(tracks: List<AudioTrack>): List<DuplicateTrackGroup> {
        if (tracks.size < 2) return emptyList()
        val buckets = LinkedHashMap<String, MutableList<AudioTrack>>()
        for (track in tracks) {
            if (track.isCueChapter) continue
            val normTitle = normalize(track.title)
            if (normTitle.length < 2) continue
            val normArtist = normalize(track.artist)
            val key = "$normTitle::$normArtist"
            buckets.getOrPut(key) { ArrayList(2) }.add(track)
        }

        val groups = ArrayList<DuplicateTrackGroup>()
        for ((key, members) in buckets) {
            if (members.size < 2) continue
            // Sub-cluster by duration tolerance (±3s) so live vs studio versions stay separate
            val remaining = members.sortedBy { it.durationMs }.toMutableList()
            while (remaining.size >= 2) {
                val anchor = remaining.removeAt(0)
                val cluster = mutableListOf(anchor)
                val iter = remaining.iterator()
                while (iter.hasNext()) {
                    val candidate = iter.next()
                    if (abs(candidate.durationMs - anchor.durationMs) <= DURATION_TOLERANCE_MS) {
                        cluster.add(candidate)
                        iter.remove()
                    }
                }
                if (cluster.size >= 2) {
                    val ranked = cluster.sortedWith(
                        compareByDescending<AudioTrack> { it.isLossless }
                            .thenByDescending { it.sampleRateHz }
                            .thenByDescending { it.bitDepth }
                            .thenByDescending { it.bitrateKbps }
                            .thenByDescending { it.artworkUri != null }
                    )
                    groups.add(
                        DuplicateTrackGroup(
                            key = "${key}_${anchor.durationMs / 1000L}",
                            bestTrack = ranked.first(),
                            duplicates = ranked.drop(1)
                        )
                    )
                }
            }
        }
        return groups.sortedByDescending { it.duplicates.size }
    }

    private fun normalize(raw: String): String =
        raw.lowercase(Locale.ROOT)
            .replace(Regex("\\([^)]*\\)|\\[[^]]*]"), " ")
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()
}
