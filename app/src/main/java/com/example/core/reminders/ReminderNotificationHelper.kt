package com.example.core.reminders

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.model.ReminderItem
import com.example.domain.model.ReminderType

/**
 * Arka planda ilaç, randevu ve genel hatırlatma bildirimlerini oluşturan yardımcı sınıf.
 */
object ReminderNotificationHelper {
    const val CHANNEL_ID = "saliha_reminders_channel"
    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_REMINDER_TITLE = "extra_reminder_title"
    const val EXTRA_REMINDER_BODY = "extra_reminder_body"
    const val ACTION_DONE = "com.example.action.REMINDER_DONE"
    const val ACTION_SNOOZE = "com.example.action.REMINDER_SNOOZE"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return

        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Saliha Hatırlatmalar",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "İlaç vakti, hastane randevusu ve kişisel asistan hatırlatmaları"
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 280L, 160L, 280L)
            setSound(alarmUri, audioAttrs)
        }
        manager.createNotificationChannel(channel)
    }

    fun showReminderNotification(context: Context, item: ReminderItem) {
        ensureChannel(context)

        val notificationId = item.id.hashCode()
        val header = when (item.type) {
            ReminderType.MEDICATION -> "İlaç Vakti • ${item.title}"
            ReminderType.APPOINTMENT -> "Randevu Hatırlatması • ${item.title}"
            ReminderType.GENERAL -> "Saliha Hatırlatıyor • ${item.title}"
        }

        val body = buildString {
            when (item.type) {
                ReminderType.MEDICATION -> {
                    append("İlacını alma zamanı geldi.")
                    if (item.isRepeating) append(" (${item.formattedInterval()})")
                }
                ReminderType.APPOINTMENT -> {
                    if (item.department.isNotBlank()) append(item.department)
                    if (item.hospital.isNotBlank()) {
                        if (isNotEmpty()) append(" • ")
                        append(item.hospital)
                    }
                    if (isEmpty()) append("Yaklaşan randevun için hazırlık vakti.")
                }
                ReminderType.GENERAL -> {
                    append(item.notes.ifBlank { "Planladığın hatırlatma zamanı geldi." })
                }
            }
            if (item.type != ReminderType.GENERAL && item.notes.isNotBlank()) {
                append("\n")
                append(item.notes)
            }
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_REMINDER_ID, item.id)
            putExtra(EXTRA_REMINDER_TITLE, header)
            putExtra(EXTRA_REMINDER_BODY, body)
        }
        val openPending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val doneIntent = Intent(context, ReminderActionReceiver::class.java).apply {
            action = ACTION_DONE
            putExtra(EXTRA_REMINDER_ID, item.id)
        }
        val donePending = PendingIntent.getBroadcast(
            context,
            notificationId + 1,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, ReminderActionReceiver::class.java).apply {
            action = ACTION_SNOOZE
            putExtra(EXTRA_REMINDER_ID, item.id)
            putExtra(EXTRA_REMINDER_TITLE, item.title)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            notificationId + 2,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(header)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(
                0,
                if (item.type == ReminderType.MEDICATION) "Aldım" else "Tamam",
                donePending
            )
            .addAction(0, "15 dk Ertele", snoozePending)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    fun cancelNotification(context: Context, reminderId: String) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(reminderId.hashCode())
        }
    }
}
