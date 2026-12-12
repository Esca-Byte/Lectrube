package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.download.LectureDownloadManager
import com.example.data.extractor.DownloaderImpl
import com.example.data.extractor.ReturnYouTubeDislikeService
import com.example.data.extractor.SponsorBlockService
import com.example.data.extractor.YouTubeExtractorService
import com.example.data.local.FocusDeckDatabase
import com.example.data.local.UserPreferencesStore
import com.example.domain.AmbientSoundEngine
import com.example.domain.StudyReminderScheduler
import com.example.domain.StudyRepository
import com.example.domain.WorkspaceBackupManager
import com.example.domain.YouTubeRepository
import com.example.playback.PlaybackSessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization

class AppContainer(application: Application) {
    val database: FocusDeckDatabase = FocusDeckDatabase.getInstance(application)
    val preferencesStore: UserPreferencesStore = UserPreferencesStore(application)
    val extractorService: YouTubeExtractorService = YouTubeExtractorService()
    val sponsorBlockService: SponsorBlockService = SponsorBlockService()
    val dislikeService: ReturnYouTubeDislikeService = ReturnYouTubeDislikeService()
    val downloadManager: LectureDownloadManager = LectureDownloadManager(
        appContext = application.applicationContext,
        downloadDao = database.downloadedLectureDao()
    )
    val backupManager: WorkspaceBackupManager = WorkspaceBackupManager(
        channelDao = database.channelDao(),
        playlistDao = database.playlistDao(),
        videoDao = database.videoDao(),
        noteDao = database.videoNoteDao(),
        timetableDao = database.timetableDao()
    )
    val reminderScheduler: StudyReminderScheduler = StudyReminderScheduler(application)
    val ambientSoundEngine: AmbientSoundEngine = AmbientSoundEngine()

    val youTubeRepository: YouTubeRepository = YouTubeRepository(
        extractorService = extractorService,
        channelDao = database.channelDao(),
        videoDao = database.videoDao(),
        playlistDao = database.playlistDao(),
        sponsorBlockService = sponsorBlockService,
        dislikeService = dislikeService,
        downloadManager = downloadManager
    )

    val studyRepository: StudyRepository = StudyRepository(
        noteDao = database.videoNoteDao(),
        timetableDao = database.timetableDao(),
        focusSessionDao = database.focusSessionDao(),
        checklistDao = database.checklistDao(),
        preferencesStore = preferencesStore,
        reminderScheduler = reminderScheduler
    )

    val playbackSessionManager: PlaybackSessionManager = PlaybackSessionManager(
        appContext = application.applicationContext,
        youTubeRepository = youTubeRepository,
        studyRepository = studyRepository
    )
}

class FocusDeckApplication : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        NewPipe.init(DownloaderImpl.getInstance(), Localization("en", "US"), ContentCountry("US"))
        StudyReminderScheduler.createNotificationChannel(this)
        container = AppContainer(this)

        // Pre-warm Media3 ExoPlayer 256MB LRU disk cache on background thread (FluxTube pattern)
        appScope.launch {
            runCatching { container.playbackSessionManager.preWarmMediaCache() }
        }

        // FluxTube-style automatic fastest proxy discovery on startup + Daily Continue Watching Smart Nudge
        appScope.launch {
            runCatching {
                val prefs = container.preferencesStore.preferencesFlow.first()
                if (prefs.dailyContinueWatchingNudgeEnabled) {
                    container.reminderScheduler.scheduleDailyContinueWatchingNudge(prefs.dailyNudgeHour)
                }
                if (prefs.autoCheckInstancesOnStartup &&
                    prefs.preferredBackend != com.example.data.local.PlaybackBackend.NEWPIPE &&
                    prefs.preferredBackend != com.example.data.local.PlaybackBackend.EMBEDDED
                ) {
                    delay(3000L)
                    val (fastestPiped, fastestInvidious) =
                        container.youTubeRepository.benchmarkFastestInstances(forceRefresh = false)
                    if (!fastestPiped.isNullOrBlank()) {
                        container.preferencesStore.setPipedInstanceUrl(fastestPiped)
                    }
                    if (!fastestInvidious.isNullOrBlank()) {
                        container.preferencesStore.setInvidiousInstanceUrl(fastestInvidious)
                    }
                }
            }
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_image_cache"))
                    .maxSizeBytes(80L * 1024L * 1024L)
                    .build()
            }
            .crossfade(160)
            .respectCacheHeaders(false)
            .build()
    }
}
