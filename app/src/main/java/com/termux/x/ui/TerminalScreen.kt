package com.termux.x.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.termux.x.ui.components.BottomNavTab
import com.termux.x.ui.components.CreateFileEntryModal
import com.termux.x.ui.components.FileActionToastPill
import com.termux.x.ui.components.FileCompressDialog
import com.termux.x.ui.components.FileDeleteConfirmDialog
import com.termux.x.ui.components.FilePathDialog
import com.termux.x.ui.components.FilePropertiesSheet
import com.termux.x.ui.components.FileRenameDialog
import com.termux.x.ui.components.FileToolScreen
import com.termux.x.ui.components.KeyboardSettingsOverlay
import com.termux.x.ui.components.SessionManagerOverlay
import com.termux.x.ui.components.TargetDirectoryPickerSheet
import com.termux.x.ui.components.TerminalActivePromptBox
import com.termux.x.ui.components.TerminalBottomNavBar
import com.termux.x.ui.components.TerminalOutputRow
import com.termux.x.ui.components.VirtualKeyboardBar
import com.termux.x.ui.model.DirectoryPickerPurpose
import com.termux.x.ui.model.FileEntryType
import com.termux.x.ui.model.FileNode
import com.termux.x.ui.model.FileOperation
import com.termux.x.ui.model.FileToolMockData
import com.termux.x.ui.model.FileToolSection
import com.termux.x.ui.model.TerminalLine
import com.termux.x.ui.model.TerminalMockData
import com.termux.x.ui.model.TerminalSessionState
import com.termux.x.ui.model.TermuxGridDefaults
import com.termux.x.ui.model.VirtualKeyboardConfig
import com.termux.x.ui.model.VirtualKeyboardPrefs
import com.termux.x.ui.model.computeTermuxGridMetrics
import com.termux.x.ui.model.formatFileSize
import com.termux.x.ui.theme.LeafGreenDarkColors
import com.termux.x.ui.theme.TermuxXTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max

private const val ACTIVE_PROMPT_KEY = "terminal_active_prompt"

// 底部导航区域保留高度：导航条 44dp + 底部呼吸留白 6dp + 导航与虚拟键盘间距 6dp = 56dp
private val NAV_AREA_HEIGHT = 56.dp
private val NAV_BOTTOM_EXTRA_MARGIN = 6.dp
private val IME_KEYBOARD_BOTTOM_GAP = 4.dp

private data class FileRenameTarget(
    val parentHomeSegments: List<String>,
    val node: FileNode,
)

private data class FileDeleteTarget(
    val parentHomeSegments: List<String>,
    val nodes: List<FileNode>,
)

private data class FileTransferTarget(
    val purpose: DirectoryPickerPurpose,
    val sourceParentSegments: List<String>,
    val sourceNodes: List<FileNode>,
)

private data class FileCompressFlowState(
    val sourceParentSegments: List<String>,
    val sourceNodes: List<FileNode>,
    val draftBaseName: String,
    val pickingTargetDir: Boolean = false,
    val isExecuting: Boolean = false,
)

private data class FileToastState(
    val message: String,
    val isError: Boolean = false,
    val version: Int = 0,
)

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
 * 独立隔离的输入法隐藏守卫：
 * 监测到输入法从显示变为隐藏（下降沿）时自动清除输入框焦点并锁定 ALWAYS_HIDDEN，
 * 防止截屏浮窗导致窗口焦点抖动时系统误拉起输入法。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImeHideGuard(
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
}

@Composable
fun TerminalScreen() {
    val context = LocalContext.current

    // 多会话模拟状态：每个会话独立维护终端输出流、输入文本与名称
    var sessions by remember {
        mutableStateOf(listOf(TerminalSessionState(id = 1L)))
    }
    var activeSessionId by remember { mutableLongStateOf(1L) }
    var nextSessionId by remember { mutableLongStateOf(2L) }

    val activeSessionIndex = remember(sessions, activeSessionId) {
        sessions.indexOfFirst { it.id == activeSessionId }.coerceAtLeast(0)
    }
    val activeSession = sessions[activeSessionIndex]

    fun updateActiveSession(transform: (TerminalSessionState) -> TerminalSessionState) {
        sessions = sessions.map { session ->
            if (session.id == activeSession.id) transform(session) else session
        }
    }

    var focusTrigger by remember { mutableIntStateOf(0) }
    var selectedTab by remember { mutableStateOf(BottomNavTab.Terminal) }
    var fileToolSection by remember { mutableStateOf(FileToolSection.Directory) }
    var homeTree by remember { mutableStateOf(FileToolMockData.initialHomeTree()) }
    var directoryPath by remember { mutableStateOf<List<String>>(emptyList()) }
    var projectPath by remember { mutableStateOf<List<String>>(emptyList()) }
    var fileSelectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var createFileModalProjectOnly by remember { mutableStateOf<Boolean?>(null) }
    var nextFileNodeId by remember { mutableLongStateOf(100L) }

    // 文件八项操作顶层弹窗状态
    var filePathDialogTarget by remember { mutableStateOf<String?>(null) }
    var filePropertiesTarget by remember { mutableStateOf<Pair<FileNode, String>?>(null) }
    var fileRenameTarget by remember { mutableStateOf<FileRenameTarget?>(null) }
    var fileDeleteTarget by remember { mutableStateOf<FileDeleteTarget?>(null) }
    var fileTransferTarget by remember { mutableStateOf<FileTransferTarget?>(null) }
    var fileCompressState by remember { mutableStateOf<FileCompressFlowState?>(null) }
    var fileToast by remember { mutableStateOf<FileToastState?>(null) }

    var keyboardConfig by remember(context) {
        mutableStateOf(VirtualKeyboardPrefs.load(context))
    }
    var activeModifiers by remember { mutableStateOf(emptySet<String>()) }
    var showKeyboardSettings by remember { mutableStateOf(false) }
    var showSessionManager by remember { mutableStateOf(false) }
    val initialAutoFocusDoneRef = remember { booleanArrayOf(false) }

    fun showFileToast(message: String, isError: Boolean = false) {
        fileToast = FileToastState(
            message = message,
            isError = isError,
            version = (fileToast?.version ?: 0) + 1,
        )
    }

    LaunchedEffect(fileToast?.version) {
        val currentVersion = fileToast?.version ?: return@LaunchedEffect
        delay(1600L)
        if (fileToast?.version == currentVersion) {
            fileToast = null
        }
    }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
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

    ImeHideGuard(
        onImeHidden = {
            focusManager.clearFocus(force = true)
            setImeLockedHidden()
        },
    )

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
        val submitted = activeSession.commandText
        if (activeModifiers.isNotEmpty()) {
            activeModifiers = emptySet()
        }
        val currentRows = metrics.computeRows(viewportHeightRef[0].toFloat())
        val output = TerminalMockData.simulateCommand(
            rawCommand = submitted,
            startId = activeSession.nextLineId,
            columns = metrics.columns,
            rows = currentRows,
            workingDir = activeSession.workingDir,
        )
        updateActiveSession { session ->
            if (output == null) {
                session.copy(
                    lines = TerminalMockData.initialWelcomeLines(),
                    commandText = "",
                )
            } else {
                session.copy(
                    lines = session.lines + output,
                    commandText = "",
                    nextLineId = session.nextLineId + output.size + 1,
                )
            }
        }
    }

    // 与手机系统输入法组合输入完成操作后自动释放修饰键选中态
    val handleCommandTextChange: (String) -> Unit = { updated ->
        val prevText = activeSession.commandText
        if (activeModifiers.isNotEmpty() && updated != prevText) {
            val added = if (updated.length > prevText.length && updated.startsWith(prevText)) {
                updated.removePrefix(prevText)
            } else {
                ""
            }
            val mods = activeModifiers
            activeModifiers = emptySet()

            if ("CTRL" in mods && added.length == 1 && added[0].isLetter()) {
                val ctrlChar = added[0].uppercaseChar()
                if (ctrlChar == 'L') {
                    updateActiveSession {
                        it.copy(
                            lines = TerminalMockData.initialWelcomeLines(),
                            commandText = "",
                        )
                    }
                } else {
                    updateActiveSession { session ->
                        val comboLine = TerminalLine(
                            id = session.nextLineId,
                            annotatedText = buildAnnotatedString {
                                append("$ ${session.commandText}^$ctrlChar")
                            },
                        )
                        session.copy(
                            lines = session.lines + comboLine,
                            commandText = "",
                            nextLineId = session.nextLineId + 1,
                        )
                    }
                }
            } else if ("SHIFT" in mods && added.isNotEmpty()) {
                updateActiveSession { it.copy(commandText = it.commandText + added.uppercase()) }
            } else {
                updateActiveSession { it.copy(commandText = updated) }
            }
        } else {
            updateActiveSession { it.copy(commandText = updated) }
        }
    }

    val handleVirtualKeyPress: (String) -> Unit = { key ->
        if (key in VirtualKeyboardConfig.MODIFIER_KEYS) {
            // Termux 修饰键逻辑：按下保持选中（不随键盘收起/弹出清除），再次点击取消选中
            activeModifiers = if (key in activeModifiers) {
                activeModifiers - key
            } else {
                activeModifiers + key
            }
        } else {
            // 与其他非修饰虚拟键组合完成操作后，消费并恢复修饰键为未选中态
            if (activeModifiers.isNotEmpty()) {
                activeModifiers = emptySet()
            }
            when {
                key == "ENTER" -> submitCurrentCommand()
                key == "SPACE" -> updateActiveSession { it.copy(commandText = it.commandText + " ") }
                key == "BKSP" -> updateActiveSession {
                    if (it.commandText.isNotEmpty()) it.copy(commandText = it.commandText.dropLast(1)) else it
                }
                key == "TAB" -> updateActiveSession { it.copy(commandText = it.commandText + "  ") }
                key.length == 1 && key !in setOf("←", "↓", "↑", "→") -> {
                    updateActiveSession { it.copy(commandText = it.commandText + key) }
                }
                else -> Unit
            }
        }
    }

    val latestLineCount by rememberUpdatedState(activeSession.lines.size)

    LaunchedEffect(activeSession.id, activeSession.lines.size) {
        if (activeSession.lines.size > TerminalMockData.initialWelcomeLines().size) {
            listState.animateScrollToItem(activeSession.lines.size)
        }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val imeInsets = WindowInsets.ime
    val navInsets = WindowInsets.navigationBars

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LeafGreenDarkColors.TerminalBackground),
    ) {
        // 底层：固定于底部小白条安全区之上的底部导航栏。
        // 在 Draw 阶段直接读取实时 imeBottomPx：输入法滑出到导航栏高度瞬间立即无延迟显现。
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer {
                    val imeBottomPx = imeInsets.getBottom(this)
                    val navBottomPx = navInsets.getBottom(this)
                    val hideThresholdPx = navBottomPx + NAV_AREA_HEIGHT.toPx()
                    alpha = if (imeBottomPx > hideThresholdPx) 0f else 1f
                }
                .navigationBarsPadding()
                .padding(bottom = NAV_BOTTOM_EXTRA_MARGIN),
        ) {
            TerminalBottomNavBar(
                sessionNumber = activeSessionIndex + 1,
                sessionLabel = activeSession.name,
                selectedTab = selectedTab,
                fileSection = fileToolSection,
                onSessionClick = {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                    setImeLockedHidden()
                    showSessionManager = true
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
                onSelectFileSection = { section ->
                    if (fileToolSection != section) {
                        fileSelectedIds = emptySet()
                    }
                    fileToolSection = section
                },
                bottomOffsetFromScreen = navBarBottom + NAV_BOTTOM_EXTRA_MARGIN,
            )
        }

        // 中层：主内容列（终端内容 + 虚拟键盘）。
        // 纯 Layout 阶段动态取 max(输入法高度 + 4dp, 小白条 + 导航栏高度)，键盘动画全程 0 次重组且无缝衔接。
        Column(
            modifier = Modifier
                .fillMaxSize()
                .layout { measurable, constraints ->
                    val imeBottomPx = imeInsets.getBottom(this)
                    val navBottomPx = navInsets.getBottom(this)
                    val navReservedPx = navBottomPx + NAV_AREA_HEIGHT.roundToPx()
                    val imeReservedPx = if (imeBottomPx > 0) {
                        imeBottomPx + IME_KEYBOARD_BOTTOM_GAP.roundToPx()
                    } else {
                        0
                    }
                    val effectiveBottomPx = max(navReservedPx, imeReservedPx)
                    val childConstraints = constraints.offset(vertical = -effectiveBottomPx)
                    val placeable = measurable.measure(childConstraints)
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.placeRelative(0, 0)
                    }
                },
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
                            items = activeSession.lines,
                            key = { "${activeSession.id}_${it.id}" },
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
                                value = activeSession.commandText,
                                onValueChange = handleCommandTextChange,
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
                    FileToolScreen(
                        section = fileToolSection,
                        homeTree = homeTree,
                        directoryPath = directoryPath,
                        projectPath = projectPath,
                        selectedIds = fileSelectedIds,
                        onDirectoryPathChange = {
                            directoryPath = it
                            fileSelectedIds = emptySet()
                        },
                        onProjectPathChange = {
                            projectPath = it
                            fileSelectedIds = emptySet()
                        },
                        onSelectedIdsChange = { fileSelectedIds = it },
                        onRequestCreateEntry = { isProjectRootOnly ->
                            createFileModalProjectOnly = isProjectRootOnly
                        },
                        onFileOperation = { operation, parentHomeSegments, selectedNodes ->
                            when (operation) {
                                FileOperation.Path -> {
                                    val single = selectedNodes.singleOrNull() ?: return@FileToolScreen
                                    filePathDialogTarget = FileToolMockData.toRealAbsolutePath(
                                        parentHomeSegments,
                                        single.name,
                                    )
                                }
                                FileOperation.Properties -> {
                                    val single = selectedNodes.singleOrNull() ?: return@FileToolScreen
                                    val absPath = FileToolMockData.toRealAbsolutePath(
                                        parentHomeSegments,
                                        single.name,
                                    )
                                    filePropertiesTarget = single to absPath
                                }
                                FileOperation.Rename -> {
                                    val single = selectedNodes.singleOrNull() ?: return@FileToolScreen
                                    fileRenameTarget = FileRenameTarget(parentHomeSegments, single)
                                }
                                FileOperation.Delete -> {
                                    if (selectedNodes.isNotEmpty()) {
                                        fileDeleteTarget = FileDeleteTarget(parentHomeSegments, selectedNodes)
                                    }
                                }
                                FileOperation.Copy -> {
                                    if (selectedNodes.isNotEmpty()) {
                                        fileTransferTarget = FileTransferTarget(
                                            purpose = DirectoryPickerPurpose.Copy,
                                            sourceParentSegments = parentHomeSegments,
                                            sourceNodes = selectedNodes,
                                        )
                                    }
                                }
                                FileOperation.Move -> {
                                    if (selectedNodes.isNotEmpty()) {
                                        fileTransferTarget = FileTransferTarget(
                                            purpose = DirectoryPickerPurpose.Move,
                                            sourceParentSegments = parentHomeSegments,
                                            sourceNodes = selectedNodes,
                                        )
                                    }
                                }
                                FileOperation.Compress -> {
                                    if (selectedNodes.isNotEmpty()) {
                                        fileCompressState = FileCompressFlowState(
                                            sourceParentSegments = parentHomeSegments,
                                            sourceNodes = selectedNodes,
                                            draftBaseName = FileToolMockData.defaultArchiveBaseName(selectedNodes),
                                        )
                                    }
                                }
                                FileOperation.Terminal -> {
                                    val singleDir = selectedNodes.singleOrNull()
                                        ?.takeIf { it.isDirectory }
                                        ?: return@FileToolScreen
                                    val targetAbsPath = FileToolMockData.toRealAbsolutePath(
                                        parentHomeSegments,
                                        singleDir.name,
                                    )
                                    fileSelectedIds = emptySet()
                                    selectedTab = BottomNavTab.Terminal
                                    if (activeSession.commandText.isEmpty()) {
                                        updateActiveSession { session ->
                                            val jumpLines = TerminalMockData.directoryJumpLines(
                                                targetRealPath = targetAbsPath,
                                                startId = session.nextLineId,
                                            )
                                            session.copy(
                                                workingDir = targetAbsPath,
                                                lines = session.lines + jumpLines,
                                                nextLineId = session.nextLineId + jumpLines.size + 1,
                                            )
                                        }
                                    } else {
                                        val newId = nextSessionId++
                                        val baseWelcome = TerminalMockData.initialWelcomeLines()
                                        val jumpLines = TerminalMockData.directoryJumpLines(
                                            targetRealPath = targetAbsPath,
                                            startId = 1000L,
                                        )
                                        val created = TerminalSessionState(
                                            id = newId,
                                            workingDir = targetAbsPath,
                                            lines = baseWelcome + jumpLines,
                                            nextLineId = 1000L + jumpLines.size + 1,
                                        )
                                        sessions = sessions + created
                                        activeSessionId = newId
                                    }
                                }
                            }
                        },
                        statusBarTopPadding = statusBarTop,
                    )
                }
            }

            // 虚拟键盘按设置模式展示（始终隐藏时不渲染；单行四键/单行八键/双行八键正常显示）
            if (selectedTab == BottomNavTab.Terminal && keyboardConfig.layoutMode.isVisible) {
                VirtualKeyboardBar(
                    config = keyboardConfig,
                    activeModifiers = activeModifiers,
                    onKeyPress = handleVirtualKeyPress,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        // 顶层：主窗口内半屏「键盘设置」弹窗
        if (showKeyboardSettings) {
            KeyboardSettingsOverlay(
                currentConfig = keyboardConfig,
                onDismiss = { showKeyboardSettings = false },
                onSave = { updatedConfig ->
                    keyboardConfig = updatedConfig
                    if (!updatedConfig.layoutMode.isVisible) {
                        activeModifiers = emptySet()
                    }
                    VirtualKeyboardPrefs.save(context, updatedConfig)
                    showKeyboardSettings = false
                },
            )
        }

        // 顶层：主窗口内半屏「会话管理」弹窗（高度与键盘设置一致，仅可通过下拉手动关闭）
        if (showSessionManager) {
            SessionManagerOverlay(
                sessions = sessions,
                activeSessionId = activeSession.id,
                onSelectSession = { id ->
                    activeSessionId = id
                },
                onCreateSession = {
                    val newId = nextSessionId++
                    val created = TerminalSessionState(id = newId)
                    sessions = sessions + created
                    activeSessionId = newId
                },
                onRenameSession = { id, newName ->
                    sessions = sessions.map { s ->
                        if (s.id == id) s.copy(name = newName) else s
                    }
                },
                onCloseSession = { id ->
                    if (sessions.size > 1) {
                        val removeIndex = sessions.indexOfFirst { it.id == id }
                        val remaining = sessions.filterNot { it.id == id }
                        sessions = remaining
                        if (activeSessionId == id) {
                            val fallbackIndex = (removeIndex - 1).coerceIn(0, remaining.lastIndex)
                            activeSessionId = remaining[fallbackIndex].id
                        }
                    }
                },
                onRequestShowImeWindowMode = setImeAllowShow,
                onLockImeHidden = setImeLockedHidden,
                onDismiss = { showSessionManager = false },
            )
        }

        // 顶层：文件工具「新建文件/文件夹/项目目录」弹窗（全屏暗色遮罩覆盖底部导航栏）
        val isCreateProjectOnly = createFileModalProjectOnly
        if (isCreateProjectOnly != null) {
            val currentSectionSegments = when (fileToolSection) {
                FileToolSection.Directory -> directoryPath
                FileToolSection.Project -> projectPath
            }
            val targetHomeSegments = FileToolMockData.toHomeSegments(fileToolSection, currentSectionSegments)
            val existingNames = remember(homeTree, targetHomeSegments) {
                FileToolMockData.resolveNodes(homeTree, targetHomeSegments).map { it.name }.toSet()
            }
            CreateFileEntryModal(
                isProjectRootOnly = isCreateProjectOnly,
                existingNames = existingNames,
                onRequestShowImeWindowMode = setImeAllowShow,
                onCancel = {
                    createFileModalProjectOnly = null
                    setImeLockedHidden()
                },
                onConfirm = { name, entryType ->
                    val newNode = FileNode(
                        id = "file_node_${nextFileNodeId++}",
                        name = name,
                        type = entryType,
                        sizeBytes = 0L,
                        sizeText = if (entryType == FileEntryType.File) "0 B" else "",
                        modifiedTime = "刚刚",
                    )
                    homeTree = FileToolMockData.addNodeAtPath(
                        homeRoot = homeTree,
                        targetHomeSegments = targetHomeSegments,
                        newNode = newNode,
                    )
                    createFileModalProjectOnly = null
                    setImeLockedHidden()
                },
            )
        }

        // 顶层：文件操作 1 — 「路径」弹窗（关闭或复制后均保留当前选中态）
        val activePathTarget = filePathDialogTarget
        if (activePathTarget != null) {
            FilePathDialog(
                absolutePath = activePathTarget,
                onDismiss = { filePathDialogTarget = null },
                onCopied = {
                    filePathDialogTarget = null
                    showFileToast("已复制路径")
                },
            )
        }

        // 顶层：文件操作 2 — 「属性」半屏底部弹窗（关闭后保留当前选中态）
        val activeProperties = filePropertiesTarget
        if (activeProperties != null) {
            FilePropertiesSheet(
                node = activeProperties.first,
                absolutePath = activeProperties.second,
                onDismiss = { filePropertiesTarget = null },
            )
        }

        // 顶层：文件操作 3 — 「命名」弹窗（成功后保留该对象选中态并同步会话工作目录）
        val activeRename = fileRenameTarget
        if (activeRename != null) {
            val siblingNames = remember(homeTree, activeRename) {
                FileToolMockData.resolveNodes(homeTree, activeRename.parentHomeSegments)
                    .filter { it.id != activeRename.node.id }
                    .map { it.name }
                    .toSet()
            }
            FileRenameDialog(
                node = activeRename.node,
                siblingNames = siblingNames,
                onRequestShowImeWindowMode = setImeAllowShow,
                onDismiss = {
                    fileRenameTarget = null
                    setImeLockedHidden()
                },
                onConfirm = { newName ->
                    val oldAbsPath = FileToolMockData.toRealAbsolutePath(
                        activeRename.parentHomeSegments,
                        activeRename.node.name,
                    )
                    val newAbsPath = FileToolMockData.toRealAbsolutePath(
                        activeRename.parentHomeSegments,
                        newName,
                    )
                    homeTree = FileToolMockData.renameNodeAtPath(
                        homeRoot = homeTree,
                        parentHomeSegments = activeRename.parentHomeSegments,
                        nodeId = activeRename.node.id,
                        newName = newName,
                    )
                    if (activeRename.node.isDirectory) {
                        sessions = sessions.map { s ->
                            when {
                                s.workingDir == oldAbsPath -> s.copy(workingDir = newAbsPath)
                                s.workingDir.startsWith("$oldAbsPath/") -> {
                                    s.copy(workingDir = newAbsPath + s.workingDir.removePrefix(oldAbsPath))
                                }
                                else -> s
                            }
                        }
                    }
                    fileSelectedIds = setOf(activeRename.node.id)
                    fileRenameTarget = null
                    setImeLockedHidden()
                    showFileToast("已重命名")
                },
            )
        }

        // 顶层：文件操作 4 — 「删除」居中确认弹窗
        val activeDelete = fileDeleteTarget
        if (activeDelete != null) {
            val blockedReason = remember(activeDelete, sessions) {
                val occupied = activeDelete.nodes.any { node ->
                    if (!node.isDirectory) {
                        false
                    } else {
                        val nodeAbsPath = FileToolMockData.toRealAbsolutePath(
                            activeDelete.parentHomeSegments,
                            node.name,
                        )
                        sessions.any { s ->
                            s.workingDir == nodeAbsPath || s.workingDir.startsWith("$nodeAbsPath/")
                        }
                    }
                }
                if (occupied) "目录正被终端会话使用，无法删除" else null
            }
            FileDeleteConfirmDialog(
                selectedNodes = activeDelete.nodes,
                blockedReason = blockedReason,
                onDismiss = { fileDeleteTarget = null },
                onConfirmDelete = {
                    val deleteCount = activeDelete.nodes.size
                    homeTree = FileToolMockData.deleteNodesAtPath(
                        homeRoot = homeTree,
                        parentHomeSegments = activeDelete.parentHomeSegments,
                        nodeIds = activeDelete.nodes.map { it.id }.toSet(),
                    )
                    fileSelectedIds = emptySet()
                    fileDeleteTarget = null
                    showFileToast("已删除 $deleteCount 项")
                },
            )
        }

        // 顶层：文件操作 5 & 6 — 「复制 / 移动」共用半屏目录选择器
        val activeTransfer = fileTransferTarget
        if (activeTransfer != null) {
            TargetDirectoryPickerSheet(
                purpose = activeTransfer.purpose,
                homeRoot = homeTree,
                sourceParentSegments = activeTransfer.sourceParentSegments,
                sourceNodes = activeTransfer.sourceNodes,
                onCreateFolderAt = { targetSegments, folderName ->
                    val folderNode = FileNode(
                        id = "file_node_${nextFileNodeId++}",
                        name = folderName,
                        type = FileEntryType.Folder,
                        modifiedTime = "刚刚",
                    )
                    homeTree = FileToolMockData.addNodeAtPath(
                        homeRoot = homeTree,
                        targetHomeSegments = targetSegments,
                        newNode = folderNode,
                    )
                },
                onConfirmTarget = { targetSegments ->
                    val count = activeTransfer.sourceNodes.size
                    var updatedTree = homeTree
                    if (activeTransfer.purpose == DirectoryPickerPurpose.Copy) {
                        for (src in activeTransfer.sourceNodes) {
                            val cloned = FileToolMockData.cloneNodeWithFreshIds(src) {
                                "file_node_${nextFileNodeId++}"
                            }
                            updatedTree = FileToolMockData.addNodeAtPath(
                                homeRoot = updatedTree,
                                targetHomeSegments = targetSegments,
                                newNode = cloned,
                            )
                        }
                        homeTree = updatedTree
                        fileSelectedIds = emptySet()
                        fileTransferTarget = null
                        showFileToast("已复制 $count 项")
                    } else {
                        for (src in activeTransfer.sourceNodes) {
                            updatedTree = FileToolMockData.addNodeAtPath(
                                homeRoot = updatedTree,
                                targetHomeSegments = targetSegments,
                                newNode = src,
                            )
                        }
                        updatedTree = FileToolMockData.deleteNodesAtPath(
                            homeRoot = updatedTree,
                            parentHomeSegments = activeTransfer.sourceParentSegments,
                            nodeIds = activeTransfer.sourceNodes.map { it.id }.toSet(),
                        )
                        // 同步已移动目录对应的会话工作目录
                        sessions = sessions.map { s ->
                            var updatedDir = s.workingDir
                            for (src in activeTransfer.sourceNodes) {
                                if (src.isDirectory) {
                                    val oldAbs = FileToolMockData.toRealAbsolutePath(
                                        activeTransfer.sourceParentSegments,
                                        src.name,
                                    )
                                    val newAbs = FileToolMockData.toRealAbsolutePath(
                                        targetSegments,
                                        src.name,
                                    )
                                    if (updatedDir == oldAbs) {
                                        updatedDir = newAbs
                                    } else if (updatedDir.startsWith("$oldAbs/")) {
                                        updatedDir = newAbs + updatedDir.removePrefix(oldAbs)
                                    }
                                }
                            }
                            if (updatedDir != s.workingDir) s.copy(workingDir = updatedDir) else s
                        }
                        homeTree = updatedTree
                        fileSelectedIds = emptySet()
                        fileTransferTarget = null
                        showFileToast("已移动 $count 项")
                    }
                },
                onRequestShowImeWindowMode = setImeAllowShow,
                onLockImeHidden = setImeLockedHidden,
                onDismiss = { fileTransferTarget = null },
            )
        }

        // 顶层：文件操作 7 — 「压缩」弹窗及指定目录保存流程
        val activeCompress = fileCompressState
        if (activeCompress != null) {
            val trimmedDraft = activeCompress.draftBaseName.trim()
            val normalizedBase = if (trimmedDraft.endsWith(".zip", ignoreCase = true) && trimmedDraft.length > 4) {
                trimmedDraft.dropLast(4)
            } else {
                trimmedDraft
            }
            val finalZipName = "$normalizedBase.zip"

            fun createMockArchiveNode(zipFileName: String): FileNode {
                val totalBytes = activeCompress.sourceNodes.sumOf {
                    FileToolMockData.calculateRecursiveStats(it).first
                }
                val zipBytes = (totalBytes / 2L).coerceAtLeast(256L)
                return FileNode(
                    id = "file_node_${nextFileNodeId++}",
                    name = zipFileName,
                    type = FileEntryType.File,
                    sizeBytes = zipBytes,
                    sizeText = formatFileSize(zipBytes),
                    modifiedTime = "刚刚",
                )
            }

            if (!activeCompress.pickingTargetDir) {
                val currentDirError = remember(
                    homeTree,
                    activeCompress.sourceParentSegments,
                    activeCompress.sourceNodes,
                    finalZipName,
                ) {
                    if (FileToolMockData.validateSingleEntryName(normalizedBase) != null) {
                        null
                    } else {
                        FileToolMockData.validateTransferTarget(
                            purpose = DirectoryPickerPurpose.Compress,
                            homeRoot = homeTree,
                            sourceParentSegments = activeCompress.sourceParentSegments,
                            sourceNodes = activeCompress.sourceNodes,
                            targetSegments = activeCompress.sourceParentSegments,
                            archiveFileName = finalZipName,
                        )
                    }
                }
                FileCompressDialog(
                    selectedCount = activeCompress.sourceNodes.size,
                    archiveBaseName = activeCompress.draftBaseName,
                    onArchiveBaseNameChange = { updated ->
                        fileCompressState = activeCompress.copy(draftBaseName = updated)
                    },
                    currentDirError = currentDirError,
                    isExecuting = activeCompress.isExecuting,
                    onRequestShowImeWindowMode = setImeAllowShow,
                    onChooseTargetDirectory = {
                        setImeLockedHidden()
                        fileCompressState = activeCompress.copy(pickingTargetDir = true)
                    },
                    onSaveInCurrentDirectory = { zipName ->
                        setImeLockedHidden()
                        fileCompressState = activeCompress.copy(isExecuting = true)
                        coroutineScope.launch {
                            delay(160L)
                            homeTree = FileToolMockData.addNodeAtPath(
                                homeRoot = homeTree,
                                targetHomeSegments = activeCompress.sourceParentSegments,
                                newNode = createMockArchiveNode(zipName),
                            )
                            fileSelectedIds = emptySet()
                            fileCompressState = null
                            showFileToast("已创建压缩包")
                        }
                    },
                    onDismiss = {
                        fileCompressState = null
                        setImeLockedHidden()
                    },
                )
            } else {
                TargetDirectoryPickerSheet(
                    purpose = DirectoryPickerPurpose.Compress,
                    homeRoot = homeTree,
                    sourceParentSegments = activeCompress.sourceParentSegments,
                    sourceNodes = activeCompress.sourceNodes,
                    archiveFileName = finalZipName,
                    onCreateFolderAt = { targetSegments, folderName ->
                        val folderNode = FileNode(
                            id = "file_node_${nextFileNodeId++}",
                            name = folderName,
                            type = FileEntryType.Folder,
                            modifiedTime = "刚刚",
                        )
                        homeTree = FileToolMockData.addNodeAtPath(
                            homeRoot = homeTree,
                            targetHomeSegments = targetSegments,
                            newNode = folderNode,
                        )
                    },
                    onConfirmTarget = { targetSegments ->
                        homeTree = FileToolMockData.addNodeAtPath(
                            homeRoot = homeTree,
                            targetHomeSegments = targetSegments,
                            newNode = createMockArchiveNode(finalZipName),
                        )
                        fileSelectedIds = emptySet()
                        fileCompressState = null
                        showFileToast("已创建压缩包")
                    },
                    onRequestShowImeWindowMode = setImeAllowShow,
                    onLockImeHidden = setImeLockedHidden,
                    onDismiss = {
                        // 从目录选择器取消返回压缩弹窗，保留用户已编辑名称
                        fileCompressState = activeCompress.copy(pickingTargetDir = false)
                    },
                )
            }
        }

        // 顶层：微小短时轻提示胶囊（不另开结果弹窗）
        AnimatedVisibility(
            visible = fileToast != null,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 114.dp),
        ) {
            val toast = fileToast
            if (toast != null) {
                FileActionToastPill(
                    message = toast.message,
                    isError = toast.isError,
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
