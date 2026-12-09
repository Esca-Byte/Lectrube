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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.NorthWest
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.extractor.SearchFilterType
import com.example.data.extractor.YouTubeDeepLinkTarget
import com.example.data.extractor.YouTubeSearchResult
import com.example.domain.CuratedChannel
import com.example.domain.StudyTracksCatalog
import com.example.ui.components.CreatorInitialAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StudioPill
import com.example.ui.components.StudioSectionLabel
import com.example.ui.components.WrapChipRow
import com.example.ui.components.formatDurationSeconds
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.SearchViewModel

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onBack: () -> Unit,
    onOpenVideo: (videoId: String) -> Unit,
    onOpenChannel: (channelUrl: String, name: String, avatarUrl: String, topicTag: String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            // Pill Search Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("search_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to feed",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (state.query.isEmpty()) {
                                Text(
                                    text = "Search lectures, creators, or paste YouTube URL...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = state.query,
                                onValueChange = { viewModel.updateQuery(it) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        keyboard?.hide()
                                        viewModel.submitSearch()
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("youtube_search_input")
                            )
                        }
                        if (state.query.isNotEmpty()) {
                            IconButton(
                                onClick = { viewModel.updateQuery("") },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                if (state.query.isNotBlank()) {
                    Surface(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("youtube_search_submit")
                            .clickable {
                                keyboard?.hide()
                                viewModel.submitSearch()
                            },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.onBackground
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (state.isSearching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.background
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = "Run search",
                                    tint = MaterialTheme.colorScheme.background,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Filter Pills (All / Videos / Channels / Playlists)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(SearchFilterType.entries) { filter ->
                    StudioPill(
                        label = filter.label,
                        selected = state.filterType == filter,
                        onClick = { viewModel.selectFilter(filter) },
                        modifier = Modifier.testTag("search_filter_${filter.name}")
                    )
                }
            }

            // Instant Direct YouTube URL / Video ID Banner
            state.detectedDeepLink?.let { deepLink ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .clip(MaterialTheme.shapes.large)
                        .clickable {
                            keyboard?.hide()
                            when (deepLink) {
                                is YouTubeDeepLinkTarget.Video -> onOpenVideo(deepLink.videoId)
                                is YouTubeDeepLinkTarget.Channel -> onOpenChannel(deepLink.channelUrl, deepLink.nameHint, "", "General")
                                is YouTubeDeepLinkTarget.Playlist -> viewModel.submitSearch()
                            }
                        },
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = when (deepLink) {
                                is YouTubeDeepLinkTarget.Video -> "Open YouTube video directly (${deepLink.videoId})"
                                is YouTubeDeepLinkTarget.Channel -> "Open YouTube channel (${deepLink.nameHint})"
                                is YouTubeDeepLinkTarget.Playlist -> "Search YouTube playlist"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Open",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Quiet Status Toast Banner
            AnimatedVisibility(visible = state.statusBanner != null) {
                state.statusBanner?.let { banner ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = banner,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.dismissBanner() },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Dismiss",
                                    modifier = Modifier.size(15.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live YouTube Autocomplete Suggestions (FluxTube style)
                if (state.suggestions.isNotEmpty() && !state.isSearching) {
                    item(key = "live_suggestions_box") {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                state.suggestions.forEach { suggestion ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                keyboard?.hide()
                                                viewModel.submitSearch(suggestion, state.filterType)
                                            }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Search,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Text(
                                            text = suggestion,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { viewModel.updateQuery(suggestion) },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.NorthWest,
                                                contentDescription = "Fill query",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.isSearching) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(strokeWidth = 2.5.dp)
                                Text(
                                    text = "Searching distraction-free lectures & creators...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else if (state.hasSearched) {
                    if (state.errorMessage != null && state.results.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Outlined.SearchOff,
                                title = "Nothing matched",
                                subtitle = state.errorMessage ?: "Try another creator name or tutorial topic."
                            )
                        }
                    } else {
                        items(state.results) { item ->
                            when (item) {
                                is YouTubeSearchResult.VideoResult -> {
                                    SearchVideoRow(
                                        video = item,
                                        isQueued = item.videoId in state.queuedVideoIds,
                                        onPlay = {
                                            viewModel.prepareVideoForPlayback(item) { videoId ->
                                                onOpenVideo(videoId)
                                            }
                                        },
                                        onToggleQueue = {
                                            viewModel.toggleQueueVideo(
                                                video = item,
                                                currentlyQueued = item.videoId in state.queuedVideoIds
                                            )
                                        },
                                        onOpenChannel = {
                                            if (item.channelUrl.isNotBlank()) {
                                                val tag = StudyTracksCatalog.inferTopicTag(
                                                    "${item.channelName} ${item.title}",
                                                    "General"
                                                )
                                                onOpenChannel(item.channelUrl, item.channelName, "", tag)
                                            }
                                        }
                                    )
                                }
                                is YouTubeSearchResult.ChannelResult -> {
                                    val isAdded = item.channelUrl in state.whitelistedChannelUrls
                                    SearchChannelCard(
                                        channel = item,
                                        isWhitelisted = isAdded,
                                        onOpenChannel = {
                                            val tag = StudyTracksCatalog.inferTopicTag(
                                                "${item.name} ${item.description}",
                                                "General"
                                            )
                                            onOpenChannel(item.channelUrl, item.name, item.avatarUrl, tag)
                                        },
                                        onToggleWhitelist = {
                                            viewModel.toggleChannelWhitelist(item, isAdded)
                                        }
                                    )
                                }
                                is YouTubeSearchResult.PlaylistResult -> {
                                    val isSaved = item.playlistUrl in state.savedPlaylistUrls
                                    SearchPlaylistRow(
                                        playlist = item,
                                        isSaved = isSaved,
                                        onSave = { viewModel.savePlaylist(item) }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Recent Search History (FluxTube style)
                    if (state.searchHistory.isNotEmpty()) {
                        item(key = "recent_search_history") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StudioSectionLabel("Recent Searches")
                                    TextButton(
                                        onClick = { viewModel.clearHistory() },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                    ) {
                                        Text("Clear", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                WrapChipRow(horizontalSpacing = 8.dp, verticalSpacing = 8.dp) {
                                    state.searchHistory.take(8).forEach { entry ->
                                        Surface(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable {
                                                    keyboard?.hide()
                                                    viewModel.submitSearch(entry, state.filterType)
                                                },
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.History,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = entry,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = "Remove $entry",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clip(CircleShape)
                                                        .clickable { viewModel.removeHistoryItem(entry) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Quick Direct Search Prompts
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            StudioSectionLabel("Try Direct Search")
                            WrapChipRow(horizontalSpacing = 8.dp, verticalSpacing = 8.dp) {
                                listOf(
                                    "CodeWithHarry Python",
                                    "Striver DSA",
                                    "Fireship",
                                    "CS50 Lecture",
                                    "System Design",
                                    "Jetpack Compose"
                                ).forEach { prompt ->
                                    StudioPill(
                                        label = prompt,
                                        selected = false,
                                        onClick = {
                                            keyboard?.hide()
                                            viewModel.submitSearch(prompt, SearchFilterType.ALL)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Popular Curated Creators Directory
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Popular Creators",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Tap any creator to browse their full lecture library, or add them directly to your feed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val fields = listOf(
                                    "Your Tracks", "All Fields", "DSA", "Web Dev", "Python", "AI/ML",
                                    "Data", "Android", "Core CS", "System Design", "DevOps", "Security", "UI/UX"
                                )
                                items(fields) { field ->
                                    StudioPill(
                                        label = field,
                                        selected = state.popularFieldFilter == field,
                                        onClick = { viewModel.setPopularFieldFilter(field) },
                                        modifier = Modifier.testTag("popular_field_$field")
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("All", "English", "Hindi-English").forEach { lang ->
                                    StudioPill(
                                        label = lang,
                                        selected = state.popularLanguageFilter == lang,
                                        onClick = { viewModel.setPopularLanguageFilter(lang) }
                                    )
                                }
                            }
                        }
                    }

                    items(state.popularChannels, key = { it.channelUrl }) { curated ->
                        val isAdded = curated.channelUrl in state.whitelistedChannelUrls
                        CuratedCreatorRow(
                            channel = curated,
                            isWhitelisted = isAdded,
                            onOpenChannel = {
                                onOpenChannel(curated.channelUrl, curated.name, "", curated.topicTag)
                            },
                            onToggleWhitelist = {
                                viewModel.toggleCuratedChannel(curated, isAdded)
                            }
                        )
                    }

                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }
}

@Composable
private fun SearchVideoRow(
    video: YouTubeSearchResult.VideoResult,
    isQueued: Boolean,
    onPlay: () -> Unit,
    onToggleQueue: () -> Unit,
    onOpenChannel: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("search_video_${video.videoId}")
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onPlay),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .width(134.dp)
                    .aspectRatio(16f / 9f)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                if (video.thumbnailUrl.isNotBlank()) {
                    AsyncImage(
                        model = video.thumbnailUrl,
                        contentDescription = video.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                if (video.durationSeconds > 0L || video.isLive) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(5.dp),
                        shape = MaterialTheme.shapes.extraSmall,
                        color = if (video.isLive) Color(0xFFD32F2F) else Color(0xCC121110)
                    ) {
                        Text(
                            text = formatDurationSeconds(video.durationSeconds, isLive = video.isLive),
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
                    text = video.channelName,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(onClick = onOpenChannel)
                )
                val meta = listOfNotNull(
                    video.viewCountText.takeIf { it.isNotBlank() },
                    video.uploadDateText.takeIf { it.isNotBlank() }
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            IconButton(
                onClick = onToggleQueue,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (isQueued) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (isQueued) "Remove from queue" else "Add to queue",
                    tint = if (isQueued) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun SearchChannelCard(
    channel: YouTubeSearchResult.ChannelResult,
    isWhitelisted: Boolean,
    onOpenChannel: () -> Unit,
    onToggleWhitelist: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("search_channel_${channel.name}")
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onOpenChannel),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CreatorInitialAvatar(
                name = channel.name,
                avatarUrl = channel.avatarUrl,
                size = 48.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (channel.isVerified) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = "Verified",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Text(
                    text = buildString {
                        append("Channel")
                        if (channel.subscriberCount > 0) {
                            append(" · ")
                            append(
                                if (channel.subscriberCount >= 1_000_000) {
                                    String.format("%.1fM subs", channel.subscriberCount / 1_000_000.0)
                                } else {
                                    "${channel.subscriberCount / 1000}K subs"
                                }
                            )
                        }
                        append(" · Tap to view videos")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            WhitelistActionPill(
                isWhitelisted = isWhitelisted,
                onClick = onToggleWhitelist
            )
        }
    }
}

@Composable
private fun SearchPlaylistRow(
    playlist: YouTubeSearchResult.PlaylistResult,
    isSaved: Boolean,
    onSave: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .aspectRatio(16f / 9f)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                if (playlist.thumbnailUrl.isNotBlank()) {
                    AsyncImage(
                        model = playlist.thumbnailUrl,
                        contentDescription = playlist.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = playlist.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${playlist.uploaderName} · ${playlist.streamCount.coerceAtLeast(0)} lectures",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            WhitelistActionPill(
                isWhitelisted = isSaved,
                addedLabel = "Saved",
                addLabel = "Save",
                onClick = { if (!isSaved) onSave() }
            )
        }
    }
}

@Composable
private fun CuratedCreatorRow(
    channel: CuratedChannel,
    isWhitelisted: Boolean,
    onOpenChannel: () -> Unit,
    onToggleWhitelist: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("popular_creator_${channel.name}")
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onOpenChannel),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CreatorInitialAvatar(
                name = channel.name,
                avatarUrl = "",
                size = 44.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${channel.focusSummary} · ${channel.language}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            WhitelistActionPill(
                isWhitelisted = isWhitelisted,
                onClick = onToggleWhitelist
            )
        }
    }
}

@Composable
private fun WhitelistActionPill(
    isWhitelisted: Boolean,
    onClick: () -> Unit,
    addLabel: String = "Add",
    addedLabel: String = "Added"
) {
    Surface(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = if (isWhitelisted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.onBackground
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (isWhitelisted) Icons.Filled.Check else Icons.Filled.Add,
                contentDescription = null,
                tint = if (isWhitelisted) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.background
                },
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (isWhitelisted) addedLabel else addLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (isWhitelisted) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.background
                }
            )
        }
    }
}
