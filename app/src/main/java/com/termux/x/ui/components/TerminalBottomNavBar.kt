package com.termux.x.ui.components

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
import androidx.compose.runtime.remember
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

        max(12f, geometricDx + 6f).dp
    }
}

/**
 * 底部导航栏（参考 2.jpg 与 IMG_20261205_181208.jpg，高度 44.dp，匹配 Leaf Green Dark 配色）：
 * - 左侧：会话胶囊（智能延伸填满左侧可用空间）
 * - 中间：「终端 / 工具」胶囊（严格水平居中）
 * - 右侧：键盘设置胶囊（与左侧对称延伸，居中展示带齿轮键盘图标）
 */
@Composable
fun TerminalBottomNavBar(
    sessionNumber: Int,
    sessionLabel: String,
    selectedTab: BottomNavTab,
    onSessionClick: () -> Unit,
    onSelectTab: (BottomNavTab) -> Unit,
    onKeyboardSettingsClick: () -> Unit,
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
        // 左侧会话胶囊：weight(1f)
        SessionCapsule(
            sessionNumber = sessionNumber,
            sessionLabel = sessionLabel,
            onClick = onSessionClick,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )

        Spacer(modifier = Modifier.width(8.dp))

        // 中间「终端 / 工具」胶囊：固定严格水平居中
        ModeSwitchCapsule(
            selectedTab = selectedTab,
            onSelectTab = onSelectTab,
            modifier = Modifier.fillMaxHeight(),
        )

        Spacer(modifier = Modifier.width(8.dp))

        // 右侧键盘设置胶囊：weight(1f) 与左侧严格对称，确保中间胶囊居中
        KeyboardSettingsCapsule(
            onClick = onKeyboardSettingsClick,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun SessionCapsule(
    sessionNumber: Int,
    sessionLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val formattedIndex = remember(sessionNumber) {
        sessionNumber.toString().padStart(2, '0')
    }

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(LeafGreenDarkColors.InputBackground)
            .border(width = 1.dp, color = LeafGreenDarkColors.InputBorder, shape = CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(46.dp)
                .clip(CircleShape)
                .background(LeafGreenDarkColors.SurfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = formattedIndex,
                style = TextStyle(
                    color = LeafGreenDarkColors.CommandHighlight,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                maxLines = 1,
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = sessionLabel,
                style = TextStyle(
                    color = LeafGreenDarkColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
            .clip(CircleShape)
            .background(LeafGreenDarkColors.InputBackground)
            .border(width = 1.dp, color = LeafGreenDarkColors.InputBorder, shape = CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        KeyboardSettingsIcon(
            color = LeafGreenDarkColors.CommandHighlight,
            cutoutBg = LeafGreenDarkColors.InputBackground,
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

    Row(
        modifier = modifier
            .width(116.dp)
            .clip(CircleShape)
            .background(LeafGreenDarkColors.InputBackground)
            .border(width = 1.dp, color = LeafGreenDarkColors.InputBorder, shape = CircleShape)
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
                .clip(CircleShape)
                .background(
                    if (isTerminal) LeafGreenDarkColors.SurfaceContainer else Color.Transparent,
                )
                .clickable(
                    interactionSource = terminalInteraction,
                    indication = null,
                ) { onSelectTab(BottomNavTab.Terminal) },
            contentAlignment = Alignment.Center,
        ) {
            TerminalGlyphIcon(
                color = if (isTerminal) {
                    LeafGreenDarkColors.CommandHighlight
                } else {
                    LeafGreenDarkColors.TextSecondary
                },
                modifier = Modifier.size(width = 20.dp, height = 16.dp),
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(
                    if (isTools) LeafGreenDarkColors.SurfaceContainer else Color.Transparent,
                )
                .clickable(
                    interactionSource = toolsInteraction,
                    indication = null,
                ) { onSelectTab(BottomNavTab.Tools) },
            contentAlignment = Alignment.Center,
        ) {
            ToolsGridIcon(
                color = if (isTools) {
                    LeafGreenDarkColors.CommandHighlight
                } else {
                    LeafGreenDarkColors.TextSecondary
                },
                modifier = Modifier.size(18.dp),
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
        val strokeWidth = 2.dp.toPx()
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
        val strokePx = 1.7.dp.toPx()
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

        // 键盘外框
        drawRoundRect(
            color = color,
            topLeft = Offset(kbLeft, kbTop),
            size = Size(kbWidth, kbHeight),
            cornerRadius = kbCorner,
            style = Stroke(width = strokePx),
        )

        // 键盘内部两行按键点与空格条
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

        // 右下角齿轮遮罩与描边（避免线条交叉杂乱）
        val gearCenter = Offset(size.width * 0.77f, size.height * 0.69f)
        val gearOuterR = size.height * 0.27f
        val gearInnerR = gearOuterR * 0.44f
        drawCircle(
            color = cutoutBg,
            radius = gearOuterR + 1.6.dp.toPx(),
            center = gearCenter,
        )

        // 齿轮外圈与 6 个齿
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

/**
 * 工具页极简模拟占位视图（暂不实现业务逻辑，保持 Leaf Green Dark 风格一致）。
 */
@Composable
fun ToolsMockPlaceholder(
    textStyle: TextStyle,
    topPadding: Dp,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(
                top = topPadding,
                start = horizontalPadding,
                end = horizontalPadding,
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Tools (UI Preview)",
            style = textStyle.copy(color = LeafGreenDarkColors.CommandHighlight),
        )
        Text(
            text = "  - Package Manager    pkg",
            style = textStyle,
        )
        Text(
            text = "  - Session Manager    01..03",
            style = textStyle,
        )
        Text(
            text = "  - Appearance         Leaf Green Dark",
            style = textStyle,
        )
        Text(
            text = "Business logic is mocked in this preview.",
            style = textStyle.copy(color = LeafGreenDarkColors.TextSecondary),
        )
    }
}
