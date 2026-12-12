package com.example.domain

import com.example.data.download.LectureDownloadManager
import com.example.data.extractor.ChannelDetailPayload
import com.example.data.extractor.ExtractedPlaybackStreams
import com.example.data.extractor.ProxyInstanceHealth
import com.example.data.extractor.ReturnYouTubeDislikeService
import com.example.data.extractor.ReturnYouTubeDislikeVotes
import com.example.data.extractor.SearchDurationFilter
import com.example.data.extractor.SearchFilterType
import com.example.data.extractor.SearchSortOrder
import com.example.data.extractor.SearchUploadDateFilter
import com.example.data.extractor.SponsorBlockService
import com.example.data.extractor.SponsorSegment
import com.example.data.extractor.TranscriptCue
import com.example.data.extractor.VideoCommentsPage
import com.example.data.extractor.VideoQualityOption
import com.example.data.extractor.YouTubeExtractorService
import com.example.data.extractor.YouTubeSearchResult
import com.example.data.local.PlaybackBackend
import com.example.data.local.UserPreferences
import com.example.data.local.VideoQualityPref
import com.example.data.local.dao.ChannelDao
import com.example.data.local.dao.PlaylistDao
import com.example.data.local.dao.VideoDao
import com.example.data.local.entity.CachedPlaylistEntity
import com.example.data.local.entity.CachedVideoEntity
import com.example.data.local.entity.DownloadedLectureEntity
import com.example.data.local.entity.WhitelistedChannelEntity
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf

data class SyncSummary(
    val syncedChannels: Int,
    val failedChannels: Int,
    val totalNewVideos: Int
)

class YouTubeRepository(
    private val extractorService: YouTubeExtractorService,
    private val channelDao: ChannelDao,
    private val videoDao: VideoDao,
    private val playlistDao: PlaylistDao,
    private val sponsorBlockService: SponsorBlockService = SponsorBlockService(),
    private val dislikeService: ReturnYouTubeDislikeService = ReturnYouTubeDislikeService(),
    private val downloadManager: LectureDownloadManager? = null
) {
    val whitelistedChannels: Flow<List<WhitelistedChannelEntity>> = channelDao.observeAllChannels()
    val feedVideos: Flow<List<CachedVideoEntity>> = videoDao.observeFeedVideos()
    val playlists: Flow<List<CachedPlaylistEntity>> = playlistDao.observeAllPlaylists()
    val allPlaylistVideos: Flow<List<CachedVideoEntity>> = videoDao.observeAllPlaylistVideos()
    val completedVideos: Flow<List<CachedVideoEntity>> = videoDao.observeCompletedVideos()
    val continueWatchingVideos: Flow<List<CachedVideoEntity>> = videoDao.observeContinueWatchingVideos()
    val watchHistoryVideos: Flow<List<CachedVideoEntity>> = videoDao.observeWatchHistoryVideos()
    val queuedVideos: Flow<List<CachedVideoEntity>> = videoDao.observeQueuedVideos()
    val allDownloads: Flow<List<DownloadedLectureEntity>> =
        downloadManager?.allDownloads ?: flowOf(emptyList())

    fun observeVideoById(videoId: String): Flow<CachedVideoEntity?> =
        videoDao.observeVideoById(videoId)

    fun observeDownloadById(videoId: String): Flow<DownloadedLectureEntity?> =
        downloadManager?.observeDownload(videoId) ?: flowOf(null)

    suspend fun getCompletedOfflineLecture(videoId: String): DownloadedLectureEntity? =
        downloadManager?.getCompletedLocalFile(videoId)

    fun startOfflineDownload(
        streams: ExtractedPlaybackStreams,
        chosenQuality: VideoQualityOption?,
        audioOnly: Boolean
    ) {
        downloadManager?.startLectureDownload(streams, chosenQuality, audioOnly)
    }

    fun deleteOfflineDownload(videoId: String) {
        downloadManager?.cancelOrDeleteDownload(videoId)
    }

    suspend fun exportDownloadToDevice(videoId: String): Result<String> {
        val mgr = downloadManager ?: return Result.failure(IllegalStateException("Downloader unavailable"))
        return mgr.exportDownloadToPublicMedia(videoId)
    }

    fun observePlaylistVideos(playlistUrl: String): Flow<List<CachedVideoEntity>> =
        videoDao.observePlaylistVideos(playlistUrl)

    fun observeVideosForChannel(channelUrl: String, channelName: String = ""): Flow<List<CachedVideoEntity>> =
        videoDao.observeVideosForChannel(channelUrl, channelName)

    suspend fun syncAllChannels(): SyncSummary = coroutineScope {
        val channels = channelDao.getAllChannelsSync()
        if (channels.isEmpty()) return@coroutineScope SyncSummary(0, 0, 0)

        var synced = 0
        var failed = 0
        var videoCount = 0

        // Rolling 8-worker batched concurrency (FluxTube pattern) to avoid overwhelming network/Innertube
        channels.chunked(8).forEach { chunk ->
            val results = chunk.map { channel ->
                async { channel to extractorService.fetchChannelFeed(channel) }
            }.awaitAll()

            results.forEach { (originalChannel, result) ->
                result.onSuccess { payload ->
                    synced++
                    channelDao.updateChannelSyncMetadata(
                        channelUrl = originalChannel.channelUrl,
                        timestamp = payload.updatedChannel.lastSyncedAt,
                        avatarUrl = payload.updatedChannel.avatarUrl,
                        subscriberText = payload.updatedChannel.subscriberText
                    )
                    videoDao.insertVideosIgnore(payload.videos)
                    payload.videos.forEach { vid ->
                        videoDao.updateVideoMetadata(
                            videoId = vid.videoId,
                            title = vid.title,
                            thumbnailUrl = vid.thumbnailUrl,
                            durationSeconds = vid.durationSeconds,
                            uploadDateText = vid.uploadDateText
                        )
                    }
                    playlistDao.insertPlaylistsIgnore(payload.playlists)
                    videoCount += payload.videos.size
                }.onFailure {
                    failed++
                }
            }
        }

        SyncSummary(syncedChannels = synced, failedChannels = failed, totalNewVideos = videoCount)
    }

    suspend fun fetchChannelDetail(
        channelUrl: String,
        fallbackName: String,
        fallbackAvatarUrl: String = "",
        fallbackSubscriberText: String = "",
        topicTag: String = "General"
    ): Result<ChannelDetailPayload> {
        return extractorService.fetchChannelDetail(
            channelUrl = channelUrl,
            fallbackName = fallbackName,
            fallbackAvatarUrl = fallbackAvatarUrl,
            fallbackSubscriberText = fallbackSubscriberText,
            topicTag = topicTag
        )
    }

    suspend fun subscribeChannel(
        channelUrl: String,
        name: String,
        avatarUrl: String,
        subscriberText: String,
        topicTag: String,
        preFetchedVideos: List<CachedVideoEntity> = emptyList(),
        preFetchedPlaylists: List<CachedPlaylistEntity> = emptyList()
    ): Result<Unit> {
        val entity = WhitelistedChannelEntity(
            channelUrl = channelUrl,
            name = name,
            avatarUrl = avatarUrl,
            subscriberText = subscriberText,
            topicTag = topicTag,
            lastSyncedAt = if (preFetchedVideos.isNotEmpty()) System.currentTimeMillis() else 0L
        )
        channelDao.upsertChannel(entity)
        if (preFetchedVideos.isNotEmpty()) {
            val normalizedVideos = preFetchedVideos.map { it.copy(channelUrl = channelUrl) }
            videoDao.insertVideosIgnore(normalizedVideos)
            playlistDao.insertPlaylistsIgnore(preFetchedPlaylists)
            return Result.success(Unit)
        }
        return extractorService.fetchChannelFeed(entity).map { payload ->
            channelDao.upsertChannel(payload.updatedChannel)
            videoDao.insertVideosIgnore(payload.videos)
            playlistDao.insertPlaylistsIgnore(payload.playlists)
        }
    }

    suspend fun unsubscribeChannel(channelUrl: String) {
        channelDao.deleteChannelByUrl(channelUrl)
        videoDao.deleteVideosForChannel(channelUrl)
    }

    suspend fun cacheAdHocVideo(
        video: CachedVideoEntity,
        markQueued: Boolean = false
    ) {
        val existing = videoDao.getVideoByIdSync(video.videoId)
        if (existing == null) {
            videoDao.insertVideosIgnore(
                listOf(
                    video.copy(
                        isQueued = markQueued,
                        queuedAt = if (markQueued) System.currentTimeMillis() else 0L
                    )
                )
            )
        } else {
            videoDao.updateVideoMetadata(
                videoId = video.videoId,
                title = video.title,
                thumbnailUrl = video.thumbnailUrl,
                durationSeconds = video.durationSeconds,
                uploadDateText = video.uploadDateText
            )
            if (markQueued && !existing.isQueued) {
                videoDao.setVideoQueued(video.videoId, true, System.currentTimeMillis())
            }
        }
    }

    suspend fun subscribePlaylist(
        playlistUrl: String,
        title: String,
        channelName: String,
        thumbnailUrl: String,
        videoCount: Int,
        topicTag: String
    ): Result<Unit> {
        playlistDao.upsertPlaylist(
            CachedPlaylistEntity(
                playlistUrl = playlistUrl,
                title = title,
                channelName = channelName,
                thumbnailUrl = thumbnailUrl,
                videoCount = videoCount,
                topicTag = topicTag
            )
        )
        return syncPlaylistVideos(playlistUrl, topicTag)
    }

    suspend fun importPlaylistByUrl(
        rawUrlOrId: String,
        topicTag: String
    ): Result<CachedPlaylistEntity> {
        return extractorService.fetchPlaylistWithMetadata(rawUrlOrId, topicTag).map { (playlist, videos) ->
            playlistDao.upsertPlaylist(playlist)
            videoDao.insertVideosIgnore(videos)
            playlistDao.refreshCompletedCount(playlist.playlistUrl)
            playlist
        }
    }

    suspend fun syncPlaylistVideos(playlistUrl: String, topicTag: String): Result<Unit> {
        return extractorService.fetchPlaylistVideos(playlistUrl, topicTag).map { videos ->
            videoDao.insertVideosIgnore(videos)
            playlistDao.refreshCompletedCount(playlistUrl)
        }
    }

    suspend fun removePlaylist(playlistUrl: String) {
        playlistDao.deletePlaylistByUrl(playlistUrl)
    }

    suspend fun fetchSearchSuggestions(query: String): List<String> {
        return extractorService.fetchSearchSuggestions(query)
    }

    suspend fun searchYouTube(
        query: String,
        filterType: SearchFilterType = SearchFilterType.ALL,
        durationFilter: SearchDurationFilter = SearchDurationFilter.ANY,
        uploadDateFilter: SearchUploadDateFilter = SearchUploadDateFilter.ANY,
        sortOrder: SearchSortOrder = SearchSortOrder.RELEVANCE
    ): Result<List<YouTubeSearchResult>> {
        return extractorService.searchYouTube(
            query = query,
            filterType = filterType,
            durationFilter = durationFilter,
            uploadDateFilter = uploadDateFilter,
            sortOrder = sortOrder
        )
    }

    suspend fun fetchTranscriptCues(subtitleUrl: String): Result<List<TranscriptCue>> {
        return extractorService.fetchTranscriptCues(subtitleUrl)
    }

    suspend fun fetchTrendingForTopics(
        selectedTracks: Set<String>,
        preferredLanguage: String = "Both"
    ): Result<List<CachedVideoEntity>> {
        return extractorService.fetchTrendingForTopics(selectedTracks, preferredLanguage)
    }

    fun invalidateStreamCache(videoId: String) {
        extractorService.invalidateStreamCache(videoId)
    }

    suspend fun extractPlaybackStreams(
        videoId: String,
        preferredBackend: PlaybackBackend = PlaybackBackend.AUTO,
        preferredQuality: VideoQualityPref = VideoQualityPref.AUTO,
        preferredPipedUrl: String = UserPreferences.DEFAULT_PIPED_INSTANCE,
        preferredInvidiousUrl: String = UserPreferences.DEFAULT_INVIDIOUS_INSTANCE
    ): Result<ExtractedPlaybackStreams> {
        return extractorService.extractStreamPlayback(
            videoId = videoId,
            preferredBackend = preferredBackend,
            preferredQuality = preferredQuality,
            preferredPipedUrl = preferredPipedUrl,
            preferredInvidiousUrl = preferredInvidiousUrl
        )
    }

    suspend fun fetchDislikeVotes(videoId: String): ReturnYouTubeDislikeVotes? {
        return dislikeService.fetchVotes(videoId)
    }

    suspend fun fetchVideoComments(videoId: String, nextPageToken: String? = null): Result<VideoCommentsPage> {
        return extractorService.fetchVideoComments(videoId, nextPageToken)
    }

    suspend fun fetchCommentReplies(videoId: String, repliesToken: String): Result<VideoCommentsPage> {
        return extractorService.fetchCommentReplies(videoId, repliesToken)
    }

    suspend fun fetchSponsorSegments(videoId: String): List<SponsorSegment> {
        return sponsorBlockService.fetchSkipSegments(videoId)
    }

    val proxyHealthState: StateFlow<Map<String, ProxyInstanceHealth>> =
        extractorService.proxyHealthState

    suspend fun refreshPublicInstances(force: Boolean = false): Pair<List<String>, List<String>> {
        return extractorService.refreshPublicInstances(force)
    }

    suspend fun benchmarkFastestInstances(forceRefresh: Boolean = false): Pair<String?, String?> {
        return extractorService.benchmarkAndSelectFastestInstances(forceRefresh)
    }

    suspend fun markVideoCompleted(videoId: String, completed: Boolean) {
        val existing = videoDao.getVideoByIdSync(videoId)
        videoDao.markVideoCompleted(videoId, completed)
        existing?.playlistUrl?.let { plUrl ->
            playlistDao.refreshCompletedCount(plUrl)
        }
    }

    suspend fun updateWatchPosition(videoId: String, positionMs: Long) {
        videoDao.updateWatchPosition(videoId, positionMs)
    }

    suspend fun clearWatchHistory() {
        videoDao.clearWatchHistory()
    }

    suspend fun toggleVideoQueued(videoId: String, currentlyQueued: Boolean) {
        val nextQueued = !currentlyQueued
        val queuedAt = if (nextQueued) System.currentTimeMillis() else 0L
        videoDao.setVideoQueued(videoId, nextQueued, queuedAt)
    }

    suspend fun clearCompletedFromQueue() {
        videoDao.clearCompletedFromQueue()
    }

    suspend fun getLatestResumableOrQueuedVideoSync(): CachedVideoEntity? {
        return videoDao.getLatestResumableVideoSync() ?: videoDao.getNextQueuedVideoSync()
    }

    suspend fun seedStarterChannels(channels: List<WhitelistedChannelEntity>) {
        channelDao.insertChannelsIfAbsent(channels)
    }
}
