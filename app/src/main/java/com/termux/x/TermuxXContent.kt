package com.termux.x

import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import com.termux.app.TermuxActivity
import com.termux.x.backend.TerminalSessions
import com.termux.x.ui.TerminalScreen
import com.termux.x.ui.theme.TermuxXTheme

/** Replace only the drawer content. Keep the original Activity, drawer, service and terminal. */
class TermuxXContent(activity: TermuxActivity) {
    private val sessions = TerminalSessions(activity)

    init {
        val terminal = activity.terminalView
        val parent = terminal.parent as ViewGroup
        val index = parent.indexOfChild(terminal)
        val params = terminal.layoutParams
        parent.removeView(terminal)
        parent.addView(ComposeView(activity).apply {
            setContent { TermuxXTheme { TerminalScreen(sessions) } }
        }, index, params)
    }

    fun refresh() = sessions.refresh()
}
