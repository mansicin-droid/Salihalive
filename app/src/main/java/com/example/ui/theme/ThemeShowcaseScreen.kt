package com.example.ui.theme

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ThemeMode

/**
 * Aşama 2 tema, renk paleti, şekil ve tipografi ölçeğini canlı olarak test etmeye yarayan vitrin ekranı.
 */
@Composable
fun ThemeShowcaseScreen(
    selectedTheme: ThemeMode,
    fontScale: Float,
    onThemeSelected: (ThemeMode) -> Unit,
    onFontScaleSelected: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val lumenColors = LumenTheme.colors
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag("theme_showcase_root"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Üst rozet ve başlık
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = ChatShapes.Pill,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, lumenColors.dividerSubtle)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(lumenColors.accentBrush)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(id = R.string.stage_two_badge),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Text(
                    text = stringResource(id = R.string.stage_two_title),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        brush = lumenColors.accentBrush
                    )
                )

                Text(
                    text = stringResource(id = R.string.stage_two_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Tema seçici
            SectionCard(title = stringResource(id = R.string.theme_section_mode)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeModeChip(
                        label = stringResource(id = R.string.theme_dark),
                        selected = selectedTheme == ThemeMode.DARK,
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.DarkMode,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = { onThemeSelected(ThemeMode.DARK) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_chip_dark")
                    )
                    ThemeModeChip(
                        label = stringResource(id = R.string.theme_light),
                        selected = selectedTheme == ThemeMode.LIGHT,
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.LightMode,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = { onThemeSelected(ThemeMode.LIGHT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_chip_light")
                    )
                    ThemeModeChip(
                        label = stringResource(id = R.string.theme_system),
                        selected = selectedTheme == ThemeMode.SYSTEM,
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.SettingsBrightness,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = { onThemeSelected(ThemeMode.SYSTEM) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_chip_system")
                    )
                }
            }

            // Yazı boyutu seçici
            SectionCard(title = stringResource(id = R.string.theme_section_font_size)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val options = listOf(
                        0.9f to R.string.font_size_compact,
                        1.0f to R.string.font_size_normal,
                        1.15f to R.string.font_size_large
                    )
                    options.forEach { (scale, labelRes) ->
                        FilterChip(
                            selected = fontScale == scale,
                            onClick = { onFontScaleSelected(scale) },
                            label = {
                                Text(
                                    text = stringResource(id = labelRes),
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("font_scale_chip_$labelRes")
                        )
                    }
                }
            }

            // Renk ve gradient paleti
            SectionCard(title = stringResource(id = R.string.theme_section_palette)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(lumenColors.horizontalAccentBrush)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ColorSwatch(
                            label = "Primary",
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        ColorSwatch(
                            label = "Success",
                            color = lumenColors.success,
                            modifier = Modifier.weight(1f)
                        )
                        ColorSwatch(
                            label = "Warning",
                            color = lumenColors.warning,
                            modifier = Modifier.weight(1f)
                        )
                        ColorSwatch(
                            label = "Error",
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Örnek sohbet ve kod bloğu önizlemesi
            SectionCard(title = stringResource(id = R.string.theme_section_preview)) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Surface(
                            shape = ChatShapes.UserBubble,
                            color = lumenColors.userBubble
                        ) {
                            Text(
                                text = stringResource(id = R.string.theme_sample_user_msg),
                                style = MaterialTheme.typography.bodyLarge,
                                color = lumenColors.userBubbleText,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(lumenColors.accentBrush)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = stringResource(id = R.string.theme_sample_ai_msg),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Kod bloğu sözdizimi renkleri önizlemesi
                    Surface(
                        shape = ChatShapes.CodeBlock,
                        color = lumenColors.codeBlockBackground,
                        border = BorderStroke(1.dp, lumenColors.codeBlockBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(lumenColors.codeBlockHeader)
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = stringResource(id = R.string.theme_sample_code_lang),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = buildHighlightedSample(lumenColors),
                                style = CodeTextStyle,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }

            // Sıradaki aşama ipucu
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(id = R.string.stage_two_next_hint),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, LumenTheme.colors.dividerSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            content()
        }
    }
}

@Composable
private fun ThemeModeChip(
    label: String,
    selected: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = icon,
        label = { Text(text = label, maxLines = 1) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        modifier = modifier
    )
}

@Composable
private fun ColorSwatch(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .clip(MaterialTheme.shapes.small)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

private fun buildHighlightedSample(colors: LumenExtendedColors) = buildAnnotatedString {
    withStyle(SpanStyle(color = colors.syntaxComment)) {
        append("// Lumen SSE akışı\n")
    }
    withStyle(SpanStyle(color = colors.syntaxKeyword)) {
        append("suspend fun ")
    }
    withStyle(SpanStyle(color = colors.syntaxFunction)) {
        append("streamChat")
    }
    append("(")
    append("prompt: ")
    withStyle(SpanStyle(color = colors.syntaxType)) {
        append("String")
    }
    append(") {\n    ")
    withStyle(SpanStyle(color = colors.syntaxKeyword)) {
        append("val ")
    }
    append("temp = ")
    withStyle(SpanStyle(color = colors.syntaxNumber)) {
        append("0.7f")
    }
    append("\n    emit(")
    withStyle(SpanStyle(color = colors.syntaxString)) {
        append("\"Merhaba!\"")
    }
    append(")\n}")
}

@Preview(showBackground = true, name = "Lumen Dark")
@Composable
private fun ThemeShowcaseDarkPreview() {
    LumenTheme(themeMode = ThemeMode.DARK) {
        Surface(modifier = Modifier.fillMaxSize()) {
            ThemeShowcaseScreen(
                selectedTheme = ThemeMode.DARK,
                fontScale = 1f,
                onThemeSelected = {},
                onFontScaleSelected = {}
            )
        }
    }
}

@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO,
    name = "Lumen Light"
)
@Composable
private fun ThemeShowcaseLightPreview() {
    LumenTheme(themeMode = ThemeMode.LIGHT) {
        Surface(modifier = Modifier.fillMaxSize()) {
            ThemeShowcaseScreen(
                selectedTheme = ThemeMode.LIGHT,
                fontScale = 1f,
                onThemeSelected = {},
                onFontScaleSelected = {}
            )
        }
    }
}
