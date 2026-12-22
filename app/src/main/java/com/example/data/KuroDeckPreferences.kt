package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AudioOutputRoute
import com.example.model.DspConfig
import com.example.model.NeoThemeMode
import com.example.model.ParametricBand
import com.example.model.TrackBookmark
import com.example.model.TrackPlayStat
import com.example.model.TrackTagOverride
import com.example.model.UserPlaylist
import com.example.ui.components.HapticStrength
import com.example.util.PerformanceMode
import com.example.util.WalkmanDiagnostics
import androidx.media3.common.Player
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

data class AppSettings(
    val hapticStrength: HapticStrength = HapticStrength.MEDIUM,
    val crtScanlinesEnabled: Boolean = true,
    val keepScreenOn: Boolean = false,
    val pauseOnHeadsetDisconnect: Boolean = true,
    val autoResumeOnHeadsetConnect: Boolean = false,
    val resumeLastPosition: Boolean = true,
    val hardwareOffloadEnabled: Boolean = true,
    val lossyHeadroomGuard: Boolean = true,
    val visualizerPeakHold: Boolean = true,
    val visualizerSensitivity: Float = 1.0f,
    val hideShortClips: Boolean = false,
    val seekStepSeconds: Int = 10,
    val mechanicalSfxEnabled: Boolean = true,
    val floatOutputEnabled: Boolean = false,
    val usbDacDirectRateEnabled: Boolean = true,
    val dolbyAtmosEnabled: Boolean = true,
    val oledPureBlack: Boolean = false,
    val deckCassetteView: Boolean = false,
    val volumeLongPressSkip: Boolean = false
)

private val Context.kuroDeckDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "kurodeck_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { err ->
        WalkmanDiagnostics.log("PREFS", "Recovered corrupted DataStore: ${err.message}")
        emptyPreferences()
    }
)

class KuroDeckPreferences(context: Context) {

    private val appContext = context.applicationContext
    private val dataStore: DataStore<Preferences>
        get() = appContext.kuroDeckDataStore

    private val safeDataFlow: Flow<Preferences> = dataStore.data.catch { err ->
        if (err is IOException) {
            WalkmanDiagnostics.log("PREFS", "DataStore read error: ${err.message}")
            emit(emptyPreferences())
        } else {
            throw err
        }
    }

    private suspend fun safeFirstPrefs(): Preferences =
        try {
            safeDataFlow.first()
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: Throwable) {
            emptyPreferences()
        }

    private suspend fun safeEdit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        try {
            dataStore.edit(block)
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (err: Throwable) {
            WalkmanDiagnostics.log("PREFS", "DataStore write failed: ${err.message}")
        }
    }

    private object Keys {
        val PURE_DIRECT = booleanPreferencesKey("dsp_pure_direct")
        val EQ_ENABLED = booleanPreferencesKey("dsp_eq_enabled")
        val EQ_PRESET_ID = stringPreferencesKey("dsp_eq_preset_id")
        val EQ_BANDS_CSV = stringPreferencesKey("dsp_eq_bands_csv")
        val PREAMP_DB = floatPreferencesKey("dsp_preamp_db")
        val STEREO_WIDTH = floatPreferencesKey("dsp_stereo_width")
        val TAPE_WARMTH = floatPreferencesKey("dsp_tape_warmth")
        val SUB_BASS_EXCITER = floatPreferencesKey("dsp_sub_bass_exciter")
        val SIDE_HIGH_SHELF_DB = floatPreferencesKey("dsp_side_high_shelf_db")
        val CROSSFEED = floatPreferencesKey("dsp_crossfeed")
        val SOFT_LIMITER = booleanPreferencesKey("dsp_soft_limiter")
        val REPLAY_GAIN_ENABLED = booleanPreferencesKey("dsp_replay_gain_enabled")
        val REPLAY_GAIN_TARGET_DB = floatPreferencesKey("dsp_replay_gain_target_db")
        val REPLAY_GAIN_MODE = stringPreferencesKey("dsp_replay_gain_mode")
        val LOUDNESS_CONTOUR_ENABLED = booleanPreferencesKey("dsp_loudness_contour_enabled")
        val DE_ESSER_AMOUNT = floatPreferencesKey("dsp_de_esser_amount")
        val AUTO_DEVICE_PROFILES = booleanPreferencesKey("dsp_auto_device_profiles")
        val CHANNEL_BALANCE = floatPreferencesKey("dsp_channel_balance")
        val MONO_DOWNMIX = booleanPreferencesKey("dsp_mono_downmix")
        val CROSSFADE_SEC = intPreferencesKey("dsp_crossfade_sec")
        val SKIP_SILENCE = booleanPreferencesKey("dsp_skip_silence")
        val FINE_VOLUME = floatPreferencesKey("dsp_fine_volume")
        val PARAMETRIC_ENABLED = booleanPreferencesKey("dsp_parametric_enabled")
        val AUTO_EQ_PROFILE_ID = stringPreferencesKey("dsp_auto_eq_profile_id")
        val PARAMETRIC_BANDS_RAW = stringPreferencesKey("dsp_parametric_bands_raw")
        val PLAYBACK_SPEED = floatPreferencesKey("dsp_playback_speed")
        val PLAYBACK_PITCH = floatPreferencesKey("dsp_playback_pitch")
        val HAPTICS_ENABLED = booleanPreferencesKey("ui_haptics_enabled")
        val HAPTIC_STRENGTH = stringPreferencesKey("ui_haptic_strength")
        val CRT_SCANLINES_ENABLED = booleanPreferencesKey("ui_crt_scanlines_enabled")
        val KEEP_SCREEN_ON = booleanPreferencesKey("ui_keep_screen_on")
        val PAUSE_ON_DISCONNECT = booleanPreferencesKey("pb_pause_on_disconnect")
        val AUTO_RESUME_HEADSET = booleanPreferencesKey("pb_auto_resume_headset")
        val RESUME_LAST_POSITION = booleanPreferencesKey("pb_resume_last_position")
        val HARDWARE_OFFLOAD_ENABLED = booleanPreferencesKey("aud_hardware_offload")
        val LOSSY_HEADROOM_GUARD = booleanPreferencesKey("aud_lossy_headroom_guard")
        val FLOAT_OUTPUT_ENABLED = booleanPreferencesKey("aud_float_output")
        val USB_DAC_DIRECT_RATE = booleanPreferencesKey("aud_usb_dac_direct_rate")
        val DOLBY_ATMOS_ENABLED = booleanPreferencesKey("aud_dolby_atmos_enabled")
        val OLED_PURE_BLACK = booleanPreferencesKey("ui_oled_pure_black")
        val DECK_CASSETTE_VIEW = booleanPreferencesKey("ui_deck_cassette_view")
        val VOLUME_LONG_PRESS_SKIP = booleanPreferencesKey("pb_volume_long_press_skip")
        val NIGHT_MODE_DRC = booleanPreferencesKey("dsp_night_mode_drc")
        val CUSTOM_EQ_PRESETS = stringSetPreferencesKey("dsp_custom_eq_presets_v1")
        val VISUALIZER_PEAK_HOLD = booleanPreferencesKey("viz_peak_hold")
        val VISUALIZER_SENSITIVITY = floatPreferencesKey("viz_sensitivity")
        val HIDE_SHORT_CLIPS = booleanPreferencesKey("lib_hide_short_clips")
        val SEEK_STEP_SECONDS = intPreferencesKey("pb_seek_step_sec")
        val SHUFFLE_ENABLED = booleanPreferencesKey("pb_shuffle_enabled")
        val REPEAT_MODE = intPreferencesKey("pb_repeat_mode")
        val MECHANICAL_SFX_ENABLED = booleanPreferencesKey("aud_mechanical_sfx_enabled")
        val PERFORMANCE_MODE = stringPreferencesKey("hw_performance_mode")
        val THEME_MODE_ID = stringPreferencesKey("neo_theme_mode_id")
        val IMPORTED_URIS = stringSetPreferencesKey("imported_audio_uris")
        val FAVORITE_IDS = stringSetPreferencesKey("favorite_track_ids")
        val USER_PLAYLISTS = stringSetPreferencesKey("user_playlists_v1")
        val BOOKMARKS = stringSetPreferencesKey("track_bookmarks_v1")
        val TAG_OVERRIDES = stringSetPreferencesKey("track_tag_overrides_v1")
        val PLAY_STATS = stringSetPreferencesKey("track_play_stats_v1")
        val LAST_TRACK_ID = stringPreferencesKey("last_played_track_id")
        val LAST_POSITION_MS = longPreferencesKey("last_played_position_ms")
        val EXCLUDED_FOLDERS = stringSetPreferencesKey("lib_excluded_folders_v1")
        val MIN_TRACK_DURATION_SEC = intPreferencesKey("lib_min_track_duration_sec")
        val ROOM_MIGRATION_DONE = booleanPreferencesKey("db_room_migration_v1_done")
        val PERSIAN_FONT_STYLE = stringPreferencesKey("ui_persian_font_style")
        val DSP_SLOT_A = stringPreferencesKey("dsp_slot_a_json")
        val DSP_SLOT_B = stringPreferencesKey("dsp_slot_b_json")
        val ACTIVE_DSP_SLOT = stringPreferencesKey("dsp_active_slot_id")
        val LYRIC_FONT_SCALE = floatPreferencesKey("ui_lyric_font_scale")
        val LYRIC_HIGH_CONTRAST = booleanPreferencesKey("ui_lyric_high_contrast")
        val PER_TRACK_SPEED_MAP = stringPreferencesKey("pb_per_track_speed_map_json")
        val PER_TRACK_PRESET_MAP = stringPreferencesKey("dsp_per_track_preset_map_json")
        val SAVED_AB_LOOPS = stringPreferencesKey("pb_saved_ab_loops_json")
        val SUB_SONIC_FILTER = booleanPreferencesKey("dsp_sub_sonic_filter")
        val BASS_MONO = booleanPreferencesKey("dsp_bass_mono")
        val MID_SIDE_BALANCE = floatPreferencesKey("dsp_mid_side_balance")
        val PER_ALBUM_PRESET_MAP = stringPreferencesKey("dsp_per_album_preset_map_json")
        val RECENTLY_PLAYED_IDS = stringPreferencesKey("pb_recently_played_ids_json")
        val SLEEP_FADE_CURVE = stringPreferencesKey("pb_sleep_fade_curve")

        fun deviceProfileKey(route: AudioOutputRoute) =
            stringPreferencesKey("device_profile_${route.id}")

        fun customLyricsKey(trackId: String) =
            stringPreferencesKey("track_lyrics_${trackId.hashCode()}")

        fun lyricsOffsetKey(trackId: String) =
            longPreferencesKey("track_lyrics_offset_${trackId.hashCode()}")
    }

    val dspConfigFlow: Flow<DspConfig> = safeDataFlow.map { prefs ->
        val bands = prefs[Keys.EQ_BANDS_CSV]
            ?.split(",")
            ?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 10 }
            ?: DspConfig.FLAT_BANDS

        val parametricBands = prefs[Keys.PARAMETRIC_BANDS_RAW]
            ?.let { deserializeParametricBands(it) }
            ?.takeIf { it.size == 5 }
            ?: DspConfig.DEFAULT_PARAMETRIC_BANDS

        val savedSpeed = (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.25f, 2.5f)
        val savedPitch = (prefs[Keys.PLAYBACK_PITCH] ?: 1.0f).coerceIn(0.5f, 2.0f)

        DspConfig(
            pureDirectBypass = prefs[Keys.PURE_DIRECT] ?: false,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: true,
            eqPresetId = prefs[Keys.EQ_PRESET_ID] ?: "flat",
            bandGainsDb = bands,
            preampDb = prefs[Keys.PREAMP_DB] ?: 0f,
            stereoWidth = prefs[Keys.STEREO_WIDTH] ?: 1.0f,
            tapeWarmth = prefs[Keys.TAPE_WARMTH] ?: 0.0f,
            subBassExciter = (prefs[Keys.SUB_BASS_EXCITER] ?: 0.0f).coerceIn(0f, 1f),
            sideHighShelfDb = (prefs[Keys.SIDE_HIGH_SHELF_DB] ?: 0.0f).coerceIn(0f, 6f),
            crossfeedAmount = prefs[Keys.CROSSFEED] ?: 0.0f,
            softClipLimiter = prefs[Keys.SOFT_LIMITER] ?: true,
            replayGainEnabled = prefs[Keys.REPLAY_GAIN_ENABLED] ?: false,
            replayGainTargetDb = prefs[Keys.REPLAY_GAIN_TARGET_DB] ?: -14.0f,
            autoDeviceProfiles = prefs[Keys.AUTO_DEVICE_PROFILES] ?: true,
            playbackSpeed = savedSpeed,
            playbackPitch = savedPitch,
            chronosActive = kotlin.math.abs(savedSpeed - 1.0f) > 0.01f || kotlin.math.abs(savedPitch - 1.0f) > 0.01f,
            channelBalance = prefs[Keys.CHANNEL_BALANCE] ?: 0f,
            monoDownmix = prefs[Keys.MONO_DOWNMIX] ?: false,
            crossfadeSeconds = prefs[Keys.CROSSFADE_SEC] ?: 0,
            skipSilenceEnabled = prefs[Keys.SKIP_SILENCE] ?: false,
            fineVolumeGain = prefs[Keys.FINE_VOLUME] ?: 1.0f,
            parametricEnabled = prefs[Keys.PARAMETRIC_ENABLED] ?: false,
            autoEqProfileId = prefs[Keys.AUTO_EQ_PROFILE_ID] ?: "none",
            parametricBands = parametricBands,
            nightModeDrc = prefs[Keys.NIGHT_MODE_DRC] ?: false,
            replayGainMode = com.example.model.ReplayGainMode.fromId(prefs[Keys.REPLAY_GAIN_MODE]),
            loudnessContourEnabled = prefs[Keys.LOUDNESS_CONTOUR_ENABLED] ?: false,
            deEsserAmount = (prefs[Keys.DE_ESSER_AMOUNT] ?: 0.0f).coerceIn(0f, 1f),
            subSonicFilterEnabled = prefs[Keys.SUB_SONIC_FILTER] ?: false,
            bassMonoEnabled = prefs[Keys.BASS_MONO] ?: false,
            midSideBalance = (prefs[Keys.MID_SIDE_BALANCE] ?: 0.0f).coerceIn(-1f, 1f)
        )
    }

    val hapticsEnabledFlow: Flow<Boolean> = safeDataFlow.map { prefs ->
        prefs[Keys.HAPTICS_ENABLED] ?: true
    }

    val appSettingsFlow: Flow<AppSettings> = safeDataFlow.map { prefs ->
        val legacyHapticsOn = prefs[Keys.HAPTICS_ENABLED] ?: true
        val savedStrength = prefs[Keys.HAPTIC_STRENGTH]?.let { HapticStrength.fromId(it) }
            ?: if (legacyHapticsOn) HapticStrength.MEDIUM else HapticStrength.OFF
        AppSettings(
            hapticStrength = savedStrength,
            crtScanlinesEnabled = prefs[Keys.CRT_SCANLINES_ENABLED] ?: true,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: false,
            pauseOnHeadsetDisconnect = prefs[Keys.PAUSE_ON_DISCONNECT] ?: true,
            autoResumeOnHeadsetConnect = prefs[Keys.AUTO_RESUME_HEADSET] ?: false,
            resumeLastPosition = prefs[Keys.RESUME_LAST_POSITION] ?: true,
            hardwareOffloadEnabled = prefs[Keys.HARDWARE_OFFLOAD_ENABLED] ?: true,
            lossyHeadroomGuard = prefs[Keys.LOSSY_HEADROOM_GUARD] ?: true,
            visualizerPeakHold = prefs[Keys.VISUALIZER_PEAK_HOLD] ?: true,
            visualizerSensitivity = (prefs[Keys.VISUALIZER_SENSITIVITY] ?: 1.0f).coerceIn(0.6f, 1.5f),
            hideShortClips = prefs[Keys.HIDE_SHORT_CLIPS] ?: false,
            seekStepSeconds = (prefs[Keys.SEEK_STEP_SECONDS] ?: 10).coerceIn(5, 30),
            mechanicalSfxEnabled = prefs[Keys.MECHANICAL_SFX_ENABLED] ?: true,
            floatOutputEnabled = prefs[Keys.FLOAT_OUTPUT_ENABLED] ?: false,
            usbDacDirectRateEnabled = prefs[Keys.USB_DAC_DIRECT_RATE] ?: true,
            dolbyAtmosEnabled = prefs[Keys.DOLBY_ATMOS_ENABLED] ?: true,
            oledPureBlack = prefs[Keys.OLED_PURE_BLACK] ?: false,
            deckCassetteView = prefs[Keys.DECK_CASSETTE_VIEW] ?: false,
            volumeLongPressSkip = prefs[Keys.VOLUME_LONG_PRESS_SKIP] ?: false
        )
    }

    val customEqPresetsFlow: Flow<List<com.example.model.EqPreset>> = safeDataFlow.map { prefs ->
        val rawSet = prefs[Keys.CUSTOM_EQ_PRESETS] ?: emptySet()
        rawSet.mapNotNull { deserializeCustomEqPreset(it) }.sortedBy { it.name.lowercase() }
    }

    val shuffleEnabledFlow: Flow<Boolean> = safeDataFlow.map { prefs ->
        prefs[Keys.SHUFFLE_ENABLED] ?: false
    }

    val repeatModeFlow: Flow<Int> = safeDataFlow.map { prefs ->
        val saved = prefs[Keys.REPEAT_MODE] ?: Player.REPEAT_MODE_ALL
        if (saved == Player.REPEAT_MODE_OFF || saved == Player.REPEAT_MODE_ONE || saved == Player.REPEAT_MODE_ALL) {
            saved
        } else {
            Player.REPEAT_MODE_ALL
        }
    }

    val performanceModeFlow: Flow<PerformanceMode> = safeDataFlow.map { prefs ->
        PerformanceMode.fromId(prefs[Keys.PERFORMANCE_MODE])
    }

    val themeModeFlow: Flow<NeoThemeMode> = safeDataFlow.map { prefs ->
        val saved = prefs[Keys.THEME_MODE_ID]
        NeoThemeMode.entries.firstOrNull { it.id == saved } ?: NeoThemeMode.REPLACED_EMBER
    }

    val persianFontStyleFlow: Flow<String> = safeDataFlow.map { prefs ->
        prefs[Keys.PERSIAN_FONT_STYLE] ?: "auto"
    }

    val importedUrisFlow: Flow<Set<String>> = safeDataFlow.map { prefs ->
        prefs[Keys.IMPORTED_URIS] ?: emptySet()
    }

    val favoriteIdsFlow: Flow<Set<String>> = safeDataFlow.map { prefs ->
        prefs[Keys.FAVORITE_IDS] ?: emptySet()
    }

    val userPlaylistsFlow: Flow<List<UserPlaylist>> = safeDataFlow.map { prefs ->
        val rawSet = prefs[Keys.USER_PLAYLISTS] ?: emptySet()
        rawSet.mapNotNull { deserializePlaylist(it) }.sortedBy { it.name.lowercase() }
    }

    val bookmarksFlow: Flow<List<TrackBookmark>> = safeDataFlow.map { prefs ->
        val rawSet = prefs[Keys.BOOKMARKS] ?: emptySet()
        rawSet.mapNotNull { deserializeBookmark(it) }.sortedBy { it.positionMs }
    }

    val tagOverridesFlow: Flow<Map<String, TrackTagOverride>> = safeDataFlow.map { prefs ->
        val rawSet = prefs[Keys.TAG_OVERRIDES] ?: emptySet()
        rawSet.mapNotNull { deserializeTagOverride(it) }.associateBy { it.trackId }
    }

    val playStatsFlow: Flow<Map<String, TrackPlayStat>> = safeDataFlow.map { prefs ->
        val rawSet = prefs[Keys.PLAY_STATS] ?: emptySet()
        rawSet.mapNotNull { deserializePlayStat(it) }.associateBy { it.trackId }
    }

    val lastTrackIdFlow: Flow<String?> = safeDataFlow.map { prefs ->
        prefs[Keys.LAST_TRACK_ID]
    }

    val lastPositionMsFlow: Flow<Long> = safeDataFlow.map { prefs ->
        prefs[Keys.LAST_POSITION_MS] ?: 0L
    }

    val excludedFoldersFlow: Flow<Set<String>> = safeDataFlow.map { prefs ->
        prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet()
    }

    val minTrackDurationSecFlow: Flow<Int> = safeDataFlow.map { prefs ->
        val explicit = prefs[Keys.MIN_TRACK_DURATION_SEC]
        if (explicit != null) {
            explicit.coerceIn(0, 300)
        } else if (prefs[Keys.HIDE_SHORT_CLIPS] == true) {
            30
        } else {
            0
        }
    }

    /**
     * Reads all startup preferences in a single DataStore emission instead of 13+ separate flow.first() calls.
     */
    data class StartupPreferencesSnapshot(
        val dspConfig: DspConfig = DspConfig(),
        val themeMode: NeoThemeMode = NeoThemeMode.REPLACED_EMBER,
        val persianFontStyleId: String = "auto",
        val appSettings: AppSettings = AppSettings(),
        val performanceMode: PerformanceMode = PerformanceMode.AUTO,
        val shuffleEnabled: Boolean = false,
        val repeatMode: Int = Player.REPEAT_MODE_ALL,
        val customEqPresets: List<com.example.model.EqPreset> = emptyList(),
        val excludedFolders: Set<String> = emptySet(),
        val minTrackDurationSec: Int = 0,
        val favoriteIds: Set<String> = emptySet(),
        val lastTrackId: String? = null,
        val lastPositionMs: Long = 0L,
        val dspSlotA: DspConfig? = null,
        val dspSlotB: DspConfig? = null,
        val activeDspSlot: String? = null,
        val lyricFontScale: Float = 1.0f,
        val lyricHighContrast: Boolean = false,
        val perTrackSpeedMap: Map<String, Float> = emptyMap(),
        val perTrackPresetMap: Map<String, String> = emptyMap(),
        val perAlbumPresetMap: Map<String, String> = emptyMap(),
        val savedAbLoops: Map<String, Pair<Long, Long>> = emptyMap(),
        val sleepFadeCurveId: String = "log",
        val recentlyPlayedIds: List<String> = emptyList()
    )

    suspend fun loadStartupPreferencesSnapshot(): StartupPreferencesSnapshot {
        val prefs = safeFirstPrefs()
        val bands = prefs[Keys.EQ_BANDS_CSV]
            ?.split(",")
            ?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 10 }
            ?: DspConfig.FLAT_BANDS
        val parametricBands = prefs[Keys.PARAMETRIC_BANDS_RAW]
            ?.let { deserializeParametricBands(it) }
            ?.takeIf { it.size == 5 }
            ?: DspConfig.DEFAULT_PARAMETRIC_BANDS
        val savedSpeed = (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.25f, 2.5f)
        val savedPitch = (prefs[Keys.PLAYBACK_PITCH] ?: 1.0f).coerceIn(0.5f, 2.0f)
        val dsp = DspConfig(
            pureDirectBypass = prefs[Keys.PURE_DIRECT] ?: false,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: true,
            eqPresetId = prefs[Keys.EQ_PRESET_ID] ?: "flat",
            bandGainsDb = bands,
            preampDb = prefs[Keys.PREAMP_DB] ?: 0f,
            stereoWidth = prefs[Keys.STEREO_WIDTH] ?: 1.0f,
            tapeWarmth = prefs[Keys.TAPE_WARMTH] ?: 0.0f,
            subBassExciter = (prefs[Keys.SUB_BASS_EXCITER] ?: 0.0f).coerceIn(0f, 1f),
            sideHighShelfDb = (prefs[Keys.SIDE_HIGH_SHELF_DB] ?: 0.0f).coerceIn(0f, 6f),
            crossfeedAmount = prefs[Keys.CROSSFEED] ?: 0.0f,
            softClipLimiter = prefs[Keys.SOFT_LIMITER] ?: true,
            replayGainEnabled = prefs[Keys.REPLAY_GAIN_ENABLED] ?: false,
            replayGainTargetDb = prefs[Keys.REPLAY_GAIN_TARGET_DB] ?: -14.0f,
            autoDeviceProfiles = prefs[Keys.AUTO_DEVICE_PROFILES] ?: true,
            playbackSpeed = savedSpeed,
            playbackPitch = savedPitch,
            chronosActive = kotlin.math.abs(savedSpeed - 1.0f) > 0.01f || kotlin.math.abs(savedPitch - 1.0f) > 0.01f,
            channelBalance = prefs[Keys.CHANNEL_BALANCE] ?: 0f,
            monoDownmix = prefs[Keys.MONO_DOWNMIX] ?: false,
            crossfadeSeconds = prefs[Keys.CROSSFADE_SEC] ?: 0,
            skipSilenceEnabled = prefs[Keys.SKIP_SILENCE] ?: false,
            fineVolumeGain = prefs[Keys.FINE_VOLUME] ?: 1.0f,
            parametricEnabled = prefs[Keys.PARAMETRIC_ENABLED] ?: false,
            autoEqProfileId = prefs[Keys.AUTO_EQ_PROFILE_ID] ?: "none",
            parametricBands = parametricBands,
            nightModeDrc = prefs[Keys.NIGHT_MODE_DRC] ?: false,
            replayGainMode = com.example.model.ReplayGainMode.fromId(prefs[Keys.REPLAY_GAIN_MODE]),
            loudnessContourEnabled = prefs[Keys.LOUDNESS_CONTOUR_ENABLED] ?: false,
            deEsserAmount = (prefs[Keys.DE_ESSER_AMOUNT] ?: 0.0f).coerceIn(0f, 1f),
            subSonicFilterEnabled = prefs[Keys.SUB_SONIC_FILTER] ?: false,
            bassMonoEnabled = prefs[Keys.BASS_MONO] ?: false,
            midSideBalance = (prefs[Keys.MID_SIDE_BALANCE] ?: 0.0f).coerceIn(-1f, 1f)
        )
        val legacyHapticsOn = prefs[Keys.HAPTICS_ENABLED] ?: true
        val savedStrength = prefs[Keys.HAPTIC_STRENGTH]?.let { HapticStrength.fromId(it) }
            ?: if (legacyHapticsOn) HapticStrength.MEDIUM else HapticStrength.OFF
        val appSettings = AppSettings(
            hapticStrength = savedStrength,
            crtScanlinesEnabled = prefs[Keys.CRT_SCANLINES_ENABLED] ?: true,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: false,
            pauseOnHeadsetDisconnect = prefs[Keys.PAUSE_ON_DISCONNECT] ?: true,
            autoResumeOnHeadsetConnect = prefs[Keys.AUTO_RESUME_HEADSET] ?: false,
            resumeLastPosition = prefs[Keys.RESUME_LAST_POSITION] ?: true,
            hardwareOffloadEnabled = prefs[Keys.HARDWARE_OFFLOAD_ENABLED] ?: true,
            lossyHeadroomGuard = prefs[Keys.LOSSY_HEADROOM_GUARD] ?: true,
            visualizerPeakHold = prefs[Keys.VISUALIZER_PEAK_HOLD] ?: true,
            visualizerSensitivity = (prefs[Keys.VISUALIZER_SENSITIVITY] ?: 1.0f).coerceIn(0.6f, 1.5f),
            hideShortClips = prefs[Keys.HIDE_SHORT_CLIPS] ?: false,
            seekStepSeconds = (prefs[Keys.SEEK_STEP_SECONDS] ?: 10).coerceIn(5, 30),
            mechanicalSfxEnabled = prefs[Keys.MECHANICAL_SFX_ENABLED] ?: true,
            floatOutputEnabled = prefs[Keys.FLOAT_OUTPUT_ENABLED] ?: false,
            usbDacDirectRateEnabled = prefs[Keys.USB_DAC_DIRECT_RATE] ?: true,
            dolbyAtmosEnabled = prefs[Keys.DOLBY_ATMOS_ENABLED] ?: true,
            oledPureBlack = prefs[Keys.OLED_PURE_BLACK] ?: false,
            deckCassetteView = prefs[Keys.DECK_CASSETTE_VIEW] ?: false,
            volumeLongPressSkip = prefs[Keys.VOLUME_LONG_PRESS_SKIP] ?: false
        )
        val savedRepeat = prefs[Keys.REPEAT_MODE] ?: Player.REPEAT_MODE_ALL
        val repeatMode = if (savedRepeat == Player.REPEAT_MODE_OFF || savedRepeat == Player.REPEAT_MODE_ONE || savedRepeat == Player.REPEAT_MODE_ALL) {
            savedRepeat
        } else Player.REPEAT_MODE_ALL
        val explicitMinDur = prefs[Keys.MIN_TRACK_DURATION_SEC]
        val minDur = when {
            explicitMinDur != null -> explicitMinDur.coerceIn(0, 300)
            prefs[Keys.HIDE_SHORT_CLIPS] == true -> 30
            else -> 0
        }
        return StartupPreferencesSnapshot(
            dspConfig = dsp,
            themeMode = NeoThemeMode.entries.firstOrNull { it.id == prefs[Keys.THEME_MODE_ID] } ?: NeoThemeMode.REPLACED_EMBER,
            persianFontStyleId = prefs[Keys.PERSIAN_FONT_STYLE] ?: "auto",
            appSettings = appSettings,
            performanceMode = PerformanceMode.fromId(prefs[Keys.PERFORMANCE_MODE]),
            shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
            repeatMode = repeatMode,
            customEqPresets = (prefs[Keys.CUSTOM_EQ_PRESETS] ?: emptySet())
                .mapNotNull { deserializeCustomEqPreset(it) }
                .sortedBy { it.name.lowercase() },
            excludedFolders = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet(),
            minTrackDurationSec = minDur,
            favoriteIds = prefs[Keys.FAVORITE_IDS] ?: emptySet(),
            lastTrackId = prefs[Keys.LAST_TRACK_ID],
            lastPositionMs = prefs[Keys.LAST_POSITION_MS] ?: 0L,
            dspSlotA = prefs[Keys.DSP_SLOT_A]?.let { deserializeDspSlot(it) },
            dspSlotB = prefs[Keys.DSP_SLOT_B]?.let { deserializeDspSlot(it) },
            activeDspSlot = prefs[Keys.ACTIVE_DSP_SLOT]?.takeIf { it == "A" || it == "B" },
            lyricFontScale = (prefs[Keys.LYRIC_FONT_SCALE] ?: 1.0f).coerceIn(0.85f, 1.45f),
            lyricHighContrast = prefs[Keys.LYRIC_HIGH_CONTRAST] ?: false,
            perTrackSpeedMap = prefs[Keys.PER_TRACK_SPEED_MAP]?.let { deserializeSpeedMap(it) }.orEmpty(),
            perTrackPresetMap = prefs[Keys.PER_TRACK_PRESET_MAP]?.let { deserializeStringMap(it) }.orEmpty(),
            perAlbumPresetMap = prefs[Keys.PER_ALBUM_PRESET_MAP]?.let { deserializeStringMap(it) }.orEmpty(),
            savedAbLoops = prefs[Keys.SAVED_AB_LOOPS]?.let { deserializeAbLoops(it) }.orEmpty(),
            sleepFadeCurveId = prefs[Keys.SLEEP_FADE_CURVE] ?: "log",
            recentlyPlayedIds = prefs[Keys.RECENTLY_PLAYED_IDS]?.let { deserializeStringList(it) }.orEmpty()
        )
    }

    suspend fun saveDspConfig(config: DspConfig) {
        safeEdit { prefs ->
            prefs[Keys.PURE_DIRECT] = config.pureDirectBypass
            prefs[Keys.EQ_ENABLED] = config.eqEnabled
            prefs[Keys.EQ_PRESET_ID] = config.eqPresetId
            prefs[Keys.EQ_BANDS_CSV] = config.bandGainsDb.joinToString(",")
            prefs[Keys.PREAMP_DB] = config.preampDb
            prefs[Keys.STEREO_WIDTH] = config.stereoWidth
            prefs[Keys.TAPE_WARMTH] = config.tapeWarmth
            prefs[Keys.SUB_BASS_EXCITER] = config.subBassExciter
            prefs[Keys.SIDE_HIGH_SHELF_DB] = config.sideHighShelfDb
            prefs[Keys.CROSSFEED] = config.crossfeedAmount
            prefs[Keys.SOFT_LIMITER] = config.softClipLimiter
            prefs[Keys.REPLAY_GAIN_ENABLED] = config.replayGainEnabled
            prefs[Keys.REPLAY_GAIN_TARGET_DB] = config.replayGainTargetDb
            prefs[Keys.AUTO_DEVICE_PROFILES] = config.autoDeviceProfiles
            prefs[Keys.CHANNEL_BALANCE] = config.channelBalance
            prefs[Keys.MONO_DOWNMIX] = config.monoDownmix
            prefs[Keys.CROSSFADE_SEC] = config.crossfadeSeconds
            prefs[Keys.SKIP_SILENCE] = config.skipSilenceEnabled
            prefs[Keys.FINE_VOLUME] = config.fineVolumeGain
            prefs[Keys.PARAMETRIC_ENABLED] = config.parametricEnabled
            prefs[Keys.AUTO_EQ_PROFILE_ID] = config.autoEqProfileId
            prefs[Keys.PARAMETRIC_BANDS_RAW] = serializeParametricBands(config.parametricBands)
            prefs[Keys.PLAYBACK_SPEED] = config.playbackSpeed
            prefs[Keys.PLAYBACK_PITCH] = config.playbackPitch
            prefs[Keys.NIGHT_MODE_DRC] = config.nightModeDrc
            prefs[Keys.REPLAY_GAIN_MODE] = config.replayGainMode.id
            prefs[Keys.LOUDNESS_CONTOUR_ENABLED] = config.loudnessContourEnabled
            prefs[Keys.DE_ESSER_AMOUNT] = config.deEsserAmount.coerceIn(0f, 1f)
            prefs[Keys.SUB_SONIC_FILTER] = config.subSonicFilterEnabled
            prefs[Keys.BASS_MONO] = config.bassMonoEnabled
            prefs[Keys.MID_SIDE_BALANCE] = config.midSideBalance.coerceIn(-1f, 1f)
        }
    }

    suspend fun saveCustomEqPresets(presets: List<com.example.model.EqPreset>) {
        safeEdit { prefs ->
            prefs[Keys.CUSTOM_EQ_PRESETS] = presets.map { serializeCustomEqPreset(it) }.toSet()
        }
    }

    suspend fun saveHapticsEnabled(enabled: Boolean) {
        safeEdit { prefs ->
            prefs[Keys.HAPTICS_ENABLED] = enabled
        }
    }

    suspend fun saveAppSettings(settings: AppSettings) {
        safeEdit { prefs ->
            prefs[Keys.HAPTICS_ENABLED] = settings.hapticStrength != HapticStrength.OFF
            prefs[Keys.HAPTIC_STRENGTH] = settings.hapticStrength.id
            prefs[Keys.CRT_SCANLINES_ENABLED] = settings.crtScanlinesEnabled
            prefs[Keys.KEEP_SCREEN_ON] = settings.keepScreenOn
            prefs[Keys.PAUSE_ON_DISCONNECT] = settings.pauseOnHeadsetDisconnect
            prefs[Keys.AUTO_RESUME_HEADSET] = settings.autoResumeOnHeadsetConnect
            prefs[Keys.RESUME_LAST_POSITION] = settings.resumeLastPosition
            prefs[Keys.HARDWARE_OFFLOAD_ENABLED] = settings.hardwareOffloadEnabled
            prefs[Keys.LOSSY_HEADROOM_GUARD] = settings.lossyHeadroomGuard
            prefs[Keys.VISUALIZER_PEAK_HOLD] = settings.visualizerPeakHold
            prefs[Keys.VISUALIZER_SENSITIVITY] = settings.visualizerSensitivity
            prefs[Keys.HIDE_SHORT_CLIPS] = settings.hideShortClips
            prefs[Keys.SEEK_STEP_SECONDS] = settings.seekStepSeconds
            prefs[Keys.MECHANICAL_SFX_ENABLED] = settings.mechanicalSfxEnabled
            prefs[Keys.FLOAT_OUTPUT_ENABLED] = settings.floatOutputEnabled
            prefs[Keys.USB_DAC_DIRECT_RATE] = settings.usbDacDirectRateEnabled
            prefs[Keys.DOLBY_ATMOS_ENABLED] = settings.dolbyAtmosEnabled
            prefs[Keys.OLED_PURE_BLACK] = settings.oledPureBlack
            prefs[Keys.DECK_CASSETTE_VIEW] = settings.deckCassetteView
            prefs[Keys.VOLUME_LONG_PRESS_SKIP] = settings.volumeLongPressSkip
        }
    }

    suspend fun saveShuffleEnabled(enabled: Boolean) {
        safeEdit { prefs ->
            prefs[Keys.SHUFFLE_ENABLED] = enabled
        }
    }

    suspend fun saveRepeatMode(repeatMode: Int) {
        val valid = if (repeatMode == Player.REPEAT_MODE_OFF || repeatMode == Player.REPEAT_MODE_ONE || repeatMode == Player.REPEAT_MODE_ALL) {
            repeatMode
        } else {
            Player.REPEAT_MODE_ALL
        }
        safeEdit { prefs ->
            prefs[Keys.REPEAT_MODE] = valid
        }
    }

    suspend fun isRoomMigrationCompleted(): Boolean {
        return safeDataFlow.first()[Keys.ROOM_MIGRATION_DONE] ?: false
    }

    suspend fun markRoomMigrationCompleted() {
        safeEdit { prefs ->
            prefs[Keys.ROOM_MIGRATION_DONE] = true
        }
    }

    suspend fun saveDeviceProfile(route: AudioOutputRoute, config: DspConfig) {
        val encoded = listOf(
            config.pureDirectBypass.toString(),
            config.eqEnabled.toString(),
            config.eqPresetId,
            config.bandGainsDb.joinToString(","),
            config.preampDb.toString(),
            config.stereoWidth.toString(),
            config.tapeWarmth.toString(),
            config.crossfeedAmount.toString(),
            config.softClipLimiter.toString(),
            config.replayGainEnabled.toString(),
            config.replayGainTargetDb.toString()
        ).joinToString("|")

        safeEdit { prefs ->
            prefs[Keys.deviceProfileKey(route)] = encoded
        }
    }

    suspend fun loadDeviceProfile(route: AudioOutputRoute, fallbackBase: DspConfig): DspConfig? {
        val raw = safeDataFlow.first()[Keys.deviceProfileKey(route)] ?: return null
        val parts = raw.split("|")
        if (parts.size < 9) return null
        val bands = parts[3].split(",").mapNotNull { it.toFloatOrNull() }.takeIf { it.size == 10 }
            ?: fallbackBase.bandGainsDb
        return fallbackBase.copy(
            pureDirectBypass = parts[0].toBooleanStrictOrNull() ?: fallbackBase.pureDirectBypass,
            eqEnabled = parts[1].toBooleanStrictOrNull() ?: fallbackBase.eqEnabled,
            eqPresetId = parts[2].ifBlank { fallbackBase.eqPresetId },
            bandGainsDb = bands,
            preampDb = parts[4].toFloatOrNull() ?: fallbackBase.preampDb,
            stereoWidth = parts[5].toFloatOrNull() ?: fallbackBase.stereoWidth,
            tapeWarmth = parts[6].toFloatOrNull() ?: fallbackBase.tapeWarmth,
            crossfeedAmount = parts[7].toFloatOrNull() ?: fallbackBase.crossfeedAmount,
            softClipLimiter = parts[8].toBooleanStrictOrNull() ?: fallbackBase.softClipLimiter,
            replayGainEnabled = parts.getOrNull(9)?.toBooleanStrictOrNull() ?: fallbackBase.replayGainEnabled,
            replayGainTargetDb = parts.getOrNull(10)?.toFloatOrNull() ?: fallbackBase.replayGainTargetDb
        )
    }

    suspend fun saveThemeMode(mode: NeoThemeMode) {
        safeEdit { prefs ->
            prefs[Keys.THEME_MODE_ID] = mode.id
        }
    }

    suspend fun savePersianFontStyle(styleId: String) {
        safeEdit { prefs ->
            prefs[Keys.PERSIAN_FONT_STYLE] = styleId
        }
    }

    suspend fun saveDspSlot(slotId: String, config: DspConfig) {
        val key = if (slotId == "B") Keys.DSP_SLOT_B else Keys.DSP_SLOT_A
        safeEdit { prefs ->
            prefs[key] = serializeDspSlot(config)
            prefs[Keys.ACTIVE_DSP_SLOT] = if (slotId == "B") "B" else "A"
        }
    }

    suspend fun clearDspSlot(slotId: String) {
        val key = if (slotId == "B") Keys.DSP_SLOT_B else Keys.DSP_SLOT_A
        safeEdit { prefs ->
            prefs.remove(key)
            if (prefs[Keys.ACTIVE_DSP_SLOT] == slotId) {
                prefs.remove(Keys.ACTIVE_DSP_SLOT)
            }
        }
    }

    suspend fun saveActiveDspSlot(slotId: String?) {
        safeEdit { prefs ->
            if (slotId == "A" || slotId == "B") {
                prefs[Keys.ACTIVE_DSP_SLOT] = slotId
            } else {
                prefs.remove(Keys.ACTIVE_DSP_SLOT)
            }
        }
    }

    suspend fun saveLyricFontScale(scale: Float) {
        safeEdit { prefs ->
            prefs[Keys.LYRIC_FONT_SCALE] = scale.coerceIn(0.85f, 1.45f)
        }
    }

    suspend fun saveLyricHighContrast(enabled: Boolean) {
        safeEdit { prefs ->
            prefs[Keys.LYRIC_HIGH_CONTRAST] = enabled
        }
    }

    suspend fun savePerTrackSpeedMap(map: Map<String, Float>) {
        safeEdit { prefs ->
            prefs[Keys.PER_TRACK_SPEED_MAP] = serializeSpeedMap(map)
        }
    }

    suspend fun loadPerTrackSpeedMap(): Map<String, Float> {
        val raw = safeFirstPrefs()[Keys.PER_TRACK_SPEED_MAP] ?: return emptyMap()
        return deserializeSpeedMap(raw)
    }

    suspend fun savePerTrackPresetMap(map: Map<String, String>) {
        safeEdit { prefs ->
            prefs[Keys.PER_TRACK_PRESET_MAP] = serializeStringMap(map)
        }
    }

    suspend fun savePerAlbumPresetMap(map: Map<String, String>) {
        safeEdit { prefs ->
            prefs[Keys.PER_ALBUM_PRESET_MAP] = serializeStringMap(map)
        }
    }

    suspend fun saveRecentlyPlayedIds(ids: List<String>) {
        safeEdit { prefs ->
            prefs[Keys.RECENTLY_PLAYED_IDS] = serializeStringList(ids.take(25))
        }
    }

    suspend fun saveSavedAbLoops(map: Map<String, Pair<Long, Long>>) {
        safeEdit { prefs ->
            prefs[Keys.SAVED_AB_LOOPS] = serializeAbLoops(map)
        }
    }

    suspend fun saveSleepFadeCurve(curveId: String) {
        safeEdit { prefs ->
            prefs[Keys.SLEEP_FADE_CURVE] = curveId
        }
    }

    suspend fun saveUserPlaylists(playlists: List<UserPlaylist>) {
        safeEdit { prefs ->
            prefs[Keys.USER_PLAYLISTS] = playlists.map { serializePlaylist(it) }.toSet()
        }
    }

    suspend fun saveBookmarks(bookmarks: List<TrackBookmark>) {
        safeEdit { prefs ->
            prefs[Keys.BOOKMARKS] = bookmarks.map { serializeBookmark(it) }.toSet()
        }
    }

    suspend fun saveTagOverride(override: TrackTagOverride) {
        safeEdit { prefs ->
            val current = (prefs[Keys.TAG_OVERRIDES] ?: emptySet())
                .mapNotNull { deserializeTagOverride(it) }
                .filterNot { it.trackId == override.trackId }
            prefs[Keys.TAG_OVERRIDES] = (current + override).map { serializeTagOverride(it) }.toSet()
        }
    }

    suspend fun clearTagOverride(trackId: String) {
        safeEdit { prefs ->
            val current = (prefs[Keys.TAG_OVERRIDES] ?: emptySet())
                .mapNotNull { deserializeTagOverride(it) }
                .filterNot { it.trackId == trackId }
            prefs[Keys.TAG_OVERRIDES] = current.map { serializeTagOverride(it) }.toSet()
        }
    }

    suspend fun recordTrackPlayStat(trackId: String, incrementPlay: Boolean, addListenedMs: Long) {
        safeEdit { prefs ->
            val map = (prefs[Keys.PLAY_STATS] ?: emptySet())
                .mapNotNull { deserializePlayStat(it) }
                .associateBy { it.trackId }
                .toMutableMap()
            val prev = map[trackId] ?: TrackPlayStat(trackId = trackId)
            val updated = prev.copy(
                playCount = prev.playCount + if (incrementPlay) 1 else 0,
                totalListenedMs = prev.totalListenedMs + addListenedMs.coerceAtLeast(0L),
                lastPlayedEpochMs = if (incrementPlay || prev.lastPlayedEpochMs == 0L) {
                    System.currentTimeMillis()
                } else {
                    prev.lastPlayedEpochMs
                }
            )
            map[trackId] = updated
            prefs[Keys.PLAY_STATS] = map.values.map { serializePlayStat(it) }.toSet()
        }
    }

    suspend fun saveCustomLyrics(trackId: String, lrcText: String) {
        safeEdit { prefs ->
            prefs[Keys.customLyricsKey(trackId)] = lrcText
        }
    }

    suspend fun loadCustomLyrics(trackId: String): String? {
        return safeDataFlow.first()[Keys.customLyricsKey(trackId)]
    }

    suspend fun saveLyricsOffsetMs(trackId: String, offsetMs: Long) {
        safeEdit { prefs ->
            prefs[Keys.lyricsOffsetKey(trackId)] = offsetMs.coerceIn(-15_000L, 15_000L)
        }
    }

    suspend fun loadLyricsOffsetMs(trackId: String): Long {
        return safeDataFlow.first()[Keys.lyricsOffsetKey(trackId)] ?: 0L
    }

    suspend fun saveExcludedFolders(folders: Set<String>) {
        safeEdit { prefs ->
            prefs[Keys.EXCLUDED_FOLDERS] = folders
        }
    }

    suspend fun saveMinTrackDurationSec(seconds: Int) {
        val clamped = seconds.coerceIn(0, 300)
        safeEdit { prefs ->
            prefs[Keys.MIN_TRACK_DURATION_SEC] = clamped
            prefs[Keys.HIDE_SHORT_CLIPS] = clamped >= 30
        }
    }

    suspend fun addFavorites(trackIds: Collection<String>) {
        safeEdit { prefs ->
            val current = prefs[Keys.FAVORITE_IDS]?.toMutableSet() ?: mutableSetOf()
            current.addAll(trackIds)
            prefs[Keys.FAVORITE_IDS] = current
        }
    }

    suspend fun restoreFromBackup(payload: WalkmanBackupPayload) {
        saveDspConfig(payload.dspConfig)
        saveAppSettings(payload.appSettings)
        saveThemeMode(payload.themeMode)
        saveShuffleEnabled(payload.shuffleEnabled)
        saveRepeatMode(payload.repeatMode)
        saveUserPlaylists(payload.playlists)
        saveBookmarks(payload.bookmarks)
        saveExcludedFolders(payload.excludedFolders)
        saveMinTrackDurationSec(payload.minTrackDurationSec)
        if (payload.dspSlotA != null) saveDspSlot("A", payload.dspSlotA) else clearDspSlot("A")
        if (payload.dspSlotB != null) saveDspSlot("B", payload.dspSlotB) else clearDspSlot("B")
        saveActiveDspSlot(payload.activeDspSlot)
        savePerTrackSpeedMap(payload.perTrackSpeedMap)
        savePerTrackPresetMap(payload.perTrackPresetMap)
        savePerAlbumPresetMap(payload.perAlbumPresetMap)
        saveRecentlyPlayedIds(payload.recentlyPlayedIds)
        saveLyricFontScale(payload.lyricFontScale)
        saveLyricHighContrast(payload.lyricHighContrast)
        saveSavedAbLoops(payload.savedAbLoops)
        saveSleepFadeCurve(payload.sleepFadeCurveId)
        safeEdit { prefs ->
            prefs[Keys.FAVORITE_IDS] = payload.favoriteIds
            prefs[Keys.TAG_OVERRIDES] = payload.tagOverrides.values.map { serializeTagOverride(it) }.toSet()
        }
    }

    suspend fun addImportedUris(uris: Collection<String>) {
        safeEdit { prefs ->
            val current = prefs[Keys.IMPORTED_URIS]?.toMutableSet() ?: mutableSetOf()
            current.addAll(uris)
            prefs[Keys.IMPORTED_URIS] = current
        }
    }

    suspend fun removeImportedUri(uri: String) {
        safeEdit { prefs ->
            val current = prefs[Keys.IMPORTED_URIS]?.toMutableSet() ?: mutableSetOf()
            current.remove(uri)
            prefs[Keys.IMPORTED_URIS] = current
        }
    }

    suspend fun toggleFavorite(trackId: String) {
        safeEdit { prefs ->
            val current = prefs[Keys.FAVORITE_IDS]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(trackId)) {
                current.remove(trackId)
            }
            prefs[Keys.FAVORITE_IDS] = current
        }
    }

    suspend fun saveLastTrackId(trackId: String) {
        safeEdit { prefs ->
            prefs[Keys.LAST_TRACK_ID] = trackId
        }
    }

    suspend fun saveLastPositionMs(positionMs: Long) {
        safeEdit { prefs ->
            prefs[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
        }
    }

    private fun serializeParametricBands(bands: List<ParametricBand>): String {
        return bands.joinToString(";") { b ->
            "${b.freqHz},${b.gainDb},${b.q},${if (b.enabled) 1 else 0}"
        }
    }

    private fun deserializeParametricBands(raw: String): List<ParametricBand> {
        return raw.split(";").mapNotNull { entry ->
            val p = entry.split(",")
            if (p.size < 3) return@mapNotNull null
            val f = p[0].toFloatOrNull() ?: return@mapNotNull null
            val g = p[1].toFloatOrNull() ?: return@mapNotNull null
            val q = p[2].toFloatOrNull() ?: 1.41f
            val on = p.getOrNull(3) != "0"
            ParametricBand(f.coerceIn(20f, 18000f), g.coerceIn(-12f, 12f), q.coerceIn(0.3f, 8f), on)
        }
    }

    private fun serializePlaylist(playlist: UserPlaylist): String {
        val safeName = playlist.name.replace("::", " ").replace("||", " ").trim()
        val ids = playlist.trackIds.joinToString(",")
        return "${playlist.id}||$safeName||$ids"
    }

    suspend fun savePerformanceMode(mode: PerformanceMode) {
        safeEdit { it[Keys.PERFORMANCE_MODE] = mode.id }
    }

    private fun deserializePlaylist(raw: String): UserPlaylist? {
        val parts = raw.split("||")
        if (parts.size < 2) return null
        val id = parts[0].ifBlank { return null }
        val name = parts[1].ifBlank { return null }
        val ids = parts.getOrNull(2)
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?: emptyList()
        return UserPlaylist(id = id, name = name, trackIds = ids)
    }

    private fun serializeBookmark(bm: TrackBookmark): String {
        val safeLabel = bm.label.replace("||", " ").trim().ifBlank { "MARK" }
        return "${bm.id}||${bm.trackId}||${bm.positionMs}||$safeLabel"
    }

    private fun deserializeBookmark(raw: String): TrackBookmark? {
        val parts = raw.split("||")
        if (parts.size < 4) return null
        val pos = parts[2].toLongOrNull() ?: return null
        return TrackBookmark(id = parts[0], trackId = parts[1], positionMs = pos, label = parts[3])
    }

    private fun serializeTagOverride(o: TrackTagOverride): String {
        fun clean(s: String) = s.replace("||", " ").replace("\n", " ").trim()
        return listOf(
            o.trackId,
            clean(o.title),
            clean(o.artist),
            clean(o.album),
            o.customArtworkUri.orEmpty(),
            clean(o.albumArtist),
            clean(o.genre),
            clean(o.year),
            clean(o.trackNumber),
            clean(o.composer),
            clean(o.comment)
        ).joinToString("||")
    }

    private fun deserializeTagOverride(raw: String): TrackTagOverride? {
        val parts = raw.split("||")
        if (parts.size < 4) return null
        val art = parts.getOrNull(4)?.takeIf { it.isNotBlank() }
        return TrackTagOverride(
            trackId = parts[0],
            title = parts[1],
            artist = parts[2],
            album = parts[3],
            customArtworkUri = art,
            albumArtist = parts.getOrNull(5).orEmpty(),
            genre = parts.getOrNull(6).orEmpty(),
            year = parts.getOrNull(7).orEmpty(),
            trackNumber = parts.getOrNull(8).orEmpty(),
            composer = parts.getOrNull(9).orEmpty(),
            comment = parts.getOrNull(10).orEmpty()
        )
    }

    private fun serializePlayStat(stat: TrackPlayStat): String {
        return "${stat.trackId}||${stat.playCount}||${stat.totalListenedMs}||${stat.lastPlayedEpochMs}"
    }

    private fun deserializePlayStat(raw: String): TrackPlayStat? {
        val parts = raw.split("||")
        if (parts.size < 4) return null
        return TrackPlayStat(
            trackId = parts[0],
            playCount = parts[1].toIntOrNull() ?: 0,
            totalListenedMs = parts[2].toLongOrNull() ?: 0L,
            lastPlayedEpochMs = parts[3].toLongOrNull() ?: 0L
        )
    }

    private fun serializeCustomEqPreset(preset: com.example.model.EqPreset): String {
        val safeName = preset.name.replace("||", " ").trim().ifBlank { "CUSTOM" }
        val bands = preset.bandsDb.joinToString(",")
        return "${preset.id}||$safeName||$bands||${preset.preampDb}||${preset.stereoWidth}||${preset.tapeWarmth}"
    }

    private fun deserializeCustomEqPreset(raw: String): com.example.model.EqPreset? {
        val parts = raw.split("||")
        if (parts.size < 4) return null
        val id = parts[0].ifBlank { return null }
        val name = parts[1].ifBlank { return null }
        val bands = parts[2].split(",").mapNotNull { it.toFloatOrNull() }.takeIf { it.size == 10 } ?: return null
        val preamp = parts.getOrNull(3)?.toFloatOrNull()?.coerceIn(-12f, 12f) ?: 0f
        val width = parts.getOrNull(4)?.toFloatOrNull()?.coerceIn(0f, 2f) ?: 1.0f
        val warmth = parts.getOrNull(5)?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 0f
        return com.example.model.EqPreset(
            id = id,
            name = name,
            tag = "USER",
            bandsDb = bands,
            preampDb = preamp,
            stereoWidth = width,
            tapeWarmth = warmth,
            isCustom = true
        )
    }

    companion object {
        private const val MAX_SPEED_ENTRIES = 250

        fun serializeDspSlot(d: DspConfig): String {
            val obj = org.json.JSONObject()
            obj.put("pureDirectBypass", d.pureDirectBypass)
            obj.put("eqEnabled", d.eqEnabled)
            obj.put("eqPresetId", d.eqPresetId)
            obj.put("bandGainsDb", org.json.JSONArray(d.bandGainsDb.map { it.toDouble() }))
            obj.put("preampDb", d.preampDb.toDouble())
            obj.put("stereoWidth", d.stereoWidth.toDouble())
            obj.put("tapeWarmth", d.tapeWarmth.toDouble())
            obj.put("subBassExciter", d.subBassExciter.toDouble())
            obj.put("sideHighShelfDb", d.sideHighShelfDb.toDouble())
            obj.put("crossfeedAmount", d.crossfeedAmount.toDouble())
            obj.put("softClipLimiter", d.softClipLimiter)
            obj.put("replayGainEnabled", d.replayGainEnabled)
            obj.put("replayGainTargetDb", d.replayGainTargetDb.toDouble())
            obj.put("replayGainMode", d.replayGainMode.id)
            obj.put("loudnessContourEnabled", d.loudnessContourEnabled)
            obj.put("deEsserAmount", d.deEsserAmount.toDouble())
            obj.put("subSonicFilterEnabled", d.subSonicFilterEnabled)
            obj.put("bassMonoEnabled", d.bassMonoEnabled)
            obj.put("midSideBalance", d.midSideBalance.toDouble())
            obj.put("nightModeDrc", d.nightModeDrc)
            obj.put("channelBalance", d.channelBalance.toDouble())
            obj.put("monoDownmix", d.monoDownmix)
            obj.put("parametricEnabled", d.parametricEnabled)
            obj.put("autoEqProfileId", d.autoEqProfileId)
            obj.put("parametricBands", org.json.JSONArray().apply {
                d.parametricBands.forEach { b ->
                    put(org.json.JSONObject().apply {
                        put("freqHz", b.freqHz.toDouble())
                        put("gainDb", b.gainDb.toDouble())
                        put("q", b.q.toDouble())
                        put("enabled", b.enabled)
                    })
                }
            })
            return obj.toString()
        }

        fun deserializeDspSlot(raw: String): DspConfig? {
            return try {
                val obj = org.json.JSONObject(raw)
                val bandsArr = obj.optJSONArray("bandGainsDb")
                val bands = if (bandsArr != null && bandsArr.length() == 10) {
                    List(10) { idx -> bandsArr.optDouble(idx, 0.0).toFloat().coerceIn(-12f, 12f) }
                } else {
                    DspConfig.FLAT_BANDS
                }
                val peqArr = obj.optJSONArray("parametricBands")
                val peqBands = if (peqArr != null && peqArr.length() == 5) {
                    List(5) { idx ->
                        val bo = peqArr.getJSONObject(idx)
                        ParametricBand(
                            freqHz = bo.optDouble("freqHz", 1000.0).toFloat().coerceIn(20f, 20000f),
                            gainDb = bo.optDouble("gainDb", 0.0).toFloat().coerceIn(-12f, 12f),
                            q = bo.optDouble("q", 1.41).toFloat().coerceIn(0.25f, 8f),
                            enabled = bo.optBoolean("enabled", true)
                        )
                    }
                } else {
                    DspConfig.DEFAULT_PARAMETRIC_BANDS
                }
                DspConfig(
                    pureDirectBypass = obj.optBoolean("pureDirectBypass", false),
                    eqEnabled = obj.optBoolean("eqEnabled", true),
                    eqPresetId = obj.optString("eqPresetId", "flat"),
                    bandGainsDb = bands,
                    preampDb = obj.optDouble("preampDb", 0.0).toFloat().coerceIn(-12f, 12f),
                    stereoWidth = obj.optDouble("stereoWidth", 1.0).toFloat().coerceIn(0f, 2f),
                    tapeWarmth = obj.optDouble("tapeWarmth", 0.0).toFloat().coerceIn(0f, 1f),
                    subBassExciter = obj.optDouble("subBassExciter", 0.0).toFloat().coerceIn(0f, 1f),
                    sideHighShelfDb = obj.optDouble("sideHighShelfDb", 0.0).toFloat().coerceIn(-6f, 6f),
                    crossfeedAmount = obj.optDouble("crossfeedAmount", 0.0).toFloat().coerceIn(0f, 1f),
                    softClipLimiter = obj.optBoolean("softClipLimiter", true),
                    replayGainEnabled = obj.optBoolean("replayGainEnabled", false),
                    replayGainTargetDb = obj.optDouble("replayGainTargetDb", -14.0).toFloat().coerceIn(-24f, -6f),
                    replayGainMode = com.example.model.ReplayGainMode.fromId(obj.optString("replayGainMode", "auto")),
                    loudnessContourEnabled = obj.optBoolean("loudnessContourEnabled", false),
                    deEsserAmount = obj.optDouble("deEsserAmount", 0.0).toFloat().coerceIn(0f, 1f),
                    subSonicFilterEnabled = obj.optBoolean("subSonicFilterEnabled", false),
                    bassMonoEnabled = obj.optBoolean("bassMonoEnabled", false),
                    midSideBalance = obj.optDouble("midSideBalance", 0.0).toFloat().coerceIn(-1f, 1f),
                    nightModeDrc = obj.optBoolean("nightModeDrc", false),
                    channelBalance = obj.optDouble("channelBalance", 0.0).toFloat().coerceIn(-1f, 1f),
                    monoDownmix = obj.optBoolean("monoDownmix", false),
                    parametricEnabled = obj.optBoolean("parametricEnabled", false),
                    autoEqProfileId = obj.optString("autoEqProfileId", "none"),
                    parametricBands = peqBands
                )
            } catch (_: Throwable) {
                null
            }
        }

        fun serializeStringList(list: List<String>): String {
            return org.json.JSONArray(list).toString()
        }

        fun deserializeStringList(raw: String): List<String> {
            return try {
                val arr = org.json.JSONArray(raw)
                buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val v = arr.optString(i, "").trim()
                        if (v.isNotEmpty()) add(v)
                    }
                }
            } catch (_: Throwable) {
                emptyList()
            }
        }

        fun serializeSpeedMap(map: Map<String, Float>): String {
            val obj = org.json.JSONObject()
            map.entries.toList().takeLast(MAX_SPEED_ENTRIES).forEach { (id, sp) ->
                if (id.isNotBlank() && sp.isFinite()) {
                    obj.put(id, sp.coerceIn(0.25f, 2.50f).toDouble())
                }
            }
            return obj.toString()
        }

        fun deserializeSpeedMap(raw: String): Map<String, Float> {
            return try {
                val obj = org.json.JSONObject(raw)
                val out = LinkedHashMap<String, Float>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optDouble(k, 1.0).toFloat()
                    if (v.isFinite()) {
                        out[k] = v.coerceIn(0.25f, 2.50f)
                    }
                }
                out
            } catch (_: Throwable) {
                emptyMap()
            }
        }

        fun serializeStringMap(map: Map<String, String>): String {
            val obj = org.json.JSONObject()
            map.entries.toList().takeLast(MAX_SPEED_ENTRIES).forEach { (k, v) ->
                if (k.isNotBlank() && v.isNotBlank()) obj.put(k, v)
            }
            return obj.toString()
        }

        fun deserializeStringMap(raw: String): Map<String, String> {
            return try {
                val obj = org.json.JSONObject(raw)
                val out = LinkedHashMap<String, String>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optString(k, "").trim()
                    if (k.isNotBlank() && v.isNotBlank()) out[k] = v
                }
                out
            } catch (_: Throwable) {
                emptyMap()
            }
        }

        fun serializeAbLoops(map: Map<String, Pair<Long, Long>>): String {
            val obj = org.json.JSONObject()
            map.entries.toList().takeLast(MAX_SPEED_ENTRIES).forEach { (id, pair) ->
                if (id.isNotBlank() && pair.first >= 0L && pair.second > pair.first) {
                    obj.put(id, org.json.JSONArray().apply {
                        put(pair.first)
                        put(pair.second)
                    })
                }
            }
            return obj.toString()
        }

        fun deserializeAbLoops(raw: String): Map<String, Pair<Long, Long>> {
            return try {
                val obj = org.json.JSONObject(raw)
                val out = LinkedHashMap<String, Pair<Long, Long>>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val arr = obj.optJSONArray(k) ?: continue
                    if (arr.length() >= 2) {
                        val a = arr.optLong(0, -1L)
                        val b = arr.optLong(1, -1L)
                        if (a >= 0L && b > a) out[k] = a to b
                    }
                }
                out
            } catch (_: Throwable) {
                emptyMap()
            }
        }
    }
}
