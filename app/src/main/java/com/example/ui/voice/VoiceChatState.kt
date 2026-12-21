package com.example.ui.voice

/**
 * Gemini Live tarzı animasyonlu sesli sohbetin anlık fazları.
 */
enum class VoicePhase {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    MUTED,
    PERMISSION_DENIED,
    UNAVAILABLE
}

/**
 * Kısa bekleme anlarında doğal insan konuşması hissi veren Türkçe geçiş ifadeleri.
 */
val naturalThinkingFillers: List<String> = listOf(
    "Hmm, bir saniye düşünüyorum…",
    "Güzel soru, hemen bakıyorum…",
    "Aslında şöyle, bir saniye…",
    "Tamam, kafamda toparlıyorum…",
    "Bak şimdi, hemen söyleyeyim…"
)

/**
 * Streaming sırasında gelen metinden sesli okunmaya hazır tamamlanmış cümleleri ayırır.
 * İlk parça ve sonraki cümleler arasında bir imleç döndürerek gecikmesiz (QUEUE_ADD)
 * cümle cümle konuşma akışı sağlar.
 */
fun extractReadySpeechSentences(
    rawText: String,
    alreadyConsumed: Int,
    flushRemainder: Boolean,
    codePlaceholder: String
): Pair<List<String>, Int> {
    if (alreadyConsumed >= rawText.length) return emptyList<String>() to alreadyConsumed

    val pending = rawText.substring(alreadyConsumed)
    val sentences = mutableListOf<String>()
    var consumedOffset = 0

    // Cümle sonu: ., !, ?, …, veya paragraf sonu (minimum 20 karakterlik doğal öbekler)
    val boundaryRegex = Regex("(?<=[.!?…])\\s+|\\n{2,}")
    val matches = boundaryRegex.findAll(pending)

    for (match in matches) {
        val segmentEnd = match.range.last + 1
        val rawSegment = pending.substring(consumedOffset, segmentEnd)
        if (rawSegment.trim().length >= 20 || rawSegment.contains("\n\n")) {
            val cleaned = stripMarkdownForSpeech(rawSegment, codePlaceholder)
            if (cleaned.isNotBlank()) {
                sentences.add(cleaned)
            }
            consumedOffset = segmentEnd
        }
    }

    if (flushRemainder && consumedOffset < pending.length) {
        val tail = pending.substring(consumedOffset)
        val cleanedTail = stripMarkdownForSpeech(tail, codePlaceholder)
        if (cleanedTail.isNotBlank()) {
            sentences.add(cleanedTail)
        }
        consumedOffset = pending.length
    }

    return sentences to (alreadyConsumed + consumedOffset)
}

/**
 * Markdown işaretlerini ve kod bloklarını sesli okumaya uygun doğal günlük metne dönüştürür.
 */
fun stripMarkdownForSpeech(markdown: String, codePlaceholder: String): String {
    var result = markdown
    // Kod bloklarını kısa bir bilgi cümlesiyle değiştir
    result = Regex("```[\\s\\S]*?```").replace(result, " $codePlaceholder ")
    // Henüz kapanmamış kod bloğu akış halindeyse kes
    if (result.contains("```")) {
        result = result.substringBefore("```") + " $codePlaceholder "
    }
    // Markdown bağlantıları: [etiket](url) -> etiket
    result = Regex("\\[([^]]+)]\\([^)]+\\)").replace(result, "$1")
    // Ham URL'leri sadeleştir
    result = Regex("https?://\\S+").replace(result, "bağlantı")
    // Tablo ayırıcı ve dikey çizgileri temizle
    result = Regex("\\|?\\s*---[\\s\\-|]*").replace(result, " ")
    result = result.replace("|", ", ")
    // Uzun tire ve madde işaretlerini doğal nefese çevir
    result = result.replace(Regex("[—–]"), ", ")
    result = result.replace(Regex("(?m)^\\s*[-*•]\\s+"), "")
    // Başlık, kalın, italik, satır içi kod ve alıntı karakterlerini temizle
    result = result.replace(Regex("[#*`>]"), "")
    // Fazla boşluk ve tekrarlı noktalama sadeleştirmesi
    result = result.replace(Regex(",\\s*,"), ",")
    result = result.replace(Regex("\\s+"), " ").trim()
    return result
}
