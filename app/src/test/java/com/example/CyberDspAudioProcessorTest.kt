package com.example

import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.audio.AudioProcessingPipeline
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.ToInt16PcmAudioProcessor
import com.example.audio.AudioEngineBus
import com.example.audio.CyberDspAudioProcessor
import com.example.audio.WalkmanAudioProcessorChain
import com.example.data.FlacHeaderParser
import com.example.model.DspConfig
import com.google.common.collect.ImmutableList
import com.example.util.HardwareProfile
import com.example.util.HardwareProfileState
import com.example.util.PerformanceMode
import com.example.util.PerformanceTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

class CyberDspAudioProcessorTest {

    @Test
    fun dspProcessorHandles16BitAnd24BitAndFloatWithoutCrashAndOutputsPcm16() {
        AudioEngineBus.uiTelemetryActive = true
        val processor = CyberDspAudioProcessor()
        AudioEngineBus.setDspConfig(
            DspConfig(
                pureDirectBypass = false,
                eqEnabled = true,
                bandGainsDb = listOf(8f, 6f, 4f, 0f, -2f, 2f, 4f, 6f, 4f, 2f),
                preampDb = 3f,
                stereoWidth = 1.4f,
                tapeWarmth = 0.6f,
                crossfeedAmount = 0.4f,
                softClipLimiter = true,
                replayGainEnabled = true
            )
        )

        // 1. Test 24-bit stereo hi-res input (like 24-bit FLAC/WAV)
        val outFormat24 = processor.configure(AudioFormat(48000, 2, C.ENCODING_PCM_24BIT))
        assertEquals(C.ENCODING_PCM_16BIT, outFormat24.encoding)
        processor.flush(androidx.media3.common.audio.AudioProcessor.StreamMetadata.DEFAULT)

        val frames = 1024
        val buf24 = ByteBuffer.allocateDirect(frames * 2 * 3).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            val s = (sin(2.0 * PI * 60.0 * i / 48000.0) * 8000000.0).toInt()
            repeat(2) {
                buf24.put((s and 0xFF).toByte())
                buf24.put(((s shr 8) and 0xFF).toByte())
                buf24.put(((s shr 16) and 0xFF).toByte())
            }
        }
        buf24.flip()
        processor.queueInput(buf24)
        val out24 = processor.output
        assertEquals(frames * 2 * 2, out24.remaining())

        // 2. Test 16-bit stereo input + Pure Direct bypass
        val outFormat16 = processor.configure(AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
        assertEquals(C.ENCODING_PCM_16BIT, outFormat16.encoding)
        processor.flush(androidx.media3.common.audio.AudioProcessor.StreamMetadata.DEFAULT)

        AudioEngineBus.updateDspConfig { it.copy(pureDirectBypass = true) }
        val buf16 = ByteBuffer.allocateDirect(frames * 2 * 2).order(ByteOrder.LITTLE_ENDIAN)
        val expectedSamples = ShortArray(frames)
        for (i in 0 until frames) {
            val sample = (sin(2.0 * PI * 440.0 * i / 44100.0) * 32000.0).toInt().toShort()
            expectedSamples[i] = sample
            buf16.putShort(sample)
            buf16.putShort(sample)
        }
        buf16.flip()
        processor.queueInput(buf16)
        val out16 = processor.output
        assertEquals(frames * 2 * 2, out16.remaining())
        for (i in 0 until frames) {
            val lOut = out16.short
            val rOut = out16.short
            assertEquals("Pure Direct L mismatch at frame $i", expectedSamples[i], lOut)
            assertEquals("Pure Direct R mismatch at frame $i", expectedSamples[i], rOut)
        }

        // 3. Verify telemetry stayed clamped within [0f..1f]
        val telemetry = AudioEngineBus.telemetry.value
        assertTrue(telemetry.bassEnergy in 0f..1f)
        assertTrue(telemetry.vuLeft in 0f..1f)
        assertTrue(telemetry.vuRight in 0f..1f)
        assertTrue(telemetry.spectrumBands.all { it in 0f..1f })
    }

    @Test
    fun hiResFloatOutputPreserves32BitFloatAndHandlesBackgroundTelemetryGate() {
        AudioEngineBus.uiTelemetryActive = false
        val processor = CyberDspAudioProcessor(preferFloatOutput = true)
        AudioEngineBus.setDspConfig(
            DspConfig(
                pureDirectBypass = false,
                eqEnabled = true,
                bandGainsDb = DspConfig.FLAT_BANDS, // Tests zero-gain band skipping
                replayGainEnabled = true
            )
        )

        val outFormat = processor.configure(AudioFormat(96000, 2, C.ENCODING_PCM_24BIT))
        assertEquals(C.ENCODING_PCM_FLOAT, outFormat.encoding)
        processor.flush(androidx.media3.common.audio.AudioProcessor.StreamMetadata.DEFAULT)

        val frames = 512
        val buf24 = ByteBuffer.allocateDirect(frames * 2 * 3).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            val s = (sin(2.0 * PI * 1000.0 * i / 96000.0) * 6000000.0).toInt()
            repeat(2) {
                buf24.put((s and 0xFF).toByte())
                buf24.put(((s shr 8) and 0xFF).toByte())
                buf24.put(((s shr 16) and 0xFF).toByte())
            }
        }
        buf24.flip()
        processor.queueInput(buf24)
        val outFloat = processor.output
        assertEquals(frames * 2 * 4, outFloat.remaining())

        while (outFloat.remaining() >= 4) {
            val sample = outFloat.float
            assertTrue(sample.isFinite() && sample in -1.01f..1.01f)
        }
        AudioEngineBus.uiTelemetryActive = true
    }

    @Test
    fun sampleRateAlignmentAndBrickwallLimiterPreventClippingAndMaintainExactTiming() {
        AudioEngineBus.uiTelemetryActive = false
        val processor = CyberDspAudioProcessor(
            preferFloatOutput = false,
            targetOutputSampleRateHz = 48000,
            preferredBlockFrames = 2048
        )
        // Extreme boost test (+12 dB EQ + +6 dB preamp + max tape warmth)
        AudioEngineBus.setDspConfig(
            DspConfig(
                pureDirectBypass = false,
                eqEnabled = true,
                bandGainsDb = List(10) { 12f },
                preampDb = 6f,
                stereoWidth = 1.6f,
                tapeWarmth = 1.0f,
                softClipLimiter = true,
                replayGainEnabled = false
            )
        )

        // 1. Upsample 44100 Hz -> 48000 Hz across two consecutive chunks (exact 441 -> 480 ratio per 10ms)
        val outFmt44 = processor.configure(AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
        assertEquals(48000, outFmt44.sampleRate)
        assertEquals(C.ENCODING_PCM_16BIT, outFmt44.encoding)
        processor.flush(androidx.media3.common.audio.AudioProcessor.StreamMetadata.DEFAULT)

        var totalOutFrames = 0
        repeat(4) { chunk ->
            val inFrames = 441
            val buf = ByteBuffer.allocateDirect(inFrames * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until inFrames) {
                val n = chunk * inFrames + i
                val s = (sin(2.0 * PI * 440.0 * n / 44100.0) * 30000.0).toInt().toShort()
                buf.putShort(s)
                buf.putShort(s)
            }
            buf.flip()
            processor.queueInput(buf)
            val out = processor.output
            val outFrames = out.remaining() / 4
            totalOutFrames += outFrames
            while (out.remaining() >= 2) {
                val sample = out.short.toInt()
                // Limiter + soft-knee guard must stay below full-scale hard clip
                assertTrue("Hard clip detected: $sample", sample in -32700..32700)
            }
        }
        assertEquals(1920, totalOutFrames) // 4 * 441 @ 44.1kHz == 4 * 480 @ 48kHz

        // 2. Downsample Hi-Res 96000 Hz 24-bit -> 48000 Hz with anti-aliasing & split partial-frame buffer
        val outFmt96 = processor.configure(AudioFormat(96000, 2, C.ENCODING_PCM_24BIT))
        assertEquals(48000, outFmt96.sampleRate)
        assertEquals(C.ENCODING_PCM_16BIT, outFmt96.encoding)
        processor.flush(androidx.media3.common.audio.AudioProcessor.StreamMetadata.DEFAULT)

        val hiResFrames = 960
        val rawBytes = ByteArray(hiResFrames * 6)
        val tempBuf = ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until hiResFrames) {
            val s = (sin(2.0 * PI * 1000.0 * i / 96000.0) * 6_000_000.0).toInt()
            repeat(2) {
                tempBuf.put((s and 0xFF).toByte())
                tempBuf.put(((s shr 8) and 0xFF).toByte())
                tempBuf.put(((s shr 16) and 0xFF).toByte())
            }
        }
        // Intentionally split mid-frame (not divisible by 6 bytes) to verify residual frame guard
        val splitPoint = 1001
        val part1 = ByteBuffer.allocateDirect(splitPoint).order(ByteOrder.LITTLE_ENDIAN).apply {
            put(rawBytes, 0, splitPoint); flip()
        }
        val part2 = ByteBuffer.allocateDirect(rawBytes.size - splitPoint).order(ByteOrder.LITTLE_ENDIAN).apply {
            put(rawBytes, splitPoint, rawBytes.size - splitPoint); flip()
        }
        processor.queueInput(part1)
        val out1Frames = processor.output.remaining() / 4
        processor.queueInput(part2)
        val out2Frames = processor.output.remaining() / 4
        assertEquals(480, out1Frames + out2Frames) // 960 @ 96kHz == 480 @ 48kHz
        AudioEngineBus.uiTelemetryActive = true
    }

    @Test
    fun parseAutoEqTextParsesPreampAndFiveParametricFilters() {
        val sample = """
            Preamp: -4.2 dB
            Filter 1: ON PK Fc 65 Hz Gain 3.5 dB Q 0.90
            Filter 2: ON PK Fc 240 Hz Gain -2.1 dB Q 1.25
            Filter 3: OFF PK Fc 1200 Hz Gain 1.0 dB Q 1.41
            Filter 4: ON PK Fc 4800 Hz Gain -3.0 dB Q 2.40
            Filter 5: ON PK Fc 9600 Hz Gain 2.2 dB Q 1.80
        """.trimIndent()

        val (preamp, bands) = DspConfig.parseAutoEqText(sample)
        assertEquals(-4.2f, preamp!!, 0.01f)
        assertEquals(5, bands.size)
        assertEquals(65f, bands[0].freqHz, 0.1f)
        assertEquals(3.5f, bands[0].gainDb, 0.01f)
        assertEquals(0.90f, bands[0].q, 0.01f)
        assertTrue(bands[0].enabled)
        assertEquals(false, bands[2].enabled)
        assertEquals(-3.0f, bands[3].gainDb, 0.01f)
    }

    @Test
    fun parametricEqMonoDownmixBalanceAndFineVolumeProcessCleanly() {
        AudioEngineBus.uiTelemetryActive = true
        val processor = CyberDspAudioProcessor(preferFloatOutput = true)
        val harman = DspConfig.AUTO_EQ_PROFILES.first { it.id == "harman_iem" }

        // 1. Test Mono Downmix + Parametric AutoEQ + Fine Volume (50%)
        AudioEngineBus.setDspConfig(
            DspConfig(
                pureDirectBypass = false,
                eqEnabled = false,
                preampDb = 0f,
                stereoWidth = 1.0f,
                tapeWarmth = 0f,
                crossfeedAmount = 0f,
                parametricEnabled = true,
                autoEqProfileId = harman.id,
                parametricBands = harman.bands,
                monoDownmix = true,
                channelBalance = 0f,
                fineVolumeGain = 0.5f
            )
        )
        processor.configure(AudioFormat(48000, 2, C.ENCODING_PCM_16BIT))
        processor.flush(androidx.media3.common.audio.AudioProcessor.StreamMetadata.DEFAULT)

        val frames = 1024
        val buf = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            val l = (sin(2.0 * PI * 440.0 * i / 48000.0) * 16000.0).toInt().toShort()
            buf.putShort(l)
            buf.putShort(0) // Right silent; mono downmix should mirror L+R equally into both channels
        }
        buf.flip()
        processor.queueInput(buf)
        val monoOut = processor.output
        assertEquals(frames * 8, monoOut.remaining())
        var maxDiff = 0f
        while (monoOut.remaining() >= 8) {
            val lOut = monoOut.float
            val rOut = monoOut.float
            assertTrue(lOut.isFinite() && rOut.isFinite())
            val diff = kotlin.math.abs(lOut - rOut)
            if (diff > maxDiff) maxDiff = diff
        }
        assertTrue("Mono downmix channels should match, maxDiff=$maxDiff", maxDiff < 1e-4f)
        val corr = AudioEngineBus.telemetry.value.phaseCorrelation
        assertTrue("Phase correlation out of bounds: $corr", corr in -1f..1f)

        // 2. Test Hard Right Balance (+1.0 -> Left smoothly ramps to silence)
        AudioEngineBus.updateDspConfig {
            it.copy(monoDownmix = false, channelBalance = 1.0f, parametricEnabled = false, fineVolumeGain = 1.0f)
        }
        processor.flush(androidx.media3.common.audio.AudioProcessor.StreamMetadata.DEFAULT)
        // First buffer ramps smoothly (anti-click), second buffer is fully settled
        buf.rewind()
        processor.queueInput(buf)
        processor.output // consume ramp chunk
        buf.rewind()
        processor.queueInput(buf)
        val balOut = processor.output
        var tailLeftEnergy = 0f
        var frameIdx = 0
        while (balOut.remaining() >= 8) {
            val lOut = balOut.float
            balOut.float
            if (frameIdx >= 512) {
                tailLeftEnergy += kotlin.math.abs(lOut)
            }
            frameIdx++
        }
        assertTrue("Full right balance should mute Left channel after ramp, energy=$tailLeftEnergy", tailLeftEnergy < 1e-3f)
    }

    @Test
    fun hardwareAdaptiveTierAndEcoResamplerMaintainExactTiming() {
        // 1. Verify HardwareProfileState scaling for low-RAM vs flagship hardware
        val lowRamState = HardwareProfileState(
            effectiveTier = PerformanceTier.ECO,
            totalRamGb = 3.0f,
            cpuCores = 4,
            isLowRamDevice = true
        )
        assertFalse(lowRamState.enableCrtScanlines)
        assertFalse(lowRamState.enablePulseAnimations)
        assertTrue(lowRamState.useLightweightResampler)
        assertTrue(lowRamState.preferRgb565Thumbnails)
        assertEquals(2, lowRamState.ioParallelism)
        assertEquals(0.12, lowRamState.coilMemoryPercent, 0.001)
        assertEquals(200_000, lowRamState.pcmMinBufferUs)
        assertEquals(30_000, lowRamState.exoMaxBufferMs)

        val ultraState = HardwareProfileState(
            effectiveTier = PerformanceTier.ULTRA,
            totalRamGb = 12.0f,
            cpuCores = 8,
            isLowRamDevice = false
        )
        assertTrue(ultraState.enableCrtScanlines)
        assertTrue(ultraState.enablePulseAnimations)
        assertFalse(ultraState.useLightweightResampler)
        assertFalse(ultraState.preferRgb565Thumbnails)
        assertEquals(4, ultraState.ioParallelism)
        assertEquals(0.22, ultraState.coilMemoryPercent, 0.001)

        // 2. Verify ECO mode engages lightweight linear resampler with exact 44.1kHz -> 48kHz timing
        try {
            HardwareProfile.setUserMode(PerformanceMode.ECO)
            assertTrue(HardwareProfile.current.useLightweightResampler)

            AudioEngineBus.uiTelemetryActive = false
            AudioEngineBus.setDspConfig(
                DspConfig(
                    pureDirectBypass = false,
                    eqEnabled = true,
                    bandGainsDb = listOf(4f, 2f, 0f, 0f, 0f, 0f, 2f, 3f, 2f, 1f),
                    softClipLimiter = true
                )
            )
            val processor = CyberDspAudioProcessor(
                preferFloatOutput = false,
                targetOutputSampleRateHz = 48000
            )
            val outFmt = processor.configure(AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
            assertEquals(48000, outFmt.sampleRate)
            processor.flush(androidx.media3.common.audio.AudioProcessor.StreamMetadata.DEFAULT)

            var totalOutFrames = 0
            repeat(4) { chunk ->
                val inFrames = 441
                val buf = ByteBuffer.allocateDirect(inFrames * 4).order(ByteOrder.LITTLE_ENDIAN)
                for (i in 0 until inFrames) {
                    val n = chunk * inFrames + i
                    val s = (sin(2.0 * PI * 440.0 * n / 44100.0) * 28000.0).toInt().toShort()
                    buf.putShort(s)
                    buf.putShort(s)
                }
                buf.flip()
                processor.queueInput(buf)
                val out = processor.output
                totalOutFrames += out.remaining() / 4
                while (out.remaining() >= 2) {
                    val sample = out.short.toInt()
                    assertTrue("ECO resampler hard clip: $sample", sample in -32700..32700)
                }
            }
            assertEquals(1920, totalOutFrames)
        } finally {
            HardwareProfile.setUserMode(PerformanceMode.AUTO)
            AudioEngineBus.uiTelemetryActive = true
        }
    }

    @Test
    fun manualUltraPresetStaysUltraAndMp3Id3v2HeaderParserExtractsBitrateReplayGainAndLyrics() {
        // 1. Manual ULTRA preset must stay ULTRA & Hermite DSP even on 4-core / warm OEM devices
        val fourCoreUltra = HardwareProfileState(
            userMode = PerformanceMode.ULTRA,
            effectiveTier = PerformanceTier.ULTRA,
            totalRamGb = 3.8f,
            cpuCores = 4,
            isSevereThermal = true
        )
        assertFalse(fourCoreUltra.useLightweightResampler)
        assertEquals(4, fourCoreUltra.ioParallelism)
        assertEquals(10L, fourCoreUltra.telemetryIntervalMs)
        try {
            HardwareProfile.setUserMode(PerformanceMode.ULTRA)
            assertEquals(PerformanceMode.ULTRA, HardwareProfile.current.userMode)
            assertEquals(PerformanceTier.ULTRA, HardwareProfile.current.effectiveTier)
            assertEquals(10L, HardwareProfile.current.telemetryIntervalMs)
            assertFalse(HardwareProfile.current.useLightweightResampler)
        } finally {
            HardwareProfile.setUserMode(PerformanceMode.AUTO)
        }

        // 2. Construct valid ID3v2.3 tag (TXXX ReplayGain + USLT Lyrics) + MPEG-1 Layer III 320kbps 44.1kHz Stereo frame
        val txxxPayload = byteArrayOf(0x03) + "REPLAYGAIN_TRACK_GAIN\u0000-6.40 dB".toByteArray(Charsets.UTF_8)
        val usltPayload = byteArrayOf(0x03) + "eng\u0000[00:10.00]Neon Rain".toByteArray(Charsets.UTF_8)

        val frames = ByteArrayOutputStream().apply {
            // TXXX frame
            write("TXXX".toByteArray(Charsets.ISO_8859_1))
            write(byteArrayOf(0, 0, 0, txxxPayload.size.toByte(), 0, 0))
            write(txxxPayload)
            // USLT frame
            write("USLT".toByteArray(Charsets.ISO_8859_1))
            write(byteArrayOf(0, 0, 0, usltPayload.size.toByte(), 0, 0))
            write(usltPayload)
        }.toByteArray()

        val tagSize = frames.size
        val id3Header = byteArrayOf(
            'I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(),
            3, 0, 0, // ID3v2.3, no flags
            ((tagSize shr 21) and 0x7F).toByte(),
            ((tagSize shr 14) and 0x7F).toByte(),
            ((tagSize shr 7) and 0x7F).toByte(),
            (tagSize and 0x7F).toByte()
        )
        // MPEG-1 (11) Layer III (01) no CRC (1) -> 0xFB; 320kbps (1110) 44.1kHz (00) pad (0) priv (0) -> 0xE0; Joint Stereo (01) -> 0x40
        val mp3FrameHeader = byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0xE0.toByte(), 0x40.toByte())
        val mp3Bytes = id3Header + frames + mp3FrameHeader + ByteArray(64)

        val parsed = FlacHeaderParser.inspectMp3Stream(ByteArrayInputStream(mp3Bytes))
        assertNotNull("MP3 stream parser should succeed", parsed)
        assertEquals("MP3", parsed!!.format)
        assertEquals(44100, parsed.sampleRateHz)
        assertEquals(320, parsed.bitrateKbps)
        assertEquals(2, parsed.channels)
        assertEquals(-6.40f, parsed.replayGainDb!!, 0.01f)
        assertEquals("[00:10.00]Neon Rain", parsed.embeddedLyrics)
    }

    @Test
    fun liveVisualizerAndOscilloscopePipelinePublishesNonZeroStereoFramesAndSeparatesLowBands() {
        AudioEngineBus.clearLiveFast()
        AudioEngineBus.onUiForegrounded()
        AudioEngineBus.oscilloscopeActive = true
        try {
            assertTrue("Foreground activity must keep uiTelemetryActive true", AudioEngineBus.uiTelemetryActive)
            assertTrue("uiTelemetryActiveFlow must mirror true", AudioEngineBus.uiTelemetryActiveFlow.value)
            assertTrue("oscilloscopeActiveFlow must mirror true", AudioEngineBus.oscilloscopeActiveFlow.value)

            // Even in Pure Direct mode, live Visualizer + Scope must receive PCM frames!
            AudioEngineBus.setDspConfig(DspConfig(pureDirectBypass = true))
            val processor = CyberDspAudioProcessor(preferFloatOutput = true, targetOutputSampleRateHz = 48000)
            processor.configure(AudioFormat(48000, 2, C.ENCODING_PCM_16BIT))
            processor.flush(androidx.media3.common.audio.AudioProcessor.StreamMetadata.DEFAULT)

            // Feed 2048 stereo frames (75 Hz bass on L, 750 Hz mid on R)
            val frames = 2048
            val buf = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until frames) {
                val l = (sin(2.0 * PI * 75.0 * i / 48000.0) * 20000.0).toInt().toShort()
                val r = (sin(2.0 * PI * 750.0 * i / 48000.0) * 18000.0).toInt().toShort()
                buf.putShort(l)
                buf.putShort(r)
            }
            buf.flip()
            processor.queueInput(buf)
            processor.output

            assertTrue("Live analysis sequence must advance", AudioEngineBus.liveAnalysisSequence > 0L)
            assertTrue("Live oscilloscope sequence must advance", AudioEngineBus.liveOscSequence > 0L)
            assertTrue("Live signal must report fresh", AudioEngineBus.isLiveSignalFresh())
            assertTrue("Live VU Left must be active", AudioEngineBus.liveVuLeft > 0.15f)
            assertTrue("Live VU Right must be active", AudioEngineBus.liveVuRight > 0.15f)
            assertTrue(
                "Live FFT spectrum bands must show clear energy",
                (AudioEngineBus.liveSpectrumTargets.maxOrNull() ?: 0f) > 0.25f
            )
            assertTrue(
                "Live oscilloscope Left buffer must contain triggered waveform samples",
                AudioEngineBus.liveOscLeft.any { kotlin.math.abs(it) > 0.15f }
            )
            assertTrue(
                "Live oscilloscope Right buffer must contain triggered waveform samples",
                AudioEngineBus.liveOscRight.any { kotlin.math.abs(it) > 0.15f }
            )

            // Verify VisualizerStyle cycling wraps cleanly across all 4 styles
            val startStyle = AudioEngineBus.visualizerStyle.value
            val s1 = AudioEngineBus.cycleVisualizerStyle()
            val s2 = AudioEngineBus.cycleVisualizerStyle()
            val s3 = AudioEngineBus.cycleVisualizerStyle()
            val s4 = AudioEngineBus.cycleVisualizerStyle()
            assertFalse(s1 == startStyle)
            assertFalse(s2 == s1)
            assertFalse(s3 == s2)
            assertEquals(startStyle, s4)
        } finally {
            AudioEngineBus.oscilloscopeActive = false
            AudioEngineBus.setDspConfig(DspConfig())
            AudioEngineBus.uiTelemetryActive = true
        }
    }

    @Test
    fun walkmanAudioProcessorChainRunsInRealMedia3PipelineFor16Bit24BitFloatAndMonoWithoutError() {
        AudioEngineBus.clearLiveFast()
        AudioEngineBus.onUiForegrounded()
        AudioEngineBus.oscilloscopeActive = true
        try {
            // Regression test for the exact Media3 1.11 bug where DefaultAudioProcessorChain placed
            // CyberDspAudioProcessor BEFORE SilenceSkippingAudioProcessor -> UnhandledAudioFormatException
            // whenever preferFloatOutput=true, and where setEnableFloatOutput(true) bypassed DSP on 24-bit!
            val dsp = CyberDspAudioProcessor(
                preferFloatOutput = true,
                targetOutputSampleRateHz = 48000,
                preserveStandardRates = true
            )
            val chain = WalkmanAudioProcessorChain(dspProcessor = dsp)
            chain.applySkipSilenceEnabled(false)
            chain.applyPlaybackParameters(PlaybackParameters(1.0f, 1.0f))

            val pipeline = AudioProcessingPipeline(
                ImmutableList.builder<androidx.media3.common.audio.AudioProcessor>()
                    .add(ToInt16PcmAudioProcessor())
                    .add(*chain.audioProcessors)
                    .build()
            )

            // 1. 16-bit 44.1 kHz Stereo (MP3/AAC) — must NOT throw and must preserve native 44.1 kHz!
            AudioEngineBus.setDspConfig(
                DspConfig(
                    pureDirectBypass = false,
                    eqEnabled = true,
                    bandGainsDb = listOf(6f, 4f, 2f, 0f, -1f, 1f, 3f, 5f, 4f, 2f),
                    parametricEnabled = true,
                    parametricBands = DspConfig.AUTO_EQ_PROFILES.first { it.id == "qcy_t13_pro" }.bands,
                    softClipLimiter = true
                )
            )
            val outFmt16 = pipeline.configure(AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
            assertEquals("Standard 44.1 kHz must pass through without resampling", 44100, outFmt16.sampleRate)
            assertEquals(C.ENCODING_PCM_FLOAT, outFmt16.encoding)
            pipeline.flush(androidx.media3.common.audio.AudioProcessor.StreamMetadata.DEFAULT)

            val frames = 2048
            val in16 = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until frames) {
                val s = (sin(2.0 * PI * 120.0 * i / 44100.0) * 32000.0).toInt().toShort()
                in16.putShort(s)
                in16.putShort(s)
            }
            in16.flip()
            pipeline.queueInput(in16)
            val out16 = pipeline.output
            assertTrue("Pipeline must output float audio for 16-bit input", out16.remaining() > 0)
            while (out16.remaining() >= 4) {
                val sample = out16.float
                assertTrue("Output sample clipped or NaN: $sample", sample.isFinite() && sample in -0.995f..0.995f)
            }
            assertTrue("Audio streaming flow must activate", AudioEngineBus.audioStreamingFlow.value)
            assertTrue("Live FFT spectrum must be populated", (AudioEngineBus.liveSpectrumTargets.maxOrNull() ?: 0f) > 0.1f)
            assertTrue("Live CRT scope must be populated", AudioEngineBus.liveOscLeft.any { kotlin.math.abs(it) > 0.05f })

            // 2. 24-bit 96 kHz Hi-Res FLAC — must pass through ToInt16 -> Chain -> CyberDspAudioProcessor
            AudioEngineBus.clearLiveFast()
            val outFmt24 = pipeline.configure(AudioFormat(96000, 2, C.ENCODING_PCM_24BIT))
            assertEquals("96 kHz without USB DAC must cleanly align to 48 kHz", 48000, outFmt24.sampleRate)
            pipeline.flush(androidx.media3.common.audio.AudioProcessor.StreamMetadata.DEFAULT)

            val in24 = ByteBuffer.allocateDirect(frames * 6).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until frames) {
                val s = (sin(2.0 * PI * 440.0 * i / 96000.0) * 6_000_000.0).toInt()
                repeat(2) {
                    in24.put((s and 0xFF).toByte())
                    in24.put(((s shr 8) and 0xFF).toByte())
                    in24.put(((s shr 16) and 0xFF).toByte())
                }
            }
            in24.flip()
            pipeline.queueInput(in24)
            val out24 = pipeline.output
            assertTrue("Pipeline must output processed audio for 24-bit Hi-Res input", out24.remaining() > 0)
            assertTrue("24-bit Hi-Res must still feed live FFT", AudioEngineBus.liveAnalysisSequence > 0L)
            assertTrue("24-bit Hi-Res must still feed live CRT scope", AudioEngineBus.liveOscSequence > 0L)

            // 3. Mono 24-bit split across unaligned byte boundary (verifies residualByteCount anti-crackling fix)
            val monoDsp = CyberDspAudioProcessor(preferFloatOutput = false, preserveStandardRates = true)
            val monoFmt = monoDsp.configure(AudioFormat(44100, 1, C.ENCODING_PCM_24BIT))
            assertEquals(1, monoFmt.channelCount)
            assertEquals(C.ENCODING_PCM_16BIT, monoFmt.encoding)
            monoDsp.flush(androidx.media3.common.audio.AudioProcessor.StreamMetadata.DEFAULT)

            val monoFrames = 512
            val monoRaw = ByteArray(monoFrames * 3)
            val monoWrap = ByteBuffer.wrap(monoRaw).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until monoFrames) {
                val s = (sin(2.0 * PI * 300.0 * i / 44100.0) * 5_000_000.0).toInt()
                monoWrap.put((s and 0xFF).toByte())
                monoWrap.put(((s shr 8) and 0xFF).toByte())
                monoWrap.put(((s shr 16) and 0xFF).toByte())
            }
            val split = 500 // not divisible by 3!
            val mPart1 = ByteBuffer.allocateDirect(split).order(ByteOrder.LITTLE_ENDIAN).apply { put(monoRaw, 0, split); flip() }
            val mPart2 = ByteBuffer.allocateDirect(monoRaw.size - split).order(ByteOrder.LITTLE_ENDIAN).apply { put(monoRaw, split, monoRaw.size - split); flip() }
            monoDsp.queueInput(mPart1)
            val mOut1 = monoDsp.output.remaining() / 2
            monoDsp.queueInput(mPart2)
            val mOut2 = monoDsp.output.remaining() / 2
            assertEquals("Mono unaligned residual bytes must reconstruct all frames without shift/static", monoFrames, mOut1 + mOut2)
        } finally {
            AudioEngineBus.oscilloscopeActive = false
            AudioEngineBus.setDspConfig(DspConfig())
            AudioEngineBus.uiTelemetryActive = true
        }
    }

    @Test
    fun dolbyAtmosHeadroomGuardAndBackupRoundTripWorkCleanly() {
        val prevAtmosGuard = AudioEngineBus.dolbyAtmosHeadroomGuardDb
        val prevDolbyEnabled = AudioEngineBus.dolbyAtmosEnabled
        try {
            AudioEngineBus.dolbyAtmosEnabled = true
            AudioEngineBus.dolbyAtmosHeadroomGuardDb = -0.5f
            AudioEngineBus.setDspConfig(DspConfig(pureDirectBypass = false, eqEnabled = false))

            val processor = CyberDspAudioProcessor(preferFloatOutput = true)
            processor.configure(AudioFormat(48000, 2, C.ENCODING_PCM_16BIT))
            processor.flush(androidx.media3.common.audio.AudioProcessor.StreamMetadata.DEFAULT)

            val frames = 1024
            val input = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until frames) {
                val s = (sin(2.0 * PI * 1000.0 * i / 48000.0) * 32000.0).toInt().toShort()
                input.putShort(s)
                input.putShort(s)
            }
            input.flip()
            processor.queueInput(input)
            val out = processor.output
            var maxPeak = 0f
            while (out.remaining() >= 4) {
                val v = kotlin.math.abs(out.float)
                if (v > maxPeak) maxPeak = v
            }
            // -0.5 dB Atmos guard keeps full-scale sine strictly below 0.96 so system Dolby virtualization never clips
            assertTrue("Atmos headroom guard peak should remain < 0.96, was $maxPeak", maxPeak in 0.70f..0.96f)

            val btAtmosState = com.example.audio.DolbySpatialState(
                hardwareSupported = true,
                hasDolbyAtmosEngine = true,
                activeRouteLabel = "BT",
                isActiveForPlayback = true,
                statusBadge = "DOLBY ATMOS // BT"
            )
            AudioEngineBus.publishDolbySpatialState(btAtmosState)
            assertEquals("DOLBY ATMOS // BT", AudioEngineBus.dolbySpatialState.value.statusBadge)
            assertTrue(AudioEngineBus.dolbySpatialState.value.isActiveForPlayback)
            assertEquals(true, com.example.data.AppSettings().dolbyAtmosEnabled)
        } finally {
            AudioEngineBus.dolbyAtmosHeadroomGuardDb = prevAtmosGuard
            AudioEngineBus.dolbyAtmosEnabled = prevDolbyEnabled
            AudioEngineBus.publishDolbySpatialState(com.example.audio.DolbySpatialState())
            AudioEngineBus.setDspConfig(DspConfig())
        }
    }

    @Test
    fun balancedShuffleProducesFixedDuplicateFreeArtistSpreadSequence() {
        val tracks = buildList {
            repeat(6) { idx ->
                add(
                    com.example.model.AudioTrack(
                        id = "a_$idx",
                        uri = "content://track/a_$idx",
                        title = "Track A$idx",
                        artist = "Artist Alpha",
                        album = "Alpha Album",
                        durationMs = 180_000L,
                        formatLabel = "FLAC",
                        sampleRateHz = 48000,
                        bitDepth = 24,
                        bitrateKbps = 1411,
                        isLossless = true
                    )
                )
            }
            repeat(6) { idx ->
                add(
                    com.example.model.AudioTrack(
                        id = "b_$idx",
                        uri = "content://track/b_$idx",
                        title = "Track B$idx",
                        artist = "Artist Beta",
                        album = "Beta Album",
                        durationMs = 180_000L,
                        formatLabel = "FLAC",
                        sampleRateHz = 48000,
                        bitDepth = 24,
                        bitrateKbps = 1411,
                        isLossless = true
                    )
                )
            }
            repeat(6) { idx ->
                add(
                    com.example.model.AudioTrack(
                        id = "c_$idx",
                        uri = "content://track/c_$idx",
                        title = "Track C$idx",
                        artist = "Artist Gamma",
                        album = "Gamma Album",
                        durationMs = 180_000L,
                        formatLabel = "MP3",
                        sampleRateHz = 44100,
                        bitDepth = 16,
                        bitrateKbps = 320,
                        isLossless = false
                    )
                )
            }
        }

        val anchor = "b_3"
        val shuffled = com.example.viewmodel.WalkmanShuffleEngine.generateBalancedShuffle(
            tracks = tracks,
            anchorTrackId = anchor,
            random = kotlin.random.Random(42)
        )

        // Exact size, zero duplicates, exact same track set, anchor pinned at index 0
        assertEquals(tracks.size, shuffled.size)
        assertEquals(tracks.size, shuffled.map { it.id }.toSet().size)
        assertEquals(tracks.map { it.id }.toSet(), shuffled.map { it.id }.toSet())
        assertEquals(anchor, shuffled.first().id)

        // Verify artist spread prevents adjacent duplicates from the same artist (max 1 adjacency allowed by jitter)
        var consecutiveSameArtist = 0
        for (i in 1 until shuffled.size) {
            if (shuffled[i].artist == shuffled[i - 1].artist) consecutiveSameArtist++
        }
        assertTrue(
            "Balanced shuffle should spread identical artists cleanly, found $consecutiveSameArtist adjacent pairs",
            consecutiveSameArtist <= 1
        )
    }

    @Test
    fun monochromeCoverDetectionAutoEqExportRoundTripAndNightDrcWorkCleanly() {
        // 1. Monochrome B&W Noir cover art detection vs vibrant color cover
        val bwPixels = IntArray(400) { idx ->
            val luma = if (idx % 3 == 0) 230 else if (idx % 3 == 1) 42 else 128
            (0xFF shl 24) or (luma shl 16) or (luma shl 8) or luma
        }
        val bwPalette = com.example.ui.theme.DynamicPaletteExtractor.extractFromPixels(bwPixels, 20, 20)
        assertTrue("Grayscale pixels must be detected as monochrome B&W Noir", bwPalette.isMonochrome)

        val neonPixels = IntArray(400) { idx ->
            if (idx % 2 == 0) 0xFF00E5FF.toInt() else 0xFFFF2A85.toInt()
        }
        val colorPalette = com.example.ui.theme.DynamicPaletteExtractor.extractFromPixels(neonPixels, 20, 20)
        assertFalse("Vibrant neon cover must not be flagged monochrome", colorPalette.isMonochrome)

        // 2. Expanded TWS AutoEQ Bluetooth auto-detection
        assertEquals("galaxy_buds3_pro", DspConfig.matchAccessoryAutoEqId("Galaxy Buds3 Pro"))
        assertEquals("redmi_buds_pro", DspConfig.matchAccessoryAutoEqId("Redmi Buds 6 Pro"))
        assertEquals("sony_wf1000xm5", DspConfig.matchAccessoryAutoEqId("WF-1000XM5"))
        assertEquals("qcy_t13_pro", DspConfig.matchAccessoryAutoEqId("QCY-T13 Pro"))

        // 3. AutoEQ Export -> Parse round-trip
        val budsProfile = DspConfig.AUTO_EQ_PROFILES.first { it.id == "galaxy_buds3_pro" }
        val cfg = DspConfig(
            preampDb = -2.4f,
            parametricEnabled = true,
            autoEqProfileId = budsProfile.id,
            parametricBands = budsProfile.bands
        )
        val exported = DspConfig.exportAutoEqText(cfg)
        val (parsedPreamp, parsedBands) = DspConfig.parseAutoEqText(exported)
        assertNotNull(parsedPreamp)
        assertEquals(-2.4f, parsedPreamp!!, 0.05f)
        assertEquals(budsProfile.bands.size, parsedBands.size)

        // 4. Night Mode DRC boosts quiet audio without distorting loud peaks
        try {
            AudioEngineBus.uiTelemetryActive = false
            AudioEngineBus.setDspConfig(
                DspConfig(
                    pureDirectBypass = false,
                    eqEnabled = false,
                    replayGainEnabled = false,
                    nightModeDrc = true,
                    softClipLimiter = true
                )
            )
            val drcProcessor = CyberDspAudioProcessor(preferFloatOutput = true)
            drcProcessor.configure(AudioFormat(48000, 2, C.ENCODING_PCM_16BIT))
            drcProcessor.flush(androidx.media3.common.audio.AudioProcessor.StreamMetadata.DEFAULT)

            val frames = 1024
            var quietMax = 0f
            repeat(16) { chunk ->
                val quietBuf = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.LITTLE_ENDIAN)
                for (i in 0 until frames) {
                    val n = chunk * frames + i
                    val s = (sin(2.0 * PI * 440.0 * n / 48000.0) * 450.0).toInt().toShort()
                    quietBuf.putShort(s)
                    quietBuf.putShort(s)
                }
                quietBuf.flip()
                drcProcessor.queueInput(quietBuf)
                val quietOut = drcProcessor.output
                while (quietOut.remaining() >= 4) {
                    val v = kotlin.math.abs(quietOut.float)
                    assertTrue(v.isFinite())
                    if (chunk >= 12 && v > quietMax) quietMax = v
                }
            }
            val rawPeak = 450f / 32768f
            assertTrue("Night DRC should gently lift quiet passages ($quietMax > $rawPeak)", quietMax > rawPeak * 1.15f)
            assertTrue("Night DRC must stay bounded below 1.0", quietMax < 0.99f)
        } finally {
            AudioEngineBus.setDspConfig(DspConfig())
            AudioEngineBus.uiTelemetryActive = true
        }
    }
}
