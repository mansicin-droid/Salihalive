package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ChatShapes
import com.example.ui.theme.CodeTextStyle
import com.example.ui.theme.LumenExtendedColors
import com.example.ui.theme.LumenTheme
import kotlinx.coroutines.delay

/**
 * Dil etiketi, sözdizimi renklendirmesi ve "Kopyala" butonu içeren kod bloğu kartı.
 */
@Composable
fun CodeBlockCard(
    language: String,
    code: String,
    modifier: Modifier = Modifier
) {
    val lumenColors = LumenTheme.colors
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    var copied by remember(code) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    val displayLang = language.trim().ifBlank { "code" }.lowercase()
    val highlighted = remember(code, displayLang, lumenColors.syntaxKeyword) {
        highlightCode(code, displayLang, lumenColors)
    }

    Surface(
        shape = ChatShapes.CodeBlock,
        color = lumenColors.codeBlockBackground,
        border = BorderStroke(1.dp, lumenColors.codeBlockBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("code_block_$displayLang")
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(lumenColors.codeBlockHeader)
                    .padding(start = 14.dp, end = 6.dp, top = 2.dp, bottom = 2.dp)
            ) {
                Text(
                    text = displayLang,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            clipboard.setText(AnnotatedString(code))
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            copied = true
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("copy_code_button")
                ) {
                    AnimatedContent(
                        targetState = copied,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "copy_icon_transition"
                    ) { isCopied ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = stringResource(id = R.string.action_copy),
                                tint = if (isCopied) lumenColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    id = if (isCopied) R.string.chat_copied_code else R.string.action_copy
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isCopied) lumenColors.success else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                SelectionContainer {
                    Text(
                        text = highlighted,
                        style = CodeTextStyle,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

private val KEYWORD_SETS = mapOf(
    "kotlin" to setOf(
        "fun", "val", "var", "class", "object", "interface", "data", "sealed", "enum",
        "suspend", "return", "if", "else", "when", "for", "while", "in", "is", "as",
        "private", "public", "internal", "override", "import", "package", "true", "false",
        "null", "try", "catch", "finally", "emit", "launch", "async", "await", "by"
    ),
    "python" to setOf(
        "def", "class", "return", "if", "elif", "else", "for", "while", "in", "is", "not",
        "and", "or", "import", "from", "as", "async", "await", "True", "False", "None",
        "try", "except", "finally", "with", "yield", "lambda", "pass"
    ),
    "js" to setOf(
        "function", "const", "let", "var", "return", "if", "else", "for", "while", "class",
        "import", "export", "default", "async", "await", "true", "false", "null", "undefined",
        "try", "catch", "new", "this"
    ),
    "sql" to setOf(
        "SELECT", "FROM", "WHERE", "INSERT", "INTO", "VALUES", "UPDATE", "SET", "DELETE",
        "CREATE", "TABLE", "ORDER", "BY", "DESC", "ASC", "LIMIT", "JOIN", "ON", "AND", "OR",
        "PRIMARY", "KEY", "NOT", "NULL", "TEXT", "INTEGER"
    )
)

private fun highlightCode(
    code: String,
    language: String,
    colors: LumenExtendedColors
): AnnotatedString = buildAnnotatedString {
    val keywords = when (language) {
        "kt", "kotlin" -> KEYWORD_SETS["kotlin"]
        "py", "python" -> KEYWORD_SETS["python"]
        "js", "javascript", "ts", "typescript" -> KEYWORD_SETS["js"]
        "sql" -> KEYWORD_SETS["sql"]
        else -> KEYWORD_SETS["kotlin"]
    }.orEmpty()

    append(code)

    // Yorum satırlarını renklendir
    Regex("(//.*|#.*|/\\*[\\s\\S]*?\\*/)").findAll(code).forEach { match ->
        addStyle(
            style = SpanStyle(color = colors.syntaxComment),
            start = match.range.first,
            end = match.range.last + 1
        )
    }

    // String literallerini renklendir
    Regex("\"([^\"\\\\]|\\\\.)*\"|'([^'\\\\]|\\\\.)*'").findAll(code).forEach { match ->
        addStyle(
            style = SpanStyle(color = colors.syntaxString),
            start = match.range.first,
            end = match.range.last + 1
        )
    }

    // Sayıları renklendir
    Regex("\\b\\d+(\\.\\d+)?[fFL]?\\b").findAll(code).forEach { match ->
        addStyle(
            style = SpanStyle(color = colors.syntaxNumber),
            start = match.range.first,
            end = match.range.last + 1
        )
    }

    // Tip isimlerini renklendir (PascalCase)
    Regex("\\b[A-Z][a-zA-Z0-9_]*\\b").findAll(code).forEach { match ->
        if (match.value !in keywords) {
            addStyle(
                style = SpanStyle(color = colors.syntaxType),
                start = match.range.first,
                end = match.range.last + 1
            )
        }
    }

    // Fonksiyon çağrılarını ve tanımlarını renklendir
    Regex("\\b([a-z_][a-zA-Z0-9_]*)\\s*(?=\\()").findAll(code).forEach { match ->
        val group = match.groups[1] ?: return@forEach
        if (group.value !in keywords) {
            addStyle(
                style = SpanStyle(color = colors.syntaxFunction),
                start = group.range.first,
                end = group.range.last + 1
            )
        }
    }

    // Anahtar kelimeleri renklendir
    if (keywords.isNotEmpty()) {
        val kwRegex = Regex("\\b(${keywords.joinToString("|") { Regex.escape(it) }})\\b")
        kwRegex.findAll(code).forEach { match ->
            addStyle(
                style = SpanStyle(color = colors.syntaxKeyword),
                start = match.range.first,
                end = match.range.last + 1
            )
        }
    }
}
