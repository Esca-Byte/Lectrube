package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.CachedVideoEntity
import com.example.data.local.entity.WhitelistedChannelEntity
import com.example.domain.YouTubeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ChannelsUiState(
    val channels: List<WhitelistedChannelEntity> = emptyList(),
    val filteredChannels: List<WhitelistedChannelEntity> = emptyList(),
    val recentVideos: List<CachedVideoEntity> = emptyList(),
    val topicTags: List<String> = listOf("All"),
    val selectedTopic: String = "All",
    val selectedChannelUrl: String? = null,
    val isSyncing: Boolean = false
)

class ChannelsViewModel(
    private val youTubeRepository: YouTubeRepository
) : ViewModel() {

    private val _selectedTopic = MutableStateFlow("All")
    private val _selectedChannelUrl = MutableStateFlow<String?>(null)
    private val _isSyncing = MutableStateFlow(false)

    val uiState: StateFlow<ChannelsUiState> = combine(
        youTubeRepository.whitelistedChannels,
        youTubeRepository.feedVideos,
        _selectedTopic,
        _selectedChannelUrl,
        _isSyncing
    ) { channels, videos, topic, selectedChannelUrl, syncing ->
        val tags = listOf("All") + channels.map { it.topicTag }.distinct().sorted()
        val activeTopic = if (topic in tags) topic else "All"

        val filteredChannels = if (activeTopic == "All") {
            channels
        } else {
            channels.filter { it.topicTag.equals(activeTopic, ignoreCase = true) }
        }

        val activeChannelUrl = selectedChannelUrl?.takeIf { url ->
            filteredChannels.any { it.channelUrl == url }
        }

        val recentVideos = when {
            activeChannelUrl != null -> videos.filter { it.channelUrl == activeChannelUrl }
            activeTopic != "All" -> videos.filter { it.topicTag.equals(activeTopic, ignoreCase = true) }
            else -> videos
        }.take(40)

        ChannelsUiState(
            channels = channels,
            filteredChannels = filteredChannels,
            recentVideos = recentVideos,
            topicTags = tags,
            selectedTopic = activeTopic,
            selectedChannelUrl = activeChannelUrl,
            isSyncing = syncing
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(30_000),
        initialValue = ChannelsUiState()
    )

    fun selectTopic(topic: String) {
        _selectedTopic.value = topic
        _selectedChannelUrl.value = null
    }

    fun toggleChannelFilter(channelUrl: String) {
        _selectedChannelUrl.value = if (_selectedChannelUrl.value == channelUrl) null else channelUrl
    }

    fun refreshChannels() {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            runCatching { youTubeRepository.syncAllChannels() }
            _isSyncing.value = false
        }
    }

    fun toggleVideoQueued(video: CachedVideoEntity) {
        viewModelScope.launch {
            youTubeRepository.toggleVideoQueued(video.videoId, video.isQueued)
        }
    }

    class Factory(
        private val youTubeRepository: YouTubeRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChannelsViewModel(youTubeRepository) as T
        }
    }
}
