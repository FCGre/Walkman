package com.example.audio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import com.example.R
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import java.io.File
import java.util.concurrent.Executors

/**
 * Custom Media3 [BitmapLoader] for Walkman's system media notification, lockscreen, Android Auto,
 * and Wear OS artwork pipeline.
 *
 * - Resolves real embedded track art (`embeddedart://`), MediaStore URIs (`content://`), and local files (`file://`).
 * - Downsamples oversized album art safely to 512px to prevent SystemUI memory spikes.
 * - Seamlessly falls back to Walkman's bespoke 512×512 cassette deck cover (`R.drawable.img_walkman_cover_notif`)
 *   whenever a track has no artwork or its MediaStore artwork URI is missing/unreadable.
 */
@UnstableApi
class WalkmanBitmapLoader(context: Context) : BitmapLoader {

    companion object {
        const val DEFAULT_COVER_URI_STRING = "walkman://default-cover"
        val DEFAULT_COVER_URI: Uri = DEFAULT_COVER_URI_STRING.toUri()
        private const val MAX_NOTIF_ART_PX = 512
    }

    private val appContext = context.applicationContext
    private val executor = MoreExecutors.listeningDecorator(
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "WalkmanArtLoader").apply { isDaemon = true }
        }
    )

    @Volatile
    private var cachedDefaultBitmap: Bitmap? = null

    override fun supportsMimeType(mimeType: String): Boolean {
        return mimeType.startsWith("image/", ignoreCase = true)
    }

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        return executor.submit<Bitmap> {
            decodeScaledByteArray(data) ?: loadDefaultNotificationBitmap()
        }
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        if (uri.scheme.equals("walkman", ignoreCase = true)) {
            return Futures.immediateFuture(loadDefaultNotificationBitmap())
        }
        return executor.submit<Bitmap> {
            loadFromUri(uri) ?: loadDefaultNotificationBitmap()
        }
    }

    private fun loadFromUri(uri: Uri): Bitmap? {
        return runCatching {
            when (uri.scheme?.lowercase()) {
                "embedded_art", "embeddedart" -> {
                    val raw = uri.toString()
                    val encoded = when {
                        raw.startsWith("embedded_art://", ignoreCase = true) -> raw.substring("embedded_art://".length)
                        raw.startsWith("embeddedart://", ignoreCase = true) -> raw.substring("embeddedart://".length)
                        else -> raw.substringAfter("://")
                    }
                    val audioUri = Uri.decode(encoded).toUri()
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(appContext, audioUri)
                        retriever.embeddedPicture?.let { decodeScaledByteArray(it) }
                    } finally {
                        try { retriever.release() } catch (_: Throwable) {}
                    }
                }
                "file" -> {
                    val path = uri.path ?: return null
                    val file = File(path)
                    if (!file.exists()) return null
                    decodeScaledByteArray(file.readBytes())
                }
                else -> {
                    appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        decodeScaledByteArray(stream.readBytes())
                    }
                }
            }
        }.getOrNull()
    }

    private fun decodeScaledByteArray(bytes: ByteArray): Bitmap? {
        if (bytes.isEmpty()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxDim / sampleSize > MAX_NOTIF_ART_PX * 2) {
                sampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        }.getOrNull()
    }

    private fun loadDefaultNotificationBitmap(): Bitmap {
        cachedDefaultBitmap?.let { if (!it.isRecycled) return it }
        synchronized(this) {
            cachedDefaultBitmap?.let { if (!it.isRecycled) return it }
            val decoded = BitmapFactory.decodeResource(
                appContext.resources,
                R.drawable.img_walkman_cover_notif
            ) ?: Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
            cachedDefaultBitmap = decoded
            return decoded
        }
    }
}
