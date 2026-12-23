package com.example.domain.model

/**
 * Kişisel asistan hatırlatma türleri.
 */
enum class ReminderType {
    MEDICATION,
    APPOINTMENT,
    GENERAL
}

/**
 * İlaç, randevu ve genel hatırlatma modeli.
 */
data class ReminderItem(
    val id: String,
    val type: ReminderType,
    val title: String,
    val notes: String = "",
    val department: String = "",
    val hospital: String = "",
    val nextTriggerAtMillis: Long,
    val intervalMinutes: Int = 0,
    val isActive: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val remainingStock: Int? = null,
    val dosePerTake: Int = 1,
    val refillThreshold: Int = 3
) {
    val isRepeating: Boolean get() = intervalMinutes > 0
    val isLowStock: Boolean get() = remainingStock != null && remainingStock <= refillThreshold

    fun formattedInterval(): String = when {
        intervalMinutes <= 0 -> "Bir kez"
        intervalMinutes % 1440 == 0 -> {
            val days = intervalMinutes / 1440
            if (days == 1) "Her gün" else "Her $days günde bir"
        }
        intervalMinutes % 60 == 0 -> {
            val hours = intervalMinutes / 60
            "Her $hours saatte bir"
        }
        else -> "Her $intervalMinutes dakikada bir"
    }
}
