package com.example.audio

import com.example.model.AudioTelemetry
import com.example.model.AudioTrack
import com.example.model.DspConfig
import java.util.Locale

data class SignalPathSummary(
    val source: String,
    val processing: String,
    val output: String,
    val isBitExact: Boolean
) {
    fun formatLine(): String = "$source → $processing → $output"
}

/**
 * Formats a concise, accurate real-time audio signal-path readout (`SRC → DSP → OUT`)
 * for the Deck HUD so listeners can verify bit-depth, active DSP stage, and output route.
 */
object SignalPathFormatter {

    fun format(
        track: AudioTrack?,
        telemetry: AudioTelemetry,
        dspConfig: DspConfig
    ): SignalPathSummary {
        val codecRaw = (telemetry.activeCodec.takeIf { it.isNotBlank() && it != "IDLE" && it != "ERR" }
            ?: track?.formatLabel
            ?: "PCM").uppercase(Locale.US)
        val codec = when {
            codecRaw.contains("FLAC") -> "FLAC"
            codecRaw.contains("ALAC") -> "ALAC"
            codecRaw.contains("WAV") -> "WAV"
            codecRaw.contains("DSD") || codecRaw.contains("DSF") -> "DSD"
            codecRaw.contains("OPUS") -> "OPUS"
            codecRaw.contains("AAC") || codecRaw.contains("M4A") -> "AAC"
            codecRaw.contains("MP3") || codecRaw.contains("MPEG") -> "MP3"
            codecRaw.contains("OGG") || codecRaw.contains("VORBIS") -> "OGG"
            else -> codecRaw.take(4)
        }

        val srHz = telemetry.activeSampleRateHz.takeIf { it > 0 } ?: (track?.sampleRateHz ?: 0)
        val srLabel = when {
            srHz >= 1000 && srHz % 1000 == 0 -> "${srHz / 1000}k"
            srHz >= 1000 -> String.format(Locale.US, "%.1fk", srHz / 1000f)
            else -> ""
        }
        val bitDepth = track?.bitDepth?.takeIf { it >= 16 } ?: 0
        val source = buildString {
            append(codec)
            if (srLabel.isNotEmpty()) {
                append(' ')
                append(srLabel)
                if (bitDepth > 0) {
                    append('/')
                    append(bitDepth)
                    append('b')
                }
            }
        }

        val hasEq = dspConfig.eqEnabled && dspConfig.bandGainsDb.any { kotlin.math.abs(it) > 0.05f }
        val hasPeq = dspConfig.parametricEnabled && dspConfig.parametricBands.any { it.enabled && kotlin.math.abs(it.gainDb) > 0.05f }
        val hasAnalog = dspConfig.tapeWarmth > 0.02f || dspConfig.crossfeedAmount > 0.02f ||
            dspConfig.subBassExciter > 0.02f || kotlin.math.abs(dspConfig.sideHighShelfDb) > 0.05f ||
            dspConfig.loudnessContourEnabled || dspConfig.deEsserAmount > 0.02f ||
            dspConfig.nightModeDrc || dspConfig.monoDownmix ||
            kotlin.math.abs(dspConfig.channelBalance) > 0.02f || kotlin.math.abs(dspConfig.preampDb) > 0.05f
        val hasSpeed = kotlin.math.abs(dspConfig.playbackSpeed - 1.0f) > 0.01f ||
            kotlin.math.abs(dspConfig.playbackPitch - 1.0f) > 0.01f

        val isBitExact = dspConfig.pureDirectBypass && !hasSpeed
        val processing = when {
            isBitExact -> "RAW"
            dspConfig.pureDirectBypass && hasSpeed -> String.format(Locale.US, "%.2fX", dspConfig.playbackSpeed)
            hasPeq && hasEq -> "32f EQ+PEQ"
            hasPeq -> "32f PEQ"
            hasEq -> "32f EQ"
            hasAnalog -> "32f DSP"
            hasSpeed -> String.format(Locale.US, "32f %.2fX", dspConfig.playbackSpeed)
            else -> "32f DRY"
        }

        val outRaw = telemetry.outputDeviceLabel.uppercase(Locale.US)
        val output = when {
            outRaw.contains("LDAC") -> "LDAC"
            outRaw.contains("APTX") -> "aptX"
            outRaw.contains("USB") || outRaw.contains("USB DAC") || outRaw.contains("DAC") -> "USB DAC"
            outRaw.contains("BT") || outRaw.contains("BLUE") || outRaw.contains("TWS") || outRaw.contains("A2DP") -> "BT"
            outRaw.contains("WIRE") || outRaw.contains("HEADSET") || outRaw.contains("HEADPHONE") || outRaw.contains("AUX") -> "WIRED"
            else -> "SPK"
        }

        return SignalPathSummary(
            source = source,
            processing = processing,
            output = output,
            isBitExact = isBitExact
        )
    }
}
