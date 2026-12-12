package com.example.playback

import android.content.Context
import android.content.Intent
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.example.data.extractor.AudioTrackOption
import com.example.data.extractor.DownloaderImpl
import com.example.data.extractor.ExtractedPlaybackStreams
import com.example.data.extractor.SponsorSegment
import com.example.data.extractor.StreamSourceType
import com.example.data.extractor.SubtitleTrackOption
import com.example.data.extractor.VideoChapter
import com.example.data.extractor.VideoQualityOption
import com.example.data.local.PlaybackBackend
import com.example.data.local.VideoFitMode
import com.example.domain.StudyRepository
import com.example.domain.YouTubeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

sealed class EngineMode {
    data object Idle : EngineMode()
    data object Loading : EngineMode()
    data class Media3Ready(val streams: ExtractedPlaybackStreams) : EngineMode()
    data class IFrameFallback(val videoId: String, val reason: String?) : EngineMode()
}

data class SkippedSegmentNotice(
    val segment: SponsorSegment,
    val returnPositionMs: Long,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class ActivePlaybackSession(
    val videoId: String = "",
    val title: String = "Study Lecture",
    val channelName: String = "",
    val thumbnailUrl: String = "",
    val topicTag: String = "General",
    val engineMode: EngineMode = EngineMode.Idle,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isAudioOnly: Boolean = false,
    val isOfflineLocalPlayback: Boolean = false,
    val isLiveStream: Boolean = false,
    val isLooping: Boolean = false,
    val isTemporary2xHold: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val skipSilenceEnabled: Boolean = false,
    val volumeBoostEnabled: Boolean = false,
    val activeBackendLabel: String = "",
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
    val preferredBackend: PlaybackBackend = PlaybackBackend.AUTO,
    val sleepTimerRemainingSeconds: Long? = null,
    val sleepTimerEndOfVideo: Boolean = false,
    val seekRequestNonce: Long = 0L,
    val pendingExternalSeekMs: Long? = null,
    val pendingExternalPlayCommand: Boolean? = null
) {
    val hasActiveVideo: Boolean get() = videoId.isNotBlank() && engineMode !is EngineMode.Idle
    val isSleepTimerActive: Boolean get() = sleepTimerRemainingSeconds != null || sleepTimerEndOfVideo
    val effectiveSpeed: Float get() = if (isTemporary2xHold) maxOf(2.0f, playbackSpeed + 0.5f) else playbackSpeed
}

data class PlaybackProgressState(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val activeChapterIndex: Int = -1,
    val recentSkipNotice: SkippedSegmentNotice? = null
)

class PlaybackSessionManager(
    private val appContext: Context,
    private val youTubeRepository: YouTubeRepository,
    private val studyRepository: StudyRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _sessionState = MutableStateFlow(ActivePlaybackSession())
    val sessionState: StateFlow<ActivePlaybackSession> = _sessionState.asStateFlow()

    private val _progressState = MutableStateFlow(PlaybackProgressState())
    val progressState: StateFlow<PlaybackProgressState> = _progressState.asStateFlow()

    private val _captionLines = MutableStateFlow<List<String>>(emptyList())
    val captionLines: StateFlow<List<String>> = _captionLines.asStateFlow()

    private var exoPlayer: ExoPlayer? = null
    private var attachedSubtitleLanguages: Set<String> = emptySet()
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var loudnessSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var loadJob: Job? = null
    private var tickerJob: Job? = null
    private var metadataJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var lastPersistedPositionMs: Long = -1L
    private val skippedSegmentIds = mutableSetOf<String>()
    private var liveReloadAttempted: Boolean = false
    private val failedSourceKeys = mutableSetOf<String>()
    private var skipMergedSubtitlesForSession: Boolean = false
    private var streamRefreshAttempted: Boolean = false
    private var audioFallbackAttempted: Boolean = false
    private var audioFallbackActive: Boolean = false

    init {
        scope.launch {
            studyRepository.preferencesFlow.collect { prefs ->
                _sessionState.update { current ->
                    current.copy(
                        sponsorBlockEnabled = prefs.sponsorBlockEnabled,
                        videoFitMode = prefs.videoFitMode,
                        doubleTapSkipSeconds = prefs.doubleTapSkipSeconds,
                        captionsEnabled = prefs.captionsEnabled,
                        preferredBackend = prefs.preferredBackend,
                        skipSilenceEnabled = prefs.skipSilenceEnabled,
                        volumeBoostEnabled = prefs.volumeBoostEnabled
                    )
                }
                applyCaptionsPreference(prefs.captionsEnabled)
                applySkipSilence(prefs.skipSilenceEnabled)
                applyVolumeBoost(prefs.volumeBoostEnabled)
            }
        }
    }

    @OptIn(UnstableApi::class)
    fun preWarmMediaCache() {
        getSharedSimpleCache(appContext)
    }

    @OptIn(UnstableApi::class)
    fun getOrCreatePlayer(): ExoPlayer {
        val existing = exoPlayer
        if (existing != null) return existing

        val trackSelector = DefaultTrackSelector(appContext).apply {
            setParameters(
                buildUponParameters()
                    .setTunnelingEnabled(false)
                    .setAllowVideoMixedMimeTypeAdaptiveness(true)
                    .setAllowAudioMixedMimeTypeAdaptiveness(true)
            )
        }

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 8_000,
                /* maxBufferMs = */ 30_000,
                /* bufferForPlaybackMs = */ 500,
                /* bufferForPlaybackAfterRebufferMs = */ 1_500
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        return ExoPlayer.Builder(appContext)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                skipSilenceEnabled = _sessionState.value.skipSilenceEnabled
                addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _sessionState.update { it.copy(isPlaying = isPlaying) }
                        if (isPlaying) {
                            startProgressTicker()
                            ensureMediaServiceStarted()
                            applyVolumeBoost(_sessionState.value.volumeBoostEnabled)
                        } else {
                            persistCurrentPositionNow()
                        }
                    }

                    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                        val active = playWhenReady &&
                            playbackState != Player.STATE_ENDED &&
                            playbackState != Player.STATE_IDLE
                        _sessionState.update { it.copy(isPlaying = isPlaying || (active && playbackState == Player.STATE_READY)) }
                    }

                    override fun onCues(cueGroup: CueGroup) {
                        val lines = cueGroup.cues.mapNotNull { cue ->
                            cue.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                        }
                        _captionLines.value = lines
                    }

                    override fun onAudioSessionIdChanged(audioSessionId: Int) {
                        applyVolumeBoost(_sessionState.value.volumeBoostEnabled)
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        val buffering = playbackState == Player.STATE_BUFFERING
                        _sessionState.update { it.copy(isBuffering = buffering) }
                        if (playbackState == Player.STATE_READY) {
                            val dur = duration
                            if (dur != C.TIME_UNSET && dur > 0L) {
                                _progressState.update { it.copy(durationMs = dur) }
                            }
                        } else if (playbackState == Player.STATE_ENDED) {
                            _sessionState.update { it.copy(isPlaying = false) }
                            if (_sessionState.value.sleepTimerEndOfVideo) {
                                pause()
                                cancelSleepTimer()
                            }
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        val session = _sessionState.value
                        val vid = session.videoId
                        if (vid.isBlank()) return

                        // FluxTube Live HLS PlaylistStuck auto-recovery
                        val codeName = error.errorCodeName
                        val isPlaylistStuck = codeName.contains("PlaylistStuck", ignoreCase = true) ||
                            error.cause?.javaClass?.simpleName?.contains("PlaylistStuck", ignoreCase = true) == true
                        if (session.isLiveStream && isPlaylistStuck && !liveReloadAttempted) {
                            liveReloadAttempted = true
                            openVideo(vid, initialSeekSeconds = 0L, forceReload = true)
                            return
                        }

                        failedSourceKeys += currentSourceKey(session)
                        val ready = session.engineMode as? EngineMode.Media3Ready

                        // Tiered Media3 recovery: Progressive -> Hardware-safe H.264 <=720p -> HLS -> DASH
                        if (ready != null && !session.isAudioOnly) {
                            val nextOption = findRecoveryQuality(ready.streams.qualityOptions)
                            if (nextOption != null) {
                                selectQuality(nextOption, isRecovery = true)
                                return
                            }

                            // Retry safest stream without MergingMediaSource subtitle sidecars if timedtext failed
                            if (!skipMergedSubtitlesForSession && ready.streams.subtitleTracks.isNotEmpty()) {
                                skipMergedSubtitlesForSession = true
                                val safest = findSafestStreamOption(ready.streams.qualityOptions)
                                if (safest != null) {
                                    selectQuality(safest, isRecovery = true)
                                    return
                                }
                            }
                        }

                        // Refresh stream URLs once (bypass cache) if URL expired or 403/410 hit mid-stream
                        if (!streamRefreshAttempted && ready != null && !session.isOfflineLocalPlayback) {
                            streamRefreshAttempted = true
                            val resumeSec = (currentPosition.coerceAtLeast(0L) / 1000L)
                            youTubeRepository.invalidateStreamCache(vid)
                            openVideoInternal(
                                videoId = vid,
                                initialSeekSeconds = resumeSec,
                                forceReload = true,
                                overrideBackend = null,
                                preserveRecoveryState = true
                            )
                            return
                        }

                        // Final Media3 tier: Audio-only M4A keeps native speed, background play & notes intact
                        if (!audioFallbackAttempted &&
                            ready != null &&
                            !session.isAudioOnly &&
                            !ready.streams.audioOnlyUrl.isNullOrBlank()
                        ) {
                            audioFallbackAttempted = true
                            audioFallbackActive = true
                            val currentPos = currentPosition.coerceAtLeast(0L)
                            _sessionState.update {
                                it.copy(
                                    isAudioOnly = true,
                                    activeBackendLabel = "Audio Recovery · ${ready.streams.activeBackendLabel}"
                                )
                            }
                            prepareMedia3Source(
                                streams = ready.streams,
                                qualityUrl = ready.streams.videoUrl,
                                audioUrl = ready.streams.audioUrl,
                                sourceType = ready.streams.sourceType,
                                audioOnly = true,
                                seekPositionMs = currentPos,
                                autoPlay = true
                            )
                            return
                        }

                        switchToIFrameFallback(formatPlaybackError(error))
                    }
                })
                exoPlayer = this
            }
    }

    fun openVideo(
        videoId: String,
        initialSeekSeconds: Long = 0L,
        forceReload: Boolean = false,
        overrideBackend: PlaybackBackend? = null
    ) {
        if (forceReload && videoId.isNotBlank()) {
            youTubeRepository.invalidateStreamCache(videoId)
        }
        openVideoInternal(
            videoId = videoId,
            initialSeekSeconds = initialSeekSeconds,
            forceReload = forceReload,
            overrideBackend = overrideBackend,
            preserveRecoveryState = false
        )
    }

    private fun openVideoInternal(
        videoId: String,
        initialSeekSeconds: Long = 0L,
        forceReload: Boolean = false,
        overrideBackend: PlaybackBackend? = null,
        preserveRecoveryState: Boolean = false
    ) {
        if (videoId.isBlank()) return
        val current = _sessionState.value
        if (!forceReload && current.videoId == videoId && current.engineMode !is EngineMode.Idle) {
            if (initialSeekSeconds > 0L) {
                seekToSeconds(initialSeekSeconds)
            }
            return
        }

        persistCurrentPositionNow()
        loadJob?.cancel()
        metadataJob?.cancel()
        skippedSegmentIds.clear()
        lastPersistedPositionMs = -1L
        liveReloadAttempted = false
        if (!preserveRecoveryState) {
            failedSourceKeys.clear()
            skipMergedSubtitlesForSession = false
            streamRefreshAttempted = false
            audioFallbackAttempted = false
            if (audioFallbackActive) {
                audioFallbackActive = false
                _sessionState.update { it.copy(isAudioOnly = false) }
            }
        }

        val initialPosMs = (initialSeekSeconds.coerceAtLeast(0L)) * 1000L
        _progressState.value = PlaybackProgressState(positionMs = initialPosMs)

        metadataJob = scope.launch {
            youTubeRepository.observeVideoById(videoId).collect { cached ->
                if (cached != null && _sessionState.value.videoId == videoId) {
                    _sessionState.update { s ->
                        s.copy(
                            title = cached.title.ifBlank { s.title },
                            channelName = cached.channelName.ifBlank { s.channelName },
                            thumbnailUrl = cached.thumbnailUrl.ifBlank { s.thumbnailUrl },
                            topicTag = cached.topicTag.ifBlank { s.topicTag }
                        )
                    }
                    if (cached.durationSeconds > 0L && _progressState.value.durationMs <= 0L) {
                        _progressState.update { it.copy(durationMs = cached.durationSeconds * 1000L) }
                    }
                }
            }
        }

        _sessionState.update {
            it.copy(
                videoId = videoId,
                engineMode = EngineMode.Loading,
                isPlaying = false,
                isBuffering = true,
                isOfflineLocalPlayback = false,
                isLiveStream = false,
                isTemporary2xHold = false,
                qualityOptions = emptyList(),
                audioTrackOptions = emptyList(),
                subtitleTracks = emptyList(),
                selectedSubtitleLanguage = null,
                chapters = emptyList(),
                sponsorSegments = emptyList(),
                pendingExternalSeekMs = if (initialPosMs > 0L) initialPosMs else null
            )
        }

        scope.launch {
            val segments = youTubeRepository.fetchSponsorSegments(videoId)
            if (_sessionState.value.videoId == videoId) {
                _sessionState.update { it.copy(sponsorSegments = segments) }
            }
        }

        loadJob = scope.launch {
            // 1. Instant Zero-Network Offline Playback if lecture is downloaded locally!
            if (overrideBackend == null) {
                val localDownload = youTubeRepository.getCompletedOfflineLecture(videoId)
                if (localDownload != null && File(localDownload.filePath).exists()) {
                    val offlineOption = VideoQualityOption(
                        label = "Offline · ${localDownload.qualityLabel}",
                        height = if (localDownload.isAudioOnly) 0 else 720,
                        videoUrl = localDownload.filePath,
                        audioUrl = null,
                        isMuxed = true,
                        sourceType = StreamSourceType.LOCAL_FILE
                    )
                    val offlineStreams = ExtractedPlaybackStreams(
                        videoId = videoId,
                        title = localDownload.title,
                        channelName = localDownload.channelName,
                        thumbnailUrl = localDownload.thumbnailUrl,
                        durationSeconds = localDownload.durationSeconds,
                        videoUrl = localDownload.filePath,
                        audioUrl = null,
                        audioOnlyUrl = localDownload.filePath,
                        isMuxed = true,
                        sourceType = StreamSourceType.LOCAL_FILE,
                        activeBackendLabel = "Offline Storage",
                        selectedQualityLabel = offlineOption.label,
                        qualityOptions = listOf(offlineOption)
                    )
                    _sessionState.update { s ->
                        s.copy(
                            title = localDownload.title.ifBlank { s.title },
                            channelName = localDownload.channelName.ifBlank { s.channelName },
                            thumbnailUrl = localDownload.thumbnailUrl.ifBlank { s.thumbnailUrl },
                            engineMode = EngineMode.Media3Ready(offlineStreams),
                            activeBackendLabel = "Offline Storage",
                            selectedQualityLabel = offlineOption.label,
                            qualityOptions = listOf(offlineOption),
                            isAudioOnly = localDownload.isAudioOnly || s.isAudioOnly,
                            isOfflineLocalPlayback = true,
                            isBuffering = false
                        )
                    }
                    if (localDownload.durationSeconds > 0L) {
                        _progressState.update { it.copy(durationMs = localDownload.durationSeconds * 1000L) }
                    }
                    prepareMedia3Source(
                        streams = offlineStreams,
                        qualityUrl = localDownload.filePath,
                        audioUrl = null,
                        sourceType = StreamSourceType.LOCAL_FILE,
                        audioOnly = localDownload.isAudioOnly || _sessionState.value.isAudioOnly,
                        seekPositionMs = initialPosMs,
                        autoPlay = true
                    )

                    // Optionally enrich chapters/description in background if online
                    launch {
                        val prefs = studyRepository.preferencesFlow.first()
                        youTubeRepository.extractPlaybackStreams(
                            videoId = videoId,
                            preferredBackend = prefs.preferredBackend,
                            preferredQuality = prefs.preferredQuality,
                            preferredPipedUrl = prefs.pipedInstanceUrl,
                            preferredInvidiousUrl = prefs.invidiousInstanceUrl
                        ).onSuccess { online ->
                            if (_sessionState.value.videoId == videoId && _sessionState.value.isOfflineLocalPlayback) {
                                val enriched = offlineStreams.copy(
                                    description = online.description,
                                    viewCount = online.viewCount,
                                    likeCount = online.likeCount,
                                    uploadDateText = online.uploadDateText,
                                    channelUrl = online.channelUrl,
                                    channelAvatarUrl = online.channelAvatarUrl,
                                    channelSubscriberText = online.channelSubscriberText,
                                    channelVerified = online.channelVerified,
                                    chapters = online.chapters,
                                    relatedVideos = online.relatedVideos,
                                    tags = online.tags
                                )
                                _sessionState.update {
                                    it.copy(
                                        engineMode = EngineMode.Media3Ready(enriched),
                                        chapters = online.chapters
                                    )
                                }
                            }
                        }
                    }
                    return@launch
                }
            }

            // 2. Online Multi-Backend Extraction
            val prefs = studyRepository.preferencesFlow.first()
            val backendToUse = overrideBackend ?: prefs.preferredBackend
            val result = youTubeRepository.extractPlaybackStreams(
                videoId = videoId,
                preferredBackend = backendToUse,
                preferredQuality = prefs.preferredQuality,
                preferredPipedUrl = prefs.pipedInstanceUrl,
                preferredInvidiousUrl = prefs.invidiousInstanceUrl
            )

            if (_sessionState.value.videoId != videoId) return@launch

            result.onSuccess { streams ->
                val bestSubLang = pickBestSubtitle(streams.subtitleTracks)?.languageCode
                _sessionState.update { s ->
                    s.copy(
                        title = streams.title.ifBlank { s.title },
                        channelName = streams.channelName.ifBlank { s.channelName },
                        thumbnailUrl = streams.thumbnailUrl.ifBlank { s.thumbnailUrl },
                        engineMode = EngineMode.Media3Ready(streams),
                        isLiveStream = streams.isLive,
                        isOfflineLocalPlayback = false,
                        activeBackendLabel = streams.activeBackendLabel,
                        selectedQualityLabel = streams.selectedQualityLabel,
                        qualityOptions = streams.qualityOptions,
                        audioTrackOptions = streams.audioTrackOptions,
                        selectedAudioTrackId = streams.selectedAudioTrackId,
                        subtitleTracks = streams.subtitleTracks,
                        selectedSubtitleLanguage = bestSubLang,
                        chapters = streams.chapters,
                        isBuffering = false
                    )
                }
                if (streams.durationSeconds > 0L) {
                    _progressState.update { it.copy(durationMs = streams.durationSeconds * 1000L) }
                }
                prepareMedia3Source(
                    streams = streams,
                    qualityUrl = streams.videoUrl,
                    audioUrl = streams.audioUrl,
                    sourceType = streams.sourceType,
                    audioOnly = _sessionState.value.isAudioOnly,
                    seekPositionMs = if (streams.isLive) 0L else initialPosMs,
                    autoPlay = true
                )
            }.onFailure { err ->
                exoPlayer?.stop()
                exoPlayer?.clearMediaItems()
                _sessionState.update {
                    it.copy(
                        engineMode = EngineMode.IFrameFallback(videoId, formatExtractionError(err)),
                        activeBackendLabel = "Embedded Web",
                        isBuffering = false
                    )
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun prepareMedia3Source(
        streams: ExtractedPlaybackStreams,
        qualityUrl: String,
        audioUrl: String?,
        sourceType: StreamSourceType,
        audioOnly: Boolean,
        seekPositionMs: Long,
        autoPlay: Boolean
    ) {
        val player = getOrCreatePlayer()
        val session = _sessionState.value

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(DownloaderImpl.EXOPLAYER_USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)

        val cookies = DownloaderImpl.getYouTubeWebViewCookies(qualityUrl)
        if (!cookies.isNullOrBlank()) {
            httpFactory.setDefaultRequestProperties(mapOf("Cookie" to cookies))
        }

        val cachedDataSourceFactory: DataSource.Factory = CacheDataSource.Factory()
            .setCache(getSharedSimpleCache(appContext))
            .setUpstreamDataSourceFactory(httpFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        val mediaMetadata = MediaMetadata.Builder()
            .setTitle(session.title.ifBlank { streams.title })
            .setArtist(session.channelName.ifBlank { streams.channelName })
            .apply {
                val thumb = session.thumbnailUrl.ifBlank { streams.thumbnailUrl }
                if (thumb.isNotBlank()) {
                    setArtworkUri(Uri.parse(thumb))
                }
            }
            .build()

        val selectedLang = session.selectedSubtitleLanguage
            ?: pickBestSubtitle(streams.subtitleTracks)?.languageCode

        // Attach active subtitle track + top English fallback using SingleSampleMediaSource (Progressive/DASH/HLS ignore subtitleConfigurations otherwise!)
        val subsToAttach = if (!audioOnly && !skipMergedSubtitlesForSession && streams.subtitleTracks.isNotEmpty()) {
            buildList {
                selectedLang?.let { lang ->
                    streams.subtitleTracks.firstOrNull { it.languageCode.equals(lang, ignoreCase = true) }?.let { add(it) }
                }
                streams.subtitleTracks.firstOrNull { it.languageCode.startsWith("en", ignoreCase = true) }?.let { enSub ->
                    if (none { it.languageCode.equals(enSub.languageCode, ignoreCase = true) }) add(enSub)
                }
                if (isEmpty()) {
                    add(streams.subtitleTracks.first())
                }
            }
        } else {
            emptyList()
        }
        attachedSubtitleLanguages = subsToAttach.map { it.languageCode.lowercase() }.toSet()

        val subtitleHttpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(DownloaderImpl.USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
            .apply {
                if (!cookies.isNullOrBlank()) {
                    setDefaultRequestProperties(mapOf("Cookie" to cookies))
                }
            }

        val subtitleConfigs = subsToAttach.map { sub ->
            val mime = when {
                sub.mimeType.contains("ttml", true) || sub.url.contains("fmt=ttml", true) -> MimeTypes.APPLICATION_TTML
                sub.mimeType.contains("srt", true) || sub.url.endsWith(".srt", true) -> MimeTypes.APPLICATION_SUBRIP
                else -> MimeTypes.TEXT_VTT
            }
            val isSelected = selectedLang != null && sub.languageCode.equals(selectedLang, ignoreCase = true)
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                .setId(sub.languageCode)
                .setMimeType(mime)
                .setLanguage(sub.languageCode)
                .setLabel(sub.label)
                .setSelectionFlags(if (isSelected) C.SELECTION_FLAG_DEFAULT else 0)
                .build()
        }

        val subtitleSources: List<MediaSource> = subtitleConfigs.map { subConfig ->
            SingleSampleMediaSource.Factory(subtitleHttpFactory)
                .setTreatLoadErrorsAsEndOfStream(true)
                .createMediaSource(subConfig, C.TIME_UNSET)
        }

        fun buildMediaItem(uri: Uri): MediaItem {
            return MediaItem.Builder()
                .setUri(uri)
                .setMediaId(streams.videoId)
                .setMediaMetadata(mediaMetadata)
                .build()
        }

        fun withSubtitles(primary: MediaSource): MediaSource {
            return if (subtitleSources.isEmpty()) {
                primary
            } else {
                MergingMediaSource(primary, *subtitleSources.toTypedArray())
            }
        }

        val effectiveAudioOnlyUrl = streams.audioOnlyUrl?.takeIf { it.isNotBlank() }

        val finalSource = when {
            sourceType == StreamSourceType.LOCAL_FILE -> {
                val localFactory = DefaultDataSource.Factory(appContext, httpFactory)
                val fileUri = Uri.fromFile(File(qualityUrl))
                withSubtitles(
                    ProgressiveMediaSource.Factory(localFactory)
                        .createMediaSource(buildMediaItem(fileUri))
                )
            }
            audioOnly && effectiveAudioOnlyUrl != null && !streams.isLive -> {
                ProgressiveMediaSource.Factory(cachedDataSourceFactory)
                    .createMediaSource(buildMediaItem(Uri.parse(effectiveAudioOnlyUrl)))
            }
            sourceType == StreamSourceType.DASH -> {
                withSubtitles(
                    DashMediaSource.Factory(cachedDataSourceFactory)
                        .createMediaSource(buildMediaItem(Uri.parse(qualityUrl)))
                )
            }
            sourceType == StreamSourceType.HLS -> {
                val factory = if (streams.isLive) {
                    HlsMediaSource.Factory(httpFactory).setAllowChunklessPreparation(true)
                } else {
                    HlsMediaSource.Factory(cachedDataSourceFactory).setAllowChunklessPreparation(true)
                }
                withSubtitles(factory.createMediaSource(buildMediaItem(Uri.parse(qualityUrl))))
            }
            sourceType == StreamSourceType.MERGING && !audioUrl.isNullOrBlank() -> {
                val vSource = ProgressiveMediaSource.Factory(cachedDataSourceFactory)
                    .createMediaSource(buildMediaItem(Uri.parse(qualityUrl)))
                val aSource = ProgressiveMediaSource.Factory(cachedDataSourceFactory)
                    .createMediaSource(MediaItem.fromUri(Uri.parse(audioUrl)))
                MergingMediaSource(vSource, aSource, *subtitleSources.toTypedArray())
            }
            else -> {
                withSubtitles(
                    ProgressiveMediaSource.Factory(cachedDataSourceFactory)
                        .createMediaSource(buildMediaItem(Uri.parse(qualityUrl)))
                )
            }
        }

        player.repeatMode = if (session.isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        player.skipSilenceEnabled = session.skipSilenceEnabled
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, audioOnly && sourceType != StreamSourceType.LOCAL_FILE)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !session.captionsEnabled)
            .setSelectUndeterminedTextLanguage(true)
            .apply {
                if (session.captionsEnabled && !selectedLang.isNullOrBlank()) {
                    setPreferredTextLanguage(selectedLang)
                }
            }
            .build()
        if (!session.captionsEnabled) {
            _captionLines.value = emptyList()
        }
        player.playbackParameters = PlaybackParameters(session.effectiveSpeed)
        player.setMediaSource(finalSource, seekPositionMs.coerceAtLeast(0L))
        player.prepare()
        player.playWhenReady = autoPlay
        applyVolumeBoost(session.volumeBoostEnabled)
        ensureMediaServiceStarted()
        startProgressTicker()
    }

    fun selectQuality(option: VideoQualityOption, isRecovery: Boolean = false) {
        val ready = _sessionState.value.engineMode as? EngineMode.Media3Ready ?: return
        if (!isRecovery) {
            audioFallbackAttempted = false
        }
        val currentPos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: _progressState.value.positionMs
        val wasPlaying = exoPlayer?.playWhenReady ?: true
        val activeAudioUrl = ready.streams.audioTrackOptions
            .firstOrNull { it.id == _sessionState.value.selectedAudioTrackId }
            ?.url
            ?: option.audioUrl
        val resolvedAudioUrl = if (option.sourceType == StreamSourceType.MERGING) activeAudioUrl else null

        val updatedStreams = ready.streams.copy(
            videoUrl = option.videoUrl,
            audioUrl = resolvedAudioUrl,
            isMuxed = option.isMuxed,
            sourceType = option.sourceType,
            selectedQualityLabel = option.label
        )
        _sessionState.update {
            it.copy(
                engineMode = EngineMode.Media3Ready(updatedStreams),
                selectedQualityLabel = option.label,
                isAudioOnly = false,
                isOfflineLocalPlayback = option.sourceType == StreamSourceType.LOCAL_FILE
            )
        }
        prepareMedia3Source(
            streams = updatedStreams,
            qualityUrl = option.videoUrl,
            audioUrl = resolvedAudioUrl,
            sourceType = option.sourceType,
            audioOnly = false,
            seekPositionMs = currentPos,
            autoPlay = wasPlaying
        )
    }

    fun selectAudioTrack(track: AudioTrackOption) {
        val ready = _sessionState.value.engineMode as? EngineMode.Media3Ready ?: return
        val currentPos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: _progressState.value.positionMs
        val wasPlaying = exoPlayer?.playWhenReady ?: true
        val currentSession = _sessionState.value

        // If currently on progressive muxed 360p, switch to a merging video-only quality if available so dubbed audio plays
        val currentVideoUrl: String
        val nextSourceType: StreamSourceType
        if (ready.streams.sourceType == StreamSourceType.MERGING) {
            currentVideoUrl = ready.streams.videoUrl
            nextSourceType = StreamSourceType.MERGING
        } else {
            val mergingQuality = ready.streams.qualityOptions.firstOrNull { it.sourceType == StreamSourceType.MERGING }
            if (mergingQuality != null && !currentSession.isAudioOnly) {
                currentVideoUrl = mergingQuality.videoUrl
                nextSourceType = StreamSourceType.MERGING
            } else {
                currentVideoUrl = ready.streams.videoUrl
                nextSourceType = ready.streams.sourceType
            }
        }

        val updatedStreams = ready.streams.copy(
            videoUrl = currentVideoUrl,
            audioUrl = if (nextSourceType == StreamSourceType.MERGING) track.url else ready.streams.audioUrl,
            audioOnlyUrl = track.url,
            sourceType = nextSourceType,
            isMuxed = nextSourceType != StreamSourceType.MERGING,
            selectedAudioTrackId = track.id
        )
        _sessionState.update {
            it.copy(
                engineMode = EngineMode.Media3Ready(updatedStreams),
                selectedAudioTrackId = track.id
            )
        }
        prepareMedia3Source(
            streams = updatedStreams,
            qualityUrl = updatedStreams.videoUrl,
            audioUrl = updatedStreams.audioUrl,
            sourceType = updatedStreams.sourceType,
            audioOnly = currentSession.isAudioOnly,
            seekPositionMs = currentPos,
            autoPlay = wasPlaying
        )
    }

    fun selectSubtitleLanguage(languageCode: String?) {
        val enabled = !languageCode.isNullOrBlank()
        _sessionState.update {
            it.copy(
                selectedSubtitleLanguage = languageCode,
                captionsEnabled = enabled
            )
        }
        if (!enabled) {
            _captionLines.value = emptyList()
        }
        scope.launch { studyRepository.setCaptionsEnabled(enabled) }

        val ready = _sessionState.value.engineMode as? EngineMode.Media3Ready
        if (enabled && languageCode != null && ready != null &&
            languageCode.lowercase() !in attachedSubtitleLanguages
        ) {
            val currentPos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: _progressState.value.positionMs
            val wasPlaying = exoPlayer?.playWhenReady ?: true
            prepareMedia3Source(
                streams = ready.streams,
                qualityUrl = ready.streams.videoUrl,
                audioUrl = ready.streams.audioUrl,
                sourceType = ready.streams.sourceType,
                audioOnly = _sessionState.value.isAudioOnly,
                seekPositionMs = currentPos,
                autoPlay = wasPlaying
            )
            return
        }

        applyCaptionsPreference(enabled)
    }

    fun toggleAudioOnlyMode() {
        audioFallbackActive = false
        val nextAudioOnly = !_sessionState.value.isAudioOnly
        _sessionState.update { it.copy(isAudioOnly = nextAudioOnly) }
        val ready = _sessionState.value.engineMode as? EngineMode.Media3Ready ?: return
        val currentPos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: _progressState.value.positionMs
        val wasPlaying = exoPlayer?.playWhenReady ?: true
        prepareMedia3Source(
            streams = ready.streams,
            qualityUrl = ready.streams.videoUrl,
            audioUrl = ready.streams.audioUrl,
            sourceType = ready.streams.sourceType,
            audioOnly = nextAudioOnly,
            seekPositionMs = currentPos,
            autoPlay = wasPlaying
        )
    }

    fun toggleLooping() {
        val next = !_sessionState.value.isLooping
        _sessionState.update { it.copy(isLooping = next) }
        exoPlayer?.repeatMode = if (next) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    fun toggleSkipSilence() {
        val next = !_sessionState.value.skipSilenceEnabled
        _sessionState.update { it.copy(skipSilenceEnabled = next) }
        applySkipSilence(next)
        scope.launch { studyRepository.setSkipSilenceEnabled(next) }
    }

    @OptIn(UnstableApi::class)
    private fun applySkipSilence(enabled: Boolean) {
        exoPlayer?.skipSilenceEnabled = enabled
    }

    fun toggleVolumeBoost() {
        val next = !_sessionState.value.volumeBoostEnabled
        _sessionState.update { it.copy(volumeBoostEnabled = next) }
        applyVolumeBoost(next)
        scope.launch { studyRepository.setVolumeBoostEnabled(next) }
    }

    @OptIn(UnstableApi::class)
    private fun applyVolumeBoost(enabled: Boolean) {
        val player = exoPlayer ?: return
        runCatching {
            if (!enabled) {
                loudnessEnhancer?.enabled = false
                return
            }
            val sessionId = player.audioSessionId
            if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) return
            if (loudnessEnhancer == null || loudnessSessionId != sessionId) {
                runCatching { loudnessEnhancer?.release() }
                loudnessEnhancer = LoudnessEnhancer(sessionId)
                loudnessSessionId = sessionId
            }
            loudnessEnhancer?.setTargetGain(VOLUME_BOOST_GAIN_MB)
            loudnessEnhancer?.enabled = true
        }
    }

    /**
     * FluxTube hold-anywhere temporary 2x playback speed boost.
     */
    fun setTemporarySpeedHold(holding: Boolean) {
        if (_sessionState.value.isTemporary2xHold == holding) return
        _sessionState.update { it.copy(isTemporary2xHold = holding) }
        val effective = _sessionState.value.effectiveSpeed
        exoPlayer?.playbackParameters = PlaybackParameters(effective)
    }

    fun switchBackendAndReload(backend: PlaybackBackend) {
        scope.launch {
            studyRepository.setPlaybackBackend(backend)
            val vid = _sessionState.value.videoId
            if (vid.isNotBlank()) {
                val resumeSec = (_progressState.value.positionMs / 1000L).coerceAtLeast(0L)
                openVideo(
                    videoId = vid,
                    initialSeekSeconds = resumeSec,
                    forceReload = true,
                    overrideBackend = backend
                )
            }
        }
    }

    fun switchToIFrameFallback(reason: String? = null) {
        val vid = _sessionState.value.videoId
        if (vid.isBlank()) return
        exoPlayer?.pause()
        exoPlayer?.stop()
        _sessionState.update {
            it.copy(
                engineMode = EngineMode.IFrameFallback(vid, reason),
                activeBackendLabel = "Embedded Web",
                isBuffering = false
            )
        }
    }

    fun togglePlayPause() {
        val session = _sessionState.value
        if (session.engineMode is EngineMode.IFrameFallback) {
            val wantPlay = !session.isPlaying
            _sessionState.update {
                it.copy(
                    isPlaying = wantPlay,
                    pendingExternalPlayCommand = wantPlay,
                    seekRequestNonce = it.seekRequestNonce + 1L
                )
            }
            return
        }
        val player = exoPlayer ?: return
        val activelyIntendedToPlay = player.playWhenReady &&
            player.playbackState != Player.STATE_ENDED &&
            player.playbackState != Player.STATE_IDLE
        if (activelyIntendedToPlay) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0L)
            }
            player.play()
        }
    }

    fun clearPendingExternalPlayCommand() {
        _sessionState.update { it.copy(pendingExternalPlayCommand = null) }
    }

    fun reportExternalPlayingState(playing: Boolean) {
        _sessionState.update { it.copy(isPlaying = playing, isBuffering = false) }
    }

    fun reportExternalDuration(durationMs: Long) {
        if (durationMs > 0L) {
            _progressState.update { it.copy(durationMs = durationMs) }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 3.0f)
        _sessionState.update { it.copy(playbackSpeed = clamped) }
        exoPlayer?.playbackParameters = PlaybackParameters(_sessionState.value.effectiveSpeed)
    }

    fun setVideoFitMode(mode: VideoFitMode) {
        scope.launch {
            studyRepository.setVideoFitMode(mode)
        }
    }

    fun toggleCaptions() {
        val session = _sessionState.value
        val next = !session.captionsEnabled
        val lang = session.selectedSubtitleLanguage
            ?: pickBestSubtitle(session.subtitleTracks)?.languageCode
        _sessionState.update {
            it.copy(
                captionsEnabled = next,
                selectedSubtitleLanguage = lang
            )
        }
        if (!next) {
            _captionLines.value = emptyList()
        }
        scope.launch {
            studyRepository.setCaptionsEnabled(next)
        }
        val ready = session.engineMode as? EngineMode.Media3Ready
        if (next && !lang.isNullOrBlank() && ready != null &&
            lang.lowercase() !in attachedSubtitleLanguages
        ) {
            val currentPos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: _progressState.value.positionMs
            val wasPlaying = exoPlayer?.playWhenReady ?: true
            prepareMedia3Source(
                streams = ready.streams,
                qualityUrl = ready.streams.videoUrl,
                audioUrl = ready.streams.audioUrl,
                sourceType = ready.streams.sourceType,
                audioOnly = session.isAudioOnly,
                seekPositionMs = currentPos,
                autoPlay = wasPlaying
            )
        } else {
            applyCaptionsPreference(next)
        }
    }

    private fun applyCaptionsPreference(enabled: Boolean) {
        if (!enabled) {
            _captionLines.value = emptyList()
        }
        val player = exoPlayer ?: return
        val lang = _sessionState.value.selectedSubtitleLanguage
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
            .setSelectUndeterminedTextLanguage(true)
            .apply {
                if (enabled && !lang.isNullOrBlank()) {
                    setPreferredTextLanguage(lang)
                }
            }
            .build()
    }

    fun seekToSeconds(seconds: Long) {
        val targetMs = seconds.coerceAtLeast(0L) * 1000L
        // FluxTube SponsorBlock re-arming: if user seeks earlier than a skipped segment, allow re-skipping
        val targetSec = targetMs / 1000.0
        _sessionState.value.sponsorSegments.forEach { seg ->
            if (targetSec < seg.startSeconds) {
                skippedSegmentIds.remove(seg.uuid)
            }
        }

        if (_sessionState.value.engineMode is EngineMode.Media3Ready) {
            exoPlayer?.seekTo(targetMs)
            _progressState.update {
                it.copy(
                    positionMs = targetMs,
                    activeChapterIndex = computeChapterIndex(targetMs / 1000L)
                )
            }
        } else {
            _progressState.update { it.copy(positionMs = targetMs) }
            _sessionState.update {
                it.copy(
                    pendingExternalSeekMs = targetMs,
                    seekRequestNonce = it.seekRequestNonce + 1L
                )
            }
        }
    }

    fun seekBySeconds(deltaSeconds: Int) {
        val currentMs = if (_sessionState.value.engineMode is EngineMode.Media3Ready) {
            exoPlayer?.currentPosition ?: _progressState.value.positionMs
        } else {
            _progressState.value.positionMs
        }
        val durationMs = _progressState.value.durationMs
        val rawTarget = (currentMs + deltaSeconds * 1000L).coerceAtLeast(0L)
        val clamped = if (durationMs > 0L) rawTarget.coerceAtMost(durationMs) else rawTarget
        seekToSeconds(clamped / 1000L)
    }

    fun clearPendingExternalSeek() {
        _sessionState.update { it.copy(pendingExternalSeekMs = null) }
    }

    fun reportExternalPosition(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        val activeChapter = computeChapterIndex(clamped / 1000L)
        _progressState.update {
            it.copy(
                positionMs = clamped,
                activeChapterIndex = activeChapter
            )
        }
        maybePersistWatchPosition(clamped)
    }

    fun undoLastSponsorSkip() {
        val notice = _progressState.value.recentSkipNotice ?: return
        skippedSegmentIds += notice.segment.uuid
        _progressState.update { it.copy(recentSkipNotice = null) }
        val targetMs = notice.returnPositionMs.coerceAtLeast(0L)
        exoPlayer?.seekTo(targetMs)
        _progressState.update { it.copy(positionMs = targetMs) }
    }

    fun dismissSkipNotice() {
        _progressState.update { it.copy(recentSkipNotice = null) }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        if (minutes <= 0) {
            cancelSleepTimer()
            return
        }
        sleepTimerJob?.cancel()
        val deadlineMs = System.currentTimeMillis() + minutes * 60_000L
        _sessionState.update {
            it.copy(
                sleepTimerRemainingSeconds = minutes * 60L,
                sleepTimerEndOfVideo = false
            )
        }
        sleepTimerJob = scope.launch {
            while (isActive) {
                val remainingSec = ((deadlineMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                _sessionState.update { it.copy(sleepTimerRemainingSeconds = remainingSec) }
                if (remainingSec <= 0L) {
                    exoPlayer?.pause()
                    _sessionState.update {
                        it.copy(
                            isPlaying = false,
                            pendingExternalPlayCommand = if (it.engineMode is EngineMode.IFrameFallback) false else null,
                            sleepTimerRemainingSeconds = null,
                            sleepTimerEndOfVideo = false
                        )
                    }
                    break
                }
                delay(1000L)
            }
        }
    }

    fun setSleepTimerEndOfVideo() {
        sleepTimerJob?.cancel()
        _sessionState.update {
            it.copy(
                sleepTimerRemainingSeconds = null,
                sleepTimerEndOfVideo = true
            )
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _sessionState.update {
            it.copy(
                sleepTimerRemainingSeconds = null,
                sleepTimerEndOfVideo = false
            )
        }
    }

    fun closeSession() {
        persistCurrentPositionNow()
        loadJob?.cancel()
        tickerJob?.cancel()
        metadataJob?.cancel()
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        exoPlayer?.pause()
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        _sessionState.update {
            ActivePlaybackSession(
                sponsorBlockEnabled = it.sponsorBlockEnabled,
                videoFitMode = it.videoFitMode,
                doubleTapSkipSeconds = it.doubleTapSkipSeconds,
                captionsEnabled = it.captionsEnabled,
                preferredBackend = it.preferredBackend,
                skipSilenceEnabled = it.skipSilenceEnabled,
                volumeBoostEnabled = it.volumeBoostEnabled
            )
        }
        _progressState.value = PlaybackProgressState()
        runCatching {
            appContext.stopService(Intent(appContext, FocusDeckPlaybackService::class.java))
        }
    }

    private fun startProgressTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive) {
                val player = exoPlayer
                val session = _sessionState.value
                if (player != null && session.engineMode is EngineMode.Media3Ready) {
                    val posMs = player.currentPosition.coerceAtLeast(0L)
                    val rawDur = player.duration
                    val durMs = if (rawDur != C.TIME_UNSET && rawDur > 0L) rawDur else _progressState.value.durationMs
                    val bufMs = player.bufferedPosition.coerceAtLeast(0L)

                    var notice = _progressState.value.recentSkipNotice
                    if (notice != null && System.currentTimeMillis() - notice.createdAtMs > 5000L) {
                        notice = null
                    }
                    if (session.sponsorBlockEnabled && player.isPlaying && session.sponsorSegments.isNotEmpty()) {
                        val posSec = posMs / 1000.0
                        val hit = session.sponsorSegments.firstOrNull { seg ->
                            seg.uuid !in skippedSegmentIds &&
                                posSec >= seg.startSeconds &&
                                posSec < seg.endSeconds - 0.5
                        }
                        if (hit != null) {
                            skippedSegmentIds += hit.uuid
                            val jumpMs = (hit.endSeconds * 1000.0).toLong()
                            player.seekTo(jumpMs)
                            notice = SkippedSegmentNotice(
                                segment = hit,
                                returnPositionMs = posMs
                            )
                        }
                    }

                    val activeChapter = computeChapterIndex(posMs / 1000L)
                    _progressState.value = PlaybackProgressState(
                        positionMs = posMs,
                        durationMs = durMs,
                        bufferedMs = bufMs,
                        activeChapterIndex = activeChapter,
                        recentSkipNotice = notice
                    )
                    maybePersistWatchPosition(posMs)
                }
                delay(400L)
            }
        }
    }

    private fun computeChapterIndex(currentSeconds: Long): Int {
        val chapters = _sessionState.value.chapters
        if (chapters.isEmpty()) return -1
        var active = 0
        for (i in chapters.indices) {
            if (currentSeconds >= chapters[i].startSeconds) {
                active = i
            } else {
                break
            }
        }
        return active
    }

    private fun maybePersistWatchPosition(positionMs: Long) {
        val videoId = _sessionState.value.videoId
        if (videoId.isBlank() || _sessionState.value.isLiveStream) return
        if (positionMs > 5000L && kotlin.math.abs(positionMs - lastPersistedPositionMs) >= 20_000L) {
            lastPersistedPositionMs = positionMs
            scope.launch {
                youTubeRepository.updateWatchPosition(videoId, positionMs)
            }
        }
    }

    private fun currentSourceKey(session: ActivePlaybackSession): String =
        "${session.selectedQualityLabel}|subs=${!skipMergedSubtitlesForSession}|audio=${session.isAudioOnly}"

    private fun optionKey(option: VideoQualityOption, includeSubs: Boolean = !skipMergedSubtitlesForSession): String =
        "${option.label}|subs=$includeSubs|audio=false"

    private fun findRecoveryQuality(options: List<VideoQualityOption>): VideoQualityOption? {
        val progressive = options
            .filter { it.isMuxed && it.sourceType == StreamSourceType.PROGRESSIVE && optionKey(it) !in failedSourceKeys }
            .sortedByDescending { it.height }
        progressive.firstOrNull { it.height <= 720 }?.let { return it }
        progressive.firstOrNull()?.let { return it }

        val safeMerging = options
            .filter {
                it.sourceType == StreamSourceType.MERGING &&
                    it.isHardwareSafe &&
                    it.height <= 720 &&
                    it.fps <= 30 &&
                    optionKey(it) !in failedSourceKeys
            }
            .sortedByDescending { it.height }
        if (safeMerging.isNotEmpty()) return safeMerging.first()

        options.firstOrNull { it.sourceType == StreamSourceType.HLS && optionKey(it) !in failedSourceKeys }
            ?.let { return it }
        options.firstOrNull { it.sourceType == StreamSourceType.DASH && optionKey(it) !in failedSourceKeys }
            ?.let { return it }
        return null
    }

    private fun findSafestStreamOption(options: List<VideoQualityOption>): VideoQualityOption? {
        return options.firstOrNull { it.sourceType == StreamSourceType.HLS && optionKey(it, false) !in failedSourceKeys }
            ?: options.firstOrNull { it.isMuxed && it.sourceType == StreamSourceType.PROGRESSIVE && optionKey(it, false) !in failedSourceKeys }
            ?: options.firstOrNull { it.sourceType == StreamSourceType.MERGING && it.isHardwareSafe && it.height <= 720 && optionKey(it, false) !in failedSourceKeys }
    }

    @OptIn(UnstableApi::class)
    private fun formatPlaybackError(error: PlaybackException): String {
        var cause: Throwable? = error
        while (cause != null) {
            if (cause is HttpDataSource.InvalidResponseCodeException) {
                return when (cause.responseCode) {
                    403 -> "Stream HTTP 403 Forbidden"
                    404, 410 -> "Stream URL expired (HTTP ${cause.responseCode})"
                    429 -> "Rate limited by YouTube (HTTP 429)"
                    else -> "Stream HTTP ${cause.responseCode}"
                }
            }
            cause = cause.cause
        }
        val name = error.errorCodeName
        return when {
            name.contains("DECODER", ignoreCase = true) || name.contains("DECODING", ignoreCase = true) ->
                "Device decoder failed for this video stream"
            name.contains("IO_NETWORK", ignoreCase = true) || name.contains("TIMEOUT", ignoreCase = true) ->
                "Network connection failed while streaming"
            else -> error.localizedMessage ?: "Direct stream error"
        }
    }

    private fun formatExtractionError(err: Throwable): String {
        val msg = err.message.orEmpty()
        return when {
            msg.contains("Sign in", ignoreCase = true) || msg.contains("bot", ignoreCase = true) ->
                "YouTube bot check on current network (optional sign-in available)"
            msg.contains("429", ignoreCase = true) ->
                "YouTube rate limit (HTTP 429)"
            msg.isNotBlank() -> msg.take(120)
            else -> "Direct extraction unavailable"
        }
    }

    fun persistCurrentPositionNow() {
        val videoId = _sessionState.value.videoId
        val posMs = _progressState.value.positionMs
        if (videoId.isNotBlank() && !_sessionState.value.isLiveStream && posMs > 3000L) {
            lastPersistedPositionMs = posMs
            scope.launch {
                youTubeRepository.updateWatchPosition(videoId, posMs)
            }
        }
    }

    private fun ensureMediaServiceStarted() {
        runCatching {
            val intent = Intent(appContext, FocusDeckPlaybackService::class.java)
            appContext.startService(intent)
        }
    }

    private fun pickBestSubtitle(tracks: List<SubtitleTrackOption>): SubtitleTrackOption? {
        if (tracks.isEmpty()) return null
        return tracks.firstOrNull { it.languageCode.startsWith("en", true) && !it.isAutoGenerated }
            ?: tracks.firstOrNull { it.languageCode.startsWith("en", true) }
            ?: tracks.firstOrNull()
    }

    companion object {
        private const val VOLUME_BOOST_GAIN_MB = 800 // +8 dB LoudnessEnhancer gain (FluxTube default)

        @Volatile
        private var sharedCache: SimpleCache? = null

        @OptIn(UnstableApi::class)
        @Synchronized
        fun getSharedSimpleCache(context: Context): SimpleCache {
            val existing = sharedCache
            if (existing != null) return existing
            val cacheDir = File(context.applicationContext.cacheDir, "focusdeck_exo_media_cache")
            return SimpleCache(
                cacheDir,
                LeastRecentlyUsedCacheEvictor(256L * 1024L * 1024L), // 256 MB LRU media cache
                StandaloneDatabaseProvider(context.applicationContext)
            ).also { sharedCache = it }
        }
    }
}
