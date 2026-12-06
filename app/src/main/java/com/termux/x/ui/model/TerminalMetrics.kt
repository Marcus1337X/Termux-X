package com.termux.x.ui.model

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 严格遵循上游 termux/termux-app 源码的终端默认字号与屏幕宽度度量：
 * - TermuxAppSharedPreferences.java:
 *     defaultFontSize = Math.round(12 * dipInPixels)
 *     if (defaultFontSize % 2 == 1) defaultFontSize--
 * - TermuxPropertyConstants.java:
 *     DEFAULT_IVALUE_TERMINAL_MARGIN_HORIZONTAL = 3dp
 * - TerminalRenderer.java:
 *     mFontWidth = paint.measureText("X"), mFontLineSpacing = ceil(paint.getFontSpacing())
 * - TerminalView.java:
 *     newColumns = max(4, (int) (viewWidth / mFontWidth))
 *     newRows = max(4, (viewHeight - mFontLineSpacingAndAscent) / mFontLineSpacing)
 */
object TermuxGridDefaults {
    const val DEFAULT_FONT_SIZE_DP = 12f
    val MARGIN_HORIZONTAL: Dp = 3.dp
}

@Immutable
data class TerminalGridMetrics(
    val textSizePx: Float,
    val fontWidthPx: Float,
    val fontLineSpacingPx: Int,
    val fontAscentPx: Int,
    val fontLineSpacingAndAscentPx: Int,
    val columns: Int,
) {
    fun computeRows(viewHeightPx: Float): Int {
        val safeHeight = viewHeightPx.coerceAtLeast(fontLineSpacingPx.toFloat())
        return max(
            4,
            ((safeHeight - fontLineSpacingAndAscentPx) / fontLineSpacingPx).toInt(),
        )
    }
}

fun computeTermuxGridMetrics(
    viewWidthPx: Float,
    density: Float,
): TerminalGridMetrics {
    val safeWidth = viewWidthPx.coerceAtLeast(160f)
    val safeDensity = density.coerceAtLeast(1f)

    // TermuxAppSharedPreferences.getDefaultFontSizes(): round(12 * dipInPixels)，奇数减 1 对齐偶数步进
    var defaultFontPx = (TermuxGridDefaults.DEFAULT_FONT_SIZE_DP * safeDensity).roundToInt()
    if (defaultFontPx % 2 == 1) {
        defaultFontPx -= 1
    }
    val textSizePx = defaultFontPx.coerceAtLeast(12).toFloat()

    val paint = Paint().apply {
        typeface = Typeface.MONOSPACE
        isAntiAlias = true
        textSize = textSizePx
    }

    val fontWidthPx = paint.measureText("X").coerceAtLeast(1f)
    val fontLineSpacingPx = ceil(paint.fontSpacing.toDouble()).toInt().coerceAtLeast(1)
    val fontAscentPx = ceil(paint.ascent().toDouble()).toInt()
    val fontLineSpacingAndAscentPx = fontLineSpacingPx + fontAscentPx
    val finalColumns = max(4, (safeWidth / fontWidthPx).toInt())

    return TerminalGridMetrics(
        textSizePx = textSizePx,
        fontWidthPx = fontWidthPx,
        fontLineSpacingPx = fontLineSpacingPx,
        fontAscentPx = fontAscentPx,
        fontLineSpacingAndAscentPx = fontLineSpacingAndAscentPx,
        columns = finalColumns,
    )
}
