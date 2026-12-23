package com.example.ui.chat

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.assistant.SalihaDeviceActions
import com.example.core.assistant.SalihaToolExecutor
import com.example.core.floating.SalihaFloatingService
import com.example.core.floating.SalihaWakeWordListener
import com.example.domain.model.AssistantCharacter
import com.example.domain.model.ChatMessage
import com.example.domain.model.MessageRole
import com.example.domain.model.ReminderType
import com.example.domain.model.ServerConfig
import com.example.domain.model.ThemeMode
import com.example.ui.components.DeviceStatusBanners
import com.example.ui.hub.AssistantHubSheet
import com.example.ui.reminders.RemindersSheet
import com.example.ui.theme.ChatShapes
import com.example.ui.theme.LumenTheme
import com.example.ui.voice.GeminiLiveVoiceManager
import com.example.ui.voice.InAppMiniAvatar
import com.example.ui.voice.VoiceChatOverlay
import com.example.ui.voice.VoicePhase
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Hilt ViewModel ile bağlanan ana sohbet ekranı.
 */
@Composable
fun ChatRoute(
    isDarkTheme: Boolean,
    autoOpenVoice: Boolean = true,
    initialCharacter: AssistantCharacter? = null,
    onToggleTheme: () -> Unit,
    onSwitchCharacter: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    viewModel: ChatViewModel = hiltViewModel(),
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ChatScreen(
        uiState = uiState,
        isDarkTheme = isDarkTheme,
        autoOpenVoice = autoOpenVoice,
        initialCharacter = initialCharacter,
        onToggleTheme = onToggleTheme,
        onSwitchCharacter = onSwitchCharacter,
        onOpenSettings = onOpenSettings,
        onInputChange = viewModel::onInputChange,
        onSendClick = { viewModel.onSendMessage() },
        onSuggestionClick = { prompt -> viewModel.onSendMessage(overridePrompt = prompt) },
        onStopClick = viewModel::stopGeneration,
        onNewChatClick = viewModel::onNewChat,
        onLoadDemoClick = viewModel::onLoadDemoChat,
        onAttachImage = viewModel::onAttachImage,
        onRemoveImage = viewModel::onRemoveImage,
        onEditMessage = viewModel::onStartEdit,
        onCancelEdit = viewModel::onCancelEdit,
        onRegenerateMessage = viewModel::onRegenerate,
        onRetryMessage = viewModel::onRetry,
        onSelectConversation = viewModel::openConversation,
        onHistorySearchChange = viewModel::onHistorySearchChange,
        onRenameConversation = viewModel::renameConversation,
        onDeleteConversation = viewModel::deleteConversation,
        onTestServerConnection = viewModel::testServerConnection,
        onSaveServerConfig = viewModel::saveServerConfig,
        onClearConnectionTest = viewModel::clearConnectionTestResult,
        toolExecutor = viewModel.toolExecutor,
        onToggleReminderActive = viewModel::toggleReminderActive,
        onDeleteReminder = viewModel::deleteReminder,
        onAddManualReminder = viewModel::addManualReminder,
        onDismissNetworkPrompt = viewModel::dismissNetworkPrompt,
        onDismissLowBatteryAlert = viewModel::dismissLowBatteryAlert,
        modifier = modifier
    )
}

/**
 * Durumdan bağımsız (stateless) sohbet ekranı arayüzü.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    uiState: ChatUiState,
    isDarkTheme: Boolean,
    autoOpenVoice: Boolean = true,
    initialCharacter: AssistantCharacter? = null,
    onToggleTheme: () -> Unit,
    onSwitchCharacter: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onInputChange: (String) -> Unit,
    onSendClick: () -> Unit,
    onSuggestionClick: (String) -> Unit,
    onStopClick: () -> Unit,
    onNewChatClick: () -> Unit,
    onLoadDemoClick: () -> Unit,
    onAttachImage: (String) -> Unit,
    onRemoveImage: () -> Unit,
    onEditMessage: (ChatMessage) -> Unit,
    onCancelEdit: () -> Unit,
    onRegenerateMessage: (ChatMessage) -> Unit,
    onRetryMessage: (ChatMessage) -> Unit,
    onSelectConversation: (String) -> Unit = {},
    onHistorySearchChange: (String) -> Unit = {},
    onRenameConversation: (String, String) -> Unit = { _, _ -> },
    onDeleteConversation: (String) -> Unit = {},
    onTestServerConnection: (ServerConfig) -> Unit = {},
    onSaveServerConfig: (ServerConfig) -> Unit = {},
    onClearConnectionTest: () -> Unit = {},
    toolExecutor: SalihaToolExecutor? = null,
    onToggleReminderActive: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteReminder: (String) -> Unit = {},
    onAddManualReminder: (ReminderType, String, String, String, String, Int, Int) -> Unit = { _, _, _, _, _, _, _ -> },
    onDismissNetworkPrompt: () -> Unit = {},
    onDismissLowBatteryAlert: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }

    val copiedText = stringResource(id = R.string.chat_copied)
    val shareChooserTitle = stringResource(id = R.string.chat_share_chooser)
    val serverSavedText = stringResource(id = R.string.server_saved_toast)
    val liveDisclaimerText = stringResource(id = R.string.server_live_disclaimer)
    val demoDisclaimerText = stringResource(id = R.string.chat_disclaimer)

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var showServerSheet by remember { mutableStateOf(false) }
    var showRemindersSheet by remember { mutableStateOf(false) }
    var showAssistantHub by remember { mutableStateOf(false) }

    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                runCatching {
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                }.getOrDefault(false)
            } else {
                true
            }
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    val requestNotificationPermissionIfNeeded: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            runCatching {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val isPreview = LocalInspectionMode.current
    var hasAutoOpenedVoice by rememberSaveable { mutableStateOf(false) }

    // Saliha Live (Gemini Live kadın sesi: "Kore" — anahtarsız Firebase AI Logic) durumu
    var isVoiceOpen by remember { mutableStateOf(false) }
    var isInAppMiniMode by remember { mutableStateOf(false) }
    var isInAppMiniAwake by remember { mutableStateOf(false) }
    var showMiniModePermissionDialog by remember { mutableStateOf(false) }
    var pendingOverlayLaunch by remember { mutableStateOf(false) }
    var voicePhase by remember { mutableStateOf(VoicePhase.IDLE) }
    var isVoiceMuted by remember { mutableStateOf(false) }
    var voiceAudioLevel by remember { mutableFloatStateOf(0f) }
    var voiceLiveTranscript by remember { mutableStateOf("") }
    var voiceCaption by remember { mutableStateOf("") }
    var voiceActionBanner by remember { mutableStateOf<String?>(null) }
    var voiceErrorMessage by remember { mutableStateOf<String?>(null) }

    val latestVoiceActive by rememberUpdatedState(isVoiceOpen || (isInAppMiniMode && isInAppMiniAwake))

    LaunchedEffect(voiceActionBanner) {
        if (!voiceActionBanner.isNullOrBlank()) {
            delay(4_000L)
            voiceActionBanner = null
        }
    }

    val activeCharacter = initialCharacter ?: uiState.assistantPreferences.activeCharacter

    val voiceContext = remember(context) { context.applicationContext ?: context }
    val voiceManager = remember(voiceContext, toolExecutor) {
        GeminiLiveVoiceManager(
            context = voiceContext,
            toolExecutor = toolExecutor,
            initialCharacter = activeCharacter,
            onPhaseChanged = { nextPhase ->
                if (latestVoiceActive) {
                    voicePhase = nextPhase
                }
            },
            onAudioLevelChanged = { level ->
                if (latestVoiceActive) {
                    voiceAudioLevel = level
                }
            },
            onUserTranscript = { transcript ->
                if (latestVoiceActive) {
                    voiceLiveTranscript = transcript
                }
            },
            onAssistantTranscript = { transcript ->
                if (latestVoiceActive) {
                    voiceCaption = transcript
                }
            },
            onAssistantAction = { banner ->
                if (latestVoiceActive) {
                    voiceActionBanner = banner
                }
                requestNotificationPermissionIfNeeded()
            },
            onError = { message ->
                if (latestVoiceActive) {
                    voiceErrorMessage = message
                }
            }
        )
    }

    val inAppWakeWordListener = remember(voiceContext) {
        SalihaWakeWordListener(
            context = voiceContext,
            onWakeWordDetected = {
                isInAppMiniAwake = true
                voiceErrorMessage = null
                isVoiceMuted = false
                voicePhase = VoicePhase.CONNECTING
                voiceManager.startSession()
            }
        )
    }

    DisposableEffect(voiceManager, inAppWakeWordListener) {
        onDispose {
            inAppWakeWordListener.stop()
            voiceManager.release()
        }
    }

    LaunchedEffect(activeCharacter, voiceManager, inAppWakeWordListener) {
        voiceManager.setCharacter(activeCharacter)
        inAppWakeWordListener.setCharacter(activeCharacter)
    }

    val startVoiceSession: () -> Unit = {
        if (SalihaFloatingService.isServiceRunning) {
            SalihaFloatingService.stop(voiceContext)
        }
        inAppWakeWordListener.stop()
        voiceErrorMessage = null
        voiceLiveTranscript = ""
        voiceCaption = ""
        isVoiceMuted = false
        voicePhase = VoicePhase.CONNECTING
        voiceManager.setCharacter(activeCharacter)
        voiceManager.startSession()
    }

    val closeVoiceSession: () -> Unit = {
        inAppWakeWordListener.stop()
        isVoiceOpen = false
        isInAppMiniMode = false
        isInAppMiniAwake = false
        voiceManager.stopSession()
        voicePhase = VoicePhase.IDLE
        isVoiceMuted = false
        voiceAudioLevel = 0f
        voiceLiveTranscript = ""
        voiceCaption = ""
        voiceErrorMessage = null
    }

    val launchSystemFloatingMini: () -> Unit = {
        inAppWakeWordListener.stop()
        isVoiceOpen = false
        isInAppMiniMode = false
        isInAppMiniAwake = false
        voiceManager.stopSession()
        requestNotificationPermissionIfNeeded()
        SalihaFloatingService.start(voiceContext, startAwake = true, character = activeCharacter)
        (context as? Activity)?.moveTaskToBack(true)
    }

    val onMinimizeToMiniMode: () -> Unit = {
        if (Settings.canDrawOverlays(context)) {
            launchSystemFloatingMini()
        } else {
            showMiniModePermissionDialog = true
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, pendingOverlayLaunch) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && pendingOverlayLaunch) {
                pendingOverlayLaunch = false
                if (Settings.canDrawOverlays(context)) {
                    launchSystemFloatingMini()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = isVoiceOpen) {
        closeVoiceSession()
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        isVoiceOpen = true
        if (granted) {
            startVoiceSession()
        } else {
            voicePhase = VoicePhase.PERMISSION_DENIED
        }
    }

    val openVoiceMode: () -> Unit = {
        val hasPermission = runCatching {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        if (hasPermission) {
            isVoiceOpen = true
            startVoiceSession()
        } else {
            isVoiceOpen = true
            voicePhase = VoicePhase.PERMISSION_DENIED
            runCatching {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }.onFailure { err ->
                voiceErrorMessage = err.localizedMessage
                voicePhase = VoicePhase.ERROR
            }
        }
    }

    // Seçim ekranından karakter seçildiyse hemen o karakterin canlı sesli modunu aç
    LaunchedEffect(isPreview, autoOpenVoice) {
        if (!isPreview && autoOpenVoice && !hasAutoOpenedVoice) {
            hasAutoOpenedVoice = true
            openVoiceMode()
        }
    }

    // İzin gerektirmeyen sistem Fotoğraf Seçici (Google Play uyumlu)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAttachImage(uri.toString())
        }
    }

    // Kullanıcı yukarı kaydırdığında "Aşağı git" yüzen butonunu göster
    val showScrollToBottom by remember {
        derivedStateOf {
            uiState.messages.isNotEmpty() && listState.canScrollForward
        }
    }

    val lastMessageLength = uiState.messages.lastOrNull()?.content?.length ?: 0

    // Yeni mesaj eklendiğinde veya streaming sırasında en alta otomatik kaydır
    LaunchedEffect(uiState.messages.size, lastMessageLength) {
        if (uiState.messages.isNotEmpty()) {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val nearBottom = lastVisible >= (uiState.messages.lastIndex - 2)
            if (nearBottom || uiState.isThinking) {
                listState.animateScrollToItem(uiState.messages.lastIndex)
            }
        }
    }

    BackHandler(enabled = drawerState.isOpen && !isVoiceOpen) {
        scope.launch { drawerState.close() }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !isVoiceOpen,
        drawerContent = {
            HistoryDrawerContent(
                conversations = uiState.conversations,
                activeConversationId = uiState.conversationId,
                searchQuery = uiState.historySearchQuery,
                isLoading = uiState.isLoadingHistory,
                onSearchQueryChange = onHistorySearchChange,
                onNewChatClick = {
                    scope.launch { drawerState.close() }
                    onNewChatClick()
                },
                onSelectConversation = { id ->
                    scope.launch { drawerState.close() }
                    onSelectConversation(id)
                },
                onRenameConversation = onRenameConversation,
                onDeleteConversation = onDeleteConversation,
                activeReminderCount = uiState.reminders.count { it.isActive },
                onOpenHubClick = {
                    scope.launch {
                        drawerState.close()
                        showAssistantHub = true
                    }
                },
                onOpenRemindersClick = {
                    scope.launch {
                        drawerState.close()
                        showRemindersSheet = true
                    }
                },
                onOpenSettingsClick = {
                    scope.launch {
                        drawerState.close()
                        onOpenSettings()
                    }
                }
            )
        }
    ) {
    Box(modifier = modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("chat_screen_root"),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = { scope.launch { drawerState.open() } },
                        modifier = Modifier.testTag("chat_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = stringResource(id = R.string.chat_open_menu)
                        )
                    }
                },
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = uiState.conversationTitle.ifBlank {
                                stringResource(id = R.string.chat_default_title)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = ChatShapes.Pill,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (uiState.isLiveServer) {
                                    LumenTheme.colors.success.copy(alpha = 0.55f)
                                } else {
                                    LumenTheme.colors.dividerSubtle
                                }
                            ),
                            modifier = Modifier
                                .clip(ChatShapes.Pill)
                                .clickable {
                                    onClearConnectionTest()
                                    showServerSheet = true
                                }
                                .testTag("model_server_badge")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (uiState.isLiveServer) LumenTheme.colors.success
                                            else LumenTheme.colors.warning
                                        )
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(
                                        id = if (uiState.isLiveServer) R.string.server_badge_online
                                        else R.string.server_badge_demo
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            closeVoiceSession()
                            onSwitchCharacter()
                        },
                        modifier = Modifier.testTag("chat_switch_character_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = stringResource(id = R.string.picker_switch_character)
                        )
                    }
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("chat_theme_toggle")
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = stringResource(id = R.string.chat_toggle_theme)
                        )
                    }
                    IconButton(
                        onClick = onNewChatClick,
                        modifier = Modifier.testTag("chat_new_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddComment,
                            contentDescription = stringResource(id = R.string.action_new_chat)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            DeviceStatusBanners(
                status = uiState.deviceStatus,
                onOpenWifi = { SalihaDeviceActions.openWifiPanel(context) },
                onOpenMobileData = { SalihaDeviceActions.openMobileDataPanel(context) },
                onDismissNetwork = onDismissNetworkPrompt,
                onDismissBattery = onDismissLowBatteryAlert,
                darkOverlayStyle = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
            ) {
                if (uiState.messages.isEmpty()) {
                    ChatEmptyState(
                        suggestions = SampleChatData.suggestions,
                        onSuggestionClick = onSuggestionClick,
                        onLoadDemoClick = onLoadDemoClick,
                        character = activeCharacter,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = 24.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("chat_messages_list")
                    ) {
                        itemsIndexed(
                            items = uiState.messages,
                            key = { _, msg -> msg.id }
                        ) { index, message ->
                            val isThinkingPlaceholder =
                                uiState.isThinking &&
                                    index == uiState.messages.lastIndex &&
                                    message.content.isEmpty()

                            ChatMessageItem(
                                message = message,
                                isThinkingPlaceholder = isThinkingPlaceholder,
                                onCopy = { text ->
                                    clipboard.setText(AnnotatedString(text))
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    scope.launch { snackbarHostState.showSnackbar(copiedText) }
                                },
                                onShare = { text ->
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    }
                                    val chooser = Intent.createChooser(shareIntent, shareChooserTitle).apply {
                                        if (context !is android.app.Activity) {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    }
                                    runCatching { context.startActivity(chooser) }
                                },
                                onRegenerate = onRegenerateMessage,
                                onEdit = onEditMessage,
                                onRetry = onRetryMessage
                            )
                        }
                    }
                }

                // Yüzen "Aşağı git" butonu
                androidx.compose.animation.AnimatedVisibility(
                    visible = showScrollToBottom,
                    enter = fadeIn() + scaleIn(initialScale = 0.8f),
                    exit = fadeOut() + scaleOut(targetScale = 0.8f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                ) {
                    SmallFloatingActionButton(
                        onClick = {
                            scope.launch {
                                if (uiState.messages.isNotEmpty()) {
                                    listState.animateScrollToItem(uiState.messages.lastIndex)
                                }
                            }
                        },
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("scroll_to_bottom_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(id = R.string.chat_scroll_to_bottom)
                        )
                    }
                }
            }

            // Alt mesaj giriş kutusu
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .navigationBarsPadding()
            ) {
                ChatComposer(
                    inputText = uiState.inputText,
                    attachedImageUri = uiState.attachedImageUri,
                    isGenerating = uiState.isGenerating || uiState.isThinking,
                    isEditing = uiState.editingMessageId != null,
                    onInputChange = onInputChange,
                    onSendClick = onSendClick,
                    onStopClick = onStopClick,
                    onAttachClick = {
                        runCatching {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    },
                    onRemoveAttachment = onRemoveImage,
                    onMicClick = openVoiceMode,
                    onCancelEdit = onCancelEdit,
                    placeholderText = if (activeCharacter == AssistantCharacter.YUSUF) {
                        "Yusuf'a bir mesaj yaz…"
                    } else {
                        stringResource(id = R.string.chat_input_placeholder)
                    },
                    disclaimerText = if (activeCharacter == AssistantCharacter.YUSUF) {
                        "Ben Yusuf — beni baban Uğur ve annen Fatma yaptı. Onlar sizi çok seviyor!"
                    } else if (uiState.isLiveServer) {
                        liveDisclaimerText
                    } else {
                        demoDisclaimerText
                    }
                )
            }
        }
    }

    if (showServerSheet) {
        QuickServerSheet(
            initialConfig = uiState.serverConfig,
            isTesting = uiState.isTestingConnection,
            testResult = uiState.connectionTestResult,
            onTestConnection = onTestServerConnection,
            onSave = { config ->
                onSaveServerConfig(config)
                showServerSheet = false
                scope.launch { snackbarHostState.showSnackbar(serverSavedText) }
            },
            onDismiss = {
                showServerSheet = false
                onClearConnectionTest()
            }
        )
    }

    VoiceChatOverlay(
        visible = isVoiceOpen,
        phase = voicePhase,
        audioLevel = voiceAudioLevel,
        isMuted = isVoiceMuted,
        liveTranscript = voiceLiveTranscript,
        captionText = voiceCaption,
        errorMessage = voiceErrorMessage,
        activeReminderCount = uiState.reminders.count { it.isActive },
        actionBannerText = voiceActionBanner,
        auraTheme = uiState.assistantPreferences.auraTheme,
        character = activeCharacter,
        deviceStatus = uiState.deviceStatus,
        onSwitchCharacterClick = {
            closeVoiceSession()
            onSwitchCharacter()
        },
        onOpenHubClick = {
            showAssistantHub = true
        },
        onOpenRemindersClick = {
            showRemindersSheet = true
        },
        onMinimizeClick = onMinimizeToMiniMode,
        onOpenWifi = { SalihaDeviceActions.openWifiPanel(context) },
        onOpenMobileData = { SalihaDeviceActions.openMobileDataPanel(context) },
        onDismissNetworkPrompt = onDismissNetworkPrompt,
        onDismissLowBatteryAlert = onDismissLowBatteryAlert,
        onToggleMute = {
            isVoiceMuted = !isVoiceMuted
            voiceManager.setMuted(isVoiceMuted)
        },
        onInterruptClick = {
            voiceManager.interrupt()
        },
        onRetryConnect = {
            startVoiceSession()
        },
        onRequestPermission = {
            runCatching {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }.onFailure { err ->
                voiceErrorMessage = err.localizedMessage
                voicePhase = VoicePhase.ERROR
            }
        },
        onClose = {
            closeVoiceSession()
        }
    )

    InAppMiniAvatar(
        visible = isInAppMiniMode && !isVoiceOpen,
        isAwake = isInAppMiniAwake,
        phase = voicePhase,
        audioLevel = voiceAudioLevel,
        isMuted = isVoiceMuted,
        auraTheme = uiState.assistantPreferences.auraTheme,
        character = activeCharacter,
        showSubtitleBubble = uiState.assistantPreferences.miniSubtitleBubble,
        captionText = when {
            uiState.deviceStatus.showLowBatteryAlert && !uiState.deviceStatus.isCharging ->
                "Şarj %${uiState.deviceStatus.batteryPercent} — Şarja tak!"
            uiState.deviceStatus.showNetworkPrompt && uiState.deviceStatus.isBothDisconnected ->
                "WiFi ve mobil veri kapalı — hangisini açayım?"
            else -> voiceCaption
        },
        onWakeUp = {
            isInAppMiniAwake = true
            startVoiceSession()
        },
        onSleep = {
            isInAppMiniAwake = false
            voiceManager.stopSession()
            voicePhase = VoicePhase.IDLE
            voiceAudioLevel = 0f
            inAppWakeWordListener.start()
        },
        onToggleMute = {
            isVoiceMuted = !isVoiceMuted
            voiceManager.setMuted(isVoiceMuted)
        },
        onExpand = {
            isInAppMiniMode = false
            isVoiceOpen = true
            if (!isInAppMiniAwake) {
                isInAppMiniAwake = true
                startVoiceSession()
            }
        },
        onClose = { closeVoiceSession() },
        modifier = Modifier.align(Alignment.BottomEnd)
    )

    if (showMiniModePermissionDialog) {
        AlertDialog(
            onDismissRequest = { showMiniModePermissionDialog = false },
            title = { Text(stringResource(id = R.string.mini_mode_dialog_title)) },
            text = { Text(stringResource(id = R.string.mini_mode_dialog_desc)) },
            confirmButton = {
                Button(
                    onClick = {
                        showMiniModePermissionDialog = false
                        pendingOverlayLaunch = true
                        val overlayIntent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        runCatching { context.startActivity(overlayIntent) }
                    }
                ) {
                    Text(stringResource(id = R.string.mini_mode_grant_overlay))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showMiniModePermissionDialog = false
                        isVoiceOpen = false
                        isInAppMiniMode = true
                        isInAppMiniAwake = true
                    }
                ) {
                    Text(stringResource(id = R.string.mini_mode_in_app))
                }
            }
        )
    }

    if (showRemindersSheet) {
        RemindersSheet(
            reminders = uiState.reminders,
            hasNotificationPermission = hasNotificationPermission,
            onRequestNotificationPermission = requestNotificationPermissionIfNeeded,
            onToggleActive = { id, active ->
                onToggleReminderActive(id, active)
                if (active) requestNotificationPermissionIfNeeded()
            },
            onDeleteReminder = onDeleteReminder,
            onAddManualReminder = { type, title, department, hospital, notes, delayMin, intervalMin ->
                onAddManualReminder(type, title, department, hospital, notes, delayMin, intervalMin)
                requestNotificationPermissionIfNeeded()
            },
            onDismiss = { showRemindersSheet = false }
        )
    }

    if (showAssistantHub) {
        AssistantHubSheet(
            onDailySummaryToChat = {
                isVoiceOpen = false
                onSuggestionClick("Bugünkü özetimi çıkar")
            },
            onDismiss = { showAssistantHub = false }
        )
    }
    }
    }
}

@Preview(showBackground = true, name = "Chat Empty - Dark")
@Composable
private fun ChatEmptyDarkPreview() {
    LumenTheme(themeMode = ThemeMode.DARK) {
        ChatScreen(
            uiState = ChatUiState(),
            isDarkTheme = true,
            onToggleTheme = {},
            onInputChange = {},
            onSendClick = {},
            onSuggestionClick = {},
            onStopClick = {},
            onNewChatClick = {},
            onLoadDemoClick = {},
            onAttachImage = {},
            onRemoveImage = {},
            onEditMessage = {},
            onCancelEdit = {},
            onRegenerateMessage = {},
            onRetryMessage = {}
        )
    }
}

@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO,
    name = "Chat Demo - Light"
)
@Composable
private fun ChatDemoLightPreview() {
    LumenTheme(themeMode = ThemeMode.LIGHT) {
        ChatScreen(
            uiState = ChatUiState(
                conversationTitle = SampleChatData.demoConversationTitle,
                messages = SampleChatData.demoMessages
            ),
            isDarkTheme = false,
            onToggleTheme = {},
            onInputChange = {},
            onSendClick = {},
            onSuggestionClick = {},
            onStopClick = {},
            onNewChatClick = {},
            onLoadDemoClick = {},
            onAttachImage = {},
            onRemoveImage = {},
            onEditMessage = {},
            onCancelEdit = {},
            onRegenerateMessage = {},
            onRetryMessage = {}
        )
    }
}
