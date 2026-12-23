package com.example.di

import com.example.data.repository.AssistantDataRepositoryImpl
import com.example.data.repository.ChatHistoryRepositoryImpl
import com.example.data.repository.ChatNetworkRepositoryImpl
import com.example.data.repository.ReminderRepositoryImpl
import com.example.domain.repository.AssistantDataRepository
import com.example.domain.repository.ChatHistoryRepository
import com.example.domain.repository.ChatNetworkRepository
import com.example.domain.repository.ReminderRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Repository arayüzlerini somut implementasyonlarına bağlayan Hilt modülü.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindChatNetworkRepository(
        impl: ChatNetworkRepositoryImpl
    ): ChatNetworkRepository

    @Binds
    @Singleton
    abstract fun bindChatHistoryRepository(
        impl: ChatHistoryRepositoryImpl
    ): ChatHistoryRepository

    @Binds
    @Singleton
    abstract fun bindReminderRepository(
        impl: ReminderRepositoryImpl
    ): ReminderRepository

    @Binds
    @Singleton
    abstract fun bindAssistantDataRepository(
        impl: AssistantDataRepositoryImpl
    ): AssistantDataRepository
}
