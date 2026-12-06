package com.termux.x.ui.model

import androidx.compose.runtime.Immutable

enum class FileToolSection(
    val title: String,
    val rootDisplayPath: String,
) {
    Directory(title = "目录", rootDisplayPath = "~/home"),
    Project(title = "项目", rootDisplayPath = "~/project-storage"),
}

enum class FileViewMode {
    List,
    Grid,
}

enum class FileEntryType {
    Folder,
    ProjectFolder,
    File,
}

enum class FileOperation {
    Compress,
    Path,
    Properties,
    Terminal,
    Copy,
    Move,
    Rename,
    Delete,
}

enum class DirectoryPickerPurpose {
    Copy,
    Move,
    Compress,
}

@Immutable
data class FileActionAvailability(
    val compress: Boolean = false,
    val path: Boolean = false,
    val properties: Boolean = false,
    val terminal: Boolean = false,
    val copy: Boolean = false,
    val move: Boolean = false,
    val rename: Boolean = false,
    val delete: Boolean = false,
)

@Immutable
data class FileNode(
    val id: String,
    val name: String,
    val type: FileEntryType,
    val sizeBytes: Long = 0L,
    val sizeText: String = "",
    val modifiedTime: String = "2026-12-05 21:47",
    val permissions: String = if (type == FileEntryType.File) "rw-r--r-- (0644)" else "rwxr-xr-x (0755)",
    val content: String = "",
    val children: List<FileNode> = emptyList(),
) {
    val isDirectory: Boolean
        get() = type == FileEntryType.Folder || type == FileEntryType.ProjectFolder

    val subtitle: String
        get() = when (type) {
            FileEntryType.Folder -> "文件夹"
            FileEntryType.ProjectFolder -> "项目目录"
            FileEntryType.File -> sizeText.ifEmpty { formatFileSize(sizeBytes) }
        }

    val typeLabel: String
        get() = when (type) {
            FileEntryType.Folder -> "文件夹"
            FileEntryType.ProjectFolder -> "项目目录"
            FileEntryType.File -> "普通文件"
        }

    val shortTypeLabel: String
        get() = when (type) {
            FileEntryType.Folder -> "文件夹"
            FileEntryType.ProjectFolder -> "项目目录"
            FileEntryType.File -> "文件"
        }
}

fun formatFileSize(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format("%.1f KB", bytes / 1024.0)
    else -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
}

object FileToolMockData {
    const val REAL_HOME_PATH = "/data/data/com.termux/files/home"
    const val PROJECT_STORAGE_DIR_NAME = "project-storage"
    const val REAL_PROJECT_STORAGE_PATH = "$REAL_HOME_PATH/$PROJECT_STORAGE_DIR_NAME"

    private fun mockTextFile(
        id: String,
        name: String,
        modifiedTime: String,
        content: String,
    ): FileNode {
        val bytes = content.toByteArray(Charsets.UTF_8).size.toLong()
        return FileNode(
            id = id,
            name = name,
            type = FileEntryType.File,
            sizeBytes = bytes,
            sizeText = formatFileSize(bytes),
            modifiedTime = modifiedTime,
            content = content,
        )
    }

    /**
     * 统一虚拟 HOME 目录树：
     * - ~/home 对应 REAL_HOME_PATH；
     * - ~/project-storage 实际位于 HOME 下的 project-storage 目录，目录与项目视图共享同一棵树。
     */
    fun initialHomeTree(): List<FileNode> = sortNodes(
        listOf(
            FileNode(
                id = "sys_project_storage",
                name = PROJECT_STORAGE_DIR_NAME,
                type = FileEntryType.Folder,
                modifiedTime = "2026-12-05 20:10",
                children = listOf(
                    FileNode(
                        id = "proj_dev",
                        name = "开发",
                        type = FileEntryType.ProjectFolder,
                        modifiedTime = "2026-12-05 21:30",
                        children = listOf(
                            FileNode("proj_dev_docs", "docs", FileEntryType.Folder, modifiedTime = "2026-12-05 21:12"),
                            FileNode(
                                id = "proj_dev_src",
                                name = "src",
                                type = FileEntryType.Folder,
                                modifiedTime = "2026-12-05 21:25",
                                children = listOf(
                                    mockTextFile(
                                        id = "proj_dev_main",
                                        name = "Main.kt",
                                        modifiedTime = "2026-12-05 21:25",
                                        content = """
package com.termux.demo

fun main() {
    val greeting = "Hello from Termux-X!"
    println(greeting)
}
                                        """.trimIndent(),
                                    ),
                                ),
                            ),
                            mockTextFile(
                                id = "proj_dev_readme",
                                name = "README.md",
                                modifiedTime = "2026-12-05 21:20",
                                content = """
# 开发项目

用于存放日常脚本与源码模块。

- [x] 目录与项目双模式隔离
- [x] 内置原生代码编辑器与预览
                                """.trimIndent(),
                            ),
                            mockTextFile(
                                id = "proj_dev_gradle",
                                name = "build.gradle.kts",
                                modifiedTime = "2026-12-05 21:15",
                                content = """
plugins {
    kotlin("jvm") version "2.1.0"
}

repositories {
    mavenCentral()
}
                                """.trimIndent(),
                            ),
                        ),
                    ),
                    FileNode(
                        id = "proj_test",
                        name = "测试",
                        type = FileEntryType.ProjectFolder,
                        modifiedTime = "2026-12-05 20:45",
                        children = listOf(
                            FileNode("proj_test_cases", "cases", FileEntryType.Folder, modifiedTime = "2026-12-05 20:40"),
                            mockTextFile(
                                id = "proj_test_report",
                                name = "report.txt",
                                modifiedTime = "2026-12-05 20:45",
                                content = "Test suite passed: 18/18\nDuration: 0.42s\nStatus: OK",
                            ),
                        ),
                    ),
                    FileNode(
                        id = "proj_design",
                        name = "设计",
                        type = FileEntryType.ProjectFolder,
                        modifiedTime = "2026-12-05 20:20",
                        children = listOf(
                            mockTextFile(
                                id = "proj_design_tokens",
                                name = "tokens.md",
                                modifiedTime = "2026-12-05 20:18",
                                content = "# Tokyo Slate Theme\n\n- Canvas: `#1A1E26`\n- Editor: `#262B35`\n- Accent Blue: `#7AA2F7`\n- Terminal Green: `#9ECE6A`",
                            ),
                            mockTextFile(
                                id = "proj_design_spec",
                                name = "layout.md",
                                modifiedTime = "2026-12-05 20:20",
                                content = "# 布局规范\n\n1. 全屏边缘沉浸，适配 Android 16 圆角与安全区\n2. 统一底部弹窗家族与单手操作热区",
                            ),
                        ),
                    ),
                    FileNode(
                        id = "proj_docs",
                        name = "文档",
                        type = FileEntryType.ProjectFolder,
                        modifiedTime = "2026-12-05 20:15",
                        children = listOf(
                            mockTextFile(
                                id = "proj_docs_guide",
                                name = "guide.md",
                                modifiedTime = "2026-12-05 20:14",
                                content = "# 使用指南\n\n点击任意文件即可直接进入原生编辑器，长按进入批量管理模式。",
                            ),
                            mockTextFile(
                                id = "proj_docs_notes",
                                name = "notes.md",
                                modifiedTime = "2026-12-05 20:15",
                                content = "# 随手记\n\n> 保持界面克制、响应丝滑。",
                            ),
                        ),
                    ),
                ),
            ),
            FileNode(
                id = "dir_src",
                name = "src",
                type = FileEntryType.Folder,
                modifiedTime = "2026-12-05 21:40",
                children = listOf(
                    FileNode(
                        id = "dir_src_ui",
                        name = "ui",
                        type = FileEntryType.Folder,
                        modifiedTime = "2026-12-05 21:38",
                        children = listOf(
                            mockTextFile(
                                id = "file_theme",
                                name = "Theme.kt",
                                modifiedTime = "2026-12-05 21:35",
                                content = "object Palette {\n    const val BG = 0xFF141614\n    const val GREEN = 0xFF8CB53F\n}",
                            ),
                            mockTextFile(
                                id = "file_screen",
                                name = "Screen.kt",
                                modifiedTime = "2026-12-05 21:38",
                                content = "// Termux-X Screen Entry\nfun renderScreen() {\n    println(\"Ready\")\n}",
                            ),
                        ),
                    ),
                    mockTextFile(
                        id = "file_app_kt",
                        name = "App.kt",
                        modifiedTime = "2026-12-05 21:39",
                        content = "class App {\n    fun start() = println(\"Termux-X\")\n}",
                    ),
                    mockTextFile(
                        id = "file_utils_kt",
                        name = "Utils.kt",
                        modifiedTime = "2026-12-05 21:40",
                        content = "fun clamp(v: Int, min: Int, max: Int): Int = v.coerceIn(min, max)",
                    ),
                ),
            ),
            FileNode(
                id = "dir_storage",
                name = "storage",
                type = FileEntryType.Folder,
                modifiedTime = "2026-12-05 19:50",
                children = listOf(
                    FileNode("dir_downloads", "downloads", FileEntryType.Folder, modifiedTime = "2026-12-05 19:45"),
                    FileNode("dir_shared", "shared", FileEntryType.Folder, modifiedTime = "2026-12-05 19:48"),
                    mockTextFile(
                        id = "file_storage_note",
                        name = "mount.info",
                        modifiedTime = "2026-12-05 19:50",
                        content = "shared=/storage/emulated/0\ndownloads=/storage/emulated/0/Download",
                    ),
                ),
            ),
            mockTextFile(
                id = "file_readme",
                name = "README.md",
                modifiedTime = "2026-12-05 21:47",
                content = """
# Termux-X

面向 Android 16 的现代化极简终端与工具工作台。

## 特性
- **终端仿真**：严格 80 列等宽网格、可定制虚拟按键条与多会话管理
- **文件工具**：目录/项目双视图、批量管理与内置代码编辑器
- **轻量便签**：分组管理、多语言高亮、Markdown / HTML / JS 实时预览

```python
print("Welcome to Termux-X")
```
                """.trimIndent(),
            ),
            mockTextFile(
                id = "file_main_py",
                name = "main.py",
                modifiedTime = "2026-12-05 21:46",
                content = """
#!/usr/bin/env python3
\"\"\"Termux-X 示例脚本\"\"\"

import os
from datetime import datetime


def summarize_home(path: str) -> dict:
    entries = sorted(os.listdir(path)) if os.path.exists(path) else []
    return {
        "cwd": path,
        "count": len(entries),
        "timestamp": datetime.now().isoformat(timespec="seconds"),
    }


if __name__ == "__main__":
    info = summarize_home("/data/data/com.termux/files/home")
    for k, v in info.items():
        print(f"{k}: {v}")
                """.trimIndent(),
            ),
        ),
    )

    /**
     * 文件夹优先，文件在后；同类型内保持稳定顺序。列表、网格与目录选择器共用此排序器。
     */
    fun sortNodes(nodes: List<FileNode>): List<FileNode> =
        nodes.sortedWith(
            compareBy<FileNode> { if (it.isDirectory) 0 else 1 },
        )

    /**
     * 将界面当前模式路径映射为相对于 HOME 的真实分段路径。
     */
    fun toHomeSegments(section: FileToolSection, sectionSegments: List<String>): List<String> =
        when (section) {
            FileToolSection.Directory -> sectionSegments
            FileToolSection.Project -> listOf(PROJECT_STORAGE_DIR_NAME) + sectionSegments
        }

    /**
     * 生成真实绝对路径（不带 ~/home 别名）。
     */
    fun toRealAbsolutePath(homeSegments: List<String>, nodeName: String? = null): String {
        val all = if (nodeName != null) homeSegments + nodeName else homeSegments
        return if (all.isEmpty()) REAL_HOME_PATH else "$REAL_HOME_PATH/${all.joinToString("/")}"
    }

    /**
     * 生成用于界面路径栏的友好展示路径（~/home/... 或 ~/project-storage/...）。
     */
    fun toDisplayPath(homeSegments: List<String>): String = when {
        homeSegments.isEmpty() -> "~/home"
        homeSegments.first() == PROJECT_STORAGE_DIR_NAME -> {
            val rest = homeSegments.drop(1)
            if (rest.isEmpty()) "~/project-storage" else "~/project-storage/${rest.joinToString("/")}"
        }
        else -> "~/home/${homeSegments.joinToString("/")}"
    }

    fun isProjectStorageRoot(homeSegments: List<String>): Boolean =
        homeSegments.size == 1 && homeSegments[0] == PROJECT_STORAGE_DIR_NAME

    fun isProtectedProjectStorageDir(parentHomeSegments: List<String>, node: FileNode): Boolean =
        parentHomeSegments.isEmpty() && node.isDirectory && node.name == PROJECT_STORAGE_DIR_NAME

    /**
     * 按对象实际路径身份判断是否为项目根目录的一级项目目录（无论从「目录」还是「项目」入口进入均生效）。
     */
    fun isFirstLevelProjectDir(parentHomeSegments: List<String>, node: FileNode): Boolean =
        isProjectStorageRoot(parentHomeSegments) && node.isDirectory

    /**
     * 计算双排 8 个操作的精确可用性（严格遵循操作执行规则.txt 第一节与 01-操作状态.png）。
     */
    fun computeActionAvailability(
        selectedNodes: List<FileNode>,
        parentHomeSegments: List<String>,
    ): FileActionAvailability {
        val count = selectedNodes.size
        if (count == 0) return FileActionAvailability()

        val hasFirstLevelProject = selectedNodes.any { isFirstLevelProjectDir(parentHomeSegments, it) }
        val hasProtectedRoot = selectedNodes.any { isProtectedProjectStorageDir(parentHomeSegments, it) }

        return if (count == 1) {
            val single = selectedNodes.first()
            FileActionAvailability(
                compress = true,
                path = true,
                properties = true,
                terminal = single.isDirectory,
                copy = !hasProtectedRoot,
                move = !hasFirstLevelProject && !hasProtectedRoot,
                rename = !hasProtectedRoot,
                delete = !hasProtectedRoot,
            )
        } else {
            FileActionAvailability(
                compress = true,
                path = false,
                properties = false,
                terminal = false,
                copy = !hasProtectedRoot,
                move = !hasFirstLevelProject && !hasProtectedRoot,
                rename = false,
                delete = !hasProtectedRoot,
            )
        }
    }

    /**
     * 解析某路径下可见节点；目录根视图下若不显示系统保留 project-storage 也可浏览，此处直接完整展示以支持统一路径身份校验。
     */
    fun resolveNodes(
        homeRoot: List<FileNode>,
        homeSegments: List<String>,
        directoriesOnly: Boolean = false,
        excludeProjectStorageAtRoot: Boolean = false,
    ): List<FileNode> {
        var current = homeRoot
        for (segment in homeSegments) {
            val match = current.firstOrNull { it.isDirectory && it.name == segment }
                ?: return emptyList()
            current = match.children
        }
        val filtered = current.filter { node ->
            (!directoriesOnly || node.isDirectory) &&
                !(excludeProjectStorageAtRoot && homeSegments.isEmpty() && node.name == PROJECT_STORAGE_DIR_NAME)
        }
        return sortNodes(filtered)
    }

    fun calculateRecursiveStats(node: FileNode): Pair<Long, Int> {
        if (!node.isDirectory) return node.sizeBytes to 1
        var totalBytes = 0L
        var itemCount = 0
        for (child in node.children) {
            itemCount++
            if (child.isDirectory) {
                val (subBytes, subCount) = calculateRecursiveStats(child)
                totalBytes += subBytes
                itemCount += subCount
            } else {
                totalBytes += child.sizeBytes
            }
        }
        return totalBytes to itemCount
    }

    /**
     * 校验单个文件名或目录名是否合法（禁止空、仅空白、.、..、斜杠、反斜杠、NUL）。
     */
    fun validateSingleEntryName(raw: String): String? {
        if (raw.isEmpty() || raw.isBlank()) return "名称不能为空"
        if (raw == "." || raw == "..") return "名称不能为 . 或 .."
        if (raw.any { it == '/' || it == '\\' || it == '\u0000' }) return "名称不能包含路径分隔符或非法字符"
        return null
    }

    /**
     * 提取压缩包默认主名称（单选：目录原名，文件去掉最后一个非首位扩展名；多选：压缩包）。
     */
    fun defaultArchiveBaseName(selectedNodes: List<FileNode>): String {
        if (selectedNodes.size != 1) return "压缩包"
        val single = selectedNodes.first()
        if (single.isDirectory) return single.name
        val dotIndex = single.name.lastIndexOf('.')
        return if (dotIndex > 0) single.name.substring(0, dotIndex) else single.name
    }

    /**
     * 计算目标路径是否合法（覆盖复制、移动、压缩三大场景的全部冲突与项目根保护规则）。
     * 返回 null 表示允许确认执行，非 null 为具体拦截提示原因。
     */
    fun validateTransferTarget(
        purpose: DirectoryPickerPurpose,
        homeRoot: List<FileNode>,
        sourceParentSegments: List<String>,
        sourceNodes: List<FileNode>,
        targetSegments: List<String>,
        archiveFileName: String? = null,
    ): String? {
        if (sourceNodes.isEmpty()) return "未选择任何对象"

        // 禁止向项目存储根目录直接执行任何复制、移动或压缩保存操作，必须进入具体项目目录
        if (isProjectStorageRoot(targetSegments)) {
            return "请进入具体项目目录后再操作"
        }

        // 压缩保存至指定目录
        if (purpose == DirectoryPickerPurpose.Compress) {
            val zipName = archiveFileName ?: return "压缩包名称无效"
            val targetChildren = resolveNodes(homeRoot, targetSegments)
            if (targetChildren.any { it.name == zipName }) {
                return "目标目录存在同名文件"
            }
            // 禁止将压缩包保存到待压缩目录自身或其内部子目录
            for (src in sourceNodes) {
                if (src.isDirectory) {
                    val srcPath = sourceParentSegments + src.name
                    if (isSameOrDescendantPath(srcPath, targetSegments)) {
                        return "不能保存到待压缩目录内部"
                    }
                }
            }
            return null
        }

        // 复制 / 移动校验
        if (purpose == DirectoryPickerPurpose.Move && targetSegments == sourceParentSegments) {
            return "目标目录与原目录相同"
        }

        for (src in sourceNodes) {
            if (src.isDirectory) {
                val srcPath = sourceParentSegments + src.name
                if (isSameOrDescendantPath(srcPath, targetSegments)) {
                    return "不能操作到目录自身或其子目录"
                }
            }
        }

        val targetChildren = resolveNodes(homeRoot, targetSegments)
        val existingNames = targetChildren.map { it.name }.toSet()
        if (sourceNodes.any { it.name in existingNames }) {
            return "目标目录存在同名项"
        }

        return null
    }

    private fun isSameOrDescendantPath(ancestor: List<String>, candidate: List<String>): Boolean {
        if (candidate.size < ancestor.size) return false
        for (i in ancestor.indices) {
            if (candidate[i] != ancestor[i]) return false
        }
        return true
    }

    fun addNodeAtPath(
        homeRoot: List<FileNode>,
        targetHomeSegments: List<String>,
        newNode: FileNode,
    ): List<FileNode> {
        val adjustedNode = if (isProjectStorageRoot(targetHomeSegments) && newNode.isDirectory) {
            newNode.copy(type = FileEntryType.ProjectFolder)
        } else if (!isProjectStorageRoot(targetHomeSegments) && newNode.type == FileEntryType.ProjectFolder) {
            newNode.copy(type = FileEntryType.Folder)
        } else {
            newNode
        }
        return transformDirectoryChildren(homeRoot, targetHomeSegments) { children ->
            sortNodes(children + adjustedNode)
        }
    }

    fun renameNodeAtPath(
        homeRoot: List<FileNode>,
        parentHomeSegments: List<String>,
        nodeId: String,
        newName: String,
    ): List<FileNode> = transformDirectoryChildren(homeRoot, parentHomeSegments) { children ->
        sortNodes(
            children.map { child ->
                if (child.id == nodeId) child.copy(name = newName) else child
            },
        )
    }

    fun updateFileContentAtPath(
        homeRoot: List<FileNode>,
        parentHomeSegments: List<String>,
        nodeId: String,
        newContent: String,
    ): List<FileNode> {
        val bytes = newContent.toByteArray(Charsets.UTF_8).size.toLong()
        return transformDirectoryChildren(homeRoot, parentHomeSegments) { children ->
            children.map { child ->
                if (child.id == nodeId && !child.isDirectory) {
                    child.copy(
                        content = newContent,
                        sizeBytes = bytes,
                        sizeText = formatFileSize(bytes),
                        modifiedTime = "刚刚",
                    )
                } else {
                    child
                }
            }
        }
    }

    fun deleteNodesAtPath(
        homeRoot: List<FileNode>,
        parentHomeSegments: List<String>,
        nodeIds: Set<String>,
    ): List<FileNode> = transformDirectoryChildren(homeRoot, parentHomeSegments) { children ->
        children.filterNot { it.id in nodeIds }
    }

    fun cloneNodeWithFreshIds(node: FileNode, idGenerator: () -> String): FileNode =
        node.copy(
            id = idGenerator(),
            children = node.children.map { cloneNodeWithFreshIds(it, idGenerator) },
        )

    private fun transformDirectoryChildren(
        nodes: List<FileNode>,
        targetSegments: List<String>,
        transform: (List<FileNode>) -> List<FileNode>,
    ): List<FileNode> {
        if (targetSegments.isEmpty()) {
            return transform(nodes)
        }
        val head = targetSegments.first()
        val tail = targetSegments.drop(1)
        return nodes.map { node ->
            if (node.isDirectory && node.name == head) {
                node.copy(children = transformDirectoryChildren(node.children, tail, transform))
            } else {
                node
            }
        }
    }
}
