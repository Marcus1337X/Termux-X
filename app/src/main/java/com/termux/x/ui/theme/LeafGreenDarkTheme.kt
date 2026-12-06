package com.termux.x.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily

/**
 * 严格基于 ui/Tokyo_Night_Color_Palette.md 的 12 色官方设计体系（方案 A + 样式 1）：
 * 1. 主题主色 #1A1B26   2. 主题副色 #7AA2F7   3. 前景文字 #C0CAF5   4. 次级文字 #A9B1D6
 * 5. 弱化文字 #565F89   6. 次级背景 #24283B   7. 悬停背景 #292E42   8. 边框分割 #414868
 * 9. 成功颜色 #9ECE6A  10. 警告颜色 #E0AF68  11. 错误颜色 #F7768E  12. 特殊强调 #BB9AF7
 */
object LeafGreenDarkColors {
    // 核心 12 色表面与边框层级
    val TerminalBackground = Color(0xFF1A1B26)       // 主题主色：主画布 / 终端 / 编辑器底
    val InputBackground = Color(0xFF1A1B26)          // 凹陷搜索槽 / 输入槽（与 #24283B 卡片拉开景深）
    val ElevatedSurface = Color(0xFF24283B)          // 次级背景：底部弹窗 / 半屏面板
    val SurfaceContainer = Color(0xFF24283B)         // 次级背景：iOS 分组卡片 / 悬浮胶囊
    val SurfaceTopHighlight = Color(0xFF292E42)      // 悬停背景：样式 1 立体表面顶部微亮色
    val SurfaceBorder = Color(0xFF414868)            // 边框分割：卡片/输入槽/键帽结构边

    // 样式 1 立体渐变与方案 A 按钮语义映射（严格收敛于 12 色）
    val SheetTopHighlight = Color(0xFF292E42)        // 弹窗面板顶部微亮
    val CardTopHighlight = Color(0xFF292E42)         // 分组卡片顶部微亮
    val CardBottom = Color(0xFF24283B)               // 分组卡片底部主面
    val CapsuleTopHighlight = Color(0xFF292E42)      // 底部悬浮胶囊顶部
    val CapsuleBottom = Color(0xFF24283B)            // 底部悬浮胶囊底部
    val CapsuleSliderTop = Color(0xFF292E42)         // 胶囊激活滑块顶部
    val CapsuleSliderBottom = Color(0xFF24283B)      // 胶囊激活滑块底部
    val SelectedCardTop = Color(0xFF292E42)          // 选中项顶部反馈面
    val SelectedCardBottom = Color(0xFF24283B)       // 选中项底部面
    val PrimaryButtonTop = Color(0xFF292E42)         // 方案 A：精致柔和暗面顶
    val PrimaryButtonBottom = Color(0xFF24283B)      // 方案 A：精致柔和暗面底
    val PrimaryButtonText = Color(0xFF7AA2F7)        // 方案 A：主题副色高亮字与描边
    val DangerButtonTop = Color(0xFF292E42)          // 方案 A：危险暗面顶（叠加错误色微光）
    val FloatingButtonTop = Color(0xFF292E42)        // 右下角悬浮按钮顶部
    val FloatingButtonBottom = Color(0xFF24283B)     // 右下角悬浮按钮底部

    // 样式 1 顶部柔光倒角高光边与分割线
    val SpecularTopRim = Color(0xFFC0CAF5).copy(alpha = 0.18f)    // 18% 前景色顶部高光倒角
    val SpecularBottomRim = Color(0xFF414868).copy(alpha = 0.85f) // 底部/侧边 #414868 稳固结构边
    val HairlineSeparator = Color(0xFF414868).copy(alpha = 0.45f) // iOS 极细内分割线

    // 代码编辑器画布（严格 12 色）
    val EditorBackground = Color(0xFF1A1B26)         // 主题主色
    val EditorGutterBackground = Color(0xFF24283B)   // 次级背景行号槽
    val EditorBarBackground = Color(0xFF24283B)      // 次级背景顶底栏

    // 核心交互与终端语义色（唯一主交互色 #7AA2F7）
    val PrimaryGreen = Color(0xFF7AA2F7)             // 主题副色：焦点 / 开关 / 选中 / 激活
    val InputBorder = Color(0xFF7AA2F7)              // 主题副色：输入框聚焦描边
    val CommandHighlight = Color(0xFF7AA2F7)         // 主题副色：交互高亮前景
    val InputCursor = Color(0xFF7AA2F7)              // 主题副色：终端与编辑器光标

    // 语义功能色（严守成功 / 警告 / 错误 / 特殊强调边界）
    val AccentBlue = Color(0xFF7AA2F7)               // 主题副色
    val AccentGreen = Color(0xFF9ECE6A)              // 成功颜色：正向反馈 / 在线状态 / 字符串
    val AccentAmber = Color(0xFFE0AF68)              // 警告颜色：提醒 / 未保存 / 文件夹与便签
    val AccentAmberDeep = Color(0xFFE0AF68).copy(alpha = 0.72f)
    val AccentPurple = Color(0xFFBB9AF7)             // 特殊强调：项目存储 / 预览运行 / 关键字
    val AccentPurpleDeep = Color(0xFFBB9AF7).copy(alpha = 0.72f)
    val AccentCyan = Color(0xFF7AA2F7)               // 文档 / 代码图标统一归属主题副色
    val AccentSilver = Color(0xFFC0CAF5)             // 前景银白纸张高光

    // 错误与危险语义
    val DangerFill = Color(0xFF24283B)
    val DangerAccent = Color(0xFFF7768E)             // 错误颜色
    val DangerBorder = Color(0xFFF7768E).copy(alpha = 0.72f)

    // 虚拟键盘 3D 键帽色板（严格 12 色）
    val KeyWell = Color(0xFF1A1B26)                  // 主题主色键槽
    val KeyBorderIdle = Color(0xFF414868)            // 边框分割
    val KeyTopHighlight = Color(0xFF565F89)          // 弱化文字色提亮键帽顶边
    val KeyActiveSurface = Color(0xFF292E42)         // 悬停背景（修饰键锁定）
    val KeyPressedSurface = Color(0xFF292E42)        // 悬停背景（按下反馈）

    // 三级文字信息阶梯
    val TextPrimary = Color(0xFFC0CAF5)              // 前景文字：主标题 / 正文 / 文件名
    val TextSecondary = Color(0xFFA9B1D6)            // 次级文字：路径 / 副标题 / 次要按钮
    val TextMuted = Color(0xFF565F89)                // 弱化文字：占位符 / 元数据 / 行号 / 注释 / 箭头

    // 统一现代 UI 字体（与终端等宽字体分离）
    val UiFontFamily = FontFamily.SansSerif
}

private val ModernSlateColorScheme = darkColorScheme(
    primary = LeafGreenDarkColors.AccentBlue,
    onPrimary = LeafGreenDarkColors.TerminalBackground,
    secondary = LeafGreenDarkColors.AccentPurple,
    onSecondary = LeafGreenDarkColors.TerminalBackground,
    tertiary = LeafGreenDarkColors.AccentAmber,
    background = LeafGreenDarkColors.TerminalBackground,
    onBackground = LeafGreenDarkColors.TextPrimary,
    surface = LeafGreenDarkColors.SurfaceContainer,
    onSurface = LeafGreenDarkColors.TextPrimary,
    surfaceVariant = LeafGreenDarkColors.SurfaceTopHighlight,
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
