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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ScheduleSend
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.EditNote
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import com.example.ui.theme.LocalBottomDockPadding
import com.example.viewmodel.NotesViewModel
import com.example.viewmodel.TimetableViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private enum class PlanSection {
    SCHEDULE,
    CHECKLIST,
    STUDY_NOTES
}

@Composable
fun TimetableScreen(
    timetableViewModel: TimetableViewModel,
    notesViewModel: NotesViewModel? = null,
    onJumpToVideoTimestamp: (videoId: String, seekSeconds: Long) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val state by timetableViewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                timetableViewModel.refreshDateIfNeeded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val notesCount = if (notesViewModel != null) {
        notesViewModel.uiState.collectAsStateWithLifecycle().value.notes.size
    } else 0
    var activeSection by rememberSaveable { mutableStateOf(PlanSection.SCHEDULE) }
    var newTaskText by remember { mutableStateOf("") }
    var newTaskTopic by remember(state.topicTags) {
        mutableStateOf(state.topicTags.firstOrNull() ?: "Study")
    }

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

    val bottomDockPadding = LocalBottomDockPadding.current.coerceAtLeast(24.dp)

    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
        ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            val sections = buildList {
                add(PlanSection.SCHEDULE to "Schedule")
                val pendingTasks = state.tasks.count { !it.isCompleted }
                add(PlanSection.CHECKLIST to if (pendingTasks > 0) "Checklist ($pendingTasks)" else "Checklist")
                if (notesViewModel != null) {
                    add(PlanSection.STUDY_NOTES to if (notesCount > 0) "Notes ($notesCount)" else "Notes")
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                sections.forEach { (section, label) ->
                    val selected = activeSection == section
                    val icon = when (section) {
                        PlanSection.SCHEDULE -> Icons.Outlined.CalendarToday
                        PlanSection.CHECKLIST -> Icons.Filled.Checklist
                        PlanSection.STUDY_NOTES -> Icons.Outlined.EditNote
                    }
                    val tag = when (section) {
                        PlanSection.SCHEDULE -> "plan_section_schedule"
                        PlanSection.CHECKLIST -> "plan_section_checklist"
                        PlanSection.STUDY_NOTES -> "plan_section_notes"
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .testTag(tag)
                            .clickable { activeSection = section },
                        shape = CircleShape,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.Transparent
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (activeSection == PlanSection.STUDY_NOTES && notesViewModel != null) {
            NotesScreen(
                viewModel = notesViewModel,
                onJumpToVideoTimestamp = onJumpToVideoTimestamp,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        } else if (activeSection == PlanSection.CHECKLIST) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = bottomDockPadding),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "checklist_day_switcher") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(-1L to "Yesterday", 0L to "Today", 1L to "Tomorrow").forEach { (offset, label) ->
                            StudioPill(
                                label = label,
                                selected = state.selectedDayOffset == offset,
                                onClick = { timetableViewModel.selectDayOffset(offset) },
                                modifier = Modifier.testTag("checklist_day_chip_$label")
                            )
                        }
                    }
                }

                item(key = "checklist_composer") {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StudioSectionLabel("$dayTitle's Study Checklist")
                                Text(
                                    text = "${state.tasks.count { it.isCompleted }}/${state.tasks.size} done",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        if (newTaskText.isEmpty()) {
                                            Text(
                                                text = "Add a study task, e.g. Review Chapter 3...",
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
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .testTag("add_checklist_task_button")
                                            .clickable(enabled = newTaskText.isNotBlank()) {
                                                timetableViewModel.addChecklistTask(newTaskText, newTaskTopic)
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
                                state.topicTags.forEach { tag ->
                                    StudioPill(
                                        label = tag,
                                        selected = newTaskTopic == tag,
                                        onClick = { newTaskTopic = tag }
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.tasks.isEmpty()) {
                    item(key = "checklist_empty") {
                        EmptyStateCard(
                            icon = Icons.Filled.Checklist,
                            title = "No tasks for $dayTitle",
                            subtitle = "Add concrete study goals above—problem sets, lecture revisions, or summaries."
                        )
                    }
                } else {
                    items(state.tasks, key = { "task_${it.id}" }) { task ->
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    StudioCheckCircle(
                                        checked = task.isCompleted,
                                        onToggle = { timetableViewModel.toggleChecklistTask(task) },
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
                                    onClick = { timetableViewModel.deleteChecklistTask(task.id) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete task",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = bottomDockPadding),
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
                        .size(48.dp)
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
                                text = "Turn on reminders for upcoming study blocks.",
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
                    title = "Open study day",
                    subtitle = "Schedule a lecture, practice sprint, or revision block whenever you’re ready.",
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
        }
    }
    }

    if (showAddBlockSheet) {
        BlockEditorSheet(
            initialBlock = editingBlock,
            topicTags = state.topicTags,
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
                        modifier = Modifier.size(48.dp)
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
    topicTags: List<String>,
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
    var topicTag by remember { mutableStateOf(initialBlock?.topicTag ?: topicTags.firstOrNull() ?: "Study") }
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
                topicTags.forEach { tag ->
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
