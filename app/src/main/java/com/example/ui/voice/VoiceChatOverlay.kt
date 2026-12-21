package com.example.ui.voice

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ThemeMode
import com.example.ui.theme.ChatShapes
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.LumenBlue
import com.example.ui.theme.LumenPink
import com.example.ui.theme.LumenTheme
import com.example.ui.theme.LumenViolet

/**
 * Gemini Live tarzı koyu temalı, sese göre hareket eden parlayan küreli,
 * gerçek zamanlı sesli sohbet ekranı.
 */
@Composable
fun VoiceChatOverlay(
    visible: Boolean,
    phase: VoicePhase,
    audioLevel: Float,
    isMuted: Boolean,
    captionText: String,
    errorMessage: String?,
    onToggleMute: () -> Unit,
    onInterruptClick: () -> Unit,
    onRetryClick: () -> Unit,
    onRequestPermission: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(260)) + slideInVertically(tween(300)) { it / 6 },
        exit = fadeOut(tween(220)) + slideOutVertically(tween(240)) { it / 6 },
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            DarkBackground.copy(alpha = 0.98f),
                            Color(0xFF0E1224),
                            DarkBackground
                        )
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("voice_chat_overlay")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Üst başlık rozeti
                Surface(
                    shape = ChatShapes.Pill,
                    color = Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = LumenBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(id = R.string.voice_live_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                    }
                }

                // Orta parlayan küre + durum etiketi + hata/altyazı alanı
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                ) {
                    VoiceOrbView(
                        phase = phase,
                        audioLevel = audioLevel,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = phase == VoicePhase.SPEAKING) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onInterruptClick()
                            }
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    val phaseLabel = stringResource(
                        id = when (phase) {
                            VoicePhase.CONNECTING -> R.string.voice_phase_connecting
                            VoicePhase.LISTENING -> R.string.voice_phase_listening
                            VoicePhase.SPEAKING -> R.string.voice_phase_speaking
                            VoicePhase.MUTED -> R.string.voice_phase_muted
                            VoicePhase.IDLE -> R.string.voice_phase_idle
                            VoicePhase.PERMISSION_DENIED -> R.string.voice_phase_permission_title
                            VoicePhase.ERROR -> R.string.voice_phase_error
                        }
                    )

                    AnimatedContent(
                        targetState = phaseLabel,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "voice_phase_label"
                    ) { text ->
                        Text(
                            text = text,
                            style = MaterialTheme.typography.titleLarge.copy(
                                brush = when (phase) {
                                    VoicePhase.CONNECTING,
                                    VoicePhase.LISTENING,
                                    VoicePhase.SPEAKING -> Brush.horizontalGradient(
                                        listOf(LumenBlue, LumenViolet, LumenPink)
                                    )
                                    VoicePhase.ERROR -> Brush.horizontalGradient(
                                        listOf(Color(0xFFFCA5A5), Color(0xFFEF4444))
                                    )
                                    else -> Brush.horizontalGradient(
                                        listOf(Color.White, Color(0xFFCBD5E1))
                                    )
                                }
                            ),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("voice_phase_label")
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    when (phase) {
                        VoicePhase.PERMISSION_DENIED -> {
                            Text(
                                text = stringResource(id = R.string.voice_phase_permission_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFB3BCD0),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = onRequestPermission,
                                modifier = Modifier.testTag("voice_grant_permission_button")
                            ) {
                                Text(text = stringResource(id = R.string.voice_grant_permission))
                            }
                        }

                        VoicePhase.ERROR -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFFEF4444).copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.38f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = errorMessage.orEmpty()
                                        .ifBlank { stringResource(id = R.string.voice_error_connection) },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFFECACA),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                        .testTag("voice_error_message")
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = onRetryClick,
                                modifier = Modifier.testTag("voice_retry_button")
                            ) {
                                Text(text = stringResource(id = R.string.action_retry))
                            }
                        }

                        else -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(104.dp)
                                    .verticalScroll(rememberScrollState()),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Text(
                                    text = captionText.ifBlank {
                                        stringResource(id = R.string.voice_hint_speak)
                                    },
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (captionText.isNotBlank()) {
                                        Color(0xFFEAF0FC)
                                    } else {
                                        Color(0xFF8E9AB4)
                                    },
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                // Altta yalnızca mikrofon ve kapat düğmesi
                Row(
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 14.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isMuted) Color.White else Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(64.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleMute()
                            }
                            .testTag("voice_mute_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                contentDescription = stringResource(
                                    id = if (isMuted) R.string.voice_unmute else R.string.voice_mute
                                ),
                                tint = if (isMuted) DarkBackground else Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(64.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onClose()
                            }
                            .testTag("voice_close_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(id = R.string.voice_close),
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun VoiceChatOverlayPreview() {
    LumenTheme(themeMode = ThemeMode.DARK) {
        VoiceChatOverlay(
            visible = true,
            phase = VoicePhase.LISTENING,
            audioLevel = 0.62f,
            isMuted = false,
            captionText = "",
            errorMessage = null,
            onToggleMute = {},
            onInterruptClick = {},
            onRetryClick = {},
            onRequestPermission = {},
            onClose = {}
        )
    }
}
