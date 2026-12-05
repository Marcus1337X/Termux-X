package com.termux.x.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.termux.x.ui.components.TerminalActivePromptBox
import com.termux.x.ui.components.TerminalOutputRow
import com.termux.x.ui.model.TerminalMockData
import com.termux.x.ui.model.TermuxGridDefaults
import com.termux.x.ui.model.computeTermuxGridMetrics
import com.termux.x.ui.theme.LeafGreenDarkColors
import com.termux.x.ui.theme.TermuxXTheme
import kotlinx.coroutines.launch

private const val ACTIVE_PROMPT_KEY = "terminal_active_prompt"

@Composable
fun TerminalScreen() {
    var lines by remember { mutableStateOf(TerminalMockData.initialWelcomeLines()) }
    var commandText by remember { mutableStateOf("") }
    var nextLineId by remember { mutableLongStateOf(1000L) }
    var focusTrigger by remember { mutableIntStateOf(0) }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current

    // 提示框外边距与内边距之和等于普通正文水平边距，保持 $ 与正文严格左对齐
    val promptOuterMargin = 4.dp
    val promptInnerPadding = 6.dp
    val textHorizontalMargin = promptOuterMargin + promptInnerPadding

    val initialWidthPx = with(density) { configuration.screenWidthDp.dp.toPx().toInt() }
    var viewportWidthPx by remember(initialWidthPx) { mutableIntStateOf(initialWidthPx) }
    val viewportHeightRef = remember { intArrayOf(1) }

    val contentWidthPx = with(density) {
        (viewportWidthPx - (textHorizontalMargin * 2).toPx()).coerceAtLeast(160f)
    }

    // 参考 Termux 源码机制计算默认 tput cols = 80 的字号与网格度量（竖屏全程仅计算一次）
    val metrics = remember(contentWidthPx) {
        computeTermuxGridMetrics(
            viewWidthPx = contentWidthPx,
            targetColumns = TermuxGridDefaults.DEFAULT_COLUMNS,
        )
    }

    val fontSizeSp = remember(metrics, density) { with(density) { metrics.textSizePx.toSp() } }
    val rowHeightDp = remember(metrics, density) { with(density) { metrics.fontLineSpacingPx.toDp() } }
    val lineHeightSp = remember(metrics, density) {
        with(density) { metrics.fontLineSpacingPx.toFloat().toSp() }
    }
    val cellWidthDp = remember(metrics, density) { with(density) { metrics.fontWidthPx.toDp() } }
    val sharedTextStyle = remember(fontSizeSp, lineHeightSp) {
        TextStyle(
            color = LeafGreenDarkColors.TextPrimary,
            fontFamily = FontFamily.Monospace,
            fontSize = fontSizeSp,
            lineHeight = lineHeightSp,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
    }

    val latestLineCount by rememberUpdatedState(lines.size)

    LaunchedEffect(lines.size) {
        if (lines.size > TerminalMockData.initialWelcomeLines().size) {
            listState.animateScrollToItem(lines.size)
        }
    }

    // 仅作为列表内容留白避开状态栏与导航条，全屏背景融为一体且无任何边框绘制开销
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LeafGreenDarkColors.TerminalBackground)
            .imePadding()
            .onSizeChanged { size ->
                if (size.width > 0 && size.width != viewportWidthPx) {
                    viewportWidthPx = size.width
                }
                if (size.height > 0) {
                    viewportHeightRef[0] = size.height
                }
            }
            // 遵循 Termux onSingleTapUp 逻辑：点击屏幕任何位置自动聚焦当前活跃行并呼出键盘
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        coroutineScope.launch {
                            listState.animateScrollToItem(latestLineCount)
                            focusTrigger++
                        }
                    },
                )
            },
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = statusBarTop + 4.dp,
                bottom = navBarBottom + 8.dp,
            ),
        ) {
            items(
                items = lines,
                key = { it.id },
                contentType = { "terminal_output" },
            ) { line ->
                TerminalOutputRow(
                    line = line,
                    textStyle = sharedTextStyle,
                    rowHeight = rowHeightDp,
                    horizontalPadding = textHorizontalMargin,
                )
            }

            item(
                key = ACTIVE_PROMPT_KEY,
                contentType = "terminal_prompt",
            ) {
                TerminalActivePromptBox(
                    value = commandText,
                    onValueChange = { commandText = it },
                    onSubmit = {
                        val submitted = commandText
                        commandText = ""
                        val currentRows = metrics.computeRows(viewportHeightRef[0].toFloat())
                        val output = TerminalMockData.simulateCommand(
                            rawCommand = submitted,
                            startId = nextLineId,
                            columns = metrics.columns,
                            rows = currentRows,
                        )
                        if (output == null) {
                            lines = TerminalMockData.initialWelcomeLines()
                        } else {
                            nextLineId += output.size + 1
                            lines = lines + output
                        }
                    },
                    focusTrigger = focusTrigger,
                    textStyle = sharedTextStyle,
                    cellWidth = cellWidthDp,
                    rowHeight = rowHeightDp,
                    outerHorizontalPadding = promptOuterMargin,
                    innerHorizontalPadding = promptInnerPadding,
                )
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
