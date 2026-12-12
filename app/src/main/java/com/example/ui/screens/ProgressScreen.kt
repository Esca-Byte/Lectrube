package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAddCheck
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.entity.CachedVideoEntity
import com.example.data.local.entity.DownloadStatus
import com.example.data.local.entity.DownloadedLectureEntity
import com.example.ui.components.DismissibleStatusBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PlaylistLecturesBottomSheet
import com.example.ui.components.StudioPill
import com.example.ui.components.StudioSectionLabel
import com.example.ui.components.WrapChipRow
import com.example.ui.components.formatDurationSeconds
import com.example.ui.components.formatTimestampSeconds
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBottomDockPadding
import com.example.ui.theme.MediaHudBackdrop
import com.example.ui.theme.MediaTrackScrim
import com.example.viewmodel.DailyActivityBar
import com.example.viewmodel.HeatmapDayCell
import com.example.viewmodel.ProgressViewModel
import com.example.viewmodel.SmartCourseProgress
import com.example.viewmodel.TopicMasteryProgress
import java.util.Locale

private enum class LibraryProgressTab(val label: String) {
    LIBRARY("Library"),
    PROGRESS("Progress")
}

@Composable
fun ProgressScreen(
    viewModel: ProgressViewModel,
    onOpenVideo: (videoId: String, seekSeconds: Long) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDateIfNeeded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val bottomDockPadding = LocalBottomDockPadding.current.coerceAtLeast(24.dp)
    var activeTab by rememberSaveable { mutableStateOf(LibraryProgressTab.LIBRARY) }
    var showImportCourseDialog by remember { mutableStateOf(false) }
    var importPlaylistUrlText by remember { mutableStateOf("") }
    var importTopicTag by remember(state.topicTags) {
        mutableStateOf(state.topicTags.firstOrNull() ?: "General")
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomDockPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        // Segmented Switcher: Library | Progress
        item(key = "lib_progress_segmented") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LibraryProgressTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .testTag("library_tab_${tab.name}")
                                .clickable { activeTab = tab },
                            shape = CircleShape,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.Transparent
                            }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Status Banner
        if (state.statusBanner != null) {
            item(key = "library_status_banner") {
                state.statusBanner?.let { banner ->
                    DismissibleStatusBanner(
                        message = banner,
                        onDismiss = { viewModel.dismissBanner() }
                    )
                }
            }
        }

        if (activeTab == LibraryProgressTab.LIBRARY) {
            // Offline Downloads (Native MediaMuxer MP4 / M4A)
            if (state.downloadedLectures.isNotEmpty()) {
                item(key = "library_downloads_header") {
                    StudioSectionLabel("Offline Downloads (${state.downloadedLectures.size})")
                }
                items(
                    items = state.downloadedLectures,
                    key = { "dl_${it.videoId}" }
                ) { dl ->
                    OfflineDownloadRow(
                        download = dl,
                        onOpen = {
                            if (dl.status == DownloadStatus.COMPLETED.name) {
                                onOpenVideo(dl.videoId, 0L)
                            }
                        },
                        onSaveToDevice = { viewModel.exportDownloadToDevice(dl.videoId) },
                        onDelete = { viewModel.deleteOfflineDownload(dl.videoId) }
                    )
                }
            }

            // Watch History / Continue Watching
            item(key = "library_history_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StudioSectionLabel("Watch History & Resume")
                    if (state.watchHistoryVideos.any { it.lastWatchedPositionMs > 0L && !it.isCompleted }) {
                        TextButton(
                            onClick = { viewModel.clearWatchHistory() },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Text("Clear", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            if (state.watchHistoryVideos.isEmpty()) {
                item(key = "library_history_empty") {
                    EmptyStateCard(
                        icon = Icons.Filled.History,
                        title = "No Watch History Yet",
                        subtitle = "Lectures you start watching will appear here with your exact resume timestamp."
                    )
                }
            } else {
                items(
                    items = state.watchHistoryVideos.take(15),
                    key = { "hist_${it.videoId}" }
                ) { video ->
                    LibraryVideoRow(
                        video = video,
                        showProgress = !video.isCompleted,
                        onOpen = {
                            val seek = if (video.isCompleted) 0L else (video.lastWatchedPositionMs / 1000L).coerceAtLeast(0L)
                            onOpenVideo(video.videoId, seek)
                        },
                        onToggleSave = { viewModel.toggleVideoQueued(video) }
                    )
                }
            }

            // Saved / Watch Later Queue
            item(key = "library_saved_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StudioSectionLabel("Saved Watch-Later Queue (${state.savedQueueVideos.size})")
                    if (state.savedQueueVideos.any { it.isCompleted }) {
                        TextButton(
                            onClick = { viewModel.clearCompletedFromQueue() },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Text("Clear completed", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            if (state.savedQueueVideos.isEmpty()) {
                item(key = "library_saved_empty") {
                    Text(
                        text = "Bookmark any lecture from the Home feed or Channels tab to queue it here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(
                    items = state.savedQueueVideos,
                    key = { "saved_${it.videoId}" }
                ) { video ->
                    LibraryVideoRow(
                        video = video,
                        showProgress = video.lastWatchedPositionMs > 0L,
                        onOpen = { onOpenVideo(video.videoId, (video.lastWatchedPositionMs / 1000L).coerceAtLeast(0L)) },
                        onToggleSave = { viewModel.toggleVideoQueued(video) }
                    )
                }
            }

            // Smart Course Playlists & Mastery Progress (with 1-tap Resume + Import URL)
            item(key = "library_playlists_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StudioSectionLabel("Smart Course Playlists (${state.smartCourses.size})")
                    StudioPill(
                        label = if (state.isImportingCourse) "Importing..." else "Import Playlist",
                        selected = false,
                        leadingIcon = Icons.Filled.Add,
                        onClick = { showImportCourseDialog = true },
                        modifier = Modifier.testTag("import_course_playlist_button")
                    )
                }
            }

            if (state.smartCourses.isEmpty()) {
                item(key = "library_playlists_empty") {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Outlined.PlaylistPlay,
                        title = "Track Full YouTube Courses",
                        subtitle = "Import any YouTube playlist URL or subscribe to playlists from Search & Channels to track completion mastery.",
                        actionLabel = "Import Playlist URL",
                        onAction = { showImportCourseDialog = true }
                    )
                }
            } else {
                items(
                    items = state.smartCourses,
                    key = { "pl_${it.playlist.playlistUrl}" }
                ) { course ->
                    SmartCoursePlaylistCard(
                        course = course,
                        onOpen = { viewModel.openPlaylist(course.playlist) },
                        onResumeNext = {
                            val next = course.nextLecture
                            if (next != null) {
                                val seek = if (next.isCompleted) 0L else (next.lastWatchedPositionMs / 1000L).coerceAtLeast(0L)
                                onOpenVideo(next.videoId, seek)
                            } else {
                                viewModel.openPlaylist(course.playlist)
                            }
                        },
                        onDelete = { viewModel.removePlaylist(course.playlist.playlistUrl) }
                    )
                }
            }

            // Completed Lectures
            if (state.completedVideos.isNotEmpty()) {
                item(key = "library_completed_header") {
                    StudioSectionLabel("Completed Lectures (${state.completedVideos.size})")
                }
                items(
                    items = state.completedVideos.take(12),
                    key = { "done_${it.videoId}" }
                ) { video ->
                    LibraryVideoRow(
                        video = video,
                        showProgress = false,
                        onOpen = { onOpenVideo(video.videoId, 0L) },
                        onToggleSave = { viewModel.toggleVideoQueued(video) }
                    )
                }
            }
        } else {
            // PROGRESS VIEW
            item(key = "progress_kpi_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BentoStatCard(
                        label = "Streak",
                        value = "${state.currentStreakDays}d",
                        icon = Icons.Filled.LocalFireDepartment,
                        tint = MaterialTheme.colorScheme.primary,
                        badgeBg = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    BentoStatCard(
                        label = "Focus",
                        value = "${state.totalFocusMinutes}m",
                        icon = Icons.AutoMirrored.Outlined.PlaylistAddCheck,
                        tint = MaterialTheme.colorScheme.secondary,
                        badgeBg = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    BentoStatCard(
                        label = "Lectures",
                        value = "${state.completedVideosCount}",
                        icon = Icons.Outlined.VideoLibrary,
                        tint = MaterialTheme.colorScheme.tertiary,
                        badgeBg = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "progress_mastery") {
                MasteryProgressCard(
                    topicMasteryCards = state.topicMasteryCards
                )
            }

            item(key = "progress_heatmap") {
                ContributionHeatmapCard(cells = state.heatmapCells)
            }

            item(key = "progress_weekly") {
                WeeklyAnalyticsCard(
                    bars = state.weeklyBars,
                    completedPlaylists = state.completedPlaylistsCount,
                    completedVideos = state.completedVideosCount
                )
            }
        }
    }
    }

    // Playlist Lectures Bottom Sheet when tapping any Smart Course in Library
    state.activePlaylist?.let { playlist ->
        val matchedCourse = remember(state.smartCourses, playlist.playlistUrl) {
            state.smartCourses.firstOrNull { it.playlist.playlistUrl == playlist.playlistUrl }
        }
        PlaylistLecturesBottomSheet(
            playlist = playlist,
            videos = state.activePlaylistVideos,
            isLoading = state.isPlaylistLoading,
            onDismiss = { viewModel.closePlaylist() },
            onOpenVideo = { video ->
                onOpenVideo(video.videoId, (video.lastWatchedPositionMs / 1000L).coerceAtLeast(0L))
            },
            onToggleQueue = { video -> viewModel.toggleVideoQueued(video) },
            showMasteryProgress = true,
            masteryStageLabel = matchedCourse?.masteryStage,
            onToggleCompleted = { video -> viewModel.togglePlaylistVideoCompleted(video) }
        )
    }

    if (showImportCourseDialog) {
        AlertDialog(
            onDismissRequest = { showImportCourseDialog = false },
            title = { Text("Import Course Playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Paste a YouTube playlist URL or ID to track lecture completion and mastery progress.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = importPlaylistUrlText,
                        onValueChange = { importPlaylistUrlText = it },
                        label = { Text("Playlist URL or PL... ID") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_playlist_url_input")
                    )
                    WrapChipRow(horizontalSpacing = 6.dp, verticalSpacing = 6.dp) {
                        state.topicTags.forEach { tag ->
                            StudioPill(
                                label = tag,
                                selected = importTopicTag == tag,
                                onClick = { importTopicTag = tag }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.importPlaylistUrl(importPlaylistUrlText, importTopicTag)
                        importPlaylistUrlText = ""
                        showImportCourseDialog = false
                    },
                    enabled = importPlaylistUrlText.isNotBlank()
                ) {
                    Text("Import")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportCourseDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun OfflineDownloadRow(
    download: DownloadedLectureEntity,
    onOpen: () -> Unit,
    onSaveToDevice: () -> Unit,
    onDelete: () -> Unit
) {
    val isDone = download.status == DownloadStatus.COMPLETED.name
    val isActive = download.status == DownloadStatus.DOWNLOADING.name ||
        download.status == DownloadStatus.MUXING.name

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(enabled = isDone, onClick = onOpen),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(116.dp)
                        .aspectRatio(16f / 9f)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = download.thumbnailUrl,
                        contentDescription = download.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    if (download.isAudioOnly) {
                        Surface(shape = CircleShape, color = MediaHudBackdrop) {
                            Icon(
                                imageVector = Icons.Filled.Headphones,
                                contentDescription = "Audio",
                                tint = Color.White,
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(16.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = download.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val sizeMb = if (download.fileSizeBytes > 0L) {
                        String.format(Locale.US, " · %.1f MB", download.fileSizeBytes / (1024.0 * 1024.0))
                    } else ""
                    Text(
                        text = "${download.qualityLabel}$sizeMb",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = if (isDone) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                    )
                    if (isActive) {
                        Text(
                            text = if (download.status == DownloadStatus.MUXING.name) {
                                "Muxing MP4..."
                            } else {
                                "Downloading ${download.progressPercent}%..."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (!download.errorMessage.isNullOrBlank()) {
                        Text(
                            text = download.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1
                        )
                    }
                }

                if (isDone) {
                    IconButton(onClick = onSaveToDevice, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Filled.SaveAlt,
                            contentDescription = "Save to device Movies/Music",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete download",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (isActive) {
                LinearProgressIndicator(
                    progress = { (download.progressPercent / 100f).coerceIn(0.02f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                )
            }
        }
    }
}

@Composable
private fun LibraryVideoRow(
    video: CachedVideoEntity,
    showProgress: Boolean,
    onOpen: () -> Unit,
    onToggleSave: () -> Unit
) {
    val progressFraction = if (video.durationSeconds > 0L && video.lastWatchedPositionMs > 0L) {
        ((video.lastWatchedPositionMs / 1000f) / video.durationSeconds.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onOpen),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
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
                    .width(120.dp)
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
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
                if (showProgress && progressFraction > 0.01f) {
                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MediaTrackScrim
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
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
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (showProgress && video.lastWatchedPositionMs > 3000L) {
                    Text(
                        text = "Resume at ${formatTimestampSeconds(video.lastWatchedPositionMs / 1000L)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            IconButton(
                onClick = onToggleSave,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (video.isQueued) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (video.isQueued) "Remove from queue" else "Save to queue",
                    tint = if (video.isQueued) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun SmartCoursePlaylistCard(
    course: SmartCourseProgress,
    onOpen: () -> Unit,
    onResumeNext: () -> Unit,
    onDelete: () -> Unit
) {
    val playlist = course.playlist
    val isMastered = course.masteryPercent >= 100 && course.totalCount > 0

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onOpen),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (isMastered) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(88.dp)
                        .aspectRatio(16f / 9f)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    if (playlist.thumbnailUrl.isNotBlank()) {
                        AsyncImage(
                            model = playlist.thumbnailUrl,
                            contentDescription = playlist.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.PlaylistPlay,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isMastered) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f) else MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${course.masteryPercent}% · ${course.masteryStage}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isMastered) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = playlist.topicTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = playlist.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val remainingLabel = if (course.remainingMinutes > 0) " · ~${course.remainingMinutes}m left" else ""
                    Text(
                        text = "${playlist.channelName} · ${course.completedCount}/${course.totalCount} done$remainingLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Remove playlist",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { course.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape),
                color = if (isMastered) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerLow
            )

            course.nextLecture?.let { next ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Next: ${next.title}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    StudioPill(
                        label = if (next.lastWatchedPositionMs > 5000L) "Resume" else "Start",
                        selected = true,
                        leadingIcon = Icons.Filled.PlayArrow,
                        onClick = onResumeNext
                    )
                }
            }
        }
    }
}

@Composable
private fun MasteryProgressCard(
    topicMasteryCards: List<TopicMasteryProgress>
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudioSectionLabel("Track Mastery")
                Text(
                    text = "${topicMasteryCards.size} topics",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (topicMasteryCards.isEmpty()) {
                Text(
                    text = "Watch lectures, save notes, or enroll in a playlist to build mastery progress across your study tracks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    topicMasteryCards.forEach { mastery ->
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = mastery.topicTag,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${mastery.completedLectures} done · ${mastery.notesCount} notes",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "${mastery.tierLabel} · ${mastery.masteryPercent}%",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            LinearProgressIndicator(
                                progress = { (mastery.masteryPercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(CircleShape),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoStatCard(
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    badgeBg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ContributionHeatmapCard(cells: List<HeatmapDayCell>) {
    val emptyColor = MaterialTheme.colorScheme.surfaceContainerLow
    val level1Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)
    val level2Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    val level3Color = MaterialTheme.colorScheme.primary

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudioSectionLabel("12-Week Consistency")
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(emptyColor, level1Color, level2Color, level3Color).forEach { color ->
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(color)
                        )
                    }
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp)
            ) {
                val columns = 12
                val rows = 7
                val gap = 5.dp.toPx()
                val cellW = (size.width - gap * (columns - 1)) / columns
                val cellH = (size.height - gap * (rows - 1)) / rows
                val cellSize = minOf(cellW, cellH)
                val xOffset = (size.width - (cellSize * columns + gap * (columns - 1))) / 2f

                for (col in 0 until columns) {
                    for (row in 0 until rows) {
                        val idx = col * rows + row
                        val level = cells.getOrNull(idx)?.intensityLevel ?: 0
                        val color = when (level) {
                            1 -> level1Color
                            2 -> level2Color
                            3 -> level3Color
                            else -> emptyColor
                        }
                        val left = xOffset + col * (cellSize + gap)
                        val top = row * (cellSize + gap)
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(left, top),
                            size = Size(cellSize, cellSize),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyAnalyticsCard(
    bars: List<DailyActivityBar>,
    completedPlaylists: Int,
    completedVideos: Int
) {
    val watchedColor = MaterialTheme.colorScheme.primary
    val practicedColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudioSectionLabel("Weekly Balance")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(watchedColor)
                        )
                        Text("Watched", style = MaterialTheme.typography.labelSmall)
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(practicedColor)
                        )
                        Text("Practiced", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            val maxHours = (bars.maxOfOrNull { maxOf(it.watchedHours, it.practicedHours) } ?: 1f)
                .coerceAtLeast(1f)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(124.dp)
            ) {
                val count = bars.size.coerceAtLeast(1)
                val groupWidth = size.width / count
                val barWidth = (groupWidth * 0.26f).coerceAtLeast(6.dp.toPx())

                drawLine(
                    color = gridColor,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx()
                )

                bars.forEachIndexed { index, bar ->
                    val centerX = index * groupWidth + groupWidth / 2f
                    val watchedHeight = (bar.watchedHours / maxHours) * (size.height - 8.dp.toPx())
                    val practicedHeight = (bar.practicedHours / maxHours) * (size.height - 8.dp.toPx())

                    drawRoundRect(
                        color = watchedColor,
                        topLeft = Offset(centerX - barWidth - 2.dp.toPx(), size.height - watchedHeight.coerceAtLeast(4.dp.toPx())),
                        size = Size(barWidth, watchedHeight.coerceAtLeast(4.dp.toPx())),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                    )
                    drawRoundRect(
                        color = practicedColor,
                        topLeft = Offset(centerX + 2.dp.toPx(), size.height - practicedHeight.coerceAtLeast(4.dp.toPx())),
                        size = Size(barWidth, practicedHeight.coerceAtLeast(4.dp.toPx())),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                bars.forEach { bar ->
                    Text(
                        text = bar.dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$completedVideos lectures finished",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$completedPlaylists playlists finished",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
