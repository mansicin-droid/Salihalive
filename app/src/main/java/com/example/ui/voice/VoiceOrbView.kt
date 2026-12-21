package com.example.ui.voice

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LumenBlue
import com.example.ui.theme.LumenCyan
import com.example.ui.theme.LumenPink
import com.example.ui.theme.LumenViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Gemini Live esintili, ses genliğine (audioLevel) ve aktif faza tepki veren
 * çok katmanlı sıvı ışık küresi animasyonu.
 */
@Composable
fun VoiceOrbView(
    phase: VoicePhase,
    audioLevel: Float,
    modifier: Modifier = Modifier,
    orbSize: Dp = 250.dp
) {
    val smoothedLevel by animateFloatAsState(
        targetValue = when (phase) {
            VoicePhase.LISTENING -> audioLevel.coerceIn(0.08f, 1f)
            VoicePhase.SPEAKING -> 0.55f
            VoicePhase.THINKING -> 0.35f
            else -> 0.05f
        },
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 240f),
        label = "orb_audio_level"
    )

    val infinite = rememberInfiniteTransition(label = "orb_infinite")
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (phase) {
                    VoicePhase.THINKING -> 1600
                    VoicePhase.SPEAKING -> 1900
                    else -> 2800
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_wave_phase"
    )

    val breath by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_breath"
    )

    val ringExpand by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_ring"
    )

    val isMutedOrIdle = phase == VoicePhase.MUTED || phase == VoicePhase.IDLE ||
        phase == VoicePhase.PERMISSION_DENIED || phase == VoicePhase.UNAVAILABLE

    val palette = when (phase) {
        VoicePhase.SPEAKING -> listOf(LumenPink, LumenViolet, LumenBlue)
        VoicePhase.THINKING -> listOf(LumenCyan, LumenViolet, LumenPink)
        VoicePhase.LISTENING -> listOf(LumenBlue, LumenCyan, LumenViolet)
        else -> listOf(Color(0xFF475569), Color(0xFF64748B), Color(0xFF334155))
    }

    Canvas(modifier = modifier.size(orbSize)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseRadius = minOf(size.width, size.height) * 0.28f
        val dynamicBoost = if (isMutedOrIdle) 0f else smoothedLevel * baseRadius * 0.28f

        // Dışa doğru genişleyen yankı halkaları (dinlerken veya konuşurken)
        if (!isMutedOrIdle) {
            repeat(2) { ringIndex ->
                val progress = (ringExpand + ringIndex * 0.5f) % 1f
                val ringRadius = baseRadius * (1.15f + progress * 0.72f) + dynamicBoost * 0.5f
                val alpha = (1f - progress) * (0.28f + smoothedLevel * 0.2f)
                drawCircle(
                    color = palette[ringIndex % palette.size].copy(alpha = alpha),
                    radius = ringRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
        }

        // Geniş yumuşak arka plan parlaması
        val glowRadius = baseRadius * (1.75f + smoothedLevel * 0.45f) * breath
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette[1].copy(alpha = if (isMutedOrIdle) 0.12f else 0.34f),
                    palette[0].copy(alpha = if (isMutedOrIdle) 0.05f else 0.14f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = glowRadius
            ),
            radius = glowRadius,
            center = Offset(cx, cy)
        )

        // Dönen sıvı ışık konturu (organic blob path)
        val blobPath = Path()
        val steps = 96
        val lobeAmp = if (isMutedOrIdle) 0.015f else (0.045f + smoothedLevel * 0.11f)
        for (i in 0..steps) {
            val angle = (i.toFloat() / steps) * (2f * PI.toFloat())
            val wave1 = sin(angle * 3f + wavePhase)
            val wave2 = cos(angle * 5f - wavePhase * 1.4f)
            val wave3 = if (phase == VoicePhase.SPEAKING) sin(angle * 4f + wavePhase * 2f) else 0f
            val r = (baseRadius * breath + dynamicBoost) *
                (1f + (wave1 * 0.5f + wave2 * 0.35f + wave3 * 0.25f) * lobeAmp)

            val x = cx + cos(angle) * r
            val y = cy + sin(angle) * r
            if (i == 0) blobPath.moveTo(x, y) else blobPath.lineTo(x, y)
        }
        blobPath.close()

        val orbShiftX = cos(wavePhase) * baseRadius * 0.45f
        val orbShiftY = sin(wavePhase) * baseRadius * 0.45f
        drawPath(
            path = blobPath,
            brush = Brush.linearGradient(
                colors = palette,
                start = Offset(cx - baseRadius + orbShiftX, cy - baseRadius + orbShiftY),
                end = Offset(cx + baseRadius - orbShiftX, cy + baseRadius - orbShiftY)
            )
        )

        // İç parlak çekirdek vurgusu
        val coreRadius = (baseRadius * 0.68f + dynamicBoost * 0.45f) * breath
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isMutedOrIdle) 0.18f else 0.46f),
                    palette[2].copy(alpha = if (isMutedOrIdle) 0.1f else 0.25f),
                    Color.Transparent
                ),
                center = Offset(cx - coreRadius * 0.22f, cy - coreRadius * 0.22f),
                radius = coreRadius * 1.3f
            ),
            radius = coreRadius,
            center = Offset(cx, cy)
        )
    }
}
