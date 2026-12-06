package com.termux.x.ui.editor

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.termux.x.ui.components.AdaptiveBottomSheet
import com.termux.x.ui.components.FileActionToastPill
import com.termux.x.ui.components.SheetDualActionButtons
import com.termux.x.ui.components.SheetSingleActionButton
import com.termux.x.ui.components.SheetTitleHeader
import com.termux.x.ui.components.UnifiedSheetTokens
import com.termux.x.ui.model.EditorPreferences
import com.termux.x.ui.theme.LeafGreenDarkColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 全屏原生代码 / 便签编辑器（文件管理器与便签工具共用）：
 * - 纯原生单遍语法高亮 + 行号槽 + 自动缩进 + 括号闭合 + 本地词汇补全；
 * - O(1) 版本号脏状态检测 + 带合并窗口的撤销重做；
 * - 内置 Markdown 原生预览与 HTML / JS 控制台实时预览。
 */
@Composable
fun CodeEditorOverlay(
    documentId: String,
    fileName: String,
    initialContent: String,
    editorPrefs: EditorPreferences,
    onRequestShowImeWindowMode: () -> Unit,
    onLockImeHidden: () -> Unit,
    onSave: (String) -> Unit,
    onClose: () -> Unit,
) {
    val language = remember(fileName) { CodeLanguageDetector.detect(fileName) }
    val previewKind = remember(fileName) { CodeLanguageDetector.previewKind(fileName) }

    var fieldValue by remember(documentId) {
        mutableStateOf(TextFieldValue(text = initialContent, selection = TextRange(0)))
    }
    val undoManager = remember(documentId) { EditorUndoManager(fieldValue) }
    var docVersion by remember(documentId) { mutableIntStateOf(0) }
    var savedVersion by remember(documentId) { mutableIntStateOf(0) }
    var undoAvailable by remember(documentId) { mutableStateOf(false) }
    var redoAvailable by remember(documentId) { mutableStateOf(false) }

    val isDirty = docVersion != savedVersion

    // 查找状态
    var showSearchBar by remember(documentId) { mutableStateOf(false) }
    var searchQuery by remember(documentId) { mutableStateOf("") }
    var activeMatchIndex by remember(documentId) { mutableIntStateOf(0) }

    // 预览与防丢确认状态
    var showPreview by remember(documentId) { mutableStateOf(false) }
    var showUnsavedConfirm by remember(documentId) { mutableStateOf(false) }
    var localToast by remember(documentId) { mutableStateOf<String?>(null) }
    var localToastVersion by remember(documentId) { mutableIntStateOf(0) }

    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val editorFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        onRequestShowImeWindowMode()
    }

    LaunchedEffect(localToastVersion) {
        if (localToastVersion > 0 && localToast != null) {
            delay(1500L)
            localToast = null
        }
    }

    fun showToast(message: String) {
        localToast = message
        localToastVersion++
    }

    val searchMatches by remember(showSearchBar, searchQuery, fieldValue.text) {
        derivedStateOf {
            if (!showSearchBar || searchQuery.isEmpty()) {
                emptyList()
            } else {
                CodeSyntaxHighlighter.findMatches(fieldValue.text, searchQuery)
            }
        }
    }
    val safeActiveMatchIndex = if (searchMatches.isEmpty()) {
        -1
    } else {
        activeMatchIndex.coerceIn(0, searchMatches.lastIndex)
    }

    val visualTransformation = remember(language, searchMatches, safeActiveMatchIndex) {
        CachedSyntaxVisualTransformation(
            language = language,
            searchMatches = searchMatches,
            activeMatchIndex = safeActiveMatchIndex,
        )
    }

    // 轻量本地词汇补全（仅在输入 2+ 字符词缀时计算）
    val completionResult: Pair<String, List<String>> by remember(fieldValue, language, editorPrefs.wordCompletion) {
        derivedStateOf {
            if (!editorPrefs.wordCompletion) {
                "" to emptyList<String>()
            } else {
                EditorSmartInput.computeLocalCompletions(fieldValue, language)
            }
        }
    }

    val lineCount by remember(fieldValue.text) {
        derivedStateOf {
            var count = 1
            for (ch in fieldValue.text) {
                if (ch == '\n') count++
            }
            count
        }
    }
    val currentLineNumber by remember(fieldValue.text, fieldValue.selection.start) {
        derivedStateOf {
            val end = fieldValue.selection.start.coerceIn(0, fieldValue.text.length)
            var line = 1
            for (i in 0 until end) {
                if (fieldValue.text[i] == '\n') line++
            }
            line
        }
    }

    fun syncUndoFlags() {
        undoAvailable = undoManager.canUndo
        redoAvailable = undoManager.canRedo
    }

    fun applyTextChange(incoming: TextFieldValue) {
        val processed = EditorSmartInput.processTextChange(
            previous = fieldValue,
            incoming = incoming,
            autoIndent = editorPrefs.autoIndent,
            autoCloseBrackets = editorPrefs.autoCloseBrackets,
        )
        val textChanged = processed.text != fieldValue.text
        if (textChanged) {
            undoManager.recordChange(processed)
            docVersion++
        }
        fieldValue = processed
        syncUndoFlags()
    }

    fun insertAtCursor(snippet: String) {
        val start = fieldValue.selection.min.coerceIn(0, fieldValue.text.length)
        val end = fieldValue.selection.max.coerceIn(start, fieldValue.text.length)
        val nextText = fieldValue.text.substring(0, start) + snippet + fieldValue.text.substring(end)
        val nextVal = TextFieldValue(
            text = nextText,
            selection = TextRange(start + snippet.length),
        )
        undoManager.recordChange(nextVal, nowMs = System.currentTimeMillis() + 500L)
        docVersion++
        fieldValue = nextVal
        syncUndoFlags()
    }

    fun performSave(silent: Boolean = false) {
        if (!isDirty) return
        onSave(fieldValue.text)
        savedVersion = docVersion
        if (!silent) showToast("已保存")
    }

    fun jumpToMatch(index: Int) {
        if (searchMatches.isEmpty()) return
        val wrapped = ((index % searchMatches.size) + searchMatches.size) % searchMatches.size
        activeMatchIndex = wrapped
        val range = searchMatches[wrapped]
        fieldValue = fieldValue.copy(selection = TextRange(range.first, range.last + 1))
        // 按目标行号粗略滚动至匹配附近
        val before = fieldValue.text.substring(0, range.first.coerceAtMost(fieldValue.text.length))
        val targetLine = before.count { it == '\n' }
        coroutineScope.launch {
            val approxPx = (targetLine * 52).coerceAtLeast(0)
            verticalScroll.animateScrollTo(approxPx.coerceAtMost(verticalScroll.maxValue))
        }
    }

    fun requestClose() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        if (isDirty) {
            showUnsavedConfirm = true
        } else {
            onLockImeHidden()
            onClose()
        }
    }

    BackHandler(enabled = true) {
        when {
            showUnsavedConfirm -> showUnsavedConfirm = false
            showPreview -> showPreview = false
            showSearchBar -> {
                showSearchBar = false
                searchQuery = ""
            }
            else -> requestClose()
        }
    }

    val editorTextStyle = remember {
        TextStyle(
            color = LeafGreenDarkColors.TextPrimary,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.5.sp,
            lineHeight = 22.sp,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LeafGreenDarkColors.EditorBarBackground),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
        ) {
            // 顶部栏：返回按钮 + 文件名/状态 + 缩进快捷按钮
            EditorTopHeader(
                fileName = fileName,
                languageName = language.displayName,
                currentLine = currentLineNumber,
                totalLines = lineCount,
                isDirty = isDirty,
                onBackClick = ::requestClose,
                onInsertTab = { insertAtCursor("  ") },
            )

            // 查找条（可展开折叠）
            AnimatedVisibility(
                visible = showSearchBar,
                enter = expandVertically(tween(160)) + fadeIn(tween(140)),
                exit = shrinkVertically(tween(150)) + fadeOut(tween(120)),
            ) {
                EditorSearchBar(
                    query = searchQuery,
                    matchCount = searchMatches.size,
                    activeIndex = safeActiveMatchIndex,
                    onQueryChange = {
                        searchQuery = it
                        activeMatchIndex = 0
                    },
                    onPrevious = { jumpToMatch(activeMatchIndex - 1) },
                    onNext = { jumpToMatch(activeMatchIndex + 1) },
                    onClose = {
                        showSearchBar = false
                        searchQuery = ""
                    },
                )
            }

            // 中部主编辑区域（One Dark 级护眼深石板灰蓝画布 + 略深一级行号槽，严格同步滚动）
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(LeafGreenDarkColors.EditorBackground)
                    .verticalScroll(verticalScroll)
                    .padding(bottom = 220.dp),
            ) {
                if (editorPrefs.showLineNumbers) {
                    val gutterText = remember(lineCount) {
                        buildString(lineCount * 4) {
                            for (i in 1..lineCount) {
                                append(i)
                                if (i < lineCount) append('\n')
                            }
                        }
                    }
                    val digits = lineCount.toString().length.coerceAtLeast(2)
                    Text(
                        text = gutterText,
                        modifier = Modifier
                            .background(LeafGreenDarkColors.EditorGutterBackground)
                            .widthIn(min = (digits * 9 + 18).dp)
                            .padding(start = 8.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextSecondary.copy(alpha = 0.62f),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.5.sp,
                            lineHeight = 22.sp,
                            textAlign = TextAlign.End,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height((lineCount * 22 + 36).dp)
                            .background(LeafGreenDarkColors.SurfaceBorder.copy(alpha = 0.65f)),
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (!editorPrefs.wordWrap) {
                                Modifier.horizontalScroll(horizontalScroll)
                            } else {
                                Modifier
                            },
                        )
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                ) {
                    if (fieldValue.text.isEmpty()) {
                        Text(
                            text = "在此输入内容…",
                            style = editorTextStyle.copy(
                                color = LeafGreenDarkColors.TextSecondary.copy(alpha = 0.55f),
                            ),
                        )
                    }
                    BasicTextField(
                        value = fieldValue,
                        onValueChange = ::applyTextChange,
                        modifier = Modifier
                            .then(
                                if (editorPrefs.wordWrap) {
                                    Modifier.fillMaxWidth()
                                } else {
                                    Modifier.widthIn(min = 340.dp)
                                },
                            )
                            .focusRequester(editorFocusRequester),
                        textStyle = editorTextStyle,
                        cursorBrush = SolidColor(LeafGreenDarkColors.InputCursor),
                        visualTransformation = visualTransformation,
                    )
                }
            }

            // 轻量本地词汇补全胶囊条（有建议时自动显现，不抢焦点）
            val (prefix, suggestions) = completionResult
            AnimatedVisibility(
                visible = suggestions.isNotEmpty(),
                enter = expandVertically(tween(120)) + fadeIn(tween(110)),
                exit = shrinkVertically(tween(110)) + fadeOut(tween(100)),
            ) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LeafGreenDarkColors.TerminalBackground)
                        .border(width = 1.dp, color = LeafGreenDarkColors.SurfaceContainer)
                        .padding(vertical = 6.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(suggestions, key = { it }) { word ->
                        val chipInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .height(28.dp)
                                .clip(CircleShape)
                                .background(LeafGreenDarkColors.SurfaceContainer)
                                .border(1.dp, LeafGreenDarkColors.PrimaryGreen.copy(alpha = 0.5f), CircleShape)
                                .clickable(chipInteraction, null) {
                                    val rest = word.drop(prefix.length)
                                    if (rest.isNotEmpty()) insertAtCursor(rest)
                                }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = word,
                                style = TextStyle(
                                    color = LeafGreenDarkColors.CommandHighlight,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                            )
                        }
                    }
                }
            }

            // 底部工具栏（查找 · 预览 · 撤销 · 重做 · 保存）
            EditorBottomActionBar(
                searchActive = showSearchBar,
                previewSupported = previewKind != EditorPreviewKind.None,
                canUndo = undoAvailable,
                canRedo = redoAvailable,
                isDirty = isDirty,
                onSearchClick = {
                    showSearchBar = !showSearchBar
                    if (!showSearchBar) searchQuery = ""
                },
                onPreviewClick = {
                    if (previewKind == EditorPreviewKind.None) {
                        showToast("该文件类型暂不支持预览")
                    } else {
                        performSave(silent = true)
                        focusManager.clearFocus(force = true)
                        keyboardController?.hide()
                        showPreview = true
                    }
                },
                onUndoClick = {
                    undoManager.undo()?.let { restored ->
                        fieldValue = restored
                        docVersion++
                        syncUndoFlags()
                    }
                },
                onRedoClick = {
                    undoManager.redo()?.let { restored ->
                        fieldValue = restored
                        docVersion++
                        syncUndoFlags()
                    }
                },
                onSaveClick = { performSave(silent = false) },
            )
        }

        // 编辑器内轻提示
        AnimatedVisibility(
            visible = localToast != null,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(bottom = 66.dp),
        ) {
            FileActionToastPill(message = localToast.orEmpty())
        }

        // 全屏多格式预览页（Markdown 原生渲染 / HTML & JS WebView + Console）
        if (showPreview) {
            EditorPreviewOverlay(
                fileName = fileName,
                previewKind = previewKind,
                content = fieldValue.text,
                onClose = { showPreview = false },
            )
        }

        // 未保存离开确认自适应底部弹窗
        if (showUnsavedConfirm) {
            AdaptiveBottomSheet(onDismiss = { showUnsavedConfirm = false }) { requestDismiss ->
                SheetTitleHeader(title = "未保存的更改")
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "当前内容尚未保存，离开将丢失未保存的修改。",
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
                Spacer(modifier = Modifier.height(16.dp))
                SheetDualActionButtons(
                    cancelLabel = "放弃更改",
                    confirmLabel = "保存并离开",
                    onCancel = {
                        showUnsavedConfirm = false
                        onLockImeHidden()
                        onClose()
                    },
                    onConfirm = {
                        performSave(silent = true)
                        showUnsavedConfirm = false
                        onLockImeHidden()
                        onClose()
                    },
                )
                Spacer(modifier = Modifier.height(10.dp))
                SheetSingleActionButton(
                    label = "继续编辑",
                    isPrimary = false,
                    onClick = requestDismiss,
                )
            }
        }
    }
}

@Composable
private fun EditorTopHeader(
    fileName: String,
    languageName: String,
    currentLine: Int,
    totalLines: Int,
    isDirty: Boolean,
    onBackClick: () -> Unit,
    onInsertTab: () -> Unit,
) {
    val backInteraction = remember { MutableInteractionSource() }
    val tabInteraction = remember { MutableInteractionSource() }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.72f))
                    .border(1.dp, UnifiedSheetTokens.SubtleBorder, CircleShape)
                    .clickable(backInteraction, null, onClick = onBackClick),
                contentAlignment = Alignment.Center,
            ) {
                BackArrowIcon(
                    color = LeafGreenDarkColors.CommandHighlight,
                    modifier = Modifier.size(18.dp),
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = fileName,
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isDirty) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(LeafGreenDarkColors.CommandHighlight),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "$languageName · 第 $currentLine/$totalLines 行",
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 1,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .height(32.dp)
                    .clip(CircleShape)
                    .background(LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.72f))
                    .border(1.dp, UnifiedSheetTokens.SubtleBorder, CircleShape)
                    .clickable(tabInteraction, null, onClick = onInsertTab)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "TAB",
                    style = TextStyle(
                        color = LeafGreenDarkColors.CommandHighlight,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(LeafGreenDarkColors.SurfaceContainer),
        )
    }
}

@Composable
private fun EditorSearchBar(
    query: String,
    matchCount: Int,
    activeIndex: Int,
    onQueryChange: (String) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    val prevInteraction = remember { MutableInteractionSource() }
    val nextInteraction = remember { MutableInteractionSource() }
    val closeInteraction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.42f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(LeafGreenDarkColors.InputBackground)
                .border(1.dp, LeafGreenDarkColors.InputBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "查找当前文档内容",
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.5.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = TextStyle(
                        color = LeafGreenDarkColors.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    cursorBrush = SolidColor(LeafGreenDarkColors.InputCursor),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onNext() }),
                )
            }
            if (query.isNotEmpty()) {
                Text(
                    text = if (matchCount == 0) "0/0" else "${activeIndex + 1}/$matchCount",
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
        }

        SearchNavIconButton(enabled = matchCount > 0, interaction = prevInteraction, onClick = onPrevious) { color ->
            ChevronUpDownIcon(isUp = true, color = color, modifier = Modifier.size(14.dp))
        }
        SearchNavIconButton(enabled = matchCount > 0, interaction = nextInteraction, onClick = onNext) { color ->
            ChevronUpDownIcon(isUp = false, color = color, modifier = Modifier.size(14.dp))
        }
        SearchNavIconButton(enabled = true, interaction = closeInteraction, onClick = onClose) { color ->
            CloseCrossIcon(color = color, modifier = Modifier.size(13.dp))
        }
    }
}

@Composable
private fun SearchNavIconButton(
    enabled: Boolean,
    interaction: MutableInteractionSource,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val color = if (enabled) LeafGreenDarkColors.CommandHighlight else UnifiedSheetTokens.DisabledText
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.7f))
            .border(1.dp, UnifiedSheetTokens.SubtleBorder, CircleShape)
            .clickable(interaction, null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        icon(color)
    }
}

@Composable
private fun EditorBottomActionBar(
    searchActive: Boolean,
    previewSupported: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    isDirty: Boolean,
    onSearchClick: () -> Unit,
    onPreviewClick: () -> Unit,
    onUndoClick: () -> Unit,
    onRedoClick: () -> Unit,
    onSaveClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(LeafGreenDarkColors.SurfaceContainer),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(LeafGreenDarkColors.EditorBarBackground)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            EditorToolButton(
                label = "查找",
                enabled = true,
                highlighted = searchActive,
                highlightColor = LeafGreenDarkColors.AccentBlue,
                onClick = onSearchClick,
            ) { color -> SearchLensIcon(color, Modifier.size(18.dp)) }

            EditorToolButton(
                label = "预览",
                enabled = true,
                highlighted = previewSupported,
                highlightColor = LeafGreenDarkColors.AccentCyan,
                muted = !previewSupported,
                onClick = onPreviewClick,
            ) { color -> PreviewPlayIcon(color, Modifier.size(18.dp)) }

            EditorToolButton(
                label = "撤销",
                enabled = canUndo,
                onClick = onUndoClick,
            ) { color -> UndoRedoIcon(isUndo = true, color = color, modifier = Modifier.size(18.dp)) }

            EditorToolButton(
                label = "重做",
                enabled = canRedo,
                onClick = onRedoClick,
            ) { color -> UndoRedoIcon(isUndo = false, color = color, modifier = Modifier.size(18.dp)) }

            EditorToolButton(
                label = "保存",
                enabled = isDirty,
                highlighted = isDirty,
                highlightColor = LeafGreenDarkColors.AccentGreen,
                showBadgeDot = isDirty,
                onClick = onSaveClick,
            ) { color -> SaveDiskIcon(color, Modifier.size(18.dp)) }
        }
    }
}

@Composable
private fun EditorToolButton(
    label: String,
    enabled: Boolean,
    highlighted: Boolean = false,
    highlightColor: Color = LeafGreenDarkColors.AccentBlue,
    muted: Boolean = false,
    showBadgeDot: Boolean = false,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val contentColor = when {
        !enabled || muted -> UnifiedSheetTokens.DisabledText
        highlighted -> highlightColor
        else -> LeafGreenDarkColors.TextPrimary
    }

    Column(
        modifier = Modifier
            .width(62.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(12.dp))
            .clickable(interaction, null, enabled = enabled, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box {
            icon(contentColor)
            if (showBadgeDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(LeafGreenDarkColors.CommandHighlight),
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = TextStyle(
                color = contentColor,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.5.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
    }
}

private data class ConsoleLogEntry(
    val level: String,
    val message: String,
)

/**
 * 内置多格式预览页：
 * - Markdown：纯原生叶绿排版 + 语法高亮代码块；
 * - HTML / JS：隔离 WebView 渲染 + 底部原生 Console 日志面板。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun EditorPreviewOverlay(
    fileName: String,
    previewKind: EditorPreviewKind,
    content: String,
    onClose: () -> Unit,
) {
    var refreshSeed by remember { mutableIntStateOf(0) }
    val consoleLogs = remember { mutableStateListOf<ConsoleLogEntry>() }
    var showConsole by remember(previewKind) {
        mutableStateOf(previewKind == EditorPreviewKind.JavaScript)
    }

    BackHandler(enabled = true) { onClose() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LeafGreenDarkColors.TerminalBackground)
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        // 预览页顶栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val backInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.72f))
                    .border(1.dp, UnifiedSheetTokens.SubtleBorder, CircleShape)
                    .clickable(backInteraction, null, onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                BackArrowIcon(LeafGreenDarkColors.CommandHighlight, Modifier.size(18.dp))
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "预览 · $fileName",
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = when (previewKind) {
                        EditorPreviewKind.Markdown -> "Markdown 原生渲染"
                        EditorPreviewKind.Html -> "HTML 实时渲染"
                        EditorPreviewKind.JavaScript -> "JS 脚本控制台执行"
                        EditorPreviewKind.None -> ""
                    },
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }

            if (previewKind == EditorPreviewKind.Html || previewKind == EditorPreviewKind.JavaScript) {
                val consoleBtnInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .height(32.dp)
                        .clip(CircleShape)
                        .background(
                            if (showConsole) LeafGreenDarkColors.SurfaceContainer else UnifiedSheetTokens.InnerCardBg,
                        )
                        .border(
                            1.dp,
                            if (showConsole) LeafGreenDarkColors.PrimaryGreen else UnifiedSheetTokens.SubtleBorder,
                            CircleShape,
                        )
                        .clickable(consoleBtnInteraction, null) { showConsole = !showConsole }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "日志(${consoleLogs.size})",
                        style = TextStyle(
                            color = if (showConsole) LeafGreenDarkColors.CommandHighlight else LeafGreenDarkColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            val refreshInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .height(32.dp)
                    .clip(CircleShape)
                    .background(LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.72f))
                    .border(1.dp, UnifiedSheetTokens.SubtleBorder, CircleShape)
                    .clickable(refreshInteraction, null) {
                        consoleLogs.clear()
                        refreshSeed++
                    }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "刷新",
                    style = TextStyle(
                        color = LeafGreenDarkColors.CommandHighlight,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(LeafGreenDarkColors.SurfaceContainer),
        )

        if (previewKind == EditorPreviewKind.Markdown) {
            val blocks = remember(content, refreshSeed) { parseMarkdownBlocks(content) }
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(blocks) { block ->
                    MarkdownBlockView(block = block)
                }
            }
        } else {
            val htmlPayload = remember(content, previewKind, refreshSeed) {
                buildSandboxedPreviewHtml(previewKind, content)
            }
            val coroutineScope = rememberCoroutineScope()
            var webViewRef by remember { mutableStateOf<WebView?>(null) }

            DisposableEffect(Unit) {
                onDispose {
                    webViewRef?.destroy()
                    webViewRef = null
                }
            }

            AndroidView(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(AndroidColor.parseColor("#262B35"))
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = false
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.cacheMode = WebSettings.LOAD_NO_CACHE
                        webViewClient = WebViewClient()
                        webChromeClient = WebChromeClient()
                        addJavascriptInterface(
                            object {
                                @JavascriptInterface
                                fun postLog(level: String, message: String) {
                                    coroutineScope.launch(Dispatchers.Main) {
                                        if (consoleLogs.size >= 200) consoleLogs.removeAt(0)
                                        consoleLogs.add(ConsoleLogEntry(level, message))
                                    }
                                }
                            },
                            "TermuxXConsole",
                        )
                        webViewRef = this
                        loadDataWithBaseURL("https://preview.termux.local/", htmlPayload, "text/html", "UTF-8", null)
                    }
                },
                update = { view ->
                    if (view.tag != refreshSeed) {
                        view.tag = refreshSeed
                        view.loadDataWithBaseURL("https://preview.termux.local/", htmlPayload, "text/html", "UTF-8", null)
                    }
                },
            )

            // 底部原生 Console 日志面板
            AnimatedVisibility(visible = showConsole) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .background(LeafGreenDarkColors.EditorBarBackground)
                        .border(1.dp, LeafGreenDarkColors.SurfaceBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Console 控制台",
                            style = TextStyle(
                                color = LeafGreenDarkColors.CommandHighlight,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        )
                        val clearInteraction = remember { MutableInteractionSource() }
                        Text(
                            text = "清空",
                            modifier = Modifier.clickable(clearInteraction, null) { consoleLogs.clear() },
                            style = TextStyle(
                                color = LeafGreenDarkColors.TextSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(LeafGreenDarkColors.SurfaceContainer),
                    )
                    if (consoleLogs.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "暂无控制台输出",
                                style = TextStyle(
                                    color = LeafGreenDarkColors.TextSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(consoleLogs) { entry ->
                                val levelColor = when (entry.level) {
                                    "error" -> UnifiedSheetTokens.DangerAccent
                                    "warn" -> EditorSyntaxPalette.StringLiteral
                                    else -> LeafGreenDarkColors.TextPrimary
                                }
                                Text(
                                    text = "[${entry.level}] ${entry.message}",
                                    style = TextStyle(
                                        color = levelColor,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildSandboxedPreviewHtml(kind: EditorPreviewKind, raw: String): String {
    val consoleBridge = """
        <script>
        (function() {
          function fmt(args) {
            return Array.prototype.slice.call(args).map(function(a) {
              if (typeof a === 'object' && a !== null) {
                try { return JSON.stringify(a); } catch (e) { return String(a); }
              }
              return String(a);
            }).join(' ');
          }
          ['log', 'warn', 'error', 'info'].forEach(function(lvl) {
            var orig = console[lvl];
            console[lvl] = function() {
              try { TermuxXConsole.postLog(lvl, fmt(arguments)); } catch (e) {}
              if (orig) orig.apply(console, arguments);
            };
          });
          window.onerror = function(msg, src, line) {
            try { TermuxXConsole.postLog('error', msg + ' (L' + line + ')'); } catch (e) {}
          };
        })();
        </script>
    """.trimIndent()

    if (kind == EditorPreviewKind.JavaScript) {
        val safeJs = raw.replace("</script>", "<\\/script>")
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <style>
                body { margin: 0; padding: 20px; background: #262B35; color: #8C97AE; font-family: monospace; font-size: 13px; }
                .box { padding: 14px; border-radius: 12px; background: #282E3D; border: 1px solid #7AA2F7; color: #E6EDF7; }
              </style>
              $consoleBridge
            </head>
            <body>
              <div class="box">JavaScript 宿主已执行，请在下方 Console 查看输出结果。</div>
              <script>
                try {
                  $safeJs
                } catch (err) {
                  console.error(err && err.stack ? err.stack : String(err));
                }
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    val headIndex = raw.indexOf("<head", ignoreCase = true)
    if (headIndex >= 0) {
        val headClose = raw.indexOf('>', headIndex)
        if (headClose > headIndex) {
            return raw.substring(0, headClose + 1) + consoleBridge + raw.substring(headClose + 1)
        }
    }
    return "<!DOCTYPE html><html><head><meta charset=\"UTF-8\" /><meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\" />$consoleBridge</head><body>$raw</body></html>"
}

@Composable
private fun MarkdownBlockView(block: MarkdownBlock) {
    when (block) {
        is MarkdownBlock.Heading -> {
            val fontSize = when (block.level) {
                1 -> 22.sp
                2 -> 18.sp
                3 -> 16.sp
                else -> 14.5.sp
            }
            Text(
                text = buildMarkdownInlineText(block.text),
                style = TextStyle(
                    color = LeafGreenDarkColors.CommandHighlight,
                    fontFamily = FontFamily.Monospace,
                    fontSize = fontSize,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }
        is MarkdownBlock.CodeBlock -> {
            val highlighted = remember(block.code, block.language) {
                CodeSyntaxHighlighter.highlight(block.code, block.language)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(UnifiedSheetTokens.CardShape)
                    .background(LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.55f))
                    .border(1.dp, UnifiedSheetTokens.SubtleBorder, UnifiedSheetTokens.CardShape)
                    .padding(12.dp),
            ) {
                Text(
                    text = block.languageLabel,
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = highlighted,
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
        }
        is MarkdownBlock.Quote -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(UnifiedSheetTokens.InnerCardBg)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(20.dp)
                        .clip(CircleShape)
                        .background(LeafGreenDarkColors.PrimaryGreen),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = buildMarkdownInlineText(block.text),
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
        }
        is MarkdownBlock.TaskItem -> {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(16.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            if (block.checked) LeafGreenDarkColors.SurfaceContainer else Color.Transparent,
                        )
                        .border(
                            1.dp,
                            if (block.checked) LeafGreenDarkColors.PrimaryGreen else UnifiedSheetTokens.SubtleBorder,
                            RoundedCornerShape(4.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (block.checked) {
                        Text(
                            text = "✓",
                            style = TextStyle(
                                color = LeafGreenDarkColors.CommandHighlight,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        )
                    }
                }
                Text(
                    text = buildMarkdownInlineText(block.text),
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
        is MarkdownBlock.BulletItem -> {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = block.bullet,
                    style = TextStyle(
                        color = LeafGreenDarkColors.CommandHighlight,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
                Text(
                    text = buildMarkdownInlineText(block.text),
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
        MarkdownBlock.Divider -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(LeafGreenDarkColors.SurfaceContainer),
            )
        }
        is MarkdownBlock.Paragraph -> {
            Text(
                text = buildMarkdownInlineText(block.text),
                style = TextStyle(
                    color = LeafGreenDarkColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.5.sp,
                    lineHeight = 21.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }
    }
}

// ==================== 编辑器矢量图标 ====================

@Composable
private fun BackArrowIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 1.8.dp.toPx()
        val p = Path().apply {
            moveTo(size.width * 0.56f, size.height * 0.20f)
            lineTo(size.width * 0.24f, size.height * 0.50f)
            lineTo(size.width * 0.56f, size.height * 0.80f)
        }
        drawPath(p, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(size.width * 0.26f, size.height * 0.50f), Offset(size.width * 0.82f, size.height * 0.50f), stroke, StrokeCap.Round)
    }
}

@Composable
private fun SearchLensIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 1.6.dp.toPx()
        val r = size.minDimension * 0.30f
        val center = Offset(size.width * 0.44f, size.height * 0.44f)
        drawCircle(color, r, center, style = Stroke(stroke))
        drawLine(
            color,
            Offset(center.x + r * 0.72f, center.y + r * 0.72f),
            Offset(size.width * 0.86f, size.height * 0.86f),
            stroke,
            StrokeCap.Round,
        )
    }
}

@Composable
private fun PreviewPlayIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 1.6.dp.toPx()
        val p = Path().apply {
            moveTo(size.width * 0.28f, size.height * 0.18f)
            lineTo(size.width * 0.82f, size.height * 0.50f)
            lineTo(size.width * 0.28f, size.height * 0.82f)
            close()
        }
        drawPath(p, color, style = Stroke(stroke, join = StrokeJoin.Round))
    }
}

@Composable
private fun UndoRedoIcon(isUndo: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 1.6.dp.toPx()
        val headX = if (isUndo) size.width * 0.22f else size.width * 0.78f
        val dir = if (isUndo) 1f else -1f
        val arrow = Path().apply {
            moveTo(headX + dir * size.width * 0.18f, size.height * 0.20f)
            lineTo(headX, size.height * 0.38f)
            lineTo(headX + dir * size.width * 0.18f, size.height * 0.56f)
        }
        drawPath(arrow, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))

        val body = Path().apply {
            moveTo(headX, size.height * 0.38f)
            lineTo(size.width * 0.50f + dir * size.width * 0.16f, size.height * 0.38f)
            quadraticTo(
                size.width * 0.50f + dir * size.width * 0.36f,
                size.height * 0.38f,
                size.width * 0.50f + dir * size.width * 0.36f,
                size.height * 0.60f,
            )
            quadraticTo(
                size.width * 0.50f + dir * size.width * 0.36f,
                size.height * 0.80f,
                size.width * 0.50f + dir * size.width * 0.14f,
                size.height * 0.80f,
            )
            lineTo(size.width * 0.50f - dir * size.width * 0.16f, size.height * 0.80f)
        }
        drawPath(body, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun SaveDiskIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 1.6.dp.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.14f, size.height * 0.14f),
            size = Size(size.width * 0.72f, size.height * 0.72f),
            cornerRadius = CornerRadius(2.5.dp.toPx()),
            style = Stroke(stroke),
        )
        drawRect(
            color = color,
            topLeft = Offset(size.width * 0.30f, size.height * 0.14f),
            size = Size(size.width * 0.36f, size.height * 0.24f),
            style = Stroke(stroke),
        )
        drawRect(
            color = color,
            topLeft = Offset(size.width * 0.28f, size.height * 0.54f),
            size = Size(size.width * 0.44f, size.height * 0.32f),
            style = Stroke(stroke),
        )
    }
}

@Composable
private fun ChevronUpDownIcon(isUp: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 1.6.dp.toPx()
        val p = Path().apply {
            if (isUp) {
                moveTo(size.width * 0.20f, size.height * 0.64f)
                lineTo(size.width * 0.50f, size.height * 0.34f)
                lineTo(size.width * 0.80f, size.height * 0.64f)
            } else {
                moveTo(size.width * 0.20f, size.height * 0.36f)
                lineTo(size.width * 0.50f, size.height * 0.66f)
                lineTo(size.width * 0.80f, size.height * 0.36f)
            }
        }
        drawPath(p, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun CloseCrossIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 1.6.dp.toPx()
        drawLine(color, Offset(size.width * 0.22f, size.height * 0.22f), Offset(size.width * 0.78f, size.height * 0.78f), stroke, StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.78f, size.height * 0.22f), Offset(size.width * 0.22f, size.height * 0.78f), stroke, StrokeCap.Round)
    }
}
