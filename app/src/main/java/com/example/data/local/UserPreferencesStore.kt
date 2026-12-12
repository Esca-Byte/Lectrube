package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "focusdeck_prefs")

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    OLED("OLED Black")
}

enum class AmbientSound(val label: String) {
    SILENT("Silent"),
    RAIN("Rain"),
    WHITE_NOISE("White Noise"),
    LOFI("Lo-Fi Tone")
}

enum class PlaybackBackend(val label: String) {
    AUTO("Auto (Smart)"),
    NEWPIPE("NewPipe Direct"),
    INVIDIOUS("Invidious Proxy"),
    PIPED("Piped Proxy"),
    EMBEDDED("Embedded Web")
}

enum class VideoQualityPref(val label: String, val maxHeight: Int, val preferAdaptiveManifest: Boolean = false) {
    AUTO("Auto (1080p)", 1080, false),
    ADAPTIVE("Adaptive (HLS/DASH)", 2160, true),
    Q360("360p (Data Saver)", 360, false),
    Q480("480p", 480, false),
    Q720("720p HD", 720, false),
    Q1080("1080p FHD", 1080, false),
    Q1440("1440p 2K", 1440, false),
    Q2160("2160p 4K", 2160, false)
}

enum class VideoFitMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    ZOOM("Zoom")
}

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val selectedTracks: Set<String> = emptySet(),
    val skillLevel: String = "Intermediate",
    val learningGoal: String = "Interviews",
    val preferredLanguage: String = "Both",
    val dailyStudyHours: Int = 4,
    val preferredStudyTime: String = "Morning",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val pomodoroWorkMinutes: Int = 25,
    val pomodoroBreakMinutes: Int = 5,
    val selectedAmbientSound: AmbientSound = AmbientSound.SILENT,
    val preferredBackend: PlaybackBackend = PlaybackBackend.AUTO,
    val pipedInstanceUrl: String = DEFAULT_PIPED_INSTANCE,
    val invidiousInstanceUrl: String = DEFAULT_INVIDIOUS_INSTANCE,
    val preferredQuality: VideoQualityPref = VideoQualityPref.AUTO,
    val doubleTapSkipSeconds: Int = 10,
    val sponsorBlockEnabled: Boolean = true,
    val videoFitMode: VideoFitMode = VideoFitMode.FIT,
    val captionsEnabled: Boolean = false,
    val autoCheckInstancesOnStartup: Boolean = true,
    val skipSilenceEnabled: Boolean = false,
    val volumeBoostEnabled: Boolean = false,
    val showCommentsInPlayer: Boolean = true,
    val saveSearchHistory: Boolean = true,
    val searchHistory: List<String> = emptyList(),
    val dailyContinueWatchingNudgeEnabled: Boolean = true,
    val dailyNudgeHour: Int = 20
) {
    companion object {
        const val DEFAULT_PIPED_INSTANCE = "https://api.piped.private.coffee"
        const val DEFAULT_INVIDIOUS_INSTANCE = "https://invidious.f5.si"
    }
}

class UserPreferencesStore(private val context: Context) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val SELECTED_TRACKS = stringSetPreferencesKey("selected_tracks")
        val SKILL_LEVEL = stringPreferencesKey("skill_level")
        val LEARNING_GOAL = stringPreferencesKey("learning_goal")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val DAILY_STUDY_HOURS = intPreferencesKey("daily_study_hours")
        val PREFERRED_STUDY_TIME = stringPreferencesKey("preferred_study_time")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val POMODORO_WORK_MINS = intPreferencesKey("pomodoro_work_mins")
        val POMODORO_BREAK_MINS = intPreferencesKey("pomodoro_break_mins")
        val AMBIENT_SOUND = stringPreferencesKey("ambient_sound")
        val PREFERRED_BACKEND = stringPreferencesKey("preferred_backend")
        val PIPED_INSTANCE_URL = stringPreferencesKey("piped_instance_url")
        val INVIDIOUS_INSTANCE_URL = stringPreferencesKey("invidious_instance_url")
        val PREFERRED_QUALITY = stringPreferencesKey("preferred_quality")
        val DOUBLE_TAP_SKIP_SECONDS = intPreferencesKey("double_tap_skip_seconds")
        val SPONSOR_BLOCK_ENABLED = booleanPreferencesKey("sponsor_block_enabled")
        val VIDEO_FIT_MODE = stringPreferencesKey("video_fit_mode")
        val CAPTIONS_ENABLED = booleanPreferencesKey("captions_enabled")
        val AUTO_CHECK_INSTANCES = booleanPreferencesKey("auto_check_instances_on_startup")
        val SKIP_SILENCE_ENABLED = booleanPreferencesKey("skip_silence_enabled")
        val VOLUME_BOOST_ENABLED = booleanPreferencesKey("volume_boost_enabled")
        val SHOW_COMMENTS_IN_PLAYER = booleanPreferencesKey("show_comments_in_player")
        val SAVE_SEARCH_HISTORY = booleanPreferencesKey("save_search_history")
        val SEARCH_HISTORY_JSON = stringPreferencesKey("search_history_json")
        val DAILY_NUDGE_ENABLED = booleanPreferencesKey("daily_continue_watching_nudge_enabled")
        val DAILY_NUDGE_HOUR = intPreferencesKey("daily_nudge_hour")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val historyList = parseHistoryJson(prefs[Keys.SEARCH_HISTORY_JSON])
        UserPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            selectedTracks = prefs[Keys.SELECTED_TRACKS] ?: emptySet(),
            skillLevel = prefs[Keys.SKILL_LEVEL] ?: "Intermediate",
            learningGoal = prefs[Keys.LEARNING_GOAL] ?: "Interviews",
            preferredLanguage = prefs[Keys.PREFERRED_LANGUAGE] ?: "Both",
            dailyStudyHours = prefs[Keys.DAILY_STUDY_HOURS] ?: 4,
            preferredStudyTime = prefs[Keys.PREFERRED_STUDY_TIME] ?: "Morning",
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                ThemeMode.entries.find { it.name == name }
            } ?: ThemeMode.SYSTEM,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            pomodoroWorkMinutes = prefs[Keys.POMODORO_WORK_MINS] ?: 25,
            pomodoroBreakMinutes = prefs[Keys.POMODORO_BREAK_MINS] ?: 5,
            selectedAmbientSound = prefs[Keys.AMBIENT_SOUND]?.let { name ->
                AmbientSound.entries.find { it.name == name }
            } ?: AmbientSound.SILENT,
            preferredBackend = prefs[Keys.PREFERRED_BACKEND]?.let { name ->
                PlaybackBackend.entries.find { it.name == name }
            } ?: PlaybackBackend.AUTO,
            pipedInstanceUrl = prefs[Keys.PIPED_INSTANCE_URL] ?: UserPreferences.DEFAULT_PIPED_INSTANCE,
            invidiousInstanceUrl = prefs[Keys.INVIDIOUS_INSTANCE_URL] ?: UserPreferences.DEFAULT_INVIDIOUS_INSTANCE,
            preferredQuality = prefs[Keys.PREFERRED_QUALITY]?.let { name ->
                VideoQualityPref.entries.find { it.name == name }
            } ?: VideoQualityPref.AUTO,
            doubleTapSkipSeconds = prefs[Keys.DOUBLE_TAP_SKIP_SECONDS] ?: 10,
            sponsorBlockEnabled = prefs[Keys.SPONSOR_BLOCK_ENABLED] ?: true,
            videoFitMode = prefs[Keys.VIDEO_FIT_MODE]?.let { name ->
                VideoFitMode.entries.find { it.name == name }
            } ?: VideoFitMode.FIT,
            captionsEnabled = prefs[Keys.CAPTIONS_ENABLED] ?: false,
            autoCheckInstancesOnStartup = prefs[Keys.AUTO_CHECK_INSTANCES] ?: true,
            skipSilenceEnabled = prefs[Keys.SKIP_SILENCE_ENABLED] ?: false,
            volumeBoostEnabled = prefs[Keys.VOLUME_BOOST_ENABLED] ?: false,
            showCommentsInPlayer = prefs[Keys.SHOW_COMMENTS_IN_PLAYER] ?: true,
            saveSearchHistory = prefs[Keys.SAVE_SEARCH_HISTORY] ?: true,
            searchHistory = historyList,
            dailyContinueWatchingNudgeEnabled = prefs[Keys.DAILY_NUDGE_ENABLED] ?: true,
            dailyNudgeHour = (prefs[Keys.DAILY_NUDGE_HOUR] ?: 20).coerceIn(0, 23)
        )
    }

    suspend fun saveOnboardingResult(
        tracks: Set<String>,
        skillLevel: String,
        learningGoal: String,
        preferredLanguage: String,
        dailyHours: Int,
        preferredTime: String
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = true
            prefs[Keys.SELECTED_TRACKS] = tracks
            prefs[Keys.SKILL_LEVEL] = skillLevel
            prefs[Keys.LEARNING_GOAL] = learningGoal
            prefs[Keys.PREFERRED_LANGUAGE] = preferredLanguage
            prefs[Keys.DAILY_STUDY_HOURS] = dailyHours
            prefs[Keys.PREFERRED_STUDY_TIME] = preferredTime
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DYNAMIC_COLOR] = enabled
        }
    }

    suspend fun setPomodoroConfig(workMinutes: Int, breakMinutes: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.POMODORO_WORK_MINS] = workMinutes
            prefs[Keys.POMODORO_BREAK_MINS] = breakMinutes
        }
    }

    suspend fun setAmbientSound(sound: AmbientSound) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AMBIENT_SOUND] = sound.name
        }
    }

    suspend fun setPlaybackBackend(backend: PlaybackBackend) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PREFERRED_BACKEND] = backend.name
        }
    }

    suspend fun setPipedInstanceUrl(url: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PIPED_INSTANCE_URL] = url.trim().removeSuffix("/")
        }
    }

    suspend fun setInvidiousInstanceUrl(url: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.INVIDIOUS_INSTANCE_URL] = url.trim().removeSuffix("/")
        }
    }

    suspend fun setPreferredQuality(quality: VideoQualityPref) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PREFERRED_QUALITY] = quality.name
        }
    }

    suspend fun setDoubleTapSkipSeconds(seconds: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DOUBLE_TAP_SKIP_SECONDS] = seconds.coerceIn(5, 60)
        }
    }

    suspend fun setSponsorBlockEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SPONSOR_BLOCK_ENABLED] = enabled
        }
    }

    suspend fun setVideoFitMode(mode: VideoFitMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.VIDEO_FIT_MODE] = mode.name
        }
    }

    suspend fun setCaptionsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CAPTIONS_ENABLED] = enabled
        }
    }

    suspend fun setAutoCheckInstancesOnStartup(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_CHECK_INSTANCES] = enabled
        }
    }

    suspend fun setSkipSilenceEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SKIP_SILENCE_ENABLED] = enabled
        }
    }

    suspend fun setVolumeBoostEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.VOLUME_BOOST_ENABLED] = enabled
        }
    }

    suspend fun setShowCommentsInPlayer(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SHOW_COMMENTS_IN_PLAYER] = enabled
        }
    }

    suspend fun setSaveSearchHistory(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SAVE_SEARCH_HISTORY] = enabled
        }
    }

    suspend fun setDailyContinueWatchingNudge(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DAILY_NUDGE_ENABLED] = enabled
        }
    }

    suspend fun setDailyNudgeHour(hour: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DAILY_NUDGE_HOUR] = hour.coerceIn(0, 23)
        }
    }

    suspend fun recordSearchQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        context.dataStore.edit { prefs ->
            if (prefs[Keys.SAVE_SEARCH_HISTORY] == false) return@edit
            val current = parseHistoryJson(prefs[Keys.SEARCH_HISTORY_JSON]).toMutableList()
            current.removeAll { it.equals(trimmed, ignoreCase = true) }
            current.add(0, trimmed)
            prefs[Keys.SEARCH_HISTORY_JSON] = encodeHistoryJson(current.take(15))
        }
    }

    suspend fun removeSearchHistoryEntry(query: String) {
        context.dataStore.edit { prefs ->
            val current = parseHistoryJson(prefs[Keys.SEARCH_HISTORY_JSON])
                .filterNot { it.equals(query, ignoreCase = true) }
            prefs[Keys.SEARCH_HISTORY_JSON] = encodeHistoryJson(current)
        }
    }

    suspend fun clearSearchHistory() {
        context.dataStore.edit { prefs ->
            prefs[Keys.SEARCH_HISTORY_JSON] = "[]"
        }
    }

    private fun parseHistoryJson(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim()
                    if (item.isNotBlank()) add(item)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeHistoryJson(items: List<String>): String {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return arr.toString()
    }
}
