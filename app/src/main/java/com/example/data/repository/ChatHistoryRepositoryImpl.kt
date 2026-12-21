package com.example.data.repository

import com.example.data.local.db.ConversationDao
import com.example.data.local.db.ConversationEntity
import com.example.data.local.db.MessageDao
import com.example.data.local.db.MessageEntity
import com.example.domain.model.ChatMessage
import com.example.domain.model.Conversation
import com.example.domain.model.MessageRole
import com.example.domain.model.ModelCategory
import com.example.domain.repository.ChatHistoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Room DAO'ları üzerinden yerel ve çevrimdışı sohbet geçmişini yöneten repository.
 */
@Singleton
class ChatHistoryRepositoryImpl @Inject constructor(
    private val conversationDao: ConversationDao,
    private val messageDao: MessageDao
) : ChatHistoryRepository {

    override fun observeConversations(query: String): Flow<List<Conversation>> {
        val trimmed = query.trim()
        val source = if (trimmed.isEmpty()) {
            conversationDao.observeAll()
        } else {
            conversationDao.search(trimmed)
        }
        return source.map { list -> list.map { it.toDomain() } }
    }

    override suspend fun getConversation(id: String): Conversation? =
        conversationDao.getById(id)?.toDomain()

    override suspend fun getMessages(conversationId: String): List<ChatMessage> =
        messageDao.getByConversation(conversationId).map { it.toDomain() }

    override suspend fun saveConversationAndMessages(
        conversation: Conversation,
        messages: List<ChatMessage>
    ) {
        val preview = messages
            .lastOrNull { it.content.isNotBlank() && !it.isError }
            ?.content
            ?.replace("\n", " ")
            ?.trim()
            ?.take(80)
            .orEmpty()

        conversationDao.upsert(
            ConversationEntity(
                id = conversation.id,
                title = conversation.title,
                createdAt = conversation.createdAt,
                updatedAt = conversation.updatedAt,
                lastMessagePreview = preview
            )
        )
        messageDao.deleteByConversation(conversation.id)
        if (messages.isNotEmpty()) {
            messageDao.upsertAll(messages.map { it.toEntity(conversation.id) })
        }
    }

    override suspend fun renameConversation(id: String, newTitle: String) {
        val cleaned = newTitle.trim()
        if (cleaned.isEmpty()) return
        conversationDao.rename(id, cleaned, System.currentTimeMillis())
    }

    override suspend fun deleteConversation(id: String) {
        conversationDao.deleteById(id)
    }

    override suspend fun clearAll() {
        conversationDao.deleteAll()
    }

    private fun ConversationEntity.toDomain(): Conversation = Conversation(
        id = id,
        title = title,
        createdAt = createdAt,
        updatedAt = updatedAt,
        lastMessagePreview = lastMessagePreview
    )

    private fun MessageEntity.toDomain(): ChatMessage = ChatMessage(
        id = id,
        conversationId = conversationId,
        role = runCatching { MessageRole.valueOf(role) }.getOrDefault(MessageRole.USER),
        content = content,
        timestamp = timestamp,
        imageUri = imageUri,
        modelId = modelId,
        modelCategory = modelCategory?.let { runCatching { ModelCategory.valueOf(it) }.getOrNull() },
        isStreaming = false,
        isError = isError
    )

    private fun ChatMessage.toEntity(targetConversationId: String): MessageEntity = MessageEntity(
        id = id,
        conversationId = targetConversationId,
        role = role.name,
        content = content,
        timestamp = timestamp,
        imageUri = imageUri,
        modelId = modelId,
        modelCategory = modelCategory?.name,
        isError = isError
    )
}
