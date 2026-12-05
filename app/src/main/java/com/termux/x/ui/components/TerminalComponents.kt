package com.termux.x.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.termux.x.ui.model.TerminalLine
import com.termux.x.ui.model.toColor
import com.termux.x.ui.theme.LeafGreenDarkColors
import kotlinx.coroutines.delay

/**
 * 终端普通输出行（不使用独立卡片，纯文本流呈现）。
 */
@Composable
fun TerminalOutputRow(
    line: TerminalLine,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    rowHeight: Dp,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val annotated = remember(line.segments) {
        if (line.segments.isEmpty()) {
            null
        } else {
            buildAnnotatedString {
                for (segment in line.segments) {
                    withStyle(style = SpanStyle(color = segment.tone.toColor())) {
                        append(segment.text)
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = rowHeight)
            .padding(horizontal = horizontalPadding),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (annotated != null) {
            Text(
                text = annotated,
                modifier = Modifier.fillMaxWidth(),
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                softWrap = true,
            )
        }
    }
}

/**
 * 当前活跃命令行的显眼高亮提示框（复刻 1.jpg 与 Terminal-Style.png）。
 *
 * 遵循 Termux 逻辑：全屏仅此唯一当前活跃输入行，原版仅闪烁光标，此处叠加圆角叶绿显眼提示框。
 * 点击屏幕任何位置均自动聚焦选中本行并激活闪烁光标与软键盘。
 */
@Composable
fun TerminalActivePromptBox(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    focusTrigger: Int,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    cellWidth: Dp,
    rowHeight: Dp,
    outerHorizontalPadding: Dp,
    innerHorizontalPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(8.dp)
    val focusRequester = remember { FocusRequester() }
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    var isFocused by remember { mutableStateOf(false) }
    var cursorVisible by remember { mutableStateOf(true) }

    LaunchedEffect(focusTrigger) {
        if (focusTrigger > 0) {
            runCatching { focusRequester.requestFocus() }
            keyboardController?.show()
        }
    }

    // 聚焦且输入为空时执行 Termux 风格阶跃闪烁；未聚焦时常亮呈现完整提示框外观
    LaunchedEffect(isFocused, value) {
        if (isFocused && value.isEmpty()) {
            cursorVisible = true
            while (true) {
                delay(550L)
                cursorVisible = !cursorVisible
            }
        } else {
            cursorVisible = true
        }
    }

    val textStyle = TextStyle(
        color = LeafGreenDarkColors.TextPrimary,
        fontFamily = FontFamily.Monospace,
        fontSize = fontSize,
        lineHeight = lineHeight,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = outerHorizontalPadding)
            .background(color = LeafGreenDarkColors.InputBackground, shape = cardShape)
            .border(
                width = 1.dp,
                color = LeafGreenDarkColors.InputBorder,
                shape = cardShape,
            )
            .padding(horizontal = innerHorizontalPadding, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$ ",
            style = textStyle.copy(fontWeight = FontWeight.Medium),
        )

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { state -> isFocused = state.isFocused },
                singleLine = true,
                textStyle = textStyle,
                cursorBrush = if (value.isEmpty()) {
                    SolidColor(Color.Transparent)
                } else {
                    SolidColor(LeafGreenDarkColors.InputCursor)
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Ascii,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Send,
                ),
                keyboardActions = KeyboardActions(
                    onSend = { onSubmit() },
                    onDone = { onSubmit() },
                ),
            )

            // 1.jpg 同款实心叶绿块状终端光标
            if (value.isEmpty() && cursorVisible) {
                Box(
                    modifier = Modifier
                        .width(cellWidth.coerceAtLeast(4.5.dp))
                        .height(rowHeight.coerceAtLeast(10.dp))
                        .background(LeafGreenDarkColors.InputCursor),
                )
            }
        }
    }
}
