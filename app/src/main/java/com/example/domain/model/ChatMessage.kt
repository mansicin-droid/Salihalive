package com.example.domain.model

import com.example.core.common.AppError

/**
 * Sohbet mesajının gönderici rolü.
 */
enum class MessageRole {
    USER,
    ASSISTANT,
    SYSTEM
}

/**
 * Uygulama katmanlarında kullanılan saf sohbet mesajı modeli.
 */
data class ChatMessage(
    val id: String,
    val conversationId: String = "preview",
    val role: MessageRole,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val imageUri: String? = null,
    val modelId: String? = null,
    val modelCategory: ModelCategory? = null,
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
    val errorType: AppError? = null
)

/**
 * Boş sohbet ekranındaki öneri kartı simge tipleri.
 */
enum class SuggestionIconType {
    CODE,
    COMPARE,
    ARCHITECTURE,
    WRITE
}

/**
 * Boş sohbet ekranında gösterilen öneri istemi modeli.
 */
data class SuggestionPrompt(
    val id: String,
    val titleRes: Int,
    val subtitleRes: Int,
    val promptRes: Int,
    val iconType: SuggestionIconType
)
