package com.termux.x.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.x.ui.model.KeyboardLayoutMode
import com.termux.x.ui.model.VirtualKeyboardConfig
import com.termux.x.ui.theme.LeafGreenDarkColors

/**
 * 严格遵循 ui/keyboard/UI.md 参数：
 * - 单键整体高度：32 dp
 * - 键帽表面高度：29 dp
 * - 底部立体厚度：3 dp
 * - 按下位移：3 dp
 * - 按键圆角：6 dp
 * - 按键字号：12 sp
 * - 水平及垂直间距：4 dp
 * - 屏幕左右边距：2 dp
 * - 单行总高度：32 dp；双行总高度：68 dp
 */
object VirtualKeyboardMetrics {
    val KeyTotalHeight: Dp = 32.dp
    val KeyCapHeight: Dp = 29.dp
    val KeyDepth: Dp = 3.dp
    val KeyPressOffset: Dp = 3.dp
    val KeyCornerRadius: Dp = 6.dp
    val KeySpacing: Dp = 4.dp
    val ScreenHorizontalPadding: Dp = 2.dp
    val SingleRowTotalHeight: Dp = 32.dp
    val DoubleRowTotalHeight: Dp = 68.dp
    val KeyFontSize: TextUnit = 12.sp
}

// 机械键帽立体层级配色（基于 Leaf Green Dark 色系延伸的暗键槽与微棱线，无阴影/渐变/发光）
private val KeyWellDarkColor = Color(0xFF0A0C0A)
private val KeyBorderIdleColor = Color(0xFF3E473A)
private val KeyTopEdgeHighlightColor = Color(0xFF5A6654)

/**
 * 复刻 IMG_20261205_182307.jpg 的 3D 机械实体键帽：
 * - 未按下：键帽贴顶（高 29dp），底部露出 3dp 暗色立体厚度；顶部内沿带细高光棱线
 * - 已按下：键帽整体通过 graphicsLayer 下沉 3dp，顶部露出 3dp 暗键槽
 */
@Composable
fun MechanicalKeyCap(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    totalHeight: Dp = VirtualKeyboardMetrics.KeyTotalHeight,
    capHeight: Dp = VirtualKeyboardMetrics.KeyCapHeight,
    pressOffset: Dp = VirtualKeyboardMetrics.KeyPressOffset,
    cornerRadius: Dp = VirtualKeyboardMetrics.KeyCornerRadius,
    fontSize: TextUnit = VirtualKeyboardMetrics.KeyFontSize,
    enableHaptic: Boolean = true,
) {
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val effectiveFontSize = remember(label, fontSize) {
        when {
            label.length >= 6 && fontSize.value >= 12f -> 9.5.sp
            label.length == 5 && fontSize.value >= 12f -> 10.5.sp
            else -> fontSize
        }
    }

    val capBorderColor = if (isActive) {
        LeafGreenDarkColors.PrimaryGreen
    } else {
        KeyBorderIdleColor
    }
    val textColor = if (isActive) {
        LeafGreenDarkColors.CommandHighlight
    } else {
        LeafGreenDarkColors.TextPrimary
    }

    Box(
        modifier = modifier
            .height(totalHeight)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    if (enableHaptic) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                },
            ),
    ) {
        // 底层实体底座 / 键槽（占满整体高度 32dp）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(color = KeyWellDarkColor, shape = shape),
        )

        // 上层可下沉键帽表面（高 29dp，按下位移 3dp）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(capHeight)
                .graphicsLayer {
                    translationY = if (isPressed) pressOffset.toPx() else 0f
                }
                .background(color = LeafGreenDarkColors.SurfaceContainer, shape = shape)
                .border(
                    width = if (isActive) 1.2.dp else 1.dp,
                    color = capBorderColor,
                    shape = shape,
                )
                .drawBehind {
                    // 复刻 182307.jpg 键帽顶部精致微高光棱线
                    val insetX = cornerRadius.toPx().coerceAtMost(size.width * 0.25f)
                    val lineY = 1.5.dp.toPx()
                    drawLine(
                        color = if (isActive) {
                            LeafGreenDarkColors.CommandHighlight.copy(alpha = 0.55f)
                        } else {
                            KeyTopEdgeHighlightColor
                        },
                        start = Offset(insetX, lineY),
                        end = Offset(size.width - insetX, lineY),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                .padding(horizontal = 1.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = TextStyle(
                    color = textColor,
                    fontFamily = FontFamily.Monospace,
                    fontSize = effectiveFontSize,
                    fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
        }
    }
}

/**
 * 终端虚拟键盘条：
 * - 单行布局：1 行 × 8 键，总高 32 dp
 * - 双行布局：2 行 × 4 键，总高 68 dp
 * - 屏幕左右边距 2 dp，键间距 4 dp，单键宽度精确等于 屏幕宽度 / 每行键数 - 4 dp
 */
@Composable
fun VirtualKeyboardBar(
    config: VirtualKeyboardConfig,
    activeModifiers: Set<String>,
    onKeyPress: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val keys = config.keys
    val totalHeight = when (config.layoutMode) {
        KeyboardLayoutMode.SingleRow -> VirtualKeyboardMetrics.SingleRowTotalHeight
        KeyboardLayoutMode.DoubleRow -> VirtualKeyboardMetrics.DoubleRowTotalHeight
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(totalHeight)
            .padding(horizontal = VirtualKeyboardMetrics.ScreenHorizontalPadding),
        verticalArrangement = Arrangement.spacedBy(VirtualKeyboardMetrics.KeySpacing),
    ) {
        val columns = config.layoutMode.columns
        val rows = config.layoutMode.rows
        for (rowIndex in 0 until rows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(VirtualKeyboardMetrics.KeyTotalHeight),
                horizontalArrangement = Arrangement.spacedBy(VirtualKeyboardMetrics.KeySpacing),
            ) {
                for (colIndex in 0 until columns) {
                    val keyIndex = rowIndex * columns + colIndex
                    val label = keys.getOrElse(keyIndex) { "" }
                    MechanicalKeyCap(
                        label = label,
                        isActive = label in activeModifiers,
                        onClick = { onKeyPress(label) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
