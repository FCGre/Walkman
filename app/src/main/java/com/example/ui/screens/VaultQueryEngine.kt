package com.example.ui.screens

import androidx.compose.runtime.Immutable
import com.example.model.AudioTrack
import com.example.model.TrackPlayStat
import com.example.model.UserPlaylist

enum class VaultFilter(val label: String) {
    ALL("ALL"),
    FLAC("FLAC"),
    HIRES("HI-RES"),
    MP3_AAC("MP3/AAC"),
    FAVORITES("FAV")
}

enum class VaultSort(val label: String) {
    RECENT("RECENT"),
    TITLE("A-Z"),
    ARTIST("ARTIST"),
    HIRES("HIRES")
}

enum class VaultBrowseMode(val label: String) {
    TRACKS("TRACKS"),
    FAVORITES("FAV"),
    ALBUMS("ALBUMS"),
    ARTISTS("ARTISTS"),
    FOLDERS("FOLDERS"),
    PLAYLISTS("PLAYLISTS")
}

@Immutable
internal data class VaultGroupItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val tracks: List<AudioTrack>,
    val artworkUri: String? = null,
    val coverResId: Int? = null,
    val isPlaylist: Boolean = false,
    val isSmart: Boolean = false
)

/**
 * Pure filtering, sorting, and grouping computations for VaultScreen.
 * Executed on Dispatchers.Default for large libraries (>120 tracks) to guarantee
 * zero main-thread frame drops while typing search queries or switching browse modes.
 */
internal object VaultQueryEngine {

    const val ASYNC_OFFLOAD_THRESHOLD = 120

    fun filterAndSortTracks(
        tracks: List<AudioTrack>,
        searchQuery: String,
        activeFilter: VaultFilter,
        activeSort: VaultSort
    ): List<AudioTrack> {
        val q = searchQuery.trim()
        val base = tracks.filter { track ->
            val fmt = track.formatLabel.uppercase()
            val matchesFilter = when (activeFilter) {
                VaultFilter.ALL -> true
                VaultFilter.FLAC -> fmt.contains("FLAC") || fmt.contains("WAV") || fmt.contains("ALAC")
                VaultFilter.HIRES -> track.isLossless && (track.bitDepth >= 24 || track.sampleRateHz > 48000 || fmt.contains("FLAC"))
                VaultFilter.MP3_AAC -> fmt.contains("MP3") || fmt.contains("AAC") || fmt.contains("M4A") || fmt.contains("OGG") || fmt.contains("OPUS")
                VaultFilter.FAVORITES -> track.isFavorite
            }
            val matchesQuery = q.isEmpty() ||
                track.title.contains(q, ignoreCase = true) ||
                track.artist.contains(q, ignoreCase = true) ||
                track.album.contains(q, ignoreCase = true) ||
                track.folderName.contains(q, ignoreCase = true) ||
                track.formatLabel.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }
        return when (activeSort) {
            VaultSort.RECENT -> base
            VaultSort.TITLE -> base.sortedBy { it.title.lowercase() }
            VaultSort.ARTIST -> base.sortedBy { it.artist.lowercase() }
            VaultSort.HIRES -> base.sortedWith(
                compareByDescending<AudioTrack> { it.isLossless }
                    .thenByDescending { it.sampleRateHz }
                    .thenBy { it.title.lowercase() }
            )
        }
    }

    fun buildGroups(
        filteredTracks: List<AudioTrack>,
        playlists: List<UserPlaylist>,
        allTracks: List<AudioTrack>,
        playStats: Map<String, TrackPlayStat>,
        browseMode: VaultBrowseMode
    ): List<VaultGroupItem> {
        if (browseMode == VaultBrowseMode.TRACKS || browseMode == VaultBrowseMode.FAVORITES) return emptyList()

        return when (browseMode) {
            VaultBrowseMode.ALBUMS -> filteredTracks.groupBy { it.album }.entries
                .sortedBy { it.key.lowercase() }
                .map { (album, list) ->
                    VaultGroupItem(
                        id = album,
                        title = album,
                        subtitle = "${list.firstOrNull()?.artist ?: "VARIOUS"} // ${list.size} TRK",
                        tracks = list,
                        artworkUri = list.firstNotNullOfOrNull { it.artworkUri },
                        coverResId = list.firstOrNull()?.coverResId
                    )
                }

            VaultBrowseMode.ARTISTS -> filteredTracks.groupBy { it.artist }.entries
                .sortedBy { it.key.lowercase() }
                .map { (artist, list) ->
                    val albumCount = list.map { it.album }.distinct().size
                    VaultGroupItem(
                        id = artist,
                        title = artist,
                        subtitle = "$albumCount ALBUM(S) // ${list.size} TRK",
                        tracks = list,
                        artworkUri = list.firstNotNullOfOrNull { it.artworkUri },
                        coverResId = list.firstOrNull()?.coverResId
                    )
                }

            VaultBrowseMode.FOLDERS -> filteredTracks.groupBy { it.folderName }.entries
                .sortedBy { it.key.lowercase() }
                .map { (folder, list) ->
                    val lossless = list.count { it.isLossless }
                    VaultGroupItem(
                        id = folder,
                        title = folder,
                        subtitle = "${list.size} FILES // $lossless LOSSLESS",
                        tracks = list,
                        artworkUri = list.firstNotNullOfOrNull { it.artworkUri },
                        coverResId = list.firstOrNull()?.coverResId
                    )
                }

            VaultBrowseMode.PLAYLISTS -> {
                val trackMap = allTracks.associateBy { it.id }
                val hiResList = allTracks.filter { it.isLossless }
                val mostPlayedList = playStats.values
                    .filter { it.playCount > 0 }
                    .sortedWith(
                        compareByDescending<TrackPlayStat> { it.playCount }
                            .thenByDescending { it.totalListenedMs }
                    )
                    .mapNotNull { trackMap[it.trackId] }
                val recentlyPlayedList = playStats.values
                    .filter { it.lastPlayedEpochMs > 0L }
                    .sortedByDescending { it.lastPlayedEpochMs }
                    .mapNotNull { trackMap[it.trackId] }
                val forgottenGemsList = allTracks.filter { t ->
                    val stat = playStats[t.id]
                    stat == null || stat.playCount == 0
                }
                val recentlyAddedList = allTracks.take(40)
                val favList = allTracks.filter { it.isFavorite }

                val smartGroups = listOf(
                    VaultGroupItem(
                        id = "smart_most_played",
                        title = "MOST PLAYED ROTATION",
                        subtitle = "SMART // ${mostPlayedList.size} TOP TRACKS",
                        tracks = mostPlayedList,
                        artworkUri = mostPlayedList.firstNotNullOfOrNull { it.artworkUri },
                        isSmart = true
                    ),
                    VaultGroupItem(
                        id = "smart_recently_added",
                        title = "RECENTLY ADDED",
                        subtitle = "SMART // ${recentlyAddedList.size} NEWEST TRACKS",
                        tracks = recentlyAddedList,
                        artworkUri = recentlyAddedList.firstNotNullOfOrNull { it.artworkUri },
                        isSmart = true
                    ),
                    VaultGroupItem(
                        id = "smart_hires",
                        title = "HI-RES & LOSSLESS VAULT",
                        subtitle = "SMART // ${hiResList.size} LOSSLESS TRACKS",
                        tracks = hiResList,
                        artworkUri = hiResList.firstNotNullOfOrNull { it.artworkUri },
                        isSmart = true
                    ),
                    VaultGroupItem(
                        id = "smart_recent",
                        title = "RECENTLY PLAYED",
                        subtitle = "SMART // ${recentlyPlayedList.size} RECENT SESSIONS",
                        tracks = recentlyPlayedList,
                        artworkUri = recentlyPlayedList.firstNotNullOfOrNull { it.artworkUri },
                        isSmart = true
                    ),
                    VaultGroupItem(
                        id = "smart_forgotten",
                        title = "FORGOTTEN GEMS",
                        subtitle = "SMART // ${forgottenGemsList.size} UNPLAYED TRACKS",
                        tracks = forgottenGemsList,
                        artworkUri = forgottenGemsList.firstNotNullOfOrNull { it.artworkUri },
                        isSmart = true
                    ),
                    VaultGroupItem(
                        id = "smart_favorites",
                        title = "FAVORITE TAPES",
                        subtitle = "SMART // ${favList.size} STARRED TRACKS",
                        tracks = favList,
                        artworkUri = favList.firstNotNullOfOrNull { it.artworkUri },
                        isSmart = true
                    )
                )

                val userGroups = playlists.map { pl ->
                    val plTracks = pl.trackIds.mapNotNull { trackMap[it] }
                    VaultGroupItem(
                        id = pl.id,
                        title = pl.name,
                        subtitle = "${plTracks.size} TRACK(S) // CUSTOM PLAYLIST",
                        tracks = plTracks,
                        artworkUri = plTracks.firstNotNullOfOrNull { it.artworkUri },
                        coverResId = plTracks.firstOrNull()?.coverResId,
                        isPlaylist = true
                    )
                }
                smartGroups + userGroups
            }

            VaultBrowseMode.TRACKS, VaultBrowseMode.FAVORITES -> emptyList()
        }
    }

    @Immutable
    data class FolderTreeLevel(
        val currentSegments: List<String>,
        val childFolders: List<FolderBranch>,
        val directTracks: List<AudioTrack>,
        val recursiveTracks: List<AudioTrack>
    )

    @Immutable
    data class FolderBranch(
        val name: String,
        val fullSegments: List<String>,
        val subfolderCount: Int,
        val trackCount: Int,
        val losslessCount: Int,
        val recursiveTracks: List<AudioTrack>
    )

    /**
     * Parses folder hierarchy segments from each track's folderName / URI path
     * (e.g. "Music/Albums/Pink Floyd" -> ["Music", "Albums", "Pink Floyd"]).
     */
    fun extractFolderSegments(track: AudioTrack): List<String> {
        val raw = track.folderName
            .replace('\\', '/')
            .trim()
            .trim('/')
        if (raw.contains('/')) {
            val parts = raw.split('/').map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.isNotEmpty()) return parts
        }
        val decodedUri = runCatching { android.net.Uri.decode(track.uri) }.getOrDefault(track.uri)
        val storageIdx = decodedUri.indexOf("primary:", ignoreCase = true)
        if (storageIdx >= 0) {
            val rel = decodedUri.substring(storageIdx + 8).trim('/')
            val parts = rel.split('/').filter { it.isNotBlank() }
            if (parts.size > 1) return parts.dropLast(1)
        }
        return listOf(raw.ifBlank { "INTERNAL STORAGE" })
    }

    fun buildFolderTreeLevel(
        tracks: List<AudioTrack>,
        currentPath: List<String>
    ): FolderTreeLevel {
        val childBucket = LinkedHashMap<String, MutableList<Pair<AudioTrack, List<String>>>>()
        val direct = ArrayList<AudioTrack>()
        val recursive = ArrayList<AudioTrack>()

        for (track in tracks) {
            val segs = extractFolderSegments(track)
            if (segs.size < currentPath.size) continue
            var prefixMatch = true
            for (i in currentPath.indices) {
                if (!segs[i].equals(currentPath[i], ignoreCase = true)) {
                    prefixMatch = false
                    break
                }
            }
            if (!prefixMatch) continue

            recursive.add(track)
            if (segs.size == currentPath.size) {
                direct.add(track)
            } else {
                val childName = segs[currentPath.size]
                childBucket.getOrPut(childName) { ArrayList() }.add(track to segs)
            }
        }

        val branches = childBucket.entries
            .sortedBy { it.key.lowercase() }
            .map { (name, items) ->
                val childTracks = items.map { it.first }
                val subNames = items.mapNotNull { (_, s) -> s.getOrNull(currentPath.size + 1) }.distinct().size
                FolderBranch(
                    name = name,
                    fullSegments = currentPath + name,
                    subfolderCount = subNames,
                    trackCount = childTracks.size,
                    losslessCount = childTracks.count { it.isLossless },
                    recursiveTracks = childTracks
                )
            }

        return FolderTreeLevel(
            currentSegments = currentPath,
            childFolders = branches,
            directTracks = direct,
            recursiveTracks = recursive
        )
    }
}
