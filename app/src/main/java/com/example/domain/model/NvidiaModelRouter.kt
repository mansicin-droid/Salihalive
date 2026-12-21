package com.example.domain.model

import androidx.annotation.StringRes
import com.example.R

/**
 * Konuşma bağlamına göre ücretsiz NVIDIA NIM modellerinden en uygununu seçen kategori sınıfları.
 */
enum class ModelCategory(@StringRes val labelRes: Int) {
    FAST(R.string.model_cat_fast),
    REASONING(R.string.model_cat_reasoning),
    CODING(R.string.model_cat_coding),
    VISION(R.string.model_cat_vision),
    TRANSLATE(R.string.model_cat_translate),
    WRITING(R.string.model_cat_writing)
}

/**
 * Akıllı model yönlendiricisinin seçtiği ücretsiz NVIDIA NIM modeli.
 */
data class ModelSelection(
    val modelId: String,
    val shortName: String,
    val category: ModelCategory
)

/**
 * Kullanıcının mesajına, ekli görsele, sesli moda ve sohbet geçmişine göre
 * doğrulanmış ücretsiz build.nvidia.com modellerinden en uygununu seçer.
 */
object NvidiaModelRouter {

    const val MODEL_FAST = "nvidia/nemotron-3.5-lightning-30b-a3b"
    const val MODEL_REASONING = "nvidia/nemotron-3-ultra-550b-a55b"
    const val MODEL_CODING = "moonshotai/kimi-k3.1-pro"
    const val MODEL_CODING_FAST = "minimaxai/minimax-m3.1-flash"
    const val MODEL_VISION = "nvidia/nemotron-3.5-super-vl-120b-a12b"
    const val MODEL_TRANSLATE = "nvidia/riva-translate-4b-instruct-v2"
    const val MODEL_WRITING = "z-ai/glm-5-3-flash"

    val freeModels: List<ModelSelection> = listOf(
        ModelSelection(MODEL_FAST, "nemotron-3.5-lightning", ModelCategory.FAST),
        ModelSelection(MODEL_CODING, "kimi-k3.1-pro", ModelCategory.CODING),
        ModelSelection(MODEL_CODING_FAST, "minimax-m3.1-flash", ModelCategory.CODING),
        ModelSelection(MODEL_REASONING, "nemotron-3-ultra", ModelCategory.REASONING),
        ModelSelection(MODEL_VISION, "nemotron-3.5-super-vl", ModelCategory.VISION),
        ModelSelection(MODEL_TRANSLATE, "riva-translate-4b", ModelCategory.TRANSLATE),
        ModelSelection(MODEL_WRITING, "glm-5-3-flash", ModelCategory.WRITING)
    )

    private val translateKeywords = listOf(
        "çevir", "cevir", "tercüme", "tercume", "translate", "translation",
        "ingilizceye", "türkçeye", "turkceye", "almancaya", "fransızcaya",
        "ispanyolcaya", "rusçaya", "arapçaya", "japoncaya", "koreceye",
        "in english", "in turkish", "to english", "to turkish"
    )

    private val codingKeywords = listOf(
        "```", "kod", "code", "kotlin", "python", "java", "javascript", "typescript",
        "compose", "android", "gradle", "hilt", "room", "viewmodel", "coroutine",
        "retrofit", "okhttp", "sql", "query", "regex", "json", "html", "css",
        "bug", "hata", "exception", "crash", "stacktrace", "debug", "refactor",
        "algoritma", "algorithm", "fonksiyon", "function", "class ", "fun ", "def ",
        "api", "endpoint", "git", "bash", "linux", "docker", "siber", "güvenlik",
        "cyber", "security", "3d", "blender", "shader"
    )

    private val complexCodingKeywords = listOf(
        "refactor", "mimari", "architecture", "uygulama", "proje", "sistem",
        "agent", "3d", "finans", "finance", "algoritma", "optimize", "tam kod",
        "baştan", "karmaşık", "debug", "stacktrace", "viewmodel"
    )

    private val reasoningKeywords = listOf(
        "mimari", "architecture", "plan", "strateji", "strategy", "analiz", "analyze",
        "karşılaştır", "karsilastir", "compare", "tablo", "table", "farkları", "farklari",
        "matematik", "math", "denklem", "kanıt", "proof", "adım adım", "step by step",
        "neden", "mantık", "logic", "hesapla", "detaylı", "derinlemesine", "roadmap",
        "tasarla", "design"
    )

    private val writingKeywords = listOf(
        "e-posta", "eposta", "email", "mail", "makale", "article", "özetle", "ozetle",
        "özet", "summary", "yazı", "hikaye", "story", "duyuru", "announcement",
        "blog", "dilekçe", "rapor", "report", "sunum", "metin yaz", "taslak", "draft",
        "yeniden yaz", "rewrite", "düzelt"
    )

    fun selectModel(
        prompt: String,
        hasImage: Boolean = false,
        isVoiceMode: Boolean = false,
        history: List<ChatMessage> = emptyList()
    ): ModelSelection {
        val text = prompt.lowercase().trim()

        // 1. Görsel ekli mesajlarda çok modlu model
        if (hasImage) {
            return ModelSelection(MODEL_VISION, "nemotron-3.5-super-vl", ModelCategory.VISION)
        }

        // 2. Açık çeviri istekleri
        if (translateKeywords.any { text.contains(it) }) {
            return ModelSelection(MODEL_TRANSLATE, "riva-translate-4b", ModelCategory.TRANSLATE)
        }

        // 3. Sesli modda düşük gecikme için hızlı model (çeviri hariç)
        if (isVoiceMode && text.length < 240) {
            return ModelSelection(MODEL_FAST, "nemotron-3.5-lightning", ModelCategory.FAST)
        }

        // 4. Kodlama / teknik içerik (son mesajlarda kod bloğu varsa bağlamı koru)
        val recentHasCode = history.takeLast(3).any {
            it.content.contains("```") || codingKeywords.any { kw ->
                kw.length > 4 && it.content.lowercase().contains(kw)
            }
        }
        val promptHasCode = codingKeywords.any { text.contains(it) }
        if (promptHasCode || (recentHasCode && text.length > 25 && !writingKeywords.any { text.contains(it) })) {
            val isComplex = text.length > 140 ||
                complexCodingKeywords.any { text.contains(it) } ||
                history.size >= 8
            return if (isComplex) {
                ModelSelection(MODEL_CODING, "kimi-k3.1-pro", ModelCategory.CODING)
            } else {
                ModelSelection(MODEL_CODING_FAST, "minimax-m3.1-flash", ModelCategory.CODING)
            }
        }

        // 5. Derin düşünme, mimari, karşılaştırma, uzun bağlam
        if (text.length > 220 ||
            history.size >= 10 ||
            reasoningKeywords.any { text.contains(it) }
        ) {
            return ModelSelection(MODEL_REASONING, "nemotron-3-ultra", ModelCategory.REASONING)
        }

        // 6. Yazım, özet, e-posta, çok dilli metin üretimi
        if (writingKeywords.any { text.contains(it) }) {
            return ModelSelection(MODEL_WRITING, "glm-5-3-flash", ModelCategory.WRITING)
        }

        // 7. Günlük hızlı sohbet
        return ModelSelection(MODEL_FAST, "nemotron-3.5-lightning", ModelCategory.FAST)
    }

    fun shortNameFor(modelId: String): String =
        freeModels.firstOrNull { it.modelId == modelId }?.shortName
            ?: modelId.substringAfter("/")
}
