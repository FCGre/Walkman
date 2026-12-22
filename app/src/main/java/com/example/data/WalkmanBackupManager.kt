package com.example.data

import androidx.media3.common.Player
import com.example.model.DspConfig
import com.example.model.NeoThemeMode
import com.example.model.ParametricBand
import com.example.model.TrackBookmark
import com.example.model.TrackTagOverride
import com.example.model.UserPlaylist
import com.example.ui.components.HapticStrength
import org.json.JSONArray
import org.json.JSONObject

data class WalkmanBackupPayload(
    val version: Int = 3,
    val dspConfig: DspConfig,
    val themeMode: NeoThemeMode,
    val appSettings: AppSettings,
    val favoriteIds: Set<String>,
    val playlists: List<UserPlaylist>,
    val bookmarks: List<TrackBookmark>,
    val tagOverrides: Map<String, TrackTagOverride>,
    val excludedFolders: Set<String>,
    val minTrackDurationSec: Int,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_ALL,
    val dspSlotA: DspConfig? = null,
    val dspSlotB: DspConfig? = null,
    val activeDspSlot: String? = null,
    val perTrackSpeedMap: Map<String, Float> = emptyMap(),
    val perTrackPresetMap: Map<String, String> = emptyMap(),
    val perAlbumPresetMap: Map<String, String> = emptyMap(),
    val lyricFontScale: Float = 1.0f,
    val lyricHighContrast: Boolean = false,
    val savedAbLoops: Map<String, Pair<Long, Long>> = emptyMap(),
    val sleepFadeCurveId: String = "log",
    val recentlyPlayedIds: List<String> = emptyList()
)

/**
 * Pure JSON backup/restore codec for Walkman settings, EQ/DSP presets, playlists,
 * favorites, bookmarks, tag overrides, and library folder filters (uses Android org.json,
 * adding 0 extra dependencies to the APK).
 */
object WalkmanBackupManager {

    private const val BACKUP_FORMAT_VERSION = 4

    fun serialize(payload: WalkmanBackupPayload): String {
        val root = JSONObject()
        root.put("app", "Walkman")
        root.put("formatVersion", BACKUP_FORMAT_VERSION)
        root.put("exportedAtEpochMs", System.currentTimeMillis())
        root.put("themeMode", payload.themeMode.id)
        root.put("minTrackDurationSec", payload.minTrackDurationSec)
        root.put("shuffleEnabled", payload.shuffleEnabled)
        root.put("repeatMode", payload.repeatMode)

        root.put("dsp", JSONObject().apply {
            val d = payload.dspConfig
            put("pureDirectBypass", d.pureDirectBypass)
            put("eqEnabled", d.eqEnabled)
            put("eqPresetId", d.eqPresetId)
            put("bandGainsDb", JSONArray(d.bandGainsDb.map { it.toDouble() }))
            put("preampDb", d.preampDb.toDouble())
            put("stereoWidth", d.stereoWidth.toDouble())
            put("tapeWarmth", d.tapeWarmth.toDouble())
            put("crossfeedAmount", d.crossfeedAmount.toDouble())
            put("softClipLimiter", d.softClipLimiter)
            put("replayGainEnabled", d.replayGainEnabled)
            put("replayGainTargetDb", d.replayGainTargetDb.toDouble())
            put("autoDeviceProfiles", d.autoDeviceProfiles)
            put("playbackSpeed", d.playbackSpeed.toDouble())
            put("playbackPitch", d.playbackPitch.toDouble())
            put("channelBalance", d.channelBalance.toDouble())
            put("monoDownmix", d.monoDownmix)
            put("crossfadeSeconds", d.crossfadeSeconds)
            put("skipSilenceEnabled", d.skipSilenceEnabled)
            put("fineVolumeGain", d.fineVolumeGain.toDouble())
            put("parametricEnabled", d.parametricEnabled)
            put("autoEqProfileId", d.autoEqProfileId)
            put("nightModeDrc", d.nightModeDrc)
            put("replayGainMode", d.replayGainMode.id)
            put("loudnessContourEnabled", d.loudnessContourEnabled)
            put("deEsserAmount", d.deEsserAmount.toDouble())
            put("subSonicFilterEnabled", d.subSonicFilterEnabled)
            put("bassMonoEnabled", d.bassMonoEnabled)
            put("midSideBalance", d.midSideBalance.toDouble())
            put("parametricBands", JSONArray().apply {
                d.parametricBands.forEach { b ->
                    put(JSONObject().apply {
                        put("freqHz", b.freqHz.toDouble())
                        put("gainDb", b.gainDb.toDouble())
                        put("q", b.q.toDouble())
                        put("enabled", b.enabled)
                    })
                }
            })
        })

        root.put("settings", JSONObject().apply {
            val s = payload.appSettings
            put("hapticStrength", s.hapticStrength.id)
            put("crtScanlinesEnabled", s.crtScanlinesEnabled)
            put("keepScreenOn", s.keepScreenOn)
            put("pauseOnHeadsetDisconnect", s.pauseOnHeadsetDisconnect)
            put("autoResumeOnHeadsetConnect", s.autoResumeOnHeadsetConnect)
            put("resumeLastPosition", s.resumeLastPosition)
            put("hardwareOffloadEnabled", s.hardwareOffloadEnabled)
            put("lossyHeadroomGuard", s.lossyHeadroomGuard)
            put("visualizerPeakHold", s.visualizerPeakHold)
            put("visualizerSensitivity", s.visualizerSensitivity.toDouble())
            put("hideShortClips", s.hideShortClips)
            put("seekStepSeconds", s.seekStepSeconds)
            put("mechanicalSfxEnabled", s.mechanicalSfxEnabled)
            put("floatOutputEnabled", s.floatOutputEnabled)
            put("usbDacDirectRateEnabled", s.usbDacDirectRateEnabled)
            put("dolbyAtmosEnabled", s.dolbyAtmosEnabled)
            put("oledPureBlack", s.oledPureBlack)
            put("deckCassetteView", s.deckCassetteView)
            put("volumeLongPressSkip", s.volumeLongPressSkip)
        })

        root.put("favoriteIds", JSONArray(payload.favoriteIds.toList()))
        root.put("excludedFolders", JSONArray(payload.excludedFolders.toList()))

        root.put("playlists", JSONArray().apply {
            payload.playlists.forEach { pl ->
                put(JSONObject().apply {
                    put("id", pl.id)
                    put("name", pl.name)
                    put("trackIds", JSONArray(pl.trackIds))
                })
            }
        })

        root.put("bookmarks", JSONArray().apply {
            payload.bookmarks.forEach { bm ->
                put(JSONObject().apply {
                    put("id", bm.id)
                    put("trackId", bm.trackId)
                    put("positionMs", bm.positionMs)
                    put("label", bm.label)
                })
            }
        })

        root.put("tagOverrides", JSONArray().apply {
            payload.tagOverrides.values.forEach { ov ->
                put(JSONObject().apply {
                    put("trackId", ov.trackId)
                    put("title", ov.title)
                    put("artist", ov.artist)
                    put("album", ov.album)
                    if (ov.customArtworkUri != null) put("customArtworkUri", ov.customArtworkUri)
                    put("albumArtist", ov.albumArtist)
                    put("genre", ov.genre)
                    put("year", ov.year)
                    put("trackNumber", ov.trackNumber)
                    put("composer", ov.composer)
                    put("comment", ov.comment)
                })
            }
        })

        if (payload.dspSlotA != null) {
            root.put("dspSlotA", JSONObject(KuroDeckPreferences.serializeDspSlot(payload.dspSlotA)))
        }
        if (payload.dspSlotB != null) {
            root.put("dspSlotB", JSONObject(KuroDeckPreferences.serializeDspSlot(payload.dspSlotB)))
        }
        if (payload.activeDspSlot != null) {
            root.put("activeDspSlot", payload.activeDspSlot)
        }
        root.put("perTrackSpeedMap", JSONObject(KuroDeckPreferences.serializeSpeedMap(payload.perTrackSpeedMap)))
        root.put("perTrackPresetMap", JSONObject(KuroDeckPreferences.serializeStringMap(payload.perTrackPresetMap)))
        root.put("perAlbumPresetMap", JSONObject(KuroDeckPreferences.serializeStringMap(payload.perAlbumPresetMap)))
        root.put("lyricFontScale", payload.lyricFontScale.coerceIn(0.85f, 1.45f).toDouble())
        root.put("lyricHighContrast", payload.lyricHighContrast)
        root.put("savedAbLoops", JSONObject(KuroDeckPreferences.serializeAbLoops(payload.savedAbLoops)))
        root.put("sleepFadeCurveId", payload.sleepFadeCurveId)
        root.put("recentlyPlayedIds", JSONArray(payload.recentlyPlayedIds.take(25)))

        return root.toString(2)
    }

    fun deserialize(rawJson: String): WalkmanBackupPayload? = runCatching {
        val root = JSONObject(rawJson)
        if (root.optString("app") != "Walkman") return@runCatching null

        val themeMode = NeoThemeMode.fromId(root.optString("themeMode", NeoThemeMode.REPLACED_EMBER.id))
        val minDurationSec = root.optInt("minTrackDurationSec", 0).coerceIn(0, 300)
        val shuffleEnabled = root.optBoolean("shuffleEnabled", false)
        val rawRepeat = root.optInt("repeatMode", Player.REPEAT_MODE_ALL)
        val repeatMode = if (rawRepeat == Player.REPEAT_MODE_OFF || rawRepeat == Player.REPEAT_MODE_ONE || rawRepeat == Player.REPEAT_MODE_ALL) {
            rawRepeat
        } else {
            Player.REPEAT_MODE_ALL
        }

        val dspObj = root.optJSONObject("dsp") ?: JSONObject()
        val bandsArr = dspObj.optJSONArray("bandGainsDb")
        val bands = if (bandsArr != null && bandsArr.length() == 10) {
            List(10) { i -> bandsArr.optDouble(i, 0.0).toFloat().coerceIn(-12f, 12f) }
        } else {
            DspConfig.FLAT_BANDS
        }
        val paraArr = dspObj.optJSONArray("parametricBands")
        val paraBands = if (paraArr != null && paraArr.length() == 5) {
            List(5) { i ->
                val b = paraArr.optJSONObject(i)
                ParametricBand(
                    freqHz = (b?.optDouble("freqHz", 1000.0) ?: 1000.0).toFloat().coerceIn(20f, 20000f),
                    gainDb = (b?.optDouble("gainDb", 0.0) ?: 0.0).toFloat().coerceIn(-12f, 12f),
                    q = (b?.optDouble("q", 1.41) ?: 1.41).toFloat().coerceIn(0.3f, 8.0f),
                    enabled = b?.optBoolean("enabled", true) ?: true
                )
            }
        } else {
            DspConfig.DEFAULT_PARAMETRIC_BANDS
        }

        val speed = dspObj.optDouble("playbackSpeed", 1.0).toFloat().coerceIn(0.25f, 2.5f)
        val pitch = dspObj.optDouble("playbackPitch", 1.0).toFloat().coerceIn(0.5f, 2.0f)
        val dspConfig = DspConfig(
            pureDirectBypass = dspObj.optBoolean("pureDirectBypass", false),
            eqEnabled = dspObj.optBoolean("eqEnabled", true),
            eqPresetId = dspObj.optString("eqPresetId", "flat"),
            bandGainsDb = bands,
            preampDb = dspObj.optDouble("preampDb", 0.0).toFloat().coerceIn(-12f, 12f),
            stereoWidth = dspObj.optDouble("stereoWidth", 1.0).toFloat().coerceIn(0f, 2f),
            tapeWarmth = dspObj.optDouble("tapeWarmth", 0.0).toFloat().coerceIn(0f, 1f),
            crossfeedAmount = dspObj.optDouble("crossfeedAmount", 0.0).toFloat().coerceIn(0f, 1f),
            softClipLimiter = dspObj.optBoolean("softClipLimiter", true),
            replayGainEnabled = dspObj.optBoolean("replayGainEnabled", false),
            replayGainTargetDb = dspObj.optDouble("replayGainTargetDb", -14.0).toFloat(),
            autoDeviceProfiles = dspObj.optBoolean("autoDeviceProfiles", true),
            playbackSpeed = speed,
            playbackPitch = pitch,
            chronosActive = kotlin.math.abs(speed - 1.0f) > 0.01f || kotlin.math.abs(pitch - 1.0f) > 0.01f,
            channelBalance = dspObj.optDouble("channelBalance", 0.0).toFloat().coerceIn(-1f, 1f),
            monoDownmix = dspObj.optBoolean("monoDownmix", false),
            crossfadeSeconds = dspObj.optInt("crossfadeSeconds", 0).coerceIn(0, 10),
            skipSilenceEnabled = dspObj.optBoolean("skipSilenceEnabled", false),
            fineVolumeGain = dspObj.optDouble("fineVolumeGain", 1.0).toFloat().coerceIn(0.05f, 1f),
            parametricEnabled = dspObj.optBoolean("parametricEnabled", false),
            autoEqProfileId = dspObj.optString("autoEqProfileId", "none"),
            parametricBands = paraBands,
            nightModeDrc = dspObj.optBoolean("nightModeDrc", false),
            replayGainMode = com.example.model.ReplayGainMode.fromId(dspObj.optString("replayGainMode", "auto")),
            loudnessContourEnabled = dspObj.optBoolean("loudnessContourEnabled", false),
            deEsserAmount = dspObj.optDouble("deEsserAmount", 0.0).toFloat().coerceIn(0f, 1f),
            subSonicFilterEnabled = dspObj.optBoolean("subSonicFilterEnabled", false),
            bassMonoEnabled = dspObj.optBoolean("bassMonoEnabled", false),
            midSideBalance = dspObj.optDouble("midSideBalance", 0.0).toFloat().coerceIn(-1f, 1f)
        )

        val setObj = root.optJSONObject("settings") ?: JSONObject()
        val appSettings = AppSettings(
            hapticStrength = HapticStrength.fromId(setObj.optString("hapticStrength", HapticStrength.MEDIUM.id)),
            crtScanlinesEnabled = setObj.optBoolean("crtScanlinesEnabled", true),
            keepScreenOn = setObj.optBoolean("keepScreenOn", false),
            pauseOnHeadsetDisconnect = setObj.optBoolean("pauseOnHeadsetDisconnect", true),
            autoResumeOnHeadsetConnect = setObj.optBoolean("autoResumeOnHeadsetConnect", false),
            resumeLastPosition = setObj.optBoolean("resumeLastPosition", true),
            hardwareOffloadEnabled = setObj.optBoolean("hardwareOffloadEnabled", true),
            lossyHeadroomGuard = setObj.optBoolean("lossyHeadroomGuard", true),
            visualizerPeakHold = setObj.optBoolean("visualizerPeakHold", true),
            visualizerSensitivity = setObj.optDouble("visualizerSensitivity", 1.0).toFloat().coerceIn(0.6f, 1.5f),
            hideShortClips = setObj.optBoolean("hideShortClips", false),
            seekStepSeconds = setObj.optInt("seekStepSeconds", 10).coerceIn(5, 60),
            mechanicalSfxEnabled = setObj.optBoolean("mechanicalSfxEnabled", true),
            floatOutputEnabled = setObj.optBoolean("floatOutputEnabled", false),
            usbDacDirectRateEnabled = setObj.optBoolean("usbDacDirectRateEnabled", true),
            dolbyAtmosEnabled = setObj.optBoolean("dolbyAtmosEnabled", true),
            oledPureBlack = setObj.optBoolean("oledPureBlack", false),
            deckCassetteView = setObj.optBoolean("deckCassetteView", false),
            volumeLongPressSkip = setObj.optBoolean("volumeLongPressSkip", false)
        )

        val favSet = readStringSet(root.optJSONArray("favoriteIds"))
        val excludedFolders = readStringSet(root.optJSONArray("excludedFolders"))

        val playlists = buildList {
            val arr = root.optJSONArray("playlists") ?: return@buildList
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { continue }
                val name = obj.optString("name").ifBlank { continue }
                val ids = readStringList(obj.optJSONArray("trackIds"))
                add(UserPlaylist(id = id, name = name, trackIds = ids))
            }
        }

        val bookmarks = buildList {
            val arr = root.optJSONArray("bookmarks") ?: return@buildList
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { continue }
                val trackId = obj.optString("trackId").ifBlank { continue }
                val pos = obj.optLong("positionMs", 0L).coerceAtLeast(0L)
                val label = obj.optString("label", "MARK")
                add(TrackBookmark(id = id, trackId = trackId, positionMs = pos, label = label))
            }
        }

        val tagOverrides = LinkedHashMap<String, TrackTagOverride>()
        root.optJSONArray("tagOverrides")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val trackId = obj.optString("trackId").ifBlank { continue }
                val art = if (obj.has("customArtworkUri") && !obj.isNull("customArtworkUri")) {
                    obj.optString("customArtworkUri").ifBlank { null }
                } else null
                tagOverrides[trackId] = TrackTagOverride(
                    trackId = trackId,
                    title = obj.optString("title", ""),
                    artist = obj.optString("artist", ""),
                    album = obj.optString("album", ""),
                    customArtworkUri = art,
                    albumArtist = obj.optString("albumArtist", ""),
                    genre = obj.optString("genre", ""),
                    year = obj.optString("year", ""),
                    trackNumber = obj.optString("trackNumber", ""),
                    composer = obj.optString("composer", ""),
                    comment = obj.optString("comment", "")
                )
            }
        }

        val slotA = root.optJSONObject("dspSlotA")?.let { KuroDeckPreferences.deserializeDspSlot(it.toString()) }
        val slotB = root.optJSONObject("dspSlotB")?.let { KuroDeckPreferences.deserializeDspSlot(it.toString()) }
        val activeSlot = root.optString("activeDspSlot", "").takeIf { it == "A" || it == "B" }
        val speedMap = root.optJSONObject("perTrackSpeedMap")?.let { KuroDeckPreferences.deserializeSpeedMap(it.toString()) }.orEmpty()
        val presetMap = root.optJSONObject("perTrackPresetMap")?.let { KuroDeckPreferences.deserializeStringMap(it.toString()) }.orEmpty()
        val albumPresetMap = root.optJSONObject("perAlbumPresetMap")?.let { KuroDeckPreferences.deserializeStringMap(it.toString()) }.orEmpty()
        val fontScale = root.optDouble("lyricFontScale", 1.0).toFloat().coerceIn(0.85f, 1.45f)
        val highContrast = root.optBoolean("lyricHighContrast", false)
        val abLoops = root.optJSONObject("savedAbLoops")?.let { KuroDeckPreferences.deserializeAbLoops(it.toString()) }.orEmpty()
        val sleepCurve = root.optString("sleepFadeCurveId", "log").ifBlank { "log" }
        val recentIds = readStringList(root.optJSONArray("recentlyPlayedIds")).take(25)

        WalkmanBackupPayload(
            version = root.optInt("formatVersion", BACKUP_FORMAT_VERSION),
            dspConfig = dspConfig,
            themeMode = themeMode,
            appSettings = appSettings,
            favoriteIds = favSet,
            playlists = playlists,
            bookmarks = bookmarks,
            tagOverrides = tagOverrides,
            excludedFolders = excludedFolders,
            minTrackDurationSec = minDurationSec,
            shuffleEnabled = shuffleEnabled,
            repeatMode = repeatMode,
            dspSlotA = slotA,
            dspSlotB = slotB,
            activeDspSlot = activeSlot,
            perTrackSpeedMap = speedMap,
            perTrackPresetMap = presetMap,
            perAlbumPresetMap = albumPresetMap,
            lyricFontScale = fontScale,
            lyricHighContrast = highContrast,
            savedAbLoops = abLoops,
            sleepFadeCurveId = sleepCurve,
            recentlyPlayedIds = recentIds
        )
    }.getOrNull()

    private fun readStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val v = arr.optString(i, "").trim()
                if (v.isNotEmpty()) add(v)
            }
        }
    }

    private fun readStringSet(arr: JSONArray?): Set<String> = readStringList(arr).toSet()
}
