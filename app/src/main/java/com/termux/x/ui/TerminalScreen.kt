package com.termux.x.ui

import android.content.Context
import android.os.Build
import android.view.RoundedCorner
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.termux.x.ui.components.TerminalActivePromptBox
import com.termux.x.ui.components.TerminalOutputRow
import com.termux.x.ui.model.TerminalMockData
import com.termux.x.ui.model.TermuxGridDefaults
import com.termux.x.ui.model.computeTermuxGridMetrics
import com.termux.x.ui.theme.LeafGreenDarkColors
import com.termux.x.ui.theme.TermuxXTheme
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.sqrt

private const val ACTIVE_PROMPT_KEY = "terminal_active_prompt"

@Immutable
private data class ScreenCornerRadii(
    val topStart: Dp,
    val topEnd: Dp,
    val bottomEnd: Dp,
    val bottomStart: Dp,
)

/**
 * 几何计算圆角弧线在水平距离 [horizontalClearance] 处的垂直侵入高度：
 * y = r - sqrt(r^2 - (r - x)^2)
 */
private fun cornerVerticalClearance(cornerRadius: Dp, horizontalClearance: Dp): Dp {
    val r = cornerRadius.value
    val x = horizontalClearance.value
    if (r <= 0f || x >= r) return 0f.dp
    val dx = r - x
    val y = r - sqrt((r * r - dx * dx).coerceAtLeast(0f))
    return y.dp
}

private fun readSystemDimenPx(context: Context, name: String): Int {
    val res = context.resources
    val id = res.getIdentifier(name, "dimen", "android")
    return if (id != 0) res.getDimensionPixelSize(id) else 0
}

/**
 * 直接从物理 Display（API 31+）和系统框架 dimen 读取真实屏幕四角硬件圆角半径，
 * 避免 WindowInsets 在软键盘或系统栏影响下把底部圆角上报为 0，且完全不挂高频全局布局监听。
 */
private fun resolveHardwareCorners(
    view: View,
    context: Context,
    density: Density,
    borderInset: Dp,
): ScreenCornerRadii {
    var tlPx = 0
    var trPx = 0
    var brPx = 0
    var blPx = 0

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val display = view.display ?: runCatching { context.display }.getOrNull()
        val insets = view.rootWindowInsets

        tlPx = display?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius
            ?: insets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius
            ?: 0
        trPx = display?.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius
            ?: insets?.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius
            ?: 0
        brPx = display?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius
            ?: insets?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius
            ?: 0
        blPx = display?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius
            ?: insets?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius
            ?: 0
    }

    // 回退系统框架定义的真实硬件圆角 dimen
    if (tlPx == 0 || trPx == 0 || brPx == 0 || blPx == 0) {
        val generic = readSystemDimenPx(context, "rounded_corner_radius")
        val topRes = readSystemDimenPx(context, "rounded_corner_radius_top").let {
            if (it > 0) it else generic
        }
        val bottomRes = readSystemDimenPx(context, "rounded_corner_radius_bottom").let {
            if (it > 0) it else generic
        }
        if (tlPx == 0) tlPx = topRes
        if (trPx == 0) trPx = topRes
        if (blPx == 0) blPx = bottomRes
        if (brPx == 0) brPx = bottomRes
    }

    // 底部圆角对称兜底：部分设备底部上报 0 但实际物理屏幕上下对称
    if (blPx == 0 && tlPx > 0) blPx = tlPx
    if (brPx == 0 && trPx > 0) brPx = trPx

    // 若设备完全未提供硬件圆角信息（低版本通用机），回退平滑默认圆角
    if (tlPx == 0 && trPx == 0 && brPx == 0 && blPx == 0) {
        val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.dp else 16.dp
        return ScreenCornerRadii(fallback, fallback, fallback, fallback)
    }

    return with(density) {
        ScreenCornerRadii(
            topStart = (tlPx.toDp() - borderInset).coerceAtLeast(0.dp),
            topEnd = (trPx.toDp() - borderInset).coerceAtLeast(0.dp),
            bottomEnd = (brPx.toDp() - borderInset).coerceAtLeast(0.dp),
            bottomStart = (blPx.toDp() - borderInset).coerceAtLeast(0.dp),
        )
    }
}

@Composable
private fun rememberHardwareScreenCorners(borderInset: Dp): ScreenCornerRadii {
    val view = LocalView.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current

    var corners by remember(configuration.screenWidthDp, configuration.screenHeightDp, borderInset) {
        mutableStateOf(resolveHardwareCorners(view, context, density, borderInset))
    }

    DisposableEffect(view, context, density, borderInset) {
        val attachListener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                corners = resolveHardwareCorners(v, context, density, borderInset)
            }

            override fun onViewDetachedFromWindow(v: View) = Unit
        }
        if (view.isAttachedToWindow) {
            corners = resolveHardwareCorners(view, context, density, borderInset)
        } else {
            view.addOnAttachStateChangeListener(attachListener)
        }
        onDispose {
            view.removeOnAttachStateChangeListener(attachListener)
        }
    }

    return corners
}

/**
 * 轻量级四周 1dp 叶绿边框绘制（无离屏圆角 Clip，避免键盘动画逐帧重绘卡顿）。
 */
private fun Modifier.drawAdaptiveTerminalBorder(
    borderWidth: Dp,
    topStart: Dp,
    topEnd: Dp,
    bottomEnd: Dp,
    bottomStart: Dp,
): Modifier = drawWithCache {
    val strokePx = borderWidth.toPx()
    val halfStroke = strokePx * 0.5f
    val stroke = Stroke(width = strokePx)
    val path = Path().apply {
        addRoundRect(
            RoundRect(
                left = halfStroke,
                top = halfStroke,
                right = size.width - halfStroke,
                bottom = size.height - halfStroke,
                topLeftCornerRadius = CornerRadius(topStart.toPx()),
                topRightCornerRadius = CornerRadius(topEnd.toPx()),
                bottomRightCornerRadius = CornerRadius(bottomEnd.toPx()),
                bottomLeftCornerRadius = CornerRadius(bottomStart.toPx()),
            ),
        )
    }
    onDrawWithContent {
        drawContent()
        drawPath(
            path = path,
            color = LeafGreenDarkColors.WindowBorder,
            style = stroke,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TerminalScreen() {
    var lines by remember { mutableStateOf(TerminalMockData.initialWelcomeLines()) }
    var commandText by remember { mutableStateOf("") }
    var nextLineId by remember { mutableLongStateOf(1000L) }
    var focusTrigger by remember { mutableIntStateOf(0) }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current

    val borderInset = 1.dp
    val borderWidth = 1.dp
    val hardwareCorners = rememberHardwareScreenCorners(borderInset = borderInset)

    // 仅在输入法弹出/收起状态切换瞬间变更 1 次，键盘滑动动画期间 0 次重组
    val isImeVisible = WindowInsets.isImeVisible

    // 弹出输入法时底部两角切为 0dp 直角正方形贴合输入法边缘；收起时贴合屏幕物理圆角
    val activeBottomStart = if (isImeVisible) 0.dp else hardwareCorners.bottomStart
    val activeBottomEnd = if (isImeVisible) 0.dp else hardwareCorners.bottomEnd

    val promptOuterMargin = 4.dp
    val promptInnerPadding = 6.dp
    val textHorizontalMargin = promptOuterMargin + promptInnerPadding

    val edgeClearanceBuffer = 4.dp
    val topCornerSafePadding = remember(hardwareCorners) {
        max(
            cornerVerticalClearance(hardwareCorners.topStart, promptOuterMargin).value,
            cornerVerticalClearance(hardwareCorners.topEnd, promptOuterMargin).value,
        ).dp + edgeClearanceBuffer
    }
    val bottomCornerSafePadding = remember(activeBottomStart, activeBottomEnd) {
        if (activeBottomStart == 0.dp && activeBottomEnd == 0.dp) {
            edgeClearanceBuffer
        } else {
            max(
                cornerVerticalClearance(activeBottomStart, promptOuterMargin).value,
                cornerVerticalClearance(activeBottomEnd, promptOuterMargin).value,
            ).dp + edgeClearanceBuffer
        }
    }

    // 仅跟踪视口宽度变化（竖屏启动后基本恒定），彻底消除 BoxWithConstraints 在键盘动画期间的逐帧 Subcomposition
    val initialWidthPx = with(density) {
        (configuration.screenWidthDp.dp - (borderInset + borderWidth) * 2).toPx().toInt()
    }
    var viewportWidthPx by remember(initialWidthPx) { mutableIntStateOf(initialWidthPx) }
    val viewportHeightRef = remember { intArrayOf(1) }

    val contentWidthPx = with(density) {
        (viewportWidthPx - (textHorizontalMargin * 2).toPx()).coerceAtLeast(160f)
    }

    // 参考 Termux 源码机制计算默认 tput cols = 80 的字号与网格度量（竖屏全程仅计算一次）
    val metrics = remember(contentWidthPx) {
        computeTermuxGridMetrics(
            viewWidthPx = contentWidthPx,
            targetColumns = TermuxGridDefaults.DEFAULT_COLUMNS,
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

    val latestLineCount by rememberUpdatedState(lines.size)

    LaunchedEffect(lines.size) {
        if (lines.size > TerminalMockData.initialWelcomeLines().size) {
            listState.animateScrollToItem(lines.size)
        }
    }

    // 不预留状态栏与底部小白条安全区，四周线条全屏贴合屏幕轮廓；键盘弹出时底边贴合输入法且底角切为直角
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LeafGreenDarkColors.TerminalBackground)
            .imePadding()
            .padding(
                start = borderInset,
                top = borderInset,
                end = borderInset,
                bottom = if (isImeVisible) 0.dp else borderInset,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LeafGreenDarkColors.TerminalBackground)
                .drawAdaptiveTerminalBorder(
                    borderWidth = borderWidth,
                    topStart = hardwareCorners.topStart,
                    topEnd = hardwareCorners.topEnd,
                    bottomEnd = activeBottomEnd,
                    bottomStart = activeBottomStart,
                )
                .padding(borderWidth)
                .onSizeChanged { size ->
                    if (size.width > 0 && size.width != viewportWidthPx) {
                        viewportWidthPx = size.width
                    }
                    if (size.height > 0) {
                        viewportHeightRef[0] = size.height
                    }
                }
                // 遵循 Termux onSingleTapUp 逻辑：点击屏幕任何位置自动聚焦当前活跃行并呼出键盘
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            coroutineScope.launch {
                                listState.animateScrollToItem(latestLineCount)
                                focusTrigger++
                            }
                        },
                    )
                }
                .padding(
                    top = topCornerSafePadding,
                    bottom = bottomCornerSafePadding,
                ),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                items(
                    items = lines,
                    key = { it.id },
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
                        value = commandText,
                        onValueChange = { commandText = it },
                        onSubmit = {
                            val submitted = commandText
                            commandText = ""
                            val currentRows = metrics.computeRows(viewportHeightRef[0].toFloat())
                            val output = TerminalMockData.simulateCommand(
                                rawCommand = submitted,
                                startId = nextLineId,
                                columns = metrics.columns,
                                rows = currentRows,
                            )
                            if (output == null) {
                                lines = TerminalMockData.initialWelcomeLines()
                            } else {
                                nextLineId += output.size + 1
                                lines = lines + output
                            }
                        },
                        focusTrigger = focusTrigger,
                        textStyle = sharedTextStyle,
                        cellWidth = cellWidthDp,
                        rowHeight = rowHeightDp,
                        outerHorizontalPadding = promptOuterMargin,
                        innerHorizontalPadding = promptInnerPadding,
                    )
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
