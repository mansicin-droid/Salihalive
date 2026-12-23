package com.example.core.assistant

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.core.reminders.ReminderSpeechHelper
import com.example.data.local.preferences.SettingsDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "DeviceStatusMonitor"
private const val STATUS_CHANNEL_ID = "saliha_device_status_channel"
private const val BATTERY_NOTIFICATION_ID = 5501
private const val NETWORK_NOTIFICATION_ID = 5502
private const val LOW_BATTERY_THRESHOLD = 15
private const val BATTERY_RESET_THRESHOLD = 20
private const val NETWORK_PROMPT_COOLDOWN_MS = 45_000L

/**
 * Wi-Fi / Mobil veri bağlantısı ve pil seviyesinin anlık durumu.
 */
data class DeviceStatusState(
    val isWifiConnected: Boolean = true,
    val isMobileDataConnected: Boolean = false,
    val isWifiEnabled: Boolean = true,
    val isBothDisconnected: Boolean = false,
    val showNetworkPrompt: Boolean = false,
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val showLowBatteryAlert: Boolean = false
)

/**
 * Gerçek cihaz ağ (Wi-Fi / Mobil Veri) ve pil (%15) durumlarını izleyen singleton servis.
 * Referans sayacı (acquire / release) sayesinde hem uygulama açıkken hem de Mini Mod arka
 * planda çalışırken çakışma olmadan tek bir kayıtla izleme yapar.
 */
@Singleton
class SalihaDeviceStatusMonitor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsDataStore: SettingsDataStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(DeviceStatusState())
    val state: StateFlow<DeviceStatusState> = _state.asStateFlow()

    private var activeConsumers = 0
    private var isRegistered = false
    private var hasAnnouncedLowBattery = false
    private var lastNetworkPromptAt = 0L

    private val connectivityManager = context.getSystemService(ConnectivityManager::class.java)
    private val wifiManager = context.applicationContext.getSystemService(WifiManager::class.java)

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = refreshNetworkState()
        override fun onLost(network: Network) = refreshNetworkState()
        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) =
            refreshNetworkState()
    }

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_BATTERY_CHANGED -> handleBatteryIntent(intent)
                WifiManager.WIFI_STATE_CHANGED_ACTION -> refreshNetworkState()
            }
        }
    }

    @Synchronized
    fun acquire() {
        activeConsumers++
        if (!isRegistered) {
            registerReceivers()
            isRegistered = true
        }
        refreshNetworkState(allowAnnouncement = false)
        readCurrentBatterySticky()
    }

    @Synchronized
    fun release() {
        activeConsumers = (activeConsumers - 1).coerceAtLeast(0)
        if (activeConsumers == 0 && isRegistered) {
            unregisterReceivers()
            isRegistered = false
        }
    }

    fun dismissNetworkPrompt() {
        _state.update { it.copy(showNetworkPrompt = false) }
    }

    fun dismissLowBatteryAlert() {
        _state.update { it.copy(showLowBatteryAlert = false) }
    }

    fun refreshNetworkState(allowAnnouncement: Boolean = true) {
        val cm = connectivityManager ?: return
        val wifiEnabled = runCatching { wifiManager?.isWifiEnabled ?: true }.getOrDefault(true)
        var wifiConnected = false
        var mobileConnected = false

        runCatching {
            val activeNetwork = cm.activeNetwork
            val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
            if (caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                wifiConnected = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                mobileConnected = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
            }
            @Suppress("DEPRECATION")
            val allNetworks = cm.allNetworks
            for (net in allNetworks) {
                val c = cm.getNetworkCapabilities(net) ?: continue
                if (c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                    if (c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) wifiConnected = true
                    if (c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) mobileConnected = true
                }
            }
        }.onFailure { Log.w(TAG, "Network inspection failed", it) }

        val bothOff = !wifiConnected && !mobileConnected
        val prev = _state.value
        val now = System.currentTimeMillis()
        val shouldAnnounceNow = bothOff && allowAnnouncement &&
            (!prev.isBothDisconnected || now - lastNetworkPromptAt >= NETWORK_PROMPT_COOLDOWN_MS)

        if (shouldAnnounceNow) {
            lastNetworkPromptAt = now
        }

        _state.update {
            it.copy(
                isWifiConnected = wifiConnected,
                isMobileDataConnected = mobileConnected,
                isWifiEnabled = wifiEnabled,
                isBothDisconnected = bothOff,
                showNetworkPrompt = when {
                    !bothOff -> false
                    shouldAnnounceNow -> true
                    !prev.isBothDisconnected -> true
                    else -> it.showNetworkPrompt
                }
            )
        }

        if (shouldAnnounceNow) {
            onBothNetworksDisconnected()
        } else if (!bothOff && prev.isBothDisconnected) {
            cancelNotification(NETWORK_NOTIFICATION_ID)
        }
    }

    private fun readCurrentBatterySticky() {
        val intent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        if (intent != null) {
            handleBatteryIntent(intent)
        }
    }

    private fun handleBatteryIntent(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val percent = if (level >= 0) (level * 100) / scale else _state.value.batteryPercent

        if (isCharging || percent >= BATTERY_RESET_THRESHOLD) {
            hasAnnouncedLowBattery = false
            cancelNotification(BATTERY_NOTIFICATION_ID)
        }

        val triggerNow = percent <= LOW_BATTERY_THRESHOLD && !isCharging && !hasAnnouncedLowBattery
        if (triggerNow) {
            hasAnnouncedLowBattery = true
        }

        _state.update {
            it.copy(
                batteryPercent = percent,
                isCharging = isCharging,
                showLowBatteryAlert = when {
                    isCharging || percent >= BATTERY_RESET_THRESHOLD -> false
                    triggerNow -> true
                    else -> it.showLowBatteryAlert
                }
            )
        }

        if (triggerNow) {
            onLowBatteryTriggered(percent)
        }
    }

    private fun onLowBatteryTriggered(percent: Int) {
        val message = "Telefonunun şarjı %$percent oldu, kapanmaması için şarja tak!"
        postLowBatteryNotification(percent, message)
        scope.launch {
            val prefs = runCatching { settingsDataStore.assistantPreferencesFlow.first() }.getOrNull()
            if (prefs?.readRemindersAloud != false) {
                ReminderSpeechHelper.speakIfPossible(
                    context,
                    "Telefonunun şarjı yüzde $percent'e düştü, lütfen şarja tak."
                )
            }
        }
    }

    private fun onBothNetworksDisconnected() {
        postNetworkChoiceNotification()
        scope.launch {
            val prefs = runCatching { settingsDataStore.assistantPreferencesFlow.first() }.getOrNull()
            if (prefs?.readRemindersAloud != false) {
                ReminderSpeechHelper.speakIfPossible(
                    context,
                    "WiFi ve mobil veri kapalı. Hangisini açayım?"
                )
            }
        }
    }

    private fun registerReceivers() {
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager?.registerNetworkCallback(request, networkCallback)
        }.onFailure { Log.w(TAG, "registerNetworkCallback failed", it) }

        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            }
            ContextCompat.registerReceiver(
                context,
                systemReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }.onFailure { Log.w(TAG, "registerReceiver failed", it) }
    }

    private fun unregisterReceivers() {
        runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
        runCatching { context.unregisterReceiver(systemReceiver) }
    }

    private fun ensureChannel() {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(STATUS_CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            STATUS_CHANNEL_ID,
            "Saliha Cihaz Uyarıları",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "%15 düşük şarj ve WiFi/Mobil veri bağlantı uyarıları"
            enableVibration(true)
        }
        nm.createNotificationChannel(channel)
    }

    private fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun cancelNotification(id: Int) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        runCatching { nm.cancel(id) }
    }

    fun postLowBatteryNotification(percent: Int, message: String) {
        if (!canPostNotifications()) return
        ensureChannel()
        val openPending = PendingIntent.getActivity(
            context,
            6101,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, STATUS_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Saliha • Şarj %$percent")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .build()
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        runCatching { nm.notify(BATTERY_NOTIFICATION_ID, notification) }
    }

    private fun postNetworkChoiceNotification() {
        if (!canPostNotifications()) return
        ensureChannel()
        val wifiIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

        val dataIntent = Intent(Settings.ACTION_DATA_ROAMING_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val wifiPending = PendingIntent.getActivity(
            context,
            6201,
            wifiIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val dataPending = PendingIntent.getActivity(
            context,
            6202,
            dataIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, STATUS_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("WiFi ve Mobil Veri Kapalı")
            .setContentText("Hangisini açayım?")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .addAction(0, "WiFi Aç", wifiPending)
            .addAction(0, "Mobil Veri Aç", dataPending)
            .build()
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        runCatching { nm.notify(NETWORK_NOTIFICATION_ID, notification) }
    }

    fun getBatterySummary(): Pair<Int, Boolean> {
        readCurrentBatterySticky()
        val current = _state.value
        return current.batteryPercent to current.isCharging
    }
}
