package com.termux.x.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily

/**
 * 官方 Tokyo Night (Default / Night) × iOS 立体质感色板：
 * - 色值取自官方 tokyonight.nvim / tokyo-night-vscode-theme（night + storm 层级）；
 * - 主画布 #1A1B26 -> 凹槽 #16161E -> 浮层 #1F2335 -> 分组卡片 #24283B -> 顶高光 #292E42；
 * - 立体光泽依靠顶部柔光倒角高光边与垂直微渐变构建，配合官方蓝/青/绿/紫/金/粉红语义色。
 */
object LeafGreenDarkColors {
    // 官方 Tokyo Night 四层表面体系
    val TerminalBackground = Color(0xFF1A1B26)       // bg：主画布 / 终端背景
    val InputBackground = Color(0xFF16161E)          // bg_dark：凹槽 / 搜索栏 / 导航底槽
    val ElevatedSurface = Color(0xFF1F2335)          // storm.bg_dark：底部弹窗 / 半屏面板
    val SurfaceContainer = Color(0xFF24283B)         // storm.bg：分组卡片 / 激活胶囊 / 按钮面
    val SurfaceTopHighlight = Color(0xFF292E42)      // bg_highlight：立体表面顶部微亮渐变色
    val SurfaceBorder = Color(0xFF3B4261)            // fg_gutter：柔和结构描边

    // 立体组件复用渐变色阶（基于 Tokyo Night Indigo-Slate）
    val SheetTopHighlight = Color(0xFF272C42)        // 弹窗面板顶部高光
    val CardTopHighlight = Color(0xFF292E42)         // 分组卡片顶部微亮（bg_highlight）
    val CardBottom = Color(0xFF222638)               // 分组卡片底部稳重色
    val CapsuleTopHighlight = Color(0xFF2D334A)      // 底部悬浮胶囊顶部
    val CapsuleBottom = Color(0xFF222638)            // 底部悬浮胶囊底部
    val CapsuleSliderTop = Color(0xFF38405C)         // 胶囊选中滑块顶部
    val CapsuleSliderBottom = Color(0xFF2B3148)      // 胶囊选中滑块底部
    val SelectedCardTop = Color(0xFF2F3E64)          // 选中项顶部（向 blue7 过渡）
    val SelectedCardBottom = Color(0xFF25314F)       // 选中项底部
    val PrimaryButtonTop = Color(0xFF3D59A1)         // 主操作按钮顶部（官方 blue0）
    val PrimaryButtonBottom = Color(0xFF314780)      // 主操作按钮底部
    val PrimaryButtonText = Color(0xFFC0CAF5)        // 主操作按钮文字（官方 fg）
    val DangerButtonTop = Color(0xFF542939)          // 危险操作按钮顶部
    val FloatingButtonTop = Color(0xFF343B54)        // 右下角悬浮按钮顶部
    val FloatingButtonBottom = Color(0xFF262B40)     // 右下角悬浮按钮底部

    // 立体微光边与分割线
    val SpecularTopRim = Color(0x2EC0CAF5)           // 带轻微冷蓝调的 18% 顶部高光倒角边
    val SpecularBottomRim = Color(0x1C000000)        // 底部微暗深度边
    val HairlineSeparator = Color(0x18C0CAF5)        // iOS 极细内分割线

    // 编辑器专用官方 Tokyo Night 画布
    val EditorBackground = Color(0xFF1A1B26)         // 官方 bg
    val EditorGutterBackground = Color(0xFF16161E)   // 官方 bg_dark 行号槽
    val EditorBarBackground = Color(0xFF16161E)      // 官方 bg_dark 顶底栏

    // 核心交互与终端语义色（纯正 Tokyo Night 蓝青体系，彻底告别蓝绿混搭）
    val PrimaryGreen = Color(0xFF7AA2F7)             // blue：主交互 / 焦点 / 开关 / 选中
    val InputBorder = Color(0xFF3D59A1)              // blue0：输入焦点描边
    val CommandHighlight = Color(0xFF7DCFFF)         // cyan：高亮前景 / 选中文本 / 图标高光
    val InputCursor = Color(0xFF7AA2F7)              // blue：光标

    // 精致双层图标语义色（官方色号）
    val AccentBlue = Color(0xFF7AA2F7)               // blue
    val AccentGreen = Color(0xFF9ECE6A)              // green
    val AccentAmber = Color(0xFFE0AF68)              // yellow：立体文件夹暖金
    val AccentAmberDeep = Color(0xFFB38646)          // 文件夹背板深金
    val AccentPurple = Color(0xFFBB9AF7)             // magenta：立体项目目录柔紫
    val AccentPurpleDeep = Color(0xFF9D7CD8)         // purple：项目目录背板深紫
    val AccentCyan = Color(0xFF7DCFFF)               // cyan：文档 / 代码浅天青
    val AccentSilver = Color(0xFFC0CAF5)             // fg：立体银白纸张高光

    // 危险与错误语义（官方 red）
    val DangerFill = Color(0xFF3B2230)
    val DangerAccent = Color(0xFFF7768E)
    val DangerBorder = Color(0xFFF7768E).copy(alpha = 0.45f)

    // 虚拟键盘 3D 键帽色板（Tokyo Night CNC 键帽）
    val KeyWell = Color(0xFF15161E)                  // 官方终端外框深底
    val KeyBorderIdle = Color(0xFF3B4261)            // fg_gutter
    val KeyTopHighlight = Color(0xFF545C7E)          // dark3
    val KeyActiveSurface = Color(0xFF292E42)         // bg_highlight
    val KeyPressedSurface = Color(0xFF394B70)        // blue7

    // 文字层级（官方 fg / fg_dark）
    val TextPrimary = Color(0xFFC0CAF5)
    val TextSecondary = Color(0xFFA9B1D6)

    // 统一现代 UI 字体（与终端等宽字体分离，提升 iOS 精致度）
    val UiFontFamily = FontFamily.SansSerif
}

private val ModernSlateColorScheme = darkColorScheme(
    primary = LeafGreenDarkColors.AccentBlue,
    onPrimary = Color(0xFF15161E),
    secondary = LeafGreenDarkColors.AccentCyan,
    onSecondary = Color(0xFF15161E),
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
