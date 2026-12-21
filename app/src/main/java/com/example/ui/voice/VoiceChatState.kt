package com.example.ui.voice

/**
 * Gemini Live gerçek zamanlı WebSocket sesli sohbet oturumunun anlık fazları.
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
