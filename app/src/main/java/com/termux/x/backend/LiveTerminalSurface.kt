package com.termux.x.backend

import android.content.Context
import android.graphics.Typeface
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import androidx.compose.ui.graphics.toArgb
import com.termux.shared.terminal.TermuxTerminalViewClientBase
import com.termux.terminal.KeyHandler
import com.termux.terminal.TerminalColors
import com.termux.terminal.TerminalEmulator
import com.termux.terminal.TerminalSession
import com.termux.terminal.TextStyle
import com.termux.view.TerminalView
import com.termux.x.ui.model.TerminalColorPreset
import com.termux.x.ui.model.TerminalFontResolver
import com.termux.x.ui.model.TermuxGridDefaults
import com.termux.x.ui.model.computeDefaultTermuxTextSizePx
import com.termux.x.ui.model.computeMaxTermuxTextSizePx
import com.termux.x.ui.theme.LeafGreenDarkColors
import java.util.Properties

internal class LiveTerminalSurface(
    context: Context,
    private val service: SharedTerminalService,
    initialTextSizePx: Int? = null,
    initialColorPreset: TerminalColorPreset = TerminalColorPreset.DEFAULT,
) : FrameLayout(context) {
    private val terminal = TerminalView(context, null)
    private var terminalTypeface = TerminalFontResolver.resolve(context)
    private val minTextSizePx = TermuxGridDefaults.MIN_TEXT_SIZE_PX
    private val maxTextSizePx = computeMaxTermuxTextSizePx(resources.displayMetrics.density)
    private var terminalTextSize = (initialTextSizePx ?: computeDefaultTermuxTextSizePx(resources.displayMetrics.density))
        .coerceIn(minTextSizePx, maxTextSizePx)
    private var colorPreset: TerminalColorPreset = initialColorPreset
    private var blinkingEmulator: TerminalEmulator? = null
    private var surfaceActive = true
    private var sessionId = 0L
    private var lastReportedCols = 0
    private var lastReportedRows = 0
    private var lastReportedTextSizePx = 0
    var modifiers: Set<String> = emptySet()
    var onModifiersConsumed: () -> Unit = {}
    var onRequestIme: () -> Unit = {}
    var onTerminalMetricsChanged: ((cols: Int, rows: Int, textSizePx: Int) -> Unit)? = null
    var onUserTextSizeChanged: ((Int) -> Unit)? = null

    init {
        terminal.isFocusable = true
        terminal.isFocusableInTouchMode = true
        terminal.setTerminalViewClient(object : TermuxTerminalViewClientBase() {
            override fun isTerminalViewSelected() = terminal.hasFocus()
            override fun shouldEnforceCharBasedInput() = true
            override fun onSingleTapUp(e: MotionEvent) = showKeyboard()
            override fun onScale(scale: Float): Float {
                if (scale < 0.9f || scale > 1.1f) {
                    val delta = if (scale > 1.0f) 1 else -1
                    val nextSize = (terminalTextSize + delta).coerceIn(minTextSizePx, maxTextSizePx)
                    if (nextSize != terminalTextSize) {
                        terminalTextSize = nextSize
                        terminal.setTextSize(nextSize)
                        onUserTextSizeChanged?.invoke(nextSize)
                        dispatchMetrics()
                    }
                    return 1.0f
                }
                return scale
            }
            override fun readControlKey() = "CTRL" in modifiers
            override fun readAltKey() = "ALT" in modifiers
            override fun readShiftKey() = "SHIFT" in modifiers
            override fun readFnKey() = "FN" in modifiers

            override fun onKeyDown(keyCode: Int, e: KeyEvent, session: TerminalSession): Boolean {
                if (!e.isSystem && !KeyEvent.isModifierKey(keyCode)) {
                    val enter = keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                    service.markInput(sessionId, enter)
                }
                return false
            }

            override fun onKeyUp(keyCode: Int, e: KeyEvent): Boolean {
                if (!KeyEvent.isModifierKey(keyCode)) consumeModifiers()
                return false
            }

            override fun onCodePoint(codePoint: Int, ctrlDown: Boolean, session: TerminalSession): Boolean {
                val boundary = codePoint == '\n'.code || codePoint == '\r'.code ||
                    (ctrlDown && Character.toLowerCase(codePoint) in 'c'.code..'d'.code)
                service.markInput(sessionId, boundary)
                if (readShiftKey() && Character.isLowerCase(codePoint)) {
                    terminal.inputCodePoint(Character.toUpperCase(codePoint), ctrlDown, readAltKey())
                    return true
                }
                if (readFnKey() && FN_KEYS[codePoint]?.let { terminal.handleKeyCode(it, 0) } == true) {
                    consumeModifiers()
                    return true
                }
                // TerminalView has already read Ctrl and Alt for this character.
                consumeModifiers()
                return false
            }

            override fun onEmulatorSet() {
                applyTerminalColorScheme()
                terminal.mEmulator?.mColors?.reset()
                updateCursorBlink()
                dispatchMetrics()
            }
        })
        terminal.setTextSize(terminalTextSize)
        terminal.setTypeface(terminalTypeface)
        terminal.setTerminalCursorBlinkerRate(500)
        terminal.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if ((right - left) != (oldRight - oldLeft) || (bottom - top) != (oldBottom - oldTop)) {
                dispatchMetrics()
            }
        }
        addView(terminal, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun setTerminalTextSizePx(px: Int) {
        val clamped = px.coerceIn(minTextSizePx, maxTextSizePx)
        if (clamped == terminalTextSize) return
        terminalTextSize = clamped
        terminal.setTextSize(clamped)
        dispatchMetrics()
    }

    fun setTerminalTypeface(typeface: Typeface) {
        if (typeface === terminalTypeface) return
        terminalTypeface = typeface
        terminal.setTypeface(typeface)
        dispatchMetrics()
        terminal.invalidate()
    }

    fun setColorPreset(preset: TerminalColorPreset) {
        if (preset == colorPreset) return
        colorPreset = preset
        applyTerminalColorScheme()
        terminal.mEmulator?.mColors?.reset()
        terminal.invalidate()
    }

    fun bind(id: Long) {
        val session = service.terminal(id) ?: return
        if (sessionId == id && terminal.currentSession === session) return
        sessionId = id
        terminal.attachSession(session)
        dispatchMetrics()
    }

    fun setSurfaceActive(active: Boolean) {
        if (surfaceActive == active) return
        surfaceActive = active
        visibility = if (active) View.VISIBLE else View.GONE
        if (!active && terminal.hasFocus()) {
            terminal.clearFocus()
        }
        updateCursorBlink()
    }

    fun screenChanged(session: TerminalSession) {
        if (terminal.currentSession !== session) return
        terminal.onScreenUpdated()
        updateCursorBlink()
    }

    fun sendVirtualKey(key: String) {
        val session = terminal.currentSession ?: return
        val emulator = session.emulator ?: return
        if (session.pid <= 0) return

        when (key) {
            "PASTE" -> service.paste(sessionId)
            "SCROLL" -> {
                terminal.topRow = if (terminal.topRow == 0) -emulator.screen.activeTranscriptRows else 0
                terminal.invalidate()
            }
            else -> {
                service.markInput(sessionId, key == "ENTER")
                val keyCode = KEY_CODES[key]
                if (keyCode != null) {
                    var keyMod = 0
                    if ("CTRL" in modifiers) keyMod = keyMod or KeyHandler.KEYMOD_CTRL
                    if ("ALT" in modifiers) keyMod = keyMod or KeyHandler.KEYMOD_ALT
                    if ("SHIFT" in modifiers) keyMod = keyMod or KeyHandler.KEYMOD_SHIFT
                    terminal.handleKeyCode(keyCode, keyMod)
                } else {
                    val character = if ("SHIFT" in modifiers) key.uppercase() else key
                    character.codePoints().forEach { terminal.inputCodePoint(it, false, false) }
                }
            }
        }
        consumeModifiers()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        service.attach(this)
        updateCursorBlink()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (isAttachedToWindow) updateCursorBlink()
    }

    override fun onDetachedFromWindow() {
        service.detach(this)
        terminal.setTerminalCursorBlinkerState(false, true)
        blinkingEmulator = null
        super.onDetachedFromWindow()
    }

    private fun dispatchMetrics() {
        val emulator = terminal.mEmulator ?: return
        val cols = emulator.mColumns
        val rows = emulator.mRows
        if (cols <= 0 || rows <= 0) return
        if (cols == lastReportedCols && rows == lastReportedRows && terminalTextSize == lastReportedTextSizePx) {
            return
        }
        lastReportedCols = cols
        lastReportedRows = rows
        lastReportedTextSizePx = terminalTextSize
        onTerminalMetricsChanged?.invoke(cols, rows, terminalTextSize)
    }

    private fun updateCursorBlink() {
        val visibleEmulator = terminal.mEmulator?.takeIf {
            surfaceActive && isAttachedToWindow && windowVisibility == View.VISIBLE && it.isCursorEnabled
        }
        if (visibleEmulator === blinkingEmulator) return
        blinkingEmulator = visibleEmulator
        terminal.setTerminalCursorBlinkerState(visibleEmulator != null, true)
    }

    private fun consumeModifiers() {
        if (modifiers.isEmpty()) return
        modifiers = emptySet()
        onModifiersConsumed()
    }

    fun showKeyboard() {
        onRequestIme()
        terminal.requestFocus()
        context.getSystemService(InputMethodManager::class.java)
            ?.showSoftInput(terminal, InputMethodManager.SHOW_IMPLICIT)
    }

    fun hideKeyboard() {
        terminal.clearFocus()
        context.getSystemService(InputMethodManager::class.java)
            ?.hideSoftInputFromWindow(terminal.windowToken, 0)
    }

    private fun applyTerminalColorScheme() {
        // 先复位完整 256 色表（保留 216 色立方体与 24 级灰度），再写入所选预设的 16 色 ANSI 与画布色
        TerminalColors.COLOR_SCHEME.updateWith(Properties())
        TerminalColors.COLOR_SCHEME.mDefaultColors.apply {
            colorPreset.ansi16?.let { palette ->
                for (i in palette.indices) {
                    this[i] = palette[i]
                }
            }
            this[TextStyle.COLOR_INDEX_BACKGROUND] = LeafGreenDarkColors.TerminalBackground.toArgb()
            this[TextStyle.COLOR_INDEX_FOREGROUND] = colorPreset.foregroundArgb
            this[TextStyle.COLOR_INDEX_CURSOR] = LeafGreenDarkColors.InputCursor.toArgb()
        }
    }

    private companion object {

        val KEY_CODES = mapOf(
            "ESC" to KeyEvent.KEYCODE_ESCAPE, "ENTER" to KeyEvent.KEYCODE_ENTER,
            "SPACE" to KeyEvent.KEYCODE_SPACE, "TAB" to KeyEvent.KEYCODE_TAB,
            "BKSP" to KeyEvent.KEYCODE_DEL, "DEL" to KeyEvent.KEYCODE_FORWARD_DEL,
            "INS" to KeyEvent.KEYCODE_INSERT, "←" to KeyEvent.KEYCODE_DPAD_LEFT,
            "↓" to KeyEvent.KEYCODE_DPAD_DOWN, "↑" to KeyEvent.KEYCODE_DPAD_UP,
            "→" to KeyEvent.KEYCODE_DPAD_RIGHT, "HOME" to KeyEvent.KEYCODE_MOVE_HOME,
            "END" to KeyEvent.KEYCODE_MOVE_END, "PGUP" to KeyEvent.KEYCODE_PAGE_UP,
            "PGDN" to KeyEvent.KEYCODE_PAGE_DOWN,
        ) + (1..12).associate { "F$it" to (KeyEvent.KEYCODE_F1 + it - 1) }

        val FN_KEYS = mapOf(
            'w'.code to KeyEvent.KEYCODE_DPAD_UP, 'a'.code to KeyEvent.KEYCODE_DPAD_LEFT,
            's'.code to KeyEvent.KEYCODE_DPAD_DOWN, 'd'.code to KeyEvent.KEYCODE_DPAD_RIGHT,
            'p'.code to KeyEvent.KEYCODE_PAGE_UP, 'n'.code to KeyEvent.KEYCODE_PAGE_DOWN,
            't'.code to KeyEvent.KEYCODE_TAB, 'e'.code to KeyEvent.KEYCODE_ESCAPE,
        ) + (1..10).associate { ('0'.code + it % 10) to (KeyEvent.KEYCODE_F1 + it - 1) }
    }
}
