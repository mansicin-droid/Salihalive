package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LumenBlue
import com.example.ui.theme.LumenPink
import com.example.ui.theme.LumenViolet

/**
 * Lumen'in Gemini esintili mavi-mor-pembe dört köşeli yıldız (spark) amblemi.
 * [isAnimating] true olduğunda akış/düşünme durumunu gösteren yumuşak dönme ve parlama efekti çalışır.
 */
@Composable
fun LumenBrandEmblem(
    size: Dp = 28.dp,
    isAnimating: Boolean = false,
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "emblem_transition")
    val rotation by if (isAnimating) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "emblem_rotation"
        )
    } else {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(tween(1000)),
            label = "emblem_static"
        )
    }

    val pulse by if (isAnimating) {
        infiniteTransition.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900),
                repeatMode = RepeatMode.Reverse
            ),
            label = "emblem_pulse"
        )
    } else {
        infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1000)),
            label = "emblem_static_pulse"
        )
    }

    val a11yModifier = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .size(size)
            .then(a11yModifier)
    ) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = (minOf(w, h) / 2f) * pulse
        val inner = r * 0.24f

        val gradient = Brush.linearGradient(
            colors = listOf(LumenBlue, LumenViolet, LumenPink),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )

        val starPath = Path().apply {
            moveTo(cx, cy - r)
            quadraticTo(cx + inner * 0.65f, cy - inner * 0.65f, cx + r, cy)
            quadraticTo(cx + inner * 0.65f, cy + inner * 0.65f, cx, cy + r)
            quadraticTo(cx - inner * 0.65f, cy + inner * 0.65f, cx - r, cy)
            quadraticTo(cx - inner * 0.65f, cy - inner * 0.65f, cx, cy - r)
            close()
        }

        rotate(degrees = rotation, pivot = Offset(cx, cy)) {
            drawPath(path = starPath, brush = gradient)
        }
    }
}
