package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Material 3 bileşenleri için merkezi köşe yuvarlatma ölçeği.
 */
val LumenShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/**
 * Sohbet arayüzüne özel köşe şekilleri.
 */
object ChatShapes {
    val UserBubble = RoundedCornerShape(
        topStart = 22.dp,
        topEnd = 6.dp,
        bottomStart = 22.dp,
        bottomEnd = 22.dp
    )
    val Composer = RoundedCornerShape(28.dp)
    val CodeBlock = RoundedCornerShape(16.dp)
    val SuggestionCard = RoundedCornerShape(20.dp)
    val DrawerItem = RoundedCornerShape(14.dp)
    val Pill = RoundedCornerShape(999.dp)
}
