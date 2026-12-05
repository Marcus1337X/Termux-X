package com.termux.x.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.termux.x.ui.model.KeyCategory
import com.termux.x.ui.model.KeyboardLayoutMode
import com.termux.x.ui.model.VirtualKeyboardConfig
import com.termux.x.ui.theme.LeafGreenDarkColors

private val SheetScrimColor = Color(0x99000000)
private val SheetPreviewWellBg = Color(0xFF0C0E0C)
private val SheetTrackBg = Color(0xFF1B1F19)
private val SheetChipIdleBg = Color(0xFF1D221B)
private val SheetKeyBorderIdle = Color(0xFF3E473A)

/**
 * 半屏底部弹窗式「键盘设置」（复刻 IMG_20261205_182024.jpg 与 IMG_20261205_182110.jpg）：
 * - 上半部分采用半透明暗色背景遮盖终端画面，点击遮罩关闭；
 * - 更改布局逻辑：先点击「当前布局」中的某个现有按键槽位选中，再点击「可用按键」中的目标按键即可替换。
 */
@Composable
fun KeyboardSettingsDialog(
    currentConfig: VirtualKeyboardConfig,
    onDismiss: () -> Unit,
    onSave: (VirtualKeyboardConfig) -> Unit,
) {
    var draftLayoutMode by remember(currentConfig) { mutableStateOf(currentConfig.layoutMode) }
    var draftKeys by remember(currentConfig) { mutableStateOf(currentConfig.keys.toList()) }
    var selectedSlotIndex by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf(KeyCategory.Common) }

    val selectedKeyLabel = draftKeys.getOrElse(selectedSlotIndex) { "" }
    val sheetShape = remember { RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp) }
    val scrimInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SheetScrimColor)
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(sheetShape)
                    .background(LeafGreenDarkColors.TerminalBackground)
                    .border(
                        width = 1.dp,
                        color = LeafGreenDarkColors.SurfaceContainer,
                        shape = sheetShape,
                    )
                    // 拦截弹窗内部点击，防止穿透到遮罩关闭
                    .clickable(
                        interactionSource = sheetInteraction,
                        indication = null,
                        onClick = {},
                    )
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 14.dp),
            ) {
                // 顶部极简半屏把手指示条
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(LeafGreenDarkColors.SurfaceContainer),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 顶部标题栏：键盘设置 + 恢复默认
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "键盘设置",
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
                                draftKeys = VirtualKeyboardConfig.DEFAULT_KEYS
                                selectedSlotIndex = 0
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

                Spacer(modifier = Modifier.height(12.dp))

                // 单行布局 / 双行布局 分段切换胶囊
                LayoutModeSegmentedToggle(
                    selectedMode = draftLayoutMode,
                    onSelectMode = { draftLayoutMode = it },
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

                // 分隔线
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(LeafGreenDarkColors.SurfaceContainer),
                )

                Spacer(modifier = Modifier.height(10.dp))

                // 可用按键分类选择区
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

                // 可用按键 4 列网格（点击即替换当前选中槽位）
                AvailableKeysGrid(
                    keys = selectedCategory.keys,
                    highlightedKey = selectedKeyLabel,
                    onPickKey = { replacementKey ->
                        if (selectedSlotIndex in draftKeys.indices) {
                            draftKeys = draftKeys.toMutableList().apply {
                                this[selectedSlotIndex] = replacementKey
                            }
                        }
                    },
                )

                Spacer(modifier = Modifier.height(12.dp))

                // 底部保存布局主按钮
                val saveInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(LeafGreenDarkColors.SurfaceContainer)
                        .border(width = 1.dp, color = LeafGreenDarkColors.PrimaryGreen, shape = CircleShape)
                        .clickable(
                            interactionSource = saveInteraction,
                            indication = null,
                        ) {
                            onSave(
                                VirtualKeyboardConfig(
                                    layoutMode = draftLayoutMode,
                                    keys = draftKeys,
                                ),
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "保存布局",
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
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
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
    val spacing = if (layoutMode == KeyboardLayoutMode.SingleRow) 4.dp else 6.dp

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
                        layoutMode == KeyboardLayoutMode.SingleRow && label.length >= 5 -> 9.sp
                        layoutMode == KeyboardLayoutMode.SingleRow -> 11.sp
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
    keys: List<String>,
    highlightedKey: String,
    onPickKey: (String) -> Unit,
) {
    val rows = remember(keys) { keys.chunked(4) }
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 124.dp, max = 166.dp)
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
