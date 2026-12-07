package com.termux.x.ui.components

import android.view.WindowInsets as AndroidWindowInsets
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.termux.x.ui.model.EditExtensionFilter
import com.termux.x.ui.model.EntrySortOrder
import com.termux.x.ui.model.FileToolMockData
import com.termux.x.ui.model.FileTypeFilter
import com.termux.x.ui.model.FileViewMode
import com.termux.x.ui.model.NoteGroup
import com.termux.x.ui.model.NoteItem
import com.termux.x.ui.model.NotesStoreState
import com.termux.x.ui.model.ToolsSubTool
import com.termux.x.ui.theme.LeafGreenDarkColors
import kotlinx.coroutines.launch

private val NoteCardBgIdle = LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.50f)
private val NoteCardBorderIdle = LeafGreenDarkColors.SurfaceBorder.copy(alpha = 0.72f)
private val NoteSearchBg = LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.62f)

/**
 * 「工具」页共用底部 iOS 立体分段切换器：凹陷轨道 + 微凸立体滑块，内置双层立体「文件」「编辑」图标。
 */
@Composable
fun ToolsShortcutDock(
    activeSubTool: ToolsSubTool,
    onSelectSubTool: (ToolsSubTool) -> Unit,
    modifier: Modifier = Modifier,
) {
    val trackShape = remember { RoundedCornerShape(15.dp) }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .recessedWell(shape = trackShape)
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ToolDockSegmentItem(
                label = ToolsSubTool.Files.title,
                selected = activeSubTool == ToolsSubTool.Files,
                onClick = { onSelectSubTool(ToolsSubTool.Files) },
            ) { selected ->
                FileFolderIcon(
                    color = if (selected) LeafGreenDarkColors.AccentAmber else LeafGreenDarkColors.TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }

            ToolDockSegmentItem(
                label = ToolsSubTool.Notes.title,
                selected = activeSubTool == ToolsSubTool.Notes,
                onClick = { onSelectSubTool(ToolsSubTool.Notes) },
            ) { selected ->
                EditToolIcon(
                    color = if (selected) LeafGreenDarkColors.AccentCyan else LeafGreenDarkColors.TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ToolDockSegmentItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable (Boolean) -> Unit,
) {
    val shape = remember { RoundedCornerShape(11.dp) }
    val interaction = remember { MutableInteractionSource() }
    val textColor = if (selected) LeafGreenDarkColors.AccentBlue else LeafGreenDarkColors.TextMuted

    Row(
        modifier = Modifier
            .height(38.dp)
            .then(
                if (selected) {
                    Modifier.tactileSurface(
                        shape = shape,
                        topColor = LeafGreenDarkColors.CapsuleSliderTop,
                        bottomColor = LeafGreenDarkColors.SurfaceContainer,
                        elevation = 4.dp,
                    )
                } else {
                    Modifier.clip(shape)
                },
            )
            .clickable(interaction, null, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        icon(selected)
        Text(
            text = label,
            style = TextStyle(
                color = textColor,
                fontFamily = LeafGreenDarkColors.UiFontFamily,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
    }
}

/**
 * Tokyo Night 深色极简风「编辑」工具主界面：
 * 融入分组、搜索、列表/网格切换、排序、后缀筛选、长按多选、导出与原生编辑器能力。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotesToolScreen(
    storeState: NotesStoreState,
    extensionFilter: EditExtensionFilter,
    selectedNoteIds: Set<String>,
    onSelectedNoteIdsChange: (Set<String>) -> Unit,
    onSelectSubTool: (ToolsSubTool) -> Unit,
    onChangeSortOrder: (EntrySortOrder) -> Unit,
    onChangeExtensionFilter: (EditExtensionFilter) -> Unit,
    onRequestShowImeWindowMode: () -> Unit,
    onOpenNote: (NoteItem) -> Unit,
    onRequestCreateNote: () -> Unit,
    onRequestOpenGroups: () -> Unit,
    onRequestRenameNote: (NoteItem) -> Unit,
    onRequestMoveNotes: (List<NoteItem>) -> Unit,
    onRequestExportNotes: (List<NoteItem>) -> Unit,
    onRequestDeleteNotes: (List<NoteItem>) -> Unit,
    statusBarTopPadding: Dp,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var viewMode by remember { mutableStateOf(FileViewMode.List) }
    val haptic = LocalHapticFeedback.current

    val displayedNotes = remember(
        storeState.notes,
        storeState.selectedGroupId,
        storeState.sortOrder,
        searchQuery,
        extensionFilter,
    ) {
        storeState.filteredAndSortedNotes(searchQuery, extensionFilter)
    }

    val groupNameMap = remember(storeState.groups) {
        storeState.groups.associate { it.id to it.name }
    }

    val selectedNotes = remember(displayedNotes, selectedNoteIds) {
        if (selectedNoteIds.isEmpty()) emptyList() else displayedNotes.filter { it.id in selectedNoteIds }
    }
    val isSelectionMode = selectedNotes.isNotEmpty()

    fun toggleSelect(id: String) {
        val next = if (id in selectedNoteIds) selectedNoteIds - id else selectedNoteIds + id
        onSelectedNoteIdsChange(next)
    }

    BackHandler(enabled = isSelectionMode || searchQuery.isNotEmpty()) {
        when {
            isSelectionMode -> onSelectedNoteIdsChange(emptySet())
            searchQuery.isNotEmpty() -> searchQuery = ""
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LeafGreenDarkColors.TerminalBackground)
            .padding(top = statusBarTopPadding + 8.dp),
    ) {
        // 顶部 iOS 大标题行：编辑 + 分组胶囊 + 显示模式/排序/后缀筛选
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(36.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "编辑",
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextPrimary,
                        fontFamily = LeafGreenDarkColors.UiFontFamily,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 1,
                )
                val groupTapInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(CircleShape)
                        .background(LeafGreenDarkColors.AccentAmber.copy(alpha = 0.16f))
                        .clickable(groupTapInteraction, null) {
                            if (!isSelectionMode) onRequestOpenGroups()
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = storeState.currentGroupName(),
                        style = TextStyle(
                            color = LeafGreenDarkColors.AccentAmber,
                            fontFamily = LeafGreenDarkColors.UiFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val toggleShape = remember { RoundedCornerShape(11.dp) }
                val toggleInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .tactileSurface(shape = toggleShape, elevation = 3.dp)
                        .clickable(
                            interactionSource = toggleInteraction,
                            indication = null,
                            onClick = {
                                viewMode = if (viewMode == FileViewMode.List) {
                                    FileViewMode.Grid
                                } else {
                                    FileViewMode.List
                                }
                            },
                        )
                        .semantics {
                            contentDescription = if (viewMode == FileViewMode.List) "切换为网格视图" else "切换为列表视图"
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (viewMode == FileViewMode.List) {
                        GridToggleIcon(
                            color = LeafGreenDarkColors.TextPrimary.copy(alpha = 0.88f),
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        ListToggleIcon(
                            color = LeafGreenDarkColors.TextPrimary.copy(alpha = 0.88f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                EntrySortDropdownButton(
                    selectedOrder = storeState.sortOrder,
                    onSelectOrder = onChangeSortOrder,
                )
                EditExtensionFilterDropdownButton(
                    selectedFilter = extensionFilter,
                    onSelectFilter = onChangeExtensionFilter,
                    onRequestShowImeWindowMode = onRequestShowImeWindowMode,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 文档搜索栏：与下方列表共享 14dp 左内边距 + 34dp Squircle 图标轴线
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .height(50.dp)
                .recessedWell(shape = RoundedCornerShape(15.dp))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SquircleIconBadge(
                tintColor = LeafGreenDarkColors.AccentBlue,
                size = 34.dp,
                cornerRadius = 10.dp,
            ) {
                NotesSearchIcon(
                    color = LeafGreenDarkColors.AccentBlue,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = "搜索文档名称或正文",
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextMuted,
                            fontFamily = LeafGreenDarkColors.UiFontFamily,
                            fontSize = 13.5.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (it.isFocused) onRequestShowImeWindowMode() },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = LeafGreenDarkColors.TextPrimary,
                        fontFamily = LeafGreenDarkColors.UiFontFamily,
                        fontSize = 14.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    cursorBrush = SolidColor(LeafGreenDarkColors.InputCursor),
                )
            }
            if (searchQuery.isNotEmpty()) {
                val clearInteraction = remember { MutableInteractionSource() }
                Text(
                    text = "清空",
                    modifier = Modifier.clickable(clearInteraction, null) { searchQuery = "" },
                    style = TextStyle(
                        color = LeafGreenDarkColors.AccentBlue,
                        fontFamily = LeafGreenDarkColors.UiFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 中部文档区（支持 iOS Inset Grouped 列表与 2 列 Bento 网格）
        val blankInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(blankInteraction, null, enabled = isSelectionMode) {
                    onSelectedNoteIdsChange(emptySet())
                },
        ) {
            if (displayedNotes.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val emptyText = when {
                            searchQuery.isNotEmpty() && !extensionFilter.isAll ->
                                "未找到匹配的「${extensionFilter.displayLabel}」文档"
                            searchQuery.isNotEmpty() ->
                                "未找到匹配的文档"
                            !extensionFilter.isAll ->
                                "当前筛选下暂无「${extensionFilter.displayLabel}」文档"
                            else ->
                                "暂无文档，点右下角 + 开始新建"
                        }
                        Text(
                            text = emptyText,
                            style = TextStyle(
                                color = LeafGreenDarkColors.TextSecondary,
                                fontFamily = LeafGreenDarkColors.UiFontFamily,
                                fontSize = 13.5.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        )
                        if (!extensionFilter.isAll) {
                            val resetInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(LeafGreenDarkColors.AccentBlue.copy(alpha = 0.14f))
                                    .border(
                                        0.85.dp,
                                        LeafGreenDarkColors.AccentBlue.copy(alpha = 0.55f),
                                        CircleShape,
                                    )
                                    .clickable(resetInteraction, null) {
                                        onChangeExtensionFilter(EditExtensionFilter.All)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "显示全部",
                                    style = TextStyle(
                                        color = LeafGreenDarkColors.AccentBlue,
                                        fontFamily = LeafGreenDarkColors.UiFontFamily,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    ),
                                )
                            }
                        }
                    }
                }
            } else if (viewMode == FileViewMode.List) {
                val groupShape = remember { RoundedCornerShape(18.dp) }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 14.dp),
                ) {
                    item(key = "ios_grouped_notes_card") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .tactileSurface(
                                    shape = groupShape,
                                    topColor = LeafGreenDarkColors.CardTopHighlight,
                                    bottomColor = LeafGreenDarkColors.CardBottom,
                                    elevation = 5.dp,
                                ),
                        ) {
                            displayedNotes.forEachIndexed { index, note ->
                                key(note.id) {
                                    val isSelected = note.id in selectedNoteIds
                                    val groupBadge = if (storeState.selectedGroupId == NoteGroup.ALL_ID) {
                                        groupNameMap[note.groupId]
                                    } else {
                                        null
                                    }
                                    val itemInteraction = remember { MutableInteractionSource() }

                                    if (index > 0) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 60.dp)
                                                .height(0.6.dp)
                                                .background(LeafGreenDarkColors.HairlineSeparator),
                                        )
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(60.dp)
                                            .background(
                                                if (isSelected) {
                                                    LeafGreenDarkColors.AccentBlue.copy(alpha = 0.14f)
                                                } else {
                                                    Color.Transparent
                                                },
                                            )
                                            .combinedClickable(
                                                interactionSource = itemInteraction,
                                                indication = null,
                                                onClick = {
                                                    if (isSelectionMode) {
                                                        toggleSelect(note.id)
                                                    } else {
                                                        onOpenNote(note)
                                                    }
                                                },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    if (!isSelectionMode) {
                                                        onSelectedNoteIdsChange(setOf(note.id))
                                                    } else {
                                                        toggleSelect(note.id)
                                                    }
                                                },
                                            )
                                            .padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        SquircleIconBadge(
                                            tintColor = LeafGreenDarkColors.AccentCyan,
                                            size = 34.dp,
                                            cornerRadius = 10.dp,
                                        ) {
                                            FileDocumentIcon(
                                                color = LeafGreenDarkColors.AccentCyan,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                            ) {
                                                Text(
                                                    text = note.name,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                    style = TextStyle(
                                                        color = LeafGreenDarkColors.TextPrimary,
                                                        fontFamily = LeafGreenDarkColors.UiFontFamily,
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                    ),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (groupBadge != null) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(CircleShape)
                                                            .background(LeafGreenDarkColors.AccentBlue.copy(alpha = 0.15f))
                                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                                    ) {
                                                        Text(
                                                            text = groupBadge,
                                                            style = TextStyle(
                                                                color = LeafGreenDarkColors.AccentBlue,
                                                                fontFamily = LeafGreenDarkColors.UiFontFamily,
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Medium,
                                                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                            ),
                                                            maxLines = 1,
                                                        )
                                                    }
                                                }
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = note.modifiedTimeText,
                                                    style = TextStyle(
                                                        color = LeafGreenDarkColors.TextMuted,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 11.5.sp,
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                    ),
                                                    maxLines = 1,
                                                )
                                                Text(
                                                    text = "|",
                                                    style = TextStyle(
                                                        color = LeafGreenDarkColors.SurfaceBorder,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 11.sp,
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                    ),
                                                    maxLines = 1,
                                                )
                                                Text(
                                                    text = note.sizeText,
                                                    style = TextStyle(
                                                        color = LeafGreenDarkColors.TextMuted,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 11.5.sp,
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                    ),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(8.dp))

                                        if (isSelectionMode) {
                                            NoteSelectionCircle(selected = isSelected)
                                        } else {
                                            ChevronRightSmallIcon(
                                                color = LeafGreenDarkColors.TextMuted,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // 2 列 Bento 左对齐磁贴（与目录网格模式保持 1:1 视觉与结构一致）
                val rows = remember(displayedNotes) { displayedNotes.chunked(2) }
                val cellShape = remember { RoundedCornerShape(16.dp) }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(
                        items = rows,
                        key = { row -> row.joinToString("_") { it.id } },
                    ) { rowNotes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            for (note in rowNotes) {
                                key(note.id) {
                                    val isSelected = note.id in selectedNoteIds
                                    val itemInteraction = remember { MutableInteractionSource() }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(104.dp)
                                            .tactileSurface(
                                                shape = cellShape,
                                                topColor = if (isSelected) LeafGreenDarkColors.SelectedCardTop else LeafGreenDarkColors.CardTopHighlight,
                                                bottomColor = if (isSelected) LeafGreenDarkColors.SelectedCardBottom else LeafGreenDarkColors.CardBottom,
                                                rimTopColor = if (isSelected) {
                                                    LeafGreenDarkColors.AccentBlue.copy(alpha = 0.65f)
                                                } else {
                                                    LeafGreenDarkColors.SpecularTopRim
                                                },
                                            )
                                            .combinedClickable(
                                                interactionSource = itemInteraction,
                                                indication = null,
                                                onClick = {
                                                    if (isSelectionMode) {
                                                        toggleSelect(note.id)
                                                    } else {
                                                        onOpenNote(note)
                                                    }
                                                },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    if (!isSelectionMode) {
                                                        onSelectedNoteIdsChange(setOf(note.id))
                                                    } else {
                                                        toggleSelect(note.id)
                                                    }
                                                },
                                            )
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            SquircleIconBadge(
                                                tintColor = LeafGreenDarkColors.AccentCyan,
                                                size = 34.dp,
                                                cornerRadius = 10.dp,
                                            ) {
                                                FileDocumentIcon(
                                                    color = LeafGreenDarkColors.AccentCyan,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                            if (isSelectionMode) {
                                                NoteSelectionCircle(selected = isSelected)
                                            } else {
                                                ChevronRightSmallIcon(
                                                    color = LeafGreenDarkColors.TextMuted,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                            }
                                        }

                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = note.name,
                                                style = TextStyle(
                                                    color = LeafGreenDarkColors.TextPrimary,
                                                    fontFamily = LeafGreenDarkColors.UiFontFamily,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                Text(
                                                    text = note.modifiedTimeText,
                                                    style = TextStyle(
                                                        color = LeafGreenDarkColors.TextMuted,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 11.sp,
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                    ),
                                                    maxLines = 1,
                                                )
                                                Text(
                                                    text = "|",
                                                    style = TextStyle(
                                                        color = LeafGreenDarkColors.SurfaceBorder,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 10.5.sp,
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                    ),
                                                    maxLines = 1,
                                                )
                                                Text(
                                                    text = note.sizeText,
                                                    style = TextStyle(
                                                        color = LeafGreenDarkColors.TextMuted,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 11.sp,
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                    ),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (rowNotes.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // 底部区：正常模式展示右上角加号 + 工具快捷切换栏；选择模式展示批量操作栏
        if (!isSelectionMode) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 2.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FileQuickNavIconRow(
                        inSubDirectory = false,
                        onReturnRootClick = {},
                        onReturnUpClick = {},
                        onCreateClick = onRequestCreateNote,
                    )
                }

                ToolsShortcutDock(
                    activeSubTool = ToolsSubTool.Notes,
                    onSelectSubTool = onSelectSubTool,
                )
            }
        } else {
            NotesSelectionBottomPanel(
                selectedCount = selectedNotes.size,
                canRename = selectedNotes.size == 1,
                onSelectAll = {
                    val allIds = displayedNotes.map { it.id }.toSet()
                    if (selectedNoteIds.size == allIds.size && allIds.isNotEmpty()) {
                        onSelectedNoteIdsChange(emptySet())
                    } else {
                        onSelectedNoteIdsChange(allIds)
                    }
                },
                onCancel = { onSelectedNoteIdsChange(emptySet()) },
                onRename = { selectedNotes.singleOrNull()?.let(onRequestRenameNote) },
                onMoveGroup = { onRequestMoveNotes(selectedNotes) },
                onExport = { onRequestExportNotes(selectedNotes) },
                onDelete = { onRequestDeleteNotes(selectedNotes) },
            )
        }
    }
}

@Composable
private fun NotesSelectionBottomPanel(
    selectedCount: Int,
    canRename: Boolean,
    onSelectAll: () -> Unit,
    onCancel: () -> Unit,
    onRename: () -> Unit,
    onMoveGroup: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    val selectAllInteraction = remember { MutableInteractionSource() }
    val cancelInteraction = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "已选 $selectedCount 项",
                modifier = Modifier.weight(1f),
                style = TextStyle(
                    color = LeafGreenDarkColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
            Box(
                modifier = Modifier
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.52f))
                    .border(1.dp, LeafGreenDarkColors.PrimaryGreen.copy(alpha = 0.55f), CircleShape)
                    .clickable(selectAllInteraction, null, onClick = onSelectAll)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "全选",
                    style = TextStyle(
                        color = LeafGreenDarkColors.CommandHighlight,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.5.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(NoteCardBgIdle)
                    .border(1.dp, LeafGreenDarkColors.TextSecondary.copy(alpha = 0.38f), CircleShape)
                    .clickable(cancelInteraction, null, onClick = onCancel)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "取消",
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.5.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NoteActionCard("命名", enabled = canRename, modifier = Modifier.weight(1f), onClick = onRename) { color ->
                OpRenamePencilIcon(color, Modifier.size(18.dp))
            }
            NoteActionCard("分组", enabled = true, modifier = Modifier.weight(1f), onClick = onMoveGroup) { color ->
                FileFolderIcon(color, Modifier.size(18.dp))
            }
            NoteActionCard("导出", enabled = true, modifier = Modifier.weight(1f), onClick = onExport) { color ->
                OpCopyIcon(color, Modifier.size(18.dp))
            }
            NoteActionCard("删除", enabled = true, isDanger = true, modifier = Modifier.weight(1f), onClick = onDelete) { color ->
                OpDeleteTrashIcon(color, Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun NoteActionCard(
    label: String,
    enabled: Boolean,
    isDanger: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val shape = remember { RoundedCornerShape(12.dp) }
    val interaction = remember { MutableInteractionSource() }
    val bgColor = if (enabled) NoteCardBgIdle else UnifiedSheetTokens.DisabledBg
    val borderColor = if (enabled) NoteCardBorderIdle else NoteCardBorderIdle.copy(alpha = 0.45f)
    val contentColor = when {
        !enabled -> UnifiedSheetTokens.DisabledText
        isDanger -> UnifiedSheetTokens.DangerAccent
        else -> LeafGreenDarkColors.TextPrimary
    }

    Column(
        modifier = modifier
            .height(54.dp)
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .clickable(interaction, null, enabled = enabled, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        icon(contentColor)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = TextStyle(
                color = contentColor,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
    }
}

@Composable
private fun NoteSelectionCircle(selected: Boolean) {
    Box(
        modifier = Modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(if (selected) LeafGreenDarkColors.PrimaryGreen else Color.Transparent)
            .border(
                width = 1.4.dp,
                color = if (selected) LeafGreenDarkColors.PrimaryGreen else LeafGreenDarkColors.TextSecondary.copy(alpha = 0.5f),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Canvas(modifier = Modifier.size(11.dp)) {
                val p = Path().apply {
                    moveTo(size.width * 0.16f, size.height * 0.52f)
                    lineTo(size.width * 0.42f, size.height * 0.78f)
                    lineTo(size.width * 0.86f, size.height * 0.24f)
                }
                drawPath(
                    p,
                    LeafGreenDarkColors.TerminalBackground,
                    style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }
    }
}

// ==================== 便签分组管理固定半屏面板 ====================

@Composable
fun NotesGroupManagerSheet(
    storeState: NotesStoreState,
    onSelectGroup: (String) -> Unit,
    onCreateGroup: (String) -> Unit,
    onRenameGroup: (groupId: String, newName: String) -> Unit,
    onDeleteGroup: (groupId: String, deleteNotes: Boolean) -> Unit,
    onRequestShowImeWindowMode: () -> Unit,
    onLockImeHidden: () -> Unit,
    onDismiss: () -> Unit,
) {
    val unifiedHeight = rememberUnifiedSheetHeight()
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val dismissThresholdPx = with(density) { 88.dp.toPx() }
    var sheetHeightPx by remember { mutableIntStateOf(with(density) { unifiedHeight.toPx().toInt() }) }
    val offsetY = remember { Animatable(with(density) { unifiedHeight.toPx() }) }
    var isClosing by remember { mutableStateOf(false) }

    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var renamingGroup by remember { mutableStateOf<NoteGroup?>(null) }
    var deletingGroup by remember { mutableStateOf<NoteGroup?>(null) }

    LaunchedEffect(Unit) { offsetY.animateTo(0f, tween(200)) }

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

    BackHandler(enabled = !isClosing) {
        when {
            deletingGroup != null -> deletingGroup = null
            renamingGroup != null -> {
                renamingGroup = null
                onLockImeHidden()
            }
            showCreateGroupDialog -> {
                showCreateGroupDialog = false
                onLockImeHidden()
            }
            else -> animateDismiss()
        }
    }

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
    val scrimAlpha = (1f - (offsetY.value / sheetHeightPx.toFloat().coerceAtLeast(1f))).coerceIn(0f, 1f) * 0.60f
    val scrimInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }

    val allGroups = storeState.visibleGroups()
    val existingGroupNames = remember(storeState.groups) { storeState.groups.map { it.name }.toSet() }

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
            SheetTitleHeader(title = "分组管理", trailingText = "${storeState.groups.size} 个自定义")
            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(allGroups, key = { it.id }) { group ->
                    val isSelected = storeState.selectedGroupId == group.id
                    val count = storeState.countForGroup(group.id)
                    val rowInteraction = remember { MutableInteractionSource() }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(UnifiedSheetTokens.CardShape)
                            .background(if (isSelected) LeafGreenDarkColors.SurfaceContainer else UnifiedSheetTokens.InnerCardBg)
                            .border(
                                1.dp,
                                if (isSelected) LeafGreenDarkColors.PrimaryGreen else UnifiedSheetTokens.SubtleBorder,
                                UnifiedSheetTokens.CardShape,
                            )
                            .clickable(rowInteraction, null) {
                                onSelectGroup(group.id)
                                animateDismiss()
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FileFolderIcon(
                            color = if (isSelected) LeafGreenDarkColors.CommandHighlight else LeafGreenDarkColors.TextSecondary,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = group.name,
                            modifier = Modifier.weight(1f),
                            style = TextStyle(
                                color = if (isSelected) LeafGreenDarkColors.CommandHighlight else LeafGreenDarkColors.TextPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$count",
                            style = TextStyle(
                                color = LeafGreenDarkColors.TextSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        )
                        if (group.deletable) {
                            Spacer(modifier = Modifier.width(10.dp))
                            val renameInteraction = remember { MutableInteractionSource() }
                            Text(
                                text = "命名",
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(renameInteraction, null) { renamingGroup = group }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                style = TextStyle(
                                    color = LeafGreenDarkColors.TextSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            val delInteraction = remember { MutableInteractionSource() }
                            Text(
                                text = "删除",
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(delInteraction, null) { deletingGroup = group }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                style = TextStyle(
                                    color = UnifiedSheetTokens.DangerAccent,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            SheetSingleActionButton(
                label = "新建分组",
                onClick = { showCreateGroupDialog = true },
            )
        }

        if (showCreateGroupDialog) {
            NoteGroupNameSheet(
                title = "新建分组",
                initialName = "",
                existingNames = existingGroupNames,
                confirmLabel = "创建",
                onRequestShowImeWindowMode = onRequestShowImeWindowMode,
                onDismiss = {
                    showCreateGroupDialog = false
                    onLockImeHidden()
                },
                onConfirm = { name ->
                    onCreateGroup(name)
                    showCreateGroupDialog = false
                    onLockImeHidden()
                },
            )
        }

        val targetRenameGroup = renamingGroup
        if (targetRenameGroup != null) {
            NoteGroupNameSheet(
                title = "重命名分组",
                initialName = targetRenameGroup.name,
                existingNames = existingGroupNames - targetRenameGroup.name,
                confirmLabel = "确定",
                onRequestShowImeWindowMode = onRequestShowImeWindowMode,
                onDismiss = {
                    renamingGroup = null
                    onLockImeHidden()
                },
                onConfirm = { newName ->
                    onRenameGroup(targetRenameGroup.id, newName)
                    renamingGroup = null
                    onLockImeHidden()
                },
            )
        }

        val targetDeleteGroup = deletingGroup
        if (targetDeleteGroup != null) {
            val noteCountInGroup = storeState.countForGroup(targetDeleteGroup.id)
            AdaptiveBottomSheet(
                onDismiss = { deletingGroup = null },
                handleBack = false,
            ) { requestDismiss ->
                SheetTitleHeader(title = "删除分组")
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (noteCountInGroup > 0) {
                        "分组「${targetDeleteGroup.name}」包含 $noteCountInGroup 项文档，请选择处理方式。"
                    } else {
                        "确定删除分组「${targetDeleteGroup.name}」？"
                    },
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
                Spacer(modifier = Modifier.height(16.dp))
                if (noteCountInGroup > 0) {
                    SheetSingleActionButton(
                        label = "仅删分组，保留文档",
                        onClick = {
                            onDeleteGroup(targetDeleteGroup.id, false)
                            deletingGroup = null
                        },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SheetDualActionButtons(
                        confirmLabel = "连同文档一并删除",
                        isDanger = true,
                        onCancel = requestDismiss,
                        onConfirm = {
                            onDeleteGroup(targetDeleteGroup.id, true)
                            deletingGroup = null
                        },
                    )
                } else {
                    SheetDualActionButtons(
                        confirmLabel = "删除",
                        isDanger = true,
                        onCancel = requestDismiss,
                        onConfirm = {
                            onDeleteGroup(targetDeleteGroup.id, false)
                            deletingGroup = null
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun NoteGroupNameSheet(
    title: String,
    initialName: String,
    existingNames: Set<String>,
    confirmLabel: String,
    onRequestShowImeWindowMode: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var fieldValue by remember(initialName) {
        mutableStateOf(TextFieldValue(initialName, TextRange(0, initialName.length)))
    }
    val trimmed = fieldValue.text.trim()
    val errorMsg = remember(trimmed, existingNames, initialName) {
        when {
            trimmed.isEmpty() -> null
            trimmed == initialName -> null
            else -> {
                val baseErr = FileToolMockData.validateSingleEntryName(trimmed)
                when {
                    baseErr != null -> baseErr
                    trimmed == NoteGroup.AllGroup.name || trimmed in existingNames -> "分组名称已存在"
                    else -> null
                }
            }
        }
    }
    val canConfirm = trimmed.isNotEmpty() && trimmed != initialName && errorMsg == null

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

    fun hideIme() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    AdaptiveBottomSheet(
        onDismiss = onDismiss,
        handleBack = false,
        onBeforeDismiss = ::hideIme,
    ) { requestDismiss ->
        SheetTitleHeader(title = title)
        Spacer(modifier = Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(UnifiedSheetTokens.InputHeight)
                .clip(UnifiedSheetTokens.InputShape)
                .background(LeafGreenDarkColors.InputBackground)
                .border(
                    1.dp,
                    if (errorMsg != null) UnifiedSheetTokens.DangerAccent.copy(alpha = 0.85f) else LeafGreenDarkColors.InputBorder,
                    UnifiedSheetTokens.InputShape,
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (fieldValue.text.isEmpty()) {
                Text(
                    text = "输入分组名称",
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
                        if (canConfirm) {
                            hideIme()
                            onConfirm(trimmed)
                        }
                    },
                ),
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
            confirmLabel = confirmLabel,
            confirmEnabled = canConfirm,
            onCancel = requestDismiss,
            onConfirm = {
                hideIme()
                onConfirm(trimmed)
            },
        )
    }
}

// ==================== 排序与编辑器设置自适应底部面板 ====================



// ==================== 新建 / 重命名 / 移动分组 / 删除文档弹窗 ====================

@Composable
fun CreateNoteSheet(
    existingNames: Set<String>,
    onRequestShowImeWindowMode: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (fileName: String) -> Unit,
) {
    var nameText by remember { mutableStateOf("") }
    var hasEdited by remember { mutableStateOf(false) }
    var attemptedSubmit by remember { mutableStateOf(false) }

    val trimmed = nameText.trim()
    val baseErr = FileToolMockData.validateSingleEntryName(trimmed)
    val errorMsg = remember(trimmed, baseErr, hasEdited, attemptedSubmit, existingNames) {
        when {
            trimmed.isEmpty() -> if (hasEdited || attemptedSubmit) "名称不能为空" else null
            baseErr != null -> baseErr
            !FileToolMockData.hasValidFileExtension(trimmed) -> "名称必须带有后缀"
            trimmed in existingNames -> "名称已存在"
            else -> null
        }
    }
    val isNameValid = trimmed.isNotEmpty() &&
        baseErr == null &&
        FileToolMockData.hasValidFileExtension(trimmed) &&
        trimmed !in existingNames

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

    fun hideIme() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    fun submit() {
        attemptedSubmit = true
        if (isNameValid) {
            hideIme()
            onConfirm(trimmed)
        }
    }

    AdaptiveBottomSheet(
        onDismiss = onDismiss,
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
                    1.dp,
                    if (errorMsg != null) UnifiedSheetTokens.DangerAccent.copy(alpha = 0.85f) else LeafGreenDarkColors.InputBorder,
                    UnifiedSheetTokens.InputShape,
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (nameText.isEmpty()) {
                Text(
                    text = "输入文件名称",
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
                    hasEdited = true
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
            confirmEnabled = true,
            onCancel = requestDismiss,
            onConfirm = { submit() },
        )
    }
}

@Composable
fun RenameNoteSheet(
    note: NoteItem,
    siblingNames: Set<String>,
    onRequestShowImeWindowMode: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val initialSel = remember(note.id, note.name) {
        val dot = note.name.lastIndexOf('.')
        if (dot > 0) TextRange(0, dot) else TextRange(0, note.name.length)
    }
    var fieldValue by remember(note.id) { mutableStateOf(TextFieldValue(note.name, initialSel)) }
    val raw = fieldValue.text.trim()
    val unchanged = raw == note.name
    val errorMsg = remember(raw, unchanged, siblingNames) {
        if (unchanged) {
            null
        } else {
            val baseErr = FileToolMockData.validateSingleEntryName(raw)
            when {
                baseErr != null -> baseErr
                raw in siblingNames -> "名称已存在"
                else -> null
            }
        }
    }
    val canConfirm = !unchanged && errorMsg == null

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

    fun hideIme() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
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
                    1.dp,
                    if (errorMsg != null) UnifiedSheetTokens.DangerAccent.copy(alpha = 0.85f) else LeafGreenDarkColors.InputBorder,
                    UnifiedSheetTokens.InputShape,
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (fieldValue.text.isEmpty()) {
                Text(
                    text = "输入名称",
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
                        if (canConfirm) {
                            hideIme()
                            onConfirm(raw)
                        }
                    },
                ),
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
            confirmLabel = "确定",
            confirmEnabled = canConfirm,
            onCancel = requestDismiss,
            onConfirm = {
                hideIme()
                onConfirm(raw)
            },
        )
    }
}

@Composable
fun MoveNotesGroupSheet(
    groups: List<NoteGroup>,
    selectedCount: Int,
    onSelectTargetGroup: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AdaptiveBottomSheet(onDismiss = onDismiss) { requestDismiss ->
        SheetTitleHeader(title = "移动到分组", trailingText = "已选 $selectedCount 项")
        Spacer(modifier = Modifier.height(12.dp))

        val options = remember(groups) {
            listOf(NoteGroup(NoteGroup.UNGROUPED_ID, "未分组（根目录）", deletable = false)) + groups
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (group in options) {
                val interaction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(UnifiedSheetTokens.CardShape)
                        .background(UnifiedSheetTokens.InnerCardBg)
                        .border(1.dp, UnifiedSheetTokens.SubtleBorder, UnifiedSheetTokens.CardShape)
                        .clickable(interaction, null) { onSelectTargetGroup(group.id) }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FileFolderIcon(LeafGreenDarkColors.AccentAmber, Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = group.name,
                        modifier = Modifier.weight(1f),
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                    ChevronRightSmallIcon(LeafGreenDarkColors.TextSecondary, Modifier.size(14.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        SheetSingleActionButton(label = "取消", isPrimary = false, onClick = requestDismiss)
    }
}

@Composable
fun DeleteNotesConfirmSheet(
    notes: List<NoteItem>,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit,
) {
    val isSingle = notes.size == 1
    AdaptiveBottomSheet(onDismiss = onDismiss) { requestDismiss ->
        SheetTitleHeader(title = if (isSingle) "删除文档" else "删除所选文档")
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = if (isSingle) "确定删除 ${notes.first().name}？" else "确定删除选中的 ${notes.size} 项文档？",
            style = TextStyle(
                color = LeafGreenDarkColors.TextPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = 14.5.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "删除后无法恢复。",
            style = TextStyle(
                color = LeafGreenDarkColors.TextSecondary,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.5.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
        Spacer(modifier = Modifier.height(18.dp))
        SheetDualActionButtons(
            confirmLabel = "删除",
            isDanger = true,
            onCancel = requestDismiss,
            onConfirm = onConfirmDelete,
        )
    }
}

/**
 * 「编辑」页右上角后缀筛选下拉入口：
 * 顶部「全部」 + 基础常见后缀快捷项 + 底部自定义后缀输入框。
 */
@Composable
private fun EditExtensionFilterDropdownButton(
    selectedFilter: EditExtensionFilter,
    onSelectFilter: (EditExtensionFilter) -> Unit,
    onRequestShowImeWindowMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    var customInput by remember { mutableStateOf("") }
    val density = LocalDensity.current
    val buttonShape = remember { RoundedCornerShape(11.dp) }
    val menuShape = remember { RoundedCornerShape(14.dp) }
    val itemShape = remember { RoundedCornerShape(9.dp) }
    val chipShape = remember { RoundedCornerShape(8.dp) }
    val inputShape = remember { RoundedCornerShape(9.dp) }
    val buttonInteraction = remember { MutableInteractionSource() }
    val popupOffsetYPx = remember(density) { with(density) { 42.dp.roundToPx() } }

    val isFiltered = !selectedFilter.isAll
    val iconTint = if (expanded || isFiltered) {
        LeafGreenDarkColors.AccentBlue
    } else {
        LeafGreenDarkColors.TextPrimary.copy(alpha = 0.88f)
    }

    LaunchedEffect(expanded, selectedFilter) {
        if (expanded) {
            customInput = if (!selectedFilter.isAll && selectedFilter.normalizedExt !in EditExtensionFilter.PRESET_EXTENSIONS) {
                selectedFilter.normalizedExt
            } else {
                ""
            }
        }
    }

    fun applyCustomFilter() {
        val parsed = EditExtensionFilter.fromRaw(customInput)
        if (!parsed.isAll) {
            onSelectFilter(parsed)
            expanded = false
        }
    }

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .tactileSurface(
                    shape = buttonShape,
                    rimTopColor = if (expanded || isFiltered) {
                        LeafGreenDarkColors.AccentBlue.copy(alpha = 0.72f)
                    } else {
                        LeafGreenDarkColors.SpecularTopRim
                    },
                    elevation = 3.dp,
                )
                .clickable(
                    interactionSource = buttonInteraction,
                    indication = null,
                    onClick = { expanded = !expanded },
                )
                .semantics { contentDescription = "后缀筛选：${selectedFilter.displayLabel}" },
            contentAlignment = Alignment.Center,
        ) {
            FileFilterIcon(
                color = iconTint,
                modifier = Modifier.size(18.dp),
            )
        }

        if (expanded) {
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, popupOffsetYPx),
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = true),
            ) {
                val presetRows = remember { EditExtensionFilter.PRESET_EXTENSIONS.chunked(2) }
                val allRowInteraction = remember { MutableInteractionSource() }
                val customParsed = EditExtensionFilter.fromRaw(customInput)
                val canApplyCustom = !customParsed.isAll

                Column(
                    modifier = Modifier
                        .width(224.dp)
                        .tactileSurface(
                            shape = menuShape,
                            topColor = LeafGreenDarkColors.SurfaceTopHighlight,
                            bottomColor = LeafGreenDarkColors.SurfaceContainer,
                            rimTopColor = LeafGreenDarkColors.SurfaceBorder,
                            elevation = 8.dp,
                        )
                        .padding(vertical = 8.dp),
                ) {
                    // 顶部：全部后缀
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp)
                            .height(36.dp)
                            .clip(itemShape)
                            .background(
                                if (selectedFilter.isAll) {
                                    LeafGreenDarkColors.AccentBlue.copy(alpha = 0.14f)
                                } else {
                                    Color.Transparent
                                },
                            )
                            .clickable(allRowInteraction, null) {
                                onSelectFilter(EditExtensionFilter.All)
                                expanded = false
                            }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            FileTypeFilterOptionIcon(
                                filter = FileTypeFilter.All,
                                color = if (selectedFilter.isAll) {
                                    LeafGreenDarkColors.AccentBlue
                                } else {
                                    LeafGreenDarkColors.AccentBlue.copy(alpha = 0.86f)
                                },
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "全部后缀",
                                style = TextStyle(
                                    color = if (selectedFilter.isAll) {
                                        LeafGreenDarkColors.AccentBlue
                                    } else {
                                        LeafGreenDarkColors.TextPrimary
                                    },
                                    fontFamily = LeafGreenDarkColors.UiFontFamily,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (selectedFilter.isAll) FontWeight.SemiBold else FontWeight.Normal,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                                maxLines = 1,
                            )
                        }
                        if (selectedFilter.isAll) {
                            Canvas(modifier = Modifier.size(14.dp)) {
                                val checkPath = Path().apply {
                                    moveTo(size.width * 0.16f, size.height * 0.52f)
                                    lineTo(size.width * 0.42f, size.height * 0.78f)
                                    lineTo(size.width * 0.84f, size.height * 0.26f)
                                }
                                drawPath(
                                    path = checkPath,
                                    color = LeafGreenDarkColors.AccentBlue,
                                    style = Stroke(
                                        width = 1.9.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round,
                                    ),
                                )
                            }
                        }
                    }

                    // 分隔线
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .height(0.6.dp)
                            .background(LeafGreenDarkColors.HairlineSeparator),
                    )

                    // 常见后缀快捷网格（2 列）
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        for (rowExts in presetRows) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                for (ext in rowExts) {
                                    val isSelected = selectedFilter.normalizedExt == ext
                                    val chipInteraction = remember { MutableInteractionSource() }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(31.dp)
                                            .clip(chipShape)
                                            .background(
                                                if (isSelected) {
                                                    LeafGreenDarkColors.AccentBlue.copy(alpha = 0.16f)
                                                } else {
                                                    LeafGreenDarkColors.InputBackground.copy(alpha = 0.65f)
                                                },
                                            )
                                            .border(
                                                width = 0.85.dp,
                                                color = if (isSelected) {
                                                    LeafGreenDarkColors.AccentBlue.copy(alpha = 0.72f)
                                                } else {
                                                    LeafGreenDarkColors.SurfaceBorder.copy(alpha = 0.6f)
                                                },
                                                shape = chipShape,
                                            )
                                            .clickable(chipInteraction, null) {
                                                onSelectFilter(EditExtensionFilter(ext))
                                                expanded = false
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = ".$ext",
                                            style = TextStyle(
                                                color = if (isSelected) {
                                                    LeafGreenDarkColors.AccentBlue
                                                } else {
                                                    LeafGreenDarkColors.TextPrimary
                                                },
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 12.5.sp,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                                            ),
                                            maxLines = 1,
                                        )
                                    }
                                }
                                if (rowExts.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    // 分隔线
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .height(0.6.dp)
                            .background(LeafGreenDarkColors.HairlineSeparator),
                    )

                    // 底部：自定义后缀输入框 + 应用按钮
                    Text(
                        text = "自定义后缀",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextMuted,
                            fontFamily = LeafGreenDarkColors.UiFontFamily,
                            fontSize = 11.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clip(inputShape)
                                .background(LeafGreenDarkColors.InputBackground)
                                .border(0.85.dp, LeafGreenDarkColors.InputBorder, inputShape)
                                .padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = ".",
                                style = TextStyle(
                                    color = LeafGreenDarkColors.TextMuted,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                            )
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (customInput.isEmpty()) {
                                    Text(
                                        text = "如 log",
                                        style = TextStyle(
                                            color = LeafGreenDarkColors.TextMuted,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 12.sp,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                                        ),
                                        maxLines = 1,
                                    )
                                }
                                BasicTextField(
                                    value = customInput,
                                    onValueChange = { next ->
                                        if (next.length <= 16) {
                                            customInput = next.filter { ch -> !ch.isWhitespace() && ch != '/' && ch != '\\' }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { if (it.isFocused) onRequestShowImeWindowMode() },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = LeafGreenDarkColors.TextPrimary,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.5.sp,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    ),
                                    cursorBrush = SolidColor(LeafGreenDarkColors.InputCursor),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { applyCustomFilter() }),
                                )
                            }
                        }

                        val applyInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(inputShape)
                                .background(
                                    if (canApplyCustom) {
                                        LeafGreenDarkColors.AccentBlue.copy(alpha = 0.18f)
                                    } else {
                                        UnifiedSheetTokens.DisabledBg
                                    },
                                )
                                .border(
                                    width = 0.85.dp,
                                    color = if (canApplyCustom) {
                                        LeafGreenDarkColors.AccentBlue.copy(alpha = 0.72f)
                                    } else {
                                        LeafGreenDarkColors.SurfaceBorder.copy(alpha = 0.45f)
                                    },
                                    shape = inputShape,
                                )
                                .clickable(applyInteraction, null, enabled = canApplyCustom) {
                                    applyCustomFilter()
                                }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "应用",
                                style = TextStyle(
                                    color = if (canApplyCustom) {
                                        LeafGreenDarkColors.AccentBlue
                                    } else {
                                        UnifiedSheetTokens.DisabledText
                                    },
                                    fontFamily = LeafGreenDarkColors.UiFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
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

// ==================== 编辑工具矢量图标 ====================

@Composable
fun NotesSortIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        val barH = 2.6f * u
        val cr = CornerRadius(1.3f * u, 1.3f * u)
        drawRoundRect(color, Offset(2.5f * u, 4.7f * u), Size(19.0f * u, barH), cr)
        drawRoundRect(color.darken(0.10f), Offset(5.5f * u, 10.7f * u), Size(13.0f * u, barH), cr)
        drawRoundRect(color.darken(0.20f), Offset(8.5f * u, 16.7f * u), Size(7.0f * u, barH), cr)
    }
}

@Composable
private fun NotesSearchIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 1.6.dp.toPx()
        val r = size.minDimension * 0.30f
        val c = Offset(size.width * 0.44f, size.height * 0.44f)
        drawCircle(color, r, c, style = Stroke(stroke))
        drawLine(color, Offset(c.x + r * 0.72f, c.y + r * 0.72f), Offset(size.width * 0.86f, size.height * 0.86f), stroke, StrokeCap.Round)
    }
}
