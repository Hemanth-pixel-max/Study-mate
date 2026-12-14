package com.example.studymate

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.time.DayOfWeek
import java.time.LocalDate

// ============================================================
// REMINDER RULES
// This part decides WHAT the reminder says. It does not use
// any Android classes, so it is easy to unit test.
// ============================================================

object ReminderLogic {

    // The tutor checks our sprint progress on Monday
    val REVIEW_DAY = DayOfWeek.MONDAY

    // Normal reminders are paused during the Christmas holidays
    val HOLIDAY_START: LocalDate = LocalDate.of(2026, 12, 19)
    val HOLIDAY_END: LocalDate = LocalDate.of(2027, 1, 3)

    fun isHoliday(today: LocalDate): Boolean {
        return !today.isBefore(HOLIDAY_START) && !today.isAfter(HOLIDAY_END)
    }

    // A task is urgent if it is not finished and the deadline is
    // overdue or within the next 2 days
    fun isUrgent(task: StudyTask, today: LocalDate): Boolean {
        if (task.completed || task.deadline.isBlank()) {
            return false
        }

        val dueDate = try {
            LocalDate.parse(task.deadline)
        } catch (e: Exception) {
            return false
        }

        return !dueDate.isAfter(today.plusDays(2))
    }

    // Returns the text for today's reminder, or null if we should
    // not send anything. Task names are never put in the text.
    fun buildReminder(tasks: List<StudyTask>, today: LocalDate): String? {
        val unfinished = tasks.filter { !it.completed }
        val urgentCount = tasks.count { isUrgent(it, today) }

        // 1. Deadline reminder (still sent during holidays)
        if (urgentCount == 1) {
            return "1 task is overdue or due within 2 days."
        }
        if (urgentCount > 1) {
            return "$urgentCount tasks are overdue or due within 2 days."
        }

        // 2. Normal reminders are paused in the holidays
        if (isHoliday(today)) {
            return null
        }

        // 3. The day before the professor progress update
        if (today.dayOfWeek == REVIEW_DAY.minus(1)) {
            return "Your sprint review is tomorrow. Update your task progress."
        }

        // 4. Unfinished sprint tasks
        if (unfinished.size == 1) {
            return "You have 1 unfinished study task."
        }
        if (unfinished.size > 1) {
            return "You have ${unfinished.size} unfinished study tasks."
        }

        return null
    }
}

// ============================================================
// BACKGROUND WORKER
// WorkManager runs this once a day at the time the user chose.
// ============================================================

class StudyReminderWorker(
    context: Context,
    params: WorkerParameters
) : Worker(context, params) {

    override fun doWork(): Result {
        val context = applicationContext
        val today = LocalDate.now()

        val prefs = context.getSharedPreferences(
            "StudyMateReminder",
            Context.MODE_PRIVATE
        )

        // Do not send more than one reminder on the same day
        if (prefs.getString("last_notified", "") == today.toString()) {
            return Result.success()
        }

        // Read the current tasks from the database
        val database = StudyMateDatabase(context)
        val tasks = database.getTasks()
        database.close()

        val message = ReminderLogic.buildReminder(tasks, today)
        if (message == null) {
            return Result.success()
        }

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // If the user turned notifications off, do nothing
        if (!notificationManager.areNotificationsEnabled()) {
            return Result.success()
        }

        // Notification channel (needed on Android 8 and above)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Study Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            channel.description = "Daily study and deadline reminders"
            notificationManager.createNotificationChannel(channel)
        }

        // Tapping the notification opens the app
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("StudyMate")
            .setContentText(message)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()

        // Same id every time, so a new reminder replaces the old one
        notificationManager.notify(NOTIFICATION_ID, notification)

        // Remember that we already sent today's reminder
        prefs.edit().putString("last_notified", today.toString()).apply()

        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "studymate_reminders"
        const val NOTIFICATION_ID = 2026
    }
}
