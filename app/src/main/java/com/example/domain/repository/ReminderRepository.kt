package com.example.domain.repository

import com.example.domain.model.ReminderItem
import kotlinx.coroutines.flow.Flow

/**
 * İlaç, randevu ve genel hatırlatmaları yöneten repository arayüzü.
 */
interface ReminderRepository {
    fun observeReminders(): Flow<List<ReminderItem>>
    suspend fun getActiveReminders(): List<ReminderItem>
    suspend fun getById(id: String): ReminderItem?
    suspend fun saveReminder(item: ReminderItem)
    suspend fun setActive(id: String, active: Boolean)
    suspend fun updateNextTrigger(id: String, nextTriggerAtMillis: Long, active: Boolean)
    suspend fun updateRemainingStock(id: String, remainingStock: Int?)
    suspend fun deleteReminder(id: String)
}
