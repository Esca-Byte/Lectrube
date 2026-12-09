package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.extractor.SearchFilterType
import com.example.data.extractor.YouTubeDeepLinkTarget
import com.example.data.extractor.YouTubeExtractorService
import com.example.data.extractor.YouTubeSearchResult
import com.example.data.local.entity.CachedVideoEntity
import com.example.domain.CuratedChannel
import com.example.domain.StudyRepository
import com.example.domain.StudyTracksCatalog
import com.example.domain.YouTubeRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val filterType: SearchFilterType = SearchFilterType.ALL,
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val suggestions: List<String> = emptyList(),
    val searchHistory: List<String> = emptyList(),
    val saveSearchHistory: Boolean = true,
    val detectedDeepLink: YouTubeDeepLinkTarget? = null,
    val results: List<YouTubeSearchResult> = emptyList(),
    val errorMessage: String? = null,
    val statusBanner: String? = null,
    val whitelistedChannelUrls: Set<String> = emptySet(),
    val savedPlaylistUrls: Set<String> = emptySet(),
    val queuedVideoIds: Set<String> = emptySet(),
    val popularFieldFilter: String = "Your Tracks",
    val popularLanguageFilter: String = "All",
    val popularChannels: List<CuratedChannel> = StudyTracksCatalog.popularChannels
)

class SearchViewModel(
    private val youTubeRepository: YouTubeRepository,
    private val studyRepository: StudyRepository
) : ViewModel() {

    private data class LocalSearchState(
        val query: String = "",
        val filterType: SearchFilterType = SearchFilterType.ALL,
        val isSearching: Boolean = false,
        val hasSearched: Boolean = false,
        val suggestions: List<String> = emptyList(),
        val results: List<YouTubeSearchResult> = emptyList(),
        val errorMessage: String? = null,
        val statusBanner: String? = null,
        val popularFieldFilter: String = "Your Tracks",
        val popularLanguageFilter: String = "All"
    )

    private val local = MutableStateFlow(LocalSearchState())
    private var suggestionJob: Job? = null

    val uiState: StateFlow<SearchUiState> = combine(
        youTubeRepository.whitelistedChannels,
        youTubeRepository.playlists,
        youTubeRepository.queuedVideos,
        studyRepository.preferencesFlow,
        local
    ) { channels, playlists, queued, prefs, state ->
        val popularByField = when (state.popularFieldFilter) {
            "All Fields" -> StudyTracksCatalog.popularChannels
            "Your Tracks" -> StudyTracksCatalog.curatedChannelsFor(
                selectedTracks = prefs.selectedTracks,
                preferredLanguage = "Both",
                includeAllFields = prefs.selectedTracks.isEmpty()
            )
            else -> StudyTracksCatalog.popularChannels.filter {
                it.topicTag.equals(state.popularFieldFilter, ignoreCase = true) ||
                    it.trackId.equals(state.popularFieldFilter, ignoreCase = true)
            }
        }
        val filteredPopular = when (state.popularLanguageFilter) {
            "English" -> popularByField.filter { it.language == "English" }
            "Hindi-English" -> popularByField.filter { it.language == "Hindi-English" }
            else -> popularByField
        }

        val detectedLink = if (state.query.contains("youtube.com", true) || state.query.contains("youtu.be", true)) {
            YouTubeExtractorService.parseYouTubeDeepLink(state.query)
        } else null

        SearchUiState(
            query = state.query,
            filterType = state.filterType,
            isSearching = state.isSearching,
            hasSearched = state.hasSearched,
            suggestions = state.suggestions,
            searchHistory = prefs.searchHistory,
            saveSearchHistory = prefs.saveSearchHistory,
            detectedDeepLink = detectedLink,
            results = state.results,
            errorMessage = state.errorMessage,
            statusBanner = state.statusBanner,
            whitelistedChannelUrls = channels.map { it.channelUrl }.toSet(),
            savedPlaylistUrls = playlists.map { it.playlistUrl }.toSet(),
            queuedVideoIds = queued.map { it.videoId }.toSet(),
            popularFieldFilter = state.popularFieldFilter,
            popularLanguageFilter = state.popularLanguageFilter,
            popularChannels = filteredPopular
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
        if (local.value.query.isNotBlank()) {
            submitSearch(local.value.query, filter)
        }
    }

    fun submitSearch(
        query: String = local.value.query,
        filter: SearchFilterType = local.value.filterType
    ) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        suggestionJob?.cancel()
        local.update {
            it.copy(
                query = trimmed,
                filterType = filter,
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
            youTubeRepository.searchYouTube(trimmed, filter)
                .onSuccess { items ->
                    local.update {
                        it.copy(
                            isSearching = false,
                            results = items,
                            errorMessage = if (items.isEmpty()) "No lectures or channels found for \"$trimmed\"." else null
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

    fun setPopularFieldFilter(field: String) {
        local.update { it.copy(popularFieldFilter = field) }
    }

    fun setPopularLanguageFilter(lang: String) {
        local.update { it.copy(popularLanguageFilter = lang) }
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

    fun toggleCuratedChannel(channel: CuratedChannel, isWhitelisted: Boolean) {
        viewModelScope.launch {
            if (isWhitelisted) {
                youTubeRepository.unsubscribeChannel(channel.channelUrl)
                local.update { it.copy(statusBanner = "Removed ${channel.name} from your feed.") }
            } else {
                youTubeRepository.subscribeChannel(
                    channelUrl = channel.channelUrl,
                    name = channel.name,
                    avatarUrl = "",
                    subscriberText = "${channel.focusSummary} · ${channel.language}",
                    topicTag = channel.topicTag
                )
                local.update { it.copy(statusBanner = "Added ${channel.name} to your feed.") }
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
