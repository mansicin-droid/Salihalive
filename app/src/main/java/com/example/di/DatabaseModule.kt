package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.data.local.db.AssistantDataDao
import com.example.data.local.db.ConversationDao
import com.example.data.local.db.LumenDatabase
import com.example.data.local.db.MessageDao
import com.example.data.local.db.ReminderDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Room veritabanı ve DAO bağımlılıklarını sağlayan Hilt modülü.
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): LumenDatabase =
        Room.databaseBuilder(
            context,
            LumenDatabase::class.java,
            "lumen_history.db"
        ).fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun provideConversationDao(database: LumenDatabase): ConversationDao =
        database.conversationDao()

    @Provides
    fun provideMessageDao(database: LumenDatabase): MessageDao =
        database.messageDao()

    @Provides
    fun provideReminderDao(database: LumenDatabase): ReminderDao =
        database.reminderDao()

    @Provides
    fun provideAssistantDataDao(database: LumenDatabase): AssistantDataDao =
        database.assistantDataDao()
}
