package com.termux.x.ui

import android.os.Build
import android.view.RoundedCorner
import android.view.ViewTreeObserver
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.termux.x.ui.components.TerminalCommandInputRow
import com.termux.x.ui.components.TerminalSelectableRow
import com.termux.x.ui.model.TerminalMockData
import com.termux.x.ui.model.TermuxGridDefaults
import com.termux.x.ui.model.computeTermuxGridMetrics
import com.termux.x.ui.theme.LeafGreenDarkColors
import com.termux.x.ui.theme.TermuxXTheme
import kotlin.math.ceil

private const val INPUT_ROW_KEY = "terminal_command_input_row"

/**
 * 智能适配竖屏硬件圆角：Android 12+ 读取真实屏幕四角圆角半径并按外边距同心扣减，
 * 低版本回退至平滑屏幕圆角，使四周 1dp 叶绿边框与屏幕融为一体。
 */
@Composable
private fun rememberAdaptiveScreenShape(borderInset: Dp): RoundedCornerShape {
    val view = LocalView.current
    val density = LocalDensity.current
    val fallbackCorner = 14.dp

    var shape by remember(borderInset) {
        mutableStateOf(RoundedCornerShape(fallbackCorner))
    }

    DisposableEffect(view, density, borderInset) {
        fun updateShapeFromInsets() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val insets = view.rootWindowInsets ?: return
                val tlPx = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0
                val trPx = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius ?: 0
                val brPx = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius ?: 0
                val blPx = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius ?: 0

                if (tlPx > 0 || trPx > 0 || brPx > 0 || blPx > 0) {
                    with(density) {
                        shape = RoundedCornerShape(
                            topStart = (tlPx.toDp() - borderInset).coerceAtLeast(0.dp),
                            topEnd = (trPx.toDp() - borderInset).coerceAtLeast(0.dp),
                            bottomEnd = (brPx.toDp() - borderInset).coerceAtLeast(0.dp),
                            bottomStart = (blPx.toDp() - borderInset).coerceAtLeast(0.dp),
                        )
                    }
                } else {
                    shape = RoundedCornerShape(0.dp)
                }
            }
        }

        updateShapeFromInsets()
        val listener = ViewTreeObserver.OnGlobalLayoutListener { updateShapeFromInsets() }
        view.viewTreeObserver.addOnGlobalLayoutListener(listener)
        onDispose {
            if (view.viewTreeObserver.isAlive) {
                view.viewTreeObserver.removeOnGlobalLayoutListener(listener)
            }
        }
    }

    return shape
}

@Composable
fun TerminalScreen() {
    var lines by remember { mutableStateOf(TerminalMockData.initialWelcomeLines()) }
    var commandText by remember { mutableStateOf("") }
    var nextLineId by remember { mutableLongStateOf(1000L) }
    var selectedRowKey by remember { mutableStateOf<Any?>(null) }

    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current

    val borderInset = 1.dp
    val borderWidth = 1.dp
    val windowShape = rememberAdaptiveScreenShape(borderInset = borderInset)
    val horizontalMargin = TermuxGridDefaults.MARGIN_HORIZONTAL

    LaunchedEffect(lines.size) {
        if (lines.size > TerminalMockData.initialWelcomeLines().size) {
            listState.animateScrollToItem(lines.size)
        }
    }

    // 不预留状态栏与底部小白条安全区，全屏铺满并与系统栏融为一体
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
                .padding(borderWidth),
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
            ) {
                val contentWidthPx = with(density) {
                    (maxWidth - horizontalMargin * 2).toPx().coerceAtLeast(160f)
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

                // 估算输入框行高度，向下补齐空白网格行以铺满整个视口，确保点击屏幕任何位置均可命中当前行
                val estimatedInputHeightPx = with(density) {
                    (rowHeightDp + 22.dp).toPx()
                }
                val usedHeightPx = lines.size * metrics.fontLineSpacingPx + estimatedInputHeightPx
                val remainingHeightPx = (contentHeightPx - usedHeightPx).coerceAtLeast(0f)
                val fillerRowCount = ceil(remainingHeightPx / metrics.fontLineSpacingPx)
                    .toInt()
                    .coerceAtLeast(1)

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(
                        items = lines,
                        key = { it.id },
                    ) { line ->
                        val rowKey = "line_${line.id}"
                        TerminalSelectableRow(
                            line = line,
                            isSelected = selectedRowKey == rowKey,
                            fontSize = fontSizeSp,
                            lineHeight = lineHeightSp,
                            rowHeight = rowHeightDp,
                            horizontalPadding = horizontalMargin,
                            onSelect = {
                                focusManager.clearFocus()
                                selectedRowKey = rowKey
                            },
                        )
                    }

                    item(key = INPUT_ROW_KEY) {
                        TerminalCommandInputRow(
                            value = commandText,
                            isSelected = selectedRowKey == INPUT_ROW_KEY,
                            onSelect = { selectedRowKey = INPUT_ROW_KEY },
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
                                selectedRowKey = INPUT_ROW_KEY
                            },
                            fontSize = fontSizeSp,
                            lineHeight = lineHeightSp,
                            cellWidth = cellWidthDp,
                            rowHeight = rowHeightDp,
                            horizontalPadding = horizontalMargin,
                        )
                    }

                    items(
                        count = fillerRowCount,
                        key = { index -> "filler_$index" },
                    ) { index ->
                        val rowKey = "filler_$index"
                        TerminalSelectableRow(
                            line = null,
                            isSelected = selectedRowKey == rowKey,
                            fontSize = fontSizeSp,
                            lineHeight = lineHeightSp,
                            rowHeight = rowHeightDp,
                            horizontalPadding = horizontalMargin,
                            onSelect = {
                                focusManager.clearFocus()
                                selectedRowKey = rowKey
                            },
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
