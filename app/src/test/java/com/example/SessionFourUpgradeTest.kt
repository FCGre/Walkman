package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.audio.DcBlockerAndSubSonicStage
import com.example.audio.PhaseCorrelationEstimator
import com.example.audio.SleepFadeCurve
import com.example.audio.SleepTimerFadeMath
import com.example.data.AppSettings
import com.example.data.DuplicateTrackFinder
import com.example.data.WalkmanBackupManager
import com.example.data.WalkmanBackupPayload
import com.example.model.AudioTrack
import com.example.model.DspConfig
import com.example.model.NeoThemeMode
import com.example.model.TrackBookmark
import com.example.model.UserPlaylist
import com.example.ui.components.PhaseCorrelationMeter
import com.example.ui.components.QueueHistorySection
import com.example.ui.components.VaultDuplicatesDialog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SessionFourUpgradeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleTrack(
        id: String,
        title: String = "Neon Drift",
        artist: String = "Kuro",
        durationMs: Long = 240_000L,
        formatLabel: String = "FLAC",
        sampleRateHz: Int = 96_000,
        bitDepth: Int = 24,
        bitrateKbps: Int = 2400,
        isLossless: Boolean = true,
        artworkUri: String? = null
    ) = AudioTrack(
        id = id,
        title = title,
        artist = artist,
        album = "Night City",
        uri = "content://media/$id",
        durationMs = durationMs,
        formatLabel = formatLabel,
        sampleRateHz = sampleRateHz,
        bitDepth = bitDepth,
        bitrateKbps = bitrateKbps,
        isLossless = isLossless,
        artworkUri = artworkUri
    )

    @Test
    fun stringsEnFa_haveFullKeyAndFormatParity() {
        val enFile = listOf(
            File("src/main/res/values/strings.xml"),
            File("app/src/main/res/values/strings.xml")
        ).firstOrNull { it.exists() } ?: error("Could not locate values/strings.xml")

        val faFile = listOf(
            File("src/main/res/values-fa/strings.xml"),
            File("app/src/main/res/values-fa/strings.xml")
        ).firstOrNull { it.exists() } ?: error("Could not locate values-fa/strings.xml")

        fun parseStrings(file: File): Map<String, String> {
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            val nodes = doc.getElementsByTagName("string")
            val map = linkedMapOf<String, String>()
            for (i in 0 until nodes.length) {
                val el = nodes.item(i)
                val name = el.attributes?.getNamedItem("name")?.nodeValue ?: continue
                map[name] = el.textContent ?: ""
            }
            return map
        }

        val formatRegex = Regex("%(?:\\d+\\$)?[sdfoxeg]")
        val en = parseStrings(enFile)
        val fa = parseStrings(faFile)

        val missingInFa = en.keys - fa.keys
        val extraInFa = fa.keys - en.keys
        assertTrue("Missing keys in values-fa: $missingInFa", missingInFa.isEmpty())
        assertTrue("Extra keys in values-fa: $extraInFa", extraInFa.isEmpty())

        val mismatchedFormats = en.keys.filter { key ->
            val enFmt = formatRegex.findAll(en.getValue(key)).map { it.value }.sorted().toList()
            val faFmt = formatRegex.findAll(fa.getValue(key)).map { it.value }.sorted().toList()
            enFmt != faFmt
        }
        assertTrue("Format specifier mismatches in FA: $mismatchedFormats", mismatchedFormats.isEmpty())
    }

    @Test
    fun dcBlockerAndSubSonic_removesDcAndSurvivesNaNInf() {
        val stage = DcBlockerAndSubSonicStage(48_000)
        // Settle a constant DC offset (+0.5)
        var last = 0f
        repeat(8000) {
            last = stage.processLeft(0.5f, enableSubSonic = false)
        }
        assertTrue("Expected DC offset near 0, got $last", abs(last) < 0.05f)

        // Feed NaN and Infinity and ensure outputs stay finite
        val nanOut = stage.processLeft(Float.NaN, enableSubSonic = true)
        val infOut = stage.processLeft(Float.POSITIVE_INFINITY, enableSubSonic = true)
        val negInfOut = stage.processLeft(Float.NEGATIVE_INFINITY, enableSubSonic = true)
        assertTrue(nanOut.isFinite())
        assertTrue(infOut.isFinite())
        assertTrue(negInfOut.isFinite())

        // Verify 10 Hz sub-sonic rumble is heavily attenuated compared to 200 Hz tone
        stage.reset()
        var max10Hz = 0f
        repeat(24_000) { i ->
            val x = sin(2.0 * PI * 10.0 * i / 48_000.0).toFloat() * 0.5f
            val y = stage.processLeft(x, enableSubSonic = true)
            if (i > 12_000) max10Hz = maxOf(max10Hz, abs(y))
        }
        stage.reset()
        var max200Hz = 0f
        repeat(4_800) { i ->
            val x = sin(2.0 * PI * 200.0 * i / 48_000.0).toFloat() * 0.5f
            val y = stage.processLeft(x, enableSubSonic = true)
            if (i > 2_400) max200Hz = maxOf(max200Hz, abs(y))
        }
        assertTrue("Expected 10Hz ($max10Hz) well below 200Hz ($max200Hz)", max10Hz < max200Hz * 0.35f)
    }

    @Test
    fun phaseCorrelationEstimator_matchesInPhaseAntiPhaseAndSilence() {
        val est = PhaseCorrelationEstimator()
        assertEquals(0f, est.updateBlock(FloatArray(64) { 0f }, FloatArray(64) { 0f }, 64), 0.01f)
        val pos = FloatArray(256) { 0.5f }
        val neg = FloatArray(256) { -0.5f }
        repeat(8) { est.updateBlock(pos, pos, pos.size) }
        assertTrue(est.current() > 0.9f)

        val anti = PhaseCorrelationEstimator()
        repeat(8) { anti.updateBlock(pos, neg, pos.size) }
        assertTrue(anti.current() < -0.9f)
    }

    @Test
    fun sleepTimerFadeMath_linearAndLogarithmicBounds() {
        assertEquals(0f, SleepTimerFadeMath.computeGain(0f, SleepFadeCurve.LINEAR), 0.0001f)
        assertEquals(1f, SleepTimerFadeMath.computeGain(1f, SleepFadeCurve.LOGARITHMIC), 0.0001f)
        assertEquals(0.5f, SleepTimerFadeMath.computeGain(0.5f, SleepFadeCurve.LINEAR), 0.001f)
        val logMid = SleepTimerFadeMath.computeGain(0.5f, SleepFadeCurve.LOGARITHMIC)
        assertTrue("Log fade at 0.5 ($logMid) should be softer than linear 0.5", logMid < 0.5f && logMid > 0.1f)
    }

    @Test
    fun backupManagerV3_roundTripAndCorruptJsonHandling() {
        val slotA = DspConfig(eqPresetId = "rock", preampDb = -2.5f, subSonicFilterEnabled = true)
        val slotB = DspConfig(eqPresetId = "vocal", preampDb = 1.0f, subSonicFilterEnabled = false)
        val payload = WalkmanBackupPayload(
            dspConfig = slotA,
            themeMode = NeoThemeMode.CYBERPUNK,
            appSettings = AppSettings(),
            favoriteIds = setOf("t1", "t2"),
            playlists = listOf(UserPlaylist(id = "pl1", name = "Synth", trackIds = listOf("t1"))),
            bookmarks = listOf(TrackBookmark(id = "b1", trackId = "t1", positionMs = 45_000L, label = "Solo")),
            tagOverrides = emptyMap(),
            excludedFolders = setOf("WhatsApp Audio"),
            minTrackDurationSec = 30,
            shuffleEnabled = true,
            repeatMode = 2,
            dspSlotA = slotA,
            dspSlotB = slotB,
            activeDspSlot = "A",
            perTrackSpeedMap = mapOf("t1" to 1.25f),
            perTrackPresetMap = mapOf("t1" to "rock"),
            lyricFontScale = 1.3f,
            lyricHighContrast = true,
            savedAbLoops = mapOf("t1" to (12_000L to 34_000L)),
            sleepFadeCurveId = "linear"
        )

        val json = WalkmanBackupManager.serialize(payload)
        val restored = WalkmanBackupManager.deserialize(json)
        assertNotNull(restored)
        assertEquals(true, restored!!.dspConfig.subSonicFilterEnabled)
        assertEquals("A", restored.activeDspSlot)
        assertEquals("rock", restored.dspSlotA?.eqPresetId)
        assertEquals("vocal", restored.dspSlotB?.eqPresetId)
        assertEquals(1.25f, restored.perTrackSpeedMap["t1"] ?: 0f, 0.001f)
        assertEquals("rock", restored.perTrackPresetMap["t1"])
        assertEquals(1.3f, restored.lyricFontScale, 0.001f)
        assertTrue(restored.lyricHighContrast)
        assertEquals(12_000L to 34_000L, restored.savedAbLoops["t1"])
        assertEquals("linear", restored.sleepFadeCurveId)

        assertNull(WalkmanBackupManager.deserialize("{broken-json"))
    }

    @Test
    fun duplicateTrackFinder_groupsNearDuplicatesAndRanksBestFirst() {
        val flacBest = sampleTrack(
            id = "best",
            title = "Midnight Run",
            artist = "Kuro",
            durationMs = 200_000L,
            formatLabel = "FLAC",
            sampleRateHz = 96_000,
            bitDepth = 24,
            isLossless = true,
            artworkUri = "file://cover.jpg"
        )
        val mp3Dup = sampleTrack(
            id = "dup1",
            title = "midnight  run!",
            artist = "kuro",
            durationMs = 201_800L,
            formatLabel = "MP3",
            sampleRateHz = 44_100,
            bitDepth = 16,
            bitrateKbps = 320,
            isLossless = false
        )
        val unique = sampleTrack(
            id = "uniq",
            title = "Other Track",
            artist = "Someone",
            durationMs = 180_000L
        )
        val groups = DuplicateTrackFinder.findGroups(listOf(mp3Dup, flacBest, unique))
        assertEquals(1, groups.size)
        assertEquals("best", groups.first().bestTrack.id)
        assertEquals(listOf("dup1"), groups.first().duplicates.map { it.id })
    }

    @Test
    fun phaseCorrelationMeter_displaysValue() {
        composeRule.setContent {
            PhaseCorrelationMeter(overrideCorrelation = -0.65f)
        }
        composeRule.onNodeWithTag("phase_correlation_meter").assertIsDisplayed()
        composeRule.onNodeWithTag("phase_correlation_value").assertIsDisplayed()
    }

    @Test
    fun vaultDuplicatesDialog_cleanAllInvokesCallback() {
        val best = sampleTrack(id = "a", formatLabel = "FLAC", isLossless = true)
        val dup = sampleTrack(id = "b", formatLabel = "MP3", isLossless = false, bitrateKbps = 128)
        val groups = DuplicateTrackFinder.findGroups(listOf(best, dup))
        var deletedCount = 0
        composeRule.setContent {
            VaultDuplicatesDialog(
                groups = groups,
                onDeleteExtras = { deletedCount = it.size },
                onPlayTrack = {},
                onDismiss = {}
            )
        }
        composeRule.onNodeWithTag("vault_dups_delete_all_btn").performClick()
        assertEquals(1, deletedCount)
    }

    @Test
    fun queueHistorySection_restoreAndRecentPlayWork() {
        val tr = sampleTrack(id = "r1", title = "Cyber Ghost")
        var restored = false
        var playedId: String? = null
        composeRule.setContent {
            QueueHistorySection(
                canRestoreClearedQueue = true,
                clearedQueueCount = 5,
                recentTracks = listOf(tr),
                onRestoreClearedQueue = { restored = true },
                onPlayRecent = { playedId = it.id }
            )
        }
        composeRule.onNodeWithTag("queue_restore_cleared_btn").performClick()
        assertTrue(restored)
        composeRule.onNodeWithText("Cyber Ghost").performClick()
        assertEquals("r1", playedId)
    }
}
