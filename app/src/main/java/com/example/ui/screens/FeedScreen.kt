package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.entity.CachedVideoEntity
import com.example.ui.components.DismissibleStatusBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StudioPill
import com.example.ui.components.formatDurationSeconds
import com.example.ui.components.formatTimestampSeconds
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBottomDockPadding
import com.example.ui.theme.MediaHudBackdrop
import com.example.ui.theme.MediaScrimBottom
import com.example.ui.theme.MediaScrimMid
import com.example.ui.theme.MediaScrimTop
import com.example.viewmodel.FeedLectureItem
import com.example.viewmodel.FeedViewModel

@Composable
fun FeedScreen(
    viewModel: FeedViewModel,
    onOpenVideo: (videoId: String, seekSeconds: Long) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenChannel: (channelUrl: String, name: String, avatarUrl: String, topicTag: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bottomDockPadding = LocalBottomDockPadding.current.coerceAtLeast(24.dp)
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val feedColumns = when {
        screenWidthDp >= 900 -> 3
        screenWidthDp >= 600 -> 2
        else -> 1
    }
    val heroResumeVideo = if (state.selectedChip == "All") state.latestResumeVideo else null
    val heroFeaturedItem = if (heroResumeVideo == null && state.selectedChip == "All") {
        state.verticalFeedItems.firstOrNull()
    } else null
    val hasFeatured = heroFeaturedItem != null
    val remainingFeed = remember(hasFeatured, state.verticalFeedItems) {
        if (hasFeatured) state.verticalFeedItems.drop(1) else state.verticalFeedItems
    }
    val chunkedFeed = remember(remainingFeed, feedColumns) {
        if (feedColumns > 1) remainingFeed.chunked(feedColumns) else emptyList()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = bottomDockPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Category Filter Pills + Compact Refresh Chip
        item(key = "feed_filter_chips", contentType = "chips") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(state.availableChips, key = { it }) { chip ->
                    StudioPill(
                        label = chip,
                        selected = state.selectedChip == chip,
                        leadingIcon = if (chip == "Trending") Icons.AutoMirrored.Filled.TrendingUp else null,
                        onClick = { viewModel.selectTopicChip(chip) },
                        modifier = Modifier.testTag("feed_chip_$chip")
                    )
                }

                item(key = "feed_refresh_chip") {
                    Surface(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("sync_feed_button")
                            .clickable(enabled = !state.isSyncing) { viewModel.refreshFeed() },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (state.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Refresh lectures",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Compact Status Toast
        if (state.syncStatusMessage != null) {
            item(key = "feed_status_toast", contentType = "toast") {
                state.syncStatusMessage?.let { msg ->
                    DismissibleStatusBanner(
                        message = msg,
                        onDismiss = { viewModel.dismissSyncMessage() },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }

        // FluxTube Featured Hero Card (Latest Resumable Lecture or Top Featured Lecture)
        if (heroResumeVideo != null) {
            item(key = "flux_hero_resume_${heroResumeVideo.videoId}", contentType = "hero_card") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    FluxHeroLectureCard(
                        video = heroResumeVideo,
                        badgeLabel = "Continue Watching · ${formatTimestampSeconds(heroResumeVideo.lastWatchedPositionMs / 1000L)}",
                        onPlay = {
                            onOpenVideo(heroResumeVideo.videoId, heroResumeVideo.lastWatchedPositionMs / 1000L)
                        },
                        modifier = Modifier.widthIn(max = 680.dp)
                    )
                }
            }
        } else if (heroFeaturedItem != null) {
            item(key = "flux_hero_featured_${heroFeaturedItem.video.videoId}", contentType = "hero_card") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    FluxHeroLectureCard(
                        video = heroFeaturedItem.video,
                        badgeLabel = if (heroFeaturedItem.isTrendingDiscovery) "Featured · Trending" else "Featured Lecture",
                        onPlay = {
                            viewModel.openLectureItem(heroFeaturedItem) { videoId, seekSec ->
                                onOpenVideo(videoId, seekSec)
                            }
                        },
                        modifier = Modifier.widthIn(max = 680.dp)
                    )
                }
            }
        }

        // Pure Vertical Discovery Feed (Queue & Playlists live in Library)
        if (state.verticalFeedItems.isEmpty()) {
            val loading = state.isSyncing || state.isTrendingLoading
            if (loading) {
                item(key = "loading_feed", contentType = "loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(strokeWidth = 2.5.dp)
                            Text(
                                text = "Fetching full-length lectures (Shorts removed)...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                item(key = "empty_feed", contentType = "empty") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Outlined.VideoLibrary,
                            title = "Your feed is quiet",
                            subtitle = "Tap Refresh to fetch the latest videos, or search for any topic or educator.",
                            actionLabel = "Search & Discover",
                            onAction = onOpenSearch
                        )
                    }
                }
            }
        } else {
            if (feedColumns == 1) {
                items(
                    items = remainingFeed,
                    key = { "${if (it.isTrendingDiscovery) "tr" else "cr"}_${it.video.videoId}" },
                    contentType = { "video_card" }
                ) { item ->
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        LectureVideoCard(
                            video = item.video,
                            isTrendingBadge = item.isTrendingDiscovery,
                            onClick = {
                                viewModel.openLectureItem(item) { videoId, seekSec ->
                                    onOpenVideo(videoId, seekSec)
                                }
                            },
                            onOpenChannel = {
                                if (item.video.channelUrl.isNotBlank()) {
                                    onOpenChannel(
                                        item.video.channelUrl,
                                        item.video.channelName,
                                        "",
                                        item.video.topicTag
                                    )
                                }
                            },
                            onToggleQueue = { viewModel.toggleLectureQueue(item) },
                            onAddToPlan = { viewModel.addToStudyPlan(item.video) }
                        )
                    }
                }
            } else {
                items(
                    items = chunkedFeed,
                    key = { row -> "row_${row.first().video.videoId}" },
                    contentType = { "video_card_row" }
                ) { rowItems ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowItems.forEach { item ->
                            Box(modifier = Modifier.weight(1f)) {
                                LectureVideoCard(
                                    video = item.video,
                                    isTrendingBadge = item.isTrendingDiscovery,
                                    onClick = {
                                        viewModel.openLectureItem(item) { videoId, seekSec ->
                                            onOpenVideo(videoId, seekSec)
                                        }
                                    },
                                    onOpenChannel = {
                                        if (item.video.channelUrl.isNotBlank()) {
                                            onOpenChannel(
                                                item.video.channelUrl,
                                                item.video.channelName,
                                                "",
                                                item.video.topicTag
                                            )
                                        }
                                    },
                                    onToggleQueue = { viewModel.toggleLectureQueue(item) },
                                    onAddToPlan = { viewModel.addToStudyPlan(item.video) }
                                )
                            }
                        }
                        repeat(feedColumns - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LectureVideoCard(
    video: CachedVideoEntity,
    isTrendingBadge: Boolean,
    onClick: () -> Unit,
    onOpenChannel: () -> Unit,
    onToggleQueue: () -> Unit,
    onAddToPlan: () -> Unit = {}
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("video_card_${video.videoId}")
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                if (video.thumbnailUrl.isNotBlank()) {
                    AsyncImage(
                        model = video.thumbnailUrl,
                        contentDescription = video.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }

                // Duration Pill
                if (video.durationSeconds > 0L) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp),
                        shape = MaterialTheme.shapes.extraSmall,
                        color = MediaHudBackdrop
                    ) {
                        Text(
                            text = formatDurationSeconds(video.durationSeconds),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                // Completed or Trending Badge
                if (video.isCompleted) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiary
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Completed",
                                tint = MaterialTheme.colorScheme.onTertiary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Done",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiary
                            )
                        }
                    }
                } else if (isTrendingBadge) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                contentDescription = "Trending",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Trending",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            if (video.lastWatchedPositionMs > 5000L && video.durationSeconds > 0L && !video.isCompleted) {
                val progress = ((video.lastWatchedPositionMs / 1000f) / video.durationSeconds.toFloat())
                    .coerceIn(0.02f, 0.98f)
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            }

            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onAddToPlan,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("plan_add_${video.videoId}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = "Add to Today's Plan",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleQueue,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("queue_toggle_${video.videoId}")
                    ) {
                        Icon(
                            imageVector = if (video.isQueued) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (video.isQueued) "Remove from queue" else "Save to queue",
                            tint = if (video.isQueued) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .clickable(onClick = onOpenChannel),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = video.channelName,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (video.uploadDateText.isNotBlank()) {
                            Text(
                                text = "· ${video.uploadDateText}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = video.topicTag,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.84f),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FluxHeroLectureCard(
    video: CachedVideoEntity,
    badgeLabel: String,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = if (video.durationSeconds > 0L && video.lastWatchedPositionMs > 0L) {
        ((video.lastWatchedPositionMs / 1000f) / video.durationSeconds.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("flux_hero_lecture_card")
            .clip(MaterialTheme.shapes.extraLarge)
            .clickable(onClick = onPlay),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MediaScrimMid,
                                MediaScrimTop.copy(alpha = 0.27f),
                                MediaScrimBottom
                            )
                        )
                    )
            )

            // Top Left Badge + Duration
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                if (video.durationSeconds > 0L) {
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = MediaHudBackdrop
                    ) {
                        Text(
                            text = formatDurationSeconds(video.durationSeconds),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Bottom Overlay Title + Play Pill
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${video.channelName} · ${video.topicTag}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.80f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Play featured lecture",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                if (progress > 0.01f) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.5.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.White.copy(alpha = 0.25f)
                    )
                }
            }
        }
    }
}
