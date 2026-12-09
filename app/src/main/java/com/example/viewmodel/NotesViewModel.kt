package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.VideoNoteEntity
import com.example.domain.StudyRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NotesUiState(
    val searchQuery: String = "",
    val selectedTopic: String = "All",
    val topics: List<String> = listOf("All"),
    val notes: List<VideoNoteEntity> = emptyList()
)

class NotesViewModel(
    private val studyRepository: StudyRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedTopic = MutableStateFlow("All")

    val uiState: StateFlow<NotesUiState> = combine(
        studyRepository.allNotes,
        searchQuery,
        selectedTopic
    ) { allNotes, query, topic ->
        val topics = listOf("All") + allNotes.map { it.topicTag }.distinct().sorted()
        val filtered = allNotes.filter { note ->
            val matchesTopic = topic == "All" || note.topicTag.equals(topic, ignoreCase = true)
            val matchesQuery = query.isBlank() ||
                note.noteText.contains(query, ignoreCase = true) ||
                note.videoTitle.contains(query, ignoreCase = true) ||
                note.channelName.contains(query, ignoreCase = true)
            matchesTopic && matchesQuery
        }
        NotesUiState(
            searchQuery = query,
            selectedTopic = topic,
            topics = topics,
            notes = filtered
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(30_000),
        initialValue = NotesUiState()
    )

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectTopic(topic: String) {
        selectedTopic.value = topic
    }

    fun deleteNote(noteId: Long) {
        viewModelScope.launch {
            studyRepository.deleteNote(noteId)
        }
    }

    class Factory(
        private val studyRepository: StudyRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NotesViewModel(studyRepository) as T
        }
    }
}
