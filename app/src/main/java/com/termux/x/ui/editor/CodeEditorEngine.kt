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
}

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

    fun findMatches(text: String, query: String): List<IntRange> {
        if (query.isEmpty() || text.isEmpty()) return emptyList()
        val results = mutableListOf<IntRange>()
        var startIndex = 0
        while (startIndex <= text.length - query.length) {
            val found = text.indexOf(query, startIndex = startIndex, ignoreCase = true)
            if (found < 0) break
            results += found until (found + query.length)
            startIndex = found + query.length.coerceAtLeast(1)
            if (results.size >= 2000) break
        }
        return results
    }

    fun highlight(
        text: String,
        language: CodeLanguage,
        searchMatches: List<IntRange> = emptyList(),
        activeMatchIndex: Int = -1,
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
            if (searchMatches.isNotEmpty()) {
                for (i in searchMatches.indices) {
                    val range = searchMatches[i]
                    val start = range.first.coerceIn(0, text.length)
                    val end = (range.last + 1).coerceIn(start, text.length)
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
 * 带结果缓存的语法高亮 VisualTransformation：
 * 仅在文本、语言或查找高亮变化时重算，光标移动零重算开销。
 */
class CachedSyntaxVisualTransformation(
    private val language: CodeLanguage,
    private val searchMatches: List<IntRange>,
    private val activeMatchIndex: Int,
) : VisualTransformation {
    private var lastText: String? = null
    private var lastResult: TransformedText? = null

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val cached = lastResult
        if (cached != null && lastText == raw) {
            return cached
        }
        val highlighted = CodeSyntaxHighlighter.highlight(
            text = raw,
            language = language,
            searchMatches = searchMatches,
            activeMatchIndex = activeMatchIndex,
        )
        val transformed = TransformedText(highlighted, OffsetMapping.Identity)
        lastText = raw
        lastResult = transformed
        return transformed
    }
}

/**
 * 智能编辑辅助：自动缩进 + 成对括号/引号自动闭合 + 当前文档本地词汇补全。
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

    fun processTextChange(
        previous: TextFieldValue,
        incoming: TextFieldValue,
        autoIndent: Boolean,
        autoCloseBrackets: Boolean,
    ): TextFieldValue {
        if (previous.text == incoming.text) return incoming
        // 仅在单字符正常插入且光标折叠时介入，粘贴/删除/组合输入不干扰
        if (!incoming.selection.collapsed) return incoming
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
                "  "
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

        // 2. 成对符号自动闭合
        if (autoCloseBrackets) {
            val closing = AUTO_CLOSE_PAIRS[insertedChar]
            if (closing != null) {
                val nextChar = incoming.text.getOrNull(cursor)
                // 右引号/闭符号已紧邻时跳过重复插入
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
