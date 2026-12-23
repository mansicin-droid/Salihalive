package com.example.core.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.domain.model.ReminderType
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val TAG = "ReminderAlarmReceiver"

/**
 * Zamanlanan hatırlatma geldiğinde arka planda bildirimi gösterir ve
 * tekrar eden (ör. her 8 saatte bir ilaç) hatırlatmayı bir sonraki zamana otomatik kurar.
 */
class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(ReminderScheduler.EXTRA_ALARM_REMINDER_ID) ?: return
        val isSnooze = intent.getBooleanExtra(ReminderScheduler.EXTRA_IS_SNOOZE, false)
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    ReminderEntryPoint::class.java
                )
                val repo = entryPoint.reminderRepository()
                val item = repo.getById(reminderId) ?: return@launch

                ReminderNotificationHelper.showReminderNotification(context, item)

                val prefs = runCatching { entryPoint.settingsDataStore().assistantPreferencesFlow.first() }.getOrNull()
                if (prefs?.readRemindersAloud == true) {
                    val spokenText = when (item.type) {
                        ReminderType.MEDICATION -> "İlaç vakti geldi. ${item.title} ilacını almayı unutma."
                        ReminderType.APPOINTMENT -> "Randevu hatırlatması. ${item.title} yaklaşıyor."
                        ReminderType.GENERAL -> "Hatırlatma: ${item.title}."
                    }
                    ReminderSpeechHelper.speakIfPossible(context, spokenText)
                }

                // Erteleme alarmı değilse bir sonraki tekrar zamanını güncelle veya tek seferliği kapat
                if (!isSnooze) {
                    if (item.isRepeating && item.isActive) {
                        val nextMillis = ReminderScheduler.computeNextFutureTrigger(
                            baseTriggerMillis = item.nextTriggerAtMillis + item.intervalMinutes * 60_000L,
                            intervalMinutes = item.intervalMinutes
                        )
                        repo.updateNextTrigger(item.id, nextMillis, active = true)
                        ReminderScheduler.schedule(context, item.copy(nextTriggerAtMillis = nextMillis))
                    } else {
                        repo.updateNextTrigger(item.id, item.nextTriggerAtMillis, active = false)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error handling reminder alarm id=$reminderId", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
