package com.example.data.db

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.annotation.VisibleForTesting
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.example.util.WalkmanDiagnostics
import java.io.File

@Database(
    entities = [
        UserPlaylistEntity::class,
        TrackBookmarkEntity::class,
        TrackTagOverrideEntity::class,
        TrackPlayStatEntity::class,
        CachedLyricsEntity::class,
        CachedTrackEntity::class,
        CachedTrackFtsEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class WalkmanDatabase : RoomDatabase() {
    abstract fun walkmanDao(): WalkmanDao

    companion object {
        const val DB_NAME = "walkman_library.db"

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                createCacheTablesAndRebuildFts(db)
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Ensure all user-owned tables remain intact across partial/legacy v2 builds.
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `user_playlists` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `trackIdsCsv` TEXT NOT NULL, PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `track_bookmarks` (`id` TEXT NOT NULL, `trackId` TEXT NOT NULL, `positionMs` INTEGER NOT NULL, `label` TEXT NOT NULL, PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `track_tag_overrides` (`trackId` TEXT NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT NOT NULL, `customArtworkUri` TEXT, `albumArtist` TEXT NOT NULL, `genre` TEXT NOT NULL, `year` TEXT NOT NULL, `trackNumber` TEXT NOT NULL, `composer` TEXT NOT NULL, `comment` TEXT NOT NULL, PRIMARY KEY(`trackId`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `track_play_stats` (`trackId` TEXT NOT NULL, `playCount` INTEGER NOT NULL, `totalListenedMs` INTEGER NOT NULL, `lastPlayedEpochMs` INTEGER NOT NULL, PRIMARY KEY(`trackId`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cached_lyrics` (`trackId` TEXT NOT NULL, `rawLrc` TEXT NOT NULL, `sourceLabel` TEXT NOT NULL, `fetchedAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`trackId`))"
                )
                // Rebuild only rebuildable track cache + FTS4 virtual index so schema hashes always match.
                db.execSQL("DROP TABLE IF EXISTS `cached_tracks_fts`")
                db.execSQL("DROP TABLE IF EXISTS `cached_tracks`")
                createCacheTablesAndRebuildFts(db)
            }
        }

        private fun createCacheTablesAndRebuildFts(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `cached_tracks` (
                    `id` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `artist` TEXT NOT NULL,
                    `album` TEXT NOT NULL,
                    `uri` TEXT NOT NULL,
                    `durationMs` INTEGER NOT NULL,
                    `formatLabel` TEXT NOT NULL,
                    `sampleRateHz` INTEGER NOT NULL,
                    `bitDepth` INTEGER NOT NULL,
                    `bitrateKbps` INTEGER NOT NULL,
                    `channels` INTEGER NOT NULL,
                    `isLossless` INTEGER NOT NULL,
                    `artworkUri` TEXT,
                    `folderName` TEXT NOT NULL,
                    `replayGainDb` REAL,
                    `albumArtist` TEXT NOT NULL,
                    `genre` TEXT NOT NULL,
                    `year` TEXT NOT NULL,
                    `trackNumber` TEXT NOT NULL,
                    `composer` TEXT NOT NULL,
                    `comment` TEXT NOT NULL,
                    `updatedAtMs` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE VIRTUAL TABLE IF NOT EXISTS `cached_tracks_fts`
                USING FTS4(
                    `title` TEXT NOT NULL,
                    `artist` TEXT NOT NULL,
                    `album` TEXT NOT NULL,
                    `genre` TEXT NOT NULL,
                    `folderName` TEXT NOT NULL,
                    content=`cached_tracks`
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_cached_tracks_fts_BEFORE_UPDATE BEFORE UPDATE ON `cached_tracks` BEGIN DELETE FROM `cached_tracks_fts` WHERE `docid`=OLD.`rowid`; END"
            )
            db.execSQL(
                "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_cached_tracks_fts_BEFORE_DELETE BEFORE DELETE ON `cached_tracks` BEGIN DELETE FROM `cached_tracks_fts` WHERE `docid`=OLD.`rowid`; END"
            )
            db.execSQL(
                "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_cached_tracks_fts_AFTER_UPDATE AFTER UPDATE ON `cached_tracks` BEGIN INSERT INTO `cached_tracks_fts`(`docid`, `title`, `artist`, `album`, `genre`, `folderName`) VALUES (NEW.`rowid`, NEW.`title`, NEW.`artist`, NEW.`album`, NEW.`genre`, NEW.`folderName`); END"
            )
            db.execSQL(
                "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_cached_tracks_fts_AFTER_INSERT AFTER INSERT ON `cached_tracks` BEGIN INSERT INTO `cached_tracks_fts`(`docid`, `title`, `artist`, `album`, `genre`, `folderName`) VALUES (NEW.`rowid`, NEW.`title`, NEW.`artist`, NEW.`album`, NEW.`genre`, NEW.`folderName`); END"
            )
            try {
                db.execSQL("INSERT INTO `cached_tracks_fts`(`cached_tracks_fts`) VALUES('rebuild')")
            } catch (_: Exception) {
            }
        }

        @Volatile
        private var instance: WalkmanDatabase? = null

        fun getInstance(context: Context): WalkmanDatabase {
            return instance ?: synchronized(this) {
                val appContext = context.applicationContext
                instance ?: Room.databaseBuilder(
                    appContext,
                    WalkmanDatabase::class.java,
                    DB_NAME
                )
                    .openHelperFactory(ResilientOpenHelperFactory(appContext))
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }

        @VisibleForTesting
        internal fun resetInstanceForTests() {
            synchronized(this) {
                try { instance?.close() } catch (_: Exception) {}
                instance = null
            }
        }

        private fun purgeDatabaseFiles(context: Context, dbName: String?) {
            if (dbName.isNullOrBlank()) return
            try { context.deleteDatabase(dbName) } catch (_: Exception) {}
            try {
                val dbFile = context.getDatabasePath(dbName)
                listOf("", "-wal", "-shm", "-journal").forEach { suffix ->
                    val target = File(dbFile.path + suffix)
                    if (target.exists()) target.delete()
                }
            } catch (_: Exception) {
            }
        }

        private class ResilientOpenHelperFactory(
            private val appContext: Context
        ) : SupportSQLiteOpenHelper.Factory {
            private val delegateFactory = FrameworkSQLiteOpenHelperFactory()

            override fun create(
                configuration: SupportSQLiteOpenHelper.Configuration
            ): SupportSQLiteOpenHelper {
                val delegate = delegateFactory.create(configuration)
                return ResilientOpenHelper(
                    appContext = appContext,
                    dbName = configuration.name,
                    delegate = delegate
                )
            }
        }

        private class ResilientOpenHelper(
            private val appContext: Context,
            private val dbName: String?,
            private val delegate: SupportSQLiteOpenHelper
        ) : SupportSQLiteOpenHelper by delegate {

            private val recoveryLock = Any()

            override val writableDatabase: SupportSQLiteDatabase
                get() = openWithRecovery { delegate.writableDatabase }

            override val readableDatabase: SupportSQLiteDatabase
                get() = openWithRecovery { delegate.readableDatabase }

            private fun openWithRecovery(
                openBlock: () -> SupportSQLiteDatabase
            ): SupportSQLiteDatabase {
                return try {
                    openBlock()
                } catch (err: Exception) {
                    synchronized(recoveryLock) {
                        try {
                            openBlock()
                        } catch (retryErr: Exception) {
                            WalkmanDiagnostics.log(
                                "ROOM",
                                "Self-healing DB ($dbName) after open/schema error (${retryErr.javaClass.simpleName}): ${retryErr.message}"
                            )
                            try { delegate.close() } catch (_: Exception) {}
                            purgeDatabaseFiles(appContext, dbName)
                            openBlock()
                        }
                    }
                }
            }
        }
    }
}

