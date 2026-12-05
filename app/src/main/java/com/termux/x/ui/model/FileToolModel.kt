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

@Immutable
data class FileNode(
    val id: String,
    val name: String,
    val type: FileEntryType,
    val sizeText: String = "",
    val children: List<FileNode> = emptyList(),
) {
    val isDirectory: Boolean
        get() = type == FileEntryType.Folder || type == FileEntryType.ProjectFolder

    val subtitle: String
        get() = when (type) {
            FileEntryType.Folder -> "文件夹"
            FileEntryType.ProjectFolder -> "项目目录"
            FileEntryType.File -> sizeText.ifEmpty { "0 B" }
        }
}

object FileToolMockData {

    fun initialDirectoryTree(): List<FileNode> = listOf(
        FileNode(
            id = "dir_src",
            name = "src",
            type = FileEntryType.Folder,
            children = listOf(
                FileNode(
                    id = "dir_src_ui",
                    name = "ui",
                    type = FileEntryType.Folder,
                    children = listOf(
                        FileNode("file_theme", "Theme.kt", FileEntryType.File, "1.8 KB"),
                        FileNode("file_screen", "Screen.kt", FileEntryType.File, "6.2 KB"),
                    ),
                ),
                FileNode("file_app_kt", "App.kt", FileEntryType.File, "3.1 KB"),
                FileNode("file_utils_kt", "Utils.kt", FileEntryType.File, "1.4 KB"),
            ),
        ),
        FileNode(
            id = "dir_storage",
            name = "storage",
            type = FileEntryType.Folder,
            children = listOf(
                FileNode("dir_downloads", "downloads", FileEntryType.Folder),
                FileNode("dir_shared", "shared", FileEntryType.Folder),
                FileNode("file_storage_note", "mount.info", FileEntryType.File, "0.6 KB"),
            ),
        ),
        FileNode("file_readme", "README.md", FileEntryType.File, "2.4 KB"),
        FileNode("file_main_py", "main.py", FileEntryType.File, "2.4 KB"),
    )

    fun initialProjectTree(): List<FileNode> = listOf(
        FileNode(
            id = "proj_dev",
            name = "开发",
            type = FileEntryType.ProjectFolder,
            children = listOf(
                FileNode("proj_dev_src", "src", FileEntryType.Folder),
                FileNode("proj_dev_readme", "README.md", FileEntryType.File, "1.9 KB"),
                FileNode("proj_dev_gradle", "build.gradle.kts", FileEntryType.File, "1.2 KB"),
            ),
        ),
        FileNode(
            id = "proj_test",
            name = "测试",
            type = FileEntryType.ProjectFolder,
            children = listOf(
                FileNode("proj_test_cases", "cases", FileEntryType.Folder),
                FileNode("proj_test_report", "report.txt", FileEntryType.File, "3.5 KB"),
            ),
        ),
        FileNode(
            id = "proj_design",
            name = "设计",
            type = FileEntryType.ProjectFolder,
            children = listOf(
                FileNode("proj_design_tokens", "tokens.md", FileEntryType.File, "1.1 KB"),
                FileNode("proj_design_spec", "layout.md", FileEntryType.File, "2.0 KB"),
            ),
        ),
        FileNode(
            id = "proj_docs",
            name = "文档",
            type = FileEntryType.ProjectFolder,
            children = listOf(
                FileNode("proj_docs_guide", "guide.md", FileEntryType.File, "4.2 KB"),
                FileNode("proj_docs_notes", "notes.md", FileEntryType.File, "0.9 KB"),
            ),
        ),
    )

    /**
     * 文件夹优先，文件在后；列表与网格共享同一排序结果。
     */
    fun sortNodes(nodes: List<FileNode>): List<FileNode> =
        nodes.sortedWith(
            compareBy<FileNode> { if (it.isDirectory) 0 else 1 },
        )

    fun resolveNodes(root: List<FileNode>, pathSegments: List<String>): List<FileNode> {
        var current = root
        for (segment in pathSegments) {
            val match = current.firstOrNull { it.isDirectory && it.name == segment }
                ?: return emptyList()
            current = match.children
        }
        return sortNodes(current)
    }

    fun addNodeAtPath(
        root: List<FileNode>,
        pathSegments: List<String>,
        newNode: FileNode,
    ): List<FileNode> {
        if (pathSegments.isEmpty()) {
            return sortNodes(root + newNode)
        }
        val head = pathSegments.first()
        val tail = pathSegments.drop(1)
        return root.map { node ->
            if (node.isDirectory && node.name == head) {
                node.copy(children = addNodeAtPath(node.children, tail, newNode))
            } else {
                node
            }
        }
    }
}
