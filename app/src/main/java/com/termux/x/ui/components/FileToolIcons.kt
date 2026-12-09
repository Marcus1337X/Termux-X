package com.termux.x.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

internal fun Color.lighten(fraction: Float): Color = lerp(this, Color.White, fraction.coerceIn(0f, 1f))
internal fun Color.darken(fraction: Float): Color = lerp(this, Color.Black, fraction.coerceIn(0f, 1f))

/**
 * 双层立体文件夹图标（macOS / iOS Files 质感）：
 * 后盖深色折耳 + 前盖垂直微渐变立体面板 + 顶部柔光折痕高光线。
 */
@Composable
fun FileFolderIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Spacer(modifier.drawWithCache {
        val w = size.width
        val h = size.height
        val backColor = color.darken(0.24f)

        // 后盖（带左上标签耳）
        val backPath = Path().apply {
            val r = w * 0.11f
            moveTo(w * 0.08f, h * 0.28f)
            quadraticTo(w * 0.08f, h * 0.15f, w * 0.08f + r, h * 0.15f)
            lineTo(w * 0.37f, h * 0.15f)
            lineTo(w * 0.47f, h * 0.27f)
            lineTo(w * 0.84f, h * 0.27f)
            quadraticTo(w * 0.92f, h * 0.27f, w * 0.92f, h * 0.37f)
            lineTo(w * 0.92f, h * 0.80f)
            lineTo(w * 0.08f, h * 0.80f)
            close()
        }

        // 前盖立体圆角面板（双层纯色 + 顶部高光折痕，零 Shader 分配）
        val frontTopY = h * 0.33f
        val frontHeight = h * 0.53f
        val frontRadius = CornerRadius(w * 0.12f, w * 0.12f)

        // 顶部细微高光折痕
        onDrawBehind {
            drawPath(path = backPath, color = backColor)
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.08f, frontTopY),
                size = Size(w * 0.84f, frontHeight),
                cornerRadius = frontRadius,
            )
            drawLine(
                color = Color.White.copy(alpha = 0.34f),
                start = Offset(w * 0.15f, frontTopY + h * 0.025f),
                end = Offset(w * 0.85f, frontTopY + h * 0.025f),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    })
}

/**
 * 双层立体项目目录图标（带精刻反白 </> 代码符号）：
 */
@Composable
fun ProjectFolderIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Spacer(modifier.drawWithCache {
        val w = size.width
        val h = size.height
        val backColor = color.darken(0.28f)

        val backPath = Path().apply {
            val r = w * 0.11f
            moveTo(w * 0.08f, h * 0.28f)
            quadraticTo(w * 0.08f, h * 0.15f, w * 0.08f + r, h * 0.15f)
            lineTo(w * 0.37f, h * 0.15f)
            lineTo(w * 0.47f, h * 0.27f)
            lineTo(w * 0.84f, h * 0.27f)
            quadraticTo(w * 0.92f, h * 0.27f, w * 0.92f, h * 0.37f)
            lineTo(w * 0.92f, h * 0.80f)
            lineTo(w * 0.08f, h * 0.80f)
            close()
        }

        val frontTopY = h * 0.33f
        val frontHeight = h * 0.53f


        // 反白精刻 <> 符号
        val codeColor = Color(0xFF1A1E28).copy(alpha = 0.85f)
        val strokePx = (w * 0.072f).coerceIn(1.2.dp.toPx(), 1.8.dp.toPx())
        val leftAngle = Path().apply {
            moveTo(w * 0.41f, h * 0.50f)
            lineTo(w * 0.29f, h * 0.60f)
            lineTo(w * 0.41f, h * 0.70f)
        }
        val rightAngle = Path().apply {
            moveTo(w * 0.59f, h * 0.50f)
            lineTo(w * 0.71f, h * 0.60f)
            lineTo(w * 0.59f, h * 0.70f)
        }
        onDrawBehind {
            drawPath(path = backPath, color = backColor)
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.08f, frontTopY),
                size = Size(w * 0.84f, frontHeight),
                cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            )
            drawLine(
                color = Color.White.copy(alpha = 0.30f),
                start = Offset(w * 0.15f, frontTopY + h * 0.025f),
                end = Offset(w * 0.85f, frontTopY + h * 0.025f),
                strokeWidth = 0.9.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawPath(leftAngle, codeColor, style = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(rightAngle, codeColor, style = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawLine(
                color = codeColor,
                start = Offset(w * 0.53f, h * 0.49f),
                end = Offset(w * 0.47f, h * 0.71f),
                strokeWidth = strokePx * 0.9f,
                cap = StrokeCap.Round,
            )
        }
    })
}

/**
 * 双层立体折角文档图标（柔光纸面 + 折角阴影页 + 清晰文本横纹）。
 */
@Composable
fun FileDocumentIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Spacer(modifier.drawWithCache {
        val w = size.width
        val h = size.height
        val paperTop = color.lighten(0.18f)
        val foldColor = color.darken(0.28f)
        val inkColor = Color(0xFF1A1E28).copy(alpha = 0.58f)

        val bodyPath = Path().apply {
            moveTo(w * 0.24f, h * 0.10f)
            lineTo(w * 0.60f, h * 0.10f)
            lineTo(w * 0.82f, h * 0.32f)
            lineTo(w * 0.82f, h * 0.84f)
            quadraticTo(w * 0.82f, h * 0.91f, w * 0.75f, h * 0.91f)
            lineTo(w * 0.24f, h * 0.91f)
            quadraticTo(w * 0.17f, h * 0.91f, w * 0.17f, h * 0.84f)
            lineTo(w * 0.17f, h * 0.17f)
            quadraticTo(w * 0.17f, h * 0.10f, w * 0.24f, h * 0.10f)
            close()
        }

        // 右上折页三角形
        val foldPath = Path().apply {
            moveTo(w * 0.60f, h * 0.10f)
            lineTo(w * 0.60f, h * 0.27f)
            quadraticTo(w * 0.60f, h * 0.32f, w * 0.65f, h * 0.32f)
            lineTo(w * 0.82f, h * 0.32f)
            close()
        }

        // 三条文本横纹
        val lineStroke = (w * 0.068f).coerceIn(1.1.dp.toPx(), 1.6.dp.toPx())
        onDrawBehind {
            drawPath(
                path = bodyPath,
                color = paperTop,
            )
            drawPath(path = foldPath, color = foldColor)
            drawLine(inkColor, Offset(w * 0.30f, h * 0.50f), Offset(w * 0.68f, h * 0.50f), lineStroke, StrokeCap.Round)
            drawLine(inkColor, Offset(w * 0.30f, h * 0.63f), Offset(w * 0.68f, h * 0.63f), lineStroke, StrokeCap.Round)
            drawLine(inkColor, Offset(w * 0.30f, h * 0.76f), Offset(w * 0.54f, h * 0.76f), lineStroke, StrokeCap.Round)
        }
    })
}

@Composable
internal fun SystemStorageIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val corner = CornerRadius(w * 0.13f)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.24f, h * 0.07f),
            size = Size(w * 0.52f, h * 0.86f),
            cornerRadius = corner,
        )
        drawRoundRect(
            color = color.darken(0.45f),
            topLeft = Offset(w * 0.31f, h * 0.17f),
            size = Size(w * 0.38f, h * 0.58f),
            cornerRadius = CornerRadius(w * 0.05f),
        )
        drawCircle(color = color.lighten(0.35f), radius = w * 0.035f, center = Offset(w * 0.5f, h * 0.84f))
    }
}

/**
 * 立体实心小屋图标（用于路径栏与返回根目录）。
 */
@Composable
fun HomeHouseIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Spacer(modifier.drawWithCache {
        val w = size.width
        val h = size.height
        val doorColor = Color(0xFF1A1D24).copy(alpha = 0.78f)
        val doorTopLeft = Offset(w * 0.41f, h * 0.57f)
        val doorSize = Size(w * 0.18f, h * 0.31f)
        val doorCorner = CornerRadius(w * 0.06f, w * 0.06f)

        val housePath = Path().apply {
            moveTo(w * 0.50f, h * 0.13f)
            lineTo(w * 0.88f, h * 0.46f)
            lineTo(w * 0.78f, h * 0.46f)
            lineTo(w * 0.78f, h * 0.82f)
            quadraticTo(w * 0.78f, h * 0.88f, w * 0.72f, h * 0.88f)
            lineTo(w * 0.28f, h * 0.88f)
            quadraticTo(w * 0.22f, h * 0.88f, w * 0.22f, h * 0.82f)
            lineTo(w * 0.22f, h * 0.46f)
            lineTo(w * 0.12f, h * 0.46f)
            close()
        }
        onDrawBehind {
            drawPath(path = housePath, color = color)
            drawRoundRect(
                color = doorColor,
                topLeft = doorTopLeft,
                size = doorSize,
                cornerRadius = doorCorner,
            )
        }
    })
}

/**
 * 四宫格切换图标（双色圆角实心块，更有分量感）。
 */
@Composable
fun GridToggleIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val gap = w * 0.14f
        val pad = w * 0.10f
        val cell = (w - pad * 2f - gap) / 2f
        val radius = CornerRadius(w * 0.12f, w * 0.12f)
        val second = pad + cell + gap

        drawRoundRect(color = color, topLeft = Offset(pad, pad), size = Size(cell, cell), cornerRadius = radius)
        drawRoundRect(color = color, topLeft = Offset(second, pad), size = Size(cell, cell), cornerRadius = radius)
        drawRoundRect(color = color, topLeft = Offset(pad, second), size = Size(cell, cell), cornerRadius = radius)
        drawRoundRect(color = color, topLeft = Offset(second, second), size = Size(cell, cell), cornerRadius = radius)
    }
}

/**
 * 列表切换图标（圆润加粗三横线 + 前置圆点）。
 */
@Composable
fun ListToggleIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 2.0.dp.toPx()
        val dotR = 1.4.dp.toPx()
        val ys = listOf(0.24f, 0.50f, 0.76f)
        for (yf in ys) {
            drawCircle(color = color, radius = dotR, center = Offset(size.width * 0.18f, size.height * yf))
            drawLine(
                color = color,
                start = Offset(size.width * 0.34f, size.height * yf),
                end = Offset(size.width * 0.88f, size.height * yf),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun ChevronRightSmallIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Spacer(modifier.drawWithCache {
        val strokePx = 1.8.dp.toPx()
        val p = Path().apply {
            moveTo(size.width * 0.34f, size.height * 0.20f)
            lineTo(size.width * 0.68f, size.height * 0.50f)
            lineTo(size.width * 0.34f, size.height * 0.80f)
        }
        onDrawBehind {
            drawPath(
                path = p,
                color = color,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    })
}

/**
 * 返回上一级圆润回旋箭头图标。
 */
@Composable
fun ReturnUpLevelIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokePx = 1.9.dp.toPx()

        val arrowHead = Path().apply {
            moveTo(w * 0.38f, h * 0.16f)
            lineTo(w * 0.16f, h * 0.36f)
            lineTo(w * 0.38f, h * 0.56f)
        }
        drawPath(
            path = arrowHead,
            color = color,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        val uTurn = Path().apply {
            moveTo(w * 0.20f, h * 0.36f)
            lineTo(w * 0.60f, h * 0.36f)
            quadraticTo(w * 0.84f, h * 0.36f, w * 0.84f, h * 0.58f)
            quadraticTo(w * 0.84f, h * 0.80f, w * 0.60f, h * 0.80f)
            lineTo(w * 0.26f, h * 0.80f)
        }
        drawPath(
            path = uTurn,
            color = color,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun PlusActionIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 2.1.dp.toPx()
        drawLine(color, Offset(size.width * 0.50f, size.height * 0.18f), Offset(size.width * 0.50f, size.height * 0.82f), strokePx, StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.18f, size.height * 0.50f), Offset(size.width * 0.82f, size.height * 0.50f), strokePx, StrokeCap.Round)
    }
}

@Composable
fun SelectAllIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.6.dp.toPx()
        val w = size.width
        val h = size.height
        val cr = CornerRadius(w * 0.18f, w * 0.18f)
        drawRoundRect(
            color = color.copy(alpha = 0.22f),
            topLeft = Offset(w * 0.14f, h * 0.14f),
            size = Size(w * 0.72f, h * 0.72f),
            cornerRadius = cr,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.14f, h * 0.14f),
            size = Size(w * 0.72f, h * 0.72f),
            cornerRadius = cr,
            style = Stroke(strokePx),
        )
        val check = Path().apply {
            moveTo(w * 0.30f, h * 0.52f)
            lineTo(w * 0.45f, h * 0.67f)
            lineTo(w * 0.72f, h * 0.35f)
        }
        drawPath(check, color, style = Stroke(strokePx * 1.05f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun CancelCrossSmallIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.8.dp.toPx()
        drawLine(color, Offset(size.width * 0.24f, size.height * 0.24f), Offset(size.width * 0.76f, size.height * 0.76f), strokePx, StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.76f, size.height * 0.24f), Offset(size.width * 0.24f, size.height * 0.76f), strokePx, StrokeCap.Round)
    }
}

@Composable
fun SelectionCircleIndicator(
    isSelected: Boolean,
    selectedFill: Color,
    selectedCheckColor: Color,
    unselectedFill: Color,
    modifier: Modifier = Modifier,
) {
    Spacer(modifier.drawWithCache {
        val r = size.minDimension * 0.46f
        val center = Offset(size.width / 2f, size.height / 2f)
        val checkStroke = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val ringStroke = Stroke(width = 1.3.dp.toPx())
        val check = Path().apply {
            moveTo(size.width * 0.28f, size.height * 0.52f)
            lineTo(size.width * 0.44f, size.height * 0.68f)
            lineTo(size.width * 0.73f, size.height * 0.34f)
        }
        val unselectedTint = unselectedFill.copy(alpha = 0.22f)
        onDrawBehind {
            if (isSelected) {
                drawCircle(color = selectedFill, radius = r, center = center)
                drawPath(path = check, color = selectedCheckColor, style = checkStroke)
            } else {
                drawCircle(color = unselectedTint, radius = r, center = center)
                drawCircle(color = unselectedFill, radius = r, center = center, style = ringStroke)
            }
        }
    })
}

// ==================== 底部双排操作栏双色调立体图标 ====================

@Composable
fun OpCompressIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokePx = 1.6.dp.toPx()
        val w = size.width
        val h = size.height
        val cr = CornerRadius(w * 0.16f, w * 0.16f)
        drawRoundRect(color.copy(alpha = 0.18f), Offset(w * 0.14f, h * 0.18f), Size(w * 0.72f, h * 0.66f), cr)
        drawRoundRect(color, Offset(w * 0.14f, h * 0.18f), Size(w * 0.72f, h * 0.66f), cr, style = Stroke(strokePx))
        drawLine(color, Offset(w * 0.50f, h * 0.22f), Offset(w * 0.50f, h * 0.56f), strokePx, StrokeCap.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.41f, h * 0.54f),
            size = Size(w * 0.18f, h * 0.20f),
            cornerRadius = CornerRadius(2.dp.toPx()),
        )
    }
}

@Composable
fun OpExtractIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokePx = 1.6.dp.toPx()
        val w = size.width
        val h = size.height
        val cr = CornerRadius(w * 0.14f, w * 0.14f)
        // 下半部压缩包底座（与 OpCompressIcon 视觉语言一致）
        drawRoundRect(
            color = color.copy(alpha = 0.18f),
            topLeft = Offset(w * 0.14f, h * 0.42f),
            size = Size(w * 0.72f, h * 0.44f),
            cornerRadius = cr,
        )
        val trayPath = Path().apply {
            moveTo(w * 0.14f, h * 0.46f)
            lineTo(w * 0.14f, h * 0.74f)
            quadraticTo(w * 0.14f, h * 0.86f, w * 0.26f, h * 0.86f)
            lineTo(w * 0.74f, h * 0.86f)
            quadraticTo(w * 0.86f, h * 0.86f, w * 0.86f, h * 0.74f)
            lineTo(w * 0.86f, h * 0.46f)
        }
        drawPath(trayPath, color, style = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // 向上解压出包箭头
        drawLine(color, Offset(w * 0.50f, h * 0.64f), Offset(w * 0.50f, h * 0.16f), strokePx, StrokeCap.Round)
        val arrowHead = Path().apply {
            moveTo(w * 0.32f, h * 0.34f)
            lineTo(w * 0.50f, h * 0.16f)
            lineTo(w * 0.68f, h * 0.34f)
        }
        drawPath(arrowHead, color, style = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun OpInfoIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokePx = 1.6.dp.toPx()
        val r = size.minDimension * 0.41f
        drawCircle(color.copy(alpha = 0.18f), radius = r)
        drawCircle(color, radius = r, style = Stroke(strokePx))
        drawCircle(color, radius = 1.25.dp.toPx(), center = Offset(size.width * 0.50f, size.height * 0.33f))
        drawLine(
            color = color,
            start = Offset(size.width * 0.50f, size.height * 0.46f),
            end = Offset(size.width * 0.50f, size.height * 0.70f),
            strokeWidth = strokePx * 1.1f,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun OpTerminalBoxIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokePx = 1.6.dp.toPx()
        val w = size.width
        val h = size.height
        val cr = CornerRadius(w * 0.16f, w * 0.16f)
        drawRoundRect(color.copy(alpha = 0.18f), Offset(w * 0.10f, h * 0.16f), Size(w * 0.80f, h * 0.68f), cr)
        drawRoundRect(color, Offset(w * 0.10f, h * 0.16f), Size(w * 0.80f, h * 0.68f), cr, style = Stroke(strokePx))
        val p = Path().apply {
            moveTo(w * 0.27f, h * 0.38f)
            lineTo(w * 0.42f, h * 0.50f)
            lineTo(w * 0.27f, h * 0.62f)
        }
        drawPath(p, color, style = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.49f, h * 0.62f), Offset(w * 0.72f, h * 0.62f), strokePx, StrokeCap.Round)
    }
}

@Composable
fun OpCopyIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokePx = 1.6.dp.toPx()
        val w = size.width
        val h = size.height
        val cr = CornerRadius(w * 0.14f, w * 0.14f)
        drawRoundRect(color.copy(alpha = 0.20f), Offset(w * 0.32f, h * 0.12f), Size(w * 0.54f, h * 0.58f), cr)
        drawRoundRect(color, Offset(w * 0.32f, h * 0.12f), Size(w * 0.54f, h * 0.58f), cr, style = Stroke(strokePx))
        drawRoundRect(color, Offset(w * 0.14f, h * 0.30f), Size(w * 0.54f, h * 0.58f), cr, style = Stroke(strokePx))
    }
}

@Composable
fun OpMoveScissorsIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokePx = 1.65.dp.toPx()
        val w = size.width
        val h = size.height
        drawLine(color, Offset(w * 0.18f, h * 0.50f), Offset(w * 0.80f, h * 0.50f), strokePx, StrokeCap.Round)
        val arrow = Path().apply {
            moveTo(w * 0.56f, h * 0.26f)
            lineTo(w * 0.82f, h * 0.50f)
            lineTo(w * 0.56f, h * 0.74f)
        }
        drawPath(arrow, color, style = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun OpRenamePencilIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokePx = 1.6.dp.toPx()
        val w = size.width
        val h = size.height
        val pencil = Path().apply {
            moveTo(w * 0.20f, h * 0.80f)
            lineTo(w * 0.26f, h * 0.58f)
            lineTo(w * 0.66f, h * 0.18f)
            lineTo(w * 0.82f, h * 0.34f)
            lineTo(w * 0.42f, h * 0.74f)
            close()
        }
        drawPath(pencil, color.copy(alpha = 0.22f))
        drawPath(pencil, color, style = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun OpDeleteTrashIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokePx = 1.6.dp.toPx()
        val w = size.width
        val h = size.height
        drawLine(color, Offset(w * 0.18f, h * 0.26f), Offset(w * 0.82f, h * 0.26f), strokePx, StrokeCap.Round)
        drawLine(color, Offset(w * 0.38f, h * 0.16f), Offset(w * 0.62f, h * 0.16f), strokePx, StrokeCap.Round)
        val body = Path().apply {
            moveTo(w * 0.26f, h * 0.26f)
            lineTo(w * 0.31f, h * 0.84f)
            lineTo(w * 0.69f, h * 0.84f)
            lineTo(w * 0.74f, h * 0.26f)
            close()
        }
        drawPath(body, color.copy(alpha = 0.18f))
        drawPath(body, color, style = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.42f, h * 0.42f), Offset(w * 0.44f, h * 0.70f), strokePx * 0.9f, StrokeCap.Round)
        drawLine(color, Offset(w * 0.58f, h * 0.42f), Offset(w * 0.56f, h * 0.70f), strokePx * 0.9f, StrokeCap.Round)
    }
}

/**
 * 编辑器设置入口精密 8 齿实面双色齿轮图标（iOS/macOS SF Symbols gearshape.fill 质感，
 * 与 FileFolderIcon / FileFilterIcon 圆润实面 + 双色立体层次完全统一）：
 * 8 枚圆角梯形精加工轮齿 + 实心齿盘 + 顶部柔光高光弧 + 深色内凹轴环 + #1A1B26 居中轴孔。
 */
@Composable
fun EditorGearIcon(color: Color, modifier: Modifier = Modifier) {
    Spacer(modifier.drawWithCache {
        val u = size.minDimension / 24f
        val pivot = Offset(12f * u, 12f * u)
        val cutoutInk = Color(0xFF1A1B26)
        val innerRingColor = color.darken(0.24f)
        val highlightColor = Color.White.copy(alpha = 0.24f)
        val arcTopLeft = Offset(5.15f * u, 5.15f * u)
        val arcSize = Size(13.7f * u, 13.7f * u)
        val arcStroke = Stroke(width = 0.95f * u, cap = StrokeCap.Round)

        val toothPath = Path().apply {
            moveTo(9.65f * u, 6.2f * u)
            lineTo(10.22f * u, 2.35f * u)
            quadraticTo(10.35f * u, 1.55f * u, 11.15f * u, 1.55f * u)
            lineTo(12.85f * u, 1.55f * u)
            quadraticTo(13.65f * u, 1.55f * u, 13.78f * u, 2.35f * u)
            lineTo(14.35f * u, 6.2f * u)
            close()
        }
        onDrawBehind {
            for (i in 0 until 8) {
                rotate(degrees = i * 45f, pivot = pivot) {
                    drawPath(path = toothPath, color = color)
                }
            }
            drawCircle(color = color, radius = 7.75f * u, center = pivot)
            drawArc(
                color = highlightColor,
                startAngle = -142f,
                sweepAngle = 104f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = arcStroke,
            )
            drawCircle(color = innerRingColor, radius = 5.45f * u, center = pivot)
            drawCircle(color = cutoutInk, radius = 3.45f * u, center = pivot)
        }
    })
}

/**
 * 「编辑」工具专属双色实面立体斜笔 + 书写基线图标（与 FileFolderIcon 视觉分量和立体质感 100% 统一）：
 * 45° 对称雕刻铅笔（深色圆润笔帽 + 负空间项圈 + 双切面立体笔杆 + 浅色木锥与深色笔尖）+ 底部圆角书写基线。
 */
@Composable
fun EditToolIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Spacer(modifier.drawWithCache {
        val u = size.minDimension / 24f
        val pivot = Offset(11.4f * u, 11.4f * u)
        val capColor = color.darken(0.24f)
        val barrelLight = color.lighten(0.14f)
        val barrelMain = color
        val coneColor = color.lighten(0.26f)
        val tipColor = color.darken(0.30f)
        val highlightColor = Color.White.copy(alpha = 0.28f)
        val left = 8.7f * u
        val mid = 11.4f * u
        val right = 14.1f * u
        val bodyTop = 6.9f * u
        val bodyBottom = 16.4f * u

        val capPath = Path().apply {
            moveTo(left, 5.5f * u)
            lineTo(left, 3.5f * u)
            quadraticTo(left, 1.9f * u, left + 1.6f * u, 1.9f * u)
            lineTo(right - 1.6f * u, 1.9f * u)
            quadraticTo(right, 1.9f * u, right, 3.5f * u)
            lineTo(right, 5.5f * u)
            close()
        }
        val conePath = Path().apply {
            moveTo(left, bodyBottom)
            lineTo(right, bodyBottom)
            lineTo(mid + 0.35f * u, 21.1f * u)
            quadraticTo(mid, 21.7f * u, mid - 0.35f * u, 21.1f * u)
            close()
        }
        val nibPath = Path().apply {
            moveTo(10.15f * u, 19.15f * u)
            lineTo(12.65f * u, 19.15f * u)
            lineTo(mid + 0.35f * u, 21.1f * u)
            quadraticTo(mid, 21.7f * u, mid - 0.35f * u, 21.1f * u)
            close()
        }
        val baseTopLeft = Offset(8.4f * u, 18.8f * u)
        val baseSize = Size(12.0f * u, 2.2f * u)
        val baseCorner = CornerRadius(1.1f * u, 1.1f * u)
        onDrawBehind {
            rotate(degrees = 45f, pivot = pivot) {
                drawPath(path = capPath, color = capColor)
                drawRect(color = barrelLight, topLeft = Offset(left, bodyTop), size = Size(mid - left, bodyBottom - bodyTop))
                drawRect(color = barrelMain, topLeft = Offset(mid, bodyTop), size = Size(right - mid, bodyBottom - bodyTop))
                drawLine(
                    color = highlightColor,
                    start = Offset(9.85f * u, bodyTop + 0.7f * u),
                    end = Offset(9.85f * u, bodyBottom - 0.7f * u),
                    strokeWidth = 0.8f * u,
                    cap = StrokeCap.Round,
                )
                drawPath(path = conePath, color = coneColor)
                drawPath(path = nibPath, color = tipColor)
            }
            drawRoundRect(color = capColor, topLeft = baseTopLeft, size = baseSize, cornerRadius = baseCorner)
        }
    })
}
