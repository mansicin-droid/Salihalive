package com.example.core.assistant

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.example.core.reminders.ReminderEntryPoint
import com.example.core.reminders.ReminderSpeechHelper
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Uygulama kapalıyken bile sistem %15 düşük pil sinyali gönderdiğinde
 * kullanıcıya şarja takması için bildirim ve isteğe bağlı sesli uyarı verir.
 */
class BatteryLowReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BATTERY_LOW) return
        val appContext = context.applicationContext ?: context
        val sticky = runCatching {
            appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = sticky?.getIntExtra(BatteryManager.EXTRA_LEVEL, 15) ?: 15
        val scale = (sticky?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100).coerceAtLeast(1)
        val percent = ((level * 100) / scale).coerceIn(1, 100)

        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    appContext,
                    ReminderEntryPoint::class.java
                )
                val prefs = runCatching {
                    entryPoint.settingsDataStore().assistantPreferencesFlow.first()
                }.getOrNull()
                val msg = "Telefonunun şarjı %$percent oldu, kapanmaması için şarja tak!"
                entryPoint.deviceStatusMonitor().postLowBatteryNotification(percent, msg)
                if (prefs?.readRemindersAloud != false) {
                    ReminderSpeechHelper.speakIfPossible(
                        appContext,
                        "Telefonunun şarjı yüzde $percent'e düştü, lütfen şarja tak."
                    )
                }
            } finally {
                pending.finish()
            }
        }
    }
}
