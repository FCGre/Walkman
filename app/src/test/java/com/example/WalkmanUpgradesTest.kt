package com.example

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.TrackTagOverrideHelper
import com.example.data.db.WalkmanDatabase
import com.example.data.db.WalkmanLibraryRepository
import com.example.model.AudioTrack
import com.example.model.DspConfig
import com.example.model.ParametricBand
import com.example.ui.components.NowPlayingCardRenderer
import com.example.ui.theme.BilingualTextRole
import com.example.ui.theme.BilingualTypography
import com.example.ui.theme.MichromaFontFamily
import com.example.ui.theme.MinecraftPixelFontFamily
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.PersianFontStyle
import com.example.ui.theme.ShareTechMonoFontFamily
import com.example.viewmodel.BatchMetadataSyncCoordinator
import com.example.viewmodel.LibraryRefreshCoordinator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WalkmanUpgradesTest {

    private fun sampleTrack(
        id: String,
        title: String = "Track $id",
        artist: String = "Artist $id",
        album: String = "Album",
        durationMs: Long = 180_000L,
        artworkUri: String? = "file:///cover/$id.jpg",
        formatLabel: String = "FLAC",
        sampleRateHz: Int = 48_000,
        bitDepth: Int = 24,
        bitrateKbps: Int = 1_411
    ): AudioTrack = AudioTrack(
        id = id,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        uri = "content://media/external/audio/media/$id",
        artworkUri = artworkUri,
        formatLabel = formatLabel,
        sampleRateHz = sampleRateHz,
        bitDepth = bitDepth,
        bitrateKbps = bitrateKbps,
        isLossless = formatLabel == "FLAC"
    )

    @Test
    fun `bilingual typography uses english fonts for pure latin strings in persian locale`() {
        assertTrue(BilingualTypography.isPureLatinOrNumeric("FLAC 48KHZ"))
        assertFalse(BilingualTypography.isPureLatinOrNumeric("شب‌های تهران"))
        assertFalse(BilingualTypography.isPureLatinOrNumeric("FLAC // شب‌های تهران"))

        val base = TextStyle(fontSize = 14.sp)
        val display = BilingualTypography.styleForText(base, "NIGHT CITY", BilingualTextRole.DISPLAY, isPersianLocale = true)
        val title = BilingualTypography.styleForText(base, "FLAC 96KHZ", BilingualTextRole.TITLE, isPersianLocale = true)
        val label = BilingualTypography.styleForText(base, "LOSSLESS", BilingualTextRole.LABEL, isPersianLocale = true)
        val mono = BilingualTypography.styleForText(base, "-14.2 LUFS", BilingualTextRole.MONO, isPersianLocale = true)

        assertEquals(OxaniumFontFamily, display.fontFamily)
        assertEquals(MichromaFontFamily, title.fontFamily)
        assertEquals(MinecraftPixelFontFamily, label.fontFamily)
        assertEquals(ShareTechMonoFontFamily, mono.fontFamily)
    }

    @Test
    fun `bilingual typography splits mixed persian and english text into distinct font spans`() {
        val annotated = BilingualTypography.buildBilingualText(
            text = "FLAC // شب‌های تهران 24bit",
            role = BilingualTextRole.TITLE,
            persianStyle = PersianFontStyle.PIXEL
        )
        assertEquals("FLAC // شب‌های تهران 24bit", annotated.text)
        assertTrue("Expected multiple script font spans", annotated.spanStyles.size >= 3)
        val families = annotated.spanStyles.mapNotNull { it.item.fontFamily }.toSet()
        assertTrue("Expected English Michroma font family in mixed string", MichromaFontFamily in families)
    }

    @Test
    fun `library refresh coordinator computes added removed and modified deltas`() {
        val t1 = sampleTrack("1", title = "One")
        val t2 = sampleTrack("2", title = "Two")
        val t2Edited = sampleTrack("2", title = "Two (Remaster)")
        val t3 = sampleTrack("3", title = "Three")

        val delta = LibraryRefreshCoordinator.computeDelta(
            previous = listOf(t1, t2),
            next = listOf(t2Edited, t3)
        )
        assertEquals(setOf("3"), delta.addedIds)
        assertEquals(setOf("1"), delta.removedIds)
        assertEquals(setOf("2"), delta.modifiedIds)
        assertTrue(delta.hasChanges)

        val updatedQueue = LibraryRefreshCoordinator.buildUpdatedQueueIds(
            existingQueueIds = listOf("1", "2"),
            previousTracks = listOf(t1, t2),
            mergedTracks = listOf(t2Edited, t3),
            delta = delta
        )
        assertEquals(listOf("2", "3"), updatedQueue)

        val faBanner = LibraryRefreshCoordinator.buildStatusBanner(
            delta = delta,
            totalTracks = 2,
            hasPermission = true,
            silentBackground = false,
            currentBanner = null,
            isPersian = true
        )
        assertEquals("+1 آهنگ جدید اضافه شد", faBanner)

        val enBanner = LibraryRefreshCoordinator.buildStatusBanner(
            delta = delta,
            totalTracks = 2,
            hasPermission = true,
            silentBackground = false,
            currentBanner = null,
            isPersian = false
        )
        assertEquals("+1 NEW TRACK ADDED", enBanner)
    }

    @Test
    fun `now playing poster renderer creates valid 1080x1350 bitmap for rtl and eq curve`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val track = sampleTrack(
            id = "42",
            title = "شب‌های سایبرپانک // Night Drive",
            artist = "داریوش و Kaveh",
            album = "Tokyo Cassette",
            artworkUri = null,
            formatLabel = "FLAC",
            sampleRateHz = 96_000,
            bitDepth = 24,
            bitrateKbps = 2_880
        )
        val dsp = DspConfig(
            pureDirectBypass = false,
            eqEnabled = true,
            parametricEnabled = true,
            parametricBands = listOf(
                ParametricBand(freqHz = 80f, gainDb = 3.5f, q = 0.8f, enabled = true),
                ParametricBand(freqHz = 3000f, gainDb = -2.0f, q = 1.4f, enabled = true)
            )
        )
        val palette = NowPlayingCardRenderer.PosterPalette(
            bg = Color(0xFF0A0B0F),
            panel = Color(0xFF141821),
            primary = Color(0xFFF3E600),
            secondary = Color(0xFF00F0FF),
            text = Color(0xFFF4F6FA),
            muted = Color(0xFF8A94A6),
            border = Color(0xFF2B3242)
        )

        val bmp = NowPlayingCardRenderer.renderBitmap(
            context = context,
            track = track,
            dspConfig = dsp,
            momentaryLufs = -13.4f,
            palette = palette
        )
        assertEquals(1080, bmp.width)
        assertEquals(1350, bmp.height)
        bmp.recycle()
    }

    @Test
    fun `batch metadata sync coordinator detects missing artwork or unknown artist`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, WalkmanDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val coordinator = BatchMetadataSyncCoordinator(context, WalkmanLibraryRepository(db.walkmanDao()))
            assertTrue(coordinator.needsArtworkOrMetadata(sampleTrack("1", artworkUri = null)))
            assertTrue(coordinator.needsArtworkOrMetadata(sampleTrack("2", artworkUri = TrackTagOverrideHelper.CLEAR_ARTWORK_SENTINEL)))
            assertTrue(coordinator.needsArtworkOrMetadata(sampleTrack("3", artworkUri = "embedded_art://3")))
            assertTrue(coordinator.needsArtworkOrMetadata(sampleTrack("4", artist = "<unknown>")))
            assertFalse(coordinator.needsArtworkOrMetadata(sampleTrack("5", artist = "Daft Punk", artworkUri = "file:///local/5.jpg")))
        } finally {
            db.close()
        }
    }

    @Test
    fun `bilingual typography body roles match KuroDeckTypography english fonts exactly`() {
        val base = TextStyle(fontSize = 18.sp)
        val body = BilingualTypography.styleForText(base, "SYSTEM READY", BilingualTextRole.BODY, isPersianLocale = true)
        val bodySmall = BilingualTypography.styleForText(base, "FLAC 24-BIT", BilingualTextRole.BODY_SMALL, isPersianLocale = true)
        val title = BilingualTypography.styleForText(TextStyle(fontSize = 15.sp), "NIGHT DRIVE", BilingualTextRole.TITLE, isPersianLocale = true)

        assertEquals(com.example.ui.theme.TerminalPixelFontFamily, body.fontFamily)
        assertEquals(com.example.ui.theme.RajdhaniFontFamily, bodySmall.fontFamily)
        assertEquals(18.sp, body.fontSize)
        assertEquals(15.sp, title.fontSize)
        assertEquals(0.25.sp, title.letterSpacing)
    }

    @Test
    fun `replay gain scanner computes clamped gain adjustment from energy`() {
        val loud = com.example.audio.ReplayGainScanner.computeGainFromEnergy(
            meanSquareEnergy = 0.25,
            peakLinear = 0.95
        )
        assertTrue("Loud track should receive negative ReplayGain", loud.replayGainDb < 0f)
        assertTrue(loud.replayGainDb in -18f..12f)
        assertTrue(loud.truePeakDbfs <= 0f)

        val quiet = com.example.audio.ReplayGainScanner.computeGainFromEnergy(
            meanSquareEnergy = 0.0001,
            peakLinear = 0.08
        )
        assertTrue("Quiet track should receive positive ReplayGain", quiet.replayGainDb > 0f)
        assertTrue(quiet.replayGainDb in -18f..12f)
    }

    @Test
    fun `app container initializes shared repositories cleanly`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val container = com.example.di.WalkmanAppContainer(app)
        org.junit.Assert.assertNotNull(container.libraryRepository)
        org.junit.Assert.assertNotNull(container.preferences)
        org.junit.Assert.assertNotNull(container.batchMetadataSyncCoordinator)
    }
}
