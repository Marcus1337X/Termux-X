package com.termux.x.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.x.ui.components.TerminalCommandInputCard
import com.termux.x.ui.components.TerminalOutputLine
import com.termux.x.ui.components.TerminalTitleBar
import com.termux.x.ui.model.TerminalMockData
import com.termux.x.ui.theme.LeafGreenDarkColors
import com.termux.x.ui.theme.TermuxXTheme

@Composable
fun TerminalScreen() {
    var lines by remember { mutableStateOf(TerminalMockData.initialWelcomeLines()) }
    var commandText by remember { mutableStateOf("") }
    var nextLineId by remember { mutableLongStateOf(1000L) }
    val listState = rememberLazyListState()

    val windowShape = RoundedCornerShape(14.dp)

    // 仅在产生新模拟输出后滚动到底部保持输入框可见
    LaunchedEffect(lines.size) {
        if (lines.size > TerminalMockData.initialWelcomeLines().size) {
            listState.animateScrollToItem(lines.size)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LeafGreenDarkColors.TerminalBackground)
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(windowShape)
                .background(LeafGreenDarkColors.TerminalBackground)
                .border(
                    width = 1.dp,
                    color = LeafGreenDarkColors.WindowBorder,
                    shape = windowShape,
                ),
        ) {
            TerminalTitleBar(title = "Termux")

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(LeafGreenDarkColors.TerminalBackground),
            ) {
                // 按竖屏可用宽度自适配等宽字号，确保 42 字符标准欢迎行单行对齐不折行
                val textHorizontalPadding = 16.dp
                val availableTextWidthDp = (maxWidth - textHorizontalPadding * 2).value
                val dynamicFontSizeSp = (availableTextWidthDp / (43.2f * 0.605f))
                    .coerceIn(11.5f, 15.0f)
                val terminalFontSize = dynamicFontSizeSp.sp
                val terminalLineHeight = (dynamicFontSizeSp * 1.42f).sp

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 14.dp, bottom = 20.dp),
                ) {
                    items(
                        items = lines,
                        key = { it.id },
                    ) { line ->
                        TerminalOutputLine(
                            line = line,
                            fontSize = terminalFontSize,
                            lineHeight = terminalLineHeight,
                            modifier = Modifier.padding(horizontal = textHorizontalPadding),
                        )
                    }

                    item(key = "command_input_card") {
                        Spacer(modifier = Modifier.height(16.dp))
                        TerminalCommandInputCard(
                            value = commandText,
                            onValueChange = { commandText = it },
                            onSubmit = {
                                val submitted = commandText
                                commandText = ""
                                val output = TerminalMockData.simulateCommand(submitted, nextLineId)
                                if (output == null) {
                                    lines = TerminalMockData.initialWelcomeLines()
                                } else {
                                    nextLineId += output.size + 1
                                    lines = lines + output
                                }
                            },
                            fontSize = terminalFontSize,
                            modifier = Modifier.padding(horizontal = 7.dp),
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
