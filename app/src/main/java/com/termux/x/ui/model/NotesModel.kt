package com.termux.x.ui.model

import android.content.Context
import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 「工具」页内部子工具切换：文件管理器 / 便签。
 */
enum class ToolsSubTool(val title: String) {
    Files("文件"),
    Notes("便签"),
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
    val sortBy: NoteSortBy = NoteSortBy.ModifiedTime,
    val sortAscending: Boolean = false,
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

    fun filteredAndSortedNotes(query: String): List<NoteItem> {
        val byGroup = if (selectedGroupId == NoteGroup.ALL_ID) {
            notes
        } else {
            notes.filter { it.groupId == selectedGroupId }
        }
        val trimmedQuery = query.trim()
        val matched = if (trimmedQuery.isEmpty()) {
            byGroup
        } else {
            byGroup.filter { note ->
                note.name.contains(trimmedQuery, ignoreCase = true) ||
                    note.content.contains(trimmedQuery, ignoreCase = true)
            }
        }
        val comparator = when (sortBy) {
            NoteSortBy.ModifiedTime -> compareBy<NoteItem> { it.modifiedAtMs }
            NoteSortBy.Size -> compareBy<NoteItem> { it.sizeBytes }
            NoteSortBy.Name -> compareBy<NoteItem> { it.name.lowercase(Locale.ROOT) }
        }
        return if (sortAscending) {
            matched.sortedWith(comparator)
        } else {
            matched.sortedWith(comparator.reversed())
        }
    }

    companion object {
        fun defaultGroups(): List<NoteGroup> = listOf(
            NoteGroup(id = "grp_commands", name = "常用命令"),
            NoteGroup(id = "grp_snippets", name = "代码片段"),
        )

        fun defaultNotes(): List<NoteItem> {
            val now = System.currentTimeMillis()
            return listOf(
                NoteItem(
                    id = "note_welcome",
                    name = "使用说明.md",
                    groupId = NoteGroup.UNGROUPED_ID,
                    modifiedAtMs = now - 60_000L * 5,
                    content = """
# Termux-X 便签

随时记录灵感、命令与代码片段，点击底部 **预览** 可实时渲染 Markdown、HTML 与 JS。

## 核心能力
- [x] 纯原生高性能语法高亮与行号显示
- [x] 自动缩进、成对括号闭合、本地词汇补全
- [x] 文档内查找定位、撤销与重做
- [x] 与文件管理器互通，支持导出至任意目录

> 提示：在文件管理器中单击任意文本或代码文件，也会直接调用同一套编辑器打开。

```bash
pkg update && pkg upgrade
```
                    """.trimIndent(),
                ),
                NoteItem(
                    id = "note_shell",
                    name = "环境维护.sh",
                    groupId = "grp_commands",
                    modifiedAtMs = now - 60_000L * 42,
                    content = """
#!/data/data/com.termux/files/usr/bin/bash
# Termux 常用环境检查脚本

set -e

echo "=== 系统信息 ==="
uname -a

echo "=== 当前工作目录 ==="
pwd

echo "=== 存储空间 ==="
df -h ${'$'}HOME
                    """.trimIndent(),
                ),
                NoteItem(
                    id = "note_demo_html",
                    name = "卡片预览.html",
                    groupId = "grp_snippets",
                    modifiedAtMs = now - 60_000L * 120,
                    content = """
<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Leaf Green 预览</title>
  <style>
    body {
      margin: 0;
      padding: 24px;
      background: #262B35;
      color: #E6EDF7;
      font-family: monospace;
    }
    .card {
      padding: 18px;
      border-radius: 14px;
      background: #282E3D;
      border: 1px solid #7AA2F7;
    }
    button {
      margin-top: 12px;
      padding: 8px 16px;
      border-radius: 999px;
      border: 1px solid #7AA2F7;
      background: #1E232D;
      color: #9ECE6A;
      font-family: monospace;
    }
  </style>
</head>
<body>
  <div class="card">
    <h3>HTML 实时预览</h3>
    <p>点击下方按钮测试控制台输出：</p>
    <button onclick="ping()">运行测试</button>
  </div>
  <script>
    let count = 0;
    function ping() {
      count += 1;
      console.log("按钮已触发，次数 =", count);
    }
    console.log("预览页面加载完成");
  </script>
</body>
</html>
                    """.trimIndent(),
                ),
            )
        }
    }
}

private val noteTimeFormatter = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())

fun formatNoteTimestamp(millis: Long): String = synchronized(noteTimeFormatter) {
    noteTimeFormatter.format(Date(millis))
}

/**
 * 轻量本地持久化（使用 Android 内置 org.json，零外部依赖）。
 */
object NotesLocalStorage {
    private const val FILE_NAME = "termux_x_notes_v1.json"

    fun load(context: Context): NotesStoreState {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return NotesStoreState()
        return runCatching {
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
            val sortBy = NoteSortBy.entries.firstOrNull { it.name == root.optString("sortBy") }
                ?: NoteSortBy.ModifiedTime
            val sortAscending = root.optBoolean("sortAscending", false)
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
                sortBy = sortBy,
                sortAscending = sortAscending,
                editorPrefs = editorPrefs,
            )
        }.getOrElse { NotesStoreState() }
    }

    fun save(context: Context, state: NotesStoreState) {
        runCatching {
            val root = JSONObject().apply {
                put("selectedGroupId", state.selectedGroupId)
                put("sortBy", state.sortBy.name)
                put("sortAscending", state.sortAscending)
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
