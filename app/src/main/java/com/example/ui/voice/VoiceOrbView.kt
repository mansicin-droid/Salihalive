package com.example.ui.voice

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AssistantCharacter
import com.example.domain.model.SalihaAuraTheme
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private val AvatarEdgeTwilight = Color(0xFF0A0D16)

private data class BokehMote(
    val angleOffset: Float,
    val radiusFactor: Float,
    val speedMultiplier: Float,
    val radiusDp: Float,
    val colorIndex: Int,
    val phaseOffset: Float
)

/**
 * Yumuşak pastel tonlarda, ipeksi geçişli aura halkaları, akıcı ses dalgası,
 * bokeh parçacıkları, doğal göz kırpma ve dinlerken baş sallama özellikli
 * siber 3B Saliha avatarı.
 */
@Composable
fun VoiceOrbView(
    phase: VoicePhase,
    audioLevel: Float,
    modifier: Modifier = Modifier,
    isMuted: Boolean = false,
    isFloatingMini: Boolean = false,
    auraTheme: SalihaAuraTheme = SalihaAuraTheme.AURORA,
    character: AssistantCharacter = AssistantCharacter.SALIHA,
    orbSize: Dp = 320.dp
) {
    val isAlertState = isMuted || phase == VoicePhase.MUTED ||
        phase == VoicePhase.ERROR || phase == VoicePhase.PERMISSION_DENIED
    val isAvatarPaused = isAlertState || phase == VoicePhase.IDLE
    val showAmbientEffects = phase != VoicePhase.IDLE || isAlertState

    val (base1, base2, base3) = when (auraTheme) {
        SalihaAuraTheme.AURORA -> if (character == AssistantCharacter.YUSUF) {
            Triple(Color(0xFF22D3EE), Color(0xFF38BDF8), Color(0xFFFB923C))
        } else {
            Triple(Color(0xFF38BDF8), Color(0xFF818CF8), Color(0xFFF472B6))
        }
        SalihaAuraTheme.NIGHT_CALM -> Triple(Color(0xFF60A5FA), Color(0xFF4F46E5), Color(0xFF2DD4BF))
        SalihaAuraTheme.WINTER -> Triple(Color(0xFF67E8F9), Color(0xFF93C5FD), Color(0xFFE0F2FE))
        SalihaAuraTheme.SUNSET -> Triple(Color(0xFFFB923C), Color(0xFFF472B6), Color(0xFFA78BFA))
        SalihaAuraTheme.FESTIVE -> Triple(Color(0xFFFBBF24), Color(0xFF34D399), Color(0xFF38BDF8))
    }

    // Fazlar arası yumuşak ve canlı renk geçişleri (sessiz/hata durumunda kırmızı tonlar)
    val targetColor1 = when {
        isAlertState -> Color(0xFFFB7185)             // Canlı gül-kırmızı
        phase == VoicePhase.SPEAKING -> base3
        phase == VoicePhase.CONNECTING -> base1
        phase == VoicePhase.LISTENING -> base1
        else -> base1
    }
    val targetColor2 = when {
        isAlertState -> Color(0xFFE11D48)             // Zengin kızıl
        phase == VoicePhase.SPEAKING -> base2
        phase == VoicePhase.CONNECTING -> base2
        phase == VoicePhase.LISTENING -> base2
        else -> base2
    }
    val targetColor3 = when {
        isAlertState -> Color(0xFF9F1239)             // Derin yakut
        phase == VoicePhase.SPEAKING -> base1
        phase == VoicePhase.CONNECTING -> base3
        phase == VoicePhase.LISTENING -> base3
        else -> base3
    }

    val colorAnimSpec = tween<Color>(durationMillis = 650, easing = FastOutSlowInEasing)
    val c1 by animateColorAsState(targetColor1, colorAnimSpec, label = "aura_c1")
    val c2 by animateColorAsState(targetColor2, colorAnimSpec, label = "aura_c2")
    val c3 by animateColorAsState(targetColor3, colorAnimSpec, label = "aura_c3")
    val palette = listOf(c1, c2, c3)

    // İpeksi ve sarsıntısız ses seviyesi yumuşatması
    val smoothedLevel by animateFloatAsState(
        targetValue = when {
            isAlertState -> 0.24f
            phase == VoicePhase.LISTENING -> audioLevel.coerceIn(0.04f, 1f)
            phase == VoicePhase.SPEAKING -> audioLevel.coerceIn(0.18f, 1f)
            phase == VoicePhase.CONNECTING -> 0.22f
            else -> 0.0f
        },
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 125f),
        label = "avatar_audio_level"
    )

    val infinite = rememberInfiniteTransition(label = "avatar_infinite")

    val talkCycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "avatar_talk_cycle"
    )

    val auraDrift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (phase) {
                    VoicePhase.SPEAKING -> 14000
                    VoicePhase.CONNECTING -> 10000
                    else -> 20000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "avatar_aura_drift"
    )

    val sheenProgress by infinite.animateFloat(
        initialValue = -0.25f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (phase == VoicePhase.SPEAKING) 4200 else 5800,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "avatar_sheen"
    )

    val breath by infinite.animateFloat(
        initialValue = 0.988f,
        targetValue = 1.018f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "avatar_breath"
    )

    val ringExpand by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (phase == VoicePhase.SPEAKING) 3200 else 4400,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "avatar_ring"
    )

    val bokehMotes = remember {
        List(10) { idx ->
            BokehMote(
                angleOffset = idx * (2f * PI.toFloat() / 10f),
                radiusFactor = 0.78f + (idx % 3) * 0.06f,
                speedMultiplier = if (idx % 2 == 0) 0.8f else -0.6f,
                radiusDp = 6f + (idx % 3) * 3.5f,
                colorIndex = idx % 3,
                phaseOffset = idx * 1.1f
            )
        }
    }

    // Doğal ve yumuşak göz kırpma (bazen çift kırpma)
    val blinkAlpha = remember { Animatable(0f) }
    LaunchedEffect(isAvatarPaused) {
        if (isAvatarPaused) {
            blinkAlpha.snapTo(0f)
            return@LaunchedEffect
        }
        while (true) {
            delay(Random.nextLong(2900L, 5400L))
            blinkAlpha.animateTo(1f, tween(durationMillis = 80, easing = FastOutSlowInEasing))
            delay(50L)
            blinkAlpha.animateTo(0f, tween(durationMillis = 130, easing = FastOutSlowInEasing))
            if (Random.nextFloat() < 0.22f) {
                delay(140L)
                blinkAlpha.animateTo(1f, tween(durationMillis = 75, easing = FastOutSlowInEasing))
                delay(40L)
                blinkAlpha.animateTo(0f, tween(durationMillis = 120, easing = FastOutSlowInEasing))
            }
        }
    }

    // Dinleme fazında yumuşak baş sallama ve hafif dikkat eğimi
    val latestAudioLevel by rememberUpdatedState(audioLevel)
    val nodProgress = remember { Animatable(0f) }
    val attentiveTilt = remember { Animatable(0f) }
    LaunchedEffect(phase) {
        if (phase != VoicePhase.LISTENING) {
            nodProgress.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
            attentiveTilt.animateTo(0f, tween(380, easing = FastOutSlowInEasing))
            return@LaunchedEffect
        }
        attentiveTilt.animateTo(1.6f, tween(650, easing = FastOutSlowInEasing))
        while (true) {
            val waitMs = if (latestAudioLevel > 0.14f) {
                Random.nextLong(1250L, 1950L)
            } else {
                Random.nextLong(2400L, 3800L)
            }
            delay(waitMs)
            nodProgress.animateTo(1f, tween(250, easing = FastOutSlowInEasing))
            delay(75L)
            nodProgress.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
            if (Random.nextFloat() < 0.60f) {
                delay(110L)
                nodProgress.animateTo(0.62f, tween(210, easing = FastOutSlowInEasing))
                delay(55L)
                nodProgress.animateTo(0f, tween(290, easing = FastOutSlowInEasing))
            }
            val nextTilt = if (attentiveTilt.value > 0f) -1.4f else 1.6f
            attentiveTilt.animateTo(nextTilt, tween(900, easing = FastOutSlowInEasing))
        }
    }

    // Konuşma fazında kelimeler arasında gülümsemeye düşmeden yumuşak O/U <-> A/E geçişi
    val syllableWave = (0.5f + 0.5f * sin(talkCycle * 7.5f)) *
        (0.55f + 0.45f * cos(talkCycle * 11.5f + 0.85f))
    val talkOAlpha by animateFloatAsState(
        targetValue = if (phase == VoicePhase.SPEAKING) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (phase == VoicePhase.SPEAKING) 140 else 360,
            easing = FastOutSlowInEasing
        ),
        label = "avatar_talk_o_alpha"
    )
    val talkAAlpha by animateFloatAsState(
        targetValue = if (phase == VoicePhase.SPEAKING) {
            val energy = (smoothedLevel * 1.35f).coerceIn(0.24f, 0.95f)
            (energy * syllableWave * 1.18f).coerceIn(0f, 1f)
        } else {
            0f
        },
        animationSpec = tween(
            durationMillis = if (phase == VoicePhase.SPEAKING) 115 else 240,
            easing = FastOutSlowInEasing
        ),
        label = "avatar_talk_a_alpha"
    )

    val avatarSize = orbSize * 0.68f
    val density = LocalDensity.current
    val floatAmplitudePx = with(density) { 2.6.dp.toPx() }
    val nodAmplitudePx = with(density) { 9.dp.toPx() }
    val nodValue = nodProgress.value

    val avatarScaleX = when {
        isAvatarPaused -> breath * 0.995f
        phase == VoicePhase.LISTENING -> breath + smoothedLevel * 0.020f + nodValue * 0.012f
        else -> breath + smoothedLevel * 0.032f
    }
    val avatarScaleY = when {
        isAvatarPaused -> breath * 0.995f
        phase == VoicePhase.LISTENING -> (breath + smoothedLevel * 0.020f) * (1f - nodValue * 0.040f)
        else -> breath + smoothedLevel * 0.032f
    }
    val avatarOffsetY = when {
        isAvatarPaused -> 0f
        phase == VoicePhase.LISTENING -> nodValue * nodAmplitudePx + sin(talkCycle * 1.2f) * floatAmplitudePx * 0.45f
        phase == VoicePhase.SPEAKING -> sin(talkCycle * 1.6f) * floatAmplitudePx * 0.9f
        else -> sin(talkCycle * 1.2f) * floatAmplitudePx * 0.5f
    }
    val avatarTilt = when {
        isAvatarPaused -> 0f
        phase == VoicePhase.SPEAKING -> sin(talkCycle * 1.5f + 0.4f) * (1.0f + smoothedLevel * 0.6f)
        phase == VoicePhase.LISTENING -> attentiveTilt.value + nodValue * 0.8f
        else -> 0f
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(orbSize)
            .testTag("voice_cyber_avatar")
    ) {
        // Arka yumuşak aura, ipeksi dalga halkaları ve bokeh ışıklar
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val maxRadius = minOf(size.width, size.height) * 0.50f
            val avatarRadius = maxRadius * 0.68f
            val gentleBoost = if (!showAmbientEffects) 0f else smoothedLevel * maxRadius * 0.06f

            // 1. Canlı, yumuşak ve geniş katmanlı ambiyans ışığı
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to palette[0].copy(alpha = if (!showAmbientEffects) 0.14f else 0.34f + smoothedLevel * 0.16f),
                        0.48f to palette[1].copy(alpha = if (!showAmbientEffects) 0.08f else 0.22f + smoothedLevel * 0.08f),
                        0.80f to palette[2].copy(alpha = if (!showAmbientEffects) 0.03f else 0.09f),
                        1.00f to Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = maxRadius
                ),
                radius = maxRadius,
                center = Offset(cx, cy)
            )

            // 2. Hafif kayan iç renkli aurora (avatar çevresini canlı sarar)
            if (showAmbientEffects) {
                val offsetR = avatarRadius * 0.26f
                val glow1Center = Offset(cx + cos(auraDrift) * offsetR, cy + sin(auraDrift) * offsetR)
                val glow2Center = Offset(cx - cos(auraDrift * 0.8f) * offsetR, cy + sin(auraDrift * 0.8f) * offsetR)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette[2].copy(alpha = 0.22f + smoothedLevel * 0.12f), Color.Transparent),
                        center = glow1Center,
                        radius = avatarRadius * 1.18f
                    ),
                    radius = avatarRadius * 1.18f,
                    center = glow1Center
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette[0].copy(alpha = 0.22f + smoothedLevel * 0.12f), Color.Transparent),
                        center = glow2Center,
                        radius = avatarRadius * 1.18f
                    ),
                    radius = avatarRadius * 1.18f,
                    center = glow2Center
                )
            }

            // 3. Yavaşça genişleyip eriyen ipeksi su dalgası halkaları
            if (showAmbientEffects) {
                repeat(3) { idx ->
                    val progress = (ringExpand + idx / 3f) % 1f
                    val fadeCurve = (1f - progress).pow(1.7f)
                    val ringRadius = (avatarRadius * (1.03f + progress * 0.42f) + gentleBoost * 0.4f)
                        .coerceAtMost(maxRadius - 3.dp.toPx())
                    val ringAlpha = fadeCurve * (0.28f + smoothedLevel * 0.20f)
                    drawCircle(
                        color = palette[idx % palette.size].copy(alpha = ringAlpha),
                        radius = ringRadius,
                        center = Offset(cx, cy),
                        style = Stroke(width = (1.8f - progress * 0.5f).dp.toPx())
                    )
                }
            }

            // 4. Yumuşak akıcı çift ipek ses dalgası halkası
            if (showAmbientEffects) {
                val waveLayers = 2
                val steps = 96
                for (layer in 0 until waveLayers) {
                    val path = Path()
                    val baseR = avatarRadius + (8f + layer * 9f).dp.toPx() + gentleBoost * (0.35f + layer * 0.2f)
                    val amp = when {
                        isAlertState -> 2.8.dp.toPx()
                        phase == VoicePhase.SPEAKING -> (3.8f + smoothedLevel * 9.5f).dp.toPx()
                        phase == VoicePhase.CONNECTING -> 3.2.dp.toPx()
                        else -> (1.8f + smoothedLevel * 5.2f).dp.toPx()
                    }
                    val dir = if (layer == 0) 1f else -1f
                    for (i in 0..steps) {
                        val theta = (i.toFloat() / steps) * (2f * PI.toFloat())
                        val wave = sin(theta * 3f + talkCycle * dir) * 0.55f +
                            cos(theta * 5f - auraDrift * 2f * dir) * 0.45f
                        val r = (baseR + wave * amp).coerceAtMost(maxRadius - 4.dp.toPx())
                        val x = cx + cos(theta) * r
                        val y = cy + sin(theta) * r
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close()
                    drawPath(
                        path = path,
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                palette[layer % 3].copy(alpha = 0.34f + smoothedLevel * 0.20f),
                                palette[(layer + 1) % 3].copy(alpha = 0.16f + smoothedLevel * 0.12f),
                                palette[(layer + 2) % 3].copy(alpha = 0.34f + smoothedLevel * 0.20f),
                                palette[layer % 3].copy(alpha = 0.34f + smoothedLevel * 0.20f)
                            ),
                            center = Offset(cx, cy)
                        ),
                        style = Stroke(width = (2.0f - layer * 0.4f).dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // 5. Yumuşak yüzen canlı bokeh ışık damlaları
            if (showAmbientEffects) {
                bokehMotes.forEach { m ->
                    val ang = m.angleOffset + auraDrift * m.speedMultiplier
                    val wobble = sin(talkCycle * 1.4f + m.phaseOffset) * 5.dp.toPx()
                    val r = (maxRadius * m.radiusFactor + wobble).coerceAtMost(maxRadius - 8.dp.toPx())
                    val px = cx + cos(ang) * r
                    val py = cy + sin(ang) * r
                    val shimmer = 0.45f + 0.55f * (0.5f + 0.5f * sin(talkCycle * 1.8f + m.phaseOffset))
                    val alpha = shimmer * (0.24f + smoothedLevel * 0.22f)
                    val rad = m.radiusDp.dp.toPx()
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                palette[m.colorIndex].copy(alpha = alpha),
                                Color.Transparent
                            ),
                            center = Offset(px, py),
                            radius = rad
                        ),
                        radius = rad,
                        center = Offset(px, py)
                    )
                }
            }
        }

        // Dairesel siber 3B yüz çerçevesi — kenarları renkli aurora arka plana şeffafça erir
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(avatarSize)
                .graphicsLayer {
                    scaleX = avatarScaleX
                    scaleY = avatarScaleY
                    translationY = avatarOffsetY
                    rotationZ = avatarTilt
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.00f to Color.Black,
                                0.66f to Color.Black,
                                0.88f to Color.Black.copy(alpha = 0.45f),
                                1.00f to Color.Transparent
                            )
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
                .clip(CircleShape)
                .background(if (isFloatingMini) Color.Transparent else AvatarEdgeTwilight)
        ) {
            val idleRes = if (character == AssistantCharacter.YUSUF) {
                R.drawable.img_yusuf_cyber_idle_1798063531511
            } else {
                R.drawable.saliha_cyber_avatar_1797984350960
            }
            val talkORes = if (character == AssistantCharacter.YUSUF) {
                R.drawable.img_yusuf_cyber_talk_o_1798063548225
            } else {
                R.drawable.saliha_cyber_talk_o_1797985397420
            }
            val talkARes = if (character == AssistantCharacter.YUSUF) {
                R.drawable.img_yusuf_cyber_speaking_1798063549368
            } else {
                R.drawable.saliha_cyber_speaking_1797984942049
            }
            val blinkRes = if (character == AssistantCharacter.YUSUF) {
                R.drawable.img_yusuf_cyber_blink_1798063548755
            } else {
                R.drawable.saliha_cyber_blink_1797985396950
            }
            val avatarDescRes = if (character == AssistantCharacter.YUSUF) {
                R.string.yusuf_avatar_content_description
            } else {
                R.string.voice_avatar_content_description
            }
            val blinkStartFade = if (character == AssistantCharacter.YUSUF) 0.37f else 0.36f
            val blinkFullTop = if (character == AssistantCharacter.YUSUF) 0.415f else 0.40f
            val blinkFullBottom = if (character == AssistantCharacter.YUSUF) 0.50f else 0.51f
            val blinkEndFade = if (character == AssistantCharacter.YUSUF) 0.535f else 0.545f

            // 1. Temel kare: Sakin yüz (kapalı ağız)
            Image(
                painter = painterResource(id = idleRes),
                contentDescription = stringResource(id = avatarDescRes),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // 2. Orta konuşma karesi: Yuvarlak "O / U" ağız
            if (talkOAlpha > 0.01f) {
                Image(
                    painter = painterResource(id = talkORes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = talkOAlpha }
                )
            }

            // 3. Geniş konuşma karesi: Açık "A / E" ağız
            if (talkAAlpha > 0.01f) {
                Image(
                    painter = painterResource(id = talkARes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = talkAAlpha }
                )
            }

            // 4. Göz kırpma katmanı: Yalnızca göz bölgesine yumuşak maskeyle uygulanır
            val currentBlink = blinkAlpha.value
            if (currentBlink > 0.01f) {
                Image(
                    painter = painterResource(id = blinkRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = currentBlink
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.00f to Color.Transparent,
                                        blinkStartFade to Color.Transparent,
                                        blinkFullTop to Color.Black,
                                        blinkFullBottom to Color.Black,
                                        blinkEndFade to Color.Transparent,
                                        1.00f to Color.Transparent
                                    )
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        }
                )
            }

            // 5. Çok yumuşak gezinen ışık tülü (sert tarama çizgisi yok)
            if (showAmbientEffects) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val beamY = size.height * sheenProgress
                    val beamHeight = size.height * 0.28f
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                palette[0].copy(alpha = 0.055f + smoothedLevel * 0.035f),
                                Color.Transparent
                            ),
                            startY = beamY - beamHeight / 2f,
                            endY = beamY + beamHeight / 2f
                        ),
                        topLeft = Offset(0f, beamY - beamHeight / 2f),
                        size = Size(size.width, beamHeight)
                    )
                }
            }

            // Durum tonlaması (sessiz / bağlantı kesildiğinde yumuşak kırmızı ışık tonu)
            val overlayTint = when {
                isAlertState -> Color(0xFFBE123C).copy(alpha = 0.24f)
                else -> Color.Transparent
            }
            if (overlayTint.alpha > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(overlayTint)
                )
            }
        }

        // İnce, canlı ama yumuşak parıltılı çerçeve halkası
        Canvas(modifier = Modifier.size(avatarSize)) {
            val radius = minOf(size.width, size.height) / 2f
            val borderAlpha = if (!showAmbientEffects) 0.28f else 0.46f + smoothedLevel * 0.28f
            val sweepShift = cos(auraDrift) * radius * 0.45f
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        palette[0].copy(alpha = borderAlpha),
                        palette[1].copy(alpha = borderAlpha * 0.72f),
                        palette[2].copy(alpha = borderAlpha)
                    ),
                    start = Offset(sweepShift, 0f),
                    end = Offset(size.width - sweepShift, size.height)
                ),
                radius = radius - 1.dp.toPx(),
                center = Offset(size.width / 2f, size.height / 2f),
                style = Stroke(width = (1.3f + smoothedLevel * 0.8f).dp.toPx())
            )
        }
    }
}
