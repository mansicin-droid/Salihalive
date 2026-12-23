package com.example.core.navigation

import kotlinx.serialization.Serializable

/**
 * Navigation Compose için tip güvenli (type-safe) ekran rotaları.
 */
sealed interface NavRoute {
    @Serializable
    data object Splash : NavRoute

    @Serializable
    data object CharacterPicker : NavRoute

    @Serializable
    data class Chat(
        val conversationId: String? = null,
        val autoOpenVoice: Boolean = true,
        val characterId: String? = null
    ) : NavRoute

    @Serializable
    data object Settings : NavRoute
}
