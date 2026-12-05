package com.termux.x.ui.components

import android.view.WindowInsets as AndroidWindowInsets
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.x.ui.model.DirectoryPickerPurpose
import com.termux.x.ui.model.FileEntryType
import com.termux.x.ui.model.FileNode
import com.termux.x.ui.model.FileToolMockData
import com.termux.x.ui.model.formatFileSize
import com.termux.x.ui.theme.LeafGreenDarkColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val DialogScrimColor = Color(0x99000000)
private val DialogSurfaceColor = Color(0xFF1A1E19)
private val DialogBoxBgColor = LeafGreenDarkColors.TerminalBackground
private val DialogSubtleBorder = LeafGreenDarkColors.TextSecondary.copy(alpha = 0.25f)
private val DialogDisabledBg = LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.35f)
private val DialogDisabledText = LeafGreenDarkColors.TextSecondary.copy(alpha = 0.42f)
private val DangerFillColor = Color(0xFF3B2220)
private val DangerTextColor = Color(0xFFE3A19B)

/**
 * 1. 「路径」居中圆角弹窗（复刻 02-路径与命名.png 上半）：
 * 展示真实绝对路径、支持换行与长按选中、复制按钮写入系统剪贴板并保留原选择状态。
 */
@Composable
fun FilePathDialog(
    absolutePath: String,
    onDismiss: () -> Unit,
    onCopied: () -> Unit,
) {
    val clipboardManager = LocalClipboardManager.current
    val cardShape = remember { RoundedCornerShape(20.dp) }
    val boxShape = remember { RoundedCornerShape(14.dp) }
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    BackHandler(enabled = true) { onDismiss() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DialogScrimColor)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .clickable(scrimInteraction, null, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(cardShape)
                .background(DialogSurfaceColor)
                .border(1.dp, DialogSubtleBorder, cardShape)
                .clickable(cardInteraction, null, onClick = {})
                .padding(20.dp),
        ) {
            Text(
                text = "路径",
                style = TextStyle(
                    color = LeafGreenDarkColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(boxShape)
                    .background(DialogBoxBgColor)
                    .border(1.dp, DialogSubtleBorder, boxShape)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
            ) {
                SelectionContainer {
                    Text(
                        text = absolutePath,
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DialogSecondaryPillButton(label = "取消", onClick = onDismiss)
                Spacer(modifier = Modifier.width(10.dp))
                DialogPrimaryPillButton(
                    label = "复制",
                    enabled = true,
                    onClick = {
                        clipboardManager.setText(AnnotatedString(absolutePath))
                        onCopied()
                    },
                )
            }
        }
    }
}

/**
 * 2. 「命名」居中圆角弹窗（复刻 02-路径与命名.png 下半）：
 * - 常规文件默认选中主名保留扩展名未选中；目录/项目/无扩展名文件默认全选；
 * - 名称未变化、非法或同目录存在同名项时禁用「确定」并就地展示错误。
 */
@Composable
fun FileRenameDialog(
    node: FileNode,
    siblingNames: Set<String>,
    onRequestShowImeWindowMode: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val initialSelection = remember(node.id, node.name, node.isDirectory) {
        if (!node.isDirectory) {
            val dotIndex = node.name.lastIndexOf('.')
            if (dotIndex > 0) TextRange(0, dotIndex) else TextRange(0, node.name.length)
        } else {
            TextRange(0, node.name.length)
        }
    }
    var fieldValue by remember(node.id) {
        mutableStateOf(TextFieldValue(text = node.name, selection = initialSelection))
    }

    val rawInput = fieldValue.text
    val unchanged = rawInput == node.name
    val validationError = remember(rawInput, node.name, siblingNames) {
        when {
            unchanged -> null
            else -> {
                val baseErr = FileToolMockData.validateSingleEntryName(rawInput)
                when {
                    baseErr != null -> baseErr
                    rawInput in siblingNames -> "名称已存在"
                    else -> null
                }
            }
        }
    }
    val canConfirm = !unchanged && validationError == null

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val view = LocalView.current

    LaunchedEffect(Unit) {
        onRequestShowImeWindowMode()
        runCatching { focusRequester.requestFocus() }
        withFrameNanos { }
        keyboardController?.show()
        view.windowInsetsController?.show(AndroidWindowInsets.Type.ime())
    }

    fun hideImeAndRun(action: () -> Unit) {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        action()
    }

    BackHandler(enabled = true) { hideImeAndRun(onDismiss) }

    val cardShape = remember { RoundedCornerShape(20.dp) }
    val inputShape = remember { RoundedCornerShape(12.dp) }
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DialogScrimColor)
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .clickable(scrimInteraction, null, onClick = { hideImeAndRun(onDismiss) }),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(cardShape)
                .background(DialogSurfaceColor)
                .border(1.dp, DialogSubtleBorder, cardShape)
                .clickable(cardInteraction, null, onClick = {})
                .padding(20.dp),
        ) {
            Text(
                text = "命名",
                style = TextStyle(
                    color = LeafGreenDarkColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "名称",
                style = TextStyle(
                    color = LeafGreenDarkColors.TextSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(inputShape)
                    .background(DialogBoxBgColor)
                    .border(
                        width = 1.dp,
                        color = if (validationError != null) {
                            DangerTextColor.copy(alpha = 0.85f)
                        } else {
                            LeafGreenDarkColors.InputBorder
                        },
                        shape = inputShape,
                    )
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                BasicTextField(
                    value = fieldValue,
                    onValueChange = { fieldValue = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    singleLine = true,
                    textStyle = TextStyle(
                        color = LeafGreenDarkColors.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 15.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    cursorBrush = SolidColor(LeafGreenDarkColors.InputCursor),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (canConfirm) hideImeAndRun { onConfirm(rawInput) }
                        },
                    ),
                )
            }

            if (validationError != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = validationError,
                    style = TextStyle(
                        color = DangerTextColor,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DialogSecondaryPillButton(
                    label = "取消",
                    onClick = { hideImeAndRun(onDismiss) },
                )
                Spacer(modifier = Modifier.width(10.dp))
                DialogPrimaryPillButton(
                    label = "确定",
                    enabled = canConfirm,
                    onClick = { hideImeAndRun { onConfirm(rawInput) } },
                )
            }
        }
    }
}

/**
 * 3. 「属性」半屏底部弹窗（复刻 03-属性.png）：
 * 支持向下滑动与遮罩/返回键关闭，目录大小异步统计展示「计算中…」，关闭后保留当前选中态。
 */
@Composable
fun FilePropertiesSheet(
    node: FileNode,
    absolutePath: String,
    onDismiss: () -> Unit,
) {
    val unifiedHeight = rememberUnifiedSheetHeight()
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val sheetShape = remember { RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp) }
    val dismissThresholdPx = with(density) { 88.dp.toPx() }
    var sheetHeightPx by remember {
        mutableIntStateOf(with(density) { unifiedHeight.toPx().toInt() })
    }
    val offsetY = remember { Animatable(with(density) { unifiedHeight.toPx() }) }
    var isClosing by remember { mutableStateOf(false) }

    // 目录大小异步统计演示（先显示「计算中…」，随后展示递归总大小与项数）
    var sizeDisplay by remember(node.id) {
        mutableStateOf(if (node.isDirectory) "计算中…" else node.subtitle)
    }
    LaunchedEffect(node.id, node.children) {
        if (node.isDirectory) {
            sizeDisplay = "计算中…"
            delay(220L)
            val (bytes, count) = FileToolMockData.calculateRecursiveStats(node)
            sizeDisplay = "${formatFileSize(bytes)} ($count 项)"
        } else {
            sizeDisplay = node.subtitle
        }
    }

    LaunchedEffect(Unit) {
        offsetY.animateTo(0f, tween(200))
    }

    fun animateDismiss() {
        if (isClosing) return
        isClosing = true
        coroutineScope.launch {
            offsetY.animateTo(sheetHeightPx.toFloat().coerceAtLeast(1f), tween(170))
            onDismiss()
        }
    }

    fun settleDrag(velocityY: Float) {
        if (offsetY.value > dismissThresholdPx || velocityY > 750f) {
            animateDismiss()
        } else {
            coroutineScope.launch {
                offsetY.animateTo(
                    0f,
                    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                )
            }
        }
    }

    BackHandler(enabled = !isClosing) { animateDismiss() }

    val nestedScroll = remember(dismissThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && offsetY.value > 0f) {
                    val next = (offsetY.value + available.y).coerceAtLeast(0f)
                    val consumed = next - offsetY.value
                    coroutineScope.launch { offsetY.snapTo(next) }
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && source == NestedScrollSource.UserInput) {
                    val next = (offsetY.value + available.y).coerceAtLeast(0f)
                    coroutineScope.launch { offsetY.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (offsetY.value > 0f) {
                    settleDrag(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val dragState = rememberDraggableState { delta ->
        coroutineScope.launch { offsetY.snapTo((offsetY.value + delta).coerceAtLeast(0f)) }
    }
    val scrimAlpha = (1f - (offsetY.value / sheetHeightPx.toFloat().coerceAtLeast(1f)))
        .coerceIn(0f, 1f) * 0.60f

    val scrimInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }
    val iconBoxShape = remember { RoundedCornerShape(12.dp) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha))
            .clickable(scrimInteraction, null, onClick = { animateDismiss() }),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(unifiedHeight)
                .onSizeChanged { if (it.height > 0) sheetHeightPx = it.height }
                .graphicsLayer { translationY = offsetY.value }
                .clip(sheetShape)
                .background(LeafGreenDarkColors.TerminalBackground)
                .border(1.dp, LeafGreenDarkColors.SurfaceContainer, sheetShape)
                .nestedScroll(nestedScroll)
                .draggable(dragState, Orientation.Vertical, onDragStopped = { settleDrag(it) })
                .clickable(sheetInteraction, null, onClick = {})
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 16.dp),
        ) {
            SheetDragHandle()
            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "属性",
                style = TextStyle(
                    color = LeafGreenDarkColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )

            Spacer(modifier = Modifier.height(14.dp))

            // 顶部对象图标 + 名称摘要
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(iconBoxShape)
                        .background(LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.5f))
                        .border(1.dp, DialogSubtleBorder, iconBoxShape),
                    contentAlignment = Alignment.Center,
                ) {
                    when (node.type) {
                        FileEntryType.Folder -> FileFolderIcon(LeafGreenDarkColors.CommandHighlight, Modifier.size(24.dp))
                        FileEntryType.ProjectFolder -> ProjectFolderIcon(LeafGreenDarkColors.CommandHighlight, Modifier.size(24.dp))
                        FileEntryType.File -> FileDocumentIcon(LeafGreenDarkColors.CommandHighlight, Modifier.size(24.dp))
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = node.name,
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = node.shortTypeLabel,
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 可滚动属性明细列表
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                PropertyKeyValueRow("类型", node.typeLabel)
                PropertyDivider()
                PropertyKeyValueRow("大小", sizeDisplay)
                PropertyDivider()
                PropertyKeyValueRow("修改时间", node.modifiedTime)
                PropertyDivider()
                PropertyKeyValueRow("权限", node.permissions)
                PropertyDivider()
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "路径",
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
                Spacer(modifier = Modifier.height(6.dp))
                SelectionContainer {
                    Text(
                        text = absolutePath,
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 底部全宽「关闭」胶囊按钮
            val closeInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(CircleShape)
                    .background(LeafGreenDarkColors.SurfaceContainer)
                    .border(1.dp, LeafGreenDarkColors.PrimaryGreen, CircleShape)
                    .clickable(closeInteraction, null, onClick = { animateDismiss() }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "关闭",
                    style = TextStyle(
                        color = LeafGreenDarkColors.CommandHighlight,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
        }
    }
}

@Composable
private fun PropertyKeyValueRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = LeafGreenDarkColors.TextSecondary,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
        Text(
            text = value,
            style = TextStyle(
                color = LeafGreenDarkColors.TextPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.5.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
    }
}

@Composable
private fun PropertyDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(LeafGreenDarkColors.SurfaceContainer),
    )
}

/**
 * 4. 「删除」居中确认弹窗（复刻 04-删除.png）：
 * 支持单选与多选文案区分、目录包含内容警示与危险色「删除」按钮。
 */
@Composable
fun FileDeleteConfirmDialog(
    selectedNodes: List<FileNode>,
    blockedReason: String?,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit,
) {
    val isSingle = selectedNodes.size == 1
    val hasDirectory = selectedNodes.any { it.isDirectory }
    val title = when {
        !isSingle -> "删除所选项目"
        selectedNodes.first().type == FileEntryType.ProjectFolder -> "删除项目"
        selectedNodes.first().isDirectory -> "删除文件夹"
        else -> "删除文件"
    }
    val mainPrompt = if (isSingle) {
        "确定删除 ${selectedNodes.first().name}?"
    } else {
        "确定删除选中的 ${selectedNodes.size} 项?"
    }
    val warningDesc = if (hasDirectory) {
        "文件夹及其内容也将被删除，无法恢复。"
    } else {
        "删除后无法恢复。"
    }

    val cardShape = remember { RoundedCornerShape(20.dp) }
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    BackHandler(enabled = true) { onDismiss() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DialogScrimColor)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .clickable(scrimInteraction, null, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(cardShape)
                .background(DialogSurfaceColor)
                .border(1.dp, DialogSubtleBorder, cardShape)
                .clickable(cardInteraction, null, onClick = {})
                .padding(20.dp),
        ) {
            Text(
                text = title,
                style = TextStyle(
                    color = LeafGreenDarkColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = mainPrompt,
                style = TextStyle(
                    color = LeafGreenDarkColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.5.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = warningDesc,
                style = TextStyle(
                    color = LeafGreenDarkColors.TextSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.5.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )

            if (!isSingle && selectedNodes.size <= 5) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = selectedNodes.joinToString("、") { it.name },
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (blockedReason != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = blockedReason,
                    style = TextStyle(
                        color = DangerTextColor,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DialogSecondaryPillButton(label = "取消", onClick = onDismiss)
                Spacer(modifier = Modifier.width(10.dp))

                val deleteInteraction = remember { MutableInteractionSource() }
                val canDelete = blockedReason == null
                Box(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(CircleShape)
                        .background(if (canDelete) DangerFillColor else DialogDisabledBg)
                        .border(
                            width = 1.dp,
                            color = if (canDelete) DangerTextColor.copy(alpha = 0.45f) else DialogSubtleBorder,
                            shape = CircleShape,
                        )
                        .clickable(deleteInteraction, null, enabled = canDelete, onClick = onConfirmDelete)
                        .padding(horizontal = 22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "删除",
                        style = TextStyle(
                            color = if (canDelete) DangerTextColor else DialogDisabledText,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
            }
        }
    }
}

/**
 * 5. 「压缩」居中命名与保存位置选择弹窗（复刻 07-压缩.png）：
 * - 默认名称：单选主名 / 多选「压缩包」，右侧固定展示 .zip 且最终仅追加一次后缀；
 * - 自上而下提供「保存至指定目录内」「保存至当前目录内」及底部「取消」；
 * - 当前处于项目根目录或同目录重名时自动禁用「保存至当前目录内」并说明原因。
 */
@Composable
fun FileCompressDialog(
    selectedCount: Int,
    archiveBaseName: String,
    onArchiveBaseNameChange: (String) -> Unit,
    currentDirError: String?,
    isExecuting: Boolean,
    onRequestShowImeWindowMode: () -> Unit,
    onChooseTargetDirectory: (finalZipName: String) -> Unit,
    onSaveInCurrentDirectory: (finalZipName: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        onRequestShowImeWindowMode()
    }

    fun hideImeAndRun(action: () -> Unit) {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        action()
    }

    val trimmed = archiveBaseName.trim()
    val normalizedBase = remember(trimmed) {
        if (trimmed.endsWith(".zip", ignoreCase = true) && trimmed.length > 4) {
            trimmed.dropLast(4)
        } else {
            trimmed
        }
    }
    val nameError = remember(normalizedBase) {
        FileToolMockData.validateSingleEntryName(normalizedBase)
    }
    val finalZipName = "$normalizedBase.zip"
    val canSaveToSpecified = nameError == null && !isExecuting
    val canSaveToCurrent = nameError == null && currentDirError == null && !isExecuting

    val cardShape = remember { RoundedCornerShape(20.dp) }
    val inputShape = remember { RoundedCornerShape(12.dp) }
    val optionShape = remember { RoundedCornerShape(14.dp) }
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    BackHandler(enabled = !isExecuting) { hideImeAndRun(onDismiss) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DialogScrimColor)
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .clickable(scrimInteraction, null, enabled = !isExecuting, onClick = { hideImeAndRun(onDismiss) }),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(cardShape)
                .background(DialogSurfaceColor)
                .border(1.dp, DialogSubtleBorder, cardShape)
                .clickable(cardInteraction, null, onClick = {})
                .padding(20.dp),
        ) {
            Text(
                text = "压缩",
                style = TextStyle(
                    color = LeafGreenDarkColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "已选 $selectedCount 项",
                style = TextStyle(
                    color = LeafGreenDarkColors.TextSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "压缩包名称",
                style = TextStyle(
                    color = LeafGreenDarkColors.TextSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(inputShape)
                    .background(DialogBoxBgColor)
                    .border(
                        width = 1.dp,
                        color = if (nameError != null) {
                            DangerTextColor.copy(alpha = 0.85f)
                        } else {
                            LeafGreenDarkColors.InputBorder
                        },
                        shape = inputShape,
                    )
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value = archiveBaseName,
                    onValueChange = onArchiveBaseNameChange,
                    modifier = Modifier.weight(1f),
                    enabled = !isExecuting,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = LeafGreenDarkColors.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 15.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    cursorBrush = SolidColor(LeafGreenDarkColors.InputCursor),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = ".zip",
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }

            val feedbackText = nameError ?: currentDirError
            if (feedbackText != null) {
                Spacer(modifier = Modifier.height(7.dp))
                Text(
                    text = feedbackText,
                    style = TextStyle(
                        color = DangerTextColor,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 入口一：保存至指定目录内
            val specifiedInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(optionShape)
                    .background(
                        if (canSaveToSpecified) LeafGreenDarkColors.SurfaceContainer else DialogDisabledBg,
                    )
                    .border(
                        width = 1.dp,
                        color = if (canSaveToSpecified) {
                            LeafGreenDarkColors.PrimaryGreen.copy(alpha = 0.7f)
                        } else {
                            DialogSubtleBorder
                        },
                        shape = optionShape,
                    )
                    .clickable(
                        interactionSource = specifiedInteraction,
                        indication = null,
                        enabled = canSaveToSpecified,
                    ) { hideImeAndRun { onChooseTargetDirectory(finalZipName) } }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FileFolderIcon(
                    color = if (canSaveToSpecified) LeafGreenDarkColors.CommandHighlight else DialogDisabledText,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "保存至指定目录内",
                    modifier = Modifier.weight(1f),
                    style = TextStyle(
                        color = if (canSaveToSpecified) LeafGreenDarkColors.CommandHighlight else DialogDisabledText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
                ChevronRightSmallIcon(
                    color = if (canSaveToSpecified) LeafGreenDarkColors.CommandHighlight else DialogDisabledText,
                    modifier = Modifier.size(15.dp),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 入口二：保存至当前目录内
            val currentInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(optionShape)
                    .background(
                        if (canSaveToCurrent) DialogBoxBgColor else DialogDisabledBg,
                    )
                    .border(
                        width = 1.dp,
                        color = if (canSaveToCurrent) DialogSubtleBorder else DialogSubtleBorder.copy(alpha = 0.5f),
                        shape = optionShape,
                    )
                    .clickable(
                        interactionSource = currentInteraction,
                        indication = null,
                        enabled = canSaveToCurrent,
                    ) { hideImeAndRun { onSaveInCurrentDirectory(finalZipName) } }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FileFolderIcon(
                    color = if (canSaveToCurrent) LeafGreenDarkColors.CommandHighlight else DialogDisabledText,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (isExecuting) "压缩中…" else "保存至当前目录内",
                    style = TextStyle(
                        color = if (canSaveToCurrent) LeafGreenDarkColors.CommandHighlight else DialogDisabledText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 底部居中「取消」
            val cancelInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .clip(CircleShape)
                    .clickable(cancelInteraction, null, enabled = !isExecuting, onClick = { hideImeAndRun(onDismiss) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "取消",
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
        }
    }
}

/**
 * 6. 复制 / 移动 / 压缩指定目录 共用半屏「目录」选择器（复刻 05-复制与移动.png 与 06-新建文件夹.png）：
 * - 默认从 ~/home 开始，仅展示目录，复用统一排序；
 * - 路径栏下方右侧固定三个等尺寸纯图标入口（直接复用 HomeHouseIcon、ReturnUpLevelIcon、PlusActionIcon）；
 * - 实时校验路径冲突、项目根目录限制、防自包含，无效时禁用确认按钮并展示具体原因。
 */
@Composable
fun TargetDirectoryPickerSheet(
    purpose: DirectoryPickerPurpose,
    homeRoot: List<FileNode>,
    sourceParentSegments: List<String>,
    sourceNodes: List<FileNode>,
    archiveFileName: String? = null,
    onCreateFolderAt: (targetSegments: List<String>, folderName: String) -> Unit,
    onConfirmTarget: (targetSegments: List<String>) -> Unit,
    onRequestShowImeWindowMode: () -> Unit,
    onLockImeHidden: () -> Unit,
    onDismiss: () -> Unit,
) {
    var currentSegments by remember { mutableStateOf<List<String>>(emptyList()) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var isExecuting by remember { mutableStateOf(false) }
    var localToast by remember { mutableStateOf<String?>(null) }
    var localToastVersion by remember { mutableIntStateOf(0) }

    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val unifiedHeight = rememberUnifiedSheetHeight()
    val sheetShape = remember { RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp) }
    val dismissThresholdPx = with(density) { 88.dp.toPx() }
    var sheetHeightPx by remember {
        mutableIntStateOf(with(density) { unifiedHeight.toPx().toInt() })
    }
    val offsetY = remember { Animatable(with(density) { unifiedHeight.toPx() }) }
    var isClosing by remember { mutableStateOf(false) }

    LaunchedEffect(localToastVersion) {
        if (localToastVersion > 0 && localToast != null) {
            delay(1500L)
            localToast = null
        }
    }

    LaunchedEffect(Unit) {
        offsetY.animateTo(0f, tween(200))
    }

    fun animateDismiss() {
        if (isClosing || isExecuting) return
        isClosing = true
        coroutineScope.launch {
            offsetY.animateTo(sheetHeightPx.toFloat().coerceAtLeast(1f), tween(170))
            onDismiss()
        }
    }

    fun settleDrag(velocityY: Float) {
        if (isExecuting) return
        if (offsetY.value > dismissThresholdPx || velocityY > 750f) {
            animateDismiss()
        } else {
            coroutineScope.launch {
                offsetY.animateTo(
                    0f,
                    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                )
            }
        }
    }

    // 面板内系统返回：先关新建文件夹窗 -> 其次返回上一级 -> 处于根目录时关闭面板
    BackHandler(enabled = !isClosing) {
        when {
            isExecuting -> Unit
            showNewFolderDialog -> {
                showNewFolderDialog = false
                onLockImeHidden()
            }
            currentSegments.isNotEmpty() -> currentSegments = currentSegments.dropLast(1)
            else -> animateDismiss()
        }
    }

    val nestedScroll = remember(dismissThresholdPx, isExecuting) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!isExecuting && available.y < 0f && offsetY.value > 0f) {
                    val next = (offsetY.value + available.y).coerceAtLeast(0f)
                    val consumed = next - offsetY.value
                    coroutineScope.launch { offsetY.snapTo(next) }
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (!isExecuting && available.y > 0f && source == NestedScrollSource.UserInput) {
                    val next = (offsetY.value + available.y).coerceAtLeast(0f)
                    coroutineScope.launch { offsetY.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!isExecuting && offsetY.value > 0f) {
                    settleDrag(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val dragState = rememberDraggableState { delta ->
        if (!isExecuting) {
            coroutineScope.launch { offsetY.snapTo((offsetY.value + delta).coerceAtLeast(0f)) }
        }
    }

    val subDirectories = remember(homeRoot, currentSegments) {
        FileToolMockData.resolveNodes(
            homeRoot = homeRoot,
            homeSegments = currentSegments,
            directoriesOnly = true,
        )
    }
    val allEntriesInCurrent = remember(homeRoot, currentSegments) {
        FileToolMockData.resolveNodes(homeRoot = homeRoot, homeSegments = currentSegments)
    }
    val displayPath = remember(currentSegments) {
        FileToolMockData.toDisplayPath(currentSegments)
    }
    val atPickerRoot = currentSegments.isEmpty()

    val validationError = remember(
        purpose,
        homeRoot,
        sourceParentSegments,
        sourceNodes,
        currentSegments,
        archiveFileName,
    ) {
        FileToolMockData.validateTransferTarget(
            purpose = purpose,
            homeRoot = homeRoot,
            sourceParentSegments = sourceParentSegments,
            sourceNodes = sourceNodes,
            targetSegments = currentSegments,
            archiveFileName = archiveFileName,
        )
    }
    val canConfirm = validationError == null && !isExecuting

    val actionHeaderRight = when (purpose) {
        DirectoryPickerPurpose.Copy -> "复制 ${sourceNodes.size} 项"
        DirectoryPickerPurpose.Move -> "移动 ${sourceNodes.size} 项"
        DirectoryPickerPurpose.Compress -> "保存压缩包"
    }
    val confirmButtonText = when {
        isExecuting && purpose == DirectoryPickerPurpose.Copy -> "复制中…"
        isExecuting && purpose == DirectoryPickerPurpose.Move -> "移动中…"
        isExecuting && purpose == DirectoryPickerPurpose.Compress -> "压缩中…"
        purpose == DirectoryPickerPurpose.Copy -> "确认粘贴"
        purpose == DirectoryPickerPurpose.Move -> "确认移动"
        else -> "确认保存"
    }

    val scrimAlpha = (1f - (offsetY.value / sheetHeightPx.toFloat().coerceAtLeast(1f)))
        .coerceIn(0f, 1f) * 0.60f
    val scrimInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }
    val pathBarShape = remember { RoundedCornerShape(14.dp) }
    val rowShape = remember { RoundedCornerShape(14.dp) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha))
            .clickable(scrimInteraction, null, enabled = !isExecuting, onClick = { animateDismiss() }),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(unifiedHeight)
                .onSizeChanged { if (it.height > 0) sheetHeightPx = it.height }
                .graphicsLayer { translationY = offsetY.value }
                .clip(sheetShape)
                .background(LeafGreenDarkColors.TerminalBackground)
                .border(1.dp, LeafGreenDarkColors.SurfaceContainer, sheetShape)
                .nestedScroll(nestedScroll)
                .draggable(dragState, Orientation.Vertical, onDragStopped = { settleDrag(it) })
                .clickable(sheetInteraction, null, onClick = {})
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                SheetDragHandle()
                Spacer(modifier = Modifier.height(8.dp))

                // 标题行：左「目录」，右「复制 N 项 / 移动 N 项 / 保存压缩包」
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "目录",
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                    Text(
                        text = actionHeaderRight,
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 路径栏
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(pathBarShape)
                        .background(LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.45f))
                        .border(1.dp, DialogSubtleBorder, pathBarShape)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FileFolderIcon(
                        color = LeafGreenDarkColors.CommandHighlight,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = displayPath,
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.5.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // 路径栏下方右侧三个等尺寸纯图标入口（严格复用现有图标组件：根目录、返回、新建）
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PickerCircleIconButton(
                        contentDesc = "根目录",
                        enabled = !atPickerRoot && !isExecuting,
                        onClick = { currentSegments = emptyList() },
                    ) { iconColor ->
                        HomeHouseIcon(color = iconColor, modifier = Modifier.size(17.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    PickerCircleIconButton(
                        contentDesc = "返回",
                        enabled = !atPickerRoot && !isExecuting,
                        onClick = { currentSegments = currentSegments.dropLast(1) },
                    ) { iconColor ->
                        ReturnUpLevelIcon(color = iconColor, modifier = Modifier.size(17.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    PickerCircleIconButton(
                        contentDesc = "新建",
                        enabled = !isExecuting,
                        onClick = { showNewFolderDialog = true },
                    ) { iconColor ->
                        PlusActionIcon(color = iconColor, modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 目录列表区（仅显示目录）
                if (subDirectories.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "无下级目录",
                            style = TextStyle(
                                color = LeafGreenDarkColors.TextSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 8.dp),
                    ) {
                        items(
                            items = subDirectories,
                            key = { it.id },
                        ) { dirNode ->
                            val rowInteraction = remember { MutableInteractionSource() }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(rowShape)
                                    .background(LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.38f))
                                    .border(1.dp, DialogSubtleBorder, rowShape)
                                    .clickable(rowInteraction, null, enabled = !isExecuting) {
                                        currentSegments = currentSegments + dirNode.name
                                    }
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (dirNode.type == FileEntryType.ProjectFolder) {
                                    ProjectFolderIcon(
                                        color = LeafGreenDarkColors.CommandHighlight,
                                        modifier = Modifier.size(20.dp),
                                    )
                                } else {
                                    FileFolderIcon(
                                        color = LeafGreenDarkColors.CommandHighlight,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = dirNode.name,
                                    modifier = Modifier.weight(1f),
                                    style = TextStyle(
                                        color = LeafGreenDarkColors.TextPrimary,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 14.sp,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                ChevronRightSmallIcon(
                                    color = LeafGreenDarkColors.TextSecondary,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }

                // 冲突/限制原因提示
                if (validationError != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = validationError,
                        style = TextStyle(
                            color = DangerTextColor,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 底部按钮行：左「取消」，右「确认粘贴 / 确认移动 / 确认保存」
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val cancelInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(0.36f)
                            .height(44.dp)
                            .clip(CircleShape)
                            .background(DialogBoxBgColor)
                            .border(1.dp, DialogSubtleBorder, CircleShape)
                            .clickable(cancelInteraction, null, enabled = !isExecuting) { animateDismiss() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "取消",
                            style = TextStyle(
                                color = LeafGreenDarkColors.TextSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 14.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        )
                    }

                    val confirmInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(0.64f)
                            .height(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (canConfirm) LeafGreenDarkColors.SurfaceContainer else DialogDisabledBg,
                            )
                            .border(
                                width = 1.dp,
                                color = if (canConfirm) LeafGreenDarkColors.PrimaryGreen else DialogSubtleBorder,
                                shape = CircleShape,
                            )
                            .clickable(confirmInteraction, null, enabled = canConfirm) {
                                isExecuting = true
                                coroutineScope.launch {
                                    delay(160L)
                                    onConfirmTarget(currentSegments)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = confirmButtonText,
                            style = TextStyle(
                                color = if (canConfirm) LeafGreenDarkColors.CommandHighlight else DialogDisabledText,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        )
                    }
                }
            }

            // 面板内轻提示（如「已新建文件夹」）
            AnimatedVisibility(
                visible = localToast != null,
                enter = fadeIn(tween(140)),
                exit = fadeOut(tween(180)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 58.dp),
            ) {
                FileActionToastPill(message = localToast.orEmpty())
            }
        }

        // 目录选择器内二级弹窗：「新建文件夹」（复刻 06-新建文件夹.png）
        if (showNewFolderDialog) {
            PickerNewFolderDialog(
                isProjectRoot = FileToolMockData.isProjectStorageRoot(currentSegments),
                existingNames = allEntriesInCurrent.map { it.name }.toSet(),
                onRequestShowImeWindowMode = onRequestShowImeWindowMode,
                onDismiss = {
                    showNewFolderDialog = false
                    onLockImeHidden()
                },
                onConfirm = { newFolderName ->
                    onCreateFolderAt(currentSegments, newFolderName)
                    currentSegments = currentSegments + newFolderName
                    showNewFolderDialog = false
                    onLockImeHidden()
                    localToast = "已新建文件夹"
                    localToastVersion++
                },
            )
        }
    }
}

@Composable
private fun PickerCircleIconButton(
    contentDesc: String,
    enabled: Boolean,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val iconColor = if (enabled) LeafGreenDarkColors.CommandHighlight else DialogDisabledText
    val bgColor = if (enabled) LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.72f) else DialogDisabledBg
    val borderColor = if (enabled) {
        LeafGreenDarkColors.PrimaryGreen.copy(alpha = 0.55f)
    } else {
        DialogSubtleBorder
    }

    Box(
        modifier = Modifier
            .size(36.dp)
            .semantics { contentDescription = contentDesc }
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(interactionSource, null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        icon(iconColor)
    }
}

/**
 * 目录选择器内「新建文件夹」居中弹窗（复刻 06-新建文件夹.png）。
 */
@Composable
private fun PickerNewFolderDialog(
    isProjectRoot: Boolean,
    existingNames: Set<String>,
    onRequestShowImeWindowMode: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var nameText by remember { mutableStateOf("") }
    val trimmed = nameText.trim()
    val errorMsg = remember(trimmed, existingNames) {
        when {
            trimmed.isEmpty() -> null
            else -> {
                val baseErr = FileToolMockData.validateSingleEntryName(trimmed)
                when {
                    baseErr != null -> baseErr
                    trimmed in existingNames -> "名称已存在"
                    else -> null
                }
            }
        }
    }
    val canConfirm = trimmed.isNotEmpty() && errorMsg == null

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val view = LocalView.current

    LaunchedEffect(Unit) {
        onRequestShowImeWindowMode()
        runCatching { focusRequester.requestFocus() }
        withFrameNanos { }
        keyboardController?.show()
        view.windowInsetsController?.show(AndroidWindowInsets.Type.ime())
    }

    fun hideImeAndRun(action: () -> Unit) {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        action()
    }

    val cardShape = remember { RoundedCornerShape(20.dp) }
    val inputShape = remember { RoundedCornerShape(12.dp) }
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DialogScrimColor)
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .clickable(scrimInteraction, null, onClick = { hideImeAndRun(onDismiss) }),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(cardShape)
                .background(DialogSurfaceColor)
                .border(1.dp, DialogSubtleBorder, cardShape)
                .clickable(cardInteraction, null, onClick = {})
                .padding(20.dp),
        ) {
            Text(
                text = if (isProjectRoot) "新建项目目录" else "新建文件夹",
                style = TextStyle(
                    color = LeafGreenDarkColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "名称",
                style = TextStyle(
                    color = LeafGreenDarkColors.TextSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(inputShape)
                    .background(DialogBoxBgColor)
                    .border(
                        width = 1.dp,
                        color = if (errorMsg != null) {
                            DangerTextColor.copy(alpha = 0.85f)
                        } else {
                            LeafGreenDarkColors.InputBorder
                        },
                        shape = inputShape,
                    )
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (nameText.isEmpty()) {
                    Text(
                        text = if (isProjectRoot) "请输入项目目录名称" else "请输入文件夹名称",
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
                BasicTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    singleLine = true,
                    textStyle = TextStyle(
                        color = LeafGreenDarkColors.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 15.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    cursorBrush = SolidColor(LeafGreenDarkColors.InputCursor),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = { if (canConfirm) hideImeAndRun { onConfirm(trimmed) } },
                    ),
                )
            }

            if (errorMsg != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorMsg,
                    style = TextStyle(
                        color = DangerTextColor,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DialogSecondaryPillButton(label = "取消", onClick = { hideImeAndRun(onDismiss) })
                Spacer(modifier = Modifier.width(10.dp))
                DialogPrimaryPillButton(
                    label = "确定",
                    enabled = canConfirm,
                    onClick = { hideImeAndRun { onConfirm(trimmed) } },
                )
            }
        }
    }
}

/**
 * 通用微小短时成功/警示轻提示胶囊（不另开结果弹窗）。
 */
@Composable
fun FileActionToastPill(
    message: String,
    isError: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (isError) DangerFillColor else LeafGreenDarkColors.SurfaceContainer
    val borderColor = if (isError) DangerTextColor.copy(alpha = 0.45f) else DialogSubtleBorder
    val iconColor = if (isError) DangerTextColor else LeafGreenDarkColors.CommandHighlight

    Row(
        modifier = modifier
            .height(34.dp)
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, borderColor, CircleShape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Canvas(modifier = Modifier.size(14.dp)) {
            val strokePx = 1.4.dp.toPx()
            drawCircle(iconColor, radius = (size.minDimension - strokePx) * 0.5f, style = Stroke(strokePx))
            if (isError) {
                drawLine(iconColor, Offset(size.width * 0.5f, size.height * 0.28f), Offset(size.width * 0.5f, size.height * 0.56f), strokePx, StrokeCap.Round)
                drawCircle(iconColor, radius = strokePx * 0.65f, center = Offset(size.width * 0.5f, size.height * 0.72f))
            } else {
                val p = Path().apply {
                    moveTo(size.width * 0.28f, size.height * 0.52f)
                    lineTo(size.width * 0.44f, size.height * 0.68f)
                    lineTo(size.width * 0.72f, size.height * 0.36f)
                }
                drawPath(p, iconColor, style = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        Text(
            text = message,
            style = TextStyle(
                color = if (isError) DangerTextColor else LeafGreenDarkColors.TextPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun SheetDragHandle() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(38.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(LeafGreenDarkColors.TextSecondary.copy(alpha = 0.45f)),
        )
    }
}

@Composable
private fun DialogSecondaryPillButton(
    label: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .height(38.dp)
            .clip(CircleShape)
            .background(DialogBoxBgColor)
            .border(1.dp, DialogSubtleBorder, CircleShape)
            .clickable(interaction, null, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = LeafGreenDarkColors.TextSecondary,
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
    }
}

@Composable
private fun DialogPrimaryPillButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .height(38.dp)
            .clip(CircleShape)
            .background(if (enabled) LeafGreenDarkColors.SurfaceContainer else DialogDisabledBg)
            .border(
                width = 1.dp,
                color = if (enabled) LeafGreenDarkColors.PrimaryGreen else DialogSubtleBorder,
                shape = CircleShape,
            )
            .clickable(interaction, null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = if (enabled) LeafGreenDarkColors.CommandHighlight else DialogDisabledText,
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
    }
}
