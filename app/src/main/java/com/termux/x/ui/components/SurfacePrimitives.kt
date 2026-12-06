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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.termux.x.ui.theme.LeafGreenDarkColors

/**
 * iOS / CNC 哑光立体表面修饰符：
 * - 柔和底部投影 + 垂直微渐变表面（顶微亮、底微稳）+ 顶部柔光倒角高光边，
 *   让卡片、胶囊、浮层和按钮脱离扁平纸片感，呈现细腻的物理厚度。
 */
fun Modifier.tactileSurface(
    shape: Shape,
    topColor: Color = LeafGreenDarkColors.SurfaceTopHighlight,
    bottomColor: Color = LeafGreenDarkColors.SurfaceContainer,
    rimTopColor: Color = LeafGreenDarkColors.SpecularTopRim,
    rimBottomColor: Color = LeafGreenDarkColors.SpecularBottomRim,
    elevation: Dp = 4.dp,
): Modifier = this
    .then(
        if (elevation > 0.dp) {
            Modifier.shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.55f),
            )
        } else {
            Modifier
        },
    )
    .clip(shape)
    .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
    .border(
        width = 0.9.dp,
        brush = Brush.verticalGradient(listOf(rimTopColor, rimBottomColor)),
        shape = shape,
    )

/**
 * 凹陷搜索槽 / 输入槽质感修饰符（样式 1：#1A1B26 凹陷底槽 + #414868 结构边）。
 */
fun Modifier.recessedWell(
    shape: Shape,
    backgroundColor: Color = LeafGreenDarkColors.InputBackground,
): Modifier = this
    .clip(shape)
    .background(backgroundColor)
    .border(
        width = 0.9.dp,
        brush = Brush.verticalGradient(
            listOf(
                Color.Black.copy(alpha = 0.36f),
                LeafGreenDarkColors.SurfaceBorder.copy(alpha = 0.80f),
            ),
        ),
        shape = shape,
    )

/**
 * iOS Squircle 立体图标底托（柔和渐层色底 + 顶部细微高光边）。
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
            .background(
                Brush.verticalGradient(
                    listOf(
                        tintColor.copy(alpha = 0.24f),
                        tintColor.copy(alpha = 0.11f),
                    ),
                ),
            )
            .border(
                width = 0.75.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        tintColor.copy(alpha = 0.34f),
                        tintColor.copy(alpha = 0.08f),
                    ),
                ),
                shape = shape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
