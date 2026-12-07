package com.termux.x.ui.components

import android.view.WindowInsets as AndroidWindowInsets
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.termux.x.ui.model.EntrySortOrder
import com.termux.x.ui.model.FileActionAvailability
import com.termux.x.ui.model.FileEntryType
import com.termux.x.ui.model.FileNode
import com.termux.x.ui.model.FileOperation
import com.termux.x.ui.model.FileSearchExcludeMode
import com.termux.x.ui.model.FileSearchScope
import com.termux.x.ui.model.FileToolMockData
import com.termux.x.ui.model.FileToolSection
import com.termux.x.ui.model.FileTypeFilter
import com.termux.x.ui.model.FileViewMode
import com.termux.x.ui.model.ToolsSubTool
import com.termux.x.ui.theme.LeafGreenDarkColors

// 基于现有 LeafGreenDarkColors 派生的低对比度卡片与分隔层级（不硬编码外部主题色）
private val FileCardSurfaceIdle = LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.50f)
private val FileCardBorderIdle = LeafGreenDarkColors.SurfaceBorder.copy(alpha = 0.72f)
private val FileActionDisabledBg = LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.24f)
private val FileActionDisabledColor = LeafGreenDarkColors.TextSecondary.copy(alpha = 0.36f)
private val FilePathBarBg = LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.62f)
private val FileSelectionUncheckedDot = LeafGreenDarkColors.TextSecondary.copy(alpha = 0.50f)
private val FileDeleteAccent = LeafGreenDarkColors.DangerAccent

/**
 * Termux 文件工具主界面（参考 ui/tool-file/ 全部截图与操作执行规则.txt 还原）。
 * 统一继承 Leaf Green Dark 配色，实现目录/项目双模式、列表/4列网格浏览、长按多选与全部八项操作可用性控制。
 */
@Composable
fun FileToolScreen(
    section: FileToolSection,
    homeTree: List<FileNode>,
    directoryPath: List<String>,
    projectPath: List<String>,
    sortOrder: EntrySortOrder,
    typeFilter: FileTypeFilter,
    selectedIds: Set<String>,
    onDirectoryPathChange: (List<String>) -> Unit,
    onProjectPathChange: (List<String>) -> Unit,
    onNavigateToHomeDirectory: (targetHomeSegments: List<String>) -> Unit,
    onRequestShowImeWindowMode: () -> Unit,
    onSortOrderChange: (EntrySortOrder) -> Unit,
    onTypeFilterChange: (FileTypeFilter) -> Unit,
    onSelectedIdsChange: (Set<String>) -> Unit,
    onSelectSubTool: (ToolsSubTool) -> Unit,
    onOpenFile: (parentHomeSegments: List<String>, node: FileNode) -> Unit,
    onRequestCreateEntry: (isProjectRootOnly: Boolean) -> Unit,
    onFileOperation: (operation: FileOperation, parentHomeSegments: List<String>, selectedNodes: List<FileNode>) -> Unit,
    statusBarTopPadding: Dp,
    modifier: Modifier = Modifier,
) {
    var viewMode by remember { mutableStateOf(FileViewMode.List) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearchFocused by remember { mutableStateOf(false) }
    var searchExcludeMode by remember { mutableStateOf(FileSearchExcludeMode.None) }
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    fun resetSearchState() {
        searchQuery = ""
        isSearchFocused = false
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    val isSearching = searchQuery.isNotBlank()
    val currentSectionSegments = when (section) {
        FileToolSection.Directory -> directoryPath
        FileToolSection.Project -> projectPath
    }
    // 根目录默认全局搜索，子目录内默认目录内递归搜索（自动决定，无需手动切换）
    val effectiveSearchScope = if (currentSectionSegments.isEmpty()) {
        FileSearchScope.Global
    } else {
        FileSearchScope.InDirectory
    }
    val currentHomeSegments = remember(section, currentSectionSegments) {
        FileToolMockData.toHomeSegments(section, currentSectionSegments)
    }
    val currentEntries = remember(homeTree, currentHomeSegments, section, sortOrder, typeFilter) {
        FileToolMockData.resolveNodes(
            homeRoot = homeTree,
            homeSegments = currentHomeSegments,
            excludeProjectStorageAtRoot = (section == FileToolSection.Directory),
            sortOrder = sortOrder,
            typeFilter = typeFilter,
        )
    }
    val searchHits = remember(homeTree, currentHomeSegments, section, searchQuery, effectiveSearchScope, searchExcludeMode, typeFilter) {
        if (searchQuery.isBlank()) {
            emptyList()
        } else {
            FileToolMockData.searchNodes(
                homeRoot = homeTree,
                currentHomeSegments = currentHomeSegments,
                section = section,
                query = searchQuery,
                scope = effectiveSearchScope,
                excludeMode = searchExcludeMode,
                typeFilter = typeFilter,
            )
        }
    }
    val displayedEntries = remember(isSearching, searchHits, currentEntries) {
        if (isSearching) searchHits.map { it.node } else currentEntries
    }
    val searchHitById = remember(searchHits) {
        searchHits.associateBy { it.node.id }
    }
    val parentPathById = remember(searchHits) {
        searchHits.associate { it.node.id to it.displayParentPath }
    }

    // 过滤已失效 ID，保证所选节点始终与当前视图一致
    val selectedNodes = remember(displayedEntries, selectedIds) {
        if (selectedIds.isEmpty()) emptyList() else displayedEntries.filter { it.id in selectedIds }
    }
    val isSelectionMode = selectedNodes.isNotEmpty()
    val isProjectRoot = FileToolMockData.isProjectStorageRoot(currentHomeSegments)
    val effectiveActionParentSegments = remember(isSearching, selectedNodes, searchHitById, currentHomeSegments) {
        if (!isSearching) {
            currentHomeSegments
        } else {
            val parents = selectedNodes.mapNotNull { searchHitById[it.id]?.parentHomeSegments }.distinct()
            if (parents.size == 1) parents.first() else null
        }
    }
    val availability = remember(selectedNodes, effectiveActionParentSegments) {
        if (effectiveActionParentSegments != null) {
            FileToolMockData.computeActionAvailability(selectedNodes, effectiveActionParentSegments)
        } else {
            FileActionAvailability()
        }
    }

    val displayPath = remember(section, currentSectionSegments) {
        if (currentSectionSegments.isEmpty()) {
            section.rootDisplayPath
        } else {
            section.rootDisplayPath + "/" + currentSectionSegments.joinToString("/")
        }
    }

    fun navigateToRoot() {
        resetSearchState()
        when (section) {
            FileToolSection.Directory -> if (directoryPath.isNotEmpty()) {
                onDirectoryPathChange(emptyList())
            }
            FileToolSection.Project -> if (projectPath.isNotEmpty()) {
                onProjectPathChange(emptyList())
            }
        }
    }

    fun navigateUp() {
        resetSearchState()
        when (section) {
            FileToolSection.Directory -> if (directoryPath.isNotEmpty()) {
                onDirectoryPathChange(directoryPath.dropLast(1))
            }
            FileToolSection.Project -> if (projectPath.isNotEmpty()) {
                onProjectPathChange(projectPath.dropLast(1))
            }
        }
    }

    fun enterDirectory(name: String) {
        when (section) {
            FileToolSection.Directory -> onDirectoryPathChange(directoryPath + name)
            FileToolSection.Project -> onProjectPathChange(projectPath + name)
        }
    }

    fun toggleSelectItem(id: String) {
        val next = if (id in selectedIds) selectedIds - id else selectedIds + id
        onSelectedIdsChange(next)
    }

    fun handleItemClick(node: FileNode) {
        if (isSelectionMode) {
            toggleSelectItem(node.id)
        } else if (isSearching) {
            val hit = searchHitById[node.id] ?: return
            if (node.isDirectory) {
                resetSearchState()
                onSelectedIdsChange(emptySet())
                onNavigateToHomeDirectory(hit.parentHomeSegments + node.name)
            } else {
                onOpenFile(hit.parentHomeSegments, node)
            }
        } else if (node.isDirectory) {
            enterDirectory(node.name)
        } else {
            onOpenFile(currentHomeSegments, node)
        }
    }

    // 返回键逻辑：优先退出选择模式 -> 重置搜索 -> 返回上一级目录
    BackHandler(enabled = isSelectionMode || isSearching || isSearchFocused || currentSectionSegments.isNotEmpty()) {
        when {
            isSelectionMode -> onSelectedIdsChange(emptySet())
            isSearching || isSearchFocused -> resetSearchState()
            currentSectionSegments.isNotEmpty() -> navigateUp()
        }
    }

    val rootBlankInteraction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LeafGreenDarkColors.TerminalBackground)
            .clickable(
                interactionSource = rootBlankInteraction,
                indication = null,
                enabled = isSelectionMode || isSearching || isSearchFocused,
                onClick = {
                    if (isSelectionMode) {
                        onSelectedIdsChange(emptySet())
                    } else {
                        resetSearchState()
                    }
                },
            )
            .padding(top = statusBarTopPadding + 8.dp),
    ) {
        // 顶部标题栏：文件 ○ 目录 / 文件 ○ 项目 + 右上角列表/网格切换 + 排序 + 筛选
        FileToolTopHeader(
            sectionTitle = section.title,
            viewMode = viewMode,
            sortOrder = sortOrder,
            typeFilter = typeFilter,
            onToggleViewMode = {
                viewMode = if (viewMode == FileViewMode.List) {
                    FileViewMode.Grid
                } else {
                    FileViewMode.List
                }
            },
            onSelectSortOrder = onSortOrderChange,
            onSelectTypeFilter = onTypeFilterChange,
        )

        Spacer(modifier = Modifier.height(10.dp))

        // 路径栏：~/home 或 ~/project-storage，随目录层级变化，子目录点击返回上一级
        FilePathBar(
            section = section,
            displayPath = displayPath,
            canNavigateUp = currentSectionSegments.isNotEmpty(),
            onClick = {
                if (isSelectionMode) {
                    onSelectedIdsChange(emptySet())
                } else if (currentSectionSegments.isNotEmpty()) {
                    navigateUp()
                }
            },
            modifier = Modifier.padding(horizontal = 14.dp),
        )

        Spacer(modifier = Modifier.height(10.dp))

        // 搜索栏：与路径栏、下方列表及编辑页搜索框共享 14dp 左内边距 + 34dp Squircle 图标轴线
        val searchBarConsumeInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .height(50.dp)
                .recessedWell(shape = RoundedCornerShape(15.dp))
                .clickable(searchBarConsumeInteraction, null, onClick = {})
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
                        text = "搜索文件或目录",
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextMuted,
                            fontFamily = LeafGreenDarkColors.UiFontFamily,
                            fontSize = 13.5.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        onSelectedIdsChange(emptySet())
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged {
                            isSearchFocused = it.isFocused
                            if (it.isFocused) onRequestShowImeWindowMode()
                        },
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
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .clickable(clearInteraction, null) {
                            searchQuery = ""
                            onSelectedIdsChange(emptySet())
                        },
                    style = TextStyle(
                        color = LeafGreenDarkColors.AccentBlue,
                        fontFamily = LeafGreenDarkColors.UiFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            val excludeInteraction = remember { MutableInteractionSource() }
            val excludeAccent = when (searchExcludeMode) {
                FileSearchExcludeMode.None -> LeafGreenDarkColors.TextSecondary
                FileSearchExcludeMode.ExcludeDirectories -> LeafGreenDarkColors.AccentBlue
                FileSearchExcludeMode.ExcludeFiles -> LeafGreenDarkColors.AccentAmber
            }
            Box(
                modifier = Modifier
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(
                        if (searchExcludeMode == FileSearchExcludeMode.None) {
                            LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.55f)
                        } else {
                            excludeAccent.copy(alpha = 0.16f)
                        },
                    )
                    .border(
                        width = 0.85.dp,
                        color = if (searchExcludeMode == FileSearchExcludeMode.None) {
                            LeafGreenDarkColors.SurfaceBorder.copy(alpha = 0.72f)
                        } else {
                            excludeAccent.copy(alpha = 0.62f)
                        },
                        shape = CircleShape,
                    )
                    .clickable(excludeInteraction, null) {
                        searchExcludeMode = searchExcludeMode.next()
                        onSelectedIdsChange(emptySet())
                    }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = searchExcludeMode.label,
                    style = TextStyle(
                        color = excludeAccent,
                        fontFamily = LeafGreenDarkColors.UiFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = if (searchExcludeMode == FileSearchExcludeMode.None) FontWeight.Medium else FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 中部文件浏览区（点击列表/网格空白处退出选择模式或重置搜索状态）
        val blankAreaInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(
                    interactionSource = blankAreaInteraction,
                    indication = null,
                    enabled = isSelectionMode || isSearching || isSearchFocused,
                    onClick = {
                        if (isSelectionMode) {
                            onSelectedIdsChange(emptySet())
                        } else {
                            resetSearchState()
                        }
                    },
                ),
        ) {
            if (displayedEntries.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val emptyText = when {
                            isSearching && typeFilter != FileTypeFilter.All ->
                                "未找到匹配的「${typeFilter.label}」文件"
                            isSearching ->
                                "未找到匹配的文件或目录"
                            typeFilter != FileTypeFilter.All ->
                                "当前筛选下暂无「${typeFilter.label}」文件"
                            else ->
                                "空目录"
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
                        if (typeFilter != FileTypeFilter.All) {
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
                                        onTypeFilterChange(FileTypeFilter.All)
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
                FileListContent(
                    entries = displayedEntries,
                    isSelectionMode = isSelectionMode,
                    selectedIds = selectedIds,
                    highlightQuery = searchQuery,
                    parentPathById = parentPathById,
                    onItemClick = { node -> handleItemClick(node) },
                    onItemLongClick = { node ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (!isSelectionMode) {
                            onSelectedIdsChange(setOf(node.id))
                        } else {
                            toggleSelectItem(node.id)
                        }
                    },
                )
            } else {
                FileGridContent(
                    entries = displayedEntries,
                    isSelectionMode = isSelectionMode,
                    selectedIds = selectedIds,
                    highlightQuery = searchQuery,
                    parentPathById = parentPathById,
                    onItemClick = { node -> handleItemClick(node) },
                    onItemLongClick = { node ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (!isSelectionMode) {
                            onSelectedIdsChange(setOf(node.id))
                        } else {
                            toggleSelectItem(node.id)
                        }
                    },
                )
            }
        }

        // 底部控制区：选择模式显示控制行 + 双排 8 操作栏；正常模式上方显示导航/新建图标组、下方显示「文件 / 编辑」快捷工具栏
        if (isSelectionMode) {
            FileSelectionBottomPanel(
                selectedCount = selectedNodes.size,
                availability = availability,
                onSelectAll = {
                    onSelectedIdsChange(displayedEntries.map { it.id }.toSet())
                },
                onCancel = {
                    onSelectedIdsChange(emptySet())
                },
                onOperationClick = { op ->
                    val actionParent = effectiveActionParentSegments ?: return@FileSelectionBottomPanel
                    onFileOperation(op, actionParent, selectedNodes)
                },
            )
        } else {
            FileNormalBottomBar(
                inSubDirectory = currentSectionSegments.isNotEmpty(),
                onSelectSubTool = onSelectSubTool,
                onReturnRootClick = { navigateToRoot() },
                onReturnUpClick = { navigateUp() },
                onCreateClick = { onRequestCreateEntry(isProjectRoot) },
            )
        }
    }
}

@Composable
private fun FileToolTopHeader(
    sectionTitle: String,
    viewMode: FileViewMode,
    sortOrder: EntrySortOrder,
    typeFilter: FileTypeFilter,
    onToggleViewMode: () -> Unit,
    onSelectSortOrder: (EntrySortOrder) -> Unit,
    onSelectTypeFilter: (FileTypeFilter) -> Unit,
) {
    val toggleShape = remember { RoundedCornerShape(11.dp) }
    val chipBg = if (sectionTitle == FileToolSection.Project.title) {
        LeafGreenDarkColors.AccentPurple.copy(alpha = 0.16f)
    } else {
        LeafGreenDarkColors.AccentBlue.copy(alpha = 0.15f)
    }
    val chipFg = if (sectionTitle == FileToolSection.Project.title) {
        LeafGreenDarkColors.AccentPurple
    } else {
        LeafGreenDarkColors.AccentBlue
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(36.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "文件",
                style = TextStyle(
                    color = LeafGreenDarkColors.TextPrimary,
                    fontFamily = LeafGreenDarkColors.UiFontFamily,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(chipBg)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = sectionTitle,
                    style = TextStyle(
                        color = chipFg,
                        fontFamily = LeafGreenDarkColors.UiFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val toggleInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .tactileSurface(shape = toggleShape, elevation = 3.dp)
                    .clickable(
                        interactionSource = toggleInteraction,
                        indication = null,
                        onClick = onToggleViewMode,
                    ),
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
                selectedOrder = sortOrder,
                onSelectOrder = onSelectSortOrder,
            )

            FileTypeFilterDropdownButton(
                selectedFilter = typeFilter,
                onSelectFilter = onSelectTypeFilter,
            )
        }
    }
}

/**
 * 目录 / 项目筛选模式下拉入口（位于排序按钮右侧，默认「全部」）。
 */
@Composable
fun FileTypeFilterDropdownButton(
    selectedFilter: FileTypeFilter,
    onSelectFilter: (FileTypeFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val buttonShape = remember { RoundedCornerShape(11.dp) }
    val menuShape = remember { RoundedCornerShape(14.dp) }
    val itemShape = remember { RoundedCornerShape(9.dp) }
    val buttonInteraction = remember { MutableInteractionSource() }
    val popupOffsetYPx = remember(density) { with(density) { 42.dp.roundToPx() } }

    val isFiltered = selectedFilter != FileTypeFilter.All
    val iconTint = if (expanded || isFiltered) {
        LeafGreenDarkColors.AccentBlue
    } else {
        LeafGreenDarkColors.TextPrimary.copy(alpha = 0.88f)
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
                .semantics { contentDescription = "筛选模式：${selectedFilter.label}" },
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
                val groups = remember {
                    listOf(
                        listOf(FileTypeFilter.All),
                        listOf(
                            FileTypeFilter.Image,
                            FileTypeFilter.Video,
                            FileTypeFilter.Audio,
                            FileTypeFilter.Document,
                            FileTypeFilter.Archive,
                        ),
                        listOf(FileTypeFilter.Other),
                    )
                }
                Column(
                    modifier = Modifier
                        .width(168.dp)
                        .tactileSurface(
                            shape = menuShape,
                            topColor = LeafGreenDarkColors.SurfaceTopHighlight,
                            bottomColor = LeafGreenDarkColors.SurfaceContainer,
                            rimTopColor = LeafGreenDarkColors.SurfaceBorder,
                            elevation = 8.dp,
                        )
                        .padding(vertical = 6.dp),
                ) {
                    groups.forEachIndexed { groupIndex, groupItems ->
                        if (groupIndex > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                    .height(0.6.dp)
                                    .background(LeafGreenDarkColors.HairlineSeparator),
                            )
                        }
                        for (option in groupItems) {
                            val isSelected = option == selectedFilter
                            val rowInteraction = remember { MutableInteractionSource() }
                            val semanticColor = when (option) {
                                FileTypeFilter.All -> LeafGreenDarkColors.AccentBlue
                                FileTypeFilter.Image -> LeafGreenDarkColors.AccentGreen
                                FileTypeFilter.Video -> LeafGreenDarkColors.AccentPurple
                                FileTypeFilter.Audio -> LeafGreenDarkColors.DangerAccent
                                FileTypeFilter.Document -> LeafGreenDarkColors.AccentBlue
                                FileTypeFilter.Archive -> LeafGreenDarkColors.AccentAmber
                                FileTypeFilter.Other -> if (isSelected) LeafGreenDarkColors.AccentBlue else LeafGreenDarkColors.TextSecondary
                            }
                            val optionIconTint = if (isSelected) semanticColor else semanticColor.copy(alpha = 0.86f)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp)
                                    .height(38.dp)
                                    .clip(itemShape)
                                    .background(
                                        if (isSelected) {
                                            LeafGreenDarkColors.AccentBlue.copy(alpha = 0.14f)
                                        } else {
                                            Color.Transparent
                                        },
                                    )
                                    .clickable(
                                        interactionSource = rowInteraction,
                                        indication = null,
                                    ) {
                                        onSelectFilter(option)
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
                                        filter = option,
                                        color = optionIconTint,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = option.label,
                                        style = TextStyle(
                                            color = if (isSelected) {
                                                LeafGreenDarkColors.AccentBlue
                                            } else {
                                                LeafGreenDarkColors.TextPrimary
                                            },
                                            fontFamily = LeafGreenDarkColors.UiFontFamily,
                                            fontSize = 13.5.sp,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                                        ),
                                        maxLines = 1,
                                    )
                                }
                                if (isSelected) {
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
                        }
                    }
                }
            }
        }
    }
}

/**
 * 筛选模式入口圆润实面双色漏斗图标（与 GridToggleIcon / FileFolderIcon / HomeHouseIcon 视觉分量完全统一）：
 * 顶部宽口圆角实心斗身 + 顶部柔光高光边 + 深色立体斜切导流嘴。
 */
@Composable
fun FileFilterIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        val bodyColor = color
        val spoutColor = color.darken(0.22f)

        // 底部立体导流嘴（深色分层）
        val spoutPath = Path().apply {
            moveTo(9.4f * u, 11.4f * u)
            lineTo(14.6f * u, 11.4f * u)
            lineTo(14.6f * u, 19.3f * u)
            quadraticTo(14.6f * u, 20.6f * u, 13.4f * u, 19.9f * u)
            lineTo(10.2f * u, 17.7f * u)
            quadraticTo(9.4f * u, 17.1f * u, 9.4f * u, 16.0f * u)
            close()
        }
        drawPath(path = spoutPath, color = spoutColor)

        // 上半部圆角漏斗实面
        val cupPath = Path().apply {
            moveTo(4.6f * u, 3.6f * u)
            lineTo(19.4f * u, 3.6f * u)
            quadraticTo(21.4f * u, 3.6f * u, 20.2f * u, 5.2f * u)
            lineTo(14.6f * u, 12.2f * u)
            lineTo(9.4f * u, 12.2f * u)
            lineTo(3.8f * u, 5.2f * u)
            quadraticTo(2.6f * u, 3.6f * u, 4.6f * u, 3.6f * u)
            close()
        }
        drawPath(path = cupPath, color = bodyColor)

        // 顶部细微高光折痕
        drawLine(
            color = Color.White.copy(alpha = 0.28f),
            start = Offset(5.4f * u, 4.7f * u),
            end = Offset(18.6f * u, 4.7f * u),
            strokeWidth = 0.9f * u,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * 排序方式 6 个选项的专属矢量图标（按 feedback/Termux-X-SVG-Icons/sort/ 几何规范 + 项目实面双色立体风格重绘）：
 * - 最新优先：实面反白时钟 + ↓
 * - 最早优先：实面反白时钟 + ↑
 * - 名称升序：加粗 A + ↑
 * - 名称降序：加粗 Z + ↓
 * - 从小到大：三柱圆角实心阶梯 + ↑
 * - 从大到小：三柱圆角实心阶梯 + ↓
 */
@Composable
private fun SortOrderOptionIcon(
    order: EntrySortOrder,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        val stroke = 2.15f * u
        val strokeStyle = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val cutoutInk = Color(0xFF1A1B26).copy(alpha = 0.88f)
        val arrowColor = color.lighten(0.10f)

        fun drawArrowUp() {
            drawLine(arrowColor, Offset(18.8f * u, 19.6f * u), Offset(18.8f * u, 4.4f * u), strokeWidth = stroke, cap = StrokeCap.Round)
            val head = Path().apply {
                moveTo(15.4f * u, 7.8f * u)
                lineTo(18.8f * u, 4.4f * u)
                lineTo(22.2f * u, 7.8f * u)
            }
            drawPath(head, color = arrowColor, style = strokeStyle)
        }

        fun drawArrowDown() {
            drawLine(arrowColor, Offset(18.8f * u, 4.4f * u), Offset(18.8f * u, 19.6f * u), strokeWidth = stroke, cap = StrokeCap.Round)
            val head = Path().apply {
                moveTo(15.4f * u, 16.2f * u)
                lineTo(18.8f * u, 19.6f * u)
                lineTo(22.2f * u, 16.2f * u)
            }
            drawPath(head, color = arrowColor, style = strokeStyle)
        }

        fun drawSolidClockLeft() {
            val center = Offset(7.8f * u, 12f * u)
            val radius = 6.2f * u
            drawCircle(color = color, radius = radius, center = center)
            val hands = Path().apply {
                moveTo(7.8f * u, 8.2f * u)
                lineTo(7.8f * u, 12.1f * u)
                lineTo(10.5f * u, 13.7f * u)
            }
            drawPath(
                path = hands,
                color = cutoutInk,
                style = Stroke(width = 1.85f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        fun drawSolidSizeBarsLeft() {
            val barW = 2.8f * u
            val cr = CornerRadius(1.2f * u, 1.2f * u)
            drawRoundRect(color.darken(0.22f), Offset(2.0f * u, 14.2f * u), Size(barW, 5.8f * u), cr)
            drawRoundRect(color.darken(0.08f), Offset(6.2f * u, 9.6f * u), Size(barW, 10.4f * u), cr)
            drawRoundRect(color.lighten(0.08f), Offset(10.4f * u, 4.6f * u), Size(barW, 15.4f * u), cr)
        }

        when (order) {
            EntrySortOrder.NewestFirst -> {
                drawSolidClockLeft()
                drawArrowDown()
            }

            EntrySortOrder.OldestFirst -> {
                drawSolidClockLeft()
                drawArrowUp()
            }

            EntrySortOrder.NameAsc -> {
                val letterA = Path().apply {
                    moveTo(2.4f * u, 19.2f * u)
                    lineTo(7.6f * u, 4.8f * u)
                    lineTo(12.8f * u, 19.2f * u)
                }
                drawPath(letterA, color = color, style = strokeStyle)
                drawLine(color, Offset(4.2f * u, 14.4f * u), Offset(11.0f * u, 14.4f * u), strokeWidth = stroke * 0.92f, cap = StrokeCap.Round)
                drawArrowUp()
            }

            EntrySortOrder.NameDesc -> {
                val letterZ = Path().apply {
                    moveTo(2.6f * u, 5.0f * u)
                    lineTo(12.6f * u, 5.0f * u)
                    lineTo(2.6f * u, 19.0f * u)
                    lineTo(12.6f * u, 19.0f * u)
                }
                drawPath(letterZ, color = color, style = strokeStyle)
                drawArrowDown()
            }

            EntrySortOrder.SizeDesc -> {
                drawSolidSizeBarsLeft()
                drawArrowDown()
            }

            EntrySortOrder.SizeAsc -> {
                drawSolidSizeBarsLeft()
                drawArrowUp()
            }
        }
    }
}

/**
 * 筛选模式 7 个选项的专属实面双色立体图标（严格沿用 feedback/Termux-X-SVG-Icons/filter/ 图形识别度，
 * 全面统一为项目圆润实面 + 双色层次 + 深色反白精刻风格）：
 * - 全部：双色 2×2 圆角实心四宫格
 * - 图片：实面相框 + 反白画幅 + 双层山峰与日点
 * - 视频：实面圆角画框 + 深色反白居中播放三角
 * - 音频：实心双连梁音符 + 立体椭圆符头
 * - 文档：双层实面折角文档 + 深色反白文本横线
 * - 压缩包：双层实面折角封档 + 反白交错拉链齿 + 实心拉链头
 * - 其他：圆角实面徽章 + 三点反白省略号
 */
@Composable
fun FileTypeFilterOptionIcon(
    filter: FileTypeFilter,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        val mainColor = color
        val brightColor = color.lighten(0.14f)
        val deepColor = color.darken(0.24f)
        val cutoutInk = Color(0xFF1A1B26).copy(alpha = 0.86f)

        fun buildFoldedPagePath(left: Float, right: Float, foldX: Float): Path {
            val top = 2.4f * u
            val bottom = 21.6f * u
            val foldY = 7.4f * u
            val r = 2.2f * u
            return Path().apply {
                moveTo(left + r, top)
                lineTo(foldX, top)
                lineTo(right, foldY)
                lineTo(right, bottom - r)
                quadraticTo(right, bottom, right - r, bottom)
                lineTo(left + r, bottom)
                quadraticTo(left, bottom, left, bottom - r)
                lineTo(left, top + r)
                quadraticTo(left, top, left + r, top)
                close()
            }
        }

        fun drawFoldTriangle(foldX: Float, right: Float) {
            val top = 2.4f * u
            val foldY = 7.4f * u
            val r = 1.2f * u
            val fold = Path().apply {
                moveTo(foldX, top)
                lineTo(foldX, foldY - r)
                quadraticTo(foldX, foldY, foldX + r, foldY)
                lineTo(right, foldY)
                close()
            }
            drawPath(fold, color = deepColor)
        }

        when (filter) {
            FileTypeFilter.All -> {
                val boxSize = Size(7.8f * u, 7.8f * u)
                val cr = CornerRadius(2.1f * u, 2.1f * u)
                drawRoundRect(brightColor, Offset(2.8f * u, 2.8f * u), boxSize, cr)
                drawRoundRect(deepColor, Offset(13.4f * u, 2.8f * u), boxSize, cr)
                drawRoundRect(deepColor, Offset(2.8f * u, 13.4f * u), boxSize, cr)
                drawRoundRect(mainColor, Offset(13.4f * u, 13.4f * u), boxSize, cr)
            }

            FileTypeFilter.Image -> {
                val tl = Offset(2.6f * u, 2.6f * u)
                val sz = Size(18.8f * u, 18.8f * u)
                val cr = CornerRadius(3.8f * u, 3.8f * u)
                // 外框实面 + 深色取景窗 + 实心日点与双层山峰
                drawRoundRect(mainColor, tl, sz, cr)
                drawRoundRect(
                    color = cutoutInk,
                    topLeft = Offset(4.8f * u, 4.8f * u),
                    size = Size(14.4f * u, 14.4f * u),
                    cornerRadius = CornerRadius(2.0f * u, 2.0f * u),
                )
                drawCircle(color = brightColor, radius = 1.75f * u, center = Offset(8.5f * u, 8.6f * u))
                val rearPeak = Path().apply {
                    moveTo(10.8f * u, 19.2f * u)
                    lineTo(15.1f * u, 12.2f * u)
                    lineTo(19.2f * u, 17.0f * u)
                    lineTo(19.2f * u, 19.2f * u)
                    close()
                }
                drawPath(rearPeak, color = deepColor)
                val frontPeak = Path().apply {
                    moveTo(4.8f * u, 19.2f * u)
                    lineTo(9.4f * u, 12.6f * u)
                    lineTo(14.6f * u, 19.2f * u)
                    close()
                }
                drawPath(frontPeak, color = brightColor)
            }

            FileTypeFilter.Video -> {
                val tl = Offset(2.4f * u, 3.8f * u)
                val sz = Size(19.2f * u, 16.4f * u)
                val cr = CornerRadius(3.8f * u, 3.8f * u)
                drawRoundRect(mainColor, tl, sz, cr)
                drawLine(
                    color = Color.White.copy(alpha = 0.26f),
                    start = Offset(5.2f * u, 4.8f * u),
                    end = Offset(18.8f * u, 4.8f * u),
                    strokeWidth = 0.9f * u,
                    cap = StrokeCap.Round,
                )
                val play = Path().apply {
                    moveTo(9.8f * u, 7.9f * u)
                    lineTo(16.4f * u, 12.0f * u)
                    lineTo(9.8f * u, 16.1f * u)
                    close()
                }
                drawPath(play, color = cutoutInk)
            }

            FileTypeFilter.Audio -> {
                // 顶部双层倾斜连梁 + 粗实音干 + 实心椭圆符头
                val beam = Path().apply {
                    moveTo(8.2f * u, 4.6f * u)
                    lineTo(20.6f * u, 2.0f * u)
                    lineTo(20.6f * u, 5.4f * u)
                    lineTo(8.2f * u, 8.0f * u)
                    close()
                }
                drawPath(beam, color = brightColor)
                val secondBeam = Path().apply {
                    moveTo(8.2f * u, 8.8f * u)
                    lineTo(20.6f * u, 6.2f * u)
                    lineTo(20.6f * u, 8.4f * u)
                    lineTo(8.2f * u, 11.0f * u)
                    close()
                }
                drawPath(secondBeam, color = deepColor)
                drawLine(mainColor, Offset(9.2f * u, 5.8f * u), Offset(9.2f * u, 18.0f * u), strokeWidth = 2.1f * u, cap = StrokeCap.Round)
                drawLine(mainColor, Offset(19.6f * u, 3.6f * u), Offset(19.6f * u, 15.2f * u), strokeWidth = 2.1f * u, cap = StrokeCap.Round)
                drawOval(color = brightColor, topLeft = Offset(2.2f * u, 15.2f * u), size = Size(8.0f * u, 5.4f * u))
                drawOval(color = mainColor, topLeft = Offset(12.6f * u, 12.4f * u), size = Size(8.0f * u, 5.4f * u))
            }

            FileTypeFilter.Document -> {
                val doc = buildFoldedPagePath(left = 4.4f * u, right = 19.6f * u, foldX = 14.0f * u)
                drawPath(doc, color = brightColor)
                drawFoldTriangle(foldX = 14.0f * u, right = 19.6f * u)
                val lineStroke = 1.75f * u
                drawLine(cutoutInk, Offset(7.6f * u, 11.8f * u), Offset(16.4f * u, 11.8f * u), strokeWidth = lineStroke, cap = StrokeCap.Round)
                drawLine(cutoutInk, Offset(7.6f * u, 15.6f * u), Offset(16.4f * u, 15.6f * u), strokeWidth = lineStroke, cap = StrokeCap.Round)
                drawLine(cutoutInk, Offset(7.6f * u, 18.8f * u), Offset(13.2f * u, 18.8f * u), strokeWidth = lineStroke, cap = StrokeCap.Round)
            }

            FileTypeFilter.Archive -> {
                val page = buildFoldedPagePath(left = 3.8f * u, right = 20.2f * u, foldX = 14.6f * u)
                drawPath(page, color = mainColor)
                drawFoldTriangle(foldX = 14.6f * u, right = 20.2f * u)
                // 反白交错拉链齿 + 反白拉链头框
                val toothW = 2.3f * u
                val toothH = 1.45f * u
                val toothCr = CornerRadius(0.6f * u, 0.6f * u)
                drawRoundRect(cutoutInk, Offset(11.0f * u, 3.4f * u), Size(toothW, toothH), toothCr)
                drawRoundRect(cutoutInk, Offset(9.0f * u, 5.8f * u), Size(toothW, toothH), toothCr)
                drawRoundRect(cutoutInk, Offset(11.0f * u, 8.2f * u), Size(toothW, toothH), toothCr)
                drawRoundRect(cutoutInk, Offset(9.0f * u, 10.6f * u), Size(toothW, toothH), toothCr)
                drawRoundRect(cutoutInk, Offset(11.0f * u, 13.0f * u), Size(toothW, toothH), toothCr)
                drawRoundRect(
                    color = cutoutInk,
                    topLeft = Offset(8.8f * u, 15.4f * u),
                    size = Size(4.8f * u, 4.2f * u),
                    cornerRadius = CornerRadius(1.2f * u, 1.2f * u),
                )
                drawRoundRect(
                    color = brightColor,
                    topLeft = Offset(10.2f * u, 16.6f * u),
                    size = Size(2.0f * u, 1.8f * u),
                    cornerRadius = CornerRadius(0.6f * u, 0.6f * u),
                )
            }

            FileTypeFilter.Other -> {
                val tl = Offset(2.8f * u, 2.8f * u)
                val sz = Size(18.4f * u, 18.4f * u)
                val cr = CornerRadius(4.6f * u, 4.6f * u)
                drawRoundRect(mainColor, tl, sz, cr)
                drawLine(
                    color = Color.White.copy(alpha = 0.24f),
                    start = Offset(6.2f * u, 3.8f * u),
                    end = Offset(17.8f * u, 3.8f * u),
                    strokeWidth = 0.9f * u,
                    cap = StrokeCap.Round,
                )
                val dotR = 1.55f * u
                drawCircle(color = cutoutInk, radius = dotR, center = Offset(7.6f * u, 12f * u))
                drawCircle(color = cutoutInk, radius = dotR, center = Offset(12f * u, 12f * u))
                drawCircle(color = cutoutInk, radius = dotR, center = Offset(16.4f * u, 12f * u))
            }
        }
    }
}

/**
 * 目录 / 项目 / 便签统一右上角排序下拉入口（位置与规格完全一致，各自维护独立配置）。
 */
@Composable
fun EntrySortDropdownButton(
    selectedOrder: EntrySortOrder,
    onSelectOrder: (EntrySortOrder) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val buttonShape = remember { RoundedCornerShape(11.dp) }
    val menuShape = remember { RoundedCornerShape(14.dp) }
    val itemShape = remember { RoundedCornerShape(9.dp) }
    val buttonInteraction = remember { MutableInteractionSource() }
    val popupOffsetYPx = remember(density) { with(density) { 42.dp.roundToPx() } }

    val iconTint = if (expanded || selectedOrder != EntrySortOrder.NewestFirst) {
        LeafGreenDarkColors.AccentBlue
    } else {
        LeafGreenDarkColors.TextPrimary.copy(alpha = 0.88f)
    }

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .tactileSurface(
                    shape = buttonShape,
                    rimTopColor = if (expanded) {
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
                .semantics { contentDescription = "排序方式：${selectedOrder.label}" },
            contentAlignment = Alignment.Center,
        ) {
            NotesSortIcon(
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
                val groups = remember {
                    listOf(
                        listOf(EntrySortOrder.NewestFirst, EntrySortOrder.OldestFirst),
                        listOf(EntrySortOrder.NameAsc, EntrySortOrder.NameDesc),
                        listOf(EntrySortOrder.SizeDesc, EntrySortOrder.SizeAsc),
                    )
                }
                Column(
                    modifier = Modifier
                        .width(178.dp)
                        .tactileSurface(
                            shape = menuShape,
                            topColor = LeafGreenDarkColors.SurfaceTopHighlight,
                            bottomColor = LeafGreenDarkColors.SurfaceContainer,
                            rimTopColor = LeafGreenDarkColors.SurfaceBorder,
                            elevation = 8.dp,
                        )
                        .padding(vertical = 6.dp),
                ) {
                    groups.forEachIndexed { groupIndex, groupItems ->
                        if (groupIndex > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                    .height(0.6.dp)
                                    .background(LeafGreenDarkColors.HairlineSeparator),
                            )
                        }
                        for (option in groupItems) {
                            val isSelected = option == selectedOrder
                            val rowInteraction = remember { MutableInteractionSource() }
                            val semanticColor = when (option) {
                                EntrySortOrder.NewestFirst, EntrySortOrder.OldestFirst -> LeafGreenDarkColors.AccentBlue
                                EntrySortOrder.NameAsc, EntrySortOrder.NameDesc -> LeafGreenDarkColors.AccentPurple
                                EntrySortOrder.SizeDesc, EntrySortOrder.SizeAsc -> LeafGreenDarkColors.AccentAmber
                            }
                            val optionIconTint = if (isSelected) semanticColor else semanticColor.copy(alpha = 0.86f)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp)
                                    .height(38.dp)
                                    .clip(itemShape)
                                    .background(
                                        if (isSelected) {
                                            LeafGreenDarkColors.AccentBlue.copy(alpha = 0.14f)
                                        } else {
                                            Color.Transparent
                                        },
                                    )
                                    .clickable(
                                        interactionSource = rowInteraction,
                                        indication = null,
                                    ) {
                                        onSelectOrder(option)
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
                                    SortOrderOptionIcon(
                                        order = option,
                                        color = optionIconTint,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = option.label,
                                        style = TextStyle(
                                            color = if (isSelected) {
                                                LeafGreenDarkColors.AccentBlue
                                            } else {
                                                LeafGreenDarkColors.TextPrimary
                                            },
                                            fontFamily = LeafGreenDarkColors.UiFontFamily,
                                            fontSize = 13.5.sp,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                                        ),
                                        maxLines = 1,
                                    )
                                }
                                if (isSelected) {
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
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FilePathBar(
    section: FileToolSection,
    displayPath: String,
    canNavigateUp: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    inElevatedSurface: Boolean = false,
) {
    val shape = remember { RoundedCornerShape(15.dp) }
    val interactionSource = remember { MutableInteractionSource() }
    val badgeTint = if (section == FileToolSection.Directory) {
        LeafGreenDarkColors.AccentAmber
    } else {
        LeafGreenDarkColors.AccentPurple
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .recessedWell(shape = shape, inElevatedSurface = inElevatedSurface)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SquircleIconBadge(tintColor = badgeTint, size = 34.dp, cornerRadius = 10.dp) {
            if (section == FileToolSection.Directory) {
                HomeHouseIcon(
                    color = LeafGreenDarkColors.AccentAmber,
                    modifier = Modifier.size(19.dp),
                )
            } else {
                ProjectFolderIcon(
                    color = LeafGreenDarkColors.AccentPurple,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = displayPath,
            modifier = Modifier.weight(1f),
            style = TextStyle(
                color = if (canNavigateUp) {
                    LeafGreenDarkColors.TextPrimary
                } else {
                    LeafGreenDarkColors.TextSecondary
                },
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.width(8.dp))

        ChevronRightSmallIcon(
            color = LeafGreenDarkColors.TextMuted,
            modifier = Modifier.size(14.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileListContent(
    entries: List<FileNode>,
    isSelectionMode: Boolean,
    selectedIds: Set<String>,
    highlightQuery: String = "",
    parentPathById: Map<String, String> = emptyMap(),
    onItemClick: (FileNode) -> Unit,
    onItemLongClick: (FileNode) -> Unit,
) {
    val groupShape = remember { RoundedCornerShape(18.dp) }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 14.dp),
    ) {
        item(key = "ios_grouped_file_card") {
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
                entries.forEachIndexed { index, node ->
                    key(node.id) {
                        val isSelected = node.id in selectedIds
                        val interactionSource = remember { MutableInteractionSource() }
                        val badgeTint = when (node.type) {
                            FileEntryType.Folder -> LeafGreenDarkColors.AccentAmber
                            FileEntryType.ProjectFolder -> LeafGreenDarkColors.AccentPurple
                            FileEntryType.File -> LeafGreenDarkColors.AccentCyan
                        }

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
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = { onItemClick(node) },
                                    onLongClick = { onItemLongClick(node) },
                                )
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SquircleIconBadge(tintColor = badgeTint, size = 34.dp, cornerRadius = 10.dp) {
                                FileNodeGlyph(
                                    type = node.type,
                                    modifier = Modifier.size(20.dp),
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                val highlightedName = remember(node.name, highlightQuery) {
                                    buildSearchHighlightedName(node.name, highlightQuery)
                                }
                                val matchParentPath = parentPathById[node.id]
                                Text(
                                    text = highlightedName,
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = matchParentPath ?: node.displayTime,
                                        modifier = if (matchParentPath != null) Modifier.weight(1f, fill = false) else Modifier,
                                        style = TextStyle(
                                            color = LeafGreenDarkColors.TextMuted,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.5.sp,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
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
                                        text = node.displaySize,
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
                                SelectionCircleIndicator(
                                    isSelected = isSelected,
                                    selectedFill = LeafGreenDarkColors.AccentBlue,
                                    selectedCheckColor = Color.White,
                                    unselectedFill = FileSelectionUncheckedDot,
                                    modifier = Modifier.size(21.dp),
                                )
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileGridContent(
    entries: List<FileNode>,
    isSelectionMode: Boolean,
    selectedIds: Set<String>,
    highlightQuery: String = "",
    parentPathById: Map<String, String> = emptyMap(),
    onItemClick: (FileNode) -> Unit,
    onItemLongClick: (FileNode) -> Unit,
) {
    // 2 列 Bento 左对齐磁贴：与路径栏、列表模式共享同一 14dp 左内边距 + 34dp Squircle 图标垂直基准轴
    val rows = remember(entries) { entries.chunked(2) }
    val cellShape = remember { RoundedCornerShape(16.dp) }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(
            items = rows,
            key = { row -> row.joinToString("_") { it.id } },
        ) { rowNodes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for (node in rowNodes) {
                    key(node.id) {
                        val isSelected = node.id in selectedIds
                        val interactionSource = remember { MutableInteractionSource() }
                        val badgeTint = when (node.type) {
                            FileEntryType.Folder -> LeafGreenDarkColors.AccentAmber
                            FileEntryType.ProjectFolder -> LeafGreenDarkColors.AccentPurple
                            FileEntryType.File -> LeafGreenDarkColors.AccentCyan
                        }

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
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = { onItemClick(node) },
                                    onLongClick = { onItemLongClick(node) },
                                )
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                SquircleIconBadge(tintColor = badgeTint, size = 34.dp, cornerRadius = 10.dp) {
                                    FileNodeGlyph(
                                        type = node.type,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                if (isSelectionMode) {
                                    SelectionCircleIndicator(
                                        isSelected = isSelected,
                                        selectedFill = LeafGreenDarkColors.AccentBlue,
                                        selectedCheckColor = Color.White,
                                        unselectedFill = FileSelectionUncheckedDot,
                                        modifier = Modifier.size(19.dp),
                                    )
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
                                val highlightedName = remember(node.name, highlightQuery) {
                                    buildSearchHighlightedName(node.name, highlightQuery)
                                }
                                val matchParentPath = parentPathById[node.id]
                                Text(
                                    text = highlightedName,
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
                                if (matchParentPath != null) {
                                    Text(
                                        text = matchParentPath,
                                        style = TextStyle(
                                            color = LeafGreenDarkColors.TextMuted,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.5.sp,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Text(
                                            text = node.displayTime,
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
                                            text = node.displaySize,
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
                }
                if (rowNodes.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun FileNodeGlyph(
    type: FileEntryType,
    modifier: Modifier = Modifier,
) {
    when (type) {
        FileEntryType.Folder -> FileFolderIcon(
            color = LeafGreenDarkColors.AccentAmber,
            modifier = modifier,
        )
        FileEntryType.ProjectFolder -> ProjectFolderIcon(
            color = LeafGreenDarkColors.AccentPurple,
            modifier = modifier,
        )
        FileEntryType.File -> FileDocumentIcon(
            color = LeafGreenDarkColors.AccentCyan,
            modifier = modifier,
        )
    }
}

/**
 * 正常浏览底部两层结构：
 * - 上层（位于「文件」工具栏之上、右对齐）：
 *   根目录仅显示「新建（+）」图标按钮；进入子目录后在新建左侧依次显示「返回根目录（房子）」「返回上一级（回旋箭头）」「新建（+）」。
 * - 下层（独立工具快捷栏，不被新建按钮占用）：左侧展示「文件」快捷入口（图标在上、名称在下）。
 */
@Composable
private fun FileNormalBottomBar(
    inSubDirectory: Boolean,
    onSelectSubTool: (ToolsSubTool) -> Unit,
    onReturnRootClick: () -> Unit,
    onReturnUpClick: () -> Unit,
    onCreateClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 上层：悬浮于工具栏之上的快捷图标操作行（从左至右：返回根目录、返回上一级、新建）
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FileQuickNavIconRow(
                inSubDirectory = inSubDirectory,
                onReturnRootClick = onReturnRootClick,
                onReturnUpClick = onReturnUpClick,
                onCreateClick = onCreateClick,
            )
        }

        // 下层：独立工具快捷栏（「文件」「便签」并排一键切换）
        ToolsShortcutDock(
            activeSubTool = ToolsSubTool.Files,
            onSelectSubTool = onSelectSubTool,
        )
    }
}

/**
 * 目录浏览主界面与目标目录选择器共用的右下角快捷图标操作行：
 * 根目录仅展示「新建(+)」；进入子目录后在新建左侧依次出现「返回根目录(房子)」「返回上一级(回旋箭头)」「新建(+)」。
 */
@Composable
fun FileQuickNavIconRow(
    inSubDirectory: Boolean,
    onReturnRootClick: () -> Unit,
    onReturnUpClick: () -> Unit,
    onCreateClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (inSubDirectory) {
            FloatingIconActionButton(
                contentDesc = "根目录",
                enabled = enabled,
                onClick = onReturnRootClick,
            ) { iconColor ->
                HomeHouseIcon(
                    color = iconColor,
                    modifier = Modifier.size(19.dp),
                )
            }
            FloatingIconActionButton(
                contentDesc = "返回",
                enabled = enabled,
                onClick = onReturnUpClick,
            ) { iconColor ->
                ReturnUpLevelIcon(
                    color = iconColor,
                    modifier = Modifier.size(19.dp),
                )
            }
        }

        FloatingIconActionButton(
            contentDesc = "新建",
            enabled = enabled,
            onClick = onCreateClick,
        ) { iconColor ->
            PlusActionIcon(
                color = iconColor,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun FloatingIconActionButton(
    contentDesc: String,
    enabled: Boolean,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val topColor = if (enabled) LeafGreenDarkColors.FloatingButtonTop else UnifiedSheetTokens.DisabledBg
    val bottomColor = if (enabled) LeafGreenDarkColors.FloatingButtonBottom else UnifiedSheetTokens.DisabledBg
    val iconColor = if (enabled) LeafGreenDarkColors.TextPrimary else UnifiedSheetTokens.DisabledText

    Box(
        modifier = Modifier
            .size(44.dp)
            .semantics { contentDescription = contentDesc }
            .tactileSurface(
                shape = CircleShape,
                topColor = topColor,
                bottomColor = bottomColor,
                rimTopColor = if (enabled) Color.White.copy(alpha = 0.24f) else LeafGreenDarkColors.SpecularTopRim,
                elevation = if (enabled) 7.dp else 0.dp,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        icon(iconColor)
    }
}

/**
 * 选择模式底部控制行 + 双排 8 项操作栏（复刻 01-操作状态.png，严格区分启用/禁用状态）。
 */
@Composable
private fun FileSelectionBottomPanel(
    selectedCount: Int,
    availability: FileActionAvailability,
    onSelectAll: () -> Unit,
    onCancel: () -> Unit,
    onOperationClick: (FileOperation) -> Unit,
) {
    val selectAllInteraction = remember { MutableInteractionSource() }
    val cancelInteraction = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 选择控制行：左「已选 N 项」，右依次带轻微包边的「全选」「取消」胶囊
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "已选 $selectedCount 项",
                style = TextStyle(
                    color = LeafGreenDarkColors.TextSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(CircleShape)
                        .background(LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.72f))
                        .border(
                            width = 1.dp,
                            color = LeafGreenDarkColors.PrimaryGreen.copy(alpha = 0.60f),
                            shape = CircleShape,
                        )
                        .clickable(
                            interactionSource = selectAllInteraction,
                            indication = null,
                            onClick = onSelectAll,
                        )
                        .padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    SelectAllIcon(
                        color = LeafGreenDarkColors.CommandHighlight,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "全选",
                        style = TextStyle(
                            color = LeafGreenDarkColors.CommandHighlight,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }

                Row(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(CircleShape)
                        .background(FileCardSurfaceIdle)
                        .border(
                            width = 1.dp,
                            color = LeafGreenDarkColors.TextSecondary.copy(alpha = 0.38f),
                            shape = CircleShape,
                        )
                        .clickable(
                            interactionSource = cancelInteraction,
                            indication = null,
                            onClick = onCancel,
                        )
                        .padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CancelCrossSmallIcon(
                        color = LeafGreenDarkColors.TextPrimary,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = "取消",
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
            }
        }

        // 第一排：压缩 / 解压 / 属性 / 终端
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SelectionActionCard(
                label = "压缩",
                enabled = availability.compress,
                onClick = { onOperationClick(FileOperation.Compress) },
                modifier = Modifier.weight(1f),
            ) { iconColor ->
                OpCompressIcon(iconColor, Modifier.size(19.dp))
            }
            SelectionActionCard(
                label = "解压",
                enabled = availability.extract,
                onClick = { onOperationClick(FileOperation.Extract) },
                modifier = Modifier.weight(1f),
            ) { iconColor ->
                OpExtractIcon(iconColor, Modifier.size(19.dp))
            }
            SelectionActionCard(
                label = "属性",
                enabled = availability.properties,
                onClick = { onOperationClick(FileOperation.Properties) },
                modifier = Modifier.weight(1f),
            ) { iconColor ->
                OpInfoIcon(iconColor, Modifier.size(19.dp))
            }
            SelectionActionCard(
                label = "终端",
                enabled = availability.terminal,
                onClick = { onOperationClick(FileOperation.Terminal) },
                modifier = Modifier.weight(1f),
            ) { iconColor ->
                OpTerminalBoxIcon(iconColor, Modifier.size(19.dp))
            }
        }

        // 第二排：复制 / 移动 / 命名 / 删除
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SelectionActionCard(
                label = "复制",
                enabled = availability.copy,
                onClick = { onOperationClick(FileOperation.Copy) },
                modifier = Modifier.weight(1f),
            ) { iconColor ->
                OpCopyIcon(iconColor, Modifier.size(19.dp))
            }
            SelectionActionCard(
                label = "移动",
                enabled = availability.move,
                onClick = { onOperationClick(FileOperation.Move) },
                modifier = Modifier.weight(1f),
            ) { iconColor ->
                OpMoveScissorsIcon(iconColor, Modifier.size(19.dp))
            }
            SelectionActionCard(
                label = "命名",
                enabled = availability.rename,
                onClick = { onOperationClick(FileOperation.Rename) },
                modifier = Modifier.weight(1f),
            ) { iconColor ->
                OpRenamePencilIcon(iconColor, Modifier.size(19.dp))
            }
            SelectionActionCard(
                label = "删除",
                enabled = availability.delete,
                isDanger = true,
                onClick = { onOperationClick(FileOperation.Delete) },
                modifier = Modifier.weight(1f),
            ) { iconColor ->
                OpDeleteTrashIcon(iconColor, Modifier.size(19.dp))
            }
        }
    }
}

@Composable
private fun SelectionActionCard(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDanger: Boolean = false,
    icon: @Composable (Color) -> Unit,
) {
    val cardShape = remember { RoundedCornerShape(14.dp) }
    val interactionSource = remember { MutableInteractionSource() }

    val iconColor = when {
        !enabled -> FileActionDisabledColor
        isDanger -> FileDeleteAccent
        else -> LeafGreenDarkColors.TextPrimary
    }
    val labelColor = when {
        !enabled -> FileActionDisabledColor
        isDanger -> FileDeleteAccent
        else -> LeafGreenDarkColors.TextSecondary
    }

    Column(
        modifier = modifier
            .height(54.dp)
            .tactileSurface(
                shape = cardShape,
                topColor = if (enabled) LeafGreenDarkColors.SurfaceTopHighlight else FileActionDisabledBg,
                bottomColor = if (enabled) LeafGreenDarkColors.SurfaceContainer else FileActionDisabledBg,
                elevation = if (enabled) 3.dp else 0.dp,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        icon(iconColor)
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = label,
            style = TextStyle(
                color = labelColor,
                fontFamily = LeafGreenDarkColors.UiFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            maxLines = 1,
        )
    }
}

/**
 * 校验新建文件名：允许任意自定义后缀（如 .md / .py / .myext），但必须包含有效主文件名与有效后缀。
 */
private fun hasValidFileExtension(rawName: String): Boolean {
    val trimmed = rawName.trim()
    if (trimmed.isEmpty()) return false
    if (trimmed.any { it == '/' || it == '\\' }) return false
    val dotIndex = trimmed.lastIndexOf('.')
    if (dotIndex <= 0 || dotIndex >= trimmed.lastIndex) return false
    val ext = trimmed.substring(dotIndex + 1)
    return ext.isNotEmpty() && ext.none { it.isWhitespace() }
}

private fun isValidFolderName(rawName: String): Boolean {
    val trimmed = rawName.trim()
    return trimmed.isNotEmpty() &&
        trimmed != "." &&
        trimmed != ".." &&
        trimmed.none { it == '/' || it == '\\' || it == '\u0000' }
}

/**
 * 轻量新建窗口：
 * - 项目根目录（isProjectRootOnly = true）：仅新建项目目录；
 * - 目录模式或具体项目内部：支持切换新建文件夹或文件；
 * - 新建文件时允许自定义后缀，且必须带有有效后缀，否则禁止新建。
 */
@Composable
fun CreateFileEntryModal(
    isProjectRootOnly: Boolean,
    existingNames: Set<String> = emptySet(),
    onRequestShowImeWindowMode: () -> Unit,
    onCancel: () -> Unit,
    onConfirm: (name: String, type: FileEntryType) -> Unit,
) {
    var selectedType by remember(isProjectRootOnly) {
        mutableStateOf(
            if (isProjectRootOnly) FileEntryType.ProjectFolder else FileEntryType.Folder,
        )
    }
    var nameText by remember { mutableStateOf("") }
    var attemptedSubmit by remember { mutableStateOf(false) }

    val trimmedName = nameText.trim()
    val isFileMode = selectedType == FileEntryType.File
    val isProjectMode = selectedType == FileEntryType.ProjectFolder
    val suffixViolationMsg = when {
        trimmedName.isEmpty() -> null
        isFileMode && !hasValidFileExtension(trimmedName) -> "名称必须带有后缀"
        isProjectMode && trimmedName.contains('.') -> "名称不能带有后缀"
        else -> null
    }
    val immediateError = when {
        trimmedName.isEmpty() -> null
        else -> {
            val baseError = FileToolMockData.validateSingleEntryName(trimmedName)
            when {
                baseError != null -> baseError
                trimmedName in existingNames -> "名称已存在"
                else -> null
            }
        }
    }
    val validationError = immediateError ?: if (attemptedSubmit) suffixViolationMsg else null
    val canConfirm = trimmedName.isNotEmpty() && immediateError == null && !(attemptedSubmit && suffixViolationMsg != null)
    val showInputErrorBorder = validationError != null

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
        if (trimmedName.isEmpty() || immediateError != null) return
        if (suffixViolationMsg != null) {
            attemptedSubmit = true
            return
        }
        hideIme()
        onConfirm(trimmedName, selectedType)
    }

    AdaptiveBottomSheet(
        onDismiss = onCancel,
        onBeforeDismiss = ::hideIme,
    ) { requestDismiss ->
        SheetTitleHeader(title = "新建")

        if (!isProjectRootOnly) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val folderSelected = selectedType == FileEntryType.Folder
                val fileSelected = selectedType == FileEntryType.File
                val folderInteraction = remember { MutableInteractionSource() }
                val fileInteraction = remember { MutableInteractionSource() }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (folderSelected) LeafGreenDarkColors.SurfaceContainer else FileCardSurfaceIdle,
                        )
                        .border(
                            width = 1.dp,
                            color = if (folderSelected) LeafGreenDarkColors.PrimaryGreen else FileCardBorderIdle,
                            shape = CircleShape,
                        )
                        .clickable(folderInteraction, null) {
                            selectedType = FileEntryType.Folder
                            attemptedSubmit = false
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "目录",
                        style = TextStyle(
                            color = if (folderSelected) {
                                LeafGreenDarkColors.CommandHighlight
                            } else {
                                LeafGreenDarkColors.TextSecondary
                            },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (fileSelected) LeafGreenDarkColors.SurfaceContainer else FileCardSurfaceIdle,
                        )
                        .border(
                            width = 1.dp,
                            color = if (fileSelected) LeafGreenDarkColors.PrimaryGreen else FileCardBorderIdle,
                            shape = CircleShape,
                        )
                        .clickable(fileInteraction, null) {
                            selectedType = FileEntryType.File
                            attemptedSubmit = false
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "文件",
                        style = TextStyle(
                            color = if (fileSelected) {
                                LeafGreenDarkColors.CommandHighlight
                            } else {
                                LeafGreenDarkColors.TextSecondary
                            },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(UnifiedSheetTokens.InputHeight)
                .clip(UnifiedSheetTokens.InputShape)
                .background(LeafGreenDarkColors.InputBackground)
                .border(
                    width = 1.dp,
                    color = if (showInputErrorBorder) {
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
                    text = when (selectedType) {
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
            confirmLabel = "创建",
            confirmEnabled = canConfirm,
            onCancel = requestDismiss,
            onConfirm = { submit() },
        )
    }
}
