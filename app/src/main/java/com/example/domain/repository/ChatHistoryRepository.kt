package com.example.domain.repository

import com.example.domain.model.ChatMessage
import com.example.domain.model.Conversation
import kotlinx.coroutines.flow.Flow

/**
 * Çevrimdışı Room sohbet geçmişi için repository arayüzü.
 */
interface ChatHistoryRepository {
    fun observeConversations(query: String = ""): Flow<List<Conversation>>
    suspend fun getConversation(id: String): Conversation?
    suspend fun getMessages(conversationId: String): List<ChatMessage>
    suspend fun saveConversationAndMessages(
        conversation: Conversation,
        messages: List<ChatMessage>
    )
    suspend fun renameConversation(id: String, newTitle: String)
    suspend fun deleteConversation(id: String)
    suspend fun clearAll()
}
