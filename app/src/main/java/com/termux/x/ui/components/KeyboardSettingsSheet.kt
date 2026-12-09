package com.termux.x.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.x.ui.model.KeyCategory
import com.termux.x.ui.model.KeyboardLayoutMode
import com.termux.x.ui.model.TerminalColorPreset
import com.termux.x.ui.model.TerminalWidthStep
import com.termux.x.ui.model.TermuxGridDefaults
import com.termux.x.ui.model.VirtualKeyboardConfig
import com.termux.x.ui.model.findTextSizePxForTargetCols
import com.termux.x.ui.theme.LeafGreenDarkColors
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class TerminalSettingsTab(val label: String) {
    Terminal("终端"),
    Keyboard("键盘"),
}

private val SheetPreviewWellBg = LeafGreenDarkColors.KeyWell
private val SheetTrackBg = LeafGreenDarkColors.InputBackground
private val SheetChipIdleBg = LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.55f)
private val SheetKeyBorderIdle = LeafGreenDarkColors.SurfaceBorder

/**
 * 主窗口内覆盖式半屏底部弹窗「终端设置」：
 * - 顶部一排横向切换按钮用于在不同终端功能设置间切换（「终端」在前，「键盘」在后，便于后续扩展）；
 * - 「终端」页：实时调整终端列宽（cols / tput cols），上方遮罩调轻以便直接观察终端排版变化并持久化保存；
 * - 「键盘」页：配置虚拟键盘模式（始终隐藏/单行四键/单行八键/双行八键）与各槽位按键。
 */
@Composable
fun TerminalSettingsOverlay(
    currentConfig: VirtualKeyboardConfig,
    liveCols: Int,
    liveRows: Int,
    currentTextSizePx: Int,
    isUsingDefaultWidth: Boolean,
    widthSteps: List<TerminalWidthStep>,
    colorPreset: TerminalColorPreset,
    onSelectColorPreset: (TerminalColorPreset) -> Unit,
    onPreviewTextSizePx: (Int) -> Unit,
    onCommitTextSizePx: (Int?) -> Unit,
    onDismiss: () -> Unit,
    onSaveKeyboard: (VirtualKeyboardConfig) -> Unit,
    onCheckUpdates: (() -> Unit)? = null,
    initialTab: TerminalSettingsTab = TerminalSettingsTab.Terminal,
    modifier: Modifier = Modifier,
) {
    var activeTab by remember { mutableStateOf(initialTab) }
    var draftLayoutMode by remember(currentConfig) { mutableStateOf(currentConfig.layoutMode) }
    var draftKeys by remember(currentConfig) { mutableStateOf(currentConfig.keys.toList()) }
    var selectedSlotIndex by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf(KeyCategory.Common) }

    val hasKeyboardChanges = draftLayoutMode != currentConfig.layoutMode || draftKeys != currentConfig.keys
    val selectedKeyLabel = draftKeys.getOrElse(selectedSlotIndex) { "" }
    val sheetShape = remember { RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp) }
    val scrimInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }

    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val unifiedSheetHeight = rememberUnifiedSheetHeight()
    val dismissThresholdPx = with(density) { 88.dp.toPx() }
    var sheetHeightPx by remember {
        mutableIntStateOf(with(density) { unifiedSheetHeight.toPx().toInt() })
    }

    // 初始从底部滑入，支持跟手下拉收起与弹回
    val offsetY = remember { Animatable(with(density) { unifiedSheetHeight.toPx() }) }
    var isClosing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        offsetY.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 200),
        )
    }

    val latestIsUsingDefaultWidth by rememberUpdatedState(isUsingDefaultWidth)
    val latestTextSizePx by rememberUpdatedState(currentTextSizePx)
    val latestOnCommitTextSizePx by rememberUpdatedState(onCommitTextSizePx)

    fun animateDismiss(afterDismiss: () -> Unit = onDismiss) {
        if (isClosing) return
        isClosing = true
        if (!latestIsUsingDefaultWidth) {
            latestOnCommitTextSizePx(latestTextSizePx)
        }
        coroutineScope.launch {
            offsetY.animateTo(
                targetValue = sheetHeightPx.toFloat().coerceAtLeast(1f),
                animationSpec = tween(durationMillis = 170),
            )
            afterDismiss()
        }
    }

    fun settleDrag(velocityY: Float) {
        if (offsetY.value > dismissThresholdPx || velocityY > 750f) {
            animateDismiss()
        } else {
            coroutineScope.launch {
                offsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                )
            }
        }
    }

    BackHandler(enabled = !isClosing) {
        animateDismiss()
    }

    val nestedScrollConnection = remember(dismissThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // 如果面板已经下拉了一段距离，优先消费向上滑动把面板拖回原位
                if (available.y < 0f && offsetY.value > 0f) {
                    val newOffset = (offsetY.value + available.y).coerceAtLeast(0f)
                    val consumedY = newOffset - offsetY.value
                    coroutineScope.launch { offsetY.snapTo(newOffset) }
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                // 内部可用按键列表滑到顶后继续下拉，无缝接管为跟手下拉收起面板
                if (available.y > 0f && source == NestedScrollSource.UserInput) {
                    val newOffset = (offsetY.value + available.y).coerceAtLeast(0f)
                    coroutineScope.launch { offsetY.snapTo(newOffset) }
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
        val next = (offsetY.value + delta).coerceAtLeast(0f)
        coroutineScope.launch { offsetY.snapTo(next) }
    }

    val maxScrimAlpha = if (activeTab == TerminalSettingsTab.Terminal) 0.22f else 0.60f

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                val alpha = (1f - (offsetY.value / sheetHeightPx.toFloat().coerceAtLeast(1f)))
                    .coerceIn(0f, 1f) * maxScrimAlpha
                drawRect(Color.Black.copy(alpha = alpha))
            }
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                onClick = { animateDismiss() },
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(unifiedSheetHeight)
                .onSizeChanged { size ->
                    if (size.height > 0) sheetHeightPx = size.height
                }
                .graphicsLayer {
                    translationY = offsetY.value
                }
                .tactileSurface(
                    shape = sheetShape,
                    topColor = LeafGreenDarkColors.SheetTopHighlight,
                    bottomColor = LeafGreenDarkColors.ElevatedSurface,
                    elevation = 16.dp,
                )
                .nestedScroll(nestedScrollConnection)
                .draggable(
                    state = dragState,
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity -> settleDrag(velocity) },
                )
                .clickable(
                    interactionSource = sheetInteraction,
                    indication = null,
                    onClick = {},
                )
                // 准确避让底部系统小白条/三键导航，并加 16dp 留白保证「保存布局」轻松可触控
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp),
        ) {
            // 顶部下拉把手指示条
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

            Spacer(modifier = Modifier.height(8.dp))

            // 顶部标题栏：终端设置 + 恢复默认
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "终端设置",
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )

                val resetInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = resetInteraction,
                            indication = null,
                        ) {
                            when (activeTab) {
                                TerminalSettingsTab.Terminal -> {
                                    onCommitTextSizePx(null)
                                    onSelectColorPreset(TerminalColorPreset.DEFAULT)
                                }
                                TerminalSettingsTab.Keyboard -> {
                                    draftLayoutMode = KeyboardLayoutMode.SingleRow8
                                    draftKeys = VirtualKeyboardConfig.DEFAULT_KEYS
                                    selectedSlotIndex = 0
                                    selectedCategory = KeyCategory.Common
                                }
                            }
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    ResetArrowIcon(
                        color = LeafGreenDarkColors.TextSecondary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "恢复默认",
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 顶部功能分组切换按钮排（终端在前，键盘在后）
            TerminalSettingsTabBar(
                activeTab = activeTab,
                onSelectTab = { activeTab = it },
            )

            Spacer(modifier = Modifier.height(12.dp))

            when (activeTab) {
                TerminalSettingsTab.Terminal -> {
                    TerminalWidthSettingsContent(
                        liveCols = liveCols,
                        liveRows = liveRows,
                        currentTextSizePx = currentTextSizePx,
                        isUsingDefaultWidth = isUsingDefaultWidth,
                        widthSteps = widthSteps,
                        colorPreset = colorPreset,
                        onSelectColorPreset = onSelectColorPreset,
                        onPreviewTextSizePx = onPreviewTextSizePx,
                        onCommitTextSizePx = onCommitTextSizePx,
                        modifier = Modifier.weight(1f),
                    )
                }

                TerminalSettingsTab.Keyboard -> {
                    // 始终隐藏 / 单行四键 / 单行八键 / 双行八键 四档切换胶囊
                    LayoutModeSegmentedToggle(
                        selectedMode = draftLayoutMode,
                        onSelectMode = { mode ->
                            draftLayoutMode = mode
                            if (mode.visibleKeyCount > 0 && selectedSlotIndex >= mode.visibleKeyCount) {
                                selectedSlotIndex = 0
                            }
                        },
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // 当前布局预览与槽位点击选中区
                    Text(
                        text = "当前布局",
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    if (draftLayoutMode == KeyboardLayoutMode.Hidden) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SheetPreviewWellBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "已设为始终隐藏，终端界面不显示虚拟键盘",
                                style = TextStyle(
                                    color = LeafGreenDarkColors.TextSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    } else {
                        CurrentLayoutPreviewGrid(
                            layoutMode = draftLayoutMode,
                            keys = draftKeys,
                            selectedSlotIndex = selectedSlotIndex,
                            onSelectSlot = { index -> selectedSlotIndex = index },
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // 选中状态提示行：↳ ESC 已选中，请选择替换按键
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "↳  ",
                                style = TextStyle(
                                    color = LeafGreenDarkColors.CommandHighlight,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                            )
                            Text(
                                text = selectedKeyLabel,
                                style = TextStyle(
                                    color = LeafGreenDarkColors.CommandHighlight,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                            )
                            Text(
                                text = "  已选中，请选择替换按键",
                                style = TextStyle(
                                    color = LeafGreenDarkColors.TextSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(LeafGreenDarkColors.SurfaceContainer),
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "可用按键",
                            style = TextStyle(
                                color = LeafGreenDarkColors.TextPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        KeyCategoryTabs(
                            selectedCategory = selectedCategory,
                            onSelectCategory = { selectedCategory = it },
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // 可用按键 4 列网格（点击即替换当前选中槽位），自适应填满统一半屏剩余高度
                        AvailableKeysGrid(
                            category = selectedCategory,
                            highlightedKey = selectedKeyLabel,
                            onPickKey = { replacementKey ->
                                if (selectedSlotIndex in draftKeys.indices) {
                                    draftKeys = draftKeys.toMutableList().apply {
                                        this[selectedSlotIndex] = replacementKey
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (activeTab == TerminalSettingsTab.Terminal && onCheckUpdates != null) {
                androidx.compose.material3.TextButton(onClick = { animateDismiss(onCheckUpdates) }) {
                    Text("检查应用更新")
                }
            }

            // 底部主按钮：键盘页或有未保存键盘变更时保存布局，终端页直接完成
            val primaryLabel = when {
                activeTab == TerminalSettingsTab.Keyboard -> "保存布局"
                hasKeyboardChanges -> "保存并完成"
                else -> "完成"
            }
            val saveInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(CircleShape)
                    .background(LeafGreenDarkColors.SurfaceContainer)
                    .border(width = 1.dp, color = LeafGreenDarkColors.PrimaryGreen, shape = CircleShape)
                    .clickable(
                        interactionSource = saveInteraction,
                        indication = null,
                    ) {
                        if (activeTab == TerminalSettingsTab.Keyboard || hasKeyboardChanges) {
                            val updated = VirtualKeyboardConfig(
                                layoutMode = draftLayoutMode,
                                keys = draftKeys,
                            )
                            animateDismiss { onSaveKeyboard(updated) }
                        } else {
                            animateDismiss()
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = primaryLabel,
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
private fun TerminalSettingsTabBar(
    activeTab: TerminalSettingsTab,
    onSelectTab: (TerminalSettingsTab) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(CircleShape)
            .background(SheetTrackBg)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        for (tab in TerminalSettingsTab.entries) {
            val isSelected = tab == activeTab
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(
                        if (isSelected) LeafGreenDarkColors.SurfaceContainer else Color.Transparent,
                    )
                    .then(
                        if (isSelected) {
                            Modifier.border(1.dp, LeafGreenDarkColors.PrimaryGreen, CircleShape)
                        } else {
                            Modifier
                        },
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                    ) { onSelectTab(tab) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = tab.label,
                    style = TextStyle(
                        color = if (isSelected) {
                            LeafGreenDarkColors.CommandHighlight
                        } else {
                            LeafGreenDarkColors.TextSecondary
                        },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun TerminalWidthSettingsContent(
    liveCols: Int,
    liveRows: Int,
    currentTextSizePx: Int,
    isUsingDefaultWidth: Boolean,
    widthSteps: List<TerminalWidthStep>,
    colorPreset: TerminalColorPreset,
    onSelectColorPreset: (TerminalColorPreset) -> Unit,
    onPreviewTextSizePx: (Int) -> Unit,
    onCommitTextSizePx: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = remember { RoundedCornerShape(14.dp) }
    val stepButtonShape = remember { RoundedCornerShape(10.dp) }
    val presetShape = remember { RoundedCornerShape(9.dp) }

    val safeSteps = widthSteps
    val currentStepIndex = remember(safeSteps, currentTextSizePx) {
        if (safeSteps.isEmpty()) {
            0
        } else {
            safeSteps.indices.minByOrNull { abs(safeSteps[it].textSizePx - currentTextSizePx) } ?: 0
        }
    }
    val minCols = safeSteps.firstOrNull()?.cols ?: liveCols
    val maxCols = safeSteps.lastOrNull()?.cols ?: liveCols
    val canDecreaseCols = currentStepIndex > 0
    val canIncreaseCols = safeSteps.isNotEmpty() && currentStepIndex < safeSteps.lastIndex

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 实时终端尺寸卡片（真实读取 TerminalEmulator.mColumns × mRows）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(SheetPreviewWellBg)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = liveCols.toString(),
                        style = TextStyle(
                            color = LeafGreenDarkColors.CommandHighlight,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                    Text(
                        text = "列",
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                    Text(
                        text = "× $liveRows 行",
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.5.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        modifier = Modifier.padding(start = 6.dp, bottom = 3.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (isUsingDefaultWidth) {
                                LeafGreenDarkColors.AccentBlue.copy(alpha = 0.16f)
                            } else {
                                LeafGreenDarkColors.PrimaryGreen.copy(alpha = 0.16f)
                            },
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (isUsingDefaultWidth) "默认 · ${currentTextSizePx}px" else "自定义 · ${currentTextSizePx}px",
                        style = TextStyle(
                            color = if (isUsingDefaultWidth) {
                                LeafGreenDarkColors.AccentBlue
                            } else {
                                LeafGreenDarkColors.CommandHighlight
                            },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        maxLines = 1,
                    )
                }
            }

            Text(
                text = "实时同步 PTY 宽度（tput cols），拖动滑块可直接预览上方排版",
                style = TextStyle(
                    color = LeafGreenDarkColors.TextSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.5.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }

        // 终端列宽微调区（− 按钮 + 滑块 + + 按钮）
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "终端宽度 (cols)",
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
                Text(
                    text = "$minCols ~ $maxCols 列",
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val decInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(stepButtonShape)
                        .background(
                            if (canDecreaseCols) LeafGreenDarkColors.SurfaceContainer else SheetChipIdleBg,
                        )
                        .border(
                            width = 1.dp,
                            color = if (canDecreaseCols) SheetKeyBorderIdle else Color.Transparent,
                            shape = stepButtonShape,
                        )
                        .clickable(
                            enabled = canDecreaseCols,
                            interactionSource = decInteraction,
                            indication = null,
                        ) {
                            val nextPx = safeSteps[currentStepIndex - 1].textSizePx
                            onCommitTextSizePx(nextPx)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "−",
                        style = TextStyle(
                            color = if (canDecreaseCols) {
                                LeafGreenDarkColors.TextPrimary
                            } else {
                                LeafGreenDarkColors.TextMuted
                            },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }

                Slider(
                    value = currentStepIndex.toFloat(),
                    onValueChange = { raw ->
                        if (safeSteps.isNotEmpty()) {
                            val idx = raw.roundToInt().coerceIn(0, safeSteps.lastIndex)
                            val nextPx = safeSteps[idx].textSizePx
                            if (nextPx != currentTextSizePx) {
                                onPreviewTextSizePx(nextPx)
                            }
                        }
                    },
                    onValueChangeFinished = {
                        onCommitTextSizePx(currentTextSizePx)
                    },
                    valueRange = 0f..safeSteps.lastIndex.coerceAtLeast(1).toFloat(),
                    enabled = safeSteps.size > 1,
                    colors = SliderDefaults.colors(
                        thumbColor = LeafGreenDarkColors.CommandHighlight,
                        activeTrackColor = LeafGreenDarkColors.PrimaryGreen,
                        inactiveTrackColor = LeafGreenDarkColors.SurfaceContainer,
                        disabledThumbColor = LeafGreenDarkColors.TextMuted,
                        disabledActiveTrackColor = LeafGreenDarkColors.SurfaceContainer,
                        disabledInactiveTrackColor = LeafGreenDarkColors.SurfaceContainer,
                    ),
                    modifier = Modifier.weight(1f),
                )

                val incInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(stepButtonShape)
                        .background(
                            if (canIncreaseCols) LeafGreenDarkColors.SurfaceContainer else SheetChipIdleBg,
                        )
                        .border(
                            width = 1.dp,
                            color = if (canIncreaseCols) SheetKeyBorderIdle else Color.Transparent,
                            shape = stepButtonShape,
                        )
                        .clickable(
                            enabled = canIncreaseCols,
                            interactionSource = incInteraction,
                            indication = null,
                        ) {
                            val nextPx = safeSteps[currentStepIndex + 1].textSizePx
                            onCommitTextSizePx(nextPx)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "+",
                        style = TextStyle(
                            color = if (canIncreaseCols) {
                                LeafGreenDarkColors.TextPrimary
                            } else {
                                LeafGreenDarkColors.TextMuted
                            },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 46.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "更窄 · 字大",
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
                Text(
                    text = "更宽 · 列多",
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
        }

        // 快捷列宽预设（默认 / 60 / 80 / 100 / 120 / 140）
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "快捷列宽",
                style = TextStyle(
                    color = LeafGreenDarkColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                WidthPresetChip(
                    label = "默认",
                    isSelected = isUsingDefaultWidth,
                    shape = presetShape,
                    onClick = { onCommitTextSizePx(null) },
                    modifier = Modifier.weight(1f),
                )
                for (presetCols in TermuxGridDefaults.PRESET_COLS) {
                    val targetPx = remember(safeSteps, presetCols) {
                        findTextSizePxForTargetCols(safeSteps, presetCols)
                    }
                    val isSelected = !isUsingDefaultWidth && currentTextSizePx == targetPx
                    WidthPresetChip(
                        label = presetCols.toString(),
                        isSelected = isSelected,
                        shape = presetShape,
                        onClick = { onCommitTextSizePx(targetPx) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // 终端 ANSI 16 色配色方案切换（默认官方完整版 Tokyo Night，支持即时预览）
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "终端配色 (ANSI)",
                style = TextStyle(
                    color = LeafGreenDarkColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (preset in TerminalColorPreset.entries) {
                    val isSelected = preset == colorPreset
                    val interactionSource = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(presetShape)
                            .background(
                                if (isSelected) LeafGreenDarkColors.SurfaceContainer else SheetChipIdleBg,
                            )
                            .border(
                                width = if (isSelected) 1.2.dp else 1.dp,
                                color = if (isSelected) LeafGreenDarkColors.PrimaryGreen else SheetKeyBorderIdle,
                                shape = presetShape,
                            )
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                            ) { onSelectColorPreset(preset) }
                            .padding(horizontal = 8.dp, vertical = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            for (argb in preset.previewSwatches) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb)),
                                )
                            }
                        }
                        Text(
                            text = preset.label,
                            style = TextStyle(
                                color = if (isSelected) {
                                    LeafGreenDarkColors.CommandHighlight
                                } else {
                                    LeafGreenDarkColors.TextPrimary
                                },
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidthPresetChip(
    label: String,
    isSelected: Boolean,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(shape)
            .background(
                if (isSelected) LeafGreenDarkColors.SurfaceContainer else SheetChipIdleBg,
            )
            .border(
                width = if (isSelected) 1.2.dp else 1.dp,
                color = if (isSelected) LeafGreenDarkColors.PrimaryGreen else SheetKeyBorderIdle,
                shape = shape,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = if (isSelected) {
                    LeafGreenDarkColors.CommandHighlight
                } else {
                    LeafGreenDarkColors.TextPrimary
                },
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun LayoutModeSegmentedToggle(
    selectedMode: KeyboardLayoutMode,
    onSelectMode: (KeyboardLayoutMode) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(CircleShape)
            .background(SheetTrackBg)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (mode in KeyboardLayoutMode.entries) {
            val isSelected = mode == selectedMode
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(
                        if (isSelected) LeafGreenDarkColors.SurfaceContainer else Color.Transparent,
                    )
                    .then(
                        if (isSelected) {
                            Modifier.border(1.dp, LeafGreenDarkColors.PrimaryGreen, CircleShape)
                        } else {
                            Modifier
                        },
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                    ) { onSelectMode(mode) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = mode.label,
                    style = TextStyle(
                        color = if (isSelected) {
                            LeafGreenDarkColors.CommandHighlight
                        } else {
                            LeafGreenDarkColors.TextSecondary
                        },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun CurrentLayoutPreviewGrid(
    layoutMode: KeyboardLayoutMode,
    keys: List<String>,
    selectedSlotIndex: Int,
    onSelectSlot: (Int) -> Unit,
) {
    val containerShape = remember { RoundedCornerShape(12.dp) }
    val slotShape = remember { RoundedCornerShape(7.dp) }
    val columns = layoutMode.columns
    val rows = layoutMode.rows
    val spacing = if (layoutMode == KeyboardLayoutMode.SingleRow8) 4.dp else 6.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(containerShape)
            .background(SheetPreviewWellBg)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(spacing),
    ) {
        for (rowIndex in 0 until rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing),
            ) {
                for (colIndex in 0 until columns) {
                    val slotIndex = rowIndex * columns + colIndex
                    val label = keys.getOrElse(slotIndex) { "" }
                    val isSelected = slotIndex == selectedSlotIndex
                    val interactionSource = remember { MutableInteractionSource() }

                    val fontSize = when {
                        layoutMode == KeyboardLayoutMode.SingleRow8 && label.length >= 8 -> 7.5.sp
                        layoutMode == KeyboardLayoutMode.SingleRow8 && label.length >= 5 -> 9.sp
                        layoutMode == KeyboardLayoutMode.SingleRow8 -> 11.sp
                        else -> 13.sp
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(slotShape)
                            .background(
                                if (isSelected) {
                                    LeafGreenDarkColors.SurfaceContainer
                                } else {
                                    SheetChipIdleBg
                                },
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) {
                                    LeafGreenDarkColors.PrimaryGreen
                                } else {
                                    SheetKeyBorderIdle
                                },
                                shape = slotShape,
                            )
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                            ) { onSelectSlot(slotIndex) }
                            .padding(horizontal = 1.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = TextStyle(
                                color = if (isSelected) {
                                    LeafGreenDarkColors.CommandHighlight
                                } else {
                                    LeafGreenDarkColors.TextPrimary
                                },
                                fontFamily = FontFamily.Monospace,
                                fontSize = fontSize,
                                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyCategoryTabs(
    selectedCategory: KeyCategory,
    onSelectCategory: (KeyCategory) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (category in KeyCategory.entries) {
            val isSelected = category == selectedCategory
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) LeafGreenDarkColors.SurfaceContainer else SheetChipIdleBg,
                    )
                    .then(
                        if (isSelected) {
                            Modifier.border(1.dp, LeafGreenDarkColors.PrimaryGreen, CircleShape)
                        } else {
                            Modifier
                        },
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                    ) { onSelectCategory(category) }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = category.title,
                    style = TextStyle(
                        color = if (isSelected) {
                            LeafGreenDarkColors.CommandHighlight
                        } else {
                            LeafGreenDarkColors.TextSecondary
                        },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun AvailableKeysGrid(
    category: KeyCategory,
    highlightedKey: String,
    onPickKey: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = remember(category) { category.keys.chunked(4) }
    val scrollState = rememberScrollState()

    // 切换分类或恢复默认时重置网格滚动位置到顶部
    LaunchedEffect(category) {
        scrollState.scrollTo(0)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        for (rowKeys in rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                for (keyLabel in rowKeys) {
                    MechanicalKeyCap(
                        label = keyLabel,
                        isActive = keyLabel == highlightedKey,
                        onClick = { onPickKey(keyLabel) },
                        totalHeight = 38.dp,
                        capHeight = 35.dp,
                        pressOffset = 3.dp,
                        cornerRadius = 7.dp,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
                val emptySlots = 4 - rowKeys.size
                repeat(emptySlots) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * 顶部「恢复默认」逆时针复位箭头矢量图标。
 */
@Composable
private fun ResetArrowIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokeWidth = 1.4.dp.toPx()
        val inset = strokeWidth
        drawArc(
            color = color,
            startAngle = -150f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(size.width - inset * 2, size.height - inset * 2),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )
        val arrowPath = Path().apply {
            moveTo(size.width * 0.16f, size.height * 0.18f)
            lineTo(size.width * 0.16f, size.height * 0.44f)
            lineTo(size.width * 0.42f, size.height * 0.44f)
        }
        drawPath(
            path = arrowPath,
            color = color,
            style = Stroke(
                width = strokeWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}
