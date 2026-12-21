package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Standart MaterialTheme.colorScheme dışında kalan sohbet, kod bloğu, shimmer ve
 * sözdizimi renklendirme token'larını taşıyan değişmez (immutable) renk modeli.
 */
@Immutable
data class LumenExtendedColors(
    val userBubble: Color,
    val userBubbleText: Color,
    val composerBackground: Color,
    val composerBorder: Color,
    val codeBlockBackground: Color,
    val codeBlockHeader: Color,
    val codeBlockBorder: Color,
    val shimmerBase: Color,
    val shimmerHighlight: Color,
    val success: Color,
    val warning: Color,
    val dividerSubtle: Color,
    val syntaxKeyword: Color,
    val syntaxString: Color,
    val syntaxNumber: Color,
    val syntaxComment: Color,
    val syntaxFunction: Color,
    val syntaxType: Color,
    val accentStart: Color = LumenBlue,
    val accentMid: Color = LumenViolet,
    val accentEnd: Color = LumenPink
) {
    /** Gemini tarzı mavi -> mor -> pembe doğrusal gradient fırçası. */
    val accentBrush: Brush
        get() = Brush.linearGradient(colors = listOf(accentStart, accentMid, accentEnd))

    /** Yatay shimmer veya vurgulu çizgiler için yumuşak gradient. */
    val horizontalAccentBrush: Brush
        get() = Brush.horizontalGradient(colors = listOf(accentStart, accentMid, accentEnd))
}

val DarkLumenExtendedColors = LumenExtendedColors(
    userBubble = DarkUserBubble,
    userBubbleText = DarkUserBubbleText,
    composerBackground = DarkComposerBg,
    composerBorder = DarkComposerBorder,
    codeBlockBackground = DarkCodeBg,
    codeBlockHeader = DarkCodeHeader,
    codeBlockBorder = DarkCodeBorder,
    shimmerBase = DarkShimmerBase,
    shimmerHighlight = DarkShimmerHighlight,
    success = LumenEmeraldDark,
    warning = LumenAmberDark,
    dividerSubtle = DarkOutlineVariant,
    syntaxKeyword = DarkSyntaxKeyword,
    syntaxString = DarkSyntaxString,
    syntaxNumber = DarkSyntaxNumber,
    syntaxComment = DarkSyntaxComment,
    syntaxFunction = DarkSyntaxFunction,
    syntaxType = DarkSyntaxType
)

val LightLumenExtendedColors = LumenExtendedColors(
    userBubble = LightUserBubble,
    userBubbleText = LightUserBubbleText,
    composerBackground = LightComposerBg,
    composerBorder = LightComposerBorder,
    codeBlockBackground = LightCodeBg,
    codeBlockHeader = LightCodeHeader,
    codeBlockBorder = LightCodeBorder,
    shimmerBase = LightShimmerBase,
    shimmerHighlight = LightShimmerHighlight,
    success = LumenEmeraldLight,
    warning = LumenAmberLight,
    dividerSubtle = LightOutlineVariant,
    syntaxKeyword = LightSyntaxKeyword,
    syntaxString = LightSyntaxString,
    syntaxNumber = LightSyntaxNumber,
    syntaxComment = LightSyntaxComment,
    syntaxFunction = LightSyntaxFunction,
    syntaxType = LightSyntaxType
)

val LocalLumenColors = staticCompositionLocalOf { DarkLumenExtendedColors }

private const val THEME_ANIM_DURATION_MS = 320

@Composable
fun animateLumenExtendedColors(target: LumenExtendedColors): LumenExtendedColors {
    val spec = tween<Color>(durationMillis = THEME_ANIM_DURATION_MS)
    return LumenExtendedColors(
        userBubble = animateColorAsState(target.userBubble, spec, label = "userBubble").value,
        userBubbleText = animateColorAsState(target.userBubbleText, spec, label = "userBubbleText").value,
        composerBackground = animateColorAsState(target.composerBackground, spec, label = "composerBg").value,
        composerBorder = animateColorAsState(target.composerBorder, spec, label = "composerBorder").value,
        codeBlockBackground = animateColorAsState(target.codeBlockBackground, spec, label = "codeBg").value,
        codeBlockHeader = animateColorAsState(target.codeBlockHeader, spec, label = "codeHeader").value,
        codeBlockBorder = animateColorAsState(target.codeBlockBorder, spec, label = "codeBorder").value,
        shimmerBase = animateColorAsState(target.shimmerBase, spec, label = "shimmerBase").value,
        shimmerHighlight = animateColorAsState(target.shimmerHighlight, spec, label = "shimmerHighlight").value,
        success = animateColorAsState(target.success, spec, label = "success").value,
        warning = animateColorAsState(target.warning, spec, label = "warning").value,
        dividerSubtle = animateColorAsState(target.dividerSubtle, spec, label = "dividerSubtle").value,
        syntaxKeyword = animateColorAsState(target.syntaxKeyword, spec, label = "syntaxKeyword").value,
        syntaxString = animateColorAsState(target.syntaxString, spec, label = "syntaxString").value,
        syntaxNumber = animateColorAsState(target.syntaxNumber, spec, label = "syntaxNumber").value,
        syntaxComment = animateColorAsState(target.syntaxComment, spec, label = "syntaxComment").value,
        syntaxFunction = animateColorAsState(target.syntaxFunction, spec, label = "syntaxFunction").value,
        syntaxType = animateColorAsState(target.syntaxType, spec, label = "syntaxType").value
    )
}
