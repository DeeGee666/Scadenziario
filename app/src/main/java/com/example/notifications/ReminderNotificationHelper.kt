package com.example.notifications

import android.Manifest
import android.annotation.SuppressLint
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
import com.example.MainActivity
import com.example.R
import com.example.domain.ItalianDateFormatting
import com.example.domain.ReminderNotificationCandidate

object ReminderNotificationHelper {
    const val CHANNEL_ID = "promemoria_scadenze"
    const val SUMMARY_NOTIFICATION_ID = 990001
    const val GROUP_THRESHOLD = 3

    fun hasNotificationPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notification_channel_description)
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    fun formatCandidateBody(context: Context, candidate: ReminderNotificationCandidate): String {
        val dateText = ItalianDateFormatting.formatNumericDate(candidate.scadenza.data)
        return when (candidate.daysRemaining) {
            0L -> context.getString(R.string.notification_text_today)
            1L -> context.getString(R.string.notification_text_tomorrow, dateText)
            else -> context.getString(R.string.notification_text_in_days, candidate.daysRemaining, dateText)
        }
    }

    @SuppressLint("MissingPermission")
    fun showNotifications(context: Context, candidates: List<ReminderNotificationCandidate>) {
        if (candidates.isEmpty()) return
        if (!hasNotificationPermission(context)) return

        createChannel(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val manager = NotificationManagerCompat.from(context)

        if (candidates.size > GROUP_THRESHOLD) {
            val summaryTitle = context.getString(R.string.notification_summary_title, candidates.size)
            val previewText = candidates.take(3).joinToString(", ") { it.scadenza.nome }
            val inboxStyle = NotificationCompat.InboxStyle().setBigContentTitle(summaryTitle)
            candidates.forEach { candidate ->
                inboxStyle.addLine("${candidate.scadenza.nome} — ${formatCandidateBody(context, candidate)}")
            }

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_calendar)
                .setContentTitle(summaryTitle)
                .setContentText(previewText)
                .setStyle(inboxStyle)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            manager.notify(SUMMARY_NOTIFICATION_ID, notification)
        } else {
            candidates.forEach { candidate ->
                val notificationId = ((candidate.scadenza.id.toInt() and 0x00FFFFFF) * 100) + candidate.anticipo
                val body = formatCandidateBody(context, candidate)
                val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_notification_calendar)
                    .setContentTitle(candidate.scadenza.nome)
                    .setContentText(body)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setContentIntent(pendingIntent)
                    .build()

                manager.notify(notificationId, notification)
            }
        }
    }
}
