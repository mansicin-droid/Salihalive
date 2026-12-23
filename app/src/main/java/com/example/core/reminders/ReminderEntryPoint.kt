package com.example.core.reminders

import com.example.core.assistant.SalihaDeviceStatusMonitor
import com.example.data.local.preferences.SettingsDataStore
import com.example.domain.repository.ReminderRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * BroadcastReceiver bileşenlerinin Hilt üzerinden repository ve ayarlara erişmesi için EntryPoint.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ReminderEntryPoint {
    fun reminderRepository(): ReminderRepository
    fun settingsDataStore(): SettingsDataStore
    fun deviceStatusMonitor(): SalihaDeviceStatusMonitor
}
