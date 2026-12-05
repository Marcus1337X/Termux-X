package com.termux.x.ui.model

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.max

/**
 * 参考 termux/termux-app 源码的终端网格与字号度量计算：
 * - TerminalRenderer.java: mFontWidth = paint.measureText("X"), mFontLineSpacing = ceil(paint.getFontSpacing())
 * - TerminalView.java: newColumns = max(4, (int) (viewWidth / mFontWidth)),
 *                      newRows = max(4, (viewHeight - mFontLineSpacingAndAscent) / mFontLineSpacing)
 * - TermuxPropertyConstants.java: DEFAULT_IVALUE_TERMINAL_MARGIN_HORIZONTAL = 3dp,
 *                                 DEFAULT_IVALUE_TERMINAL_MARGIN_VERTICAL = 0dp
 *
 * 默认目标列数为 80（对应 `tput cols` = 80）。
 */
object TermuxGridDefaults {
    const val DEFAULT_COLUMNS = 80
    val MARGIN_HORIZONTAL: Dp = 3.dp
    val MARGIN_VERTICAL: Dp = 0.dp
}

data class TerminalGridMetrics(
    val textSizePx: Float,
    val fontWidthPx: Float,
    val fontLineSpacingPx: Int,
    val fontAscentPx: Int,
    val fontLineSpacingAndAscentPx: Int,
    val columns: Int,
    val rows: Int,
)

fun computeTermuxGridMetrics(
    viewWidthPx: Float,
    viewHeightPx: Float,
    targetColumns: Int = TermuxGridDefaults.DEFAULT_COLUMNS,
): TerminalGridMetrics {
    val safeWidth = viewWidthPx.coerceAtLeast(160f)
    val safeHeight = viewHeightPx.coerceAtLeast(160f)
    val colsTarget = targetColumns.coerceAtLeast(4)

    val paint = Paint().apply {
        typeface = Typeface.MONOSPACE
        isAntiAlias = true
    }

    // 初始按等宽字体典型宽高比估算，再以 Paint.measureText("X") 迭代求解精确字号
    var textSizePx = (safeWidth / colsTarget) / 0.60f
    repeat(4) {
        paint.textSize = textSizePx
        val measured = paint.measureText("X")
        if (measured > 0f) {
            textSizePx *= (safeWidth / colsTarget) / measured
        }
    }

    // 精确收敛，保证 floor(viewWidth / mFontWidth) == targetColumns
    paint.textSize = textSizePx
    var measuredWidth = paint.measureText("X")
    var computedCols = max(4, (safeWidth / measuredWidth).toInt())

    var step = 0
    while (computedCols < colsTarget && step < 16) {
        textSizePx *= 0.995f
        paint.textSize = textSizePx
        measuredWidth = paint.measureText("X")
        computedCols = max(4, (safeWidth / measuredWidth).toInt())
        step++
    }
    step = 0
    while (computedCols > colsTarget && step < 16) {
        val candidate = textSizePx * 1.004f
        paint.textSize = candidate
        val candidateWidth = paint.measureText("X")
        val candidateCols = max(4, (safeWidth / candidateWidth).toInt())
        if (candidateCols >= colsTarget) {
            textSizePx = candidate
            measuredWidth = candidateWidth
            computedCols = candidateCols
        } else {
            paint.textSize = textSizePx
            break
        }
        step++
    }

    paint.textSize = textSizePx
    val fontWidthPx = paint.measureText("X").coerceAtLeast(1f)
    val fontLineSpacingPx = ceil(paint.fontSpacing.toDouble()).toInt().coerceAtLeast(1)
    val fontAscentPx = ceil(paint.ascent().toDouble()).toInt()
    val fontLineSpacingAndAscentPx = fontLineSpacingPx + fontAscentPx

    val finalColumns = max(4, (safeWidth / fontWidthPx).toInt())
    val finalRows = max(
        4,
        ((safeHeight - fontLineSpacingAndAscentPx) / fontLineSpacingPx).toInt(),
    )

    return TerminalGridMetrics(
        textSizePx = textSizePx,
        fontWidthPx = fontWidthPx,
        fontLineSpacingPx = fontLineSpacingPx,
        fontAscentPx = fontAscentPx,
        fontLineSpacingAndAscentPx = fontLineSpacingAndAscentPx,
        columns = finalColumns,
        rows = finalRows,
    )
}
