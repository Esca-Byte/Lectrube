package com.example.ui.screens

import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.util.Rational
import android.view.ViewGroup
import android.webkit.CookieManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.ThumbDownOffAlt
import androidx.compose.material.icons.filled.ThumbUpOffAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toAndroidRectF
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.toRect
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.extractor.TranscriptCue
import com.example.data.extractor.VideoCommentItem
import com.example.data.extractor.YouTubeExtractorService
import com.example.data.local.VideoFitMode
import com.example.data.local.entity.CachedVideoEntity
import com.example.data.local.entity.DownloadStatus
import com.example.data.local.entity.VideoNoteEntity
import com.example.playback.EngineMode
import com.example.playback.PlaybackProgressState
import com.example.ui.components.AudioOnlyCoverViewport
import com.example.ui.components.ChapterMarkedSeekBar
import com.example.ui.components.ChaptersStrip
import com.example.ui.components.CreatorInitialAvatar
import com.example.ui.components.DismissibleStatusBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FluxVideoGestureAndHudOverlay
import com.example.ui.components.LectureDownloadSheet
import com.example.ui.components.PlaybackSettingsSheet
import com.example.ui.components.SleepTimerSheet
import com.example.ui.components.SponsorBlockSkipBanner
import com.example.ui.components.StudioPill
import com.example.ui.components.StudioSectionLabel
import com.example.ui.components.WrapChipRow
import com.example.ui.components.YouTubeSignInDialog
import com.example.ui.components.formatDurationSeconds
import com.example.ui.components.formatTimestampSeconds
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MediaHudBackdrop
import com.example.viewmodel.PlayerUiState
import com.example.viewmodel.PlayerViewModel
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import kotlinx.coroutines.flow.StateFlow

private enum class PlayerWorkspaceTab(val label: String, val icon: ImageVector) {
    NOTEBOOK("Notes", Icons.Outlined.EditNote),
    TRANSCRIPT("Transcript", Icons.Filled.ClosedCaption),
    OVERVIEW("Overview", Icons.Filled.Info),
    COMMENTS("Comments", Icons.AutoMirrored.Filled.Comment),
    UP_NEXT("Up Next", Icons.AutoMirrored.Filled.PlaylistPlay)
}

private val INLINE_TIMESTAMP_REGEX = Regex("""(?:(\d{1,2}):)?(\d{1,2}):(\d{2})""")

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    isInPipMode: Boolean = false,
    onEnterPip: () -> Unit = {},
    onBack: () -> Unit,
    onOpenNextVideo: (videoId: String, seekSeconds: Long) -> Unit = { _, _ -> },
    onOpenChannel: (channelUrl: String, name: String, avatarUrl: String, topicTag: String) -> Unit = { _, _, _, _ -> }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findComponentActivity() }

    var activeTab by rememberSaveable { mutableStateOf(PlayerWorkspaceTab.NOTEBOOK) }
    var isFullscreen by rememberSaveable { mutableStateOf(false) }
    var draftNoteText by remember { mutableStateOf("") }
    var capturedTimestampSeconds by remember { mutableLongStateOf(state.initialSeekSeconds) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showDownloadSheet by remember { mutableStateOf(false) }
    var showYouTubeSignInDialog by remember { mutableStateOf(false) }
    var iframeReloadNonce by remember { mutableLongStateOf(0L) }

    // Lazy-load comments / transcript only when the user opens those tabs
    LaunchedEffect(activeTab, state.showCommentsInPlayer) {
        if (activeTab == PlayerWorkspaceTab.COMMENTS && state.showCommentsInPlayer) {
            viewModel.ensureCommentsLoaded()
        } else if (activeTab == PlayerWorkspaceTab.COMMENTS && !state.showCommentsInPlayer) {
            activeTab = PlayerWorkspaceTab.NOTEBOOK
        }
    }

    LaunchedEffect(activeTab, state.subtitleTracks, state.selectedSubtitleLanguage, state.engineMode) {
        if (activeTab == PlayerWorkspaceTab.TRANSCRIPT) {
            viewModel.ensureTranscriptLoaded()
        }
    }

    // Immersive Landscape Fullscreen management (restores portrait & system bars cleanly on exit/dispose)
    DisposableEffect(isFullscreen) {
        val act = activity
        if (act != null) {
            val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
            if (isFullscreen) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (act != null) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
                val lp = act.window.attributes
                lp.screenBrightness = -1f // Restore system brightness on exit
                act.window.attributes = lp
            }
            viewModel.setTemporarySpeedHold(false)
        }
    }

    BackHandler(enabled = isFullscreen) {
        isFullscreen = false
    }

    val shouldAutoEnterPip = !state.isAudioOnly &&
        state.engineMode is EngineMode.Media3Ready &&
        state.isPlaying

    // Pre-Android 12 Auto-PiP on Home button press
    DisposableEffect(context, shouldAutoEnterPip) {
        val listener = Runnable {
            if (shouldAutoEnterPip && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                runCatching {
                    activity?.enterPictureInPictureMode(
                        PictureInPictureParams.Builder()
                            .setAspectRatio(Rational(16, 9))
                            .build()
                    )
                }
            }
        }
        activity?.addOnUserLeaveHintListener(listener)
        onDispose {
            activity?.removeOnUserLeaveHintListener(listener)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching {
                    activity?.setPictureInPictureParams(
                        PictureInPictureParams.Builder()
                            .setAutoEnterEnabled(false)
                            .build()
                    )
                }
            }
        }
    }

    // Pure video surface when inside Android System PiP window
    if (isInPipMode) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (state.engineMode is EngineMode.Media3Ready) {
                SharedMedia3Viewport(
                    exoPlayer = viewModel.getExoPlayer(),
                    fitMode = state.videoFitMode,
                    isPlaying = state.isPlaying,
                    useController = false
                )
            }
        }
        return
    }

    val pipBoundsModifier = Modifier.onGloballyPositioned { coords ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val rect = coords.boundsInWindow().toAndroidRectF().toRect()
            if (rect.width() > 0 && rect.height() > 0) {
                val params = PictureInPictureParams.Builder()
                    .setSourceRectHint(rect)
                    .setAspectRatio(Rational(16, 9))
                    .setAutoEnterEnabled(shouldAutoEnterPip)
                    .build()
                runCatching { activity?.setPictureInPictureParams(params) }
            }
        }
    }

    // Fullscreen Landscape Cinema View vs Portrait Study Workspace
    if (isFullscreen) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            PlayerViewportContent(
                state = state,
                viewModel = viewModel,
                activity = activity,
                isFullscreen = true,
                iframeReloadNonce = iframeReloadNonce,
                onToggleFullscreen = { isFullscreen = false }
            )
        }
    } else {
        Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("player_cinema_top_bar"),
                color = MaterialTheme.colorScheme.background
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("player_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Minimize to mini-player",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        if (state.activeBackendLabel.isNotBlank()) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Text(
                                    text = buildString {
                                        if (state.engineMode is EngineMode.Media3Ready) {
                                            append(if (state.isAudioOnly) "Audio" else state.selectedQualityLabel)
                                            append(" · ")
                                        }
                                        append(state.activeBackendLabel)
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        if (state.engineMode is EngineMode.Media3Ready && !state.isAudioOnly) {
                            IconButton(
                                onClick = onEnterPip,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("player_pip_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PictureInPictureAlt,
                                    contentDescription = "Picture in Picture",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        if (state.engineMode is EngineMode.Media3Ready) {
                            IconButton(
                                onClick = { viewModel.toggleAudioOnly() },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("player_audio_only_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Headphones,
                                    contentDescription = "Toggle audio-only background mode",
                                    tint = if (state.isAudioOnly) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { showDownloadSheet = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("player_download_button")
                        ) {
                            val isDownloaded = state.downloadEntry?.status == DownloadStatus.COMPLETED.name
                            Icon(
                                imageVector = if (isDownloaded) Icons.Filled.DownloadDone else Icons.Filled.Download,
                                contentDescription = "Offline Download",
                                tint = if (isDownloaded) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = { viewModel.toggleQueued() },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("player_queue_toggle")
                        ) {
                            Icon(
                                imageVector = if (state.isQueued) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = if (state.isQueued) "Remove from Study Queue" else "Add to Study Queue",
                                tint = if (state.isQueued) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("player_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = "Playback studio and backend settings",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .imePadding()
        ) {
            val isTwoPane = maxWidth >= 600.dp || maxWidth > maxHeight
            val videoHeightCap = if (isTwoPane) 360.dp else 460.dp

            val viewportAndDeck: @Composable () -> Unit = {
                // 16:9 Cinema Viewport with FluxTube 2:1:2 Gesture Arena & Compose HUD
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = videoHeightCap)
                        .aspectRatio(16f / 9f)
                        .then(pipBoundsModifier)
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    PlayerViewportContent(
                        state = state,
                        viewModel = viewModel,
                        activity = activity,
                        isFullscreen = false,
                        iframeReloadNonce = iframeReloadNonce,
                        onToggleFullscreen = { isFullscreen = true }
                    )
                }

                // Toast Banner for Follow / Download / Plan actions
                AnimatedVisibility(visible = state.community.toastMessage != null) {
                    state.community.toastMessage?.let { msg ->
                        DismissibleStatusBanner(
                            message = msg,
                            onDismiss = { viewModel.dismissToast() },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                }

                // Revamped Now-Playing Deck: Scrubber + Lecture Title Header + Quick Study Actions
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!state.isLiveStream &&
                            (state.engineMode is EngineMode.Media3Ready || state.engineMode is EngineMode.IFrameFallback)
                        ) {
                            ChapterMarkedSeekBar(
                                progressFlow = viewModel.progressState,
                                chapters = state.chapters,
                                sponsorSegments = state.sponsorSegments,
                                sponsorBlockEnabled = state.sponsorBlockEnabled,
                                onSeekToSeconds = { sec -> viewModel.requestSeekToSeconds(sec) }
                            )
                        }

                        // Lecture Title + Creator + Mark Completed Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = state.videoTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val channelMeta = buildString {
                                    if (state.channelName.isNotBlank()) append(state.channelName)
                                    if (state.topicTag.isNotBlank()) {
                                        if (isNotEmpty()) append(" · ")
                                        append(state.topicTag)
                                    }
                                }
                                if (channelMeta.isNotBlank()) {
                                    Text(
                                        text = channelMeta,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Button(
                                onClick = { viewModel.toggleCompleted() },
                                modifier = Modifier.testTag("mark_video_completed_button"),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (state.isCompleted) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    },
                                    contentColor = if (state.isCompleted) {
                                        MaterialTheme.colorScheme.onTertiary
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    }
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = if (state.isCompleted) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (state.isCompleted) "Done" else "Complete",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        // Audio-Only / Fallback Quick Controls (Video HUD owns Speed, Quality, Fit, CC, and Sleep)
                        if (state.engineMode is EngineMode.Media3Ready && state.isAudioOnly) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf(1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                                    StudioPill(
                                        label = if (speed == 1.0f) "1x" else "${speed}x",
                                        selected = state.playbackSpeed == speed,
                                        onClick = { viewModel.setPlaybackSpeed(speed) },
                                        modifier = Modifier.testTag("speed_chip_$speed")
                                    )
                                }
                                val sleepLabel = when {
                                    state.sleepTimerEndOfVideo -> "Sleep · End"
                                    state.sleepTimerRemainingSeconds != null ->
                                        formatTimestampSeconds(state.sleepTimerRemainingSeconds!!)
                                    else -> "Sleep"
                                }
                                StudioPill(
                                    label = sleepLabel,
                                    selected = state.isSleepTimerActive,
                                    leadingIcon = Icons.Filled.Bedtime,
                                    onClick = { showSleepTimerSheet = true },
                                    modifier = Modifier.testTag("player_sleep_timer_pill")
                                )
                            }
                        } else if (state.engineMode is EngineMode.IFrameFallback) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf(1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                                    StudioPill(
                                        label = if (speed == 1.0f) "1x" else "${speed}x",
                                        selected = state.playbackSpeed == speed,
                                        onClick = { viewModel.setPlaybackSpeed(speed) },
                                        modifier = Modifier.testTag("speed_chip_$speed")
                                    )
                                }
                            }
                        }

                        // Recovery strip when in Embedded Web Fallback mode
                        val iframeFallback = state.engineMode as? EngineMode.IFrameFallback
                        if (iframeFallback != null) {
                            val fallbackReason = iframeFallback.reason?.takeIf { it.isNotBlank() }
                            if (fallbackReason != null) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("player_fallback_reason_banner"),
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Embedded Web active: $fallbackReason",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StudioPill(
                                    label = "Retry Direct",
                                    selected = false,
                                    leadingIcon = Icons.Filled.Refresh,
                                    onClick = { viewModel.reloadStream() },
                                    modifier = Modifier.testTag("player_retry_stream_button")
                                )
                                StudioPill(
                                    label = "Switch Server",
                                    selected = false,
                                    leadingIcon = Icons.Filled.Tune,
                                    onClick = { showSettingsSheet = true }
                                )
                                StudioPill(
                                    label = "Optional Sign-In",
                                    selected = false,
                                    leadingIcon = Icons.AutoMirrored.Filled.Login,
                                    onClick = { showYouTubeSignInDialog = true },
                                    modifier = Modifier.testTag("player_youtube_signin_button")
                                )
                                StudioPill(
                                    label = "Open External",
                                    selected = false,
                                    leadingIcon = Icons.AutoMirrored.Filled.OpenInNew,
                                    onClick = {
                                        val watchUri = Uri.parse("https://www.youtube.com/watch?v=${state.videoId}")
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, watchUri)) }
                                    },
                                    modifier = Modifier.testTag("player_open_external_button")
                                )
                            }
                        }
                    }
                }
            }

            val workspaceTabsBar: @Composable () -> Unit = {
                val visibleTabs = remember(state.showCommentsInPlayer) {
                    PlayerWorkspaceTab.entries.filter {
                        it != PlayerWorkspaceTab.COMMENTS || state.showCommentsInPlayer
                    }
                }
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        visibleTabs.forEach { tab ->
                            val badgeLabel = when (tab) {
                                PlayerWorkspaceTab.NOTEBOOK ->
                                    if (state.notes.isNotEmpty()) "Notes (${state.notes.size})" else "Notes"
                                PlayerWorkspaceTab.TRANSCRIPT ->
                                    if (state.transcript.cues.isNotEmpty()) "Transcript (${state.transcript.cues.size})" else "Transcript"
                                PlayerWorkspaceTab.COMMENTS -> {
                                    val count = state.community.commentsTotalCount
                                    if (count > 0L) "Comments (${YouTubeExtractorService.formatCompactCount(count)})" else "Comments"
                                }
                                PlayerWorkspaceTab.UP_NEXT -> {
                                    val total = state.queuedVideos.count { it.videoId != state.videoId } + state.relatedVideos.size
                                    if (total > 0) "Up Next ($total)" else "Up Next"
                                }
                                PlayerWorkspaceTab.OVERVIEW -> "Overview"
                            }
                            StudioPill(
                                label = badgeLabel,
                                selected = activeTab == tab,
                                leadingIcon = tab.icon,
                                onClick = { activeTab = tab },
                                modifier = Modifier.testTag("player_tab_${tab.name}")
                            )
                        }
                    }
                }
            }

            val workspaceBody: @Composable (Modifier) -> Unit = { boxMod ->
                Box(modifier = boxMod.fillMaxWidth()) {
                    when (activeTab) {
                        PlayerWorkspaceTab.NOTEBOOK -> {
                            LectureNotebookPane(
                                state = state,
                                progressFlow = viewModel.progressState,
                                draftNoteText = draftNoteText,
                                onDraftChange = { draftNoteText = it },
                                capturedTimestampSeconds = capturedTimestampSeconds,
                                onCaptureTimestamp = { sec -> capturedTimestampSeconds = sec },
                                onSaveNote = {
                                    val liveSec = viewModel.progressState.value.positionMs / 1000L
                                    val ts = if (capturedTimestampSeconds > 0L) capturedTimestampSeconds else liveSec
                                    viewModel.addTimestampedNote(draftNoteText, ts)
                                    draftNoteText = ""
                                    capturedTimestampSeconds = liveSec
                                },
                                onJumpToTimestamp = { sec -> viewModel.requestSeekToSeconds(sec) },
                                onDeleteNote = { id -> viewModel.deleteNote(id) },
                                onShareNotes = {
                                    val md = buildString {
                                        appendLine("# ${state.videoTitle}")
                                        if (state.channelName.isNotBlank()) appendLine("Creator: ${state.channelName}")
                                        appendLine("Link: https://youtu.be/${state.videoId}")
                                        appendLine()
                                        state.notes.forEach { n ->
                                            appendLine("- **[${formatTimestampSeconds(n.timestampSeconds)}](https://youtu.be/${state.videoId}?t=${n.timestampSeconds})** — ${n.noteText}")
                                        }
                                    }
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Study Notes: ${state.videoTitle}")
                                        putExtra(Intent.EXTRA_TEXT, md)
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(sendIntent, "Export Lecture Notes"))
                                    }
                                }
                            )
                        }

                        PlayerWorkspaceTab.TRANSCRIPT -> {
                            LectureTranscriptPane(
                                state = state,
                                progressFlow = viewModel.progressState,
                                onSearchQueryChange = viewModel::updateTranscriptSearchQuery,
                                onSelectLanguage = { lang -> viewModel.selectSubtitleLanguage(lang) },
                                onRetry = { viewModel.ensureTranscriptLoaded(forceReload = true) },
                                onSeekToSeconds = { sec -> viewModel.requestSeekToSeconds(sec) }
                            )
                        }

                        PlayerWorkspaceTab.OVERVIEW -> {
                            LectureOverviewPane(
                                state = state,
                                progressFlow = viewModel.progressState,
                                onSeekToSeconds = { sec -> viewModel.requestSeekToSeconds(sec) },
                                onToggleFollow = { viewModel.toggleFollowChannel() },
                                onOpenChannel = {
                                    if (state.channelUrl.isNotBlank() || state.channelName.isNotBlank()) {
                                        val url = state.channelUrl.ifBlank {
                                            "https://www.youtube.com/@${state.channelName.replace(" ", "")}"
                                        }
                                        onOpenChannel(url, state.channelName, state.channelAvatarUrl, state.topicTag)
                                    }
                                },
                                onAddToPlan = { viewModel.addCurrentLectureToPlan() },
                                onShareLecture = {
                                    val curSec = (viewModel.progressState.value.positionMs / 1000L).coerceAtLeast(0L)
                                    val url = if (curSec > 10L) {
                                        "https://youtu.be/${state.videoId}?t=${curSec}"
                                    } else {
                                        "https://youtu.be/${state.videoId}"
                                    }
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "${state.videoTitle}\n$url")
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(share, "Share Lecture"))
                                    }
                                }
                            )
                        }

                        PlayerWorkspaceTab.COMMENTS -> {
                            LectureCommentsPane(
                                state = state,
                                onRetry = { viewModel.loadInitialComments() },
                                onLoadMore = { viewModel.loadMoreComments() },
                                onOpenReplies = { comment -> viewModel.openCommentReplies(comment) },
                                onSeekToTimestamp = { sec -> viewModel.requestSeekToSeconds(sec) },
                                onOpenAuthorChannel = { comment ->
                                    if (comment.authorChannelUrl.isNotBlank()) {
                                        onOpenChannel(
                                            comment.authorChannelUrl,
                                            comment.authorName,
                                            comment.authorAvatarUrl,
                                            state.topicTag
                                        )
                                    }
                                }
                            )
                        }

                        PlayerWorkspaceTab.UP_NEXT -> {
                            LectureUpNextPane(
                                state = state,
                                onOpenVideo = onOpenNextVideo,
                                onOpenRelated = { rel ->
                                    viewModel.prepareAndPlayRelated(rel, onOpenNextVideo)
                                },
                                onToggleRelatedQueue = { rel -> viewModel.toggleRelatedVideoQueue(rel) }
                            )
                        }
                    }
                }
            }

            if (isTwoPane) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .weight(0.52f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        viewportAndDeck()
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Column(
                        modifier = Modifier
                            .weight(0.48f)
                            .fillMaxHeight()
                    ) {
                        workspaceTabsBar()
                        workspaceBody(Modifier.weight(1f))
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    viewportAndDeck()
                    workspaceTabsBar()
                    workspaceBody(Modifier.weight(1f))
                }
            }
        }
    }

    // Nested Comment Replies Sheet (FluxTube _ModernRepliesSheet equivalent)
    state.community.activeReplyParent?.let { parentComment ->
        ModalBottomSheet(
            onDismissRequest = { viewModel.closeCommentReplies() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Comment Replies (${parentComment.replyCount})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = { viewModel.closeCommentReplies() }) {
                        Icon(Icons.Filled.Close, contentDescription = "Close replies")
                    }
                }

                CommentItemCard(
                    comment = parentComment,
                    isParentHighlight = true,
                    onOpenReplies = null,
                    onSeekToTimestamp = { sec ->
                        viewModel.closeCommentReplies()
                        viewModel.requestSeekToSeconds(sec)
                    },
                    onOpenChannel = {}
                )

                if (state.community.isRepliesLoading) {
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
                            .height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.community.replies, key = { it.id }) { reply ->
                            CommentItemCard(
                                comment = reply,
                                isParentHighlight = false,
                                onOpenReplies = null,
                                onSeekToTimestamp = { sec ->
                                    viewModel.closeCommentReplies()
                                    viewModel.requestSeekToSeconds(sec)
                                },
                                onOpenChannel = {}
                            )
                        }
                    }
                }
            }
        }
    }
    }

    if (showSettingsSheet) {
        PlaybackSettingsSheet(
            activeBackendLabel = state.activeBackendLabel,
            preferredBackend = state.preferredBackend,
            selectedQualityLabel = state.selectedQualityLabel,
            qualityOptions = state.qualityOptions,
            audioTrackOptions = state.audioTrackOptions,
            selectedAudioTrackId = state.selectedAudioTrackId,
            subtitleTracks = state.subtitleTracks,
            selectedSubtitleLanguage = state.selectedSubtitleLanguage,
            captionsEnabled = state.captionsEnabled,
            playbackSpeed = state.playbackSpeed,
            isAudioOnly = state.isAudioOnly,
            isLooping = state.isLooping,
            skipSilenceEnabled = state.skipSilenceEnabled,
            volumeBoostEnabled = state.volumeBoostEnabled,
            sponsorBlockEnabled = state.sponsorBlockEnabled,
            onSelectQuality = { viewModel.selectQuality(it) },
            onSelectAudioTrack = { viewModel.selectAudioTrack(it) },
            onSelectSubtitleLanguage = { viewModel.selectSubtitleLanguage(it) },
            onSelectSpeed = { viewModel.setPlaybackSpeed(it) },
            onSelectBackend = { viewModel.switchBackend(it) },
            onToggleAudioOnly = { viewModel.toggleAudioOnly() },
            onToggleLooping = { viewModel.toggleLooping() },
            onToggleSkipSilence = { viewModel.toggleSkipSilence() },
            onToggleVolumeBoost = { viewModel.toggleVolumeBoost() },
            onToggleSponsorBlock = { viewModel.setSponsorBlockEnabled(it) },
            onDismiss = { showSettingsSheet = false }
        )
    }

    if (showDownloadSheet) {
        LectureDownloadSheet(
            title = state.videoTitle,
            qualityOptions = state.qualityOptions,
            downloadEntry = state.downloadEntry,
            onStartVideoDownload = { opt -> viewModel.startOfflineDownload(opt, audioOnly = false) },
            onStartAudioDownload = { viewModel.startOfflineDownload(null, audioOnly = true) },
            onSaveToDevice = { viewModel.saveDownloadToDevice() },
            onDeleteDownload = { viewModel.deleteOfflineDownload() },
            onDismiss = { showDownloadSheet = false }
        )
    }

    if (showYouTubeSignInDialog) {
        YouTubeSignInDialog(
            onDismiss = { showYouTubeSignInDialog = false },
            onSignedInAndReload = {
                showYouTubeSignInDialog = false
                iframeReloadNonce++
                viewModel.reloadStream()
            }
        )
    }

    if (showSleepTimerSheet) {
        SleepTimerSheet(
            remainingSeconds = state.sleepTimerRemainingSeconds,
            endOfVideo = state.sleepTimerEndOfVideo,
            onSelectMinutes = { mins -> viewModel.setSleepTimerMinutes(mins) },
            onSelectEndOfVideo = { viewModel.setSleepTimerEndOfVideo() },
            onCancelTimer = { viewModel.cancelSleepTimer() },
            onDismiss = { showSleepTimerSheet = false }
        )
    }
}

@Composable
private fun PlayerViewportContent(
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    activity: ComponentActivity?,
    isFullscreen: Boolean,
    iframeReloadNonce: Long,
    onToggleFullscreen: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when (val engine = state.engineMode) {
            is EngineMode.Idle, is EngineMode.Loading -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp)
                    Text(
                        text = "Connecting via ${state.preferredBackend.label}...",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }
            is EngineMode.Media3Ready -> {
                if (state.isAudioOnly) {
                    AudioOnlyCoverViewport(
                        title = state.videoTitle,
                        channelName = state.channelName,
                        thumbnailUrl = state.thumbnailUrl,
                        isPlaying = state.isPlaying,
                        skipSeconds = state.doubleTapSkipSeconds,
                        onTogglePlayPause = { viewModel.togglePlayPause() },
                        onSeekDelta = { delta -> viewModel.seekBySeconds(delta) },
                        onSwitchToVideo = { viewModel.toggleAudioOnly() }
                    )
                } else {
                    SharedMedia3Viewport(
                        exoPlayer = viewModel.getExoPlayer(),
                        fitMode = state.videoFitMode,
                        isPlaying = state.isPlaying,
                        useController = false
                    )
                    FluxVideoGestureAndHudOverlay(
                        activity = activity,
                        isPlaying = state.isPlaying,
                        isBuffering = state.isBuffering,
                        isLive = state.isLiveStream,
                        isFullscreen = isFullscreen,
                        isHolding2x = state.isTemporary2xHold,
                        effectiveSpeed = state.effectiveSpeed,
                        playbackSpeed = state.playbackSpeed,
                        selectedQualityLabel = state.selectedQualityLabel,
                        qualityOptions = state.qualityOptions,
                        videoFitMode = state.videoFitMode,
                        captionsEnabled = state.captionsEnabled,
                        subtitleTracks = state.subtitleTracks,
                        selectedSubtitleLanguage = state.selectedSubtitleLanguage,
                        isSleepTimerActive = state.isSleepTimerActive,
                        sleepTimerRemainingSeconds = state.sleepTimerRemainingSeconds,
                        sleepTimerEndOfVideo = state.sleepTimerEndOfVideo,
                        skipSeconds = state.doubleTapSkipSeconds,
                        progressFlow = viewModel.progressState,
                        captionLinesFlow = viewModel.captionLines,
                        onTogglePlayPause = { viewModel.togglePlayPause() },
                        onSeekDelta = { delta -> viewModel.seekBySeconds(delta) },
                        onSeekToSeconds = { sec -> viewModel.requestSeekToSeconds(sec) },
                        onToggleFullscreen = onToggleFullscreen,
                        onHold2xChanged = { holding -> viewModel.setTemporarySpeedHold(holding) },
                        onSelectSpeed = { viewModel.setPlaybackSpeed(it) },
                        onSelectQuality = { viewModel.selectQuality(it) },
                        onSelectFitMode = { viewModel.setVideoFitMode(it) },
                        onToggleCaptions = { viewModel.toggleCaptions() },
                        onSelectSubtitleLanguage = { viewModel.selectSubtitleLanguage(it) },
                        onSelectSleepMinutes = { viewModel.setSleepTimerMinutes(it) },
                        onSelectSleepEndOfVideo = { viewModel.setSleepTimerEndOfVideo() },
                        onCancelSleepTimer = { viewModel.cancelSleepTimer() }
                    )
                }
            }
            is EngineMode.IFrameFallback -> {
                val resumeSeekSeconds = remember(engine.videoId, iframeReloadNonce, isFullscreen) {
                    (viewModel.progressState.value.positionMs / 1000L)
                        .coerceAtLeast(state.initialSeekSeconds)
                        .toFloat()
                }
                key(engine.videoId, iframeReloadNonce) {
                    YouTubeIFrameFallbackPlayer(
                        videoId = engine.videoId,
                        playbackSpeed = state.playbackSpeed,
                        initialSeekSeconds = resumeSeekSeconds,
                        pendingSeekMs = state.pendingExternalSeekMs,
                        pendingPlayCommand = state.pendingExternalPlayCommand,
                        seekRequestNonce = state.seekRequestNonce,
                        onPositionUpdate = { posMs -> viewModel.reportExternalPosition(posMs) },
                        onDurationUpdate = { durMs -> viewModel.reportExternalDuration(durMs) },
                        onPlayingStateChanged = { playing -> viewModel.reportExternalPlayingState(playing) },
                        onSeekConsumed = { viewModel.clearPendingExternalSeek() },
                        onPlayCommandConsumed = { viewModel.clearPendingExternalPlayCommand() }
                    )
                }
            }
        }

        IsolatedSponsorBlockOverlay(
            progressFlow = viewModel.progressState,
            onUndo = { viewModel.undoLastSponsorSkip() },
            onDismiss = { viewModel.dismissSkipNotice() },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp)
        )
    }
}

@Composable
private fun LectureNotebookPane(
    state: PlayerUiState,
    progressFlow: StateFlow<PlaybackProgressState>,
    draftNoteText: String,
    onDraftChange: (String) -> Unit,
    capturedTimestampSeconds: Long,
    onCaptureTimestamp: (Long) -> Unit,
    onSaveNote: () -> Unit,
    onJumpToTimestamp: (Long) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onShareNotes: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IsolatedNoteStampRow(
                        capturedTimestampSeconds = capturedTimestampSeconds,
                        progressFlow = progressFlow,
                        onCapture = onCaptureTimestamp,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.notes.isNotEmpty()) {
                        IconButton(
                            onClick = onShareNotes,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Export notes as Markdown",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 4.dp)
                    ) {
                        if (draftNoteText.isEmpty()) {
                            Text(
                                text = "Jot down a key takeaway, code snippet, or formula...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        BasicTextField(
                            value = draftNoteText,
                            onValueChange = onDraftChange,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("timestamp_note_input")
                        )
                    }

                    Button(
                        onClick = onSaveNote,
                        enabled = draftNoteText.isNotBlank(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.onBackground,
                            contentColor = MaterialTheme.colorScheme.background
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("save_timestamp_note_button")
                    ) {
                        Text("Save", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 18.dp)
        ) {
            items(state.notes, key = { it.id }) { note ->
                TimestampedNoteRow(
                    note = note,
                    onJumpToTimestamp = { onJumpToTimestamp(note.timestampSeconds) },
                    onDelete = { onDeleteNote(note.id) }
                )
            }
        }
    }
}

@Composable
private fun LectureOverviewPane(
    state: PlayerUiState,
    progressFlow: StateFlow<PlaybackProgressState>,
    onSeekToSeconds: (Long) -> Unit,
    onToggleFollow: () -> Unit,
    onOpenChannel: () -> Unit,
    onAddToPlan: () -> Unit,
    onShareLecture: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Engagement KPIs & Quick Study Actions (Title & Download live in the Now-Playing Deck/Top Bar)
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val metaParts = buildList {
                        if (state.viewCount >= 0L) add(YouTubeExtractorService.formatCompactCount(state.viewCount, "views"))
                        if (state.uploadDateText.isNotBlank()) add(state.uploadDateText)
                        if (state.isOfflineLocalPlayback) add("Offline File")
                    }
                    if (metaParts.isNotEmpty()) {
                        Text(
                            text = metaParts.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Engagement & Study Actions: Likes | RYD Dislikes | Add to Plan | Share
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (state.likeCount >= 0L) {
                            StudioPill(
                                label = YouTubeExtractorService.formatCompactCount(state.likeCount),
                                selected = false,
                                leadingIcon = Icons.Filled.ThumbUpOffAlt,
                                onClick = {}
                            )
                        }
                        if (state.dislikeCount >= 0L) {
                            StudioPill(
                                label = YouTubeExtractorService.formatCompactCount(state.dislikeCount),
                                selected = false,
                                leadingIcon = Icons.Filled.ThumbDownOffAlt,
                                onClick = {}
                            )
                        }
                        StudioPill(
                            label = "Add to Plan",
                            selected = false,
                            leadingIcon = Icons.Outlined.CalendarToday,
                            onClick = onAddToPlan,
                            modifier = Modifier.testTag("player_add_to_plan_pill")
                        )
                        StudioPill(
                            label = "Share",
                            selected = false,
                            leadingIcon = Icons.Filled.Share,
                            onClick = onShareLecture
                        )
                    }
                }
            }
        }

        // Educator Channel Card with Follow Button
        if (state.channelName.isNotBlank()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .clickable(onClick = onOpenChannel),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CreatorInitialAvatar(
                                name = state.channelName,
                                avatarUrl = state.channelAvatarUrl,
                                size = 44.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = state.channelName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (state.channelVerified) {
                                        Icon(
                                            imageVector = Icons.Filled.Verified,
                                            contentDescription = "Verified",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                                if (state.channelSubscriberText.isNotBlank()) {
                                    Text(
                                        text = state.channelSubscriberText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onToggleFollow),
                            shape = CircleShape,
                            color = if (state.isChannelFollowed) {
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
                                    imageVector = if (state.isChannelFollowed) Icons.Filled.Check else Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = if (state.isChannelFollowed) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.background
                                    },
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (state.isChannelFollowed) "Following" else "Follow",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (state.isChannelFollowed) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.background
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Chapters (Vertical Scroll)
        if (state.chapters.isNotEmpty()) {
            item {
                IsolatedChaptersSection(
                    chapters = state.chapters,
                    progressFlow = progressFlow,
                    onSelectChapter = onSeekToSeconds,
                    maxHeightDp = 250.dp,
                    initiallyExpanded = true
                )
            }
        }

        // Lecture Description with Tappable Inline Timestamps
        if (state.description.isNotBlank()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StudioSectionLabel("Lecture Description")
                        TimestampInteractiveText(
                            rawText = state.description,
                            onSeekToSeconds = onSeekToSeconds
                        )
                        if (state.tags.isNotEmpty()) {
                            WrapChipRow(horizontalSpacing = 6.dp, verticalSpacing = 6.dp) {
                                state.tags.take(10).forEach { tag ->
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerLow
                                    ) {
                                        Text(
                                            text = "#$tag",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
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
}

@Composable
private fun LectureCommentsPane(
    state: PlayerUiState,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenReplies: (VideoCommentItem) -> Unit,
    onSeekToTimestamp: (Long) -> Unit,
    onOpenAuthorChannel: (VideoCommentItem) -> Unit
) {
    val comm = state.community
    when {
        comm.isCommentsLoading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.5.dp)
            }
        }
        comm.commentsDisabled -> {
            Box(modifier = Modifier.padding(20.dp)) {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Filled.Comment,
                    title = "Comments are turned off",
                    subtitle = "The creator has disabled comments on this lecture."
                )
            }
        }
        comm.commentsError != null && comm.comments.isEmpty() -> {
            Box(modifier = Modifier.padding(20.dp)) {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Filled.Comment,
                    title = "Could not load comments",
                    subtitle = comm.commentsError,
                    actionLabel = "Retry",
                    onAction = onRetry
                )
            }
        }
        comm.comments.isEmpty() -> {
            Box(modifier = Modifier.padding(20.dp)) {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Filled.Comment,
                    title = "No comments yet",
                    subtitle = "Viewer Q&A, errata, and pinned timestamps will appear here."
                )
            }
        }
        else -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(comm.comments, key = { it.id }) { comment ->
                    CommentItemCard(
                        comment = comment,
                        isParentHighlight = false,
                        onOpenReplies = if (comment.replyCount > 0 && comment.repliesToken != null) {
                            { onOpenReplies(comment) }
                        } else null,
                        onSeekToTimestamp = onSeekToTimestamp,
                        onOpenChannel = { onOpenAuthorChannel(comment) }
                    )
                }

                if (comm.commentsNextPageToken != null) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (comm.isMoreCommentsLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                StudioPill(
                                    label = "Load More Comments",
                                    selected = false,
                                    onClick = onLoadMore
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
private fun CommentItemCard(
    comment: VideoCommentItem,
    isParentHighlight: Boolean,
    onOpenReplies: (() -> Unit)?,
    onSeekToTimestamp: (Long) -> Unit,
    onOpenChannel: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (isParentHighlight) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CreatorInitialAvatar(
                    name = comment.authorName,
                    avatarUrl = comment.authorAvatarUrl,
                    size = 32.dp,
                    modifier = Modifier.clickable(onClick = onOpenChannel)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = comment.authorName,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (comment.authorVerified) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = "Creator/Verified",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        if (comment.isPinned) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = "Pinned",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        if (comment.isHearted) {
                            Icon(
                                imageVector = Icons.Filled.Favorite,
                                contentDescription = "Hearted by creator",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    if (comment.publishedTimeText.isNotBlank()) {
                        Text(
                            text = comment.publishedTimeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (comment.likeCount > 0L) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ThumbUpOffAlt,
                            contentDescription = "Likes",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = YouTubeExtractorService.formatCompactCount(comment.likeCount),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            TimestampInteractiveText(
                rawText = comment.text,
                onSeekToSeconds = onSeekToTimestamp
            )

            if (onOpenReplies != null && comment.replyCount > 0) {
                TextButton(
                    onClick = onOpenReplies,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = "View ${comment.replyCount} repl${if (comment.replyCount == 1) "y" else "ies"}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun TimestampInteractiveText(
    rawText: String,
    onSeekToSeconds: (Long) -> Unit
) {
    val timestamps = remember(rawText) {
        INLINE_TIMESTAMP_REGEX.findAll(rawText).map { match ->
            val h = match.groupValues[1].toLongOrNull() ?: 0L
            val m = match.groupValues[2].toLongOrNull() ?: 0L
            val s = match.groupValues[3].toLongOrNull() ?: 0L
            match.value to (h * 3600L + m * 60L + s)
        }.distinctBy { it.second }.take(12).toList()
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = rawText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (timestamps.isNotEmpty()) {
            WrapChipRow(horizontalSpacing = 6.dp, verticalSpacing = 6.dp) {
                timestamps.forEach { (label, secs) ->
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onSeekToSeconds(secs) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LectureUpNextPane(
    state: PlayerUiState,
    onOpenVideo: (String, Long) -> Unit,
    onOpenRelated: (CachedVideoEntity) -> Unit,
    onToggleRelatedQueue: (CachedVideoEntity) -> Unit
) {
    val otherQueued = remember(state.queuedVideos, state.videoId) {
        state.queuedVideos.filter { it.videoId != state.videoId }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (otherQueued.isNotEmpty()) {
            item {
                StudioSectionLabel("Your Study Queue (${otherQueued.size})")
            }
            items(otherQueued, key = { "upq_${it.videoId}" }) { vid ->
                CompactUpNextVideoCard(
                    video = vid,
                    onPlay = { onOpenVideo(vid.videoId, vid.lastWatchedPositionMs / 1000L) },
                    onToggleQueue = { onToggleRelatedQueue(vid) }
                )
            }
        }

        if (state.relatedVideos.isNotEmpty()) {
            item {
                StudioSectionLabel("Related Full-Length Lectures (Zero Shorts)")
            }
            items(state.relatedVideos, key = { "rel_${it.videoId}" }) { rel ->
                CompactUpNextVideoCard(
                    video = rel,
                    onPlay = { onOpenRelated(rel) },
                    onToggleQueue = { onToggleRelatedQueue(rel) }
                )
            }
        }

        if (otherQueued.isEmpty() && state.relatedVideos.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.SkipNext,
                    title = "Queue is clear",
                    subtitle = "Bookmark lectures from your Home feed or Search to build a focused study playlist."
                )
            }
        }
    }
}

@Composable
private fun CompactUpNextVideoCard(
    video: CachedVideoEntity,
    onPlay: () -> Unit,
    onToggleQueue: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onPlay),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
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
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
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
                if (video.channelName.isNotBlank()) {
                    Text(
                        text = video.channelName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onToggleQueue,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (video.isQueued) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = "Toggle queue",
                    tint = if (video.isQueued) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun IsolatedPositionReadout(
    progressFlow: StateFlow<PlaybackProgressState>,
    isLive: Boolean
) {
    val progress by progressFlow.collectAsStateWithLifecycle()
    val text = if (isLive) {
        "● LIVE"
    } else {
        val posText = formatTimestampSeconds(progress.positionMs / 1000L)
        val durText = if (progress.durationMs > 0L) " / ${formatTimestampSeconds(progress.durationMs / 1000L)}" else ""
        "$posText$durText"
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold
        ),
        color = if (isLive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun IsolatedSponsorBlockOverlay(
    progressFlow: StateFlow<PlaybackProgressState>,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress by progressFlow.collectAsStateWithLifecycle()
    SponsorBlockSkipBanner(
        notice = progress.recentSkipNotice,
        onUndo = onUndo,
        onDismiss = onDismiss,
        modifier = modifier
    )
}

@Composable
private fun IsolatedChaptersSection(
    chapters: List<com.example.data.extractor.VideoChapter>,
    progressFlow: StateFlow<PlaybackProgressState>,
    onSelectChapter: (Long) -> Unit,
    maxHeightDp: androidx.compose.ui.unit.Dp = 220.dp,
    initiallyExpanded: Boolean = true
) {
    val progress by progressFlow.collectAsStateWithLifecycle()
    ChaptersStrip(
        chapters = chapters,
        activeChapterIndex = progress.activeChapterIndex,
        onSelectChapter = onSelectChapter,
        maxHeightDp = maxHeightDp,
        initiallyExpanded = initiallyExpanded
    )
}

@Composable
private fun IsolatedNoteStampRow(
    capturedTimestampSeconds: Long,
    progressFlow: StateFlow<PlaybackProgressState>,
    onCapture: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val progress by progressFlow.collectAsStateWithLifecycle()
    val liveSec = progress.positionMs / 1000L
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier
                .clip(CircleShape)
                .testTag("capture_timestamp_button")
                .clickable { onCapture(liveSec) },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.BookmarkAdd,
                    contentDescription = "Capture timestamp",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Stamp ${formatTimestampSeconds(capturedTimestampSeconds)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Text(
            text = "At ${formatTimestampSeconds(liveSec)}",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TimestampedNoteRow(
    note: VideoNoteEntity,
    onJumpToTimestamp: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onJumpToTimestamp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = formatTimestampSeconds(note.timestampSeconds),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = note.noteText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete note",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun SharedMedia3Viewport(
    exoPlayer: ExoPlayer,
    fitMode: VideoFitMode,
    isPlaying: Boolean,
    useController: Boolean
) {
    val resizeMode = when (fitMode) {
        VideoFitMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        VideoFitMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        VideoFitMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                player = exoPlayer
                this.useController = useController
                this.resizeMode = resizeMode
                this.keepScreenOn = isPlaying
                this.subtitleView?.visibility = android.view.View.GONE
            }
        },
        update = { view ->
            if (view.player != exoPlayer) {
                view.player = exoPlayer
            }
            view.useController = useController
            view.resizeMode = resizeMode
            view.keepScreenOn = isPlaying
            view.subtitleView?.visibility = android.view.View.GONE
        },
        onRelease = { view ->
            view.keepScreenOn = false
            view.player = null
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun YouTubeIFrameFallbackPlayer(
    videoId: String,
    playbackSpeed: Float,
    initialSeekSeconds: Float,
    pendingSeekMs: Long?,
    pendingPlayCommand: Boolean?,
    seekRequestNonce: Long,
    onPositionUpdate: (Long) -> Unit,
    onDurationUpdate: (Long) -> Unit,
    onPlayingStateChanged: (Boolean) -> Unit,
    onSeekConsumed: () -> Unit,
    onPlayCommandConsumed: () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var activePlayer by remember { mutableStateOf<YouTubePlayer?>(null) }

    LaunchedEffect(playbackSpeed, activePlayer) {
        val player = activePlayer ?: return@LaunchedEffect
        val rate = when {
            playbackSpeed >= 1.9f -> PlayerConstants.PlaybackRate.RATE_2
            playbackSpeed >= 1.4f -> PlayerConstants.PlaybackRate.RATE_1_5
            playbackSpeed >= 1.15f -> PlayerConstants.PlaybackRate.RATE_1_25
            playbackSpeed <= 0.6f -> PlayerConstants.PlaybackRate.RATE_0_5
            else -> PlayerConstants.PlaybackRate.RATE_1
        }
        player.setPlaybackRate(rate)
    }

    LaunchedEffect(seekRequestNonce, activePlayer) {
        val player = activePlayer ?: return@LaunchedEffect
        pendingSeekMs?.let { targetMs ->
            player.seekTo(targetMs / 1000f)
            onSeekConsumed()
        }
        pendingPlayCommand?.let { shouldPlay ->
            if (shouldPlay) player.play() else player.pause()
            onPlayCommandConsumed()
        }
    }

    AndroidView(
        factory = { ctx ->
            runCatching { CookieManager.getInstance().setAcceptCookie(true) }
            YouTubePlayerView(ctx).apply {
                lifecycleOwner.lifecycle.addObserver(this)
                enableAutomaticInitialization = false
                val options = IFramePlayerOptions.Builder(ctx)
                    .controls(1)
                    .rel(0)
                    .ivLoadPolicy(3)
                    .ccLoadPolicy(0)
                    .origin("https://www.youtube-nocookie.com")
                    .build()
                initialize(
                    object : AbstractYouTubePlayerListener() {
                        override fun onReady(youTubePlayer: YouTubePlayer) {
                            activePlayer = youTubePlayer
                            youTubePlayer.loadVideo(videoId, initialSeekSeconds)
                        }

                        override fun onCurrentSecond(youTubePlayer: YouTubePlayer, second: Float) {
                            onPositionUpdate((second * 1000f).toLong())
                        }

                        override fun onVideoDuration(youTubePlayer: YouTubePlayer, duration: Float) {
                            if (duration > 0f) {
                                onDurationUpdate((duration * 1000f).toLong())
                            }
                        }

                        override fun onStateChange(
                            youTubePlayer: YouTubePlayer,
                            state: PlayerConstants.PlayerState
                        ) {
                            when (state) {
                                PlayerConstants.PlayerState.PLAYING -> onPlayingStateChanged(true)
                                PlayerConstants.PlayerState.PAUSED,
                                PlayerConstants.PlayerState.ENDED -> onPlayingStateChanged(false)
                                else -> Unit
                            }
                        }
                    },
                    options
                )
            }
        },
        onRelease = { view ->
            lifecycleOwner.lifecycle.removeObserver(view)
            view.release()
        },
        modifier = Modifier.fillMaxSize()
    )
}

private tailrec fun Context.findComponentActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findComponentActivity()
    else -> null
}

@Composable
private fun LectureTranscriptPane(
    state: PlayerUiState,
    progressFlow: StateFlow<PlaybackProgressState>,
    onSearchQueryChange: (String) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onRetry: () -> Unit,
    onSeekToSeconds: (Long) -> Unit
) {
    val progress by progressFlow.collectAsStateWithLifecycle()
    val currentSec = (progress.positionMs / 1000L).coerceAtLeast(0L)
    val transcript = state.transcript
    val query = transcript.searchQuery.trim()
    var autoScrollEnabled by remember { mutableStateOf(true) }
    val listState = rememberLazyListState()

    val filteredCues = remember(transcript.cues, query) {
        if (query.isBlank()) {
            transcript.cues
        } else {
            transcript.cues.filter { it.text.contains(query, ignoreCase = true) }
        }
    }

    val activeCueIndex = remember(transcript.cues, currentSec) {
        val exact = transcript.cues.firstOrNull {
            currentSec in it.startSeconds..it.endSeconds
        }
        val fallback = exact ?: transcript.cues.lastOrNull {
            currentSec >= it.startSeconds && (currentSec - it.endSeconds) <= 6L
        }
        fallback?.index ?: -1
    }

    LaunchedEffect(activeCueIndex, autoScrollEnabled, query) {
        if (autoScrollEnabled && query.isBlank() && activeCueIndex >= 0) {
            val itemPos = filteredCues.indexOfFirst { it.index == activeCueIndex }
            if (itemPos >= 0) {
                runCatching {
                    listState.animateScrollToItem((itemPos - 1).coerceAtLeast(0))
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Keyword Search Input Bar
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (transcript.searchQuery.isEmpty()) {
                        Text(
                            text = "Search inside transcript (e.g. key terms, formulas)...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = transcript.searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("transcript_search_input")
                    )
                }
                if (transcript.searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear transcript search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Controls Strip: Sync toggle, match count, subtitle language switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StudioPill(
                label = if (autoScrollEnabled) "Auto-scroll On" else "Auto-scroll Off",
                selected = autoScrollEnabled,
                leadingIcon = Icons.Filled.MyLocation,
                onClick = { autoScrollEnabled = !autoScrollEnabled },
                modifier = Modifier.testTag("transcript_autoscroll_pill")
            )
            if (query.isNotBlank() && transcript.cues.isNotEmpty()) {
                StudioPill(
                    label = "${filteredCues.size} match${if (filteredCues.size == 1) "" else "es"}",
                    selected = true,
                    onClick = {}
                )
            }
            if (state.subtitleTracks.size > 1) {
                state.subtitleTracks.take(6).forEach { track ->
                    val isActiveTrack = transcript.activeTrackLanguage.equals(
                        track.languageCode,
                        ignoreCase = true
                    )
                    StudioPill(
                        label = track.label,
                        selected = isActiveTrack,
                        onClick = { onSelectLanguage(track.languageCode) }
                    )
                }
            } else if (transcript.activeTrackLabel.isNotBlank()) {
                StudioPill(
                    label = transcript.activeTrackLabel,
                    selected = false,
                    onClick = {}
                )
            }
        }

        when {
            transcript.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(strokeWidth = 2.5.dp)
                        Text(
                            text = "Loading clickable transcript...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            transcript.errorMessage != null && transcript.cues.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EmptyStateCard(
                            icon = Icons.Filled.ClosedCaption,
                            title = "Transcript Unavailable",
                            subtitle = transcript.errorMessage
                        )
                        if (state.subtitleTracks.isNotEmpty()) {
                            TextButton(onClick = onRetry) {
                                Text("Retry loading transcript")
                            }
                        }
                    }
                }
            }

            filteredCues.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateCard(
                        icon = Icons.Outlined.SearchOff,
                        title = "No matching lines",
                        subtitle = "No spoken dialogue matched \"$query\"."
                    )
                }
            }

            else -> {
                val highlightBg = MaterialTheme.colorScheme.primaryContainer
                val highlightFg = MaterialTheme.colorScheme.onPrimaryContainer
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(filteredCues, key = { it.index }) { cue ->
                        TranscriptCueRow(
                            cue = cue,
                            isActive = cue.index == activeCueIndex,
                            searchQuery = query,
                            highlightBg = highlightBg,
                            highlightFg = highlightFg,
                            onClick = { onSeekToSeconds(cue.startSeconds) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TranscriptCueRow(
    cue: TranscriptCue,
    isActive: Boolean,
    searchQuery: String,
    highlightBg: Color,
    highlightFg: Color,
    onClick: () -> Unit
) {
    val annotatedText = remember(cue.text, searchQuery, highlightBg, highlightFg) {
        if (searchQuery.isBlank()) {
            buildAnnotatedString { append(cue.text) }
        } else {
            buildAnnotatedString {
                var startIdx = 0
                val lowerText = cue.text.lowercase()
                val lowerQuery = searchQuery.lowercase()
                while (startIdx < cue.text.length) {
                    val matchIdx = lowerText.indexOf(lowerQuery, startIdx)
                    if (matchIdx < 0) {
                        append(cue.text.substring(startIdx))
                        break
                    }
                    if (matchIdx > startIdx) {
                        append(cue.text.substring(startIdx, matchIdx))
                    }
                    withStyle(
                        SpanStyle(
                            background = highlightBg,
                            color = highlightFg,
                            fontWeight = FontWeight.SemiBold
                        )
                    ) {
                        append(cue.text.substring(matchIdx, matchIdx + searchQuery.length))
                    }
                    startIdx = matchIdx + searchQuery.length
                }
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .testTag("transcript_cue_${cue.index}")
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isActive) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = CircleShape,
                color = if (isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
            ) {
                Text(
                    text = formatTimestampSeconds(cue.startSeconds),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = if (isActive) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Text(
                text = annotatedText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
