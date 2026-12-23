package com.example.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Lumen çevrimdışı sohbet geçmişi veritabanı.
 */
@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        ReminderEntity::class,
        AssistantNoteEntity::class,
        HealthLogEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class LumenDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun reminderDao(): ReminderDao
    abstract fun assistantDataDao(): AssistantDataDao
}
