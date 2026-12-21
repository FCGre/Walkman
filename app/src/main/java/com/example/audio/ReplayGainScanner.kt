package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Lightweight on-device EBU R128-style loudness & ReplayGain estimator.
 * Samples distributed windows across an audio file via [MediaExtractor] + [MediaCodec]
 * without loading the full waveform into RAM, computing a ReplayGain adjustment in dB
 * relative to [referenceLufs] (default -18.0 LUFS standard ReplayGain 2.0 reference).
 */
object ReplayGainScanner {

    const val DEFAULT_REFERENCE_LUFS = -18.0

    data class LoudnessResult(
        val integratedLufs: Float,
        val truePeakDbfs: Float,
        val replayGainDb: Float
    )

    /**
     * Pure math helper converting mean-square energy and peak linear amplitude into
     * ReplayGain adjustment in dB clamped safely to `[-18, +12]` dB.
     */
    fun computeGainFromEnergy(
        meanSquareEnergy: Double,
        peakLinear: Double,
        referenceLufs: Double = DEFAULT_REFERENCE_LUFS
    ): LoudnessResult {
        val safeEnergy = meanSquareEnergy.coerceAtLeast(1e-10)
        // BS.1770 approximate loudness conversion for stereo RMS energy
        val lufs = (-0.691 + 10.0 * log10(safeEnergy)).coerceIn(-70.0, 0.0)
        val safePeak = peakLinear.coerceAtLeast(1e-7)
        val peakDbfs = (20.0 * log10(safePeak)).coerceIn(-70.0, 6.0)
        val gainDb = (referenceLufs - lufs).coerceIn(-18.0, 12.0)
        return LoudnessResult(
            integratedLufs = lufs.toFloat(),
            truePeakDbfs = peakDbfs.toFloat(),
            replayGainDb = gainDb.toFloat()
        )
    }

    data class AlbumLoudnessResult(
        val albumKey: String,
        val integratedLufs: Float,
        val albumGainDb: Float,
        val trackCount: Int
    )

    /**
     * Computes energy-averaged Album ReplayGain per album key from track integrated LUFS values,
     * preserving intentional quiet-vs-loud dynamics between tracks inside the same album.
     */
    fun computeAlbumGainByKey(
        albumTracksLufs: Map<String, List<Float>>,
        referenceLufs: Double = DEFAULT_REFERENCE_LUFS
    ): Map<String, AlbumLoudnessResult> {
        val out = LinkedHashMap<String, AlbumLoudnessResult>(albumTracksLufs.size)
        for ((albumKey, lufsList) in albumTracksLufs) {
            val valid = lufsList.filter { it.isFinite() && it > -65f }
            if (valid.isEmpty()) continue
            var energySum = 0.0
            for (lufs in valid) {
                energySum += Math.pow(10.0, (lufs.toDouble() + 0.691) / 10.0)
            }
            val meanEnergy = (energySum / valid.size.toDouble()).coerceAtLeast(1e-10)
            val albumLufs = (-0.691 + 10.0 * log10(meanEnergy)).coerceIn(-70.0, 0.0)
            val albumGainDb = (referenceLufs - albumLufs).coerceIn(-18.0, 12.0)
            out[albumKey] = AlbumLoudnessResult(
                albumKey = albumKey,
                integratedLufs = albumLufs.toFloat(),
                albumGainDb = albumGainDb.toFloat(),
                trackCount = valid.size
            )
        }
        return out
    }

    /**
     * Scans a track URI on [Dispatchers.IO] using 3 short representative windows (~4s each)
     * across the duration for fast battery-friendly ReplayGain normalization.
     */
    suspend fun scanTrackUri(
        context: Context,
        uriString: String,
        referenceLufs: Double = DEFAULT_REFERENCE_LUFS
    ): LoudnessResult? = withContext(Dispatchers.IO) {
        val uri = try {
            Uri.parse(uriString)
        } catch (_: Exception) {
            return@withContext null
        }

        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = f
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) return@withContext null
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return@withContext null
            val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                format.getLong(MediaFormat.KEY_DURATION)
            } else {
                0L
            }

            extractor.selectTrack(audioTrackIndex)
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val windowPointsUs = if (durationUs > 20_000_000L) {
                longArrayOf(durationUs / 5L, durationUs / 2L, (durationUs * 4L) / 5L)
            } else {
                longArrayOf(0L)
            }
            val maxSamplesPerWindow = 48_000 * 3
            val info = MediaCodec.BufferInfo()
            var energySum = 0.0
            var sampleCount = 0L
            var peakLinear = 0.0

            for (startUs in windowPointsUs) {
                coroutineContext.ensureActive()
                if (startUs > 0L) {
                    extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    codec.flush()
                }
                var windowSamples = 0
                var sawInputEos = false
                var iterations = 0

                while (windowSamples < maxSamplesPerWindow && iterations < 240) {
                    iterations++
                    coroutineContext.ensureActive()

                    if (!sawInputEos) {
                        val inIdx = codec.dequeueInputBuffer(5_000L)
                        if (inIdx >= 0) {
                            val buf = codec.getInputBuffer(inIdx)
                            if (buf != null) {
                                val read = extractor.readSampleData(buf, 0)
                                if (read < 0) {
                                    codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    sawInputEos = true
                                } else {
                                    codec.queueInputBuffer(inIdx, 0, read, extractor.sampleTime, 0)
                                    extractor.advance()
                                }
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(info, 5_000L)
                    if (outIdx >= 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            outBuf.order(ByteOrder.LITTLE_ENDIAN)
                            val shorts = info.size / 2
                            val invMax = 1.0 / 32768.0
                            for (s in 0 until shorts) {
                                val sample = outBuf.getShort(info.offset + s * 2) * invMax
                                val a = abs(sample)
                                if (a > peakLinear) peakLinear = a
                                energySum += sample * sample
                            }
                            windowSamples += shorts
                            sampleCount += shorts
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                }
            }

            if (sampleCount == 0L) return@withContext null
            val meanSq = energySum / sampleCount.toDouble()
            // Gentle gating: ignore digital silence
            if (sqrt(max(meanSq, 0.0)) < 1e-4) return@withContext null
            computeGainFromEnergy(meanSq, peakLinear, referenceLufs)
        } catch (_: Throwable) {
            null
        } finally {
            try { codec?.stop() } catch (_: Throwable) {}
            try { codec?.release() } catch (_: Throwable) {}
            try { extractor.release() } catch (_: Throwable) {}
        }
    }
}
