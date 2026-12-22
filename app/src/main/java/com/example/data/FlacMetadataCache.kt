package com.example.data

import android.content.Context
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Ultra-fast binary disk cache for inspected FLAC/WAV audio headers
 * (bit-depth, sample rate, channels, ReplayGain track gain, and embedded lyrics).
 *
 * Keyed by URI + file last-modified timestamp + byte size so edits invalidate automatically.
 * Eliminates sequential file-open I/O on cold start for large lossless libraries.
 */
object FlacMetadataCache {

    private const val CACHE_FILENAME = "neo_flac_meta_v1.bin"
    private const val MAGIC = 0x4E454F32 // "NEO2"
    private const val MAX_ENTRIES = 6000
    private const val MAX_LYRICS_CHARS = 12_000

    private val entries = ConcurrentHashMap<String, LosslessHeaderInfo>()
    private val loaded = AtomicBoolean(false)
    private val dirty = AtomicBoolean(false)

    fun buildKey(uri: String, dateModifiedSec: Long, sizeBytes: Long): String {
        return "$uri|$dateModifiedSec|$sizeBytes"
    }

    fun ensureLoaded(context: Context) {
        if (!loaded.compareAndSet(false, true)) return
        val file = File(context.cacheDir, CACHE_FILENAME)
        if (!file.exists()) return
        try {
            DataInputStream(BufferedInputStream(file.inputStream(), 16 * 1024)).use { dis ->
                val magic = dis.readInt()
                if (magic != MAGIC) return
                val count = dis.readInt().coerceIn(0, MAX_ENTRIES)
                for (i in 0 until count) {
                    val key = dis.readUTF()
                    val format = dis.readUTF()
                    val sampleRate = dis.readInt()
                    val bitDepth = dis.readInt()
                    val bitrateKbps = dis.readInt()
                    val channels = dis.readInt()
                    val totalSamples = dis.readLong()
                    val rgRaw = dis.readFloat()
                    val replayGain = if (rgRaw.isNaN()) null else rgRaw
                    val lyricsLen = dis.readInt()
                    val lyrics = if (lyricsLen > 0 && lyricsLen <= MAX_LYRICS_CHARS * 4) {
                        val bytes = ByteArray(lyricsLen)
                        dis.readFully(bytes)
                        String(bytes, Charsets.UTF_8)
                    } else {
                        null
                    }
                    entries[key] = LosslessHeaderInfo(
                        format = format,
                        sampleRateHz = sampleRate,
                        bitDepth = bitDepth,
                        channels = channels,
                        totalSamples = totalSamples,
                        replayGainDb = replayGain,
                        embeddedLyrics = lyrics,
                        bitrateKbps = bitrateKbps
                    )
                }
            }
        } catch (_: Exception) {
            // Self-heal on corrupt cache
            entries.clear()
            try { file.delete() } catch (_: Exception) {}
        }
    }

    fun get(key: String): LosslessHeaderInfo? = entries[key]

    fun put(key: String, info: LosslessHeaderInfo) {
        if (entries.size >= MAX_ENTRIES) return
        entries[key] = info
        dirty.set(true)
    }

    fun flushIfDirty(context: Context) {
        if (!dirty.compareAndSet(true, false)) return
        val snapshot = entries.entries.toList()
        val target = File(context.cacheDir, CACHE_FILENAME)
        val tmp = File(context.cacheDir, "$CACHE_FILENAME.tmp")
        try {
            DataOutputStream(BufferedOutputStream(tmp.outputStream(), 16 * 1024)).use { dos ->
                dos.writeInt(MAGIC)
                dos.writeInt(snapshot.size.coerceAtMost(MAX_ENTRIES))
                var written = 0
                for ((key, info) in snapshot) {
                    if (written >= MAX_ENTRIES) break
                    written++
                    dos.writeUTF(key)
                    dos.writeUTF(info.format)
                    dos.writeInt(info.sampleRateHz)
                    dos.writeInt(info.bitDepth)
                    dos.writeInt(info.bitrateKbps)
                    dos.writeInt(info.channels)
                    dos.writeLong(info.totalSamples)
                    dos.writeFloat(info.replayGainDb ?: Float.NaN)
                    val lyricsStr = info.embeddedLyrics?.take(MAX_LYRICS_CHARS)
                    if (lyricsStr != null && lyricsStr.isNotEmpty()) {
                        val bytes = lyricsStr.toByteArray(Charsets.UTF_8)
                        dos.writeInt(bytes.size)
                        dos.write(bytes)
                    } else {
                        dos.writeInt(0)
                    }
                }
            }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        } catch (_: Exception) {
            try { tmp.delete() } catch (_: Exception) {}
        }
    }

    fun clear(context: Context) {
        entries.clear()
        dirty.set(false)
        try { File(context.cacheDir, CACHE_FILENAME).delete() } catch (_: Exception) {}
        try { File(context.cacheDir, "$CACHE_FILENAME.tmp").delete() } catch (_: Exception) {}
    }
}
