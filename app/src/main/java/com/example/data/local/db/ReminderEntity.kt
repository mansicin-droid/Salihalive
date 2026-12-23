package com.example.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Yerel Room hatırlatma ve randevu tablosu.
 */
@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey val id: String,
    val type: String,
    val title: String,
    val notes: String,
    val department: String,
    val hospital: String,
    val nextTriggerAtMillis: Long,
    val intervalMinutes: Int,
    val isActive: Boolean,
    val createdAtMillis: Long,
    val remainingStock: Int? = null,
    val dosePerTake: Int = 1,
    val refillThreshold: Int = 3
)
