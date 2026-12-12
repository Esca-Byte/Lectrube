package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.extractor.SearchDurationFilter
import com.example.data.extractor.SearchFilterType
import com.example.data.extractor.SearchSortOrder
import com.example.data.extractor.SearchUploadDateFilter
import com.example.data.extractor.YouTubeDeepLinkTarget
import com.example.data.extractor.YouTubeExtractorService
import com.example.data.extractor.YouTubeSearchResult
import com.example.data.local.entity.CachedVideoEntity
import com.example.domain.StudyRepository
import com.example.domain.StudyTracksCatalog
import com.example.domain.YouTubeRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val filterType: SearchFilterType = SearchFilterType.ALL,
    val durationFilter: SearchDurationFilter = SearchDurationFilter.ANY,
    val uploadDateFilter: SearchUploadDateFilter = SearchUploadDateFilter.ANY,
    val sortOrder: SearchSortOrder = SearchSortOrder.RELEVANCE,
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val suggestions: List<String> = emptyList(),
    val searchHistory: List<String> = emptyList(),
    val quickStudyTopics: List<String> = emptyList(),
    val saveSearchHistory: Boolean = true,
    val detectedDeepLink: YouTubeDeepLinkTarget? = null,
    val results: List<YouTubeSearchResult> = emptyList(),
    val errorMessage: String? = null,
    val statusBanner: String? = null,
    val whitelistedChannelUrls: Set<String> = emptySet(),
    val savedPlaylistUrls: Set<String> = emptySet(),
    val queuedVideoIds: Set<String> = emptySet()
) {
    val hasActiveFilters: Boolean
        get() = filterType != SearchFilterType.ALL ||
            durationFilter != SearchDurationFilter.ANY ||
            uploadDateFilter != SearchUploadDateFilter.ANY ||
            sortOrder != SearchSortOrder.RELEVANCE
}

class SearchViewModel(
    private val youTubeRepository: YouTubeRepository,
    private val studyRepository: StudyRepository
) : ViewModel() {

    private data class LocalSearchState(
        val query: String = "",
        val filterType: SearchFilterType = SearchFilterType.ALL,
        val durationFilter: SearchDurationFilter = SearchDurationFilter.ANY,
        val uploadDateFilter: SearchUploadDateFilter = SearchUploadDateFilter.ANY,
        val sortOrder: SearchSortOrder = SearchSortOrder.RELEVANCE,
        val isSearching: Boolean = false,
        val hasSearched: Boolean = false,
        val suggestions: List<String> = emptyList(),
        val results: List<YouTubeSearchResult> = emptyList(),
        val errorMessage: String? = null,
        val statusBanner: String? = null
    )

    private val local = MutableStateFlow(LocalSearchState())
    private var suggestionJob: Job? = null

    val uiState: StateFlow<SearchUiState> = combine(
        youTubeRepository.whitelistedChannels,
        youTubeRepository.playlists,
        youTubeRepository.queuedVideos,
        studyRepository.preferencesFlow
            .map { Triple(it.selectedTracks, it.searchHistory, it.saveSearchHistory) }
            .distinctUntilChanged(),
        local
    ) { channels, playlists, queued, prefSlice, state ->
        val (selectedTracks, searchHistory, saveSearchHistory) = prefSlice
        val quickTopics = selectedTracks
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .ifEmpty { listOf("DSA & Algorithms", "System Design", "Linear Algebra", "Organic Chemistry") }
            .take(4)

        val detectedLink = if (state.query.contains("youtube.com", true) || state.query.contains("youtu.be", true)) {
            YouTubeExtractorService.parseYouTubeDeepLink(state.query)
        } else null

        SearchUiState(
            query = state.query,
            filterType = state.filterType,
            durationFilter = state.durationFilter,
            uploadDateFilter = state.uploadDateFilter,
            sortOrder = state.sortOrder,
            isSearching = state.isSearching,
            hasSearched = state.hasSearched,
            suggestions = state.suggestions,
            searchHistory = searchHistory,
            quickStudyTopics = quickTopics,
            saveSearchHistory = saveSearchHistory,
            detectedDeepLink = detectedLink,
            results = state.results,
            errorMessage = state.errorMessage,
            statusBanner = state.statusBanner,
            whitelistedChannelUrls = channels.map { it.channelUrl }.toSet(),
            savedPlaylistUrls = playlists.map { it.playlistUrl }.toSet(),
            queuedVideoIds = queued.map { it.videoId }.toSet()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SearchUiState()
    )

    fun updateQuery(query: String) {
        local.update {
            it.copy(
                query = query,
                errorMessage = null,
                hasSearched = if (query.isBlank()) false else it.hasSearched,
                suggestions = if (query.isBlank()) emptyList() else it.suggestions,
                results = if (query.isBlank()) emptyList() else it.results
            )
        }
        suggestionJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length >= 2 && !trimmed.startsWith("http", ignoreCase = true)) {
            suggestionJob = viewModelScope.launch {
                delay(250L)
                val items = youTubeRepository.fetchSearchSuggestions(trimmed)
                if (local.value.query.trim() == trimmed) {
                    local.update { it.copy(suggestions = items) }
                }
            }
        }
    }

    fun removeHistoryItem(item: String) {
        viewModelScope.launch {
            studyRepository.removeSearchHistoryEntry(item)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            studyRepository.clearSearchHistory()
        }
    }

    fun selectFilter(filter: SearchFilterType) {
        local.update { it.copy(filterType = filter) }
        if (local.value.query.isNotBlank() && local.value.hasSearched) {
            submitSearch(filter = filter)
        }
    }

    fun selectDurationFilter(duration: SearchDurationFilter) {
        local.update { it.copy(durationFilter = duration) }
        if (local.value.query.isNotBlank() && local.value.hasSearched) {
            submitSearch(duration = duration)
        }
    }

    fun selectUploadDateFilter(uploadDate: SearchUploadDateFilter) {
        local.update { it.copy(uploadDateFilter = uploadDate) }
        if (local.value.query.isNotBlank() && local.value.hasSearched) {
            submitSearch(uploadDate = uploadDate)
        }
    }

    fun selectSortOrder(sort: SearchSortOrder) {
        local.update { it.copy(sortOrder = sort) }
        if (local.value.query.isNotBlank() && local.value.hasSearched) {
            submitSearch(sort = sort)
        }
    }

    fun resetFilters() {
        local.update {
            it.copy(
                filterType = SearchFilterType.ALL,
                durationFilter = SearchDurationFilter.ANY,
                uploadDateFilter = SearchUploadDateFilter.ANY,
                sortOrder = SearchSortOrder.RELEVANCE
            )
        }
        if (local.value.query.isNotBlank() && local.value.hasSearched) {
            submitSearch(
                filter = SearchFilterType.ALL,
                duration = SearchDurationFilter.ANY,
                uploadDate = SearchUploadDateFilter.ANY,
                sort = SearchSortOrder.RELEVANCE
            )
        }
    }

    fun submitSearch(
        query: String = local.value.query,
        filter: SearchFilterType = local.value.filterType,
        duration: SearchDurationFilter = local.value.durationFilter,
        uploadDate: SearchUploadDateFilter = local.value.uploadDateFilter,
        sort: SearchSortOrder = local.value.sortOrder
    ) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        suggestionJob?.cancel()
        local.update {
            it.copy(
                query = trimmed,
                filterType = filter,
                durationFilter = duration,
                uploadDateFilter = uploadDate,
                sortOrder = sort,
                isSearching = true,
                hasSearched = true,
                suggestions = emptyList(),
                errorMessage = null
            )
        }
        viewModelScope.launch {
            if (!trimmed.startsWith("http", ignoreCase = true)) {
                studyRepository.recordSearchQuery(trimmed)
            }
            youTubeRepository.searchYouTube(
                query = trimmed,
                filterType = filter,
                durationFilter = duration,
                uploadDateFilter = uploadDate,
                sortOrder = sort
            )
                .onSuccess { items ->
                    local.update {
                        it.copy(
                            isSearching = false,
                            results = items,
                            errorMessage = if (items.isEmpty()) "No lectures or channels match these filters for \"$trimmed\"." else null
                        )
                    }
                }
                .onFailure { err ->
                    local.update {
                        it.copy(
                            isSearching = false,
                            errorMessage = err.message ?: "Search unavailable offline."
                        )
                    }
                }
        }
    }

    fun dismissBanner() {
        local.update { it.copy(statusBanner = null) }
    }

    fun prepareVideoForPlayback(
        video: YouTubeSearchResult.VideoResult,
        onReady: (String) -> Unit
    ) {
        viewModelScope.launch {
            val tag = StudyTracksCatalog.inferTopicTag("${video.title} ${video.channelName}", "General")
            youTubeRepository.cacheAdHocVideo(
                CachedVideoEntity(
                    videoId = video.videoId,
                    channelUrl = video.channelUrl,
                    channelName = video.channelName,
                    title = video.title,
                    thumbnailUrl = video.thumbnailUrl,
                    durationSeconds = video.durationSeconds,
                    uploadDateText = video.uploadDateText,
                    publishedOrder = System.currentTimeMillis(),
                    topicTag = tag
                )
            )
            onReady(video.videoId)
        }
    }

    fun toggleQueueVideo(video: YouTubeSearchResult.VideoResult, currentlyQueued: Boolean) {
        viewModelScope.launch {
            if (currentlyQueued) {
                youTubeRepository.toggleVideoQueued(video.videoId, currentlyQueued = true)
                local.update { it.copy(statusBanner = "Removed from Study Queue.") }
            } else {
                val tag = StudyTracksCatalog.inferTopicTag("${video.title} ${video.channelName}", "General")
                youTubeRepository.cacheAdHocVideo(
                    video = CachedVideoEntity(
                        videoId = video.videoId,
                        channelUrl = video.channelUrl,
                        channelName = video.channelName,
                        title = video.title,
                        thumbnailUrl = video.thumbnailUrl,
                        durationSeconds = video.durationSeconds,
                        uploadDateText = video.uploadDateText,
                        publishedOrder = System.currentTimeMillis(),
                        topicTag = tag
                    ),
                    markQueued = true
                )
                local.update { it.copy(statusBanner = "Added to Study Queue.") }
            }
        }
    }

    fun toggleChannelWhitelist(result: YouTubeSearchResult.ChannelResult, isWhitelisted: Boolean) {
        viewModelScope.launch {
            if (isWhitelisted) {
                youTubeRepository.unsubscribeChannel(result.channelUrl)
                local.update { it.copy(statusBanner = "Removed ${result.name} from your feed.") }
            } else {
                val tag = StudyTracksCatalog.inferTopicTag("${result.name} ${result.description} ${local.value.query}", "General")
                youTubeRepository.subscribeChannel(
                    channelUrl = result.channelUrl,
                    name = result.name,
                    avatarUrl = result.avatarUrl,
                    subscriberText = if (result.subscriberCount > 0) "${result.subscriberCount / 1000}K subscribers" else "",
                    topicTag = tag
                )
                local.update { it.copy(statusBanner = "Added ${result.name} to your feed.") }
            }
        }
    }

    fun savePlaylist(result: YouTubeSearchResult.PlaylistResult) {
        viewModelScope.launch {
            val tag = StudyTracksCatalog.inferTopicTag("${result.title} ${result.uploaderName} ${local.value.query}", "General")
            youTubeRepository.subscribePlaylist(
                playlistUrl = result.playlistUrl,
                title = result.title,
                channelName = result.uploaderName,
                thumbnailUrl = result.thumbnailUrl,
                videoCount = result.streamCount.toInt().coerceAtLeast(0),
                topicTag = tag
            )
            local.update { it.copy(statusBanner = "Saved playlist \"${result.title}\".") }
        }
    }

    class Factory(
        private val youTubeRepository: YouTubeRepository,
        private val studyRepository: StudyRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SearchViewModel(youTubeRepository, studyRepository) as T
        }
    }
}
