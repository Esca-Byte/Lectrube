package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.UserPreferences
import com.example.data.local.entity.CachedPlaylistEntity
import com.example.data.local.entity.CachedVideoEntity
import com.example.data.local.entity.ChecklistTaskEntity
import com.example.data.local.entity.DownloadedLectureEntity
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.StudyBlockCategory
import com.example.data.local.entity.TimetableBlockEntity
import com.example.data.local.entity.VideoNoteEntity
import com.example.domain.StudyRepository
import com.example.domain.StudyTracksCatalog
import com.example.domain.YouTubeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

data class DailyActivityBar(
    val dayLabel: String,
    val watchedHours: Float,
    val practicedHours: Float
)

data class HeatmapDayCell(
    val epochDay: Long,
    val intensityLevel: Int // 0..3
)

data class SmartCourseProgress(
    val playlist: CachedPlaylistEntity,
    val totalCount: Int,
    val completedCount: Int,
    val progressFraction: Float,
    val masteryPercent: Int,
    val masteryStage: String,
    val nextLecture: CachedVideoEntity?,
    val remainingMinutes: Int
)

data class TopicMasteryProgress(
    val topicTag: String,
    val completedLectures: Int,
    val inProgressLectures: Int,
    val notesCount: Int,
    val watchedMinutes: Int,
    val masteryPercent: Int,
    val tierLabel: String
)

data class ProgressUiState(
    val todayTasks: List<ChecklistTaskEntity> = emptyList(),
    val currentStreakDays: Int = 0,
    val totalFocusMinutes: Int = 0,
    val completedVideosCount: Int = 0,
    val completedPlaylistsCount: Int = 0,
    val heatmapCells: List<HeatmapDayCell> = emptyList(),
    val weeklyBars: List<DailyActivityBar> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val downloadedLectures: List<DownloadedLectureEntity> = emptyList(),
    val watchHistoryVideos: List<CachedVideoEntity> = emptyList(),
    val savedQueueVideos: List<CachedVideoEntity> = emptyList(),
    val completedVideos: List<CachedVideoEntity> = emptyList(),
    val savedPlaylists: List<CachedPlaylistEntity> = emptyList(),
    val smartCourses: List<SmartCourseProgress> = emptyList(),
    val topicMasteryCards: List<TopicMasteryProgress> = emptyList(),
    val activePlaylist: CachedPlaylistEntity? = null,
    val activePlaylistVideos: List<CachedVideoEntity> = emptyList(),
    val isPlaylistLoading: Boolean = false,
    val isImportingCourse: Boolean = false,
    val statusBanner: String? = null
)

class ProgressViewModel(
    private val studyRepository: StudyRepository,
    private val youTubeRepository: YouTubeRepository
) : ViewModel() {

    private data class LocalLibraryState(
        val activePlaylist: CachedPlaylistEntity? = null,
        val activePlaylistVideos: List<CachedVideoEntity> = emptyList(),
        val isPlaylistLoading: Boolean = false,
        val isImportingCourse: Boolean = false,
        val statusBanner: String? = null
    )

    private val local = MutableStateFlow(LocalLibraryState())
    private var playlistObserverJob: Job? = null
    private val todayEpochDay: Long = LocalDate.now().toEpochDay()

    val uiState: StateFlow<ProgressUiState> = combine(
        studyRepository.observeChecklistForDay(todayEpochDay),
        studyRepository.allChecklistTasks,
        studyRepository.allFocusSessions,
        studyRepository.allTimetableBlocks,
        youTubeRepository.completedVideos,
        youTubeRepository.playlists,
        studyRepository.preferencesFlow,
        youTubeRepository.watchHistoryVideos,
        youTubeRepository.queuedVideos,
        youTubeRepository.allDownloads,
        youTubeRepository.allPlaylistVideos,
        studyRepository.allNotes,
        local
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val todayTasks = values[0] as List<ChecklistTaskEntity>
        @Suppress("UNCHECKED_CAST")
        val allTasks = values[1] as List<ChecklistTaskEntity>
        @Suppress("UNCHECKED_CAST")
        val focusSessions = values[2] as List<FocusSessionEntity>
        @Suppress("UNCHECKED_CAST")
        val allBlocks = values[3] as List<TimetableBlockEntity>
        @Suppress("UNCHECKED_CAST")
        val completedVideos = values[4] as List<CachedVideoEntity>
        @Suppress("UNCHECKED_CAST")
        val playlists = values[5] as List<CachedPlaylistEntity>
        val prefs = values[6] as UserPreferences
        @Suppress("UNCHECKED_CAST")
        val watchHistory = values[7] as List<CachedVideoEntity>
        @Suppress("UNCHECKED_CAST")
        val savedQueue = values[8] as List<CachedVideoEntity>
        @Suppress("UNCHECKED_CAST")
        val downloads = values[9] as List<DownloadedLectureEntity>
        @Suppress("UNCHECKED_CAST")
        val allPlaylistVideos = values[10] as List<CachedVideoEntity>
        @Suppress("UNCHECKED_CAST")
        val allNotes = values[11] as List<VideoNoteEntity>
        val localState = values[12] as LocalLibraryState

        val minutesByDay = mutableMapOf<Long, Int>()
        focusSessions.forEach { session ->
            minutesByDay[session.dateEpochDay] =
                (minutesByDay[session.dateEpochDay] ?: 0) + session.durationMinutes
        }
        allBlocks.filter { it.isCompleted }.forEach { block ->
            minutesByDay[block.dateEpochDay] =
                (minutesByDay[block.dateEpochDay] ?: 0) + block.durationMinutes
        }
        allTasks.filter { it.isCompleted }.forEach { task ->
            minutesByDay[task.dateEpochDay] = (minutesByDay[task.dateEpochDay] ?: 0) + 15
        }

        val today = LocalDate.now()
        val heatmap = (83 downTo 0).map { daysAgo ->
            val day = today.minusDays(daysAgo.toLong()).toEpochDay()
            val mins = minutesByDay[day] ?: 0
            val level = when {
                mins <= 0 -> 0
                mins < 45 -> 1
                mins < 120 -> 2
                else -> 3
            }
            HeatmapDayCell(epochDay = day, intensityLevel = level)
        }

        var streak = 0
        var checkDate = today
        if ((minutesByDay[checkDate.toEpochDay()] ?: 0) == 0) {
            checkDate = today.minusDays(1)
        }
        while ((minutesByDay[checkDate.toEpochDay()] ?: 0) > 0) {
            streak++
            checkDate = checkDate.minusDays(1)
        }

        val weeklyBars = (6 downTo 0).map { daysAgo ->
            val date = today.minusDays(daysAgo.toLong())
            val epoch = date.toEpochDay()
            val label = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(2)
            val watchedMins = allBlocks
                .filter { it.dateEpochDay == epoch && it.isCompleted && it.category == StudyBlockCategory.VIDEO_LEARNING.name }
                .sumOf { it.durationMinutes }
            val practicedMins = focusSessions
                .filter { it.dateEpochDay == epoch }
                .sumOf { it.durationMinutes } +
                allBlocks
                    .filter { it.dateEpochDay == epoch && it.isCompleted && it.category != StudyBlockCategory.VIDEO_LEARNING.name }
                    .sumOf { it.durationMinutes }

            DailyActivityBar(
                dayLabel = label,
                watchedHours = watchedMins / 60f,
                practicedHours = practicedMins / 60f
            )
        }

        val playlistVideosByUrl = allPlaylistVideos.groupBy { it.playlistUrl.orEmpty() }
        val smartCourses = playlists.map { playlist ->
            val items = playlistVideosByUrl[playlist.playlistUrl].orEmpty()
            val total = maxOf(playlist.videoCount, items.size)
            val completed = maxOf(playlist.completedCount, items.count { it.isCompleted })
            val fraction = if (total > 0) (completed.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
            val pct = (fraction * 100f).toInt().coerceIn(0, 100)
            val nextLecture = items.firstOrNull { !it.isCompleted && it.lastWatchedPositionMs > 5000L }
                ?: items.firstOrNull { !it.isCompleted }
                ?: items.firstOrNull()
            val stage = when {
                total > 0 && completed >= total -> "Mastered"
                pct >= 75 -> "Almost Done"
                pct >= 35 -> "In Progress"
                completed > 0 || (nextLecture?.lastWatchedPositionMs ?: 0L) > 5000L -> "Started"
                else -> "Ready"
            }
            val remainingMin = (items.filter { !it.isCompleted }
                .sumOf { (it.durationSeconds - (it.lastWatchedPositionMs / 1000L)).coerceAtLeast(0L) } / 60L).toInt()
            SmartCourseProgress(
                playlist = playlist,
                totalCount = total,
                completedCount = completed,
                progressFraction = fraction,
                masteryPercent = pct,
                masteryStage = stage,
                nextLecture = nextLecture,
                remainingMinutes = remainingMin
            )
        }

        val activeTopicChips = StudyTracksCatalog.allTracks
            .filter { it.id in prefs.selectedTracks }
            .map { it.shortChip }
        val discoveredTopics = (activeTopicChips +
            completedVideos.map { it.topicTag } +
            watchHistory.map { it.topicTag } +
            playlists.map { it.topicTag } +
            allNotes.map { it.topicTag })
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        val topicMasteryCards = discoveredTopics.map { topic ->
            val doneInTopic = completedVideos.filter { it.topicTag.equals(topic, ignoreCase = true) }
            val inProgInTopic = watchHistory.count {
                !it.isCompleted && it.lastWatchedPositionMs > 5000L && it.topicTag.equals(topic, ignoreCase = true)
            }
            val notesInTopic = allNotes.count { it.topicTag.equals(topic, ignoreCase = true) }
            val watchedMins = (doneInTopic.sumOf { it.durationSeconds } / 60L).toInt()
            val points = doneInTopic.size * 20 + inProgInTopic * 8 + notesInTopic * 5
            val masteryPct = points.coerceIn(0, 100)
            val tier = when {
                masteryPct >= 80 -> "Master"
                masteryPct >= 50 -> "Practitioner"
                masteryPct >= 20 -> "Builder"
                else -> "Starter"
            }
            TopicMasteryProgress(
                topicTag = topic,
                completedLectures = doneInTopic.size,
                inProgressLectures = inProgInTopic,
                notesCount = notesInTopic,
                watchedMinutes = watchedMins,
                masteryPercent = masteryPct,
                tierLabel = tier
            )
        }.sortedByDescending { it.masteryPercent }.take(8)

        val completedPlaylists = smartCourses.count {
            it.totalCount > 0 && it.completedCount >= it.totalCount
        }

        ProgressUiState(
            todayTasks = todayTasks,
            currentStreakDays = streak,
            totalFocusMinutes = focusSessions.sumOf { it.durationMinutes },
            completedVideosCount = completedVideos.size,
            completedPlaylistsCount = completedPlaylists,
            heatmapCells = heatmap,
            weeklyBars = weeklyBars,
            preferences = prefs,
            downloadedLectures = downloads,
            watchHistoryVideos = watchHistory,
            savedQueueVideos = savedQueue,
            completedVideos = completedVideos,
            savedPlaylists = playlists,
            smartCourses = smartCourses,
            topicMasteryCards = topicMasteryCards,
            activePlaylist = localState.activePlaylist,
            activePlaylistVideos = localState.activePlaylistVideos,
            isPlaylistLoading = localState.isPlaylistLoading,
            isImportingCourse = localState.isImportingCourse,
            statusBanner = localState.statusBanner
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(30_000),
        initialValue = ProgressUiState()
    )

    fun openPlaylist(playlist: CachedPlaylistEntity) {
        playlistObserverJob?.cancel()
        local.update {
            it.copy(
                activePlaylist = playlist,
                activePlaylistVideos = emptyList(),
                isPlaylistLoading = true
            )
        }
        viewModelScope.launch {
            youTubeRepository.syncPlaylistVideos(playlist.playlistUrl, playlist.topicTag)
            local.update { it.copy(isPlaylistLoading = false) }
        }
        playlistObserverJob = viewModelScope.launch {
            youTubeRepository.observePlaylistVideos(playlist.playlistUrl).collect { vids ->
                if (local.value.activePlaylist?.playlistUrl == playlist.playlistUrl) {
                    local.update { it.copy(activePlaylistVideos = vids, isPlaylistLoading = false) }
                }
            }
        }
    }

    fun closePlaylist() {
        playlistObserverJob?.cancel()
        local.update {
            it.copy(activePlaylist = null, activePlaylistVideos = emptyList(), isPlaylistLoading = false)
        }
    }

    fun clearWatchHistory() {
        viewModelScope.launch {
            youTubeRepository.clearWatchHistory()
            local.update { it.copy(statusBanner = "Watch history cleared.") }
        }
    }

    fun deleteOfflineDownload(videoId: String) {
        youTubeRepository.deleteOfflineDownload(videoId)
        local.update { it.copy(statusBanner = "Removed offline lecture.") }
    }

    fun exportDownloadToDevice(videoId: String) {
        viewModelScope.launch {
            youTubeRepository.exportDownloadToDevice(videoId)
                .onSuccess { path ->
                    local.update { it.copy(statusBanner = "Saved to $path") }
                }
                .onFailure { err ->
                    local.update { it.copy(statusBanner = err.message ?: "Could not save file") }
                }
        }
    }

    fun dismissBanner() {
        local.update { it.copy(statusBanner = null) }
    }

    fun addChecklistTask(title: String, topicTag: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            studyRepository.addChecklistTask(title, topicTag)
        }
    }

    fun toggleChecklistTask(task: ChecklistTaskEntity) {
        viewModelScope.launch {
            studyRepository.toggleChecklistTask(task.id, !task.isCompleted)
        }
    }

    fun deleteChecklistTask(taskId: Long) {
        viewModelScope.launch {
            studyRepository.deleteChecklistTask(taskId)
        }
    }

    fun toggleVideoQueued(video: CachedVideoEntity) {
        viewModelScope.launch {
            youTubeRepository.toggleVideoQueued(video.videoId, video.isQueued)
        }
    }

    fun removePlaylist(playlistUrl: String) {
        viewModelScope.launch {
            youTubeRepository.removePlaylist(playlistUrl)
        }
    }

    fun importPlaylistUrl(rawUrlOrId: String, topicTag: String) {
        if (rawUrlOrId.isBlank() || local.value.isImportingCourse) return
        viewModelScope.launch {
            local.update { it.copy(isImportingCourse = true, statusBanner = "Importing course playlist...") }
            youTubeRepository.importPlaylistByUrl(rawUrlOrId, topicTag)
                .onSuccess { imported ->
                    local.update {
                        it.copy(
                            isImportingCourse = false,
                            statusBanner = "Added course \"${imported.title}\" (${imported.videoCount} lectures)."
                        )
                    }
                }
                .onFailure { err ->
                    local.update {
                        it.copy(
                            isImportingCourse = false,
                            statusBanner = err.message ?: "Could not import playlist. Check the URL."
                        )
                    }
                }
        }
    }

    fun togglePlaylistVideoCompleted(video: CachedVideoEntity) {
        viewModelScope.launch {
            youTubeRepository.markVideoCompleted(video.videoId, !video.isCompleted)
        }
    }

    class Factory(
        private val studyRepository: StudyRepository,
        private val youTubeRepository: YouTubeRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ProgressViewModel(studyRepository, youTubeRepository) as T
        }
    }
}
