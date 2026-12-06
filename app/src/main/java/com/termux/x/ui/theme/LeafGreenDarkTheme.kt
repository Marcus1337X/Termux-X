package com.termux.x.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily

/**
 * 现代亮阶哑光灰 × Warp 终端 × iOS 立体质感色板：
 * - 明亮通透的哑光灰阶（主底 #202328 -> 分组卡片 #2A2E36 -> 立体浮层 #323741 -> One Dark 护眼编辑器 #282C34）；
 * - 立体光泽依靠顶部柔光高光边与垂直微渐变构建，告别扁平与廉价彩框；
 * - 字体分离：UI 界面使用现代无衬线（UiFontFamily），终端与代码正文使用等宽（FontFamily.Monospace）。
 */
object LeafGreenDarkColors {
    // 亮阶哑光灰四层表面体系（不压抑、立体分明）
    val TerminalBackground = Color(0xFF202328)       // 主画布（明亮哑光深灰，告别死黑）
    val InputBackground = Color(0xFF1A1D22)          // 凹槽 / 搜索栏 / 导航底槽
    val ElevatedSurface = Color(0xFF282C34)          // 底部弹窗 / 半屏面板（通透立体）
    val SurfaceContainer = Color(0xFF2E333D)         // 分组卡片 / 激活胶囊 / 按钮面
    val SurfaceTopHighlight = Color(0xFF383E4A)      // 立体表面顶部微亮渐变色
    val SurfaceBorder = Color(0xFF424957)            // 柔和结构描边

    // 立体微光边与分割线
    val SpecularTopRim = Color(0x2EFFFFFF)           // 18% 顶部高光倒角边
    val SpecularBottomRim = Color(0x14000000)        // 底部微暗深度边
    val HairlineSeparator = Color(0x16FFFFFF)        // iOS 极细内分割线

    // 编辑器专用 One Dark 护眼色板
    val EditorBackground = Color(0xFF282C34)         // 经典 One Dark 护眼编辑画布
    val EditorGutterBackground = Color(0xFF23272F)   // 略深一级行号槽
    val EditorBarBackground = Color(0xFF20232A)      // 编辑器顶底栏

    // 核心交互与终端语义色（低饱和克制，不刺眼）
    val PrimaryGreen = Color(0xFF68A8FF)             // 现代柔和冰蓝（焦点/开关/选中）
    val InputBorder = Color(0xFF5A8FD8)              // 输入焦点柔和描边
    val CommandHighlight = Color(0xFF7EE0A6)         // 清透终端薄荷绿（命令/保存/成功）
    val InputCursor = Color(0xFF7EE0A6)              // 光标

    // 精致双层图标语义色
    val AccentBlue = Color(0xFF68A8FF)               // 焦点 / 交互蓝
    val AccentGreen = Color(0xFF7EE0A6)              // 终端绿 / 成功
    val AccentAmber = Color(0xFFF0BC68)              // 立体文件夹暖金
    val AccentAmberDeep = Color(0xFFC98F3B)          // 立体文件夹背板深金
    val AccentPurple = Color(0xFF9F8FFF)             // 立体项目目录柔紫
    val AccentPurpleDeep = Color(0xFF6E5ED4)         // 立体项目目录背板深紫
    val AccentCyan = Color(0xFF8CC8F5)               // 文档/代码浅天青
    val AccentSilver = Color(0xFFDCE3EE)             // 立体银白纸张高光

    // 危险与错误语义
    val DangerFill = Color(0xFF442830)
    val DangerAccent = Color(0xFFFF7A8A)
    val DangerBorder = Color(0xFFFF7A8A).copy(alpha = 0.45f)

    // 虚拟键盘 3D 键帽色板（CNC 哑光铝键帽感）
    val KeyWell = Color(0xFF16181D)
    val KeyBorderIdle = Color(0xFF444B59)
    val KeyTopHighlight = Color(0xFF5D6678)
    val KeyActiveSurface = Color(0xFF2E3D54)
    val KeyPressedSurface = Color(0xFF3A4E6C)

    // 文字层级
    val TextPrimary = Color(0xFFF2F5FA)
    val TextSecondary = Color(0xFF9BA4B5)

    // 统一现代 UI 字体（与终端等宽字体分离，立刻提升 iOS 精致度）
    val UiFontFamily = FontFamily.SansSerif
}

private val ModernSlateColorScheme = darkColorScheme(
    primary = LeafGreenDarkColors.AccentBlue,
    onPrimary = Color(0xFF0E1624),
    secondary = LeafGreenDarkColors.AccentGreen,
    onSecondary = Color(0xFF0E1A14),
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

private val AppTypography = Typography(
    bodyMedium = TextStyle(
        fontFamily = LeafGreenDarkColors.UiFontFamily,
        color = LeafGreenDarkColors.TextPrimary,
    ),
    titleMedium = TextStyle(
        fontFamily = LeafGreenDarkColors.UiFontFamily,
        color = LeafGreenDarkColors.TextPrimary,
    ),
)

@Composable
fun TermuxXTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ModernSlateColorScheme,
        typography = AppTypography,
        content = content,
    )
}
