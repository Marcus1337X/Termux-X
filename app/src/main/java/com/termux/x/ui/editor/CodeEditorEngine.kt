package com.termux.x.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.termux.x.ui.theme.LeafGreenDarkColors
import java.util.Locale

enum class CodeLanguage(val displayName: String) {
    Kotlin("Kotlin"),
    Python("Python"),
    JavaScript("JS / TS"),
    Shell("Shell"),
    Json("JSON"),
    Html("HTML / XML"),
    Css("CSS"),
    Markdown("Markdown"),
    CLike("C / Java / Go"),
    Plain("纯文本"),
}

enum class EditorPreviewKind {
    None,
    Markdown,
    Html,
    JavaScript,
}

/**
 * 严格遵循 ui/Tokyo_Night_Color_Palette.md 的 12 色语法高亮色板。
 */
object EditorSyntaxPalette {
    val Keyword = Color(0xFFBB9AF7)        // 特殊强调：关键字
    val StringLiteral = Color(0xFF9ECE6A)  // 成功颜色：字符串
    val Number = Color(0xFFE0AF68)         // 警告颜色：数字 / 常量 / 行内代码
    val Comment = Color(0xFF565F89)        // 弱化文字：注释
    val TypeOrTag = Color(0xFFE0AF68)      // 警告颜色：类型 / HTML标签 / MD加粗
    val Property = Color(0xFF7AA2F7)       // 主题副色：属性 / 函数 / 链接
    val Punctuation = Color(0xFFA9B1D6)    // 次级文字：操作符 / 标点
    val SearchMatchBg = Color(0x4D7AA2F7)  // 主题副色 30%：普通查找命中背景
    val SearchActiveBg = Color(0xCC7AA2F7) // 主题副色 80%：当前查找命中背景
    val SearchActiveText = Color(0xFF1A1B26)
    val BracketMatchBg = Color(0x477AA2F7) // 配对括号高亮底色
    val SelectionMatchBg = Color(0x337AA2F7) // 选中同词高亮底色
    val FoldEllipsisColor = Color(0xFFBB9AF7) // 折叠提示符颜色
    val RainbowBrackets = listOf(
        Color(0xFFE0AF68), // 暖金
        Color(0xFFBB9AF7), // 柔紫
        Color(0xFF7AA2F7), // 主题蓝
        Color(0xFF9ECE6A), // 翠绿
    )
}

data class EditorSearchOptions(
    val caseSensitive: Boolean = false,
    val wholeWord: Boolean = false,
    val regex: Boolean = false,
)

object CodeLanguageDetector {
    fun detect(fileName: String): CodeLanguage {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when (ext) {
            "kt", "kts" -> CodeLanguage.Kotlin
            "py", "pyw" -> CodeLanguage.Python
            "js", "mjs", "cjs", "ts", "tsx", "jsx" -> CodeLanguage.JavaScript
            "sh", "bash", "zsh", "fish", "env", "conf", "info" -> CodeLanguage.Shell
            "json", "jsonc" -> CodeLanguage.Json
            "html", "htm", "xml", "svg" -> CodeLanguage.Html
            "css", "scss", "less" -> CodeLanguage.Css
            "md", "markdown" -> CodeLanguage.Markdown
            "c", "h", "cpp", "hpp", "cc", "java", "go", "rs", "dart", "swift", "gradle" -> CodeLanguage.CLike
            else -> CodeLanguage.Plain
        }
    }

    fun previewKind(fileName: String): EditorPreviewKind {
        return when (fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
            "md", "markdown" -> EditorPreviewKind.Markdown
            "html", "htm" -> EditorPreviewKind.Html
            "js", "mjs" -> EditorPreviewKind.JavaScript
            else -> EditorPreviewKind.None
        }
    }
}

private val KOTLIN_KEYWORDS = setOf(
    "package", "import", "class", "interface", "object", "fun", "val", "var",
    "if", "else", "when", "for", "while", "do", "return", "break", "continue",
    "try", "catch", "finally", "throw", "in", "is", "as", "null", "true", "false",
    "private", "public", "internal", "protected", "override", "open", "data",
    "enum", "sealed", "companion", "suspend", "inline", "const", "this", "super",
)

private val PYTHON_KEYWORDS = setOf(
    "def", "class", "import", "from", "as", "if", "elif", "else", "for", "while",
    "in", "not", "and", "or", "is", "return", "yield", "break", "continue", "pass",
    "try", "except", "finally", "raise", "with", "lambda", "True", "False", "None",
    "async", "await", "global", "nonlocal", "del", "assert",
)

private val JS_KEYWORDS = setOf(
    "const", "let", "var", "function", "return", "if", "else", "switch", "case",
    "default", "for", "while", "do", "break", "continue", "try", "catch", "finally",
    "throw", "new", "class", "extends", "super", "this", "import", "export", "from",
    "async", "await", "typeof", "instanceof", "true", "false", "null", "undefined",
    "interface", "type", "enum", "public", "private", "readonly",
)

private val SHELL_KEYWORDS = setOf(
    "if", "then", "else", "elif", "fi", "for", "do", "done", "while", "until",
    "case", "esac", "in", "function", "return", "exit", "export", "local", "set",
    "echo", "cd", "pwd", "ls", "cat", "grep", "awk", "sed", "chmod", "chown",
    "mkdir", "rm", "cp", "mv", "pkg", "apt", "git", "python", "python3", "node",
)

private val CLIKE_KEYWORDS = setOf(
    "int", "long", "float", "double", "char", "void", "bool", "boolean", "string",
    "struct", "class", "enum", "interface", "public", "private", "protected", "static",
    "final", "const", "return", "if", "else", "switch", "case", "for", "while", "do",
    "break", "continue", "try", "catch", "throw", "new", "import", "package", "func",
    "fn", "let", "mut", "pub", "impl", "match", "true", "false", "null", "nullptr",
)

private val CSS_KEYWORDS = setOf(
    "color", "background", "margin", "padding", "border", "display", "flex", "grid",
    "width", "height", "position", "top", "left", "right", "bottom", "font", "radius",
    "align", "justify", "overflow", "solid", "none", "auto", "important", "media",
)

fun keywordsForLanguage(language: CodeLanguage): Set<String> = when (language) {
    CodeLanguage.Kotlin -> KOTLIN_KEYWORDS
    CodeLanguage.Python -> PYTHON_KEYWORDS
    CodeLanguage.JavaScript -> JS_KEYWORDS
    CodeLanguage.Shell -> SHELL_KEYWORDS
    CodeLanguage.CLike -> CLIKE_KEYWORDS
    CodeLanguage.Css -> CSS_KEYWORDS
    CodeLanguage.Json -> setOf("true", "false", "null")
    else -> emptySet()
}

/**
 * 纯线性单遍词法高亮器（无复杂正则回溯，保证编辑帧率丝滑）。
 */
object CodeSyntaxHighlighter {
    private const val MAX_HIGHLIGHT_CHARS = 120_000
    private const val COUNT_LIMIT = 999
    private const val BRACKET_SCAN_LIMIT = 24_000

    private fun isWordChar(c: Char): Boolean = c.isLetterOrDigit() || c == '_'

    /**
     * 复刻 Lightnote searchBar.js：支持区分大小写 / 全词匹配 / 正则表达式，
     * 命中上限 COUNT_LIMIT = 999 避免超大文件阻塞。
     */
    fun findMatches(
        text: String,
        query: String,
        options: EditorSearchOptions = EditorSearchOptions(),
    ): List<IntRange> {
        if (query.isEmpty() || text.isEmpty()) return emptyList()
        val results = mutableListOf<IntRange>()
        if (options.regex) {
            val regex = runCatching {
                val pattern = if (options.wholeWord) "\\b(?:$query)\\b" else query
                val opts = if (options.caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
                Regex(pattern, opts)
            }.getOrNull() ?: return emptyList()
            var match = regex.find(text, 0)
            while (match != null) {
                val range = match.range
                if (!range.isEmpty()) {
                    results += range
                    if (results.size >= COUNT_LIMIT) break
                }
                val nextIndex = if (range.isEmpty()) match.range.first + 1 else range.last + 1
                if (nextIndex > text.length) break
                match = regex.find(text, nextIndex)
            }
            return results
        }

        var startIndex = 0
        val ignoreCase = !options.caseSensitive
        while (startIndex <= text.length - query.length) {
            val found = text.indexOf(query, startIndex = startIndex, ignoreCase = ignoreCase)
            if (found < 0) break
            val endExclusive = found + query.length
            val wholeOk = if (!options.wholeWord) {
                true
            } else {
                val leftOk = found == 0 || !isWordChar(text[found - 1])
                val rightOk = endExclusive >= text.length || !isWordChar(text[endExclusive])
                leftOk && rightOk
            }
            if (wholeOk) {
                results += found until endExclusive
                if (results.size >= COUNT_LIMIT) break
            }
            startIndex = found + if (wholeOk) query.length.coerceAtLeast(1) else 1
        }
        return results
    }

    fun replaceMatchAt(
        text: String,
        range: IntRange,
        replacement: String,
        options: EditorSearchOptions,
        query: String,
    ): Pair<String, Int> {
        if (range.first < 0 || range.last >= text.length || range.first > range.last) {
            return text to range.first.coerceIn(0, text.length)
        }
        val actualReplacement = if (options.regex) {
            runCatching {
                val opts = if (options.caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
                val regex = Regex(query, opts)
                val snippet = text.substring(range.first, range.last + 1)
                regex.replaceFirst(snippet, replacement)
            }.getOrElse { replacement }
        } else {
            replacement
        }
        val updated = text.substring(0, range.first) + actualReplacement + text.substring(range.last + 1)
        return updated to (range.first + actualReplacement.length)
    }

    fun replaceAllMatches(
        text: String,
        matches: List<IntRange>,
        replacement: String,
        options: EditorSearchOptions,
        query: String,
    ): String {
        if (matches.isEmpty()) return text
        if (options.regex) {
            return runCatching {
                val pattern = if (options.wholeWord) "\\b(?:$query)\\b" else query
                val opts = if (options.caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
                Regex(pattern, opts).replace(text, replacement)
            }.getOrElse { text }
        }
        val sb = StringBuilder(text.length)
        var cursor = 0
        for (range in matches) {
            if (range.first < cursor || range.last >= text.length) continue
            sb.append(text, cursor, range.first)
            sb.append(replacement)
            cursor = range.last + 1
        }
        sb.append(text, cursor, text.length)
        return sb.toString()
    }

    /**
     * 查找光标左右邻近括号的匹配对（复刻 CodeMirror bracketMatching）。
     */
    fun findMatchingBracketPair(text: String, cursorOffset: Int): Pair<Int, Int>? {
        if (text.isEmpty()) return null
        val candidates = intArrayOf(cursorOffset, cursorOffset - 1)
        for (pos in candidates) {
            if (pos !in text.indices) continue
            val ch = text[pos]
            val pair = when (ch) {
                '(' -> scanBracketForward(text, pos, '(', ')')
                '[' -> scanBracketForward(text, pos, '[', ']')
                '{' -> scanBracketForward(text, pos, '{', '}')
                ')' -> scanBracketBackward(text, pos, '(', ')')
                ']' -> scanBracketBackward(text, pos, '[', ']')
                '}' -> scanBracketBackward(text, pos, '{', '}')
                else -> null
            }
            if (pair != null) return pair
        }
        return null
    }

    private fun scanBracketForward(text: String, start: Int, open: Char, close: Char): Pair<Int, Int>? {
        val limit = (start + BRACKET_SCAN_LIMIT).coerceAtMost(text.length)
        var depth = 0
        for (i in start until limit) {
            when (text[i]) {
                open -> depth++
                close -> {
                    depth--
                    if (depth == 0) return start to i
                }
            }
        }
        return null
    }

    private fun scanBracketBackward(text: String, start: Int, open: Char, close: Char): Pair<Int, Int>? {
        val limit = (start - BRACKET_SCAN_LIMIT).coerceAtLeast(0)
        var depth = 0
        for (i in start downTo limit) {
            when (text[i]) {
                close -> depth++
                open -> {
                    depth--
                    if (depth == 0) return i to start
                }
            }
        }
        return null
    }

    /**
     * 选中单个标识符/短词时高亮文档内其它全部同词出现（复刻 highlightSelectionMatches）。
     */
    fun findSelectionMatches(text: String, selection: TextRange): List<IntRange> {
        if (selection.collapsed) return emptyList()
        val start = selection.min.coerceIn(0, text.length)
        val end = selection.max.coerceIn(start, text.length)
        val len = end - start
        if (len !in 2..64) return emptyList()
        val token = text.substring(start, end)
        if (token.any { it == '\n' || it == '\r' } || token.isBlank()) return emptyList()
        val trimmed = token.trim()
        if (trimmed.length < 2) return emptyList()

        val results = mutableListOf<IntRange>()
        var idx = 0
        val limit = text.length.coerceAtMost(MAX_HIGHLIGHT_CHARS)
        while (idx <= limit - trimmed.length) {
            val found = text.indexOf(trimmed, startIndex = idx, ignoreCase = false)
            if (found < 0 || found >= limit) break
            if (found != start || found + trimmed.length != end) {
                results += found until (found + trimmed.length)
                if (results.size >= 200) break
            }
            idx = found + trimmed.length
        }
        return results
    }

    /**
     * 第一层：纯文本基础语法高亮 + 彩虹括号（仅随文本/语言/彩虹括号开关变化重算）。
     */
    fun highlightBase(
        text: String,
        language: CodeLanguage,
        rainbowBrackets: Boolean = true,
    ): AnnotatedString {
        if (text.isEmpty()) return AnnotatedString("")
        return buildAnnotatedString {
            append(text)
            if (text.length <= MAX_HIGHLIGHT_CHARS && language != CodeLanguage.Plain) {
                when (language) {
                    CodeLanguage.Markdown -> highlightMarkdown(text)
                    CodeLanguage.Html -> highlightHtml(text)
                    CodeLanguage.Json -> highlightJson(text)
                    else -> highlightCode(text, language)
                }
            }
            if (rainbowBrackets && text.length <= MAX_HIGHLIGHT_CHARS) {
                applyRainbowBrackets(text, language)
            }
            // 高亮折叠标记 ⋯
            var markerIdx = text.indexOf(EditorFoldEngine.FOLD_MARKER)
            while (markerIdx >= 0) {
                addStyle(
                    SpanStyle(
                        color = EditorSyntaxPalette.FoldEllipsisColor,
                        fontWeight = FontWeight.Bold,
                    ),
                    markerIdx,
                    markerIdx + EditorFoldEngine.FOLD_MARKER.length,
                )
                markerIdx = text.indexOf(EditorFoldEngine.FOLD_MARKER, markerIdx + EditorFoldEngine.FOLD_MARKER.length)
            }
        }
    }

    /**
     * 第二层：在缓存的基础语法高亮上以 O(k) 叠加搜索命中、括号配对和同词高亮，移动光标绝不重跑词法扫描。
     */
    fun overlayDecorations(
        base: AnnotatedString,
        searchMatches: List<IntRange> = emptyList(),
        activeMatchIndex: Int = -1,
        matchedBrackets: Pair<Int, Int>? = null,
        selectionMatches: List<IntRange> = emptyList(),
    ): AnnotatedString {
        if (searchMatches.isEmpty() && matchedBrackets == null && selectionMatches.isEmpty()) {
            return base
        }
        val len = base.length
        return buildAnnotatedString {
            append(base)
            for (range in selectionMatches) {
                val s = range.first.coerceIn(0, len)
                val e = (range.last + 1).coerceIn(s, len)
                if (e > s) {
                    addStyle(SpanStyle(background = EditorSyntaxPalette.SelectionMatchBg), s, e)
                }
            }
            if (matchedBrackets != null) {
                val (a, b) = matchedBrackets
                if (a in 0 until len) {
                    addStyle(
                        SpanStyle(
                            background = EditorSyntaxPalette.BracketMatchBg,
                            fontWeight = FontWeight.Bold,
                        ),
                        a,
                        a + 1,
                    )
                }
                if (b in 0 until len) {
                    addStyle(
                        SpanStyle(
                            background = EditorSyntaxPalette.BracketMatchBg,
                            fontWeight = FontWeight.Bold,
                        ),
                        b,
                        b + 1,
                    )
                }
            }
            for (i in searchMatches.indices) {
                val range = searchMatches[i]
                val start = range.first.coerceIn(0, len)
                val end = (range.last + 1).coerceIn(start, len)
                if (end > start) {
                    if (i == activeMatchIndex) {
                        addStyle(
                            SpanStyle(
                                background = EditorSyntaxPalette.SearchActiveBg,
                                color = EditorSyntaxPalette.SearchActiveText,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            start,
                            end,
                        )
                    } else {
                        addStyle(
                            SpanStyle(background = EditorSyntaxPalette.SearchMatchBg),
                            start,
                            end,
                        )
                    }
                }
            }
        }
    }

    /**
     * 复刻 Lightnote src/cm/rainbowBrackets.ts：跳过字符串与注释，按括号嵌套深度循环着四色。
     */
    private fun AnnotatedString.Builder.applyRainbowBrackets(text: String, language: CodeLanguage) {
        val colors = EditorSyntaxPalette.RainbowBrackets
        if (colors.isEmpty()) return
        val hasHashComment = language == CodeLanguage.Python || language == CodeLanguage.Shell
        val hasSlashComment = language != CodeLanguage.Python && language != CodeLanguage.Shell &&
            language != CodeLanguage.Markdown && language != CodeLanguage.Html
        val stack = ArrayList<Pair<Char, Int>>(16)
        val len = text.length
        var i = 0
        while (i < len) {
            val c = text[i]
            if (hasHashComment && c == '#') {
                while (i < len && text[i] != '\n') i++
                continue
            }
            if (hasSlashComment && c == '/' && i + 1 < len && text[i + 1] == '/') {
                while (i < len && text[i] != '\n') i++
                continue
            }
            if (hasSlashComment && c == '/' && i + 1 < len && text[i + 1] == '*') {
                i += 2
                while (i + 1 < len && !(text[i] == '*' && text[i + 1] == '/')) i++
                i = (i + 2).coerceAtMost(len)
                continue
            }
            if (c == '"' || c == '\'' || c == '`') {
                i++
                while (i < len && text[i] != c) {
                    if (text[i] == '\\' && i + 1 < len) i += 2 else i++
                }
                if (i < len) i++
                continue
            }
            when (c) {
                '(', '[', '{' -> {
                    val colorIndex = stack.size % colors.size
                    addStyle(SpanStyle(color = colors[colorIndex]), i, i + 1)
                    stack.add(c to colorIndex)
                }
                ')', ']', '}' -> {
                    val matchOpen = when (c) {
                        ')' -> '('
                        ']' -> '['
                        else -> '{'
                    }
                    for (k in stack.lastIndex downTo 0) {
                        if (stack[k].first == matchOpen) {
                            val colorIndex = stack[k].second
                            addStyle(SpanStyle(color = colors[colorIndex]), i, i + 1)
                            while (stack.size > k) stack.removeAt(stack.lastIndex)
                            break
                        }
                    }
                }
            }
            i++
        }
    }

    fun highlight(
        text: String,
        language: CodeLanguage,
        searchMatches: List<IntRange> = emptyList(),
        activeMatchIndex: Int = -1,
    ): AnnotatedString {
        val base = highlightBase(text, language, rainbowBrackets = true)
        return overlayDecorations(base, searchMatches = searchMatches, activeMatchIndex = activeMatchIndex)
    }

    private fun AnnotatedString.Builder.highlightCode(text: String, language: CodeLanguage) {
        val keywords = keywordsForLanguage(language)
        val hasHashComment = language == CodeLanguage.Python || language == CodeLanguage.Shell
        val hasSlashComment = language != CodeLanguage.Python && language != CodeLanguage.Shell
        val len = text.length
        var i = 0

        while (i < len) {
            val c = text[i]

            // 单行注释 (# 或 //)
            if (hasHashComment && c == '#') {
                val start = i
                while (i < len && text[i] != '\n') i++
                addStyle(SpanStyle(color = EditorSyntaxPalette.Comment), start, i)
                continue
            }
            if (hasSlashComment && c == '/' && i + 1 < len && text[i + 1] == '/') {
                val start = i
                while (i < len && text[i] != '\n') i++
                addStyle(SpanStyle(color = EditorSyntaxPalette.Comment), start, i)
                continue
            }
            // 多行注释 /* ... */
            if (hasSlashComment && c == '/' && i + 1 < len && text[i + 1] == '*') {
                val start = i
                i += 2
                while (i + 1 < len && !(text[i] == '*' && text[i + 1] == '/')) i++
                i = (i + 2).coerceAtMost(len)
                addStyle(SpanStyle(color = EditorSyntaxPalette.Comment), start, i)
                continue
            }

            // 三引号字符串 (Python / Kotlin)
            if ((c == '"' || c == '\'') && i + 2 < len && text[i + 1] == c && text[i + 2] == c) {
                val start = i
                i += 3
                while (i + 2 < len && !(text[i] == c && text[i + 1] == c && text[i + 2] == c)) i++
                i = (i + 3).coerceAtMost(len)
                addStyle(SpanStyle(color = EditorSyntaxPalette.StringLiteral), start, i)
                continue
            }

            // 普通字符串
            if (c == '"' || c == '\'' || c == '`') {
                val quote = c
                val start = i
                i++
                while (i < len) {
                    val ch = text[i]
                    if (ch == '\\' && i + 1 < len) {
                        i += 2
                        continue
                    }
                    if (ch == quote) {
                        i++
                        break
                    }
                    if (ch == '\n' && quote != '`') break
                    i++
                }
                addStyle(SpanStyle(color = EditorSyntaxPalette.StringLiteral), start, i)
                continue
            }

            // Shell 变量 $VAR
            if (language == CodeLanguage.Shell && c == '$') {
                val start = i
                i++
                if (i < len && text[i] == '{') {
                    while (i < len && text[i] != '}') i++
                    if (i < len) i++
                } else {
                    while (i < len && (text[i].isLetterOrDigit() || text[i] == '_')) i++
                }
                addStyle(SpanStyle(color = EditorSyntaxPalette.Number), start, i)
                continue
            }

            // 注解 @Composable 等
            if (c == '@' && i + 1 < len && text[i + 1].isLetter()) {
                val start = i
                i++
                while (i < len && (text[i].isLetterOrDigit() || text[i] == '_')) i++
                addStyle(SpanStyle(color = EditorSyntaxPalette.TypeOrTag), start, i)
                continue
            }

            // 数字
            if (c.isDigit() && (i == 0 || !text[i - 1].isLetterOrDigit() && text[i - 1] != '_')) {
                val start = i
                if (c == '0' && i + 1 < len && (text[i + 1] == 'x' || text[i + 1] == 'X')) {
                    i += 2
                    while (i < len && (text[i].isDigit() || text[i] in 'a'..'f' || text[i] in 'A'..'F' || text[i] == '_')) i++
                } else {
                    while (i < len && (text[i].isDigit() || text[i] == '.' || text[i] == '_' || text[i] == 'L' || text[i] == 'f')) i++
                }
                addStyle(SpanStyle(color = EditorSyntaxPalette.Number), start, i)
                continue
            }

            // 标识符与关键字
            if (c.isLetter() || c == '_') {
                val start = i
                while (i < len && (text[i].isLetterOrDigit() || text[i] == '_')) i++
                val word = text.substring(start, i)
                when {
                    word in keywords -> addStyle(
                        SpanStyle(color = EditorSyntaxPalette.Keyword, fontWeight = FontWeight.Medium),
                        start,
                        i,
                    )
                    word.first().isUpperCase() && word.any { it.isLowerCase() } -> addStyle(
                        SpanStyle(color = EditorSyntaxPalette.TypeOrTag),
                        start,
                        i,
                    )
                }
                continue
            }

            i++
        }
    }

    private fun AnnotatedString.Builder.highlightJson(text: String) {
        val len = text.length
        var i = 0
        while (i < len) {
            val c = text[i]
            if (c == '"') {
                val start = i
                i++
                while (i < len) {
                    if (text[i] == '\\' && i + 1 < len) {
                        i += 2
                        continue
                    }
                    if (text[i] == '"') {
                        i++
                        break
                    }
                    if (text[i] == '\n') break
                    i++
                }
                var look = i
                while (look < len && (text[look] == ' ' || text[look] == '\t')) look++
                val isKey = look < len && text[look] == ':'
                addStyle(
                    SpanStyle(
                        color = if (isKey) EditorSyntaxPalette.TypeOrTag else EditorSyntaxPalette.StringLiteral,
                    ),
                    start,
                    i,
                )
                continue
            }
            if (c.isDigit() || (c == '-' && i + 1 < len && text[i + 1].isDigit())) {
                val start = i
                i++
                while (i < len && (text[i].isDigit() || text[i] in ".eE+-")) i++
                addStyle(SpanStyle(color = EditorSyntaxPalette.Number), start, i)
                continue
            }
            if (c.isLetter()) {
                val start = i
                while (i < len && text[i].isLetter()) i++
                val word = text.substring(start, i)
                if (word == "true" || word == "false" || word == "null") {
                    addStyle(SpanStyle(color = EditorSyntaxPalette.Keyword), start, i)
                }
                continue
            }
            i++
        }
    }

    private fun AnnotatedString.Builder.highlightHtml(text: String) {
        val len = text.length
        var i = 0
        while (i < len) {
            if (text[i] == '<') {
                // HTML 注释 <!-- ... -->
                if (i + 3 < len && text.startsWith("<!--", i)) {
                    val start = i
                    val endIdx = text.indexOf("-->", i + 4)
                    i = if (endIdx >= 0) endIdx + 3 else len
                    addStyle(SpanStyle(color = EditorSyntaxPalette.Comment), start, i)
                    continue
                }
                val tagStart = i
                i++
                if (i < len && (text[i] == '/' || text[i] == '!')) i++
                val nameStart = i
                while (i < len && (text[i].isLetterOrDigit() || text[i] == '-' || text[i] == ':')) i++
                if (i > nameStart) {
                    addStyle(SpanStyle(color = EditorSyntaxPalette.TypeOrTag, fontWeight = FontWeight.Medium), tagStart, i)
                }
                while (i < len && text[i] != '>') {
                    val ch = text[i]
                    if (ch == '"' || ch == '\'') {
                        val s = i
                        i++
                        while (i < len && text[i] != ch) i++
                        if (i < len) i++
                        addStyle(SpanStyle(color = EditorSyntaxPalette.StringLiteral), s, i)
                    } else if (ch.isLetter()) {
                        val s = i
                        while (i < len && (text[i].isLetterOrDigit() || text[i] == '-' || text[i] == ':')) i++
                        addStyle(SpanStyle(color = EditorSyntaxPalette.Property), s, i)
                    } else {
                        i++
                    }
                }
                if (i < len && text[i] == '>') {
                    addStyle(SpanStyle(color = EditorSyntaxPalette.TypeOrTag), i, i + 1)
                    i++
                }
                continue
            }
            i++
        }
    }

    private fun AnnotatedString.Builder.highlightMarkdown(text: String) {
        val len = text.length
        var lineStart = 0
        var inCodeFence = false

        while (lineStart < len) {
            var lineEnd = text.indexOf('\n', lineStart)
            if (lineEnd < 0) lineEnd = len
            val trimmed = text.substring(lineStart, lineEnd).trimStart()

            if (trimmed.startsWith("```")) {
                inCodeFence = !inCodeFence
                addStyle(SpanStyle(color = EditorSyntaxPalette.Comment), lineStart, lineEnd)
            } else if (inCodeFence) {
                addStyle(SpanStyle(color = EditorSyntaxPalette.StringLiteral), lineStart, lineEnd)
            } else if (trimmed.startsWith("#")) {
                addStyle(
                    SpanStyle(color = EditorSyntaxPalette.Keyword, fontWeight = FontWeight.SemiBold),
                    lineStart,
                    lineEnd,
                )
            } else if (trimmed.startsWith(">")) {
                addStyle(
                    SpanStyle(color = EditorSyntaxPalette.Comment, fontStyle = FontStyle.Italic),
                    lineStart,
                    lineEnd,
                )
            } else {
                // 列表符与任务框高亮
                if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
                    val bulletIdx = text.indexOf(trimmed.first(), lineStart)
                    if (bulletIdx >= 0) {
                        addStyle(SpanStyle(color = EditorSyntaxPalette.Keyword), bulletIdx, bulletIdx + 1)
                    }
                }
                // 行内 `code` 和 **bold**
                var j = lineStart
                while (j < lineEnd) {
                    when {
                        text[j] == '`' -> {
                            val close = text.indexOf('`', j + 1)
                            if (close in (j + 1) until lineEnd) {
                                addStyle(SpanStyle(color = EditorSyntaxPalette.Number), j, close + 1)
                                j = close + 1
                            } else {
                                j++
                            }
                        }
                        j + 1 < lineEnd && text[j] == '*' && text[j + 1] == '*' -> {
                            val close = text.indexOf("**", j + 2)
                            if (close in (j + 2) until lineEnd) {
                                addStyle(
                                    SpanStyle(color = EditorSyntaxPalette.TypeOrTag, fontWeight = FontWeight.SemiBold),
                                    j,
                                    close + 2,
                                )
                                j = close + 2
                            } else {
                                j += 2
                            }
                        }
                        else -> j++
                    }
                }
            }
            lineStart = lineEnd + 1
        }
    }
}

/**
 * 持久化跨重组的基础词法高亮缓存：
 * 即使光标移动导致括号配对/搜索高亮重建 VisualTransformation，基础语法高亮绝不丢缓存重算。
 */
class SyntaxHighlightBaseCache {
    private var lastText: String? = null
    private var lastLanguage: CodeLanguage? = null
    private var lastRainbow: Boolean = false
    private var lastAnnotated: AnnotatedString? = null

    fun getOrCompute(
        text: String,
        language: CodeLanguage,
        rainbowBrackets: Boolean,
    ): AnnotatedString {
        val cached = lastAnnotated
        if (cached != null && lastText == text && lastLanguage == language && lastRainbow == rainbowBrackets) {
            return cached
        }
        return CodeSyntaxHighlighter.highlightBase(
            text = text,
            language = language,
            rainbowBrackets = rainbowBrackets,
        ).also {
            lastText = text
            lastLanguage = language
            lastRainbow = rainbowBrackets
            lastAnnotated = it
        }
    }
}

/**
 * 两级缓存的语法高亮 VisualTransformation：
 * - 第一级：共享 SyntaxHighlightBaseCache，仅在文本内容、语言或彩虹括号开关改变时重算；
 * - 第二级：搜索命中 / 括号配对 / 同词高亮，以 O(k) 叠加，光标移动零词法扫描开销。
 */
class CachedSyntaxVisualTransformation(
    private val baseCache: SyntaxHighlightBaseCache,
    private val language: CodeLanguage,
    private val rainbowBrackets: Boolean,
    private val searchMatches: List<IntRange>,
    private val activeMatchIndex: Int,
    private val matchedBrackets: Pair<Int, Int>?,
    private val selectionMatches: List<IntRange>,
) : VisualTransformation {
    private var lastFinalText: String? = null
    private var lastFinalResult: TransformedText? = null

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val cachedFinal = lastFinalResult
        if (cachedFinal != null && lastFinalText == raw) {
            return cachedFinal
        }
        val base = baseCache.getOrCompute(
            text = raw,
            language = language,
            rainbowBrackets = rainbowBrackets,
        )
        val decorated = CodeSyntaxHighlighter.overlayDecorations(
            base = base,
            searchMatches = searchMatches,
            activeMatchIndex = activeMatchIndex,
            matchedBrackets = matchedBrackets,
            selectionMatches = selectionMatches,
        )
        val transformed = TransformedText(decorated, OffsetMapping.Identity)
        lastFinalText = raw
        lastFinalResult = transformed
        return transformed
    }
}

/**
 * 智能编辑辅助：自动缩进（遵循 tabSize/softTab）+ 成对括号/引号自动闭合 +
 * HTML/XML 标签自动闭合 & 成对标签同步重命名（复刻 Lightnote tagAutoRename.ts）+ 本地词汇补全。
 */
object EditorSmartInput {
    private val AUTO_CLOSE_PAIRS = mapOf(
        '(' to ')',
        '[' to ']',
        '{' to '}',
        '"' to '"',
        '\'' to '\'',
        '`' to '`',
    )

    private val HTML_VOID_TAGS = setOf(
        "area", "base", "br", "col", "embed", "hr", "img", "input",
        "link", "meta", "param", "source", "track", "wbr",
    )

    fun processTextChange(
        previous: TextFieldValue,
        incoming: TextFieldValue,
        language: CodeLanguage = CodeLanguage.Plain,
        indentUnit: String = "  ",
        autoIndent: Boolean,
        autoCloseBrackets: Boolean,
        autoCloseTags: Boolean = true,
    ): TextFieldValue {
        if (previous.text == incoming.text) return incoming
        if (!incoming.selection.collapsed) return incoming

        // 0. HTML/XML 成对标签同步重命名（支持插入与退格修改标签名）
        if (autoCloseTags && language == CodeLanguage.Html) {
            tryPairedTagAutoRename(previous, incoming)?.let { return it }
        }

        val delta = incoming.text.length - previous.text.length
        if (delta != 1) return incoming

        val cursor = incoming.selection.start
        if (cursor <= 0 || cursor > incoming.text.length) return incoming
        val insertedChar = incoming.text[cursor - 1]

        // 1. 回车自动缩进
        if (autoIndent && insertedChar == '\n') {
            val prevLineStart = incoming.text.lastIndexOf('\n', cursor - 2).let { if (it < 0) 0 else it + 1 }
            val prevLine = incoming.text.substring(prevLineStart, cursor - 1)
            val baseIndent = prevLine.takeWhile { it == ' ' || it == '\t' }
            val trimmedPrev = prevLine.trimEnd()
            val extraIndent = if (trimmedPrev.endsWith("{") ||
                trimmedPrev.endsWith(":") ||
                trimmedPrev.endsWith("(") ||
                trimmedPrev.endsWith("[")
            ) {
                indentUnit
            } else {
                ""
            }
            val insertIndent = baseIndent + extraIndent
            if (insertIndent.isNotEmpty()) {
                val updated = incoming.text.substring(0, cursor) + insertIndent + incoming.text.substring(cursor)
                val nextCursor = cursor + insertIndent.length
                return incoming.copy(text = updated, selection = TextRange(nextCursor))
            }
            return incoming
        }

        // 2. HTML/XML 闭合标签自动补全（输入 `>` 后自动生成 `</tag>`）
        if (autoCloseTags && language == CodeLanguage.Html && insertedChar == '>') {
            val tagStart = incoming.text.lastIndexOf('<', cursor - 2)
            val prevClose = incoming.text.lastIndexOf('>', cursor - 2)
            if (tagStart >= 0 && tagStart > prevClose) {
                val inside = incoming.text.substring(tagStart + 1, cursor - 1)
                if (inside.isNotEmpty() && !inside.startsWith("/") && !inside.startsWith("!") &&
                    !inside.startsWith("?") && !inside.trimEnd().endsWith("/")
                ) {
                    val tagName = inside.takeWhile { it.isLetterOrDigit() || it == '-' || it == ':' }
                    if (tagName.isNotEmpty() && tagName.lowercase(Locale.ROOT) !in HTML_VOID_TAGS) {
                        val closingTag = "</$tagName>"
                        if (!incoming.text.startsWith(closingTag, cursor)) {
                            val updated = incoming.text.substring(0, cursor) + closingTag + incoming.text.substring(cursor)
                            return incoming.copy(text = updated, selection = TextRange(cursor))
                        }
                    }
                }
            }
        }

        // 3. 成对符号自动闭合
        if (autoCloseBrackets) {
            val closing = AUTO_CLOSE_PAIRS[insertedChar]
            if (closing != null) {
                val nextChar = incoming.text.getOrNull(cursor)
                if (insertedChar == closing && nextChar == closing) {
                    val skipped = incoming.text.removeRange(cursor - 1, cursor)
                    return incoming.copy(text = skipped, selection = TextRange(cursor))
                }
                if (nextChar == null || nextChar.isWhitespace() || nextChar in ")]},;:") {
                    val updated = incoming.text.substring(0, cursor) + closing + incoming.text.substring(cursor)
                    return incoming.copy(text = updated, selection = TextRange(cursor))
                }
            }
        }

        return incoming
    }

    /**
     * 复刻 Lightnote src/cm/tagAutoRename.ts：修改开标签或闭标签名时同步更新配对标签名。
     */
    private fun tryPairedTagAutoRename(
        previous: TextFieldValue,
        incoming: TextFieldValue,
    ): TextFieldValue? {
        val oldText = previous.text
        val newText = incoming.text
        val delta = newText.length - oldText.length
        if (delta == 0 || kotlin.math.abs(delta) > 1) return null
        val cursor = incoming.selection.start
        if (cursor < 0 || cursor > newText.length) return null

        // 定位修改发生处的 `<`
        val editPosOld = if (delta > 0) (cursor - 1).coerceIn(0, oldText.length) else cursor.coerceIn(0, oldText.length)
        val ltOld = oldText.lastIndexOf('<', (editPosOld - 1).coerceAtLeast(0))
        val gtOldBefore = oldText.lastIndexOf('>', (editPosOld - 1).coerceAtLeast(0))
        if (ltOld < 0 || ltOld < gtOldBefore) return null
        val gtOld = oldText.indexOf('>', ltOld + 1)
        if (gtOld < 0 || editPosOld > gtOld) return null

        val isCloseTag = ltOld + 1 < oldText.length && oldText[ltOld + 1] == '/'
        val nameStartOld = if (isCloseTag) ltOld + 2 else ltOld + 1
        var nameEndOld = nameStartOld
        while (nameEndOld < gtOld && isTagNameChar(oldText[nameEndOld])) nameEndOld++
        if (editPosOld !in nameStartOld..nameEndOld) return null
        val oldTagName = oldText.substring(nameStartOld, nameEndOld)
        if (oldTagName.isEmpty() || oldTagName.lowercase(Locale.ROOT) in HTML_VOID_TAGS) return null
        if (!isCloseTag && oldText.substring(ltOld, gtOld).trimEnd().endsWith("/")) return null

        val nameStartNew = nameStartOld
        val nameEndNew = (nameEndOld + delta).coerceIn(nameStartNew, newText.length)
        val newTagName = newText.substring(nameStartNew, nameEndNew)
        if (newTagName.isEmpty() || !newTagName.all(::isTagNameChar)) return null
        if (newTagName == oldTagName) return null

        val pairedRange = if (!isCloseTag) {
            findMatchingCloseTagName(newText, gtOld + delta + 1, oldTagName)
        } else {
            findMatchingOpenTagName(newText, ltOld, oldTagName)
        } ?: return null

        val updated = newText.substring(0, pairedRange.first) + newTagName + newText.substring(pairedRange.last + 1)
        val nextCursor = if (pairedRange.first < cursor) {
            (cursor + (newTagName.length - oldTagName.length)).coerceIn(0, updated.length)
        } else {
            cursor
        }
        return incoming.copy(text = updated, selection = TextRange(nextCursor))
    }

    private fun isTagNameChar(c: Char): Boolean = c.isLetterOrDigit() || c == '-' || c == ':' || c == '_'

    private fun findMatchingCloseTagName(text: String, searchFrom: Int, tagName: String): IntRange? {
        var depth = 1
        var i = searchFrom.coerceAtLeast(0)
        val limit = (searchFrom + 16_000).coerceAtMost(text.length)
        while (i < limit) {
            val lt = text.indexOf('<', i)
            if (lt < 0 || lt >= limit) return null
            val gt = text.indexOf('>', lt + 1)
            if (gt < 0 || gt >= limit) return null
            val closing = lt + 1 < gt && text[lt + 1] == '/'
            val ns = if (closing) lt + 2 else lt + 1
            var ne = ns
            while (ne < gt && isTagNameChar(text[ne])) ne++
            val name = text.substring(ns, ne)
            val selfClosing = !closing && text.substring(lt, gt).trimEnd().endsWith("/")
            if (name == tagName && !selfClosing) {
                if (closing) {
                    depth--
                    if (depth == 0) return ns until ne
                } else {
                    depth++
                }
            }
            i = gt + 1
        }
        return null
    }

    private fun findMatchingOpenTagName(text: String, searchEnd: Int, tagName: String): IntRange? {
        var depth = 1
        var i = searchEnd.coerceAtMost(text.length)
        val limit = (searchEnd - 16_000).coerceAtLeast(0)
        while (i > limit) {
            val lt = text.lastIndexOf('<', i - 1)
            if (lt < limit) return null
            val gt = text.indexOf('>', lt + 1)
            if (gt < 0 || gt >= searchEnd) {
                i = lt
                continue
            }
            val closing = lt + 1 < gt && text[lt + 1] == '/'
            val ns = if (closing) lt + 2 else lt + 1
            var ne = ns
            while (ne < gt && isTagNameChar(text[ne])) ne++
            val name = text.substring(ns, ne)
            val selfClosing = !closing && text.substring(lt, gt).trimEnd().endsWith("/")
            if (name == tagName && !selfClosing) {
                if (closing) {
                    depth++
                } else {
                    depth--
                    if (depth == 0) return ns until ne
                }
            }
            i = lt
        }
        return null
    }

    /**
     * 提取光标处当前正在输入的前缀词，并返回文档内词汇 + 当前语言关键字补全建议（最多 6 项）。
     */
    fun computeLocalCompletions(
        value: TextFieldValue,
        language: CodeLanguage,
        maxSuggestions: Int = 6,
    ): Pair<String, List<String>> {
        if (!value.selection.collapsed) return "" to emptyList()
        val cursor = value.selection.start
        val text = value.text
        if (cursor <= 1 || cursor > text.length) return "" to emptyList()

        var wordStart = cursor
        while (wordStart > 0 && (text[wordStart - 1].isLetterOrDigit() || text[wordStart - 1] == '_')) {
            wordStart--
        }
        val prefix = text.substring(wordStart, cursor)
        if (prefix.length < 2 || !prefix.first().let { it.isLetter() || it == '_' }) {
            return "" to emptyList()
        }

        val candidates = LinkedHashSet<String>()
        // 先收集当前语言关键字
        for (kw in keywordsForLanguage(language)) {
            if (kw.length > prefix.length && kw.startsWith(prefix, ignoreCase = true)) {
                candidates += kw
            }
        }
        // 再扫描当前文档词汇（限制扫描上限确保大文件零延迟）
        val scanLimit = text.length.coerceAtMost(24_000)
        var i = 0
        while (i < scanLimit) {
            if (text[i].isLetter() || text[i] == '_') {
                val s = i
                while (i < scanLimit && (text[i].isLetterOrDigit() || text[i] == '_')) i++
                if (s != wordStart && i - s > prefix.length) {
                    val w = text.substring(s, i)
                    if (w.startsWith(prefix, ignoreCase = true)) {
                        candidates += w
                        if (candidates.size >= 32) break
                    }
                }
            } else {
                i++
            }
        }

        val sorted = candidates
            .sortedWith(compareBy<String>({ !it.startsWith(prefix) }, { it.length }, { it }))
            .take(maxSuggestions)
        return prefix to sorted
    }
}

/**
 * 轻量带合并窗口的撤销 / 重做管理器。
 */
class EditorUndoManager(initialValue: TextFieldValue) {
    private val undoStack = ArrayDeque<TextFieldValue>()
    private val redoStack = ArrayDeque<TextFieldValue>()
    private var currentSnapshot: TextFieldValue = initialValue
    private var lastPushTimeMs: Long = 0L

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun recordChange(next: TextFieldValue, nowMs: Long = System.currentTimeMillis()) {
        if (next.text == currentSnapshot.text) {
            currentSnapshot = next
            return
        }
        val delta = kotlin.math.abs(next.text.length - currentSnapshot.text.length)
        val isBoundary = delta > 1 || next.text.endsWith("\n") || (nowMs - lastPushTimeMs > 420L)
        if (isBoundary || undoStack.isEmpty()) {
            undoStack.addLast(currentSnapshot)
            if (undoStack.size > 120) undoStack.removeFirst()
        }
        redoStack.clear()
        currentSnapshot = next
        lastPushTimeMs = nowMs
    }

    fun undo(): TextFieldValue? {
        if (undoStack.isEmpty()) return null
        redoStack.addLast(currentSnapshot)
        currentSnapshot = undoStack.removeLast()
        lastPushTimeMs = 0L
        return currentSnapshot
    }

    fun redo(): TextFieldValue? {
        if (redoStack.isEmpty()) return null
        undoStack.addLast(currentSnapshot)
        currentSnapshot = redoStack.removeLast()
        lastPushTimeMs = 0L
        return currentSnapshot
    }
}

/**
 * 复刻 Lightnote src/cm/indentationFolding.ts 的缩进代码折叠引擎：
 * - O(n) 扫描可折叠缩进块（兼容大括号块），支持真实行号跳跃映射；
 * - 任何保存/预览/查找/编辑受影响行均自动无损还原规范全文，杜绝文本丢失。
 */
object EditorFoldEngine {
    const val FOLD_MARKER = "  ⋯"

    private fun countIndentColumns(line: String, tabSize: Int): Int {
        var cols = 0
        for (c in line) {
            when (c) {
                ' ' -> cols += 1
                '\t' -> cols += tabSize - (cols % tabSize)
                else -> return cols
            }
        }
        return cols
    }

    /**
     * 计算当前显示文本中每一行可折叠到的结束行索引（0-based）。
     */
    fun computeFoldableEndLines(text: String, tabSize: Int = 2): Map<Int, Int> {
        if (text.isEmpty() || text.length > 120_000) return emptyMap()
        val lines = text.split('\n')
        val n = lines.size
        if (n < 2) return emptyMap()
        val indents = IntArray(n) { i ->
            val l = lines[i]
            if (l.isBlank()) -1 else countIndentColumns(l, tabSize.coerceIn(1, 8))
        }
        val result = HashMap<Int, Int>()
        for (i in 0 until n - 1) {
            val baseIndent = indents[i]
            if (baseIndent < 0) continue
            if (lines[i].endsWith(FOLD_MARKER)) continue
            var foldEnd = -1
            for (j in i + 1 until n) {
                val nextIndent = indents[j]
                if (nextIndent < 0) continue
                if (nextIndent <= baseIndent) break
                foldEnd = j
            }
            if (foldEnd > i) {
                result[i] = foldEnd
            }
        }
        return result
    }

    /**
     * 折叠指定行及其缩进子块；若块内包含嵌套折叠会先展开保存，确保无损。
     */
    fun foldAt(
        displayedText: String,
        foldedBlocks: Map<Int, List<String>>,
        headerLineIdx: Int,
        tabSize: Int = 2,
    ): Pair<String, Map<Int, List<String>>>? {
        if (headerLineIdx in foldedBlocks) {
            return unfoldAt(displayedText, foldedBlocks, headerLineIdx)
        }
        val foldEnd = computeFoldableEndLines(displayedText, tabSize)[headerLineIdx] ?: return null
        val lines = displayedText.split('\n')
        if (headerLineIdx !in lines.indices || foldEnd !in (headerLineIdx + 1) until lines.size) return null

        val expandedHidden = ArrayList<String>((foldEnd - headerLineIdx) * 2)
        for (k in (headerLineIdx + 1)..foldEnd) {
            val nested = foldedBlocks[k]
            if (nested != null) {
                expandedHidden.add(lines[k].removeSuffix(FOLD_MARKER))
                expandedHidden.addAll(nested)
            } else {
                expandedHidden.add(lines[k])
            }
        }

        val removedCount = foldEnd - headerLineIdx
        val nextLines = ArrayList<String>(lines.size - removedCount)
        for (k in 0 until headerLineIdx) nextLines.add(lines[k])
        nextLines.add(lines[headerLineIdx] + FOLD_MARKER)
        for (k in (foldEnd + 1) until lines.size) nextLines.add(lines[k])

        val nextFolds = LinkedHashMap<Int, List<String>>()
        for ((key, value) in foldedBlocks) {
            when {
                key < headerLineIdx -> nextFolds[key] = value
                key > foldEnd -> nextFolds[key - removedCount] = value
            }
        }
        nextFolds[headerLineIdx] = expandedHidden
        return nextLines.joinToString("\n") to nextFolds
    }

    /**
     * 展开指定折叠行。
     */
    fun unfoldAt(
        displayedText: String,
        foldedBlocks: Map<Int, List<String>>,
        headerLineIdx: Int,
    ): Pair<String, Map<Int, List<String>>>? {
        val hidden = foldedBlocks[headerLineIdx] ?: return null
        val lines = displayedText.split('\n')
        if (headerLineIdx !in lines.indices) return null

        val nextLines = ArrayList<String>(lines.size + hidden.size)
        for (k in 0 until headerLineIdx) nextLines.add(lines[k])
        nextLines.add(lines[headerLineIdx].removeSuffix(FOLD_MARKER))
        nextLines.addAll(hidden)
        for (k in (headerLineIdx + 1) until lines.size) nextLines.add(lines[k])

        val nextFolds = LinkedHashMap<Int, List<String>>()
        for ((key, value) in foldedBlocks) {
            when {
                key < headerLineIdx -> nextFolds[key] = value
                key > headerLineIdx -> nextFolds[key + hidden.size] = value
            }
        }
        return nextLines.joinToString("\n") to nextFolds
    }

    /**
     * 展开全部折叠块并还原规范完整文本（用于保存、预览、搜索与受触碰行编辑）。
     */
    fun expandAll(displayedText: String, foldedBlocks: Map<Int, List<String>>): String {
        if (foldedBlocks.isEmpty()) return displayedText
        val lines = displayedText.split('\n')
        val out = ArrayList<String>(lines.size + foldedBlocks.values.sumOf { it.size })
        for (i in lines.indices) {
            val hidden = foldedBlocks[i]
            if (hidden != null) {
                out.add(lines[i].removeSuffix(FOLD_MARKER))
                out.addAll(hidden)
            } else {
                out.add(lines[i])
            }
        }
        return out.joinToString("\n")
    }

    /**
     * 计算每条显示行对应的 1-based 真实文档行号（折叠块后的行号自动跳过隐藏行数）。
     */
    fun computeRealLineNumbers(displayedLineCount: Int, foldedBlocks: Map<Int, List<String>>): IntArray {
        val result = IntArray(displayedLineCount.coerceAtLeast(1))
        var realLine = 1
        for (i in 0 until result.size) {
            result[i] = realLine
            realLine += 1 + (foldedBlocks[i]?.size ?: 0)
        }
        return result
    }
}

/**
 * 纯原生 Markdown 块级解析模型（用于应用内叶绿风格 Markdown 实时预览）。
 */
sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class CodeBlock(val language: CodeLanguage, val languageLabel: String, val code: String) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data class TaskItem(val checked: Boolean, val text: String) : MarkdownBlock
    data class BulletItem(val bullet: String, val text: String) : MarkdownBlock
    data object Divider : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
}

fun parseMarkdownBlocks(raw: String): List<MarkdownBlock> {
    val lines = raw.lines()
    val blocks = mutableListOf<MarkdownBlock>()
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        when {
            trimmed.isEmpty() -> i++
            trimmed.startsWith("```") -> {
                val langHint = trimmed.removePrefix("```").trim()
                val lang = if (langHint.isEmpty()) CodeLanguage.Plain else CodeLanguageDetector.detect("a.$langHint")
                i++
                val codeLines = mutableListOf<String>()
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines += lines[i]
                    i++
                }
                if (i < lines.size) i++
                blocks += MarkdownBlock.CodeBlock(
                    language = lang,
                    languageLabel = langHint.ifEmpty { "code" },
                    code = codeLines.joinToString("\n"),
                )
            }
            trimmed == "---" || trimmed == "***" || trimmed == "___" -> {
                blocks += MarkdownBlock.Divider
                i++
            }
            trimmed.startsWith("#") -> {
                val level = trimmed.takeWhile { it == '#' }.length.coerceIn(1, 6)
                val title = trimmed.drop(level).trimStart()
                blocks += MarkdownBlock.Heading(level, title)
                i++
            }
            trimmed.startsWith(">") -> {
                val quoteLines = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    quoteLines += lines[i].trim().removePrefix(">").trimStart()
                    i++
                }
                blocks += MarkdownBlock.Quote(quoteLines.joinToString("\n"))
            }
            trimmed.startsWith("- [x] ") || trimmed.startsWith("- [X] ") -> {
                blocks += MarkdownBlock.TaskItem(true, trimmed.drop(6))
                i++
            }
            trimmed.startsWith("- [ ] ") -> {
                blocks += MarkdownBlock.TaskItem(false, trimmed.drop(6))
                i++
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                blocks += MarkdownBlock.BulletItem("•", trimmed.drop(2))
                i++
            }
            trimmed.firstOrNull()?.isDigit() == true && trimmed.indexOf(". ") in 1..3 -> {
                val idx = trimmed.indexOf(". ")
                blocks += MarkdownBlock.BulletItem(trimmed.substring(0, idx + 1), trimmed.substring(idx + 2))
                i++
            }
            else -> {
                val paraLines = mutableListOf<String>()
                while (i < lines.size) {
                    val cur = lines[i].trim()
                    if (cur.isEmpty() ||
                        cur.startsWith("#") ||
                        cur.startsWith("```") ||
                        cur.startsWith(">") ||
                        cur.startsWith("- ") ||
                        cur.startsWith("* ") ||
                        cur == "---"
                    ) {
                        break
                    }
                    paraLines += cur
                    i++
                }
                blocks += MarkdownBlock.Paragraph(paraLines.joinToString("\n"))
            }
        }
    }
    return blocks
}

fun buildMarkdownInlineText(raw: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    val len = raw.length
    while (i < len) {
        when {
            raw[i] == '`' -> {
                val close = raw.indexOf('`', i + 1)
                if (close > i + 1) {
                    pushStyle(
                        SpanStyle(
                            color = EditorSyntaxPalette.Number,
                            background = LeafGreenDarkColors.SurfaceContainer,
                        ),
                    )
                    append(" ${raw.substring(i + 1, close)} ")
                    pop()
                    i = close + 1
                } else {
                    append(raw[i++])
                }
            }
            i + 1 < len && raw[i] == '*' && raw[i + 1] == '*' -> {
                val close = raw.indexOf("**", i + 2)
                if (close > i + 2) {
                    pushStyle(
                        SpanStyle(
                            color = LeafGreenDarkColors.CommandHighlight,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    append(raw.substring(i + 2, close))
                    pop()
                    i = close + 2
                } else {
                    append(raw[i++])
                }
            }
            raw[i] == '*' -> {
                val close = raw.indexOf('*', i + 1)
                if (close > i + 1) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(raw.substring(i + 1, close))
                    pop()
                    i = close + 1
                } else {
                    append(raw[i++])
                }
            }
            raw[i] == '[' -> {
                val closeBracket = raw.indexOf(']', i + 1)
                val closeParen = if (closeBracket > i && closeBracket + 1 < len && raw[closeBracket + 1] == '(') {
                    raw.indexOf(')', closeBracket + 2)
                } else {
                    -1
                }
                if (closeParen > closeBracket + 2) {
                    pushStyle(SpanStyle(color = LeafGreenDarkColors.CommandHighlight))
                    append(raw.substring(i + 1, closeBracket))
                    pop()
                    i = closeParen + 1
                } else {
                    append(raw[i++])
                }
            }
            else -> append(raw[i++])
        }
    }
}
