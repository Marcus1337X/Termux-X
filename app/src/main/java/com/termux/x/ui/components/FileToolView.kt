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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.x.ui.model.FileActionAvailability
import com.termux.x.ui.model.FileEntryType
import com.termux.x.ui.model.FileNode
import com.termux.x.ui.model.FileOperation
import com.termux.x.ui.model.FileToolMockData
import com.termux.x.ui.model.FileToolSection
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
    selectedIds: Set<String>,
    onDirectoryPathChange: (List<String>) -> Unit,
    onProjectPathChange: (List<String>) -> Unit,
    onSelectedIdsChange: (Set<String>) -> Unit,
    onSelectSubTool: (ToolsSubTool) -> Unit,
    onOpenFile: (parentHomeSegments: List<String>, node: FileNode) -> Unit,
    onRequestCreateEntry: (isProjectRootOnly: Boolean) -> Unit,
    onFileOperation: (operation: FileOperation, parentHomeSegments: List<String>, selectedNodes: List<FileNode>) -> Unit,
    statusBarTopPadding: Dp,
    modifier: Modifier = Modifier,
) {
    var viewMode by remember { mutableStateOf(FileViewMode.List) }
    val haptic = LocalHapticFeedback.current

    val currentSectionSegments = when (section) {
        FileToolSection.Directory -> directoryPath
        FileToolSection.Project -> projectPath
    }
    val currentHomeSegments = remember(section, currentSectionSegments) {
        FileToolMockData.toHomeSegments(section, currentSectionSegments)
    }
    val currentEntries = remember(homeTree, currentHomeSegments, section) {
        FileToolMockData.resolveNodes(
            homeRoot = homeTree,
            homeSegments = currentHomeSegments,
            excludeProjectStorageAtRoot = (section == FileToolSection.Directory),
        )
    }

    // 过滤已失效 ID，保证所选节点始终与当前目录视图一致
    val selectedNodes = remember(currentEntries, selectedIds) {
        if (selectedIds.isEmpty()) emptyList() else currentEntries.filter { it.id in selectedIds }
    }
    val isSelectionMode = selectedNodes.isNotEmpty()
    val isProjectRoot = FileToolMockData.isProjectStorageRoot(currentHomeSegments)
    val availability = remember(selectedNodes, currentHomeSegments) {
        FileToolMockData.computeActionAvailability(selectedNodes, currentHomeSegments)
    }

    val displayPath = remember(section, currentSectionSegments) {
        if (currentSectionSegments.isEmpty()) {
            section.rootDisplayPath
        } else {
            section.rootDisplayPath + "/" + currentSectionSegments.joinToString("/")
        }
    }

    fun navigateToRoot() {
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

    // 返回键逻辑：优先退出选择模式 -> 未选择时返回上一级目录
    BackHandler(enabled = isSelectionMode || currentSectionSegments.isNotEmpty()) {
        when {
            isSelectionMode -> onSelectedIdsChange(emptySet())
            currentSectionSegments.isNotEmpty() -> navigateUp()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LeafGreenDarkColors.TerminalBackground)
            .padding(top = statusBarTopPadding + 8.dp),
    ) {
        // 顶部标题栏：文件 ○ 目录 / 文件 ○ 项目 + 右上角列表/网格切换
        FileToolTopHeader(
            sectionTitle = section.title,
            viewMode = viewMode,
            onToggleViewMode = {
                viewMode = if (viewMode == FileViewMode.List) {
                    FileViewMode.Grid
                } else {
                    FileViewMode.List
                }
            },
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

        Spacer(modifier = Modifier.height(12.dp))

        // 中部文件浏览区（点击列表/网格空白处立即退出选择模式）
        val blankAreaInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(
                    interactionSource = blankAreaInteraction,
                    indication = null,
                    enabled = isSelectionMode,
                    onClick = { onSelectedIdsChange(emptySet()) },
                ),
        ) {
            if (currentEntries.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "空目录",
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
            } else if (viewMode == FileViewMode.List) {
                FileListContent(
                    entries = currentEntries,
                    isSelectionMode = isSelectionMode,
                    selectedIds = selectedIds,
                    onItemClick = { node ->
                        if (isSelectionMode) {
                            toggleSelectItem(node.id)
                        } else if (node.isDirectory) {
                            enterDirectory(node.name)
                        } else {
                            onOpenFile(currentHomeSegments, node)
                        }
                    },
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
                    entries = currentEntries,
                    isSelectionMode = isSelectionMode,
                    selectedIds = selectedIds,
                    onItemClick = { node ->
                        if (isSelectionMode) {
                            toggleSelectItem(node.id)
                        } else if (node.isDirectory) {
                            enterDirectory(node.name)
                        } else {
                            onOpenFile(currentHomeSegments, node)
                        }
                    },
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

        // 底部控制区：选择模式显示控制行 + 双排 8 操作栏；正常模式上方显示导航/新建图标组、下方显示「文件 / 便签」快捷工具栏
        if (isSelectionMode) {
            FileSelectionBottomPanel(
                selectedCount = selectedNodes.size,
                availability = availability,
                onSelectAll = {
                    onSelectedIdsChange(currentEntries.map { it.id }.toSet())
                },
                onCancel = {
                    onSelectedIdsChange(emptySet())
                },
                onOperationClick = { op ->
                    onFileOperation(op, currentHomeSegments, selectedNodes)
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
    onToggleViewMode: () -> Unit,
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
            .padding(horizontal = 16.dp),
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
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = node.name,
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
                            Text(
                                text = if (node.isDirectory) {
                                    "${node.subtitle} · ${node.children.size} 项"
                                } else {
                                    "${node.subtitle} · ${node.modifiedTime}"
                                },
                                style = TextStyle(
                                    color = LeafGreenDarkColors.TextMuted,
                                    fontFamily = LeafGreenDarkColors.UiFontFamily,
                                    fontSize = 12.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileGridContent(
    entries: List<FileNode>,
    isSelectionMode: Boolean,
    selectedIds: Set<String>,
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
                    val isSelected = node.id in selectedIds
                    val interactionSource = remember { MutableInteractionSource() }
                    val badgeTint = when (node.type) {
                        FileEntryType.Folder -> LeafGreenDarkColors.AccentAmber
                        FileEntryType.ProjectFolder -> LeafGreenDarkColors.AccentPurple
                        FileEntryType.File -> LeafGreenDarkColors.AccentCyan
                    }
                    val metaText = if (node.isDirectory) {
                        "${node.children.size} 项"
                    } else {
                        node.subtitle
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

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = node.name,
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
                            Text(
                                text = metaText,
                                style = TextStyle(
                                    color = LeafGreenDarkColors.TextMuted,
                                    fontFamily = LeafGreenDarkColors.UiFontFamily,
                                    fontSize = 11.5.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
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

        // 第一排：压缩 / 路径 / 属性 / 终端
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
                label = "路径",
                enabled = availability.path,
                onClick = { onOperationClick(FileOperation.Path) },
                modifier = Modifier.weight(1f),
            ) { iconColor ->
                OpPathLinkIcon(iconColor, Modifier.size(19.dp))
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

    val trimmedName = nameText.trim()
    val isFileMode = selectedType == FileEntryType.File
    val isDuplicate = trimmedName.isNotEmpty() && trimmedName in existingNames
    val isNameFormatValid = if (isFileMode) {
        hasValidFileExtension(trimmedName)
    } else {
        isValidFolderName(trimmedName)
    }
    val isNameValid = isNameFormatValid && !isDuplicate
    val showMissingExtensionWarning = isFileMode && trimmedName.isNotEmpty() && !isNameFormatValid
    val showInputErrorBorder = showMissingExtensionWarning || isDuplicate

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
        if (isNameValid) {
            hideIme()
            onConfirm(trimmedName, selectedType)
        }
    }

    AdaptiveBottomSheet(
        onDismiss = onCancel,
        onBeforeDismiss = ::hideIme,
    ) { requestDismiss ->
        SheetTitleHeader(title = if (isProjectRootOnly) "新建项目目录" else "新建")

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
                        .clickable(folderInteraction, null) { selectedType = FileEntryType.Folder },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "文件夹",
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
                        .clickable(fileInteraction, null) { selectedType = FileEntryType.File },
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
                        FileEntryType.Folder -> "输入文件夹名称"
                        FileEntryType.File -> "输入文件名称及后缀"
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
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
        }

        if (isDuplicate) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "名称已存在",
                style = TextStyle(
                    color = UnifiedSheetTokens.DangerAccent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.5.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        } else if (isFileMode) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "新建文件必须带有后缀",
                style = TextStyle(
                    color = if (showMissingExtensionWarning) {
                        UnifiedSheetTokens.DangerAccent
                    } else {
                        LeafGreenDarkColors.TextSecondary
                    },
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.5.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        SheetDualActionButtons(
            confirmLabel = "创建",
            confirmEnabled = isNameValid,
            onCancel = requestDismiss,
            onConfirm = { submit() },
        )
    }
}
