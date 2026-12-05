package com.termux.x.ui

import android.os.Build
import android.view.RoundedCorner
import android.view.ViewTreeObserver
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.termux.x.ui.components.TerminalActivePromptBox
import com.termux.x.ui.components.TerminalOutputRow
import com.termux.x.ui.model.TerminalMockData
import com.termux.x.ui.model.TermuxGridDefaults
import com.termux.x.ui.model.computeTermuxGridMetrics
import com.termux.x.ui.theme.LeafGreenDarkColors
import com.termux.x.ui.theme.TermuxXTheme
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.sqrt

private const val ACTIVE_PROMPT_KEY = "terminal_active_prompt"

private data class AdaptiveScreenCorners(
    val topStart: Dp,
    val topEnd: Dp,
    val bottomEnd: Dp,
    val bottomStart: Dp,
) {
    fun toShape(): RoundedCornerShape = RoundedCornerShape(
        topStart = topStart,
        topEnd = topEnd,
        bottomEnd = bottomEnd,
        bottomStart = bottomStart,
    )
}

/**
 * 几何计算圆角弧线在水平距离 [horizontalClearance] 处的垂直侵入高度：
 * y = r - sqrt(r^2 - (r - x)^2)
 * 用于保证任何角落文本或提示框外角都绝对不与四周圆角边框重合或被遮挡。
 */
private fun cornerVerticalClearance(cornerRadius: Dp, horizontalClearance: Dp): Dp {
    val r = cornerRadius.value
    val x = horizontalClearance.value
    if (r <= 0f || x >= r) return 0f.dp
    val dx = r - x
    val y = r - sqrt((r * r - dx * dx).coerceAtLeast(0f))
    return y.dp
}

/**
 * 智能适配竖屏硬件圆角：Android 12+ 读取真实屏幕四角圆角半径并按外边距同心扣减，
 * 低版本回退至平滑屏幕圆角，使四周 1dp 叶绿边框与屏幕融为一体。
 */
@Composable
private fun rememberAdaptiveScreenCorners(borderInset: Dp): AdaptiveScreenCorners {
    val view = LocalView.current
    val density = LocalDensity.current
    val fallback = 14.dp

    var corners by remember(borderInset) {
        mutableStateOf(
            AdaptiveScreenCorners(
                topStart = fallback,
                topEnd = fallback,
                bottomEnd = fallback,
                bottomStart = fallback,
            ),
        )
    }

    DisposableEffect(view, density, borderInset) {
        fun updateCornersFromInsets() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val insets = view.rootWindowInsets ?: return
                val tlPx = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0
                val trPx = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius ?: 0
                val brPx = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius ?: 0
                val blPx = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius ?: 0

                if (tlPx > 0 || trPx > 0 || brPx > 0 || blPx > 0) {
                    with(density) {
                        corners = AdaptiveScreenCorners(
                            topStart = (tlPx.toDp() - borderInset).coerceAtLeast(0.dp),
                            topEnd = (trPx.toDp() - borderInset).coerceAtLeast(0.dp),
                            bottomEnd = (brPx.toDp() - borderInset).coerceAtLeast(0.dp),
                            bottomStart = (blPx.toDp() - borderInset).coerceAtLeast(0.dp),
                        )
                    }
                } else {
                    corners = AdaptiveScreenCorners(0.dp, 0.dp, 0.dp, 0.dp)
                }
            }
        }

        updateCornersFromInsets()
        val listener = ViewTreeObserver.OnGlobalLayoutListener { updateCornersFromInsets() }
        view.viewTreeObserver.addOnGlobalLayoutListener(listener)
        onDispose {
            if (view.viewTreeObserver.isAlive) {
                view.viewTreeObserver.removeOnGlobalLayoutListener(listener)
            }
        }
    }

    return corners
}

@Composable
fun TerminalScreen() {
    var lines by remember { mutableStateOf(TerminalMockData.initialWelcomeLines()) }
    var commandText by remember { mutableStateOf("") }
    var nextLineId by remember { mutableLongStateOf(1000L) }
    var focusTrigger by remember { mutableIntStateOf(0) }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current

    val borderInset = 1.dp
    val borderWidth = 1.dp
    val corners = rememberAdaptiveScreenCorners(borderInset = borderInset)
    val windowShape = remember(corners) { corners.toShape() }

    // 提示框外边距与内部边距之和等于普通文本水平边距，保证 $ 与上方正文严格左对齐，且不与四周边框重合
    val promptOuterMargin = 4.dp
    val promptInnerPadding = 6.dp
    val textHorizontalMargin = promptOuterMargin + promptInnerPadding

    // 精确计算四角圆弧的垂直退让高度，保证四周线条在静止与滚动时均绝不与任何文字/提示框重合
    val edgeClearanceBuffer = 4.dp
    val topCornerSafePadding = max(
        cornerVerticalClearance(corners.topStart, promptOuterMargin).value,
        cornerVerticalClearance(corners.topEnd, promptOuterMargin).value,
    ).dp + edgeClearanceBuffer
    val bottomCornerSafePadding = max(
        cornerVerticalClearance(corners.bottomStart, promptOuterMargin).value,
        cornerVerticalClearance(corners.bottomEnd, promptOuterMargin).value,
    ).dp + edgeClearanceBuffer

    // 有新输出时自动滚动到当前活跃命令行
    LaunchedEffect(lines.size) {
        if (lines.size > TerminalMockData.initialWelcomeLines().size) {
            listState.animateScrollToItem(lines.size)
        }
    }

    // 不预留状态栏与底部小白条安全区，四周线条全屏铺满并与系统栏融为一体
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LeafGreenDarkColors.TerminalBackground)
            .imePadding()
            .padding(borderInset),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(windowShape)
                .background(LeafGreenDarkColors.TerminalBackground)
                .border(
                    width = borderWidth,
                    color = LeafGreenDarkColors.WindowBorder,
                    shape = windowShape,
                )
                .padding(borderWidth)
                // 遵循 Termux onSingleTapUp 逻辑：点击屏幕任何位置自动聚焦当前活跃行并呼出键盘
                .pointerInput(lines.size) {
                    detectTapGestures(
                        onTap = {
                            coroutineScope.launch {
                                listState.animateScrollToItem(lines.size)
                                focusTrigger++
                            }
                        },
                    )
                }
                // 在四周圆角内切矩形内承载内容视口，杜绝任何角落文本被圆角或线条遮挡
                .padding(
                    top = topCornerSafePadding,
                    bottom = bottomCornerSafePadding,
                ),
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
            ) {
                val contentWidthPx = with(density) {
                    (maxWidth - textHorizontalMargin * 2).toPx().coerceAtLeast(160f)
                }
                val contentHeightPx = with(density) {
                    maxHeight.toPx().coerceAtLeast(160f)
                }

                // 参考 Termux 源码机制计算默认 tput cols = 80 的字号与网格度量
                val metrics = remember(contentWidthPx, contentHeightPx) {
                    computeTermuxGridMetrics(
                        viewWidthPx = contentWidthPx,
                        viewHeightPx = contentHeightPx,
                        targetColumns = TermuxGridDefaults.DEFAULT_COLUMNS,
                    )
                }

                val fontSizeSp = with(density) { metrics.textSizePx.toSp() }
                val rowHeightDp = with(density) { metrics.fontLineSpacingPx.toDp() }
                val lineHeightSp = with(density) { metrics.fontLineSpacingPx.toFloat().toSp() }
                val cellWidthDp = with(density) { metrics.fontWidthPx.toDp() }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    items(
                        items = lines,
                        key = { it.id },
                    ) { line ->
                        TerminalOutputRow(
                            line = line,
                            fontSize = fontSizeSp,
                            lineHeight = lineHeightSp,
                            rowHeight = rowHeightDp,
                            horizontalPadding = textHorizontalMargin,
                        )
                    }

                    item(key = ACTIVE_PROMPT_KEY) {
                        TerminalActivePromptBox(
                            value = commandText,
                            onValueChange = { commandText = it },
                            onSubmit = {
                                val submitted = commandText
                                commandText = ""
                                val output = TerminalMockData.simulateCommand(
                                    rawCommand = submitted,
                                    startId = nextLineId,
                                    columns = metrics.columns,
                                    rows = metrics.rows,
                                )
                                if (output == null) {
                                    lines = TerminalMockData.initialWelcomeLines()
                                } else {
                                    nextLineId += output.size + 1
                                    lines = lines + output
                                }
                            },
                            focusTrigger = focusTrigger,
                            fontSize = fontSizeSp,
                            lineHeight = lineHeightSp,
                            cellWidth = cellWidthDp,
                            rowHeight = rowHeightDp,
                            outerHorizontalPadding = promptOuterMargin,
                            innerHorizontalPadding = promptInnerPadding,
                        )
                    }
                }
            }
        }
    }
}

@Preview(
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
)
@Composable
private fun TerminalScreenPreview() {
    TermuxXTheme {
        TerminalScreen()
    }
}
