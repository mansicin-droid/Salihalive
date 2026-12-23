package com.example.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Alışveriş, yapılacak, hızlı not, semptom, bebek bakım, kargo, garanti, park yeri ve bilgi kartı tablosu.
 */
@Entity(tableName = "assistant_notes")
data class AssistantNoteEntity(
    @PrimaryKey val id: String,
    val category: String,
    val title: String,
    val detail: String,
    val imageUri: String?,
    val isDone: Boolean,
    val createdAtMillis: Long
)

/**
 * Tansiyon, şeker, nabız, su, kalori, uyku ve harcama kayıt tablosu.
 */
@Entity(tableName = "health_logs")
data class HealthLogEntity(
    @PrimaryKey val id: String,
    val metricType: String,
    val primaryValue: Double,
    val secondaryValue: Double?,
    val note: String,
    val createdAtMillis: Long
)
