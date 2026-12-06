package com.termux.x.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.termux.x.ui.theme.LeafGreenDarkColors

/**
 * 高性能 iOS 样式 1 立体表面修饰符：
 * - 零 Modifier.shadow()（避免 RenderThread 逐层硬件阴影离屏渲染造成全应用掉帧）；
 * - 使用 drawWithCache 缓存垂直微渐变与顶部柔光倒角边，滚动与重组零 Brush 分配。
 */
fun Modifier.tactileSurface(
    shape: Shape,
    topColor: Color = LeafGreenDarkColors.SurfaceTopHighlight,
    bottomColor: Color = LeafGreenDarkColors.SurfaceContainer,
    rimTopColor: Color = LeafGreenDarkColors.SpecularTopRim,
    rimBottomColor: Color = LeafGreenDarkColors.SpecularBottomRim,
    @Suppress("UNUSED_PARAMETER") elevation: Dp = 0.dp,
): Modifier = this
    .clip(shape)
    .drawWithCache {
        val fillBrush = Brush.verticalGradient(listOf(topColor, bottomColor))
        val rimBrush = Brush.verticalGradient(listOf(rimTopColor, rimBottomColor))
        val outline = shape.createOutline(size, layoutDirection, this)
        val stroke = Stroke(width = 0.9.dp.toPx())
        onDrawBehind {
            drawOutline(outline = outline, brush = fillBrush)
            drawOutline(outline = outline, brush = rimBrush, style = stroke)
        }
    }

/**
 * 高性能凹陷搜索槽 / 输入槽修饰符（drawWithCache 零重组分配）。
 */
fun Modifier.recessedWell(
    shape: Shape,
    backgroundColor: Color = LeafGreenDarkColors.InputBackground,
): Modifier = this
    .clip(shape)
    .drawWithCache {
        val rimBrush = Brush.verticalGradient(
            listOf(
                Color.Black.copy(alpha = 0.34f),
                LeafGreenDarkColors.SurfaceBorder.copy(alpha = 0.80f),
            ),
        )
        val outline = shape.createOutline(size, layoutDirection, this)
        val stroke = Stroke(width = 0.9.dp.toPx())
        onDrawBehind {
            drawOutline(outline = outline, color = backgroundColor)
            drawOutline(outline = outline, brush = rimBrush, style = stroke)
        }
    }

/**
 * 高性能 iOS Squircle 图标底托（单色半透明底 + 细描边，滚动列表零 Shader 分配）。
 */
@Composable
fun SquircleIconBadge(
    tintColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    cornerRadius: Dp = 10.dp,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(tintColor.copy(alpha = 0.16f))
            .border(
                width = 0.75.dp,
                color = tintColor.copy(alpha = 0.30f),
                shape = shape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
