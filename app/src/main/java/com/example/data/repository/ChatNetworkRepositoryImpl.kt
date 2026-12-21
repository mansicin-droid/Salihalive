package com.example.data.repository

import com.example.BuildConfig
import com.example.data.local.preferences.SettingsDataStore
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
 * ChatNetworkRepository arayüzünün DataStore ve OkHttp SSE tabanlı gerçek implementasyonu.
 * NVIDIA NIM isteklerinde AI Studio Secrets üzerinden sağlanan BuildConfig.NVIDIA_API_KEY
 * otomatik olarak kullanılır.
 */
@Singleton
class ChatNetworkRepositoryImpl @Inject constructor(
    private val streamingClient: AiStreamingClient,
    private val settingsDataStore: SettingsDataStore
) : ChatNetworkRepository {

    override val serverConfig: Flow<ServerConfig> = settingsDataStore.serverConfigFlow

    private fun resolveApiKey(config: ServerConfig): String {
        if (!config.baseUrl.contains("integrate.api.nvidia.com", ignoreCase = true)) {
            return ""
        }
        return BuildConfig.NVIDIA_API_KEY.takeIf {
            it.isNotBlank() && it != "MY_NVIDIA_API_KEY"
        }.orEmpty()
    }

    override suspend fun saveServerConfig(config: ServerConfig) {
        settingsDataStore.saveServerConfig(config)
    }

    override fun streamChat(
        config: ServerConfig,
        history: List<ChatMessage>,
        maxTokens: Int?,
        disableThinking: Boolean
    ): Flow<StreamEvent> =
        streamingClient.streamChat(
            config = config,
            apiKey = resolveApiKey(config),
            history = history,
            maxTokens = maxTokens,
            disableThinking = disableThinking
        )

    override suspend fun testConnection(config: ServerConfig): ConnectionTestResult =
        streamingClient.testConnection(config, resolveApiKey(config))
}
