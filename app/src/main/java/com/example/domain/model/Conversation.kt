package com.example.domain.model

/**
 * Kaydedilmiş bir sohbet oturumunun domain modeli.
 */
data class Conversation(
    val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val lastMessagePreview: String = ""
)

/**
 * Yan menüde tarih grubuna göre ayrılmış sohbet listesi.
 */
enum class ConversationDateGroup {
    TODAY,
    YESTERDAY,
    THIS_WEEK,
    OLDER
}
