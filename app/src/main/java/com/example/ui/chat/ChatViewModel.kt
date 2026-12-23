package com.example.ui.chat

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.assistant.SalihaDeviceStatusMonitor
import com.example.core.assistant.SalihaToolExecutor
import com.example.core.common.AppError
import com.example.core.reminders.ReminderNotificationHelper
import com.example.core.reminders.ReminderScheduler
import com.example.data.local.preferences.SettingsDataStore
import com.example.data.remote.sse.StreamEvent
import com.example.domain.model.AssistantCharacter
import com.example.domain.model.ChatMessage
import com.example.domain.model.Conversation
import com.example.domain.model.MessageRole
import com.example.domain.model.ReminderItem
import com.example.domain.model.ReminderType
import com.example.domain.model.ServerConfig
import com.example.domain.repository.ChatHistoryRepository
import com.example.domain.repository.ChatNetworkRepository
import com.example.domain.repository.ReminderRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/**
 * Sohbet ekranı durum yönetimi.
 * Varsayılan olarak anahtarsız Gemini (Firebase AI Logic) streaming akışını kullanır;
 * isteğe bağlı olarak özel yerel sunucu (Ollama / LM Studio) ile de çalışabilir.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ChatViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val networkRepository: ChatNetworkRepository,
    private val historyRepository: ChatHistoryRepository,
    private val reminderRepository: ReminderRepository,
    private val settingsDataStore: SettingsDataStore,
    private val deviceStatusMonitor: SalihaDeviceStatusMonitor,
    val toolExecutor: SalihaToolExecutor
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState(isLiveServer = true, modelLabel = "Çevrimiçi"))
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private val searchQueryFlow = MutableStateFlow("")
    private var streamingJob: Job? = null

    init {
        viewModelScope.launch {
            networkRepository.serverConfig.collect { config ->
                _uiState.update { state ->
                    state.copy(
                        serverConfig = config,
                        isLiveServer = true,
                        modelLabel = "Çevrimiçi"
                    )
                }
            }
        }

        viewModelScope.launch {
            searchQueryFlow
                .flatMapLatest { query -> historyRepository.observeConversations(query) }
                .collect { list ->
                    _uiState.update { state ->
                        state.copy(
                            conversations = list,
                            isLoadingHistory = false
                        )
                    }
                }
        }

        viewModelScope.launch {
            reminderRepository.observeReminders().collect { list ->
                _uiState.update { state -> state.copy(reminders = list) }
            }
        }

        viewModelScope.launch {
            settingsDataStore.assistantPreferencesFlow.collect { prefs ->
                _uiState.update { state -> state.copy(assistantPreferences = prefs) }
            }
        }

        viewModelScope.launch {
            deviceStatusMonitor.state.collect { status ->
                _uiState.update { state -> state.copy(deviceStatus = status) }
            }
        }
    }

    fun dismissNetworkPrompt() {
        deviceStatusMonitor.dismissNetworkPrompt()
    }

    fun dismissLowBatteryAlert() {
        deviceStatusMonitor.dismissLowBatteryAlert()
    }

    fun selectCharacter(character: AssistantCharacter) {
        viewModelScope.launch {
            settingsDataStore.saveActiveCharacter(character)
        }
    }

    fun saveServerConfig(config: ServerConfig) {
        viewModelScope.launch {
            networkRepository.saveServerConfig(config)
            _uiState.update { it.copy(connectionTestResult = null) }
        }
    }

    fun testServerConnection(config: ServerConfig) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingConnection = true, connectionTestResult = null) }
            val result = networkRepository.testConnection(config)
            _uiState.update {
                it.copy(
                    isTestingConnection = false,
                    connectionTestResult = result
                )
            }
        }
    }

    fun clearConnectionTestResult() {
        _uiState.update { it.copy(connectionTestResult = null) }
    }

    fun onInputChange(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun onAttachImage(uri: String) {
        _uiState.update { it.copy(attachedImageUri = uri) }
    }

    fun onRemoveImage() {
        _uiState.update { it.copy(attachedImageUri = null) }
    }

    fun onHistorySearchChange(query: String) {
        _uiState.update { it.copy(historySearchQuery = query) }
        searchQueryFlow.value = query
    }

    fun openConversation(conversationId: String) {
        stopGeneration()
        viewModelScope.launch {
            val conversation = historyRepository.getConversation(conversationId) ?: return@launch
            val messages = historyRepository.getMessages(conversationId)
            _uiState.update { state ->
                state.copy(
                    conversationId = conversation.id,
                    conversationTitle = conversation.title,
                    conversationCreatedAt = conversation.createdAt,
                    messages = messages,
                    inputText = "",
                    attachedImageUri = null,
                    editingMessageId = null,
                    isThinking = false,
                    isGenerating = false
                )
            }
        }
    }

    fun renameConversation(id: String, newTitle: String) {
        val cleaned = newTitle.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            historyRepository.renameConversation(id, cleaned)
            _uiState.update { state ->
                if (state.conversationId == id) state.copy(conversationTitle = cleaned) else state
            }
        }
    }

    fun deleteConversation(id: String) {
        viewModelScope.launch {
            historyRepository.deleteConversation(id)
            if (_uiState.value.conversationId == id) {
                onNewChat()
            }
        }
    }

    fun onNewChat() {
        stopGeneration()
        val current = _uiState.value
        _uiState.value = ChatUiState(
            modelLabel = current.modelLabel,
            isLiveServer = true,
            serverConfig = current.serverConfig,
            conversations = current.conversations,
            isLoadingHistory = current.isLoadingHistory,
            historySearchQuery = current.historySearchQuery,
            reminders = current.reminders,
            assistantPreferences = current.assistantPreferences,
            deviceStatus = current.deviceStatus
        )
    }

    fun addManualReminder(
        type: ReminderType,
        title: String,
        department: String,
        hospital: String,
        notes: String,
        delayMinutes: Int,
        intervalMinutes: Int
    ) {
        val triggerAt = System.currentTimeMillis() + delayMinutes.coerceAtLeast(1) * 60_000L
        val item = ReminderItem(
            id = UUID.randomUUID().toString(),
            type = type,
            title = title.trim(),
            notes = notes.trim(),
            department = department.trim(),
            hospital = hospital.trim(),
            nextTriggerAtMillis = triggerAt,
            intervalMinutes = intervalMinutes.coerceAtLeast(0),
            isActive = true
        )
        viewModelScope.launch {
            reminderRepository.saveReminder(item)
            ReminderScheduler.schedule(appContext, item)
        }
    }

    fun toggleReminderActive(id: String, active: Boolean) {
        viewModelScope.launch {
            reminderRepository.setActive(id, active)
            val updated = reminderRepository.getById(id) ?: return@launch
            if (active) {
                val futureTrigger = ReminderScheduler.computeNextFutureTrigger(
                    updated.nextTriggerAtMillis,
                    updated.intervalMinutes
                )
                val ready = updated.copy(nextTriggerAtMillis = futureTrigger, isActive = true)
                reminderRepository.updateNextTrigger(id, futureTrigger, active = true)
                ReminderScheduler.schedule(appContext, ready)
            } else {
                ReminderScheduler.cancel(appContext, id)
                ReminderNotificationHelper.cancelNotification(appContext, id)
            }
        }
    }

    fun deleteReminder(id: String) {
        viewModelScope.launch {
            ReminderScheduler.cancel(appContext, id)
            ReminderNotificationHelper.cancelNotification(appContext, id)
            reminderRepository.deleteReminder(id)
        }
    }

    fun onLoadDemoChat() {
        stopGeneration()
        val now = System.currentTimeMillis()
        val convId = UUID.randomUUID().toString()
        val demoMessages = SampleChatData.demoMessages.map {
            it.copy(id = UUID.randomUUID().toString(), conversationId = convId)
        }
        _uiState.update {
            it.copy(
                conversationId = convId,
                conversationTitle = SampleChatData.demoConversationTitle,
                conversationCreatedAt = now,
                messages = demoMessages
            )
        }
        persistCurrentConversation()
    }

    fun onSendMessage(overridePrompt: String? = null) {
        val state = _uiState.value
        if (state.isGenerating || state.isThinking) return

        val prompt = (overridePrompt ?: state.inputText).trim()
        val imageUri = state.attachedImageUri
        if (prompt.isEmpty() && imageUri.isNullOrBlank()) return

        val editingId = state.editingMessageId
        val updatedMessages = if (editingId != null) {
            val editIndex = state.messages.indexOfFirst { it.id == editingId }
            if (editIndex >= 0) {
                state.messages.take(editIndex) + state.messages[editIndex].copy(
                    content = prompt,
                    imageUri = imageUri ?: state.messages[editIndex].imageUri,
                    timestamp = System.currentTimeMillis()
                )
            } else {
                state.messages
            }
        } else {
            val userMessage = ChatMessage(
                id = UUID.randomUUID().toString(),
                role = MessageRole.USER,
                content = prompt,
                imageUri = imageUri,
                timestamp = System.currentTimeMillis()
            )
            state.messages + userMessage
        }

        val now = System.currentTimeMillis()
        val convId = state.conversationId ?: UUID.randomUUID().toString()
        val createdAt = if (state.conversationCreatedAt > 0L) state.conversationCreatedAt else now
        val title = state.conversationTitle.ifBlank { generateSmartTitle(prompt) }

        val aiPlaceholderId = UUID.randomUUID().toString()
        val aiPlaceholder = ChatMessage(
            id = aiPlaceholderId,
            conversationId = convId,
            role = MessageRole.ASSISTANT,
            content = "",
            isStreaming = false,
            timestamp = now
        )

        val normalizedMessages = updatedMessages.map { it.copy(conversationId = convId) }

        _uiState.update {
            it.copy(
                conversationId = convId,
                conversationTitle = title,
                conversationCreatedAt = createdAt,
                modelLabel = "Çevrimiçi",
                isLiveServer = true,
                messages = normalizedMessages + aiPlaceholder,
                inputText = "",
                attachedImageUri = null,
                editingMessageId = null,
                isThinking = true,
                isGenerating = false
            )
        }
        persistCurrentConversation()

        val effectiveConfig = state.serverConfig.copy(
            systemPrompt = ensureCharacterPersona(
                basePrompt = state.serverConfig.systemPrompt,
                character = state.assistantPreferences.activeCharacter
            )
        )
        startRealStream(
            messageId = aiPlaceholderId,
            config = effectiveConfig,
            history = updatedMessages
        )
    }

    fun onStartEdit(message: ChatMessage) {
        if (message.role != MessageRole.USER) return
        _uiState.update {
            it.copy(
                editingMessageId = message.id,
                inputText = message.content,
                attachedImageUri = message.imageUri
            )
        }
    }

    fun onCancelEdit() {
        _uiState.update {
            it.copy(
                editingMessageId = null,
                inputText = "",
                attachedImageUri = null
            )
        }
    }

    fun onRegenerate(assistantMessage: ChatMessage) {
        val state = _uiState.value
        if (state.isGenerating || state.isThinking) return
        val messages = state.messages
        val targetIndex = messages.indexOfFirst { it.id == assistantMessage.id }
        if (targetIndex < 0) return

        val historyBefore = messages.take(targetIndex)
        val resetMessages = messages.mapIndexed { index, msg ->
            if (index == targetIndex) {
                msg.copy(
                    content = "",
                    isStreaming = false,
                    isError = false,
                    errorType = null
                )
            } else {
                msg
            }
        }

        _uiState.update {
            it.copy(
                modelLabel = "Çevrimiçi",
                isLiveServer = true,
                messages = resetMessages,
                isThinking = true,
                isGenerating = false
            )
        }

        val effectiveConfig = state.serverConfig.copy(
            systemPrompt = ensureCharacterPersona(
                basePrompt = state.serverConfig.systemPrompt,
                character = state.assistantPreferences.activeCharacter
            )
        )
        startRealStream(
            messageId = assistantMessage.id,
            config = effectiveConfig,
            history = historyBefore
        )
    }

    fun onRetry(errorMessage: ChatMessage) {
        onRegenerate(errorMessage)
    }

    fun stopGeneration() {
        streamingJob?.cancel()
        streamingJob = null
        _uiState.update { state ->
            state.copy(
                isThinking = false,
                isGenerating = false,
                messages = state.messages.map { msg ->
                    if (msg.isStreaming) msg.copy(isStreaming = false) else msg
                }
            )
        }
        persistCurrentConversation()
    }

    private fun persistCurrentConversation() {
        val state = _uiState.value
        val convId = state.conversationId ?: return
        if (state.messages.isEmpty()) return
        val now = System.currentTimeMillis()
        val conversation = Conversation(
            id = convId,
            title = state.conversationTitle.ifBlank { "Yeni sohbet" },
            createdAt = if (state.conversationCreatedAt > 0L) state.conversationCreatedAt else now,
            updatedAt = now
        )
        val snapshot = state.messages.map { it.copy(conversationId = convId, isStreaming = false) }
        viewModelScope.launch {
            historyRepository.saveConversationAndMessages(conversation, snapshot)
        }
    }

    private fun generateSmartTitle(prompt: String): String {
        val cleaned = prompt
            .replace(Regex("[\\r\\n]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trimEnd('.', '?', '!', ',', ';', ':')
        if (cleaned.isEmpty()) return "Yeni sohbet"
        return if (cleaned.length <= 36) cleaned else "${cleaned.take(35).trimEnd()}…"
    }

    private fun startRealStream(
        messageId: String,
        config: ServerConfig,
        history: List<ChatMessage>
    ) {
        streamingJob?.cancel()
        streamingJob = viewModelScope.launch {
            val builder = StringBuilder()

            networkRepository.streamChat(
                config = config,
                history = history
            ).collect { event ->
                when (event) {
                    is StreamEvent.Token -> {
                        builder.append(event.text)
                        val snapshot = builder.toString()
                        _uiState.update { state ->
                            state.copy(
                                isThinking = false,
                                isGenerating = true,
                                messages = state.messages.map { msg ->
                                    if (msg.id == messageId) {
                                        msg.copy(content = snapshot, isStreaming = true, isError = false)
                                    } else {
                                        msg
                                    }
                                }
                            )
                        }
                    }

                    StreamEvent.Completed -> {
                        _uiState.update { state ->
                            state.copy(
                                isThinking = false,
                                isGenerating = false,
                                messages = state.messages.map { msg ->
                                    if (msg.id == messageId) msg.copy(isStreaming = false) else msg
                                }
                            )
                        }
                        persistCurrentConversation()
                    }

                    is StreamEvent.Failure -> {
                        val readable = formatErrorMessage(event.error)
                        _uiState.update { state ->
                            state.copy(
                                isThinking = false,
                                isGenerating = false,
                                messages = state.messages.map { msg ->
                                    if (msg.id == messageId) {
                                        msg.copy(
                                            content = readable,
                                            isStreaming = false,
                                            isError = true,
                                            errorType = event.error
                                        )
                                    } else {
                                        msg
                                    }
                                }
                            )
                        }
                        persistCurrentConversation()
                    }
                }
            }
        }
    }

    private fun ensureCharacterPersona(
        basePrompt: String,
        character: AssistantCharacter
    ): String {
        val persona = ServerConfig.defaultPromptFor(character)
        if (character == AssistantCharacter.YUSUF) {
            return persona
        }
        val trimmed = basePrompt.trim()
        if (trimmed.isEmpty()) return persona
        if (trimmed.contains("Saliha", ignoreCase = true) && trimmed.contains("Uğur", ignoreCase = true)) {
            return trimmed
        }
        return "$persona\n\n$trimmed"
    }

    private fun formatErrorMessage(error: AppError): String = when (error) {
        AppError.NoConnection -> "İnternet bağlantısı kurulamadı. Lütfen bağlantınızı kontrol edin."
        AppError.Timeout -> "İstek zaman aşımına uğradı. Lütfen tekrar deneyin."
        AppError.Unauthorized -> "Yetkilendirme başarısız. Lütfen daha sonra tekrar deneyin."
        AppError.RateLimited -> "Çok fazla istek gönderildi (429). Biraz bekleyip tekrar deneyin."
        is AppError.ServerError -> "Sunucu hatası oluştu (${error.code}). ${error.detail.orEmpty()}".trim()
        is AppError.HttpError -> "İstek başarısız (${error.code}). ${error.detail.orEmpty()}".trim()
        is AppError.InvalidConfiguration -> "Ayar geçersiz: ${error.reason}"
        is AppError.Unknown -> error.detail ?: "Beklenmeyen bir hata oluştu."
    }
}
