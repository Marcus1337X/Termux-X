package com.termux.x.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
 * 终端行（包含文本行、空行与视口补齐空白行）。
 * 普通输出不使用独立卡片；点击任意位置自动选中该行并呈现高亮效果（无渐变、阴影、发光）。
 */
@Composable
fun TerminalSelectableRow(
    line: TerminalLine?,
    isSelected: Boolean,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    rowHeight: Dp,
    horizontalPadding: Dp,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val segments = line?.segments.orEmpty()

    val annotated = remember(segments) {
        if (segments.isEmpty()) {
            null
        } else {
            buildAnnotatedString {
                for (segment in segments) {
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
            .background(
                if (isSelected) {
                    LeafGreenDarkColors.RowSelectedBackground
                } else {
                    Color.Transparent
                },
            )
            .drawBehind {
                if (isSelected) {
                    val accent = LeafGreenDarkColors.PrimaryGreen
                    val indicatorWidth = 2.dp.toPx()
                    val strokePx = 1f
                    // 左侧叶绿标尺 + 上下 1px 选中边框线
                    drawRect(
                        color = accent,
                        topLeft = Offset.Zero,
                        size = Size(indicatorWidth, size.height),
                    )
                    drawLine(
                        color = accent,
                        start = Offset(0f, strokePx * 0.5f),
                        end = Offset(size.width, strokePx * 0.5f),
                        strokeWidth = strokePx,
                    )
                    drawLine(
                        color = accent,
                        start = Offset(0f, size.height - strokePx * 0.5f),
                        end = Offset(size.width, size.height - strokePx * 0.5f),
                        strokeWidth = strokePx,
                    )
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onSelect,
            )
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
 * 圆角卡片样式的命令输入框所在行。
 * 遵循 Leaf Green Dark 规范：#141614 背景、1dp #8CB53F 边框、#93C54E 块状光标。
 */
@Composable
fun TerminalCommandInputRow(
    value: String,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    cellWidth: Dp,
    rowHeight: Dp,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(6.dp)
    val focusRequester = remember { FocusRequester() }
    val interactionSource = remember { MutableInteractionSource() }
    var isFocused by remember { mutableStateOf(false) }
    var cursorVisible by remember { mutableStateOf(true) }

    LaunchedEffect(isFocused, value) {
        if (isFocused && value.isEmpty()) {
            cursorVisible = true
            while (true) {
                delay(580L)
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

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                if (isSelected) {
                    LeafGreenDarkColors.RowSelectedBackground
                } else {
                    Color.Transparent
                },
            )
            .drawBehind {
                if (isSelected) {
                    val accent = LeafGreenDarkColors.PrimaryGreen
                    val indicatorWidth = 2.dp.toPx()
                    val strokePx = 1f
                    drawRect(
                        color = accent,
                        topLeft = Offset.Zero,
                        size = Size(indicatorWidth, size.height),
                    )
                    drawLine(
                        color = accent,
                        start = Offset(0f, strokePx * 0.5f),
                        end = Offset(size.width, strokePx * 0.5f),
                        strokeWidth = strokePx,
                    )
                    drawLine(
                        color = accent,
                        start = Offset(0f, size.height - strokePx * 0.5f),
                        end = Offset(size.width, size.height - strokePx * 0.5f),
                        strokeWidth = strokePx,
                    )
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
            ) {
                onSelect()
                focusRequester.requestFocus()
            }
            .padding(horizontal = horizontalPadding, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(color = LeafGreenDarkColors.InputBackground, shape = cardShape)
                .border(width = 1.dp, color = LeafGreenDarkColors.InputBorder, shape = cardShape)
                .padding(horizontal = 8.dp, vertical = 6.dp),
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
                        .onFocusChanged { state ->
                            isFocused = state.isFocused
                            if (state.isFocused) {
                                onSelect()
                            }
                        },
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

                if (value.isEmpty() && cursorVisible) {
                    Box(
                        modifier = Modifier
                            .width(cellWidth.coerceAtLeast(4.dp))
                            .height(rowHeight.coerceAtLeast(10.dp))
                            .background(LeafGreenDarkColors.InputCursor),
                    )
                }
            }
        }
    }
}
