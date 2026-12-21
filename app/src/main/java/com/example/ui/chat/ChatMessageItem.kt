package com.example.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.ChatMessage
import com.example.domain.model.MessageRole
import com.example.ui.components.LumenBrandEmblem
import com.example.ui.components.MarkdownRenderer
import com.example.ui.components.ThinkingIndicator
import com.example.ui.theme.ChatShapes
import com.example.ui.theme.LumenTheme

/**
 * Tek bir kullanıcı veya AI mesajını render eder.
 * Kullanıcı mesajı sağda baloncuk, AI yanıtı solda baloncuksuz geniş metin alanıdır.
 */
@Composable
fun ChatMessageItem(
    message: ChatMessage,
    isThinkingPlaceholder: Boolean,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    onRegenerate: (ChatMessage) -> Unit,
    onEdit: (ChatMessage) -> Unit,
    onRetry: (ChatMessage) -> Unit,
    modifier: Modifier = Modifier
) {
    var visible by remember(message.id) { mutableStateOf(false) }
    LaunchedEffect(message.id) { visible = true }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(260)) +
            slideInVertically(
                animationSpec = tween(280),
                initialOffsetY = { it / 4 }
            ),
        modifier = modifier
    ) {
        if (message.role == MessageRole.USER) {
            UserMessageBubble(
                message = message,
                onCopy = { onCopy(message.content) },
                onShare = { onShare(message.content) },
                onEdit = { onEdit(message) }
            )
        } else {
            AssistantMessageBlock(
                message = message,
                isThinkingPlaceholder = isThinkingPlaceholder,
                onCopy = { onCopy(message.content) },
                onShare = { onShare(message.content) },
                onRegenerate = { onRegenerate(message) },
                onRetry = { onRetry(message) }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UserMessageBubble(
    message: ChatMessage,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit
) {
    val lumenColors = LumenTheme.colors
    val haptic = LocalHapticFeedback.current
    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("user_message_${message.id}"),
        horizontalArrangement = Arrangement.End
    ) {
        Box {
            Surface(
                shape = ChatShapes.UserBubble,
                color = lumenColors.userBubble,
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .clip(ChatShapes.UserBubble)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            showMenu = true
                        }
                    )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!message.imageUri.isNullOrBlank()) {
                        AsyncImage(
                            model = message.imageUri,
                            contentDescription = stringResource(id = R.string.chat_attach_image),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = lumenColors.userBubbleText
                    )
                }
            }

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false }
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(id = R.string.action_copy)) },
                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        onCopy()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(id = R.string.action_edit)) },
                    leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        onEdit()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(id = R.string.action_share)) },
                    leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        onShare()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AssistantMessageBlock(
    message: ChatMessage,
    isThinkingPlaceholder: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onRegenerate: () -> Unit,
    onRetry: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var showMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("assistant_message_${message.id}")
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    if (!isThinkingPlaceholder && message.content.isNotBlank()) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showMenu = true
                    }
                }
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // AI başlık satırı
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LumenBrandEmblem(
                size = 24.dp,
                isAnimating = isThinkingPlaceholder || message.isStreaming
            )
            Text(
                text = stringResource(id = R.string.chat_ai_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // İçerik alanı (baloncuksuz geniş alan)
        Box(modifier = Modifier.padding(start = 2.dp)) {
            when {
                isThinkingPlaceholder -> {
                    ThinkingIndicator()
                }

                message.isError -> {
                    ErrorMessageBanner(
                        text = message.content,
                        onRetry = onRetry
                    )
                }

                else -> {
                    MarkdownRenderer(
                        content = message.content,
                        isStreaming = message.isStreaming
                    )
                }
            }

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false }
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(id = R.string.action_copy)) },
                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        onCopy()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(id = R.string.action_regenerate)) },
                    leadingIcon = { Icon(Icons.Outlined.Refresh, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        onRegenerate()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(id = R.string.action_share)) },
                    leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        onShare()
                    }
                )
            }
        }

        // Akış tamamlandığında hızlı işlem ikonları
        if (!isThinkingPlaceholder && !message.isStreaming && !message.isError && message.content.isNotBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.testTag("action_copy_${message.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = stringResource(id = R.string.action_copy),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onRegenerate,
                    modifier = Modifier.testTag("action_regen_${message.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(id = R.string.action_regenerate),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("action_share_${message.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = stringResource(id = R.string.action_share),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorMessageBanner(
    text: String,
    onRetry: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(
                    onClick = onRetry,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("retry_message_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(id = R.string.action_retry))
                }
            }
        }
    }
}
