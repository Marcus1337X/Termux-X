package com.termux.x.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily

/**
 * Leaf Green Dark（暗夜叶绿）主题色板，严格遵循 Terminal-UI.md 规范。
 */
object LeafGreenDarkColors {
    val TerminalBackground = Color(0xFF141614)
    val TitleBarBackground = Color(0xFF272C24)
    val PrimaryGreen = Color(0xFF8CB53F)
    val TerminalIcon = Color(0xFF8CB53F)
    val WindowBorder = Color(0xFF8CB53F)
    val BannerDivider = Color(0xFF8CB53F)
    val InputBorder = Color(0xFF8CB53F)
    val InputBackground = Color(0xFF141614)
    val CommandHighlight = Color(0xFFB3DF71)
    val InputCursor = Color(0xFF93C54E)
    val TextPrimary = Color(0xFFF5F2E8)
    val TextSecondary = Color(0xFF929B90)
}

private val LeafGreenDarkColorScheme = darkColorScheme(
    primary = LeafGreenDarkColors.PrimaryGreen,
    onPrimary = LeafGreenDarkColors.TerminalBackground,
    background = LeafGreenDarkColors.TerminalBackground,
    onBackground = LeafGreenDarkColors.TextPrimary,
    surface = LeafGreenDarkColors.TitleBarBackground,
    onSurface = LeafGreenDarkColors.TextPrimary,
    surfaceVariant = LeafGreenDarkColors.InputBackground,
    onSurfaceVariant = LeafGreenDarkColors.TextSecondary,
    outline = LeafGreenDarkColors.WindowBorder,
)

private val TerminalTypography = Typography(
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        color = LeafGreenDarkColors.TextPrimary,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        color = LeafGreenDarkColors.TextPrimary,
    ),
)

@Composable
fun TermuxXTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LeafGreenDarkColorScheme,
        typography = TerminalTypography,
        content = content,
    )
}
