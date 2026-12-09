package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.CachedPlaylistEntity
import com.example.data.local.entity.CachedVideoEntity
import com.example.data.local.entity.ChecklistTaskEntity
import com.example.data.local.entity.DownloadedLectureEntity
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.TimetableBlockEntity
import com.example.data.local.entity.VideoNoteEntity
import com.example.data.local.entity.WhitelistedChannelEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ChannelDao {
    @Query("SELECT * FROM whitelisted_channels ORDER BY name ASC")
    fun observeAllChannels(): Flow<List<WhitelistedChannelEntity>>

    @Query("SELECT * FROM whitelisted_channels ORDER BY name ASC")
    suspend fun getAllChannelsSync(): List<WhitelistedChannelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannel(channel: WhitelistedChannelEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertChannelsIfAbsent(channels: List<WhitelistedChannelEntity>)

    @Query("DELETE FROM whitelisted_channels WHERE channelUrl = :channelUrl")
    suspend fun deleteChannelByUrl(channelUrl: String)

    @Query("UPDATE whitelisted_channels SET lastSyncedAt = :timestamp, avatarUrl = CASE WHEN :avatarUrl != '' THEN :avatarUrl ELSE avatarUrl END, subscriberText = CASE WHEN :subscriberText != '' THEN :subscriberText ELSE subscriberText END WHERE channelUrl = :channelUrl")
    suspend fun updateChannelSyncMetadata(
        channelUrl: String,
        timestamp: Long,
        avatarUrl: String,
        subscriberText: String
    )
}

@Dao
interface VideoDao {
    @Query(
        """
        SELECT v.* FROM cached_videos v
        INNER JOIN whitelisted_channels c ON LOWER(v.channelUrl) = LOWER(c.channelUrl) OR LOWER(v.channelName) = LOWER(c.name)
        WHERE v.isPlaylistItem = 0
        GROUP BY v.videoId
        ORDER BY v.publishedOrder DESC
        """
    )
    fun observeFeedVideos(): Flow<List<CachedVideoEntity>>

    @Query("SELECT * FROM cached_videos WHERE (LOWER(channelUrl) = LOWER(:channelUrl) OR (:channelName != '' AND LOWER(channelName) = LOWER(:channelName))) AND isPlaylistItem = 0 ORDER BY publishedOrder DESC")
    fun observeVideosForChannel(channelUrl: String, channelName: String = ""): Flow<List<CachedVideoEntity>>

    @Query("SELECT * FROM cached_videos WHERE playlistUrl = :playlistUrl ORDER BY publishedOrder ASC")
    fun observePlaylistVideos(playlistUrl: String): Flow<List<CachedVideoEntity>>

    @Query("SELECT * FROM cached_videos WHERE playlistUrl IS NOT NULL ORDER BY publishedOrder ASC")
    fun observeAllPlaylistVideos(): Flow<List<CachedVideoEntity>>

    @Query("SELECT * FROM cached_videos WHERE videoId = :videoId LIMIT 1")
    fun observeVideoById(videoId: String): Flow<CachedVideoEntity?>

    @Query("SELECT * FROM cached_videos WHERE videoId = :videoId LIMIT 1")
    suspend fun getVideoByIdSync(videoId: String): CachedVideoEntity?

    @Query("SELECT * FROM cached_videos WHERE isCompleted = 1")
    fun observeCompletedVideos(): Flow<List<CachedVideoEntity>>

    @Query("SELECT * FROM cached_videos WHERE isCompleted = 0 AND lastWatchedPositionMs > 5000 ORDER BY publishedOrder DESC LIMIT 15")
    fun observeContinueWatchingVideos(): Flow<List<CachedVideoEntity>>

    @Query("SELECT * FROM cached_videos WHERE isCompleted = 0 AND lastWatchedPositionMs > 5000 ORDER BY publishedOrder DESC LIMIT 1")
    suspend fun getLatestResumableVideoSync(): CachedVideoEntity?

    @Query("SELECT * FROM cached_videos WHERE isQueued = 1 AND isCompleted = 0 ORDER BY queuedAt ASC LIMIT 1")
    suspend fun getNextQueuedVideoSync(): CachedVideoEntity?

    @Query("SELECT * FROM cached_videos WHERE lastWatchedPositionMs > 3000 OR isCompleted = 1 ORDER BY publishedOrder DESC LIMIT 60")
    fun observeWatchHistoryVideos(): Flow<List<CachedVideoEntity>>

    @Query("SELECT * FROM cached_videos WHERE isQueued = 1 ORDER BY queuedAt ASC")
    fun observeQueuedVideos(): Flow<List<CachedVideoEntity>>

    @Query("SELECT * FROM cached_videos WHERE isQueued = 1 OR isCompleted = 1 OR lastWatchedPositionMs > 3000")
    suspend fun getUserTouchedVideosSync(): List<CachedVideoEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertVideosIgnore(videos: List<CachedVideoEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideo(video: CachedVideoEntity)

    @Query("UPDATE cached_videos SET title = CASE WHEN :title != '' THEN :title ELSE title END, thumbnailUrl = CASE WHEN :thumbnailUrl != '' THEN :thumbnailUrl ELSE thumbnailUrl END, durationSeconds = CASE WHEN :durationSeconds > 0 THEN :durationSeconds ELSE durationSeconds END, uploadDateText = CASE WHEN :uploadDateText != '' THEN :uploadDateText ELSE uploadDateText END WHERE videoId = :videoId")
    suspend fun updateVideoMetadata(
        videoId: String,
        title: String,
        thumbnailUrl: String,
        durationSeconds: Long,
        uploadDateText: String
    )

    @Query("UPDATE cached_videos SET isCompleted = :completed WHERE videoId = :videoId")
    suspend fun markVideoCompleted(videoId: String, completed: Boolean)

    @Query("UPDATE cached_videos SET lastWatchedPositionMs = :positionMs WHERE videoId = :videoId")
    suspend fun updateWatchPosition(videoId: String, positionMs: Long)

    @Query("UPDATE cached_videos SET lastWatchedPositionMs = 0 WHERE lastWatchedPositionMs > 0 AND isCompleted = 0")
    suspend fun clearWatchHistory()

    @Query("UPDATE cached_videos SET isQueued = :queued, queuedAt = :queuedAt WHERE videoId = :videoId")
    suspend fun setVideoQueued(videoId: String, queued: Boolean, queuedAt: Long)

    @Query("UPDATE cached_videos SET isQueued = 0, queuedAt = 0 WHERE isQueued = 1 AND isCompleted = 1")
    suspend fun clearCompletedFromQueue()

    @Query("DELETE FROM cached_videos WHERE channelUrl = :channelUrl AND isPlaylistItem = 0 AND isQueued = 0 AND lastWatchedPositionMs = 0 AND isCompleted = 0")
    suspend fun deleteVideosForChannel(channelUrl: String)
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM cached_playlists ORDER BY lastSyncedAt DESC")
    fun observeAllPlaylists(): Flow<List<CachedPlaylistEntity>>

    @Query("SELECT * FROM cached_playlists ORDER BY lastSyncedAt DESC")
    suspend fun getAllPlaylistsSync(): List<CachedPlaylistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(playlist: CachedPlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistsIgnore(playlists: List<CachedPlaylistEntity>)

    @Query("DELETE FROM cached_playlists WHERE playlistUrl = :playlistUrl")
    suspend fun deletePlaylistByUrl(playlistUrl: String)

    @Query("UPDATE cached_playlists SET completedCount = (SELECT COUNT(*) FROM cached_videos WHERE playlistUrl = :playlistUrl AND isCompleted = 1) WHERE playlistUrl = :playlistUrl")
    suspend fun refreshCompletedCount(playlistUrl: String)
}

@Dao
interface VideoNoteDao {
    @Query("SELECT * FROM video_notes ORDER BY createdAt DESC")
    fun observeAllNotes(): Flow<List<VideoNoteEntity>>

    @Query("SELECT * FROM video_notes ORDER BY createdAt DESC")
    suspend fun getAllNotesSync(): List<VideoNoteEntity>

    @Query("SELECT * FROM video_notes WHERE videoId = :videoId ORDER BY timestampSeconds ASC")
    fun observeNotesForVideo(videoId: String): Flow<List<VideoNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: VideoNoteEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNotesIgnore(notes: List<VideoNoteEntity>)

    @Query("DELETE FROM video_notes WHERE id = :noteId")
    suspend fun deleteNoteById(noteId: Long)

    @Query("UPDATE video_notes SET noteText = :noteText WHERE id = :noteId")
    suspend fun updateNoteText(noteId: Long, noteText: String)
}

@Dao
interface TimetableDao {
    @Query("SELECT * FROM timetable_blocks WHERE dateEpochDay = :dateEpochDay ORDER BY startMinuteOfDay ASC")
    fun observeBlocksForDay(dateEpochDay: Long): Flow<List<TimetableBlockEntity>>

    @Query("SELECT * FROM timetable_blocks ORDER BY dateEpochDay ASC, startMinuteOfDay ASC")
    fun observeAllBlocks(): Flow<List<TimetableBlockEntity>>

    @Query("SELECT * FROM timetable_blocks ORDER BY dateEpochDay ASC, startMinuteOfDay ASC")
    suspend fun getAllBlocksSync(): List<TimetableBlockEntity>

    @Query("SELECT * FROM timetable_blocks WHERE id = :id LIMIT 1")
    suspend fun getBlockById(id: Long): TimetableBlockEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlock(block: TimetableBlockEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlocks(blocks: List<TimetableBlockEntity>)

    @Update
    suspend fun updateBlock(block: TimetableBlockEntity)

    @Query("UPDATE timetable_blocks SET isCompleted = :completed WHERE id = :id")
    suspend fun setBlockCompleted(id: Long, completed: Boolean)

    @Query("UPDATE timetable_blocks SET dateEpochDay = :newEpochDay WHERE id = :id")
    suspend fun shiftBlockToDay(id: Long, newEpochDay: Long)

    @Query("DELETE FROM timetable_blocks WHERE id = :id")
    suspend fun deleteBlockById(id: Long)
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY completedAt DESC")
    fun observeAllSessions(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE dateEpochDay = :dateEpochDay ORDER BY completedAt DESC")
    fun observeSessionsForDay(dateEpochDay: Long): Flow<List<FocusSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: FocusSessionEntity): Long
}

@Dao
interface ChecklistDao {
    @Query("SELECT * FROM checklist_tasks WHERE dateEpochDay = :dateEpochDay ORDER BY isCompleted ASC, createdAt DESC")
    fun observeTasksForDay(dateEpochDay: Long): Flow<List<ChecklistTaskEntity>>

    @Query("SELECT * FROM checklist_tasks ORDER BY dateEpochDay DESC, createdAt DESC")
    fun observeAllTasks(): Flow<List<ChecklistTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: ChecklistTaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<ChecklistTaskEntity>)

    @Query("UPDATE checklist_tasks SET isCompleted = :completed WHERE id = :taskId")
    suspend fun setTaskCompleted(taskId: Long, completed: Boolean)

    @Query("DELETE FROM checklist_tasks WHERE id = :taskId")
    suspend fun deleteTaskById(taskId: Long)
}

@Dao
interface DownloadedLectureDao {
    @Query("SELECT * FROM downloaded_lectures ORDER BY createdAt DESC")
    fun observeAllDownloads(): Flow<List<DownloadedLectureEntity>>

    @Query("SELECT * FROM downloaded_lectures WHERE videoId = :videoId LIMIT 1")
    fun observeDownloadById(videoId: String): Flow<DownloadedLectureEntity?>

    @Query("SELECT * FROM downloaded_lectures WHERE videoId = :videoId LIMIT 1")
    suspend fun getDownloadByIdSync(videoId: String): DownloadedLectureEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownload(download: DownloadedLectureEntity)

    @Query("UPDATE downloaded_lectures SET status = :status, progressPercent = :progressPercent, fileSizeBytes = :fileSizeBytes, errorMessage = :errorMessage WHERE videoId = :videoId")
    suspend fun updateDownloadProgress(
        videoId: String,
        status: String,
        progressPercent: Int,
        fileSizeBytes: Long,
        errorMessage: String? = null
    )

    @Query("DELETE FROM downloaded_lectures WHERE videoId = :videoId")
    suspend fun deleteDownloadById(videoId: String)
}
