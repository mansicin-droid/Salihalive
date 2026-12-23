package com.example.data.repository

import com.example.data.local.db.ReminderDao
import com.example.data.local.db.ReminderEntity
import com.example.domain.model.ReminderItem
import com.example.domain.model.ReminderType
import com.example.domain.repository.ReminderRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Room tabanlı ReminderRepository uygulaması.
 */
@Singleton
class ReminderRepositoryImpl @Inject constructor(
    private val reminderDao: ReminderDao
) : ReminderRepository {

    override fun observeReminders(): Flow<List<ReminderItem>> =
        reminderDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getActiveReminders(): List<ReminderItem> =
        reminderDao.getActiveReminders().map { it.toDomain() }

    override suspend fun getById(id: String): ReminderItem? =
        reminderDao.getById(id)?.toDomain()

    override suspend fun saveReminder(item: ReminderItem) {
        reminderDao.upsert(item.toEntity())
    }

    override suspend fun setActive(id: String, active: Boolean) {
        reminderDao.setActive(id, active)
    }

    override suspend fun updateNextTrigger(id: String, nextTriggerAtMillis: Long, active: Boolean) {
        reminderDao.updateNextTrigger(id, nextTriggerAtMillis, active)
    }

    override suspend fun updateRemainingStock(id: String, remainingStock: Int?) {
        reminderDao.updateRemainingStock(id, remainingStock)
    }

    override suspend fun deleteReminder(id: String) {
        reminderDao.deleteById(id)
    }

    private fun ReminderEntity.toDomain(): ReminderItem = ReminderItem(
        id = id,
        type = runCatching { ReminderType.valueOf(type) }.getOrDefault(ReminderType.GENERAL),
        title = title,
        notes = notes,
        department = department,
        hospital = hospital,
        nextTriggerAtMillis = nextTriggerAtMillis,
        intervalMinutes = intervalMinutes,
        isActive = isActive,
        createdAtMillis = createdAtMillis,
        remainingStock = remainingStock,
        dosePerTake = dosePerTake,
        refillThreshold = refillThreshold
    )

    private fun ReminderItem.toEntity(): ReminderEntity = ReminderEntity(
        id = id,
        type = type.name,
        title = title,
        notes = notes,
        department = department,
        hospital = hospital,
        nextTriggerAtMillis = nextTriggerAtMillis,
        intervalMinutes = intervalMinutes,
        isActive = isActive,
        createdAtMillis = createdAtMillis,
        remainingStock = remainingStock,
        dosePerTake = dosePerTake,
        refillThreshold = refillThreshold
    )
}
