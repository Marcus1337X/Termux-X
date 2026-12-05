package com.termux.x.ui.model

import androidx.compose.ui.graphics.Color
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

data class TerminalSegment(
    val text: String,
    val tone: TerminalTone = TerminalTone.Primary,
)

data class TerminalLine(
    val id: Long,
    val segments: List<TerminalSegment> = emptyList(),
    val spacerHeightRatio: Float = 0f,
) {
    val isSpacer: Boolean get() = segments.isEmpty() && spacerHeightRatio > 0f
}

object TerminalMockData {

    fun initialWelcomeLines(): List<TerminalLine> {
        var nextId = 1L
        fun line(vararg segments: TerminalSegment) =
            TerminalLine(id = nextId++, segments = segments.toList())

        fun plain(text: String, tone: TerminalTone = TerminalTone.Primary) =
            line(TerminalSegment(text, tone))

        fun gap(ratio: Float = 1.0f) =
            TerminalLine(id = nextId++, spacerHeightRatio = ratio)

        return listOf(
            plain("Welcome to Termux!"),
            gap(1.1f),
            plain("Docs:        https://termux.dev/docs"),
            plain("Donate:      https://termux.dev/donate"),
            plain("Community:   https://termux.dev/community"),
            gap(1.1f),
            plain("Working with packages:"),
            gap(0.65f),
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
            gap(1.1f),
            plain("Subscribing to additional repositories:"),
            gap(0.65f),
            line(
                TerminalSegment("  - Root:     "),
                TerminalSegment("pkg install root-repo", TerminalTone.Command),
            ),
            line(
                TerminalSegment("  - X11:      "),
                TerminalSegment("pkg install x11-repo", TerminalTone.Command),
            ),
            gap(1.1f),
            plain("For fixing any repository issues,"),
            plain("try 'termux-change-repo' command."),
            gap(1.1f),
            plain("Report issues at https://termux.dev/issues"),
        )
    }

    /**
     * 静态 UI 模拟输出：仅用于演示界面交互，不含真实终端业务逻辑。
     */
    fun simulateCommand(rawCommand: String, startId: Long): List<TerminalLine>? {
        val cmd = rawCommand.trim()
        if (cmd.equals("clear", ignoreCase = true)) {
            return null
        }

        var id = startId
        fun line(vararg segments: TerminalSegment) =
            TerminalLine(id = id++, segments = segments.toList())

        fun gap(ratio: Float = 0.7f) =
            TerminalLine(id = id++, spacerHeightRatio = ratio)

        val result = mutableListOf<TerminalLine>()
        result += gap(0.85f)
        result += line(
            TerminalSegment("$ "),
            TerminalSegment(cmd, TerminalTone.Command),
        )

        when {
            cmd.isEmpty() -> Unit
            cmd == "help" -> {
                result += line(TerminalSegment("Preview mode commands:", TerminalTone.Secondary))
                result += line(
                    TerminalSegment("  "),
                    TerminalSegment("ls", TerminalTone.Command),
                    TerminalSegment("        List mock directory"),
                )
                result += line(
                    TerminalSegment("  "),
                    TerminalSegment("uname -a", TerminalTone.Command),
                    TerminalSegment("  Show mock system info"),
                )
                result += line(
                    TerminalSegment("  "),
                    TerminalSegment("pkg", TerminalTone.Command),
                    TerminalSegment("       Package manager preview"),
                )
                result += line(
                    TerminalSegment("  "),
                    TerminalSegment("clear", TerminalTone.Command),
                    TerminalSegment("     Reset welcome screen"),
                )
            }
            cmd == "ls" || cmd.startsWith("ls ") -> {
                result += line(
                    TerminalSegment("downloads  projects  storage  "),
                    TerminalSegment("termux.properties", TerminalTone.Secondary),
                )
            }
            cmd == "pwd" -> {
                result += line(TerminalSegment("/data/data/com.termux/files/home"))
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
        return result
    }
}
