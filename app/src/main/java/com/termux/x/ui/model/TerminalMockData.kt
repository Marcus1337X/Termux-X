package com.termux.x.ui.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.termux.x.ui.theme.LeafGreenDarkColors

enum class TerminalTone {
    Primary,
    Secondary,
    Command,
}

fun TerminalTone.toColor(): Color = when (this) {
    TerminalTone.Primary -> LeafGreenDarkColors.TextPrimary
    TerminalTone.Secondary -> LeafGreenDarkColors.TextSecondary
    TerminalTone.Command -> LeafGreenDarkColors.CommandHighlight
}

@Immutable
data class TerminalSegment(
    val text: String,
    val tone: TerminalTone = TerminalTone.Primary,
)

@Immutable
data class TerminalLine(
    val id: Long,
    val annotatedText: AnnotatedString? = null,
)

private fun buildTerminalAnnotated(vararg segments: TerminalSegment): AnnotatedString =
    buildAnnotatedString {
        for (segment in segments) {
            withStyle(style = SpanStyle(color = segment.tone.toColor())) {
                append(segment.text)
            }
        }
    }

object TerminalMockData {

    fun initialWelcomeLines(): List<TerminalLine> {
        var nextId = 1L
        fun line(vararg segments: TerminalSegment) =
            TerminalLine(id = nextId++, annotatedText = buildTerminalAnnotated(*segments))

        fun plain(text: String, tone: TerminalTone = TerminalTone.Primary) =
            line(TerminalSegment(text, tone))

        fun blank() = TerminalLine(id = nextId++)

        return listOf(
            plain("Welcome to Termux!"),
            blank(),
            plain("Docs:        https://termux.dev/docs"),
            plain("Donate:      https://termux.dev/donate"),
            plain("Community:   https://termux.dev/community"),
            blank(),
            plain("Working with packages:"),
            blank(),
            line(
                TerminalSegment("  - Search:   "),
                TerminalSegment("pkg search <query>", TerminalTone.Command),
            ),
            line(
                TerminalSegment("  - Install:  "),
                TerminalSegment("pkg install <package>", TerminalTone.Command),
            ),
            line(
                TerminalSegment("  - Upgrade:  "),
                TerminalSegment("pkg upgrade", TerminalTone.Command),
            ),
            blank(),
            plain("Subscribing to additional repositories:"),
            blank(),
            line(
                TerminalSegment("  - Root:     "),
                TerminalSegment("pkg install root-repo", TerminalTone.Command),
            ),
            line(
                TerminalSegment("  - X11:      "),
                TerminalSegment("pkg install x11-repo", TerminalTone.Command),
            ),
            blank(),
            plain("For fixing any repository issues,"),
            plain("try 'termux-change-repo' command."),
            blank(),
            plain("Report issues at https://termux.dev/issues"),
            blank(),
        )
    }

    /**
     * 文件工具「终端」操作进入指定目录后的标准输出行（复刻 08-终端.png：$ pwd + 真实绝对路径）。
     */
    fun directoryJumpLines(
        targetRealPath: String,
        startId: Long,
    ): List<TerminalLine> = listOf(
        TerminalLine(
            id = startId,
            annotatedText = buildTerminalAnnotated(
                TerminalSegment("$ "),
                TerminalSegment("pwd", TerminalTone.Command),
            ),
        ),
        TerminalLine(
            id = startId + 1,
            annotatedText = buildTerminalAnnotated(
                TerminalSegment(targetRealPath),
            ),
        ),
    )

    /**
     * 静态 UI 模拟输出：仅用于演示界面交互，不含真实终端业务逻辑。
     */
    fun simulateCommand(
        rawCommand: String,
        startId: Long,
        columns: Int,
        rows: Int,
        workingDir: String = FileToolMockData.REAL_HOME_PATH,
    ): List<TerminalLine>? {
        val cmd = rawCommand.trim()
        if (cmd.equals("clear", ignoreCase = true)) {
            return null
        }

        var id = startId
        fun line(vararg segments: TerminalSegment) =
            TerminalLine(id = id++, annotatedText = buildTerminalAnnotated(*segments))

        fun blank() = TerminalLine(id = id++)

        val result = mutableListOf<TerminalLine>()
        result += line(
            TerminalSegment("$ "),
            TerminalSegment(cmd, TerminalTone.Command),
        )

        when {
            cmd.isEmpty() -> Unit
            cmd == "tput cols" -> {
                result += line(TerminalSegment(columns.toString()))
            }
            cmd == "tput lines" -> {
                result += line(TerminalSegment(rows.toString()))
            }
            cmd == "stty size" -> {
                result += line(TerminalSegment("$rows $columns"))
            }
            cmd == "help" -> {
                result += line(TerminalSegment("Preview mode commands:", TerminalTone.Secondary))
                result += line(
                    TerminalSegment("  "),
                    TerminalSegment("tput cols", TerminalTone.Command),
                    TerminalSegment("  Show current terminal columns ($columns)"),
                )
                result += line(
                    TerminalSegment("  "),
                    TerminalSegment("stty size", TerminalTone.Command),
                    TerminalSegment("  Show terminal rows and cols ($rows $columns)"),
                )
                result += line(
                    TerminalSegment("  "),
                    TerminalSegment("ls", TerminalTone.Command),
                    TerminalSegment("         List mock directory"),
                )
                result += line(
                    TerminalSegment("  "),
                    TerminalSegment("uname -a", TerminalTone.Command),
                    TerminalSegment("   Show mock system info"),
                )
                result += line(
                    TerminalSegment("  "),
                    TerminalSegment("pkg", TerminalTone.Command),
                    TerminalSegment("        Package manager preview"),
                )
                result += line(
                    TerminalSegment("  "),
                    TerminalSegment("clear", TerminalTone.Command),
                    TerminalSegment("      Reset welcome screen"),
                )
            }
            cmd == "ls" || cmd.startsWith("ls ") -> {
                result += line(
                    TerminalSegment("downloads  projects  storage  "),
                    TerminalSegment("termux.properties", TerminalTone.Secondary),
                )
            }
            cmd == "pwd" -> {
                result += line(TerminalSegment(workingDir))
            }
            cmd == "whoami" -> {
                result += line(TerminalSegment("u0_a206"))
            }
            cmd.startsWith("uname") -> {
                result += line(TerminalSegment("Linux localhost 6.1.0-android aarch64 Android"))
            }
            cmd.startsWith("pkg") -> {
                result += line(TerminalSegment("Checking availability of current mirror:", TerminalTone.Secondary))
                result += line(TerminalSegment("[*] https://packages-cf.termux.dev/apt/termux-main: ok"))
                result += line(TerminalSegment("UI preview mode: package actions are mocked.", TerminalTone.Secondary))
            }
            else -> {
                result += line(
                    TerminalSegment("mock: executed '", TerminalTone.Secondary),
                    TerminalSegment(cmd, TerminalTone.Primary),
                    TerminalSegment("' (UI preview only)", TerminalTone.Secondary),
                )
            }
        }
        result += blank()
        return result
    }
}
