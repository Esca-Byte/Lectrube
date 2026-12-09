package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.CachedPlaylistEntity
import com.example.data.local.entity.CachedVideoEntity
import com.example.domain.YouTubeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChannelDetailUiState(
    val channelUrl: String = "",
    val name: String = "",
    val avatarUrl: String = "",
    val subscriberText: String = "",
    val description: String = "",
    val topicTag: String = "General",
    val isWhitelisted: Boolean = false,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val videos: List<CachedVideoEntity> = emptyList(),
    val playlists: List<CachedPlaylistEntity> = emptyList(),
    val queuedVideoIds: Set<String> = emptySet(),
    val activePlaylist: CachedPlaylistEntity? = null,
    val activePlaylistVideos: List<CachedVideoEntity> = emptyList(),
    val isPlaylistLoading: Boolean = false,
    val statusMessage: String? = null
)

class ChannelDetailViewModel(
    private val channelUrl: String,
    private val initialName: String,
    private val initialAvatarUrl: String,
    private val initialTopicTag: String,
    private val youTubeRepository: YouTubeRepository
) : ViewModel() {

    private data class LoadedChannelData(
        val name: String = "",
        val avatarUrl: String = "",
        val subscriberText: String = "",
        val description: String = "",
        val isLoading: Boolean = true,
        val errorMessage: String? = null,
        val remoteVideos: List<CachedVideoEntity> = emptyList(),
        val remotePlaylists: List<CachedPlaylistEntity> = emptyList(),
        val activePlaylist: CachedPlaylistEntity? = null,
        val activePlaylistVideos: List<CachedVideoEntity> = emptyList(),
        val isPlaylistLoading: Boolean = false,
        val statusMessage: String? = null
    )

    private val loaded = MutableStateFlow(
        LoadedChannelData(
            name = initialName,
            avatarUrl = initialAvatarUrl,
            isLoading = true
        )
    )

    val uiState: StateFlow<ChannelDetailUiState> = combine(
        youTubeRepository.whitelistedChannels,
        youTubeRepository.observeVideosForChannel(channelUrl, initialName),
        youTubeRepository.queuedVideos,
        loaded
    ) { channels, cachedChannelVideos, queued, state ->
        val matchedChannel = channels.firstOrNull { it.channelUrl == channelUrl }
        val queuedIds = queued.map { it.videoId }.toSet()
        val displayVideos = if (state.remoteVideos.isNotEmpty()) {
            state.remoteVideos.map { vid ->
                vid.copy(isQueued = vid.videoId in queuedIds)
            }
        } else {
            cachedChannelVideos
        }

        ChannelDetailUiState(
            channelUrl = channelUrl,
            name = state.name.ifBlank { matchedChannel?.name ?: initialName },
            avatarUrl = state.avatarUrl.ifBlank { matchedChannel?.avatarUrl ?: initialAvatarUrl },
            subscriberText = state.subscriberText.ifBlank { matchedChannel?.subscriberText.orEmpty() },
            description = state.description,
            topicTag = matchedChannel?.topicTag ?: initialTopicTag,
            isWhitelisted = matchedChannel != null,
            isLoading = state.isLoading && displayVideos.isEmpty(),
            errorMessage = if (displayVideos.isEmpty()) state.errorMessage else null,
            videos = displayVideos,
            playlists = state.remotePlaylists,
            queuedVideoIds = queuedIds,
            activePlaylist = state.activePlaylist,
            activePlaylistVideos = state.activePlaylistVideos,
            isPlaylistLoading = state.isPlaylistLoading,
            statusMessage = state.statusMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ChannelDetailUiState(
            channelUrl = channelUrl,
            name = initialName,
            avatarUrl = initialAvatarUrl,
            topicTag = initialTopicTag,
            isLoading = true
        )
    )

    init {
        refreshChannel()
    }

    fun refreshChannel() {
        viewModelScope.launch {
            loaded.update { it.copy(isLoading = true, errorMessage = null) }
            youTubeRepository.fetchChannelDetail(
                channelUrl = channelUrl,
                fallbackName = initialName,
                fallbackAvatarUrl = initialAvatarUrl,
                topicTag = initialTopicTag
            ).onSuccess { detail ->
                loaded.update {
                    it.copy(
                        name = detail.name,
                        avatarUrl = detail.avatarUrl,
                        subscriberText = detail.subscriberText,
                        description = detail.description,
                        isLoading = false,
                        remoteVideos = detail.videos,
                        remotePlaylists = detail.playlists
                    )
                }
            }.onFailure { err ->
                loaded.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Could not load channel videos right now."
                    )
                }
            }
        }
    }

    fun toggleWhitelist() {
        val current = uiState.value
        viewModelScope.launch {
            if (current.isWhitelisted) {
                youTubeRepository.unsubscribeChannel(channelUrl)
                loaded.update { it.copy(statusMessage = "Removed ${current.name} from your feed.") }
            } else {
                youTubeRepository.subscribeChannel(
                    channelUrl = channelUrl,
                    name = current.name,
                    avatarUrl = current.avatarUrl,
                    subscriberText = current.subscriberText,
                    topicTag = current.topicTag,
                    preFetchedVideos = loaded.value.remoteVideos,
                    preFetchedPlaylists = loaded.value.remotePlaylists
                )
                loaded.update { it.copy(statusMessage = "Added ${current.name} to your Home feed.") }
            }
        }
    }

    fun prepareAndOpenVideo(video: CachedVideoEntity, onReady: (String, Long) -> Unit) {
        viewModelScope.launch {
            youTubeRepository.cacheAdHocVideo(video)
            onReady(video.videoId, video.lastWatchedPositionMs / 1000L)
        }
    }

    fun toggleVideoQueue(video: CachedVideoEntity) {
        viewModelScope.launch {
            val currentlyQueued = video.videoId in uiState.value.queuedVideoIds
            if (currentlyQueued) {
                youTubeRepository.toggleVideoQueued(video.videoId, currentlyQueued = true)
                loaded.update { it.copy(statusMessage = "Removed from Study Queue.") }
            } else {
                youTubeRepository.cacheAdHocVideo(video, markQueued = true)
                loaded.update { it.copy(statusMessage = "Added to Study Queue.") }
            }
        }
    }

    fun openPlaylist(playlist: CachedPlaylistEntity) {
        loaded.update { it.copy(activePlaylist = playlist, isPlaylistLoading = true, activePlaylistVideos = emptyList()) }
        viewModelScope.launch {
            youTubeRepository.subscribePlaylist(
                playlistUrl = playlist.playlistUrl,
                title = playlist.title,
                channelName = playlist.channelName,
                thumbnailUrl = playlist.thumbnailUrl,
                videoCount = playlist.videoCount,
                topicTag = playlist.topicTag
            )
            youTubeRepository.observePlaylistVideos(playlist.playlistUrl).collect { vids ->
                if (loaded.value.activePlaylist?.playlistUrl == playlist.playlistUrl) {
                    loaded.update { it.copy(activePlaylistVideos = vids, isPlaylistLoading = false) }
                }
            }
        }
    }

    fun closePlaylist() {
        loaded.update { it.copy(activePlaylist = null, activePlaylistVideos = emptyList(), isPlaylistLoading = false) }
    }

    fun dismissStatus() {
        loaded.update { it.copy(statusMessage = null) }
    }

    class Factory(
        private val channelUrl: String,
        private val initialName: String,
        private val initialAvatarUrl: String,
        private val initialTopicTag: String,
        private val youTubeRepository: YouTubeRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChannelDetailViewModel(
                channelUrl = channelUrl,
                initialName = initialName,
                initialAvatarUrl = initialAvatarUrl,
                initialTopicTag = initialTopicTag,
                youTubeRepository = youTubeRepository
            ) as T
        }
    }
}
