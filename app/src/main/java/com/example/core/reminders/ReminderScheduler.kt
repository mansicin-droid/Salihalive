package com.example.core.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.domain.model.ReminderItem

private const val TAG = "ReminderScheduler"

/**
 * Arka planda (uygulama kapalıyken bile) çalışan Doze uyumlu hatırlatma zamanlayıcısı.
 * Google Play uyumluluğu için kısıtlı USE_EXACT_ALARM izni kullanmaz;
 * tam alarm izni varsa exact, yoksa setAndAllowWhileIdle ile güvenilir şekilde kurar.
 */
object ReminderScheduler {
    const val EXTRA_ALARM_REMINDER_ID = "extra_alarm_reminder_id"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"

    fun schedule(context: Context, item: ReminderItem) {
        if (!item.isActive) {
            cancel(context, item.id)
            return
        }
        val triggerAt = computeNextFutureTrigger(item.nextTriggerAtMillis, item.intervalMinutes)
        scheduleTrigger(context, item.id, triggerAt, isSnooze = false)
    }

    fun scheduleSnooze(context: Context, reminderId: String, delayMinutes: Int = 15) {
        val triggerAt = System.currentTimeMillis() + delayMinutes * 60_000L
        scheduleTrigger(context, reminderId, triggerAt, isSnooze = true)
    }

    fun cancel(context: Context, reminderId: String) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = createPendingIntent(context, reminderId, isSnooze = false)
        alarmManager.cancel(pending)
        val snoozePending = createPendingIntent(context, reminderId, isSnooze = true)
        alarmManager.cancel(snoozePending)
    }

    fun computeNextFutureTrigger(baseTriggerMillis: Long, intervalMinutes: Int): Long {
        val now = System.currentTimeMillis()
        if (baseTriggerMillis > now) return baseTriggerMillis
        if (intervalMinutes <= 0) return now + 5_000L
        val stepMs = intervalMinutes * 60_000L
        var next = baseTriggerMillis
        while (next <= now) {
            next += stepMs
        }
        return next
    }

    private fun scheduleTrigger(
        context: Context,
        reminderId: String,
        triggerAtMillis: Long,
        isSnooze: Boolean
    ) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = createPendingIntent(context, reminderId, isSnooze)
        runCatching {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pending
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pending
                )
            }
            Log.d(TAG, "Scheduled reminder id=$reminderId at $triggerAtMillis (exact=$canExact, snooze=$isSnooze)")
        }.onFailure { e ->
            Log.w(TAG, "Alarm schedule failed for $reminderId", e)
        }
    }

    private fun createPendingIntent(
        context: Context,
        reminderId: String,
        isSnooze: Boolean
    ): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            putExtra(EXTRA_ALARM_REMINDER_ID, reminderId)
            putExtra(EXTRA_IS_SNOOZE, isSnooze)
        }
        val requestCode = if (isSnooze) reminderId.hashCode() + 10_001 else reminderId.hashCode()
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
