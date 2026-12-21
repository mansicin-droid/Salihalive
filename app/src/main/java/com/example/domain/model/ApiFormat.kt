package com.example.domain.model

/**
 * Desteklenen yapay zeka sunucu API formatları.
 */
enum class ApiFormat(val defaultEndpointPath: String) {
    OPENAI_COMPATIBLE("/v1/chat/completions"),
    OLLAMA("/api/chat"),
    CUSTOM("")
}

/**
 * Sunucu kimlik doğrulama yöntemi.
 */
enum class AuthType {
    BEARER_TOKEN,
    API_KEY_HEADER,
    NONE
}

/**
 * Uygulama tema tercihi.
 */
enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM
}
