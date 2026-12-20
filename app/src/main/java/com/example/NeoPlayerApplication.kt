package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.net.toUri
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.Uri as CoilUri
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.disk.DiskCache
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.Options
import coil3.request.allowHardware
import coil3.request.bitmapConfig
import coil3.request.crossfade
import com.example.data.RealWaveformExtractor
import com.example.util.HardwareProfile
import okio.Buffer
import okio.Path.Companion.toOkioPath
import java.io.File

/**
 * Custom Application configuring hardware-adaptive Coil 3 artwork caching (RAM-scaled memory cache,
 * RGB_565 thumbnails on <=4GB RAM devices), embedded ID3v2/FLAC cover art fallback, and active
 * onTrimMemory() cache reclamation to protect background audio playback from OEM memory killers.
 */
class NeoPlayerApplication : Application(), SingletonImageLoader.Factory {

    lateinit var container: com.example.di.WalkmanAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = com.example.di.WalkmanAppContainer(this)
        com.example.util.WalkmanCrashReporter.install(this)
        HardwareProfile.init(this)
        com.example.data.WalkmanHttpClient.init(this)
        com.example.audio.WalkmanSfxEngine.init(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        HardwareProfile.init(this)
        val hw = HardwareProfile.current
        val diskBytes = if (hw.isLowRamDevice) 24L * 1024L * 1024L else 48L * 1024L * 1024L

        return ImageLoader.Builder(context)
            .components {
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { com.example.data.WalkmanHttpClient.client() }
                    )
                )
                add(EmbeddedAudioArtFetcher.Factory(this@NeoPlayerApplication))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, hw.coilMemoryPercent)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "neo_artwork_cache").toOkioPath())
                    .maxSizeBytes(diskBytes)
                    .build()
            }
            .bitmapConfig(if (hw.preferRgb565Thumbnails) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888)
            .allowHardware(!hw.isLowRamDevice)
            .crossfade(false)
            .build()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        @Suppress("DEPRECATION")
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
                level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> {
                try { SingletonImageLoader.get(this).memoryCache?.clear() } catch (_: Throwable) {}
                RealWaveformExtractor.trimMemoryCache()
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
                try {
                    val cache = SingletonImageLoader.get(this).memoryCache
                    if (cache != null && cache.size > cache.maxSize / 2) {
                        cache.trimToSize(cache.maxSize / 2)
                    }
                } catch (_: Throwable) {}
            }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        try { SingletonImageLoader.get(this).memoryCache?.clear() } catch (_: Throwable) {}
        RealWaveformExtractor.trimMemoryCache()
    }

    private class EmbeddedAudioArtFetcher(
        private val context: Context,
        private val audioUri: Uri,
        private val options: Options
    ) : Fetcher {
        override suspend fun fetch(): FetchResult? {
            val retriever = MediaMetadataRetriever()
            return try {
                retriever.setDataSource(context, audioUri)
                val picture = retriever.embeddedPicture ?: return null
                val buffer = Buffer().write(picture)
                SourceFetchResult(
                    source = ImageSource(source = buffer, fileSystem = options.fileSystem),
                    mimeType = null,
                    dataSource = DataSource.DISK
                )
            } catch (_: Exception) {
                null
            } finally {
                try { retriever.release() } catch (_: Throwable) {}
            }
        }

        class Factory(private val context: Context) : Fetcher.Factory<CoilUri> {
            override fun create(data: CoilUri, options: Options, imageLoader: ImageLoader): Fetcher? {
                if (data.scheme != "embedded_art") return null
                val rawTarget = data.toString().removePrefix("embedded_art://")
                val decoded = Uri.decode(rawTarget).takeIf { it.isNotBlank() } ?: return null
                return EmbeddedAudioArtFetcher(context, decoded.toUri(), options)
            }
        }
    }
}
