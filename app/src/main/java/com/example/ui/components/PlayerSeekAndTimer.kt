package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.extractor.SponsorSegment
import com.example.data.extractor.VideoChapter
import com.example.playback.PlaybackProgressState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SponsorBlockAmber
import kotlinx.coroutines.flow.StateFlow

/**
 * FluxTube-inspired tactile interactive seek bar displaying chapter marker notches,
 * SponsorBlock highlight bands, buffered progress, and live chapter readout.
 * Collects progressFlow locally so parent PlayerScreen does not recompose on ticks.
 */
@Composable
fun ChapterMarkedSeekBar(
    progressFlow: StateFlow<PlaybackProgressState>,
    chapters: List<VideoChapter>,
    sponsorSegments: List<SponsorSegment>,
    sponsorBlockEnabled: Boolean,
    onSeekToSeconds: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val progress by progressFlow.collectAsStateWithLifecycle()
    val durationMs = progress.durationMs.coerceAtLeast(0L)
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val playedFraction = if (isDragging) {
        dragFraction
    } else if (durationMs > 0L) {
        (progress.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val bufferedFraction = if (durationMs > 0L) {
        (progress.bufferedMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val displaySec = if (isDragging && durationMs > 0L) {
        ((dragFraction * durationMs) / 1000L).toLong()
    } else {
        progress.positionMs / 1000L
    }

    val activeChapterTitle = remember(chapters, displaySec) {
        chapters.lastOrNull { displaySec >= it.startSeconds }?.title
    }

    val thumbRadius by animateDpAsState(
        targetValue = if (isDragging) 9.dp else 6.5.dp,
        label = "seekbar_thumb_radius"
    )

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val bufferColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f)
    val playedColor = MaterialTheme.colorScheme.primary
    val sponsorColor = SponsorBlockAmber.copy(alpha = 0.85f)
    val notchColor = MaterialTheme.colorScheme.surface

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("chapter_marked_seek_bar"),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .pointerInput(durationMs) {
                    if (durationMs <= 0L) return@pointerInput
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        val targetSec = ((frac * durationMs) / 1000L).toLong()
                        onSeekToSeconds(targetSec)
                    }
                }
                .pointerInput(durationMs) {
                    if (durationMs <= 0L) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            dragFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            val targetSec = ((dragFraction * durationMs) / 1000L).toLong()
                            isDragging = false
                            onSeekToSeconds(targetSec)
                        },
                        onDragCancel = {
                            isDragging = false
                        }
                    )
                }
        ) {
            val barHeight = if (isDragging) 5.5.dp.toPx() else 4.dp.toPx()
            val centerY = size.height / 2f
            val topY = centerY - barHeight / 2f
            val radius = CornerRadius(barHeight / 2f, barHeight / 2f)

            // Base Track
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, topY),
                size = Size(size.width, barHeight),
                cornerRadius = radius
            )

            // Buffered Track
            if (bufferedFraction > 0f) {
                drawRoundRect(
                    color = bufferColor,
                    topLeft = Offset(0f, topY),
                    size = Size(size.width * bufferedFraction, barHeight),
                    cornerRadius = radius
                )
            }

            // Played Track
            if (playedFraction > 0f) {
                drawRoundRect(
                    color = playedColor,
                    topLeft = Offset(0f, topY),
                    size = Size(size.width * playedFraction, barHeight),
                    cornerRadius = radius
                )
            }

            // SponsorBlock segment bands
            if (sponsorBlockEnabled && durationMs > 0L) {
                val durSec = durationMs / 1000.0
                sponsorSegments.forEach { seg ->
                    val startFrac = (seg.startSeconds / durSec).toFloat().coerceIn(0f, 1f)
                    val endFrac = (seg.endSeconds / durSec).toFloat().coerceIn(startFrac, 1f)
                    val segWidth = ((endFrac - startFrac) * size.width).coerceAtLeast(3.dp.toPx())
                    drawRoundRect(
                        color = sponsorColor,
                        topLeft = Offset(startFrac * size.width, topY),
                        size = Size(segWidth, barHeight),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }
            }

            // Chapter break notches
            if (durationMs > 0L && chapters.size > 1) {
                val durSec = durationMs / 1000f
                val notchWidth = 2.dp.toPx()
                chapters.drop(1).forEach { chapter ->
                    val frac = (chapter.startSeconds.toFloat() / durSec).coerceIn(0.01f, 0.99f)
                    drawRect(
                        color = notchColor,
                        topLeft = Offset(frac * size.width - notchWidth / 2f, topY - 1.dp.toPx()),
                        size = Size(notchWidth, barHeight + 2.dp.toPx())
                    )
                }
            }

            // Scrubber thumb
            val thumbX = (playedFraction * size.width).coerceIn(thumbRadius.toPx(), size.width - thumbRadius.toPx())
            drawCircle(
                color = playedColor,
                radius = thumbRadius.toPx(),
                center = Offset(thumbX, centerY)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatTimestampSeconds(displaySec),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!activeChapterTitle.isNullOrBlank()) {
                Text(
                    text = activeChapterTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(horizontal = 10.dp)
                )
            }

            Text(
                text = if (durationMs > 0L) formatTimestampSeconds(durationMs / 1000L) else "--:--",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    remainingSeconds: Long?,
    endOfVideo: Boolean,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfVideo: () -> Unit,
    onCancelTimer: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bedtime,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Sleep Timer",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (remainingSeconds != null || endOfVideo) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = when {
                                endOfVideo -> "End of lecture"
                                remainingSeconds != null -> formatTimestampSeconds(remainingSeconds)
                                else -> ""
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Text(
                text = "Automatically pause video or background audio after a study session.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val presets = listOf(15, 30, 45, 60)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                presets.forEach { mins ->
                    SleepTimerOptionRow(
                        label = "$mins minutes",
                        selected = false,
                        onClick = {
                            onSelectMinutes(mins)
                            onDismiss()
                        },
                        testTag = "sleep_timer_${mins}m"
                    )
                }
                SleepTimerOptionRow(
                    label = "End of current lecture",
                    selected = endOfVideo,
                    onClick = {
                        onSelectEndOfVideo()
                        onDismiss()
                    },
                    testTag = "sleep_timer_end_of_video"
                )
                if (remainingSeconds != null || endOfVideo) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .testTag("sleep_timer_cancel")
                            .clickable {
                                onCancelTimer()
                                onDismiss()
                            },
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Turn Off Sleep Timer",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepTimerOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .testTag(testTag)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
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
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
