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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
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
import com.termux.x.ui.theme.LeafGreenDarkColors

// 基于现有 LeafGreenDarkColors 派生的低对比度卡片与分隔层级（不硬编码外部主题色）
private val FileCardSurfaceIdle = LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.40f)
private val FileCardBorderIdle = LeafGreenDarkColors.TextSecondary.copy(alpha = 0.22f)
private val FileActionDisabledBg = LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.22f)
private val FileActionDisabledColor = LeafGreenDarkColors.TextSecondary.copy(alpha = 0.34f)
private val FilePathBarBg = LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.55f)
private val FileSelectionUncheckedDot = LeafGreenDarkColors.TextSecondary.copy(alpha = 0.50f)
private val FileDeleteAccent = Color(0xFFE3A19B)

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
    val currentEntries = remember(homeTree, currentHomeSegments) {
        FileToolMockData.resolveNodes(homeTree, currentHomeSegments)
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

        // 底部控制区：选择模式显示控制行 + 双排 8 操作栏；正常模式上方显示导航/新建图标组、下方显示「文件」快捷工具栏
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "文件",
                style = TextStyle(
                    color = LeafGreenDarkColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Canvas(modifier = Modifier.size(7.dp)) {
                drawCircle(
                    color = LeafGreenDarkColors.TextSecondary,
                    radius = size.minDimension * 0.42f,
                    style = Stroke(width = 1.2.dp.toPx()),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = sectionTitle,
                style = TextStyle(
                    color = LeafGreenDarkColors.TextSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }

        val toggleInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(
                    interactionSource = toggleInteraction,
                    indication = null,
                    onClick = onToggleViewMode,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (viewMode == FileViewMode.List) {
                GridToggleIcon(
                    color = LeafGreenDarkColors.CommandHighlight,
                    modifier = Modifier.size(20.dp),
                )
            } else {
                ListToggleIcon(
                    color = LeafGreenDarkColors.CommandHighlight,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun FilePathBar(
    section: FileToolSection,
    displayPath: String,
    canNavigateUp: Boolean,
    onClick: () -> Unit,
) {
    val shape = remember { RoundedCornerShape(14.dp) }
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .height(40.dp)
            .clip(shape)
            .background(FilePathBarBg)
            .border(width = 1.dp, color = FileCardBorderIdle, shape = shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (section == FileToolSection.Directory) {
            HomeHouseIcon(
                color = LeafGreenDarkColors.CommandHighlight,
                modifier = Modifier.size(18.dp),
            )
        } else {
            ProjectFolderIcon(
                color = LeafGreenDarkColors.CommandHighlight,
                modifier = Modifier.size(18.dp),
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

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
                fontSize = 13.5.sp,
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileListContent(
    entries: List<FileNode>,
    isSelectionMode: Boolean,
    selectedIds: Set<String>,
    onItemClick: (FileNode) -> Unit,
    onItemLongClick: (FileNode) -> Unit,
) {
    val cardShape = remember { RoundedCornerShape(14.dp) }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(
            items = entries,
            key = { it.id },
        ) { node ->
            val isSelected = node.id in selectedIds
            val interactionSource = remember { MutableInteractionSource() }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(cardShape)
                    .background(
                        if (isSelected) LeafGreenDarkColors.SurfaceContainer else FileCardSurfaceIdle,
                    )
                    .border(
                        width = if (isSelected) 1.4.dp else 1.dp,
                        color = if (isSelected) LeafGreenDarkColors.PrimaryGreen else FileCardBorderIdle,
                        shape = cardShape,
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
                FileNodeGlyph(
                    type = node.type,
                    modifier = Modifier.size(23.dp),
                )

                Spacer(modifier = Modifier.width(14.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = node.name,
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Normal,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = node.subtitle,
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        maxLines = 1,
                    )
                }

                if (isSelectionMode) {
                    Spacer(modifier = Modifier.width(10.dp))
                    SelectionCircleIndicator(
                        isSelected = isSelected,
                        selectedFill = LeafGreenDarkColors.CommandHighlight,
                        selectedCheckColor = LeafGreenDarkColors.TerminalBackground,
                        unselectedFill = FileSelectionUncheckedDot,
                        modifier = Modifier.size(20.dp),
                    )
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
    val rows = remember(entries) { entries.chunked(4) }
    val cellShape = remember { RoundedCornerShape(14.dp) }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(
            items = rows,
            key = { row -> row.joinToString("_") { it.id } },
        ) { rowNodes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (node in rowNodes) {
                    val isSelected = node.id in selectedIds
                    val interactionSource = remember { MutableInteractionSource() }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(102.dp)
                            .clip(cellShape)
                            .background(
                                if (isSelected) {
                                    LeafGreenDarkColors.SurfaceContainer
                                } else {
                                    FileCardSurfaceIdle
                                },
                            )
                            .border(
                                width = if (isSelected) 1.4.dp else 1.dp,
                                color = if (isSelected) {
                                    LeafGreenDarkColors.PrimaryGreen
                                } else {
                                    FileCardBorderIdle
                                },
                                shape = cellShape,
                            )
                            .combinedClickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = { onItemClick(node) },
                                onLongClick = { onItemLongClick(node) },
                            )
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                    ) {
                        if (isSelectionMode) {
                            SelectionCircleIndicator(
                                isSelected = isSelected,
                                selectedFill = LeafGreenDarkColors.CommandHighlight,
                                selectedCheckColor = LeafGreenDarkColors.TerminalBackground,
                                unselectedFill = FileSelectionUncheckedDot,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(16.dp),
                            )
                        }

                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FileNodeGlyph(
                                type = node.type,
                                modifier = Modifier.size(26.dp),
                            )
                            Text(
                                text = node.name,
                                style = TextStyle(
                                    color = LeafGreenDarkColors.TextPrimary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                val placeholders = 4 - rowNodes.size
                repeat(placeholders) {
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
            color = LeafGreenDarkColors.CommandHighlight,
            modifier = modifier,
        )
        FileEntryType.ProjectFolder -> ProjectFolderIcon(
            color = LeafGreenDarkColors.CommandHighlight,
            modifier = modifier,
        )
        FileEntryType.File -> FileDocumentIcon(
            color = LeafGreenDarkColors.TextSecondary,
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
    onReturnRootClick: () -> Unit,
    onReturnUpClick: () -> Unit,
    onCreateClick: () -> Unit,
) {
    val shortcutShape = remember { RoundedCornerShape(14.dp) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 上层：悬浮于「文件」工具栏之上的快捷图标操作行（从左至右：返回根目录、返回上一级、新建）
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (inSubDirectory) {
                FloatingIconActionButton(
                    onClick = onReturnRootClick,
                ) {
                    HomeHouseIcon(
                        color = LeafGreenDarkColors.CommandHighlight,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                FloatingIconActionButton(
                    onClick = onReturnUpClick,
                ) {
                    ReturnUpLevelIcon(
                        color = LeafGreenDarkColors.CommandHighlight,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            FloatingIconActionButton(
                onClick = onCreateClick,
            ) {
                PlusActionIcon(
                    color = LeafGreenDarkColors.CommandHighlight,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // 下层：独立工具快捷栏（左侧「文件」快捷入口，预留右侧空间供后续扩展工具）
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .width(56.dp)
                    .height(52.dp)
                    .clip(shortcutShape)
                    .background(LeafGreenDarkColors.SurfaceContainer)
                    .border(
                        width = 1.dp,
                        color = LeafGreenDarkColors.PrimaryGreen,
                        shape = shortcutShape,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                FileFolderIcon(
                    color = LeafGreenDarkColors.CommandHighlight,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "文件",
                    style = TextStyle(
                        color = LeafGreenDarkColors.CommandHighlight,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
        }
    }
}

@Composable
private fun FloatingIconActionButton(
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(LeafGreenDarkColors.SurfaceContainer)
            .border(
                width = 1.dp,
                color = LeafGreenDarkColors.PrimaryGreen,
                shape = CircleShape,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        icon()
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
        else -> LeafGreenDarkColors.CommandHighlight
    }
    val labelColor = when {
        !enabled -> FileActionDisabledColor
        isDanger -> FileDeleteAccent
        else -> LeafGreenDarkColors.TextSecondary
    }
    val bgColor = if (enabled) FileCardSurfaceIdle else FileActionDisabledBg
    val borderColor = if (enabled) FileCardBorderIdle else FileCardBorderIdle.copy(alpha = 0.55f)

    Column(
        modifier = modifier
            .height(54.dp)
            .clip(cardShape)
            .background(bgColor)
            .border(width = 1.dp, color = borderColor, shape = cardShape)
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
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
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

    fun hideImeAndRun(action: () -> Unit) {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        action()
    }

    fun submit() {
        if (isNameValid) {
            hideImeAndRun { onConfirm(trimmedName, selectedType) }
        }
    }

    BackHandler(enabled = true) {
        hideImeAndRun(onCancel)
    }

    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }
    val cardShape = remember { RoundedCornerShape(20.dp) }
    val inputShape = remember { RoundedCornerShape(12.dp) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                onClick = { hideImeAndRun(onCancel) },
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 18.dp)
                .clip(cardShape)
                .background(LeafGreenDarkColors.TerminalBackground)
                .border(1.dp, LeafGreenDarkColors.SurfaceContainer, cardShape)
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = {},
                )
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Text(
                text = if (isProjectRootOnly) "新建项目目录" else "新建",
                style = TextStyle(
                    color = LeafGreenDarkColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )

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
                    .height(48.dp)
                    .clip(inputShape)
                    .background(LeafGreenDarkColors.InputBackground)
                    .border(
                        width = 1.dp,
                        color = if (showInputErrorBorder) {
                            FileDeleteAccent.copy(alpha = 0.85f)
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
                        text = when (selectedType) {
                            FileEntryType.ProjectFolder -> "输入项目名称"
                            FileEntryType.Folder -> "输入文件夹名称"
                            FileEntryType.File -> "输入文件名称及后缀"
                        },
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.5.sp,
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
                        color = FileDeleteAccent,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            } else if (isFileMode) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "新建文件必须带有后缀",
                    style = TextStyle(
                        color = if (showMissingExtensionWarning) {
                            FileDeleteAccent
                        } else {
                            LeafGreenDarkColors.TextSecondary
                        },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val cancelInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(CircleShape)
                        .clickable(cancelInteraction, null) { hideImeAndRun(onCancel) }
                        .padding(horizontal = 16.dp),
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

                Spacer(modifier = Modifier.width(8.dp))

                val confirmInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (isNameValid) LeafGreenDarkColors.SurfaceContainer else FileCardSurfaceIdle,
                        )
                        .border(
                            width = 1.dp,
                            color = if (isNameValid) LeafGreenDarkColors.PrimaryGreen else FileCardBorderIdle,
                            shape = CircleShape,
                        )
                        .clickable(confirmInteraction, null, enabled = isNameValid) { submit() }
                        .padding(horizontal = 22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "创建",
                        style = TextStyle(
                            color = if (isNameValid) {
                                LeafGreenDarkColors.CommandHighlight
                            } else {
                                LeafGreenDarkColors.TextSecondary
                            },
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
