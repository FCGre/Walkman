package com.example.data

import android.content.Context
import com.example.BuildConfig
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Shared OkHttpClient singleton with persistent 8 MB HTTP response cache, connection pooling,
 * and unified Walkman User-Agent for online metadata, artwork, and LRCLIB requests.
 */
object WalkmanHttpClient {

    private const val CONNECT_TIMEOUT_SEC = 7L
    private const val READ_TIMEOUT_SEC = 10L
    private const val WRITE_TIMEOUT_SEC = 10L
    private const val CACHE_SIZE_BYTES = 8L * 1024L * 1024L

    val userAgent: String
        get() = "WalkmanAudioPlayer/${BuildConfig.VERSION_NAME} (Android; Metadata & Lyrics)"

    @Volatile
    private var sharedClient: OkHttpClient = buildClient(cacheDir = null)

    fun init(context: Context) {
        val dir = File(context.applicationContext.cacheDir, "walkman_http_cache")
        synchronized(this) {
            sharedClient = buildClient(cacheDir = dir)
        }
    }

    fun client(): OkHttpClient = sharedClient

    private fun buildClient(cacheDir: File?): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_SEC, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT_SEC, TimeUnit.SECONDS)
            .writeTimeout(WRITE_TIMEOUT_SEC, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
        if (cacheDir != null) {
            try {
                cacheDir.mkdirs()
                builder.cache(Cache(cacheDir, CACHE_SIZE_BYTES))
            } catch (_: Exception) {
            }
        }
        return builder.build()
    }

    fun getString(
        url: String,
        accept: String = "application/json",
        extraHeaders: Map<String, String> = emptyMap()
    ): String? {
        val reqBuilder = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", userAgent)
            .header("Accept", accept)
        extraHeaders.forEach { (k, v) -> reqBuilder.header(k, v) }
        return runCatching {
            sharedClient.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return@use null
                response.body.string()
            }
        }.getOrNull()
    }

    fun getBytes(
        url: String,
        extraHeaders: Map<String, String> = emptyMap()
    ): ByteArray? {
        val reqBuilder = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", userAgent)
        extraHeaders.forEach { (k, v) -> reqBuilder.header(k, v) }
        return runCatching {
            sharedClient.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return@use null
                response.body.bytes()
            }
        }.getOrNull()
    }
}
