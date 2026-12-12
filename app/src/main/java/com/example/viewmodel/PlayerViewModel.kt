package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.extractor.AudioTrackOption
import com.example.data.extractor.ExtractedPlaybackStreams
import com.example.data.extractor.ReturnYouTubeDislikeVotes
import com.example.data.extractor.SponsorSegment
import com.example.data.extractor.StreamSourceType
import com.example.data.extractor.SubtitleTrackOption
import com.example.data.extractor.TranscriptCue
import com.example.data.extractor.VideoChapter
import com.example.data.extractor.VideoCommentItem
import com.example.data.extractor.VideoQualityOption
import com.example.data.local.PlaybackBackend
import com.example.data.local.UserPreferences
import com.example.data.local.VideoFitMode
import com.example.data.local.entity.CachedVideoEntity
import com.example.data.local.entity.DownloadedLectureEntity
import com.example.data.local.entity.VideoNoteEntity
import com.example.data.local.entity.WhitelistedChannelEntity
import com.example.domain.StudyRepository
import com.example.domain.StudyTracksCatalog
import com.example.domain.YouTubeRepository
import com.example.playback.ActivePlaybackSession
import com.example.playback.EngineMode
import com.example.playback.PlaybackProgressState
import com.example.playback.PlaybackSessionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlayerCommunityState(
    val rydVotes: ReturnYouTubeDislikeVotes? = null,
    val comments: List<VideoCommentItem> = emptyList(),
    val commentsTotalCount: Long = -1L,
    val commentsNextPageToken: String? = null,
    val isCommentsLoading: Boolean = false,
    val isMoreCommentsLoading: Boolean = false,
    val commentsDisabled: Boolean = false,
    val commentsError: String? = null,
    val activeReplyParent: VideoCommentItem? = null,
    val replies: List<VideoCommentItem> = emptyList(),
    val isRepliesLoading: Boolean = false,
    val toastMessage: String? = null
)

data class PlayerTranscriptState(
    val cues: List<TranscriptCue> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val searchQuery: String = "",
    val activeTrackLanguage: String? = null,
    val activeTrackLabel: String = ""
)

data class PlayerUiState(
    val videoId: String = "",
    val videoTitle: String = "Study Lecture",
    val channelName: String = "",
    val channelUrl: String = "",
    val channelAvatarUrl: String = "",
    val channelSubscriberText: String = "",
    val channelVerified: Boolean = false,
    val isChannelFollowed: Boolean = false,
    val thumbnailUrl: String = "",
    val description: String = "",
    val uploadDateText: String = "",
    val viewCount: Long = -1L,
    val likeCount: Long = -1L,
    val dislikeCount: Long = -1L,
    val tags: List<String> = emptyList(),
    val topicTag: String = "General",
    val isCompleted: Boolean = false,
    val isQueued: Boolean = false,
    val queuedVideos: List<CachedVideoEntity> = emptyList(),
    val relatedVideos: List<CachedVideoEntity> = emptyList(),
    val nextQueuedVideo: CachedVideoEntity? = null,
    val downloadEntry: DownloadedLectureEntity? = null,
    val engineMode: EngineMode = EngineMode.Loading,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isAudioOnly: Boolean = false,
    val isOfflineLocalPlayback: Boolean = false,
    val isLiveStream: Boolean = false,
    val isLooping: Boolean = false,
    val isTemporary2xHold: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val effectiveSpeed: Float = 1.0f,
    val skipSilenceEnabled: Boolean = false,
    val volumeBoostEnabled: Boolean = false,
    val showCommentsInPlayer: Boolean = true,
    val activeBackendLabel: String = "",
    val preferredBackend: PlaybackBackend = PlaybackBackend.AUTO,
    val selectedQualityLabel: String = "Auto",
    val qualityOptions: List<VideoQualityOption> = emptyList(),
    val audioTrackOptions: List<AudioTrackOption> = emptyList(),
    val selectedAudioTrackId: String = "default",
    val subtitleTracks: List<SubtitleTrackOption> = emptyList(),
    val selectedSubtitleLanguage: String? = null,
    val captionsEnabled: Boolean = false,
    val chapters: List<VideoChapter> = emptyList(),
    val sponsorSegments: List<SponsorSegment> = emptyList(),
    val sponsorBlockEnabled: Boolean = true,
    val videoFitMode: VideoFitMode = VideoFitMode.FIT,
    val doubleTapSkipSeconds: Int = 10,
    val initialSeekSeconds: Long = 0L,
    val notes: List<VideoNoteEntity> = emptyList(),
    val sleepTimerRemainingSeconds: Long? = null,
    val sleepTimerEndOfVideo: Boolean = false,
    val seekRequestNonce: Long = 0L,
    val pendingExternalSeekMs: Long? = null,
    val pendingExternalPlayCommand: Boolean? = null,
    val community: PlayerCommunityState = PlayerCommunityState(),
    val transcript: PlayerTranscriptState = PlayerTranscriptState()
) {
    val isSleepTimerActive: Boolean get() = sleepTimerRemainingSeconds != null || sleepTimerEndOfVideo
}

class PlayerViewModel(
    private val videoId: String,
    private val initialSeekSeconds: Long,
    private val youTubeRepository: YouTubeRepository,
    private val studyRepository: StudyRepository,
    private val playbackSessionManager: PlaybackSessionManager
) : ViewModel() {

    val progressState: StateFlow<PlaybackProgressState> = playbackSessionManager.progressState
    val captionLines: StateFlow<List<String>> = playbackSessionManager.captionLines
    private val communityState = MutableStateFlow(PlayerCommunityState())
    private val transcriptState = MutableStateFlow(PlayerTranscriptState())
    private var commentsFetchedOnce = false
    private var lastLoadedTranscriptKey: String? = null

    val uiState: StateFlow<PlayerUiState> = combine(
        youTubeRepository.observeVideoById(videoId),
        youTubeRepository.queuedVideos,
        youTubeRepository.whitelistedChannels,
        youTubeRepository.observeDownloadById(videoId),
        studyRepository.observeNotesForVideo(videoId),
        studyRepository.preferencesFlow,
        playbackSessionManager.sessionState,
        combine(communityState, transcriptState) { comm, tr -> comm to tr }
    ) { values ->
        val cachedVideo = values[0] as CachedVideoEntity?
        @Suppress("UNCHECKED_CAST")
        val queuedList = values[1] as List<CachedVideoEntity>
        @Suppress("UNCHECKED_CAST")
        val channels = values[2] as List<WhitelistedChannelEntity>
        val downloadEntry = values[3] as DownloadedLectureEntity?
        @Suppress("UNCHECKED_CAST")
        val notes = values[4] as List<VideoNoteEntity>
        val prefs = values[5] as UserPreferences
        val session = values[6] as ActivePlaybackSession
        @Suppress("UNCHECKED_CAST")
        val commPair = values[7] as Pair<PlayerCommunityState, PlayerTranscriptState>
        val comm = commPair.first
        val tr = commPair.second

        val matchesActive = session.videoId == videoId
        val readyStreams: ExtractedPlaybackStreams? =
            if (matchesActive) (session.engineMode as? EngineMode.Media3Ready)?.streams else null

        val currentIndex = queuedList.indexOfFirst { it.videoId == videoId }
        val nextQueued = if (currentIndex >= 0) {
            queuedList.drop(currentIndex + 1).firstOrNull { !it.isCompleted }
                ?: queuedList.firstOrNull { it.videoId != videoId && !it.isCompleted }
        } else {
            queuedList.firstOrNull { it.videoId != videoId && !it.isCompleted }
        }

        val resolvedChannelName = readyStreams?.channelName?.takeIf { it.isNotBlank() }
            ?: cachedVideo?.channelName?.takeIf { it.isNotBlank() }
            ?: if (matchesActive) session.channelName else ""
        val resolvedChannelUrl = readyStreams?.channelUrl?.takeIf { it.isNotBlank() }
            ?: cachedVideo?.channelUrl.orEmpty()
        val isFollowed = channels.any {
            (resolvedChannelUrl.isNotBlank() && it.channelUrl.equals(resolvedChannelUrl, ignoreCase = true)) ||
                (resolvedChannelName.isNotBlank() && it.name.equals(resolvedChannelName, ignoreCase = true))
        }

        val ryd = comm.rydVotes
        val effectiveViews = readyStreams?.viewCount?.takeIf { it >= 0L } ?: ryd?.viewCount ?: -1L
        val effectiveLikes = readyStreams?.likeCount?.takeIf { it >= 0L } ?: ryd?.likes ?: -1L
        val effectiveDislikes = ryd?.dislikes?.takeIf { it >= 0L }
            ?: readyStreams?.dislikeCount?.takeIf { it >= 0L }
            ?: -1L

        val queuedIds = queuedList.map { it.videoId }.toSet()
        val relatedEnriched = readyStreams?.relatedVideos.orEmpty().map { rel ->
            rel.copy(isQueued = rel.videoId in queuedIds)
        }

        PlayerUiState(
            videoId = videoId,
            videoTitle = readyStreams?.title?.takeIf { it.isNotBlank() }
                ?: cachedVideo?.title?.takeIf { it.isNotBlank() }
                ?: if (matchesActive) session.title else "Study Lecture",
            channelName = resolvedChannelName,
            channelUrl = resolvedChannelUrl,
            channelAvatarUrl = readyStreams?.channelAvatarUrl.orEmpty(),
            channelSubscriberText = readyStreams?.channelSubscriberText.orEmpty(),
            channelVerified = readyStreams?.channelVerified ?: false,
            isChannelFollowed = isFollowed,
            thumbnailUrl = cachedVideo?.thumbnailUrl?.takeIf { it.isNotBlank() }
                ?: readyStreams?.thumbnailUrl?.takeIf { it.isNotBlank() }
                ?: if (matchesActive) session.thumbnailUrl else "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
            description = readyStreams?.description.orEmpty(),
            uploadDateText = readyStreams?.uploadDateText?.takeIf { it.isNotBlank() }
                ?: cachedVideo?.uploadDateText.orEmpty(),
            viewCount = effectiveViews,
            likeCount = effectiveLikes,
            dislikeCount = effectiveDislikes,
            tags = readyStreams?.tags.orEmpty(),
            topicTag = cachedVideo?.topicTag ?: if (matchesActive) session.topicTag else "General",
            isCompleted = cachedVideo?.isCompleted ?: false,
            isQueued = cachedVideo?.isQueued ?: false,
            queuedVideos = queuedList,
            relatedVideos = relatedEnriched,
            nextQueuedVideo = nextQueued,
            downloadEntry = downloadEntry,
            engineMode = if (matchesActive) session.engineMode else EngineMode.Loading,
            isPlaying = matchesActive && session.isPlaying,
            isBuffering = !matchesActive || session.isBuffering,
            isAudioOnly = session.isAudioOnly,
            isOfflineLocalPlayback = matchesActive && session.isOfflineLocalPlayback,
            isLiveStream = matchesActive && session.isLiveStream,
            isLooping = session.isLooping,
            isTemporary2xHold = matchesActive && session.isTemporary2xHold,
            playbackSpeed = session.playbackSpeed,
            effectiveSpeed = session.effectiveSpeed,
            skipSilenceEnabled = session.skipSilenceEnabled,
            volumeBoostEnabled = session.volumeBoostEnabled,
            showCommentsInPlayer = prefs.showCommentsInPlayer,
            activeBackendLabel = if (matchesActive) session.activeBackendLabel else "",
            preferredBackend = session.preferredBackend,
            selectedQualityLabel = if (matchesActive) session.selectedQualityLabel else "Auto",
            qualityOptions = if (matchesActive) session.qualityOptions else emptyList(),
            audioTrackOptions = if (matchesActive) session.audioTrackOptions else emptyList(),
            selectedAudioTrackId = if (matchesActive) session.selectedAudioTrackId else "default",
            subtitleTracks = if (matchesActive) session.subtitleTracks else emptyList(),
            selectedSubtitleLanguage = if (matchesActive) session.selectedSubtitleLanguage else null,
            captionsEnabled = session.captionsEnabled,
            chapters = if (matchesActive) session.chapters else emptyList(),
            sponsorSegments = if (matchesActive) session.sponsorSegments else emptyList(),
            sponsorBlockEnabled = session.sponsorBlockEnabled,
            videoFitMode = session.videoFitMode,
            doubleTapSkipSeconds = session.doubleTapSkipSeconds,
            initialSeekSeconds = initialSeekSeconds,
            notes = notes,
            sleepTimerRemainingSeconds = session.sleepTimerRemainingSeconds,
            sleepTimerEndOfVideo = session.sleepTimerEndOfVideo,
            seekRequestNonce = if (matchesActive) session.seekRequestNonce else 0L,
            pendingExternalSeekMs = if (matchesActive) session.pendingExternalSeekMs else null,
            pendingExternalPlayCommand = if (matchesActive) session.pendingExternalPlayCommand else null,
            community = comm,
            transcript = tr
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PlayerUiState(videoId = videoId, initialSeekSeconds = initialSeekSeconds)
    )

    init {
        playbackSessionManager.openVideo(
            videoId = videoId,
            initialSeekSeconds = initialSeekSeconds,
            forceReload = false
        )

        // Ensure video exists in local cache so history & bookmark actions always persist cleanly
        viewModelScope.launch {
            youTubeRepository.cacheAdHocVideo(
                CachedVideoEntity(
                    videoId = videoId,
                    channelUrl = "",
                    channelName = "",
                    title = "Study Lecture",
                    thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                    durationSeconds = 0L,
                    topicTag = "General"
                )
            )
        }

        // Fetch ReturnYouTubeDislike votes concurrently
        viewModelScope.launch {
            val votes = youTubeRepository.fetchDislikeVotes(videoId)
            if (votes != null) {
                communityState.update { it.copy(rydVotes = votes) }
            }
        }
    }

    fun getExoPlayer(): ExoPlayer = playbackSessionManager.getOrCreatePlayer()

    fun ensureTranscriptLoaded(forceReload: Boolean = false) {
        val currentState = uiState.value
        val tracks = currentState.subtitleTracks
        val selectedLang = currentState.selectedSubtitleLanguage
        val track = tracks.firstOrNull {
            selectedLang != null && it.languageCode.equals(selectedLang, ignoreCase = true)
        }
            ?: tracks.firstOrNull { it.languageCode.startsWith("en", ignoreCase = true) && !it.isAutoGenerated }
            ?: tracks.firstOrNull { it.languageCode.startsWith("en", ignoreCase = true) }
            ?: tracks.firstOrNull()

        if (track == null) {
            if (currentState.engineMode !is EngineMode.Loading) {
                transcriptState.update {
                    it.copy(
                        isLoading = false,
                        cues = emptyList(),
                        errorMessage = "No transcript or captions available for this video."
                    )
                }
            }
            return
        }

        val trackKey = "${track.languageCode}:${track.url}"
        if (!forceReload && lastLoadedTranscriptKey == trackKey &&
            (transcriptState.value.cues.isNotEmpty() || transcriptState.value.isLoading)
        ) {
            return
        }

        launchTranscriptFetch(track)
    }

    private fun launchTranscriptFetch(track: SubtitleTrackOption) {
        val trackKey = "${track.languageCode}:${track.url}"
        lastLoadedTranscriptKey = trackKey
        transcriptState.update {
            it.copy(
                isLoading = true,
                errorMessage = null,
                activeTrackLanguage = track.languageCode,
                activeTrackLabel = track.label
            )
        }
        viewModelScope.launch {
            youTubeRepository.fetchTranscriptCues(track.url)
                .onSuccess { cues ->
                    transcriptState.update {
                        it.copy(
                            cues = cues,
                            isLoading = false,
                            errorMessage = if (cues.isEmpty()) "No spoken lines found in ${track.label}." else null
                        )
                    }
                }
                .onFailure { err ->
                    transcriptState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Unable to load transcript."
                        )
                    }
                }
        }
    }

    fun updateTranscriptSearchQuery(query: String) {
        transcriptState.update { it.copy(searchQuery = query) }
    }

    fun ensureCommentsLoaded() {
        if (commentsFetchedOnce || communityState.value.isCommentsLoading) return
        commentsFetchedOnce = true
        loadInitialComments()
    }

    fun loadInitialComments() {
        viewModelScope.launch {
            communityState.update { it.copy(isCommentsLoading = true, commentsError = null) }
            youTubeRepository.fetchVideoComments(videoId, nextPageToken = null)
                .onSuccess { page ->
                    communityState.update {
                        it.copy(
                            isCommentsLoading = false,
                            comments = page.comments,
                            commentsTotalCount = page.totalCount,
                            commentsNextPageToken = page.nextPageToken,
                            commentsDisabled = page.commentsDisabled,
                            commentsError = null
                        )
                    }
                }
                .onFailure { err ->
                    communityState.update {
                        it.copy(
                            isCommentsLoading = false,
                            commentsError = err.message ?: "Comments unavailable right now."
                        )
                    }
                }
        }
    }

    fun loadMoreComments() {
        val nextToken = communityState.value.commentsNextPageToken ?: return
        if (communityState.value.isMoreCommentsLoading) return
        viewModelScope.launch {
            communityState.update { it.copy(isMoreCommentsLoading = true) }
            youTubeRepository.fetchVideoComments(videoId, nextPageToken = nextToken)
                .onSuccess { page ->
                    communityState.update {
                        val existingIds = it.comments.map { c -> c.id }.toHashSet()
                        val added = page.comments.filter { c -> existingIds.add(c.id) }
                        it.copy(
                            isMoreCommentsLoading = false,
                            comments = it.comments + added,
                            commentsNextPageToken = page.nextPageToken
                        )
                    }
                }
                .onFailure {
                    communityState.update { it.copy(isMoreCommentsLoading = false) }
                }
        }
    }

    fun openCommentReplies(comment: VideoCommentItem) {
        val token = comment.repliesToken ?: return
        communityState.update {
            it.copy(
                activeReplyParent = comment,
                replies = emptyList(),
                isRepliesLoading = true
            )
        }
        viewModelScope.launch {
            youTubeRepository.fetchCommentReplies(videoId, token)
                .onSuccess { page ->
                    communityState.update {
                        it.copy(
                            replies = page.comments,
                            isRepliesLoading = false
                        )
                    }
                }
                .onFailure {
                    communityState.update { it.copy(isRepliesLoading = false) }
                }
        }
    }

    fun closeCommentReplies() {
        communityState.update {
            it.copy(activeReplyParent = null, replies = emptyList(), isRepliesLoading = false)
        }
    }

    fun toggleFollowChannel() {
        val state = uiState.value
        val url = state.channelUrl.ifBlank {
            if (state.channelName.isNotBlank()) "https://www.youtube.com/@${state.channelName.replace(" ", "")}" else ""
        }
        if (url.isBlank() || state.channelName.isBlank()) return
        viewModelScope.launch {
            if (state.isChannelFollowed) {
                youTubeRepository.unsubscribeChannel(url)
                communityState.update { it.copy(toastMessage = "Unfollowed ${state.channelName}") }
            } else {
                val tag = StudyTracksCatalog.inferTopicTag("${state.channelName} ${state.videoTitle}", state.topicTag)
                youTubeRepository.subscribeChannel(
                    channelUrl = url,
                    name = state.channelName,
                    avatarUrl = state.channelAvatarUrl,
                    subscriberText = state.channelSubscriberText,
                    topicTag = tag
                )
                communityState.update { it.copy(toastMessage = "Added ${state.channelName} to Channels") }
            }
        }
    }

    fun startOfflineDownload(chosenQuality: VideoQualityOption?, audioOnly: Boolean) {
        val state = uiState.value
        val ready = state.engineMode as? EngineMode.Media3Ready
        if (ready != null && ready.streams.sourceType != StreamSourceType.LOCAL_FILE) {
            youTubeRepository.startOfflineDownload(ready.streams, chosenQuality, audioOnly)
            communityState.update {
                it.copy(
                    toastMessage = if (audioOnly) "Downloading offline audio..." else "Downloading offline lecture..."
                )
            }
        } else {
            viewModelScope.launch {
                youTubeRepository.extractPlaybackStreams(videoId).onSuccess { fresh ->
                    youTubeRepository.startOfflineDownload(fresh, chosenQuality, audioOnly)
                    communityState.update {
                        it.copy(
                            toastMessage = if (audioOnly) "Downloading offline audio..." else "Downloading offline lecture..."
                        )
                    }
                }.onFailure {
                    communityState.update { it.copy(toastMessage = "Direct stream required for offline download.") }
                }
            }
        }
    }

    fun deleteOfflineDownload() {
        youTubeRepository.deleteOfflineDownload(videoId)
        communityState.update { it.copy(toastMessage = "Removed offline download.") }
    }

    fun saveDownloadToDevice() {
        viewModelScope.launch {
            youTubeRepository.exportDownloadToDevice(videoId)
                .onSuccess { path ->
                    communityState.update { it.copy(toastMessage = "Saved to $path") }
                }
                .onFailure { err ->
                    communityState.update { it.copy(toastMessage = err.message ?: "Could not save to device") }
                }
        }
    }

    fun dismissToast() {
        communityState.update { it.copy(toastMessage = null) }
    }

    fun toggleRelatedVideoQueue(video: CachedVideoEntity) {
        viewModelScope.launch {
            if (video.isQueued) {
                youTubeRepository.toggleVideoQueued(video.videoId, currentlyQueued = true)
            } else {
                val tag = StudyTracksCatalog.inferTopicTag("${video.title} ${video.channelName}", uiState.value.topicTag)
                youTubeRepository.cacheAdHocVideo(video.copy(topicTag = tag), markQueued = true)
            }
        }
    }

    fun prepareAndPlayRelated(video: CachedVideoEntity, onReady: (String, Long) -> Unit) {
        viewModelScope.launch {
            val tag = StudyTracksCatalog.inferTopicTag("${video.title} ${video.channelName}", uiState.value.topicTag)
            youTubeRepository.cacheAdHocVideo(video.copy(topicTag = tag), markQueued = false)
            onReady(video.videoId, 0L)
        }
    }

    fun reloadStream() {
        val currentSec = (progressState.value.positionMs / 1000L).coerceAtLeast(initialSeekSeconds)
        playbackSessionManager.openVideo(
            videoId = videoId,
            initialSeekSeconds = currentSec,
            forceReload = true
        )
    }

    fun switchBackend(backend: PlaybackBackend) {
        playbackSessionManager.switchBackendAndReload(backend)
    }

    fun selectQuality(option: VideoQualityOption) {
        playbackSessionManager.selectQuality(option)
    }

    fun selectAudioTrack(track: AudioTrackOption) {
        playbackSessionManager.selectAudioTrack(track)
    }

    fun selectSubtitleLanguage(languageCode: String?) {
        playbackSessionManager.selectSubtitleLanguage(languageCode)
        if (languageCode != null && lastLoadedTranscriptKey != null) {
            val targetTrack = uiState.value.subtitleTracks.firstOrNull {
                it.languageCode.equals(languageCode, ignoreCase = true)
            }
            if (targetTrack != null &&
                "${targetTrack.languageCode}:${targetTrack.url}" != lastLoadedTranscriptKey
            ) {
                launchTranscriptFetch(targetTrack)
            }
        }
    }

    fun toggleAudioOnly() {
        playbackSessionManager.toggleAudioOnlyMode()
    }

    fun toggleLooping() {
        playbackSessionManager.toggleLooping()
    }

    fun toggleSkipSilence() {
        playbackSessionManager.toggleSkipSilence()
    }

    fun toggleVolumeBoost() {
        playbackSessionManager.toggleVolumeBoost()
    }

    fun setTemporarySpeedHold(holding: Boolean) {
        playbackSessionManager.setTemporarySpeedHold(holding)
    }

    fun toggleCaptions() {
        playbackSessionManager.toggleCaptions()
    }

    fun setVideoFitMode(mode: VideoFitMode) {
        playbackSessionManager.setVideoFitMode(mode)
    }

    fun cycleVideoFitMode() {
        val entries = VideoFitMode.entries
        val next = entries[(entries.indexOf(uiState.value.videoFitMode) + 1) % entries.size]
        playbackSessionManager.setVideoFitMode(next)
    }

    fun setDoubleTapSkipSeconds(seconds: Int) {
        viewModelScope.launch {
            studyRepository.setDoubleTapSkipSeconds(seconds)
        }
    }

    fun setSponsorBlockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            studyRepository.setSponsorBlockEnabled(enabled)
        }
    }

    fun togglePlayPause() {
        playbackSessionManager.togglePlayPause()
    }

    fun setPlaybackSpeed(speed: Float) {
        playbackSessionManager.setPlaybackSpeed(speed)
    }

    fun seekBySeconds(deltaSeconds: Int) {
        playbackSessionManager.seekBySeconds(deltaSeconds)
    }

    fun requestSeekToSeconds(seconds: Long) {
        playbackSessionManager.seekToSeconds(seconds)
    }

    fun clearPendingExternalSeek() {
        playbackSessionManager.clearPendingExternalSeek()
    }

    fun clearPendingExternalPlayCommand() {
        playbackSessionManager.clearPendingExternalPlayCommand()
    }

    fun reportExternalPosition(positionMs: Long) {
        playbackSessionManager.reportExternalPosition(positionMs)
    }

    fun reportExternalPlayingState(playing: Boolean) {
        playbackSessionManager.reportExternalPlayingState(playing)
    }

    fun reportExternalDuration(durationMs: Long) {
        playbackSessionManager.reportExternalDuration(durationMs)
    }

    fun undoLastSponsorSkip() {
        playbackSessionManager.undoLastSponsorSkip()
    }

    fun dismissSkipNotice() {
        playbackSessionManager.dismissSkipNotice()
    }

    fun setSleepTimerMinutes(minutes: Int) {
        playbackSessionManager.setSleepTimerMinutes(minutes)
    }

    fun setSleepTimerEndOfVideo() {
        playbackSessionManager.setSleepTimerEndOfVideo()
    }

    fun cancelSleepTimer() {
        playbackSessionManager.cancelSleepTimer()
    }

    fun toggleCompleted() {
        val next = !uiState.value.isCompleted
        viewModelScope.launch {
            youTubeRepository.markVideoCompleted(videoId, next)
        }
    }

    fun toggleQueued() {
        val currentlyQueued = uiState.value.isQueued
        viewModelScope.launch {
            youTubeRepository.toggleVideoQueued(videoId, currentlyQueued)
        }
    }

    fun addCurrentLectureToPlan() {
        val current = uiState.value
        val durationSec = (progressState.value.durationMs / 1000L).coerceAtLeast(1800L)
        viewModelScope.launch {
            val block = studyRepository.scheduleLectureBlock(
                title = current.videoTitle,
                topicTag = current.topicTag,
                durationSeconds = durationSec,
                dayOffset = 0L
            )
            val timeStr = StudyRepository.formatMinuteSlot(block.startMinuteOfDay)
            communityState.update {
                it.copy(toastMessage = "Scheduled in Today's Plan at $timeStr (${block.durationMinutes}m)")
            }
        }
    }

    fun addTimestampedNote(noteText: String, timestampSeconds: Long) {
        if (noteText.isBlank()) return
        val current = uiState.value
        viewModelScope.launch {
            studyRepository.addVideoNote(
                videoId = videoId,
                videoTitle = current.videoTitle,
                channelName = current.channelName,
                timestampSeconds = timestampSeconds,
                noteText = noteText,
                topicTag = current.topicTag
            )
        }
    }

    fun deleteNote(noteId: Long) {
        viewModelScope.launch {
            studyRepository.deleteNote(noteId)
        }
    }

    class Factory(
        private val videoId: String,
        private val initialSeekSeconds: Long,
        private val youTubeRepository: YouTubeRepository,
        private val studyRepository: StudyRepository,
        private val playbackSessionManager: PlaybackSessionManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlayerViewModel(
                videoId = videoId,
                initialSeekSeconds = initialSeekSeconds,
                youTubeRepository = youTubeRepository,
                studyRepository = studyRepository,
                playbackSessionManager = playbackSessionManager
            ) as T
        }
    }
}
