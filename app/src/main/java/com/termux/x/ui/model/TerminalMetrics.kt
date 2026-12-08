package com.termux.x.ui.model

import android.content.Context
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
    const val MIN_TEXT_SIZE_PX = 8
    const val MAX_FONT_SIZE_DP = 24f
    const val TARGET_MAX_COLS = 160
    val MARGIN_HORIZONTAL: Dp = 3.dp
    val PRESET_COLS: List<Int> = listOf(60, 80, 100, 120, 140)
}

@Immutable
data class TerminalWidthStep(
    val cols: Int,
    val textSizePx: Int,
)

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

fun computeDefaultTermuxTextSizePx(density: Float): Int {
    val safeDensity = density.coerceAtLeast(1f)
    var defaultFontPx = (TermuxGridDefaults.DEFAULT_FONT_SIZE_DP * safeDensity).roundToInt()
    if (defaultFontPx % 2 == 1) {
        defaultFontPx -= 1
    }
    return defaultFontPx.coerceAtLeast(12)
}

fun computeMaxTermuxTextSizePx(density: Float): Int {
    val safeDensity = density.coerceAtLeast(1f)
    return (TermuxGridDefaults.MAX_FONT_SIZE_DP * safeDensity).roundToInt().coerceAtLeast(24)
}

/**
 * 计算当前终端可用宽度下，所有不重复列宽（cols）对应的最优整数像素字号序列（按 cols 从窄到宽升序）。
 * 同一 cols 若对应多个字号，保留最大（最清晰）的整数像素字号。
 */
fun computeTerminalWidthSteps(
    viewWidthPx: Float,
    density: Float,
    typeface: Typeface = Typeface.MONOSPACE,
): List<TerminalWidthStep> {
    val safeWidth = viewWidthPx.coerceAtLeast(160f)
    val maxPx = computeMaxTermuxTextSizePx(density)
    val minPx = TermuxGridDefaults.MIN_TEXT_SIZE_PX

    val paint = Paint().apply {
        this.typeface = typeface
        isAntiAlias = true
    }

    val steps = ArrayList<TerminalWidthStep>(maxPx - minPx + 1)
    var lastCols = -1
    for (px in maxPx downTo minPx) {
        paint.textSize = px.toFloat()
        val fontWidth = paint.measureText("X").coerceAtLeast(1f)
        val cols = max(4, (safeWidth / fontWidth).toInt())
        if (cols != lastCols) {
            steps.add(TerminalWidthStep(cols = cols, textSizePx = px))
            lastCols = cols
        }
        if (cols >= TermuxGridDefaults.TARGET_MAX_COLS) {
            break
        }
    }
    return steps
}

/**
 * 为目标列宽（cols）匹配最清晰（字号最大）且实际列数 >= targetCols 的整数像素字号，
 * 确保 80/100/120 列等 TUI 界面不会因少 1 列导致意外折行。
 */
fun findTextSizePxForTargetCols(
    steps: List<TerminalWidthStep>,
    targetCols: Int,
): Int {
    if (steps.isEmpty()) return 24
    val match = steps.firstOrNull { it.cols >= targetCols }
    return (match ?: steps.last()).textSizePx
}

fun computeTermuxGridMetrics(
    viewWidthPx: Float,
    density: Float,
    overrideTextSizePx: Int? = null,
    typeface: Typeface = Typeface.MONOSPACE,
): TerminalGridMetrics {
    val safeWidth = viewWidthPx.coerceAtLeast(160f)
    val textSizePx = (overrideTextSizePx ?: computeDefaultTermuxTextSizePx(density))
        .coerceIn(TermuxGridDefaults.MIN_TEXT_SIZE_PX, computeMaxTermuxTextSizePx(density))
        .toFloat()

    val paint = Paint().apply {
        this.typeface = typeface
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

object TerminalDisplayPrefs {
    private const val PREFS_NAME = "termux_x_terminal_prefs"
    private const val KEY_TEXT_SIZE_PX = "terminal_text_size_px"

    fun loadTextSizePx(context: Context): Int? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getInt(KEY_TEXT_SIZE_PX, 0)
        return saved.takeIf { it >= TermuxGridDefaults.MIN_TEXT_SIZE_PX }
    }

    fun saveTextSizePx(context: Context, textSizePx: Int?) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        if (textSizePx == null) {
            editor.remove(KEY_TEXT_SIZE_PX)
        } else {
            editor.putInt(KEY_TEXT_SIZE_PX, textSizePx)
        }
        editor.apply()
    }
}
