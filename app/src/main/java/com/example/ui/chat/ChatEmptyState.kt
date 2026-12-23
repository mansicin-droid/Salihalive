package com.example.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AssistantCharacter
import com.example.domain.model.SuggestionIconType
import com.example.domain.model.SuggestionPrompt
import com.example.ui.components.LumenBrandEmblem
import com.example.ui.theme.ChatShapes
import com.example.ui.theme.LumenBlue
import com.example.ui.theme.LumenPink
import com.example.ui.theme.LumenTheme
import com.example.ui.theme.LumenViolet

/**
 * Boş sohbet durumunda gösterilen Gemini tarzı karşılama alanı ve 4 öneri kartı.
 */
@Composable
fun ChatEmptyState(
    suggestions: List<SuggestionPrompt>,
    onSuggestionClick: (String) -> Unit,
    onLoadDemoClick: () -> Unit,
    character: AssistantCharacter = AssistantCharacter.SALIHA,
    modifier: Modifier = Modifier
) {
    val lumenColors = LumenTheme.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp)
            .testTag("chat_empty_state"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        LumenBrandEmblem(
            size = 48.dp,
            isAnimating = false,
            contentDescription = stringResource(id = R.string.app_logo_content_description)
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = if (character == AssistantCharacter.YUSUF) {
                "Merhaba, ben Yusuf!"
            } else {
                stringResource(id = R.string.chat_empty_greeting)
            },
            style = MaterialTheme.typography.headlineLarge.copy(
                brush = lumenColors.accentBrush
            ),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (character == AssistantCharacter.YUSUF) {
                "Beni baban Uğur ve annen Fatma yaptı. Onlar sizi çok seviyor! Bugün ne yapalım?"
            } else {
                stringResource(id = R.string.chat_empty_subtitle)
            },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(28.dp))

        // 2x2 öneri kartı ızgarası
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            suggestions.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowItems.forEach { item ->
                        val promptText = stringResource(id = item.promptRes)
                        SuggestionCard(
                            item = item,
                            onClick = { onSuggestionClick(promptText) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Surface(
            shape = ChatShapes.Pill,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, lumenColors.dividerSubtle),
            modifier = Modifier
                .clip(ChatShapes.Pill)
                .clickable(onClick = onLoadDemoClick)
                .testTag("load_demo_chat_button")
        ) {
            Text(
                text = stringResource(id = R.string.chat_load_demo),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
            )
        }
    }
}

@Composable
private fun SuggestionCard(
    item: SuggestionPrompt,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lumenColors = LumenTheme.colors
    val (icon, tint) = iconAndTintFor(item.iconType)

    Surface(
        shape = ChatShapes.SuggestionCard,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, lumenColors.dividerSubtle),
        modifier = modifier
            .clip(ChatShapes.SuggestionCard)
            .clickable(onClick = onClick)
            .testTag("suggestion_card_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = stringResource(id = item.titleRes),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(id = item.subtitleRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun iconAndTintFor(type: SuggestionIconType): Pair<ImageVector, androidx.compose.ui.graphics.Color> =
    when (type) {
        SuggestionIconType.CODE -> Icons.Outlined.Code to LumenBlue
        SuggestionIconType.COMPARE -> Icons.Outlined.TableChart to LumenViolet
        SuggestionIconType.ARCHITECTURE -> Icons.Outlined.AccountTree to LumenPink
        SuggestionIconType.WRITE -> Icons.Outlined.EditNote to LumenBlue
    }
