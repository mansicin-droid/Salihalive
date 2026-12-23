package com.example.core.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.R
import com.example.domain.model.ReminderType
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val TAG = "ReminderActionReceiver"

/**
 * Bildirimdeki "Aldım / Tamam" ve "15 dk Ertele" düğmelerini işleyen alıcı.
 * İlaç hatırlatmalarında kalan stok sayısını düşüp azaldığında yeniden uyarı verir.
 */
class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(ReminderNotificationHelper.EXTRA_REMINDER_ID) ?: return
        when (intent.action) {
            ReminderNotificationHelper.ACTION_DONE -> {
                ReminderNotificationHelper.cancelNotification(context, reminderId)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val repo = EntryPointAccessors.fromApplication(
                            context.applicationContext,
                            ReminderEntryPoint::class.java
                        ).reminderRepository()
                        val item = repo.getById(reminderId) ?: return@launch
                        val currentStock = item.remainingStock
                        if (item.type == ReminderType.MEDICATION && currentStock != null) {
                            val nextStock = (currentStock - item.dosePerTake.coerceAtLeast(1)).coerceAtLeast(0)
                            repo.updateRemainingStock(item.id, nextStock)
                            if (nextStock <= item.refillThreshold) {
                                ReminderNotificationHelper.ensureChannel(context)
                                val lowNotif = NotificationCompat.Builder(context, ReminderNotificationHelper.CHANNEL_ID)
                                    .setSmallIcon(R.mipmap.ic_launcher)
                                    .setContentTitle("İlaç Bitmek Üzere • ${item.title}")
                                    .setContentText("Kutuda sadece $nextStock doz kaldı. Reçeteni yenilemeyi unutma.")
                                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                                    .setAutoCancel(true)
                                    .build()
                                runCatching {
                                    NotificationManagerCompat.from(context).notify(item.id.hashCode() + 500, lowNotif)
                                }
                            }
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Stock decrement failed for $reminderId", e)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            ReminderNotificationHelper.ACTION_SNOOZE -> {
                ReminderNotificationHelper.cancelNotification(context, reminderId)
                ReminderScheduler.scheduleSnooze(context, reminderId, delayMinutes = 15)
            }
        }
    }
}
