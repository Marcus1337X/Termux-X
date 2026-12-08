package com.termux.x.ui.model

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.termux.x.R
import java.io.File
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

enum class TerminalColorPreset(
    val id: String,
    val label: String,
    val foregroundArgb: Int,
    val ansi16: IntArray?,
    val previewSwatches: IntArray,
) {
    TokyoNight(
        id = "tokyo_night",
        label = "Tokyo Night",
        foregroundArgb = 0xFFC0CAF5.toInt(),
        ansi16 = intArrayOf(
            // 0..7 标准色（Ghostty / Kitty 官方完整版 Tokyo Night）
            0xFF15161E.toInt(), 0xFFF7768E.toInt(), 0xFF9ECE6A.toInt(), 0xFFE0AF68.toInt(),
            0xFF7AA2F7.toInt(), 0xFFBB9AF7.toInt(), 0xFF7DCFFF.toInt(), 0xFFA9B1D6.toInt(),
            // 8..15 高亮色（明显明度与饱和度阶梯）
            0xFF414868.toInt(), 0xFFFF899D.toInt(), 0xFF9FE044.toInt(), 0xFFFABA4A.toInt(),
            0xFF8DB0FF.toInt(), 0xFFC7A9FF.toInt(), 0xFFA4DAFF.toInt(), 0xFFC0CAF5.toInt(),
        ),
        previewSwatches = intArrayOf(
            0xFFFF899D.toInt(), 0xFF9FE044.toInt(), 0xFFFABA4A.toInt(),
            0xFF8DB0FF.toInt(), 0xFFC7A9FF.toInt(), 0xFFA4DAFF.toInt(),
        ),
    ),
    ModernVivid(
        id = "modern_vivid",
        label = "校准高彩",
        foregroundArgb = 0xFFE6EDF3.toInt(),
        ansi16 = intArrayOf(
            // 0..7 饱满稳重（Ghostty / iTerm2 / Warp 风格）
            0xFF15161E.toInt(), 0xFFE05263.toInt(), 0xFF4AC97B.toInt(), 0xFFE5B54D.toInt(),
            0xFF548CF7.toInt(), 0xFFB97CF7.toInt(), 0xFF39C5CF.toInt(), 0xFFC8D0E0.toInt(),
            // 8..15 通透高明度
            0xFF636D83.toInt(), 0xFFFF6E80.toInt(), 0xFF73F09D.toInt(), 0xFFFFD866.toInt(),
            0xFF7CB2FF.toInt(), 0xFFDA9BFF.toInt(), 0xFF66F0FA.toInt(), 0xFFFFFFFF.toInt(),
        ),
        previewSwatches = intArrayOf(
            0xFFFF6E80.toInt(), 0xFF73F09D.toInt(), 0xFFFFD866.toInt(),
            0xFF7CB2FF.toInt(), 0xFFDA9BFF.toInt(), 0xFF66F0FA.toInt(),
        ),
    ),
    TermuxClassic(
        id = "termux_classic",
        label = "原版鲜艳",
        foregroundArgb = 0xFFFFFFFF.toInt(),
        ansi16 = null,
        previewSwatches = intArrayOf(
            0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0xFFFFFF00.toInt(),
            0xFF5C5CFF.toInt(), 0xFFFF00FF.toInt(), 0xFF00FFFF.toInt(),
        ),
    );

    companion object {
        val DEFAULT: TerminalColorPreset = TokyoNight

        fun fromId(id: String?): TerminalColorPreset =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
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
    private const val KEY_COLOR_PRESET = "terminal_color_preset"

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

    fun loadColorPreset(context: Context): TerminalColorPreset {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return TerminalColorPreset.fromId(prefs.getString(KEY_COLOR_PRESET, null))
    }

    fun saveColorPreset(context: Context, preset: TerminalColorPreset) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_COLOR_PRESET, preset.id)
            .apply()
    }
}

/**
 * 遵循原版 Termux 字体加载规则：
 * 1. 若用户通过 Termux 配置/命令放置了 `~/.termux/font.ttf` 且有效，优先加载并按 mtime+size 缓存（文件变更自动热重载）；
 * 2. 否则默认使用内置的 Maple Mono NF CN SemiBold。
 */
object TerminalFontResolver {
    private val customFontFile = File("/data/data/com.termux/files/home/.termux/font.ttf")

    @Volatile
    private var cachedMtime: Long = Long.MIN_VALUE

    @Volatile
    private var cachedLength: Long = -1L

    @Volatile
    private var cachedCustomTypeface: Typeface? = null

    fun resolve(context: Context): Typeface {
        val file = customFontFile
        if (file.isFile && file.canRead()) {
            val len = file.length()
            val mtime = file.lastModified()
            if (len > 0L) {
                val cached = cachedCustomTypeface
                if (cached != null && cachedMtime == mtime && cachedLength == len) {
                    return cached
                }
                val loaded = runCatching { Typeface.createFromFile(file) }.getOrNull()
                if (loaded != null) {
                    cachedCustomTypeface = loaded
                    cachedMtime = mtime
                    cachedLength = len
                    return loaded
                }
            }
        } else if (cachedCustomTypeface != null) {
            cachedCustomTypeface = null
            cachedMtime = Long.MIN_VALUE
            cachedLength = -1L
        }
        return ResourcesCompat.getFont(context, R.font.maple_mono_nf_cn_semibold) ?: Typeface.MONOSPACE
    }

    fun currentSignature(): Long {
        val file = customFontFile
        return if (file.isFile && file.canRead()) {
            file.lastModified() * 31L + file.length()
        } else {
            0L
        }
    }
}
