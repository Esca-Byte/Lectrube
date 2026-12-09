package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.TimetableBlockEntity
import com.example.domain.StudyRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

data class TimetableUiState(
    val selectedDayOffset: Long = 0L,
    val selectedEpochDay: Long = LocalDate.now().toEpochDay(),
    val blocks: List<TimetableBlockEntity> = emptyList(),
    val currentMinuteOfDay: Int = LocalTime.now().hour * 60 + LocalTime.now().minute
)

@OptIn(ExperimentalCoroutinesApi::class)
class TimetableViewModel(
    private val studyRepository: StudyRepository
) : ViewModel() {

    private val dayOffsetFlow = MutableStateFlow(0L)

    val uiState: StateFlow<TimetableUiState> = dayOffsetFlow.flatMapLatest { offset ->
        val targetEpochDay = LocalDate.now().plusDays(offset).toEpochDay()
        combine(
            studyRepository.observeBlocksForDay(targetEpochDay),
            dayOffsetFlow
        ) { blocks, currentOffset ->
            val now = LocalTime.now()
            TimetableUiState(
                selectedDayOffset = currentOffset,
                selectedEpochDay = targetEpochDay,
                blocks = blocks,
                currentMinuteOfDay = now.hour * 60 + now.minute
            )
        }
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(30_000),
        initialValue = TimetableUiState()
    )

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
        val epochDay = LocalDate.now().plusDays(dayOffsetFlow.value).toEpochDay()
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

    class Factory(
        private val studyRepository: StudyRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TimetableViewModel(studyRepository) as T
        }
    }
}
