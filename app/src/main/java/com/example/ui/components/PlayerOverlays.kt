package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioManager
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.extractor.AudioTrackOption
import com.example.data.extractor.StreamSourceType
import com.example.data.extractor.SubtitleTrackOption
import com.example.data.extractor.VideoChapter
import com.example.data.extractor.VideoQualityOption
import com.example.data.local.PlaybackBackend
import com.example.data.local.VideoFitMode
import com.example.data.local.entity.DownloadStatus
import com.example.data.local.entity.DownloadedLectureEntity
import com.example.playback.PlaybackProgressState
import com.example.playback.SkippedSegmentNotice
import com.example.ui.theme.AudioCoverButtonBg
import com.example.ui.theme.AudioCoverOverlayHigh
import com.example.ui.theme.AudioCoverOverlayLow
import com.example.ui.theme.AudioCoverSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MediaHudBackdrop
import com.example.ui.theme.MediaHudBackdropDeep
import com.example.ui.theme.MediaHudBackdropSoft
import com.example.ui.theme.MediaHudCaptionActive
import com.example.ui.theme.MediaHudCaptionIdle
import com.example.ui.theme.MediaScrimBottom
import com.example.ui.theme.MediaScrimMid
import com.example.ui.theme.MediaScrimTop
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

private enum class ActiveHudMenu {
    NONE,
    SPEED,
    QUALITY,
    FIT,
    CAPTIONS,
    SLEEP
}

/**
 * FluxTube `2 : 1 : 2` Video Gesture Arena + Native Compose Player HUD with inline floating pill selectors!
 * - Center 20%: Single-tap toggles HUD controls immediately (zero 300ms double-tap lag).
 * - Left 40%: Double-tap rewinds, vertical swipe adjusts Screen Brightness.
 * - Right 40%: Double-tap fast-forwards, vertical swipe adjusts Device Volume.
 * - Hold-press anywhere: Temporary 2x playback speed boost with floating pill indicator.
 * - Inline HUD Pill Tray: Speed, Quality, Fit/Fill/Zoom, CC Language, and Sleep Timer expand directly inside the frame.
 */
@Composable
fun FluxVideoGestureAndHudOverlay(
    activity: ComponentActivity?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isLive: Boolean,
    isFullscreen: Boolean,
    isHolding2x: Boolean,
    effectiveSpeed: Float,
    playbackSpeed: Float,
    selectedQualityLabel: String,
    qualityOptions: List<VideoQualityOption>,
    videoFitMode: VideoFitMode,
    captionsEnabled: Boolean,
    subtitleTracks: List<SubtitleTrackOption>,
    selectedSubtitleLanguage: String?,
    isSleepTimerActive: Boolean,
    sleepTimerRemainingSeconds: Long?,
    sleepTimerEndOfVideo: Boolean,
    skipSeconds: Int,
    progressFlow: StateFlow<PlaybackProgressState>,
    captionLinesFlow: StateFlow<List<String>>,
    onTogglePlayPause: () -> Unit,
    onSeekDelta: (Int) -> Unit,
    onSeekToSeconds: (Long) -> Unit,
    onToggleFullscreen: () -> Unit,
    onHold2xChanged: (Boolean) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSelectQuality: (VideoQualityOption) -> Unit,
    onSelectFitMode: (VideoFitMode) -> Unit,
    onToggleCaptions: () -> Unit,
    onSelectSubtitleLanguage: (String?) -> Unit,
    onSelectSleepMinutes: (Int) -> Unit,
    onSelectSleepEndOfVideo: () -> Unit,
    onCancelSleepTimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    var controlsVisible by remember { mutableStateOf(false) }
    var controlsLocked by remember { mutableStateOf(false) }
    var activeHudMenu by remember { mutableStateOf(ActiveHudMenu.NONE) }
    var activeDirection by remember { mutableIntStateOf(0) } // -1 rewind, 1 forward, 0 none
    var accumulatedSkipSec by remember { mutableIntStateOf(0) }
    var pulseNonce by remember { mutableIntStateOf(0) }
    var interactionNonce by remember { mutableIntStateOf(0) }

    // Brightness / Volume swipe HUD feedback
    var swipeIndicatorMode by remember { mutableIntStateOf(0) } // 1 = brightness, 2 = volume
    var swipeIndicatorFraction by remember { mutableFloatStateOf(0.5f) }
    var swipeNonce by remember { mutableIntStateOf(0) }

    // Auto-hide HUD after 3.2s (or 6.5s while an inline pill tray is open)
    LaunchedEffect(controlsVisible, isPlaying, interactionNonce, activeHudMenu) {
        if (!controlsVisible) {
            activeHudMenu = ActiveHudMenu.NONE
        } else if (isPlaying) {
            delay(if (activeHudMenu != ActiveHudMenu.NONE) 6500L else 3200L)
            controlsVisible = false
            activeHudMenu = ActiveHudMenu.NONE
        }
    }

    // Reset accumulating double-tap seek counter after 700ms
    LaunchedEffect(pulseNonce) {
        if (pulseNonce > 0) {
            delay(700L)
            activeDirection = 0
            accumulatedSkipSec = 0
        }
    }

    LaunchedEffect(swipeNonce) {
        if (swipeNonce > 0) {
            delay(850L)
            swipeIndicatorMode = 0
        }
    }

    fun triggerSeek(direction: Int) {
        if (controlsLocked || isLive) return
        if (activeDirection == direction) {
            accumulatedSkipSec += skipSeconds
        } else {
            activeDirection = direction
            accumulatedSkipSec = skipSeconds
        }
        pulseNonce++
        onSeekDelta(direction * skipSeconds)
    }

    fun adjustBrightnessByDelta(deltaNormalized: Float) {
        if (controlsLocked) return
        val win = activity?.window ?: return
        val lp = win.attributes
        val current = if (lp.screenBrightness < 0f) 0.5f else lp.screenBrightness
        val next = (current + deltaNormalized).coerceIn(0.04f, 1.0f)
        lp.screenBrightness = next
        win.attributes = lp
        swipeIndicatorMode = 1
        swipeIndicatorFraction = next
        swipeNonce++
    }

    var virtualVolume by remember {
        val maxV = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
        val curV = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 8
        mutableFloatStateOf((curV.toFloat() / maxV.toFloat()).coerceIn(0f, 1f))
    }

    fun adjustVolumeByDelta(deltaNormalized: Float) {
        if (controlsLocked) return
        val am = audioManager ?: return
        val maxV = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        virtualVolume = (virtualVolume + deltaNormalized).coerceIn(0f, 1f)
        val targetStep = (virtualVolume * maxV).toInt().coerceIn(0, maxV)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
        swipeIndicatorMode = 2
        swipeIndicatorFraction = virtualVolume
        swipeNonce++
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 2 : 1 : 2 Gesture Arena Layer (FluxTube pattern)
        Row(modifier = Modifier.fillMaxSize()) {
            // Left 40%: Rewind double-tap + Brightness vertical drag + Hold 2x + Single-tap HUD
            Box(
                modifier = Modifier
                    .weight(2f)
                    .fillMaxHeight()
                    .pointerInput(skipSeconds, controlsLocked) {
                        detectTapGestures(
                            onTap = {
                                controlsVisible = !controlsVisible
                                interactionNonce++
                            },
                            onDoubleTap = { triggerSeek(-1) },
                            onLongPress = {
                                if (!controlsLocked) {
                                    onHold2xChanged(true)
                                }
                            },
                            onPress = {
                                tryAwaitRelease()
                                onHold2xChanged(false)
                            }
                        )
                    }
                    .pointerInput(controlsLocked) {
                        detectVerticalDragGestures { change, dragAmount ->
                            change.consume()
                            val norm = -dragAmount / (size.height * 0.75f).coerceAtLeast(120f)
                            adjustBrightnessByDelta(norm)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = activeDirection == -1,
                    enter = fadeIn() + scaleIn(initialScale = 0.8f, animationSpec = spring(stiffness = Spring.StiffnessMedium)),
                    exit = fadeOut() + scaleOut(targetScale = 1.08f)
                ) {
                    Surface(shape = CircleShape, color = MediaHudBackdrop) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FastRewind,
                                contentDescription = "Rewind",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "-${accumulatedSkipSec}s",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Center 20%: Instant zero-lag single-tap HUD toggle + Hold 2x
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(controlsLocked) {
                        detectTapGestures(
                            onTap = {
                                controlsVisible = !controlsVisible
                                interactionNonce++
                            },
                            onLongPress = {
                                if (!controlsLocked) {
                                    onHold2xChanged(true)
                                }
                            },
                            onPress = {
                                tryAwaitRelease()
                                onHold2xChanged(false)
                            }
                        )
                    }
            )

            // Right 40%: Fast-forward double-tap + Volume vertical drag + Hold 2x + Single-tap HUD
            Box(
                modifier = Modifier
                    .weight(2f)
                    .fillMaxHeight()
                    .pointerInput(skipSeconds, controlsLocked) {
                        detectTapGestures(
                            onTap = {
                                controlsVisible = !controlsVisible
                                interactionNonce++
                            },
                            onDoubleTap = { triggerSeek(1) },
                            onLongPress = {
                                if (!controlsLocked) {
                                    onHold2xChanged(true)
                                }
                            },
                            onPress = {
                                tryAwaitRelease()
                                onHold2xChanged(false)
                            }
                        )
                    }
                    .pointerInput(controlsLocked) {
                        detectVerticalDragGestures { change, dragAmount ->
                            change.consume()
                            val norm = -dragAmount / (size.height * 0.75f).coerceAtLeast(120f)
                            adjustVolumeByDelta(norm)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = activeDirection == 1,
                    enter = fadeIn() + scaleIn(initialScale = 0.8f, animationSpec = spring(stiffness = Spring.StiffnessMedium)),
                    exit = fadeOut() + scaleOut(targetScale = 1.08f)
                ) {
                    Surface(shape = CircleShape, color = MediaHudBackdrop) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "+${accumulatedSkipSec}s",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = Color.White
                            )
                            Icon(
                                imageVector = Icons.Filled.FastForward,
                                contentDescription = "Forward",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Hold-for-2x Floating Indicator Pill
        AnimatedVisibility(
            visible = isHolding2x,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp)
        ) {
            Surface(shape = CircleShape, color = MediaHudBackdrop) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.FastForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.1f", effectiveSpeed)}x Speed",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White
                    )
                }
            }
        }

        // Swipe Brightness / Volume Pill Indicator
        AnimatedVisibility(
            visible = swipeIndicatorMode != 0,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 14.dp)
        ) {
            Surface(shape = CircleShape, color = MediaHudBackdrop) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (swipeIndicatorMode == 1) Icons.Filled.Brightness6 else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    LinearProgressIndicator(
                        progress = { swipeIndicatorFraction },
                        modifier = Modifier
                            .width(72.dp)
                            .height(4.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.White.copy(alpha = 0.25f)
                    )
                    Text(
                        text = "${(swipeIndicatorFraction * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = Color.White
                    )
                }
            }
        }

        // Buffering Spinner when HUD is hidden
        if (isBuffering && !controlsVisible) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.5.dp,
                modifier = Modifier
                    .size(36.dp)
                    .align(Alignment.Center)
            )
        }

        // Live Compose Closed Captions (powered by Media3 CueGroup + SingleSampleMediaSource)
        if (captionsEnabled) {
            IsolatedCaptionOverlay(
                captionLinesFlow = captionLinesFlow,
                isFullscreen = isFullscreen,
                controlsVisible = controlsVisible,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        start = 20.dp,
                        end = 20.dp,
                        bottom = when {
                            controlsVisible && isFullscreen -> 74.dp
                            controlsVisible -> 52.dp
                            isFullscreen -> 24.dp
                            else -> 12.dp
                        }
                    )
            )
        }

        // FluxTube Clean Player Controls HUD with Cinematic Gradient Scrim
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to MediaScrimTop,
                            0.45f to MediaScrimMid,
                            1.0f to MediaScrimBottom
                        )
                    )
                    .then(
                        if (isFullscreen) Modifier.windowInsetsPadding(WindowInsets.displayCutout)
                        else Modifier
                    )
            ) {
                // Top Bar inside Video HUD: Lock on left + Quick Pills + Inline Floating Pill Tray
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    controlsLocked = !controlsLocked
                                    if (controlsLocked) activeHudMenu = ActiveHudMenu.NONE
                                    interactionNonce++
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MediaHudBackdropSoft
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (controlsLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                        contentDescription = if (controlsLocked) "Unlock controls" else "Lock controls",
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    if (controlsLocked) {
                                        Text(
                                            text = "Locked",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        if (!controlsLocked) {
                            Row(
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (subtitleTracks.isNotEmpty()) {
                                    HudActionPill(
                                        label = if (captionsEnabled && !selectedSubtitleLanguage.isNullOrBlank()) {
                                            "CC · ${selectedSubtitleLanguage.take(3).uppercase()}"
                                        } else {
                                            "CC"
                                        },
                                        icon = Icons.Filled.ClosedCaption,
                                        active = captionsEnabled,
                                        onClick = {
                                            interactionNonce++
                                            onToggleCaptions()
                                        },
                                        modifier = Modifier.testTag("hud_captions_button")
                                    )
                                    if (subtitleTracks.size > 1) {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .testTag("hud_captions_lang_button")
                                                .clickable {
                                                    interactionNonce++
                                                    activeHudMenu = if (activeHudMenu == ActiveHudMenu.CAPTIONS) {
                                                        ActiveHudMenu.NONE
                                                    } else {
                                                        ActiveHudMenu.CAPTIONS
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Surface(
                                                modifier = Modifier.size(30.dp),
                                                shape = CircleShape,
                                                color = if (activeHudMenu == ActiveHudMenu.CAPTIONS) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MediaHudBackdropSoft
                                                }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Filled.KeyboardArrowDown,
                                                        contentDescription = "Choose subtitle language",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                HudActionPill(
                                    label = formatCompactSpeed(playbackSpeed),
                                    icon = Icons.Filled.Speed,
                                    active = playbackSpeed != 1.0f || activeHudMenu == ActiveHudMenu.SPEED,
                                    onClick = {
                                        interactionNonce++
                                        activeHudMenu = if (activeHudMenu == ActiveHudMenu.SPEED) {
                                            ActiveHudMenu.NONE
                                        } else {
                                            ActiveHudMenu.SPEED
                                        }
                                    },
                                    modifier = Modifier.testTag("hud_speed_button")
                                )

                                if (qualityOptions.isNotEmpty()) {
                                    HudActionPill(
                                        label = formatCompactQuality(selectedQualityLabel),
                                        icon = null,
                                        active = activeHudMenu == ActiveHudMenu.QUALITY,
                                        onClick = {
                                            interactionNonce++
                                            activeHudMenu = if (activeHudMenu == ActiveHudMenu.QUALITY) {
                                                ActiveHudMenu.NONE
                                            } else {
                                                ActiveHudMenu.QUALITY
                                            }
                                        },
                                        modifier = Modifier.testTag("hud_quality_button")
                                    )
                                }

                                HudActionPill(
                                    label = videoFitMode.label,
                                    icon = Icons.Filled.AspectRatio,
                                    active = videoFitMode != VideoFitMode.FIT || activeHudMenu == ActiveHudMenu.FIT,
                                    onClick = {
                                        interactionNonce++
                                        activeHudMenu = if (activeHudMenu == ActiveHudMenu.FIT) {
                                            ActiveHudMenu.NONE
                                        } else {
                                            ActiveHudMenu.FIT
                                        }
                                    },
                                    modifier = Modifier.testTag("hud_fit_mode_button")
                                )

                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .testTag("hud_sleep_timer_button")
                                        .clickable {
                                            interactionNonce++
                                            activeHudMenu = if (activeHudMenu == ActiveHudMenu.SLEEP) {
                                                ActiveHudMenu.NONE
                                            } else {
                                                ActiveHudMenu.SLEEP
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        modifier = Modifier.size(32.dp),
                                        shape = CircleShape,
                                        color = if (isSleepTimerActive || activeHudMenu == ActiveHudMenu.SLEEP) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.92f)
                                        } else {
                                            MediaHudBackdropSoft
                                        }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.Bedtime,
                                                contentDescription = "Sleep Timer",
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Inline Floating Pill Tray (replaces full-screen/tall bottom sheets)
                    AnimatedVisibility(
                        visible = activeHudMenu != ActiveHudMenu.NONE && !controlsLocked,
                        enter = fadeIn() + slideInVertically { -it / 3 },
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MediaHudBackdropDeep,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                            modifier = Modifier.testTag("hud_inline_pill_tray")
                        ) {
                            Row(
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                when (activeHudMenu) {
                                    ActiveHudMenu.SPEED -> {
                                        listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f).forEach { spd ->
                                            val label = formatCompactSpeed(spd)
                                            HudSubMenuPill(
                                                label = label,
                                                selected = kotlin.math.abs(playbackSpeed - spd) < 0.02f,
                                                onClick = {
                                                    interactionNonce++
                                                    onSelectSpeed(spd)
                                                    activeHudMenu = ActiveHudMenu.NONE
                                                },
                                                modifier = Modifier.testTag("hud_speed_pill_$label")
                                            )
                                        }
                                    }
                                    ActiveHudMenu.QUALITY -> {
                                        qualityOptions.forEach { option ->
                                            val compact = if (option.fps > 30 && !option.label.contains("p60")) {
                                                "${formatCompactQuality(option.label)}60"
                                            } else {
                                                formatCompactQuality(option.label)
                                            }
                                            HudSubMenuPill(
                                                label = compact,
                                                selected = option.label == selectedQualityLabel,
                                                onClick = {
                                                    interactionNonce++
                                                    onSelectQuality(option)
                                                    activeHudMenu = ActiveHudMenu.NONE
                                                },
                                                modifier = Modifier.testTag("hud_quality_pill_${option.label}")
                                            )
                                        }
                                    }
                                    ActiveHudMenu.FIT -> {
                                        VideoFitMode.entries.forEach { mode ->
                                            HudSubMenuPill(
                                                label = mode.label,
                                                selected = videoFitMode == mode,
                                                onClick = {
                                                    interactionNonce++
                                                    onSelectFitMode(mode)
                                                    activeHudMenu = ActiveHudMenu.NONE
                                                },
                                                modifier = Modifier.testTag("hud_fit_pill_${mode.name}")
                                            )
                                        }
                                    }
                                    ActiveHudMenu.CAPTIONS -> {
                                        HudSubMenuPill(
                                            label = "Off",
                                            selected = !captionsEnabled,
                                            onClick = {
                                                interactionNonce++
                                                onSelectSubtitleLanguage(null)
                                                activeHudMenu = ActiveHudMenu.NONE
                                            },
                                            modifier = Modifier.testTag("hud_cc_pill_off")
                                        )
                                        subtitleTracks.forEach { track ->
                                            val selected = captionsEnabled &&
                                                track.languageCode.equals(selectedSubtitleLanguage, ignoreCase = true)
                                            HudSubMenuPill(
                                                label = track.label,
                                                selected = selected,
                                                onClick = {
                                                    interactionNonce++
                                                    onSelectSubtitleLanguage(track.languageCode)
                                                    activeHudMenu = ActiveHudMenu.NONE
                                                },
                                                modifier = Modifier.testTag("hud_cc_pill_${track.languageCode}")
                                            )
                                        }
                                    }
                                    ActiveHudMenu.SLEEP -> {
                                        HudSubMenuPill(
                                            label = "Off",
                                            selected = !isSleepTimerActive,
                                            onClick = {
                                                interactionNonce++
                                                onCancelSleepTimer()
                                                activeHudMenu = ActiveHudMenu.NONE
                                            },
                                            modifier = Modifier.testTag("hud_sleep_pill_off")
                                        )
                                        listOf(15, 30, 45, 60).forEach { mins ->
                                            val selected = !sleepTimerEndOfVideo &&
                                                sleepTimerRemainingSeconds != null &&
                                                kotlin.math.abs((sleepTimerRemainingSeconds / 60L) - mins) <= 1
                                            HudSubMenuPill(
                                                label = "${mins}m",
                                                selected = selected,
                                                onClick = {
                                                    interactionNonce++
                                                    onSelectSleepMinutes(mins)
                                                    activeHudMenu = ActiveHudMenu.NONE
                                                },
                                                modifier = Modifier.testTag("hud_sleep_pill_${mins}m")
                                            )
                                        }
                                        HudSubMenuPill(
                                            label = "End",
                                            selected = sleepTimerEndOfVideo,
                                            onClick = {
                                                interactionNonce++
                                                onSelectSleepEndOfVideo()
                                                activeHudMenu = ActiveHudMenu.NONE
                                            },
                                            modifier = Modifier.testTag("hud_sleep_pill_end")
                                        )
                                    }
                                    ActiveHudMenu.NONE -> Unit
                                }
                            }
                        }
                    }
                }

                if (!controlsLocked) {
                    // Center Transport Controls: Rewind | Play/Pause | Forward
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(28.dp)
                    ) {
                        if (!isLive) {
                            Surface(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        interactionNonce++
                                        triggerSeek(-1)
                                    },
                                shape = CircleShape,
                                color = MediaHudBackdropSoft.copy(alpha = 0.55f)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.FastRewind,
                                        contentDescription = "Rewind",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .testTag("hud_play_pause_button")
                                .clickable {
                                    interactionNonce++
                                    onTogglePlayPause()
                                },
                            shape = CircleShape,
                            color = MediaHudBackdrop
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isBuffering) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(26.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                        tint = Color.White,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                        }

                        if (!isLive) {
                            Surface(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        interactionNonce++
                                        triggerSeek(1)
                                    },
                                shape = CircleShape,
                                color = MediaHudBackdropSoft.copy(alpha = 0.55f)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.FastForward,
                                        contentDescription = "Forward",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Bar inside Video HUD (Timestamp + Fullscreen scrubber + Fullscreen Toggle)
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isFullscreen && !isLive) {
                            HudCompactScrubber(
                                progressFlow = progressFlow,
                                onSeekToSeconds = { sec ->
                                    interactionNonce++
                                    onSeekToSeconds(sec)
                                }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HudTimestampBadge(progressFlow = progressFlow, isLive = isLive)

                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .testTag("player_fullscreen_toggle")
                                    .clickable {
                                        interactionNonce++
                                        onToggleFullscreen()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    modifier = Modifier.size(36.dp),
                                    shape = CircleShape,
                                    color = MediaHudBackdropSoft
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                            contentDescription = if (isFullscreen) "Exit Fullscreen" else "Fullscreen",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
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
private fun IsolatedCaptionOverlay(
    captionLinesFlow: StateFlow<List<String>>,
    isFullscreen: Boolean,
    controlsVisible: Boolean,
    modifier: Modifier = Modifier
) {
    val lines by captionLinesFlow.collectAsStateWithLifecycle()
    if (lines.isEmpty()) return

    val captionText = remember(lines) { lines.joinToString("\n") }
    Surface(
        modifier = modifier.testTag("live_video_captions_overlay"),
        shape = MaterialTheme.shapes.small,
        color = if (controlsVisible) MediaHudCaptionActive else MediaHudCaptionIdle
    ) {
        Text(
            text = captionText,
            style = if (isFullscreen) {
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium)
            } else {
                MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
            },
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoFitModePickerSheet(
    currentFitMode: VideoFitMode,
    onSelectFitMode: (VideoFitMode) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Screen Fit",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Adjust how the lecture fits the player viewport",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close")
                }
            }

            val descriptions = mapOf(
                VideoFitMode.FIT to "Show complete frame with no cropping",
                VideoFitMode.FILL to "Stretch edge-to-edge inside player frame",
                VideoFitMode.ZOOM to "Zoom in to fill wide cinema aspect ratio"
            )
            VideoFitMode.entries.forEach { mode ->
                val selected = currentFitMode == mode
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .testTag("fit_sheet_option_${mode.name}")
                        .clickable {
                            onSelectFitMode(mode)
                            onDismiss()
                        },
                    shape = MaterialTheme.shapes.large,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = if (selected) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                    } else {
                        null
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Text(
                                text = descriptions[mode].orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudTimestampBadge(
    progressFlow: StateFlow<PlaybackProgressState>,
    isLive: Boolean
) {
    val progress by progressFlow.collectAsStateWithLifecycle()
    Surface(shape = CircleShape, color = MediaHudBackdropSoft) {
        val text = if (isLive) {
            "● LIVE"
        } else {
            val pos = formatTimestampSeconds(progress.positionMs / 1000L)
            val dur = if (progress.durationMs > 0L) " / ${formatTimestampSeconds(progress.durationMs / 1000L)}" else ""
            "$pos$dur"
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = if (isLive) MaterialTheme.colorScheme.error else Color.White,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun HudCompactScrubber(
    progressFlow: StateFlow<PlaybackProgressState>,
    onSeekToSeconds: (Long) -> Unit
) {
    val progress by progressFlow.collectAsStateWithLifecycle()
    val dur = progress.durationMs
    val frac = if (dur > 0L) (progress.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .pointerInput(dur) {
                if (dur <= 0L) return@pointerInput
                detectTapGestures { offset ->
                    val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onSeekToSeconds(((f * dur) / 1000L).toLong())
                }
            },
        contentAlignment = Alignment.Center
    ) {
        LinearProgressIndicator(
            progress = { frac },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape),
            color = MaterialTheme.colorScheme.primary,
            trackColor = Color.White.copy(alpha = 0.3f)
        )
    }
}

@Composable
private fun HudSubMenuPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.heightIn(min = 28.dp),
            shape = CircleShape,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                Color.White.copy(alpha = 0.12f)
            }
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun HudActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.heightIn(min = 30.dp),
            shape = CircleShape,
            color = if (active) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.92f)
            } else {
                MediaHudBackdropSoft
            },
            border = if (active) {
                BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
            } else {
                null
            }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
    }
}

private fun formatCompactSpeed(speed: Float): String {
    return if (speed % 1.0f == 0f) {
        "${speed.toInt()}x"
    } else {
        "${String.format(Locale.US, "%.2f", speed).trimEnd('0').trimEnd('.')}x"
    }
}

private fun formatCompactQuality(label: String): String {
    return when {
        label.contains("Live", ignoreCase = true) -> "Live"
        label.contains("Adaptive", ignoreCase = true) -> "Auto"
        else -> label.substringBefore(" ").ifBlank { label }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoQualityPickerSheet(
    videoTitle: String,
    selectedQualityLabel: String,
    qualityOptions: List<VideoQualityOption>,
    isAudioOnly: Boolean,
    onSelectQuality: (VideoQualityOption) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Video Quality",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Available streams for this video",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close")
                }
            }

            if (qualityOptions.isEmpty()) {
                Text(
                    text = "Only default playback stream is available for $videoTitle.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                qualityOptions.forEach { option ->
                    val selected = !isAudioOnly && option.label == selectedQualityLabel
                    val meta = when (option.sourceType) {
                        StreamSourceType.DASH, StreamSourceType.HLS -> "Auto-adapts to connection"
                        StreamSourceType.LOCAL_FILE -> "Saved offline"
                        else -> buildList {
                            if (option.fps > 30) add("${option.fps}fps")
                            if (option.contentLengthBytes > 0L) {
                                val mb = option.contentLengthBytes / (1024f * 1024f)
                                add(String.format(Locale.US, "%.0f MB", mb))
                            }
                        }.joinToString(" · ").ifBlank { "Direct HD stream" }
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .testTag("quality_sheet_option_${option.label}")
                            .clickable {
                                onSelectQuality(option)
                                onDismiss()
                            },
                        shape = MaterialTheme.shapes.large,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = if (selected) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            null
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaybackSpeedPickerSheet(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val presets = remember { listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Playback Speed",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Current: ${formatCompactSpeed(currentSpeed)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close")
                }
            }

            WrapChipRow(horizontalSpacing = 8.dp, verticalSpacing = 8.dp) {
                presets.forEach { spd ->
                    val label = formatCompactSpeed(spd)
                    StudioPill(
                        label = label,
                        selected = kotlin.math.abs(currentSpeed - spd) < 0.02f,
                        onClick = {
                            onSelectSpeed(spd)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("speed_sheet_option_$label")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudioPill(
                    label = "−0.1x Slower",
                    selected = false,
                    onClick = {
                        val next = ((currentSpeed - 0.1f).coerceIn(0.5f, 3.0f) * 10f).toInt() / 10f
                        onSelectSpeed(next)
                    }
                )
                StudioPill(
                    label = "+0.1x Faster",
                    selected = false,
                    onClick = {
                        val next = ((currentSpeed + 0.1f).coerceIn(0.5f, 3.0f) * 10f).toInt() / 10f
                        onSelectSpeed(next)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubtitleTrackPickerSheet(
    subtitleTracks: List<SubtitleTrackOption>,
    selectedSubtitleLanguage: String?,
    captionsEnabled: Boolean,
    onSelectSubtitleLanguage: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Closed Captions (CC)",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Available subtitle tracks for this video",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close")
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .testTag("subtitle_sheet_off")
                    .clickable {
                        onSelectSubtitleLanguage(null)
                        onDismiss()
                    },
                shape = MaterialTheme.shapes.large,
                color = if (!captionsEnabled) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Off",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (!captionsEnabled) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    if (!captionsEnabled) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            subtitleTracks.forEach { track ->
                val selected = captionsEnabled &&
                    track.languageCode.equals(selectedSubtitleLanguage, ignoreCase = true)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .testTag("subtitle_sheet_${track.languageCode}")
                        .clickable {
                            onSelectSubtitleLanguage(track.languageCode)
                            onDismiss()
                        },
                    shape = MaterialTheme.shapes.large,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = if (selected) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                    } else {
                        null
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = track.label,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AudioOnlyCoverViewport(
    title: String,
    channelName: String,
    thumbnailUrl: String,
    isPlaying: Boolean,
    skipSeconds: Int,
    onTogglePlayPause: () -> Unit,
    onSeekDelta: (Int) -> Unit,
    onSwitchToVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AudioCoverSurface)
    ) {
        if (thumbnailUrl.isNotBlank()) {
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alpha = 0.25f
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(AudioCoverOverlayLow, AudioCoverOverlayHigh)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = AudioCoverButtonBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Headphones,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Audio Mode · Background Ready",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onSwitchToVideo),
                    shape = CircleShape,
                    color = AudioCoverButtonBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = "Switch to video",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Video",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (channelName.isNotBlank()) {
                    Text(
                        text = channelName,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                IconButton(onClick = { onSeekDelta(-skipSeconds) }) {
                    Icon(
                        imageVector = Icons.Filled.FastRewind,
                        contentDescription = "Rewind",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Surface(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .testTag("audio_only_play_pause")
                        .clickable(onClick = onTogglePlayPause),
                    shape = CircleShape,
                    color = Color.White
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = AudioCoverSurface,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                IconButton(onClick = { onSeekDelta(skipSeconds) }) {
                    Icon(
                        imageVector = Icons.Filled.FastForward,
                        contentDescription = "Forward",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SponsorBlockSkipBanner(
    notice: SkippedSegmentNotice?,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = notice != null,
        enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
        modifier = modifier
    ) {
        notice?.let { item ->
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Skipped ${item.segment.label}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    TextButton(
                        onClick = onUndo,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("Undo", style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Dismiss",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChaptersStrip(
    chapters: List<VideoChapter>,
    activeChapterIndex: Int,
    onSelectChapter: (Long) -> Unit,
    modifier: Modifier = Modifier,
    maxHeightDp: androidx.compose.ui.unit.Dp = 220.dp,
    initiallyExpanded: Boolean = true
) {
    if (chapters.isEmpty()) return
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val listState = rememberLazyListState()

    LaunchedEffect(activeChapterIndex, expanded) {
        if (expanded && activeChapterIndex in chapters.indices) {
            listState.animateScrollToItem(activeChapterIndex)
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioSectionLabel(text = "Chapters (${chapters.size})")
                    if (activeChapterIndex in chapters.indices) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${activeChapterIndex + 1}/${chapters.size}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse chapters" else "Expand chapters",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxHeightDp)
                        .testTag("chapters_vertical_list"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(chapters, key = { idx, ch -> "ch_${idx}_${ch.startSeconds}" }) { index, chapter ->
                        val selected = index == activeChapterIndex
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .testTag("chapter_chip_$index")
                                .clickable { onSelectChapter(chapter.startSeconds) },
                            shape = MaterialTheme.shapes.medium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = if (selected) {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                            } else {
                                null
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    }
                                ) {
                                    Text(
                                        text = formatTimestampSeconds(chapter.startSeconds),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = chapter.title,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = "Current chapter",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaybackSettingsSheet(
    activeBackendLabel: String,
    preferredBackend: PlaybackBackend,
    selectedQualityLabel: String,
    qualityOptions: List<VideoQualityOption>,
    audioTrackOptions: List<AudioTrackOption>,
    selectedAudioTrackId: String,
    subtitleTracks: List<SubtitleTrackOption>,
    selectedSubtitleLanguage: String?,
    captionsEnabled: Boolean,
    playbackSpeed: Float,
    isAudioOnly: Boolean,
    isLooping: Boolean,
    skipSilenceEnabled: Boolean,
    volumeBoostEnabled: Boolean,
    sponsorBlockEnabled: Boolean,
    onSelectQuality: (VideoQualityOption) -> Unit,
    onSelectAudioTrack: (AudioTrackOption) -> Unit,
    onSelectSubtitleLanguage: (String?) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSelectBackend: (PlaybackBackend) -> Unit,
    onToggleAudioOnly: () -> Unit,
    onToggleLooping: () -> Unit,
    onToggleSkipSilence: () -> Unit,
    onToggleVolumeBoost: () -> Unit,
    onToggleSponsorBlock: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Playback Studio",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (activeBackendLabel.isNotBlank()) {
                        Text(
                            text = "Active engine: $activeBackendLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close")
                }
            }

            // Playback Speed (0.5x to 3.0x)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StudioSectionLabel("Playback Speed")
                WrapChipRow(horizontalSpacing = 8.dp, verticalSpacing = 8.dp) {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f).forEach { spd ->
                        val lbl = if (spd % 1.0f == 0f) "${spd.toInt()}x" else "${spd}x"
                        StudioPill(
                            label = lbl,
                            selected = playbackSpeed == spd,
                            onClick = { onSelectSpeed(spd) }
                        )
                    }
                }
            }

            // Video Quality Picker (up to 4K + Adaptive HLS/DASH)
            if (qualityOptions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioSectionLabel("Video Quality")
                    WrapChipRow(horizontalSpacing = 8.dp, verticalSpacing = 8.dp) {
                        qualityOptions.forEach { option ->
                            StudioPill(
                                label = option.label,
                                selected = !isAudioOnly && option.label == selectedQualityLabel,
                                onClick = {
                                    onSelectQuality(option)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }

            // Multi-Audio Track Picker (Original / Dubbed Languages)
            if (audioTrackOptions.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioSectionLabel("Audio Language Track")
                    WrapChipRow(horizontalSpacing = 8.dp, verticalSpacing = 8.dp) {
                        audioTrackOptions.forEach { track ->
                            StudioPill(
                                label = track.label,
                                selected = track.id == selectedAudioTrackId,
                                onClick = {
                                    onSelectAudioTrack(track)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }

            // Subtitle / Caption Language Picker
            if (subtitleTracks.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioSectionLabel("Subtitles / Captions")
                    WrapChipRow(horizontalSpacing = 8.dp, verticalSpacing = 8.dp) {
                        StudioPill(
                            label = "Off",
                            selected = !captionsEnabled,
                            onClick = { onSelectSubtitleLanguage(null) }
                        )
                        subtitleTracks.take(8).forEach { sub ->
                            StudioPill(
                                label = sub.label,
                                selected = captionsEnabled && sub.languageCode.equals(selectedSubtitleLanguage, ignoreCase = true),
                                onClick = { onSelectSubtitleLanguage(sub.languageCode) }
                            )
                        }
                    }
                }
            }

            // Playback Backend Switcher
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StudioSectionLabel("Playback Backend (No Sign-In)")
                WrapChipRow(horizontalSpacing = 8.dp, verticalSpacing = 8.dp) {
                    PlaybackBackend.entries.forEach { backend ->
                        StudioPill(
                            label = backend.label,
                            selected = preferredBackend == backend,
                            onClick = {
                                onSelectBackend(backend)
                                onDismiss()
                            }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Audio Enhancements: Skip Silence, Volume Boost, Loop, Audio-Only, SponsorBlock
            StudioSwitchRow(
                icon = Icons.Filled.Speed,
                title = "Skip Silence (Lecture Fast-Study)",
                subtitle = "Automatically skip quiet pauses in spoken lectures",
                checked = skipSilenceEnabled,
                onCheckedChange = { onToggleSkipSilence() }
            )

            StudioSwitchRow(
                icon = Icons.Filled.GraphicEq,
                title = "Volume Boost (+8 dB LoudnessEnhancer)",
                subtitle = "Amplify quiet educator microphones cleanly without clipping",
                checked = volumeBoostEnabled,
                onCheckedChange = { onToggleVolumeBoost() }
            )

            StudioSwitchRow(
                icon = Icons.Filled.Repeat,
                title = "Loop Current Lecture",
                subtitle = "Repeat this lecture continuously when it finishes",
                checked = isLooping,
                onCheckedChange = { onToggleLooping() }
            )

            StudioSwitchRow(
                icon = Icons.Filled.SkipNext,
                title = "SponsorBlock Auto-Skip",
                subtitle = "Skip sponsors, intros, and promos automatically",
                checked = sponsorBlockEnabled,
                onCheckedChange = onToggleSponsorBlock
            )

            StudioSwitchRow(
                icon = Icons.Filled.Headphones,
                title = "Audio-Only Background Mode",
                subtitle = "Stream audio only and keep playing with screen off",
                checked = isAudioOnly,
                onCheckedChange = { onToggleAudioOnly() }
            )
        }
    }
}

@Composable
private fun StudioSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * FluxTube-inspired Offline Download Sheet (HD MP4 Video via Native MediaMuxer or M4A Audio).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LectureDownloadSheet(
    title: String,
    qualityOptions: List<VideoQualityOption>,
    downloadEntry: DownloadedLectureEntity?,
    onStartVideoDownload: (VideoQualityOption?) -> Unit,
    onStartAudioDownload: () -> Unit,
    onSaveToDevice: () -> Unit,
    onDeleteDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    val mp4Options = remember(qualityOptions) {
        qualityOptions.filter {
            (it.sourceType == StreamSourceType.PROGRESSIVE || it.sourceType == StreamSourceType.MERGING) &&
                it.mimeType.contains("mp4", ignoreCase = true)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Offline Download",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close")
                }
            }

            if (downloadEntry != null) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (downloadEntry.status == DownloadStatus.COMPLETED.name) {
                                        Icons.Filled.CheckCircle
                                    } else {
                                        Icons.Filled.Download
                                    },
                                    contentDescription = null,
                                    tint = if (downloadEntry.status == DownloadStatus.COMPLETED.name) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${downloadEntry.qualityLabel} · ${downloadEntry.status}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            if (downloadEntry.fileSizeBytes > 0L) {
                                Text(
                                    text = String.format(Locale.US, "%.1f MB", downloadEntry.fileSizeBytes / (1024.0 * 1024.0)),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (downloadEntry.status == DownloadStatus.DOWNLOADING.name ||
                            downloadEntry.status == DownloadStatus.MUXING.name
                        ) {
                            LinearProgressIndicator(
                                progress = { (downloadEntry.progressPercent / 100f).coerceIn(0.02f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(CircleShape)
                            )
                            Text(
                                text = if (downloadEntry.status == DownloadStatus.MUXING.name) {
                                    "Merging video & audio via Android MediaMuxer..."
                                } else {
                                    "Downloading (${downloadEntry.progressPercent}%)..."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (!downloadEntry.errorMessage.isNullOrBlank()) {
                            Text(
                                text = downloadEntry.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (downloadEntry.status == DownloadStatus.COMPLETED.name) {
                                StudioPill(
                                    label = "Save to Device",
                                    selected = false,
                                    leadingIcon = Icons.Filled.SaveAlt,
                                    onClick = {
                                        onSaveToDevice()
                                        onDismiss()
                                    }
                                )
                            }
                            StudioPill(
                                label = "Delete Offline Copy",
                                selected = false,
                                leadingIcon = Icons.Filled.DeleteOutline,
                                onClick = {
                                    onDeleteDownload()
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }

            StudioSectionLabel("Download Video (MP4 · Zero-FFmpeg Native Muxer)")
            if (mp4Options.isEmpty()) {
                Button(
                    onClick = {
                        onStartVideoDownload(null)
                        onDismiss()
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Download Best Available MP4 (720p)")
                }
            } else {
                WrapChipRow(horizontalSpacing = 8.dp, verticalSpacing = 8.dp) {
                    mp4Options.forEach { opt ->
                        val sizeSuffix = if (opt.contentLengthBytes > 0L) {
                            String.format(Locale.US, " · %.0fMB", opt.contentLengthBytes / (1024.0 * 1024.0))
                        } else ""
                        StudioPill(
                            label = "${opt.label}$sizeSuffix",
                            selected = false,
                            leadingIcon = Icons.Filled.Videocam,
                            onClick = {
                                onStartVideoDownload(opt)
                                onDismiss()
                            }
                        )
                    }
                }
            }

            StudioSectionLabel("Download Audio Only (Compact Lecture Podcast)")
            StudioPill(
                label = "Audio Only (M4A · ~128 kbps)",
                selected = false,
                leadingIcon = Icons.Filled.Headphones,
                onClick = {
                    onStartAudioDownload()
                    onDismiss()
                }
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeSignInDialog(
    onDismiss: () -> Unit,
    onSignedInAndReload: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.86f),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Optional Google / YouTube Sign-In",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Only needed if your network blocks anonymous playback.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close sign-in"
                        )
                    }
                }

                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            val cookieManager = CookieManager.getInstance()
                            cookieManager.setAcceptCookie(true)
                            cookieManager.setAcceptThirdPartyCookies(this, true)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            webViewClient = WebViewClient()
                            loadUrl("https://accounts.google.com/ServiceLogin?service=youtube&continue=https://m.youtube.com")
                        }
                    },
                    onRelease = { webView ->
                        runCatching { CookieManager.getInstance().flush() }
                        webView.destroy()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = {
                            runCatching { CookieManager.getInstance().flush() }
                            onSignedInAndReload()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.onBackground,
                            contentColor = MaterialTheme.colorScheme.background
                        )
                    ) {
                        Text("Done & Reload")
                    }
                }
            }
        }
    }
}
