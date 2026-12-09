package com.example.domain

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.local.FocusDeckDatabase
import com.example.data.local.UserPreferencesStore
import com.example.data.local.dao.VideoDao
import com.example.data.local.entity.TimetableBlockEntity
import com.example.ui.components.formatTimestampSeconds
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class StudyReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val title = inputData.getString(KEY_TITLE) ?: "Study block starting soon"
        val body = inputData.getString(KEY_BODY) ?: "Time for your focused coding session."
        val notifId = inputData.getInt(KEY_NOTIF_ID, 1001)
        StudyReminderScheduler.postNotification(applicationContext, notifId, title, body)
        return Result.success()
    }

    companion object {
        const val KEY_TITLE = "title"
        const val KEY_BODY = "body"
        const val KEY_NOTIF_ID = "notif_id"
    }
}

class DailyContinueWatchingWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = runCatching {
            UserPreferencesStore(applicationContext).preferencesFlow.first()
        }.getOrNull() ?: return Result.success()

        if (!prefs.dailyContinueWatchingNudgeEnabled) {
            return Result.success()
        }

        val videoDao = FocusDeckDatabase.getInstance(applicationContext).videoDao()
        StudyReminderScheduler.postContinueWatchingNudgeFromDao(applicationContext, videoDao)
        return Result.success()
    }
}

class StudyReminderScheduler(private val context: Context) {

    fun scheduleBlockReminder(block: TimetableBlockEntity) {
        val workManager = WorkManager.getInstance(context)
        val blockDate = LocalDate.ofEpochDay(block.dateEpochDay)
        val blockTime = LocalTime.of(
            (block.startMinuteOfDay / 60).coerceIn(0, 23),
            (block.startMinuteOfDay % 60).coerceIn(0, 59)
        )
        val zone = ZoneId.systemDefault()
        val triggerTime = ZonedDateTime.of(blockDate, blockTime, zone).minusMinutes(5)
        val delayMs = triggerTime.toInstant().toEpochMilli() - Instant.now().toEpochMilli()

        if (delayMs <= 0L) return

        val data = Data.Builder()
            .putString(StudyReminderWorker.KEY_TITLE, "Up next: ${block.title}")
            .putString(
                StudyReminderWorker.KEY_BODY,
                "Starts in 5 minutes (${block.durationMinutes} min ${block.topicTag} block)."
            )
            .putInt(StudyReminderWorker.KEY_NOTIF_ID, block.id.toInt() + 2000)
            .build()

        val request = OneTimeWorkRequestBuilder<StudyReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(data)
            .build()

        workManager.enqueueUniqueWork(
            workNameForBlock(block.id),
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelBlockReminder(blockId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork(workNameForBlock(blockId))
    }

    fun scheduleDailyContinueWatchingNudge(targetHour: Int) {
        val now = ZonedDateTime.now()
        var nextTrigger = now
            .withHour(targetHour.coerceIn(0, 23))
            .withMinute(0)
            .withSecond(0)
            .withNano(0)
        if (!nextTrigger.isAfter(now)) {
            nextTrigger = nextTrigger.plusDays(1)
        }
        val initialDelayMinutes = Duration.between(now, nextTrigger).toMinutes().coerceAtLeast(1L)

        val request = PeriodicWorkRequestBuilder<DailyContinueWatchingWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            DAILY_NUDGE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancelDailyContinueWatchingNudge() {
        WorkManager.getInstance(context).cancelUniqueWork(DAILY_NUDGE_WORK_NAME)
    }

    suspend fun sendContinueWatchingNudgeNow(videoDao: VideoDao): Boolean {
        return postContinueWatchingNudgeFromDao(context, videoDao)
    }

    fun postContinueWatchingPreview(video: com.example.data.local.entity.CachedVideoEntity?) {
        if (video != null) {
            val isResume = !video.isCompleted && video.lastWatchedPositionMs > 5000L
            val seekSec = if (isResume) (video.lastWatchedPositionMs / 1000L).coerceAtLeast(0L) else 0L
            val title = if (isResume) "Continue: ${video.title}" else "Next in Queue: ${video.title}"
            val body = if (isResume) {
                "Pick up at ${formatTimestampSeconds(seekSec)} · ${video.channelName.ifBlank { video.topicTag }}"
            } else {
                "Ready to start in ${video.topicTag} · ${video.channelName}"
            }
            postNotification(
                context = context,
                notificationId = NUDGE_NOTIFICATION_ID,
                title = title,
                body = body,
                videoId = video.videoId,
                seekSeconds = seekSec
            )
        } else {
            postNotification(
                context = context,
                notificationId = NUDGE_NOTIFICATION_ID,
                title = "Daily Study Check-In",
                body = "Open FocusDeck to catch a lecture or review today's saved notes."
            )
        }
    }

    fun notifyPomodoroFinished(title: String, body: String) {
        postNotification(context, 9001, title, body)
    }

    private fun workNameForBlock(blockId: Long) = "study_block_reminder_$blockId"

    companion object {
        const val CHANNEL_ID = "focusdeck_study_reminders"
        const val DAILY_NUDGE_WORK_NAME = "daily_continue_watching_nudge"
        const val NUDGE_NOTIFICATION_ID = 9050
        const val EXTRA_NUDGE_VIDEO_ID = "focusdeck_nudge_video_id"
        const val EXTRA_NUDGE_SEEK_SECONDS = "focusdeck_nudge_seek_seconds"

        fun createNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notification_channel_study_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.notification_channel_study_desc)
                }
                val manager = context.getSystemService(NotificationManager::class.java)
                manager?.createNotificationChannel(channel)
            }
        }

        suspend fun postContinueWatchingNudgeFromDao(context: Context, videoDao: VideoDao): Boolean {
            val resumable = videoDao.getLatestResumableVideoSync()
            val queued = if (resumable == null) videoDao.getNextQueuedVideoSync() else null
            val target = resumable ?: queued
            if (target != null) {
                val seekSeconds = if (resumable != null) {
                    (target.lastWatchedPositionMs / 1000L).coerceAtLeast(0L)
                } else {
                    0L
                }
                val title = if (resumable != null) {
                    "Continue: ${target.title}"
                } else {
                    "Next in Queue: ${target.title}"
                }
                val body = if (resumable != null) {
                    val resumeStamp = formatTimestampSeconds(seekSeconds)
                    "Pick up at $resumeStamp · ${target.channelName.ifBlank { target.topicTag }}"
                } else {
                    "Ready to start in ${target.topicTag} · ${target.channelName}"
                }
                postNotification(
                    context = context,
                    notificationId = NUDGE_NOTIFICATION_ID,
                    title = title,
                    body = body,
                    videoId = target.videoId,
                    seekSeconds = seekSeconds
                )
                return true
            } else {
                postNotification(
                    context = context,
                    notificationId = NUDGE_NOTIFICATION_ID,
                    title = "Daily Study Check-In",
                    body = "Open Lectrube to catch a lecture or review today's saved notes."
                )
                return false
            }
        }

        fun postNotification(
            context: Context,
            notificationId: Int,
            title: String,
            body: String,
            videoId: String? = null,
            seekSeconds: Long = 0L
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (!videoId.isNullOrBlank()) {
                    putExtra(EXTRA_NUDGE_VIDEO_ID, videoId)
                    putExtra(EXTRA_NUDGE_SEEK_SECONDS, seekSeconds)
                }
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_focusdeck)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
