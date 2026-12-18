package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.AppDatabase
import com.example.data.ReminderPreferencesStore
import com.example.domain.ReminderEvaluator
import java.time.LocalDate

class DeadlineReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val dao = AppDatabase.getInstance(applicationContext).scadenzaDao()
        val prefsStore = ReminderPreferencesStore(applicationContext)
        val today = LocalDate.now()
        val storedRecords = prefsStore.getSentNotificationRecords()

        if (!ReminderNotificationHelper.hasNotificationPermission(applicationContext)) {
            prefsStore.setSentNotificationRecords(
                ReminderEvaluator.pruneOldRecords(storedRecords, today),
            )
            return Result.success()
        }

        val items = dao.getAllOnce().map { it.toDomain() }
        val evaluation = ReminderEvaluator.evaluate(
            items = items,
            today = today,
            storedSentRecords = storedRecords,
        )

        if (evaluation.toSend.isNotEmpty()) {
            ReminderNotificationHelper.showNotifications(applicationContext, evaluation.toSend)
        }
        prefsStore.setSentNotificationRecords(evaluation.updatedSentRecords)

        return Result.success()
    }
}
