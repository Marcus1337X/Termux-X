package com.termux.x.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily

/**
 * 「星夜终端 · Tokyo Slate」现代终端与护眼编辑器多语义色板：
 * - 告别压抑死黑，采用通透四层石板蓝灰明度体系（主画布 -> 卡片/栏位 -> 浮层弹窗 -> One Dark 级编辑器画布）；
 * - 保留终端绿作为命令与光标灵魂，引入现代雾蓝、暖琥珀、柔靛紫、天青蓝与珊瑚红实现清晰语义分工。
 */
object LeafGreenDarkColors {
    // 四层通透深石板表面体系
    val TerminalBackground = Color(0xFF1A1E26)       // 主画布 / 终端背景（告别死黑）
    val InputBackground = Color(0xFF1E232D)          // 输入框 / 导航底槽（微凹层次）
    val ElevatedSurface = Color(0xFF212632)          // 底部弹窗 / 半屏面板（柔和抬升）
    val SurfaceContainer = Color(0xFF282E3D)         // 卡片 / 胶囊激活 / 键帽表面
    val SurfaceBorder = Color(0xFF363E52)            // 柔和结构描边

    // 编辑器专用护眼色板（类 One Dark 舒适观感）
    val EditorBackground = Color(0xFF262B35)         // 护眼深灰蓝编辑画布
    val EditorGutterBackground = Color(0xFF20242D)   // 略深一级行号槽
    val EditorBarBackground = Color(0xFF1E222B)      // 编辑器顶栏与底栏

    // 核心交互与终端语义色
    val PrimaryGreen = Color(0xFF7AA2F7)             // 主交互激活边框（现代雾蓝）
    val InputBorder = Color(0xFF5D7EC4)              // 输入框与胶囊焦点描边
    val CommandHighlight = Color(0xFF9ECE6A)         // 终端命令与高亮（清透终端绿）
    val InputCursor = Color(0xFF9ECE6A)              // 终端与编辑器光标（终端绿）

    // 扩展多语义点缀色（各司其职，克制不花哨）
    val AccentBlue = Color(0xFF7AA2F7)               // 交互焦点 / 链接 / 导航高亮
    val AccentGreen = Color(0xFF9ECE6A)              // 成功 / 终端 / 保存状态
    val AccentAmber = Color(0xFFE0AF68)              // 普通文件夹 / 目录 / 警告
    val AccentPurple = Color(0xFFBB9AF7)             // 项目存储 / 项目目录 / 代码模块
    val AccentCyan = Color(0xFF7DCFFF)               // 文本文件 / 便签 / 辅助信息

    // 危险与错误语义
    val DangerFill = Color(0xFF3A232D)
    val DangerAccent = Color(0xFFF7768E)
    val DangerBorder = Color(0xFFF7768E).copy(alpha = 0.52f)

    // 虚拟键盘 3D 键帽色板
    val KeyWell = Color(0xFF12161E)
    val KeyBorderIdle = Color(0xFF3A4256)
    val KeyTopHighlight = Color(0xFF4F5A75)
    val KeyActiveSurface = Color(0xFF29354D)
    val KeyPressedSurface = Color(0xFF344566)

    // 文字层级（冷柔象牙白 + 清晰灰蓝次文）
    val TextPrimary = Color(0xFFE6EDF7)
    val TextSecondary = Color(0xFF8C97AE)
}

private val TokyoSlateColorScheme = darkColorScheme(
    primary = LeafGreenDarkColors.AccentBlue,
    onPrimary = LeafGreenDarkColors.TerminalBackground,
    secondary = LeafGreenDarkColors.AccentGreen,
    onSecondary = LeafGreenDarkColors.TerminalBackground,
    tertiary = LeafGreenDarkColors.AccentPurple,
    background = LeafGreenDarkColors.TerminalBackground,
    onBackground = LeafGreenDarkColors.TextPrimary,
    surface = LeafGreenDarkColors.SurfaceContainer,
    onSurface = LeafGreenDarkColors.TextPrimary,
    surfaceVariant = LeafGreenDarkColors.InputBackground,
    onSurfaceVariant = LeafGreenDarkColors.TextSecondary,
    outline = LeafGreenDarkColors.SurfaceBorder,
    error = LeafGreenDarkColors.DangerAccent,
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
        colorScheme = TokyoSlateColorScheme,
        typography = TerminalTypography,
        content = content,
    )
}
