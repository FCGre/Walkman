package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import android.util.Log
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.EnumMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Low-latency mechanical Walkman / Replaced-inspired analog hardware sound effects engine.
 *
 * Uses [AudioAttributes.USAGE_MEDIA] + [AudioAttributes.CONTENT_TYPE_SONIFICATION] so mechanical
 * cassette foley routes cleanly through the active media output (speakers, wired IEMs, Bluetooth)
 * even when the device ringer is in Vibrate/Silent mode — while [SoundPool] never requests or ducks
 * AudioFocus so ExoPlayer playback continues uninterrupted.
 *
 * Includes an automatic lock-free [AudioTrack.MODE_STATIC] fallback if [SoundPool] has not yet
 * finished async native decoding on the very first tap.
 */
object WalkmanSfxEngine {

    enum class SfxType(val fileName: String, val idroidFileName: String, val volume: Float) {
        PLAY_ENGAGE("sfx_play_engage_v2.wav", "sfx_idroid_play_v1.wav", 0.96f),
        STOP_RELEASE("sfx_stop_release_v2.wav", "sfx_idroid_stop_v1.wav", 0.94f),
        SKIP_NEXT("sfx_skip_next_v2.wav", "sfx_idroid_next_v1.wav", 0.88f),
        SKIP_PREV("sfx_skip_prev_v2.wav", "sfx_idroid_prev_v1.wav", 0.88f),
        SWITCH_CLICK("sfx_switch_click_v2.wav", "sfx_idroid_click_v1.wav", 0.72f)
    }

    private const val TAG = "WalkmanSfx"
    private const val SAMPLE_RATE = 44_100
    private val ioExceptionHandler = CoroutineExceptionHandler { _, err ->
        Log.w(TAG, "Recovered background SFX coroutine error: ${err.message}")
    }
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + ioExceptionHandler)

    @Volatile
    private var appContextRef: Context? = null

    @Volatile
    private var initStarted = false

    @Volatile
    private var soundPool: SoundPool? = null

    private val soundIds = EnumMap<SfxType, Int>(SfxType::class.java)
    private val idroidSoundIds = EnumMap<SfxType, Int>(SfxType::class.java)
    private val loadedSet = HashSet<Int>(SfxType.entries.size * 2)
    private val pcmCache = EnumMap<SfxType, ShortArray>(SfxType::class.java)
    private val idroidPcmCache = EnumMap<SfxType, ShortArray>(SfxType::class.java)
    private val lock = Any()

    fun init(context: Context) {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        synchronized(lock) {
            if (initStarted && soundPool != null) return
            initStarted = true
        }
        ioScope.launch {
            prepareSoundPool(appCtx)
        }
    }

    private fun prepareSoundPool(appContext: Context) {
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val pool = SoundPool.Builder()
                .setMaxStreams(6)
                .setAudioAttributes(attrs)
                .build()

            pool.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) {
                    synchronized(lock) {
                        loadedSet.add(sampleId)
                    }
                } else {
                    Log.w(TAG, "SoundPool sample $sampleId failed to load (status=$status)")
                }
            }

            // Store in noBackupFilesDir so OS cache cleaners or Clear App Cache never purge SFX files
            val baseDir = runCatching { appContext.noBackupFilesDir }.getOrNull() ?: appContext.filesDir
            val dir = File(baseDir, "walkman_sfx_v2").apply { mkdirs() }
            val loadedMap = EnumMap<SfxType, Int>(SfxType::class.java)
            val idroidLoadedMap = EnumMap<SfxType, Int>(SfxType::class.java)
            val generatedPcm = EnumMap<SfxType, ShortArray>(SfxType::class.java)
            val generatedIdroidPcm = EnumMap<SfxType, ShortArray>(SfxType::class.java)

            for (type in SfxType.entries) {
                val pcm = synthesizePcm(type, idroidMode = false)
                generatedPcm[type] = pcm
                val wavFile = File(dir, type.fileName)
                if (!wavFile.exists() || wavFile.length() < 64L) {
                    writeWavFile(wavFile, pcm)
                }
                val id = pool.load(wavFile.absolutePath, 1)
                if (id > 0) {
                    loadedMap[type] = id
                }

                val iPcm = synthesizePcm(type, idroidMode = true)
                generatedIdroidPcm[type] = iPcm
                val iWavFile = File(dir, type.idroidFileName)
                if (!iWavFile.exists() || iWavFile.length() < 64L) {
                    writeWavFile(iWavFile, iPcm)
                }
                val iId = pool.load(iWavFile.absolutePath, 1)
                if (iId > 0) {
                    idroidLoadedMap[type] = iId
                }
            }

            synchronized(lock) {
                soundPool = pool
                soundIds.clear()
                soundIds.putAll(loadedMap)
                idroidSoundIds.clear()
                idroidSoundIds.putAll(idroidLoadedMap)
                pcmCache.clear()
                pcmCache.putAll(generatedPcm)
                idroidPcmCache.clear()
                idroidPcmCache.putAll(generatedIdroidPcm)
            }
        }.onFailure { err ->
            Log.e(TAG, "Failed to initialize WalkmanSfxEngine", err)
            synchronized(lock) {
                initStarted = false
            }
        }
    }

    fun playEngage() = play(SfxType.PLAY_ENGAGE)

    fun stopRelease() = play(SfxType.STOP_RELEASE)

    fun skipNext() = play(SfxType.SKIP_NEXT)

    fun skipPrevious() = play(SfxType.SKIP_PREV)

    fun switchClick() = play(SfxType.SWITCH_CLICK)

    fun play(type: SfxType, forcePreview: Boolean = false, idroidOverride: Boolean? = null) {
        if (!forcePreview && !AudioEngineBus.mechanicalSfxEnabled) return
        val useIdroid = idroidOverride ?: AudioEngineBus.idroidSfxMode

        val pool: SoundPool?
        val sampleId: Int
        val ready: Boolean
        val cachedPcm: ShortArray?
        synchronized(lock) {
            pool = soundPool
            sampleId = (if (useIdroid) idroidSoundIds[type] else soundIds[type]) ?: 0
            ready = sampleId > 0 && sampleId in loadedSet
            cachedPcm = if (useIdroid) idroidPcmCache[type] else pcmCache[type]
        }

        if (pool != null && ready) {
            val streamId = runCatching {
                pool.play(sampleId, type.volume, type.volume, 2, 0, 1.0f)
            }.getOrDefault(0)
            if (streamId != 0) return
        }

        // Lazy re-init if SoundPool was never prepared yet
        if (pool == null) {
            appContextRef?.let { init(it) }
        }

        // Immediate non-blocking AudioTrack fallback so first tap or OEM SoundPool quirks still click!
        ioScope.launch {
            val pcm = cachedPcm ?: synthesizePcm(type, idroidMode = useIdroid).also { generated ->
                synchronized(lock) {
                    if (useIdroid) idroidPcmCache[type] = generated else pcmCache[type] = generated
                }
            }
            playViaStaticAudioTrack(pcm, type.volume)
        }
    }

    private fun playViaStaticAudioTrack(pcm: ShortArray, volume: Float) {
        if (pcm.isEmpty()) return
        var track: AudioTrack? = null
        try {
            val byteLen = pcm.size * 2
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(SAMPLE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            track = AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(byteLen)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            if (track.state != AudioTrack.STATE_INITIALIZED) return
            track.setVolume(volume.coerceIn(0f, 1f))
            track.write(pcm, 0, pcm.size)
            track.play()
            val sleepMs = ((pcm.size * 1000L) / SAMPLE_RATE) + 45L
            Thread.sleep(sleepMs)
        } catch (_: Throwable) {
            // Best-effort fallback; never crash UI or audio playback
        } finally {
            try {
                track?.stop()
                track?.release()
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * Synthesizes a 16-bit mono PCM buffer for the requested Walkman mechanical foley event
     * or digital MGSV iDroid tactical sonar beep/chirp when [idroidMode] is true.
     * Exposed internally so unit tests can validate waveform generation and envelope bounds.
     */
    internal fun synthesizePcm(type: SfxType, idroidMode: Boolean = false): ShortArray {
        if (idroidMode) {
            return when (type) {
                SfxType.PLAY_ENGAGE -> buildIdroidChirpPcm(
                    f1 = 1180.0, f2 = 1760.0, durationMs = 68, secondOffsetMs = 24
                )
                SfxType.STOP_RELEASE -> buildIdroidChirpPcm(
                    f1 = 1520.0, f2 = 960.0, durationMs = 56, secondOffsetMs = 20
                )
                SfxType.SKIP_NEXT -> buildIdroidChirpPcm(
                    f1 = 1680.0, f2 = 2120.0, durationMs = 46, secondOffsetMs = 17
                )
                SfxType.SKIP_PREV -> buildIdroidChirpPcm(
                    f1 = 1980.0, f2 = 1480.0, durationMs = 46, secondOffsetMs = 17
                )
                SfxType.SWITCH_CLICK -> buildIdroidTickPcm()
            }
        }
        return when (type) {
            SfxType.PLAY_ENGAGE -> buildPlayEngagePcm()
            SfxType.STOP_RELEASE -> buildStopReleasePcm()
            SfxType.SKIP_NEXT -> buildSkipPcm(rising = true)
            SfxType.SKIP_PREV -> buildSkipPcm(rising = false)
            SfxType.SWITCH_CLICK -> buildSwitchClickPcm()
        }
    }

    /**
     * Crisp dual-tone digital holographic confirmation chirp inspired by MGSV iDroid UI.
     */
    private fun buildIdroidChirpPcm(
        f1: Double,
        f2: Double,
        durationMs: Int,
        secondOffsetMs: Int
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        val t2Start = secondOffsetMs / 1000f
        var phase1 = 0.0
        var phase2 = 0.0

        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            val env1 = (t / 0.0025f).coerceIn(0f, 1f) * exp(-t * 95f)
            phase1 += 2.0 * PI * f1 / SAMPLE_RATE
            val p1 = env1 * (0.48f * sin(phase1).toFloat() + 0.14f * sin(phase1 * 2.0).toFloat())

            val dt2 = t - t2Start
            val p2 = if (dt2 >= 0f) {
                val env2 = (dt2 / 0.0025f).coerceIn(0f, 1f) * exp(-dt2 * 78f)
                phase2 += 2.0 * PI * f2 / SAMPLE_RATE
                env2 * (0.58f * sin(phase2).toFloat() + 0.12f * sin(phase2 * 2.0).toFloat())
            } else 0f

            val tailFade = ((durationMs / 1000f - t) / 0.006f).coerceIn(0f, 1f)
            val sample = ((p1 + p2) * tailFade * 0.72f).coerceIn(-0.95f, 0.95f)
            out[i] = (sample * 32767f).roundToInt().toShort()
        }
        return out
    }

    /**
     * Ultra-short crisp tactical menu blip for iDroid tab/chip selection.
     */
    private fun buildIdroidTickPcm(): ShortArray {
        val durationMs = 24
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            val attack = (t / 0.0018f).coerceIn(0f, 1f)
            val decay = exp(-t * 175f)
            phase += 2.0 * PI * 2280.0 / SAMPLE_RATE
            val sample = attack * decay * (0.46f * sin(phase).toFloat() + 0.12f * sin(phase * 1.5).toFloat())
            out[i] = (sample.coerceIn(-0.9f, 0.9f) * 32767f).roundToInt().toShort()
        }
        return out
    }

    /**
     * Heavy cassette Play-key latch:
     * 0–10ms crisp steel micro-switch snap -> 9–48ms deep mechanical head-carriage THUNK -> 30–96ms analog capstan whir.
     */
    private fun buildPlayEngagePcm(): ShortArray {
        val durationMs = 96
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        var rng = 0x51A7F321
        var lpNoise = 0f
        var hpPrev = 0f
        var bodyPhase = 0.0
        var servoPhase = 0.0

        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            rng = rng * 1664525 + 1013904223
            val white = (((rng ushr 16) and 0x7FFF) / 16384f) - 1f
            lpNoise += 0.26f * (white - lpNoise)
            val bpNoise = white - hpPrev
            hpPrev += 0.34f * (white - hpPrev)

            // 1. Tactile metal leaf-switch contact snap (0..12ms)
            val snapEnv = if (t < 0.014f) exp(-t * 360f) else 0f
            val snap = snapEnv * (
                0.55f * sin(2.0 * PI * 2650.0 * t).toFloat() +
                    0.35f * sin(2.0 * PI * 1180.0 * t).toFloat() +
                    0.55f * bpNoise
                )

            // 2. Heavy cassette head-carriage latch CLUNK (starts at 9ms)
            val tClunk = t - 0.009f
            var clunk = 0f
            if (tClunk >= 0f) {
                val clunkEnv = exp(-tClunk * 76f) * (1f - exp(-tClunk * 1800f))
                val bodyFreq = 78.0 + 165.0 * exp(-tClunk * 88.0)
                bodyPhase += 2.0 * PI * bodyFreq / SAMPLE_RATE
                val chassisKnock = sin(2.0 * PI * 540.0 * tClunk).toFloat() * exp(-tClunk * 185f) * 0.44f
                val mechGrit = lpNoise * exp(-tClunk * 125f) * 0.48f
                clunk = clunkEnv * (0.92f * sin(bodyPhase).toFloat() + mechGrit) + chassisKnock
            }

            // 3. Subtle analog capstan motor spin-up whir (30..96ms)
            val tServo = t - 0.030f
            var servo = 0f
            if (tServo >= 0f) {
                val fadeIn = (tServo / 0.014f).coerceIn(0f, 1f)
                val fadeOut = ((durationMs / 1000f - t) / 0.026f).coerceIn(0f, 1f)
                val servoFreq = 260.0 + 170.0 * (tServo / 0.066).coerceIn(0.0, 1.0)
                servoPhase += 2.0 * PI * servoFreq / SAMPLE_RATE
                servo = fadeIn * fadeOut * (0.14f * sin(servoPhase).toFloat() + 0.08f * lpNoise)
            }

            val sample = (snap * 0.68f + clunk * 0.96f + servo).coerceIn(-0.98f, 0.98f)
            out[i] = (sample * 32767f).roundToInt().toShort()
        }
        return out
    }

    /**
     * Spring-loaded cassette Stop/Pause release:
     * 0–12ms crisp steel catch release -> 17–72ms spring-back ka-clack into the Walkman chassis.
     */
    private fun buildStopReleasePcm(): ShortArray {
        val durationMs = 72
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        var rng = 0x2B49C107
        var lpNoise = 0f
        var bodyPhase = 0.0

        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            rng = rng * 1664525 + 1013904223
            val white = (((rng ushr 16) and 0x7FFF) / 16384f) - 1f
            lpNoise += 0.28f * (white - lpNoise)

            // 1. Sharp metallic catch release "ka-" (0..14ms)
            val releaseEnv = exp(-t * 320f)
            val release = releaseEnv * (
                0.62f * sin(2.0 * PI * 3250.0 * t).toFloat() +
                    0.42f * sin(2.0 * PI * 1540.0 * t).toFloat() +
                    0.48f * white
                )

            // 2. Spring-loaded button recoil "-clack" (17..72ms)
            val tRecoil = t - 0.017f
            var recoil = 0f
            if (tRecoil >= 0f) {
                val env = exp(-tRecoil * 92f) * (1f - exp(-tRecoil * 2000f))
                val freq = 112.0 + 195.0 * exp(-tRecoil * 105.0)
                bodyPhase += 2.0 * PI * freq / SAMPLE_RATE
                val metallicPing = sin(2.0 * PI * 1960.0 * tRecoil).toFloat() * exp(-tRecoil * 230f) * 0.44f
                recoil = env * (0.86f * sin(bodyPhase).toFloat() + 0.42f * lpNoise) + metallicPing
            }

            val sample = (release * 0.66f + recoil * 0.94f).coerceIn(-0.98f, 0.98f)
            out[i] = (sample * 32767f).roundToInt().toShort()
        }
        return out
    }

    /**
     * Snappy double-ratchet solenoid transport tick for Next (rising) or Previous (falling).
     */
    private fun buildSkipPcm(rising: Boolean): ShortArray {
        val durationMs = 58
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        var rng = if (rising) 0x6C912A53 else 0x3A17E90F
        var lpNoise = 0f
        var sweepPhase = 0.0

        val fStart = if (rising) 1420.0 else 2580.0
        val fEnd = if (rising) 2680.0 else 1320.0
        val bodyStart = if (rising) 290.0 else 470.0
        val bodyEnd = if (rising) 490.0 else 240.0

        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            val progress = (t / (durationMs / 1000f)).coerceIn(0f, 1f)
            rng = rng * 1664525 + 1013904223
            val white = (((rng ushr 16) and 0x7FFF) / 16384f) - 1f
            lpNoise += 0.30f * (white - lpNoise)

            // First micro-detent tick at 0ms
            val tick1Env = exp(-t * 360f)
            val tick1 = tick1Env * (0.68f * sin(2.0 * PI * fStart * t).toFloat() + 0.44f * white)

            // Second transport advance click at 19ms
            val t2 = t - 0.019f
            val tick2 = if (t2 >= 0f) {
                val env2 = exp(-t2 * 290f)
                env2 * (0.76f * sin(2.0 * PI * fEnd * t2).toFloat() + 0.42f * lpNoise)
            } else 0f

            // Reel gear ratchet body sweep
            val bodyFreq = bodyStart + (bodyEnd - bodyStart) * progress
            sweepPhase += 2.0 * PI * bodyFreq / SAMPLE_RATE
            val sweepEnv = sin(progress * PI).toFloat() * exp(-t * 36f)
            val body = sweepEnv * 0.44f * sin(sweepPhase).toFloat()

            val sample = (tick1 * 0.62f + tick2 * 0.76f + body).coerceIn(-0.98f, 0.98f)
            out[i] = (sample * 32767f).roundToInt().toShort()
        }
        return out
    }

    /**
     * Crisp retro hardware toggle switch click (Shuffle, Repeat, Direct, Speed, EQ).
     */
    private fun buildSwitchClickPcm(): ShortArray {
        val durationMs = 36
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        var rng = 0x19E4B72D

        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            rng = rng * 1664525 + 1013904223
            val white = (((rng ushr 16) and 0x7FFF) / 16384f) - 1f

            val crispEnv = exp(-t * 420f)
            val bodyEnv = exp(-t * 195f)
            val s = crispEnv * (0.68f * sin(2.0 * PI * 2860.0 * t).toFloat() + 0.44f * white) +
                bodyEnv * 0.46f * sin(2.0 * PI * 580.0 * t).toFloat()
            out[i] = (s.coerceIn(-0.96f, 0.96f) * 32767f).roundToInt().toShort()
        }
        return out
    }

    private fun writeWavFile(target: File, pcm: ShortArray) {
        val dataBytes = pcm.size * 2
        val byteRate = SAMPLE_RATE * 2
        val baos = ByteArrayOutputStream(44 + dataBytes)

        fun writeStr(s: String) = baos.write(s.toByteArray(Charsets.US_ASCII))
        fun writeIntLE(v: Int) {
            baos.write(v and 0xFF)
            baos.write((v ushr 8) and 0xFF)
            baos.write((v ushr 16) and 0xFF)
            baos.write((v ushr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) {
            baos.write(v and 0xFF)
            baos.write((v ushr 8) and 0xFF)
        }

        writeStr("RIFF")
        writeIntLE(36 + dataBytes)
        writeStr("WAVE")
        writeStr("fmt ")
        writeIntLE(16)          // PCM subchunk size
        writeShortLE(1)         // PCM format
        writeShortLE(1)         // Mono
        writeIntLE(SAMPLE_RATE)
        writeIntLE(byteRate)
        writeShortLE(2)         // Block align
        writeShortLE(16)        // Bits per sample
        writeStr("data")
        writeIntLE(dataBytes)
        for (sample in pcm) {
            writeShortLE(sample.toInt())
        }

        FileOutputStream(target).use { fos ->
            fos.write(baos.toByteArray())
        }
    }
}
