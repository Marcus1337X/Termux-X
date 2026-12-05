package com.termux.x.ui.components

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
import androidx.compose.ui.unit.dp

/**
 * 普通文件夹轮廓图标（复刻 01/03.png）。
 */
@Composable
fun FileFolderIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.6.dp.toPx()
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.12f, h * 0.24f)
            lineTo(w * 0.42f, h * 0.24f)
            lineTo(w * 0.50f, h * 0.34f)
            lineTo(w * 0.88f, h * 0.34f)
            lineTo(w * 0.88f, h * 0.82f)
            lineTo(w * 0.12f, h * 0.82f)
            close()
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        // 文件夹翻盖横线
        drawLine(
            color = color,
            start = Offset(w * 0.12f, h * 0.44f),
            end = Offset(w * 0.88f, h * 0.44f),
            strokeWidth = strokePx * 0.85f,
        )
    }
}

/**
 * 项目代码文件夹图标（带内部 <> 符号，复刻 02/04.png）。
 */
@Composable
fun ProjectFolderIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.55.dp.toPx()
        val w = size.width
        val h = size.height
        val folderPath = Path().apply {
            moveTo(w * 0.10f, h * 0.22f)
            lineTo(w * 0.40f, h * 0.22f)
            lineTo(w * 0.48f, h * 0.33f)
            lineTo(w * 0.90f, h * 0.33f)
            lineTo(w * 0.90f, h * 0.82f)
            lineTo(w * 0.10f, h * 0.82f)
            close()
        }
        drawPath(
            path = folderPath,
            color = color,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        // 内部 < > 符号
        val codeStroke = strokePx * 0.9f
        val leftBracket = Path().apply {
            moveTo(w * 0.43f, h * 0.47f)
            lineTo(w * 0.31f, h * 0.58f)
            lineTo(w * 0.43f, h * 0.69f)
        }
        val rightBracket = Path().apply {
            moveTo(w * 0.57f, h * 0.47f)
            lineTo(w * 0.69f, h * 0.58f)
            lineTo(w * 0.57f, h * 0.69f)
        }
        drawPath(leftBracket, color, style = Stroke(codeStroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(rightBracket, color, style = Stroke(codeStroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/**
 * 普通文件文档图标（复刻 01/03.png）。
 */
@Composable
fun FileDocumentIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.55.dp.toPx()
        val w = size.width
        val h = size.height
        val docPath = Path().apply {
            moveTo(w * 0.22f, h * 0.14f)
            lineTo(w * 0.60f, h * 0.14f)
            lineTo(w * 0.80f, h * 0.34f)
            lineTo(w * 0.80f, h * 0.86f)
            lineTo(w * 0.22f, h * 0.86f)
            close()
        }
        drawPath(
            path = docPath,
            color = color,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        // 文档内部两条文字横线
        drawLine(
            color = color,
            start = Offset(w * 0.35f, h * 0.50f),
            end = Offset(w * 0.67f, h * 0.50f),
            strokeWidth = strokePx * 0.9f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(w * 0.35f, h * 0.67f),
            end = Offset(w * 0.58f, h * 0.67f),
            strokeWidth = strokePx * 0.9f,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * 路径栏小房子图标（复刻 01/03.png）。
 */
@Composable
fun HomeHouseIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.45.dp.toPx()
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.16f, h * 0.48f)
            lineTo(w * 0.50f, h * 0.18f)
            lineTo(w * 0.84f, h * 0.48f)
            lineTo(w * 0.84f, h * 0.84f)
            lineTo(w * 0.16f, h * 0.84f)
            close()
        }
        drawPath(path, color, style = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(
            color = color,
            start = Offset(w * 0.50f, h * 0.60f),
            end = Offset(w * 0.50f, h * 0.84f),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * 右上角网格视图切换图标（田字圆角方框，复刻 01/02.png）。
 */
@Composable
fun GridToggleIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.5.dp.toPx()
        val inset = size.width * 0.14f
        val boxSize = size.width - inset * 2
        drawRoundRect(
            color = color,
            topLeft = Offset(inset, inset),
            size = Size(boxSize, boxSize),
            cornerRadius = CornerRadius(3.dp.toPx()),
            style = Stroke(width = strokePx),
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.5f, inset),
            end = Offset(size.width * 0.5f, inset + boxSize),
            strokeWidth = strokePx,
        )
        drawLine(
            color = color,
            start = Offset(inset, size.height * 0.5f),
            end = Offset(inset + boxSize, size.height * 0.5f),
            strokeWidth = strokePx,
        )
    }
}

/**
 * 右上角列表视图切换图标（三行点+横线，复刻 03/04.png）。
 */
@Composable
fun ListToggleIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.5.dp.toPx()
        val dotR = 1.2.dp.toPx()
        val ys = floatArrayOf(size.height * 0.25f, size.height * 0.50f, size.height * 0.75f)
        for (y in ys) {
            drawCircle(color = color, radius = dotR, center = Offset(size.width * 0.20f, y))
            drawLine(
                color = color,
                start = Offset(size.width * 0.36f, y),
                end = Offset(size.width * 0.86f, y),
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
    Canvas(modifier = modifier) {
        val strokePx = 1.3.dp.toPx()
        val path = Path().apply {
            moveTo(size.width * 0.34f, size.height * 0.22f)
            lineTo(size.width * 0.66f, size.height * 0.50f)
            lineTo(size.width * 0.34f, size.height * 0.78f)
        }
        drawPath(path, color, style = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/**
 * 返回上一级目录回旋箭头图标（U 形回旋折返向上/左箭头）。
 */
@Composable
fun ReturnUpLevelIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.65.dp.toPx()
        val w = size.width
        val h = size.height

        // 下方水平起点 -> 右侧半圆回旋 -> 上方水平向左箭头主干
        val shaft = Path().apply {
            moveTo(w * 0.28f, h * 0.78f)
            lineTo(w * 0.62f, h * 0.78f)
            cubicTo(
                w * 0.88f, h * 0.78f,
                w * 0.88f, h * 0.34f,
                w * 0.62f, h * 0.34f,
            )
            lineTo(w * 0.20f, h * 0.34f)
        }
        drawPath(
            path = shaft,
            color = color,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // 左上方箭头尖端
        val arrowHead = Path().apply {
            moveTo(w * 0.38f, h * 0.16f)
            lineTo(w * 0.18f, h * 0.34f)
            lineTo(w * 0.38f, h * 0.52f)
        }
        drawPath(
            path = arrowHead,
            color = color,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/**
 * 新建加号矢量图标。
 */
@Composable
fun PlusActionIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.8.dp.toPx()
        val inset = size.width * 0.20f
        val midX = size.width * 0.5f
        val midY = size.height * 0.5f
        drawLine(color, Offset(inset, midY), Offset(size.width - inset, midY), strokePx, StrokeCap.Round)
        drawLine(color, Offset(midX, inset), Offset(midX, size.height - inset), strokePx, StrokeCap.Round)
    }
}

/**
 * 全选图标（复刻 05~08.png 底部选择控制行「全选」图标）。
 */
@Composable
fun SelectAllIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.35.dp.toPx()
        val w = size.width
        val h = size.height
        val check1 = Path().apply {
            moveTo(w * 0.10f, h * 0.30f)
            lineTo(w * 0.22f, h * 0.42f)
            lineTo(w * 0.38f, h * 0.20f)
        }
        val check2 = Path().apply {
            moveTo(w * 0.10f, h * 0.70f)
            lineTo(w * 0.22f, h * 0.82f)
            lineTo(w * 0.38f, h * 0.60f)
        }
        drawPath(check1, color, style = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(check2, color, style = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.50f, h * 0.28f), Offset(w * 0.90f, h * 0.28f), strokePx, StrokeCap.Round)
        drawLine(color, Offset(w * 0.50f, h * 0.52f), Offset(w * 0.90f, h * 0.52f), strokePx, StrokeCap.Round)
        drawLine(color, Offset(w * 0.50f, h * 0.76f), Offset(w * 0.90f, h * 0.76f), strokePx, StrokeCap.Round)
    }
}

@Composable
fun CancelCrossSmallIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.4.dp.toPx()
        val inset = size.width * 0.22f
        drawLine(color, Offset(inset, inset), Offset(size.width - inset, size.height - inset), strokePx, StrokeCap.Round)
        drawLine(color, Offset(size.width - inset, inset), Offset(inset, size.height - inset), strokePx, StrokeCap.Round)
    }
}

/**
 * 选择模式圆点/勾选徽章（复刻 05~08.png）。
 */
@Composable
fun SelectionCircleIndicator(
    isSelected: Boolean,
    selectedFill: Color,
    selectedCheckColor: Color,
    unselectedFill: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val radius = size.minDimension * 0.5f
        if (isSelected) {
            drawCircle(color = selectedFill, radius = radius)
            val strokePx = 1.8.dp.toPx()
            val checkPath = Path().apply {
                moveTo(size.width * 0.27f, size.height * 0.52f)
                lineTo(size.width * 0.44f, size.height * 0.68f)
                lineTo(size.width * 0.74f, size.height * 0.34f)
            }
            drawPath(
                path = checkPath,
                color = selectedCheckColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        } else {
            drawCircle(color = unselectedFill, radius = radius)
        }
    }
}

// --- 选择模式双排 8 项操作图标（复刻 05~08.png） ---

@Composable
fun OpCompressIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokePx = 1.45.dp.toPx()
        val w = size.width
        val h = size.height
        val doc = Path().apply {
            moveTo(w * 0.22f, h * 0.14f)
            lineTo(w * 0.60f, h * 0.14f)
            lineTo(w * 0.78f, h * 0.32f)
            lineTo(w * 0.78f, h * 0.86f)
            lineTo(w * 0.22f, h * 0.86f)
            close()
        }
        drawPath(doc, color, style = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // 拉链齿
        val xs = floatArrayOf(w * 0.46f, w * 0.54f, w * 0.46f, w * 0.54f)
        val ys = floatArrayOf(h * 0.32f, h * 0.44f, h * 0.56f, h * 0.68f)
        for (i in xs.indices) {
            drawCircle(color, radius = 1.1.dp.toPx(), center = Offset(xs[i], ys[i]))
        }
    }
}

@Composable
fun OpPathLinkIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokePx = 1.5.dp.toPx()
        val w = size.width
        val h = size.height
        rotate(degrees = -45f) {
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.14f, h * 0.36f),
                size = Size(w * 0.36f, h * 0.28f),
                cornerRadius = CornerRadius(h * 0.14f),
                style = Stroke(strokePx),
            )
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.50f, h * 0.36f),
                size = Size(w * 0.36f, h * 0.28f),
                cornerRadius = CornerRadius(h * 0.14f),
                style = Stroke(strokePx),
            )
            drawLine(color, Offset(w * 0.40f, h * 0.50f), Offset(w * 0.60f, h * 0.50f), strokePx, StrokeCap.Round)
        }
    }
}

@Composable
fun OpInfoIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokePx = 1.5.dp.toPx()
        drawCircle(color, radius = size.minDimension * 0.40f, style = Stroke(strokePx))
        drawCircle(color, radius = 1.1.dp.toPx(), center = Offset(size.width * 0.50f, size.height * 0.34f))
        drawLine(
            color = color,
            start = Offset(size.width * 0.50f, size.height * 0.48f),
            end = Offset(size.width * 0.50f, size.height * 0.70f),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun OpTerminalBoxIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokePx = 1.45.dp.toPx()
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.12f, h * 0.18f),
            size = Size(w * 0.76f, h * 0.64f),
            cornerRadius = CornerRadius(3.dp.toPx()),
            style = Stroke(strokePx),
        )
        val chevron = Path().apply {
            moveTo(w * 0.28f, h * 0.38f)
            lineTo(w * 0.44f, h * 0.50f)
            lineTo(w * 0.28f, h * 0.62f)
        }
        drawPath(chevron, color, style = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.52f, h * 0.62f), Offset(w * 0.72f, h * 0.62f), strokePx, StrokeCap.Round)
    }
}

@Composable
fun OpCopyIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokePx = 1.45.dp.toPx()
        val w = size.width
        val h = size.height
        val corner = CornerRadius(2.5.dp.toPx())
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.32f, h * 0.16f),
            size = Size(w * 0.52f, h * 0.52f),
            cornerRadius = corner,
            style = Stroke(strokePx),
        )
        val backPath = Path().apply {
            moveTo(w * 0.32f, h * 0.34f)
            lineTo(w * 0.18f, h * 0.34f)
            lineTo(w * 0.18f, h * 0.84f)
            lineTo(w * 0.68f, h * 0.84f)
            lineTo(w * 0.68f, h * 0.68f)
        }
        drawPath(backPath, color, style = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun OpMoveScissorsIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokePx = 1.45.dp.toPx()
        val w = size.width
        val h = size.height
        val ringR = w * 0.12f
        drawCircle(color, radius = ringR, center = Offset(w * 0.28f, h * 0.28f), style = Stroke(strokePx))
        drawCircle(color, radius = ringR, center = Offset(w * 0.28f, h * 0.72f), style = Stroke(strokePx))
        drawLine(color, Offset(w * 0.38f, h * 0.36f), Offset(w * 0.82f, h * 0.74f), strokePx, StrokeCap.Round)
        drawLine(color, Offset(w * 0.38f, h * 0.64f), Offset(w * 0.82f, h * 0.26f), strokePx, StrokeCap.Round)
    }
}

@Composable
fun OpRenamePencilIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokePx = 1.45.dp.toPx()
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.18f, h * 0.82f)
            lineTo(w * 0.24f, h * 0.58f)
            lineTo(w * 0.68f, h * 0.14f)
            lineTo(w * 0.86f, h * 0.32f)
            lineTo(w * 0.42f, h * 0.76f)
            close()
        }
        drawPath(path, color, style = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun OpDeleteTrashIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokePx = 1.45.dp.toPx()
        val w = size.width
        val h = size.height
        // 顶盖横线与提手
        drawLine(color, Offset(w * 0.18f, h * 0.28f), Offset(w * 0.82f, h * 0.28f), strokePx, StrokeCap.Round)
        drawLine(color, Offset(w * 0.38f, h * 0.18f), Offset(w * 0.62f, h * 0.18f), strokePx, StrokeCap.Round)
        // 桶身
        val body = Path().apply {
            moveTo(w * 0.26f, h * 0.28f)
            lineTo(w * 0.31f, h * 0.84f)
            lineTo(w * 0.69f, h * 0.84f)
            lineTo(w * 0.74f, h * 0.28f)
        }
        drawPath(body, color, style = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // 桶内竖纹
        drawLine(color, Offset(w * 0.44f, h * 0.44f), Offset(w * 0.44f, h * 0.70f), strokePx * 0.9f, StrokeCap.Round)
        drawLine(color, Offset(w * 0.56f, h * 0.44f), Offset(w * 0.56f, h * 0.70f), strokePx * 0.9f, StrokeCap.Round)
    }
}
