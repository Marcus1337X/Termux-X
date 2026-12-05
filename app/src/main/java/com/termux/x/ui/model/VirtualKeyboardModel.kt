package com.termux.x.ui.model

import androidx.compose.runtime.Immutable

enum class KeyboardLayoutMode(val label: String, val rows: Int, val columns: Int) {
    SingleRow(label = "单行布局", rows = 1, columns = 8),
    DoubleRow(label = "双行布局", rows = 2, columns = 4),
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
            "PASTE", "SCROLL",
        ),
    ),
}

@Immutable
data class VirtualKeyboardConfig(
    val layoutMode: KeyboardLayoutMode = KeyboardLayoutMode.SingleRow,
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
