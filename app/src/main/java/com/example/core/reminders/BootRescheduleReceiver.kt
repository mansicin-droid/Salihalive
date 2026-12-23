package com.example.core.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val TAG = "BootRescheduleReceiver"

/**
 * Cihaz yeniden başlatıldığında veya uygulama güncellendiğinde aktif hatırlatmaları yeniden kurar.
 */
class BootRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    ReminderEntryPoint::class.java
                )
                val activeList = entryPoint.reminderRepository().getActiveReminders()
                activeList.forEach { item ->
                    ReminderScheduler.schedule(context, item)
                }
                Log.d(TAG, "Rescheduled ${activeList.size} active reminders after $action")
            } catch (e: Exception) {
                Log.e(TAG, "Failed rescheduling reminders on boot", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
