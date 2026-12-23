package com.example.ui.picker

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AssistantCharacter
import com.example.domain.model.ThemeMode
import com.example.ui.theme.ChatShapes
import com.example.ui.theme.LumenTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Uygulama girişinde Saliha ve Yusuf 3B sesli asistan modellerini yan yana sunan seçim ekranı.
 * Hangisine basılırsa o karakterin 3B yüzü ve gerçek zamanlı sesi hemen açılır.
 */
@Composable
fun CharacterPickerScreen(
    selectedCharacter: AssistantCharacter,
    onSelectCharacter: (AssistantCharacter) -> Unit,
    onOpenTextChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val infinite = rememberInfiniteTransition(label = "picker_ambient")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI.toFloat()),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 15000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "picker_drift"
    )
    val breathe by infinite.animateFloat(
        initialValue = 0.985f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "picker_breathe"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A1026),
                        Color(0xFF12183A),
                        Color(0xFF0E1029)
                    )
                )
            )
            .testTag("character_picker_screen")
    ) {
        // İki karakterin enerjisini buluşturan yumuşak arka aurora ışıkları
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val dx = cos(drift) * w * 0.08f
            val dy = sin(drift) * h * 0.04f

            // Sol (Saliha) mor-pembe aurora bulutu
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF818CF8).copy(alpha = 0.28f),
                        Color(0xFFF472B6).copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.20f + dx, h * 0.38f + dy),
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = Offset(w * 0.20f + dx, h * 0.38f + dy)
            )

            // Sağ (Yusuf) gök-turkuaz-amber aurora bulutu
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF38BDF8).copy(alpha = 0.28f),
                        Color(0xFFFB923C).copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.82f - dx, h * 0.42f - dy),
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = Offset(w * 0.82f - dx, h * 0.42f - dy)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 520.dp)
            ) {
                Surface(
                    shape = ChatShapes.Pill,
                    color = Color.White.copy(alpha = 0.07f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Text(
                        text = stringResource(id = R.string.app_name),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFB8C7E8),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = stringResource(id = R.string.picker_title),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF7DD3FC),
                                Color(0xFFC4B5FD),
                                Color(0xFFFDA4AF),
                                Color(0xFFFDBA74)
                            )
                        )
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = stringResource(id = R.string.picker_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFAAB8D4),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            // İki 3B asistan portresi yan yana
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CharacterPortraitCard(
                    character = AssistantCharacter.SALIHA,
                    imageRes = R.drawable.saliha_cyber_avatar_1797984350960,
                    contentDesc = stringResource(id = R.string.voice_avatar_content_description),
                    subtitle = stringResource(id = R.string.picker_saliha_desc),
                    primaryGlow = Color(0xFF38BDF8),
                    secondaryGlow = Color(0xFFF472B6),
                    isLastSelected = selectedCharacter == AssistantCharacter.SALIHA,
                    breatheScale = breathe,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectCharacter(AssistantCharacter.SALIHA)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("character_card_saliha")
                )

                CharacterPortraitCard(
                    character = AssistantCharacter.YUSUF,
                    imageRes = R.drawable.img_yusuf_cyber_idle_1798063531511,
                    contentDesc = stringResource(id = R.string.yusuf_avatar_content_description),
                    subtitle = stringResource(id = R.string.picker_yusuf_desc),
                    primaryGlow = Color(0xFF22D3EE),
                    secondaryGlow = Color(0xFFFB923C),
                    isLastSelected = selectedCharacter == AssistantCharacter.YUSUF,
                    breatheScale = breathe,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectCharacter(AssistantCharacter.YUSUF)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("character_card_yusuf")
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            TextButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenTextChat()
                },
                modifier = Modifier.testTag("picker_text_chat_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChatBubbleOutline,
                    contentDescription = null,
                    tint = Color(0xFFB8C7E8),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(id = R.string.picker_open_text_chat),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFFD5E0F5)
                )
            }
        }
    }
}

@Composable
private fun CharacterPortraitCard(
    character: AssistantCharacter,
    imageRes: Int,
    contentDesc: String,
    subtitle: String,
    primaryGlow: Color,
    secondaryGlow: Color,
    isLastSelected: Boolean,
    breatheScale: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val cardScale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "card_press_${character.id}"
    )

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            primaryGlow.copy(alpha = if (isLastSelected) 0.78f else 0.36f),
            secondaryGlow.copy(alpha = if (isLastSelected) 0.68f else 0.28f)
        )
    )

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color(0xCC11172E),
        border = BorderStroke(if (isLastSelected) 1.6.dp else 1.dp, borderBrush),
        modifier = modifier
            .scale(cardScale)
            .clip(RoundedCornerShape(28.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = primaryGlow),
                onClick = onClick
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            primaryGlow.copy(alpha = 0.12f),
                            Color.Transparent,
                            secondaryGlow.copy(alpha = 0.10f)
                        )
                    )
                )
                .padding(horizontal = 12.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Yuvarlak parlayan 3B portre çerçevesi
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .aspectRatio(1f)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val radius = minOf(size.width, size.height) / 2f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryGlow.copy(alpha = 0.36f),
                                secondaryGlow.copy(alpha = 0.16f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = radius
                        ),
                        radius = radius
                    )
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                primaryGlow.copy(alpha = 0.65f),
                                secondaryGlow.copy(alpha = 0.55f),
                                primaryGlow.copy(alpha = 0.65f)
                            )
                        ),
                        radius = radius * 0.88f,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize(0.84f)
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
                                        0.72f to Color.Black,
                                        0.94f to Color.Black.copy(alpha = 0.55f),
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

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = character.displayName,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = Color(0xFFF3F6FC),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFAAB8D4),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                shape = ChatShapes.Pill,
                color = Color.Transparent,
                border = BorderStroke(1.dp, borderBrush)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    primaryGlow.copy(alpha = 0.26f),
                                    secondaryGlow.copy(alpha = 0.22f)
                                )
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Konuş",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CharacterPickerPreview() {
    LumenTheme(themeMode = ThemeMode.DARK) {
        CharacterPickerScreen(
            selectedCharacter = AssistantCharacter.SALIHA,
            onSelectCharacter = {},
            onOpenTextChat = {}
        )
    }
}
