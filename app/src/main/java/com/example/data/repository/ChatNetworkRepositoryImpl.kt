package com.example.data.repository

import com.example.data.local.preferences.SettingsDataStore
import com.example.data.remote.gemini.GeminiChatClient
import com.example.data.remote.sse.AiStreamingClient
import com.example.data.remote.sse.StreamEvent
import com.example.domain.model.ChatMessage
import com.example.domain.model.ConnectionTestResult
import com.example.domain.model.ServerConfig
import com.example.domain.repository.ChatNetworkRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Varsayılan olarak anahtarsız Firebase AI Logic (Gemini) motorunu kullanır.
 * Kullanıcı Ayarlar'dan kendi yerel sunucusunu (Ollama / LM Studio) girerse OkHttp SSE istemcisine geçer.
 */
@Singleton
class ChatNetworkRepositoryImpl @Inject constructor(
    private val geminiChatClient: GeminiChatClient,
    private val streamingClient: AiStreamingClient,
    private val settingsDataStore: SettingsDataStore
) : ChatNetworkRepository {

    override val serverConfig: Flow<ServerConfig> = settingsDataStore.serverConfigFlow

    override suspend fun saveServerConfig(config: ServerConfig) {
        settingsDataStore.saveServerConfig(config)
    }

    override fun streamChat(
        config: ServerConfig,
        history: List<ChatMessage>,
        maxTokens: Int?,
        disableThinking: Boolean
    ): Flow<StreamEvent> = if (config.isCustomServerConfigured) {
        streamingClient.streamChat(
            config = config,
            apiKey = "",
            history = history,
            maxTokens = maxTokens,
            disableThinking = disableThinking
        )
    } else {
        geminiChatClient.streamChat(
            config = config,
            history = history,
            maxTokens = maxTokens
        )
    }

    override suspend fun testConnection(config: ServerConfig): ConnectionTestResult =
        if (config.isCustomServerConfigured) {
            streamingClient.testConnection(config, "")
        } else {
            geminiChatClient.testConnection()
        }
}
