package com.example.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private data class SplashStar(
    val xFraction: Float,
    val yFraction: Float,
    val radiusDp: Float,
    val phaseOffset: Float,
    val color: Color
)

/**
 * Uygulama açılışında Saliha ve Yusuf'un 3B avatarlarını tam ekran,
 * aurora ışıkları, genişleyen dalga halkaları ve yıldız parıltılarıyla
 * karşılayan sinematik açılış ekranı.
 */
@Composable
fun SplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val salihaEnter = remember { Animatable(0f) }
    val yusufEnter = remember { Animatable(0f) }
    val glowAlpha = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleShift = remember { Animatable(1f) }
    val exitAlpha = remember { Animatable(1f) }

    val infinite = rememberInfiniteTransition(label = "splash_fx")
    val ringWave by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "splash_rings"
    )
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI.toFloat()),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "splash_drift"
    )
    val breathe by infinite.animateFloat(
        initialValue = 0.975f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "splash_breathe"
    )

    val stars = remember {
        val palette = listOf(
            Color(0xFF7DD3FC),
            Color(0xFFC4B5FD),
            Color(0xFFF9A8D4),
            Color(0xFFFDBA74),
            Color(0xFFE0F2FE)
        )
        List(26) { idx ->
            val a = idx * 2.39996f
            SplashStar(
                xFraction = (0.12f + ((sin(a * 3.1f) * 0.5f + 0.5f) * 0.76f)),
                yFraction = (0.10f + ((cos(a * 1.9f) * 0.5f + 0.5f) * 0.80f)),
                radiusDp = 2.5f + (idx % 4) * 1.6f,
                phaseOffset = idx * 0.75f,
                color = palette[idx % palette.size]
            )
        }
    }

    LaunchedEffect(Unit) {
        launch {
            glowAlpha.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        }
        launch {
            salihaEnter.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.68f,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        launch {
            delay(120L)
            yusufEnter.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.68f,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        delay(420L)
        launch {
            titleAlpha.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
        }
        launch {
            titleShift.animateTo(0f, tween(600, easing = FastOutSlowInEasing))
        }
        delay(1450L)
        exitAlpha.animateTo(0f, tween(280, easing = FastOutSlowInEasing))
        onFinished()
    }

    val density = LocalDensity.current
    val slideOffsetPx = with(density) { 46.dp.toPx() }
    val titleOffsetPx = with(density) { 20.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = exitAlpha.value }
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF060916),
                        Color(0xFF10173A),
                        Color(0xFF171133),
                        Color(0xFF080A18)
                    )
                )
            )
            .testTag("splash_screen_root")
    ) {
        // Tam ekran akan aurora bulutları, genişleyen enerji halkaları ve parıltılı yıldızlar
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h * 0.45f
            val maxDim = minOf(w, h)
            val dx = cos(drift) * w * 0.08f
            val dy = sin(drift) * h * 0.04f
            val gAlpha = glowAlpha.value

            // Sol (Saliha) mavi-mor-pembe aurora ışıması
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF38BDF8).copy(alpha = 0.28f * gAlpha),
                        Color(0xFF818CF8).copy(alpha = 0.22f * gAlpha),
                        Color(0xFFF472B6).copy(alpha = 0.14f * gAlpha),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.26f + dx, cy + dy),
                    radius = maxDim * 0.85f
                ),
                radius = maxDim * 0.85f,
                center = Offset(w * 0.26f + dx, cy + dy)
            )

            // Sağ (Yusuf) turkuaz-turuncu aurora ışıması
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF22D3EE).copy(alpha = 0.28f * gAlpha),
                        Color(0xFFFB923C).copy(alpha = 0.20f * gAlpha),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.74f - dx, cy - dy),
                    radius = maxDim * 0.85f
                ),
                radius = maxDim * 0.85f,
                center = Offset(w * 0.74f - dx, cy - dy)
            )

            // Ortadan dışa genişleyen sinematik şok/ışık dalgası halkaları
            repeat(3) { idx ->
                val progress = (ringWave + idx / 3f) % 1f
                val fade = (1f - progress).pow(1.6f) * 0.42f * gAlpha
                val radius = maxDim * (0.18f + progress * 0.72f)
                val ringColor = when (idx) {
                    0 -> Color(0xFF38BDF8)
                    1 -> Color(0xFFF472B6)
                    else -> Color(0xFFFB923C)
                }
                drawCircle(
                    color = ringColor.copy(alpha = fade),
                    radius = radius,
                    center = Offset(cx, cy),
                    style = Stroke(width = (2.6f - progress * 1.4f).dp.toPx())
                )
            }

            // İnce parlayan yıldız/bokeh parçacıkları
            stars.forEach { star ->
                val twinkle = 0.25f + 0.75f * (0.5f + 0.5f * sin(drift * 2.5f + star.phaseOffset))
                val sx = star.xFraction * w
                val sy = star.yFraction * h + sin(drift + star.phaseOffset) * 8.dp.toPx()
                val rad = star.radiusDp.dp.toPx() * (0.7f + twinkle * 0.4f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            star.color.copy(alpha = twinkle * 0.75f * gAlpha),
                            Color.Transparent
                        ),
                        center = Offset(sx, sy),
                        radius = rad * 2.4f
                    ),
                    radius = rad * 2.4f,
                    center = Offset(sx, sy)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Saliha & Yusuf 3B portreleri yan yana efektli açılış
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SplashAvatarOrb(
                    imageRes = R.drawable.saliha_cyber_avatar_1797984350960,
                    contentDesc = stringResource(id = R.string.voice_avatar_content_description),
                    primaryGlow = Color(0xFF38BDF8),
                    secondaryGlow = Color(0xFFF472B6),
                    name = "Saliha",
                    breatheScale = breathe,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            val p = salihaEnter.value.coerceIn(0f, 1.15f)
                            alpha = p.coerceIn(0f, 1f)
                            scaleX = 0.65f + 0.35f * p
                            scaleY = 0.65f + 0.35f * p
                            translationX = -(1f - p.coerceIn(0f, 1f)) * slideOffsetPx
                        }
                )

                SplashAvatarOrb(
                    imageRes = R.drawable.img_yusuf_cyber_idle_1798063531511,
                    contentDesc = stringResource(id = R.string.yusuf_avatar_content_description),
                    primaryGlow = Color(0xFF22D3EE),
                    secondaryGlow = Color(0xFFFB923C),
                    name = "Yusuf",
                    breatheScale = breathe,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            val p = yusufEnter.value.coerceIn(0f, 1.15f)
                            alpha = p.coerceIn(0f, 1f)
                            scaleX = 0.65f + 0.35f * p
                            scaleY = 0.65f + 0.35f * p
                            translationX = (1f - p.coerceIn(0f, 1f)) * slideOffsetPx
                        }
                )
            }

            Spacer(modifier = Modifier.height(34.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .alpha(titleAlpha.value)
                    .graphicsLayer {
                        translationY = titleShift.value * titleOffsetPx
                    }
            ) {
                Text(
                    text = "Saliha & Yusuf",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF7DD3FC),
                                Color(0xFFC4B5FD),
                                Color(0xFFF472B6),
                                Color(0xFFFDBA74)
                            )
                        )
                    ),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Uğur & Fatma'nın sevgisiyle",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFFCBD5F0).copy(alpha = 0.88f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun SplashAvatarOrb(
    imageRes: Int,
    contentDesc: String,
    primaryGlow: Color,
    secondaryGlow: Color,
    name: String,
    breatheScale: Float,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = minOf(size.width, size.height) / 2f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryGlow.copy(alpha = 0.44f),
                            secondaryGlow.copy(alpha = 0.24f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = r
                    ),
                    radius = r
                )
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            primaryGlow.copy(alpha = 0.82f),
                            secondaryGlow.copy(alpha = 0.72f),
                            primaryGlow.copy(alpha = 0.82f)
                        )
                    ),
                    radius = r * 0.86f,
                    style = Stroke(width = 2.4.dp.toPx())
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize(0.81f)
                    .graphicsLayer {
                        scaleX = breatheScale
                        scaleY = breatheScale
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        drawCircle(
                            brush = Brush.radialGradient(
                                colorStops = arrayOf(
                                    0.00f to Color.Black,
                                    0.68f to Color.Black,
                                    0.92f to Color.Black.copy(alpha = 0.50f),
                                    1.00f to Color.Transparent
                                )
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
                    .clip(CircleShape)
                    .background(Color(0xFF0A0D16))
            ) {
                Image(
                    painter = painterResource(id = imageRes),
                    contentDescription = contentDesc,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = name,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold
            ),
            color = Color(0xFFF3F6FC)
        )
    }
}
