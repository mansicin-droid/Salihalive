package com.example.core.floating

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextOverflow
import com.example.MainActivity
import com.example.R
import com.example.core.assistant.DeviceStatusState
import com.example.core.assistant.SalihaDeviceStatusMonitor
import com.example.core.assistant.SalihaToolExecutor
import com.example.data.local.preferences.SettingsDataStore
import com.example.domain.model.AssistantCharacter
import com.example.domain.model.SalihaAuraTheme
import com.example.domain.model.ThemeMode
import com.example.ui.theme.ChatShapes
import com.example.ui.theme.LumenTheme
import com.example.ui.voice.GeminiLiveVoiceManager
import com.example.ui.voice.VoiceOrbView
import com.example.ui.voice.VoicePhase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

private const val TAG = "SalihaFloatingService"
private const val FLOAT_CHANNEL_ID = "saliha_floating_channel"
private const val FLOAT_NOTIFICATION_ID = 4401

/**
 * Diğer uygulamaların üzerinde tamamen şeffaf, sadece Saliha siber avatarının
 * göründüğü sürüklenebilir Mini Mod servisi.
 * Uyku modunda "Saliha" denilmesini bekler; duyduğunda veya dokunulduğunda
 * gerçek zamanlı sesli asistanı uyandırır.
 */
@AndroidEntryPoint
class SalihaFloatingService : Service() {

    @Inject
    lateinit var toolExecutor: SalihaToolExecutor

    @Inject
    lateinit var settingsDataStore: SettingsDataStore

    @Inject
    lateinit var deviceStatusMonitor: SalihaDeviceStatusMonitor

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var windowManager: WindowManager? = null
    private var composeView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var lifecycleOwner: FloatingLifecycleOwner? = null

    private var voiceManager: GeminiLiveVoiceManager? = null
    private var wakeWordListener: SalihaWakeWordListener? = null

    private val isAwakeState = mutableStateOf(false)
    private val isWakeListeningState = mutableStateOf(false)
    private val voicePhaseState = mutableStateOf(VoicePhase.IDLE)
    private val audioLevelState = mutableFloatStateOf(0f)
    private val isMutedState = mutableStateOf(false)
    private val showControlsState = mutableStateOf(false)
    private val auraThemeState = mutableStateOf(SalihaAuraTheme.AURORA)
    private val activeCharacterState = mutableStateOf(AssistantCharacter.SALIHA)
    private val showSubtitleBubbleState = mutableStateOf(true)
    private val captionTextState = mutableStateOf("")
    private val deviceStatusState = mutableStateOf(DeviceStatusState())

    override fun onCreate() {
        super.onCreate()
        isServiceRunning = true
        deviceStatusMonitor.acquire()
        serviceScope.launch {
            settingsDataStore.assistantPreferencesFlow.collect { prefs ->
                auraThemeState.value = prefs.auraTheme
                activeCharacterState.value = prefs.activeCharacter
                showSubtitleBubbleState.value = prefs.miniSubtitleBubble
                voiceManager?.setCharacter(prefs.activeCharacter)
                wakeWordListener?.setCharacter(prefs.activeCharacter)
            }
        }
        serviceScope.launch {
            deviceStatusMonitor.state.collect { status ->
                deviceStatusState.value = status
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent?.getStringExtra(EXTRA_CHARACTER_ID)?.let { id ->
            val chosen = AssistantCharacter.fromId(id)
            activeCharacterState.value = chosen
            voiceManager?.setCharacter(chosen)
            wakeWordListener?.setCharacter(chosen)
        }
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_WAKE -> {
                startForegroundSafe()
                ensureOverlayAttached()
                wakeUpSaliha()
                return START_STICKY
            }
            ACTION_SLEEP -> {
                startForegroundSafe()
                ensureOverlayAttached()
                putSalihaToSleep()
                return START_STICKY
            }
            ACTION_START_SLEEPING -> {
                startForegroundSafe()
                if (!ensureOverlayAttached()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                putSalihaToSleep()
                return START_STICKY
            }
            else -> {
                startForegroundSafe()
                if (!ensureOverlayAttached()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                wakeUpSaliha()
                return START_STICKY
            }
        }
    }

    private fun startForegroundSafe() {
        ensureNotificationChannel()
        val notification = buildNotification()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    FLOAT_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(FLOAT_NOTIFICATION_ID, notification)
            }
        }.onFailure { err ->
            Log.e(TAG, "Failed starting foreground service", err)
        }
    }

    private fun ensureOverlayAttached(): Boolean {
        if (composeView != null) return true
        if (!Settings.canDrawOverlays(this)) {
            Log.w(TAG, "Overlay permission missing")
            return false
        }

        val wm = getSystemService(WindowManager::class.java) ?: return false
        windowManager = wm

        val owner = FloatingLifecycleOwner().apply { onCreate() }
        lifecycleOwner = owner

        val density = resources.displayMetrics.density
        val initialX = (resources.displayMetrics.widthPixels - (124 * density)).roundToInt().coerceAtLeast(0)
        val initialY = (resources.displayMetrics.heightPixels * 0.28f).roundToInt()

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = initialX
            y = initialY
        }
        layoutParams = params

        val view = ComposeView(this).apply {
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setContent {
                LumenTheme(themeMode = ThemeMode.DARK) {
                    val isAwake by isAwakeState
                    val isWakeListening by isWakeListeningState
                    val phase by voicePhaseState
                    val audioLevel by audioLevelState
                    val isMuted by isMutedState
                    val showControls by showControlsState
                    val auraTheme by auraThemeState
                    val activeCharacter by activeCharacterState
                    val showSubtitleBubble by showSubtitleBubbleState
                    val captionText by captionTextState
                    val deviceStatus by deviceStatusState

                    val effectiveCaption = when {
                        deviceStatus.showLowBatteryAlert && !deviceStatus.isCharging ->
                            "Şarj %${deviceStatus.batteryPercent} — Şarja tak!"
                        deviceStatus.showNetworkPrompt && deviceStatus.isBothDisconnected ->
                            "WiFi ve mobil veri kapalı — hangisini açayım?"
                        else -> captionText
                    }

                    FloatingAvatarContent(
                        isAwake = isAwake,
                        isWakeListening = isWakeListening,
                        phase = phase,
                        audioLevel = audioLevel,
                        isMuted = isMuted,
                        showControls = showControls,
                        auraTheme = auraTheme,
                        character = activeCharacter,
                        showSubtitleBubble = showSubtitleBubble,
                        captionText = effectiveCaption,
                        onDragBy = { dx, dy -> moveOverlayBy(dx, dy) },
                        onDragEnd = { snapOverlayToEdge() },
                        onTap = {
                            if (!isAwake) {
                                wakeUpSaliha()
                            } else {
                                showControlsState.value = !showControlsState.value
                            }
                        },
                        onDoubleTap = { openFullApp() },
                        onDismissControls = { showControlsState.value = false },
                        onToggleMute = {
                            val next = !isMutedState.value
                            isMutedState.value = next
                            voiceManager?.setMuted(next)
                        },
                        onSleepClick = { putSalihaToSleep() },
                        onExpandClick = { openFullApp() },
                        onCloseClick = { stopSelf() }
                    )
                }
            }
        }

        return runCatching {
            wm.addView(view, params)
            composeView = view
            true
        }.onFailure { err ->
            Log.e(TAG, "Failed adding floating avatar view", err)
            owner.onDestroy()
            lifecycleOwner = null
        }.getOrDefault(false)
    }

    private fun wakeUpSaliha() {
        wakeWordListener?.stop()
        isWakeListeningState.value = false
        isAwakeState.value = true
        isMutedState.value = false
        showControlsState.value = false
        voicePhaseState.value = VoicePhase.CONNECTING
        updateNotification()

        val manager = voiceManager ?: GeminiLiveVoiceManager(
            context = applicationContext,
            toolExecutor = toolExecutor,
            initialCharacter = activeCharacterState.value,
            onPhaseChanged = { nextPhase ->
                voicePhaseState.value = nextPhase
                updateNotification()
            },
            onAudioLevelChanged = { level ->
                audioLevelState.floatValue = level
            },
            onUserTranscript = { transcript ->
                val lower = transcript.lowercase()
                if ("uyku moduna" in lower || "uyu saliha" in lower || "uyu yusuf" in lower || "beklemeye geç" in lower) {
                    putSalihaToSleep()
                }
            },
            onAssistantTranscript = { text ->
                captionTextState.value = text
            },
            onAssistantAction = { banner ->
                captionTextState.value = banner
            },
            onError = { _ ->
                voicePhaseState.value = VoicePhase.ERROR
                updateNotification()
            }
        ).also { voiceManager = it }

        manager.setCharacter(activeCharacterState.value)
        manager.startSession()
    }

    private fun putSalihaToSleep() {
        isAwakeState.value = false
        isMutedState.value = false
        showControlsState.value = false
        captionTextState.value = ""
        audioLevelState.floatValue = 0f
        voicePhaseState.value = VoicePhase.IDLE
        voiceManager?.stopSession()

        val listener = wakeWordListener ?: SalihaWakeWordListener(
            context = applicationContext,
            onWakeWordDetected = { wakeUpSaliha() },
            onListeningStateChanged = { listening ->
                isWakeListeningState.value = listening
            }
        ).also { wakeWordListener = it }

        listener.setCharacter(activeCharacterState.value)
        listener.start()
        updateNotification()
    }

    private fun openFullApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_VOICE_FULLSCREEN, true)
        }
        runCatching { startActivity(intent) }
        stopSelf()
    }

    private fun moveOverlayBy(dx: Float, dy: Float) {
        val wm = windowManager ?: return
        val view = composeView ?: return
        val params = layoutParams ?: return
        params.x += dx.roundToInt()
        params.y = (params.y + dy.roundToInt()).coerceAtLeast(0)
        runCatching { wm.updateViewLayout(view, params) }
    }

    private fun snapOverlayToEdge() {
        val wm = windowManager ?: return
        val view = composeView ?: return
        val params = layoutParams ?: return
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        val margin = (8 * resources.displayMetrics.density).roundToInt()
        val bubbleW = view.width.coerceAtLeast(1)
        val center = params.x + bubbleW / 2
        params.x = if (center < screenW / 2) margin else (screenW - bubbleW - margin).coerceAtLeast(0)
        params.y = params.y.coerceIn(margin, (screenH - view.height - margin).coerceAtLeast(margin))
        runCatching { wm.updateViewLayout(view, params) }
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(FLOAT_CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            FLOAT_CHANNEL_ID,
            "Saliha Mini Mod",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Şeffaf mini avatar ve 'Saliha' uyandırma kelimesi durumu"
        }
        manager.createNotificationChannel(channel)
    }

    private fun updateNotification() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        runCatching { manager.notify(FLOAT_NOTIFICATION_ID, buildNotification()) }
    }

    private fun buildNotification(): Notification {
        val name = activeCharacterState.value.displayName
        val statusText = when {
            isAwakeState.value && isMutedState.value -> "Mini mod aktif • Mikrofon kapalı"
            isAwakeState.value -> "$name seni dinliyor"
            else -> "Uyku modunda • \"$name\" dediğinde uyanır"
        }

        val openPending = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_OPEN_VOICE_FULLSCREEN, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = Intent(this, SalihaFloatingService::class.java).apply {
            action = if (isAwakeState.value) ACTION_SLEEP else ACTION_WAKE
        }
        val togglePending = PendingIntent.getService(
            this,
            11,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopPending = PendingIntent.getService(
            this,
            12,
            Intent(this, SalihaFloatingService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, FLOAT_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$name Mini Mod")
            .setContentText(statusText)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(
                0,
                if (isAwakeState.value) "Uykuya Al" else "Uyandır",
                togglePending
            )
            .addAction(0, "Kapat", stopPending)
            .build()
    }

    override fun onDestroy() {
        isServiceRunning = false
        deviceStatusMonitor.release()
        serviceScope.cancel()
        wakeWordListener?.stop()
        wakeWordListener = null
        voiceManager?.release()
        voiceManager = null

        val view = composeView
        val wm = windowManager
        if (view != null && wm != null) {
            runCatching { wm.removeView(view) }
        }
        composeView = null
        lifecycleOwner?.onDestroy()
        lifecycleOwner = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_ACTIVE = "com.example.floating.ACTION_START_ACTIVE"
        const val ACTION_START_SLEEPING = "com.example.floating.ACTION_START_SLEEPING"
        const val ACTION_WAKE = "com.example.floating.ACTION_WAKE"
        const val ACTION_SLEEP = "com.example.floating.ACTION_SLEEP"
        const val ACTION_STOP = "com.example.floating.ACTION_STOP"
        const val EXTRA_OPEN_VOICE_FULLSCREEN = "extra_open_voice_fullscreen"
        const val EXTRA_CHARACTER_ID = "extra_character_id"

        @Volatile
        var isServiceRunning: Boolean = false
            private set

        @SuppressLint("ObsoleteSdkInt")
        fun start(
            context: Context,
            startAwake: Boolean = true,
            character: AssistantCharacter? = null
        ) {
            val intent = Intent(context, SalihaFloatingService::class.java).apply {
                action = if (startAwake) ACTION_START_ACTIVE else ACTION_START_SLEEPING
                if (character != null) {
                    putExtra(EXTRA_CHARACTER_ID, character.id)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            isServiceRunning = false
            context.stopService(Intent(context, SalihaFloatingService::class.java))
        }
    }
}

@Composable
private fun FloatingAvatarContent(
    isAwake: Boolean,
    isWakeListening: Boolean,
    phase: VoicePhase,
    audioLevel: Float,
    isMuted: Boolean,
    showControls: Boolean,
    auraTheme: SalihaAuraTheme,
    character: AssistantCharacter,
    showSubtitleBubble: Boolean,
    captionText: String,
    onDragBy: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit,
    onDismissControls: () -> Unit,
    onToggleMute: () -> Unit,
    onSleepClick: () -> Unit,
    onExpandClick: () -> Unit,
    onCloseClick: () -> Unit
) {
    val orbPhase = when {
        isAwake -> phase
        isWakeListening -> VoicePhase.IDLE
        else -> VoicePhase.IDLE
    }
    val bubbleSize = if (isAwake) 118.dp else 94.dp

    LaunchedEffect(showControls) {
        if (showControls) {
            delay(4_500L)
            onDismissControls()
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .background(Color.Transparent)
            .padding(4.dp)
    ) {
        AnimatedVisibility(
            visible = showSubtitleBubble && captionText.isNotBlank() && (isAwake || captionText.contains("Şarj") || captionText.contains("WiFi")),
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xCC0D1224),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier.widthIn(max = 200.dp)
            ) {
                Text(
                    text = captionText,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFEAF0F8),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(bubbleSize)
                .background(Color.Transparent)
                .pointerInput(isAwake) {
                    detectTapGestures(
                        onTap = { onTap() },
                        onDoubleTap = { onDoubleTap() }
                    )
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = onDragEnd,
                        onDragCancel = onDragEnd
                    ) { change, dragAmount ->
                        change.consume()
                        onDragBy(dragAmount.x, dragAmount.y)
                    }
                }
        ) {
            VoiceOrbView(
                phase = orbPhase,
                audioLevel = audioLevel,
                isMuted = isMuted,
                isFloatingMini = true,
                auraTheme = auraTheme,
                character = character,
                orbSize = bubbleSize
            )
        }

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f)
        ) {
            Surface(
                shape = ChatShapes.Pill,
                color = Color(0xCC0D1224),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    MiniControlButton(
                        icon = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        tint = if (isMuted) Color(0xFFFB7185) else Color.White,
                        onClick = onToggleMute
                    )
                    MiniControlButton(
                        icon = Icons.Rounded.Bedtime,
                        tint = Color(0xFFA5B4FC),
                        onClick = onSleepClick
                    )
                    MiniControlButton(
                        icon = Icons.Rounded.OpenInFull,
                        tint = Color(0xFF38BDF8),
                        onClick = onExpandClick
                    )
                    MiniControlButton(
                        icon = Icons.Rounded.Close,
                        tint = Color(0xFFFB7185),
                        onClick = onCloseClick
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}
