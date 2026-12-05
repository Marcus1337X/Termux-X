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
                                    FileNode("proj_dev_main", "Main.kt", FileEntryType.File, 3480L, "3.4 KB", "2026-12-05 21:25"),
                                ),
                            ),
                            FileNode("proj_dev_readme", "README.md", FileEntryType.File, 1945L, "1.9 KB", "2026-12-05 21:20"),
                            FileNode("proj_dev_gradle", "build.gradle.kts", FileEntryType.File, 1228L, "1.2 KB", "2026-12-05 21:15"),
                        ),
                    ),
                    FileNode(
                        id = "proj_test",
                        name = "测试",
                        type = FileEntryType.ProjectFolder,
                        modifiedTime = "2026-12-05 20:45",
                        children = listOf(
                            FileNode("proj_test_cases", "cases", FileEntryType.Folder, modifiedTime = "2026-12-05 20:40"),
                            FileNode("proj_test_report", "report.txt", FileEntryType.File, 3584L, "3.5 KB", "2026-12-05 20:45"),
                        ),
                    ),
                    FileNode(
                        id = "proj_design",
                        name = "设计",
                        type = FileEntryType.ProjectFolder,
                        modifiedTime = "2026-12-05 20:20",
                        children = listOf(
                            FileNode("proj_design_tokens", "tokens.md", FileEntryType.File, 1126L, "1.1 KB", "2026-12-05 20:18"),
                            FileNode("proj_design_spec", "layout.md", FileEntryType.File, 2048L, "2.0 KB", "2026-12-05 20:20"),
                        ),
                    ),
                    FileNode(
                        id = "proj_docs",
                        name = "文档",
                        type = FileEntryType.ProjectFolder,
                        modifiedTime = "2026-12-05 20:15",
                        children = listOf(
                            FileNode("proj_docs_guide", "guide.md", FileEntryType.File, 4300L, "4.2 KB", "2026-12-05 20:14"),
                            FileNode("proj_docs_notes", "notes.md", FileEntryType.File, 921L, "0.9 KB", "2026-12-05 20:15"),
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
                            FileNode("file_theme", "Theme.kt", FileEntryType.File, 1843L, "1.8 KB", "2026-12-05 21:35"),
                            FileNode("file_screen", "Screen.kt", FileEntryType.File, 6348L, "6.2 KB", "2026-12-05 21:38"),
                        ),
                    ),
                    FileNode("file_app_kt", "App.kt", FileEntryType.File, 3174L, "3.1 KB", "2026-12-05 21:39"),
                    FileNode("file_utils_kt", "Utils.kt", FileEntryType.File, 1433L, "1.4 KB", "2026-12-05 21:40"),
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
                    FileNode("file_storage_note", "mount.info", FileEntryType.File, 614L, "0.6 KB", "2026-12-05 19:50"),
                ),
            ),
            FileNode("file_readme", "README.md", FileEntryType.File, 2458L, "2.4 KB", "2026-12-05 21:47"),
            FileNode("file_main_py", "main.py", FileEntryType.File, 2458L, "2.4 KB", "2026-12-05 21:46"),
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

        // 压缩保存至指定目录
        if (purpose == DirectoryPickerPurpose.Compress) {
            if (isProjectStorageRoot(targetSegments)) {
                return "项目根目录仅允许目录，无法保存压缩包"
            }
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

        if (isProjectStorageRoot(targetSegments)) {
            if (sourceNodes.any { !it.isDirectory }) {
                return "项目根目录仅允许目录"
            }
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
