package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.data.local.entity.WhitelistedChannelEntity
import com.example.ui.components.CreatorInitialAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StudioPill
import com.example.ui.components.StudioSectionLabel
import com.example.ui.components.formatDurationSeconds
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBottomDockPadding
import com.example.ui.theme.MediaHudBackdrop
import com.example.viewmodel.ChannelsViewModel

@Composable
fun ChannelsScreen(
    viewModel: ChannelsViewModel,
    onOpenVideo: (videoId: String, seekSeconds: Long) -> Unit,
    onOpenChannel: (channelUrl: String, name: String, avatarUrl: String, topicTag: String) -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bottomDockPadding = LocalBottomDockPadding.current.coerceAtLeast(24.dp)
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val channelCols = when {
        screenWidthDp >= 840 -> 4
        screenWidthDp >= 600 -> 3
        else -> 2
    }
    val videoCols = if (screenWidthDp >= 600) 2 else 1
    val channelRows = remember(state.filteredChannels, channelCols) {
        state.filteredChannels.chunked(channelCols)
    }
    val videoRows = remember(state.recentVideos, videoCols) {
        if (videoCols > 1) state.recentVideos.chunked(videoCols) else emptyList()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = bottomDockPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Topic Filters + Find Channel + Sync Row
        item(key = "channels_filter_row", contentType = "filters") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item(key = "find_channels_chip") {
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .testTag("channels_add_button")
                            .clickable(onClick = onOpenSearch),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Find channels",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Find Channels",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }

                items(state.topicTags, key = { "ch_topic_$it" }) { tag ->
                    StudioPill(
                        label = tag,
                        selected = state.selectedTopic == tag,
                        onClick = { viewModel.selectTopic(tag) }
                    )
                }

                item(key = "sync_channels_chip") {
                    Surface(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("channels_sync_button")
                            .clickable(enabled = !state.isSyncing) { viewModel.refreshChannels() },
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
                                    contentDescription = "Refresh channels",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.channels.isEmpty()) {
            item(key = "channels_empty") {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Outlined.Subscriptions,
                        title = "No Followed Channels Yet",
                        subtitle = "Tap Find Channels to discover educators and add their lectures to your study stream.",
                        actionLabel = "Search Channels",
                        onAction = onOpenSearch
                    )
                }
            }
        } else {
            // Followed Creators 2-Column Grid (FluxTube Subscriptions Style)
            item(key = "creators_section_label") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StudioSectionLabel("Followed Educators (${state.filteredChannels.size})")
                    if (state.selectedChannelUrl != null) {
                        Text(
                            text = "Show all uploads",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { viewModel.selectTopic(state.selectedTopic) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            items(channelRows, key = { pair -> "creator_row_${pair.first().channelUrl}" }) { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { channel ->
                        val isFiltered = state.selectedChannelUrl == channel.channelUrl
                        ChannelGridCard(
                            channel = channel,
                            selected = isFiltered,
                            onFilterUploads = { viewModel.toggleChannelFilter(channel.channelUrl) },
                            onOpenChannelPage = {
                                onOpenChannel(
                                    channel.channelUrl,
                                    channel.name,
                                    channel.avatarUrl,
                                    channel.topicTag
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(channelCols - pair.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            // Recent Uploads Feed
            item(key = "recent_uploads_label") {
                val activeCreatorName = state.filteredChannels
                    .firstOrNull { it.channelUrl == state.selectedChannelUrl }
                    ?.name
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
                    StudioSectionLabel(
                        if (activeCreatorName != null) {
                            "Uploads · $activeCreatorName"
                        } else {
                            "Recent Channel Uploads"
                        }
                    )
                }
            }

            if (state.recentVideos.isEmpty()) {
                item(key = "no_recent_videos") {
                    Text(
                        text = "Tap the refresh button above to pull the latest lectures from these channels.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else if (videoCols == 1) {
                items(
                    items = state.recentVideos,
                    key = { "ch_vid_${it.videoId}" },
                    contentType = { "channel_video_row" }
                ) { video ->
                    CompactChannelVideoRow(
                        video = video,
                        onOpen = {
                            onOpenVideo(video.videoId, (video.lastWatchedPositionMs / 1000L).coerceAtLeast(0L))
                        },
                        onToggleQueue = { viewModel.toggleVideoQueued(video) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
                items(
                    items = videoRows,
                    key = { pair -> "ch_vid_row_${pair.first().videoId}" },
                    contentType = { "channel_video_row" }
                ) { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { video ->
                            CompactChannelVideoRow(
                                video = video,
                                onOpen = {
                                    onOpenVideo(video.videoId, (video.lastWatchedPositionMs / 1000L).coerceAtLeast(0L))
                                },
                                onToggleQueue = { viewModel.toggleVideoQueued(video) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(videoCols - pair.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelGridCard(
    channel: WhitelistedChannelEntity,
    selected: Boolean,
    onFilterUploads: () -> Unit,
    onOpenChannelPage: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onOpenChannelPage),
        shape = MaterialTheme.shapes.large,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CreatorInitialAvatar(
                    name = channel.name,
                    avatarUrl = channel.avatarUrl,
                    size = 40.dp
                )
                Surface(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onFilterUploads),
                    shape = CircleShape,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    }
                ) {
                    Text(
                        text = if (selected) "Filtered" else "Filter",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = channel.topicTag,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactChannelVideoRow(
    video: CachedVideoEntity,
    onOpen: () -> Unit,
    onToggleQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onOpen),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(126.dp)
                    .aspectRatio(16f / 9f)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                if (video.durationSeconds > 0L) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(5.dp),
                        shape = MaterialTheme.shapes.extraSmall,
                        color = MediaHudBackdrop
                    ) {
                        Text(
                            text = formatDurationSeconds(video.durationSeconds),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(video.channelName)
                        if (video.uploadDateText.isNotBlank()) {
                            append(" · ")
                            append(video.uploadDateText)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onToggleQueue,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (video.isQueued) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (video.isQueued) "Remove from library queue" else "Save to watch later",
                    tint = if (video.isQueued) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
