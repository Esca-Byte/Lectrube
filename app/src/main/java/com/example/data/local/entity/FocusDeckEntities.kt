package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "whitelisted_channels")
data class WhitelistedChannelEntity(
    @PrimaryKey val channelUrl: String,
    val name: String,
    val avatarUrl: String = "",
    val subscriberText: String = "",
    val topicTag: String,
    val lastSyncedAt: Long = 0L
)

@Entity(tableName = "cached_videos")
data class CachedVideoEntity(
    @PrimaryKey val videoId: String,
    val channelUrl: String,
    val channelName: String,
    val title: String,
    val thumbnailUrl: String,
    val durationSeconds: Long,
    val uploadDateText: String = "",
    val publishedOrder: Long = System.currentTimeMillis(),
    val topicTag: String,
    val isCompleted: Boolean = false,
    val lastWatchedPositionMs: Long = 0L,
    val isPlaylistItem: Boolean = false,
    val playlistUrl: String? = null,
    val isQueued: Boolean = false,
    val queuedAt: Long = 0L
)

@Entity(tableName = "cached_playlists")
data class CachedPlaylistEntity(
    @PrimaryKey val playlistUrl: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String,
    val videoCount: Int,
    val topicTag: String,
    val completedCount: Int = 0,
    val lastSyncedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "video_notes")
data class VideoNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val videoId: String,
    val videoTitle: String,
    val channelName: String,
    val timestampSeconds: Long,
    val noteText: String,
    val topicTag: String,
    val createdAt: Long = System.currentTimeMillis()
)

enum class StudyBlockCategory(val label: String) {
    VIDEO_LEARNING("Video Learning"),
    CODING_PRACTICE("Coding Practice"),
    REVISION("Revision")
}

@Entity(tableName = "timetable_blocks")
data class TimetableBlockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateEpochDay: Long,
    val title: String,
    val category: String = StudyBlockCategory.VIDEO_LEARNING.name,
    val startMinuteOfDay: Int,
    val durationMinutes: Int,
    val isCompleted: Boolean = false,
    val reminderEnabled: Boolean = true,
    val topicTag: String = "General"
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateEpochDay: Long,
    val durationMinutes: Int,
    val mode: String,
    val ambientSound: String,
    val completedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "checklist_tasks")
data class ChecklistTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateEpochDay: Long,
    val title: String,
    val topicTag: String,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    MUXING,
    COMPLETED,
    FAILED
}

@Entity(tableName = "downloaded_lectures")
data class DownloadedLectureEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String,
    val durationSeconds: Long,
    val qualityLabel: String,
    val isAudioOnly: Boolean,
    val filePath: String,
    val fileSizeBytes: Long = 0L,
    val status: String = DownloadStatus.QUEUED.name,
    val progressPercent: Int = 0,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
