package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ScheduleSend
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entity.StudyBlockCategory
import com.example.data.local.entity.TimetableBlockEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StudioCheckCircle
import com.example.ui.components.StudioPill
import com.example.ui.components.StudioSectionLabel
import com.example.ui.components.WrapChipRow
import com.example.ui.components.formatMinuteOfDay
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.TimetableViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun TimetableScreen(
    timetableViewModel: TimetableViewModel,
    modifier: Modifier = Modifier
) {
    val state by timetableViewModel.uiState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    var editingBlock by remember { mutableStateOf<TimetableBlockEntity?>(null) }
    var showAddBlockSheet by remember { mutableStateOf(false) }

    val dayTitle = when (state.selectedDayOffset) {
        -1L -> "Yesterday"
        1L -> "Tomorrow"
        else -> "Today"
    }
    val dateLabel = LocalDate.ofEpochDay(state.selectedEpochDay)
        .format(DateTimeFormatter.ofPattern("EEEE, MMM d"))

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Editorial Day Header
        item(key = "plan_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = dayTitle,
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "$dateLabel · ${state.blocks.count { it.isCompleted }}/${state.blocks.size} completed",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .testTag("add_timetable_block_button")
                        .clickable {
                            editingBlock = null
                            showAddBlockSheet = true
                        },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.onBackground
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Add study block",
                            tint = MaterialTheme.colorScheme.background,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Notification Prompt (Android 13+)
        if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item(key = "plan_notification_prompt") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = "Turn on reminders for upcoming study & coding blocks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        TextButton(
                            onClick = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.testTag("enable_notifications_button")
                        ) {
                            Text("Enable")
                        }
                    }
                }
            }
        }

        // Day Switcher Pills
        item(key = "plan_day_switcher") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(-1L to "Yesterday", 0L to "Today", 1L to "Tomorrow").forEach { (offset, label) ->
                    StudioPill(
                        label = label,
                        selected = state.selectedDayOffset == offset,
                        onClick = { timetableViewModel.selectDayOffset(offset) },
                        modifier = Modifier.testTag("day_chip_$label")
                    )
                }
            }
        }

        // Work & Study Schedule Timeline
        if (state.blocks.isEmpty()) {
            item(key = "plan_empty") {
                EmptyStateCard(
                    icon = Icons.Outlined.CalendarToday,
                    title = "Open studio day",
                    subtitle = "Schedule a lecture, coding sprint, or revision block whenever you’re ready.",
                    actionLabel = "Add Study Block",
                    onAction = {
                        editingBlock = null
                        showAddBlockSheet = true
                    }
                )
            }
        } else {
            item(key = "plan_schedule_label") {
                StudioSectionLabel("Schedule")
            }
            items(state.blocks, key = { it.id }) { block ->
                val isMissed = !block.isCompleted &&
                    state.selectedDayOffset <= 0L &&
                    (state.selectedDayOffset < 0L ||
                        (block.startMinuteOfDay + block.durationMinutes) < state.currentMinuteOfDay)

                TimetableBlockRow(
                    block = block,
                    isMissed = isMissed,
                    onToggleComplete = { timetableViewModel.toggleCompleted(block) },
                    onShiftToTomorrow = { timetableViewModel.shiftBlockToTomorrow(block) },
                    onEdit = {
                        editingBlock = block
                        showAddBlockSheet = true
                    },
                    onDelete = { timetableViewModel.deleteBlock(block.id) }
                )
            }
        }
    }

    if (showAddBlockSheet) {
        BlockEditorSheet(
            initialBlock = editingBlock,
            onSave = { title, category, startMin, durationMins, topic, reminder ->
                timetableViewModel.saveBlock(
                    id = editingBlock?.id ?: 0L,
                    title = title,
                    category = category,
                    startMinuteOfDay = startMin,
                    durationMinutes = durationMins,
                    topicTag = topic,
                    reminderEnabled = reminder
                )
                showAddBlockSheet = false
            },
            onDismiss = { showAddBlockSheet = false }
        )
    }
}

@Composable
private fun TimetableBlockRow(
    block: TimetableBlockEntity,
    isMissed: Boolean,
    onToggleComplete: () -> Unit,
    onShiftToTomorrow: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val accentColor = when (block.category) {
        StudyBlockCategory.VIDEO_LEARNING.name -> MaterialTheme.colorScheme.primary
        StudyBlockCategory.CODING_PRACTICE.name -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.tertiary
    }
    val categoryLabel = StudyBlockCategory.entries
        .find { it.name == block.category }?.label ?: "Study"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Left Time Column
        Column(
            modifier = Modifier
                .width(62.dp)
                .padding(top = 14.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = formatMinuteOfDay(block.startMinuteOfDay),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${block.durationMinutes}m",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Surface(
            modifier = Modifier.weight(1f),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.Top
            ) {
                StudioCheckCircle(
                    checked = block.isCompleted,
                    onToggle = onToggleComplete,
                    contentDescription = "Toggle ${block.title}",
                    accentColor = accentColor,
                    modifier = Modifier.testTag("toggle_block_${block.id}")
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 8.dp, end = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = block.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (block.isCompleted) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        textDecoration = if (block.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                        Text(
                            text = "$categoryLabel · ${block.topicTag}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (isMissed && !block.isCompleted) {
                        Surface(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .clip(CircleShape)
                                .testTag("shift_tomorrow_${block.id}")
                                .clickable(onClick = onShiftToTomorrow),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ScheduleSend,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Missed · Shift to Tomorrow",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Block actions",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        if (!block.isCompleted) {
                            DropdownMenuItem(
                                text = { Text("Shift to Tomorrow") },
                                onClick = {
                                    menuExpanded = false
                                    onShiftToTomorrow()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Edit Block") },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BlockEditorSheet(
    initialBlock: TimetableBlockEntity?,
    onSave: (String, String, Int, Int, String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initialBlock?.title ?: "") }
    var category by remember {
        mutableStateOf(initialBlock?.category ?: StudyBlockCategory.VIDEO_LEARNING.name)
    }
    var hour by remember { mutableIntStateOf((initialBlock?.startMinuteOfDay ?: 600) / 60) }
    var minute by remember { mutableIntStateOf((initialBlock?.startMinuteOfDay ?: 600) % 60) }
    var duration by remember { mutableIntStateOf(initialBlock?.durationMinutes ?: 60) }
    var topicTag by remember { mutableStateOf(initialBlock?.topicTag ?: "DSA") }
    var reminderEnabled by remember { mutableStateOf(initialBlock?.reminderEnabled ?: true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (initialBlock == null) "New Study Block" else "Edit Study Block",
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Task or lecture title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            WrapChipRow(horizontalSpacing = 8.dp, verticalSpacing = 8.dp) {
                StudyBlockCategory.entries.forEach { cat ->
                    StudioPill(
                        label = cat.label,
                        selected = category == cat.name,
                        onClick = { category = cat.name }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = hour.toString(),
                    onValueChange = { v -> v.toIntOrNull()?.let { hour = it.coerceIn(0, 23) } },
                    label = { Text("Hour") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = minute.toString(),
                    onValueChange = { v -> v.toIntOrNull()?.let { minute = it.coerceIn(0, 59) } },
                    label = { Text("Min") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = duration.toString(),
                    onValueChange = { v -> v.toIntOrNull()?.let { duration = it.coerceIn(10, 360) } },
                    label = { Text("Duration") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            WrapChipRow(horizontalSpacing = 8.dp, verticalSpacing = 8.dp) {
                listOf("DSA", "Web Dev", "Python", "AI/ML", "Android", "Core CS", "System Design").forEach { tag ->
                    StudioPill(
                        label = tag,
                        selected = topicTag == tag,
                        onClick = { topicTag = tag }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Remind 5 minutes before", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = reminderEnabled,
                    onCheckedChange = { reminderEnabled = it }
                )
            }

            Button(
                onClick = {
                    onSave(title, category, hour * 60 + minute, duration, topicTag, reminderEnabled)
                },
                enabled = title.isNotBlank(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onBackground,
                    contentColor = MaterialTheme.colorScheme.background
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("Save Study Block")
            }
        }
    }
}
