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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAddCheck
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.entity.CachedPlaylistEntity
import com.example.data.local.entity.CachedVideoEntity
import com.example.data.local.entity.DownloadStatus
import com.example.data.local.entity.DownloadedLectureEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StudioCheckCircle
import com.example.ui.components.StudioPill
import com.example.ui.components.StudioSectionLabel
import com.example.ui.components.WrapChipRow
import com.example.ui.components.formatDurationSeconds
import com.example.ui.components.formatTimestampSeconds
import com.example.ui.theme.JetBrainsMonoFontFamily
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressScreen(
    viewModel: ProgressViewModel,
    onOpenVideo: (videoId: String, seekSeconds: Long) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var activeTab by rememberSaveable { mutableStateOf(LibraryProgressTab.LIBRARY) }
    var newTaskText by remember { mutableStateOf("") }
    var newTaskTopic by remember { mutableStateOf("DSA") }
    var showImportCourseDialog by remember { mutableStateOf(false) }
    var importPlaylistUrlText by remember { mutableStateOf("") }
    var importTopicTag by remember { mutableStateOf("DSA") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 148.dp),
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
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 9.dp),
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
                                modifier = Modifier.size(22.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Dismiss",
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        if (activeTab == LibraryProgressTab.LIBRARY) {
            // Quick Library Stats Strip
            item(key = "library_kpi_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BentoStatCard(
                        label = "Offline",
                        value = "${state.downloadedLectures.size}",
                        icon = Icons.Filled.DownloadDone,
                        tint = MaterialTheme.colorScheme.tertiary,
                        badgeBg = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.weight(1f)
                    )
                    BentoStatCard(
                        label = "Saved",
                        value = "${state.savedQueueVideos.size}",
                        icon = Icons.Filled.Bookmark,
                        tint = MaterialTheme.colorScheme.secondary,
                        badgeBg = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    BentoStatCard(
                        label = "History",
                        value = "${state.watchHistoryVideos.size}",
                        icon = Icons.Filled.History,
                        tint = MaterialTheme.colorScheme.primary,
                        badgeBg = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Offline Downloads (FluxTube Native MediaMuxer MP4 / M4A)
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
                StudioSectionLabel("Saved Watch-Later Queue (${state.savedQueueVideos.size})")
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

            // Daily Coding Checklist
            item(key = "progress_checklist") {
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
                        StudioSectionLabel("Daily Coding Checklist")

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    if (newTaskText.isEmpty()) {
                                        Text(
                                            text = "Add a coding task, e.g. Solve 2 DP problems...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = newTaskText,
                                        onValueChange = { newTaskText = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("checklist_task_input")
                                    )
                                }
                                Surface(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .testTag("add_checklist_task_button")
                                        .clickable(enabled = newTaskText.isNotBlank()) {
                                            viewModel.addChecklistTask(newTaskText, newTaskTopic)
                                            newTaskText = ""
                                        },
                                    shape = CircleShape,
                                    color = if (newTaskText.isNotBlank()) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = "Add task",
                                            tint = if (newTaskText.isNotBlank()) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        WrapChipRow(horizontalSpacing = 6.dp, verticalSpacing = 6.dp) {
                            listOf("DSA", "Web Dev", "Python", "Android", "Routine").forEach { tag ->
                                StudioPill(
                                    label = tag,
                                    selected = newTaskTopic == tag,
                                    onClick = { newTaskTopic = tag }
                                )
                            }
                        }

                        if (state.todayTasks.isEmpty()) {
                            Text(
                                text = "No coding tasks yet for today.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                state.todayTasks.forEach { task ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            StudioCheckCircle(
                                                checked = task.isCompleted,
                                                onToggle = { viewModel.toggleChecklistTask(task) },
                                                contentDescription = "Toggle ${task.title}",
                                                modifier = Modifier.testTag("checklist_checkbox_${task.id}")
                                            )
                                            Column(modifier = Modifier.padding(start = 4.dp)) {
                                                Text(
                                                    text = task.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (task.isCompleted) {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                                )
                                                Text(
                                                    text = task.topicTag,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { viewModel.deleteChecklistTask(task.id) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = "Delete task",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "progress_mastery") {
                MasteryProgressCard(
                    topicMasteryCards = state.topicMasteryCards,
                    smartCourses = state.smartCourses,
                    onOpenCourse = { viewModel.openPlaylist(it.playlist) }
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

    // Playlist Lectures Bottom Sheet when tapping any Smart Course in Library
    state.activePlaylist?.let { playlist ->
        val matchedCourse = remember(state.smartCourses, playlist.playlistUrl) {
            state.smartCourses.firstOrNull { it.playlist.playlistUrl == playlist.playlistUrl }
        }
        val sheetTotal = maxOf(playlist.videoCount, state.activePlaylistVideos.size)
        val sheetCompleted = maxOf(
            playlist.completedCount,
            state.activePlaylistVideos.count { it.isCompleted }
        )
        val sheetFrac = if (sheetTotal > 0) (sheetCompleted.toFloat() / sheetTotal).coerceIn(0f, 1f) else 0f
        val sheetNext = state.activePlaylistVideos.firstOrNull { !it.isCompleted && it.lastWatchedPositionMs > 5000L }
            ?: state.activePlaylistVideos.firstOrNull { !it.isCompleted }

        ModalBottomSheet(
            onDismissRequest = { viewModel.closePlaylist() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playlist.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${playlist.channelName} · $sheetCompleted/$sheetTotal lectures · ${(sheetFrac * 100).toInt()}% mastery",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = matchedCourse?.masteryStage ?: "${(sheetFrac * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { sheetFrac },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerLow
                )

                if (sheetNext != null) {
                    Button(
                        onClick = {
                            viewModel.closePlaylist()
                            onOpenVideo(sheetNext.videoId, (sheetNext.lastWatchedPositionMs / 1000L).coerceAtLeast(0L))
                        },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Continue: ${sheetNext.title}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (state.isPlaylistLoading && state.activePlaylistVideos.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(strokeWidth = 2.5.dp)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.activePlaylistVideos, key = { it.videoId }) { video ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable {
                                        viewModel.closePlaylist()
                                        onOpenVideo(video.videoId, (video.lastWatchedPositionMs / 1000L).coerceAtLeast(0L))
                                    },
                                shape = MaterialTheme.shapes.medium,
                                color = if (video.isCompleted) {
                                    MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.7f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    StudioCheckCircle(
                                        checked = video.isCompleted,
                                        onToggle = { viewModel.togglePlaylistVideoCompleted(video) },
                                        contentDescription = "Mark ${video.title} completed"
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = video.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (video.isCompleted) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val metaText = buildList {
                                            if (video.durationSeconds > 0L) add(formatDurationSeconds(video.durationSeconds))
                                            if (!video.isCompleted && video.lastWatchedPositionMs > 5000L) {
                                                add("Resume ${formatTimestampSeconds(video.lastWatchedPositionMs / 1000L)}")
                                            }
                                            if (video.isCompleted) add("Completed")
                                        }.joinToString(" · ")
                                        if (metaText.isNotBlank()) {
                                            Text(
                                                text = metaText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (video.isCompleted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    IconButton(onClick = { viewModel.toggleVideoQueued(video) }) {
                                        Icon(
                                            imageVector = if (video.isQueued) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                            contentDescription = "Toggle queue",
                                            tint = if (video.isQueued) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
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
                        listOf("DSA", "Web Dev", "Python", "AI/ML", "Math", "Core CS", "General").forEach { tag ->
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
                        Surface(shape = CircleShape, color = Color(0xBB101114)) {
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
                    IconButton(onClick = onSaveToDevice, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Filled.SaveAlt,
                            contentDescription = "Save to device Movies/Music",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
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
                        color = Color(0xCC0D0E10)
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
                        trackColor = Color(0x66000000)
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
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Bookmark,
                    contentDescription = if (video.isQueued) "Saved" else "Save",
                    tint = if (video.isQueued) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(19.dp)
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
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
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
    topicMasteryCards: List<TopicMasteryProgress>,
    smartCourses: List<SmartCourseProgress>,
    onOpenCourse: (SmartCourseProgress) -> Unit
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
                StudioSectionLabel("Track & Course Mastery")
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

            if (smartCourses.isNotEmpty()) {
                StudioSectionLabel("Enrolled Courses (${smartCourses.size})")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    smartCourses.take(4).forEach { course ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { onOpenCourse(course) },
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = course.playlist.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    Text(
                                        text = "${course.masteryPercent}%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { course.progressFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(CircleShape),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                            }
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
