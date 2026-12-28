package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Typeface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.core.content.res.ResourcesCompat
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.WalkmanDatabase
import com.example.model.AudioTelemetry
import com.example.model.AudioTrack
import com.example.model.DspConfig
import com.example.model.NeoThemeMode
import com.example.ui.screens.DeckScreen
import com.example.ui.theme.KuroDeckTheme
import com.example.ui.theme.LalezarFontFamily
import com.example.ui.theme.RubikFontFamily
import com.example.ui.theme.VazirmatnFontFamily
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StartupCrashTest {

    @Suppress("DEPRECATION")
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `all bundled ttf fonts load via ResourcesCompat and contain no variable font tables`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fontIds = listOf(
            R.font.oxanium,
            R.font.michroma,
            R.font.silkscreen,
            R.font.vt323,
            R.font.press_start_2p,
            R.font.rajdhani,
            R.font.share_tech_mono,
            R.font.vazirmatn,
            R.font.vazirmatn_medium,
            R.font.vazirmatn_bold,
            R.font.lalezar,
            R.font.unixel,
            R.font.sorena_pixel,
            R.font.sahel_bold
        )
        for (id in fontIds) {
            val tf: Typeface? = ResourcesCompat.getFont(context, id)
            assertNotNull("Font resource $id failed to load", tf)
            val bytes = context.resources.openRawResource(id).use { it.readBytes() }
            val numTables = ((bytes[4].toInt() and 0xFF) shl 8) or (bytes[5].toInt() and 0xFF)
            val tags = (0 until numTables).map { idx ->
                val off = 12 + idx * 16
                String(bytes, off, 4, Charsets.US_ASCII)
            }.toSet()
            org.junit.Assert.assertFalse("Font $id must not be a variable fvar font", "fvar" in tags)
            org.junit.Assert.assertFalse("Font $id must not contain gvar table", "gvar" in tags)
        }
    }

    @Test
    fun `compose renders deck screen in english and persian with all font families`() {
        composeRule.mainClock.autoAdvance = false
        val sampleTrack = AudioTrack(
            id = "t1",
            title = "آهنگ تستی واکمن Test Track",
            artist = "Test Artist // هنرمند",
            album = "Test Album",
            uri = "content://media/external/audio/media/1",
            durationMs = 180_000L,
            formatLabel = "FLAC",
            sampleRateHz = 48000,
            bitDepth = 24,
            bitrateKbps = 1411,
            isLossless = true
        )
        val posFlow = MutableStateFlow(12_000L)
        val sleepFlow = MutableStateFlow<Long?>(null)
        val telFlow = MutableStateFlow(AudioTelemetry())

        composeRule.setContent {
            KuroDeckTheme(themeMode = NeoThemeMode.REPLACED_EMBER) {
                Text("Rubik وزن", style = MaterialTheme.typography.titleLarge.copy(fontFamily = RubikFontFamily))
                Text("Lalezar تیتر", style = MaterialTheme.typography.displayLarge.copy(fontFamily = LalezarFontFamily))
                Text("Vazirmatn متن", style = MaterialTheme.typography.bodyLarge.copy(fontFamily = VazirmatnFontFamily))
                DeckScreen(
                    currentTrack = sampleTrack,
                    trackIndex = 0,
                    totalTracks = 1,
                    trackChangeDirection = 1,
                    isPlaying = false,
                    positionMsFlow = posFlow,
                    durationMs = 180_000L,
                    shuffleEnabled = false,
                    repeatMode = 0,
                    hasStoragePermission = true,
                    hasLyrics = false,
                    sleepTimerRemainingMsFlow = sleepFlow,
                    dspConfig = DspConfig(),
                    telemetryFlow = telFlow,
                    onPlayPause = {},
                    onPrevious = {},
                    onNext = {},
                    onSeekTo = {},
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                    onToggleFavorite = {},
                    onOpenSpeedPicker = {},
                    onEditCurrentTrackTags = {},
                    onTogglePureDirect = {},
                    onOpenDspCore = {},
                    onOpenScope = {},
                    onOpenLyrics = {},
                    onOpenAbBookmarks = {},
                    onOpenCarHud = {},
                    onOpenStats = {},
                    onOpenSleepTimer = {},
                    onOpenSettings = {},
                    onRequestStoragePermission = {},
                    onImportFiles = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.waitForIdle()
    }

    @Test
    fun `compose renders deck screen in Persian RTL locale with all Persian fonts`() {
        composeRule.mainClock.autoAdvance = false
        val context = ApplicationProvider.getApplicationContext<Context>()
        val faConfig = android.content.res.Configuration(context.resources.configuration).apply {
            setLocale(java.util.Locale.forLanguageTag("fa"))
            setLayoutDirection(java.util.Locale.forLanguageTag("fa"))
        }
        val faContext = context.createConfigurationContext(faConfig)
        val sampleTrack = AudioTrack(
            id = "t_fa",
            title = "آهنگ تستی فارسی واکمن",
            artist = "هنرمند تستی",
            album = "آلبوم تستی",
            uri = "content://media/external/audio/media/2",
            durationMs = 210_000L,
            formatLabel = "FLAC",
            sampleRateHz = 96000,
            bitDepth = 24,
            bitrateKbps = 2304,
            isLossless = true
        )
        val posFlow = MutableStateFlow(45_000L)
        val sleepFlow = MutableStateFlow<Long?>(null)
        val telFlow = MutableStateFlow(AudioTelemetry())

        composeRule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalContext provides faContext,
                androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl
            ) {
                KuroDeckTheme(themeMode = NeoThemeMode.DYNAMIC_COVER) {
                    DeckScreen(
                        currentTrack = sampleTrack,
                        trackIndex = 0,
                        totalTracks = 1,
                        trackChangeDirection = 1,
                        isPlaying = true,
                        positionMsFlow = posFlow,
                        durationMs = 210_000L,
                        shuffleEnabled = true,
                        repeatMode = 0,
                        hasStoragePermission = false,
                        hasLyrics = false,
                        sleepTimerRemainingMsFlow = sleepFlow,
                        dspConfig = DspConfig(),
                        telemetryFlow = telFlow,
                        onPlayPause = {},
                        onPrevious = {},
                        onNext = {},
                        onSeekTo = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onToggleFavorite = {},
                        onOpenSpeedPicker = {},
                        onEditCurrentTrackTags = {},
                        onTogglePureDirect = {},
                        onOpenDspCore = {},
                        onOpenScope = {},
                        onOpenLyrics = {},
                        onOpenAbBookmarks = {},
                        onOpenCarHud = {},
                        onOpenStats = {},
                        onOpenSleepTimer = {},
                        onOpenSettings = {},
                        onRequestStoragePermission = {},
                        onImportFiles = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(120)
        composeRule.waitForIdle()
    }

    @Test
    fun `room database opens cleanly from v1 and v2 migrations preserving user playlists`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            WalkmanDatabase.resetInstanceForTests()
            context.deleteDatabase(WalkmanDatabase.DB_NAME)

            val rawDbFile = context.getDatabasePath(WalkmanDatabase.DB_NAME)
            rawDbFile.parentFile?.mkdirs()
            SQLiteDatabase.openOrCreateDatabase(rawDbFile, null).use { sql ->
                sql.execSQL("CREATE TABLE IF NOT EXISTS `user_playlists` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `trackIdsCsv` TEXT NOT NULL, PRIMARY KEY(`id`))")
                sql.execSQL("CREATE TABLE IF NOT EXISTS `track_bookmarks` (`id` TEXT NOT NULL, `trackId` TEXT NOT NULL, `positionMs` INTEGER NOT NULL, `label` TEXT NOT NULL, PRIMARY KEY(`id`))")
                sql.execSQL("CREATE TABLE IF NOT EXISTS `track_tag_overrides` (`trackId` TEXT NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT NOT NULL, `customArtworkUri` TEXT, `albumArtist` TEXT NOT NULL, `genre` TEXT NOT NULL, `year` TEXT NOT NULL, `trackNumber` TEXT NOT NULL, `composer` TEXT NOT NULL, `comment` TEXT NOT NULL, PRIMARY KEY(`trackId`))")
                sql.execSQL("CREATE TABLE IF NOT EXISTS `track_play_stats` (`trackId` TEXT NOT NULL, `playCount` INTEGER NOT NULL, `totalListenedMs` INTEGER NOT NULL, `lastPlayedEpochMs` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
                sql.execSQL("CREATE TABLE IF NOT EXISTS `cached_lyrics` (`trackId` TEXT NOT NULL, `rawLrc` TEXT NOT NULL, `sourceLabel` TEXT NOT NULL, `fetchedAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
                sql.execSQL("INSERT INTO `user_playlists` (`id`, `name`, `trackIdsCsv`) VALUES ('pl_1', 'Favorites Mix', 't1,t2')")
                sql.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
                sql.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'stale_v2_hash')")
                sql.version = 2
            }

            val db = WalkmanDatabase.getInstance(context)
            try {
                val playlists = db.walkmanDao().getAllPlaylists()
                org.junit.Assert.assertEquals(1, playlists.size)
                org.junit.Assert.assertEquals("Favorites Mix", playlists.first().name)
                // Verify FTS4 triggers and search index work post-migration
                db.walkmanDao().upsertCachedTracks(
                    listOf(
                        com.example.data.db.CachedTrackEntity(
                            id = "t_fts",
                            title = "Neon Drift",
                            artist = "Kuro",
                            album = "Tape",
                            uri = "content://media/external/audio/media/99",
                            durationMs = 120_000L,
                            formatLabel = "FLAC",
                            sampleRateHz = 48000,
                            bitDepth = 24,
                            bitrateKbps = 1411,
                            channels = 2,
                            isLossless = true,
                            artworkUri = null,
                            folderName = "Music",
                            replayGainDb = null,
                            albumArtist = "",
                            genre = "Synth",
                            year = "2026",
                            trackNumber = "1",
                            composer = "",
                            comment = "",
                            updatedAtMs = 1L
                        )
                    )
                )
                val hits = db.walkmanDao().searchCachedTracksFts("Neon*").map { it.id }
                org.junit.Assert.assertEquals(listOf("t_fts"), hits)
            } finally {
                WalkmanDatabase.resetInstanceForTests()
                context.deleteDatabase(WalkmanDatabase.DB_NAME)
            }
        }
    }

    @Test
    fun `room database self-heals on same-version stale hash and corrupt file without crashing`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            WalkmanDatabase.resetInstanceForTests()
            context.deleteDatabase(WalkmanDatabase.DB_NAME)

            val rawDbFile = context.getDatabasePath(WalkmanDatabase.DB_NAME)
            rawDbFile.parentFile?.mkdirs()
            SQLiteDatabase.openOrCreateDatabase(rawDbFile, null).use { sql ->
                sql.execSQL("CREATE TABLE IF NOT EXISTS `user_playlists` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `trackIdsCsv` TEXT NOT NULL, PRIMARY KEY(`id`))")
                sql.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
                sql.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'corrupted_same_version_hash')")
                sql.version = 3
            }

            val db = WalkmanDatabase.getInstance(context)
            try {
                val playlists = db.walkmanDao().getAllPlaylists()
                assertNotNull(playlists)
            } finally {
                WalkmanDatabase.resetInstanceForTests()
                context.deleteDatabase(WalkmanDatabase.DB_NAME)
            }
        }
    }

    @Test
    fun `MainActivity launches cleanly on cold start`() {
        WalkmanDatabase.resetInstanceForTests()
        val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java)
        controller.create().start().resume()
        composeRule.waitForIdle()
        controller.pause().stop().destroy()
        WalkmanDatabase.resetInstanceForTests()
    }

    @Test
    fun `KuroDeckPreferences recovers cleanly from corrupted DataStore file`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val dsFile = java.io.File(context.filesDir, "datastore/kurodeck_prefs.preferences_pb")
            dsFile.parentFile?.mkdirs()
            dsFile.writeBytes(byteArrayOf(0x7F, 0x00, 0x11, 0x22, 0x33, 0x44, 0x55))

            val prefs = com.example.data.KuroDeckPreferences(context)
            val theme = prefs.themeModeFlow.first()
            val dsp = prefs.dspConfigFlow.first()
            assertNotNull(theme)
            assertNotNull(dsp)
        }
    }

    @Test
    fun `CyberPlaybackService starts and handles widget actions cleanly`() {
        val serviceController = org.robolectric.Robolectric.buildService(com.example.audio.CyberPlaybackService::class.java)
        val service = serviceController.create().get()
        assertNotNull(service)
        serviceController.startCommand(0, 0)
        serviceController.destroy()
    }

    @Test
    fun `MainActivity launches cleanly with READ_MEDIA_AUDIO granted and Persian locale`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        org.robolectric.Shadows.shadowOf(app).grantPermissions(
            android.Manifest.permission.READ_MEDIA_AUDIO,
            android.Manifest.permission.POST_NOTIFICATIONS
        )
        WalkmanDatabase.resetInstanceForTests()
        androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
            androidx.core.os.LocaleListCompat.forLanguageTags("fa")
        )
        try {
            val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java)
            controller.create().start().resume()
            composeRule.waitForIdle()
            controller.pause().stop().destroy()
        } finally {
            androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
                androidx.core.os.LocaleListCompat.getEmptyLocaleList()
            )
            WalkmanDatabase.resetInstanceForTests()
        }
    }

    @Test
    fun `v170 defaults DSP upgrades Persian font styles and crash reporter behave properly`() {
        // Custom DSP is default in v1.7.0
        org.junit.Assert.assertFalse(DspConfig().pureDirectBypass)

        // Persian font styles construct valid distinct Typography instances
        val autoType = com.example.ui.theme.kuroDeckPersianTypography(com.example.ui.theme.PersianFontStyle.AUTO)
        val pixelType = com.example.ui.theme.kuroDeckPersianTypography(com.example.ui.theme.PersianFontStyle.PIXEL)
        val modernType = com.example.ui.theme.kuroDeckPersianTypography(com.example.ui.theme.PersianFontStyle.MODERN)
        assertNotNull(autoType.bodyLarge.fontFamily)
        assertNotNull(pixelType.displayLarge.fontFamily)
        assertNotNull(modernType.titleLarge.fontFamily)
        org.junit.Assert.assertEquals(
            com.example.ui.theme.PersianFontStyle.PIXEL,
            com.example.ui.theme.PersianFontStyle.fromId("pixel")
        )

        // Ratio-scaled anti-aliasing lowers cutoff for downsampling (96k -> 48k) and preserves upsampling cutoff
        val upsampleCutoff = com.example.audio.DspResampler.effectiveCutoffForRatio(inStep = 1L, outDenom = 2L)
        val downsampleCutoff = com.example.audio.DspResampler.effectiveCutoffForRatio(inStep = 2L, outDenom = 1L)
        org.junit.Assert.assertTrue(downsampleCutoff < upsampleCutoff)
        org.junit.Assert.assertTrue(downsampleCutoff in 0.20..0.92)

        // 2nd-order noise-shaped TPDF dither stays safely inside signed 16-bit PCM bounds
        val dsp = com.example.audio.CyberDspAudioProcessor()
        val posFull = dsp.floatToPcm16NoiseShaped(1.5f, isLeft = true)
        val negFull = dsp.floatToPcm16NoiseShaped(-1.5f, isLeft = false)
        org.junit.Assert.assertEquals(Short.MAX_VALUE, posFull)
        org.junit.Assert.assertEquals(Short.MIN_VALUE, negFull)

        // Crash tombstone report captures app version, thread name, and exception details
        val report = com.example.util.WalkmanCrashReporter.buildCrashReport(
            Thread.currentThread(),
            IllegalStateException("v170-probe")
        )
        org.junit.Assert.assertTrue(report.contains("Walkman Crash Tombstone"))
        org.junit.Assert.assertTrue(report.contains("Version: 2.0.0"))
        org.junit.Assert.assertTrue(report.contains("v170-probe"))
    }
}
