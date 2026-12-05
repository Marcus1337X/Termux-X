package com.termux.x.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.x.ui.model.TerminalLine
import com.termux.x.ui.model.toColor
import com.termux.x.ui.theme.LeafGreenDarkColors
import kotlinx.coroutines.delay

/**
 * 顶部标题栏：深灰绿底色 + 圆角 >_ 终端图标 + Termux 标题 + 1dp 叶绿横幅分隔线。
 */
@Composable
fun TerminalTitleBar(
    title: String = "Termux",
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(LeafGreenDarkColors.TitleBarBackground),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TerminalPromptIcon(
                modifier = Modifier.size(width = 34.dp, height = 25.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title,
                color = LeafGreenDarkColors.TextPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = 18.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.4.sp,
                maxLines = 1,
            )
        }
        // 标题栏与终端内容横幅分隔线
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(LeafGreenDarkColors.BannerDivider),
        )
    }
}

/**
 * 精准矢量绘制的终端 `>_` 图标（无阴影、无渐变、无发光）。
 */
@Composable
fun TerminalPromptIcon(
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .background(color = LeafGreenDarkColors.TerminalBackground, shape = shape)
            .border(width = 1.dp, color = LeafGreenDarkColors.TerminalIcon, shape = shape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokeWidth = 1.7.dp.toPx()
            val color = LeafGreenDarkColors.TerminalIcon

            val chevronPath = Path().apply {
                moveTo(size.width * 0.24f, size.height * 0.30f)
                lineTo(size.width * 0.45f, size.height * 0.50f)
                lineTo(size.width * 0.24f, size.height * 0.70f)
            }
            drawPath(
                path = chevronPath,
                color = color,
                style = Stroke(
                    width = strokeWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )

            drawLine(
                color = color,
                start = Offset(size.width * 0.53f, size.height * 0.70f),
                end = Offset(size.width * 0.78f, size.height * 0.70f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * 终端普通输出行（不使用独立卡片）。
 */
@Composable
fun TerminalOutputLine(
    line: TerminalLine,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    modifier: Modifier = Modifier,
) {
    if (line.isSpacer) {
        val heightDp = (fontSize.value * 1.25f * line.spacerHeightRatio).dp
        Spacer(modifier = Modifier.height(heightDp))
        return
    }

    val annotated = remember(line.segments) {
        buildAnnotatedString {
            for (segment in line.segments) {
                withStyle(
                    style = androidx.compose.ui.text.SpanStyle(
                        color = segment.tone.toColor(),
                    ),
                ) {
                    append(segment.text)
                }
            }
        }
    }

    Text(
        text = annotated,
        modifier = modifier.fillMaxWidth(),
        fontFamily = FontFamily.Monospace,
        fontSize = fontSize,
        lineHeight = lineHeight,
        softWrap = true,
    )
}

/**
 * 圆角卡片样式的命令输入框。
 * 遵循 Leaf Green Dark 规范：#141614 背景、1dp #8CB53F 边框、#93C54E 块状光标。
 */
@Composable
fun TerminalCommandInputCard(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(10.dp)
    val focusRequester = remember { FocusRequester() }
    val interactionSource = remember { MutableInteractionSource() }
    var isFocused by remember { mutableStateOf(false) }
    var cursorVisible by remember { mutableStateOf(true) }

    // 聚焦且输入为空时执行经典终端阶跃闪烁；未聚焦时常亮保持视觉焦点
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
        lineHeight = (fontSize.value * 1.35f).sp,
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(color = LeafGreenDarkColors.InputBackground, shape = cardShape)
            .border(width = 1.dp, color = LeafGreenDarkColors.InputBorder, shape = cardShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
            ) {
                focusRequester.requestFocus()
            }
            .padding(horizontal = 9.dp, vertical = 10.dp),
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

            // 输入为空时绘制与设计稿一致的实心叶绿块状光标
            if (value.isEmpty() && cursorVisible) {
                Box(
                    modifier = Modifier
                        .width((fontSize.value * 0.62f).dp)
                        .height((fontSize.value * 1.32f).dp)
                        .background(LeafGreenDarkColors.InputCursor),
                )
            }
        }
    }
}
