package com.termux.x.backend

import com.termux.app.TermuxActivity
import com.termux.terminal.TerminalSession
import com.termux.x.ui.model.TerminalSessionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

internal data class SharedTerminalState(
    val sessions: List<TerminalSessionState> = emptyList(),
    val activeId: Long = 0L,
    val canChangeDirectory: Boolean = false,
    val error: String? = null,
)

/** Activity-scoped projection of the original service. It never owns a PTY. */
internal class TerminalSessions(val activity: TermuxActivity) {
    private val mutableState = MutableStateFlow(SharedTerminalState())
    val state = mutableState.asStateFlow()
    private val ids = mutableMapOf<String, Long>()
    private var nextId = 1L

    fun refresh() {
        val sessions = activity.termuxService?.termuxSessions.orEmpty().map { it.terminalSession }
        ids.keys.retainAll(sessions.map { it.mHandle }.toSet())
        val items = sessions.map {
            val id = ids.getOrPut(it.mHandle) { nextId++ }
            TerminalSessionState(id, it.mSessionName ?: TerminalSessionState.DEFAULT_SESSION_NAME,
                it.cwd.orEmpty(), emptyList())
        }
        val current = activity.currentSession
        mutableState.value = SharedTerminalState(items, ids[current?.mHandle] ?: 0L,
            current != null && current.isRunning && current.emulator?.isAlternateBufferActive == false &&
                isForegroundShell(current.pid))
    }

    fun terminal(id: Long): TerminalSession? = activity.termuxService?.termuxSessions
        ?.firstOrNull { ids[it.terminalSession.mHandle] == id }?.terminalSession

    fun select(id: Long) {
        terminal(id)?.let { activity.termuxTerminalSessionClient.setCurrentSession(it) }
    }

    fun createSession() = activity.termuxTerminalSessionClient.addNewSession(false, null)

    fun rename(id: Long, name: String) {
        val session = terminal(id) ?: return
        activity.termuxTerminalSessionClient.renameSession(session, name)
        refresh()
    }

    fun close(id: Long) {
        val session = terminal(id) ?: return
        if (session.isRunning) session.finishIfRunning()
        else activity.termuxTerminalSessionClient.removeFinishedSession(session)
    }

    fun paste(id: Long) {
        terminal(id)?.let { activity.termuxTerminalSessionClient.onPasteTextFromClipboard(it) }
    }

    fun changeDirectory(id: Long, directory: File): Boolean {
        val current = terminal(id) ?: return false
        if (current !== activity.currentSession || !isForegroundShell(current.pid) ||
            current.emulator?.isAlternateBufferActive != false || !directory.isDirectory) return false
        return activity.termuxTerminalSessionClient.addSessionInDirectory(directory.absolutePath)
    }

    private fun isForegroundShell(pid: Int): Boolean {
        if (pid <= 0) return false
        return runCatching {
            // After the parenthesized process name, /proc exposes pgrp and tpgid.
            val stat = File("/proc/$pid/stat").readText()
            val afterName = stat.lastIndexOf(") ")
            if (afterName < 0) return@runCatching false
            // Fields after ") ": 0=state, 1=ppid, 2=pgrp, 3=session, 4=tty_nr, 5=tpgid
            var idx = afterName + 2
            var field = 0
            var pgrp = -1
            var tpgid = -1
            val len = stat.length
            while (idx < len && field <= 5) {
                val space = stat.indexOf(' ', idx)
                val end = if (space < 0) len else space
                if (field == 2) pgrp = parsePositiveInt(stat, idx, end)
                else if (field == 5) tpgid = parsePositiveInt(stat, idx, end)
                if (space < 0) break
                idx = space + 1
                field++
            }
            pgrp > 0 && pgrp == tpgid
        }.getOrDefault(false)
    }

    private fun parsePositiveInt(s: String, start: Int, end: Int): Int {
        if (start >= end) return -1
        var v = 0
        for (i in start until end) {
            val d = s[i] - '0'
            if (d !in 0..9) return -1
            v = v * 10 + d
        }
        return v
    }

}
