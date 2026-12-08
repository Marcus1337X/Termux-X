package com.termux.x.ui.editor

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Typeface as AndroidTypeface
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.termux.x.R
import com.termux.x.ui.components.AdaptiveBottomSheet
import com.termux.x.ui.components.EditorGearIcon
import com.termux.x.ui.components.FileActionToastPill
import com.termux.x.ui.components.SheetDualActionButtons
import com.termux.x.ui.components.SheetSingleActionButton
import com.termux.x.ui.components.SheetTitleHeader
import com.termux.x.ui.components.UnifiedSheetTokens
import com.termux.x.ui.components.recessedWell
import com.termux.x.ui.components.tactileSurface
import com.termux.x.ui.model.EditorPreferences
import com.termux.x.ui.theme.LeafGreenDarkColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 全屏原生高性能代码 / 便签编辑器（深度还原 Lightnote 原版体验）：
 * - 基于 TextLayoutResult + GPU Canvas 的全高行号槽，自动换行精确对齐，零错位零断层；
 * - 全屏任意空白区域点击聚焦并亮起光标、scrollPastEnd(0.5)、horizontalScrollPastEnd(50) 与 caretReveal；
 * - 两级缓存语法高亮 + 彩虹括号 + 括号配对高亮 + 选中同词高亮 + HTML 标签同步重命名 + 缩进代码折叠；
 * - 原版底部查找替换栏（Aa / 全词 / 正则 / 替换 / 全部替换）、切后台静默保存与编辑器实时设置。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CodeEditorOverlay(
    documentId: String,
    fileName: String,
    initialContent: String,
    editorPrefs: EditorPreferences,
    onEditorPrefsChange: (EditorPreferences) -> Unit = {},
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
    var foldedBlocks by remember(documentId) {
        mutableStateOf<Map<Int, List<String>>>(emptyMap())
    }
    val undoManager = remember(documentId) { EditorUndoManager(fieldValue) }
    var docVersion by remember(documentId) { mutableIntStateOf(0) }
    var savedVersion by remember(documentId) { mutableIntStateOf(0) }
    var undoAvailable by remember(documentId) { mutableStateOf(false) }
    var redoAvailable by remember(documentId) { mutableStateOf(false) }
    var editorFocused by remember(documentId) { mutableStateOf(false) }
    var textLayoutResult by remember(documentId) { mutableStateOf<TextLayoutResult?>(null) }

    val isDirty = docVersion != savedVersion

    // 查找与替换状态（1:1 复刻 Lightnote searchBar.js）
    var showSearchBar by remember(documentId) { mutableStateOf(false) }
    var searchQuery by remember(documentId) { mutableStateOf("") }
    var replaceQuery by remember(documentId) { mutableStateOf("") }
    var searchOptions by remember(documentId) { mutableStateOf(EditorSearchOptions()) }
    var showSearchOptions by remember(documentId) { mutableStateOf(false) }
    var activeMatchIndex by remember(documentId) { mutableIntStateOf(0) }

    // 预览与防丢确认状态（编辑器设置已统一迁至工具「编辑」右下角设置入口）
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
    val searchFocusRequester = remember { FocusRequester() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val syntaxBaseCache = remember(documentId) { SyntaxHighlightBaseCache() }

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

    fun canonicalFullText(): String = EditorFoldEngine.expandAll(fieldValue.text, foldedBlocks)

    fun expandAllFoldsKeepingCursor() {
        if (foldedBlocks.isEmpty()) return
        val expanded = EditorFoldEngine.expandAll(fieldValue.text, foldedBlocks)
        val clampedCursor = fieldValue.selection.start.coerceIn(0, expanded.length)
        foldedBlocks = emptyMap()
        fieldValue = fieldValue.copy(text = expanded, selection = TextRange(clampedCursor))
    }

    LaunchedEffect(editorPrefs.codeFolding) {
        if (!editorPrefs.codeFolding && foldedBlocks.isNotEmpty()) {
            expandAllFoldsKeepingCursor()
        }
    }

    val searchMatches by remember(showSearchBar, searchQuery, searchOptions, fieldValue.text) {
        derivedStateOf {
            if (!showSearchBar || searchQuery.isEmpty()) {
                emptyList()
            } else {
                CodeSyntaxHighlighter.findMatches(fieldValue.text, searchQuery, searchOptions)
            }
        }
    }
    val safeActiveMatchIndex = if (searchMatches.isEmpty()) {
        -1
    } else {
        activeMatchIndex.coerceIn(0, searchMatches.lastIndex)
    }

    val selectionMatches by remember(fieldValue.text, fieldValue.selection) {
        derivedStateOf {
            CodeSyntaxHighlighter.findSelectionMatches(fieldValue.text, fieldValue.selection)
        }
    }

    val visualTransformation = remember(
        syntaxBaseCache,
        language,
        editorPrefs.rainbowBrackets,
        searchMatches,
        safeActiveMatchIndex,
        selectionMatches,
    ) {
        CachedSyntaxVisualTransformation(
            baseCache = syntaxBaseCache,
            language = language,
            rainbowBrackets = editorPrefs.rainbowBrackets,
            searchMatches = searchMatches,
            activeMatchIndex = safeActiveMatchIndex,
            selectionMatches = selectionMatches,
        )
    }

    val completionResult: Pair<String, List<String>> by remember(fieldValue, language, editorPrefs.wordCompletion) {
        derivedStateOf {
            if (!editorPrefs.wordCompletion) {
                "" to emptyList<String>()
            } else {
                EditorSmartInput.computeLocalCompletions(fieldValue, language)
            }
        }
    }

    val logicalLineStarts by remember(fieldValue.text) {
        derivedStateOf {
            val txt = fieldValue.text
            var starts = IntArray(16)
            var count = 1
            var newline = txt.indexOf('\n')
            while (newline >= 0) {
                if (count == starts.size) starts = starts.copyOf(count * 2)
                starts[count++] = newline + 1
                newline = txt.indexOf('\n', newline + 1)
            }
            starts.copyOf(count)
        }
    }

    val displayedLineCount = logicalLineStarts.size
    val realLineNumbers by remember(displayedLineCount, foldedBlocks) {
        derivedStateOf {
            EditorFoldEngine.computeRealLineNumbers(displayedLineCount, foldedBlocks)
        }
    }
    val totalRealLineCount = remember(realLineNumbers, foldedBlocks) {
        val lastLine = realLineNumbers.lastOrNull() ?: 1
        val lastHidden = foldedBlocks[displayedLineCount - 1]?.size ?: 0
        lastLine + lastHidden
    }

    val activeCursorPos by remember(fieldValue.text, fieldValue.selection.start, logicalLineStarts) {
        derivedStateOf {
            val offset = fieldValue.selection.start.coerceIn(0, fieldValue.text.length)
            val line = logicalLineStarts.logicalLineAt(offset)
            val col = (offset - logicalLineStarts[line]) + 1
            line to col
        }
    }
    val activeDisplayedLineIdx = activeCursorPos.first
    val activeRealLineNumber = realLineNumbers.getOrElse(activeDisplayedLineIdx) { activeDisplayedLineIdx + 1 }
    val activeColumnNumber = activeCursorPos.second

    val foldableEndLines by remember(fieldValue.text, editorPrefs.codeFolding, editorPrefs.tabSize) {
        derivedStateOf {
            if (!editorPrefs.codeFolding) {
                emptyMap()
            } else {
                EditorFoldEngine.computeFoldableEndLines(fieldValue.text, editorPrefs.tabSize)
            }
        }
    }

    fun syncUndoFlags() {
        undoAvailable = undoManager.canUndo
        redoAvailable = undoManager.canRedo
    }

    fun performSave(silent: Boolean = false) {
        if (!isDirty) return
        onSave(canonicalFullText())
        savedVersion = docVersion
        if (!silent) showToast("已保存")
    }

    val latestPerformSave by rememberUpdatedState(newValue = { performSave(silent = true) })
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                latestPerformSave()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(docVersion, editorPrefs.autosaveDelayMs) {
        val delayMs = editorPrefs.autosaveDelayMs
        if (delayMs >= 1000L && docVersion != savedVersion) {
            delay(delayMs)
            performSave(silent = true)
        }
    }

    fun applyTextChange(incoming: TextFieldValue) {
        if (foldedBlocks.isNotEmpty() && incoming.text != fieldValue.text) {
            // 先按折叠态精确展开并保留本次编辑，不再静默丢弃用户输入
            val oldText = fieldValue.text
            val newText = incoming.text
            var prefix = 0
            val minLen = minOf(oldText.length, newText.length)
            while (prefix < minLen && oldText[prefix] == newText[prefix]) prefix++
            var oldEnd = oldText.length
            var newEnd = newText.length
            while (oldEnd > prefix && newEnd > prefix && oldText[oldEnd - 1] == newText[newEnd - 1]) {
                oldEnd--
                newEnd--
            }
            val expanded = EditorFoldEngine.expandAll(oldText, foldedBlocks)
            val beforeLines = oldText.substring(0, prefix).count { it == '\n' }
            var hiddenCharsBefore = 0
            for ((foldLine, hiddenLines) in foldedBlocks) {
                if (foldLine < beforeLines) {
                    hiddenCharsBefore -= EditorFoldEngine.FOLD_MARKER.length
                    for (hl in hiddenLines) hiddenCharsBefore += hl.length + 1
                }
            }
            val mappedStart = (prefix + hiddenCharsBefore).coerceIn(0, expanded.length)
            val mappedEnd = (oldEnd + hiddenCharsBefore).coerceIn(mappedStart, expanded.length)
            val inserted = newText.substring(prefix, newEnd)
            val finalText = expanded.substring(0, mappedStart) + inserted + expanded.substring(mappedEnd)
            val finalCursor = (mappedStart + inserted.length).coerceIn(0, finalText.length)
            val restoredVal = TextFieldValue(text = finalText, selection = TextRange(finalCursor))
            foldedBlocks = emptyMap()
            undoManager.recordChange(restoredVal)
            docVersion++
            fieldValue = restoredVal
            syncUndoFlags()
            return
        }

        val processed = EditorSmartInput.processTextChange(
            previous = fieldValue,
            incoming = incoming,
            language = language,
            indentUnit = editorPrefs.indentString(),
            autoIndent = editorPrefs.autoIndent,
            autoCloseBrackets = editorPrefs.autoCloseBrackets,
            autoCloseTags = editorPrefs.autoCloseTags,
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
        if (foldedBlocks.isNotEmpty()) expandAllFoldsKeepingCursor()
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

    fun focusEditorAtEnd() {
        onRequestShowImeWindowMode()
        editorFocusRequester.requestFocus()
        fieldValue = fieldValue.copy(selection = TextRange(fieldValue.text.length))
        keyboardController?.show()
    }

    fun scrollToOffsetExact(offset: Int) {
        val layout = textLayoutResult ?: return
        if (layout.lineCount <= 0) return
        val safe = offset.coerceIn(0, layout.layoutInput.text.length)
        val rect = runCatching { layout.getCursorRect(safe) }.getOrNull() ?: return
        coroutineScope.launch {
            val targetPx = (rect.top - with(density) { 48.dp.toPx() }).roundToInt().coerceAtLeast(0)
            verticalScroll.animateScrollTo(targetPx.coerceAtMost(verticalScroll.maxValue.coerceAtLeast(0)))
        }
    }

    fun jumpToMatch(index: Int) {
        if (searchMatches.isEmpty()) return
        val wrapped = ((index % searchMatches.size) + searchMatches.size) % searchMatches.size
        activeMatchIndex = wrapped
        val range = searchMatches[wrapped]
        fieldValue = fieldValue.copy(selection = TextRange(range.first, range.last + 1))
        scrollToOffsetExact(range.first)
    }

    fun openSearchBar() {
        if (foldedBlocks.isNotEmpty()) expandAllFoldsKeepingCursor()
        if (!fieldValue.selection.collapsed) {
            val s = fieldValue.selection.min.coerceIn(0, fieldValue.text.length)
            val e = fieldValue.selection.max.coerceIn(s, fieldValue.text.length)
            val selected = fieldValue.text.substring(s, e)
            if (selected.isNotEmpty() && !selected.contains('\n')) {
                searchQuery = selected
            }
        }
        showSearchBar = true
        activeMatchIndex = 0
        coroutineScope.launch {
            delay(40L)
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    fun closeSearchBar() {
        showSearchBar = false
        showSearchOptions = false
        searchQuery = ""
        runCatching { editorFocusRequester.requestFocus() }
    }

    fun replaceCurrentMatch() {
        if (searchMatches.isEmpty() || safeActiveMatchIndex !in searchMatches.indices) return
        if (foldedBlocks.isNotEmpty()) expandAllFoldsKeepingCursor()
        val range = searchMatches[safeActiveMatchIndex]
        val (updated, nextCursor) = CodeSyntaxHighlighter.replaceMatchAt(
            text = fieldValue.text,
            range = range,
            replacement = replaceQuery,
            options = searchOptions,
            query = searchQuery,
        )
        val nextVal = TextFieldValue(text = updated, selection = TextRange(nextCursor))
        undoManager.recordChange(nextVal, nowMs = System.currentTimeMillis() + 500L)
        docVersion++
        fieldValue = nextVal
        syncUndoFlags()
    }

    fun replaceAllCurrentMatches() {
        if (searchMatches.isEmpty()) return
        if (foldedBlocks.isNotEmpty()) expandAllFoldsKeepingCursor()
        val count = searchMatches.size
        val updated = CodeSyntaxHighlighter.replaceAllMatches(
            text = fieldValue.text,
            matches = searchMatches,
            replacement = replaceQuery,
            options = searchOptions,
            query = searchQuery,
        )
        val nextVal = TextFieldValue(
            text = updated,
            selection = TextRange(fieldValue.selection.start.coerceIn(0, updated.length)),
        )
        undoManager.recordChange(nextVal, nowMs = System.currentTimeMillis() + 500L)
        docVersion++
        fieldValue = nextVal
        syncUndoFlags()
        showToast("已替换 $count 处")
    }

    fun toggleFoldAtDisplayedLine(lineIdx: Int) {
        val result = EditorFoldEngine.foldAt(
            displayedText = fieldValue.text,
            foldedBlocks = foldedBlocks,
            headerLineIdx = lineIdx,
            tabSize = editorPrefs.tabSize,
        ) ?: return
        val (nextText, nextFolds) = result
        foldedBlocks = nextFolds
        val safeCursor = fieldValue.selection.start.coerceIn(0, nextText.length)
        fieldValue = fieldValue.copy(text = nextText, selection = TextRange(safeCursor))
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
            showSearchBar -> closeSearchBar()
            else -> requestClose()
        }
    }

    // 严格复用原版 Lightnote RobotoMono.ttf 字体 + CSS 12px (=12dp) + 2.0× 行高，每行字符数与原版完全一致
    val context = LocalContext.current
    val editorFontFamily = remember {
        runCatching { FontFamily(Font(R.font.roboto_mono)) }.getOrElse { FontFamily.Monospace }
    }
    val gutterTypeface = remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.roboto_mono) }.getOrNull()
            ?: AndroidTypeface.MONOSPACE
    }
    val fontSizeDp = editorPrefs.fontSizeSp.coerceIn(10f, 20f)
    val lineHeightMultiplier = editorPrefs.lineHeightMultiplier.coerceIn(1.15f, 2.2f)
    val fontSizePx = with(density) { fontSizeDp.dp.toPx() }
    val fontSizeSp = with(density) { fontSizeDp.dp.toSp() }
    val lineHeightSp = with(density) { (fontSizeDp * lineHeightMultiplier).dp.toSp() }

    val editorTextStyle = remember(editorFontFamily, fontSizeSp, lineHeightSp) {
        TextStyle(
            color = LeafGreenDarkColors.TextPrimary,
            fontFamily = editorFontFamily,
            fontSize = fontSizeSp,
            lineHeight = lineHeightSp,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
    }

    // 预分配原生 Android Paint（复用 RobotoMono.ttf）：零对象分配、滚动零卡顿
    val gutterPaint = remember(fontSizePx, gutterTypeface) {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            typeface = gutterTypeface
            textSize = fontSizePx
            color = LeafGreenDarkColors.TextMuted.toArgb()
            textAlign = AndroidPaint.Align.RIGHT
        }
    }
    val gutterActivePaint = remember(fontSizePx, gutterTypeface) {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            typeface = AndroidTypeface.create(gutterTypeface, AndroidTypeface.BOLD)
            textSize = fontSizePx
            color = LeafGreenDarkColors.TextPrimary.toArgb()
            textAlign = AndroidPaint.Align.RIGHT
        }
    }
    val gutterFoldedPaint = remember(fontSizePx, gutterTypeface) {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            typeface = AndroidTypeface.create(gutterTypeface, AndroidTypeface.BOLD)
            textSize = fontSizePx
            color = LeafGreenDarkColors.AccentPurple.toArgb()
            textAlign = AndroidPaint.Align.RIGHT
        }
    }
    val gutterDigitWidthPx = remember(gutterPaint) { gutterPaint.measureText("0").coerceAtLeast(1f) }
    val gutterFontMetrics = remember(gutterPaint) { gutterPaint.fontMetrics }

    val imeInsets = WindowInsets.ime
    val navInsets = WindowInsets.navigationBars
    val isImeVisible = WindowInsets.isImeVisible

    val configuration = LocalConfiguration.current
    val initialBodyW = with(density) { configuration.screenWidthDp.dp.toPx().toInt().coerceAtLeast(360) }
    val initialBodyH = with(density) { (configuration.screenHeightDp - 120).coerceAtLeast(360).dp.toPx().toInt() }
    var bodyWidthPx by remember(documentId, initialBodyW) { mutableIntStateOf(initialBodyW) }
    var bodyHeightPx by remember(documentId, initialBodyH) { mutableIntStateOf(initialBodyH) }
    val bottomToolbarHeightDp = 40.dp
    val bottomToolbarPx = with(density) { bottomToolbarHeightDp.toPx() }
    var bottomOverlayHeightPx by remember(documentId) { mutableIntStateOf(bottomToolbarPx.roundToInt()) }
    var settledImeOcclusionPx by remember(documentId) { mutableIntStateOf(0) }
    val topPaddingDp = 4.dp
    val topPaddingPx = with(density) { topPaddingDp.toPx() }
    val topMarginPx = with(density) { 12.dp.toPx() }
    val bottomMarginPx = with(density) { 20.dp.toPx() }

    // 精简独立闪烁光标（1.4dp 纤细高度贴合字高，取代系统过粗过高的默认光标）
    var caretVisible by remember(documentId) { mutableStateOf(true) }
    LaunchedEffect(editorFocused, fieldValue.selection, fieldValue.text) {
        if (!editorFocused || !fieldValue.selection.collapsed) {
            caretVisible = false
            return@LaunchedEffect
        }
        caretVisible = true
        while (true) {
            delay(530L)
            caretVisible = !caretVisible
        }
    }

    // 等待输入法高度变化稳定后再更新一次底部遮挡高度（IME 滑行期间 0 重排，且不因动画超 130ms 锁偏半程高度）
    LaunchedEffect(density) {
        snapshotFlow {
            (imeInsets.getBottom(density) - navInsets.getBottom(density)).coerceAtLeast(0)
        }
            .distinctUntilChanged()
            .collectLatest { occlusion ->
                if (occlusion == 0) {
                    settledImeOcclusionPx = 0
                } else {
                    delay(80L)
                    settledImeOcclusionPx = occlusion
                }
            }
    }

    // 复刻 Lightnote caretReveal.ts：使用真实 settledImeOcclusionPx + bottomOverlayHeightPx 精准避让输入法与快捷栏
    LaunchedEffect(fieldValue.selection.start, settledImeOcclusionPx, bottomOverlayHeightPx, editorFocused) {
        if (!editorFocused) return@LaunchedEffect
        // 等待 1 帧让最新的 scrollPastEndDp 同步更新 verticalScroll.maxValue，确保长文本末行不被截断
        delay(16L)
        val layout = textLayoutResult ?: return@LaunchedEffect
        if (layout.lineCount <= 0) return@LaunchedEffect
        val viewportH = bodyHeightPx.toFloat()
        if (viewportH <= 0f) return@LaunchedEffect
        val usableVisibleH = (viewportH - settledImeOcclusionPx - bottomOverlayHeightPx).coerceAtLeast(88f)

        val safePos = fieldValue.selection.start.coerceIn(0, layout.layoutInput.text.length)
        val rect = runCatching { layout.getCursorRect(safePos) }.getOrNull() ?: return@LaunchedEffect
        val caretTop = rect.top + topPaddingPx
        val caretBottom = rect.bottom + topPaddingPx
        val visibleTop = verticalScroll.value + topMarginPx
        val visibleBottom = verticalScroll.value + usableVisibleH - bottomMarginPx
        val maxScroll = verticalScroll.maxValue.coerceAtLeast(0)
        if (caretTop < visibleTop) {
            val dest = (caretTop - topMarginPx).roundToInt().coerceAtLeast(0)
            verticalScroll.animateScrollTo(dest.coerceAtMost(maxScroll))
        } else if (caretBottom > visibleBottom) {
            val dest = (verticalScroll.value + (caretBottom - visibleBottom)).roundToInt()
            verticalScroll.animateScrollTo(dest.coerceIn(0, maxScroll))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LeafGreenDarkColors.EditorBarBackground),
    ) {
        // 静态全屏主体列（绝不随 WindowInsets.ime 逐帧改尺寸，输入法动画期间 0 重组、0 全文重排！）
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            EditorTopHeader(
                fileName = fileName,
                currentLine = activeRealLineNumber,
                currentCol = activeColumnNumber,
                totalLines = totalRealLineCount,
                isDirty = isDirty,
                onBackClick = ::requestClose,
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(LeafGreenDarkColors.EditorBackground)
                    .onSizeChanged { size ->
                        if (size.width > 0 && size.width != bodyWidthPx) bodyWidthPx = size.width
                        if (size.height > 0 && size.height != bodyHeightPx) bodyHeightPx = size.height
                    },
            ) {
                val viewportWidthDp = with(density) { bodyWidthPx.coerceAtLeast(360).toDp() }
                val viewportHeightDp = with(density) { bodyHeightPx.coerceAtLeast(480).toDp() }
                val viewportHeightPx = bodyHeightPx.toFloat().coerceAtLeast(480f)
                // 动态叠加实际输入法高度 + 底部快捷栏/查找栏高度 + 额外滚动余量，彻底杜绝长文本被遮挡
                val occlusionSpacerDp = with(density) { (settledImeOcclusionPx + bottomOverlayHeightPx).toDp() }
                val scrollPastEndDp = occlusionSpacerDp + (viewportHeightDp * 0.35f).coerceAtLeast(120.dp)

                // 极窄数字行号槽：仅贴合当前最大位数宽度（左 2.5dp + 数字实宽 + 右 2.5dp），不单开空白折叠列占用编辑区
                val showGutter = editorPrefs.showLineNumbers
                val maxLineDigits = totalRealLineCount.toString().length.coerceAtLeast(1)
                val gutterWidthDp = if (showGutter) {
                    val exactDigitsDp = with(density) { (maxLineDigits * gutterDigitWidthPx).toDp() }
                    exactDigitsDp + 5.dp
                } else {
                    0.dp
                }
                val dividerWidthDp = if (showGutter) 0.75.dp else 0.dp
                val codeAreaWidthDp = (viewportWidthDp - gutterWidthDp - dividerWidthDp).coerceAtLeast(180.dp)

                if (showGutter) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .width(gutterWidthDp)
                                .fillMaxHeight()
                                .background(LeafGreenDarkColors.EditorGutterBackground),
                        )
                        Box(
                            modifier = Modifier
                                .width(dividerWidthDp)
                                .fillMaxHeight()
                                .background(LeafGreenDarkColors.SurfaceBorder.copy(alpha = 0.65f)),
                        )
                    }
                }

                val measuredContentHeightDp = with(density) {
                    val textHeightPx = textLayoutResult?.size?.height ?: 0
                    max(textHeightPx.toFloat(), viewportHeightPx).toDp()
                }
                val totalScrollableHeightDp = measuredContentHeightDp + topPaddingDp + scrollPastEndDp

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(verticalScroll),
                ) {
                    if (showGutter) {
                        val gutterWidthPx = with(density) { gutterWidthDp.toPx() }
                        val numberRightPadPx = with(density) { 2.5.dp.toPx() }

                        Canvas(
                            modifier = Modifier
                                .width(gutterWidthDp)
                                .height(totalScrollableHeightDp)
                                .pointerInput(
                                    editorPrefs.codeFolding,
                                    foldedBlocks,
                                    foldableEndLines,
                                    logicalLineStarts,
                                    textLayoutResult,
                                ) {
                                    detectTapGestures { tapOffset ->
                                        val layout = textLayoutResult ?: return@detectTapGestures
                                        if (layout.lineCount <= 0) return@detectTapGestures
                                        val yInText = tapOffset.y - topPaddingPx
                                        if (yInText < 0f) return@detectTapGestures
                                        val tappedVisual = layout.getLineForVerticalPosition(yInText)
                                            .coerceIn(0, layout.lineCount - 1)
                                        val tappedOffset = layout.getLineStart(tappedVisual)
                                        val tappedLogicalLine = logicalLineStarts.logicalLineAt(tappedOffset)
                                        val isFoldableOrFolded = tappedLogicalLine in foldedBlocks ||
                                            tappedLogicalLine in foldableEndLines
                                        if (editorPrefs.codeFolding && isFoldableOrFolded) {
                                            toggleFoldAtDisplayedLine(tappedLogicalLine)
                                        } else {
                                            onRequestShowImeWindowMode()
                                            editorFocusRequester.requestFocus()
                                            fieldValue = fieldValue.copy(
                                                selection = TextRange(logicalLineStarts[tappedLogicalLine]),
                                            )
                                            keyboardController?.show()
                                        }
                                    }
                                },
                        ) {
                            val layout = textLayoutResult ?: return@Canvas
                            if (layout.lineCount <= 0) return@Canvas
                            val scrollTop = verticalScroll.value.toFloat()
                            val visTop = scrollTop - 80f
                            val visBottom = scrollTop + viewportHeightPx + 80f
                            val textLen = layout.layoutInput.text.length
                            val maxVisualLine = layout.lineCount - 1

                            if (activeDisplayedLineIdx in logicalLineStarts.indices) {
                                val startOff = logicalLineStarts[activeDisplayedLineIdx].coerceIn(0, textLen)
                                val endOff = if (activeDisplayedLineIdx + 1 < logicalLineStarts.size) {
                                    (logicalLineStarts[activeDisplayedLineIdx + 1] - 1).coerceIn(startOff, textLen)
                                } else {
                                    textLen
                                }
                                val vStart = layout.getLineForOffset(startOff).coerceIn(0, maxVisualLine)
                                val vEnd = layout.getLineForOffset(endOff).coerceIn(vStart, maxVisualLine)
                                val bandTop = layout.getLineTop(vStart) + topPaddingPx
                                val bandBottom = layout.getLineBottom(vEnd) + topPaddingPx
                                drawRect(
                                    color = LeafGreenDarkColors.SurfaceTopHighlight,
                                    topLeft = Offset(0f, bandTop),
                                    size = Size(size.width, (bandBottom - bandTop).coerceAtLeast(1f)),
                                )
                            }

                            val firstVisualLine = layout.getLineForVerticalPosition(visTop - topPaddingPx)
                                .coerceIn(0, maxVisualLine)
                            val firstOffset = layout.getLineStart(firstVisualLine)
                            // Keep the preceding logical line for an exact boundary or a wrapped line.
                            val firstNumber = (logicalLineStarts.logicalLineAt(firstOffset) - 1).coerceAtLeast(0)
                            for (i in firstNumber..logicalLineStarts.lastIndex) {
                                val startOff = logicalLineStarts[i].coerceIn(0, textLen)
                                val vLine = layout.getLineForOffset(startOff).coerceIn(0, maxVisualLine)
                                val lineTop = layout.getLineTop(vLine) + topPaddingPx
                                val lineBottom = layout.getLineBottom(vLine) + topPaddingPx
                                if (lineBottom < visTop) continue
                                if (lineTop > visBottom) break

                                val isFolded = editorPrefs.codeFolding && i in foldedBlocks
                                val isActiveLine = i == activeDisplayedLineIdx
                                val numStr = realLineNumbers.getOrElse(i) { i + 1 }.toString()
                                val paint = when {
                                    isFolded -> gutterFoldedPaint
                                    isActiveLine -> gutterActivePaint
                                    else -> gutterPaint
                                }
                                val centerY = (lineTop + lineBottom) * 0.5f
                                val baselineY = centerY - (gutterFontMetrics.ascent + gutterFontMetrics.descent) * 0.5f
                                drawContext.canvas.nativeCanvas.drawText(
                                    numStr,
                                    gutterWidthPx - numberRightPadPx,
                                    baselineY,
                                    paint,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(dividerWidthDp))
                    }

                    val emptyAreaInteraction = remember { MutableInteractionSource() }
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
                            .defaultMinSize(minWidth = codeAreaWidthDp, minHeight = totalScrollableHeightDp)
                            .drawBehind {
                                val layout = textLayoutResult ?: return@drawBehind
                                if (layout.lineCount <= 0) return@drawBehind
                                if (activeDisplayedLineIdx !in logicalLineStarts.indices) return@drawBehind
                                val textLen = layout.layoutInput.text.length
                                val maxVisualLine = layout.lineCount - 1
                                val startOff = logicalLineStarts[activeDisplayedLineIdx].coerceIn(0, textLen)
                                val endOff = if (activeDisplayedLineIdx + 1 < logicalLineStarts.size) {
                                    (logicalLineStarts[activeDisplayedLineIdx + 1] - 1).coerceIn(startOff, textLen)
                                } else {
                                    textLen
                                }
                                val vStart = layout.getLineForOffset(startOff).coerceIn(0, maxVisualLine)
                                val vEnd = layout.getLineForOffset(endOff).coerceIn(vStart, maxVisualLine)
                                val bandTop = layout.getLineTop(vStart) + topPaddingPx
                                val bandBottom = layout.getLineBottom(vEnd) + topPaddingPx
                                drawRect(
                                    color = LeafGreenDarkColors.SurfaceTopHighlight.copy(alpha = 0.62f),
                                    topLeft = Offset(0f, bandTop),
                                    size = Size(size.width, (bandBottom - bandTop).coerceAtLeast(1f)),
                                )
                            }
                            .clickable(
                                interactionSource = emptyAreaInteraction,
                                indication = null,
                                onClick = { focusEditorAtEnd() },
                            )
                            .padding(
                                start = 6.dp,
                                end = if (editorPrefs.wordWrap) 2.dp else 52.dp,
                                top = topPaddingDp,
                                bottom = scrollPastEndDp,
                            ),
                    ) {
                        if (fieldValue.text.isEmpty()) {
                            Text(
                                text = "在此输入内容…",
                                style = editorTextStyle.copy(
                                    color = LeafGreenDarkColors.TextMuted,
                                ),
                            )
                        }
                        // 单光标态隐藏系统过大的 25dp 水滴圆点，仅在手动选中文本范围时显现蓝选区手柄
                        val selectionColors = remember(fieldValue.selection.collapsed) {
                            TextSelectionColors(
                                handleColor = if (fieldValue.selection.collapsed) {
                                    Color.Transparent
                                } else {
                                    LeafGreenDarkColors.AccentBlue.copy(alpha = 0.85f)
                                },
                                backgroundColor = LeafGreenDarkColors.AccentBlue.copy(alpha = 0.30f),
                            )
                        }
                        CompositionLocalProvider(LocalTextSelectionColors provides selectionColors) {
                            BasicTextField(
                                value = fieldValue,
                                onValueChange = ::applyTextChange,
                                modifier = Modifier
                                    .then(
                                        if (editorPrefs.wordWrap) {
                                            Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = viewportHeightDp)
                                        } else {
                                            Modifier.defaultMinSize(
                                                minWidth = (codeAreaWidthDp - 58.dp).coerceAtLeast(160.dp),
                                                minHeight = viewportHeightDp,
                                            )
                                        },
                                    )
                                    .drawWithContent {
                                        drawContent()
                                        if (caretVisible && editorFocused && fieldValue.selection.collapsed) {
                                            val layout = textLayoutResult ?: return@drawWithContent
                                            if (layout.lineCount <= 0) return@drawWithContent
                                            val pos = fieldValue.selection.start.coerceIn(0, layout.layoutInput.text.length)
                                            val rect = runCatching { layout.getCursorRect(pos) }.getOrNull()
                                                ?: return@drawWithContent
                                            val caretH = (fontSizePx * 1.18f)
                                                .coerceAtMost(rect.height.coerceAtLeast(1f))
                                                .coerceAtLeast(1f)
                                            val caretTop = rect.top + (rect.height - caretH) * 0.5f
                                            drawRect(
                                                color = LeafGreenDarkColors.InputCursor,
                                                topLeft = Offset(rect.left, caretTop),
                                                size = Size(1.4.dp.toPx(), caretH),
                                            )
                                        }
                                    }
                                    .focusRequester(editorFocusRequester)
                                    .onFocusChanged { state ->
                                        editorFocused = state.isFocused
                                        if (state.isFocused) {
                                            onRequestShowImeWindowMode()
                                        }
                                    },
                                textStyle = editorTextStyle,
                                cursorBrush = SolidColor(Color.Transparent),
                                visualTransformation = visualTransformation,
                                keyboardOptions = KeyboardOptions(
                                    autoCorrectEnabled = false,
                                    keyboardType = KeyboardType.Text,
                                ),
                                onTextLayout = { layout -> textLayoutResult = layout },
                            )
                        }
                    }
                }
            }
        }

        // 底部浮层工具组（词汇补全 + 查找替换栏 + 40dp 原版底栏）：
        // 纯 GPU graphicsLayer.translationY 随输入法滑行，IME 动画全程 0 重组、0 重排！
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .onSizeChanged { size ->
                    if (size.height > 0 && size.height != bottomOverlayHeightPx) {
                        bottomOverlayHeightPx = size.height
                    }
                }
                .graphicsLayer {
                    val imeBottom = imeInsets.getBottom(this)
                    val navBottom = navInsets.getBottom(this)
                    translationY = -max(0, imeBottom - navBottom).toFloat()
                },
        ) {
            val (prefix, suggestions) = completionResult
            AnimatedVisibility(
                visible = suggestions.isNotEmpty(),
                enter = expandVertically(tween(120)) + fadeIn(tween(110)),
                exit = shrinkVertically(tween(110)) + fadeOut(tween(100)),
            ) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LeafGreenDarkColors.EditorBarBackground)
                        .border(width = 0.8.dp, color = LeafGreenDarkColors.SurfaceBorder)
                        .padding(vertical = 5.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(suggestions, key = { it }) { word ->
                        val chipInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .height(26.dp)
                                .clip(CircleShape)
                                .background(LeafGreenDarkColors.SurfaceTopHighlight)
                                .border(1.dp, LeafGreenDarkColors.AccentBlue.copy(alpha = 0.55f), CircleShape)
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
                                    color = LeafGreenDarkColors.AccentBlue,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showSearchBar,
                enter = expandVertically(tween(150)) + fadeIn(tween(130)),
                exit = shrinkVertically(tween(140)) + fadeOut(tween(110)),
            ) {
                EditorSearchAndReplaceBar(
                    searchQuery = searchQuery,
                    replaceQuery = replaceQuery,
                    matchCount = searchMatches.size,
                    activeIndex = safeActiveMatchIndex,
                    options = searchOptions,
                    showOptions = showSearchOptions,
                    searchFocusRequester = searchFocusRequester,
                    onSearchQueryChange = {
                        searchQuery = it
                        activeMatchIndex = 0
                    },
                    onReplaceQueryChange = { replaceQuery = it },
                    onPrevious = { jumpToMatch(activeMatchIndex - 1) },
                    onNext = { jumpToMatch(activeMatchIndex + 1) },
                    onReplaceOne = ::replaceCurrentMatch,
                    onReplaceAll = ::replaceAllCurrentMatches,
                    onToggleOptions = { showSearchOptions = !showSearchOptions },
                    onOptionsChange = {
                        searchOptions = it
                        activeMatchIndex = 0
                    },
                    onClose = ::closeSearchBar,
                )
            }

            EditorBottomActionBar(
                searchActive = showSearchBar,
                previewSupported = previewKind != EditorPreviewKind.None,
                canUndo = undoAvailable,
                canRedo = redoAvailable,
                isDirty = isDirty,
                onSearchClick = {
                    if (showSearchBar) closeSearchBar() else openSearchBar()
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
                    if (foldedBlocks.isNotEmpty()) expandAllFoldsKeepingCursor()
                    undoManager.undo()?.let { restored ->
                        fieldValue = restored
                        docVersion++
                        syncUndoFlags()
                    }
                },
                onRedoClick = {
                    if (foldedBlocks.isNotEmpty()) expandAllFoldsKeepingCursor()
                    undoManager.redo()?.let { restored ->
                        fieldValue = restored
                        docVersion++
                        syncUndoFlags()
                    }
                },
                onSaveClick = { performSave(silent = false) },
            )
        }

        AnimatedVisibility(
            visible = localToast != null,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .graphicsLayer {
                    val imeBottom = imeInsets.getBottom(this)
                    val navBottom = navInsets.getBottom(this)
                    translationY = -max(0, imeBottom - navBottom).toFloat()
                }
                .padding(bottom = 52.dp),
        ) {
            FileActionToastPill(message = localToast.orEmpty())
        }

        if (showPreview) {
            EditorPreviewOverlay(
                fileName = fileName,
                previewKind = previewKind,
                content = canonicalFullText(),
                onClose = { showPreview = false },
            )
        }

        if (showUnsavedConfirm) {
            AdaptiveBottomSheet(onDismiss = { showUnsavedConfirm = false }) { requestDismiss ->
                SheetTitleHeader(title = "未保存的更改")
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "当前内容尚未保存，离开将丢失未保存的修改。",
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextSecondary,
                        fontFamily = LeafGreenDarkColors.UiFontFamily,
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp,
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
    currentLine: Int,
    currentCol: Int,
    totalLines: Int,
    isDirty: Boolean,
    onBackClick: () -> Unit,
) {
    val backInteraction = remember { MutableInteractionSource() }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .tactileSurface(shape = CircleShape, elevation = 3.dp)
                    .clickable(backInteraction, null, onClick = onBackClick),
                contentAlignment = Alignment.Center,
            ) {
                BackArrowIcon(
                    color = LeafGreenDarkColors.TextPrimary,
                    modifier = Modifier.size(17.dp),
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = fileName,
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextPrimary,
                            fontFamily = LeafGreenDarkColors.UiFontFamily,
                            fontSize = 15.sp,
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
                                .background(LeafGreenDarkColors.AccentAmber),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "行 $currentLine/$totalLines 列 $currentCol",
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextMuted,
                        fontFamily = LeafGreenDarkColors.UiFontFamily,
                        fontSize = 11.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 1,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(LeafGreenDarkColors.SurfaceBorder.copy(alpha = 0.72f)),
        )
    }
}

@Composable
private fun EditorSearchAndReplaceBar(
    searchQuery: String,
    replaceQuery: String,
    matchCount: Int,
    activeIndex: Int,
    options: EditorSearchOptions,
    showOptions: Boolean,
    searchFocusRequester: FocusRequester,
    onSearchQueryChange: (String) -> Unit,
    onReplaceQueryChange: (String) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onReplaceOne: () -> Unit,
    onReplaceAll: () -> Unit,
    onToggleOptions: () -> Unit,
    onOptionsChange: (EditorSearchOptions) -> Unit,
    onClose: () -> Unit,
) {
    val prevInteraction = remember { MutableInteractionSource() }
    val nextInteraction = remember { MutableInteractionSource() }
    val optsInteraction = remember { MutableInteractionSource() }
    val closeInteraction = remember { MutableInteractionSource() }
    val repOneInteraction = remember { MutableInteractionSource() }
    val repAllInteraction = remember { MutableInteractionSource() }
    val noMatch = searchQuery.isNotEmpty() && matchCount == 0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(LeafGreenDarkColors.EditorBarBackground),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(LeafGreenDarkColors.SurfaceBorder.copy(alpha = 0.72f)),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .recessedWell(RoundedCornerShape(9.dp), inElevatedSurface = true)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "查找",
                            style = TextStyle(
                                color = LeafGreenDarkColors.TextMuted,
                                fontFamily = LeafGreenDarkColors.UiFontFamily,
                                fontSize = 12.5.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(searchFocusRequester),
                        singleLine = true,
                        textStyle = TextStyle(
                            color = LeafGreenDarkColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        cursorBrush = SolidColor(LeafGreenDarkColors.InputCursor),
                        keyboardOptions = KeyboardOptions(
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Search,
                        ),
                        keyboardActions = KeyboardActions(onSearch = { onNext() }),
                    )
                }

                SearchNavIconButton(enabled = matchCount > 0, interaction = prevInteraction, onClick = onPrevious) { color ->
                    ChevronUpDownIcon(isUp = true, color = color, modifier = Modifier.size(13.dp))
                }
                SearchNavIconButton(enabled = matchCount > 0, interaction = nextInteraction, onClick = onNext) { color ->
                    ChevronUpDownIcon(isUp = false, color = color, modifier = Modifier.size(13.dp))
                }
                SearchNavIconButton(
                    enabled = true,
                    highlighted = showOptions || options.caseSensitive || options.wholeWord || options.regex,
                    interaction = optsInteraction,
                    onClick = onToggleOptions,
                ) { color ->
                    EditorGearIcon(color = color, modifier = Modifier.size(14.dp))
                }
                SearchNavIconButton(enabled = true, interaction = closeInteraction, onClick = onClose) { color ->
                    CloseCrossIcon(color = color, modifier = Modifier.size(12.dp))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .recessedWell(RoundedCornerShape(9.dp), inElevatedSurface = true)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (replaceQuery.isEmpty()) {
                        Text(
                            text = "替换为",
                            style = TextStyle(
                                color = LeafGreenDarkColors.TextMuted,
                                fontFamily = LeafGreenDarkColors.UiFontFamily,
                                fontSize = 12.5.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        )
                    }
                    BasicTextField(
                        value = replaceQuery,
                        onValueChange = onReplaceQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = TextStyle(
                            color = LeafGreenDarkColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        cursorBrush = SolidColor(LeafGreenDarkColors.InputCursor),
                        keyboardOptions = KeyboardOptions(
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { onReplaceOne() }),
                    )
                }

                SearchTextActionChip(
                    label = "替换",
                    enabled = matchCount > 0,
                    interaction = repOneInteraction,
                    onClick = onReplaceOne,
                )
                SearchTextActionChip(
                    label = "全替",
                    enabled = matchCount > 0,
                    interaction = repAllInteraction,
                    onClick = onReplaceAll,
                )
                Text(
                    text = if (matchCount == 0) "0/0" else "${activeIndex + 1}/$matchCount",
                    modifier = Modifier.widthIn(min = 38.dp),
                    textAlign = TextAlign.End,
                    style = TextStyle(
                        color = if (noMatch) LeafGreenDarkColors.DangerAccent else LeafGreenDarkColors.TextMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = if (noMatch) FontWeight.SemiBold else FontWeight.Normal,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }

            AnimatedVisibility(
                visible = showOptions,
                enter = expandVertically(tween(120)) + fadeIn(tween(100)),
                exit = shrinkVertically(tween(100)) + fadeOut(tween(90)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SearchOptionChip(
                        label = "区分大小写",
                        selected = options.caseSensitive,
                        onClick = { onOptionsChange(options.copy(caseSensitive = !options.caseSensitive)) },
                    )
                    SearchOptionChip(
                        label = "全词匹配",
                        selected = options.wholeWord,
                        onClick = { onOptionsChange(options.copy(wholeWord = !options.wholeWord)) },
                    )
                    SearchOptionChip(
                        label = "正则",
                        selected = options.regex,
                        onClick = { onOptionsChange(options.copy(regex = !options.regex)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchTextActionChip(
    label: String,
    enabled: Boolean,
    interaction: MutableInteractionSource,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (enabled) LeafGreenDarkColors.SurfaceTopHighlight else LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.5f))
            .border(
                width = 0.9.dp,
                color = if (enabled) LeafGreenDarkColors.AccentBlue.copy(alpha = 0.65f) else LeafGreenDarkColors.SurfaceBorder.copy(alpha = 0.5f),
                shape = RoundedCornerShape(8.dp),
            )
            .clickable(interaction, null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = if (enabled) LeafGreenDarkColors.AccentBlue else LeafGreenDarkColors.TextMuted,
                fontFamily = LeafGreenDarkColors.UiFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
    }
}

@Composable
private fun SearchOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .height(26.dp)
            .clip(CircleShape)
            .background(if (selected) LeafGreenDarkColors.SurfaceTopHighlight else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) LeafGreenDarkColors.AccentBlue else LeafGreenDarkColors.SurfaceBorder,
                shape = CircleShape,
            )
            .clickable(interaction, null, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = if (selected) LeafGreenDarkColors.AccentBlue else LeafGreenDarkColors.TextSecondary,
                fontFamily = LeafGreenDarkColors.UiFontFamily,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
    }
}

@Composable
private fun SearchNavIconButton(
    enabled: Boolean,
    highlighted: Boolean = false,
    interaction: MutableInteractionSource,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val color = when {
        !enabled -> LeafGreenDarkColors.TextMuted
        highlighted -> LeafGreenDarkColors.AccentBlue
        else -> LeafGreenDarkColors.TextPrimary
    }
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(LeafGreenDarkColors.SurfaceTopHighlight.copy(alpha = if (enabled) 0.9f else 0.45f))
            .border(
                width = 0.9.dp,
                color = if (highlighted) LeafGreenDarkColors.AccentBlue.copy(alpha = 0.7f) else LeafGreenDarkColors.SurfaceBorder,
                shape = CircleShape,
            )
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
                .background(LeafGreenDarkColors.SurfaceBorder.copy(alpha = 0.72f)),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .background(LeafGreenDarkColors.EditorBarBackground)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            EditorToolButton(
                enabled = true,
                highlighted = searchActive,
                highlightColor = LeafGreenDarkColors.AccentBlue,
                onClick = onSearchClick,
            ) { color -> SearchLensIcon(color, Modifier.size(19.dp)) }

            EditorToolButton(
                enabled = true,
                highlighted = previewSupported,
                highlightColor = LeafGreenDarkColors.AccentPurple,
                muted = !previewSupported,
                onClick = onPreviewClick,
            ) { color -> PreviewPlayIcon(color, Modifier.size(19.dp)) }

            EditorToolButton(
                enabled = canUndo,
                onClick = onUndoClick,
            ) { color -> UndoRedoIcon(isUndo = true, color = color, modifier = Modifier.size(19.dp)) }

            EditorToolButton(
                enabled = canRedo,
                onClick = onRedoClick,
            ) { color -> UndoRedoIcon(isUndo = false, color = color, modifier = Modifier.size(19.dp)) }

            EditorToolButton(
                enabled = isDirty,
                highlighted = isDirty,
                highlightColor = LeafGreenDarkColors.AccentBlue,
                showBadgeDot = isDirty,
                onClick = onSaveClick,
            ) { color -> SaveDiskIcon(color, Modifier.size(19.dp)) }
        }
    }
}

@Composable
private fun EditorToolButton(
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
        !enabled || muted -> LeafGreenDarkColors.TextMuted.copy(alpha = 0.65f)
        highlighted -> highlightColor
        else -> LeafGreenDarkColors.TextPrimary
    }

    Box(
        modifier = Modifier
            .width(58.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .clickable(interaction, null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box {
            icon(contentColor)
            if (showBadgeDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(LeafGreenDarkColors.AccentAmber),
                )
            }
        }
    }
}

@Composable
fun EditorLiveSettingsSheet(
    prefs: EditorPreferences,
    onUpdate: (EditorPreferences) -> Unit,
    onDismiss: () -> Unit,
) {
    var draftPrefs by remember(prefs) { mutableStateOf(prefs) }
    val settingsScrollState = rememberScrollState()

    AdaptiveBottomSheet(onDismiss = onDismiss) { requestDismiss ->
        SheetTitleHeader(title = "编辑器设置")
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "此设置同时对通过目录或项目编辑的文件生效",
            style = TextStyle(
                color = LeafGreenDarkColors.TextMuted,
                fontFamily = LeafGreenDarkColors.UiFontFamily,
                fontSize = 11.5.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(settingsScrollState),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EditorOptionStepperRow(
                label = "字号",
                valueText = "${draftPrefs.fontSizeSp.roundToInt()} px",
                canDecrease = draftPrefs.fontSizeSp > 10f,
                canIncrease = draftPrefs.fontSizeSp < 20f,
                onDecrease = { draftPrefs = draftPrefs.copy(fontSizeSp = (draftPrefs.fontSizeSp - 1f).coerceAtLeast(10f)) },
                onIncrease = { draftPrefs = draftPrefs.copy(fontSizeSp = (draftPrefs.fontSizeSp + 1f).coerceAtMost(20f)) },
            )
            EditorOptionStepperRow(
                label = "行高倍率",
                valueText = String.format(java.util.Locale.US, "%.2f×", draftPrefs.lineHeightMultiplier),
                canDecrease = draftPrefs.lineHeightMultiplier > 1.16f,
                canIncrease = draftPrefs.lineHeightMultiplier < 2.19f,
                onDecrease = {
                    val next = ((draftPrefs.lineHeightMultiplier - 0.05f) * 100f).roundToInt() / 100f
                    draftPrefs = draftPrefs.copy(lineHeightMultiplier = next.coerceAtLeast(1.15f))
                },
                onIncrease = {
                    val next = ((draftPrefs.lineHeightMultiplier + 0.05f) * 100f).roundToInt() / 100f
                    draftPrefs = draftPrefs.copy(lineHeightMultiplier = next.coerceAtMost(2.2f))
                },
            )
            EditorSegmentedChoiceRow(
                label = "Tab 宽度",
                options = listOf(2 to "2", 4 to "4", 8 to "8"),
                selected = draftPrefs.tabSize,
                onSelect = { draftPrefs = draftPrefs.copy(tabSize = it) },
            )
            EditorSegmentedChoiceRow(
                label = "自动保存",
                options = listOf(0L to "关闭", 1500L to "1.5s", 3000L to "3s"),
                selected = draftPrefs.autosaveDelayMs,
                onSelect = { draftPrefs = draftPrefs.copy(autosaveDelayMs = it) },
            )

            HorizontalDivider(color = LeafGreenDarkColors.HairlineSeparator)

            EditorBooleanToggleRow("自动换行", draftPrefs.wordWrap) { draftPrefs = draftPrefs.copy(wordWrap = it) }
            EditorBooleanToggleRow("显示行号", draftPrefs.showLineNumbers) { draftPrefs = draftPrefs.copy(showLineNumbers = it) }
            EditorBooleanToggleRow("代码折叠", draftPrefs.codeFolding) { draftPrefs = draftPrefs.copy(codeFolding = it) }
            EditorBooleanToggleRow("软 Tab（空格缩进）", draftPrefs.softTab) { draftPrefs = draftPrefs.copy(softTab = it) }
            EditorBooleanToggleRow("自动缩进", draftPrefs.autoIndent) { draftPrefs = draftPrefs.copy(autoIndent = it) }
            EditorBooleanToggleRow("自动闭合括号/引号", draftPrefs.autoCloseBrackets) { draftPrefs = draftPrefs.copy(autoCloseBrackets = it) }
            EditorBooleanToggleRow("HTML 标签闭合与同步重命名", draftPrefs.autoCloseTags) { draftPrefs = draftPrefs.copy(autoCloseTags = it) }
            EditorBooleanToggleRow("彩虹括号", draftPrefs.rainbowBrackets) { draftPrefs = draftPrefs.copy(rainbowBrackets = it) }
            EditorBooleanToggleRow("本地词汇补全", draftPrefs.wordCompletion) { draftPrefs = draftPrefs.copy(wordCompletion = it) }
        }
        Spacer(modifier = Modifier.height(14.dp))
        SheetSingleActionButton(
            label = "保存",
            isPrimary = true,
            onClick = {
                onUpdate(draftPrefs)
                requestDismiss()
            },
        )
    }
}

@Composable
private fun EditorOptionStepperRow(
    label: String,
    valueText: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    val decInteraction = remember { MutableInteractionSource() }
    val incInteraction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = TextStyle(
                color = LeafGreenDarkColors.TextPrimary,
                fontFamily = LeafGreenDarkColors.UiFontFamily,
                fontSize = 13.5.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(LeafGreenDarkColors.SurfaceTopHighlight)
                    .border(1.dp, LeafGreenDarkColors.SurfaceBorder, CircleShape)
                    .clickable(decInteraction, null, enabled = canDecrease, onClick = onDecrease),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "−",
                    style = TextStyle(
                        color = if (canDecrease) LeafGreenDarkColors.TextPrimary else LeafGreenDarkColors.TextMuted,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
            Text(
                text = valueText,
                modifier = Modifier.widthIn(min = 48.dp),
                textAlign = TextAlign.Center,
                style = TextStyle(
                    color = LeafGreenDarkColors.AccentBlue,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(LeafGreenDarkColors.SurfaceTopHighlight)
                    .border(1.dp, LeafGreenDarkColors.SurfaceBorder, CircleShape)
                    .clickable(incInteraction, null, enabled = canIncrease, onClick = onIncrease),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+",
                    style = TextStyle(
                        color = if (canIncrease) LeafGreenDarkColors.TextPrimary else LeafGreenDarkColors.TextMuted,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
        }
    }
}

@Composable
private fun <T> EditorSegmentedChoiceRow(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = TextStyle(
                color = LeafGreenDarkColors.TextPrimary,
                fontFamily = LeafGreenDarkColors.UiFontFamily,
                fontSize = 13.5.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (value, text) ->
                val isSelected = value == selected
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .height(28.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) LeafGreenDarkColors.SurfaceTopHighlight else LeafGreenDarkColors.InputBackground)
                        .border(
                            1.dp,
                            if (isSelected) LeafGreenDarkColors.AccentBlue else LeafGreenDarkColors.SurfaceBorder,
                            CircleShape,
                        )
                        .clickable(interaction, null) { onSelect(value) }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = text,
                        style = TextStyle(
                            color = if (isSelected) LeafGreenDarkColors.AccentBlue else LeafGreenDarkColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorBooleanToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clickable(interaction, null) { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = TextStyle(
                color = LeafGreenDarkColors.TextPrimary,
                fontFamily = LeafGreenDarkColors.UiFontFamily,
                fontSize = 13.5.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(24.dp)
                .clip(CircleShape)
                .background(if (checked) LeafGreenDarkColors.AccentBlue.copy(alpha = 0.28f) else LeafGreenDarkColors.InputBackground)
                .border(
                    1.dp,
                    if (checked) LeafGreenDarkColors.AccentBlue else LeafGreenDarkColors.SurfaceBorder,
                    CircleShape,
                )
                .padding(3.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(if (checked) LeafGreenDarkColors.AccentBlue else LeafGreenDarkColors.TextMuted),
            )
        }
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
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val host = request?.url?.host
                                return host != "preview.termux.local"
                            }

                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): WebResourceResponse? {
                                val uri = request?.url ?: return null
                                if (uri.scheme == "data" || uri.host == "preview.termux.local") {
                                    return null
                                }
                                return WebResourceResponse(
                                    "text/plain",
                                    "UTF-8",
                                    403,
                                    "Blocked",
                                    emptyMap(),
                                    ByteArrayInputStream(ByteArray(0)),
                                )
                            }
                        }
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


private fun IntArray.logicalLineAt(offset: Int): Int {
    val result = binarySearch(offset)
    return if (result >= 0) result else (-result - 2).coerceAtLeast(0)
}
