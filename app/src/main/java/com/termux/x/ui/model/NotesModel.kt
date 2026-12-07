package com.termux.x.ui.model

import android.content.Context
import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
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

@Immutable
data class NoteItem(
    val id: String,
    val name: String,
    val groupId: String = NoteGroup.UNGROUPED_ID,
    val content: String = "",
    val modifiedAtMs: Long = System.currentTimeMillis(),
) {
    val sizeBytes: Long
        get() = content.toByteArray(Charsets.UTF_8).size.toLong()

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
    val groups: List<NoteGroup> = defaultGroups(),
    val notes: List<NoteItem> = defaultNotes(),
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
            EntrySortOrder.NewestFirst -> compareBy<NoteItem>(
                { -it.modifiedAtMs },
                { it.name.lowercase(Locale.ROOT) },
            )
            EntrySortOrder.OldestFirst -> compareBy<NoteItem>(
                { it.modifiedAtMs },
                { it.name.lowercase(Locale.ROOT) },
            )
            EntrySortOrder.NameAsc -> compareBy { it.name.lowercase(Locale.ROOT) }
            EntrySortOrder.NameDesc -> compareByDescending { it.name.lowercase(Locale.ROOT) }
            EntrySortOrder.SizeDesc -> compareByDescending<NoteItem> { it.sizeBytes }
                .thenBy { it.name.lowercase(Locale.ROOT) }
            EntrySortOrder.SizeAsc -> compareBy<NoteItem> { it.sizeBytes }
                .thenBy { it.name.lowercase(Locale.ROOT) }
        }
        return matched.sortedWith(comparator)
    }

    companion object {
        fun defaultGroups(): List<NoteGroup> = emptyList()

        fun defaultTestNote(): NoteItem = NoteItem(
            id = "note_demo_test_md",
            name = RealFileStorage.DEMO_TEST_FILE_NAME,
            groupId = NoteGroup.UNGROUPED_ID,
            modifiedAtMs = computeDemoPastTimestampMs(),
            content = """
# Test

这是一个用于验证编辑、编辑器与时间显示规则的测试文件。
            """.trimIndent(),
        )

        fun defaultNotes(): List<NoteItem> = listOf(defaultTestNote())
    }
}

fun formatNoteTimestamp(millis: Long): String = formatSmartEntryTimestamp(millis)

/**
 * 轻量本地持久化（使用 Android 内置 org.json，零外部依赖）。
 */
object NotesLocalStorage {
    private const val LEGACY_FILE_NAME = "termux_x_notes_v1.json"
    private const val FILE_NAME = "termux_x_notes_v2.json"
    private val LEGACY_DEMO_GROUP_IDS = setOf("grp_commands", "grp_snippets")
    private val LEGACY_DEMO_NOTE_IDS = setOf("note_welcome", "note_shell", "note_demo_html")

    fun load(context: Context): NotesStoreState {
        val currentFile = File(context.filesDir, FILE_NAME)
        if (currentFile.exists()) {
            return parseFile(currentFile).getOrElse { NotesStoreState() }
        }
        val legacyFile = File(context.filesDir, LEGACY_FILE_NAME)
        if (legacyFile.exists()) {
            val migrated = parseFile(legacyFile).map { legacy ->
                val userGroups = legacy.groups.filterNot { it.id in LEGACY_DEMO_GROUP_IDS }
                val validGroupIds = userGroups.map { it.id }.toSet()
                val userNotes = legacy.notes
                    .filterNot { it.id in LEGACY_DEMO_NOTE_IDS }
                    .map { note ->
                        if (note.groupId.isNotEmpty() && note.groupId !in validGroupIds) {
                            note.copy(groupId = NoteGroup.UNGROUPED_ID)
                        } else {
                            note
                        }
                    }
                val finalNotes = userNotes.ifEmpty { NotesStoreState.defaultNotes() }
                val selectedGroup = if (legacy.selectedGroupId == NoteGroup.ALL_ID || legacy.selectedGroupId in validGroupIds) {
                    legacy.selectedGroupId
                } else {
                    NoteGroup.ALL_ID
                }
                legacy.copy(
                    groups = userGroups,
                    notes = finalNotes,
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

    private fun parseFile(file: File): Result<NotesStoreState> = runCatching {
        val root = JSONObject(file.readText(Charsets.UTF_8))
        val groupsJson = root.optJSONArray("groups") ?: JSONArray()
        val groups = buildList {
            for (i in 0 until groupsJson.length()) {
                val obj = groupsJson.getJSONObject(i)
                val id = obj.optString("id")
                val name = obj.optString("name")
                if (id.isNotEmpty() && name.isNotEmpty()) {
                    add(NoteGroup(id = id, name = name, deletable = true))
                }
            }
        }
        val notesJson = root.optJSONArray("notes") ?: JSONArray()
        val notes = buildList {
            for (i in 0 until notesJson.length()) {
                val obj = notesJson.getJSONObject(i)
                add(
                    NoteItem(
                        id = obj.optString("id"),
                        name = obj.optString("name"),
                        groupId = obj.optString("groupId", NoteGroup.UNGROUPED_ID),
                        content = obj.optString("content", ""),
                        modifiedAtMs = obj.optLong("modifiedAtMs", System.currentTimeMillis()),
                    ),
                )
            }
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

    fun save(context: Context, state: NotesStoreState) {
        runCatching {
            val root = JSONObject().apply {
                put("selectedGroupId", state.selectedGroupId)
                put("sortOrder", state.sortOrder.name)
                put(
                    "editorPrefs",
                    JSONObject().apply {
                        put("prefsVersion", 3)
                        put("fontSizeSp", state.editorPrefs.fontSizeSp.toDouble())
                        put("lineHeightMultiplier", state.editorPrefs.lineHeightMultiplier.toDouble())
                        put("tabSize", state.editorPrefs.tabSize)
                        put("softTab", state.editorPrefs.softTab)
                        put("showLineNumbers", state.editorPrefs.showLineNumbers)
                        put("wordWrap", state.editorPrefs.wordWrap)
                        put("autoIndent", state.editorPrefs.autoIndent)
                        put("autoCloseBrackets", state.editorPrefs.autoCloseBrackets)
                        put("autoCloseTags", state.editorPrefs.autoCloseTags)
                        put("wordCompletion", state.editorPrefs.wordCompletion)
                        put("codeFolding", state.editorPrefs.codeFolding)
                        put("rainbowBrackets", state.editorPrefs.rainbowBrackets)
                        put("autosaveDelayMs", state.editorPrefs.autosaveDelayMs)
                    },
                )
                put(
                    "groups",
                    JSONArray().apply {
                        state.groups.forEach { g ->
                            put(
                                JSONObject().apply {
                                    put("id", g.id)
                                    put("name", g.name)
                                },
                            )
                        }
                    },
                )
                put(
                    "notes",
                    JSONArray().apply {
                        state.notes.forEach { n ->
                            put(
                                JSONObject().apply {
                                    put("id", n.id)
                                    put("name", n.name)
                                    put("groupId", n.groupId)
                                    put("content", n.content)
                                    put("modifiedAtMs", n.modifiedAtMs)
                                },
                            )
                        }
                    },
                )
            }
            val file = File(context.filesDir, FILE_NAME)
            val temp = File(context.filesDir, "$FILE_NAME.tmp")
            temp.writeText(root.toString(), Charsets.UTF_8)
            if (!temp.renameTo(file)) {
                file.writeText(root.toString(), Charsets.UTF_8)
                temp.delete()
            }
        }
    }
}
