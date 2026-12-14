package ru.university.YaKalendar

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class TaskReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra("EXTRA_TASK_ID", -1L)
        val title = intent.getStringExtra("EXTRA_TASK_TITLE") ?: "Задача"
        val description = intent.getStringExtra("EXTRA_TASK_DESCRIPTION") ?: ""

        if (taskId != -1L) {
            ReminderScheduler.createNotificationChannel(context)
            ReminderScheduler.showNotification(context, taskId, title, description)
        }
    }
}