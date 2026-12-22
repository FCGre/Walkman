package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.net.toUri
import com.example.model.AudioTrack
import com.example.model.TrackTagOverride
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Pure metadata override application & local custom cover art storage helper.
 * Extracted from KuroDeckViewModel to keep ViewModel focused on orchestration and UI state.
 */
object TrackTagOverrideHelper {

    const val CLEAR_ARTWORK_SENTINEL = "walkman://clear-cover"
    const val MAX_CUSTOM_COVER_PX = 720
    private const val COVERS_DIR_NAME = "custom_covers"

    fun applyTagOverride(track: AudioTrack, override: TrackTagOverride?): AudioTrack {
        if (override == null) return track
        val resolvedArtwork = when {
            override.customArtworkUri == CLEAR_ARTWORK_SENTINEL -> null
            !override.customArtworkUri.isNullOrBlank() -> override.customArtworkUri
            else -> track.artworkUri
        }
        return track.copy(
            title = override.title.takeIf { it.isNotBlank() } ?: track.title,
            artist = override.artist.takeIf { it.isNotBlank() } ?: track.artist,
            album = override.album.takeIf { it.isNotBlank() } ?: track.album,
            artworkUri = resolvedArtwork,
            albumArtist = override.albumArtist.ifBlank { track.albumArtist },
            genre = override.genre.ifBlank { track.genre },
            year = override.year.ifBlank { track.year },
            trackNumber = override.trackNumber.ifBlank { track.trackNumber },
            composer = override.composer.ifBlank { track.composer },
            comment = override.comment.ifBlank { track.comment }
        )
    }

    suspend fun persistCustomCoverLocally(
        context: Context,
        trackId: String,
        sourceUriString: String
    ): String? = withContext(Dispatchers.IO) {
        try {
            val sourceUri = sourceUriString.toUri()
            val bytes = when (sourceUri.scheme?.lowercase()) {
                "file" -> sourceUri.path?.let { File(it) }?.takeIf { it.exists() }?.readBytes()
                "http", "https" -> {
                    return@withContext OnlineMetadataFetcher.downloadCoverToLocal(context, sourceUriString, trackId)
                }
                else -> context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
            } ?: return@withContext null
            if (bytes.isEmpty()) return@withContext null

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            var sampleSize = 1
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxDim / sampleSize > MAX_CUSTOM_COVER_PX * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                ?: return@withContext null

            val coversDir = File(context.filesDir, COVERS_DIR_NAME).apply { mkdirs() }
            val prefix = "cover_${trackId.hashCode()}_"
            coversDir.listFiles()?.filter { it.name.startsWith(prefix) }?.forEach { it.delete() }
            val outFile = File(coversDir, "${prefix}${System.currentTimeMillis()}.jpg")

            val scaled = if (decoded.width > MAX_CUSTOM_COVER_PX || decoded.height > MAX_CUSTOM_COVER_PX) {
                val ratio = MAX_CUSTOM_COVER_PX.toFloat() / maxOf(decoded.width, decoded.height).toFloat()
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * ratio).toInt().coerceAtLeast(1),
                    (decoded.height * ratio).toInt().coerceAtLeast(1),
                    true
                ).also { if (it !== decoded) decoded.recycle() }
            } else {
                decoded
            }

            outFile.outputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            scaled.recycle()
            Uri.fromFile(outFile).toString()
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        }
    }

    suspend fun deleteCustomCoversForTrack(context: Context, trackId: String) = withContext(Dispatchers.IO) {
        try {
            val coversDir = File(context.filesDir, COVERS_DIR_NAME)
            val prefix = "cover_${trackId.hashCode()}_"
            coversDir.listFiles()?.filter { it.name.startsWith(prefix) }?.forEach { it.delete() }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: Exception) {
            // Ignore cleanup failure for missing cover files
        }
    }
}
