package com.example.ui.voice

/**
 * Gerçek zamanlı Gemini Live (Kore kadın sesi) sesli sohbetinin anlık fazları.
 */
enum class VoicePhase {
    IDLE,
    CONNECTING,
    LISTENING,
    SPEAKING,
    MUTED,
    PERMISSION_DENIED,
    ERROR
}
