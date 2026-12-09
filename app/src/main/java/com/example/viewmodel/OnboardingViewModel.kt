package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.StudyRepository
import com.example.domain.StudyTracksCatalog
import com.example.domain.YouTubeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OnboardingUiState(
    val currentStep: Int = 0,
    val selectedCategoryFilter: String = "All",
    val selectedTracks: Set<String> = setOf("DSA & C/C++", "Web Development"),
    val skillLevel: String = "Intermediate",
    val learningGoal: String = "Interviews",
    val preferredLanguage: String = "All Languages",
    val isEditingExistingProfile: Boolean = false,
    val isSubmitting: Boolean = false
)

class OnboardingViewModel(
    private val studyRepository: StudyRepository,
    private val youTubeRepository: YouTubeRepository,
    private val isReconfigure: Boolean = false
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OnboardingUiState(isEditingExistingProfile = isReconfigure)
    )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private val backgroundSyncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        if (isReconfigure) {
            viewModelScope.launch {
                val prefs = studyRepository.preferencesFlow.first()
                val tracks = prefs.selectedTracks.ifEmpty { setOf("DSA & C/C++", "Web Development") }
                val mappedLanguage = if (prefs.preferredLanguage == "Both") "All Languages" else prefs.preferredLanguage
                _uiState.update {
                    it.copy(
                        selectedTracks = tracks,
                        skillLevel = prefs.skillLevel,
                        learningGoal = prefs.learningGoal,
                        preferredLanguage = mappedLanguage,
                        isEditingExistingProfile = true
                    )
                }
            }
        }
    }

    fun nextStep() {
        _uiState.update { it.copy(currentStep = (it.currentStep + 1).coerceAtMost(1)) }
    }

    fun previousStep() {
        _uiState.update { it.copy(currentStep = (it.currentStep - 1).coerceAtLeast(0)) }
    }

    fun selectCategoryFilter(category: String) {
        _uiState.update { it.copy(selectedCategoryFilter = category) }
    }

    fun toggleTrack(trackId: String) {
        _uiState.update { state ->
            val updated = state.selectedTracks.toMutableSet()
            if (trackId in updated && updated.size > 1) {
                updated.remove(trackId)
            } else {
                updated.add(trackId)
            }
            state.copy(selectedTracks = updated)
        }
    }

    fun selectSkillLevel(level: String) {
        _uiState.update { it.copy(skillLevel = level) }
    }

    fun selectLearningGoal(goal: String) {
        _uiState.update { it.copy(learningGoal = goal) }
    }

    fun selectPreferredLanguage(language: String) {
        _uiState.update { it.copy(preferredLanguage = language) }
    }

    fun completeOnboarding(onCompleted: () -> Unit) {
        val current = _uiState.value
        if (current.isSubmitting) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }

            val starterChannels = StudyTracksCatalog.curatedChannelsFor(
                selectedTracks = current.selectedTracks,
                preferredLanguage = current.preferredLanguage,
                includeAllFields = false
            ).take(10).map { it.toEntity() }

            studyRepository.completeOnboardingSetup(
                selectedTracks = current.selectedTracks,
                skillLevel = current.skillLevel,
                learningGoal = current.learningGoal,
                preferredLanguage = current.preferredLanguage,
                dailyHours = 4,
                preferredTime = "Morning",
                selectedChannels = starterChannels,
                youTubeRepository = youTubeRepository,
                seedTimetableAndChecklist = !current.isEditingExistingProfile
            )

            backgroundSyncScope.launch {
                youTubeRepository.syncAllChannels()
            }

            _uiState.update { it.copy(isSubmitting = false) }
            onCompleted()
        }
    }

    class Factory(
        private val studyRepository: StudyRepository,
        private val youTubeRepository: YouTubeRepository,
        private val isReconfigure: Boolean = false
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return OnboardingViewModel(studyRepository, youTubeRepository, isReconfigure) as T
        }
    }
}
