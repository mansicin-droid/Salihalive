package com.example.domain.model

/**
 * Kişisel asistan not, liste ve takip kategorileri.
 */
enum class AssistantNoteCategory(val labelTr: String) {
    SHOPPING("Alışveriş"),
    TODO("Yapılacak"),
    QUICK_NOTE("Hızlı Not"),
    TRAVEL("Seyahat / Valiz"),
    SYMPTOM("Semptom"),
    BABY_CARE("Bebek Bakım"),
    CARGO("Kargo"),
    WARRANTY("Garanti / Fiş"),
    PARKING("Park Yeri"),
    FLASHCARD("Bilgi Kartı")
}

/**
 * Liste, not, semptom, park yeri, kargo, garanti fişi ve bilgi kartı modeli.
 */
data class AssistantNoteItem(
    val id: String,
    val category: AssistantNoteCategory,
    val title: String,
    val detail: String = "",
    val imageUri: String? = null,
    val isDone: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

/**
 * Sağlık ve bütçe günlük kayıt türleri.
 */
enum class HealthMetricType(val labelTr: String, val unit: String) {
    BLOOD_PRESSURE("Tansiyon", "mmHg"),
    BLOOD_SUGAR("Şeker", "mg/dL"),
    HEART_RATE("Nabız", "bpm"),
    WATER_ML("Su", "ml"),
    CALORIES("Kalori", "kcal"),
    EXPENSE_TRY("Harcama", "TL"),
    SLEEP_HOURS("Uyku", "sa")
}

/**
 * Tekil sağlık, su, kalori, uyku veya harcama kaydı.
 */
data class HealthLogEntry(
    val id: String,
    val metricType: HealthMetricType,
    val primaryValue: Double,
    val secondaryValue: Double? = null,
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun formattedValue(): String = when (metricType) {
        HealthMetricType.BLOOD_PRESSURE -> {
            val sys = primaryValue.toInt()
            val dia = secondaryValue?.toInt() ?: 0
            if (dia > 0) "$sys/$dia mmHg" else "$sys mmHg"
        }
        HealthMetricType.WATER_ML,
        HealthMetricType.CALORIES,
        HealthMetricType.HEART_RATE -> "${primaryValue.toInt()} ${metricType.unit}"
        HealthMetricType.BLOOD_SUGAR -> "${primaryValue.toInt()} ${metricType.unit}"
        HealthMetricType.EXPENSE_TRY -> "${String.format("%.0f", primaryValue)} ${metricType.unit}"
        HealthMetricType.SLEEP_HOURS -> "${String.format("%.1f", primaryValue)} ${metricType.unit}"
    }
}

/**
 * Acil durum sağlık kartı profili (DataStore üzerinde çevrimdışı saklanır).
 */
data class EmergencyProfile(
    val fullName: String = "",
    val bloodType: String = "",
    val allergies: String = "",
    val chronicConditions: String = "",
    val regularMedications: String = "",
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = ""
) {
    fun toShareableSummary(): String = buildString {
        appendLine("🆘 ACİL DURUM SAĞLIK KARTI")
        if (fullName.isNotBlank()) appendLine("Ad Soyad: $fullName")
        if (bloodType.isNotBlank()) appendLine("Kan Grubu: $bloodType")
        if (allergies.isNotBlank()) appendLine("Alerjiler: $allergies")
        if (chronicConditions.isNotBlank()) appendLine("Kronik Durumlar: $chronicConditions")
        if (regularMedications.isNotBlank()) appendLine("Düzenli İlaçlar: $regularMedications")
        if (emergencyContactName.isNotBlank() || emergencyContactPhone.isNotBlank()) {
            appendLine("Acil Aranacak: ${listOf(emergencyContactName, emergencyContactPhone).filter { it.isNotBlank() }.joinToString(" - ")}")
        }
    }.trim()
}

/**
 * Saliha Live ve Mini Mod için özel aurora tema paletleri (#49).
 */
enum class SalihaAuraTheme(val labelTr: String) {
    AURORA("Aurora"),
    NIGHT_CALM("Gece Sakin"),
    WINTER("Kış Buz"),
    SUNSET("Gün Batımı"),
    FESTIVE("Bayram Işığı")
}

/**
 * Uygulamanın sesli ve yazılı 3B asistan karakter seçimi.
 */
enum class AssistantCharacter(
    val id: String,
    val displayName: String,
    val liveTitle: String,
    val voiceName: String,
    val subtitleTr: String
) {
    SALIHA(
        id = "saliha",
        displayName = "Saliha",
        liveTitle = "Saliha Live",
        voiceName = "Kore",
        subtitleTr = "Sıcak & akıllı asistan"
    ),
    YUSUF(
        id = "yusuf",
        displayName = "Yusuf",
        liveTitle = "Yusuf Live",
        voiceName = "Puck",
        subtitleTr = "Neşeli erkek çocuk asistan"
    );

    companion object {
        fun fromId(id: String?): AssistantCharacter =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) || it.name.equals(id, ignoreCase = true) }
                ?: SALIHA
    }
}

/**
 * Günlük tercih ve erişilebilirlik ayarları paketi.
 */
data class AssistantPreferences(
    val auraTheme: SalihaAuraTheme = SalihaAuraTheme.AURORA,
    val seniorMode: Boolean = false,
    val readRemindersAloud: Boolean = false,
    val miniSubtitleBubble: Boolean = true,
    val dailyWaterTargetMl: Int = 2000,
    val defaultCity: String = "İstanbul",
    val activeCharacter: AssistantCharacter = AssistantCharacter.SALIHA
)
