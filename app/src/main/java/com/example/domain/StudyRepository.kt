package com.example.domain

import com.example.data.local.AmbientSound
import com.example.data.local.PlaybackBackend
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesStore
import com.example.data.local.VideoFitMode
import com.example.data.local.VideoQualityPref
import com.example.data.local.dao.ChecklistDao
import com.example.data.local.dao.FocusSessionDao
import com.example.data.local.dao.TimetableDao
import com.example.data.local.dao.VideoNoteDao
import com.example.data.local.entity.ChecklistTaskEntity
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.StudyBlockCategory
import com.example.data.local.entity.TimetableBlockEntity
import com.example.data.local.entity.VideoNoteEntity
import com.example.data.local.entity.WhitelistedChannelEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalTime

data class StudyTrack(
    val id: String,
    val title: String,
    val shortChip: String,
    val subtitle: String,
    val category: String = "Software & Coding"
)

data class LanguageOptionItem(
    val id: String,
    val label: String,
    val nativeHint: String
)

data class CuratedChannel(
    val channelUrl: String,
    val name: String,
    val trackId: String,
    val topicTag: String,
    val language: String, // "English" or "Hindi-English"
    val focusSummary: String
) {
    fun toEntity(): WhitelistedChannelEntity = WhitelistedChannelEntity(
        channelUrl = channelUrl,
        name = name,
        subscriberText = "$focusSummary • $language",
        topicTag = topicTag
    )
}

object StudyTracksCatalog {
    val skillLevels = listOf("Beginner", "Intermediate", "Advanced")
    val learningGoals = listOf("Interviews", "Projects", "Exams", "Career", "University Courses", "Skill Mastery")
    val languageItems = listOf(
        LanguageOptionItem("All Languages", "All Languages", "Global Mix"),
        LanguageOptionItem("English", "English", "EN"),
        LanguageOptionItem("Hindi-English", "Hindi / Hinglish", "हिन्दी"),
        LanguageOptionItem("Spanish", "Spanish", "Español"),
        LanguageOptionItem("French", "French", "Français"),
        LanguageOptionItem("German", "German", "Deutsch"),
        LanguageOptionItem("Portuguese", "Portuguese", "Português"),
        LanguageOptionItem("Japanese", "Japanese", "日本語"),
        LanguageOptionItem("Korean", "Korean", "한국어"),
        LanguageOptionItem("Arabic", "Arabic", "العربية"),
        LanguageOptionItem("Tamil", "Tamil", "தமிழ்"),
        LanguageOptionItem("Telugu", "Telugu", "తెలుగు")
    )
    val languageOptions = languageItems.map { it.id }

    val trackCategories = listOf("Software & Coding", "Math & Sciences", "Exams & Skills")

    val allTracks = listOf(
        StudyTrack("DSA & C/C++", "DSA & C/C++", "DSA", "Algorithms, C++, Data Structures", "Software & Coding"),
        StudyTrack("Web Development", "Web Development", "Web Dev", "HTML, CSS, JS, React, Node", "Software & Coding"),
        StudyTrack("Python", "Python", "Python", "Core Python, Scripting, FastAPI", "Software & Coding"),
        StudyTrack("AI/ML", "AI/ML", "AI/ML", "Linear Algebra, PyTorch, LLMs", "Software & Coding"),
        StudyTrack("Data Analytics", "Data Analytics", "Data", "SQL, Excel, Power BI, Stats", "Software & Coding"),
        StudyTrack("Android Dev", "Android Dev", "Android", "Kotlin, Jetpack Compose", "Software & Coding"),
        StudyTrack("Core CS", "Core CS (OS, DBMS, CN)", "Core CS", "OS, DBMS, Networks, Architecture", "Software & Coding"),
        StudyTrack("System Design", "System Design", "System Design", "Distributed Systems, Scaling", "Software & Coding"),
        StudyTrack("DevOps & Cloud", "DevOps & Cloud", "DevOps", "Docker, Kubernetes, AWS, CI/CD", "Software & Coding"),
        StudyTrack("Cybersecurity", "Cybersecurity", "Security", "Networking, Ethical Hacking, CTF", "Software & Coding"),
        StudyTrack("UI/UX Design", "UI/UX Design", "UI/UX", "Figma, Design Systems, Product UX", "Software & Coding"),
        StudyTrack("Mathematics", "Mathematics", "Math", "Calculus, Linear Algebra, Stats, Discrete Math", "Math & Sciences"),
        StudyTrack("Physics & Chemistry", "Physics & Chemistry", "Science", "Mechanics, Quantum, Electromagnetism, Organic", "Math & Sciences"),
        StudyTrack("Competitive & GATE Exams", "GATE & Competitive Exams", "Exams", "GATE, JEE, Aptitude & Engineering Foundations", "Exams & Skills"),
        StudyTrack("Finance & Startups", "Finance & Startups", "Finance", "Economics, Investing, Startups & Product", "Exams & Skills"),
        StudyTrack("Productivity & Deep Work", "Productivity & Study Craft", "Study Craft", "Note Systems, Memory & Exam Prep", "Exams & Skills"),
        StudyTrack("Languages & Communication", "Languages & Speaking", "Languages", "Fluency, Technical Writing & Presentation", "Exams & Skills")
    )

    val popularChannels: List<CuratedChannel> = listOf(
        // DSA & C/C++
        CuratedChannel("https://www.youtube.com/@takeUforward", "take U forward (Striver)", "DSA & C/C++", "DSA", "English", "A2Z DSA Sheet & C++"),
        CuratedChannel("https://www.youtube.com/@NeetCode", "NeetCode", "DSA & C/C++", "DSA", "English", "Blind 75 & Coding Patterns"),
        CuratedChannel("https://www.youtube.com/@abdul_bari", "Abdul Bari", "DSA & C/C++", "DSA", "English", "Algorithms & C++ Deep Dives"),
        CuratedChannel("https://www.youtube.com/@JennyLecturesCSIT", "Jenny's Lectures CS IT", "DSA & C/C++", "C Language", "English", "C Language & Data Structures"),
        CuratedChannel("https://www.youtube.com/@CodeHelp", "CodeHelp - by Babbar", "DSA & C/C++", "DSA", "Hindi-English", "Complete C++ DSA Placement"),
        CuratedChannel("https://www.youtube.com/@ApnaCollegeOfficial", "Apna College", "DSA & C/C++", "DSA", "Hindi-English", "DSA, Java & C++ Foundations"),

        // Web Development
        CuratedChannel("https://www.youtube.com/@TraversyMedia", "Traversy Media", "Web Development", "Web Dev", "English", "Full-Stack Web Crash Courses"),
        CuratedChannel("https://www.youtube.com/@freecodecamp", "freeCodeCamp.org", "Web Development", "Web Dev", "English", "Full-Length CS & Web Courses"),
        CuratedChannel("https://www.youtube.com/@WebDevSimplified", "Web Dev Simplified", "Web Development", "Web Dev", "English", "Modern JS, CSS & React"),
        CuratedChannel("https://www.youtube.com/@Fireship", "Fireship", "Web Development", "Web Dev", "English", "High-Signal Modern Web Tech"),
        CuratedChannel("https://www.youtube.com/@chaiaurcode", "Chai aur Code", "Web Development", "Web Dev", "Hindi-English", "JS, React, Backend in Hindi"),

        // Python
        CuratedChannel("https://www.youtube.com/@coreyms", "Corey Schafer", "Python", "Python", "English", "Python Best Practices & Django"),
        CuratedChannel("https://www.youtube.com/@TechWithTim", "Tech With Tim", "Python", "Python", "English", "Python Projects & Backend"),
        CuratedChannel("https://www.youtube.com/@programmingwithmosh", "Programming with Mosh", "Python", "Python", "English", "Structured Python Tutorials"),
        CuratedChannel("https://www.youtube.com/@CodeWithHarry", "CodeWithHarry", "Python", "Python", "Hindi-English", "Python 100 Days & Projects"),

        // AI/ML
        CuratedChannel("https://www.youtube.com/@3blue1brown", "3Blue1Brown", "AI/ML", "AI/ML", "English", "Visual Math & Neural Networks"),
        CuratedChannel("https://www.youtube.com/@AndrejKarpathy", "Andrej Karpathy", "AI/ML", "AI/ML", "English", "Zero to Hero Deep Learning & LLMs"),
        CuratedChannel("https://www.youtube.com/@sentdex", "sentdex", "AI/ML", "AI/ML", "English", "Applied Machine Learning in Python"),
        CuratedChannel("https://www.youtube.com/@campusx-official", "CampusX", "AI/ML", "AI/ML", "Hindi-English", "100 Days of ML & Deep Learning"),

        // Data Analytics
        CuratedChannel("https://www.youtube.com/@statquest", "StatQuest with Josh Starmer", "Data Analytics", "Data", "English", "Crystal-Clear Stats & ML"),
        CuratedChannel("https://www.youtube.com/@AlexTheAnalyst", "Alex The Analyst", "Data Analytics", "Data", "English", "SQL, Excel, Tableau & Portfolios"),
        CuratedChannel("https://www.youtube.com/@LukeBarousse", "Luke Barousse", "Data Analytics", "Data", "English", "Data Analytics & Python for Data"),
        CuratedChannel("https://www.youtube.com/@codebasics", "codebasics", "Data Analytics", "Data", "Hindi-English", "Power BI, SQL & Data Science"),

        // Android Dev
        CuratedChannel("https://www.youtube.com/@PhilippLackner", "Philipp Lackner", "Android Dev", "Android", "English", "Kotlin, Compose & Clean Arch"),
        CuratedChannel("https://www.youtube.com/@AndroidDevelopers", "Android Developers", "Android Dev", "Android", "English", "Official Jetpack & Android Guides"),
        CuratedChannel("https://www.youtube.com/@StevdzaSan", "Stevdza-San", "Android Dev", "Android", "English", "Jetpack Compose & Room"),

        // Core CS
        CuratedChannel("https://www.youtube.com/@GateSmashers", "Gate Smashers", "Core CS", "Core CS", "Hindi-English", "OS, DBMS, CN & Compiler Design"),
        CuratedChannel("https://www.youtube.com/@cs50", "CS50", "Core CS", "Core CS", "English", "Harvard Computer Science"),
        CuratedChannel("https://www.youtube.com/@nesoacademy", "Neso Academy", "Core CS", "Core CS", "English", "OS, Digital Logic & Networks"),

        // System Design
        CuratedChannel("https://www.youtube.com/@ByteByteGo", "ByteByteGo", "System Design", "System Design", "English", "Visual System Design Patterns"),
        CuratedChannel("https://www.youtube.com/@gkcs", "Gaurav Sen", "System Design", "System Design", "English", "Distributed Systems & Interviews"),
        CuratedChannel("https://www.youtube.com/@jordanhasnolife5163", "Jordan has no life", "System Design", "System Design", "English", "Staff-Level System Design"),

        // DevOps & Cloud
        CuratedChannel("https://www.youtube.com/@TechWorldwithNana", "TechWorld with Nana", "DevOps & Cloud", "DevOps", "English", "Docker, Kubernetes & CI/CD"),
        CuratedChannel("https://www.youtube.com/@AbhishekVeeramalla", "Abhishek Veeramalla", "DevOps & Cloud", "DevOps", "English", "DevOps Zero to Hero & AWS"),

        // Cybersecurity
        CuratedChannel("https://www.youtube.com/@NetworkChuck", "NetworkChuck", "Cybersecurity", "Security", "English", "Networking, Linux & Ethical Hacking"),
        CuratedChannel("https://www.youtube.com/@_JohnHammond", "John Hammond", "Cybersecurity", "Security", "English", "CTFs, Malware & Security Labs"),
        CuratedChannel("https://www.youtube.com/@DavidBombal", "David Bombal", "Cybersecurity", "Security", "English", "CCNA, Wireshark & Cyber Defense"),

        // UI/UX Design
        CuratedChannel("https://www.youtube.com/@FluxAcademy", "Flux Academy", "UI/UX Design", "UI/UX", "English", "Web & Product UI Design"),
        CuratedChannel("https://www.youtube.com/@Mizko", "Mizko", "UI/UX Design", "UI/UX", "English", "Figma Systems & UX Craft"),
        CuratedChannel("https://www.youtube.com/@Figma", "Figma", "UI/UX Design", "UI/UX", "English", "Official Design Tooling & Systems"),

        // Mathematics
        CuratedChannel("https://www.youtube.com/@ProfessorLeonard", "Professor Leonard", "Mathematics", "Math", "English", "Full Calculus, Algebra & Differential Eq"),
        CuratedChannel("https://www.youtube.com/@khanacademy", "Khan Academy", "Mathematics", "Math", "English", "Algebra, Calculus & Foundations"),

        // Physics & Chemistry
        CuratedChannel("https://www.youtube.com/@MITOpenCourseWare", "MIT OpenCourseWare", "Physics & Chemistry", "Science", "English", "University Physics, Chemistry & Engineering"),
        CuratedChannel("https://www.youtube.com/@TheOrganicChemistryTutor", "The Organic Chemistry Tutor", "Physics & Chemistry", "Science", "English", "Physics, Chemistry & Calculus"),

        // Competitive & GATE Exams
        CuratedChannel("https://www.youtube.com/@PhysicsWallah", "Physics Wallah", "Competitive & GATE Exams", "Exams", "Hindi-English", "JEE, NEET & Engineering Exam Prep"),

        // Finance & Startups
        CuratedChannel("https://www.youtube.com/@ycombinator", "Y Combinator", "Finance & Startups", "Finance", "English", "Startup School, Product & Founders"),

        // Productivity & Deep Work
        CuratedChannel("https://www.youtube.com/@aliabdaal", "Ali Abdaal", "Productivity & Deep Work", "Study Craft", "English", "Evidence-Based Study & Productivity"),
        CuratedChannel("https://www.youtube.com/@Thomasfrank", "Thomas Frank", "Productivity & Deep Work", "Study Craft", "English", "Focus Systems & Note Craft"),

        // Languages & Communication
        CuratedChannel("https://www.youtube.com/@TEDx", "TEDx Talks", "Languages & Communication", "Languages", "English", "Clear Speaking & Ideas Worth Sharing")
    )

    fun curatedChannelsFor(
        selectedTracks: Set<String>,
        preferredLanguage: String = "All Languages",
        includeAllFields: Boolean = false
    ): List<CuratedChannel> {
        val byTrack = if (includeAllFields || selectedTracks.isEmpty()) {
            popularChannels
        } else {
            popularChannels.filter { it.trackId in selectedTracks }
        }
        val byLanguage = when (preferredLanguage) {
            "English" -> byTrack.filter { it.language == "English" }
            "Hindi-English" -> byTrack.filter { it.language == "Hindi-English" }
            "All Languages", "Both" -> byTrack
            else -> byTrack
        }
        return byLanguage.ifEmpty { byTrack }
    }

    fun starterChannelsFor(
        selectedTracks: Set<String>,
        preferredLanguage: String = "All Languages"
    ): List<WhitelistedChannelEntity> {
        val filtered = curatedChannelsFor(
            selectedTracks = selectedTracks,
            preferredLanguage = preferredLanguage,
            includeAllFields = false
        )
        return filtered.map { it.toEntity() }
    }

    fun inferTopicTag(text: String, fallback: String = "General"): String {
        val lower = text.lowercase()
        return when {
            listOf("dsa", "leetcode", "striver", "neetcode", "algorithm", "c++", "cpp").any { it in lower } -> "DSA"
            listOf("c language", "c programming", "jenny").any { it in lower } -> "C Language"
            listOf("react", "javascript", "typescript", "html", "css", "web", "node", "next.js", "frontend").any { it in lower } -> "Web Dev"
            listOf("python", "django", "fastapi", "flask").any { it in lower } -> "Python"
            listOf("machine learning", "deep learning", "neural", "pytorch", "llm", "ai", "karpathy").any { it in lower } -> "AI/ML"
            listOf("sql", "tableau", "power bi", "analytics", "statistics", "excel", "data").any { it in lower } -> "Data"
            listOf("android", "kotlin", "compose", "jetpack").any { it in lower } -> "Android"
            listOf("system design", "distributed", "microservices", "bytebytego", "scaling").any { it in lower } -> "System Design"
            listOf("devops", "docker", "kubernetes", "aws", "cloud", "terraform", "linux").any { it in lower } -> "DevOps"
            listOf("cyber", "security", "hacking", "ctf", "pentest", "network").any { it in lower } -> "Security"
            listOf("figma", "ui/ux", "ux design", "ui design", "typography").any { it in lower } -> "UI/UX"
            listOf("os", "dbms", "computer network", "cs50", "gate", "compiler").any { it in lower } -> "Core CS"
            listOf("calculus", "linear algebra", "mathematics", "discrete math", "theorem").any { it in lower } -> "Math"
            listOf("physics", "chemistry", "quantum", "thermodynamics", "mit ocw").any { it in lower } -> "Science"
            listOf("startup", "finance", "economics", "investing", "y combinator").any { it in lower } -> "Finance"
            else -> fallback
        }
    }
}

class StudyRepository(
    private val noteDao: VideoNoteDao,
    private val timetableDao: TimetableDao,
    private val focusSessionDao: FocusSessionDao,
    private val checklistDao: ChecklistDao,
    private val preferencesStore: UserPreferencesStore,
    private val reminderScheduler: StudyReminderScheduler
) {
    val preferencesFlow: Flow<UserPreferences> = preferencesStore.preferencesFlow
    val allNotes: Flow<List<VideoNoteEntity>> = noteDao.observeAllNotes()
    val allTimetableBlocks: Flow<List<TimetableBlockEntity>> = timetableDao.observeAllBlocks()
    val allFocusSessions: Flow<List<FocusSessionEntity>> = focusSessionDao.observeAllSessions()
    val allChecklistTasks: Flow<List<ChecklistTaskEntity>> = checklistDao.observeAllTasks()

    fun observeNotesForVideo(videoId: String): Flow<List<VideoNoteEntity>> =
        noteDao.observeNotesForVideo(videoId)

    fun observeBlocksForDay(epochDay: Long): Flow<List<TimetableBlockEntity>> =
        timetableDao.observeBlocksForDay(epochDay)

    fun observeChecklistForDay(epochDay: Long): Flow<List<ChecklistTaskEntity>> =
        checklistDao.observeTasksForDay(epochDay)

    suspend fun addVideoNote(
        videoId: String,
        videoTitle: String,
        channelName: String,
        timestampSeconds: Long,
        noteText: String,
        topicTag: String
    ) {
        noteDao.insertNote(
            VideoNoteEntity(
                videoId = videoId,
                videoTitle = videoTitle,
                channelName = channelName,
                timestampSeconds = timestampSeconds.coerceAtLeast(0L),
                noteText = noteText.trim(),
                topicTag = topicTag
            )
        )
    }

    suspend fun deleteNote(noteId: Long) {
        noteDao.deleteNoteById(noteId)
    }

    suspend fun saveOrUpdateBlock(block: TimetableBlockEntity): Long {
        val id = timetableDao.insertBlock(block)
        if (block.reminderEnabled) {
            reminderScheduler.scheduleBlockReminder(block.copy(id = id))
        }
        return id
    }

    suspend fun setBlockCompleted(blockId: Long, completed: Boolean) {
        timetableDao.setBlockCompleted(blockId, completed)
    }

    suspend fun shiftBlockToTomorrow(block: TimetableBlockEntity) {
        val tomorrow = block.dateEpochDay + 1L
        timetableDao.shiftBlockToDay(block.id, tomorrow)
        if (block.reminderEnabled) {
            reminderScheduler.scheduleBlockReminder(block.copy(dateEpochDay = tomorrow))
        }
    }

    suspend fun deleteBlock(blockId: Long) {
        timetableDao.deleteBlockById(blockId)
        reminderScheduler.cancelBlockReminder(blockId)
    }

    suspend fun scheduleLectureBlock(
        title: String,
        topicTag: String,
        durationSeconds: Long,
        dayOffset: Long = 0L
    ): TimetableBlockEntity {
        val targetEpochDay = LocalDate.now().toEpochDay() + dayOffset
        val durationMinutes = ((durationSeconds + 59L) / 60L).toInt().coerceIn(20, 120)
        val existingForDay = timetableDao.getAllBlocksSync()
            .filter { it.dateEpochDay == targetEpochDay }
        val nowTime = LocalTime.now()
        val nowMinutes = if (dayOffset == 0L) {
            nowTime.hour * 60 + nowTime.minute
        } else {
            9 * 60
        }
        val startMinute = computeNextStudySlotMinutes(
            existingBlocks = existingForDay,
            nowMinutesOfDay = nowMinutes,
            blockDurationMinutes = durationMinutes
        )
        val cleanTitle = title.trim().ifBlank { "Study Lecture" }
        val block = TimetableBlockEntity(
            dateEpochDay = targetEpochDay,
            title = cleanTitle,
            category = StudyBlockCategory.VIDEO_LEARNING.name,
            startMinuteOfDay = startMinute,
            durationMinutes = durationMinutes,
            isCompleted = false,
            reminderEnabled = true,
            topicTag = topicTag.ifBlank { "General" }
        )
        val savedId = saveOrUpdateBlock(block)
        return block.copy(id = savedId)
    }

    suspend fun logFocusSession(
        durationMinutes: Int,
        mode: String,
        ambientSound: AmbientSound
    ) {
        val today = LocalDate.now().toEpochDay()
        focusSessionDao.insertSession(
            FocusSessionEntity(
                dateEpochDay = today,
                durationMinutes = durationMinutes,
                mode = mode,
                ambientSound = ambientSound.label
            )
        )
    }

    suspend fun addChecklistTask(
        title: String,
        topicTag: String,
        dateEpochDay: Long = LocalDate.now().toEpochDay()
    ) {
        checklistDao.insertTask(
            ChecklistTaskEntity(
                dateEpochDay = dateEpochDay,
                title = title.trim(),
                topicTag = topicTag
            )
        )
    }

    suspend fun toggleChecklistTask(taskId: Long, completed: Boolean) {
        checklistDao.setTaskCompleted(taskId, completed)
    }

    suspend fun deleteChecklistTask(taskId: Long) {
        checklistDao.deleteTaskById(taskId)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        preferencesStore.setThemeMode(mode)
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        preferencesStore.setDynamicColor(enabled)
    }

    suspend fun setPomodoroConfig(workMinutes: Int, breakMinutes: Int) {
        preferencesStore.setPomodoroConfig(workMinutes, breakMinutes)
    }

    suspend fun setAmbientSound(sound: AmbientSound) {
        preferencesStore.setAmbientSound(sound)
    }

    suspend fun setPlaybackBackend(backend: PlaybackBackend) {
        preferencesStore.setPlaybackBackend(backend)
    }

    suspend fun setPipedInstanceUrl(url: String) {
        preferencesStore.setPipedInstanceUrl(url)
    }

    suspend fun setInvidiousInstanceUrl(url: String) {
        preferencesStore.setInvidiousInstanceUrl(url)
    }

    suspend fun setPreferredQuality(quality: VideoQualityPref) {
        preferencesStore.setPreferredQuality(quality)
    }

    suspend fun setDoubleTapSkipSeconds(seconds: Int) {
        preferencesStore.setDoubleTapSkipSeconds(seconds)
    }

    suspend fun setSponsorBlockEnabled(enabled: Boolean) {
        preferencesStore.setSponsorBlockEnabled(enabled)
    }

    suspend fun setVideoFitMode(mode: VideoFitMode) {
        preferencesStore.setVideoFitMode(mode)
    }

    suspend fun setCaptionsEnabled(enabled: Boolean) {
        preferencesStore.setCaptionsEnabled(enabled)
    }

    suspend fun setAutoCheckInstancesOnStartup(enabled: Boolean) {
        preferencesStore.setAutoCheckInstancesOnStartup(enabled)
    }

    suspend fun setSkipSilenceEnabled(enabled: Boolean) {
        preferencesStore.setSkipSilenceEnabled(enabled)
    }

    suspend fun setVolumeBoostEnabled(enabled: Boolean) {
        preferencesStore.setVolumeBoostEnabled(enabled)
    }

    suspend fun setShowCommentsInPlayer(enabled: Boolean) {
        preferencesStore.setShowCommentsInPlayer(enabled)
    }

    suspend fun setSaveSearchHistory(enabled: Boolean) {
        preferencesStore.setSaveSearchHistory(enabled)
    }

    suspend fun setDailyContinueWatchingNudge(enabled: Boolean, hour: Int) {
        preferencesStore.setDailyContinueWatchingNudge(enabled)
        preferencesStore.setDailyNudgeHour(hour)
        if (enabled) {
            reminderScheduler.scheduleDailyContinueWatchingNudge(hour)
        } else {
            reminderScheduler.cancelDailyContinueWatchingNudge()
        }
    }

    fun triggerContinueWatchingNudgePreview(video: com.example.data.local.entity.CachedVideoEntity?) {
        reminderScheduler.postContinueWatchingPreview(video)
    }

    suspend fun recordSearchQuery(query: String) {
        preferencesStore.recordSearchQuery(query)
    }

    suspend fun removeSearchHistoryEntry(query: String) {
        preferencesStore.removeSearchHistoryEntry(query)
    }

    suspend fun clearSearchHistory() {
        preferencesStore.clearSearchHistory()
    }

    suspend fun completeOnboardingSetup(
        selectedTracks: Set<String>,
        skillLevel: String,
        learningGoal: String,
        preferredLanguage: String,
        dailyHours: Int,
        preferredTime: String,
        selectedChannels: List<WhitelistedChannelEntity>,
        youTubeRepository: YouTubeRepository,
        seedTimetableAndChecklist: Boolean = true
    ) {
        val channelsToSeed = selectedChannels.ifEmpty {
            StudyTracksCatalog.starterChannelsFor(selectedTracks, preferredLanguage)
        }
        youTubeRepository.seedStarterChannels(channelsToSeed)

        if (seedTimetableAndChecklist) {
            val today = LocalDate.now().toEpochDay()
            val blocks = generateBalancedTimetable(
                epochDay = today,
                selectedTracks = selectedTracks,
                skillLevel = skillLevel,
                learningGoal = learningGoal,
                dailyHours = dailyHours,
                preferredTime = preferredTime
            )
            blocks.forEach { block ->
                val id = timetableDao.insertBlock(block)
                if (block.reminderEnabled) {
                    reminderScheduler.scheduleBlockReminder(block.copy(id = id))
                }
            }

            val initialTasks = generateStarterChecklist(today, selectedTracks, skillLevel, learningGoal)
            checklistDao.insertTasks(initialTasks)
        }

        preferencesStore.saveOnboardingResult(
            tracks = selectedTracks,
            skillLevel = skillLevel,
            learningGoal = learningGoal,
            preferredLanguage = preferredLanguage,
            dailyHours = dailyHours,
            preferredTime = preferredTime
        )
    }

    private fun generateBalancedTimetable(
        epochDay: Long,
        selectedTracks: Set<String>,
        skillLevel: String,
        learningGoal: String,
        dailyHours: Int,
        preferredTime: String
    ): List<TimetableBlockEntity> {
        val primaryTopic = StudyTracksCatalog.allTracks
            .firstOrNull { it.id in selectedTracks }?.shortChip ?: "DSA"
        val secondaryTopic = StudyTracksCatalog.allTracks
            .filter { it.id in selectedTracks }
            .getOrNull(1)?.shortChip ?: primaryTopic

        val baseStartMinute = when (preferredTime) {
            "Morning" -> 8 * 60 + 30
            "Evening" -> 17 * 60 + 30
            else -> 20 * 60 + 30
        }

        val totalMinutes = (dailyHours.coerceIn(1, 10)) * 60
        val (videoRatio, practiceRatio) = when (skillLevel) {
            "Beginner" -> 0.50 to 0.35
            "Advanced" -> 0.30 to 0.55
            else -> 0.40 to 0.45
        }
        val videoMinutes = (totalMinutes * videoRatio).toInt().coerceAtLeast(30)
        val practiceMinutes = (totalMinutes * practiceRatio).toInt().coerceAtLeast(30)
        val revisionMinutes = (totalMinutes - videoMinutes - practiceMinutes).coerceAtLeast(20)

        val practiceTitle = when (learningGoal) {
            "Interviews" -> "Timed $primaryTopic Interview Problems"
            "Projects" -> "Build $primaryTopic Portfolio Feature"
            "Exams" -> "Solve $primaryTopic Past Papers & Exercises"
            else -> "Hands-on $primaryTopic Coding Practice"
        }

        val block1Start = baseStartMinute
        val block2Start = (block1Start + videoMinutes + 15) % (24 * 60)
        val block3Start = (block2Start + practiceMinutes + 15) % (24 * 60)

        return listOf(
            TimetableBlockEntity(
                dateEpochDay = epochDay,
                title = "Watch $primaryTopic ($skillLevel) Lecture & Take Notes",
                category = StudyBlockCategory.VIDEO_LEARNING.name,
                startMinuteOfDay = block1Start,
                durationMinutes = videoMinutes,
                topicTag = primaryTopic
            ),
            TimetableBlockEntity(
                dateEpochDay = epochDay,
                title = practiceTitle,
                category = StudyBlockCategory.CODING_PRACTICE.name,
                startMinuteOfDay = block2Start,
                durationMinutes = practiceMinutes,
                topicTag = primaryTopic
            ),
            TimetableBlockEntity(
                dateEpochDay = epochDay,
                title = "Timestamp Notes & $secondaryTopic Active Recall",
                category = StudyBlockCategory.REVISION.name,
                startMinuteOfDay = block3Start,
                durationMinutes = revisionMinutes,
                topicTag = secondaryTopic
            )
        )
    }

    private fun generateStarterChecklist(
        epochDay: Long,
        selectedTracks: Set<String>,
        skillLevel: String,
        learningGoal: String
    ): List<ChecklistTaskEntity> {
        val tasks = mutableListOf<ChecklistTaskEntity>()
        val difficultyLabel = when (skillLevel) {
            "Beginner" -> "fundamental"
            "Advanced" -> "hard/optimization"
            else -> "medium"
        }
        if ("DSA & C/C++" in selectedTracks || selectedTracks.isEmpty()) {
            tasks += ChecklistTaskEntity(
                dateEpochDay = epochDay,
                title = "Solve 2 $difficultyLabel DSA problems",
                topicTag = "DSA"
            )
        }
        if ("Web Development" in selectedTracks) {
            tasks += ChecklistTaskEntity(
                dateEpochDay = epochDay,
                title = "Build & commit one responsive component",
                topicTag = "Web Dev"
            )
        }
        if ("System Design" in selectedTracks) {
            tasks += ChecklistTaskEntity(
                dateEpochDay = epochDay,
                title = "Sketch 1 scalable architecture diagram",
                topicTag = "System Design"
            )
        }
        if ("DevOps & Cloud" in selectedTracks) {
            tasks += ChecklistTaskEntity(
                dateEpochDay = epochDay,
                title = "Write or test a Dockerfile / CI step",
                topicTag = "DevOps"
            )
        }
        if ("Cybersecurity" in selectedTracks) {
            tasks += ChecklistTaskEntity(
                dateEpochDay = epochDay,
                title = "Complete 1 lab or networking challenge",
                topicTag = "Security"
            )
        }
        if ("UI/UX Design" in selectedTracks) {
            tasks += ChecklistTaskEntity(
                dateEpochDay = epochDay,
                title = "Redesign 1 mobile screen wireframe in Figma",
                topicTag = "UI/UX"
            )
        }
        if ("Python" in selectedTracks || "AI/ML" in selectedTracks || "Data Analytics" in selectedTracks) {
            tasks += ChecklistTaskEntity(
                dateEpochDay = epochDay,
                title = "Write clean script or notebook exercise",
                topicTag = if ("AI/ML" in selectedTracks) "AI/ML" else if ("Data Analytics" in selectedTracks) "Data" else "Python"
            )
        }
        if ("Android Dev" in selectedTracks) {
            tasks += ChecklistTaskEntity(
                dateEpochDay = epochDay,
                title = "Practice a Compose UI & state exercise",
                topicTag = "Android"
            )
        }
        if ("Core CS" in selectedTracks) {
            tasks += ChecklistTaskEntity(
                dateEpochDay = epochDay,
                title = "Summarize 1 OS or DBMS concept in notes",
                topicTag = "Core CS"
            )
        }
        val goalTask = when (learningGoal) {
            "Interviews" -> "Review 5 interview flashcards or notes"
            "Projects" -> "Push today's project milestone to GitHub"
            "Exams" -> "Revise today's key lecture timestamps"
            else -> "Push today's practice code to GitHub"
        }
        tasks += ChecklistTaskEntity(
            dateEpochDay = epochDay,
            title = goalTask,
            topicTag = "Routine"
        )
        return tasks.take(4)
    }

    companion object {
        fun computeNextStudySlotMinutes(
            existingBlocks: List<TimetableBlockEntity>,
            nowMinutesOfDay: Int,
            blockDurationMinutes: Int
        ): Int {
            val roundedNow = ((nowMinutesOfDay + 14) / 15) * 15
            var candidate = roundedNow.coerceAtLeast(9 * 60)
            val sorted = existingBlocks.sortedBy { it.startMinuteOfDay }
            for (block in sorted) {
                val blockEnd = block.startMinuteOfDay + block.durationMinutes
                val candidateEnd = candidate + blockDurationMinutes
                if (candidate < blockEnd && candidateEnd > block.startMinuteOfDay) {
                    candidate = ((blockEnd + 14) / 15) * 15
                }
            }
            return candidate.coerceIn(7 * 60, 22 * 60)
        }

        fun formatMinuteSlot(minuteOfDay: Int): String {
            val h24 = (minuteOfDay / 60).coerceIn(0, 23)
            val min = (minuteOfDay % 60).coerceIn(0, 59)
            val amPm = if (h24 < 12) "AM" else "PM"
            val h12 = when {
                h24 == 0 -> 12
                h24 > 12 -> h24 - 12
                else -> h24
            }
            return String.format(java.util.Locale.US, "%d:%02d %s", h12, min, amPm)
        }
    }
}
