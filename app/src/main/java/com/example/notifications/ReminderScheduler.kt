package com.example.notifications

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    const val UNIQUE_WORK_NAME = "scadenze_daily_reminder_check"
    private val TARGET_LOCAL_TIME: LocalTime = LocalTime.of(9, 0)

    fun calculateInitialDelayToNineAm(now: ZonedDateTime): Duration {
        var nextRun = now.toLocalDate().atTime(TARGET_LOCAL_TIME).atZone(now.zone)
        if (!now.isBefore(nextRun)) {
            nextRun = nextRun.plusDays(1)
        }
        return Duration.between(now, nextRun)
    }

    fun scheduleDailyReminder(context: Context) {
        val delay = calculateInitialDelayToNineAm(ZonedDateTime.now())
        val request = PeriodicWorkRequestBuilder<DeadlineReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }
}
