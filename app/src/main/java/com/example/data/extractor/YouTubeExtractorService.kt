package com.example.data.extractor

import android.util.Base64
import com.example.data.local.PlaybackBackend
import com.example.data.local.UserPreferences
import com.example.data.local.VideoQualityPref
import com.example.data.local.entity.CachedPlaylistEntity
import com.example.data.local.entity.CachedVideoEntity
import com.example.data.local.entity.WhitelistedChannelEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.comments.CommentsInfo
import org.schabi.newpipe.extractor.comments.CommentsInfoItem
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class SearchFilterType(val label: String) {
    ALL("All"),
    VIDEOS("Videos"),
    CHANNELS("Channels"),
    PLAYLISTS("Playlists")
}

enum class SearchDurationFilter(val label: String, val invidiousParam: String?) {
    ANY("Any length", null),
    SHORT_UNDER_15M("Under 15m", "short"),
    MEDIUM_15_TO_45M("15–45m", "medium"),
    LONG_OVER_45M("45m+ Lecture", "long")
}

enum class SearchUploadDateFilter(val label: String, val invidiousParam: String?) {
    ANY("Any time", null),
    TODAY("Today", "today"),
    THIS_WEEK("This week", "week"),
    THIS_MONTH("This month", "month"),
    THIS_YEAR("This year", "year")
}

enum class SearchSortOrder(val label: String, val invidiousParam: String) {
    RELEVANCE("Relevance", "relevance"),
    UPLOAD_DATE("Upload date", "date"),
    VIEW_COUNT("View count", "views")
}

enum class StreamSourceType {
    PROGRESSIVE,
    MERGING,
    HLS,
    DASH,
    LOCAL_FILE
}

sealed class YouTubeDeepLinkTarget {
    data class Video(val videoId: String, val seekSeconds: Long = 0L) : YouTubeDeepLinkTarget()
    data class Channel(val channelUrl: String, val nameHint: String = "Creator") : YouTubeDeepLinkTarget()
    data class Playlist(val playlistUrl: String) : YouTubeDeepLinkTarget()
}

sealed class YouTubeSearchResult {
    data class VideoResult(
        val videoId: String,
        val videoUrl: String,
        val title: String,
        val channelName: String,
        val channelUrl: String,
        val thumbnailUrl: String,
        val durationSeconds: Long,
        val uploadDateText: String,
        val viewCountText: String = "",
        val isLive: Boolean = false
    ) : YouTubeSearchResult()

    data class ChannelResult(
        val channelUrl: String,
        val name: String,
        val avatarUrl: String,
        val subscriberCount: Long,
        val description: String,
        val isVerified: Boolean = false
    ) : YouTubeSearchResult()

    data class PlaylistResult(
        val playlistUrl: String,
        val title: String,
        val uploaderName: String,
        val thumbnailUrl: String,
        val streamCount: Long
    ) : YouTubeSearchResult()
}

data class ChannelSyncPayload(
    val updatedChannel: WhitelistedChannelEntity,
    val videos: List<CachedVideoEntity>,
    val playlists: List<CachedPlaylistEntity>
)

data class ChannelDetailPayload(
    val channelUrl: String,
    val resolvedUrl: String,
    val name: String,
    val avatarUrl: String,
    val bannerUrl: String = "",
    val subscriberText: String,
    val description: String,
    val isVerified: Boolean = false,
    val videos: List<CachedVideoEntity>,
    val playlists: List<CachedPlaylistEntity>
)

data class VideoQualityOption(
    val label: String,
    val height: Int,
    val fps: Int = 30,
    val videoUrl: String,
    val audioUrl: String?,
    val isMuxed: Boolean,
    val sourceType: StreamSourceType = if (isMuxed) StreamSourceType.PROGRESSIVE else StreamSourceType.MERGING,
    val mimeType: String = "video/mp4",
    val codec: String = "",
    val isHardwareSafe: Boolean = true,
    val contentLengthBytes: Long = -1L
)

data class AudioTrackOption(
    val id: String,
    val label: String,
    val languageCode: String,
    val url: String,
    val bitrateKbps: Int,
    val mimeType: String = "audio/mp4",
    val isOriginal: Boolean = true,
    val contentLengthBytes: Long = -1L
)

data class SubtitleTrackOption(
    val languageCode: String,
    val label: String,
    val url: String,
    val mimeType: String,
    val isAutoGenerated: Boolean = false
)

data class TranscriptCue(
    val index: Int,
    val startSeconds: Long,
    val endSeconds: Long,
    val text: String
)

data class VideoChapter(
    val title: String,
    val startSeconds: Long,
    val thumbnailUrl: String = ""
)

data class VideoCommentItem(
    val id: String,
    val authorName: String,
    val authorAvatarUrl: String,
    val authorChannelUrl: String,
    val authorVerified: Boolean = false,
    val text: String,
    val likeCount: Long = 0L,
    val replyCount: Int = 0,
    val publishedTimeText: String = "",
    val isPinned: Boolean = false,
    val isHearted: Boolean = false,
    val repliesToken: String? = null
)

data class VideoCommentsPage(
    val comments: List<VideoCommentItem>,
    val totalCount: Long = -1L,
    val nextPageToken: String? = null,
    val commentsDisabled: Boolean = false
)

data class ExtractedPlaybackStreams(
    val videoId: String,
    val title: String,
    val channelName: String,
    val channelUrl: String = "",
    val channelAvatarUrl: String = "",
    val channelSubscriberText: String = "",
    val channelVerified: Boolean = false,
    val thumbnailUrl: String = "",
    val description: String = "",
    val uploadDateText: String = "",
    val viewCount: Long = -1L,
    val likeCount: Long = -1L,
    val dislikeCount: Long = -1L,
    val tags: List<String> = emptyList(),
    val isLive: Boolean = false,
    val durationSeconds: Long,
    val videoUrl: String,
    val audioUrl: String?,
    val audioOnlyUrl: String?,
    val dashMpdUrl: String? = null,
    val hlsUrl: String? = null,
    val isMuxed: Boolean,
    val sourceType: StreamSourceType = if (isMuxed) StreamSourceType.PROGRESSIVE else StreamSourceType.MERGING,
    val activeBackendLabel: String = "NewPipe",
    val selectedQualityLabel: String = "720p",
    val qualityOptions: List<VideoQualityOption> = emptyList(),
    val audioTrackOptions: List<AudioTrackOption> = emptyList(),
    val selectedAudioTrackId: String = "default",
    val subtitleTracks: List<SubtitleTrackOption> = emptyList(),
    val chapters: List<VideoChapter> = emptyList(),
    val relatedVideos: List<CachedVideoEntity> = emptyList()
)

data class ProxyInstanceHealth(
    val url: String,
    val isPiped: Boolean,
    val isHealthy: Boolean,
    val latencyMs: Long
)

class YouTubeExtractorService {

    private val youtube = ServiceList.YouTube

    private data class CachedStreamEntry(
        val streamInfo: StreamInfo,
        val fetchedAtMs: Long
    )

    private val streamInfoCache = ConcurrentHashMap<String, CachedStreamEntry>()
    private val transcriptCache = ConcurrentHashMap<String, List<TranscriptCue>>()
    private val streamCacheTtlMs = 5 * 60_000L

    @Volatile
    private var cachedPipedInstances: List<String> = DEFAULT_PIPED_INSTANCES

    @Volatile
    private var cachedInvidiousInstances: List<String> = DEFAULT_INVIDIOUS_INSTANCES

    @Volatile
    private var lastInstanceRefreshMs: Long = 0L

    @Volatile
    private var newPipeBotWallUntilMs: Long = 0L

    private val _proxyHealthState = MutableStateFlow<Map<String, ProxyInstanceHealth>>(emptyMap())
    val proxyHealthState: StateFlow<Map<String, ProxyInstanceHealth>> = _proxyHealthState.asStateFlow()

    fun invalidateStreamCache(videoId: String) {
        if (videoId.isNotBlank()) {
            streamInfoCache.remove(videoId)
        }
    }

    private fun getCachedOrFetchStreamInfo(videoId: String): StreamInfo {
        val now = System.currentTimeMillis()
        val cached = streamInfoCache[videoId]
        if (cached != null && now - cached.fetchedAtMs <= streamCacheTtlMs) {
            return cached.streamInfo
        }
        val watchUrl = "https://www.youtube.com/watch?v=$videoId"
        val info = StreamInfo.getInfo(youtube, watchUrl)
        streamInfoCache[videoId] = CachedStreamEntry(info, now)
        if (streamInfoCache.size > 40) {
            val oldestKey = streamInfoCache.entries.minByOrNull { it.value.fetchedAtMs }?.key
            if (oldestKey != null) streamInfoCache.remove(oldestKey)
        }
        return info
    }

    suspend fun fetchChannelFeed(
        channel: WhitelistedChannelEntity
    ): Result<ChannelSyncPayload> = withContext(Dispatchers.IO) {
        fetchChannelDetail(
            channelUrl = channel.channelUrl,
            fallbackName = channel.name,
            fallbackAvatarUrl = channel.avatarUrl,
            fallbackSubscriberText = channel.subscriberText,
            topicTag = channel.topicTag
        ).map { detail ->
            ChannelSyncPayload(
                updatedChannel = channel.copy(
                    name = detail.name,
                    avatarUrl = detail.avatarUrl.ifBlank { channel.avatarUrl },
                    subscriberText = detail.subscriberText.ifBlank { channel.subscriberText },
                    lastSyncedAt = System.currentTimeMillis()
                ),
                // Preserve channel.channelUrl on cached videos so SQL INNER JOIN matches reliably
                videos = detail.videos.map { it.copy(channelUrl = channel.channelUrl) },
                playlists = detail.playlists
            )
        }
    }

    suspend fun fetchChannelDetail(
        channelUrl: String,
        fallbackName: String,
        fallbackAvatarUrl: String = "",
        fallbackSubscriberText: String = "",
        topicTag: String = "General"
    ): Result<ChannelDetailPayload> = withContext(Dispatchers.IO) {
        val normalizedUrl = normalizeChannelUrl(channelUrl)
        val newPipeResult = runCatching {
            val channelInfo = ChannelInfo.getInfo(youtube, normalizedUrl)
            val avatarUrl = pickBestImage(channelInfo.avatars).ifBlank { fallbackAvatarUrl }
            val bannerUrl = pickBestImage(channelInfo.banners)
            val subscriberText = formatSubscribers(channelInfo.subscriberCount)
                .ifBlank { fallbackSubscriberText }
            val resolvedName = channelInfo.name.ifBlank { fallbackName }
            val resolvedUrl = channelInfo.url.ifBlank { normalizedUrl }
            val description = channelInfo.description.orEmpty().trim()

            val tabs = channelInfo.tabs
            val videosTab = tabs.firstOrNull { tab ->
                tab.contentFilters.any {
                    it.equals(ChannelTabs.VIDEOS, ignoreCase = true) ||
                        it.contains("videos", ignoreCase = true)
                }
            } ?: tabs.firstOrNull()

            val playlistsTab = tabs.firstOrNull { tab ->
                tab.contentFilters.any {
                    it.equals(ChannelTabs.PLAYLISTS, ignoreCase = true) ||
                        it.contains("playlists", ignoreCase = true)
                }
            }

            val videos = mutableListOf<CachedVideoEntity>()
            val now = System.currentTimeMillis()
            if (videosTab != null) {
                runCatching {
                    val tabExtractor = youtube.getChannelTabExtractor(videosTab)
                    tabExtractor.fetchPage()
                    tabExtractor.initialPage.items
                        .filterIsInstance<StreamInfoItem>()
                        .filter { isDistractionFreeLecture(it) }
                        .take(30)
                        .forEachIndexed { index, item ->
                            val videoId = extractVideoId(item.url)
                            if (videoId.isNotBlank()) {
                                videos += CachedVideoEntity(
                                    videoId = videoId,
                                    channelUrl = channelUrl,
                                    channelName = resolvedName,
                                    title = item.name,
                                    thumbnailUrl = pickBestVideoThumbnail(item.thumbnails, videoId),
                                    durationSeconds = item.duration.coerceAtLeast(0L),
                                    uploadDateText = item.textualUploadDate.orEmpty(),
                                    publishedOrder = now - index * 1000L,
                                    topicTag = topicTag,
                                    isPlaylistItem = false
                                )
                            }
                        }
                }
            }

            val playlists = mutableListOf<CachedPlaylistEntity>()
            if (playlistsTab != null) {
                runCatching {
                    val plTabExtractor = youtube.getChannelTabExtractor(playlistsTab)
                    plTabExtractor.fetchPage()
                    plTabExtractor.initialPage.items
                        .filterIsInstance<PlaylistInfoItem>()
                        .take(14)
                        .forEach { item ->
                            playlists += CachedPlaylistEntity(
                                playlistUrl = item.url,
                                title = item.name,
                                channelName = resolvedName,
                                thumbnailUrl = pickBestImage(item.thumbnails),
                                videoCount = item.streamCount.toInt().coerceAtLeast(0),
                                topicTag = topicTag,
                                lastSyncedAt = now
                            )
                        }
                }
            }

            ChannelDetailPayload(
                channelUrl = channelUrl,
                resolvedUrl = resolvedUrl,
                name = resolvedName,
                avatarUrl = avatarUrl,
                bannerUrl = bannerUrl,
                subscriberText = subscriberText,
                description = description,
                isVerified = channelInfo.isVerified,
                videos = videos,
                playlists = playlists
            )
        }

        if (newPipeResult.isSuccess) return@withContext newPipeResult

        // Failover to Invidious / Piped when NewPipe channel extraction fails
        fetchChannelViaInvidious(channelUrl, fallbackName, fallbackAvatarUrl, fallbackSubscriberText, topicTag)
            .recoverCatching {
                fetchChannelViaPiped(channelUrl, fallbackName, fallbackAvatarUrl, fallbackSubscriberText, topicTag).getOrThrow()
            }
    }

    private fun fetchChannelViaInvidious(
        channelUrl: String,
        fallbackName: String,
        fallbackAvatarUrl: String,
        fallbackSubscriberText: String,
        topicTag: String
    ): Result<ChannelDetailPayload> = runCatching {
        val http = DownloaderImpl.getFallbackHttpClient()
        val channelRef = extractChannelIdentifier(channelUrl)
        var lastErr: Throwable? = null
        for (base in cachedInvidiousInstances.take(4)) {
            try {
                val resolvedId = if (channelRef.startsWith("UC")) {
                    channelRef
                } else {
                    resolveChannelIdViaInvidiousSearch(http, base, fallbackName.ifBlank { channelRef })
                        ?: continue
                }
                val req = okhttp3.Request.Builder()
                    .url("$base/api/v1/channels/$resolvedId")
                    .header("User-Agent", DownloaderImpl.USER_AGENT)
                    .header("Accept", "application/json")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string().orEmpty()
                    if (!body.trimStart().startsWith("{")) return@use
                    val json = JSONObject(body)
                    val author = json.optString("author", fallbackName).ifBlank { fallbackName }
                    val subCount = json.optLong("subCount", -1L)
                    val desc = json.optString("description", "")
                    val avatar = json.optJSONArray("authorThumbnails")
                        ?.let { arr -> arr.optJSONObject(arr.length() - 1)?.optString("url") }
                        ?.let { if (it.startsWith("//")) "https:$it" else it }
                        .orEmpty()
                        .ifBlank { fallbackAvatarUrl }

                    val latestArr = json.optJSONArray("latestVideos") ?: JSONArray()
                    val now = System.currentTimeMillis()
                    val videos = mutableListOf<CachedVideoEntity>()
                    for (i in 0 until latestArr.length()) {
                        val v = latestArr.optJSONObject(i) ?: continue
                        val vid = v.optString("videoId")
                        val dur = v.optLong("lengthSeconds", 0L)
                        val isShort = v.optBoolean("isShort", false)
                        if (vid.length != 11 || isShort || dur in 1L..65L) continue
                        videos += CachedVideoEntity(
                            videoId = vid,
                            channelUrl = channelUrl,
                            channelName = author,
                            title = v.optString("title", "Lecture"),
                            thumbnailUrl = "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
                            durationSeconds = dur.coerceAtLeast(0L),
                            uploadDateText = v.optString("publishedText", ""),
                            publishedOrder = now - i * 1000L,
                            topicTag = topicTag
                        )
                    }
                    return@runCatching ChannelDetailPayload(
                        channelUrl = channelUrl,
                        resolvedUrl = "https://www.youtube.com/channel/$resolvedId",
                        name = author,
                        avatarUrl = avatar,
                        subscriberText = formatSubscribers(subCount).ifBlank { fallbackSubscriberText },
                        description = desc,
                        isVerified = json.optBoolean("authorVerified", false),
                        videos = videos.take(30),
                        playlists = emptyList()
                    )
                }
            } catch (t: Throwable) {
                lastErr = t
            }
        }
        throw lastErr ?: IllegalStateException("Invidious channel fallback unavailable")
    }

    private fun resolveChannelIdViaInvidiousSearch(
        http: okhttp3.OkHttpClient,
        baseUrl: String,
        query: String
    ): String? {
        val enc = URLEncoder.encode(query.removePrefix("@"), "UTF-8")
        val req = okhttp3.Request.Builder()
            .url("$baseUrl/api/v1/search?q=$enc&type=channel")
            .header("User-Agent", DownloaderImpl.USER_AGENT)
            .build()
        return runCatching {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val arr = JSONArray(resp.body?.string().orEmpty())
                arr.optJSONObject(0)?.optString("authorId")?.takeIf { it.startsWith("UC") }
            }
        }.getOrNull()
    }

    private fun fetchChannelViaPiped(
        channelUrl: String,
        fallbackName: String,
        fallbackAvatarUrl: String,
        fallbackSubscriberText: String,
        topicTag: String
    ): Result<ChannelDetailPayload> = runCatching {
        val http = DownloaderImpl.getFallbackHttpClient()
        val ident = extractChannelIdentifier(channelUrl)
        var lastErr: Throwable? = null
        for (base in cachedPipedInstances.take(4)) {
            try {
                val endpoint = if (ident.startsWith("UC")) {
                    "$base/channel/$ident"
                } else {
                    "$base/c/${URLEncoder.encode(ident, "UTF-8")}"
                }
                val req = okhttp3.Request.Builder()
                    .url(endpoint)
                    .header("User-Agent", DownloaderImpl.USER_AGENT)
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string().orEmpty()
                    if (!body.trimStart().startsWith("{")) return@use
                    val json = JSONObject(body)
                    if (json.has("error")) return@use
                    val name = json.optString("name", fallbackName).ifBlank { fallbackName }
                    val avatar = json.optString("avatarUrl", fallbackAvatarUrl)
                    val subs = formatSubscribers(json.optLong("subscriberCount", -1L))
                        .ifBlank { fallbackSubscriberText }
                    val related = json.optJSONArray("relatedStreams") ?: JSONArray()
                    val now = System.currentTimeMillis()
                    val videos = mutableListOf<CachedVideoEntity>()
                    for (i in 0 until related.length()) {
                        val v = related.optJSONObject(i) ?: continue
                        val url = v.optString("url")
                        if (url.contains("/shorts/", true) || v.optBoolean("isShort", false)) continue
                        val vid = extractVideoId("https://www.youtube.com$url")
                        val dur = v.optLong("duration", 0L)
                        if (vid.isBlank() || dur in 1L..65L) continue
                        videos += CachedVideoEntity(
                            videoId = vid,
                            channelUrl = channelUrl,
                            channelName = name,
                            title = v.optString("title", "Lecture"),
                            thumbnailUrl = v.optString("thumbnail").ifBlank { "https://i.ytimg.com/vi/$vid/hqdefault.jpg" },
                            durationSeconds = dur.coerceAtLeast(0L),
                            uploadDateText = v.optString("uploadedDate", ""),
                            publishedOrder = now - i * 1000L,
                            topicTag = topicTag
                        )
                    }
                    return@runCatching ChannelDetailPayload(
                        channelUrl = channelUrl,
                        resolvedUrl = channelUrl,
                        name = name,
                        avatarUrl = avatar,
                        bannerUrl = json.optString("bannerUrl", ""),
                        subscriberText = subs,
                        description = json.optString("description", ""),
                        isVerified = json.optBoolean("verified", false),
                        videos = videos.take(30),
                        playlists = emptyList()
                    )
                }
            } catch (t: Throwable) {
                lastErr = t
            }
        }
        throw lastErr ?: IllegalStateException("Piped channel fallback unavailable")
    }

    suspend fun fetchPlaylistVideos(
        playlistUrl: String,
        topicTag: String
    ): Result<List<CachedVideoEntity>> = withContext(Dispatchers.IO) {
        val direct = runCatching {
            val info = PlaylistInfo.getInfo(youtube, playlistUrl)
            val channelUrl = info.uploaderUrl.orEmpty()
            val channelName = info.uploaderName.orEmpty()
            val now = System.currentTimeMillis()
            info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .filter { isDistractionFreeLecture(it) }
                .mapIndexedNotNull { index, item ->
                    val videoId = extractVideoId(item.url)
                    if (videoId.isBlank()) null
                    else CachedVideoEntity(
                        videoId = videoId,
                        channelUrl = channelUrl,
                        channelName = item.uploaderName.orEmpty().ifBlank { channelName },
                        title = item.name,
                        thumbnailUrl = pickBestVideoThumbnail(item.thumbnails, videoId),
                        durationSeconds = item.duration.coerceAtLeast(0L),
                        uploadDateText = item.textualUploadDate.orEmpty(),
                        publishedOrder = now + index,
                        topicTag = topicTag,
                        isPlaylistItem = true,
                        playlistUrl = playlistUrl
                    )
                }
        }
        if (direct.isSuccess && direct.getOrNull().orEmpty().isNotEmpty()) {
            return@withContext direct
        }

        // Failover to Invidious / Piped playlist endpoints
        runCatching {
            val playlistId = extractPlaylistId(playlistUrl)
            require(playlistId.isNotBlank()) { "Invalid playlist ID" }
            val http = DownloaderImpl.getFallbackHttpClient()
            for (base in cachedInvidiousInstances.take(4)) {
                val req = okhttp3.Request.Builder()
                    .url("$base/api/v1/playlists/$playlistId")
                    .header("User-Agent", DownloaderImpl.USER_AGENT)
                    .build()
                val items = runCatching {
                    http.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use emptyList()
                        val json = JSONObject(resp.body?.string().orEmpty())
                        val author = json.optString("author", "")
                        val arr = json.optJSONArray("videos") ?: JSONArray()
                        val now = System.currentTimeMillis()
                        buildList {
                            for (i in 0 until arr.length()) {
                                val v = arr.optJSONObject(i) ?: continue
                                val vid = v.optString("videoId")
                                val dur = v.optLong("lengthSeconds", 0L)
                                if (vid.length != 11 || dur in 1L..65L) continue
                                add(
                                    CachedVideoEntity(
                                        videoId = vid,
                                        channelUrl = "",
                                        channelName = v.optString("author", author),
                                        title = v.optString("title", "Lecture ${i + 1}"),
                                        thumbnailUrl = "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
                                        durationSeconds = dur.coerceAtLeast(0L),
                                        publishedOrder = now + i,
                                        topicTag = topicTag,
                                        isPlaylistItem = true,
                                        playlistUrl = playlistUrl
                                    )
                                )
                            }
                        }
                    }
                }.getOrDefault(emptyList())
                if (items.isNotEmpty()) return@runCatching items
            }
            direct.getOrThrow()
        }
    }

    suspend fun fetchPlaylistWithMetadata(
        rawUrlOrId: String,
        topicTag: String
    ): Result<Pair<CachedPlaylistEntity, List<CachedVideoEntity>>> = withContext(Dispatchers.IO) {
        val playlistId = extractPlaylistId(rawUrlOrId).ifBlank {
            rawUrlOrId.trim().takeIf { it.startsWith("PL") || it.startsWith("OL") || it.startsWith("UU") }.orEmpty()
        }
        val normalizedUrl = if (playlistId.isNotBlank()) {
            "https://www.youtube.com/playlist?list=$playlistId"
        } else {
            rawUrlOrId.trim()
        }
        if (normalizedUrl.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid YouTube playlist link or ID."))
        }

        val direct = runCatching {
            val info = PlaylistInfo.getInfo(youtube, normalizedUrl)
            val channelUrl = info.uploaderUrl.orEmpty()
            val channelName = info.uploaderName.orEmpty().ifBlank { "YouTube Course" }
            val now = System.currentTimeMillis()
            val videos = info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .filter { isDistractionFreeLecture(it) }
                .mapIndexedNotNull { index, item ->
                    val videoId = extractVideoId(item.url)
                    if (videoId.isBlank()) null
                    else CachedVideoEntity(
                        videoId = videoId,
                        channelUrl = channelUrl,
                        channelName = item.uploaderName.orEmpty().ifBlank { channelName },
                        title = item.name,
                        thumbnailUrl = pickBestVideoThumbnail(item.thumbnails, videoId),
                        durationSeconds = item.duration.coerceAtLeast(0L),
                        uploadDateText = item.textualUploadDate.orEmpty(),
                        publishedOrder = now + index,
                        topicTag = topicTag,
                        isPlaylistItem = true,
                        playlistUrl = normalizedUrl
                    )
                }
            val thumb = info.thumbnails.maxByOrNull { it.width * it.height }?.url
                ?: videos.firstOrNull()?.thumbnailUrl.orEmpty()
            val playlist = CachedPlaylistEntity(
                playlistUrl = normalizedUrl,
                title = info.name.orEmpty().ifBlank { "Course Playlist" },
                channelName = channelName,
                thumbnailUrl = thumb,
                videoCount = info.streamCount.toInt().coerceAtLeast(videos.size),
                topicTag = topicTag,
                completedCount = 0,
                lastSyncedAt = now
            )
            playlist to videos
        }
        if (direct.isSuccess && direct.getOrNull()?.second?.isNotEmpty() == true) {
            return@withContext direct
        }

        runCatching {
            require(playlistId.isNotBlank()) { "Could not parse playlist ID from URL." }
            val http = DownloaderImpl.getFallbackHttpClient()
            for (base in cachedInvidiousInstances.take(4)) {
                val req = okhttp3.Request.Builder()
                    .url("$base/api/v1/playlists/$playlistId")
                    .header("User-Agent", DownloaderImpl.USER_AGENT)
                    .build()
                val parsed = runCatching {
                    http.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        val json = JSONObject(resp.body?.string().orEmpty())
                        val title = json.optString("title", "Course Playlist")
                        val author = json.optString("author", "YouTube Course")
                        val arr = json.optJSONArray("videos") ?: JSONArray()
                        val now = System.currentTimeMillis()
                        val videos = buildList {
                            for (i in 0 until arr.length()) {
                                val v = arr.optJSONObject(i) ?: continue
                                val vid = v.optString("videoId")
                                val dur = v.optLong("lengthSeconds", 0L)
                                if (vid.length != 11 || dur in 1L..65L) continue
                                add(
                                    CachedVideoEntity(
                                        videoId = vid,
                                        channelUrl = "",
                                        channelName = v.optString("author", author),
                                        title = v.optString("title", "Lecture ${i + 1}"),
                                        thumbnailUrl = "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
                                        durationSeconds = dur.coerceAtLeast(0L),
                                        publishedOrder = now + i,
                                        topicTag = topicTag,
                                        isPlaylistItem = true,
                                        playlistUrl = normalizedUrl
                                    )
                                )
                            }
                        }
                        if (videos.isEmpty()) null else {
                            CachedPlaylistEntity(
                                playlistUrl = normalizedUrl,
                                title = title,
                                channelName = author,
                                thumbnailUrl = videos.first().thumbnailUrl,
                                videoCount = json.optInt("videoCount", videos.size).coerceAtLeast(videos.size),
                                topicTag = topicTag,
                                completedCount = 0,
                                lastSyncedAt = now
                            ) to videos
                        }
                    }
                }.getOrNull()
                if (parsed != null) return@runCatching parsed
            }
            direct.getOrThrow()
        }
    }

    /**
     * FluxTube-style live YouTube search autocomplete suggestions with Invidious & Piped failover.
     */
    suspend fun fetchSearchSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()

        val direct = runCatching {
            youtube.suggestionExtractor.suggestionList(trimmed).take(8)
        }.getOrNull()
        if (!direct.isNullOrEmpty()) return@withContext direct

        val http = DownloaderImpl.getFallbackHttpClient()
        val encoded = URLEncoder.encode(trimmed, "UTF-8")

        for (base in cachedInvidiousInstances.take(3)) {
            val suggestions = runCatching {
                val req = okhttp3.Request.Builder()
                    .url("$base/api/v1/search/suggestions?q=$encoded")
                    .header("User-Agent", DownloaderImpl.USER_AGENT)
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val arr = json.optJSONArray("suggestions") ?: JSONArray()
                    buildList {
                        for (i in 0 until minOf(arr.length(), 8)) {
                            val s = arr.optString(i).trim()
                            if (s.isNotBlank()) add(s)
                        }
                    }
                }
            }.getOrDefault(emptyList())
            if (suggestions.isNotEmpty()) return@withContext suggestions
        }

        for (base in cachedPipedInstances.take(2)) {
            val suggestions = runCatching {
                val req = okhttp3.Request.Builder()
                    .url("$base/suggestions?query=$encoded")
                    .header("User-Agent", DownloaderImpl.USER_AGENT)
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val arr = JSONArray(resp.body?.string().orEmpty())
                    buildList {
                        for (i in 0 until minOf(arr.length(), 8)) {
                            val s = arr.optString(i).trim()
                            if (s.isNotBlank()) add(s)
                        }
                    }
                }
            }.getOrDefault(emptyList())
            if (suggestions.isNotEmpty()) return@withContext suggestions
        }

        emptyList()
    }

    suspend fun searchYouTube(
        query: String,
        filterType: SearchFilterType = SearchFilterType.ALL,
        durationFilter: SearchDurationFilter = SearchDurationFilter.ANY,
        uploadDateFilter: SearchUploadDateFilter = SearchUploadDateFilter.ANY,
        sortOrder: SearchSortOrder = SearchSortOrder.RELEVANCE
    ): Result<List<YouTubeSearchResult>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext Result.success(emptyList())

        // Support pasting direct YouTube URLs or 11-char video IDs right into Search!
        parseYouTubeDeepLink(trimmed)?.let { deepTarget ->
            if (deepTarget is YouTubeDeepLinkTarget.Video) {
                runCatching {
                    val info = getCachedOrFetchStreamInfo(deepTarget.videoId)
                    return@withContext Result.success(
                        listOf(
                            YouTubeSearchResult.VideoResult(
                                videoId = deepTarget.videoId,
                                videoUrl = "https://www.youtube.com/watch?v=${deepTarget.videoId}",
                                title = info.name,
                                channelName = info.uploaderName.orEmpty(),
                                channelUrl = info.uploaderUrl.orEmpty(),
                                thumbnailUrl = pickBestVideoThumbnail(info.thumbnails, deepTarget.videoId),
                                durationSeconds = info.duration.coerceAtLeast(0L),
                                uploadDateText = info.textualUploadDate.orEmpty(),
                                viewCountText = formatCompactCount(info.viewCount, "views")
                            )
                        )
                    )
                }
            }
        }

        val hasExtraServerFilters = durationFilter != SearchDurationFilter.ANY ||
            uploadDateFilter != SearchUploadDateFilter.ANY ||
            sortOrder != SearchSortOrder.RELEVANCE

        // If user applied YouTube dropdown filters (date / duration / sort), try Invidious native filter query first
        if (hasExtraServerFilters) {
            val serverFiltered = searchViaInvidious(
                query = trimmed,
                filterType = filterType,
                durationFilter = durationFilter,
                uploadDateFilter = uploadDateFilter,
                sortOrder = sortOrder
            ).getOrNull()
            if (!serverFiltered.isNullOrEmpty()) {
                return@withContext Result.success(
                    applySearchFiltersAndSort(
                        results = serverFiltered,
                        durationFilter = durationFilter,
                        uploadDateFilter = uploadDateFilter,
                        sortOrder = sortOrder
                    )
                )
            }
        }

        val newPipeSearch = runCatching {
            val contentFilters = when (filterType) {
                SearchFilterType.ALL -> emptyList()
                SearchFilterType.VIDEOS -> listOf(YoutubeSearchQueryHandlerFactory.VIDEOS)
                SearchFilterType.CHANNELS -> listOf(YoutubeSearchQueryHandlerFactory.CHANNELS)
                SearchFilterType.PLAYLISTS -> listOf(YoutubeSearchQueryHandlerFactory.PLAYLISTS)
            }

            val searchExtractor = youtube.getSearchExtractor(trimmed, contentFilters, "")
            searchExtractor.fetchPage()

            val mapped = mutableListOf<YouTubeSearchResult>()
            val seenIds = mutableSetOf<String>()

            searchExtractor.initialPage.items.forEach { item ->
                when (item) {
                    is ChannelInfoItem -> {
                        if (filterType == SearchFilterType.ALL || filterType == SearchFilterType.CHANNELS) {
                            val key = "ch:${item.url}"
                            if (seenIds.add(key)) {
                                mapped += YouTubeSearchResult.ChannelResult(
                                    channelUrl = item.url,
                                    name = item.name,
                                    avatarUrl = pickBestImage(item.thumbnails),
                                    subscriberCount = item.subscriberCount,
                                    description = item.description.orEmpty(),
                                    isVerified = item.isVerified
                                )
                            }
                        }
                    }
                    is StreamInfoItem -> {
                        if ((filterType == SearchFilterType.ALL || filterType == SearchFilterType.VIDEOS) &&
                            isDistractionFreeLecture(item)
                        ) {
                            val videoId = extractVideoId(item.url)
                            if (videoId.isNotBlank() && seenIds.add("vid:$videoId")) {
                                mapped += YouTubeSearchResult.VideoResult(
                                    videoId = videoId,
                                    videoUrl = item.url,
                                    title = item.name,
                                    channelName = item.uploaderName.orEmpty(),
                                    channelUrl = item.uploaderUrl.orEmpty(),
                                    thumbnailUrl = pickBestVideoThumbnail(item.thumbnails, videoId),
                                    durationSeconds = item.duration.coerceAtLeast(0L),
                                    uploadDateText = item.textualUploadDate.orEmpty(),
                                    viewCountText = formatCompactCount(item.viewCount, "views"),
                                    isLive = item.streamType == StreamType.LIVE_STREAM
                                )
                            }
                        }
                    }
                    is PlaylistInfoItem -> {
                        if (filterType == SearchFilterType.ALL || filterType == SearchFilterType.PLAYLISTS) {
                            val key = "pl:${item.url}"
                            if (seenIds.add(key)) {
                                mapped += YouTubeSearchResult.PlaylistResult(
                                    playlistUrl = item.url,
                                    title = item.name,
                                    uploaderName = item.uploaderName.orEmpty(),
                                    thumbnailUrl = pickBestImage(item.thumbnails),
                                    streamCount = item.streamCount
                                )
                            }
                        }
                    }
                }
            }

            if (filterType == SearchFilterType.ALL && mapped.none { it is YouTubeSearchResult.ChannelResult }) {
                runCatching {
                    val chExtractor = youtube.getSearchExtractor(
                        trimmed,
                        listOf(YoutubeSearchQueryHandlerFactory.CHANNELS),
                        ""
                    )
                    chExtractor.fetchPage()
                    val topChannels = chExtractor.initialPage.items
                        .filterIsInstance<ChannelInfoItem>()
                        .take(2)
                        .map { item ->
                            YouTubeSearchResult.ChannelResult(
                                channelUrl = item.url,
                                name = item.name,
                                avatarUrl = pickBestImage(item.thumbnails),
                                subscriberCount = item.subscriberCount,
                                description = item.description.orEmpty(),
                                isVerified = item.isVerified
                            )
                        }
                    if (topChannels.isNotEmpty()) {
                        mapped.addAll(0, topChannels)
                    }
                }
            }

            applySearchFiltersAndSort(
                results = mapped.take(32),
                durationFilter = durationFilter,
                uploadDateFilter = uploadDateFilter,
                sortOrder = sortOrder
            )
        }

        if (newPipeSearch.isSuccess && newPipeSearch.getOrNull().orEmpty().isNotEmpty()) {
            return@withContext newPipeSearch
        }

        // Multi-backend search failover (Invidious -> Piped)
        searchViaInvidious(trimmed, filterType, durationFilter, uploadDateFilter, sortOrder)
            .map {
                applySearchFiltersAndSort(
                    results = it,
                    durationFilter = durationFilter,
                    uploadDateFilter = uploadDateFilter,
                    sortOrder = sortOrder
                )
            }
            .recoverCatching {
                applySearchFiltersAndSort(
                    results = searchViaPiped(trimmed, filterType).getOrThrow(),
                    durationFilter = durationFilter,
                    uploadDateFilter = uploadDateFilter,
                    sortOrder = sortOrder
                )
            }
            .recoverCatching { newPipeSearch.getOrThrow() }
    }

    private fun searchViaInvidious(
        query: String,
        filterType: SearchFilterType,
        durationFilter: SearchDurationFilter = SearchDurationFilter.ANY,
        uploadDateFilter: SearchUploadDateFilter = SearchUploadDateFilter.ANY,
        sortOrder: SearchSortOrder = SearchSortOrder.RELEVANCE
    ): Result<List<YouTubeSearchResult>> = runCatching {
        val http = DownloaderImpl.getFallbackHttpClient()
        val typeParam = when (filterType) {
            SearchFilterType.ALL -> "all"
            SearchFilterType.VIDEOS -> "video"
            SearchFilterType.CHANNELS -> "channel"
            SearchFilterType.PLAYLISTS -> "playlist"
        }
        val enc = URLEncoder.encode(query, "UTF-8")
        val extraParams = buildString {
            uploadDateFilter.invidiousParam?.let { append("&date=$it") }
            durationFilter.invidiousParam?.let { append("&duration=$it") }
            if (sortOrder != SearchSortOrder.RELEVANCE) {
                append("&sort_by=${sortOrder.invidiousParam}")
            }
        }
        var lastErr: Throwable? = null
        for (base in cachedInvidiousInstances.take(4)) {
            try {
                val req = okhttp3.Request.Builder()
                    .url("$base/api/v1/search?q=$enc&type=$typeParam$extraParams")
                    .header("User-Agent", DownloaderImpl.USER_AGENT)
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string().orEmpty()
                    if (!body.trimStart().startsWith("[")) return@use
                    val arr = JSONArray(body)
                    val results = mutableListOf<YouTubeSearchResult>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        when (obj.optString("type")) {
                            "video" -> {
                                val vid = obj.optString("videoId")
                                val dur = obj.optLong("lengthSeconds", 0L)
                                val isShort = obj.optBoolean("isShort", false)
                                if (vid.length != 11 || isShort || dur in 1L..65L) continue
                                val authorId = obj.optString("authorId")
                                results += YouTubeSearchResult.VideoResult(
                                    videoId = vid,
                                    videoUrl = "https://www.youtube.com/watch?v=$vid",
                                    title = obj.optString("title", "Lecture"),
                                    channelName = obj.optString("author", ""),
                                    channelUrl = if (authorId.isNotBlank()) "https://www.youtube.com/channel/$authorId" else "",
                                    thumbnailUrl = "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
                                    durationSeconds = dur.coerceAtLeast(0L),
                                    uploadDateText = obj.optString("publishedText", ""),
                                    viewCountText = formatCompactCount(obj.optLong("viewCount", -1L), "views"),
                                    isLive = obj.optBoolean("liveNow", false)
                                )
                            }
                            "channel" -> {
                                val authorId = obj.optString("authorId")
                                if (authorId.isBlank()) continue
                                val thumb = obj.optJSONArray("authorThumbnails")
                                    ?.optJSONObject(0)?.optString("url")
                                    ?.let { if (it.startsWith("//")) "https:$it" else it }
                                    .orEmpty()
                                results += YouTubeSearchResult.ChannelResult(
                                    channelUrl = "https://www.youtube.com/channel/$authorId",
                                    name = obj.optString("author", "Channel"),
                                    avatarUrl = thumb,
                                    subscriberCount = obj.optLong("subCount", 0L),
                                    description = obj.optString("description", ""),
                                    isVerified = obj.optBoolean("authorVerified", false)
                                )
                            }
                            "playlist" -> {
                                val plId = obj.optString("playlistId")
                                if (plId.isBlank()) continue
                                results += YouTubeSearchResult.PlaylistResult(
                                    playlistUrl = "https://www.youtube.com/playlist?list=$plId",
                                    title = obj.optString("title", "Playlist"),
                                    uploaderName = obj.optString("author", ""),
                                    thumbnailUrl = obj.optString("playlistThumbnail", ""),
                                    streamCount = obj.optLong("videoCount", 0L)
                                )
                            }
                        }
                    }
                    if (results.isNotEmpty()) return@runCatching results.take(30)
                }
            } catch (t: Throwable) {
                lastErr = t
            }
        }
        throw lastErr ?: IllegalStateException("Invidious search unavailable")
    }

    private fun searchViaPiped(
        query: String,
        filterType: SearchFilterType
    ): Result<List<YouTubeSearchResult>> = runCatching {
        val http = DownloaderImpl.getFallbackHttpClient()
        val filterParam = when (filterType) {
            SearchFilterType.ALL -> "all"
            SearchFilterType.VIDEOS -> "videos"
            SearchFilterType.CHANNELS -> "channels"
            SearchFilterType.PLAYLISTS -> "playlists"
        }
        val enc = URLEncoder.encode(query, "UTF-8")
        var lastErr: Throwable? = null
        for (base in cachedPipedInstances.take(4)) {
            try {
                val req = okhttp3.Request.Builder()
                    .url("$base/search?q=$enc&filter=$filterParam")
                    .header("User-Agent", DownloaderImpl.USER_AGENT)
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string().orEmpty()
                    if (!body.trimStart().startsWith("{")) return@use
                    val json = JSONObject(body)
                    val arr = json.optJSONArray("items") ?: JSONArray()
                    val results = mutableListOf<YouTubeSearchResult>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val url = obj.optString("url")
                        when (obj.optString("type")) {
                            "stream" -> {
                                if (url.contains("/shorts/", true) || obj.optBoolean("isShort", false)) continue
                                val vid = extractVideoId("https://www.youtube.com$url")
                                val dur = obj.optLong("duration", 0L)
                                if (vid.isBlank() || dur in 1L..65L) continue
                                val uploaderUrl = obj.optString("uploaderUrl")
                                results += YouTubeSearchResult.VideoResult(
                                    videoId = vid,
                                    videoUrl = "https://www.youtube.com/watch?v=$vid",
                                    title = obj.optString("title", "Lecture"),
                                    channelName = obj.optString("uploaderName", ""),
                                    channelUrl = if (uploaderUrl.isNotBlank()) "https://www.youtube.com$uploaderUrl" else "",
                                    thumbnailUrl = obj.optString("thumbnail").ifBlank { "https://i.ytimg.com/vi/$vid/hqdefault.jpg" },
                                    durationSeconds = dur.coerceAtLeast(0L),
                                    uploadDateText = obj.optString("uploadedDate", ""),
                                    viewCountText = formatCompactCount(obj.optLong("views", -1L), "views")
                                )
                            }
                            "channel" -> {
                                if (url.isBlank()) continue
                                results += YouTubeSearchResult.ChannelResult(
                                    channelUrl = "https://www.youtube.com$url",
                                    name = obj.optString("name", "Channel"),
                                    avatarUrl = obj.optString("thumbnail", ""),
                                    subscriberCount = obj.optLong("subscribers", 0L),
                                    description = obj.optString("description", ""),
                                    isVerified = obj.optBoolean("verified", false)
                                )
                            }
                            "playlist" -> {
                                if (url.isBlank()) continue
                                results += YouTubeSearchResult.PlaylistResult(
                                    playlistUrl = "https://www.youtube.com$url",
                                    title = obj.optString("name", "Playlist"),
                                    uploaderName = obj.optString("uploaderName", ""),
                                    thumbnailUrl = obj.optString("thumbnail", ""),
                                    streamCount = obj.optLong("videos", 0L)
                                )
                            }
                        }
                    }
                    if (results.isNotEmpty()) return@runCatching results.take(30)
                }
            } catch (t: Throwable) {
                lastErr = t
            }
        }
        throw lastErr ?: IllegalStateException("Piped search unavailable")
    }

    /**
     * FluxTube-inspired paginated video comments + nested comment replies (NewPipe + Invidious/Piped failover).
     */
    suspend fun fetchVideoComments(
        videoId: String,
        nextPageToken: String? = null
    ): Result<VideoCommentsPage> = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext Result.success(VideoCommentsPage(emptyList()))

        val direct = runCatching {
            val watchUrl = "https://www.youtube.com/watch?v=$videoId"
            if (nextPageToken == null) {
                val info = CommentsInfo.getInfo(youtube, watchUrl)
                if (info.isCommentsDisabled) {
                    return@runCatching VideoCommentsPage(
                        comments = emptyList(),
                        totalCount = 0L,
                        commentsDisabled = true
                    )
                }
                VideoCommentsPage(
                    comments = info.relatedItems.filterIsInstance<CommentsInfoItem>().map { mapNewPipeComment(it) },
                    totalCount = info.commentsCount.toLong(),
                    nextPageToken = serializeNewPipePage(info.nextPage),
                    commentsDisabled = false
                )
            } else {
                val page = deserializeNewPipePage(nextPageToken)
                    ?: error("Invalid comments continuation token")
                val more = CommentsInfo.getMoreItems(youtube, watchUrl, page)
                VideoCommentsPage(
                    comments = more.items.filterIsInstance<CommentsInfoItem>().map { mapNewPipeComment(it) },
                    nextPageToken = serializeNewPipePage(more.nextPage)
                )
            }
        }

        if (direct.isSuccess) return@withContext direct
        if (nextPageToken != null) return@withContext direct

        fetchCommentsViaInvidious(videoId)
            .recoverCatching { fetchCommentsViaPiped(videoId).getOrThrow() }
            .recoverCatching { direct.getOrThrow() }
    }

    suspend fun fetchCommentReplies(
        videoId: String,
        repliesToken: String
    ): Result<VideoCommentsPage> = withContext(Dispatchers.IO) {
        runCatching {
            if (repliesToken.startsWith("inv:")) {
                val continuation = repliesToken.removePrefix("inv:")
                return@withContext fetchCommentsViaInvidious(videoId, continuation)
            }
            val watchUrl = "https://www.youtube.com/watch?v=$videoId"
            val page = deserializeNewPipePage(repliesToken)
                ?: error("Invalid replies continuation token")
            val replies = CommentsInfo.getMoreItems(youtube, watchUrl, page)
            VideoCommentsPage(
                comments = replies.items.filterIsInstance<CommentsInfoItem>().map { mapNewPipeComment(it) },
                nextPageToken = serializeNewPipePage(replies.nextPage)
            )
        }
    }

    private fun mapNewPipeComment(item: CommentsInfoItem): VideoCommentItem {
        return VideoCommentItem(
            id = item.commentId.orEmpty().ifBlank { "${item.uploaderName}_${item.textualUploadDate}_${item.hashCode()}" },
            authorName = item.uploaderName.orEmpty().ifBlank { "Viewer" },
            authorAvatarUrl = pickBestImage(item.uploaderAvatars),
            authorChannelUrl = item.uploaderUrl.orEmpty(),
            authorVerified = item.isUploaderVerified,
            text = item.commentText.content.orEmpty().trim(),
            likeCount = item.likeCount.toLong().coerceAtLeast(0L),
            replyCount = item.replyCount.coerceAtLeast(0),
            publishedTimeText = item.textualUploadDate.orEmpty(),
            isPinned = item.isPinned,
            isHearted = item.isHeartedByUploader,
            repliesToken = serializeNewPipePage(item.replies)
        )
    }

    private fun fetchCommentsViaInvidious(
        videoId: String,
        continuation: String? = null
    ): Result<VideoCommentsPage> = runCatching {
        val http = DownloaderImpl.getFallbackHttpClient()
        var lastErr: Throwable? = null
        for (base in cachedInvidiousInstances.take(3)) {
            try {
                val url = if (continuation.isNullOrBlank()) {
                    "$base/api/v1/comments/$videoId"
                } else {
                    "$base/api/v1/comments/$videoId?continuation=${URLEncoder.encode(continuation, "UTF-8")}"
                }
                val req = okhttp3.Request.Builder()
                    .url(url)
                    .header("User-Agent", DownloaderImpl.USER_AGENT)
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val arr = json.optJSONArray("comments") ?: return@use
                    val items = buildList {
                        for (i in 0 until arr.length()) {
                            val c = arr.optJSONObject(i) ?: continue
                            val repliesObj = c.optJSONObject("replies")
                            val replyCont = repliesObj?.optString("continuation")?.takeIf { it.isNotBlank() }
                            val thumb = c.optJSONArray("authorThumbnails")
                                ?.optJSONObject(0)?.optString("url")
                                ?.let { if (it.startsWith("//")) "https:$it" else it }
                                .orEmpty()
                            val authorId = c.optString("authorId")
                            add(
                                VideoCommentItem(
                                    id = c.optString("commentId", "inv_$i"),
                                    authorName = c.optString("author", "Viewer"),
                                    authorAvatarUrl = thumb,
                                    authorChannelUrl = if (authorId.isNotBlank()) "https://www.youtube.com/channel/$authorId" else "",
                                    authorVerified = c.optBoolean("authorIsChannelOwner", false) || c.optBoolean("verified", false),
                                    text = c.optString("content", ""),
                                    likeCount = c.optLong("likeCount", 0L),
                                    replyCount = repliesObj?.optInt("replyCount", 0) ?: 0,
                                    publishedTimeText = c.optString("publishedText", ""),
                                    isPinned = c.optBoolean("isPinned", false),
                                    isHearted = c.optJSONObject("creatorHeart") != null,
                                    repliesToken = replyCont?.let { "inv:$it" }
                                )
                            )
                        }
                    }
                    val nextCont = json.optString("continuation").takeIf { it.isNotBlank() }
                    return@runCatching VideoCommentsPage(
                        comments = items,
                        totalCount = json.optLong("commentCount", items.size.toLong()),
                        nextPageToken = nextCont?.let { "inv:$it" }
                    )
                }
            } catch (t: Throwable) {
                lastErr = t
            }
        }
        throw lastErr ?: IllegalStateException("Invidious comments unavailable")
    }

    private fun fetchCommentsViaPiped(videoId: String): Result<VideoCommentsPage> = runCatching {
        val http = DownloaderImpl.getFallbackHttpClient()
        var lastErr: Throwable? = null
        for (base in cachedPipedInstances.take(3)) {
            try {
                val req = okhttp3.Request.Builder()
                    .url("$base/comments/$videoId")
                    .header("User-Agent", DownloaderImpl.USER_AGENT)
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val json = JSONObject(resp.body?.string().orEmpty())
                    if (json.optBoolean("disabled", false)) {
                        return@runCatching VideoCommentsPage(emptyList(), commentsDisabled = true)
                    }
                    val arr = json.optJSONArray("comments") ?: return@use
                    val items = buildList {
                        for (i in 0 until arr.length()) {
                            val c = arr.optJSONObject(i) ?: continue
                            val authorUrl = c.optString("commentorUrl")
                            add(
                                VideoCommentItem(
                                    id = c.optString("commentId", "piped_$i"),
                                    authorName = c.optString("author", "Viewer"),
                                    authorAvatarUrl = c.optString("thumbnail", ""),
                                    authorChannelUrl = if (authorUrl.isNotBlank()) "https://www.youtube.com$authorUrl" else "",
                                    authorVerified = c.optBoolean("verified", false),
                                    text = c.optString("commentText", ""),
                                    likeCount = c.optLong("likeCount", 0L),
                                    replyCount = c.optInt("replyCount", 0),
                                    publishedTimeText = c.optString("commentedTime", ""),
                                    isPinned = c.optBoolean("pinned", false),
                                    isHearted = c.optBoolean("hearted", false)
                                )
                            )
                        }
                    }
                    return@runCatching VideoCommentsPage(
                        comments = items,
                        totalCount = json.optLong("commentCount", items.size.toLong())
                    )
                }
            } catch (t: Throwable) {
                lastErr = t
            }
        }
        throw lastErr ?: IllegalStateException("Piped comments unavailable")
    }

    suspend fun fetchTrendingForTopics(
        selectedTracks: Set<String>,
        preferredLanguage: String = "Both"
    ): Result<List<CachedVideoEntity>> = withContext(Dispatchers.IO) {
        runCatching {
            val activeTracks = selectedTracks.takeIf { it.isNotEmpty() }
                ?: setOf("DSA & C/C++", "Web Development", "Python")
            val langSuffix = when {
                preferredLanguage.equals("All Languages", ignoreCase = true) ||
                    preferredLanguage.equals("Both", ignoreCase = true) ||
                    preferredLanguage.equals("English", ignoreCase = true) -> ""
                preferredLanguage.equals("Hindi-English", ignoreCase = true) -> " Hindi"
                else -> " in $preferredLanguage"
            }

            val perTopicBuckets: List<List<CachedVideoEntity>> = coroutineScope {
                activeTracks.take(4).map { trackId ->
                    async {
                        val (topicChip, baseQuery) = trendingQueryForTrack(trackId)
                        val query = "$baseQuery$langSuffix"
                        searchYouTube(query, SearchFilterType.VIDEOS)
                            .getOrDefault(emptyList())
                            .filterIsInstance<YouTubeSearchResult.VideoResult>()
                            .take(8)
                            .mapIndexed { idx, item ->
                                CachedVideoEntity(
                                    videoId = item.videoId,
                                    channelUrl = item.channelUrl,
                                    channelName = item.channelName,
                                    title = item.title,
                                    thumbnailUrl = item.thumbnailUrl,
                                    durationSeconds = item.durationSeconds,
                                    uploadDateText = item.uploadDateText,
                                    publishedOrder = System.currentTimeMillis() - idx * 1000L,
                                    topicTag = topicChip,
                                    isPlaylistItem = false
                                )
                            }
                    }
                }.awaitAll()
            }

            val seenIds = mutableSetOf<String>()
            val merged = mutableListOf<CachedVideoEntity>()
            val maxLen = perTopicBuckets.maxOfOrNull { it.size } ?: 0
            for (i in 0 until maxLen) {
                for (bucket in perTopicBuckets) {
                    val item = bucket.getOrNull(i) ?: continue
                    if (seenIds.add(item.videoId)) {
                        merged += item
                    }
                }
            }
            merged.take(20)
        }
    }

    suspend fun refreshPublicInstances(force: Boolean = false): Pair<List<String>, List<String>> =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            if (!force && now - lastInstanceRefreshMs < 20 * 60_000L) {
                return@withContext cachedPipedInstances to cachedInvidiousInstances
            }
            val discoveryHttp = DownloaderImpl.getFallbackHttpClient()
                .newBuilder()
                .connectTimeout(3500, TimeUnit.MILLISECONDS)
                .readTimeout(3500, TimeUnit.MILLISECONDS)
                .callTimeout(4000, TimeUnit.MILLISECONDS)
                .build()

            val (discoveredPiped, discoveredInvidious) = coroutineScope {
                val pipedKavinJob = async {
                    runCatching {
                        val req = okhttp3.Request.Builder()
                            .url("https://piped-instances.kavin.rocks/")
                            .header("User-Agent", DownloaderImpl.USER_AGENT)
                            .build()
                        discoveryHttp.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) return@use emptyList<String>()
                            val arr = JSONArray(resp.body?.string().orEmpty())
                            buildList {
                                for (i in 0 until arr.length()) {
                                    val obj = arr.optJSONObject(i) ?: continue
                                    val apiUrl = obj.optString("api_url").trim().removeSuffix("/")
                                    val upToDate = obj.optBoolean("up_to_date", true)
                                    if (apiUrl.startsWith("https://") && upToDate) {
                                        add(apiUrl)
                                    }
                                }
                            }
                        }
                    }.getOrDefault(emptyList())
                }

                val pipedGithubJob = async {
                    runCatching {
                        val req = okhttp3.Request.Builder()
                            .url("https://raw.githubusercontent.com/TeamPiped/documentation/main/content/docs/public-instances/index.md")
                            .header("User-Agent", DownloaderImpl.USER_AGENT)
                            .build()
                        discoveryHttp.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) return@use emptyList<String>()
                            val md = resp.body?.string().orEmpty()
                            Regex("""https://[a-zA-Z0-9.-]*piped[a-zA-Z0-9.-]*""")
                                .findAll(md)
                                .map { it.value.removeSuffix("/") }
                                .filter { it.contains("api", ignoreCase = true) }
                                .distinct()
                                .toList()
                        }
                    }.getOrDefault(emptyList())
                }

                val invidiousJob = async {
                    runCatching {
                        val req = okhttp3.Request.Builder()
                            .url("https://api.invidious.io/instances.json?sort_by=health")
                            .header("User-Agent", DownloaderImpl.USER_AGENT)
                            .build()
                        discoveryHttp.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) return@use emptyList<String>()
                            val arr = JSONArray(resp.body?.string().orEmpty())
                            buildList {
                                for (i in 0 until arr.length()) {
                                    val pair = arr.optJSONArray(i) ?: continue
                                    val meta = pair.optJSONObject(1) ?: continue
                                    val uri = meta.optString("uri").trim().removeSuffix("/")
                                    val apiEnabled = meta.optBoolean("api", false)
                                    val type = meta.optString("type")
                                    if (apiEnabled && type == "https" && uri.startsWith("https://")) {
                                        add(uri)
                                    }
                                }
                            }
                        }
                    }.getOrDefault(emptyList())
                }

                val piped = pipedKavinJob.await().ifEmpty { pipedGithubJob.await() }
                piped to invidiousJob.await()
            }

            cachedPipedInstances = (discoveredPiped + DEFAULT_PIPED_INSTANCES).distinct().take(10)
            cachedInvidiousInstances = (discoveredInvidious + DEFAULT_INVIDIOUS_INSTANCES).distinct().take(10)
            lastInstanceRefreshMs = now
            cachedPipedInstances to cachedInvidiousInstances
        }

    suspend fun benchmarkAndSelectFastestInstances(
        forceRefreshList: Boolean = false
    ): Pair<String?, String?> = withContext(Dispatchers.IO) {
        val (pipedList, invidiousList) = refreshPublicInstances(force = forceRefreshList)
        val probeClient = DownloaderImpl.getFallbackHttpClient()
            .newBuilder()
            .connectTimeout(2500, TimeUnit.MILLISECONDS)
            .readTimeout(2500, TimeUnit.MILLISECONDS)
            .callTimeout(3000, TimeUnit.MILLISECONDS)
            .build()

        val probeResults = coroutineScope {
            val pipedJobs = pipedList.take(6).map { baseUrl ->
                async {
                    probeSingleInstance(
                        client = probeClient,
                        baseUrl = baseUrl,
                        probeUrl = "$baseUrl/trending?region=US",
                        isPiped = true
                    )
                }
            }
            val invidiousJobs = invidiousList.take(6).map { baseUrl ->
                async {
                    probeSingleInstance(
                        client = probeClient,
                        baseUrl = baseUrl,
                        probeUrl = "$baseUrl/api/v1/stats",
                        isPiped = false
                    )
                }
            }
            (pipedJobs + invidiousJobs).awaitAll()
        }

        val healthMap = probeResults.associateBy { it.url }
        _proxyHealthState.value = healthMap

        val rankedPiped = probeResults
            .filter { it.isPiped && it.isHealthy }
            .sortedBy { it.latencyMs }
            .map { it.url }
        val rankedInvidious = probeResults
            .filter { !it.isPiped && it.isHealthy }
            .sortedBy { it.latencyMs }
            .map { it.url }

        if (rankedPiped.isNotEmpty()) {
            cachedPipedInstances = (rankedPiped + cachedPipedInstances).distinct().take(10)
        }
        if (rankedInvidious.isNotEmpty()) {
            cachedInvidiousInstances = (rankedInvidious + cachedInvidiousInstances).distinct().take(10)
        }
        rankedPiped.firstOrNull() to rankedInvidious.firstOrNull()
    }

    private fun probeSingleInstance(
        client: okhttp3.OkHttpClient,
        baseUrl: String,
        probeUrl: String,
        isPiped: Boolean
    ): ProxyInstanceHealth {
        val startNs = System.nanoTime()
        val ok = runCatching {
            val req = okhttp3.Request.Builder()
                .url(probeUrl)
                .header("Accept", "application/json")
                .header("User-Agent", DownloaderImpl.USER_AGENT)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use false
                val snippet = resp.body?.string()?.trimStart().orEmpty()
                (snippet.startsWith("{") || snippet.startsWith("[")) && !snippet.contains("\"error\"")
            }
        }.getOrDefault(false)
        val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        return ProxyInstanceHealth(
            url = baseUrl,
            isPiped = isPiped,
            isHealthy = ok,
            latencyMs = if (ok) latencyMs else -1L
        )
    }

    suspend fun extractStreamPlayback(
        videoId: String,
        preferredBackend: PlaybackBackend = PlaybackBackend.AUTO,
        preferredQuality: VideoQualityPref = VideoQualityPref.AUTO,
        preferredPipedUrl: String = UserPreferences.DEFAULT_PIPED_INSTANCE,
        preferredInvidiousUrl: String = UserPreferences.DEFAULT_INVIDIOUS_INSTANCE
    ): Result<ExtractedPlaybackStreams> = withContext(Dispatchers.IO) {
        if (preferredBackend == PlaybackBackend.EMBEDDED) {
            return@withContext Result.failure(IllegalStateException("Embedded Web player selected"))
        }

        if (preferredBackend == PlaybackBackend.INVIDIOUS || preferredBackend == PlaybackBackend.PIPED) {
            runCatching { refreshPublicInstances(force = false) }
        }

        val pipedOrder = (listOf(preferredPipedUrl.trim().removeSuffix("/")) + cachedPipedInstances)
            .filter { it.startsWith("https://") }
            .distinct()
        val invidiousOrder = (listOf(preferredInvidiousUrl.trim().removeSuffix("/")) + cachedInvidiousInstances)
            .filter { it.startsWith("https://") }
            .distinct()

        return@withContext when (preferredBackend) {
            PlaybackBackend.NEWPIPE -> {
                extractViaNewPipe(videoId, preferredQuality)
            }
            PlaybackBackend.INVIDIOUS -> {
                extractViaInvidiousInstances(videoId, invidiousOrder, preferredQuality)
                    .recoverCatching { extractViaNewPipe(videoId, preferredQuality).getOrThrow() }
            }
            PlaybackBackend.PIPED -> {
                extractViaPipedInstances(videoId, pipedOrder, preferredQuality)
                    .recoverCatching { extractViaNewPipe(videoId, preferredQuality).getOrThrow() }
            }
            PlaybackBackend.AUTO -> {
                val now = System.currentTimeMillis()
                val hasKnownHealthyProxy = _proxyHealthState.value.values.any { it.isHealthy }
                if (now < newPipeBotWallUntilMs && hasKnownHealthyProxy) {
                    runCatching { refreshPublicInstances(force = false) }
                    extractViaInvidiousInstances(videoId, invidiousOrder, preferredQuality)
                        .recoverCatching { extractViaPipedInstances(videoId, pipedOrder, preferredQuality).getOrThrow() }
                        .recoverCatching {
                            extractViaNewPipe(videoId, preferredQuality).also {
                                if (it.isSuccess) newPipeBotWallUntilMs = 0L
                            }.getOrThrow()
                        }
                } else {
                    val direct = extractViaNewPipe(videoId, preferredQuality)
                    if (direct.isSuccess) {
                        newPipeBotWallUntilMs = 0L
                        return@withContext direct
                    }
                    val directErr = direct.exceptionOrNull()
                    val errMsg = directErr?.message.orEmpty()
                    if (errMsg.contains("bot", ignoreCase = true) ||
                        errMsg.contains("Sign in", ignoreCase = true) ||
                        errMsg.contains("429", ignoreCase = true)
                    ) {
                        newPipeBotWallUntilMs = now + 2 * 60_000L
                    }
                    val healthyProxies = _proxyHealthState.value
                    val liveInvidious = invidiousOrder.filter { healthyProxies[it]?.isHealthy != false }
                    val livePiped = pipedOrder.filter { healthyProxies[it]?.isHealthy != false }
                    if (liveInvidious.isEmpty() && livePiped.isEmpty()) {
                        return@withContext Result.failure(
                            directErr ?: IllegalStateException("Direct stream unavailable")
                        )
                    }
                    extractViaInvidiousInstances(videoId, liveInvidious, preferredQuality)
                        .recoverCatching { extractViaPipedInstances(videoId, livePiped, preferredQuality).getOrThrow() }
                        .recoverCatching { throw (directErr ?: IllegalStateException("Stream extraction failed")) }
                }
            }
            PlaybackBackend.EMBEDDED -> Result.failure(IllegalStateException("Embedded Web player selected"))
        }
    }

    private fun extractViaNewPipe(
        videoId: String,
        preferredQuality: VideoQualityPref
    ): Result<ExtractedPlaybackStreams> = runCatching {
        val streamInfo = getCachedOrFetchStreamInfo(videoId)
        val sessionCpn = DownloaderImpl.generateContentPlaybackNonce()
        val isLive = streamInfo.streamType == StreamType.LIVE_STREAM

        val audioTracks = buildNewPipeAudioTrackOptions(streamInfo.audioStreams, sessionCpn)
        val primaryAudio = audioTracks.firstOrNull { it.isOriginal } ?: audioTracks.firstOrNull()
        val bestAudioUrl = primaryAudio?.url

        val dashUrl = streamInfo.dashMpdUrl?.takeIf { it.isNotBlank() }
        val hlsUrl = streamInfo.hlsUrl?.takeIf { it.isNotBlank() }

        val qualityList = mutableListOf<VideoQualityOption>()

        // Adaptive HLS/DASH Auto options (preserve both HLS & DASH when present for failover)
        if (isLive && !hlsUrl.isNullOrBlank()) {
            qualityList += VideoQualityOption(
                label = "Live (HLS)",
                height = 1080,
                videoUrl = hlsUrl,
                audioUrl = null,
                isMuxed = true,
                sourceType = StreamSourceType.HLS,
                mimeType = "application/x-mpegURL",
                codec = "hls",
                isHardwareSafe = true
            )
        } else {
            if (!hlsUrl.isNullOrBlank()) {
                qualityList += VideoQualityOption(
                    label = "Adaptive (HLS)",
                    height = 1081,
                    videoUrl = hlsUrl,
                    audioUrl = null,
                    isMuxed = true,
                    sourceType = StreamSourceType.HLS,
                    mimeType = "application/x-mpegURL",
                    codec = "hls",
                    isHardwareSafe = true
                )
            }
            if (!dashUrl.isNullOrBlank()) {
                qualityList += VideoQualityOption(
                    label = "Adaptive (DASH)",
                    height = 1081,
                    videoUrl = dashUrl,
                    audioUrl = null,
                    isMuxed = true,
                    sourceType = StreamSourceType.DASH,
                    mimeType = "application/dash+xml",
                    codec = "dash",
                    isHardwareSafe = true
                )
            }
        }

        val resolutionBuckets = linkedMapOf<String, VideoQualityOption>()

        // Progressive muxed streams (when offered)
        streamInfo.videoStreams
            .filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl && !it.content.isNullOrBlank() }
            .sortedByDescending { codecRank(it.codec, it.format?.mimeType) }
            .forEach { stream ->
                val height = stream.height.takeIf { it > 0 } ?: parseResolutionHeight(stream.getResolution())
                if (height in 144..2160) {
                    val key = "${height}p"
                    if (!resolutionBuckets.containsKey(key)) {
                        val codec = stream.codec.orEmpty()
                        val mime = stream.format?.mimeType ?: "video/mp4"
                        resolutionBuckets[key] = VideoQualityOption(
                            label = key,
                            height = height,
                            fps = stream.fps.takeIf { it > 0 } ?: 30,
                            videoUrl = DownloaderImpl.enhanceStreamUrl(stream.content, sessionCpn),
                            audioUrl = null,
                            isMuxed = true,
                            sourceType = StreamSourceType.PROGRESSIVE,
                            mimeType = mime,
                            codec = codec,
                            isHardwareSafe = isHardwareSafeVideoCodec(codec, mime),
                            contentLengthBytes = stream.itagItem?.contentLength ?: -1L
                        )
                    }
                }
            }

        // High-res adaptive video-only streams: prefer hardware-universal H.264 (avc1) > VP9 > AV1
        if (!bestAudioUrl.isNullOrBlank()) {
            streamInfo.videoOnlyStreams
                .filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl && !it.content.isNullOrBlank() }
                .sortedWith(
                    compareByDescending<org.schabi.newpipe.extractor.stream.VideoStream> {
                        codecRank(it.codec, it.format?.mimeType)
                    }.thenBy { it.fps > 30 }
                )
                .forEach { stream ->
                    val height = stream.height.takeIf { it > 0 } ?: parseResolutionHeight(stream.getResolution())
                    if (height in 240..2160) {
                        val fps = stream.fps.takeIf { it > 0 } ?: 30
                        val codec = stream.codec.orEmpty()
                        val mime = stream.format?.mimeType ?: "video/mp4"
                        val baseLabel = when {
                            height >= 2160 && fps > 30 -> "2160p60 4K"
                            height >= 2160 -> "2160p 4K"
                            height >= 1440 && fps > 30 -> "1440p60 2K"
                            height >= 1440 -> "1440p 2K"
                            fps > 30 && height >= 720 -> "${height}p60"
                            else -> "${height}p"
                        }
                        val bucketKey = baseLabel
                        if (!resolutionBuckets.containsKey(bucketKey)) {
                            val hwSafe = isHardwareSafeVideoCodec(codec, mime)
                            val displayLabel = when {
                                codec.contains("av01", true) -> "$baseLabel (AV1)"
                                codec.contains("vp9", true) || codec.contains("vp09", true) -> "$baseLabel (VP9)"
                                else -> baseLabel
                            }
                            resolutionBuckets[bucketKey] = VideoQualityOption(
                                label = displayLabel,
                                height = height,
                                fps = fps,
                                videoUrl = DownloaderImpl.enhanceStreamUrl(stream.content, sessionCpn),
                                audioUrl = bestAudioUrl,
                                isMuxed = false,
                                sourceType = StreamSourceType.MERGING,
                                mimeType = mime,
                                codec = codec,
                                isHardwareSafe = hwSafe,
                                contentLengthBytes = stream.itagItem?.contentLength ?: -1L
                            )
                        }
                    }
                }
        }

        val sortedExplicit = resolutionBuckets.values.sortedWith(
            compareByDescending<VideoQualityOption> { it.height }.thenByDescending { it.fps }
        )
        val allQualities = qualityList + sortedExplicit

        val chosen = pickQualityOption(allQualities, preferredQuality, isLive)
            ?: error("No playable streams returned by NewPipe.")

        val subtitles = runCatching {
            val rawSubs = streamInfo.subtitles
            rawSubs
                .filter { it.isUrl && !it.content.isNullOrBlank() }
                .sortedWith(
                    compareBy<org.schabi.newpipe.extractor.stream.SubtitlesStream> { it.isAutoGenerated }
                        .thenByDescending {
                            val mime = it.format?.mimeType.orEmpty()
                            mime.contains("vtt", true) || it.content.orEmpty().contains("fmt=vtt", true)
                        }
                )
                .distinctBy { it.languageTag.orEmpty().lowercase() }
                .map { sub ->
                    val code = sub.languageTag.orEmpty().ifBlank { "en" }
                    val baseLabel = sub.displayLanguageName.orEmpty().ifBlank { code.uppercase() }
                    val (cleanUrl, cleanMime) = normalizeSubtitleToVtt(
                        rawUrl = sub.content,
                        rawMime = sub.format?.mimeType ?: "text/vtt"
                    )
                    SubtitleTrackOption(
                        languageCode = code,
                        label = if (sub.isAutoGenerated) "$baseLabel (Auto)" else baseLabel,
                        url = cleanUrl,
                        mimeType = cleanMime,
                        isAutoGenerated = sub.isAutoGenerated
                    )
                }
        }.getOrDefault(emptyList())

        val segments = runCatching {
            streamInfo.streamSegments.map { seg ->
                VideoChapter(
                    title = seg.title.orEmpty().ifBlank { "Chapter" },
                    startSeconds = seg.startTimeSeconds.toLong().coerceAtLeast(0L),
                    thumbnailUrl = seg.previewUrl.orEmpty()
                )
            }
        }.getOrDefault(emptyList())

        val descriptionText = streamInfo.description.content.orEmpty()
        val chapters = segments.ifEmpty {
            parseDescriptionChapters(descriptionText)
        }

        val relatedLectures = runCatching {
            val now = System.currentTimeMillis()
            streamInfo.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .filter { isDistractionFreeLecture(it) }
                .take(12)
                .mapIndexedNotNull { idx, item ->
                    val relId = extractVideoId(item.url)
                    if (relId.isBlank() || relId == videoId) null
                    else CachedVideoEntity(
                        videoId = relId,
                        channelUrl = item.uploaderUrl.orEmpty(),
                        channelName = item.uploaderName.orEmpty(),
                        title = item.name,
                        thumbnailUrl = pickBestVideoThumbnail(item.thumbnails, relId),
                        durationSeconds = item.duration.coerceAtLeast(0L),
                        uploadDateText = item.textualUploadDate.orEmpty(),
                        publishedOrder = now - idx * 1000L,
                        topicTag = "Related"
                    )
                }
        }.getOrDefault(emptyList())

        ExtractedPlaybackStreams(
            videoId = videoId,
            title = streamInfo.name,
            channelName = streamInfo.uploaderName.orEmpty(),
            channelUrl = streamInfo.uploaderUrl.orEmpty(),
            channelAvatarUrl = pickBestImage(streamInfo.uploaderAvatars),
            channelSubscriberText = formatSubscribers(streamInfo.uploaderSubscriberCount),
            channelVerified = streamInfo.isUploaderVerified,
            thumbnailUrl = pickBestVideoThumbnail(streamInfo.thumbnails, videoId),
            description = descriptionText,
            uploadDateText = streamInfo.textualUploadDate.orEmpty(),
            viewCount = streamInfo.viewCount,
            likeCount = streamInfo.likeCount,
            dislikeCount = streamInfo.dislikeCount,
            tags = streamInfo.tags?.toList().orEmpty(),
            isLive = isLive,
            durationSeconds = streamInfo.duration.coerceAtLeast(0L),
            videoUrl = chosen.videoUrl,
            audioUrl = chosen.audioUrl,
            audioOnlyUrl = bestAudioUrl ?: chosen.videoUrl,
            dashMpdUrl = dashUrl,
            hlsUrl = hlsUrl,
            isMuxed = chosen.isMuxed,
            sourceType = chosen.sourceType,
            activeBackendLabel = "NewPipe v0.27",
            selectedQualityLabel = chosen.label,
            qualityOptions = allQualities,
            audioTrackOptions = audioTracks,
            selectedAudioTrackId = primaryAudio?.id ?: "default",
            subtitleTracks = subtitles,
            chapters = chapters,
            relatedVideos = relatedLectures
        )
    }

    private fun buildNewPipeAudioTrackOptions(
        streams: List<AudioStream>,
        cpn: String
    ): List<AudioTrackOption> {
        val valid = streams.filter {
            it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl && !it.content.isNullOrBlank()
        }
        if (valid.isEmpty()) return emptyList()

        // Group by language/track (FluxTube multi-audio / xtags dubbed audio detection)
        val grouped = valid.groupBy { stream ->
            val xtagsMeta = parseXtagsAudioMeta(stream.content)
            val lang = stream.audioLocale?.toLanguageTag()
                ?: xtagsMeta.first
                ?: "und"
            val trackKind = stream.audioTrackName
                ?: xtagsMeta.second
                ?: "original"
            "$lang|$trackKind"
        }

        return grouped.entries.mapIndexed { idx, (groupKey, candidates) ->
            // Prefer M4A/MP4 around ~128-160kbps > Opus > WebM (FluxTube hardware decode rule)
            val best = candidates.sortedWith(
                compareByDescending<AudioStream> {
                    it.format?.mimeType?.contains("mp4", true) == true ||
                        it.format?.mimeType?.contains("m4a", true) == true
                }.thenBy { kotlin.math.abs((it.averageBitrate.takeIf { b -> b > 0 } ?: 128) - 136) }
            ).first()

            val xtags = parseXtagsAudioMeta(best.content)
            val locale = best.audioLocale ?: xtags.first?.let { Locale.forLanguageTag(it) }
            val langCode = locale?.language?.takeIf { it.isNotBlank() } ?: "orig"
            val displayLang = locale?.getDisplayLanguage(Locale.ENGLISH)?.takeIf { it.isNotBlank() }
                ?: best.audioTrackName
                ?: "Original Audio"
            val isDubbed = groupKey.contains("dubbed", ignoreCase = true)
            val isDescriptive = groupKey.contains("descriptive", ignoreCase = true)
            val isOriginal = !isDubbed && !isDescriptive && (idx == 0 || groupKey.contains("original", true))
            val tagSuffix = when {
                isDubbed -> " (Dubbed)"
                isDescriptive -> " (Descriptive)"
                isOriginal && grouped.size > 1 -> " (Original)"
                else -> ""
            }
            val kbps = best.averageBitrate.takeIf { it > 0 } ?: 128

            AudioTrackOption(
                id = "audio_${idx}_$langCode",
                label = "$displayLang$tagSuffix · ${kbps}kbps",
                languageCode = langCode,
                url = DownloaderImpl.enhanceStreamUrl(best.content, cpn),
                bitrateKbps = kbps,
                mimeType = best.format?.mimeType ?: "audio/mp4",
                isOriginal = isOriginal,
                contentLengthBytes = best.itagItem?.contentLength ?: -1L
            )
        }.sortedByDescending { it.isOriginal }
    }

    /**
     * Parses `xtags=acont=dubbed-auto:lang=en-US` on googlevideo.com stream URLs (FluxTube technique).
     */
    private fun parseXtagsAudioMeta(url: String?): Pair<String?, String?> {
        if (url.isNullOrBlank() || !url.contains("xtags=")) return null to null
        return runCatching {
            val rawXtags = url.substringAfter("xtags=").substringBefore("&")
            val decoded = URLDecoder.decode(rawXtags, "UTF-8")
            var lang: String? = null
            var acont: String? = null
            decoded.split(":").forEach { part ->
                val kv = part.split("=", limit = 2)
                if (kv.size == 2) {
                    when (kv[0].lowercase()) {
                        "lang" -> lang = kv[1]
                        "acont" -> acont = kv[1]
                    }
                }
            }
            lang to acont
        }.getOrDefault(null to null)
    }

    private fun extractViaPipedInstances(
        videoId: String,
        instances: List<String>,
        preferredQuality: VideoQualityPref
    ): Result<ExtractedPlaybackStreams> = runCatching {
        val http = DownloaderImpl.getFallbackHttpClient()
        var lastError: Throwable? = null

        for (baseUrl in instances.take(5)) {
            try {
                val req = okhttp3.Request.Builder()
                    .url("$baseUrl/streams/$videoId")
                    .header("User-Agent", DownloaderImpl.USER_AGENT)
                    .header("Accept", "application/json")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank() || !body.trimStart().startsWith("{")) return@use
                    val json = JSONObject(body)
                    if (json.has("error")) return@use

                    val title = json.optString("title", "Study Lecture")
                    val uploader = json.optString("uploader", "")
                    val uploaderUrl = json.optString("uploaderUrl", "")
                        .let { if (it.startsWith("/")) "https://www.youtube.com$it" else it }
                    val uploaderAvatar = json.optString("uploaderAvatar", "")
                    val thumb = json.optString("thumbnailUrl", "").ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" }
                    val duration = json.optLong("duration", 0L).coerceAtLeast(0L)
                    val isLive = json.optBoolean("livestream", false)
                    val hlsUrl = json.optString("hls", "").takeIf { it.startsWith("http") }
                    val dashUrl = json.optString("dash", "").takeIf { it.startsWith("http") }
                    val videoStreams = json.optJSONArray("videoStreams") ?: JSONArray()
                    val audioStreams = json.optJSONArray("audioStreams") ?: JSONArray()

                    val audioOptions = mutableListOf<AudioTrackOption>()
                    for (i in 0 until audioStreams.length()) {
                        val s = audioStreams.optJSONObject(i) ?: continue
                        val url = s.optString("url")
                        val bitrate = s.optInt("bitrate", 0) / 1000
                        val mime = s.optString("mimeType", "audio/mp4")
                        val lang = s.optString("audioTrackLocale", "orig").ifBlank { "orig" }
                        val name = s.optString("audioTrackName", "Original Audio").ifBlank { "Audio" }
                        if (url.isNotBlank()) {
                            audioOptions += AudioTrackOption(
                                id = "piped_audio_${i}_$lang",
                                label = "$name · ${bitrate.coerceAtLeast(64)}kbps",
                                languageCode = lang,
                                url = url,
                                bitrateKbps = bitrate.coerceAtLeast(64),
                                mimeType = mime,
                                isOriginal = i == 0 || s.optString("audioTrackType").contains("ORIGINAL", true)
                            )
                        }
                    }
                    val bestAudio = audioOptions.sortedWith(
                        compareByDescending<AudioTrackOption> { it.mimeType.contains("mp4", true) || it.mimeType.contains("m4a", true) }
                            .thenByDescending { it.bitrateKbps }
                    ).firstOrNull()
                    val bestAudioUrl = bestAudio?.url

                    val qualityList = mutableListOf<VideoQualityOption>()
                    if (!hlsUrl.isNullOrBlank()) {
                        qualityList += VideoQualityOption(
                            label = if (isLive) "Live (HLS)" else "Adaptive (HLS)",
                            height = 1081,
                            videoUrl = hlsUrl,
                            audioUrl = null,
                            isMuxed = true,
                            sourceType = StreamSourceType.HLS,
                            mimeType = "application/x-mpegURL"
                        )
                    } else if (!dashUrl.isNullOrBlank()) {
                        qualityList += VideoQualityOption(
                            label = "Adaptive (DASH)",
                            height = 1081,
                            videoUrl = dashUrl,
                            audioUrl = null,
                            isMuxed = true,
                            sourceType = StreamSourceType.DASH,
                            mimeType = "application/dash+xml"
                        )
                    }

                    val qualityMap = linkedMapOf<Int, VideoQualityOption>()
                    for (i in 0 until videoStreams.length()) {
                        val s = videoStreams.optJSONObject(i) ?: continue
                        val url = s.optString("url")
                        val videoOnly = s.optBoolean("videoOnly", true)
                        val height = s.optInt("height", parseResolutionHeight(s.optString("quality")))
                        val fps = s.optInt("fps", 30)
                        val mime = s.optString("mimeType", "video/mp4")
                        val codec = s.optString("codec", "")
                        if (url.isBlank() || height !in 144..2160) continue
                        val hwSafe = isHardwareSafeVideoCodec(codec, mime)
                        val baseLabel = when {
                            height >= 2160 -> "2160p 4K"
                            height >= 1440 -> "1440p 2K"
                            else -> "${height}p"
                        }
                        if (!videoOnly) {
                            val prev = qualityMap[height]
                            if (prev == null || codecRank(codec, mime) > codecRank(prev.codec, prev.mimeType)) {
                                qualityMap[height] = VideoQualityOption(
                                    label = baseLabel,
                                    height = height,
                                    fps = fps,
                                    videoUrl = url,
                                    audioUrl = null,
                                    isMuxed = true,
                                    sourceType = StreamSourceType.PROGRESSIVE,
                                    mimeType = mime,
                                    codec = codec,
                                    isHardwareSafe = hwSafe
                                )
                            }
                        } else if (!bestAudioUrl.isNullOrBlank()) {
                            val prev = qualityMap[height]
                            if (prev == null || (!prev.isMuxed && codecRank(codec, mime) > codecRank(prev.codec, prev.mimeType))) {
                                qualityMap[height] = VideoQualityOption(
                                    label = baseLabel,
                                    height = height,
                                    fps = fps,
                                    videoUrl = url,
                                    audioUrl = bestAudioUrl,
                                    isMuxed = false,
                                    sourceType = StreamSourceType.MERGING,
                                    mimeType = mime,
                                    codec = codec,
                                    isHardwareSafe = hwSafe
                                )
                            }
                        }
                    }

                    val allQualities = qualityList + qualityMap.values.sortedByDescending { it.height }
                    val chosen = pickQualityOption(allQualities, preferredQuality, isLive) ?: return@use

                    val subtitlesArr = json.optJSONArray("subtitles") ?: JSONArray()
                    val subtitles = mutableListOf<SubtitleTrackOption>()
                    for (i in 0 until subtitlesArr.length()) {
                        val sub = subtitlesArr.optJSONObject(i) ?: continue
                        val subUrl = sub.optString("url")
                        if (subUrl.isBlank()) continue
                        val auto = sub.optBoolean("autoGenerated", false)
                        val baseName = sub.optString("name", sub.optString("code", "CC"))
                        val (cleanUrl, cleanMime) = normalizeSubtitleToVtt(
                            rawUrl = subUrl,
                            rawMime = sub.optString("mimeType", "text/vtt")
                        )
                        subtitles += SubtitleTrackOption(
                            languageCode = sub.optString("code", "en"),
                            label = if (auto) "$baseName (Auto)" else baseName,
                            url = cleanUrl,
                            mimeType = cleanMime,
                            isAutoGenerated = auto
                        )
                    }

                    val chaptersArr = json.optJSONArray("chapters") ?: JSONArray()
                    val chapters = mutableListOf<VideoChapter>()
                    for (i in 0 until chaptersArr.length()) {
                        val ch = chaptersArr.optJSONObject(i) ?: continue
                        chapters += VideoChapter(
                            title = ch.optString("title", "Chapter ${i + 1}"),
                            startSeconds = ch.optLong("start", 0L).coerceAtLeast(0L),
                            thumbnailUrl = ch.optString("image", "")
                        )
                    }
                    val description = json.optString("description", "")
                    val resolvedChapters = chapters.ifEmpty { parseDescriptionChapters(description) }

                    val hostLabel = runCatching { java.net.URI(baseUrl).host }.getOrNull().orEmpty()
                    return@runCatching ExtractedPlaybackStreams(
                        videoId = videoId,
                        title = title,
                        channelName = uploader,
                        channelUrl = uploaderUrl,
                        channelAvatarUrl = uploaderAvatar,
                        channelSubscriberText = formatSubscribers(json.optLong("uploaderSubscriberCount", -1L)),
                        channelVerified = json.optBoolean("uploaderVerified", false),
                        thumbnailUrl = thumb,
                        description = description,
                        uploadDateText = json.optString("uploadDate", ""),
                        viewCount = json.optLong("views", -1L),
                        likeCount = json.optLong("likes", -1L),
                        dislikeCount = json.optLong("dislikes", -1L),
                        isLive = isLive,
                        durationSeconds = duration,
                        videoUrl = chosen.videoUrl,
                        audioUrl = chosen.audioUrl,
                        audioOnlyUrl = bestAudioUrl ?: chosen.videoUrl,
                        dashMpdUrl = dashUrl,
                        hlsUrl = hlsUrl,
                        isMuxed = chosen.isMuxed,
                        sourceType = chosen.sourceType,
                        activeBackendLabel = if (hostLabel.isNotBlank()) "Piped ($hostLabel)" else "Piped Proxy",
                        selectedQualityLabel = chosen.label,
                        qualityOptions = allQualities,
                        audioTrackOptions = audioOptions.distinctBy { it.languageCode },
                        selectedAudioTrackId = bestAudio?.id ?: "default",
                        subtitleTracks = subtitles.distinctBy { it.languageCode },
                        chapters = resolvedChapters
                    )
                }
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw lastError ?: IllegalStateException("Piped proxy instances unavailable")
    }

    private fun extractViaInvidiousInstances(
        videoId: String,
        instances: List<String>,
        preferredQuality: VideoQualityPref
    ): Result<ExtractedPlaybackStreams> = runCatching {
        val http = DownloaderImpl.getFallbackHttpClient()
        var lastError: Throwable? = null

        for (baseUrl in instances.take(5)) {
            try {
                val req = okhttp3.Request.Builder()
                    .url("$baseUrl/api/v1/videos/$videoId")
                    .header("User-Agent", DownloaderImpl.USER_AGENT)
                    .header("Accept", "application/json")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank() || !body.trimStart().startsWith("{")) return@use
                    val json = JSONObject(body)
                    if (json.has("error")) return@use

                    val sessionCpn = DownloaderImpl.generateContentPlaybackNonce()
                    val title = json.optString("title", "Study Lecture")
                    val author = json.optString("author", "")
                    val authorId = json.optString("authorId", "")
                    val duration = json.optLong("lengthSeconds", 0L).coerceAtLeast(0L)
                    val isLive = json.optBoolean("liveNow", false)
                    val dashUrl = json.optString("dashUrl", "")
                        .let { if (it.startsWith("/")) "$baseUrl$it" else it }
                        .takeIf { it.startsWith("http") }
                    val hlsUrl = json.optString("hlsUrl", "")
                        .let { if (it.startsWith("/")) "$baseUrl$it" else it }
                        .takeIf { it.startsWith("http") }
                    val formats = json.optJSONArray("formatStreams") ?: JSONArray()
                    val adaptive = json.optJSONArray("adaptiveFormats") ?: JSONArray()
                    val thumbUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

                    var bestAudioUrl: String? = null
                    var bestAudioBitrate = -1
                    val audioOptions = mutableListOf<AudioTrackOption>()
                    for (i in 0 until adaptive.length()) {
                        val f = adaptive.optJSONObject(i) ?: continue
                        val type = f.optString("type")
                        val rawUrl = f.optString("url")
                        val bitrate = (f.optString("bitrate").toIntOrNull() ?: 0) / 1000
                        if (type.startsWith("audio/", true) && rawUrl.isNotBlank()) {
                            val enhanced = DownloaderImpl.enhanceStreamUrl(rawUrl, sessionCpn)
                            if (type.startsWith("audio/mp4", true) && bitrate > bestAudioBitrate) {
                                bestAudioUrl = enhanced
                                bestAudioBitrate = bitrate
                            } else if (bestAudioUrl == null && bitrate > bestAudioBitrate) {
                                bestAudioUrl = enhanced
                                bestAudioBitrate = bitrate
                            }
                            if (audioOptions.size < 4) {
                                audioOptions += AudioTrackOption(
                                    id = "inv_audio_$i",
                                    label = "Audio · ${bitrate.coerceAtLeast(64)}kbps",
                                    languageCode = "orig",
                                    url = enhanced,
                                    bitrateKbps = bitrate.coerceAtLeast(64),
                                    mimeType = type.substringBefore(";"),
                                    isOriginal = i == 0
                                )
                            }
                        }
                    }

                    val qualityList = mutableListOf<VideoQualityOption>()
                    if (isLive && !hlsUrl.isNullOrBlank()) {
                        qualityList += VideoQualityOption(
                            label = "Live (HLS)",
                            height = 1081,
                            videoUrl = hlsUrl,
                            audioUrl = null,
                            isMuxed = true,
                            sourceType = StreamSourceType.HLS,
                            mimeType = "application/x-mpegURL"
                        )
                    }

                    val qualityMap = linkedMapOf<Int, VideoQualityOption>()
                    for (i in 0 until formats.length()) {
                        val f = formats.optJSONObject(i) ?: continue
                        val url = DownloaderImpl.enhanceStreamUrl(f.optString("url"), sessionCpn)
                        val height = parseResolutionHeight(f.optString("qualityLabel"))
                        val container = f.optString("container")
                        if (url.isNotBlank() && container.equals("mp4", true) && height in 144..1080) {
                            qualityMap[height] = VideoQualityOption(
                                label = "${height}p",
                                height = height,
                                videoUrl = url,
                                audioUrl = null,
                                isMuxed = true,
                                sourceType = StreamSourceType.PROGRESSIVE
                            )
                        }
                    }

                    if (!bestAudioUrl.isNullOrBlank()) {
                        for (i in 0 until adaptive.length()) {
                            val f = adaptive.optJSONObject(i) ?: continue
                            val type = f.optString("type")
                            val url = DownloaderImpl.enhanceStreamUrl(f.optString("url"), sessionCpn)
                            val height = parseResolutionHeight(f.optString("qualityLabel"))
                            if (type.startsWith("video/", true) && url.isNotBlank() && height in 240..2160) {
                                val prev = qualityMap[height]
                                val rank = codecRank(type, type)
                                val prevRank = if (prev != null) codecRank(prev.codec, prev.mimeType) else -1
                                if (prev == null || (!prev.isMuxed && rank > prevRank)) {
                                    val label = when {
                                        height >= 2160 -> "2160p 4K"
                                        height >= 1440 -> "1440p 2K"
                                        else -> "${height}p"
                                    }
                                    qualityMap[height] = VideoQualityOption(
                                        label = label,
                                        height = height,
                                        videoUrl = url,
                                        audioUrl = bestAudioUrl,
                                        isMuxed = false,
                                        sourceType = StreamSourceType.MERGING,
                                        mimeType = type.substringBefore(";"),
                                        codec = type,
                                        isHardwareSafe = isHardwareSafeVideoCodec(type, type)
                                    )
                                }
                            }
                        }
                    }

                    val allQualities = qualityList + qualityMap.values.sortedByDescending { it.height }
                    val chosen = pickQualityOption(allQualities, preferredQuality, isLive) ?: return@use

                    val captionsArr = json.optJSONArray("captions") ?: JSONArray()
                    val subtitles = mutableListOf<SubtitleTrackOption>()
                    for (i in 0 until captionsArr.length()) {
                        val c = captionsArr.optJSONObject(i) ?: continue
                        val relUrl = c.optString("url")
                        if (relUrl.isBlank()) continue
                        val fullUrl = if (relUrl.startsWith("http")) relUrl else "$baseUrl$relUrl"
                        val (cleanUrl, cleanMime) = normalizeSubtitleToVtt(fullUrl, "text/vtt")
                        subtitles += SubtitleTrackOption(
                            languageCode = c.optString("language_code", "en"),
                            label = c.optString("label", "CC"),
                            url = cleanUrl,
                            mimeType = cleanMime
                        )
                    }

                    val description = json.optString("description", "")
                    val chapters = parseDescriptionChapters(description)
                    val authorAvatar = json.optJSONArray("authorThumbnails")
                        ?.optJSONObject(0)?.optString("url")
                        ?.let { if (it.startsWith("//")) "https:$it" else it }
                        .orEmpty()

                    val relatedArr = json.optJSONArray("recommendedVideos") ?: JSONArray()
                    val relatedVideos = mutableListOf<CachedVideoEntity>()
                    val now = System.currentTimeMillis()
                    for (i in 0 until minOf(relatedArr.length(), 12)) {
                        val r = relatedArr.optJSONObject(i) ?: continue
                        val rId = r.optString("videoId")
                        val rDur = r.optLong("lengthSeconds", 0L)
                        if (rId.length != 11 || rDur in 1L..65L) continue
                        relatedVideos += CachedVideoEntity(
                            videoId = rId,
                            channelUrl = "",
                            channelName = r.optString("author", ""),
                            title = r.optString("title", "Lecture"),
                            thumbnailUrl = "https://i.ytimg.com/vi/$rId/hqdefault.jpg",
                            durationSeconds = rDur.coerceAtLeast(0L),
                            publishedOrder = now - i * 1000L,
                            topicTag = "Related"
                        )
                    }

                    val hostLabel = runCatching { java.net.URI(baseUrl).host }.getOrNull().orEmpty()
                    return@runCatching ExtractedPlaybackStreams(
                        videoId = videoId,
                        title = title,
                        channelName = author,
                        channelUrl = if (authorId.isNotBlank()) "https://www.youtube.com/channel/$authorId" else "",
                        channelAvatarUrl = authorAvatar,
                        channelSubscriberText = json.optString("subCountText", ""),
                        thumbnailUrl = thumbUrl,
                        description = description,
                        uploadDateText = json.optString("publishedText", ""),
                        viewCount = json.optLong("viewCount", -1L),
                        likeCount = json.optLong("likeCount", -1L),
                        isLive = isLive,
                        durationSeconds = duration,
                        videoUrl = chosen.videoUrl,
                        audioUrl = chosen.audioUrl,
                        audioOnlyUrl = bestAudioUrl ?: chosen.videoUrl,
                        dashMpdUrl = dashUrl,
                        hlsUrl = hlsUrl,
                        isMuxed = chosen.isMuxed,
                        sourceType = chosen.sourceType,
                        activeBackendLabel = if (hostLabel.isNotBlank()) "Invidious ($hostLabel)" else "Invidious Proxy",
                        selectedQualityLabel = chosen.label,
                        qualityOptions = allQualities,
                        audioTrackOptions = audioOptions.take(1),
                        selectedAudioTrackId = audioOptions.firstOrNull()?.id ?: "default",
                        subtitleTracks = subtitles.distinctBy { it.languageCode },
                        chapters = chapters,
                        relatedVideos = relatedVideos
                    )
                }
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw lastError ?: IllegalStateException("Invidious proxy instances unavailable")
    }

    internal fun pickQualityOption(
        options: List<VideoQualityOption>,
        preferredQuality: VideoQualityPref,
        isLive: Boolean
    ): VideoQualityOption? {
        if (options.isEmpty()) return null
        if (isLive || preferredQuality.preferAdaptiveManifest) {
            options.firstOrNull { it.sourceType == StreamSourceType.HLS || it.sourceType == StreamSourceType.DASH }
                ?.let { return it }
        }
        val directOptions = options.filter {
            it.sourceType == StreamSourceType.MERGING || it.sourceType == StreamSourceType.PROGRESSIVE
        }
        if (preferredQuality == VideoQualityPref.AUTO) {
            // Prefer hardware-safe H.264/muxed streams first (720p/1080p), then Adaptive HLS, then remaining options
            directOptions.firstOrNull { it.isHardwareSafe && it.height <= preferredQuality.maxHeight && it.fps <= 30 }
                ?.let { return it }
            directOptions.firstOrNull { it.isHardwareSafe && it.height <= preferredQuality.maxHeight }
                ?.let { return it }
            options.firstOrNull { it.sourceType == StreamSourceType.HLS || it.sourceType == StreamSourceType.DASH }
                ?.let { return it }
        }
        if (directOptions.isNotEmpty()) {
            return directOptions.firstOrNull { it.isHardwareSafe && it.height <= preferredQuality.maxHeight && it.fps <= 30 }
                ?: directOptions.firstOrNull { it.height <= preferredQuality.maxHeight && it.fps <= 30 }
                ?: directOptions.firstOrNull { it.height <= preferredQuality.maxHeight }
                ?: directOptions.last()
        }
        return options.firstOrNull()
    }

    internal fun codecRank(codec: String?, mimeType: String?): Int {
        val c = codec.orEmpty().lowercase()
        val m = mimeType.orEmpty().lowercase()
        return when {
            c.startsWith("avc") || c.contains("h264") -> 4
            c.isBlank() && m.contains("mp4") -> 3
            c.startsWith("vp9") || c.startsWith("vp09") || m.contains("webm") -> 2
            c.startsWith("av01") || c.contains("av1") -> 1
            m.contains("mp4") -> 3
            else -> 0
        }
    }

    internal fun isHardwareSafeVideoCodec(codec: String?, mimeType: String?): Boolean {
        val c = codec.orEmpty().lowercase()
        val m = mimeType.orEmpty().lowercase()
        if (c.contains("av01") || c.contains("vp9") || c.contains("vp09")) return false
        if (c.startsWith("avc") || c.contains("h264")) return true
        return m.contains("mp4")
    }

    private fun trendingQueryForTrack(trackId: String): Pair<String, String> {
        return when (trackId) {
            "DSA & C/C++" -> "DSA" to "DSA algorithms C++ full course tutorial"
            "Web Development" -> "Web Dev" to "Web development React JavaScript full course tutorial"
            "Python" -> "Python" to "Python programming full course tutorial"
            "AI/ML" -> "AI/ML" to "Machine learning AI LLM deep learning tutorial"
            "Data Analytics" -> "Data" to "Data analytics SQL Power BI Python tutorial"
            "Android Dev" -> "Android" to "Android Kotlin Jetpack Compose full tutorial"
            "Core CS" -> "Core CS" to "Operating Systems DBMS Computer Networks lecture"
            "System Design" -> "System Design" to "System design distributed systems architecture"
            "DevOps & Cloud" -> "DevOps" to "Docker Kubernetes DevOps AWS full course"
            "Cybersecurity" -> "Security" to "Cybersecurity ethical hacking networking course"
            "UI/UX Design" -> "UI/UX" to "Figma UI UX design full course"
            "Mathematics" -> "Math" to "Calculus linear algebra mathematics lecture"
            "Physics & Chemistry" -> "Science" to "Physics chemistry full lecture course"
            "Competitive & GATE Exams" -> "Exams" to "GATE computer science aptitude preparation lecture"
            "Finance & Startups" -> "Finance" to "Startup school finance economics lecture"
            "Productivity & Deep Work" -> "Study Craft" to "Effective study techniques deep work lecture"
            "Languages & Communication" -> "Languages" to "English communication technical speaking course"
            else -> trackId to "$trackId coding full tutorial"
        }
    }

    private fun normalizeSubtitleToVtt(rawUrl: String, rawMime: String): Pair<String, String> {
        val lowerUrl = rawUrl.lowercase()
        if (lowerUrl.contains("youtube.com/api/timedtext") || lowerUrl.contains("timedtext?")) {
            val normalizedUrl = runCatching {
                val uri = android.net.Uri.parse(rawUrl)
                val builder = uri.buildUpon().clearQuery()
                var wroteFmt = false
                uri.queryParameterNames.forEach { key ->
                    if (key.equals("fmt", ignoreCase = true)) {
                        builder.appendQueryParameter("fmt", "vtt")
                        wroteFmt = true
                    } else {
                        uri.getQueryParameters(key).forEach { value ->
                            builder.appendQueryParameter(key, value)
                        }
                    }
                }
                if (!wroteFmt) {
                    builder.appendQueryParameter("fmt", "vtt")
                }
                builder.build().toString()
            }.getOrDefault(rawUrl)
            return normalizedUrl to "text/vtt"
        }
        val mime = when {
            rawMime.contains("ttml", true) || lowerUrl.contains("fmt=ttml", true) -> "application/ttml+xml"
            rawMime.contains("srt", true) || lowerUrl.endsWith(".srt", true) -> "application/x-subrip"
            else -> "text/vtt"
        }
        return rawUrl to mime
    }

    private fun isDistractionFreeLecture(item: StreamInfoItem): Boolean {
        if (item.infoType != InfoItem.InfoType.STREAM) return false
        if (item.isShortFormContent) return false
        val url = item.url.orEmpty()
        if (url.contains("/shorts/", ignoreCase = true)) return false
        if (item.duration in 1L..65L) return false
        return true
    }

    private fun pickBestImage(images: List<Image>?): String {
        if (images.isNullOrEmpty()) return ""
        return images.maxWithOrNull(
            compareBy<Image> {
                when (it.estimatedResolutionLevel) {
                    Image.ResolutionLevel.HIGH -> 3
                    Image.ResolutionLevel.MEDIUM -> 2
                    Image.ResolutionLevel.LOW -> 1
                    else -> 0
                }
            }.thenBy { it.width * it.height }
        )?.url.orEmpty()
    }

    /**
     * FluxTube crisp thumbnail selector: falls back to hqdefault.jpg when extractor returns tiny <480px thumbnails.
     */
    private fun pickBestVideoThumbnail(images: List<Image>?, videoId: String): String {
        val best = images?.maxByOrNull { it.width * it.height }
        if (best != null && (best.width >= 480 || best.estimatedResolutionLevel == Image.ResolutionLevel.HIGH)) {
            return best.url
        }
        return if (videoId.length == 11) {
            "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        } else {
            best?.url.orEmpty()
        }
    }

    private fun serializeNewPipePage(page: Page?): String? {
        if (page == null) return null
        val url = page.url.orEmpty()
        val id = page.id.orEmpty()
        val ids = page.ids ?: emptyList()
        val body = page.body
        if (url.isBlank() && id.isBlank() && ids.isEmpty() && (body == null || body.isEmpty())) {
            return null
        }
        return runCatching {
            val json = JSONObject().apply {
                put("url", url)
                put("id", id)
                put("ids", JSONArray(ids))
                if (body != null && body.isNotEmpty()) {
                    put("bodyB64", Base64.encodeToString(body, Base64.NO_WRAP))
                }
            }
            json.toString()
        }.getOrNull()
    }

    private fun deserializeNewPipePage(token: String): Page? {
        return runCatching {
            val json = JSONObject(token)
            val url = json.optString("url").takeIf { it.isNotBlank() }
            val id = json.optString("id").takeIf { it.isNotBlank() }
            val idsArr = json.optJSONArray("ids")
            val ids = if (idsArr != null && idsArr.length() > 0) {
                buildList<String> {
                    for (i in 0 until idsArr.length()) add(idsArr.optString(i))
                }
            } else null
            val bodyB64 = json.optString("bodyB64")
            val body = if (bodyB64.isNotBlank()) Base64.decode(bodyB64, Base64.NO_WRAP) else null
            Page(url, id, ids, null, body)
        }.getOrNull()
    }

    private fun parseResolutionHeight(res: String?): Int {
        if (res.isNullOrBlank()) return 0
        return res.substringBefore("p", res).filter { it.isDigit() }.toIntOrNull() ?: 0
    }

    private fun normalizeChannelUrl(raw: String): String {
        val trimmed = raw.trim().removeSuffix("/")
        return when {
            trimmed.startsWith("http") -> trimmed
            trimmed.startsWith("UC") -> "https://www.youtube.com/channel/$trimmed"
            trimmed.startsWith("@") -> "https://www.youtube.com/$trimmed"
            else -> "https://www.youtube.com/@$trimmed"
        }
    }

    private fun extractChannelIdentifier(channelUrl: String): String {
        val clean = channelUrl.trim().removeSuffix("/")
        return when {
            clean.contains("/channel/") -> clean.substringAfter("/channel/").substringBefore("/")
            clean.contains("/@") -> "@" + clean.substringAfter("/@").substringBefore("/")
            clean.contains("/c/") -> clean.substringAfter("/c/").substringBefore("/")
            else -> clean.substringAfterLast("/")
        }
    }

    private fun extractPlaylistId(playlistUrl: String): String {
        if (playlistUrl.contains("list=")) {
            return playlistUrl.substringAfter("list=").substringBefore("&")
        }
        return playlistUrl.trim().substringAfterLast("/")
    }

    private fun formatSubscribers(count: Long): String {
        return when {
            count <= 0L -> ""
            count >= 1_000_000 -> String.format(Locale.US, "%.1fM subscribers", count / 1_000_000.0)
            count >= 1_000 -> String.format(Locale.US, "%.0fK subscribers", count / 1_000.0)
            else -> "$count subscribers"
        }
    }

    suspend fun fetchTranscriptCues(subtitleUrl: String): Result<List<TranscriptCue>> = withContext(Dispatchers.IO) {
        val normalized = subtitleUrl.trim()
        if (normalized.isBlank()) return@withContext Result.success(emptyList())
        transcriptCache[normalized]?.let { cached ->
            return@withContext Result.success(cached)
        }
        runCatching {
            val http = DownloaderImpl.getFallbackHttpClient()
            val req = okhttp3.Request.Builder()
                .url(normalized)
                .header("User-Agent", DownloaderImpl.USER_AGENT)
                .apply {
                    val cookies = DownloaderImpl.getYouTubeWebViewCookies(normalized)
                    if (!cookies.isNullOrBlank()) {
                        header("Cookie", cookies)
                    }
                }
                .build()
            val raw = http.newCall(req).execute().use { resp ->
                require(resp.isSuccessful) { "Transcript unavailable (HTTP ${resp.code})" }
                resp.body?.string().orEmpty()
            }
            val cues = parseWebVttTranscript(raw)
            if (cues.isNotEmpty()) {
                transcriptCache[normalized] = cues
            }
            cues
        }
    }

    companion object {
        val DEFAULT_PIPED_INSTANCES = listOf(
            "https://api.piped.private.coffee",
            "https://pipedapi.adminforge.de",
            "https://pipedapi.kavin.rocks",
            "https://pipedapi.drgns.space"
        )

        val DEFAULT_INVIDIOUS_INSTANCES = listOf(
            "https://invidious.f5.si",
            "https://inv.nadeko.net",
            "https://yewtu.be",
            "https://invidious.nerdvpn.de",
            "https://invidious.privacyredirect.com"
        )

        private val CHAPTER_LINE_REGEX =
            Regex("""^\s*(?:[-•*\[\]()]\s*)?(?:(\d{1,2}):)?(\d{1,2}):(\d{2})\s*[\])\s-–—:|]*\s*(.+?)\s*$""")

        private val URL_FINDER_REGEX =
            Regex("""https?://[^\s<>"]+""")

        fun formatCompactCount(count: Long, suffix: String = ""): String {
            if (count < 0L) return ""
            val num = when {
                count >= 1_000_000_000L -> String.format(Locale.US, "%.1fB", count / 1_000_000_000.0)
                count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
                count >= 1_000L -> String.format(Locale.US, "%.1fK", count / 1_000.0)
                else -> count.toString()
            }
            return if (suffix.isBlank()) num else "$num $suffix"
        }

        private val VTT_TIMING_REGEX = Regex(
            """^\s*(?:(\d{1,2}):)?(\d{1,2}):(\d{2})[.,](\d{3})\s*-->\s*(?:(\d{1,2}):)?(\d{1,2}):(\d{2})[.,](\d{3})"""
        )
        private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
        private val WHITESPACE_COLLAPSE_REGEX = Regex("""\s+""")

        fun parseWebVttTranscript(rawText: String): List<TranscriptCue> {
            if (rawText.isBlank()) return emptyList()
            val normalized = rawText.replace("\r\n", "\n").replace('\r', '\n')
            val lines = normalized.split('\n')
            val parsed = mutableListOf<TranscriptCue>()
            var idx = 0
            while (idx < lines.size) {
                val line = lines[idx].trim()
                val match = VTT_TIMING_REGEX.find(line)
                if (match == null) {
                    idx++
                    continue
                }
                val startSec = (match.groupValues[1].toLongOrNull() ?: 0L) * 3600L +
                    (match.groupValues[2].toLongOrNull() ?: 0L) * 60L +
                    (match.groupValues[3].toLongOrNull() ?: 0L)
                val endSec = (match.groupValues[5].toLongOrNull() ?: 0L) * 3600L +
                    (match.groupValues[6].toLongOrNull() ?: 0L) * 60L +
                    (match.groupValues[7].toLongOrNull() ?: 0L)

                idx++
                val textLines = mutableListOf<String>()
                while (idx < lines.size && lines[idx].isNotBlank()) {
                    val cleaned = lines[idx]
                        .replace(HTML_TAG_REGEX, "")
                        .replace("&amp;", "&")
                        .replace("&lt;", "<")
                        .replace("&gt;", ">")
                        .replace("&#39;", "'")
                        .replace("&quot;", "\"")
                        .replace("&nbsp;", " ")
                        .trim()
                    if (cleaned.isNotBlank()) {
                        textLines += cleaned
                    }
                    idx++
                }
                val joined = textLines.joinToString(" ")
                    .replace(WHITESPACE_COLLAPSE_REGEX, " ")
                    .trim()
                if (joined.isNotBlank()) {
                    val prevText = parsed.lastOrNull()?.text
                    if (!joined.equals(prevText, ignoreCase = true)) {
                        parsed += TranscriptCue(
                            index = parsed.size,
                            startSeconds = startSec.coerceAtLeast(0L),
                            endSeconds = maxOf(startSec, endSec),
                            text = joined
                        )
                    }
                }
            }
            return parsed
        }

        fun applySearchFiltersAndSort(
            results: List<YouTubeSearchResult>,
            durationFilter: SearchDurationFilter,
            uploadDateFilter: SearchUploadDateFilter,
            sortOrder: SearchSortOrder
        ): List<YouTubeSearchResult> {
            val filtered = results.filter { item ->
                if (item !is YouTubeSearchResult.VideoResult) return@filter true
                val matchesDuration = when (durationFilter) {
                    SearchDurationFilter.ANY -> true
                    SearchDurationFilter.SHORT_UNDER_15M -> item.durationSeconds in 1L..899L
                    SearchDurationFilter.MEDIUM_15_TO_45M -> item.durationSeconds in 900L..2700L
                    SearchDurationFilter.LONG_OVER_45M -> item.durationSeconds > 2700L
                }
                val ageDays = estimateUploadAgeDays(item.uploadDateText)
                val matchesDate = when (uploadDateFilter) {
                    SearchUploadDateFilter.ANY -> true
                    SearchUploadDateFilter.TODAY -> ageDays == null || ageDays <= 1
                    SearchUploadDateFilter.THIS_WEEK -> ageDays == null || ageDays <= 7
                    SearchUploadDateFilter.THIS_MONTH -> ageDays == null || ageDays <= 31
                    SearchUploadDateFilter.THIS_YEAR -> ageDays == null || ageDays <= 366
                }
                matchesDuration && matchesDate
            }

            return when (sortOrder) {
                SearchSortOrder.RELEVANCE -> filtered
                SearchSortOrder.UPLOAD_DATE -> {
                    val videos = filtered.filterIsInstance<YouTubeSearchResult.VideoResult>()
                        .sortedBy { estimateUploadAgeDays(it.uploadDateText) ?: Int.MAX_VALUE }
                    val others = filtered.filter { it !is YouTubeSearchResult.VideoResult }
                    videos + others
                }
                SearchSortOrder.VIEW_COUNT -> {
                    val videos = filtered.filterIsInstance<YouTubeSearchResult.VideoResult>()
                        .sortedByDescending { parseCompactViewCount(it.viewCountText) }
                    val others = filtered.filter { it !is YouTubeSearchResult.VideoResult }
                    videos + others
                }
            }
        }

        private fun estimateUploadAgeDays(uploadText: String): Int? {
            if (uploadText.isBlank()) return null
            val lower = uploadText.lowercase()
            if ("streamed" in lower && "live" in lower) return 0
            if ("just now" in lower || "today" in lower || "second" in lower || "minute" in lower || "hour" in lower) {
                return 0
            }
            val n = Regex("""(\d+)""").find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: return null
            return when {
                "day" in lower -> n
                "week" in lower -> n * 7
                "month" in lower -> n * 31
                "year" in lower -> n * 366
                else -> null
            }
        }

        private fun parseCompactViewCount(viewCountText: String): Long {
            val m = Regex("""([\d.]+)\s*([kmb])?""", RegexOption.IGNORE_CASE).find(viewCountText.replace(",", ""))
                ?: return -1L
            val num = m.groupValues[1].toDoubleOrNull() ?: return -1L
            return when (m.groupValues[2].lowercase()) {
                "b" -> (num * 1_000_000_000.0).toLong()
                "m" -> (num * 1_000_000.0).toLong()
                "k" -> (num * 1_000.0).toLong()
                else -> num.toLong()
            }
        }

        fun parseDescriptionChapters(description: String): List<VideoChapter> {
            if (description.isBlank()) return emptyList()
            val chapters = mutableListOf<VideoChapter>()
            description.lineSequence().forEach { line ->
                val match = CHAPTER_LINE_REGEX.find(line) ?: return@forEach
                val hours = match.groupValues[1].toLongOrNull() ?: 0L
                val minutes = match.groupValues[2].toLongOrNull() ?: 0L
                val seconds = match.groupValues[3].toLongOrNull() ?: 0L
                val title = match.groupValues[4].trim()
                if (minutes < 60 && seconds < 60 && title.length in 2..95) {
                    chapters += VideoChapter(
                        title = title,
                        startSeconds = hours * 3600L + minutes * 60L + seconds
                    )
                }
            }
            val uniqueSorted = chapters.distinctBy { it.startSeconds }.sortedBy { it.startSeconds }
            return if (uniqueSorted.size >= 2) uniqueSorted else emptyList()
        }

        fun extractVideoId(url: String?): String {
            if (url.isNullOrBlank()) return ""
            val trimmed = url.trim()
            if (trimmed.length == 11 && trimmed.all { it.isLetterOrDigit() || it == '-' || it == '_' }) {
                return trimmed
            }
            return try {
                val uri = java.net.URI(trimmed)
                val query = uri.query.orEmpty()
                val vParam = query.split("&")
                    .firstOrNull { it.startsWith("v=") }
                    ?.substringAfter("v=")
                    ?.takeIf { it.length == 11 }
                if (!vParam.isNullOrBlank()) return vParam

                val pathSegments = uri.path.orEmpty().trim('/').split('/')
                val candidate = when {
                    pathSegments.size >= 2 && pathSegments[0] in setOf("shorts", "embed", "v", "live") ->
                        pathSegments[1]
                    else -> pathSegments.lastOrNull()
                }
                candidate?.take(11)?.takeIf {
                    it.length == 11 && it.all { ch -> ch.isLetterOrDigit() || ch == '-' || ch == '_' }
                } ?: ""
            } catch (_: Exception) {
                ""
            }
        }

        /**
         * Parses shared text, YouTube URLs (watch, youtu.be, live, shorts, playlist, @channel), or 11-char IDs.
         */
        fun parseYouTubeDeepLink(rawInput: String?): YouTubeDeepLinkTarget? {
            if (rawInput.isNullOrBlank()) return null
            val trimmed = rawInput.trim()
            if (trimmed.length == 11 && trimmed.all { it.isLetterOrDigit() || it == '-' || it == '_' }) {
                return YouTubeDeepLinkTarget.Video(trimmed)
            }
            val urlStr = URL_FINDER_REGEX.find(trimmed)?.value ?: trimmed
            if (!urlStr.startsWith("http", ignoreCase = true)) return null

            return runCatching {
                val uri = java.net.URI(urlStr)
                val host = uri.host.orEmpty().lowercase()
                if (!host.contains("youtube.com") && !host.contains("youtu.be")) return null

                val query = uri.query.orEmpty()
                val params = query.split("&")
                    .mapNotNull { part ->
                        val kv = part.split("=", limit = 2)
                        if (kv.size == 2) kv[0] to kv[1] else null
                    }
                    .toMap()

                val seekSec = parseTimeParamSeconds(params["t"] ?: params["start"])
                val videoId = extractVideoId(urlStr)
                if (videoId.isNotBlank()) {
                    return YouTubeDeepLinkTarget.Video(videoId = videoId, seekSeconds = seekSec)
                }

                val listId = params["list"]
                if (!listId.isNullOrBlank()) {
                    return YouTubeDeepLinkTarget.Playlist("https://www.youtube.com/playlist?list=$listId")
                }

                val path = uri.path.orEmpty().trim('/')
                if (path.startsWith("@") || path.startsWith("channel/") || path.startsWith("c/") || path.startsWith("user/")) {
                    val cleanChannelUrl = "https://www.youtube.com/$path"
                    val hint = path.substringAfterLast("/").removePrefix("@").ifBlank { "Creator" }
                    return YouTubeDeepLinkTarget.Channel(cleanChannelUrl, hint)
                }
                null
            }.getOrNull()
        }

        private fun parseTimeParamSeconds(raw: String?): Long {
            if (raw.isNullOrBlank()) return 0L
            raw.filter { it.isDigit() }.toLongOrNull()?.let { if (raw.all { c -> c.isDigit() || c == 's' }) return it }
            var total = 0L
            Regex("""(\d+)([hms])""").findAll(raw.lowercase()).forEach { m ->
                val v = m.groupValues[1].toLongOrNull() ?: 0L
                when (m.groupValues[2]) {
                    "h" -> total += v * 3600L
                    "m" -> total += v * 60L
                    "s" -> total += v
                }
            }
            return total
        }
    }
}
