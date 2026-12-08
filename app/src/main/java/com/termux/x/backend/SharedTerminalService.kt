package com.termux.x.backend

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.termux.shared.models.ExecutionCommand
import com.termux.shared.shell.TermuxSession
import com.termux.shared.shell.TermuxShellEnvironmentClient
import com.termux.shared.terminal.TermuxTerminalSessionClientBase
import com.termux.terminal.TerminalSession
import com.termux.x.MainActivity
import com.termux.x.R
import com.termux.x.ui.model.TerminalSessionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.UUID

internal data class SharedTerminalState(
    val sessions: List<TerminalSessionState> = emptyList(),
    val activeId: Long = 0L,
    val canChangeDirectory: Boolean = false,
    val error: String? = null,
)

/** Owns only the sessions started by Termux-X. All callbacks and mutations run on the main thread. */
internal class SharedTerminalService : Service() {
    inner class LocalBinder : Binder() {
        val service: SharedTerminalService get() = this@SharedTerminalService
    }

    private data class Session(
        val id: Long,
        val shell: TermuxSession,
        val promptId: String,
        var name: String,
        var ready: Boolean = false,
        var editingShellLine: Boolean = false,
        var exited: Boolean = false,
        var pendingDirectory: String? = null,
        var cachedFgShell: Boolean = false,
        var fgShellCheckedAtMs: Long = 0L,
    ) {
        val terminal: TerminalSession get() = shell.terminalSession
    }

    private val binder = LocalBinder()
    private val sessions = linkedMapOf<Long, Session>()
    private val mutableState = MutableStateFlow(SharedTerminalState())
    val state = mutableState.asStateFlow()
    private var activeId = 0L
    private var nextId = 1L
    private var inForeground = false
    private var attachedSurface: LiveTerminalSurface? = null

    private val sessionClient = object : TermuxTerminalSessionClientBase() {
        override fun onTextChanged(changedSession: TerminalSession) {
            attachedSurface?.screenChanged(changedSession)
        }

        override fun onTitleChanged(changedSession: TerminalSession) {
            val session = sessions.values.firstOrNull { it.terminal === changedSession } ?: return
            val marker = "${session.promptId}:${changedSession.pid}:"
            if (changedSession.title?.startsWith(marker) == true) {
                session.fgShellCheckedAtMs = 0L
                session.ready = !session.editingShellLine
                val requested = session.pendingDirectory
                session.pendingDirectory = null
                if (requested != null && canonicalPath(changedSession.cwd) != requested) {
                    updateState("未能切换到所选目录。")
                } else {
                    updateState()
                }
            }
        }

        override fun onSessionFinished(finishedSession: TerminalSession) {
            val session = sessions.values.firstOrNull { it.terminal === finishedSession } ?: return
            session.fgShellCheckedAtMs = 0L
            session.ready = false
            session.exited = true
            session.shell.finish()
            updateState()
            refreshForegroundNotification()
        }

        override fun onCopyTextToClipboard(session: TerminalSession, text: String) {
            val clipboard = getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(ClipData.newPlainText("Termux-X", text))
        }

        override fun onPasteTextFromClipboard(session: TerminalSession) {
            val id = sessions.values.firstOrNull { it.terminal === session }?.id ?: return
            paste(id)
        }

        override fun onColorsChanged(changedSession: TerminalSession) {
            attachedSurface?.screenChanged(changedSession)
        }
    }

    override fun onBind(intent: Intent): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP_ACTION) {
            closeAll()
            stopForeground(STOP_FOREGROUND_REMOVE)
            inForeground = false
            stopSelf()
        } else {
            startForeground(NOTIFICATION_ID, notification())
            inForeground = true
        }
        return START_NOT_STICKY
    }

    fun ensureSession() {
        if (sessions.isEmpty()) createSession()
    }

    fun createSession() {
        val unavailable = SharedTermuxEnvironment.unavailableReason(this)
        if (unavailable != null) {
            updateState(unavailable)
            return
        }

        val id = nextId++
        val name = TerminalSessionState.DEFAULT_SESSION_NAME
        val promptId = "Termux-X-${UUID.randomUUID()}"
        val environment = object : TermuxShellEnvironmentClient() {
            override fun buildEnvironment(context: Context, isFailSafe: Boolean, workingDirectory: String?): Array<String> {
                val environment = super.buildEnvironment(context, isFailSafe, workingDirectory)
                // Bash honors this in the inherited environment. If startup files replace it, directory
                // switching stays disabled. A child interactive shell cannot mark its parent as ready.
                val prompt = "PROMPT_COMMAND=printf '\\033]2;$promptId:%s:%s\\007' \"\$BASHPID\" \"\$EPOCHREALTIME\""
                return environment + prompt
            }
        }

        val shell = TermuxSession.execute(
            this,
            ExecutionCommand(
                id.toInt(), null, null, null, SharedTermuxEnvironment.home.absolutePath, false, false,
            ),
            sessionClient,
            null,
            environment,
            name,
            false,
        )
        if (shell == null) {
            updateState("无法创建 Termux 会话，请检查原版运行环境。")
            return
        }

        if (!inForeground) {
            ContextCompat.startForegroundService(this, Intent(this, javaClass))
        }
        sessions[id] = Session(id, shell, promptId, name)
        activeId = id
        updateState()
        refreshForegroundNotification()
    }

    fun select(id: Long) {
        if (id !in sessions) return
        activeId = id
        updateState()
    }

    fun rename(id: Long, name: String) {
        sessions[id]?.name = name
        updateState()
    }

    fun close(id: Long) {
        val session = sessions.remove(id) ?: return
        if (!session.exited && session.terminal.pid > 0) session.shell.killIfExecuting(this, false)
        if (activeId == id) activeId = sessions.keys.lastOrNull() ?: 0L
        updateState()
        refreshForegroundNotification()
    }

    fun markInput(id: Long, commandBoundary: Boolean = false) {
        val session = sessions[id] ?: return
        if (commandBoundary) {
            session.editingShellLine = false
            session.fgShellCheckedAtMs = 0L
        } else if (!session.editingShellLine && isForegroundShellCached(session)) {
            session.editingShellLine = true
        }
        if (session.ready) {
            session.ready = false
            updateState()
        }
    }

    fun paste(id: Long) {
        val terminal = sessions[id]?.takeUnless { it.exited }?.terminal ?: return
        val clipboard = getSystemService(ClipboardManager::class.java)
        val text = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)
            ?.coerceToText(this)?.toString()?.takeIf { it.isNotEmpty() } ?: return
        markInput(id)
        terminal.emulator?.paste(text)
    }

    fun changeDirectory(id: Long, directory: File): Boolean {
        val session = sessions[id] ?: return false
        if (id != activeId || !canChangeDirectory(session) || !directory.isDirectory) return false
        val target = canonicalPath(directory.absolutePath) ?: return false
        val quotedPath = buildString {
            append("$'")
            for (character in directory.absolutePath) {
                when {
                    character == '\\' || character == '\'' -> {
                        append('\\')
                        append(character)
                    }
                    character.code < 32 || character.code == 127 -> {
                        append("\\x")
                        append(character.code.toString(16).padStart(2, '0'))
                    }
                    else -> append(character)
                }
            }
            append('\'')
        }
        session.pendingDirectory = target
        markInput(id, commandBoundary = true)
        session.terminal.write("builtin cd -- $quotedPath\r")
        return true
    }

    fun terminal(id: Long): TerminalSession? = sessions[id]?.terminal

    fun attach(surface: LiveTerminalSurface) {
        attachedSurface = surface
    }

    fun detach(surface: LiveTerminalSurface) {
        if (attachedSurface === surface) attachedSurface = null
    }

    override fun onDestroy() {
        closeAll()
        super.onDestroy()
    }

    private fun closeAll() {
        sessions.keys.toList().forEach(::close)
    }

    private fun canChangeDirectory(session: Session): Boolean =
        session.ready && !session.exited && session.terminal.emulator?.isAlternateBufferActive == false &&
            isForegroundShell(session.terminal.pid)

    private fun isForegroundShellCached(session: Session): Boolean {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - session.fgShellCheckedAtMs < FG_SHELL_CACHE_TTL_MS) {
            return session.cachedFgShell
        }
        val result = isForegroundShell(session.terminal.pid)
        session.cachedFgShell = result
        session.fgShellCheckedAtMs = now
        return result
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

    private fun refreshForegroundNotification() {
        if (!inForeground) return
        getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification())
    }

    private fun canonicalPath(path: String?): String? =
        path?.let { runCatching { File(it).canonicalPath }.getOrNull() }

    private fun updateState(error: String? = null) {
        mutableState.value = SharedTerminalState(
            sessions = sessions.values.map {
                TerminalSessionState(
                    id = it.id,
                    name = it.name,
                    workingDir = it.terminal.cwd.orEmpty(),
                    lines = emptyList(),
                )
            },
            activeId = activeId,
            canChangeDirectory = sessions[activeId]?.let(::canChangeDirectory) == true,
            error = error,
        )
    }

    private fun notification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Termux-X 会话", NotificationManager.IMPORTANCE_LOW),
            )
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, SharedTerminalService::class.java).setAction(STOP_ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val activeCount = sessions.values.count { !it.exited }
        val subtitle = if (activeCount > 0) "运行中会话：$activeCount" else "终端会话"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Termux-X")
            .setContentText(subtitle)
            .setContentIntent(open)
            .addAction(0, "结束 Termux-X 会话", stop)
            .setOngoing(true)
            .build()
    }

    private companion object {
        const val CHANNEL_ID = "termux-x.sessions"
        const val NOTIFICATION_ID = 1
        const val STOP_ACTION = "com.termux.x.action.STOP_TERMINAL"
        const val FG_SHELL_CACHE_TTL_MS = 250L
    }
}
