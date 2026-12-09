package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.UserPreferences
import com.example.data.local.entity.CachedPlaylistEntity
import com.example.data.local.entity.CachedVideoEntity
import com.example.data.local.entity.WhitelistedChannelEntity
import com.example.domain.StudyRepository
import com.example.domain.StudyTracksCatalog
import com.example.domain.YouTubeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FeedLectureItem(
    val video: CachedVideoEntity,
    val isTrendingDiscovery: Boolean
)

data class FeedUiState(
    val channels: List<WhitelistedChannelEntity> = emptyList(),
    val verticalFeedItems: List<FeedLectureItem> = emptyList(),
    val latestResumeVideo: CachedVideoEntity? = null,
    val queuedVideos: List<CachedVideoEntity> = emptyList(),
    val playlists: List<CachedPlaylistEntity> = emptyList(),
    val selectedChip: String = "All",
    val availableChips: List<String> = listOf("All", "Trending", "Queue", "Playlists"),
    val selectedTopicsLabel: String = "",
    val isSyncing: Boolean = false,
    val isTrendingLoading: Boolean = false,
    val syncStatusMessage: String? = null,
    val activePlaylist: CachedPlaylistEntity? = null,
    val activePlaylistVideos: List<CachedVideoEntity> = emptyList(),
    val isPlaylistLoading: Boolean = false
)

class FeedViewModel(
    private val youTubeRepository: YouTubeRepository,
    private val studyRepository: StudyRepository
) : ViewModel() {

    private data class LocalControls(
        val selectedChip: String = "All",
        val isSyncing: Boolean = false,
        val isTrendingLoading: Boolean = false,
        val syncStatusMessage: String? = null,
        val activePlaylist: CachedPlaylistEntity? = null,
        val isPlaylistLoading: Boolean = false
    )

    private val controls = MutableStateFlow(LocalControls())
    private val activePlaylistVideos = MutableStateFlow<List<CachedVideoEntity>>(emptyList())
    private val rawTrendingVideos = MutableStateFlow<List<CachedVideoEntity>>(emptyList())

    init {
        viewModelScope.launch {
            val channels = youTubeRepository.whitelistedChannels.first()
            val videos = youTubeRepository.feedVideos.first()
            if (channels.isNotEmpty() && videos.isEmpty()) {
                refreshFeed(silent = true)
            }
        }

        viewModelScope.launch {
            studyRepository.preferencesFlow
                .distinctUntilChangedBy { it.selectedTracks to it.preferredLanguage }
                .collect { prefs ->
                    loadTrendingForTopics(prefs.selectedTracks, prefs.preferredLanguage)
                }
        }
    }

    val uiState: StateFlow<FeedUiState> = combine(
        youTubeRepository.whitelistedChannels,
        youTubeRepository.feedVideos,
        youTubeRepository.continueWatchingVideos,
        youTubeRepository.queuedVideos,
        youTubeRepository.playlists,
        controls,
        activePlaylistVideos,
        rawTrendingVideos,
        studyRepository.preferencesFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val channels = values[0] as List<WhitelistedChannelEntity>
        @Suppress("UNCHECKED_CAST")
        val allVideos = values[1] as List<CachedVideoEntity>
        @Suppress("UNCHECKED_CAST")
        val continueWatching = values[2] as List<CachedVideoEntity>
        @Suppress("UNCHECKED_CAST")
        val queuedVideos = values[3] as List<CachedVideoEntity>
        @Suppress("UNCHECKED_CAST")
        val allPlaylists = values[4] as List<CachedPlaylistEntity>
        val ctrl = values[5] as LocalControls
        @Suppress("UNCHECKED_CAST")
        val playlistVids = values[6] as List<CachedVideoEntity>
        @Suppress("UNCHECKED_CAST")
        val trendingRaw = values[7] as List<CachedVideoEntity>
        val prefs = values[8] as UserPreferences

        val userTrackChips = StudyTracksCatalog.allTracks
            .filter { it.id in prefs.selectedTracks }
            .map { it.shortChip }
        val dynamicTopics = (userTrackChips + channels.map { it.topicTag } + allVideos.map { it.topicTag })
            .filter { it.isNotBlank() && it != "General" }
            .distinct()
        val chips = (listOf("All", "Trending", "Queue", "Playlists") + dynamicTopics).distinct()

        val queuedIds = queuedVideos.map { it.videoId }.toSet()
        val trendingEnriched = trendingRaw.map { vid ->
            vid.copy(isQueued = vid.videoId in queuedIds)
        }

        // Build one unified, pure vertical YouTube-style feed list (zero horizontal video carousels)
        val verticalItems: List<FeedLectureItem> = when (ctrl.selectedChip) {
            "Trending" -> trendingEnriched.map { FeedLectureItem(it, isTrendingDiscovery = true) }
            "Queue", "Playlists" -> emptyList()
            "All" -> {
                val creatorItems = allVideos.map { FeedLectureItem(it, isTrendingDiscovery = false) }
                val existingIds = allVideos.map { it.videoId }.toHashSet()
                val trendingExtras = trendingEnriched
                    .filter { it.videoId !in existingIds }
                    .map { FeedLectureItem(it, isTrendingDiscovery = true) }
                // Interleave top trending topic lectures cleanly into the vertical YouTube-style feed
                val merged = mutableListOf<FeedLectureItem>()
                var cIdx = 0
                var tIdx = 0
                while (cIdx < creatorItems.size || tIdx < trendingExtras.size) {
                    repeat(2) {
                        if (cIdx < creatorItems.size) merged += creatorItems[cIdx++]
                    }
                    if (tIdx < trendingExtras.size) {
                        merged += trendingExtras[tIdx++]
                    }
                }
                merged
            }
            else -> {
                val topicCreators = allVideos
                    .filter { it.topicTag.equals(ctrl.selectedChip, ignoreCase = true) }
                    .map { FeedLectureItem(it, isTrendingDiscovery = false) }
                val existingIds = topicCreators.map { it.video.videoId }.toHashSet()
                val topicTrending = trendingEnriched
                    .filter {
                        it.topicTag.equals(ctrl.selectedChip, ignoreCase = true) &&
                            it.videoId !in existingIds
                    }
                    .map { FeedLectureItem(it, isTrendingDiscovery = true) }
                topicCreators + topicTrending
            }
        }

        FeedUiState(
            channels = channels,
            verticalFeedItems = verticalItems,
            latestResumeVideo = continueWatching.firstOrNull(),
            queuedVideos = queuedVideos,
            playlists = allPlaylists,
            selectedChip = ctrl.selectedChip,
            availableChips = chips,
            selectedTopicsLabel = userTrackChips.take(3).joinToString(" · "),
            isSyncing = ctrl.isSyncing,
            isTrendingLoading = ctrl.isTrendingLoading,
            syncStatusMessage = ctrl.syncStatusMessage,
            activePlaylist = ctrl.activePlaylist,
            activePlaylistVideos = playlistVids,
            isPlaylistLoading = ctrl.isPlaylistLoading
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(30_000),
        initialValue = FeedUiState()
    )

    fun selectTopicChip(chip: String) {
        controls.update { it.copy(selectedChip = chip) }
    }

    fun refreshFeed(silent: Boolean = false) {
        if (controls.value.isSyncing) return
        viewModelScope.launch {
            controls.update { it.copy(isSyncing = true, syncStatusMessage = null) }
            val prefs = studyRepository.preferencesFlow.first()
            launch { loadTrendingForTopics(prefs.selectedTracks, prefs.preferredLanguage) }
            val summary = youTubeRepository.syncAllChannels()
            val message = if (silent) {
                null
            } else {
                when {
                    summary.syncedChannels == 0 && summary.failedChannels > 0 ->
                        "Showing cached offline lectures."
                    summary.failedChannels > 0 ->
                        "Updated ${summary.syncedChannels} creator(s)."
                    else ->
                        "Feed updated."
                }
            }
            controls.update { it.copy(isSyncing = false, syncStatusMessage = message) }
        }
    }

    private suspend fun loadTrendingForTopics(
        selectedTracks: Set<String>,
        preferredLanguage: String
    ) {
        controls.update { it.copy(isTrendingLoading = true) }
        youTubeRepository.fetchTrendingForTopics(selectedTracks, preferredLanguage)
            .onSuccess { videos ->
                if (videos.isNotEmpty()) {
                    rawTrendingVideos.value = videos
                }
            }
        controls.update { it.copy(isTrendingLoading = false) }
    }

    fun openLectureItem(
        item: FeedLectureItem,
        onReady: (videoId: String, seekSeconds: Long) -> Unit
    ) {
        if (!item.isTrendingDiscovery) {
            onReady(item.video.videoId, item.video.lastWatchedPositionMs / 1000L)
            return
        }
        viewModelScope.launch {
            youTubeRepository.cacheAdHocVideo(item.video, markQueued = false)
            onReady(item.video.videoId, 0L)
        }
    }

    fun toggleLectureQueue(item: FeedLectureItem) {
        viewModelScope.launch {
            if (item.video.isQueued) {
                youTubeRepository.toggleVideoQueued(item.video.videoId, currentlyQueued = true)
                controls.update { it.copy(syncStatusMessage = "Removed from Study Queue.") }
            } else if (item.isTrendingDiscovery) {
                youTubeRepository.cacheAdHocVideo(item.video, markQueued = true)
                controls.update { it.copy(syncStatusMessage = "Added to Study Queue.") }
            } else {
                youTubeRepository.toggleVideoQueued(item.video.videoId, currentlyQueued = false)
                controls.update { it.copy(syncStatusMessage = "Added to Study Queue.") }
            }
        }
    }

    fun toggleVideoQueue(video: CachedVideoEntity) {
        viewModelScope.launch {
            youTubeRepository.toggleVideoQueued(video.videoId, video.isQueued)
            controls.update {
                it.copy(
                    syncStatusMessage = if (video.isQueued) {
                        "Removed from Study Queue."
                    } else {
                        "Added to Study Queue."
                    }
                )
            }
        }
    }

    fun dismissSyncMessage() {
        controls.update { it.copy(syncStatusMessage = null) }
    }

    fun clearCompletedFromQueue() {
        viewModelScope.launch {
            youTubeRepository.clearCompletedFromQueue()
        }
    }

    fun openPlaylist(playlist: CachedPlaylistEntity) {
        controls.update { it.copy(activePlaylist = playlist, isPlaylistLoading = true) }
        viewModelScope.launch {
            youTubeRepository.syncPlaylistVideos(playlist.playlistUrl, playlist.topicTag)
            controls.update { it.copy(isPlaylistLoading = false) }
        }
        viewModelScope.launch {
            youTubeRepository.observePlaylistVideos(playlist.playlistUrl).collect { videos ->
                if (controls.value.activePlaylist?.playlistUrl == playlist.playlistUrl) {
                    activePlaylistVideos.value = videos
                }
            }
        }
    }

    fun closePlaylist() {
        controls.update { it.copy(activePlaylist = null, isPlaylistLoading = false) }
        activePlaylistVideos.value = emptyList()
    }

    class Factory(
        private val youTubeRepository: YouTubeRepository,
        private val studyRepository: StudyRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FeedViewModel(youTubeRepository, studyRepository) as T
        }
    }
}
