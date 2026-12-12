package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.ChecklistTaskEntity
import com.example.data.local.entity.TimetableBlockEntity
import com.example.domain.StudyRepository
import com.example.domain.StudyTracksCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

data class TimetableUiState(
    val selectedDayOffset: Long = 0L,
    val selectedEpochDay: Long = LocalDate.now().toEpochDay(),
    val blocks: List<TimetableBlockEntity> = emptyList(),
    val tasks: List<ChecklistTaskEntity> = emptyList(),
    val topicTags: List<String> = listOf("Study", "Math", "Science", "Exams", "Coding", "Routine"),
    val currentMinuteOfDay: Int = LocalTime.now().hour * 60 + LocalTime.now().minute
)

@OptIn(ExperimentalCoroutinesApi::class)
class TimetableViewModel(
    private val studyRepository: StudyRepository
) : ViewModel() {

    private val dayOffsetFlow = MutableStateFlow(0L)
    private val currentEpochDayFlow = MutableStateFlow(LocalDate.now().toEpochDay())

    val uiState: StateFlow<TimetableUiState> = combine(dayOffsetFlow, currentEpochDayFlow) { offset, today ->
        offset to (today + offset)
    }.flatMapLatest { (currentOffset, targetEpochDay) ->
        combine(
            studyRepository.observeBlocksForDay(targetEpochDay),
            studyRepository.observeChecklistForDay(targetEpochDay),
            studyRepository.preferencesFlow.map { it.selectedTracks }.distinctUntilChanged()
        ) { blocks, tasks, selectedTracks ->
            val now = LocalTime.now()
            val userChips = StudyTracksCatalog.allTracks
                .filter { it.id in selectedTracks }
                .map { it.shortChip }
            val topicTags = (userChips + listOf("Study", "Routine"))
                .distinct()
                .ifEmpty { listOf("Study", "Math", "Science", "Exams", "Coding", "Routine") }
            TimetableUiState(
                selectedDayOffset = currentOffset,
                selectedEpochDay = targetEpochDay,
                blocks = blocks,
                tasks = tasks,
                topicTags = topicTags,
                currentMinuteOfDay = now.hour * 60 + now.minute
            )
        }
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TimetableUiState()
    )

    fun refreshDateIfNeeded() {
        val today = LocalDate.now().toEpochDay()
        if (currentEpochDayFlow.value != today) {
            currentEpochDayFlow.value = today
        }
    }

    fun selectDayOffset(offset: Long) {
        dayOffsetFlow.value = offset
    }

    fun toggleCompleted(block: TimetableBlockEntity) {
        viewModelScope.launch {
            studyRepository.setBlockCompleted(block.id, !block.isCompleted)
        }
    }

    fun shiftBlockToTomorrow(block: TimetableBlockEntity) {
        viewModelScope.launch {
            studyRepository.shiftBlockToTomorrow(block)
        }
    }

    fun saveBlock(
        id: Long = 0L,
        title: String,
        category: String,
        startMinuteOfDay: Int,
        durationMinutes: Int,
        topicTag: String,
        reminderEnabled: Boolean
    ) {
        if (title.isBlank()) return
        val epochDay = currentEpochDayFlow.value + dayOffsetFlow.value
        viewModelScope.launch {
            studyRepository.saveOrUpdateBlock(
                TimetableBlockEntity(
                    id = id,
                    dateEpochDay = epochDay,
                    title = title.trim(),
                    category = category,
                    startMinuteOfDay = startMinuteOfDay.coerceIn(0, 23 * 60 + 59),
                    durationMinutes = durationMinutes.coerceIn(10, 360),
                    reminderEnabled = reminderEnabled,
                    topicTag = topicTag
                )
            )
        }
    }

    fun deleteBlock(blockId: Long) {
        viewModelScope.launch {
            studyRepository.deleteBlock(blockId)
        }
    }

    fun addChecklistTask(title: String, topicTag: String) {
        if (title.isBlank()) return
        val epochDay = currentEpochDayFlow.value + dayOffsetFlow.value
        viewModelScope.launch {
            studyRepository.addChecklistTask(title, topicTag, dateEpochDay = epochDay)
        }
    }

    fun toggleChecklistTask(task: ChecklistTaskEntity) {
        viewModelScope.launch {
            studyRepository.toggleChecklistTask(task.id, !task.isCompleted)
        }
    }

    fun deleteChecklistTask(taskId: Long) {
        viewModelScope.launch {
            studyRepository.deleteChecklistTask(taskId)
        }
    }

    class Factory(
        private val studyRepository: StudyRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TimetableViewModel(studyRepository) as T
        }
    }
}
