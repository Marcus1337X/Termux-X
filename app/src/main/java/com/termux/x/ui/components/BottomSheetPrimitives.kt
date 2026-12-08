package com.termux.x.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.x.ui.theme.LeafGreenDarkColors
import kotlinx.coroutines.launch

/**
 * 全局底部弹窗统一视觉常量：
 * 固定半屏面板与自适应底部面板共用同一套背景、描边、圆角与按钮规范。
 */
object UnifiedSheetTokens {
    val SheetShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    val FloatingSheetShape = RoundedCornerShape(22.dp)
    val InputShape = RoundedCornerShape(12.dp)
    val CardShape = RoundedCornerShape(14.dp)

    val Background = LeafGreenDarkColors.ElevatedSurface
    val Border = LeafGreenDarkColors.SurfaceBorder
    val SubtleBorder = LeafGreenDarkColors.SurfaceBorder.copy(alpha = 0.72f)
    val InnerCardBg = LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.52f)
    val DisabledBg = LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.55f)
    val DisabledText = LeafGreenDarkColors.TextMuted
    val DangerFill = LeafGreenDarkColors.DangerFill
    val DangerAccent = LeafGreenDarkColors.DangerAccent
    val DangerBorder = LeafGreenDarkColors.DangerBorder

    val ActionButtonHeight = 44.dp
    val InputHeight = 48.dp
    val HorizontalPadding = 18.dp
}

@Composable
fun UnifiedSheetDragHandle(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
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
}

/**
 * 统一自适应底部弹窗容器（轻量确认 / 展示 / 单行输入场景共用）：
 * - 底部贴边、顶部 22dp 圆角、居中拖动手柄；
 * - 自动避让系统导航栏与输入法，单手触达顺手；
 * - 支持滑入动画、跟手下拉关闭、点击遮罩关闭与返回键关闭。
 */
@Composable
fun AdaptiveBottomSheet(
    onDismiss: () -> Unit,
    dismissEnabled: Boolean = true,
    handleBack: Boolean = true,
    onBeforeDismiss: (() -> Unit)? = null,
    content: @Composable ColumnScope.(requestDismiss: () -> Unit) -> Unit,
) {
    val density = LocalDensity.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val coroutineScope = rememberCoroutineScope()
    val dismissThresholdPx = with(density) { 72.dp.toPx() }
    val restingBottomLiftDp = remember(screenHeightDp) {
        (screenHeightDp * 0.13f).coerceIn(88f, 118f).dp
    }
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val navBottomPx = WindowInsets.navigationBars.getBottom(density)
    val effectiveBottomPaddingPx = maxOf(
        imeBottomPx + with(density) { 14.dp.roundToPx() },
        navBottomPx + with(density) { restingBottomLiftDp.roundToPx() },
    )
    val effectiveBottomPaddingDp = with(density) { effectiveBottomPaddingPx.toDp() }
    val initialHiddenOffsetPx = with(density) { 360.dp.toPx() }
    var sheetHeightPx by remember { mutableIntStateOf(initialHiddenOffsetPx.toInt()) }
    val offsetY = remember { Animatable(initialHiddenOffsetPx) }
    var isClosing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        offsetY.animateTo(0f, tween(durationMillis = 190))
    }

    fun requestDismiss() {
        if (isClosing || !dismissEnabled) return
        isClosing = true
        onBeforeDismiss?.invoke()
        coroutineScope.launch {
            val extraDismissOffsetPx = effectiveBottomPaddingPx + with(density) { 28.dp.toPx() }
            offsetY.animateTo(
                targetValue = sheetHeightPx.toFloat().coerceAtLeast(1f) + extraDismissOffsetPx,
                animationSpec = tween(durationMillis = 160),
            )
            onDismiss()
        }
    }

    fun settleDrag(velocityY: Float) {
        if (!dismissEnabled) return
        if (offsetY.value > dismissThresholdPx || velocityY > 750f) {
            requestDismiss()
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

    if (handleBack) {
        BackHandler(enabled = !isClosing) {
            if (dismissEnabled) requestDismiss()
        }
    }

    val dragState = rememberDraggableState { delta ->
        if (dismissEnabled) {
            coroutineScope.launch {
                offsetY.snapTo((offsetY.value + delta).coerceAtLeast(0f))
            }
        }
    }

    val nestedScroll = remember(dismissThresholdPx, dismissEnabled) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (dismissEnabled && available.y < 0f && offsetY.value > 0f) {
                    val next = (offsetY.value + available.y).coerceAtLeast(0f)
                    val consumed = next - offsetY.value
                    coroutineScope.launch { offsetY.snapTo(next) }
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (dismissEnabled && available.y > 0f && source == NestedScrollSource.UserInput) {
                    val next = (offsetY.value + available.y).coerceAtLeast(0f)
                    coroutineScope.launch { offsetY.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (dismissEnabled && offsetY.value > 0f) {
                    settleDrag(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val scrimInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val alpha = (1f - (offsetY.value / (sheetHeightPx.toFloat() + effectiveBottomPaddingPx).coerceAtLeast(1f)))
                    .coerceIn(0f, 1f) * 0.60f
                drawRect(Color.Black.copy(alpha = alpha))
            }
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                enabled = dismissEnabled,
                onClick = { requestDismiss() },
            )
            .padding(start = 10.dp, end = 10.dp, bottom = effectiveBottomPaddingDp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { if (it.height > 0) sheetHeightPx = it.height }
                .graphicsLayer { translationY = offsetY.value }
                .tactileSurface(
                    shape = UnifiedSheetTokens.FloatingSheetShape,
                    topColor = LeafGreenDarkColors.SheetTopHighlight,
                    bottomColor = UnifiedSheetTokens.Background,
                    elevation = 14.dp,
                )
                .nestedScroll(nestedScroll)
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
                .padding(
                    start = UnifiedSheetTokens.HorizontalPadding,
                    end = UnifiedSheetTokens.HorizontalPadding,
                    top = 10.dp,
                    bottom = 16.dp,
                ),
        ) {
            UnifiedSheetDragHandle()
            Spacer(modifier = Modifier.height(8.dp))
            content { requestDismiss() }
        }
    }
}

@Composable
fun SheetTitleHeader(
    title: String,
    trailingText: String? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = TextStyle(
                color = LeafGreenDarkColors.TextPrimary,
                fontFamily = LeafGreenDarkColors.UiFontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
        if (trailingText != null) {
            Text(
                text = trailingText,
                style = TextStyle(
                    color = LeafGreenDarkColors.TextMuted,
                    fontFamily = LeafGreenDarkColors.UiFontFamily,
                    fontSize = 12.5.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }
    }
}

/**
 * 统一全宽立体单按钮栏（如「关闭」「取消」）。
 */
@Composable
fun SheetSingleActionButton(
    label: String,
    onClick: () -> Unit,
    isPrimary: Boolean = true,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val topColor = when {
        !enabled -> UnifiedSheetTokens.DisabledBg
        isPrimary -> LeafGreenDarkColors.PrimaryButtonTop
        else -> LeafGreenDarkColors.SurfaceTopHighlight
    }
    val bottomColor = when {
        !enabled -> UnifiedSheetTokens.DisabledBg
        isPrimary -> LeafGreenDarkColors.PrimaryButtonBottom
        else -> LeafGreenDarkColors.SurfaceContainer
    }
    val textColor = when {
        !enabled -> UnifiedSheetTokens.DisabledText
        isPrimary -> LeafGreenDarkColors.PrimaryButtonText
        else -> LeafGreenDarkColors.TextPrimary
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(UnifiedSheetTokens.ActionButtonHeight)
            .tactileSurface(
                shape = CircleShape,
                topColor = topColor,
                bottomColor = bottomColor,
                rimTopColor = if (isPrimary && enabled) LeafGreenDarkColors.AccentBlue.copy(alpha = 0.78f) else LeafGreenDarkColors.SpecularTopRim,
                rimBottomColor = if (isPrimary && enabled) LeafGreenDarkColors.AccentBlue.copy(alpha = 0.56f) else LeafGreenDarkColors.SurfaceBorder,
                elevation = if (enabled) 4.dp else 0.dp,
            )
            .clickable(interaction, null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = textColor,
                fontFamily = LeafGreenDarkColors.UiFontFamily,
                fontSize = 14.5.sp,
                fontWeight = if (isPrimary) FontWeight.SemiBold else FontWeight.Medium,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
    }
}

/**
 * 统一全宽立体双按钮栏：左「取消」(38%) + 右「主操作」(62%)，等高 44dp 立体胶囊。
 */
@Composable
fun SheetDualActionButtons(
    confirmLabel: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    cancelLabel: String = "取消",
    cancelEnabled: Boolean = true,
    confirmEnabled: Boolean = true,
    isDanger: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val cancelInteraction = remember { MutableInteractionSource() }
    val confirmInteraction = remember { MutableInteractionSource() }

    val confirmTop = when {
        !confirmEnabled -> UnifiedSheetTokens.DisabledBg
        isDanger -> UnifiedSheetTokens.DangerAccent.copy(alpha = 0.14f).compositeOver(LeafGreenDarkColors.DangerButtonTop)
        else -> LeafGreenDarkColors.PrimaryButtonTop
    }
    val confirmBottom = when {
        !confirmEnabled -> UnifiedSheetTokens.DisabledBg
        isDanger -> UnifiedSheetTokens.DangerAccent.copy(alpha = 0.08f).compositeOver(UnifiedSheetTokens.DangerFill)
        else -> LeafGreenDarkColors.PrimaryButtonBottom
    }
    val confirmRimTop = when {
        !confirmEnabled -> LeafGreenDarkColors.SurfaceBorder.copy(alpha = 0.50f)
        isDanger -> UnifiedSheetTokens.DangerAccent.copy(alpha = 0.78f)
        else -> LeafGreenDarkColors.AccentBlue.copy(alpha = 0.78f)
    }
    val confirmRimBottom = when {
        !confirmEnabled -> LeafGreenDarkColors.SurfaceBorder.copy(alpha = 0.40f)
        isDanger -> UnifiedSheetTokens.DangerAccent.copy(alpha = 0.56f)
        else -> LeafGreenDarkColors.AccentBlue.copy(alpha = 0.56f)
    }
    val confirmText = when {
        !confirmEnabled -> UnifiedSheetTokens.DisabledText
        isDanger -> UnifiedSheetTokens.DangerAccent
        else -> LeafGreenDarkColors.PrimaryButtonText
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(0.38f)
                .height(UnifiedSheetTokens.ActionButtonHeight)
                .tactileSurface(
                    shape = CircleShape,
                    topColor = LeafGreenDarkColors.SurfaceTopHighlight,
                    bottomColor = LeafGreenDarkColors.SurfaceContainer,
                    elevation = if (cancelEnabled) 3.dp else 0.dp,
                )
                .clickable(cancelInteraction, null, enabled = cancelEnabled, onClick = onCancel),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = cancelLabel,
                style = TextStyle(
                    color = if (cancelEnabled) LeafGreenDarkColors.TextSecondary else UnifiedSheetTokens.DisabledText,
                    fontFamily = LeafGreenDarkColors.UiFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }

        Box(
            modifier = Modifier
                .weight(0.62f)
                .height(UnifiedSheetTokens.ActionButtonHeight)
                .tactileSurface(
                    shape = CircleShape,
                    topColor = confirmTop,
                    bottomColor = confirmBottom,
                    rimTopColor = confirmRimTop,
                    rimBottomColor = confirmRimBottom,
                    elevation = if (confirmEnabled) 5.dp else 0.dp,
                )
                .clickable(confirmInteraction, null, enabled = confirmEnabled, onClick = onConfirm),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = confirmLabel,
                style = TextStyle(
                    color = confirmText,
                    fontFamily = LeafGreenDarkColors.UiFontFamily,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }
    }
}
