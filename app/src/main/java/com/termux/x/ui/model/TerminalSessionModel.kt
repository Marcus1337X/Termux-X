package com.termux.x.ui.model

import androidx.compose.runtime.Immutable

@Immutable
data class TerminalSessionState(
    val id: Long,
    val name: String = DEFAULT_SESSION_NAME,
    val lines: List<TerminalLine> = TerminalMockData.initialWelcomeLines(),
    val commandText: String = "",
    val nextLineId: Long = 1000L,
) {
    companion object {
        const val DEFAULT_SESSION_NAME = "会话"
    }
}
