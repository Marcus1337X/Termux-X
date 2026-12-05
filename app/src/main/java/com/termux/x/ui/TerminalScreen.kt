package com.termux.x.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.termux.x.ui.components.BottomNavTab
import com.termux.x.ui.components.KeyboardSettingsDialog
import com.termux.x.ui.components.TerminalActivePromptBox
import com.termux.x.ui.components.TerminalBottomNavBar
import com.termux.x.ui.components.TerminalOutputRow
import com.termux.x.ui.components.ToolsMockPlaceholder
import com.termux.x.ui.components.VirtualKeyboardBar
import com.termux.x.ui.model.TerminalMockData
import com.termux.x.ui.model.TermuxGridDefaults
import com.termux.x.ui.model.VirtualKeyboardConfig
import com.termux.x.ui.model.computeTermuxGridMetrics
import com.termux.x.ui.theme.LeafGreenDarkColors
import com.termux.x.ui.theme.TermuxXTheme
import kotlinx.coroutines.launch

private const val ACTIVE_PROMPT_KEY = "terminal_active_prompt"

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * 严格单指轻点手势检测：
 * 一旦检测到多指触控（如三指下滑截屏）、滑动超过 touchSlop 或事件被系统取消，立即中止，
 * 杜绝手势截屏误触发弹出输入法。
 */
private suspend fun PointerInputScope.detectSingleFingerTap(onTap: () -> Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val slop = viewConfiguration.touchSlop
        var validSingleTap = true

        while (true) {
            val event = awaitPointerEvent()
            if (event.changes.size > 1) {
                validSingleTap = false
                break
            }
            val change = event.changes.firstOrNull { it.id == down.id }
            if (change == null) {
                validSingleTap = false
                break
            }
            if ((change.position - down.position).getDistance() > slop) {
                validSingleTap = false
                break
            }
            if (!change.pressed) {
                if (validSingleTap && change.changedToUp()) {
                    onTap()
                }
                break
            }
        }
    }
}

/**
 * 独立隔离的底部区域（虚拟键盘 + 底部导航 + IME 隐藏守卫）：
 * - 仅此处读取 WindowInsets.isImeVisible，确保键盘切换不重组上方终端列表；
 * - 输入法弹出时：隐藏底部导航，仅显示虚拟键盘紧贴输入法顶边；
 * - 输入法收起时：显示底部导航，且虚拟键盘始终叠加在底部导航正上方；
 * - 监测到输入法从显示变为隐藏时自动清焦点并锁定 ALWAYS_HIDDEN，防止截屏误弹输入法。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TerminalBottomDock(
    selectedTab: BottomNavTab,
    keyboardConfig: VirtualKeyboardConfig,
    activeModifiers: Set<String>,
    sessionNumber: Int,
    navBarBottomInset: Dp,
    bottomExtraMargin: Dp,
    onKeyPress: (String) -> Unit,
    onSessionClick: () -> Unit,
    onSelectTab: (BottomNavTab) -> Unit,
    onKeyboardSettingsClick: () -> Unit,
    onImeHidden: () -> Unit,
) {
    val isImeVisible = WindowInsets.isImeVisible
    val wasVisibleRef = remember { booleanArrayOf(false) }
    val latestOnImeHidden by rememberUpdatedState(onImeHidden)

    LaunchedEffect(isImeVisible) {
        if (isImeVisible) {
            wasVisibleRef[0] = true
        } else if (wasVisibleRef[0]) {
            wasVisibleRef[0] = false
            latestOnImeHidden()
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        // 终端页始终显示虚拟键盘：输入法弹出时紧贴输入法，收起时叠加在底部导航之上
        if (selectedTab == BottomNavTab.Terminal) {
            VirtualKeyboardBar(
                config = keyboardConfig,
                activeModifiers = activeModifiers,
                onKeyPress = onKeyPress,
                modifier = Modifier.padding(
                    top = 4.dp,
                    bottom = if (isImeVisible) 4.dp else 0.dp,
                ),
            )
        }

        // 输入法弹出时隐藏底部导航，收起时恢复显示
        if (!isImeVisible) {
            if (selectedTab == BottomNavTab.Terminal) {
                Spacer(modifier = Modifier.height(6.dp))
            }
            TerminalBottomNavBar(
                sessionNumber = sessionNumber,
                sessionLabel = "会话",
                selectedTab = selectedTab,
                onSessionClick = onSessionClick,
                onSelectTab = onSelectTab,
                onKeyboardSettingsClick = onKeyboardSettingsClick,
                bottomOffsetFromScreen = navBarBottomInset + bottomExtraMargin,
                modifier = Modifier.padding(
                    top = if (selectedTab == BottomNavTab.Terminal) 0.dp else 4.dp,
                    bottom = bottomExtraMargin,
                ),
            )
        }
    }
}

@Composable
fun TerminalScreen() {
    var lines by remember { mutableStateOf(TerminalMockData.initialWelcomeLines()) }
    var commandText by remember { mutableStateOf("") }
    var nextLineId by remember { mutableLongStateOf(1000L) }
    var focusTrigger by remember { mutableIntStateOf(0) }
    var sessionNumber by remember { mutableIntStateOf(1) }
    var selectedTab by remember { mutableStateOf(BottomNavTab.Terminal) }
    var keyboardConfig by remember { mutableStateOf(VirtualKeyboardConfig()) }
    var activeModifiers by remember { mutableStateOf(emptySet<String>()) }
    var showKeyboardSettings by remember { mutableStateOf(false) }
    val initialAutoFocusDoneRef = remember { booleanArrayOf(false) }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val activity = remember(context) { context.findActivity() }

    val setImeLockedHidden = remember(activity) {
        {
            activity?.window?.setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
            )
            Unit
        }
    }
    val setImeAllowShow = remember(activity) {
        {
            activity?.window?.setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED or
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
            )
            Unit
        }
    }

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

    val submitCurrentCommand = {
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
    }

    val handleVirtualKeyPress: (String) -> Unit = { key ->
        when {
            key in VirtualKeyboardConfig.MODIFIER_KEYS -> {
                activeModifiers = if (key in activeModifiers) {
                    activeModifiers - key
                } else {
                    activeModifiers + key
                }
            }
            key == "ENTER" -> submitCurrentCommand()
            key == "SPACE" -> commandText += " "
            key == "BKSP" -> if (commandText.isNotEmpty()) {
                commandText = commandText.dropLast(1)
            }
            key == "TAB" -> commandText += "  "
            key.length == 1 && key !in setOf("←", "↓", "↑", "→") -> {
                commandText += key
            }
            else -> Unit
        }
    }

    val latestLineCount by rememberUpdatedState(lines.size)

    LaunchedEffect(lines.size) {
        if (lines.size > TerminalMockData.initialWelcomeLines().size) {
            listState.animateScrollToItem(lines.size)
        }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomExtraMargin = 6.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LeafGreenDarkColors.TerminalBackground)
            // 收起键盘时预留底部小白条安全区；弹出键盘时紧贴输入法边缘，无多余缝隙
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onSizeChanged { size ->
                    if (size.width > 0 && size.width != viewportWidthPx) {
                        viewportWidthPx = size.width
                    }
                    if (size.height > 0) {
                        viewportHeightRef[0] = size.height
                    }
                }
                .then(
                    if (selectedTab == BottomNavTab.Terminal) {
                        Modifier.pointerInput(Unit) {
                            detectSingleFingerTap {
                                setImeAllowShow()
                                coroutineScope.launch {
                                    listState.animateScrollToItem(latestLineCount)
                                    focusTrigger++
                                }
                            }
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            if (selectedTab == BottomNavTab.Terminal) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = statusBarTop + 4.dp,
                        bottom = 8.dp,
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
                            onSubmit = submitCurrentCommand,
                            initialAutoFocusDoneRef = initialAutoFocusDoneRef,
                            focusTrigger = focusTrigger,
                            onRequestShowImeWindowMode = setImeAllowShow,
                            textStyle = sharedTextStyle,
                            cellWidth = cellWidthDp,
                            rowHeight = rowHeightDp,
                            outerHorizontalPadding = promptOuterMargin,
                            innerHorizontalPadding = promptInnerPadding,
                        )
                    }
                }
            } else {
                ToolsMockPlaceholder(
                    textStyle = sharedTextStyle,
                    topPadding = statusBarTop + 8.dp,
                    horizontalPadding = textHorizontalMargin,
                )
            }
        }

        // 底部 Dock：弹出输入法隐藏导航仅显示虚拟键盘；收起时虚拟键盘叠加在导航之上
        TerminalBottomDock(
            selectedTab = selectedTab,
            keyboardConfig = keyboardConfig,
            activeModifiers = activeModifiers,
            sessionNumber = sessionNumber,
            navBarBottomInset = navBarBottom,
            bottomExtraMargin = bottomExtraMargin,
            onKeyPress = handleVirtualKeyPress,
            onSessionClick = {
                sessionNumber = if (sessionNumber >= 3) 1 else sessionNumber + 1
            },
            onSelectTab = { tab ->
                selectedTab = tab
                if (tab == BottomNavTab.Tools) {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                    setImeLockedHidden()
                }
            },
            onKeyboardSettingsClick = {
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
                setImeLockedHidden()
                showKeyboardSettings = true
            },
            onImeHidden = {
                focusManager.clearFocus(force = true)
                setImeLockedHidden()
            },
        )
    }

    if (showKeyboardSettings) {
        KeyboardSettingsDialog(
            currentConfig = keyboardConfig,
            onDismiss = { showKeyboardSettings = false },
            onSave = { updatedConfig ->
                keyboardConfig = updatedConfig
                showKeyboardSettings = false
            },
        )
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
