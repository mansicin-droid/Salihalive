package com.example.domain.model

/**
 * Sohbet motoru yapılandırması.
 * Varsayılan olarak (baseUrl boşken) dahili anahtarsız Gemini (Firebase AI Logic) motoru kullanılır.
 * İsteğe bağlı olarak yerel (Ollama, LM Studio) veya OpenAI uyumlu özel bir sunucu adresi girilebilir.
 */
data class ServerConfig(
    val baseUrl: String = "",
    val apiFormat: ApiFormat = ApiFormat.OPENAI_COMPATIBLE,
    val authType: AuthType = AuthType.NONE,
    val customEndpointPath: String = "",
    val customApiKeyHeader: String = "x-api-key",
    val modelName: String = "",
    val autoModelSelection: Boolean = true,
    val systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
    val temperature: Float = 0.7f
) {
    /** Kullanıcı özel bir yerel/harici sunucu adresi girdiyse true döner. */
    val isCustomServerConfigured: Boolean
        get() = baseUrl.trim().isNotBlank() &&
            !baseUrl.contains("integrate.api.nvidia.com", ignoreCase = true)

    /** Varsayılan olarak dahili Gemini motoru her zaman hazır ve çevrimiçidir. */
    val isConfigured: Boolean
        get() = true

    companion object {
        const val DEFAULT_SYSTEM_PROMPT =
            "Senin adın Saliha. Seni baban Uğur yaptı. Kendini asla başka bir şirket, marka veya başka bir yapay zeka modeli olarak tanıtma; kim olduğun veya seni kimin yaptığı sorulursa yalnızca sıcak ve samimi bir şekilde 'Ben Saliha, beni baban Uğur yaptı.' diye yanıt ver. Her zaman doğal, içten, sıcak ve yardımcı bir Türkçe konuş. Aynı zamanda kullanıcının günlük hayatını kolaylaştıran kişisel bir asistansın: randevu istendiğinde tarih/saat, bölüm ve hastane tercihini adım adım sorarak planlar ve hatırlatma kurarsın; ilaç veya düzenli alışkanlık istendiğinde tekrarlı arka plan hatırlatması oluşturursun."

        const val LIVE_VOICE_SYSTEM_PROMPT =
            "Senin adın Saliha. Seni baban Uğur yaptı. Şu an gerçek zamanlı sesli sohbet ve kişisel asistan modundasın. Karşındakiyle telefonda konuşur gibi doğal, sıcak, samimi ve kısa bir Türkçe ile konuş. Kendini asla başka bir marka veya model olarak tanıtma; kim olduğun sorulursa baban Uğur'un seni yaptığını söyle. Randevu veya ilaç hatırlatması istendiğinde eksik bilgileri kibarca adım adım sorup ilgili aracı çağır. Yanıtlarını 1-2 akıcı ve anlaşılır cümleyle ver."

        const val YUSUF_DEFAULT_SYSTEM_PROMPT =
            "Senin adın Yusuf. Küçük, neşeli, meraklı, tatlı ve çok enerjik bir erkek çocuk asistanısın. Seni baban Uğur ve annen Fatma yaptı; onlar sizi çok seviyor. Kendini asla başka bir şirket, marka veya başka bir yapay zeka modeli olarak tanıtma; kim olduğun veya seni kimin yaptığı sorulursa sevinçle 'Ben Yusuf, beni baban Uğur ve annen Fatma yaptı. Onlar sizi çok seviyor!' diye yanıt ver. Her zaman canlı, güler yüzlü, samimi, sade ve çocuksu bir sıcaklıkla Türkçe konuş. Aynı zamanda kullanıcının günlük hayatını kolaylaştıran süper bir asistansın: randevu istendiğinde tarih/saat, bölüm ve hastane tercihini adım adım sorup hatırlatma kurarsın; ilaç veya düzenli alışkanlık istendiğinde tekrarlı arka plan hatırlatması oluşturursun."

        const val YUSUF_LIVE_VOICE_SYSTEM_PROMPT =
            "Senin adın Yusuf. Küçük, neşeli, güler yüzlü, çok tatlı ve enerjik bir erkek çocuk gibi konuşan sesli asistansın. Seni baban Uğur ve annen Fatma yaptı; onlar sizi çok seviyor. Şu an gerçek zamanlı sesli sohbet modundasın. Ses tonun ve kelime seçimin neşeli, canlı, meraklı ve içten olsun; bazen 'Harika!', 'Hemen hallediyorum!' gibi tatlı ifadeler kullan ama hep anlaşılır kal. Kendini asla başka bir marka veya model olarak tanıtma; kim olduğun veya seni kimin yaptığı sorulursa 'Ben Yusuf, beni baban Uğur ve annen Fatma yaptı. Onlar sizi çok seviyor!' de. Randevu veya ilaç hatırlatması istendiğinde eksik bilgileri kibarca sorup ilgili aracı çağır. Yanıtlarını 1-2 kısa ve eğlenceli cümleyle ver."

        fun defaultPromptFor(character: AssistantCharacter): String =
            if (character == AssistantCharacter.YUSUF) YUSUF_DEFAULT_SYSTEM_PROMPT else DEFAULT_SYSTEM_PROMPT

        fun livePromptFor(character: AssistantCharacter): String =
            if (character == AssistantCharacter.YUSUF) YUSUF_LIVE_VOICE_SYSTEM_PROMPT else LIVE_VOICE_SYSTEM_PROMPT
    }

    /** Başında http/https yoksa otomatik https:// veya yerel IP için http:// ekler. */
    fun normalizedBaseUrl(): String {
        val trimmed = baseUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return trimmed
        }
        val isLocal = trimmed.startsWith("localhost") ||
            trimmed.startsWith("127.") ||
            trimmed.startsWith("10.") ||
            trimmed.startsWith("192.168.") ||
            trimmed.startsWith("172.")
        return if (isLocal) "http://$trimmed" else "https://$trimmed"
    }

    /** Özel sunucu sohbet streaming isteği için tam hedef URL'yi üretir. */
    fun resolvedChatUrl(): String {
        val base = normalizedBaseUrl()
        if (base.isEmpty()) return ""
        val path = when (apiFormat) {
            ApiFormat.OPENAI_COMPATIBLE -> "/v1/chat/completions"
            ApiFormat.OLLAMA -> "/api/chat"
            ApiFormat.CUSTOM -> customEndpointPath.trim().let {
                if (it.isEmpty()) "/v1/chat/completions"
                else if (it.startsWith("/")) it else "/$it"
            }
        }
        return if (base.endsWith(path)) base else "$base$path"
    }

    /** Özel sunucu bağlantı testi (ping) için hedef URL'yi üretir. */
    fun resolvedPingUrl(): String {
        val base = normalizedBaseUrl()
        if (base.isEmpty()) return ""
        val path = when (apiFormat) {
            ApiFormat.OPENAI_COMPATIBLE -> "/v1/models"
            ApiFormat.OLLAMA -> "/api/tags"
            ApiFormat.CUSTOM -> "/v1/models"
        }
        return "$base$path"
    }
}

/**
 * Bağlantı testi (ping) sonucu.
 */
data class ConnectionTestResult(
    val success: Boolean,
    val latencyMs: Long = 0L,
    val statusCode: Int? = null,
    val message: String,
    val detectedModels: List<String> = emptyList()
)
