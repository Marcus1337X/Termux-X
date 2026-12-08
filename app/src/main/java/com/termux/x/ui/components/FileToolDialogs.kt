package com.termux.x.ui.components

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.termux.x.ui.model.DirectoryPickerPurpose
import com.termux.x.ui.model.FileEntryType
import com.termux.x.ui.model.FileNode
import com.termux.x.ui.model.FileToolMockData
import com.termux.x.ui.model.FileToolSection
import com.termux.x.ui.theme.LeafGreenDarkColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 1. 「路径」自适应底部弹窗：
 * 展示真实绝对路径（支持换行与长按选中），复制按钮写入剪贴板并保留当前选中态。
 */
@Composable
fun FilePathDialog(
    absolutePath: String,
    onDismiss: () -> Unit,
    onCopied: () -> Unit,
) {
    val clipboardManager = LocalClipboardManager.current

    AdaptiveBottomSheet(onDismiss = onDismiss) { requestDismiss ->
        SheetTitleHeader(title = "路径")

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(UnifiedSheetTokens.CardShape)
                .background(UnifiedSheetTokens.InnerCardBg)
                .border(1.dp, UnifiedSheetTokens.SubtleBorder, UnifiedSheetTokens.CardShape)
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

        SheetDualActionButtons(
            confirmLabel = "复制",
            onCancel = requestDismiss,
            onConfirm = {
                clipboardManager.setText(AnnotatedString(absolutePath))
                onCopied()
            },
        )
    }
}

/**
 * 2. 「命名」自适应底部弹窗：
 * - 常规文件默认仅选中主名保留扩展名未选中；目录/项目/无扩展名文件默认全选；
 * - 名称未变、非法或同目录重名时禁用「确定」并就地展示提示。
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
    var attemptedSubmit by remember(node.id) { mutableStateOf(false) }

    val rawInput = fieldValue.text
    val trimmedInput = rawInput.trim()
    val unchanged = rawInput == node.name
    val suffixViolationMsg = when {
        trimmedInput.isEmpty() || unchanged -> null
        !node.isDirectory && !FileToolMockData.hasValidFileExtension(trimmedInput) -> "名称必须带有后缀"
        node.type == FileEntryType.ProjectFolder && trimmedInput.contains('.') -> "名称不能带有后缀"
        else -> null
    }
    val immediateError = remember(rawInput, trimmedInput, node.name, siblingNames) {
        if (trimmedInput.isEmpty() || unchanged) {
            null
        } else {
            val baseErr = FileToolMockData.validateSingleEntryName(rawInput)
            when {
                baseErr != null -> baseErr
                rawInput in siblingNames -> "名称已存在"
                else -> null
            }
        }
    }
    val validationError = immediateError ?: if (attemptedSubmit) suffixViolationMsg else null
    val canConfirm = trimmedInput.isNotEmpty() && !unchanged && immediateError == null && !(attemptedSubmit && suffixViolationMsg != null)

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val view = LocalView.current

    LaunchedEffect(Unit) {
        onRequestShowImeWindowMode()
        runCatching { focusRequester.requestFocus() }
        withFrameNanos { }
        keyboardController?.show()
        ViewCompat.getWindowInsetsController(view)?.show(WindowInsetsCompat.Type.ime())
    }

    fun hideIme() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    fun submit() {
        if (trimmedInput.isEmpty() || unchanged || immediateError != null) return
        if (suffixViolationMsg != null) {
            attemptedSubmit = true
            return
        }
        hideIme()
        onConfirm(rawInput)
    }

    AdaptiveBottomSheet(
        onDismiss = onDismiss,
        onBeforeDismiss = ::hideIme,
    ) { requestDismiss ->
        SheetTitleHeader(title = "命名")

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(UnifiedSheetTokens.InputHeight)
                .clip(UnifiedSheetTokens.InputShape)
                .background(LeafGreenDarkColors.InputBackground)
                .border(
                    width = 1.dp,
                    color = if (validationError != null) {
                        UnifiedSheetTokens.DangerAccent.copy(alpha = 0.85f)
                    } else {
                        LeafGreenDarkColors.InputBorder
                    },
                    shape = UnifiedSheetTokens.InputShape,
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (rawInput.isEmpty()) {
                Text(
                    text = when (node.type) {
                        FileEntryType.ProjectFolder -> "输入项目名称"
                        FileEntryType.Folder -> "输入目录名称"
                        FileEntryType.File -> "输入文件名称"
                    },
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
            BasicTextField(
                value = fieldValue,
                onValueChange = {
                    fieldValue = it
                    attemptedSubmit = false
                },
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
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
        }

        if (validationError != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = validationError,
                style = TextStyle(
                    color = UnifiedSheetTokens.DangerAccent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.5.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        SheetDualActionButtons(
            confirmLabel = "确定",
            confirmEnabled = canConfirm,
            onCancel = requestDismiss,
            onConfirm = { submit() },
        )
    }
}

/**
 * 3. 「属性」固定半屏底部弹窗：
 * 与键盘设置、会话管理、目录选择器统一高度与视觉规范，目录大小异步统计展示「计算中…」。
 */
@Composable
fun FilePropertiesSheet(
    node: FileNode,
    absolutePath: String,
    onCopyPath: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val clipboardManager = LocalClipboardManager.current
    var pathCopiedVersion by remember { mutableIntStateOf(0) }
    var showCopiedHint by remember { mutableStateOf(false) }

    LaunchedEffect(pathCopiedVersion) {
        if (pathCopiedVersion > 0) {
            showCopiedHint = true
            delay(1500L)
            showCopiedHint = false
        }
    }

    val unifiedHeight = rememberUnifiedSheetHeight()
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val dismissThresholdPx = with(density) { 88.dp.toPx() }
    var sheetHeightPx by remember {
        mutableIntStateOf(with(density) { unifiedHeight.toPx().toInt() })
    }
    val offsetY = remember { Animatable(with(density) { unifiedHeight.toPx() }) }
    var isClosing by remember { mutableStateOf(false) }

    val sizeDisplay = remember(node.id, node.children.size, node.knownChildCount, node.childrenUnlisted, node.sizeBytes, node.sizeText) {
        node.displaySize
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
    val scrimInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }
    val iconBoxShape = remember { RoundedCornerShape(12.dp) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val alpha = (1f - (offsetY.value / sheetHeightPx.toFloat().coerceAtLeast(1f)))
                    .coerceIn(0f, 1f) * 0.60f
                drawRect(Color.Black.copy(alpha = alpha))
            }
            .clickable(scrimInteraction, null, onClick = { animateDismiss() }),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(unifiedHeight)
                .onSizeChanged { if (it.height > 0) sheetHeightPx = it.height }
                .graphicsLayer { translationY = offsetY.value }
                .tactileSurface(
                    shape = UnifiedSheetTokens.SheetShape,
                    topColor = LeafGreenDarkColors.SheetTopHighlight,
                    bottomColor = UnifiedSheetTokens.Background,
                    elevation = 16.dp,
                )
                .nestedScroll(nestedScroll)
                .draggable(dragState, Orientation.Vertical, onDragStopped = { settleDrag(it) })
                .clickable(sheetInteraction, null, onClick = {})
                .navigationBarsPadding()
                .padding(
                    start = UnifiedSheetTokens.HorizontalPadding,
                    end = UnifiedSheetTokens.HorizontalPadding,
                    top = 10.dp,
                    bottom = 16.dp,
                ),
        ) {
            UnifiedSheetDragHandle()
            Spacer(modifier = Modifier.height(8.dp))

            SheetTitleHeader(title = "属性")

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
                        .border(1.dp, UnifiedSheetTokens.SubtleBorder, iconBoxShape),
                    contentAlignment = Alignment.Center,
                ) {
                    when (node.type) {
                        FileEntryType.Folder -> FileFolderIcon(LeafGreenDarkColors.AccentAmber, Modifier.size(24.dp))
                        FileEntryType.ProjectFolder -> ProjectFolderIcon(LeafGreenDarkColors.AccentPurple, Modifier.size(24.dp))
                        FileEntryType.File -> FileDocumentIcon(LeafGreenDarkColors.AccentCyan, Modifier.size(24.dp))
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

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                PropertyKeyValueRow("类型", node.typeLabel)
                PropertyDivider()
                PropertyKeyValueRow(if (node.isDirectory) "包含" else "大小", sizeDisplay)
                PropertyDivider()
                val modifiedTime = remember(node.modifiedAtMs, node.modifiedTime) { node.fullModifiedTime }
                PropertyKeyValueRow("修改时间", modifiedTime)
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
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(UnifiedSheetTokens.CardShape)
                        .background(UnifiedSheetTokens.InnerCardBg)
                        .border(1.dp, UnifiedSheetTokens.SubtleBorder, UnifiedSheetTokens.CardShape)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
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
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        val copyBtnShape = remember { RoundedCornerShape(9.dp) }
                        val copyInteraction = remember { MutableInteractionSource() }
                        val accent = if (showCopiedHint) {
                            LeafGreenDarkColors.AccentGreen
                        } else {
                            LeafGreenDarkColors.AccentBlue
                        }
                        Row(
                            modifier = Modifier
                                .height(30.dp)
                                .clip(copyBtnShape)
                                .background(accent.copy(alpha = 0.14f))
                                .border(0.85.dp, accent.copy(alpha = 0.65f), copyBtnShape)
                                .clickable(copyInteraction, null) {
                                    clipboardManager.setText(AnnotatedString(absolutePath))
                                    pathCopiedVersion++
                                    onCopyPath()
                                }
                                .padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            OpCopyIcon(
                                color = accent,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = if (showCopiedHint) "已复制" else "复制",
                                style = TextStyle(
                                    color = accent,
                                    fontFamily = LeafGreenDarkColors.UiFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            Spacer(modifier = Modifier.height(10.dp))

            SheetSingleActionButton(
                label = "关闭",
                onClick = { animateDismiss() },
            )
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
 * 4. 「删除」自适应底部确认弹窗：
 * 区分单选与多选文案、目录包含内容警示，底部统一双按钮（危险红确认）。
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
        !isSingle -> "删除所选项"
        selectedNodes.first().type == FileEntryType.ProjectFolder -> "删除项目"
        selectedNodes.first().isDirectory -> "删除目录"
        else -> "删除文件"
    }
    val boldEmphasis = SpanStyle(
        color = LeafGreenDarkColors.TextPrimary,
        fontWeight = FontWeight.Bold,
    )
    val mainPrompt = remember(selectedNodes) {
        buildAnnotatedString {
            if (isSingle) {
                append("确定删除「")
                withStyle(boldEmphasis) {
                    append(selectedNodes.first().name)
                }
                append("」？")
            } else {
                append("确定删除选中的 ")
                withStyle(boldEmphasis) {
                    append("${selectedNodes.size}")
                }
                append(" 项？")
            }
        }
    }
    val warningDesc = if (hasDirectory) {
        "目录及其内容也将被删除，无法恢复。"
    } else {
        "删除后无法恢复。"
    }

    AdaptiveBottomSheet(onDismiss = onDismiss) { requestDismiss ->
        SheetTitleHeader(title = title)

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = mainPrompt,
            style = TextStyle(
                color = LeafGreenDarkColors.TextSecondary,
                fontFamily = LeafGreenDarkColors.UiFontFamily,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = warningDesc,
            style = TextStyle(
                color = LeafGreenDarkColors.TextSecondary,
                fontFamily = LeafGreenDarkColors.UiFontFamily,
                fontSize = 12.5.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )

        if (blockedReason != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = blockedReason,
                style = TextStyle(
                    color = UnifiedSheetTokens.DangerAccent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        SheetDualActionButtons(
            confirmLabel = "删除",
            confirmEnabled = blockedReason == null,
            isDanger = true,
            onCancel = requestDismiss,
            onConfirm = onConfirmDelete,
        )
    }
}

/**
 * 5. 「压缩」自适应底部弹窗：
 * 默认名称（单选主名 / 多选「压缩包」），右侧固定 .zip 且仅追加一次后缀；
 * 自上而下提供「保存至指定目录内」「保存至当前目录内」与统一全宽「取消」按钮。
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

    fun hideIme() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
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
        if (normalizedBase.isEmpty()) null else FileToolMockData.validateSingleEntryName(normalizedBase)
    }
    val finalZipName = "$normalizedBase.zip"
    val canSaveToSpecified = normalizedBase.isNotEmpty() && nameError == null && !isExecuting
    val canSaveToCurrent = normalizedBase.isNotEmpty() && nameError == null && currentDirError == null && !isExecuting

    AdaptiveBottomSheet(
        onDismiss = onDismiss,
        dismissEnabled = !isExecuting,
        onBeforeDismiss = ::hideIme,
    ) { requestDismiss ->
        SheetTitleHeader(
            title = "压缩",
            trailingText = "已选 $selectedCount 项",
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(UnifiedSheetTokens.InputHeight)
                .clip(UnifiedSheetTokens.InputShape)
                .background(LeafGreenDarkColors.InputBackground)
                .border(
                    width = 1.dp,
                    color = if (nameError != null) {
                        UnifiedSheetTokens.DangerAccent.copy(alpha = 0.85f)
                    } else {
                        LeafGreenDarkColors.InputBorder
                    },
                    shape = UnifiedSheetTokens.InputShape,
                )
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (archiveBaseName.isEmpty()) {
                    Text(
                        text = "输入压缩包名称",
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
                BasicTextField(
                    value = archiveBaseName,
                    onValueChange = onArchiveBaseNameChange,
                    modifier = Modifier.fillMaxWidth(),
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
            }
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
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = feedbackText,
                style = TextStyle(
                    color = UnifiedSheetTokens.DangerAccent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.5.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 入口一（置顶常用）：保存至当前目录内
        val currentInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(UnifiedSheetTokens.CardShape)
                .background(
                    if (canSaveToCurrent) LeafGreenDarkColors.SurfaceContainer else UnifiedSheetTokens.DisabledBg,
                )
                .border(
                    width = 1.dp,
                    color = if (canSaveToCurrent) {
                        LeafGreenDarkColors.PrimaryGreen
                    } else {
                        UnifiedSheetTokens.SubtleBorder
                    },
                    shape = UnifiedSheetTokens.CardShape,
                )
                .clickable(
                    interactionSource = currentInteraction,
                    indication = null,
                    enabled = canSaveToCurrent,
                ) {
                    hideIme()
                    onSaveInCurrentDirectory(finalZipName)
                }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FileFolderIcon(
                color = if (canSaveToCurrent) LeafGreenDarkColors.CommandHighlight else UnifiedSheetTokens.DisabledText,
                modifier = Modifier.size(19.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (isExecuting) "压缩中…" else "保存至当前目录内",
                style = TextStyle(
                    color = if (canSaveToCurrent) LeafGreenDarkColors.CommandHighlight else UnifiedSheetTokens.DisabledText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 入口二（置底）：保存至指定目录内
        val specifiedInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(UnifiedSheetTokens.CardShape)
                .background(
                    if (canSaveToSpecified) UnifiedSheetTokens.InnerCardBg else UnifiedSheetTokens.DisabledBg,
                )
                .border(
                    width = 1.dp,
                    color = if (canSaveToSpecified) {
                        UnifiedSheetTokens.SubtleBorder
                    } else {
                        UnifiedSheetTokens.SubtleBorder.copy(alpha = 0.5f)
                    },
                    shape = UnifiedSheetTokens.CardShape,
                )
                .clickable(
                    interactionSource = specifiedInteraction,
                    indication = null,
                    enabled = canSaveToSpecified,
                ) {
                    hideIme()
                    onChooseTargetDirectory(finalZipName)
                }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FileFolderIcon(
                color = if (canSaveToSpecified) LeafGreenDarkColors.CommandHighlight else UnifiedSheetTokens.DisabledText,
                modifier = Modifier.size(19.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "保存至指定目录内",
                modifier = Modifier.weight(1f),
                style = TextStyle(
                    color = if (canSaveToSpecified) LeafGreenDarkColors.CommandHighlight else UnifiedSheetTokens.DisabledText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
            ChevronRightSmallIcon(
                color = if (canSaveToSpecified) LeafGreenDarkColors.CommandHighlight else UnifiedSheetTokens.DisabledText,
                modifier = Modifier.size(15.dp),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        SheetSingleActionButton(
            label = "取消",
            isPrimary = false,
            enabled = !isExecuting,
            onClick = requestDismiss,
        )
    }
}

/**
 * 5b. 「解压」自适应底部弹窗：
 * 默认解压目录名取自压缩包主名，与「压缩」保持一致：
 * 「保存至当前目录内」置顶常用，「保存至指定目录内」置底，底部统一全宽「取消」按钮。
 */
@Composable
fun FileExtractDialog(
    archiveName: String,
    outputFolderName: String,
    onOutputFolderNameChange: (String) -> Unit,
    currentDirError: String?,
    isExecuting: Boolean,
    onRequestShowImeWindowMode: () -> Unit,
    onExtractToCurrentDirectory: (folderName: String) -> Unit,
    onChooseTargetDirectory: (folderName: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        onRequestShowImeWindowMode()
    }

    fun hideIme() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    val trimmed = outputFolderName.trim()
    val nameError = remember(trimmed) {
        if (trimmed.isEmpty()) null else FileToolMockData.validateSingleEntryName(trimmed)
    }
    val canExtractToCurrent = trimmed.isNotEmpty() && nameError == null && currentDirError == null && !isExecuting
    val canExtractToSpecified = trimmed.isNotEmpty() && nameError == null && !isExecuting

    AdaptiveBottomSheet(
        onDismiss = onDismiss,
        dismissEnabled = !isExecuting,
        onBeforeDismiss = ::hideIme,
    ) { requestDismiss ->
        SheetTitleHeader(
            title = "解压",
            trailingText = archiveName,
        )

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(UnifiedSheetTokens.InputHeight)
                .clip(UnifiedSheetTokens.InputShape)
                .background(LeafGreenDarkColors.InputBackground)
                .border(
                    width = 1.dp,
                    color = if (nameError != null) {
                        UnifiedSheetTokens.DangerAccent.copy(alpha = 0.85f)
                    } else {
                        LeafGreenDarkColors.InputBorder
                    },
                    shape = UnifiedSheetTokens.InputShape,
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (outputFolderName.isEmpty()) {
                Text(
                    text = "输入解压目录名称",
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
            BasicTextField(
                value = outputFolderName,
                onValueChange = onOutputFolderNameChange,
                modifier = Modifier.fillMaxWidth(),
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
        }

        val feedbackText = nameError ?: currentDirError
        if (feedbackText != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = feedbackText,
                style = TextStyle(
                    color = UnifiedSheetTokens.DangerAccent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.5.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 入口一（置顶常用）：保存至当前目录内
        val currentInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(UnifiedSheetTokens.CardShape)
                .background(
                    if (canExtractToCurrent) LeafGreenDarkColors.SurfaceContainer else UnifiedSheetTokens.DisabledBg,
                )
                .border(
                    width = 1.dp,
                    color = if (canExtractToCurrent) {
                        LeafGreenDarkColors.PrimaryGreen
                    } else {
                        UnifiedSheetTokens.SubtleBorder
                    },
                    shape = UnifiedSheetTokens.CardShape,
                )
                .clickable(
                    interactionSource = currentInteraction,
                    indication = null,
                    enabled = canExtractToCurrent,
                ) {
                    hideIme()
                    onExtractToCurrentDirectory(trimmed)
                }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FileFolderIcon(
                color = if (canExtractToCurrent) LeafGreenDarkColors.CommandHighlight else UnifiedSheetTokens.DisabledText,
                modifier = Modifier.size(19.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (isExecuting) "解压中…" else "保存至当前目录内",
                style = TextStyle(
                    color = if (canExtractToCurrent) LeafGreenDarkColors.CommandHighlight else UnifiedSheetTokens.DisabledText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 入口二（置底）：保存至指定目录内
        val specifiedInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(UnifiedSheetTokens.CardShape)
                .background(
                    if (canExtractToSpecified) UnifiedSheetTokens.InnerCardBg else UnifiedSheetTokens.DisabledBg,
                )
                .border(
                    width = 1.dp,
                    color = if (canExtractToSpecified) {
                        UnifiedSheetTokens.SubtleBorder
                    } else {
                        UnifiedSheetTokens.SubtleBorder.copy(alpha = 0.5f)
                    },
                    shape = UnifiedSheetTokens.CardShape,
                )
                .clickable(
                    interactionSource = specifiedInteraction,
                    indication = null,
                    enabled = canExtractToSpecified,
                ) {
                    hideIme()
                    onChooseTargetDirectory(trimmed)
                }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FileFolderIcon(
                color = if (canExtractToSpecified) LeafGreenDarkColors.CommandHighlight else UnifiedSheetTokens.DisabledText,
                modifier = Modifier.size(19.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "保存至指定目录内",
                modifier = Modifier.weight(1f),
                style = TextStyle(
                    color = if (canExtractToSpecified) LeafGreenDarkColors.CommandHighlight else UnifiedSheetTokens.DisabledText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
            ChevronRightSmallIcon(
                color = if (canExtractToSpecified) LeafGreenDarkColors.CommandHighlight else UnifiedSheetTokens.DisabledText,
                modifier = Modifier.size(15.dp),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        SheetSingleActionButton(
            label = "取消",
            isPrimary = false,
            enabled = !isExecuting,
            onClick = requestDismiss,
        )
    }
}

/**
 * 6. 复制 / 移动 / 压缩指定目录 共用固定半屏「目录」选择器：
 * - 路径栏直接复用目录主界面的 FilePathBar（图标、样式、点击返回上一级交互完全一致）；
 * - 返回根目录、返回上一级、新建三个快捷圆形图标移至列表下方、主按钮栏正上方右侧，
 *   直接复用 FileQuickNavIconRow，与目录主界面底部右侧操作热区与直觉完全统一。
 */
@Composable
fun TargetDirectoryPickerSheet(
    purpose: DirectoryPickerPurpose,
    filesRevision: Int,
    loadDirectory: suspend (List<String>) -> List<FileNode>,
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

    var allEntriesInCurrent by remember { mutableStateOf<List<FileNode>>(emptyList()) }
    var isLoadingCurrent by remember { mutableStateOf(true) }
    LaunchedEffect(currentSegments, filesRevision) {
        isLoadingCurrent = true
        allEntriesInCurrent = loadDirectory(currentSegments)
        isLoadingCurrent = false
    }

    val subDirectories = remember(allEntriesInCurrent, currentSegments) {
        val isRoot = currentSegments.isEmpty()
        allEntriesInCurrent.filter { node ->
            node.isDirectory && !(isRoot && node.name == FileToolMockData.PROJECT_STORAGE_DIR_NAME)
        }
    }
    val displayPath = remember(currentSegments) {
        FileToolMockData.toDisplayPath(currentSegments)
    }
    val inSubDirectory = currentSegments.isNotEmpty()
    val pathBarSection = remember(currentSegments) {
        if (currentSegments.firstOrNull() == FileToolMockData.PROJECT_STORAGE_DIR_NAME) {
            FileToolSection.Project
        } else {
            FileToolSection.Directory
        }
    }

    val validationError = remember(
        purpose,
        allEntriesInCurrent,
        sourceParentSegments,
        sourceNodes,
        currentSegments,
        archiveFileName,
    ) {
        FileToolMockData.validateTransferTargetEntries(
            purpose = purpose,
            targetEntries = allEntriesInCurrent,
            sourceParentSegments = sourceParentSegments,
            sourceNodes = sourceNodes,
            targetSegments = currentSegments,
            archiveFileName = archiveFileName,
        )
    }
    val canConfirm = validationError == null && !isExecuting && !isLoadingCurrent

    val actionHeaderRight = when (purpose) {
        DirectoryPickerPurpose.Copy -> "复制 ${sourceNodes.size} 项"
        DirectoryPickerPurpose.Move -> "移动 ${sourceNodes.size} 项"
        DirectoryPickerPurpose.Compress -> "保存压缩包"
        DirectoryPickerPurpose.Extract -> "保存解压文件"
    }
    val confirmButtonText = when {
        isExecuting && purpose == DirectoryPickerPurpose.Copy -> "复制中…"
        isExecuting && purpose == DirectoryPickerPurpose.Move -> "移动中…"
        isExecuting && purpose == DirectoryPickerPurpose.Compress -> "压缩中…"
        isExecuting && purpose == DirectoryPickerPurpose.Extract -> "解压中…"
        purpose == DirectoryPickerPurpose.Copy -> "确认粘贴"
        purpose == DirectoryPickerPurpose.Move -> "确认移动"
        purpose == DirectoryPickerPurpose.Extract -> "确认解压"
        else -> "确认保存"
    }

    val scrimInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val alpha = (1f - (offsetY.value / sheetHeightPx.toFloat().coerceAtLeast(1f)))
                    .coerceIn(0f, 1f) * 0.60f
                drawRect(Color.Black.copy(alpha = alpha))
            }
            .clickable(scrimInteraction, null, enabled = !isExecuting, onClick = { animateDismiss() }),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(unifiedHeight)
                .onSizeChanged { if (it.height > 0) sheetHeightPx = it.height }
                .graphicsLayer { translationY = offsetY.value }
                .tactileSurface(
                    shape = UnifiedSheetTokens.SheetShape,
                    topColor = LeafGreenDarkColors.SheetTopHighlight,
                    bottomColor = UnifiedSheetTokens.Background,
                    elevation = 16.dp,
                )
                .nestedScroll(nestedScroll)
                .draggable(dragState, Orientation.Vertical, onDragStopped = { settleDrag(it) })
                .clickable(sheetInteraction, null, onClick = {})
                .navigationBarsPadding()
                .padding(
                    start = UnifiedSheetTokens.HorizontalPadding,
                    end = UnifiedSheetTokens.HorizontalPadding,
                    top = 10.dp,
                    bottom = 16.dp,
                ),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                UnifiedSheetDragHandle()
                Spacer(modifier = Modifier.height(8.dp))

                SheetTitleHeader(
                    title = "目录",
                    trailingText = actionHeaderRight,
                )

                Spacer(modifier = Modifier.height(10.dp))

                // 路径栏：直接复用目录主界面的 FilePathBar（与下方目录项共享 14dp + 34dp 图标垂直基准轴）
                FilePathBar(
                    section = pathBarSection,
                    displayPath = displayPath,
                    canNavigateUp = inSubDirectory,
                    inElevatedSurface = true,
                    onClick = {
                        if (!isExecuting && inSubDirectory) {
                            currentSegments = currentSegments.dropLast(1)
                        }
                    },
                )

                Spacer(modifier = Modifier.height(12.dp))

                // 目录列表区（根目录始终置顶专属入口「项目存储」，不暴露底层 project-storage 目录项）
                val showPinnedProjectStorage = !inSubDirectory
                if (!showPinnedProjectStorage && subDirectories.isEmpty()) {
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
                        if (showPinnedProjectStorage) {
                            item(key = "pinned_project_storage_entry") {
                                val pinnedInteraction = remember { MutableInteractionSource() }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .clip(UnifiedSheetTokens.CardShape)
                                        .background(LeafGreenDarkColors.SurfaceTopHighlight.copy(alpha = 0.72f))
                                        .border(
                                            width = 1.dp,
                                            color = LeafGreenDarkColors.AccentPurple.copy(alpha = 0.55f),
                                            shape = UnifiedSheetTokens.CardShape,
                                        )
                                        .clickable(pinnedInteraction, null, enabled = !isExecuting) {
                                            currentSegments = listOf(FileToolMockData.PROJECT_STORAGE_DIR_NAME)
                                        }
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SquircleIconBadge(
                                        tintColor = LeafGreenDarkColors.AccentPurple,
                                        size = 34.dp,
                                        cornerRadius = 10.dp,
                                    ) {
                                        ProjectFolderIcon(
                                            color = LeafGreenDarkColors.AccentPurple,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "项目存储",
                                        modifier = Modifier.weight(1f),
                                        style = TextStyle(
                                            color = LeafGreenDarkColors.TextPrimary,
                                            fontFamily = LeafGreenDarkColors.UiFontFamily,
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    ChevronRightSmallIcon(
                                        color = LeafGreenDarkColors.AccentPurple,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                        items(
                            items = subDirectories,
                            key = { it.id },
                        ) { dirNode ->
                            val rowInteraction = remember { MutableInteractionSource() }
                            val dirBadgeTint = if (dirNode.type == FileEntryType.ProjectFolder) {
                                LeafGreenDarkColors.AccentPurple
                            } else {
                                LeafGreenDarkColors.AccentAmber
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .clip(UnifiedSheetTokens.CardShape)
                                    .background(LeafGreenDarkColors.SurfaceTopHighlight.copy(alpha = 0.55f))
                                    .border(0.85.dp, UnifiedSheetTokens.SubtleBorder, UnifiedSheetTokens.CardShape)
                                    .clickable(rowInteraction, null, enabled = !isExecuting) {
                                        currentSegments = currentSegments + dirNode.name
                                    }
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SquircleIconBadge(
                                    tintColor = dirBadgeTint,
                                    size = 34.dp,
                                    cornerRadius = 10.dp,
                                ) {
                                    if (dirNode.type == FileEntryType.ProjectFolder) {
                                        ProjectFolderIcon(
                                            color = LeafGreenDarkColors.AccentPurple,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    } else {
                                        FileFolderIcon(
                                            color = LeafGreenDarkColors.AccentAmber,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = dirNode.name,
                                    modifier = Modifier.weight(1f),
                                    style = TextStyle(
                                        color = LeafGreenDarkColors.TextPrimary,
                                        fontFamily = LeafGreenDarkColors.UiFontFamily,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                ChevronRightSmallIcon(
                                    color = LeafGreenDarkColors.TextMuted,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // 底部快捷控制行（位于确认按钮正上方，左侧展示校验提示，右侧复用主界面同款快捷图标行）
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (validationError != null) {
                            Text(
                                text = validationError,
                                style = TextStyle(
                                    color = UnifiedSheetTokens.DangerAccent,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    FileQuickNavIconRow(
                        inSubDirectory = inSubDirectory,
                        enabled = !isExecuting,
                        onReturnRootClick = { currentSegments = emptyList() },
                        onReturnUpClick = { currentSegments = currentSegments.dropLast(1) },
                        onCreateClick = { showNewFolderDialog = true },
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 底部统一双按钮栏：左「取消」，右「确认粘贴 / 确认移动 / 确认保存」
                SheetDualActionButtons(
                    confirmLabel = confirmButtonText,
                    cancelEnabled = !isExecuting,
                    confirmEnabled = canConfirm,
                    onCancel = { animateDismiss() },
                    onConfirm = {
                        isExecuting = true
                        onConfirmTarget(currentSegments)
                    },
                )
            }

            // 面板内轻提示（如「已新建文件夹」）
            AnimatedVisibility(
                visible = localToast != null,
                enter = fadeIn(tween(140)),
                exit = fadeOut(tween(180)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 108.dp),
            ) {
                FileActionToastPill(message = localToast.orEmpty())
            }
        }

        // 目录选择器内二级自适应底部弹窗：「新建文件夹 / 新建项目目录」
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
                    localToast = "已新建目录"
                    localToastVersion++
                },
            )
        }
    }
}

/**
 * 目录选择器内「新建文件夹 / 新建项目目录」自适应底部弹窗。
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
    var attemptedSubmit by remember { mutableStateOf(false) }

    val trimmed = nameText.trim()
    val hasSuffixViolation = isProjectRoot && trimmed.isNotEmpty() && trimmed.contains('.')
    val immediateError = remember(trimmed, existingNames) {
        if (trimmed.isEmpty()) {
            null
        } else {
            val baseErr = FileToolMockData.validateSingleEntryName(trimmed)
            when {
                baseErr != null -> baseErr
                trimmed in existingNames -> "名称已存在"
                else -> null
            }
        }
    }
    val errorMsg = immediateError ?: if (attemptedSubmit && hasSuffixViolation) "名称不能带有后缀" else null
    val canConfirm = trimmed.isNotEmpty() && immediateError == null && !(attemptedSubmit && hasSuffixViolation)

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val view = LocalView.current

    LaunchedEffect(Unit) {
        onRequestShowImeWindowMode()
        runCatching { focusRequester.requestFocus() }
        withFrameNanos { }
        keyboardController?.show()
        ViewCompat.getWindowInsetsController(view)?.show(WindowInsetsCompat.Type.ime())
    }

    fun hideIme() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    fun submit() {
        if (trimmed.isEmpty() || immediateError != null) return
        if (hasSuffixViolation) {
            attemptedSubmit = true
            return
        }
        hideIme()
        onConfirm(trimmed)
    }

    AdaptiveBottomSheet(
        onDismiss = onDismiss,
        handleBack = false,
        onBeforeDismiss = ::hideIme,
    ) { requestDismiss ->
        SheetTitleHeader(title = "新建")

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(UnifiedSheetTokens.InputHeight)
                .clip(UnifiedSheetTokens.InputShape)
                .background(LeafGreenDarkColors.InputBackground)
                .border(
                    width = 1.dp,
                    color = if (errorMsg != null) {
                        UnifiedSheetTokens.DangerAccent.copy(alpha = 0.85f)
                    } else {
                        LeafGreenDarkColors.InputBorder
                    },
                    shape = UnifiedSheetTokens.InputShape,
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (nameText.isEmpty()) {
                Text(
                    text = if (isProjectRoot) "输入项目名称" else "输入目录名称",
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
                onValueChange = {
                    nameText = it
                    attemptedSubmit = false
                },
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
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
        }

        if (errorMsg != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = errorMsg,
                style = TextStyle(
                    color = UnifiedSheetTokens.DangerAccent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.5.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        SheetDualActionButtons(
            confirmLabel = "创建",
            confirmEnabled = canConfirm,
            onCancel = requestDismiss,
            onConfirm = { submit() },
        )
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
    val bgColor = if (isError) UnifiedSheetTokens.DangerFill else LeafGreenDarkColors.SurfaceContainer
    val borderColor = if (isError) UnifiedSheetTokens.DangerBorder else UnifiedSheetTokens.SubtleBorder
    val iconColor = if (isError) UnifiedSheetTokens.DangerAccent else LeafGreenDarkColors.AccentGreen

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
                drawLine(
                    iconColor,
                    Offset(size.width * 0.5f, size.height * 0.28f),
                    Offset(size.width * 0.5f, size.height * 0.56f),
                    strokePx,
                    StrokeCap.Round,
                )
                drawCircle(
                    iconColor,
                    radius = strokePx * 0.65f,
                    center = Offset(size.width * 0.5f, size.height * 0.72f),
                )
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
                color = if (isError) UnifiedSheetTokens.DangerAccent else LeafGreenDarkColors.TextPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            maxLines = 1,
        )
    }
}
