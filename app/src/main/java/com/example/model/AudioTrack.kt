package com.example.model

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable

@Immutable
data class AudioTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val uri: String,
    val durationMs: Long,
    val formatLabel: String,
    val sampleRateHz: Int,
    val bitDepth: Int,
    val bitrateKbps: Int,
    val channels: Int = 2,
    val isLossless: Boolean,
    @DrawableRes val coverResId: Int? = null,
    val artworkUri: String? = null,
    val isBuiltIn: Boolean = false,
    val isFavorite: Boolean = false,
    val waveformPeaks: List<Float> = emptyList(),
    val folderName: String = "INTERNAL STORAGE",
    val clipStartMs: Long = 0L,
    val clipEndMs: Long? = null,
    val replayGainDb: Float? = null,
    val embeddedLyrics: String? = null,
    val albumArtist: String = "",
    val genre: String = "",
    val year: String = "",
    val trackNumber: String = "",
    val composer: String = "",
    val comment: String = ""
) {
    val isCueChapter: Boolean
        get() = clipStartMs > 0L || clipEndMs != null

    val techSpecSummary: String
        get() {
            val khz = if (sampleRateHz % 1000 == 0) {
                "${sampleRateHz / 1000}KHZ"
            } else {
                String.format(java.util.Locale.US, "%.1fKHZ", sampleRateHz / 1000f)
            }
            val base = if (bitDepth > 0) {
                "$formatLabel // ${bitDepth}B-$khz"
            } else if (bitrateKbps > 0) {
                "$formatLabel // ${bitrateKbps}KBPS"
            } else {
                "$formatLabel // $khz"
            }
            return if (isCueChapter) "$base // CUE" else base
        }
}

@Immutable
data class UserPlaylist(
    val id: String,
    val name: String,
    val trackIds: List<String> = emptyList()
)

@Immutable
data class LyricLine(
    val timeMs: Long,
    val text: String
)

@Immutable
data class TrackBookmark(
    val id: String,
    val trackId: String,
    val positionMs: Long,
    val label: String
)

@Immutable
data class TrackTagOverride(
    val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val customArtworkUri: String? = null,
    val albumArtist: String = "",
    val genre: String = "",
    val year: String = "",
    val trackNumber: String = "",
    val composer: String = "",
    val comment: String = ""
)

@Immutable
data class TrackPlayStat(
    val trackId: String,
    val playCount: Int = 0,
    val totalListenedMs: Long = 0L,
    val lastPlayedEpochMs: Long = 0L
)

enum class NeoThemeMode(val id: String, val label: String, val shortTag: String) {
    REPLACED_EMBER("replaced_ember", "REPLACED EMBER", "EMBER"),
    CYBERPUNK("cyberpunk", "CYBERPUNK", "CYBER"),
    KATANA_CYAN("katana_cyan", "KATANA CYAN", "KATANA"),
    CRT_PHOSPHOR("crt_phosphor", "CRT PHOSPHOR", "CRT"),
    AMOLED_VOID("amoled_void", "AMOLED BLACK", "AMOLED"),
    CLASSIC_SILVER("classic_silver", "WALKMAN SILVER", "SILVER"),
    IDROID_MGSV("idroid_mgsv", "iDROID MGSV", "iDROID"),
    DYNAMIC_COVER("dynamic_cover", "COVER NEON", "AUTO");

    val isLightTheme: Boolean
        get() = this == CLASSIC_SILVER

    companion object {
        fun fromId(id: String?): NeoThemeMode = entries.firstOrNull { it.id == id } ?: REPLACED_EMBER
    }
}

enum class AudioOutputRoute(val id: String, val displayLabel: String) {
    SPEAKER("speaker", "SPEAKER"),
    WIRED_HEADSET("wired", "WIRED HP"),
    BLUETOOTH("bluetooth", "BT AUDIO"),
    USB_DAC("usb_dac", "USB DAC")
}
