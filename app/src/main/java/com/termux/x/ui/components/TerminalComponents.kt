package com.termux.x.ui.components

import android.view.WindowInsets as AndroidWindowInsets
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.termux.x.ui.model.TerminalLine
import com.termux.x.ui.theme.LeafGreenDarkColors
import kotlinx.coroutines.delay

/**
 * 终端普通输出行（不使用独立卡片，纯文本流呈现，复用预构建 AnnotatedString 与共享 TextStyle）。
 */
@Composable
fun TerminalOutputRow(
    line: TerminalLine,
    textStyle: TextStyle,
    rowHeight: Dp,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = rowHeight)
            .padding(horizontal = horizontalPadding),
        contentAlignment = Alignment.CenterStart,
    ) {
        val text = line.annotatedText
        if (text != null) {
            Text(
                text = text,
                modifier = Modifier.fillMaxWidth(),
                style = textStyle,
                softWrap = true,
            )
        }
    }
}

/**
 * 独立隔离的闪烁块状光标：仅触发极小区域 draw 重绘，避免引起父布局或列表重组。
 */
@Composable
private fun TerminalBlinkingCursor(
    shouldBlink: Boolean,
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    val visibleState = remember { mutableStateOf(true) }

    LaunchedEffect(shouldBlink) {
        visibleState.value = true
        if (shouldBlink) {
            while (true) {
                delay(550L)
                visibleState.value = !visibleState.value
            }
        }
    }

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .drawBehind {
                if (visibleState.value) {
                    drawRect(color = LeafGreenDarkColors.InputCursor)
                }
            },
    )
}

/**
 * 当前活跃命令行的显眼高亮提示框（复刻 1.jpg 与 Terminal-Style.png）。
 *
 * 遵循 Termux 逻辑：
 * - 首次冷启动在窗口真正获得焦点后主动拉起一次输入法并进入光标闪烁状态；
 * - 完成后不再重复自动拉起，配合 ImeHideGuard 确保收起键盘后截屏不会误弹输入法；
 * - 单指轻点屏幕任意位置重新聚焦本行并弹出输入法。
 */
@Composable
fun TerminalActivePromptBox(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    initialAutoFocusDoneRef: BooleanArray,
    focusTrigger: Int,
    onRequestShowImeWindowMode: () -> Unit,
    textStyle: TextStyle,
    cellWidth: Dp,
    rowHeight: Dp,
    outerHorizontalPadding: Dp,
    innerHorizontalPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val cardShape = remember { RoundedCornerShape(8.dp) }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val windowInfo = LocalWindowInfo.current
    val view = LocalView.current
    var isFocused by remember { mutableStateOf(false) }

    fun showImeNow() {
        onRequestShowImeWindowMode()
        runCatching { focusRequester.requestFocus() }
        keyboardController?.show()
        view.windowInsetsController?.show(AndroidWindowInsets.Type.ime())
    }

    // 等待冷启动窗口真正获得前台焦点后，仅执行一次自动聚焦与弹键盘（不会被自身状态变更取消）
    LaunchedEffect(windowInfo.isWindowFocused) {
        if (windowInfo.isWindowFocused && !initialAutoFocusDoneRef[0]) {
            initialAutoFocusDoneRef[0] = true
            onRequestShowImeWindowMode()
            runCatching { focusRequester.requestFocus() }
            withFrameNanos { }
            keyboardController?.show()
            view.windowInsetsController?.show(AndroidWindowInsets.Type.ime())
            delay(150L)
            val imeAlreadyVisible =
                view.rootWindowInsets?.isVisible(AndroidWindowInsets.Type.ime()) == true
            if (!isFocused || !imeAlreadyVisible) {
                showImeNow()
            }
        }
    }

    LaunchedEffect(focusTrigger) {
        if (focusTrigger > 0) {
            onRequestShowImeWindowMode()
            runCatching { focusRequester.requestFocus() }
            withFrameNanos { }
            keyboardController?.show()
            view.windowInsetsController?.show(AndroidWindowInsets.Type.ime())
        }
    }

    val promptStyle = remember(textStyle) {
        textStyle.copy(fontWeight = FontWeight.Medium)
    }
    val cursorBrush = remember(value.isEmpty()) {
        if (value.isEmpty()) {
            SolidColor(Color.Transparent)
        } else {
            SolidColor(LeafGreenDarkColors.InputCursor)
        }
    }
    val keyboardOptions = remember {
        KeyboardOptions(
            keyboardType = KeyboardType.Ascii,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Send,
        )
    }
    val keyboardActions = remember(onSubmit) {
        KeyboardActions(
            onSend = { onSubmit() },
            onDone = { onSubmit() },
        )
    }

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
            style = promptStyle,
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
                        val gained = !isFocused && state.isFocused
                        isFocused = state.isFocused
                        if (gained) {
                            onRequestShowImeWindowMode()
                            keyboardController?.show()
                            view.windowInsetsController?.show(AndroidWindowInsets.Type.ime())
                        }
                    },
                singleLine = true,
                textStyle = textStyle,
                cursorBrush = cursorBrush,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
            )

            if (value.isEmpty()) {
                TerminalBlinkingCursor(
                    shouldBlink = isFocused,
                    width = cellWidth.coerceAtLeast(4.5.dp),
                    height = rowHeight.coerceAtLeast(10.dp),
                )
            }
        }
    }
}
