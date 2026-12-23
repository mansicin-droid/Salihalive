package com.example.ui.voice

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AssistantCharacter
import com.example.domain.model.SalihaAuraTheme
import com.example.ui.theme.ChatShapes
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Uygulama içi sürüklenebilir, tamamen şeffaf Saliha mini avatarı.
 * Üstte gösterme izni verilmeden de kullanıcı sohbet ederken veya hatırlatmalara
 * bakarken Saliha'nın konuşmaya devam etmesini sağlar.
 */
@Composable
fun InAppMiniAvatar(
    visible: Boolean,
    isAwake: Boolean,
    phase: VoicePhase,
    audioLevel: Float,
    isMuted: Boolean,
    auraTheme: SalihaAuraTheme = SalihaAuraTheme.AURORA,
    character: AssistantCharacter = AssistantCharacter.SALIHA,
    showSubtitleBubble: Boolean = true,
    captionText: String = "",
    onWakeUp: () -> Unit,
    onSleep: () -> Unit,
    onToggleMute: () -> Unit,
    onExpand: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return

    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var showControls by remember { mutableStateOf(false) }

    LaunchedEffect(showControls) {
        if (showControls) {
            delay(4_500L)
            showControls = false
        }
    }

    val bubbleSize = if (isAwake) 116.dp else 92.dp
    val orbPhase = if (isAwake) phase else VoicePhase.IDLE

    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .padding(end = 12.dp, bottom = 108.dp)
            .background(Color.Transparent)
            .testTag("in_app_mini_avatar")
    ) {
        AnimatedVisibility(
            visible = isAwake && showSubtitleBubble && captionText.isNotBlank(),
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xCC0D1224),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier.widthIn(max = 210.dp)
            ) {
                Text(
                    text = captionText,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFEAF0F8),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(bubbleSize)
                .background(Color.Transparent)
                .pointerInput(isAwake) {
                    detectTapGestures(
                        onTap = {
                            if (!isAwake) onWakeUp() else showControls = !showControls
                        },
                        onDoubleTap = { onExpand() }
                    )
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        offsetX += dragAmount.x
                        offsetY += dragAmount.y
                    }
                }
        ) {
            VoiceOrbView(
                phase = orbPhase,
                audioLevel = audioLevel,
                isMuted = isMuted,
                isFloatingMini = true,
                auraTheme = auraTheme,
                character = character,
                orbSize = bubbleSize
            )
        }

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f)
        ) {
            Surface(
                shape = ChatShapes.Pill,
                color = Color(0xCC0D1224),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    MiniOrbAction(
                        icon = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        tint = if (isMuted) Color(0xFFFB7185) else Color.White,
                        contentDescription = stringResource(id = if (isMuted) R.string.voice_unmute else R.string.voice_mute),
                        onClick = onToggleMute
                    )
                    MiniOrbAction(
                        icon = Icons.Rounded.Bedtime,
                        tint = Color(0xFFA5B4FC),
                        contentDescription = stringResource(id = R.string.mini_mode_sleep),
                        onClick = {
                            showControls = false
                            onSleep()
                        }
                    )
                    MiniOrbAction(
                        icon = Icons.Rounded.OpenInFull,
                        tint = Color(0xFF38BDF8),
                        contentDescription = stringResource(id = R.string.mini_mode_expand),
                        onClick = {
                            showControls = false
                            onExpand()
                        }
                    )
                    MiniOrbAction(
                        icon = Icons.Rounded.Close,
                        tint = Color(0xFFFB7185),
                        contentDescription = stringResource(id = R.string.voice_close),
                        onClick = {
                            showControls = false
                            onClose()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniOrbAction(
    icon: ImageVector,
    tint: Color,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}
