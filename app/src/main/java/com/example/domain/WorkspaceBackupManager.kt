package com.example.domain

import com.example.data.local.dao.ChannelDao
import com.example.data.local.dao.PlaylistDao
import com.example.data.local.dao.TimetableDao
import com.example.data.local.dao.VideoDao
import com.example.data.local.dao.VideoNoteDao
import com.example.data.local.entity.CachedPlaylistEntity
import com.example.data.local.entity.CachedVideoEntity
import com.example.data.local.entity.TimetableBlockEntity
import com.example.data.local.entity.VideoNoteEntity
import com.example.data.local.entity.WhitelistedChannelEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BackupImportSummary(
    val importedChannels: Int,
    val importedPlaylists: Int,
    val importedNotes: Int,
    val importedVideos: Int
)

/**
 * FluxTube & NewPipe-compatible data portability service.
 * - Exports full FocusDeck study workspace (channels, playlists, watch history/queue, timestamped notes, timetable)
 *   AND includes a `subscriptions` array formatted identically to NewPipe / FluxTube `subscriptions.json`!
 * - Imports either a FocusDeck workspace backup JSON OR an official NewPipe / FluxTube `subscriptions.json` export.
 */
class WorkspaceBackupManager(
    private val channelDao: ChannelDao,
    private val playlistDao: PlaylistDao,
    private val videoDao: VideoDao,
    private val noteDao: VideoNoteDao,
    private val timetableDao: TimetableDao
) {

    suspend fun exportWorkspaceJson(): String = withContext(Dispatchers.IO) {
        val channels = channelDao.getAllChannelsSync()
        val playlists = playlistDao.getAllPlaylistsSync()
        val videos = videoDao.getUserTouchedVideosSync()
        val notes = noteDao.getAllNotesSync()
        val blocks = timetableDao.getAllBlocksSync()

        val root = JSONObject()
        root.put("app_name", "Lectrube")
        root.put("app_version", "2.0")
        root.put("exported_at_ms", System.currentTimeMillis())

        // NewPipe / FluxTube compatible subscriptions array
        val newPipeSubs = JSONArray()
        val fullChannels = JSONArray()
        channels.forEach { ch ->
            newPipeSubs.put(
                JSONObject().apply {
                    put("service_id", 0)
                    put("url", ch.channelUrl)
                    put("name", ch.name)
                }
            )
            fullChannels.put(
                JSONObject().apply {
                    put("channelUrl", ch.channelUrl)
                    put("name", ch.name)
                    put("avatarUrl", ch.avatarUrl)
                    put("subscriberText", ch.subscriberText)
                    put("topicTag", ch.topicTag)
                }
            )
        }
        root.put("subscriptions", newPipeSubs)
        root.put("focusdeck_channels", fullChannels)

        val plArr = JSONArray()
        playlists.forEach { pl ->
            plArr.put(
                JSONObject().apply {
                    put("playlistUrl", pl.playlistUrl)
                    put("title", pl.title)
                    put("channelName", pl.channelName)
                    put("thumbnailUrl", pl.thumbnailUrl)
                    put("videoCount", pl.videoCount)
                    put("topicTag", pl.topicTag)
                    put("completedCount", pl.completedCount)
                }
            )
        }
        root.put("playlists", plArr)

        val vidArr = JSONArray()
        videos.forEach { v ->
            vidArr.put(
                JSONObject().apply {
                    put("videoId", v.videoId)
                    put("channelUrl", v.channelUrl)
                    put("channelName", v.channelName)
                    put("title", v.title)
                    put("thumbnailUrl", v.thumbnailUrl)
                    put("durationSeconds", v.durationSeconds)
                    put("uploadDateText", v.uploadDateText)
                    put("topicTag", v.topicTag)
                    put("isCompleted", v.isCompleted)
                    put("lastWatchedPositionMs", v.lastWatchedPositionMs)
                    put("isQueued", v.isQueued)
                    put("queuedAt", v.queuedAt)
                }
            )
        }
        root.put("library_videos", vidArr)

        val notesArr = JSONArray()
        notes.forEach { n ->
            notesArr.put(
                JSONObject().apply {
                    put("videoId", n.videoId)
                    put("videoTitle", n.videoTitle)
                    put("channelName", n.channelName)
                    put("timestampSeconds", n.timestampSeconds)
                    put("noteText", n.noteText)
                    put("topicTag", n.topicTag)
                    put("createdAt", n.createdAt)
                }
            )
        }
        root.put("video_notes", notesArr)

        val blocksArr = JSONArray()
        blocks.forEach { b ->
            blocksArr.put(
                JSONObject().apply {
                    put("dateEpochDay", b.dateEpochDay)
                    put("title", b.title)
                    put("category", b.category)
                    put("startMinuteOfDay", b.startMinuteOfDay)
                    put("durationMinutes", b.durationMinutes)
                    put("isCompleted", b.isCompleted)
                    put("topicTag", b.topicTag)
                }
            )
        }
        root.put("timetable_blocks", blocksArr)

        root.toString(2)
    }

    suspend fun importBackupJson(rawJson: String): Result<BackupImportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = rawJson.trim()
            require(trimmed.startsWith("{") || trimmed.startsWith("[")) {
                "Invalid JSON backup file"
            }

            val root = if (trimmed.startsWith("[")) {
                JSONObject().put("subscriptions", JSONArray(trimmed))
            } else {
                JSONObject(trimmed)
            }

            val channelsToInsert = mutableListOf<WhitelistedChannelEntity>()
            val focusChannels = root.optJSONArray("focusdeck_channels")
            if (focusChannels != null && focusChannels.length() > 0) {
                for (i in 0 until focusChannels.length()) {
                    val obj = focusChannels.optJSONObject(i) ?: continue
                    val url = obj.optString("channelUrl").trim()
                    val name = obj.optString("name").trim()
                    if (url.isNotBlank() && name.isNotBlank()) {
                        channelsToInsert += WhitelistedChannelEntity(
                            channelUrl = url,
                            name = name,
                            avatarUrl = obj.optString("avatarUrl"),
                            subscriberText = obj.optString("subscriberText"),
                            topicTag = obj.optString("topicTag").ifBlank {
                                StudyTracksCatalog.inferTopicTag(name, "General")
                            }
                        )
                    }
                }
            } else {
                // Parse NewPipe / FluxTube `subscriptions` format!
                val subs = root.optJSONArray("subscriptions")
                if (subs != null) {
                    for (i in 0 until subs.length()) {
                        val obj = subs.optJSONObject(i) ?: continue
                        val url = obj.optString("url").trim()
                        val name = obj.optString("name").trim()
                        if (url.isNotBlank() && name.isNotBlank()) {
                            channelsToInsert += WhitelistedChannelEntity(
                                channelUrl = url,
                                name = name,
                                topicTag = StudyTracksCatalog.inferTopicTag(name, "General")
                            )
                        }
                    }
                }
            }
            if (channelsToInsert.isNotEmpty()) {
                channelDao.insertChannelsIfAbsent(channelsToInsert)
            }

            val playlistsToInsert = mutableListOf<CachedPlaylistEntity>()
            val plArr = root.optJSONArray("playlists")
            if (plArr != null) {
                for (i in 0 until plArr.length()) {
                    val obj = plArr.optJSONObject(i) ?: continue
                    val url = obj.optString("playlistUrl").trim()
                    val title = obj.optString("title").trim()
                    if (url.isNotBlank() && title.isNotBlank()) {
                        playlistsToInsert += CachedPlaylistEntity(
                            playlistUrl = url,
                            title = title,
                            channelName = obj.optString("channelName"),
                            thumbnailUrl = obj.optString("thumbnailUrl"),
                            videoCount = obj.optInt("videoCount", 0),
                            topicTag = obj.optString("topicTag", "General"),
                            completedCount = obj.optInt("completedCount", 0)
                        )
                    }
                }
                if (playlistsToInsert.isNotEmpty()) {
                    playlistDao.insertPlaylistsIgnore(playlistsToInsert)
                }
            }

            val videosToInsert = mutableListOf<CachedVideoEntity>()
            val vidArr = root.optJSONArray("library_videos")
            if (vidArr != null) {
                for (i in 0 until vidArr.length()) {
                    val obj = vidArr.optJSONObject(i) ?: continue
                    val vid = obj.optString("videoId").trim()
                    if (vid.isNotBlank()) {
                        videosToInsert += CachedVideoEntity(
                            videoId = vid,
                            channelUrl = obj.optString("channelUrl"),
                            channelName = obj.optString("channelName"),
                            title = obj.optString("title", "Lecture"),
                            thumbnailUrl = obj.optString("thumbnailUrl").ifBlank { "https://i.ytimg.com/vi/$vid/hqdefault.jpg" },
                            durationSeconds = obj.optLong("durationSeconds", 0L),
                            uploadDateText = obj.optString("uploadDateText"),
                            topicTag = obj.optString("topicTag", "General"),
                            isCompleted = obj.optBoolean("isCompleted", false),
                            lastWatchedPositionMs = obj.optLong("lastWatchedPositionMs", 0L),
                            isQueued = obj.optBoolean("isQueued", false),
                            queuedAt = obj.optLong("queuedAt", 0L)
                        )
                    }
                }
                videosToInsert.forEach { videoDao.upsertVideo(it) }
            }

            var importedNotesCount = 0
            val existingNotes = noteDao.getAllNotesSync()
            val existingKeys = existingNotes.map { "${it.videoId}_${it.timestampSeconds}_${it.noteText}" }.toHashSet()
            val notesArr = root.optJSONArray("video_notes")
            if (notesArr != null) {
                for (i in 0 until notesArr.length()) {
                    val obj = notesArr.optJSONObject(i) ?: continue
                    val vid = obj.optString("videoId")
                    val ts = obj.optLong("timestampSeconds", 0L)
                    val text = obj.optString("noteText").trim()
                    val key = "${vid}_${ts}_$text"
                    if (vid.isNotBlank() && text.isNotBlank() && existingKeys.add(key)) {
                        noteDao.insertNote(
                            VideoNoteEntity(
                                videoId = vid,
                                videoTitle = obj.optString("videoTitle", "Lecture"),
                                channelName = obj.optString("channelName"),
                                timestampSeconds = ts,
                                noteText = text,
                                topicTag = obj.optString("topicTag", "General"),
                                createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                        importedNotesCount++
                    }
                }
            }

            val blocksArr = root.optJSONArray("timetable_blocks")
            if (blocksArr != null && timetableDao.getAllBlocksSync().isEmpty()) {
                val blocks = mutableListOf<TimetableBlockEntity>()
                for (i in 0 until blocksArr.length()) {
                    val obj = blocksArr.optJSONObject(i) ?: continue
                    blocks += TimetableBlockEntity(
                        dateEpochDay = obj.optLong("dateEpochDay"),
                        title = obj.optString("title", "Study Block"),
                        category = obj.optString("category", "VIDEO_LEARNING"),
                        startMinuteOfDay = obj.optInt("startMinuteOfDay", 540),
                        durationMinutes = obj.optInt("durationMinutes", 45),
                        isCompleted = obj.optBoolean("isCompleted", false),
                        topicTag = obj.optString("topicTag", "General")
                    )
                }
                if (blocks.isNotEmpty()) timetableDao.insertBlocks(blocks)
            }

            BackupImportSummary(
                importedChannels = channelsToInsert.size,
                importedPlaylists = playlistsToInsert.size,
                importedNotes = importedNotesCount,
                importedVideos = videosToInsert.size
            )
        }
    }
}
