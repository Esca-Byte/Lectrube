package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.ChannelDao
import com.example.data.local.dao.ChecklistDao
import com.example.data.local.dao.DownloadedLectureDao
import com.example.data.local.dao.FocusSessionDao
import com.example.data.local.dao.PlaylistDao
import com.example.data.local.dao.TimetableDao
import com.example.data.local.dao.VideoDao
import com.example.data.local.dao.VideoNoteDao
import com.example.data.local.entity.CachedPlaylistEntity
import com.example.data.local.entity.CachedVideoEntity
import com.example.data.local.entity.ChecklistTaskEntity
import com.example.data.local.entity.DownloadedLectureEntity
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.TimetableBlockEntity
import com.example.data.local.entity.VideoNoteEntity
import com.example.data.local.entity.WhitelistedChannelEntity

@Database(
    entities = [
        WhitelistedChannelEntity::class,
        CachedVideoEntity::class,
        CachedPlaylistEntity::class,
        VideoNoteEntity::class,
        TimetableBlockEntity::class,
        FocusSessionEntity::class,
        ChecklistTaskEntity::class,
        DownloadedLectureEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class FocusDeckDatabase : RoomDatabase() {
    abstract fun channelDao(): ChannelDao
    abstract fun videoDao(): VideoDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun videoNoteDao(): VideoNoteDao
    abstract fun timetableDao(): TimetableDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun checklistDao(): ChecklistDao
    abstract fun downloadedLectureDao(): DownloadedLectureDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_videos ADD COLUMN isQueued INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE cached_videos ADD COLUMN queuedAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `downloaded_lectures` (
                        `videoId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `channelName` TEXT NOT NULL,
                        `thumbnailUrl` TEXT NOT NULL,
                        `durationSeconds` INTEGER NOT NULL,
                        `qualityLabel` TEXT NOT NULL,
                        `isAudioOnly` INTEGER NOT NULL,
                        `filePath` TEXT NOT NULL,
                        `fileSizeBytes` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `progressPercent` INTEGER NOT NULL,
                        `errorMessage` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`videoId`)
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: FocusDeckDatabase? = null

        fun getInstance(context: Context): FocusDeckDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FocusDeckDatabase::class.java,
                    "focusdeck_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
