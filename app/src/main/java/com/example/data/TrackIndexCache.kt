package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AudioTrack
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

/**
 * Lightweight binary cold-start library index cache (`neo_track_index_v1.bin`).
 * Allows Walkman to render the full Deck & Vault immediately (<40ms) on eMMC / SD-card devices
 * before Android's MediaStore finishes its background delta scan.
 */
object TrackIndexCache {

    private const val FILENAME = "neo_track_index_v1.bin"
    private const val MAGIC = 0x4E545833 // "NTX3"
    private const val MAX_TRACKS = 5000

    private val FALLBACK_COVERS = listOf(
        R.drawable.img_walkman_cover_hd
    )

    fun loadCachedTracks(context: Context): List<AudioTrack> {
        val file = File(context.cacheDir, FILENAME)
        if (!file.exists()) return emptyList()
        return try {
            RealWaveformExtractor.ensureLoaded(context)
            DataInputStream(BufferedInputStream(file.inputStream(), 16 * 1024)).use { dis ->
                if (dis.readInt() != MAGIC) return emptyList()
                val count = dis.readInt().coerceIn(0, MAX_TRACKS)
                val out = ArrayList<AudioTrack>(count)
                for (i in 0 until count) {
                    val id = dis.readUTF()
                    val title = dis.readUTF()
                    val artist = dis.readUTF()
                    val album = dis.readUTF()
                    val uri = dis.readUTF()
                    val durationMs = dis.readLong()
                    val formatLabel = dis.readUTF()
                    val sampleRateHz = dis.readInt()
                    val bitDepth = dis.readInt()
                    val bitrateKbps = dis.readInt()
                    val channels = dis.readInt()
                    val isLossless = dis.readBoolean()
                    val artworkUri = dis.readUTF().ifBlank { null }
                    val folderName = dis.readUTF()
                    val hasRg = dis.readBoolean()
                    val rgDb = if (hasRg) dis.readFloat() else null
                    val albumArtist = dis.readUTF()
                    val genre = dis.readUTF()
                    val year = dis.readUTF()
                    val trackNumber = dis.readUTF()
                    val composer = dis.readUTF()
                    val comment = dis.readUTF()
                    val seed = id.hashCode()
                    val waveform = RealWaveformExtractor.getCached(uri) ?: List(64) { idx ->
                        val v1 = abs(sin((idx * 0.29) + (seed % 19)))
                        val v2 = abs(sin((idx * 0.67) + (seed % 11))) * 0.42
                        ((v1 * 0.65 + v2) * 0.85 + 0.15).toFloat().coerceIn(0.15f, 1f)
                    }
                    out.add(
                        AudioTrack(
                            id = id,
                            title = title,
                            artist = artist,
                            album = album,
                            uri = uri,
                            durationMs = durationMs,
                            formatLabel = formatLabel,
                            sampleRateHz = sampleRateHz,
                            bitDepth = bitDepth,
                            bitrateKbps = bitrateKbps,
                            channels = channels,
                            isLossless = isLossless,
                            coverResId = FALLBACK_COVERS[abs(seed) % FALLBACK_COVERS.size],
                            artworkUri = artworkUri,
                            waveformPeaks = waveform,
                            folderName = folderName,
                            replayGainDb = rgDb,
                            albumArtist = albumArtist,
                            genre = genre,
                            year = year,
                            trackNumber = trackNumber,
                            composer = composer,
                            comment = comment
                        )
                    )
                }
                out
            }
        } catch (_: Exception) {
            try { file.delete() } catch (_: Exception) {}
            emptyList()
        }
    }

    fun saveCachedTracks(context: Context, tracks: List<AudioTrack>) {
        val target = File(context.cacheDir, FILENAME)
        val tmp = File(context.cacheDir, "$FILENAME.tmp")
        try {
            val deviceTracks = tracks.filter { !it.isCueChapter }.take(MAX_TRACKS)
            DataOutputStream(BufferedOutputStream(tmp.outputStream(), 16 * 1024)).use { dos ->
                dos.writeInt(MAGIC)
                dos.writeInt(deviceTracks.size)
                for (t in deviceTracks) {
                    dos.writeUTF(t.id)
                    dos.writeUTF(t.title)
                    dos.writeUTF(t.artist)
                    dos.writeUTF(t.album)
                    dos.writeUTF(t.uri)
                    dos.writeLong(t.durationMs)
                    dos.writeUTF(t.formatLabel)
                    dos.writeInt(t.sampleRateHz)
                    dos.writeInt(t.bitDepth)
                    dos.writeInt(t.bitrateKbps)
                    dos.writeInt(t.channels)
                    dos.writeBoolean(t.isLossless)
                    dos.writeUTF(t.artworkUri ?: "")
                    dos.writeUTF(t.folderName)
                    val rg = t.replayGainDb
                    dos.writeBoolean(rg != null)
                    if (rg != null) dos.writeFloat(rg)
                    dos.writeUTF(t.albumArtist)
                    dos.writeUTF(t.genre)
                    dos.writeUTF(t.year)
                    dos.writeUTF(t.trackNumber)
                    dos.writeUTF(t.composer)
                    dos.writeUTF(t.comment)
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
        try { File(context.cacheDir, FILENAME).delete() } catch (_: Exception) {}
        try { File(context.cacheDir, "$FILENAME.tmp").delete() } catch (_: Exception) {}
    }
}
