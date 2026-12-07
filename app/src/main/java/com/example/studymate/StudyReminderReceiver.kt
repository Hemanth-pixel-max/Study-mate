package com.example.studymate

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

class StudyReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {

        val channelId = "studymate_reminders"

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE)
                    as NotificationManager
        val prefs = context.getSharedPreferences(
            "StudyMateReminder",
            Context.MODE_PRIVATE
        )

        val hour = intent?.getIntExtra("reminder_hour", 19) ?: 19
        val minute = intent?.getIntExtra("reminder_minute", 0) ?: 0

        scheduleStudyReminder(context, hour, minute)
        // Create notification channel for Android 8+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Study Reminders",
                NotificationManager.IMPORTANCE_HIGH
            )

            channel.description = "Daily study reminders"

            notificationManager.createNotificationChannel(channel)
        }

        // Build notification
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("StudyMate 📚")
            .setContentText("Time to study! Keep working towards your goals.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        // Display notification
        notificationManager.notify(2026, notification)
    }
}