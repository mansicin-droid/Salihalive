package com.example.domain.repository

import com.example.domain.model.AssistantNoteCategory
import com.example.domain.model.AssistantNoteItem
import com.example.domain.model.HealthLogEntry
import kotlinx.coroutines.flow.Flow

/**
 * Listeler, notlar, semptomlar, garanti fişleri ve sağlık/harcama günlükleri için repository arayüzü.
 */
interface AssistantDataRepository {
    fun observeNotes(): Flow<List<AssistantNoteItem>>
    suspend fun getNotesByCategory(category: AssistantNoteCategory): List<AssistantNoteItem>
    suspend fun saveNote(item: AssistantNoteItem)
    suspend fun setNoteDone(id: String, done: Boolean)
    suspend fun deleteNote(id: String)

    fun observeHealthLogs(): Flow<List<HealthLogEntry>>
    suspend fun getHealthLogsSince(sinceMillis: Long): List<HealthLogEntry>
    suspend fun saveHealthLog(entry: HealthLogEntry)
    suspend fun deleteHealthLog(id: String)
}
