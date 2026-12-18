package com.example

import android.app.Application
import androidx.work.Configuration
import com.example.notifications.ReminderNotificationHelper
import com.example.notifications.ReminderScheduler

class ScadenzeApplication : Application(), Configuration.Provider {

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    override fun onCreate() {
        super.onCreate()
        ReminderNotificationHelper.createChannel(this)
        ReminderScheduler.scheduleDailyReminder(this)
    }
}
