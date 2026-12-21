package com.example.core.navigation

import kotlinx.serialization.Serializable

/**
 * Navigation Compose için tip güvenli (type-safe) ekran rotaları.
 */
sealed interface NavRoute {
    @Serializable
    data object Splash : NavRoute

    @Serializable
    data class Chat(val conversationId: String? = null) : NavRoute

    @Serializable
    data object Settings : NavRoute
}
