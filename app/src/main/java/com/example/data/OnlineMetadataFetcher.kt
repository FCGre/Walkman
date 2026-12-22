package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder

enum class MetadataSourceFilter(val id: String, val label: String) {
    ALL("ALL", "ALL"),
    TIDAL("TIDAL", "TIDAL"),
    SPOTIFY("SPOTIFY", "SPOTIFY"),
    ITUNES("ITUNES", "ITUNES")
}

data class OnlineTrackMetadataMatch(
    val title: String,
    val artist: String,
    val album: String,
    val genre: String = "",
    val year: String = "",
    val trackNumber: String = "",
    val artworkUrl: String? = null,
    val source: String = "ITUNES",
    val externalUrl: String? = null
)

/**
 * Multi-provider online track metadata & high-resolution cover art fetcher powered by [WalkmanHttpClient].
 * Supports:
 * - **TIDAL**: Hi-Res Tidal catalog metadata & 1280x1280 JPEG artwork via Songlink/Odesli resolution
 * - **SPOTIFY**: Official Spotify catalog tracks & 640px SCdn album covers via Songlink/Odesli resolution
 * - **ITUNES**: Apple Music / iTunes catalog (1000x1000 artwork, genre, release year, track number)
 * - **MUSICBRAINZ / DEEZER**: Automatic fallback for indie & OST recordings
 */
object OnlineMetadataFetcher {

    private const val ODESLI_ENDPOINT = "https://api.song.link/v1-alpha.1/links"

    suspend fun searchTrack(
        queryTitle: String,
        queryArtist: String = "",
        queryAlbum: String = "",
        sourceFilter: MetadataSourceFilter = MetadataSourceFilter.ALL
    ): List<OnlineTrackMetadataMatch> = withContext(Dispatchers.IO) {
        val rawTrimmed = queryTitle.trim()
        // Direct Spotify / Tidal / Apple Music URL pasted by user
        if (rawTrimmed.startsWith("https://open.spotify.com/") ||
            rawTrimmed.startsWith("https://tidal.com/") ||
            rawTrimmed.startsWith("https://listen.tidal.com/") ||
            rawTrimmed.startsWith("https://music.apple.com/")
        ) {
            val directOdesli = try {
                queryOdesli(rawTrimmed, seed = null)
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (_: Exception) {
                emptyList()
            }
            if (directOdesli.isNotEmpty()) {
                return@withContext filterMatches(directOdesli, sourceFilter)
            }
        }

        val cleanTitle = cleanQueryToken(queryTitle)
        val cleanArtist = cleanQueryToken(queryArtist)
            .takeUnless { it.equals("unknown artist", ignoreCase = true) || it.equals("<unknown>", ignoreCase = true) }
            .orEmpty()
        val combined = listOf(cleanArtist, cleanTitle)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { cleanQueryToken(queryAlbum) }
        if (combined.isBlank()) return@withContext emptyList()

        val itunes = try {
            queryItunes(combined)
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: Exception) {
            emptyList()
        }
        if (sourceFilter == MetadataSourceFilter.ITUNES && itunes.isNotEmpty()) {
            return@withContext itunes
        }

        // Cross-resolve top iTunes matches (or Deezer fallback if iTunes returned empty) into TIDAL & SPOTIFY
        val seedList = if (itunes.isNotEmpty()) {
            itunes
        } else {
            try {
                queryDeezerFallback(combined)
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (_: Exception) {
                emptyList()
            }
        }

        val resolvedPlatforms: List<OnlineTrackMetadataMatch> = if (
            sourceFilter != MetadataSourceFilter.ITUNES && seedList.isNotEmpty()
        ) {
            coroutineScope {
                seedList.take(2).mapNotNull { seed ->
                    val link = seed.externalUrl ?: return@mapNotNull null
                    async {
                        try {
                            queryOdesli(link, seed)
                        } catch (ce: kotlinx.coroutines.CancellationException) {
                            throw ce
                        } catch (_: Exception) {
                            emptyList()
                        }
                    }
                }.awaitAll().flatten()
            }
        } else {
            emptyList()
        }

        val merged = buildList {
            when (sourceFilter) {
                MetadataSourceFilter.TIDAL -> {
                    addAll(resolvedPlatforms.filter { it.source == "TIDAL" })
                    if (isEmpty()) addAll(resolvedPlatforms)
                }
                MetadataSourceFilter.SPOTIFY -> {
                    addAll(resolvedPlatforms.filter { it.source == "SPOTIFY" })
                    if (isEmpty()) addAll(resolvedPlatforms)
                }
                MetadataSourceFilter.ITUNES -> {
                    addAll(itunes)
                }
                MetadataSourceFilter.ALL -> {
                    // Interleave Tidal, Spotify, and iTunes hits clearly for multi-source selection
                    addAll(resolvedPlatforms.filter { it.source == "TIDAL" })
                    addAll(resolvedPlatforms.filter { it.source == "SPOTIFY" })
                    addAll(itunes)
                    if (itunes.isEmpty()) addAll(seedList)
                }
            }
        }

        if (merged.isNotEmpty()) {
            return@withContext deduplicateMatches(merged).take(12)
        }

        val mb = try {
            queryMusicBrainz(cleanTitle.ifBlank { combined }, cleanArtist)
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: Exception) {
            emptyList()
        }
        filterMatches(mb, sourceFilter)
    }

    /**
     * Downloads a remote album cover URL via [WalkmanHttpClient] and stores a crisp JPEG (<= 1000px)
     * in Walkman's persistent internal cover folder, returning a local `file://` URI string.
     */
    suspend fun downloadCoverToLocal(
        context: Context,
        imageUrl: String,
        trackId: String
    ): String? = withContext(Dispatchers.IO) {
        if (imageUrl.isBlank()) return@withContext null
        try {
            val bytes = WalkmanHttpClient.getBytes(imageUrl) ?: return@withContext null
            if (bytes.isEmpty()) return@withContext null

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sampleSize = 1
            while (maxDim / (sampleSize * 2) >= 1000) {
                sampleSize *= 2
            }
            val decoded = BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                BitmapFactory.Options().apply { inSampleSize = sampleSize }
            ) ?: return@withContext null

            try {
                val dir = File(context.filesDir, "custom_covers").apply { mkdirs() }
                val safeHash = trackId.hashCode().toUInt().toString(16)
                val outFile = File(dir, "online_${safeHash}_${System.currentTimeMillis()}.jpg")
                FileOutputStream(outFile).use { fos ->
                    decoded.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                }
                Uri.fromFile(outFile).toString()
            } finally {
                decoded.recycle()
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        }
    }

    private fun queryItunes(term: String): List<OnlineTrackMetadataMatch> {
        val encoded = URLEncoder.encode(term, "UTF-8")
        val url = "https://itunes.apple.com/search?term=$encoded&entity=song&limit=6"
        val body = WalkmanHttpClient.getString(url) ?: return emptyList()
        return parseItunesJson(body)
    }

    private fun queryOdesli(
        platformUrl: String,
        seed: OnlineTrackMetadataMatch?
    ): List<OnlineTrackMetadataMatch> {
        val encoded = URLEncoder.encode(platformUrl, "UTF-8")
        val url = "$ODESLI_ENDPOINT?url=$encoded&userCountry=US"
        val body = WalkmanHttpClient.getString(url) ?: return emptyList()
        return parseOdesliJson(body, seed)
    }

    private fun queryDeezerFallback(term: String): List<OnlineTrackMetadataMatch> {
        val encoded = URLEncoder.encode(term, "UTF-8")
        val url = "https://api.deezer.com/search?q=$encoded&limit=4"
        val body = WalkmanHttpClient.getString(url) ?: return emptyList()
        return parseDeezerJson(body)
    }

    private fun queryMusicBrainz(title: String, artist: String): List<OnlineTrackMetadataMatch> {
        val query = buildString {
            append("recording:\"").append(title.replace("\"", "")).append("\"")
            if (artist.isNotBlank()) {
                append(" AND artist:\"").append(artist.replace("\"", "")).append("\"")
            }
        }
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://musicbrainz.org/ws/2/recording/?query=$encoded&fmt=json&limit=5"
        val body = WalkmanHttpClient.getString(url) ?: return emptyList()
        return parseMusicBrainzJson(body)
    }

    internal fun parseItunesJson(body: String): List<OnlineTrackMetadataMatch> {
        val root = try { JSONObject(body) } catch (_: Exception) { return emptyList() }
        val arr = root.optJSONArray("results") ?: return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("trackName").trim()
                val artist = obj.optString("artistName").trim()
                if (title.isBlank() || artist.isBlank()) continue
                val album = obj.optString("collectionName").trim()
                val genre = obj.optString("primaryGenreName").trim()
                val releaseDate = obj.optString("releaseDate").trim()
                val year = releaseDate.take(4).takeIf { it.length == 4 && it.all(Char::isDigit) }.orEmpty()
                val trackNo = obj.optInt("trackNumber", 0).takeIf { it > 0 }?.toString().orEmpty()
                val trackViewUrl = obj.optString("trackViewUrl").trim().takeIf { it.startsWith("http") }
                val art100 = obj.optString("artworkUrl100").trim()
                val highResArt = art100
                    .takeIf { it.startsWith("http") }
                    ?.replace("100x100bb", "1000x1000bb")
                    ?.replace("100x100", "1000x1000")
                add(
                    OnlineTrackMetadataMatch(
                        title = title,
                        artist = artist,
                        album = album,
                        genre = genre,
                        year = year,
                        trackNumber = trackNo,
                        artworkUrl = highResArt,
                        source = "ITUNES",
                        externalUrl = trackViewUrl
                    )
                )
            }
        }
    }

    internal fun parseOdesliJson(
        body: String,
        seed: OnlineTrackMetadataMatch? = null
    ): List<OnlineTrackMetadataMatch> {
        val root = try { JSONObject(body) } catch (_: Exception) { return emptyList() }
        val entities = root.optJSONObject("entitiesByUniqueId") ?: return emptyList()
        val linksByPlatform = root.optJSONObject("linksByPlatform")

        val wantedProviders = listOf("tidal" to "TIDAL", "spotify" to "SPOTIFY")
        return buildList {
            for ((providerKey, sourceLabel) in wantedProviders) {
                val platformObj = linksByPlatform?.optJSONObject(providerKey)
                val targetEntityId = platformObj?.optString("entityUniqueId").orEmpty()
                val platformUrl = platformObj?.optString("url")?.takeIf { it.startsWith("http") }

                val entity = entities.optJSONObject(targetEntityId)
                    ?: findEntityByProvider(entities, providerKey)
                    ?: continue

                val title = entity.optString("title").trim().ifBlank { seed?.title.orEmpty() }
                val artist = entity.optString("artistName").trim().ifBlank { seed?.artist.orEmpty() }
                if (title.isBlank() || artist.isBlank()) continue

                val rawThumb = entity.optString("thumbnailUrl").trim().takeIf { it.startsWith("http") }
                val hiResThumb = if (providerKey == "tidal" && rawThumb != null) {
                    rawThumb
                        .replace("/640x640.", "/1280x1280.")
                        .replace("/320x320.", "/1280x1280.")
                } else {
                    rawThumb ?: seed?.artworkUrl
                }

                add(
                    OnlineTrackMetadataMatch(
                        title = title,
                        artist = artist,
                        album = seed?.album.orEmpty(),
                        genre = seed?.genre.orEmpty(),
                        year = seed?.year.orEmpty(),
                        trackNumber = seed?.trackNumber.orEmpty(),
                        artworkUrl = hiResThumb,
                        source = sourceLabel,
                        externalUrl = platformUrl
                    )
                )
            }
        }
    }

    private fun findEntityByProvider(entities: JSONObject, provider: String): JSONObject? {
        val keys = entities.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val obj = entities.optJSONObject(k) ?: continue
            if (obj.optString("apiProvider").equals(provider, ignoreCase = true)) {
                return obj
            }
        }
        return null
    }

    internal fun parseDeezerJson(body: String): List<OnlineTrackMetadataMatch> {
        val root = try { JSONObject(body) } catch (_: Exception) { return emptyList() }
        val arr = root.optJSONArray("data") ?: return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim()
                val artist = obj.optJSONObject("artist")?.optString("name")?.trim().orEmpty()
                if (title.isBlank() || artist.isBlank()) continue
                val albumObj = obj.optJSONObject("album")
                val album = albumObj?.optString("title")?.trim().orEmpty()
                val cover = albumObj?.optString("cover_xl")?.trim()
                    ?.takeIf { it.startsWith("http") }
                    ?: albumObj?.optString("cover_big")?.trim()?.takeIf { it.startsWith("http") }
                val link = obj.optString("link").trim().takeIf { it.startsWith("http") }
                add(
                    OnlineTrackMetadataMatch(
                        title = title,
                        artist = artist,
                        album = album,
                        artworkUrl = cover,
                        source = "DEEZER",
                        externalUrl = link
                    )
                )
            }
        }
    }

    internal fun parseMusicBrainzJson(body: String): List<OnlineTrackMetadataMatch> {
        val root = try { JSONObject(body) } catch (_: Exception) { return emptyList() }
        val recs = root.optJSONArray("recordings") ?: return emptyList()
        return buildList(recs.length()) {
            for (i in 0 until recs.length()) {
                val rec = recs.optJSONObject(i) ?: continue
                val recTitle = rec.optString("title").trim().ifBlank { continue }
                val credits = rec.optJSONArray("artist-credit")
                val recArtist = credits?.optJSONObject(0)?.optString("name")?.trim().orEmpty()
                if (recArtist.isBlank()) continue
                val releases = rec.optJSONArray("releases")
                val firstRelease = releases?.optJSONObject(0)
                val album = firstRelease?.optString("title")?.trim().orEmpty()
                val releaseId = firstRelease?.optString("id")?.trim().orEmpty()
                val date = firstRelease?.optString("date")?.trim().orEmpty()
                val year = date.take(4).takeIf { it.length == 4 && it.all(Char::isDigit) }.orEmpty()
                val coverUrl = if (releaseId.isNotBlank()) {
                    "https://coverartarchive.org/release/$releaseId/front-500"
                } else null
                add(
                    OnlineTrackMetadataMatch(
                        title = recTitle,
                        artist = recArtist,
                        album = album,
                        year = year,
                        artworkUrl = coverUrl,
                        source = "MUSICBRAINZ"
                    )
                )
            }
        }
    }

    private fun filterMatches(
        matches: List<OnlineTrackMetadataMatch>,
        filter: MetadataSourceFilter
    ): List<OnlineTrackMetadataMatch> {
        return when (filter) {
            MetadataSourceFilter.ALL -> matches
            MetadataSourceFilter.TIDAL -> matches.filter { it.source == "TIDAL" }.ifEmpty { matches }
            MetadataSourceFilter.SPOTIFY -> matches.filter { it.source == "SPOTIFY" }.ifEmpty { matches }
            MetadataSourceFilter.ITUNES -> matches.filter { it.source == "ITUNES" }.ifEmpty { matches }
        }
    }

    private fun deduplicateMatches(matches: List<OnlineTrackMetadataMatch>): List<OnlineTrackMetadataMatch> {
        val seen = HashSet<String>(matches.size)
        return matches.filter { m ->
            val key = "${m.source}|${m.title.lowercase()}|${m.artist.lowercase()}"
            seen.add(key)
        }
    }

    private fun cleanQueryToken(raw: String): String {
        return raw
            .replace(Regex("""\.(mp3|flac|wav|m4a|ogg|opus|aac|alac)$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""[\[\(].*?(official|audio|video|lyrics|hq|hd|320kbps|flac|remaster).*?[\]\)]""", RegexOption.IGNORE_CASE), " ")
            .replace('_', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
