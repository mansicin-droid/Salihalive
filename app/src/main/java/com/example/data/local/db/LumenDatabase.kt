package com.example.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Lumen çevrimdışı sohbet geçmişi veritabanı.
 */
@Database(
    entities = [ConversationEntity::class, MessageEntity::class],
    version = 1,
    exportSchema = false
)
abstract class LumenDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
}
