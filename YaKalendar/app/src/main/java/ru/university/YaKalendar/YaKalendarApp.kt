package ru.university.YaKalendar

import android.app.Application

class YaKalendarApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ThemeManager.applySavedTheme(this)
        ReminderScheduler.createNotificationChannel(this)
    }
}