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
import kotlin.math.max
import kotlin.math.sqrt

enum class BottomNavTab {
    Terminal,
    Tools,
}

private val NAV_BAR_HEIGHT = 44.dp

/**
 * 读取 Android 16 物理屏幕底部圆角半径，并按内切圆几何公式计算最小水平避让边距，
 * 避免左下角屏幕圆角遮挡左侧会话胶囊，同时左右对称确保中间胶囊严格水平居中。
 */
@Composable
private fun rememberBottomCornerSafeHorizontalPadding(bottomOffset: Dp = 4.dp): Dp {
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

        // 保留至少 12.dp 视觉边距，并确保不被底部圆角遮挡
        max(12f, geometricDx + 6f).dp
    }
}

/**
 * 底部导航栏（参考 2.jpg，采用正常可触控最低高度 44.dp，匹配现有 Leaf Green Dark 配色方案）：
 * - 左右两侧按屏幕底部硬件圆角与底部抬升高度计算安全水平边距，避免圆角遮挡左侧会话胶囊
 * - 左侧会话胶囊智能填满安全边距与居中胶囊之间的全部左侧空间
 * - 中间「终端 / 工具」胶囊固定严格水平居中
 */
@Composable
fun TerminalBottomNavBar(
    sessionNumber: Int,
    sessionLabel: String,
    selectedTab: BottomNavTab,
    onSessionClick: () -> Unit,
    onSelectTab: (BottomNavTab) -> Unit,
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
        // 左侧会话胶囊：weight(1f) 与右侧对称占位配合，左侧多长延伸多长
        SessionCapsule(
            sessionNumber = sessionNumber,
            sessionLabel = sessionLabel,
            onClick = onSessionClick,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )

        Spacer(modifier = Modifier.width(8.dp))

        // 中间「终端 / 工具」胶囊：固定绝对水平居中
        ModeSwitchCapsule(
            selectedTab = selectedTab,
            onSelectTab = onSelectTab,
            modifier = Modifier.fillMaxHeight(),
        )

        Spacer(modifier = Modifier.width(8.dp))

        // 右侧对称空白占位，确保中间胶囊严格居中
        Spacer(modifier = Modifier.weight(1f))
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
        // 左侧贴合全高椭圆序号徽章（对应 2.jpg 的 "01" 椭圆胶囊）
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

        // 右侧剩余延伸区域居中显示会话标题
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
