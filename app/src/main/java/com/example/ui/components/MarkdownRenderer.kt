package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LumenExtendedColors
import com.example.ui.theme.LumenTheme

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class BulletItem(val marker: String, val text: String) : MdBlock
    data class CodeBlock(val language: String, val code: String) : MdBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MdBlock
    data object Divider : MdBlock
}

/**
 * Başlık, liste, tablo, kalın/italik, bağlantı, satır içi kod ve sözdizimi renkli
 * kod bloklarını destekleyen Compose yerel Markdown görüntüleyici.
 */
@Composable
fun MarkdownRenderer(
    content: String,
    isStreaming: Boolean = false,
    modifier: Modifier = Modifier
) {
    val lumenColors = LumenTheme.colors
    val blocks = remember(content) { parseMarkdownBlocks(content) }

    val cursorAlpha by if (isStreaming) {
        rememberInfiniteTransition(label = "cursor_blink").animateFloat(
            initialValue = 1f,
            targetValue = 0.1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 520),
                repeatMode = RepeatMode.Reverse
            ),
            label = "cursor_alpha"
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        blocks.forEachIndexed { index, block ->
            val showCursor = isStreaming && index == blocks.lastIndex
            when (block) {
                is MdBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.headlineSmall
                        2 -> MaterialTheme.typography.titleLarge
                        else -> MaterialTheme.typography.titleMedium
                    }
                    InlineMarkdownText(
                        text = block.text,
                        style = style,
                        lumenColors = lumenColors,
                        showCursor = showCursor,
                        cursorAlpha = cursorAlpha
                    )
                }

                is MdBlock.Paragraph -> {
                    InlineMarkdownText(
                        text = block.text,
                        style = MaterialTheme.typography.bodyLarge,
                        lumenColors = lumenColors,
                        showCursor = showCursor,
                        cursorAlpha = cursorAlpha
                    )
                }

                is MdBlock.BulletItem -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = block.marker,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                brush = lumenColors.accentBrush
                            )
                        )
                        InlineMarkdownText(
                            text = block.text,
                            style = MaterialTheme.typography.bodyLarge,
                            lumenColors = lumenColors,
                            showCursor = showCursor,
                            cursorAlpha = cursorAlpha,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MdBlock.CodeBlock -> {
                    CodeBlockCard(
                        language = block.language,
                        code = block.code
                    )
                }

                is MdBlock.Table -> {
                    MarkdownTable(
                        headers = block.headers,
                        rows = block.rows,
                        lumenColors = lumenColors
                    )
                }

                is MdBlock.Divider -> {
                    HorizontalDivider(
                        color = lumenColors.dividerSubtle,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }
        }

        // Eğer içerik henüz boşsa ama akış aktifse tek başına imleç göster
        if (blocks.isEmpty() && isStreaming) {
            Text(
                text = "▌",
                style = MaterialTheme.typography.bodyLarge.copy(brush = lumenColors.accentBrush),
                modifier = Modifier.alpha(cursorAlpha)
            )
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun InlineMarkdownText(
    text: String,
    style: TextStyle,
    lumenColors: LumenExtendedColors,
    showCursor: Boolean,
    cursorAlpha: Float,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current
    val textColor = MaterialTheme.colorScheme.onSurface
    val linkColor = MaterialTheme.colorScheme.primary
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHigh

    val annotated = remember(text, showCursor, cursorAlpha, textColor, linkColor, codeBg) {
        buildInlineAnnotatedString(
            input = text,
            linkColor = linkColor,
            inlineCodeBg = codeBg,
            inlineCodeColor = lumenColors.syntaxFunction,
            showCursor = showCursor,
            cursorColor = lumenColors.accentMid.copy(alpha = cursorAlpha)
        )
    }

    SelectionContainer(modifier = modifier) {
        val hasLinks = remember(annotated) {
            annotated.getStringAnnotations(tag = "URL", start = 0, end = annotated.length).isNotEmpty()
        }
        if (hasLinks) {
            ClickableText(
                text = annotated,
                style = style.copy(color = textColor),
                onClick = { offset ->
                    annotated.getStringAnnotations(tag = "URL", start = offset, end = offset)
                        .firstOrNull()?.let { annotation ->
                            runCatching { uriHandler.openUri(annotation.item) }
                        }
                }
            )
        } else {
            Text(
                text = annotated,
                style = style,
                color = textColor
            )
        }
    }
}

@Composable
private fun MarkdownTable(
    headers: List<String>,
    rows: List<List<String>>,
    lumenColors: LumenExtendedColors
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, lumenColors.dividerSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            Column(modifier = Modifier.width(IntrinsicSize.Max)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    headers.forEach { header ->
                        Text(
                            text = header.trim(),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .width(150.dp)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
                rows.forEachIndexed { rowIndex, row ->
                    if (rowIndex > 0 || headers.isNotEmpty()) {
                        HorizontalDivider(color = lumenColors.dividerSubtle)
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        headers.indices.forEach { colIndex ->
                            val cell = row.getOrNull(colIndex)?.trim().orEmpty()
                            Text(
                                text = cell,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .width(150.dp)
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun parseMarkdownBlocks(raw: String): List<MdBlock> {
    val lines = raw.replace("\r\n", "\n").split("\n")
    val result = mutableListOf<MdBlock>()
    var i = 0

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        // Fenced code block
        if (trimmed.startsWith("```")) {
            val lang = trimmed.removePrefix("```").trim()
            val codeLines = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                codeLines.add(lines[i])
                i++
            }
            result.add(MdBlock.CodeBlock(lang, codeLines.joinToString("\n")))
            i++
            continue
        }

        // Blank line
        if (trimmed.isEmpty()) {
            i++
            continue
        }

        // Horizontal rule
        if (trimmed == "---" || trimmed == "***") {
            result.add(MdBlock.Divider)
            i++
            continue
        }

        // Markdown table
        if (trimmed.startsWith("|") && i + 1 < lines.size && isTableSeparator(lines[i + 1])) {
            val headers = splitTableRow(trimmed)
            i += 2
            val rows = mutableListOf<List<String>>()
            while (i < lines.size && lines[i].trim().startsWith("|")) {
                rows.add(splitTableRow(lines[i].trim()))
                i++
            }
            result.add(MdBlock.Table(headers, rows))
            continue
        }

        // Heading
        val headingMatch = Regex("^(#{1,3})\\s+(.*)$").find(trimmed)
        if (headingMatch != null) {
            result.add(
                MdBlock.Heading(
                    level = headingMatch.groupValues[1].length,
                    text = headingMatch.groupValues[2]
                )
            )
            i++
            continue
        }

        // Bullet list
        val bulletMatch = Regex("^[-*]\\s+(.*)$").find(trimmed)
        if (bulletMatch != null) {
            result.add(MdBlock.BulletItem("•", bulletMatch.groupValues[1]))
            i++
            continue
        }

        // Numbered list
        val orderedMatch = Regex("^(\\d+\\.)\\s+(.*)$").find(trimmed)
        if (orderedMatch != null) {
            result.add(MdBlock.BulletItem(orderedMatch.groupValues[1], orderedMatch.groupValues[2]))
            i++
            continue
        }

        // Paragraph (combine consecutive plain lines)
        val paraLines = mutableListOf(trimmed)
        i++
        while (i < lines.size) {
            val next = lines[i].trim()
            if (next.isEmpty() || next.startsWith("```") || next.startsWith("#") ||
                next.startsWith("|") || next.startsWith("- ") || next.startsWith("* ") ||
                next == "---" || Regex("^\\d+\\.\\s+").containsMatchIn(next)
            ) {
                break
            }
            paraLines.add(next)
            i++
        }
        result.add(MdBlock.Paragraph(paraLines.joinToString("\n")))
    }

    return result
}

private fun isTableSeparator(line: String): Boolean {
    val t = line.trim()
    return t.startsWith("|") && t.contains("---")
}

private fun splitTableRow(line: String): List<String> =
    line.trim().removePrefix("|").removeSuffix("|").split("|")

private val INLINE_TOKEN_REGEX = Regex(
    """(\*\*(.+?)\*\*)|(\*(.+?)\*)|(`([^`]+)`)|(\[([^\]]+)\]\((https?://[^)]+)\))"""
)

private fun buildInlineAnnotatedString(
    input: String,
    linkColor: androidx.compose.ui.graphics.Color,
    inlineCodeBg: androidx.compose.ui.graphics.Color,
    inlineCodeColor: androidx.compose.ui.graphics.Color,
    showCursor: Boolean,
    cursorColor: androidx.compose.ui.graphics.Color
): AnnotatedString = buildAnnotatedString {
    var lastIndex = 0
    INLINE_TOKEN_REGEX.findAll(input).forEach { match ->
        if (match.range.first > lastIndex) {
            append(input.substring(lastIndex, match.range.first))
        }
        when {
            match.groups[2] != null -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                append(match.groups[2]!!.value)
                pop()
            }
            match.groups[4] != null -> {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                append(match.groups[4]!!.value)
                pop()
            }
            match.groups[6] != null -> {
                pushStyle(
                    SpanStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        background = inlineCodeBg,
                        color = inlineCodeColor
                    )
                )
                append(" ${match.groups[6]!!.value} ")
                pop()
            }
            match.groups[8] != null && match.groups[9] != null -> {
                val url = match.groups[9]!!.value
                pushStringAnnotation(tag = "URL", annotation = url)
                pushStyle(
                    SpanStyle(
                        color = linkColor,
                        textDecoration = TextDecoration.Underline,
                        fontWeight = FontWeight.Medium
                    )
                )
                append(match.groups[8]!!.value)
                pop()
                pop()
            }
        }
        lastIndex = match.range.last + 1
    }
    if (lastIndex < input.length) {
        append(input.substring(lastIndex))
    }
    if (showCursor) {
        pushStyle(SpanStyle(color = cursorColor))
        append(" ▌")
        pop()
    }
}
