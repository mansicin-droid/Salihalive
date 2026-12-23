package com.example.data.repository

import com.example.data.local.db.AssistantDataDao
import com.example.data.local.db.AssistantNoteEntity
import com.example.data.local.db.HealthLogEntity
import com.example.domain.model.AssistantNoteCategory
import com.example.domain.model.AssistantNoteItem
import com.example.domain.model.HealthLogEntry
import com.example.domain.model.HealthMetricType
import com.example.domain.repository.AssistantDataRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Room tabanlı AssistantDataRepository uygulaması.
 */
@Singleton
class AssistantDataRepositoryImpl @Inject constructor(
    private val dao: AssistantDataDao
) : AssistantDataRepository {

    override fun observeNotes(): Flow<List<AssistantNoteItem>> =
        dao.observeAllNotes().map { list -> list.map { it.toDomain() } }

    override suspend fun getNotesByCategory(category: AssistantNoteCategory): List<AssistantNoteItem> =
        dao.getNotesByCategory(category.name).map { it.toDomain() }

    override suspend fun saveNote(item: AssistantNoteItem) {
        dao.upsertNote(item.toEntity())
    }

    override suspend fun setNoteDone(id: String, done: Boolean) {
        dao.setNoteDone(id, done)
    }

    override suspend fun deleteNote(id: String) {
        dao.deleteNoteById(id)
    }

    override fun observeHealthLogs(): Flow<List<HealthLogEntry>> =
        dao.observeRecentHealthLogs().map { list -> list.map { it.toDomain() } }

    override suspend fun getHealthLogsSince(sinceMillis: Long): List<HealthLogEntry> =
        dao.getHealthLogsSince(sinceMillis).map { it.toDomain() }

    override suspend fun saveHealthLog(entry: HealthLogEntry) {
        dao.upsertHealthLog(entry.toEntity())
    }

    override suspend fun deleteHealthLog(id: String) {
        dao.deleteHealthLogById(id)
    }

    private fun AssistantNoteEntity.toDomain() = AssistantNoteItem(
        id = id,
        category = runCatching { AssistantNoteCategory.valueOf(category) }.getOrDefault(AssistantNoteCategory.QUICK_NOTE),
        title = title,
        detail = detail,
        imageUri = imageUri,
        isDone = isDone,
        createdAtMillis = createdAtMillis
    )

    private fun AssistantNoteItem.toEntity() = AssistantNoteEntity(
        id = id,
        category = category.name,
        title = title,
        detail = detail,
        imageUri = imageUri,
        isDone = isDone,
        createdAtMillis = createdAtMillis
    )

    private fun HealthLogEntity.toDomain() = HealthLogEntry(
        id = id,
        metricType = runCatching { HealthMetricType.valueOf(metricType) }.getOrDefault(HealthMetricType.WATER_ML),
        primaryValue = primaryValue,
        secondaryValue = secondaryValue,
        note = note,
        createdAtMillis = createdAtMillis
    )

    private fun HealthLogEntry.toEntity() = HealthLogEntity(
        id = id,
        metricType = metricType.name,
        primaryValue = primaryValue,
        secondaryValue = secondaryValue,
        note = note,
        createdAtMillis = createdAtMillis
    )
}
