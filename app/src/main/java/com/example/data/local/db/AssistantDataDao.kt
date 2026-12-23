package com.example.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Kişisel asistan notları, listeler ve sağlık/harcama kayıtları için Room DAO.
 */
@Dao
interface AssistantDataDao {
    @Query("SELECT * FROM assistant_notes ORDER BY isDone ASC, createdAtMillis DESC")
    fun observeAllNotes(): Flow<List<AssistantNoteEntity>>

    @Query("SELECT * FROM assistant_notes WHERE category = :category ORDER BY isDone ASC, createdAtMillis DESC")
    suspend fun getNotesByCategory(category: String): List<AssistantNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(entity: AssistantNoteEntity)

    @Query("UPDATE assistant_notes SET isDone = :done WHERE id = :id")
    suspend fun setNoteDone(id: String, done: Boolean)

    @Query("DELETE FROM assistant_notes WHERE id = :id")
    suspend fun deleteNoteById(id: String)

    @Query("SELECT * FROM health_logs ORDER BY createdAtMillis DESC LIMIT 200")
    fun observeRecentHealthLogs(): Flow<List<HealthLogEntity>>

    @Query("SELECT * FROM health_logs WHERE createdAtMillis >= :sinceMillis ORDER BY createdAtMillis DESC")
    suspend fun getHealthLogsSince(sinceMillis: Long): List<HealthLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHealthLog(entity: HealthLogEntity)

    @Query("DELETE FROM health_logs WHERE id = :id")
    suspend fun deleteHealthLogById(id: String)
}
