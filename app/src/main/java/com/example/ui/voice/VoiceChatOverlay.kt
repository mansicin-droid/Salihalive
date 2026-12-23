package com.example.ui.voice

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.assistant.DeviceStatusState
import com.example.domain.model.AssistantCharacter
import com.example.domain.model.SalihaAuraTheme
import com.example.domain.model.ThemeMode
import com.example.ui.components.DeviceStatusBanners
import com.example.ui.theme.ChatShapes
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.LumenTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Gemini Live (Kore kadın sesi) tam ekran gerçek zamanlı sesli sohbet arayüzü.
 */
@Composable
fun VoiceChatOverlay(
    visible: Boolean,
    phase: VoicePhase,
    audioLevel: Float,
    isMuted: Boolean,
    liveTranscript: String,
    captionText: String,
    errorMessage: String?,
    activeReminderCount: Int = 0,
    actionBannerText: String? = null,
    auraTheme: SalihaAuraTheme = SalihaAuraTheme.AURORA,
    character: AssistantCharacter = AssistantCharacter.SALIHA,
    deviceStatus: DeviceStatusState = DeviceStatusState(),
    onSwitchCharacterClick: () -> Unit = {},
    onOpenHubClick: () -> Unit = {},
    onOpenRemindersClick: () -> Unit = {},
    onMinimizeClick: () -> Unit = {},
    onOpenWifi: () -> Unit = {},
    onOpenMobileData: () -> Unit = {},
    onDismissNetworkPrompt: () -> Unit = {},
    onDismissLowBatteryAlert: () -> Unit = {},
    onToggleMute: () -> Unit,
    onInterruptClick: () -> Unit,
    onRetryConnect: () -> Unit,
    onRequestPermission: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    val infinite = rememberInfiniteTransition(label = "overlay_ambient")
    val ambientShift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "overlay_ambient_shift"
    )
    val pulseDot by infinite.animateFloat(
        initialValue = 0.40f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "overlay_status_dot"
    )

    val isAlertState = isMuted || phase == VoicePhase.MUTED ||
        phase == VoicePhase.ERROR || phase == VoicePhase.PERMISSION_DENIED

    val colorSpec = tween<Color>(durationMillis = 650, easing = FastOutSlowInEasing)
    val accentColor by animateColorAsState(
        targetValue = when {
            isAlertState -> Color(0xFFFB7185)          // Canlı gül-kırmızı
            phase == VoicePhase.SPEAKING -> if (character == AssistantCharacter.YUSUF) Color(0xFFFB923C) else Color(0xFFF472B6)
            phase == VoicePhase.LISTENING -> Color(0xFF22D3EE)
            phase == VoicePhase.CONNECTING -> Color(0xFF38BDF8)
            else -> Color(0xFF60A5FA)
        },
        animationSpec = colorSpec,
        label = "overlay_accent"
    )

    val secondaryAccent by animateColorAsState(
        targetValue = when {
            isAlertState -> Color(0xFFE11D48)          // Zengin kızıl
            phase == VoicePhase.SPEAKING -> Color(0xFF8B5CF6)
            phase == VoicePhase.LISTENING -> Color(0xFF6366F1)
            phase == VoicePhase.CONNECTING -> Color(0xFF7C3AED)
            else -> Color(0xFF4F46E5)
        },
        animationSpec = colorSpec,
        label = "overlay_secondary_accent"
    )

    val tertiaryAccent by animateColorAsState(
        targetValue = when {
            isAlertState -> Color(0xFF9F1239)          // Derin yakut
            phase == VoicePhase.SPEAKING -> Color(0xFF06B6D4)
            phase == VoicePhase.LISTENING -> Color(0xFF3B82F6)
            phase == VoicePhase.CONNECTING -> Color(0xFFEC4899)
            else -> Color(0xFF312E81)
        },
        animationSpec = colorSpec,
        label = "overlay_tertiary_accent"
    )

    val bgTop by animateColorAsState(
        targetValue = when {
            isAlertState -> Color(0xFF2B0D18)
            phase == VoicePhase.SPEAKING -> Color(0xFF1A0F3B)
            else -> Color(0xFF0D1738)
        },
        animationSpec = colorSpec,
        label = "overlay_bg_top"
    )
    val bgMid by animateColorAsState(
        targetValue = when {
            isAlertState -> Color(0xFF3D1120)
            phase == VoicePhase.SPEAKING -> Color(0xFF24134A)
            else -> Color(0xFF161C48)
        },
        animationSpec = colorSpec,
        label = "overlay_bg_mid"
    )
    val bgBottom by animateColorAsState(
        targetValue = when {
            isAlertState -> Color(0xFF1D0810)
            phase == VoicePhase.SPEAKING -> Color(0xFF0F1B3D)
            else -> Color(0xFF1A123B)
        },
        animationSpec = colorSpec,
        label = "overlay_bg_bottom"
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(380, easing = FastOutSlowInEasing)) +
            slideInVertically(tween(420, easing = FastOutSlowInEasing)) { it / 10 },
        exit = fadeOut(tween(300, easing = FastOutSlowInEasing)) +
            slideOutVertically(tween(320, easing = FastOutSlowInEasing)) { it / 10 },
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(bgTop, bgMid, bgBottom)
                    )
                )
                .testTag("voice_chat_overlay")
        ) {
            // Canlı, derin ve ipeksi akan aurora renk bulutları
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val driftX = cos(ambientShift) * w * 0.12f
                val driftY = sin(ambientShift) * h * 0.055f
                val levelBoost = when {
                    isAlertState -> 0.05f
                    phase == VoicePhase.SPEAKING || phase == VoicePhase.LISTENING ->
                        audioLevel.coerceIn(0f, 1f) * 0.11f
                    else -> 0f
                }

                // Ana merkez aurora ışığı
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            secondaryAccent.copy(alpha = 0.34f + levelBoost),
                            accentColor.copy(alpha = 0.16f + levelBoost * 0.5f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.50f + driftX * 0.35f, h * 0.42f + driftY),
                        radius = minOf(w, h) * 0.85f
                    ),
                    radius = minOf(w, h) * 0.85f,
                    center = Offset(w * 0.50f + driftX * 0.35f, h * 0.42f + driftY)
                )

                // Sol-üst canlı renk bulutu
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            tertiaryAccent.copy(alpha = 0.28f + levelBoost * 0.45f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.18f - driftX * 0.65f, h * 0.18f - driftY * 0.5f),
                        radius = w * 0.72f
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * 0.18f - driftX * 0.65f, h * 0.18f - driftY * 0.5f)
                )

                // Sağ-orta tamamlayıcı pembe/turkuaz bulut
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.24f + levelBoost * 0.5f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.88f + driftX * 0.5f, h * 0.50f - driftY * 0.7f),
                        radius = w * 0.66f
                    ),
                    radius = w * 0.66f,
                    center = Offset(w * 0.88f + driftX * 0.5f, h * 0.50f - driftY * 0.7f)
                )

                // Alt canlı ufuk ışıması
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            secondaryAccent.copy(alpha = 0.26f + levelBoost * 0.5f),
                            tertiaryAccent.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.52f - driftX * 0.4f, h * 0.96f),
                        radius = w * 0.80f
                    ),
                    radius = w * 0.80f,
                    center = Offset(w * 0.52f - driftX * 0.4f, h * 0.96f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = ChatShapes.Pill,
                        color = Color.White.copy(alpha = 0.06f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.22f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(ChatShapes.Pill)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSwitchCharacterClick()
                            }
                            .testTag("voice_switch_character_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = pulseDot))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = accentColor.copy(alpha = 0.9f),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = character.liveTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xFFEAF0F8)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = stringResource(id = R.string.picker_switch_character),
                                tint = accentColor.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = ChatShapes.Pill,
                            color = Color.White.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.26f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(ChatShapes.Pill)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onOpenHubClick()
                                }
                                .testTag("voice_hub_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "Asistan Merkezi",
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Surface(
                            shape = ChatShapes.Pill,
                            color = Color.White.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.26f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(ChatShapes.Pill)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onMinimizeClick()
                                }
                                .testTag("voice_mini_mode_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureInPictureAlt,
                                    contentDescription = stringResource(id = R.string.mini_mode_title),
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Surface(
                            shape = ChatShapes.Pill,
                            color = Color.White.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.26f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(ChatShapes.Pill)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onOpenRemindersClick()
                                }
                                .testTag("voice_reminders_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Alarm,
                                    contentDescription = stringResource(id = R.string.reminders_title),
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                if (activeReminderCount > 0) {
                                    Text(
                                        text = activeReminderCount.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFFEAF0F8)
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = !actionBannerText.isNullOrBlank(),
                    enter = fadeIn(tween(260)) + slideInVertically { -it / 2 },
                    exit = fadeOut(tween(240)) + slideOutVertically { -it / 2 }
                ) {
                    Surface(
                        shape = ChatShapes.Pill,
                        color = accentColor.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .clickable(onClick = onOpenRemindersClick)
                            .testTag("voice_action_banner")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = actionBannerText.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFEAF0F8)
                            )
                        }
                    }
                }

                DeviceStatusBanners(
                    status = deviceStatus,
                    onOpenWifi = onOpenWifi,
                    onOpenMobileData = onOpenMobileData,
                    onDismissNetwork = onDismissNetworkPrompt,
                    onDismissBattery = onDismissLowBatteryAlert,
                    darkOverlayStyle = true,
                    modifier = Modifier.padding(top = 8.dp)
                )

                BoxWithConstraints(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                ) {
                    val dynamicOrbSize = if (phase == VoicePhase.ERROR) {
                        minOf(maxWidth * 0.56f, 200.dp).coerceAtLeast(160.dp)
                    } else {
                        minOf(maxWidth * 0.90f, 336.dp).coerceAtLeast(220.dp)
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        VoiceOrbView(
                            phase = phase,
                            audioLevel = audioLevel,
                            isMuted = isMuted,
                            auraTheme = auraTheme,
                            character = character,
                            orbSize = dynamicOrbSize,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(
                                    enabled = phase == VoicePhase.SPEAKING || phase == VoicePhase.ERROR
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (phase == VoicePhase.ERROR) onRetryConnect() else onInterruptClick()
                                }
                        )

                        Spacer(modifier = Modifier.height(18.dp))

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
                            transitionSpec = {
                                fadeIn(tween(420, easing = FastOutSlowInEasing)) togetherWith
                                    fadeOut(tween(320, easing = FastOutSlowInEasing))
                            },
                            label = "voice_phase_label"
                        ) { text ->
                            Text(
                                text = text,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    brush = Brush.horizontalGradient(
                                        listOf(accentColor, secondaryAccent, accentColor)
                                    )
                                ),
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        when (phase) {
                            VoicePhase.PERMISSION_DENIED -> {
                                Text(
                                    text = stringResource(id = R.string.voice_phase_permission_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFB8C2D6),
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
                                val errText = errorMessage ?: stringResource(id = R.string.error_unknown)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 175.dp)
                                        .verticalScroll(rememberScrollState()),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    Text(
                                        text = errText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFF3C8CC),
                                        textAlign = TextAlign.Center
                                    )
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(errText))
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        },
                                        modifier = Modifier.testTag("voice_copy_error_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(text = stringResource(id = R.string.action_copy))
                                    }
                                    Button(
                                        onClick = onRetryConnect,
                                        modifier = Modifier.testTag("voice_retry_button")
                                    ) {
                                        Text(text = stringResource(id = R.string.action_retry))
                                    }
                                }
                            }

                            else -> {
                                val displayCaption = when {
                                    phase == VoicePhase.SPEAKING && captionText.isNotBlank() -> captionText
                                    liveTranscript.isNotBlank() -> liveTranscript
                                    captionText.isNotBlank() -> captionText
                                    else -> stringResource(id = R.string.voice_hint_speak)
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(104.dp)
                                        .verticalScroll(rememberScrollState()),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    Text(
                                        text = displayCaption,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (liveTranscript.isNotBlank() || captionText.isNotBlank()) {
                                            Color(0xFFE6ECF7)
                                        } else {
                                            Color(0xFF93A0B8)
                                        },
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isMuted) Color(0xFFEAF0F8) else Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(
                            1.dp,
                            if (isMuted) Color.White.copy(alpha = 0.5f) else accentColor.copy(alpha = 0.22f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(60.dp)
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
                                tint = if (isMuted) DarkBackground else Color(0xFFEAF0F8),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    if (phase == VoicePhase.SPEAKING) {
                        Surface(
                            shape = CircleShape,
                            color = accentColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.30f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(60.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onInterruptClick()
                                }
                                .testTag("voice_interrupt_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Pause,
                                    contentDescription = stringResource(id = R.string.voice_interrupt),
                                    tint = Color(0xFFEAF0F8),
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFBE5A66).copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(60.dp)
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
                                modifier = Modifier.size(26.dp)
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
            phase = VoicePhase.SPEAKING,
            audioLevel = 0.65f,
            isMuted = false,
            liveTranscript = "Merhaba Saliha, nasılsın?",
            captionText = "İyiyim, seni dinliyorum!",
            errorMessage = null,
            onToggleMute = {},
            onInterruptClick = {},
            onRetryConnect = {},
            onRequestPermission = {},
            onClose = {}
        )
    }
}
