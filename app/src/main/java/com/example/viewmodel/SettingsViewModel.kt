package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.extractor.ProxyInstanceHealth
import com.example.data.extractor.YouTubeExtractorService
import com.example.data.local.PlaybackBackend
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.data.local.VideoFitMode
import com.example.domain.StudyRepository
import com.example.domain.YouTubeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val pipedInstances: List<String> = YouTubeExtractorService.DEFAULT_PIPED_INSTANCES,
    val invidiousInstances: List<String> = YouTubeExtractorService.DEFAULT_INVIDIOUS_INSTANCES,
    val proxyHealth: Map<String, ProxyInstanceHealth> = emptyMap(),
    val isBenchmarking: Boolean = false,
    val benchmarkStatusMessage: String? = null,
    val backupMessage: String? = null
)

class SettingsViewModel(
    private val studyRepository: StudyRepository,
    private val youTubeRepository: YouTubeRepository,
    private val backupManager: com.example.domain.WorkspaceBackupManager? = null
) : ViewModel() {

    private val _pipedInstances = MutableStateFlow(YouTubeExtractorService.DEFAULT_PIPED_INSTANCES)
    private val _invidiousInstances = MutableStateFlow(YouTubeExtractorService.DEFAULT_INVIDIOUS_INSTANCES)
    private val _isBenchmarking = MutableStateFlow(false)
    private val _statusMessage = MutableStateFlow<String?>(null)
    private val _backupMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        studyRepository.preferencesFlow,
        youTubeRepository.proxyHealthState,
        _pipedInstances,
        _invidiousInstances,
        _isBenchmarking,
        _statusMessage,
        _backupMessage
    ) { values ->
        val prefs = values[0] as UserPreferences
        @Suppress("UNCHECKED_CAST")
        val health = values[1] as Map<String, ProxyInstanceHealth>
        @Suppress("UNCHECKED_CAST")
        val piped = values[2] as List<String>
        @Suppress("UNCHECKED_CAST")
        val invidious = values[3] as List<String>
        val benchmarking = values[4] as Boolean
        val status = values[5] as String?
        val backupMsg = values[6] as String?

        SettingsUiState(
            preferences = prefs,
            pipedInstances = piped,
            invidiousInstances = invidious,
            proxyHealth = health,
            isBenchmarking = benchmarking,
            benchmarkStatusMessage = status,
            backupMessage = backupMsg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState()
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { studyRepository.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { studyRepository.setDynamicColor(enabled) }
    }

    fun setPlaybackBackend(backend: PlaybackBackend) {
        viewModelScope.launch { studyRepository.setPlaybackBackend(backend) }
    }

    fun setVideoFitMode(mode: VideoFitMode) {
        viewModelScope.launch { studyRepository.setVideoFitMode(mode) }
    }

    fun setDoubleTapSkipSeconds(seconds: Int) {
        viewModelScope.launch { studyRepository.setDoubleTapSkipSeconds(seconds) }
    }

    fun setSponsorBlockEnabled(enabled: Boolean) {
        viewModelScope.launch { studyRepository.setSponsorBlockEnabled(enabled) }
    }

    fun setAutoCheckInstancesOnStartup(enabled: Boolean) {
        viewModelScope.launch { studyRepository.setAutoCheckInstancesOnStartup(enabled) }
    }

    fun setSkipSilence(enabled: Boolean) {
        viewModelScope.launch { studyRepository.setSkipSilenceEnabled(enabled) }
    }

    fun setVolumeBoost(enabled: Boolean) {
        viewModelScope.launch { studyRepository.setVolumeBoostEnabled(enabled) }
    }

    fun setShowComments(enabled: Boolean) {
        viewModelScope.launch { studyRepository.setShowCommentsInPlayer(enabled) }
    }

    fun setSaveSearchHistory(enabled: Boolean) {
        viewModelScope.launch { studyRepository.setSaveSearchHistory(enabled) }
    }

    fun setDailyContinueWatchingNudge(enabled: Boolean, hour: Int) {
        viewModelScope.launch {
            studyRepository.setDailyContinueWatchingNudge(enabled, hour)
        }
    }

    fun sendContinueWatchingNudgePreview() {
        viewModelScope.launch {
            val target = youTubeRepository.getLatestResumableOrQueuedVideoSync()
            studyRepository.triggerContinueWatchingNudgePreview(target)
            _backupMessage.value = if (target != null) {
                "Smart Nudge sent for \"${target.title}\"."
            } else {
                "Sample study nudge notification sent."
            }
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            studyRepository.clearSearchHistory()
            _backupMessage.value = "Search history cleared."
        }
    }

    suspend fun buildBackupJson(): String? = backupManager?.exportWorkspaceJson()

    fun reportBackupResult(message: String) {
        _backupMessage.value = message
    }

    fun importBackup(json: String) {
        val mgr = backupManager ?: return
        viewModelScope.launch {
            mgr.importBackupJson(json)
                .onSuccess {
                    _backupMessage.value = "Imported ${it.importedChannels} channels, ${it.importedPlaylists} playlists, ${it.importedVideos} videos, ${it.importedNotes} notes."
                }
                .onFailure { _backupMessage.value = it.message ?: "Import failed." }
        }
    }

    fun setPipedInstanceUrl(url: String) {
        viewModelScope.launch { studyRepository.setPipedInstanceUrl(url) }
    }

    fun setInvidiousInstanceUrl(url: String) {
        viewModelScope.launch { studyRepository.setInvidiousInstanceUrl(url) }
    }

    fun runProxyBenchmark() {
        if (_isBenchmarking.value) return
        viewModelScope.launch {
            _isBenchmarking.value = true
            _statusMessage.value = "Testing Piped & Invidious latency..."
            runCatching {
                val (pipedList, invidiousList) = youTubeRepository.refreshPublicInstances(force = true)
                if (pipedList.isNotEmpty()) _pipedInstances.value = pipedList
                if (invidiousList.isNotEmpty()) _invidiousInstances.value = invidiousList

                val (fastestPiped, fastestInvidious) = youTubeRepository.benchmarkFastestInstances(forceRefresh = false)
                if (!fastestPiped.isNullOrBlank()) {
                    studyRepository.setPipedInstanceUrl(fastestPiped)
                }
                if (!fastestInvidious.isNullOrBlank()) {
                    studyRepository.setInvidiousInstanceUrl(fastestInvidious)
                }
                val healthyCount = youTubeRepository.proxyHealthState.value.values.count { it.isHealthy }
                _statusMessage.value = if (healthyCount > 0) {
                    "Locked onto fastest of $healthyCount online servers"
                } else {
                    "No proxy replied quickly — NewPipe & Embedded fallback ready"
                }
            }.onFailure {
                _statusMessage.value = "Check failed — using cached servers"
            }
            _isBenchmarking.value = false
        }
    }

    class Factory(
        private val studyRepository: StudyRepository,
        private val youTubeRepository: YouTubeRepository,
        private val backupManager: com.example.domain.WorkspaceBackupManager? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(studyRepository, youTubeRepository, backupManager) as T
        }
    }
}
