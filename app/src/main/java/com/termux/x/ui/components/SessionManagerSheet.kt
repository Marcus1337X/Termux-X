package com.termux.x.ui.components

import android.view.WindowInsets as AndroidWindowInsets
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.x.ui.model.TerminalSessionState
import com.termux.x.ui.theme.LeafGreenDarkColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SessionIdleBorder = Color(0xFF3E473A)
private val SessionIdleBg = Color(0xFF191D18)
private val SessionIdleBadgeBg = Color(0xFF232721)
private val CloseActionBg = Color(0xFF3B2220)
private val CloseActionContent = Color(0xFFE3A19B)
private val RenameDialogBg = Color(0xFF1D221B)

/**
 * 统一半屏弹窗内容高度：保证「会话管理」与「键盘设置」两个半屏弹窗高度、圆角与层次完全一致。
 */
@Composable
fun rememberUnifiedSheetHeight(): Dp {
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    return remember(screenHeightDp) {
        (screenHeightDp * 0.58f).coerceIn(450f, 520f).dp
    }
}

/**
 * 会话管理半屏弹窗（复刻 ui/conversation/ 全部设计图，Leaf Green Dark 配色）：
 * - 在会话界面执行任何操作（切换、新建、命名、关闭）均不退回主界面；
 * - 仅可通过下拉手势手动关闭（不响应点击遮罩关闭）；
 * - 新建会话后自动选中新建会话并展示轻提示胶囊；
 * - 左滑单条会话胶囊露出右侧「命名」「关闭」双独立胶囊按钮。
 */
@Composable
fun SessionManagerOverlay(
    sessions: List<TerminalSessionState>,
    activeSessionId: Long,
    onSelectSession: (Long) -> Unit,
    onCreateSession: () -> Unit,
    onRenameSession: (Long, String) -> Unit,
    onCloseSession: (Long) -> Unit,
    onRequestShowImeWindowMode: () -> Unit,
    onLockImeHidden: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetShape = remember { RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp) }
    val unifiedSheetHeight = rememberUnifiedSheetHeight()
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val dismissThresholdPx = with(density) { 88.dp.toPx() }
    var sheetHeightPx by remember {
        mutableIntStateOf(with(density) { unifiedSheetHeight.toPx().toInt() })
    }

    val offsetY = remember { Animatable(with(density) { unifiedSheetHeight.toPx() }) }
    var isClosing by remember { mutableStateOf(false) }

    var expandedSessionId by remember { mutableStateOf<Long?>(null) }
    var renamingSession by remember { mutableStateOf<TerminalSessionState?>(null) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    var toastIsWarning by remember { mutableStateOf(false) }
    var toastVersion by remember { mutableIntStateOf(0) }

    fun showToast(message: String, isWarning: Boolean = false) {
        toastMessage = message
        toastIsWarning = isWarning
        toastVersion++
    }

    LaunchedEffect(toastVersion) {
        if (toastVersion > 0 && toastMessage != null) {
            delay(1600L)
            toastMessage = null
        }
    }

    LaunchedEffect(Unit) {
        offsetY.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 200),
        )
    }

    fun animateDismiss() {
        if (isClosing) return
        isClosing = true
        coroutineScope.launch {
            offsetY.animateTo(
                targetValue = sheetHeightPx.toFloat().coerceAtLeast(1f),
                animationSpec = tween(durationMillis = 170),
            )
            onDismiss()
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

    // 严格遵守：会话管理界面内操作不退回主界面（仅返回键用于关闭二级「命名会话」弹窗），会话面板仅通过下拉手动关闭
    BackHandler(enabled = true) {
        if (renamingSession != null) {
            renamingSession = null
            onLockImeHidden()
        }
    }

    val nestedScrollConnection = remember(dismissThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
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

    val scrimAlpha = (1f - (offsetY.value / sheetHeightPx.toFloat().coerceAtLeast(1f)))
        .coerceIn(0f, 1f) * 0.60f

    val scrimInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha))
            // 仅拦截穿透，点击遮罩不关闭，保证仅可通过下拉手动关闭
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                onClick = { expandedSessionId = null },
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(unifiedSheetHeight)
                .onSizeChanged { size ->
                    if (size.height > 0) sheetHeightPx = size.height
                }
                .graphicsLayer {
                    translationY = offsetY.value
                }
                .clip(sheetShape)
                .background(LeafGreenDarkColors.TerminalBackground)
                .border(
                    width = 1.dp,
                    color = LeafGreenDarkColors.SurfaceContainer,
                    shape = sheetShape,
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
                    onClick = { expandedSessionId = null },
                )
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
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

                // 标题：会话管理
                Text(
                    text = "会话管理",
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )

                Spacer(modifier = Modifier.height(14.dp))

                // 会话列表区（底部预留空间给轻提示与右下角「+ 新建会话」胶囊）
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 96.dp),
                ) {
                    itemsIndexed(
                        items = sessions,
                        key = { _, session -> session.id },
                    ) { index, session ->
                        SwipeableSessionCapsuleRow(
                            indexNumber = index + 1,
                            session = session,
                            isSelected = session.id == activeSessionId,
                            isExpanded = expandedSessionId == session.id,
                            onExpandChange = { expanded ->
                                expandedSessionId = if (expanded) session.id else null
                            },
                            onClick = {
                                if (expandedSessionId != null) {
                                    expandedSessionId = null
                                } else {
                                    onSelectSession(session.id)
                                }
                            },
                            onRenameClick = {
                                expandedSessionId = null
                                renamingSession = session
                            },
                            onCloseClick = {
                                expandedSessionId = null
                                if (sessions.size <= 1) {
                                    showToast("不可关闭唯一会话", isWarning = true)
                                } else {
                                    onCloseSession(session.id)
                                    showToast("已关闭会话")
                                }
                            },
                        )
                    }
                }
            }

            // 底部居中轻提示胶囊（对应 193902.jpg「已关闭会话」与 193954.jpg「已新建会话」）
            AnimatedVisibility(
                visible = toastMessage != null,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(200)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 58.dp),
            ) {
                SessionStatusToastPill(
                    message = toastMessage.orEmpty(),
                    isWarning = toastIsWarning,
                )
            }

            // 右下角「+ 新建会话」胶囊按钮
            val createInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .height(46.dp)
                    .clip(CircleShape)
                    .background(LeafGreenDarkColors.SurfaceContainer)
                    .border(
                        width = 1.dp,
                        color = LeafGreenDarkColors.PrimaryGreen,
                        shape = CircleShape,
                    )
                    .clickable(
                        interactionSource = createInteraction,
                        indication = null,
                    ) {
                        expandedSessionId = null
                        val targetIndex = sessions.size
                        onCreateSession()
                        showToast("已新建会话")
                        coroutineScope.launch {
                            withFrameNanos { }
                            listState.animateScrollToItem(targetIndex)
                        }
                    }
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "+",
                    style = TextStyle(
                        color = LeafGreenDarkColors.CommandHighlight,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Normal,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
                Text(
                    text = "新建会话",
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

        // 二级「命名会话」居中弹窗（复刻 IMG_20261205_193902.jpg 上半）
        val targetRename = renamingSession
        if (targetRename != null) {
            RenameSessionModal(
                initialName = targetRename.name,
                onRequestShowImeWindowMode = onRequestShowImeWindowMode,
                onCancel = {
                    renamingSession = null
                    onLockImeHidden()
                },
                onConfirm = { newName ->
                    val cleaned = newName.trim().ifEmpty { TerminalSessionState.DEFAULT_SESSION_NAME }
                    onRenameSession(targetRename.id, cleaned)
                    renamingSession = null
                    onLockImeHidden()
                },
            )
        }
    }
}

/**
 * 支持左滑收缩并露出右侧「命名」「关闭」双独立圆胶囊的会话列表行（复刻 IMG_20261205_193503.jpg）。
 */
@Composable
private fun SwipeableSessionCapsuleRow(
    indexNumber: Int,
    session: TerminalSessionState,
    isSelected: Boolean,
    isExpanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    onRenameClick: () -> Unit,
    onCloseClick: () -> Unit,
) {
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val actionWidthDp = 60.dp
    val actionGapDp = 8.dp
    val maxRevealDp = actionWidthDp * 2 + actionGapDp * 2 // 136.dp
    val maxRevealPx = with(density) { maxRevealDp.toPx() }

    val revealPx = remember { Animatable(0f) }

    LaunchedEffect(isExpanded) {
        val target = if (isExpanded) maxRevealPx else 0f
        revealPx.animateTo(
            targetValue = target,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }

    val swipeState = rememberDraggableState { deltaX ->
        // 向左滑 deltaX < 0 -> revealPx 增大；向右滑 deltaX > 0 -> revealPx 减小
        val next = (revealPx.value - deltaX).coerceIn(0f, maxRevealPx)
        coroutineScope.launch { revealPx.snapTo(next) }
    }

    val revealProgress = (revealPx.value / maxRevealPx).coerceIn(0f, 1f)
    val currentEndPaddingDp = with(density) { revealPx.value.toDp() }
    val formattedNumber = remember(indexNumber) {
        indexNumber.toString().padStart(2, '0')
    }
    val rowInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .draggable(
                state = swipeState,
                orientation = Orientation.Horizontal,
                onDragStopped = { velocityX ->
                    val shouldOpen = revealPx.value > maxRevealPx * 0.42f || velocityX < -450f
                    onExpandChange(shouldOpen)
                    coroutineScope.launch {
                        revealPx.animateTo(
                            targetValue = if (shouldOpen) maxRevealPx else 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        )
                    }
                },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        // 右侧双独立胶囊操作区：命名 + 关闭
        if (revealProgress > 0.04f) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .graphicsLayer {
                        alpha = revealProgress
                        val scale = 0.88f + 0.12f * revealProgress
                        scaleX = scale
                        scaleY = scale
                    },
                horizontalArrangement = Arrangement.spacedBy(actionGapDp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val renameInteraction = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .width(actionWidthDp)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(LeafGreenDarkColors.SurfaceContainer)
                        .border(1.dp, SessionIdleBorder, CircleShape)
                        .clickable(
                            interactionSource = renameInteraction,
                            indication = null,
                            onClick = onRenameClick,
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    PencilEditIcon(
                        color = LeafGreenDarkColors.CommandHighlight,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "命名",
                        style = TextStyle(
                            color = LeafGreenDarkColors.CommandHighlight,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }

                val closeInteraction = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .width(actionWidthDp)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(CloseActionBg)
                        .clickable(
                            interactionSource = closeInteraction,
                            indication = null,
                            onClick = onCloseClick,
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CloseCrossIcon(
                        color = CloseActionContent,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "关闭",
                        style = TextStyle(
                            color = CloseActionContent,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
            }
        }

        // 左侧会话主胶囊：随左滑平滑向内收缩，完整保持闭合全圆角与边框
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(end = currentEndPaddingDp)
                .clip(CircleShape)
                .background(if (isSelected) LeafGreenDarkColors.InputBackground else SessionIdleBg)
                .border(
                    width = 1.dp,
                    color = if (isSelected) LeafGreenDarkColors.PrimaryGreen else SessionIdleBorder,
                    shape = CircleShape,
                )
                .clickable(
                    interactionSource = rowInteraction,
                    indication = null,
                    onClick = onClick,
                )
                .padding(1.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(54.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) LeafGreenDarkColors.SurfaceContainer else SessionIdleBadgeBg,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = formattedNumber,
                    style = TextStyle(
                        color = if (isSelected) {
                            LeafGreenDarkColors.CommandHighlight
                        } else {
                            LeafGreenDarkColors.TextSecondary
                        },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 1,
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = session.name,
                modifier = Modifier.weight(1f),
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

            if (isSelected && revealProgress < 0.35f) {
                CheckMarkIcon(
                    color = LeafGreenDarkColors.CommandHighlight,
                    modifier = Modifier
                        .padding(end = 18.dp)
                        .size(16.dp),
                )
            } else {
                Spacer(modifier = Modifier.width(14.dp))
            }
        }
    }
}

/**
 * 底部居中状态轻提示胶囊（对应 193902.jpg「已关闭会话」与 193954.jpg「已新建会话」）。
 */
@Composable
private fun SessionStatusToastPill(
    message: String,
    isWarning: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (isWarning) CloseActionBg else LeafGreenDarkColors.SurfaceContainer
    val borderColor = if (isWarning) CloseActionContent.copy(alpha = 0.45f) else SessionIdleBorder
    val iconColor = if (isWarning) CloseActionContent else LeafGreenDarkColors.CommandHighlight

    Row(
        modifier = modifier
            .height(34.dp)
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, borderColor, CircleShape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        if (isWarning) {
            CircleAlertIcon(
                color = iconColor,
                modifier = Modifier.size(15.dp),
            )
        } else {
            CircleCheckIcon(
                color = iconColor,
                modifier = Modifier.size(15.dp),
            )
        }
        Text(
            text = message,
            style = TextStyle(
                color = if (isWarning) CloseActionContent else LeafGreenDarkColors.TextPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            maxLines = 1,
        )
    }
}

/**
 * 「命名会话」单手操作友好弹窗（下移靠底定位，带 4 字符显示上限提示与实时计数）。
 */
@Composable
private fun RenameSessionModal(
    initialName: String,
    onRequestShowImeWindowMode: () -> Unit,
    onCancel: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var textFieldValue by remember(initialName) {
        mutableStateOf(
            TextFieldValue(
                text = initialName,
                selection = TextRange(initialName.length),
            ),
        )
    }
    val charCount = textFieldValue.text.codePointCount(0, textFieldValue.text.length)
    val isOverLimit = charCount > 4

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
        // 下移至下半屏单手舒适热区，弹起输入法时紧贴键盘上方 18dp 方便拇指操作
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 18.dp)
                .clip(cardShape)
                .background(RenameDialogBg)
                .border(1.dp, LeafGreenDarkColors.SurfaceContainer, cardShape)
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = {},
                )
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Text(
                text = "命名会话",
                style = TextStyle(
                    color = LeafGreenDarkColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(inputShape)
                    .background(LeafGreenDarkColors.InputBackground)
                    .border(
                        width = 1.dp,
                        color = if (isOverLimit) {
                            CloseActionContent.copy(alpha = 0.75f)
                        } else {
                            LeafGreenDarkColors.InputBorder
                        },
                        shape = inputShape,
                    )
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value = textFieldValue,
                    onValueChange = { textFieldValue = it },
                    modifier = Modifier
                        .weight(1f)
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
                        onDone = { hideImeAndRun { onConfirm(textFieldValue.text) } },
                    ),
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = "$charCount/4",
                    style = TextStyle(
                        color = if (isOverLimit) CloseActionContent else LeafGreenDarkColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 1,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "导航栏最多显示 4 个字符，超出将以省略号显示",
                style = TextStyle(
                    color = if (isOverLimit) CloseActionContent else LeafGreenDarkColors.TextSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )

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
                        .clickable(
                            interactionSource = cancelInteraction,
                            indication = null,
                            onClick = { hideImeAndRun(onCancel) },
                        )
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
                        .background(LeafGreenDarkColors.SurfaceContainer)
                        .border(1.dp, LeafGreenDarkColors.PrimaryGreen, CircleShape)
                        .clickable(
                            interactionSource = confirmInteraction,
                            indication = null,
                            onClick = { hideImeAndRun { onConfirm(textFieldValue.text) } },
                        )
                        .padding(horizontal = 22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "确定",
                        style = TextStyle(
                            color = LeafGreenDarkColors.CommandHighlight,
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

@Composable
private fun CheckMarkIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokeWidth = 1.8.dp.toPx()
        val path = Path().apply {
            moveTo(size.width * 0.16f, size.height * 0.52f)
            lineTo(size.width * 0.40f, size.height * 0.76f)
            lineTo(size.width * 0.84f, size.height * 0.26f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun CircleAlertIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokeWidth = 1.4.dp.toPx()
        drawCircle(
            color = color,
            radius = (size.minDimension - strokeWidth) * 0.5f,
            style = Stroke(width = strokeWidth),
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.5f, size.height * 0.28f),
            end = Offset(size.width * 0.5f, size.height * 0.56f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = color,
            radius = strokeWidth * 0.65f,
            center = Offset(size.width * 0.5f, size.height * 0.72f),
        )
    }
}

@Composable
private fun CircleCheckIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokeWidth = 1.4.dp.toPx()
        drawCircle(
            color = color,
            radius = (size.minDimension - strokeWidth) * 0.5f,
            style = Stroke(width = strokeWidth),
        )
        val path = Path().apply {
            moveTo(size.width * 0.28f, size.height * 0.52f)
            lineTo(size.width * 0.44f, size.height * 0.68f)
            lineTo(size.width * 0.72f, size.height * 0.36f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun PencilEditIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokeWidth = 1.4.dp.toPx()
        val path = Path().apply {
            moveTo(size.width * 0.18f, size.height * 0.82f)
            lineTo(size.width * 0.24f, size.height * 0.58f)
            lineTo(size.width * 0.68f, size.height * 0.14f)
            lineTo(size.width * 0.86f, size.height * 0.32f)
            lineTo(size.width * 0.42f, size.height * 0.76f)
            close()
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun CloseCrossIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokeWidth = 1.6.dp.toPx()
        val inset = size.width * 0.18f
        drawLine(
            color = color,
            start = Offset(inset, inset),
            end = Offset(size.width - inset, size.height - inset),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width - inset, inset),
            end = Offset(inset, size.height - inset),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
    }
}
