package com.termux.x.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Context
import android.content.ContextWrapper
import android.util.LruCache
import android.view.WindowManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.termux.x.backend.LiveTerminalSurface
import com.termux.x.backend.TerminalSessions
import com.termux.x.update.AppUpdatePrompt
import com.termux.x.ui.components.BottomNavTab
import com.termux.x.ui.components.CreateFileEntryModal
import com.termux.x.ui.components.CreateNoteSheet
import com.termux.x.ui.components.DeleteNotesConfirmSheet
import com.termux.x.ui.components.FileActionToastPill
import com.termux.x.ui.components.FileCompressDialog
import com.termux.x.ui.components.FileDeleteConfirmDialog
import com.termux.x.ui.components.FileExtractDialog
import com.termux.x.ui.components.FilePropertiesSheet
import com.termux.x.ui.components.FileRenameDialog
import com.termux.x.ui.components.FileToolScreen
import com.termux.x.ui.components.TerminalSettingsOverlay
import com.termux.x.ui.components.MoveNotesGroupSheet
import com.termux.x.ui.components.NotesGroupManagerSheet
import com.termux.x.ui.components.NotesToolScreen
import com.termux.x.ui.components.RenameNoteSheet
import com.termux.x.ui.components.SessionManagerOverlay
import com.termux.x.ui.components.TargetDirectoryPickerSheet
import com.termux.x.ui.components.TerminalActivePromptBox
import com.termux.x.ui.components.TerminalBottomNavBar
import com.termux.x.ui.components.TerminalOutputRow
import com.termux.x.ui.components.VirtualKeyboardBar
import com.termux.x.ui.editor.CodeEditorOverlay
import com.termux.x.ui.editor.EditorLiveSettingsSheet
import com.termux.x.ui.model.DirectoryPickerPurpose
import com.termux.x.ui.model.EditExtensionFilter
import com.termux.x.ui.model.FileEntryType
import com.termux.x.ui.model.FileNode
import com.termux.x.ui.model.FileOperation
import com.termux.x.ui.model.FileToolMockData
import com.termux.x.ui.model.FileToolSection
import com.termux.x.ui.model.FileToolSortPrefs
import com.termux.x.ui.model.FileTypeFilter
import com.termux.x.ui.model.NoteGroup
import com.termux.x.ui.model.NoteItem
import com.termux.x.ui.model.NotesSession
import androidx.compose.runtime.produceState
import com.termux.x.ui.model.RealFileStorage
import com.termux.x.ui.model.TerminalDisplayPrefs
import com.termux.x.ui.model.TerminalFontResolver
import com.termux.x.ui.model.TerminalLine
import com.termux.x.ui.model.TerminalMockData
import com.termux.x.ui.model.TerminalSessionState
import com.termux.x.ui.model.TermuxGridDefaults
import com.termux.x.ui.model.ToolsSubTool
import com.termux.x.ui.model.VirtualKeyboardConfig
import com.termux.x.ui.model.VirtualKeyboardPrefs
import com.termux.x.ui.model.computeDefaultTermuxTextSizePx
import com.termux.x.ui.model.computeTerminalWidthSteps
import com.termux.x.ui.model.computeTermuxGridMetrics
import com.termux.x.ui.theme.LeafGreenDarkColors
import com.termux.x.ui.theme.TermuxXTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import java.io.File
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

private data class FileExtractFlowState(
    val sourceParentSegments: List<String>,
    val archiveNode: FileNode,
    val draftFolderName: String,
    val pickingTargetDir: Boolean = false,
    val isExecuting: Boolean = false,
)

private data class DirectoryListing(
    val path: List<String>,
    val entries: List<FileNode> = emptyList(),
    val error: String? = null,
)

private data class FileToastState(
    val message: String,
    val isError: Boolean = false,
    val version: Int = 0,
)

private sealed interface ActiveEditorTarget {
    data class FileDoc(
        val parentHomeSegments: List<String>,
        val node: FileNode,
    ) : ActiveEditorTarget

    data class NoteDoc(
        val note: NoteItem,
    ) : ActiveEditorTarget
}

private val NON_TEXT_BINARY_EXTENSIONS = setOf(
    "zip", "gz", "tar", "7z", "rar", "apk", "png", "jpg", "jpeg", "webp", "gif", "mp3", "mp4", "pdf",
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TerminalScreen(backend: TerminalSessions? = null) {
    val liveState = backend?.state?.collectAsState()?.value
    if (backend != null && liveState?.sessions.isNullOrEmpty()) {
        TerminalStartStatus(liveState?.error ?: "没有运行中的终端会话", backend::createSession)
        return
    }
    val context = LocalContext.current

    val realHomePath = remember(context) { RealFileStorage.homeDir(context).absolutePath }

    // 多会话状态：每个会话独立维护终端输出流、输入文本与真实工作目录
    var previewSessions by remember(realHomePath) {
        mutableStateOf(listOf(TerminalSessionState(id = 1L, workingDir = realHomePath)))
    }
    var previewActiveSessionId by remember { mutableLongStateOf(1L) }
    val sessions = liveState?.sessions ?: previewSessions
    val activeSessionId = liveState?.activeId ?: previewActiveSessionId
    var liveSurface by remember { mutableStateOf<LiveTerminalSurface?>(null) }
    var nextSessionId by remember { mutableLongStateOf(2L) }

    val activeSessionIndex = remember(sessions, activeSessionId) {
        sessions.indexOfFirst { it.id == activeSessionId }.coerceAtLeast(0)
    }
    val activeSession = sessions[activeSessionIndex]

    fun updateActiveSession(transform: (TerminalSessionState) -> TerminalSessionState) {
        previewSessions = previewSessions.map { session ->
            if (session.id == activeSession.id) transform(session) else session
        }
    }

    var focusTrigger by remember { mutableIntStateOf(0) }
    var selectedTab by remember { mutableStateOf(BottomNavTab.Terminal) }
    var activeToolsSubTool by remember { mutableStateOf(ToolsSubTool.Files) }
    var fileToolSection by remember { mutableStateOf(FileToolSection.Directory) }
    var storageInitialized by remember(context) { mutableStateOf(false) }
    var filesRevision by remember { mutableIntStateOf(0) }
    var directoryListing by remember(context) {
        mutableStateOf<DirectoryListing?>(null, referentialEqualityPolicy())
    }
    val directoryCache = remember(context) {
        object : LruCache<List<String>, List<FileNode>>(4096) {
            override fun sizeOf(key: List<String>, value: List<FileNode>): Int = value.size.coerceAtLeast(1)
        }
    }
    fun invalidateDirCache(vararg paths: List<String>) {
        RealFileStorage.invalidateSearchIndex()
        for (p in paths) {
            directoryCache.remove(p)
            if (p.isNotEmpty()) directoryCache.remove(p.dropLast(1))
        }
    }
    LaunchedEffect(context) {
        withContext(Dispatchers.IO) { RealFileStorage.initialize(context) }
        storageInitialized = true
    }
    var directoryPath by remember { mutableStateOf<List<String>>(emptyList()) }
    var projectPath by remember { mutableStateOf<List<String>>(emptyList()) }
    var systemStoragePath by remember { mutableStateOf<List<String>>(emptyList()) }
    var systemStorageSortOrder by remember(context) { mutableStateOf(FileToolSortPrefs.loadSystemStorageSort(context)) }
    var systemStorageTypeFilter by remember { mutableStateOf(FileTypeFilter.All) }
    var directorySortOrder by remember(context) { mutableStateOf(FileToolSortPrefs.loadDirectorySort(context)) }
    var projectSortOrder by remember(context) { mutableStateOf(FileToolSortPrefs.loadProjectSort(context)) }
    var directoryTypeFilter by remember { mutableStateOf(FileTypeFilter.All) }
    var projectTypeFilter by remember { mutableStateOf(FileTypeFilter.All) }
    var editExtensionFilter by remember { mutableStateOf(EditExtensionFilter.All) }
    var fileSelectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var createFileModalProjectOnly by remember { mutableStateOf<Boolean?>(null) }

    val filesVisible = selectedTab == BottomNavTab.Tools && activeToolsSubTool == ToolsSubTool.Files
    val sectionPath = when (fileToolSection) {
        FileToolSection.Directory -> directoryPath
        FileToolSection.Project -> projectPath
        FileToolSection.SystemStorage -> systemStoragePath
    }
    val currentFilePath = FileToolMockData.toHomeSegments(fileToolSection, sectionPath)
    LaunchedEffect(context, storageInitialized, filesVisible, currentFilePath, filesRevision) {
        if (!storageInitialized || !filesVisible) return@LaunchedEffect
        val cached = directoryCache.get(currentFilePath)
            ?: directoryListing?.takeIf { it.path == currentFilePath }?.entries
        val entries = try {
            runInterruptible(Dispatchers.IO) {
                RealFileStorage.scanDirectory(context, currentFilePath, cached.orEmpty())
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            directoryCache.remove(currentFilePath)
            directoryListing = DirectoryListing(currentFilePath, error = error.message ?: "无法读取目录")
            return@LaunchedEffect
        }

        val fitsCache = entries.size <= directoryCache.maxSize()
        if (fitsCache) directoryCache.put(currentFilePath, entries) else directoryCache.remove(currentFilePath)
        val currentListing = directoryListing
        if (currentListing?.path != currentFilePath || currentListing.entries !== entries || currentListing.error != null) {
            directoryListing = DirectoryListing(currentFilePath, entries)
        }
        val withCounts = try {
            runInterruptible(Dispatchers.IO) {
                RealFileStorage.loadDirectoryCounts(context, currentFilePath, entries)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return@LaunchedEffect
        }
        if (withCounts !== entries) {
            if (fitsCache) directoryCache.put(currentFilePath, withCounts)
            directoryListing = DirectoryListing(currentFilePath, withCounts)
        }
    }

    // 便签工具状态（本地 JSON 轻量持久化）与共用编辑器状态
    val loadedNotes by produceState<NotesSession?>(null, context) {
        value = NotesSession.open(context).await()
    }
    val notesSession = loadedNotes ?: run {
        TerminalStartStatus(null, null)
        return
    }
    var notesState by notesSession
    var selectedNoteIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showNotesGroupSheet by remember { mutableStateOf(false) }
    var showNotesSortSheet by remember { mutableStateOf(false) }
    var showCreateNoteSheet by remember { mutableStateOf(false) }
    var renamingNoteTarget by remember { mutableStateOf<NoteItem?>(null) }
    var movingNotesTarget by remember { mutableStateOf<List<NoteItem>?>(null) }
    var deletingNotesTarget by remember { mutableStateOf<List<NoteItem>?>(null) }
    var exportingNotesTarget by remember { mutableStateOf<List<NoteItem>?>(null) }
    var activeEditorTarget by remember { mutableStateOf<ActiveEditorTarget?>(null) }

    // 文件八项操作顶层弹窗状态
    var filePropertiesTarget by remember { mutableStateOf<Pair<FileNode, String>?>(null) }
    var fileRenameTarget by remember { mutableStateOf<FileRenameTarget?>(null) }
    var fileDeleteTarget by remember { mutableStateOf<FileDeleteTarget?>(null) }
    var fileTransferTarget by remember { mutableStateOf<FileTransferTarget?>(null) }
    var fileCompressState by remember { mutableStateOf<FileCompressFlowState?>(null) }
    var fileExtractState by remember { mutableStateOf<FileExtractFlowState?>(null) }
    var fileToast by remember { mutableStateOf<FileToastState?>(null) }

    val propertyNode = filePropertiesTarget?.first
    var propertyChildCount by remember(propertyNode) { mutableStateOf<Int?>(propertyNode?.knownChildCount) }
    LaunchedEffect(context, propertyNode) {
        if (propertyNode?.isDirectory != true || propertyNode.knownChildCount != null) return@LaunchedEffect
        try {
            propertyChildCount = runInterruptible(Dispatchers.IO) {
                RealFileStorage.countDirectChildren(context, propertyNode.id.split('/'))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            propertyChildCount = 0
        }
    }

    val loadDirectoryForPicker: suspend (List<String>) -> List<FileNode> = remember(context, directoryCache) {
        { segments ->
            val cached = directoryCache.get(segments)
            try {
                val entries = runInterruptible(Dispatchers.IO) {
                    RealFileStorage.scanDirectory(context, segments, cached.orEmpty())
                }
                if (entries.size <= directoryCache.maxSize()) {
                    directoryCache.put(segments, entries)
                } else {
                    directoryCache.remove(segments)
                }
                entries
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (FileToolMockData.sectionOf(segments) == FileToolSection.SystemStorage) throw error
                cached.orEmpty()
            }
        }
    }

    var keyboardConfig by remember(context) {
        mutableStateOf(VirtualKeyboardPrefs.load(context))
    }
    var savedTerminalTextSizePx by remember(context) {
        mutableStateOf(TerminalDisplayPrefs.loadTextSizePx(context))
    }
    var terminalColorPreset by remember(context) {
        mutableStateOf(TerminalDisplayPrefs.loadColorPreset(context))
    }
    var liveTerminalCols by remember { mutableIntStateOf(0) }
    var liveTerminalRows by remember { mutableIntStateOf(0) }
    var activeModifiers by remember { mutableStateOf(emptySet<String>()) }
    var showTerminalSettings by remember { mutableStateOf(false) }
    var updateRequest by remember { mutableIntStateOf(0) }
    var showSessionManager by remember { mutableStateOf(false) }
    val initialAutoFocusDoneRef = remember { booleanArrayOf(false) }

    fun showFileToast(message: String, isError: Boolean = false) {
        fileToast = FileToastState(
            message = message,
            isError = isError,
            version = (fileToast?.version ?: 0) + 1,
        )
    }

    var onStorageGranted by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun finishStorageRequest() {
        val then = onStorageGranted
        onStorageGranted = null
        if (RealFileStorage.hasSystemStorageAccess(context)) {
            then?.invoke()
        } else {
            showFileToast("需要授予系统存储权限", isError = true)
        }
    }
    val storagePermissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        finishStorageRequest()
    }
    val storageSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        finishStorageRequest()
    }
    fun openSystemStorage(onGranted: () -> Unit) {
        if (RealFileStorage.hasSystemStorageAccess(context)) {
            onGranted()
            return
        }
        if (onStorageGranted != null) return
        onStorageGranted = onGranted
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageLegacy()) {
            try {
                storageSettings.launch(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.fromParts("package", context.packageName, null)))
            } catch (_: ActivityNotFoundException) {
                finishStorageRequest()
            }
        } else {
            storagePermissions.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE))
        }
    }

    LaunchedEffect(liveState?.error) {
        liveState?.error?.let { showFileToast(it, isError = true) }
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
            if (activeEditorTarget == null) {
                focusManager.clearFocus(force = true)
                setImeLockedHidden()
            }
        },
    )

    val promptOuterMargin = TermuxGridDefaults.MARGIN_HORIZONTAL
    val promptInnerPadding = 6.dp
    val textHorizontalMargin = TermuxGridDefaults.MARGIN_HORIZONTAL

    val initialWidthPx = with(density) { configuration.screenWidthDp.dp.toPx().toInt() }
    var viewportWidthPx by remember(initialWidthPx) { mutableIntStateOf(initialWidthPx) }
    val viewportHeightRef = remember { intArrayOf(1) }

    val contentWidthPx = with(density) {
        (viewportWidthPx - (textHorizontalMargin * 2).toPx()).coerceAtLeast(160f)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var fontSignature by remember { mutableLongStateOf(TerminalFontResolver.currentSignature()) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val sig = TerminalFontResolver.currentSignature()
                if (sig != fontSignature) fontSignature = sig
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(activeSession.id, showTerminalSettings) {
        val sig = TerminalFontResolver.currentSignature()
        if (sig != fontSignature) fontSignature = sig
    }
    val terminalTypeface = remember(context, fontSignature) {
        TerminalFontResolver.resolve(context)
    }
    val defaultTermuxTextSizePx = remember(density.density) {
        computeDefaultTermuxTextSizePx(density.density)
    }
    val effectiveTerminalTextSizePx = savedTerminalTextSizePx ?: defaultTermuxTextSizePx

    val terminalWidthSteps = remember(contentWidthPx, density.density, terminalTypeface) {
        computeTerminalWidthSteps(
            viewWidthPx = contentWidthPx,
            density = density.density,
            typeface = terminalTypeface,
        )
    }

    // 严格遵循 Termux 宽度度量（默认 12dp 偶数像素字号 + 3dp 水平边距，或使用用户自定义列宽字号）
    val metrics = remember(contentWidthPx, density.density, savedTerminalTextSizePx, terminalTypeface) {
        computeTermuxGridMetrics(
            viewWidthPx = contentWidthPx,
            density = density.density,
            overrideTextSizePx = savedTerminalTextSizePx,
            typeface = terminalTypeface,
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

    val isImeVisible = WindowInsets.isImeVisible

    val handleVirtualKeyPress: (String) -> Unit = { key ->
        if (key == "KEYBOARD") {
            if (activeModifiers.isNotEmpty()) {
                activeModifiers = emptySet()
            }
            if (isImeVisible) {
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
                setImeLockedHidden()
                liveSurface?.hideKeyboard()
            } else {
                setImeAllowShow()
                if (backend != null) {
                    liveSurface?.showKeyboard()
                } else {
                    focusTrigger++
                    keyboardController?.show()
                }
            }
        } else if (key == "DRAWER") {
            if (activeModifiers.isNotEmpty()) {
                activeModifiers = emptySet()
            }
            if (showSessionManager) {
                showSessionManager = false
            } else {
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
                setImeLockedHidden()
                liveSurface?.hideKeyboard()
                showSessionManager = true
            }
        } else if (backend != null && key !in VirtualKeyboardConfig.MODIFIER_KEYS) {
            liveSurface?.sendVirtualKey(key)
            activeModifiers = emptySet()
        } else if (key in VirtualKeyboardConfig.MODIFIER_KEYS) {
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
        if (backend == null && activeSession.lines.size > TerminalMockData.initialWelcomeLines().size) {
            listState.animateScrollToItem(activeSession.lines.size)
        }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val imeInsets = WindowInsets.ime
    val navInsets = WindowInsets.navigationBars
    val isEditorOpen = activeEditorTarget != null

    var virtualKeyboardHeightPx by remember { mutableIntStateOf(0) }
    var settledImeExtraDp by remember { mutableStateOf(0.dp) }

    // 等待输入法高度变化稳定后更新一次终端底部留白（IME 滑行期间 0 重排，且不受 120ms 硬采样锁偏半程高度影响）
    LaunchedEffect(density, navBarBottom, isEditorOpen) {
        if (isEditorOpen) return@LaunchedEffect
        snapshotFlow { imeInsets.getBottom(density) }
            .distinctUntilChanged()
            .collectLatest { imeBottomPx ->
                if (imeBottomPx <= 0) {
                    settledImeExtraDp = 0.dp
                } else {
                    delay(80L)
                    val navReservedPx = with(density) { (navBarBottom + NAV_AREA_HEIGHT).toPx() }
                    val imeGapPx = with(density) { IME_KEYBOARD_BOTTOM_GAP.toPx() }
                    settledImeExtraDp = with(density) {
                        (imeBottomPx + imeGapPx - navReservedPx).coerceAtLeast(0f).toDp()
                    }
                    if (backend == null && selectedTab == BottomNavTab.Terminal) {
                        listState.animateScrollToItem(latestLineCount)
                    }
                }
            }
    }

    val virtualKeyboardHeightDp = if (selectedTab == BottomNavTab.Terminal && keyboardConfig.layoutMode.isVisible) {
        with(density) { virtualKeyboardHeightPx.toDp() }
    } else {
        0.dp
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LeafGreenDarkColors.TerminalBackground),
    ) {
        // 底层：固定于底部小白条安全区之上的底部导航栏。
        // 编辑器打开时跳过读取 imeInsets，避免后台同步触发多余渲染。
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer {
                    if (isEditorOpen) return@graphicsLayer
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
                activeToolsSubTool = activeToolsSubTool,
                fileSection = fileToolSection,
                noteGroupLabel = notesState.currentGroupName(),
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
                onTerminalSettingsClick = {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                    setImeLockedHidden()
                    showTerminalSettings = true
                },
                onSelectFileSection = { section ->
                    if (section == FileToolSection.SystemStorage) {
                        openSystemStorage {
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            setImeLockedHidden()
                            fileSelectedIds = emptySet()
                            systemStoragePath = emptyList()
                            fileToolSection = section
                        }
                    } else if (fileToolSection != section) {
                        fileSelectedIds = emptySet()
                        if (section == FileToolSection.Directory) directoryPath = emptyList()
                        fileToolSection = section
                    }
                },
                onNoteGroupClick = {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                    setImeLockedHidden()
                    showNotesGroupSheet = true
                },
                onNoteSortClick = {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                    setImeLockedHidden()
                    showNotesSortSheet = true
                },
                bottomOffsetFromScreen = navBarBottom + NAV_BOTTOM_EXTRA_MARGIN,
            )
        }

        // 中层：静态全高主内容区（终端流 / 文件 / 便签）。
        // 高度不随 WindowInsets.ime 逐帧变化，彻底消除输入法滑出/收起时的逐帧 Measure/Relayout 卡顿。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = navBarBottom + NAV_AREA_HEIGHT)
                .onSizeChanged { size ->
                    if (size.width > 0 && size.width != viewportWidthPx) {
                        viewportWidthPx = size.width
                    }
                    if (size.height > 0) {
                        viewportHeightRef[0] = size.height
                    }
                }
                .then(
                    if (backend == null && selectedTab == BottomNavTab.Terminal) {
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
            // 常驻保留真实 TerminalView 实例：切 Tab 仅切换可见性与光标闪烁，0 销毁重建 / 0 丢失滚动选区 / 0 重复加载字体
            if (backend != null) {
                val isTerminalVisible = selectedTab == BottomNavTab.Terminal
                AndroidView(
                    modifier = Modifier.fillMaxSize().padding(
                        top = statusBarTop + 4.dp,
                        bottom = 8.dp + virtualKeyboardHeightDp + settledImeExtraDp,
                        start = 3.dp,
                        end = 3.dp,
                    ),
                    factory = {
                        LiveTerminalSurface(
                            it,
                            backend,
                            effectiveTerminalTextSizePx,
                            terminalColorPreset,
                        ).also { surface ->
                            liveSurface = surface
                        }
                    },
                    update = { surface ->
                        surface.setHostInsets(
                            imePaddingPx = with(density) { settledImeExtraDp.roundToPx() },
                            toolbarHeightPx = with(density) { virtualKeyboardHeightDp.roundToPx() },
                        )
                        surface.modifiers = activeModifiers
                        surface.onModifiersConsumed = { activeModifiers = emptySet() }
                        surface.onRequestIme = setImeAllowShow
                        surface.onTerminalMetricsChanged = { cols, rows, _ ->
                            liveTerminalCols = cols
                            liveTerminalRows = rows
                        }
                        surface.setTerminalTextSizePx(effectiveTerminalTextSizePx)
                        surface.setTerminalTypeface(terminalTypeface)
                        surface.setColorPreset(terminalColorPreset)
                        surface.bind(activeSession.id)
                        surface.setSurfaceActive(isTerminalVisible)
                    },
                )
            }
            if (selectedTab == BottomNavTab.Terminal) {
                if (backend == null) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = statusBarTop + 4.dp,
                            bottom = 8.dp + virtualKeyboardHeightDp + settledImeExtraDp,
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
                }
            } else if (activeToolsSubTool == ToolsSubTool.Files) {
                    val activeFileSortOrder = when (fileToolSection) {
                        FileToolSection.Directory -> directorySortOrder
                        FileToolSection.Project -> projectSortOrder
                        FileToolSection.SystemStorage -> systemStorageSortOrder
                    }
                    val activeFileTypeFilter = when (fileToolSection) {
                        FileToolSection.Directory -> directoryTypeFilter
                        FileToolSection.Project -> projectTypeFilter
                        FileToolSection.SystemStorage -> systemStorageTypeFilter
                    }
                    val listing = directoryListing?.takeIf { it.path == currentFilePath }
                        ?: directoryCache.get(currentFilePath)?.let { DirectoryListing(currentFilePath, it) }
                    FileToolScreen(
                        section = fileToolSection,
                        filesRevision = filesRevision,
                        directoryEntries = listing?.entries.orEmpty(),
                        directoryLoading = listing == null,
                        directoryError = listing?.error,
                        onSearchFiles = { searchPath, searchSection, query, scope, excludeMode, filter ->
                            runInterruptible(Dispatchers.IO) {
                                RealFileStorage.searchFiles(
                                    context = context,
                                    currentHomeSegments = searchPath,
                                    section = searchSection,
                                    query = query,
                                    scope = scope,
                                    excludeMode = excludeMode,
                                    typeFilter = filter,
                                )
                            }
                        },
                        sectionPath = sectionPath,
                        sortOrder = activeFileSortOrder,
                        typeFilter = activeFileTypeFilter,
                        selectedIds = fileSelectedIds,
                        canOpenTerminal = liveState?.canChangeDirectory ?: true,
                        onSectionPathChange = { path ->
                            when (fileToolSection) {
                                FileToolSection.Directory -> directoryPath = path
                                FileToolSection.Project -> projectPath = path
                                FileToolSection.SystemStorage -> systemStoragePath = path
                            }
                            fileSelectedIds = emptySet()
                        },
                        onNavigateToHomeDirectory = { path ->
                            fileSelectedIds = emptySet()
                            val location = FileToolMockData.sectionOf(path)
                            when (location) {
                                FileToolSection.Directory -> directoryPath = path
                                FileToolSection.Project -> projectPath = path.drop(1)
                                FileToolSection.SystemStorage -> systemStoragePath = path.drop(1)
                            }
                            fileToolSection = location
                        },
                        onRequestShowImeWindowMode = setImeAllowShow,
                        onSortOrderChange = { newOrder ->
                            when (fileToolSection) {
                                FileToolSection.Directory -> {
                                    directorySortOrder = newOrder
                                    FileToolSortPrefs.saveDirectorySort(context, newOrder)
                                }
                                FileToolSection.Project -> {
                                    projectSortOrder = newOrder
                                    FileToolSortPrefs.saveProjectSort(context, newOrder)
                                }
                                FileToolSection.SystemStorage -> {
                                    systemStorageSortOrder = newOrder
                                    FileToolSortPrefs.saveSystemStorageSort(context, newOrder)
                                }
                            }
                        },
                        onTypeFilterChange = { newFilter ->
                            when (fileToolSection) {
                                FileToolSection.Directory -> directoryTypeFilter = newFilter
                                FileToolSection.Project -> projectTypeFilter = newFilter
                                FileToolSection.SystemStorage -> systemStorageTypeFilter = newFilter
                            }
                            fileSelectedIds = emptySet()
                        },
                        onSelectedIdsChange = { fileSelectedIds = it },
                        onSelectSubTool = { subTool ->
                            if (activeToolsSubTool != subTool) {
                                fileSelectedIds = emptySet()
                                selectedNoteIds = emptySet()
                                activeToolsSubTool = subTool
                            }
                        },
                        onOpenFile = { parentHomeSegments, node ->
                            val ext = node.name.substringAfterLast('.', "").lowercase()
                            if (ext in NON_TEXT_BINARY_EXTENSIONS) {
                                showFileToast("暂不支持以文本编辑该格式文件", isError = true)
                            } else {
                                coroutineScope.launch {
                                    val readResult = withContext(Dispatchers.IO) {
                                        RealFileStorage.readTextFile(context, parentHomeSegments, node.name)
                                    }
                                    readResult
                                        .onSuccess { text ->
                                            activeEditorTarget = ActiveEditorTarget.FileDoc(
                                                parentHomeSegments = parentHomeSegments,
                                                node = node.copy(content = text),
                                            )
                                        }
                                        .onFailure { err ->
                                            showFileToast(err.message ?: "无法读取文件", isError = true)
                                        }
                                }
                            }
                        },
                        onRequestCreateEntry = { isProjectRootOnly ->
                            createFileModalProjectOnly = isProjectRootOnly
                        },
                        onFileOperation = { operation, parentHomeSegments, selectedNodes ->
                            when (operation) {
                                FileOperation.Extract -> {
                                    val single = selectedNodes.singleOrNull()
                                        ?.takeIf { !it.isDirectory && FileTypeFilter.isArchiveFileName(it.name) }
                                        ?: return@FileToolScreen
                                    fileExtractState = FileExtractFlowState(
                                        sourceParentSegments = parentHomeSegments,
                                        archiveNode = single,
                                        draftFolderName = FileToolMockData.defaultExtractFolderName(single.name),
                                    )
                                }
                                FileOperation.Properties -> {
                                    val single = selectedNodes.singleOrNull() ?: return@FileToolScreen
                                    val absPath = RealFileStorage.toRealAbsolutePath(
                                        context,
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
                                    val targetAbsPath = RealFileStorage.toRealAbsolutePath(
                                        context,
                                        parentHomeSegments,
                                        singleDir.name,
                                    )
                                    if (backend != null) {
                                        val directory = runCatching {
                                            RealFileStorage.resolveFile(context, parentHomeSegments, singleDir.name)
                                        }.getOrNull()
                                        if (directory == null || !backend.changeDirectory(activeSession.id, directory)) {
                                            showFileToast("请在终端回到空提示符后重试", isError = true)
                                            return@FileToolScreen
                                        }
                                    }
                                    fileSelectedIds = emptySet()
                                    selectedTab = BottomNavTab.Terminal
                                    if (backend != null) return@FileToolScreen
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
                                        previewSessions = previewSessions + created
                                        previewActiveSessionId = newId
                                    }
                                }
                            }
                        },
                        statusBarTopPadding = statusBarTop,
                    )
                } else {
                    NotesToolScreen(
                        storeState = notesState,
                        extensionFilter = editExtensionFilter,
                        selectedNoteIds = selectedNoteIds,
                        onSelectedNoteIdsChange = { selectedNoteIds = it },
                        onSelectSubTool = { subTool ->
                            if (activeToolsSubTool != subTool) {
                                fileSelectedIds = emptySet()
                                selectedNoteIds = emptySet()
                                activeToolsSubTool = subTool
                            }
                        },
                        onChangeSortOrder = { newOrder ->
                            notesState = notesState.copy(sortOrder = newOrder)
                        },
                        onChangeExtensionFilter = { newFilter ->
                            editExtensionFilter = newFilter
                            selectedNoteIds = emptySet()
                        },
                        onRequestShowImeWindowMode = setImeAllowShow,
                        onOpenNote = { note ->
                            activeEditorTarget = ActiveEditorTarget.NoteDoc(note)
                        },
                        onRequestCreateNote = { showCreateNoteSheet = true },
                        onRequestOpenGroups = { showNotesGroupSheet = true },
                        onRequestRenameNote = { note -> renamingNoteTarget = note },
                        onRequestMoveNotes = { notes -> movingNotesTarget = notes },
                        onRequestExportNotes = { notes -> exportingNotesTarget = notes },
                        onRequestDeleteNotes = { notes -> deletingNotesTarget = notes },
                        statusBarTopPadding = statusBarTop,
                    )
                }
        }

        // 独立悬浮虚拟键盘层：纯 GPU graphicsLayer.translationY 紧跟输入法滑行，42 个键帽全程 0 重测 0 重排
        if (selectedTab == BottomNavTab.Terminal && keyboardConfig.layoutMode.isVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = navBarBottom + NAV_AREA_HEIGHT)
                    .graphicsLayer {
                        if (isEditorOpen) return@graphicsLayer
                        val imeBottomPx = imeInsets.getBottom(this)
                        val navBottomPx = navInsets.getBottom(this)
                        val navReservedPx = navBottomPx + NAV_AREA_HEIGHT.toPx()
                        val imeReservedPx = if (imeBottomPx > 0) {
                            imeBottomPx + IME_KEYBOARD_BOTTOM_GAP.toPx()
                        } else {
                            0f
                        }
                        val effectiveBottomPx = max(navReservedPx, imeReservedPx)
                        translationY = -(effectiveBottomPx - navReservedPx)
                    }
                    .background(LeafGreenDarkColors.TerminalBackground)
                    .onSizeChanged { size ->
                        if (size.height > 0 && size.height != virtualKeyboardHeightPx) {
                            virtualKeyboardHeightPx = size.height
                        }
                    },
            ) {
                VirtualKeyboardBar(
                    config = keyboardConfig,
                    activeModifiers = activeModifiers,
                    onKeyPress = handleVirtualKeyPress,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        if (backend != null) {
            AppUpdatePrompt(
                request = updateRequest,
                showNotice = selectedTab == BottomNavTab.Terminal && !showTerminalSettings &&
                    !showSessionManager && !isEditorOpen && !isImeVisible,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = navBarBottom + NAV_AREA_HEIGHT + virtualKeyboardHeightDp + 8.dp),
            )
        }

        // 顶层：主窗口内半屏「终端设置」弹窗（顶部按钮排切换「终端 / 键盘」）
        if (showTerminalSettings) {
            val displayCols = liveTerminalCols.takeIf { it > 0 } ?: metrics.columns
            val displayRows = liveTerminalRows.takeIf { it > 0 }
                ?: metrics.computeRows(viewportHeightRef[0].toFloat())
            TerminalSettingsOverlay(
                currentConfig = keyboardConfig,
                liveCols = displayCols,
                liveRows = displayRows,
                currentTextSizePx = effectiveTerminalTextSizePx,
                isUsingDefaultWidth = savedTerminalTextSizePx == null,
                widthSteps = terminalWidthSteps,
                colorPreset = terminalColorPreset,
                onSelectColorPreset = { preset ->
                    terminalColorPreset = preset
                    TerminalDisplayPrefs.saveColorPreset(context, preset)
                },
                onPreviewTextSizePx = { px ->
                    savedTerminalTextSizePx = px
                },
                onCommitTextSizePx = { px ->
                    savedTerminalTextSizePx = px
                    TerminalDisplayPrefs.saveTextSizePx(context, px)
                },
                onDismiss = { showTerminalSettings = false },
                onCheckUpdates = if (backend != null) {
                    {
                        showTerminalSettings = false
                        updateRequest++
                    }
                } else null,
                onSaveKeyboard = { updatedConfig ->
                    keyboardConfig = updatedConfig
                    if (!updatedConfig.layoutMode.isVisible) {
                        activeModifiers = emptySet()
                    }
                    VirtualKeyboardPrefs.save(context, updatedConfig)
                    showTerminalSettings = false
                },
            )
        }

        // 顶层：主窗口内半屏「会话管理」弹窗（高度与键盘设置一致，仅可通过下拉手动关闭）
        if (showSessionManager) {
            SessionManagerOverlay(
                sessions = sessions,
                activeSessionId = activeSession.id,
                onSelectSession = { id ->
                    activeModifiers = emptySet()
                    if (backend == null) previewActiveSessionId = id else backend.select(id)
                },
                onCreateSession = {
                    activeModifiers = emptySet()
                    if (backend != null) {
                        backend.createSession()
                    } else {
                        val newId = nextSessionId++
                        previewSessions = previewSessions + TerminalSessionState(id = newId)
                        previewActiveSessionId = newId
                    }
                },
                onRenameSession = { id, newName ->
                    if (backend != null) {
                        backend.rename(id, newName)
                    } else {
                        previewSessions = previewSessions.map { session ->
                            if (session.id == id) session.copy(name = newName) else session
                        }
                    }
                },
                onCloseSession = { id ->
                    if (backend != null) {
                        backend.close(id)
                    } else if (previewSessions.size > 1) {
                        val removeIndex = previewSessions.indexOfFirst { it.id == id }
                        val remaining = previewSessions.filterNot { it.id == id }
                        previewSessions = remaining
                        if (activeSessionId == id) {
                            val fallbackIndex = (removeIndex - 1).coerceIn(0, remaining.lastIndex)
                            previewActiveSessionId = remaining[fallbackIndex].id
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
            val targetHomeSegments = currentFilePath
            val existingNames = remember(directoryListing, targetHomeSegments) {
                val entries = directoryListing?.takeIf { it.path == targetHomeSegments }?.entries
                    ?: directoryCache.get(targetHomeSegments).orEmpty()
                entries.map { it.name }.toSet()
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
                    createFileModalProjectOnly = null
                    setImeLockedHidden()
                    coroutineScope.launch {
                        val createResult = withContext(Dispatchers.IO) {
                            RealFileStorage.createEntry(
                                context = context,
                                targetHomeSegments = targetHomeSegments,
                                name = name,
                                isDirectory = entryType != FileEntryType.File,
                            )
                        }
                        createResult
                            .onSuccess {
                                invalidateDirCache(targetHomeSegments)
                                filesRevision++
                            }
                            .onFailure { err ->
                                showFileToast(err.message ?: "创建失败", isError = true)
                            }
                    }
                },
            )
        }

        // 顶层：文件操作 — 「属性」半屏底部弹窗（内含路径展示与复制按钮，关闭后保留当前选中态）
        val activeProperties = filePropertiesTarget
        if (activeProperties != null) {
            val selected = activeProperties.first
            val details = propertyChildCount?.let {
                selected.copy(knownChildCount = it, childrenUnlisted = false)
            } ?: selected
            FilePropertiesSheet(
                node = details,
                absolutePath = activeProperties.second,
                onCopyPath = { showFileToast("已复制路径") },
                onDismiss = { filePropertiesTarget = null },
            )
        }

        // 顶层：文件操作 3 — 「命名」弹窗（成功后保留该对象选中态并同步会话工作目录）
        val activeRename = fileRenameTarget
        if (activeRename != null) {
            val siblingNames = remember(directoryListing, activeRename) {
                val entries = directoryListing?.takeIf { it.path == activeRename.parentHomeSegments }?.entries
                    ?: directoryCache.get(activeRename.parentHomeSegments).orEmpty()
                entries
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
                    val targetParent = activeRename.parentHomeSegments
                    val targetNode = activeRename.node
                    fileRenameTarget = null
                    setImeLockedHidden()
                    coroutineScope.launch {
                        val oldAbsPath = if (backend == null && targetNode.isDirectory) {
                            withContext(Dispatchers.IO) {
                                RealFileStorage.toRealAbsolutePath(context, targetParent, targetNode.name)
                            }
                        } else {
                            ""
                        }
                        val newAbsPath = if (backend == null && targetNode.isDirectory) {
                            withContext(Dispatchers.IO) {
                                RealFileStorage.toRealAbsolutePath(context, targetParent, newName)
                            }
                        } else {
                            ""
                        }
                        val renameResult = withContext(Dispatchers.IO) {
                            RealFileStorage.renameEntry(
                                context = context,
                                parentHomeSegments = targetParent,
                                oldName = targetNode.name,
                                newName = newName,
                            )
                        }
                        renameResult
                            .onSuccess { newNodeId ->
                                invalidateDirCache(targetParent, targetParent + targetNode.name)
                                filesRevision++
                                if (backend == null && targetNode.isDirectory) {
                                    previewSessions = previewSessions.map { s ->
                                        when {
                                            s.workingDir == oldAbsPath -> s.copy(workingDir = newAbsPath)
                                            s.workingDir.startsWith("$oldAbsPath/") -> {
                                                s.copy(workingDir = newAbsPath + s.workingDir.removePrefix(oldAbsPath))
                                            }
                                            else -> s
                                        }
                                    }
                                }
                                fileSelectedIds = setOf(newNodeId)
                                showFileToast("已重命名")
                            }
                            .onFailure { err ->
                                showFileToast(err.message ?: "重命名失败", isError = true)
                            }
                    }
                },
            )
        }

        // 顶层：文件操作 4 — 「删除」居中确认弹窗
        val activeDelete = fileDeleteTarget
        if (activeDelete != null) {
            suspend fun checkOccupied(): Boolean = withContext(Dispatchers.IO) {
                activeDelete.nodes.filter { it.isDirectory }.any { node ->
                    val target = runCatching {
                        RealFileStorage.resolveFile(context, activeDelete.parentHomeSegments, node.name).canonicalPath
                    }.getOrNull() ?: return@any false
                    sessions.any { session ->
                        val cwd = if (backend == null) session.workingDir else backend.terminal(session.id)?.cwd
                        val path = cwd?.takeIf { it.isNotEmpty() }?.let {
                            runCatching { File(it).canonicalPath }.getOrNull()
                        }
                        path == target || path?.startsWith("$target/") == true
                    }
                }
            }
            val blockedReason by produceState<String?>(initialValue = null, activeDelete, sessions) {
                value = if (checkOccupied()) "目录正被终端会话使用，无法删除" else null
            }
            FileDeleteConfirmDialog(
                selectedNodes = activeDelete.nodes,
                blockedReason = blockedReason,
                onDismiss = { fileDeleteTarget = null },
                onConfirmDelete = {
                    val names = activeDelete.nodes.map { it.name }
                    val parentSegments = activeDelete.parentHomeSegments
                    fileDeleteTarget = null
                    coroutineScope.launch {
                        if (checkOccupied()) {
                            showFileToast("目录正被终端会话使用，无法删除", isError = true)
                            return@launch
                        }
                        val result = withContext(Dispatchers.IO) {
                            RealFileStorage.deleteEntries(context, parentSegments, names)
                        }
                        invalidateDirCache(parentSegments)
                        filesRevision++
                        result
                            .onSuccess { deleted ->
                                fileSelectedIds = emptySet()
                                showFileToast("已删除 $deleted 项")
                            }
                            .onFailure { err ->
                                showFileToast(err.message ?: "删除失败", isError = true)
                            }
                    }
                },
            )
        }

        // 顶层：文件操作 5 & 6 — 「复制 / 移动」共用半屏目录选择器
        val activeTransfer = fileTransferTarget
        if (activeTransfer != null) {
            TargetDirectoryPickerSheet(
                purpose = activeTransfer.purpose,
                filesRevision = filesRevision,
                loadDirectory = loadDirectoryForPicker,
                initialSection = fileToolSection,
                openSystemStorage = { openSystemStorage(it) },
                sourceParentSegments = activeTransfer.sourceParentSegments,
                sourceNodes = activeTransfer.sourceNodes,
                onCreateFolderAt = { targetSegments, folderName ->
                    coroutineScope.launch {
                        val res = withContext(Dispatchers.IO) {
                            RealFileStorage.createEntry(
                                context = context,
                                targetHomeSegments = targetSegments,
                                name = folderName,
                                isDirectory = true,
                            )
                        }
                        res.onSuccess {
                            invalidateDirCache(targetSegments)
                            filesRevision++
                        }.onFailure { err ->
                            showFileToast(err.message ?: "新建目录失败", isError = true)
                        }
                    }
                },
                onConfirmTarget = { targetSegments ->
                    val sourceNodes = activeTransfer.sourceNodes
                    val sourceParentSegments = activeTransfer.sourceParentSegments
                    val names = sourceNodes.map { it.name }
                    val isCopy = activeTransfer.purpose == DirectoryPickerPurpose.Copy
                    fileTransferTarget = null
                    coroutineScope.launch {
                        val result = withContext(Dispatchers.IO) {
                            if (isCopy) {
                                RealFileStorage.copyEntries(context, sourceParentSegments, names, targetSegments)
                            } else {
                                RealFileStorage.moveEntries(context, sourceParentSegments, names, targetSegments)
                            }
                        }
                        invalidateDirCache(sourceParentSegments, targetSegments)
                        filesRevision++
                        result
                            .onSuccess { count ->
                                if (!isCopy && backend == null) {
                                    previewSessions = previewSessions.map { s ->
                                        var updatedDir = s.workingDir
                                        for (src in sourceNodes) {
                                            if (src.isDirectory) {
                                                val oldAbs = RealFileStorage.toRealAbsolutePath(
                                                    context,
                                                    sourceParentSegments,
                                                    src.name,
                                                )
                                                val newAbs = RealFileStorage.toRealAbsolutePath(
                                                    context,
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
                                }
                                fileSelectedIds = emptySet()
                                showFileToast(if (isCopy) "已复制 $count 项" else "已移动 $count 项")
                            }
                            .onFailure { err ->
                                showFileToast(err.message ?: if (isCopy) "复制失败" else "移动失败", isError = true)
                            }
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

            if (!activeCompress.pickingTargetDir) {
                val currentDirError = remember(
                    directoryListing,
                    activeCompress.sourceParentSegments,
                    activeCompress.sourceNodes,
                    finalZipName,
                ) {
                    if (FileToolMockData.validateSingleEntryName(normalizedBase) != null) {
                        null
                    } else {
                        val targetEntries = directoryListing?.takeIf { it.path == activeCompress.sourceParentSegments }?.entries
                            ?: directoryCache.get(activeCompress.sourceParentSegments).orEmpty()
                        FileToolMockData.validateTransferTargetEntries(
                            purpose = DirectoryPickerPurpose.Compress,
                            targetEntries = targetEntries,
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
                        val sourceParentSegments = activeCompress.sourceParentSegments
                        val names = activeCompress.sourceNodes.map { it.name }
                        fileCompressState = activeCompress.copy(isExecuting = true)
                        coroutineScope.launch {
                            val result = withContext(Dispatchers.IO) {
                                RealFileStorage.compressToZip(
                                    context = context,
                                    sourceParentSegments = sourceParentSegments,
                                    names = names,
                                    targetHomeSegments = sourceParentSegments,
                                    zipFileName = zipName,
                                )
                            }
                            invalidateDirCache(sourceParentSegments)
                            filesRevision++
                            fileCompressState = null
                            result
                                .onSuccess {
                                    fileSelectedIds = emptySet()
                                    showFileToast("已创建压缩包")
                                }
                                .onFailure { err ->
                                    showFileToast(err.message ?: "压缩失败", isError = true)
                                }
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
                    filesRevision = filesRevision,
                    loadDirectory = loadDirectoryForPicker,
                    initialSection = fileToolSection,
                    openSystemStorage = { openSystemStorage(it) },
                    sourceParentSegments = activeCompress.sourceParentSegments,
                    sourceNodes = activeCompress.sourceNodes,
                    archiveFileName = finalZipName,
                    onCreateFolderAt = { targetSegments, folderName ->
                        coroutineScope.launch {
                            val res = withContext(Dispatchers.IO) {
                                RealFileStorage.createEntry(
                                    context = context,
                                    targetHomeSegments = targetSegments,
                                    name = folderName,
                                    isDirectory = true,
                                )
                            }
                            res.onSuccess {
                                invalidateDirCache(targetSegments)
                                filesRevision++
                            }.onFailure { err ->
                                showFileToast(err.message ?: "新建目录失败", isError = true)
                            }
                        }
                    },
                    onConfirmTarget = { targetSegments ->
                        val sourceParentSegments = activeCompress.sourceParentSegments
                        val names = activeCompress.sourceNodes.map { it.name }
                        fileCompressState = null
                        coroutineScope.launch {
                            val result = withContext(Dispatchers.IO) {
                                RealFileStorage.compressToZip(
                                    context = context,
                                    sourceParentSegments = sourceParentSegments,
                                    names = names,
                                    targetHomeSegments = targetSegments,
                                    zipFileName = finalZipName,
                                )
                            }
                            invalidateDirCache(targetSegments)
                            filesRevision++
                            result
                                .onSuccess {
                                    fileSelectedIds = emptySet()
                                    showFileToast("已创建压缩包")
                                }
                                .onFailure { err ->
                                    showFileToast(err.message ?: "压缩失败", isError = true)
                                }
                        }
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

        // 顶层：文件操作 — 「解压」弹窗及指定目录保存流程
        val activeExtract = fileExtractState
        if (activeExtract != null) {
            val trimmedFolder = activeExtract.draftFolderName.trim()
            if (!activeExtract.pickingTargetDir) {
                val currentDirError = remember(
                    directoryListing,
                    activeExtract.sourceParentSegments,
                    activeExtract.archiveNode,
                    trimmedFolder,
                ) {
                    if (FileToolMockData.validateSingleEntryName(trimmedFolder) != null) {
                        null
                    } else {
                        val targetEntries = directoryListing?.takeIf { it.path == activeExtract.sourceParentSegments }?.entries
                            ?: directoryCache.get(activeExtract.sourceParentSegments).orEmpty()
                        FileToolMockData.validateTransferTargetEntries(
                            purpose = DirectoryPickerPurpose.Extract,
                            targetEntries = targetEntries,
                            sourceParentSegments = activeExtract.sourceParentSegments,
                            sourceNodes = listOf(activeExtract.archiveNode),
                            targetSegments = activeExtract.sourceParentSegments,
                            archiveFileName = trimmedFolder,
                        )
                    }
                }
                FileExtractDialog(
                    archiveName = activeExtract.archiveNode.name,
                    outputFolderName = activeExtract.draftFolderName,
                    onOutputFolderNameChange = { updated ->
                        fileExtractState = activeExtract.copy(draftFolderName = updated)
                    },
                    currentDirError = currentDirError,
                    isExecuting = activeExtract.isExecuting,
                    onRequestShowImeWindowMode = setImeAllowShow,
                    onExtractToCurrentDirectory = { folderName ->
                        setImeLockedHidden()
                        val sourceParentSegments = activeExtract.sourceParentSegments
                        val archiveName = activeExtract.archiveNode.name
                        fileExtractState = activeExtract.copy(isExecuting = true)
                        coroutineScope.launch {
                            val result = withContext(Dispatchers.IO) {
                                RealFileStorage.extractArchive(
                                    context = context,
                                    sourceParentSegments = sourceParentSegments,
                                    archiveName = archiveName,
                                    targetHomeSegments = sourceParentSegments,
                                    outputFolderName = folderName,
                                )
                            }
                            invalidateDirCache(sourceParentSegments)
                            filesRevision++
                            fileExtractState = null
                            result
                                .onSuccess {
                                    fileSelectedIds = emptySet()
                                    showFileToast("已解压至 $folderName")
                                }
                                .onFailure { err ->
                                    showFileToast(err.message ?: "解压失败", isError = true)
                                }
                        }
                    },
                    onChooseTargetDirectory = {
                        setImeLockedHidden()
                        fileExtractState = activeExtract.copy(pickingTargetDir = true)
                    },
                    onDismiss = {
                        fileExtractState = null
                        setImeLockedHidden()
                    },
                )
            } else {
                TargetDirectoryPickerSheet(
                    purpose = DirectoryPickerPurpose.Extract,
                    filesRevision = filesRevision,
                    loadDirectory = loadDirectoryForPicker,
                    initialSection = fileToolSection,
                    openSystemStorage = { openSystemStorage(it) },
                    sourceParentSegments = activeExtract.sourceParentSegments,
                    sourceNodes = listOf(activeExtract.archiveNode),
                    archiveFileName = trimmedFolder,
                    onCreateFolderAt = { targetSegments, folderName ->
                        coroutineScope.launch {
                            val res = withContext(Dispatchers.IO) {
                                RealFileStorage.createEntry(
                                    context = context,
                                    targetHomeSegments = targetSegments,
                                    name = folderName,
                                    isDirectory = true,
                                )
                            }
                            res.onSuccess {
                                invalidateDirCache(targetSegments)
                                filesRevision++
                            }.onFailure { err ->
                                showFileToast(err.message ?: "新建目录失败", isError = true)
                            }
                        }
                    },
                    onConfirmTarget = { targetSegments ->
                        val sourceParentSegments = activeExtract.sourceParentSegments
                        val archiveName = activeExtract.archiveNode.name
                        fileExtractState = null
                        coroutineScope.launch {
                            val result = withContext(Dispatchers.IO) {
                                RealFileStorage.extractArchive(
                                    context = context,
                                    sourceParentSegments = sourceParentSegments,
                                    archiveName = archiveName,
                                    targetHomeSegments = targetSegments,
                                    outputFolderName = trimmedFolder,
                                )
                            }
                            invalidateDirCache(targetSegments)
                            filesRevision++
                            result
                                .onSuccess {
                                    fileSelectedIds = emptySet()
                                    showFileToast("已解压至 $trimmedFolder")
                                }
                                .onFailure { err ->
                                    showFileToast(err.message ?: "解压失败", isError = true)
                                }
                        }
                    },
                    onRequestShowImeWindowMode = setImeAllowShow,
                    onLockImeHidden = setImeLockedHidden,
                    onDismiss = {
                        fileExtractState = activeExtract.copy(pickingTargetDir = false)
                    },
                )
            }
        }

        // 顶层：便签「分组管理」固定半屏面板
        if (showNotesGroupSheet) {
            NotesGroupManagerSheet(
                storeState = notesState,
                onSelectGroup = { groupId ->
                    notesState = notesState.copy(selectedGroupId = groupId)
                    selectedNoteIds = emptySet()
                },
                onCreateGroup = { groupName ->
                    val newGroup = NoteGroup(
                        id = "grp_${System.currentTimeMillis()}",
                        name = groupName,
                        deletable = true,
                    )
                    notesState = notesState.copy(
                        groups = notesState.groups + newGroup,
                        selectedGroupId = newGroup.id,
                    )
                    selectedNoteIds = emptySet()
                },
                onRenameGroup = { groupId, newName ->
                    notesState = notesState.copy(
                        groups = notesState.groups.map { g ->
                            if (g.id == groupId) g.copy(name = newName) else g
                        },
                    )
                },
                onDeleteGroup = { groupId, deleteNotes ->
                    val remainingGroups = notesState.groups.filterNot { it.id == groupId }
                    val updatedNotes = if (deleteNotes) {
                        notesState.notes.filterNot { it.groupId == groupId }
                    } else {
                        notesState.notes.map { n ->
                            if (n.groupId == groupId) n.copy(groupId = NoteGroup.UNGROUPED_ID) else n
                        }
                    }
                    val nextSelected = if (notesState.selectedGroupId == groupId) {
                        NoteGroup.ALL_ID
                    } else {
                        notesState.selectedGroupId
                    }
                    notesState = notesState.copy(
                        groups = remainingGroups,
                        notes = updatedNotes,
                        selectedGroupId = nextSelected,
                    )
                    selectedNoteIds = emptySet()
                },
                onRequestShowImeWindowMode = setImeAllowShow,
                onLockImeHidden = setImeLockedHidden,
                onDismiss = { showNotesGroupSheet = false },
            )
        }

        // 顶层：目录/项目与编辑页共用文本编辑器设置面板（支持下拉关闭，点击「保存」落盘生效）
        if (showNotesSortSheet) {
            EditorLiveSettingsSheet(
                prefs = notesState.editorPrefs,
                onUpdate = { prefs ->
                    val updated = notesState.copy(editorPrefs = prefs)
                    notesState = updated
                    showFileToast("已保存编辑器设置")
                },
                onDismiss = { showNotesSortSheet = false },
            )
        }

        // 顶层：便签「新建便签」自适应底部弹窗（创建后立即打开编辑器）
        if (showCreateNoteSheet) {
            val targetGroupId = if (notesState.selectedGroupId == NoteGroup.ALL_ID) {
                NoteGroup.UNGROUPED_ID
            } else {
                notesState.selectedGroupId
            }
            val existingNamesInGroup = remember(notesState.notes, targetGroupId) {
                notesState.notes.filter { it.groupId == targetGroupId }.map { it.name }.toSet()
            }
            CreateNoteSheet(
                existingNames = existingNamesInGroup,
                onRequestShowImeWindowMode = setImeAllowShow,
                onDismiss = {
                    showCreateNoteSheet = false
                    setImeLockedHidden()
                },
                onConfirm = { fileName ->
                    val created = NoteItem(
                        id = "note_${System.currentTimeMillis()}",
                        name = fileName,
                        groupId = targetGroupId,
                        content = "",
                        modifiedAtMs = System.currentTimeMillis(),
                    )
                    notesState = notesState.copy(notes = listOf(created) + notesState.notes)
                    showCreateNoteSheet = false
                    activeEditorTarget = ActiveEditorTarget.NoteDoc(created)
                },
            )
        }

        // 顶层：便签「命名」自适应底部弹窗
        val activeRenameNote = renamingNoteTarget
        if (activeRenameNote != null) {
            val siblingNoteNames = remember(notesState.notes, activeRenameNote) {
                notesState.notes
                    .filter { it.groupId == activeRenameNote.groupId && it.id != activeRenameNote.id }
                    .map { it.name }
                    .toSet()
            }
            RenameNoteSheet(
                note = activeRenameNote,
                siblingNames = siblingNoteNames,
                onRequestShowImeWindowMode = setImeAllowShow,
                onDismiss = {
                    renamingNoteTarget = null
                    setImeLockedHidden()
                },
                onConfirm = { newName ->
                    notesState = notesState.copy(
                        notes = notesState.notes.map { n ->
                            if (n.id == activeRenameNote.id) {
                                n.copy(name = newName, modifiedAtMs = System.currentTimeMillis())
                            } else {
                                n
                            }
                        },
                    )
                    selectedNoteIds = setOf(activeRenameNote.id)
                    renamingNoteTarget = null
                    setImeLockedHidden()
                    showFileToast("已重命名")
                },
            )
        }

        // 顶层：便签「移动到分组」自适应底部弹窗
        val activeMoveNotes = movingNotesTarget
        if (activeMoveNotes != null) {
            MoveNotesGroupSheet(
                groups = notesState.groups,
                selectedCount = activeMoveNotes.size,
                onSelectTargetGroup = { targetGroupId ->
                    val moveIds = activeMoveNotes.map { it.id }.toSet()
                    notesState = notesState.copy(
                        notes = notesState.notes.map { n ->
                            if (n.id in moveIds) n.copy(groupId = targetGroupId) else n
                        },
                    )
                    selectedNoteIds = emptySet()
                    movingNotesTarget = null
                    showFileToast("已移动 ${activeMoveNotes.size} 项文件")
                },
                onDismiss = { movingNotesTarget = null },
            )
        }

        // 顶层：便签「删除」自适应底部确认弹窗
        val activeDeleteNotes = deletingNotesTarget
        if (activeDeleteNotes != null) {
            DeleteNotesConfirmSheet(
                notes = activeDeleteNotes,
                onDismiss = { deletingNotesTarget = null },
                onConfirmDelete = {
                    val delIds = activeDeleteNotes.map { it.id }.toSet()
                    notesState = notesState.copy(
                        notes = notesState.notes.filterNot { it.id in delIds },
                    )
                    selectedNoteIds = emptySet()
                    deletingNotesTarget = null
                    showFileToast("已删除 ${activeDeleteNotes.size} 项文件")
                },
            )
        }

        // 顶层：便签「导出至文件目录」（直接复用目标目录选择器并真实写入磁盘）
        val activeExportNotes = exportingNotesTarget
        if (activeExportNotes != null) {
            val exportNodes = remember(activeExportNotes) {
                activeExportNotes.map { n ->
                    FileNode(
                        id = "export_${n.id}",
                        name = n.name,
                        type = FileEntryType.File,
                        sizeBytes = n.sizeBytes,
                        sizeText = n.sizeText,
                        modifiedAtMs = n.modifiedAtMs,
                        content = n.content,
                    )
                }
            }
            TargetDirectoryPickerSheet(
                purpose = DirectoryPickerPurpose.Copy,
                filesRevision = filesRevision,
                loadDirectory = loadDirectoryForPicker,
                openSystemStorage = { openSystemStorage(it) },
                sourceParentSegments = listOf("__notes_virtual__"),
                sourceNodes = exportNodes,
                onCreateFolderAt = { targetSegments, folderName ->
                    coroutineScope.launch {
                        val res = withContext(Dispatchers.IO) {
                            RealFileStorage.createEntry(
                                context = context,
                                targetHomeSegments = targetSegments,
                                name = folderName,
                                isDirectory = true,
                            )
                        }
                        res.onSuccess {
                            invalidateDirCache(targetSegments)
                            filesRevision++
                        }.onFailure { err ->
                            showFileToast(err.message ?: "新建目录失败", isError = true)
                        }
                    }
                },
                onConfirmTarget = { targetSegments ->
                    val items = activeExportNotes.map { it.name to it.content }
                    exportingNotesTarget = null
                    coroutineScope.launch {
                        val result = withContext(Dispatchers.IO) {
                            RealFileStorage.exportFilesToDirectory(context, items, targetSegments)
                        }
                        invalidateDirCache(targetSegments)
                        filesRevision++
                        result
                            .onSuccess { count ->
                                selectedNoteIds = emptySet()
                                showFileToast("已导出 $count 项文件")
                            }
                            .onFailure { err ->
                                showFileToast(err.message ?: "导出失败", isError = true)
                            }
                    }
                },
                onRequestShowImeWindowMode = setImeAllowShow,
                onLockImeHidden = setImeLockedHidden,
                onDismiss = { exportingNotesTarget = null },
            )
        }

        // 最顶层：文件管理器与便签工具共用的全屏原生代码/文本编辑器
        val editorTarget = activeEditorTarget
        if (editorTarget != null) {
            when (editorTarget) {
                is ActiveEditorTarget.FileDoc -> {
                    CodeEditorOverlay(
                        documentId = "file_${editorTarget.node.id}",
                        fileName = editorTarget.node.name,
                        initialContent = editorTarget.node.content,
                        editorPrefs = notesState.editorPrefs,
                        onEditorPrefsChange = { updatedPrefs ->
                            notesState = notesState.copy(editorPrefs = updatedPrefs)
                        },
                        onRequestShowImeWindowMode = setImeAllowShow,
                        onLockImeHidden = setImeLockedHidden,
                        onSave = { updatedContent ->
                            val saveParent = editorTarget.parentHomeSegments
                            val saveFileName = editorTarget.node.name
                            coroutineScope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    RealFileStorage.writeTextFile(
                                        context = context,
                                        parentHomeSegments = saveParent,
                                        fileName = saveFileName,
                                        content = updatedContent,
                                    )
                                }
                                res.onSuccess {
                                    invalidateDirCache(saveParent)
                                    filesRevision++
                                }.onFailure { err ->
                                    showFileToast(err.message ?: "保存文件失败", isError = true)
                                }
                            }
                        },
                        onClose = { activeEditorTarget = null },
                    )
                }
                is ActiveEditorTarget.NoteDoc -> {
                    CodeEditorOverlay(
                        documentId = "note_${editorTarget.note.id}",
                        fileName = editorTarget.note.name,
                        initialContent = editorTarget.note.content,
                        editorPrefs = notesState.editorPrefs,
                        onEditorPrefsChange = { updatedPrefs ->
                            notesState = notesState.copy(editorPrefs = updatedPrefs)
                        },
                        onRequestShowImeWindowMode = setImeAllowShow,
                        onLockImeHidden = setImeLockedHidden,
                        onSave = { updatedContent ->
                            val updatedState = notesState.copy(
                                notes = notesState.notes.map { n ->
                                    if (n.id == editorTarget.note.id) {
                                        n.copy(
                                            content = updatedContent,
                                            modifiedAtMs = System.currentTimeMillis(),
                                        )
                                    } else {
                                        n
                                    }
                                },
                            )
                            notesState = updatedState
                        },
                        onClose = { activeEditorTarget = null },
                    )
                }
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

@Composable
internal fun TerminalStartStatus(message: String?, retry: (() -> Unit)?) {
    Box(
        modifier = Modifier.fillMaxSize().background(LeafGreenDarkColors.TerminalBackground)
            .safeDrawingPadding().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (message != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(message, color = LeafGreenDarkColors.TextPrimary)
                if (retry != null) {
                    Button(onClick = retry, modifier = Modifier.padding(top = 12.dp)) {
                        Text("重试")
                    }
                }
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
