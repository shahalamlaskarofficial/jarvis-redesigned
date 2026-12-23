package com.jarvis.redesigned.core.tasks

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.jarvis.redesigned.data.local.dao.TaskDao
import com.jarvis.redesigned.data.local.entity.TaskEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AutonomousTaskEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val taskDao: TaskDao
) {
    suspend fun planMultiStepGoal(goal: String, profileId: String): List<TaskEntity> {
        val clean = goal.trim()
        val lower = clean.lowercase()
        val titles = when {
            lower.contains("exam") || lower.contains("study") -> listOf(
                "Gather key syllabus notes & formula sheet for: $clean",
                "Run 25-minute Study Focus sprint (muted audio)",
                "Test recall & review weak areas"
            )
            lower.contains("app") || lower.contains("build") || lower.contains("project") -> listOf(
                "Define architecture & requirements for: $clean",
                "Implement core modules & run unit tests",
                "Verify CI build & export release artifact"
            )
            else -> listOf(
                "Research & gather context for: $clean",
                "Execute primary action step for: $clean",
                "Verify outcome & archive summary in memory"
            )
        }
        return titles.mapIndexed { idx, title ->
            val entity = TaskEntity(
                profileId = profileId,
                title = title,
                details = "Auto-planned step ${idx + 1} for goal: $clean",
                priority = if (idx == 0) "HIGH" else "MEDIUM",
                status = "PENDING",
                linkedCommand = if (idx == 1 && (lower.contains("study") || lower.contains("exam"))) "start study session" else ""
            )
            entity.copy(id = taskDao.upsert(entity))
        }
    }

    suspend fun scheduleReminder(title: String, delayMinutes: Long, priority: String, profileId: String): TaskEntity {
        val safeDelay = delayMinutes.coerceIn(1L, 10_080L)
        val entity = TaskEntity(
            profileId = profileId,
            title = title.trim(),
            details = "Scheduled reminder in $safeDelay min",
            priority = priority,
            status = "PENDING",
            scheduledTimeMs = System.currentTimeMillis() + safeDelay * 60_000L
        )
        val id = taskDao.upsert(entity)
        val data = Data.Builder().putString(ReminderWorker.KEY_TITLE, title.trim()).putString(ReminderWorker.KEY_PRIORITY, priority).build()
        WorkManager.getInstance(context).enqueue(
            OneTimeWorkRequestBuilder<ReminderWorker>().setInitialDelay(safeDelay, TimeUnit.MINUTES).setInputData(data).build()
        )
        return entity.copy(id = id)
    }

    suspend fun executeWithRecovery(task: TaskEntity, executor: suspend (String) -> Pair<Boolean, String>): String {
        taskDao.upsert(task.copy(status = "RUNNING"))
        if (task.linkedCommand.isBlank()) {
            taskDao.upsert(task.copy(status = "COMPLETED"))
            return "Marked task \"${task.title}\" as completed."
        }
        val (ok1, msg1) = runCatching { executor(task.linkedCommand) }.getOrElse { false to (it.localizedMessage ?: "error") }
        if (ok1) {
            taskDao.upsert(task.copy(status = "COMPLETED", details = msg1))
            return "Task completed: $msg1"
        }
        val (ok2, msg2) = runCatching { executor(task.linkedCommand) }.getOrElse { false to (it.localizedMessage ?: "error") }
        return if (ok2) {
            taskDao.upsert(task.copy(status = "RECOVERED", retryCount = task.retryCount + 1, details = "Recovered on retry: $msg2"))
            "Auto-recovered task on retry: $msg2"
        } else {
            taskDao.upsert(task.copy(status = "FAILED", retryCount = task.retryCount + 1, details = "Error detected: $msg2"))
            "Task failed after automatic recovery retry: $msg2"
        }
    }
}

class ReminderWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    companion object {
        const val KEY_TITLE = "reminder_title"
        const val KEY_PRIORITY = "reminder_priority"
        private const val CHANNEL_ID = "jarvis_reminders_channel"
    }

    override suspend fun doWork(): Result {
        val title = inputData.getString(KEY_TITLE) ?: "JARVIS Reminder"
        val priority = inputData.getString(KEY_PRIORITY) ?: "MEDIUM"
        val nm = applicationContext.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "JARVIS Reminders", NotificationManager.IMPORTANCE_HIGH))
        val notif = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("JARVIS Reminder [$priority]")
            .setContentText(title)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify((System.currentTimeMillis() % 10000).toInt() + 4000, notif) }
        return Result.success()
    }
}
