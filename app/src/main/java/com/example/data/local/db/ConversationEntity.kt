package com.example.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room veritabanında saklanan sohbet oturumu tablosu.
 */
@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val lastMessagePreview: String
)
