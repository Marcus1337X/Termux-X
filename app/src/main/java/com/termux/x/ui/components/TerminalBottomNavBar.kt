package com.termux.x.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.view.RoundedCorner
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.x.ui.model.FileToolSection
import com.termux.x.ui.model.ToolsSubTool
import com.termux.x.ui.theme.LeafGreenDarkColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

enum class BottomNavTab {
    Terminal,
    Tools,
}

private val NAV_BAR_HEIGHT = 44.dp
private const val SESSION_CAPSULE_MAX_DISPLAY_CHARS = 4

/**
 * 底部导航胶囊名称格式化：严格保留最多 4 个字符（支持全角汉字/Emoji），超出追加省略号。
 */
private fun formatCompactSessionLabel(
    name: String,
    maxChars: Int = SESSION_CAPSULE_MAX_DISPLAY_CHARS,
): String {
    val count = name.codePointCount(0, name.length)
    if (count <= maxChars) return name
    val endOffset = name.offsetByCodePoints(0, maxChars)
    return name.substring(0, endOffset) + "…"
}

/**
 * 自适应 4 全角汉字字号求解器：
 * 在给定物理像素槽位宽度下，用 Android 原生 Paint 实测「四个全角汉字 + 省略号」的真实宽度，
 * 优先采用舒适基准字号（13dp），若遇极窄屏（如折叠屏外屏或超大圆角）自动等比缩放，
 * 同时抵消系统 fontScale 过度放大，确保任何搭载 Android 16 的现代机型都能完整显示 4 个汉字。
 */
private fun computeFourCjkFitFontSizePx(
    availableWidthPx: Float,
    preferredSizePx: Float,
    minSizePx: Float,
): Float {
    if (availableWidthPx <= 0f) return preferredSizePx
    val paint = Paint().apply {
        typeface = Typeface.MONOSPACE
        isAntiAlias = true
        textSize = preferredSizePx
    }
    // 按最宽场景（4 个全角汉字 + 省略号）测量，确保 4 字完整显示且超出时省略号也不被挤掉
    val sampleWidth = paint.measureText("会话管理…")
    if (sampleWidth <= availableWidthPx) return preferredSizePx
    val scaled = preferredSizePx * (availableWidthPx / sampleWidth) * 0.97f
    return scaled.coerceIn(minSizePx, preferredSizePx)
}

/**
 * 读取 Android 16 物理屏幕底部圆角半径，并按内切圆几何公式计算最小水平避让边距，
 * 避免左右屏幕圆角遮挡两侧胶囊，同时左右对称确保中间胶囊严格水平居中。
 */
@Composable
private fun rememberBottomCornerSafeHorizontalPadding(bottomOffset: Dp = 24.dp): Dp {
    val view = LocalView.current
    val context = LocalContext.current
    val density = LocalDensity.current

    return remember(view, context, density, bottomOffset) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@remember 0.dp
        val display = view.display ?: runCatching { context.display }.getOrNull()
        val blPx = display?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius
            ?: display?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius
            ?: 0
        val brPx = display?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius
            ?: display?.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius
            ?: 0
        val maxCornerDp = with(density) { max(blPx, brPx).toDp() }

        val capsuleRadius = NAV_BAR_HEIGHT.value * 0.5f
        val r = maxCornerDp.value
        val dy = bottomOffset.value
        val geometricDx = if (r > capsuleRadius) {
            val radialDiff = r - capsuleRadius
            val verticalGap = (r - dy - capsuleRadius).coerceAtLeast(0f)
            if (verticalGap >= radialDiff) {
                r - capsuleRadius
            } else {
                val allowedX = sqrt((radialDiff * radialDiff - verticalGap * verticalGap).coerceAtLeast(0f))
                (r - allowedX - capsuleRadius).coerceAtLeast(0f)
            }
        } else {
            0f
        }

        max(10f, geometricDx + 5f).dp
    }
}

/**
 * 底部导航栏（高度 44.dp，匹配 Leaf Green Dark 配色，中间「终端 / 工具」胶囊始终严格水平居中）：
 * - 终端页：左「会话胶囊」 + 中「终端 / 工具」 + 右「键盘设置胶囊」
 * - 工具页：左「目录胶囊」 + 中「终端 / 工具」 + 右「项目胶囊」（选中项绿色强调，未选中项灰色）
 */
@Composable
fun TerminalBottomNavBar(
    sessionNumber: Int,
    sessionLabel: String,
    selectedTab: BottomNavTab,
    activeToolsSubTool: ToolsSubTool,
    fileSection: FileToolSection,
    noteGroupLabel: String,
    onSessionClick: () -> Unit,
    onSelectTab: (BottomNavTab) -> Unit,
    onKeyboardSettingsClick: () -> Unit,
    onSelectFileSection: (FileToolSection) -> Unit,
    onNoteGroupClick: () -> Unit,
    onNoteSortClick: () -> Unit,
    bottomOffsetFromScreen: Dp = 24.dp,
    modifier: Modifier = Modifier,
) {
    val horizontalSafePadding = rememberBottomCornerSafeHorizontalPadding(
        bottomOffset = bottomOffsetFromScreen,
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalSafePadding)
            .height(NAV_BAR_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selectedTab == BottomNavTab.Terminal) {
            // 终端页左侧：会话胶囊
            SessionCapsule(
                sessionNumber = sessionNumber,
                sessionLabel = sessionLabel,
                onClick = onSessionClick,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        } else if (activeToolsSubTool == ToolsSubTool.Files) {
            // 工具·文件页左侧：目录模式胶囊（暖琥珀文件夹徽章）
            FileSectionModeCapsule(
                label = FileToolSection.Directory.title,
                isSelected = fileSection == FileToolSection.Directory,
                accentColor = LeafGreenDarkColors.AccentAmber,
                badgeOnEnd = true,
                onClick = { onSelectFileSection(FileToolSection.Directory) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) { iconColor ->
                FileFolderIcon(
                    color = iconColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            // 工具·便签页左侧：分组管理胶囊（暖琥珀分组徽章）
            FileSectionModeCapsule(
                label = formatCompactSessionLabel(noteGroupLabel, 4),
                isSelected = true,
                accentColor = LeafGreenDarkColors.AccentAmber,
                badgeOnEnd = true,
                onClick = onNoteGroupClick,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) { iconColor ->
                FileFolderIcon(
                    color = iconColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        // 中间「终端 / 工具」胶囊：固定严格水平居中
        ModeSwitchCapsule(
            selectedTab = selectedTab,
            onSelectTab = onSelectTab,
            modifier = Modifier.fillMaxHeight(),
        )

        Spacer(modifier = Modifier.width(6.dp))

        if (selectedTab == BottomNavTab.Terminal) {
            // 终端页右侧：键盘设置胶囊
            KeyboardSettingsCapsule(
                onClick = onKeyboardSettingsClick,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        } else if (activeToolsSubTool == ToolsSubTool.Files) {
            // 工具·文件页右侧：项目模式胶囊（柔靛紫项目徽章）
            FileSectionModeCapsule(
                label = FileToolSection.Project.title,
                isSelected = fileSection == FileToolSection.Project,
                accentColor = LeafGreenDarkColors.AccentPurple,
                badgeOnEnd = false,
                onClick = { onSelectFileSection(FileToolSection.Project) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) { iconColor ->
                ProjectFolderIcon(
                    color = iconColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            // 工具·便签页右侧：目录与便签共用文本编辑器设置胶囊
            FileSectionModeCapsule(
                label = "设置",
                isSelected = true,
                accentColor = LeafGreenDarkColors.AccentBlue,
                badgeOnEnd = false,
                onClick = onNoteSortClick,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) { iconColor ->
                EditorGearIcon(
                    color = iconColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/**
 * 工具页底部「目录 / 项目」对称切换胶囊（复刻 01~08.png 底部左右胶囊）。
 */
@Composable
private fun FileSectionModeCapsule(
    label: String,
    isSelected: Boolean,
    accentColor: Color = LeafGreenDarkColors.AccentBlue,
    badgeOnEnd: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeIcon: @Composable (Color) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val badgeBg = if (isSelected) {
        accentColor.copy(alpha = 0.18f)
    } else {
        Color.White.copy(alpha = 0.05f)
    }
    val iconColor = if (isSelected) {
        accentColor
    } else {
        LeafGreenDarkColors.TextSecondary
    }
    val textColor = if (isSelected) {
        LeafGreenDarkColors.TextPrimary
    } else {
        LeafGreenDarkColors.TextSecondary
    }

    Row(
        modifier = modifier
            .tactileSurface(
                shape = CircleShape,
                topColor = if (isSelected) LeafGreenDarkColors.CapsuleSliderTop else LeafGreenDarkColors.CardTopHighlight,
                bottomColor = if (isSelected) LeafGreenDarkColors.CapsuleSliderBottom else LeafGreenDarkColors.ElevatedSurface,
                rimTopColor = if (isSelected) Color.White.copy(alpha = 0.22f) else LeafGreenDarkColors.SpecularTopRim,
                elevation = if (isSelected) 6.dp else 3.dp,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!badgeOnEnd) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(40.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                badgeIcon(iconColor)
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = TextStyle(
                    color = textColor,
                    fontFamily = LeafGreenDarkColors.UiFontFamily,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                maxLines = 1,
                softWrap = false,
            )
        }

        if (badgeOnEnd) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(40.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                badgeIcon(iconColor)
            }
        }
    }
}

@Composable
private fun SessionCapsule(
    sessionNumber: Int,
    sessionLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val interactionSource = remember { MutableInteractionSource() }
    val formattedIndex = remember(sessionNumber) {
        sessionNumber.toString().padStart(2, '0')
    }
    val displayLabel = remember(sessionLabel) {
        formatCompactSessionLabel(sessionLabel, SESSION_CAPSULE_MAX_DISPLAY_CHARS)
    }

    var textSlotWidthPx by remember { mutableIntStateOf(0) }

    val preferredTextPx = with(density) { 13.dp.toPx() }
    val minTextPx = with(density) { 9.dp.toPx() }
    val badgeFontSp = remember(density) { with(density) { 12.5.dp.toPx().toSp() } }
    val labelFontSp = remember(textSlotWidthPx, preferredTextPx, minTextPx, density) {
        val fitPx = computeFourCjkFitFontSizePx(
            availableWidthPx = textSlotWidthPx.toFloat(),
            preferredSizePx = preferredTextPx,
            minSizePx = minTextPx,
        )
        with(density) { fitPx.toSp() }
    }

    Row(
        modifier = modifier
            .tactileSurface(
                shape = CircleShape,
                topColor = LeafGreenDarkColors.CapsuleTopHighlight,
                bottomColor = LeafGreenDarkColors.CapsuleBottom,
                elevation = 5.dp,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 精炼 36dp 全高椭圆序号徽章，为右侧 4 汉字名称留出最大净宽
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(36.dp)
                .clip(CircleShape)
                .background(LeafGreenDarkColors.AccentBlue.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = formattedIndex,
                style = TextStyle(
                    color = LeafGreenDarkColors.AccentBlue,
                    fontFamily = FontFamily.Monospace,
                    fontSize = badgeFontSp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                maxLines = 1,
                softWrap = false,
            )
        }

        // 右侧文本槽位：按真实像素宽度自适应 4 汉字字号，超出 4 字以省略号呈现
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(start = 4.dp, end = 6.dp)
                .onSizeChanged { size ->
                    if (size.width > 0 && size.width != textSlotWidthPx) {
                        textSlotWidthPx = size.width
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = displayLabel,
                style = TextStyle(
                    color = LeafGreenDarkColors.TextPrimary,
                    fontFamily = LeafGreenDarkColors.UiFontFamily,
                    fontSize = labelFontSp,
                    fontWeight = FontWeight.Medium,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // 在线运行状态点（严格使用成功色 #9ECE6A，不占文字槽过多空间）
        Box(
            modifier = Modifier
                .padding(end = 7.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(LeafGreenDarkColors.AccentGreen),
        )
    }
}

@Composable
private fun KeyboardSettingsCapsule(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .tactileSurface(
                shape = CircleShape,
                topColor = LeafGreenDarkColors.CapsuleTopHighlight,
                bottomColor = LeafGreenDarkColors.CapsuleBottom,
                elevation = 5.dp,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        KeyboardSettingsIcon(
            color = LeafGreenDarkColors.TextPrimary.copy(alpha = 0.90f),
            cutoutBg = LeafGreenDarkColors.SurfaceContainer,
            modifier = Modifier.size(width = 26.dp, height = 20.dp),
        )
    }
}

@Composable
private fun ModeSwitchCapsule(
    selectedTab: BottomNavTab,
    onSelectTab: (BottomNavTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val terminalInteraction = remember { MutableInteractionSource() }
    val toolsInteraction = remember { MutableInteractionSource() }

    // 精炼为 96dp（立体悬浮分段轨道 + 凸起激活滑块）
    Row(
        modifier = modifier
            .width(96.dp)
            .tactileSurface(
                shape = CircleShape,
                topColor = LeafGreenDarkColors.SurfaceContainer,
                bottomColor = LeafGreenDarkColors.ElevatedSurface,
                elevation = 5.dp,
            )
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val isTerminal = selectedTab == BottomNavTab.Terminal
        val isTools = selectedTab == BottomNavTab.Tools

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .then(
                    if (isTerminal) {
                        Modifier.tactileSurface(
                            shape = CircleShape,
                            topColor = LeafGreenDarkColors.CapsuleSliderTop,
                            bottomColor = LeafGreenDarkColors.CapsuleSliderBottom,
                            elevation = 3.dp,
                        )
                    } else {
                        Modifier.clip(CircleShape)
                    },
                )
                .clickable(
                    interactionSource = terminalInteraction,
                    indication = null,
                ) { onSelectTab(BottomNavTab.Terminal) },
            contentAlignment = Alignment.Center,
        ) {
            TerminalGlyphIcon(
                color = if (isTerminal) {
                    LeafGreenDarkColors.AccentBlue
                } else {
                    LeafGreenDarkColors.TextMuted
                },
                modifier = Modifier.size(width = 19.dp, height = 15.dp),
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .then(
                    if (isTools) {
                        Modifier.tactileSurface(
                            shape = CircleShape,
                            topColor = LeafGreenDarkColors.CapsuleSliderTop,
                            bottomColor = LeafGreenDarkColors.CapsuleSliderBottom,
                            elevation = 3.dp,
                        )
                    } else {
                        Modifier.clip(CircleShape)
                    },
                )
                .clickable(
                    interactionSource = toolsInteraction,
                    indication = null,
                ) { onSelectTab(BottomNavTab.Tools) },
            contentAlignment = Alignment.Center,
        ) {
            ToolsGridIcon(
                color = if (isTools) {
                    LeafGreenDarkColors.AccentBlue
                } else {
                    LeafGreenDarkColors.TextMuted
                },
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

/**
 * 终端 `>_` 图标（矢量绘制，无阴影/渐变/发光）。
 */
@Composable
private fun TerminalGlyphIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokeWidth = 1.9.dp.toPx()
        val chevron = Path().apply {
            moveTo(size.width * 0.14f, size.height * 0.16f)
            lineTo(size.width * 0.44f, size.height * 0.50f)
            lineTo(size.width * 0.14f, size.height * 0.84f)
        }
        drawPath(
            path = chevron,
            color = color,
            style = Stroke(
                width = strokeWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.54f, size.height * 0.84f),
            end = Offset(size.width * 0.90f, size.height * 0.84f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * 工具 2x2 圆角网格图标（复刻 2.jpg 右侧图标）。
 */
@Composable
private fun ToolsGridIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.6.dp.toPx()
        val gap = size.width * 0.18f
        val cell = (size.width - gap - strokePx * 2f) / 2f
        val radius = CornerRadius(2.dp.toPx())
        val stroke = Stroke(width = strokePx)
        val start = strokePx * 0.5f
        val second = start + cell + gap + strokePx

        val cellSize = Size(cell, cell)
        drawRoundRect(color = color, topLeft = Offset(start, start), size = cellSize, cornerRadius = radius, style = stroke)
        drawRoundRect(color = color, topLeft = Offset(second, start), size = cellSize, cornerRadius = radius, style = stroke)
        drawRoundRect(color = color, topLeft = Offset(start, second), size = cellSize, cornerRadius = radius, style = stroke)
        drawRoundRect(color = color, topLeft = Offset(second, second), size = cellSize, cornerRadius = radius, style = stroke)
    }
}

/**
 * 带右下角齿轮的键盘设置图标（复刻 IMG_20261205_181208.jpg 右侧胶囊图标）。
 */
@Composable
private fun KeyboardSettingsIcon(
    color: Color,
    cutoutBg: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.5.dp.toPx()
        val kbWidth = size.width * 0.84f
        val kbHeight = size.height * 0.72f
        val kbLeft = size.width * 0.04f
        val kbTop = size.height * 0.08f
        val kbCorner = CornerRadius(2.5.dp.toPx())

        drawRoundRect(
            color = color,
            topLeft = Offset(kbLeft, kbTop),
            size = Size(kbWidth, kbHeight),
            cornerRadius = kbCorner,
            style = Stroke(width = strokePx),
        )

        val dotRadius = 1.05.dp.toPx()
        val row1Y = kbTop + kbHeight * 0.34f
        val row2Y = kbTop + kbHeight * 0.66f
        for (i in 0..3) {
            val cx = kbLeft + kbWidth * (0.20f + i * 0.20f)
            drawCircle(color = color, radius = dotRadius, center = Offset(cx, row1Y))
        }
        drawCircle(color = color, radius = dotRadius, center = Offset(kbLeft + kbWidth * 0.20f, row2Y))
        drawLine(
            color = color,
            start = Offset(kbLeft + kbWidth * 0.36f, row2Y),
            end = Offset(kbLeft + kbWidth * 0.64f, row2Y),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )

        val gearCenter = Offset(size.width * 0.77f, size.height * 0.69f)
        val gearOuterR = size.height * 0.27f
        val gearInnerR = gearOuterR * 0.44f
        drawCircle(
            color = cutoutBg,
            radius = gearOuterR + 1.6.dp.toPx(),
            center = gearCenter,
        )

        drawCircle(
            color = color,
            radius = gearOuterR * 0.76f,
            center = gearCenter,
            style = Stroke(width = strokePx * 0.9f),
        )
        drawCircle(
            color = color,
            radius = gearInnerR * 0.55f,
            center = gearCenter,
        )
        for (i in 0 until 6) {
            val angle = (i * 60.0) * PI / 180.0
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()
            drawLine(
                color = color,
                start = Offset(
                    gearCenter.x + cosA * (gearOuterR * 0.68f),
                    gearCenter.y + sinA * (gearOuterR * 0.68f),
                ),
                end = Offset(
                    gearCenter.x + cosA * (gearOuterR * 1.05f),
                    gearCenter.y + sinA * (gearOuterR * 1.05f),
                ),
                strokeWidth = strokePx * 0.95f,
                cap = StrokeCap.Round,
            )
        }
    }
}

