package com.termux.x.ui.model

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlin.reflect.KProperty
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * 「工具」页内部子工具切换：文件管理器 / 编辑。
 */
enum class ToolsSubTool(val title: String) {
    Files("文件"),
    Notes("编辑"),
}

/**
 * 「编辑」页搜索范围：组内搜索 / 全局搜索。
 */
enum class EditSearchScope(val label: String) {
    InGroup("组内"),
    Global("全局"),
}

/**
 * 「编辑」页文件后缀筛选模型（默认全部，支持基础常见后缀与任意自定义后缀）。
 */
@Immutable
data class EditExtensionFilter(
    val normalizedExt: String = "",
) {
    val isAll: Boolean
        get() = normalizedExt.isEmpty()

    val displayLabel: String
        get() = if (isAll) "全部" else ".$normalizedExt"

    fun matches(note: NoteItem): Boolean {
        if (isAll) return true
        val ext = note.extension
        return when (normalizedExt) {
            "md", "markdown" -> ext == "md" || ext == "markdown"
            "yml", "yaml" -> ext == "yml" || ext == "yaml"
            "htm", "html" -> ext == "htm" || ext == "html"
            else -> ext == normalizedExt
        }
    }

    companion object {
        val All = EditExtensionFilter("")

        val PRESET_EXTENSIONS: List<String> = listOf(
            "md", "txt", "json", "sh", "py", "kt", "js", "html", "xml", "yml",
        )

        fun fromRaw(raw: String): EditExtensionFilter {
            val cleaned = raw.trim().trimStart('.').lowercase(Locale.ROOT)
            return if (cleaned.isEmpty()) All else EditExtensionFilter(cleaned)
        }
    }
}

enum class NoteSortBy(val label: String) {
    ModifiedTime("修改时间"),
    Size("文件大小"),
    Name("名称"),
}

@Immutable
data class NoteGroup(
    val id: String,
    val name: String,
    val deletable: Boolean = true,
) {
    companion object {
        const val ALL_ID = "__all__"
        const val UNGROUPED_ID = ""
        val AllGroup = NoteGroup(id = ALL_ID, name = "全部", deletable = false)
    }
}

private fun computeUtf8ByteLength(s: String): Long {
    val len = s.length
    var bytes = 0L
    var i = 0
    while (i < len) {
        val c = s[i].code
        if (c < 0x80) {
            bytes += 1L
        } else if (c < 0x800) {
            bytes += 2L
        } else if (c in 0xD800..0xDBFF && i + 1 < len && s[i + 1].code in 0xDC00..0xDFFF) {
            bytes += 4L
            i++
        } else {
            bytes += 3L
        }
        i++
    }
    return bytes
}

@Immutable
data class NoteItem(
    val id: String,
    val name: String,
    val groupId: String = NoteGroup.UNGROUPED_ID,
    val content: String = "",
    val modifiedAtMs: Long = System.currentTimeMillis(),
) {
    val sizeBytes: Long = computeUtf8ByteLength(content)

    val sizeText: String
        get() = formatFileSize(sizeBytes)

    val modifiedTimeText: String
        get() = formatNoteTimestamp(modifiedAtMs)

    val extension: String
        get() {
            val dot = name.lastIndexOf('.')
            return if (dot > 0 && dot < name.lastIndex) name.substring(dot + 1).lowercase(Locale.ROOT) else ""
        }
}

@Immutable
data class EditorPreferences(
    val fontSizeSp: Float = 12f,
    val lineHeightMultiplier: Float = 1.35f,
    val tabSize: Int = 2,
    val softTab: Boolean = true,
    val showLineNumbers: Boolean = true,
    val wordWrap: Boolean = true,
    val autoIndent: Boolean = true,
    val autoCloseBrackets: Boolean = true,
    val autoCloseTags: Boolean = true,
    val wordCompletion: Boolean = true,
    val codeFolding: Boolean = true,
    val rainbowBrackets: Boolean = true,
    val autosaveDelayMs: Long = 0L,
) {
    fun indentString(): String = if (softTab) " ".repeat(tabSize.coerceIn(1, 8)) else "\t"
}

@Immutable
data class NotesStoreState(
    val groups: List<NoteGroup> = emptyList(),
    val notes: List<NoteItem> = emptyList(),
    val selectedGroupId: String = NoteGroup.ALL_ID,
    val sortOrder: EntrySortOrder = EntrySortOrder.NewestFirst,
    val editorPrefs: EditorPreferences = EditorPreferences(),
) {
    fun visibleGroups(): List<NoteGroup> = listOf(NoteGroup.AllGroup) + groups

    fun currentGroupName(): String =
        if (selectedGroupId == NoteGroup.ALL_ID) {
            NoteGroup.AllGroup.name
        } else {
            groups.firstOrNull { it.id == selectedGroupId }?.name ?: NoteGroup.AllGroup.name
        }

    fun countForGroup(groupId: String): Int =
        if (groupId == NoteGroup.ALL_ID) notes.size else notes.count { it.groupId == groupId }

    fun filteredAndSortedNotes(
        query: String,
        extensionFilter: EditExtensionFilter = EditExtensionFilter.All,
        searchScope: EditSearchScope = EditSearchScope.InGroup,
    ): List<NoteItem> {
        val trimmedQuery = query.trim()
        val byGroup = if (
            selectedGroupId == NoteGroup.ALL_ID ||
            (trimmedQuery.isNotEmpty() && searchScope == EditSearchScope.Global)
        ) {
            notes
        } else {
            notes.filter { it.groupId == selectedGroupId }
        }
        val byExtension = if (extensionFilter.isAll) {
            byGroup
        } else {
            byGroup.filter { extensionFilter.matches(it) }
        }
        val matched = if (trimmedQuery.isEmpty()) {
            byExtension
        } else {
            byExtension.filter { note ->
                note.name.contains(trimmedQuery, ignoreCase = true) ||
                    note.content.contains(trimmedQuery, ignoreCase = true)
            }
        }
        val comparator: Comparator<NoteItem> = when (sortOrder) {
            EntrySortOrder.NewestFirst -> SORT_NEWEST_FIRST
            EntrySortOrder.OldestFirst -> SORT_OLDEST_FIRST
            EntrySortOrder.NameAsc -> SORT_NAME_ASC
            EntrySortOrder.NameDesc -> SORT_NAME_DESC
            EntrySortOrder.SizeDesc -> SORT_SIZE_DESC
            EntrySortOrder.SizeAsc -> SORT_SIZE_ASC
        }
        return matched.sortedWith(comparator)
    }

    private companion object {
        val SORT_NEWEST_FIRST = Comparator<NoteItem> { a, b ->
            val t = b.modifiedAtMs.compareTo(a.modifiedAtMs)
            if (t != 0) t else a.name.compareTo(b.name, ignoreCase = true)
        }
        val SORT_OLDEST_FIRST = Comparator<NoteItem> { a, b ->
            val t = a.modifiedAtMs.compareTo(b.modifiedAtMs)
            if (t != 0) t else a.name.compareTo(b.name, ignoreCase = true)
        }
        val SORT_NAME_ASC = Comparator<NoteItem> { a, b -> a.name.compareTo(b.name, ignoreCase = true) }
        val SORT_NAME_DESC = Comparator<NoteItem> { a, b -> b.name.compareTo(a.name, ignoreCase = true) }
        val SORT_SIZE_DESC = Comparator<NoteItem> { a, b ->
            val s = b.sizeBytes.compareTo(a.sizeBytes)
            if (s != 0) s else a.name.compareTo(b.name, ignoreCase = true)
        }
        val SORT_SIZE_ASC = Comparator<NoteItem> { a, b ->
            val s = a.sizeBytes.compareTo(b.sizeBytes)
            if (s != 0) s else a.name.compareTo(b.name, ignoreCase = true)
        }
    }
}

fun formatNoteTimestamp(millis: Long): String = formatSmartEntryTimestamp(millis)

/**
 * 轻量本地持久化（使用 Android 内置 org.json，零外部依赖）。
 */
internal class NotesSession private constructor(context: Context, initial: NotesStoreState) {
    private val current = mutableStateOf(initial)
    private val pending = Channel<NotesStoreState>(Channel.CONFLATED)

    init {
        ioScope.launch {
            for (snapshot in pending) NotesLocalStorage.save(context, snapshot)
        }
    }

    operator fun getValue(owner: Any?, property: KProperty<*>): NotesStoreState = current.value

    operator fun setValue(owner: Any?, property: KProperty<*>, value: NotesStoreState) {
        current.value = value
        pending.trySend(value)
    }

    companion object {
        private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private var session: Deferred<NotesSession>? = null

        @Synchronized
        fun open(context: Context): Deferred<NotesSession> {
            val app = context.applicationContext
            return session ?: ioScope.async {
                NotesSession(app, NotesLocalStorage.load(app))
            }.also { session = it }
        }
    }
}

object NotesLocalStorage {
    private const val LEGACY_FILE_NAME = "termux_x_notes_v1.json"
    private const val FILE_NAME = "termux_x_notes_v2.json"
    private const val GENERATED_NOTE_ID = "note_demo_test_md"
    private const val GENERATED_NOTE_CONTENT = "# Test\n\n这是一个用于验证编辑、编辑器与时间显示规则的测试文件。"
    private val LEGACY_DEMO_GROUP_IDS = setOf("grp_commands", "grp_snippets")
    private val LEGACY_DEMO_NOTE_IDS = setOf("note_welcome", "note_shell", "note_demo_html")

    fun load(context: Context): NotesStoreState {
        val currentFile = File(context.filesDir, FILE_NAME)
        if (currentFile.exists()) {
            val stored = parseFile(currentFile).getOrElse {
                // 备份损坏文件避免下次保存直接覆盖导致彻底丢数据
                runCatching {
                    val backup = File(context.filesDir, "$FILE_NAME.corrupt.${System.currentTimeMillis()}.bak")
                    currentFile.copyTo(backup, overwrite = true)
                }
                return NotesStoreState()
            }
            val cleaned = stored.copy(notes = stored.notes.filterNot(::isGeneratedNote))
            if (cleaned != stored) save(context, cleaned)
            return cleaned
        }
        val legacyFile = File(context.filesDir, LEGACY_FILE_NAME)
        if (legacyFile.exists()) {
            val migrated = parseFile(legacyFile).map { legacy ->
                val userGroups = legacy.groups.filterNot { it.id in LEGACY_DEMO_GROUP_IDS }
                val validGroupIds = userGroups.map { it.id }.toSet()
                val userNotes = legacy.notes
                    .filterNot { it.id in LEGACY_DEMO_NOTE_IDS || isGeneratedNote(it) }
                    .map { note ->
                        if (note.groupId.isNotEmpty() && note.groupId !in validGroupIds) {
                            note.copy(groupId = NoteGroup.UNGROUPED_ID)
                        } else {
                            note
                        }
                    }
                val selectedGroup = if (legacy.selectedGroupId == NoteGroup.ALL_ID || legacy.selectedGroupId in validGroupIds) {
                    legacy.selectedGroupId
                } else {
                    NoteGroup.ALL_ID
                }
                legacy.copy(
                    groups = userGroups,
                    notes = userNotes,
                    selectedGroupId = selectedGroup,
                )
            }.getOrElse { NotesStoreState() }
            save(context, migrated)
            return migrated
        }
        val initial = NotesStoreState()
        save(context, initial)
        return initial
    }

    private fun isGeneratedNote(note: NoteItem): Boolean =
        note.id == GENERATED_NOTE_ID && note.name == RealFileStorage.LEGACY_SAMPLE_NAME &&
            note.groupId == NoteGroup.UNGROUPED_ID && note.content == GENERATED_NOTE_CONTENT

    private fun parseFile(file: File): Result<NotesStoreState> = runCatching {
        val root = JSONObject(file.readText(Charsets.UTF_8))
        val groupsJson = root.optJSONArray("groups") ?: JSONArray()
        val groups = ArrayList<NoteGroup>(groupsJson.length())
        for (i in 0 until groupsJson.length()) {
            val obj = groupsJson.getJSONObject(i)
            val id = obj.optString("id")
            val name = obj.optString("name")
            if (id.isNotEmpty() && name.isNotEmpty()) {
                groups.add(NoteGroup(id = id, name = name, deletable = true))
            }
        }
        val notesJson = root.optJSONArray("notes") ?: JSONArray()
        val now = System.currentTimeMillis()
        val notes = ArrayList<NoteItem>(notesJson.length())
        for (i in 0 until notesJson.length()) {
            val obj = notesJson.getJSONObject(i)
            notes.add(
                NoteItem(
                    id = obj.optString("id"),
                    name = obj.optString("name"),
                    groupId = obj.optString("groupId", NoteGroup.UNGROUPED_ID),
                    content = obj.optString("content", ""),
                    modifiedAtMs = obj.optLong("modifiedAtMs", now),
                ),
            )
        }
        val selectedGroupId = root.optString("selectedGroupId", NoteGroup.ALL_ID)
        val validGroupId = if (selectedGroupId == NoteGroup.ALL_ID || groups.any { it.id == selectedGroupId }) {
            selectedGroupId
        } else {
            NoteGroup.ALL_ID
        }
        val rawSortOrder = root.optString("sortOrder", "")
        val sortOrder = EntrySortOrder.entries.firstOrNull { it.name == rawSortOrder } ?: run {
            val legacySortBy = NoteSortBy.entries.firstOrNull { it.name == root.optString("sortBy") }
                ?: NoteSortBy.ModifiedTime
            val legacyAsc = root.optBoolean("sortAscending", false)
            when (legacySortBy) {
                NoteSortBy.ModifiedTime -> if (legacyAsc) EntrySortOrder.OldestFirst else EntrySortOrder.NewestFirst
                NoteSortBy.Name -> if (legacyAsc) EntrySortOrder.NameAsc else EntrySortOrder.NameDesc
                NoteSortBy.Size -> if (legacyAsc) EntrySortOrder.SizeAsc else EntrySortOrder.SizeDesc
            }
        }
        val prefsObj = root.optJSONObject("editorPrefs")
        val editorPrefs = if (prefsObj != null) {
            val prefsVer = prefsObj.optInt("prefsVersion", 1)
            val fontSizeVal = if (prefsVer < 2) {
                12f
            } else {
                prefsObj.optDouble("fontSizeSp", 12.0).toFloat().coerceIn(10f, 20f)
            }
            val lineHeightVal = if (prefsVer < 3) {
                1.35f
            } else {
                prefsObj.optDouble("lineHeightMultiplier", 1.35).toFloat().coerceIn(1.15f, 2.2f)
            }
            EditorPreferences(
                fontSizeSp = fontSizeVal,
                lineHeightMultiplier = lineHeightVal,
                tabSize = prefsObj.optInt("tabSize", 2).coerceIn(1, 8),
                softTab = prefsObj.optBoolean("softTab", true),
                showLineNumbers = prefsObj.optBoolean("showLineNumbers", true),
                wordWrap = prefsObj.optBoolean("wordWrap", true),
                autoIndent = prefsObj.optBoolean("autoIndent", true),
                autoCloseBrackets = prefsObj.optBoolean("autoCloseBrackets", true),
                autoCloseTags = prefsObj.optBoolean("autoCloseTags", true),
                wordCompletion = prefsObj.optBoolean("wordCompletion", true),
                codeFolding = prefsObj.optBoolean("codeFolding", true),
                rainbowBrackets = prefsObj.optBoolean("rainbowBrackets", true),
                autosaveDelayMs = prefsObj.optLong("autosaveDelayMs", 0L).coerceAtLeast(0L),
            )
        } else {
            EditorPreferences()
        }
        NotesStoreState(
            groups = groups,
            notes = notes,
            selectedGroupId = validGroupId,
            sortOrder = sortOrder,
            editorPrefs = editorPrefs,
        )
    }

    private fun StringBuilder.appendJsonString(value: String) {
        append('"')
        val len = value.length
        var chunkStart = 0
        for (i in 0 until len) {
            val c = value[i]
            val esc = when (c) {
                '"' -> "\\\""
                '\\' -> "\\\\"
                '\n' -> "\\n"
                '\r' -> "\\r"
                '\t' -> "\\t"
                '\b' -> "\\b"
                '\u000C' -> "\\f"
                else -> if (c.code < 0x20) null else continue
            }
            if (i > chunkStart) append(value, chunkStart, i)
            if (esc != null) {
                append(esc)
            } else {
                append("\\u00")
                val hex = c.code
                append("0123456789abcdef"[hex ushr 4])
                append("0123456789abcdef"[hex and 0xF])
            }
            chunkStart = i + 1
        }
        if (chunkStart < len) append(value, chunkStart, len)
        append('"')
    }

    fun save(context: Context, state: NotesStoreState) {
        runCatching {
            var estimatedChars = 512 + state.groups.size * 64
            for (n in state.notes) {
                estimatedChars += 96 + n.name.length + n.content.length + (n.content.length ushr 4)
            }
            val sb = StringBuilder(estimatedChars)
            sb.append("{\"selectedGroupId\":")
            sb.appendJsonString(state.selectedGroupId)
            sb.append(",\"sortOrder\":")
            sb.appendJsonString(state.sortOrder.name)
            val ep = state.editorPrefs
            sb.append(",\"editorPrefs\":{\"prefsVersion\":3,\"fontSizeSp\":")
            sb.append(ep.fontSizeSp.toDouble())
            sb.append(",\"lineHeightMultiplier\":")
            sb.append(ep.lineHeightMultiplier.toDouble())
            sb.append(",\"tabSize\":")
            sb.append(ep.tabSize)
            sb.append(",\"softTab\":")
            sb.append(ep.softTab)
            sb.append(",\"showLineNumbers\":")
            sb.append(ep.showLineNumbers)
            sb.append(",\"wordWrap\":")
            sb.append(ep.wordWrap)
            sb.append(",\"autoIndent\":")
            sb.append(ep.autoIndent)
            sb.append(",\"autoCloseBrackets\":")
            sb.append(ep.autoCloseBrackets)
            sb.append(",\"autoCloseTags\":")
            sb.append(ep.autoCloseTags)
            sb.append(",\"wordCompletion\":")
            sb.append(ep.wordCompletion)
            sb.append(",\"codeFolding\":")
            sb.append(ep.codeFolding)
            sb.append(",\"rainbowBrackets\":")
            sb.append(ep.rainbowBrackets)
            sb.append(",\"autosaveDelayMs\":")
            sb.append(ep.autosaveDelayMs)
            sb.append("},\"groups\":[")
            for (i in state.groups.indices) {
                if (i > 0) sb.append(',')
                val g = state.groups[i]
                sb.append("{\"id\":")
                sb.appendJsonString(g.id)
                sb.append(",\"name\":")
                sb.appendJsonString(g.name)
                sb.append('}')
            }
            sb.append("],\"notes\":[")
            for (i in state.notes.indices) {
                if (i > 0) sb.append(',')
                val n = state.notes[i]
                sb.append("{\"id\":")
                sb.appendJsonString(n.id)
                sb.append(",\"name\":")
                sb.appendJsonString(n.name)
                sb.append(",\"groupId\":")
                sb.appendJsonString(n.groupId)
                sb.append(",\"content\":")
                sb.appendJsonString(n.content)
                sb.append(",\"modifiedAtMs\":")
                sb.append(n.modifiedAtMs)
                sb.append('}')
            }
            sb.append("]}")

            val bytes = sb.toString().toByteArray(Charsets.UTF_8)
            val file = File(context.filesDir, FILE_NAME)
            val temp = File(context.filesDir, "$FILE_NAME.tmp")
            BufferedOutputStream(FileOutputStream(temp), 32 * 1024).use { it.write(bytes) }
            if (!temp.renameTo(file)) {
                BufferedOutputStream(FileOutputStream(file), 32 * 1024).use { it.write(bytes) }
                temp.delete()
            }
        }
    }
}
