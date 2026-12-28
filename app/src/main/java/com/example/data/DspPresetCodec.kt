package com.example.data

import com.example.model.DspConfig
import com.example.model.ParametricBand
import com.example.model.ReplayGainMode
import org.json.JSONArray
import org.json.JSONObject

/**
 * Portable full-featured JSON codec for exporting and importing complete Walkman DSP presets
 * (10-band GEQ, 5-band Parametric EQ, analog stage, stereo M/S & Bass Mono, tone & dynamics).
 */
object DspPresetCodec {

    const val SCHEMA_VERSION = 1
    const val MIME_TYPE = "application/json"

    data class DecodedPreset(
        val name: String,
        val config: DspConfig
    )

    fun encode(config: DspConfig, presetName: String = "Walkman DSP Preset"): String {
        val cleanName = presetName.trim().ifBlank { "Walkman DSP Preset" }.take(64)
        val root = JSONObject().apply {
            put("schema", "walkman_dsp_preset")
            put("version", SCHEMA_VERSION)
            put("name", cleanName)
            put("eqEnabled", config.eqEnabled)
            put("eqPresetId", config.eqPresetId)
            put("preampDb", config.preampDb.toDouble())
            put("bandGainsDb", JSONArray().apply {
                config.bandGainsDb.forEach { put(it.toDouble()) }
            })
            put("parametricEnabled", config.parametricEnabled)
            put("autoEqProfileId", config.autoEqProfileId)
            put("parametricBands", JSONArray().apply {
                config.parametricBands.forEach { b ->
                    put(JSONObject().apply {
                        put("freqHz", b.freqHz.toDouble())
                        put("gainDb", b.gainDb.toDouble())
                        put("q", b.q.toDouble())
                        put("enabled", b.enabled)
                    })
                }
            })
            put("stereoWidth", config.stereoWidth.toDouble())
            put("channelBalance", config.channelBalance.toDouble())
            put("midSideBalance", config.midSideBalance.toDouble())
            put("bassMonoEnabled", config.bassMonoEnabled)
            put("monoDownmix", config.monoDownmix)
            put("tapeWarmth", config.tapeWarmth.toDouble())
            put("subBassExciter", config.subBassExciter.toDouble())
            put("sideHighShelfDb", config.sideHighShelfDb.toDouble())
            put("crossfeedAmount", config.crossfeedAmount.toDouble())
            put("deEsserAmount", config.deEsserAmount.toDouble())
            put("loudnessContourEnabled", config.loudnessContourEnabled)
            put("subSonicFilterEnabled", config.subSonicFilterEnabled)
            put("softClipLimiter", config.softClipLimiter)
            put("nightModeDrc", config.nightModeDrc)
            put("replayGainMode", config.replayGainMode.name)
            put("pureDirectBypass", config.pureDirectBypass)
        }
        return root.toString(2)
    }

    /**
     * Parses a JSON preset string and merges it safely onto [baseConfig], validating schema
     * and clamping every numerical parameter to safe DSP bounds.
     * Returns null if the input is malformed or not a Walkman DSP preset JSON.
     */
    fun decode(rawJson: String, baseConfig: DspConfig = DspConfig()): DecodedPreset? {
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("{")) return null
        val obj = try {
            JSONObject(trimmed)
        } catch (_: Exception) {
            return null
        }

        val schema = obj.optString("schema", "")
        if (schema.isNotEmpty() && schema != "walkman_dsp_preset") return null
        val hasDspKeys = obj.has("bandGainsDb") || obj.has("parametricBands") || obj.has("preampDb")
        if (!hasDspKeys) return null

        val name = obj.optString("name", "Imported Preset")
            .trim()
            .ifBlank { "Imported Preset" }
            .take(64)

        val eqArr = obj.optJSONArray("bandGainsDb")
        val eqBands = if (eqArr != null && eqArr.length() > 0) {
            List(DspConfig.EQ_LABELS.size) { i ->
                if (i < eqArr.length()) eqArr.optDouble(i, 0.0).toFloat().coerceIn(-12f, 12f)
                else 0f
            }
        } else {
            baseConfig.bandGainsDb
        }

        val paraArr = obj.optJSONArray("parametricBands")
        val paraBands = if (paraArr != null && paraArr.length() > 0) {
            val count = minOf(paraArr.length(), 5)
            val parsed = mutableListOf<ParametricBand>()
            for (i in 0 until count) {
                val b = paraArr.optJSONObject(i) ?: continue
                parsed.add(
                    ParametricBand(
                        freqHz = b.optDouble("freqHz", 1000.0).toFloat().coerceIn(20f, 18000f),
                        gainDb = b.optDouble("gainDb", 0.0).toFloat().coerceIn(-12f, 12f),
                        q = b.optDouble("q", 1.4).toFloat().coerceIn(0.3f, 8.0f),
                        enabled = b.optBoolean("enabled", true)
                    )
                )
            }
            if (parsed.isEmpty()) baseConfig.parametricBands else parsed
        } else {
            baseConfig.parametricBands
        }

        val rgModeName = obj.optString("replayGainMode", baseConfig.replayGainMode.name)
        val rgMode = ReplayGainMode.entries.firstOrNull { it.name.equals(rgModeName, ignoreCase = true) }
            ?: baseConfig.replayGainMode

        val decoded = baseConfig.copy(
            eqEnabled = obj.optBoolean("eqEnabled", baseConfig.eqEnabled),
            eqPresetId = obj.optString("eqPresetId", obj.optString("activePresetId", "custom")).ifBlank { "custom" },
            preampDb = obj.optDouble("preampDb", baseConfig.preampDb.toDouble()).toFloat().coerceIn(-12f, 6f),
            bandGainsDb = eqBands,
            parametricEnabled = obj.optBoolean("parametricEnabled", baseConfig.parametricEnabled),
            autoEqProfileId = obj.optString("autoEqProfileId", baseConfig.autoEqProfileId).ifBlank { "custom" },
            parametricBands = paraBands,
            stereoWidth = obj.optDouble("stereoWidth", baseConfig.stereoWidth.toDouble()).toFloat().coerceIn(0f, 2f),
            channelBalance = obj.optDouble("channelBalance", baseConfig.channelBalance.toDouble()).toFloat().coerceIn(-1f, 1f),
            midSideBalance = obj.optDouble("midSideBalance", baseConfig.midSideBalance.toDouble()).toFloat().coerceIn(-1f, 1f),
            bassMonoEnabled = obj.optBoolean("bassMonoEnabled", baseConfig.bassMonoEnabled),
            monoDownmix = obj.optBoolean("monoDownmix", baseConfig.monoDownmix),
            tapeWarmth = obj.optDouble("tapeWarmth", baseConfig.tapeWarmth.toDouble()).toFloat().coerceIn(0f, 1f),
            subBassExciter = obj.optDouble("subBassExciter", baseConfig.subBassExciter.toDouble()).toFloat().coerceIn(0f, 1f),
            sideHighShelfDb = obj.optDouble("sideHighShelfDb", baseConfig.sideHighShelfDb.toDouble()).toFloat().coerceIn(-6f, 6f),
            crossfeedAmount = obj.optDouble("crossfeedAmount", baseConfig.crossfeedAmount.toDouble()).toFloat().coerceIn(0f, 1f),
            deEsserAmount = obj.optDouble("deEsserAmount", baseConfig.deEsserAmount.toDouble()).toFloat().coerceIn(0f, 1f),
            loudnessContourEnabled = obj.optBoolean("loudnessContourEnabled", baseConfig.loudnessContourEnabled),
            subSonicFilterEnabled = obj.optBoolean("subSonicFilterEnabled", baseConfig.subSonicFilterEnabled),
            softClipLimiter = obj.optBoolean("softClipLimiter", obj.optBoolean("limiterEnabled", baseConfig.softClipLimiter)),
            nightModeDrc = obj.optBoolean("nightModeDrc", obj.optBoolean("nightModeDrcEnabled", baseConfig.nightModeDrc)),
            replayGainMode = rgMode,
            pureDirectBypass = obj.optBoolean("pureDirectBypass", false)
        )
        return DecodedPreset(name = name, config = decoded)
    }

    /**
     * Pure helper determining whether a parametric band index is effectively active
     * given non-destructive per-band solo & mute bitmasks.
     */
    fun isParametricBandActive(
        bandIndex: Int,
        bandEnabled: Boolean,
        soloMask: Int,
        muteMask: Int
    ): Boolean {
        if (!bandEnabled) return false
        val bit = 1 shl bandIndex
        if (soloMask != 0) return (soloMask and bit) != 0
        return (muteMask and bit) == 0
    }
}
