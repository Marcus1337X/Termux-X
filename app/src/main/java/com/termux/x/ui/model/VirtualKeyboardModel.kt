package com.termux.x.ui.model

import android.content.Context
import androidx.compose.runtime.Immutable

enum class KeyboardLayoutMode(
    val label: String,
    val rows: Int,
    val columns: Int,
) {
    Hidden(label = "始终隐藏", rows = 0, columns = 0),
    SingleRow4(label = "单行四键", rows = 1, columns = 4),
    SingleRow8(label = "单行八键", rows = 1, columns = 8),
    DoubleRow8(label = "双行八键", rows = 2, columns = 4);

    val visibleKeyCount: Int get() = rows * columns
    val isVisible: Boolean get() = rows > 0 && columns > 0
}

enum class KeyCategory(val title: String, val keys: List<String>) {
    Common(
        title = "常用",
        keys = listOf(
            "ESC", "TAB", "CTRL", "ALT",
            "SHIFT", "FN", "SPACE", "ENTER",
            "BKSP", "DEL", "INS",
        ),
    ),
    Navigation(
        title = "导航",
        keys = listOf(
            "←", "↓", "↑", "→",
            "HOME", "END", "PGUP", "PGDN",
        ),
    ),
    Function(
        title = "功能键",
        keys = listOf(
            "F1", "F2", "F3", "F4",
            "F5", "F6", "F7", "F8",
            "F9", "F10", "F11", "F12",
        ),
    ),
    Symbol(
        title = "符号",
        keys = listOf(
            "/", "\\", "-", "_",
            "~", "|", ":", ";",
            "'", "\"", "`", "$",
            "&", "*", "(", ")",
            "[", "]", "{", "}",
            "<", ">", "=", "+",
            "!", "?", "#", "@",
            "%", "^", ".", ",",
        ),
    ),
    Action(
        title = "操作",
        keys = listOf(
            "PASTE", "SCROLL", "KEYBOARD", "DRAWER",
        ),
    ),
}

@Immutable
data class VirtualKeyboardConfig(
    val layoutMode: KeyboardLayoutMode = KeyboardLayoutMode.SingleRow8,
    val keys: List<String> = DEFAULT_KEYS,
) {
    companion object {
        val DEFAULT_KEYS: List<String> = listOf(
            "ESC", "TAB", "CTRL", "ALT",
            "←", "↓", "↑", "→",
        )

        val MODIFIER_KEYS: Set<String> = setOf("CTRL", "ALT", "SHIFT", "FN")
    }
}

object VirtualKeyboardPrefs {
    private const val PREFS_NAME = "termux_x_keyboard_prefs"
    private const val KEY_LAYOUT_MODE = "layout_mode"
    private const val KEY_SLOTS = "key_slots"
    private const val SEPARATOR = "\u001F"

    fun load(context: Context): VirtualKeyboardConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val modeName = prefs.getString(KEY_LAYOUT_MODE, null)
        val mode = when (modeName) {
            "SingleRow" -> KeyboardLayoutMode.SingleRow8
            "DoubleRow" -> KeyboardLayoutMode.DoubleRow8
            else -> KeyboardLayoutMode.entries.firstOrNull { it.name == modeName }
                ?: KeyboardLayoutMode.SingleRow8
        }
        val savedRaw = prefs.getString(KEY_SLOTS, null)
        val keys = savedRaw
            ?.split(SEPARATOR)
            ?.takeIf { it.size == 8 }
            ?: VirtualKeyboardConfig.DEFAULT_KEYS
        return VirtualKeyboardConfig(layoutMode = mode, keys = keys)
    }

    fun save(context: Context, config: VirtualKeyboardConfig) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_LAYOUT_MODE, config.layoutMode.name)
            .putString(KEY_SLOTS, config.keys.joinToString(SEPARATOR))
            .apply()
    }
}
