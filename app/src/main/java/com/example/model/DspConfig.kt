package com.example.model

import androidx.compose.runtime.Immutable

@Immutable
enum class ReplayGainMode(val id: String, val label: String) {
    TRACK("track", "TRACK"),
    ALBUM("album", "ALBUM"),
    AUTO("auto", "AUTO");

    companion object {
        fun fromId(id: String?): ReplayGainMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: AUTO
    }
}

@Immutable
data class EqPreset(
    val id: String,
    val name: String,
    val tag: String,
    val bandsDb: List<Float>,
    val preampDb: Float = 0f,
    val stereoWidth: Float = 1.0f,
    val tapeWarmth: Float = 0.0f,
    val isCustom: Boolean = false
)

@Immutable
data class ParametricBand(
    val freqHz: Float,
    val gainDb: Float,
    val q: Float = 1.41f,
    val enabled: Boolean = true
)

@Immutable
data class AutoEqProfile(
    val id: String,
    val name: String,
    val category: String,
    val preampDb: Float,
    val bands: List<ParametricBand>
)

@Immutable
data class DspConfig(
    val pureDirectBypass: Boolean = false,
    val eqEnabled: Boolean = true,
    val eqPresetId: String = "flat",
    val bandGainsDb: List<Float> = FLAT_BANDS,
    val preampDb: Float = 0f,
    val stereoWidth: Float = 1.0f,
    val tapeWarmth: Float = 0.0f,
    val crossfeedAmount: Float = 0.0f,
    val softClipLimiter: Boolean = true,
    val replayGainEnabled: Boolean = false,
    val replayGainTargetDb: Float = -14.0f,
    val autoDeviceProfiles: Boolean = true,
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val chronosActive: Boolean = false,
    // Audiophile & playback enhancements
    val channelBalance: Float = 0f,          // -1.0 (Full Left) .. 0.0 (Center) .. +1.0 (Full Right)
    val monoDownmix: Boolean = false,
    val crossfadeSeconds: Int = 0,           // 0 = Gapless, 1..10s smooth equal-power crossfade
    val skipSilenceEnabled: Boolean = false,
    val fineVolumeGain: Float = 1.0f,        // 0.05..1.00 (1% fine-step night volume control)
    val parametricEnabled: Boolean = false,
    val autoEqProfileId: String = "none",
    val parametricBands: List<ParametricBand> = DEFAULT_PARAMETRIC_BANDS,
    val nightModeDrc: Boolean = false,
    val subBassExciter: Float = 0.0f,        // 0.0..1.0 psychoacoustic bass harmonic exciter
    val sideHighShelfDb: Float = 0.0f,       // -6.0..+6.0 dB Mid-Side stereo air/presence EQ
    val replayGainMode: ReplayGainMode = ReplayGainMode.AUTO,
    val loudnessContourEnabled: Boolean = false, // Fletcher-Munson dynamic compensation at low volume
    val deEsserAmount: Float = 0.0f,         // 0.0..1.0 dynamic 6.5 kHz sibilance controller
    val subSonicFilterEnabled: Boolean = false, // 20 Hz 2nd-order Butterworth rumble HPF
    val bassMonoEnabled: Boolean = false,    // Mono < 120 Hz Side HPF for tight centered low-end
    val midSideBalance: Float = 0.0f         // -1.0 (Mid Focus) .. 0.0 (Neutral) .. +1.0 (Side Air)
) {
    companion object {
        val EQ_FREQUENCIES_HZ = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
        val EQ_LABELS = listOf("31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K")
        val FLAT_BANDS = List(10) { 0f }
        val DEFAULT_BANDS = FLAT_BANDS

        val DEFAULT_PARAMETRIC_BANDS = listOf(
            ParametricBand(freqHz = 60f, gainDb = 0f, q = 1.0f),
            ParametricBand(freqHz = 240f, gainDb = 0f, q = 1.2f),
            ParametricBand(freqHz = 1200f, gainDb = 0f, q = 1.4f),
            ParametricBand(freqHz = 3600f, gainDb = 0f, q = 1.8f),
            ParametricBand(freqHz = 9500f, gainDb = 0f, q = 1.4f)
        )

        val AUTO_EQ_PROFILES = listOf(
            AutoEqProfile(
                id = "none",
                name = "OFF / CUSTOM",
                category = "MANUAL",
                preampDb = 0f,
                bands = DEFAULT_PARAMETRIC_BANDS
            ),
            AutoEqProfile(
                id = "qcy_t13_pro",
                name = "QCY T13 PRO",
                category = "QCY TWS",
                preampDb = -2.2f,
                bands = listOf(
                    ParametricBand(42f, 1.6f, 0.85f),
                    ParametricBand(135f, -3.4f, 1.05f),
                    ParametricBand(2200f, 2.6f, 1.35f),
                    ParametricBand(6200f, -2.8f, 2.60f),
                    ParametricBand(11500f, 2.2f, 1.10f)
                )
            ),
            AutoEqProfile(
                id = "qcy_t13_anc",
                name = "QCY T13 / ANC",
                category = "QCY TWS",
                preampDb = -2.0f,
                bands = listOf(
                    ParametricBand(48f, 1.4f, 0.90f),
                    ParametricBand(165f, -3.0f, 1.15f),
                    ParametricBand(2500f, 2.2f, 1.40f),
                    ParametricBand(5800f, -2.4f, 2.40f),
                    ParametricBand(11000f, 1.8f, 1.15f)
                )
            ),
            AutoEqProfile(
                id = "qcy_melobuds",
                name = "QCY MELOBUDS / HT05",
                category = "QCY TWS",
                preampDb = -1.8f,
                bands = listOf(
                    ParametricBand(38f, 1.2f, 0.85f),
                    ParametricBand(145f, -2.6f, 1.10f),
                    ParametricBand(1900f, 2.0f, 1.30f),
                    ParametricBand(6600f, -2.2f, 2.50f),
                    ParametricBand(12500f, 1.9f, 1.10f)
                )
            ),
            AutoEqProfile(
                id = "harman_iem",
                name = "HARMAN IEM 2019",
                category = "IEM REF",
                preampDb = -2.0f,
                bands = listOf(
                    ParametricBand(55f, 3.5f, 0.8f),
                    ParametricBand(210f, -2.2f, 1.1f),
                    ParametricBand(1400f, 1.4f, 1.5f),
                    ParametricBand(3200f, 2.8f, 1.9f),
                    ParametricBand(8500f, -1.8f, 2.2f)
                )
            ),
            AutoEqProfile(
                id = "sony_xm5",
                name = "SONY WH-1000XM5",
                category = "ANC BT",
                preampDb = -2.5f,
                bands = listOf(
                    ParametricBand(95f, -4.2f, 0.85f),
                    ParametricBand(260f, -2.5f, 1.2f),
                    ParametricBand(1600f, 2.4f, 1.4f),
                    ParametricBand(3500f, 3.6f, 1.8f),
                    ParametricBand(9200f, 1.8f, 1.6f)
                )
            ),
            AutoEqProfile(
                id = "sony_wf1000xm5",
                name = "SONY WF-1000XM5",
                category = "TWS ANC",
                preampDb = -2.0f,
                bands = listOf(
                    ParametricBand(52f, 1.4f, 0.85f),
                    ParametricBand(175f, -2.8f, 1.10f),
                    ParametricBand(1700f, 1.8f, 1.45f),
                    ParametricBand(3400f, 2.4f, 1.85f),
                    ParametricBand(9600f, 1.9f, 1.35f)
                )
            ),
            AutoEqProfile(
                id = "galaxy_buds3_pro",
                name = "GALAXY BUDS3 PRO",
                category = "TWS",
                preampDb = -1.8f,
                bands = listOf(
                    ParametricBand(46f, 1.2f, 0.85f),
                    ParametricBand(195f, -1.9f, 1.15f),
                    ParametricBand(2100f, 1.5f, 1.50f),
                    ParametricBand(5400f, -2.6f, 2.50f),
                    ParametricBand(11200f, 1.6f, 1.20f)
                )
            ),
            AutoEqProfile(
                id = "galaxy_buds2_pro",
                name = "GALAXY BUDS2 PRO",
                category = "TWS",
                preampDb = -1.5f,
                bands = listOf(
                    ParametricBand(45f, 1.5f, 0.9f),
                    ParametricBand(220f, -1.4f, 1.2f),
                    ParametricBand(1800f, 1.2f, 1.6f),
                    ParametricBand(4800f, -2.4f, 2.4f),
                    ParametricBand(8200f, -3.0f, 2.8f)
                )
            ),
            AutoEqProfile(
                id = "redmi_buds_pro",
                name = "REDMI BUDS 5/6 PRO",
                category = "TWS",
                preampDb = -2.2f,
                bands = listOf(
                    ParametricBand(45f, 1.5f, 0.85f),
                    ParametricBand(155f, -3.2f, 1.05f),
                    ParametricBand(2300f, 2.3f, 1.40f),
                    ParametricBand(6000f, -2.5f, 2.40f),
                    ParametricBand(12000f, 2.0f, 1.15f)
                )
            ),
            AutoEqProfile(
                id = "airpods_pro_2",
                name = "AIRPODS PRO 2",
                category = "TWS",
                preampDb = -1.5f,
                bands = listOf(
                    ParametricBand(50f, 1.8f, 0.85f),
                    ParametricBand(280f, -1.8f, 1.1f),
                    ParametricBand(1200f, 1.0f, 1.5f),
                    ParametricBand(3100f, 2.1f, 2.0f),
                    ParametricBand(7500f, 1.6f, 1.7f)
                )
            ),
            AutoEqProfile(
                id = "senn_hd650",
                name = "SENNHEISER HD 650",
                category = "OPEN BACK",
                preampDb = -3.0f,
                bands = listOf(
                    ParametricBand(42f, 4.8f, 0.75f),
                    ParametricBand(180f, -1.8f, 1.0f),
                    ParametricBand(1100f, -0.8f, 1.5f),
                    ParametricBand(3400f, 1.6f, 1.8f),
                    ParametricBand(10500f, 2.4f, 1.2f)
                )
            ),
            AutoEqProfile(
                id = "beyer_dt770",
                name = "BEYER DT 770 PRO",
                category = "STUDIO",
                preampDb = -2.0f,
                bands = listOf(
                    ParametricBand(65f, 1.8f, 0.9f),
                    ParametricBand(210f, 2.4f, 1.4f),
                    ParametricBand(3800f, 2.2f, 2.0f),
                    ParametricBand(6100f, -3.5f, 3.2f),
                    ParametricBand(8600f, -5.2f, 3.6f)
                )
            ),
            AutoEqProfile(
                id = "moondrop_aria",
                name = "MOONDROP ARIA",
                category = "IEM",
                preampDb = -1.5f,
                bands = listOf(
                    ParametricBand(55f, 1.6f, 0.85f),
                    ParametricBand(180f, -1.2f, 1.1f),
                    ParametricBand(1500f, 0.8f, 1.4f),
                    ParametricBand(4600f, -1.5f, 2.5f),
                    ParametricBand(11500f, 2.0f, 1.5f)
                )
            )
        )

        fun findAutoEqProfile(id: String?): AutoEqProfile? =
            AUTO_EQ_PROFILES.firstOrNull { it.id == id }

        /**
         * Matches zero-permission Android `AudioDeviceInfo.productName` strings against
         * built-in acoustic AutoEQ profiles (with first-class QCY T13 Pro / QCY TWS support).
         */
        fun matchAccessoryAutoEqId(productName: String?): String? {
            val norm = productName?.trim()?.lowercase()?.replace(Regex("[^a-z0-9]+"), " ")?.trim()
                ?: return null
            if (norm.isEmpty()) return null
            return when {
                norm.contains("qcy") && (norm.contains("t13 pro") || norm.contains("t13pro")) -> "qcy_t13_pro"
                norm.contains("qcy") && norm.contains("t13") -> "qcy_t13_anc"
                norm.contains("qcy") && (norm.contains("melobuds") || norm.contains("melo") || norm.contains("ht05") || norm.contains("ht07") || norm.contains("ht08")) -> "qcy_melobuds"
                norm.contains("qcy") -> "qcy_t13_pro"
                norm.contains("buds3 pro") || norm.contains("buds 3 pro") -> "galaxy_buds3_pro"
                norm.contains("buds2 pro") || norm.contains("buds 2 pro") -> "galaxy_buds2_pro"
                norm.contains("redmi buds") || norm.contains("xiaomi buds") -> "redmi_buds_pro"
                norm.contains("wf 1000xm5") || norm.contains("wf1000xm5") -> "sony_wf1000xm5"
                norm.contains("airpods pro") -> "airpods_pro_2"
                norm.contains("xm5") -> "sony_xm5"
                else -> null
            }
        }

        /**
         * Exports the current Walkman EQ / Parametric configuration as a portable AutoEQ /
         * EqualizerAPO `.txt` profile string ready to share or re-import.
         */
        fun exportAutoEqText(config: DspConfig, profileName: String = "Walkman Custom"): String {
            val sb = StringBuilder()
            sb.appendLine("# Walkman DSP Profile: $profileName")
            sb.appendLine(String.format(java.util.Locale.US, "Preamp: %.1f dB", config.preampDb))
            if (config.parametricEnabled && config.parametricBands.any { it.enabled && kotlin.math.abs(it.gainDb) > 0.05f }) {
                config.parametricBands.forEachIndexed { idx, b ->
                    val state = if (b.enabled) "ON" else "OFF"
                    sb.appendLine(
                        String.format(
                            java.util.Locale.US,
                            "Filter %d: %s PK Fc %.0f Hz Gain %+.1f dB Q %.2f",
                            idx + 1,
                            state,
                            b.freqHz,
                            b.gainDb,
                            b.q
                        )
                    )
                }
            } else {
                config.bandGainsDb.forEachIndexed { idx, gain ->
                    val fc = EQ_FREQUENCIES_HZ.getOrElse(idx) { 1000 }
                    val state = if (config.eqEnabled && kotlin.math.abs(gain) > 0.05f) "ON" else "OFF"
                    sb.appendLine(
                        String.format(
                            java.util.Locale.US,
                            "Filter %d: %s PK Fc %d Hz Gain %+.1f dB Q 1.41",
                            idx + 1,
                            state,
                            fc,
                            gain
                        )
                    )
                }
            }
            return sb.toString().trimEnd()
        }

        /**
         * Parses standard AutoEQ / EqualizerAPO `.txt` files (e.g., `Filter 1: ON PK Fc 105 Hz Gain -3.2 dB Q 1.41`).
         */
        fun parseAutoEqText(rawText: String): Pair<Float?, List<ParametricBand>> {
            var preamp: Float? = null
            val parsed = mutableListOf<ParametricBand>()
            val preampRegex = Regex("""Preamp:\s*([+-]?\d+(?:\.\d+)?)\s*dB""", RegexOption.IGNORE_CASE)
            val filterRegex = Regex(
                """Filter\s+\d+:\s+(ON|OFF)\s+\w+\s+Fc\s+(\d+(?:\.\d+)?)\s*Hz\s+Gain\s+([+-]?\d+(?:\.\d+)?)\s*dB(?:\s+Q\s+(\d+(?:\.\d+)?))?""",
                RegexOption.IGNORE_CASE
            )
            rawText.lineSequence().forEach { line ->
                if (preamp == null) {
                    preampRegex.find(line)?.let { m ->
                        preamp = m.groupValues[1].toFloatOrNull()?.coerceIn(-12f, 6f)
                    }
                }
                filterRegex.find(line)?.let { m ->
                    if (parsed.size < 5) {
                        val on = m.groupValues[1].equals("ON", ignoreCase = true)
                        val fc = m.groupValues[2].toFloatOrNull()?.coerceIn(20f, 18000f) ?: return@let
                        val gain = m.groupValues[3].toFloatOrNull()?.coerceIn(-12f, 12f) ?: return@let
                        val q = m.groupValues.getOrNull(4)?.toFloatOrNull()?.coerceIn(0.3f, 8.0f) ?: 1.41f
                        parsed.add(ParametricBand(freqHz = fc, gainDb = gain, q = q, enabled = on))
                    }
                }
            }
            while (parsed.size < 5) {
                parsed.add(DEFAULT_PARAMETRIC_BANDS[parsed.size])
            }
            return preamp to parsed
        }

        val PRESETS = listOf(
            EqPreset(
                id = "flat",
                name = "STANDARD",
                tag = "STD",
                bandsDb = FLAT_BANDS,
                preampDb = 0f,
                stereoWidth = 1.0f,
                tapeWarmth = 0.0f
            ),
            EqPreset(
                id = "cyber_ref",
                name = "NIGHT CITY",
                tag = "V-CURVE",
                bandsDb = listOf(2.5f, 3.0f, 1.5f, 0.0f, -0.5f, 0.5f, 1.5f, 2.5f, 3.0f, 2.0f),
                preampDb = -1.5f,
                stereoWidth = 1.12f,
                tapeWarmth = 0.14f
            ),
            EqPreset(
                id = "katana_bass",
                name = "KATANA SUB",
                tag = "BASS",
                bandsDb = listOf(6.0f, 5.5f, 3.5f, 1.0f, -1.0f, 0.0f, 1.5f, 2.0f, 1.5f, 1.0f),
                preampDb = -2.5f,
                stereoWidth = 1.15f,
                tapeWarmth = 0.25f
            ),
            EqPreset(
                id = "replaced_tape",
                name = "REPLACED 84",
                tag = "ANALOG",
                bandsDb = listOf(2.0f, 3.0f, 2.5f, 1.5f, 0.5f, 0.0f, -0.5f, -1.5f, -2.5f, -3.5f),
                preampDb = -0.5f,
                stereoWidth = 0.96f,
                tapeWarmth = 0.48f
            ),
            EqPreset(
                id = "neon_club",
                name = "CHROME CLUB",
                tag = "PUNCH",
                bandsDb = listOf(4.5f, 4.0f, 1.0f, -1.5f, -2.0f, 0.5f, 2.5f, 4.0f, 4.5f, 3.5f),
                preampDb = -2.0f,
                stereoWidth = 1.32f,
                tapeWarmth = 0.10f
            ),
            EqPreset(
                id = "vocal_hud",
                name = "VOCAL CLARITY",
                tag = "MID",
                bandsDb = listOf(-1.5f, -1.0f, 0.0f, 1.5f, 3.0f, 3.5f, 3.0f, 1.5f, 0.5f, 0.0f),
                preampDb = -1.0f,
                stereoWidth = 1.04f,
                tapeWarmth = 0.05f
            )
        )
    }
}
