package com.edutrack.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.edutrack.app.MainActivity
import com.edutrack.app.R
import com.edutrack.app.data.local.EduTrackDatabase
import com.edutrack.app.data.preferences.UserPreferencesManager
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class StudyReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = UserPreferencesManager(applicationContext).preferencesFlow.first()
        if (!prefs.notificationsEnabled) return Result.success()

        val customTitle = inputData.getString(KEY_TITLE)
        val customBody = inputData.getString(KEY_BODY)

        if (!customTitle.isNullOrBlank()) {
            showNotification(
                notificationId = inputData.getInt(KEY_NOTIF_ID, 2001),
                title = customTitle,
                body = customBody ?: "Time for your scheduled study mission in EduTrack."
            )
            return Result.success()
        }

        // Daily offline summary of due tasks & revisions
        val dao = EduTrackDatabase.getInstance(applicationContext).eduTrackDao()
        val today = LocalDate.now().toEpochDay()
        val pendingTasks = dao.getPendingTasksCountForDaySync(today)
        val dueRevisions = dao.getDueRevisionsCountSync(today)

        if (pendingTasks > 0 || dueRevisions > 0) {
            val parts = mutableListOf<String>()
            if (pendingTasks > 0) parts += "$pendingTasks study mission${if (pendingTasks == 1) "" else "s"}"
            if (dueRevisions > 0) parts += "$dueRevisions revision${if (dueRevisions == 1) "" else "s"} due"
            showNotification(
                notificationId = 1001,
                title = "EduTrack Daily Study Reminder",
                body = "Today's queue: ${parts.joinToString(" • ")}. Every chapter brings you closer."
            )
        }
        return Result.success()
    }

    private fun showNotification(notificationId: Int, title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "EduTrack Study & Revision Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Offline reminders for daily study missions and spaced-repetition revisions."
        }
        manager.createNotificationChannel(channel)

        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        manager.notify(notificationId, notification)
    }

    companion object {
        const val CHANNEL_ID = "edutrack_reminders"
        const val KEY_TITLE = "notif_title"
        const val KEY_BODY = "notif_body"
        const val KEY_NOTIF_ID = "notif_id"
        private const val DAILY_WORK_NAME = "edutrack_daily_study_digest"

        fun syncDailyReminder(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (enabled) {
                val request = PeriodicWorkRequestBuilder<StudyReminderWorker>(24, TimeUnit.HOURS)
                    .setInitialDelay(12, TimeUnit.HOURS)
                    .build()
                wm.enqueueUniquePeriodicWork(
                    DAILY_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            } else {
                wm.cancelUniqueWork(DAILY_WORK_NAME)
            }
        }

        fun scheduleTaskReminder(
            context: Context,
            taskId: Long,
            title: String,
            delayMinutes: Long
        ) {
            val safeDelay = delayMinutes.coerceAtLeast(1L)
            val data = Data.Builder()
                .putString(KEY_TITLE, "Study Mission Reminder")
                .putString(KEY_BODY, title)
                .putInt(KEY_NOTIF_ID, (3000 + (taskId % 1000)).toInt())
                .build()

            val request = OneTimeWorkRequestBuilder<StudyReminderWorker>()
                .setInitialDelay(safeDelay, TimeUnit.MINUTES)
                .setInputData(data)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                "edutrack_task_$taskId",
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
