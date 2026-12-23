package com.example.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Hatırlatma ve randevu kayıtları için Room DAO arayüzü.
 */
@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY isActive DESC, nextTriggerAtMillis ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE isActive = 1 ORDER BY nextTriggerAtMillis ASC")
    suspend fun getActiveReminders(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ReminderEntity)

    @Query("UPDATE reminders SET isActive = :active WHERE id = :id")
    suspend fun setActive(id: String, active: Boolean)

    @Query("UPDATE reminders SET nextTriggerAtMillis = :nextTriggerAtMillis, isActive = :active WHERE id = :id")
    suspend fun updateNextTrigger(id: String, nextTriggerAtMillis: Long, active: Boolean)

    @Query("UPDATE reminders SET remainingStock = :remainingStock WHERE id = :id")
    suspend fun updateRemainingStock(id: String, remainingStock: Int?)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteById(id: String)
}
