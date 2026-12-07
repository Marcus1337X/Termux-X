package com.termux.x.ui.model

import android.content.Context
import androidx.compose.runtime.Immutable
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermission
import java.nio.file.attribute.PosixFilePermissions
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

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

/**
 * 「文件」页搜索范围：目录内搜索（含子目录）/ 全局搜索（由当前层级自动决定）。
 */
enum class FileSearchScope(val label: String) {
    InDirectory("目录内"),
    Global("全局"),
}

/**
 * 「文件」页搜索对象范围开关：全部 / 仅文件 / 仅目录。
 */
enum class FileSearchExcludeMode(val label: String) {
    None("全部"),
    ExcludeDirectories("文件"),
    ExcludeFiles("目录");

    fun next(): FileSearchExcludeMode = when (this) {
        None -> ExcludeDirectories
        ExcludeDirectories -> ExcludeFiles
        ExcludeFiles -> None
    }

    fun matches(node: FileNode): Boolean = when (this) {
        None -> true
        ExcludeDirectories -> !node.isDirectory
        ExcludeFiles -> node.isDirectory
    }
}

/**
 * 文件搜索命中结果（保留所属真实目录路径与匹配度分值，支持深层直接打开、跳转与操作）。
 */
@Immutable
data class FileSearchHit(
    val node: FileNode,
    val parentHomeSegments: List<String>,
    val displayParentPath: String,
    val matchScore: Int = 0,
)

/**
 * 目录 / 项目 / 便签统一排序方式（三端各自独立持久化，默认最新优先）。
 */
enum class EntrySortOrder(val label: String) {
    NewestFirst("最新优先"),
    OldestFirst("最早优先"),
    NameAsc("名称升序"),
    NameDesc("名称降序"),
    SizeDesc("从大到小"),
    SizeAsc("从小到大"),
}

/**
 * 目录 / 项目文件类型筛选模式（默认全部）。
 */
enum class FileTypeFilter(val label: String) {
    All("全部"),
    Image("图片"),
    Video("视频"),
    Audio("音频"),
    Document("文档"),
    Archive("压缩包"),
    Other("其他");

    fun matches(node: FileNode): Boolean {
        if (this == All) return true
        if (node.isDirectory) return false
        val ext = extractExtension(node.name)
        return when (this) {
            All -> true
            Image -> ext in IMAGE_EXTENSIONS
            Video -> ext in VIDEO_EXTENSIONS
            Audio -> ext in AUDIO_EXTENSIONS
            Document -> ext in DOCUMENT_EXTENSIONS
            Archive -> ext in ARCHIVE_EXTENSIONS
            Other -> ext !in IMAGE_EXTENSIONS &&
                ext !in VIDEO_EXTENSIONS &&
                ext !in AUDIO_EXTENSIONS &&
                ext !in DOCUMENT_EXTENSIONS &&
                ext !in ARCHIVE_EXTENSIONS
        }
    }

    companion object {
        private val IMAGE_EXTENSIONS = setOf(
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif",
            "svg", "ico", "avif", "tiff", "tif", "raw", "dng",
        )
        private val VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "mov", "avi", "webm", "flv", "wmv", "m4v",
            "3gp", "ts", "m2ts", "mpg", "mpeg",
        )
        private val AUDIO_EXTENSIONS = setOf(
            "mp3", "wav", "flac", "aac", "ogg", "m4a", "opus", "wma",
            "amr", "mid", "midi", "aiff",
        )
        private val DOCUMENT_EXTENSIONS = setOf(
            "md", "markdown", "txt", "pdf", "doc", "docx", "xls", "xlsx",
            "ppt", "pptx", "csv", "rtf", "odt", "ods", "odp", "wps",
            "et", "dps", "epub", "log",
        )
        private val ARCHIVE_EXTENSIONS = setOf(
            "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "tbz2",
            "xz", "txz", "zst", "lz4", "cab", "iso",
        )

        fun isArchiveFileName(fileName: String): Boolean =
            extractExtension(fileName) in ARCHIVE_EXTENSIONS

        private fun extractExtension(fileName: String): String {
            val dot = fileName.lastIndexOf('.')
            return if (dot > 0 && dot < fileName.lastIndex) {
                fileName.substring(dot + 1).lowercase(Locale.ROOT)
            } else {
                ""
            }
        }
    }
}

object FileToolSortPrefs {
    private const val PREFS_NAME = "termux_x_file_sort_prefs"
    private const val KEY_DIRECTORY_SORT = "directory_sort_order"
    private const val KEY_PROJECT_SORT = "project_sort_order"

    fun loadDirectorySort(context: Context): EntrySortOrder =
        loadKey(context, KEY_DIRECTORY_SORT)

    fun saveDirectorySort(context: Context, order: EntrySortOrder) {
        saveKey(context, KEY_DIRECTORY_SORT, order)
    }

    fun loadProjectSort(context: Context): EntrySortOrder =
        loadKey(context, KEY_PROJECT_SORT)

    fun saveProjectSort(context: Context, order: EntrySortOrder) {
        saveKey(context, KEY_PROJECT_SORT, order)
    }

    private fun loadKey(context: Context, key: String): EntrySortOrder {
        val raw = runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(key, null)
        }.getOrNull()
        return EntrySortOrder.entries.firstOrNull { it.name == raw } ?: EntrySortOrder.NewestFirst
    }

    private fun saveKey(context: Context, key: String, order: EntrySortOrder) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(key, order.name)
                .apply()
        }
    }
}

enum class FileEntryType {
    Folder,
    ProjectFolder,
    File,
}

enum class FileOperation {
    Compress,
    Extract,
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
    Extract,
}

@Immutable
data class FileActionAvailability(
    val compress: Boolean = false,
    val extract: Boolean = false,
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
    val modifiedTime: String = "",
    val modifiedAtMs: Long = 0L,
    val permissions: String = if (type == FileEntryType.File) "rw-r--r-- (0644)" else "rwxr-xr-x (0755)",
    val content: String = "",
    val children: List<FileNode> = emptyList(),
) {
    val isDirectory: Boolean
        get() = type == FileEntryType.Folder || type == FileEntryType.ProjectFolder

    val subtitle: String
        get() = when (type) {
            FileEntryType.Folder -> "目录"
            FileEntryType.ProjectFolder -> "项目目录"
            FileEntryType.File -> sizeText.ifEmpty { formatFileSize(sizeBytes) }
        }

    val displayTime: String
        get() = formatSmartEntryTimestamp(resolveTimestampMs())

    val itemCount: Int
        get() = children.size

    val displaySize: String
        get() = if (isDirectory) {
            "$itemCount 项"
        } else {
            sizeText.ifEmpty { formatFileSize(sizeBytes) }
        }

    private fun resolveTimestampMs(): Long {
        if (modifiedAtMs > 0L) return modifiedAtMs
        return parseFullEntryTimestamp(modifiedTime) ?: System.currentTimeMillis()
    }

    val typeLabel: String
        get() = when (type) {
            FileEntryType.Folder -> "目录"
            FileEntryType.ProjectFolder -> "项目目录"
            FileEntryType.File -> "普通文件"
        }

    val shortTypeLabel: String
        get() = when (type) {
            FileEntryType.Folder -> "目录"
            FileEntryType.ProjectFolder -> "项目目录"
            FileEntryType.File -> "文件"
        }
}

private val todayTimeFormatter = SimpleDateFormat("HH:mm", Locale.US)
private val sameYearDateFormatter = SimpleDateFormat("M/dd", Locale.US)
private val crossYearDateFormatter = SimpleDateFormat("yyyy/M/dd", Locale.US)
private val fullDateTimeFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

/**
 * 统一时间显示规则：
 * - 当天操作：具体时间（如 11:55、01:12）
 * - 当年且超过当天：月不补零、日补两位（如 1/05、12/01）
 * - 跨年：开头加年份（如 2025/1/09）
 */
fun formatSmartEntryTimestamp(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val targetCal = Calendar.getInstance().apply { timeInMillis = millis }
    val isSameYear = nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR)
    val isSameDay = isSameYear && nowCal.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)
    val date = Date(millis)
    return when {
        isSameDay -> synchronized(todayTimeFormatter) { todayTimeFormatter.format(date) }
        isSameYear -> synchronized(sameYearDateFormatter) { sameYearDateFormatter.format(date) }
        else -> synchronized(crossYearDateFormatter) { crossYearDateFormatter.format(date) }
    }
}

/**
 * 生成超过当天的演示文件修改时间戳（3 天前 14:30）。
 */
fun computeDemoPastTimestampMs(nowMillis: Long = System.currentTimeMillis()): Long =
    Calendar.getInstance().apply {
        timeInMillis = nowMillis
        add(Calendar.DAY_OF_YEAR, -3)
        set(Calendar.HOUR_OF_DAY, 14)
        set(Calendar.MINUTE, 30)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

fun formatFullEntryTimestamp(millis: Long): String = synchronized(fullDateTimeFormatter) {
    fullDateTimeFormatter.format(Date(millis))
}

fun parseFullEntryTimestamp(raw: String): Long? {
    if (raw.isBlank() || raw == "刚刚") return null
    return synchronized(fullDateTimeFormatter) {
        runCatching { fullDateTimeFormatter.parse(raw)?.time }.getOrNull()
    }
}

fun formatFileSize(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
}

/**
 * 真实本地文件系统存储层：
 * - 根目录位于应用私有存储 files/home（~/home）
 * - 项目存储目录位于 files/home/project-storage（~/project-storage）
 * - 首次初始化仅保留唯一演示文件 Test.md（时间戳早于当天），所有增删改查/复制/移动/压缩均真实落盘。
 */
object RealFileStorage {
    private const val HOME_DIR_NAME = "home"
    private const val INIT_MARKER_NAME = ".home_initialized_v1"
    private const val MAX_SCAN_DEPTH = 24
    private const val MAX_EDITOR_FILE_BYTES = 4L * 1024L * 1024L

    const val DEMO_TEST_FILE_NAME = "Test.md"
    val DEMO_TEST_FILE_CONTENT = """
# Test

这是一个用于验证目录、编辑器与时间显示规则的测试文件。
    """.trimIndent()

    fun homeDir(context: Context): File = File(context.filesDir, HOME_DIR_NAME)

    fun projectStorageDir(context: Context): File =
        File(homeDir(context), FileToolMockData.PROJECT_STORAGE_DIR_NAME)

    fun resolveFile(context: Context, homeSegments: List<String>, name: String? = null): File {
        val root = homeDir(context)
        var target = root
        for (segment in homeSegments) {
            target = File(target, segment)
        }
        if (name != null) {
            target = File(target, name)
        }
        val rootCanonical = root.canonicalPath
        val targetCanonical = target.canonicalPath
        require(targetCanonical == rootCanonical || targetCanonical.startsWith("$rootCanonical${File.separator}")) {
            "非法路径访问"
        }
        return target
    }

    fun toRealAbsolutePath(context: Context, homeSegments: List<String>, nodeName: String? = null): String =
        runCatching { resolveFile(context, homeSegments, nodeName).absolutePath }.getOrElse {
            val all = if (nodeName != null) homeSegments + nodeName else homeSegments
            val base = homeDir(context).absolutePath
            if (all.isEmpty()) base else "$base/${all.joinToString("/")}"
        }

    fun ensureInitializedAndScan(context: Context): List<FileNode> {
        val home = homeDir(context)
        if (!home.exists()) home.mkdirs()
        val projectRoot = projectStorageDir(context)
        if (!projectRoot.exists()) projectRoot.mkdirs()

        val marker = File(context.filesDir, INIT_MARKER_NAME)
        if (!marker.exists()) {
            val demoFile = File(home, DEMO_TEST_FILE_NAME)
            if (!demoFile.exists()) {
                runCatching {
                    demoFile.writeText(DEMO_TEST_FILE_CONTENT, Charsets.UTF_8)
                    demoFile.setLastModified(computeDemoPastTimestampMs())
                }
            }
            runCatching { marker.createNewFile() }
        }
        return scanHomeTree(context)
    }

    fun scanHomeTree(context: Context): List<FileNode> {
        val home = homeDir(context)
        if (!home.exists()) home.mkdirs()
        val projectRoot = projectStorageDir(context)
        if (!projectRoot.exists()) projectRoot.mkdirs()
        return scanChildren(home, emptyList(), depth = 0)
    }

    private fun scanChildren(dir: File, parentSegments: List<String>, depth: Int): List<FileNode> {
        if (depth >= MAX_SCAN_DEPTH) return emptyList()
        val rawFiles = dir.listFiles() ?: return emptyList()
        val isUnderProjectRoot =
            parentSegments.size == 1 && parentSegments[0] == FileToolMockData.PROJECT_STORAGE_DIR_NAME
        val nodes = rawFiles.map { file ->
            val relSegments = parentSegments + file.name
            val relId = relSegments.joinToString("/")
            val isDir = file.isDirectory
            val isSymlink = runCatching { Files.isSymbolicLink(file.toPath()) }.getOrDefault(false)
            val entryType = when {
                !isDir -> FileEntryType.File
                isUnderProjectRoot -> FileEntryType.ProjectFolder
                else -> FileEntryType.Folder
            }
            val sizeBytes = if (isDir) 0L else file.length().coerceAtLeast(0L)
            val modMs = file.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
            val children = if (isDir && !isSymlink) {
                scanChildren(file, relSegments, depth + 1)
            } else {
                emptyList()
            }
            FileNode(
                id = relId,
                name = file.name,
                type = entryType,
                sizeBytes = sizeBytes,
                sizeText = if (isDir) "" else formatFileSize(sizeBytes),
                modifiedTime = formatFullEntryTimestamp(modMs),
                modifiedAtMs = modMs,
                permissions = readPosixPermissions(file),
                content = "",
                children = children,
            )
        }
        return FileToolMockData.sortNodes(nodes)
    }

    private fun readPosixPermissions(file: File): String = runCatching {
        val perms = Files.getPosixFilePermissions(file.toPath())
        val rwx = PosixFilePermissions.toString(perms)
        var mode = 0
        if (PosixFilePermission.OWNER_READ in perms) mode = mode or 0b100_000_000
        if (PosixFilePermission.OWNER_WRITE in perms) mode = mode or 0b010_000_000
        if (PosixFilePermission.OWNER_EXECUTE in perms) mode = mode or 0b001_000_000
        if (PosixFilePermission.GROUP_READ in perms) mode = mode or 0b000_100_000
        if (PosixFilePermission.GROUP_WRITE in perms) mode = mode or 0b000_010_000
        if (PosixFilePermission.GROUP_EXECUTE in perms) mode = mode or 0b000_001_000
        if (PosixFilePermission.OTHERS_READ in perms) mode = mode or 0b000_000_100
        if (PosixFilePermission.OTHERS_WRITE in perms) mode = mode or 0b000_000_010
        if (PosixFilePermission.OTHERS_EXECUTE in perms) mode = mode or 0b000_000_001
        String.format(Locale.US, "%s (%04o)", rwx, mode)
    }.getOrElse {
        if (file.isDirectory) "rwxr-xr-x (0755)" else "rw-r--r-- (0644)"
    }

    fun createEntry(
        context: Context,
        targetHomeSegments: List<String>,
        name: String,
        isDirectory: Boolean,
    ): Result<String> = runCatching {
        val target = resolveFile(context, targetHomeSegments, name)
        check(!target.exists()) { "目标已存在同名项" }
        val ok = if (isDirectory) {
            target.mkdirs()
        } else {
            target.parentFile?.mkdirs()
            target.createNewFile()
        }
        check(ok) { if (isDirectory) "创建文件夹失败" else "创建文件失败" }
        (targetHomeSegments + name).joinToString("/")
    }

    fun renameEntry(
        context: Context,
        parentHomeSegments: List<String>,
        oldName: String,
        newName: String,
    ): Result<String> = runCatching {
        val src = resolveFile(context, parentHomeSegments, oldName)
        val dst = resolveFile(context, parentHomeSegments, newName)
        check(src.exists()) { "原对象不存在" }
        check(!dst.exists()) { "目标名称已存在" }
        val moved = src.renameTo(dst)
        if (!moved) {
            Files.move(src.toPath(), dst.toPath())
        }
        dst.setLastModified(System.currentTimeMillis())
        (parentHomeSegments + newName).joinToString("/")
    }

    fun deleteEntries(
        context: Context,
        parentHomeSegments: List<String>,
        names: List<String>,
    ): Result<Int> = runCatching {
        var count = 0
        for (name in names) {
            val target = resolveFile(context, parentHomeSegments, name)
            if (target.exists()) {
                check(target.deleteRecursively()) { "删除失败：$name" }
                count++
            }
        }
        count
    }

    fun copyEntries(
        context: Context,
        sourceParentSegments: List<String>,
        names: List<String>,
        targetHomeSegments: List<String>,
    ): Result<Int> = runCatching {
        val now = System.currentTimeMillis()
        var count = 0
        for (name in names) {
            val src = resolveFile(context, sourceParentSegments, name)
            val dst = resolveFile(context, targetHomeSegments, name)
            check(src.exists()) { "源对象不存在：$name" }
            check(!dst.exists()) { "目标已存在同名项：$name" }
            dst.parentFile?.mkdirs()
            check(src.copyRecursively(dst, overwrite = false)) { "复制失败：$name" }
            dst.setLastModified(now)
            count++
        }
        count
    }

    fun moveEntries(
        context: Context,
        sourceParentSegments: List<String>,
        names: List<String>,
        targetHomeSegments: List<String>,
    ): Result<Int> = runCatching {
        val now = System.currentTimeMillis()
        var count = 0
        for (name in names) {
            val src = resolveFile(context, sourceParentSegments, name)
            val dst = resolveFile(context, targetHomeSegments, name)
            check(src.exists()) { "源对象不存在：$name" }
            check(!dst.exists()) { "目标已存在同名项：$name" }
            dst.parentFile?.mkdirs()
            val renamed = src.renameTo(dst)
            if (!renamed) {
                check(src.copyRecursively(dst, overwrite = false)) { "移动失败：$name" }
                check(src.deleteRecursively()) { "清理源文件失败：$name" }
            }
            dst.setLastModified(now)
            count++
        }
        count
    }

    fun compressToZip(
        context: Context,
        sourceParentSegments: List<String>,
        names: List<String>,
        targetHomeSegments: List<String>,
        zipFileName: String,
    ): Result<File> = runCatching {
        val zipFile = resolveFile(context, targetHomeSegments, zipFileName)
        check(!zipFile.exists()) { "目标目录存在同名文件" }
        zipFile.parentFile?.mkdirs()
        val buffer = ByteArray(16 * 1024)
        try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
                fun writeEntry(file: File, entryPath: String) {
                    if (file.isDirectory) {
                        val children = file.listFiles().orEmpty()
                        if (children.isEmpty()) {
                            zos.putNextEntry(ZipEntry("$entryPath/"))
                            zos.closeEntry()
                        } else {
                            for (child in children) {
                                writeEntry(child, "$entryPath/${child.name}")
                            }
                        }
                    } else {
                        zos.putNextEntry(ZipEntry(entryPath))
                        BufferedInputStream(FileInputStream(file)).use { bis ->
                            while (true) {
                                val read = bis.read(buffer)
                                if (read <= 0) break
                                zos.write(buffer, 0, read)
                            }
                        }
                        zos.closeEntry()
                    }
                }
                for (name in names) {
                    val src = resolveFile(context, sourceParentSegments, name)
                    check(src.exists()) { "待压缩对象不存在：$name" }
                    writeEntry(src, src.name)
                }
            }
            zipFile
        } catch (t: Throwable) {
            runCatching { zipFile.delete() }
            throw t
        }
    }

    /**
     * 解压本地压缩包至目标目录下的指定子文件夹（支持 .zip / .tar / .tar.gz / .tgz / .gz，含路径穿越防护）。
     */
    fun extractArchive(
        context: Context,
        sourceParentSegments: List<String>,
        archiveName: String,
        targetHomeSegments: List<String>,
        outputFolderName: String,
    ): Result<File> = runCatching {
        val archiveFile = resolveFile(context, sourceParentSegments, archiveName)
        check(archiveFile.exists() && archiveFile.isFile) { "压缩包不存在：$archiveName" }
        val outputDir = resolveFile(context, targetHomeSegments, outputFolderName)
        check(!outputDir.exists()) { "目标目录存在同名项：$outputFolderName" }

        val lowerName = archiveName.lowercase(Locale.ROOT)
        val isZip = lowerName.endsWith(".zip") || lowerName.endsWith(".jar") || lowerName.endsWith(".apk")
        val isTarGz = lowerName.endsWith(".tar.gz") || lowerName.endsWith(".tgz")
        val isTar = lowerName.endsWith(".tar")
        val isPlainGz = !isTarGz && lowerName.endsWith(".gz")

        if (!isZip && !isTarGz && !isTar && !isPlainGz) {
            val ext = archiveName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            error("暂不支持解压 .$ext 格式（支持 zip / tar / tar.gz / tgz / gz）")
        }

        check(outputDir.mkdirs()) { "无法创建解压目标目录" }
        val canonicalOut = outputDir.canonicalPath
        val buffer = ByteArray(16 * 1024)

        fun resolveSafeChild(entryName: String): File {
            val sanitized = entryName.replace('\\', '/').trimStart('/')
            val outFile = File(outputDir, sanitized)
            val outCanonical = outFile.canonicalPath
            check(outCanonical == canonicalOut || outCanonical.startsWith("$canonicalOut${File.separator}")) {
                "压缩包包含非法路径：$entryName"
            }
            return outFile
        }

        fun extractTarStream(input: InputStream) {
            val header = ByteArray(512)
            while (true) {
                var headerRead = 0
                while (headerRead < 512) {
                    val n = input.read(header, headerRead, 512 - headerRead)
                    if (n <= 0) break
                    headerRead += n
                }
                if (headerRead < 512 || header.all { it == 0.toByte() }) break

                val rawName = header.copyOfRange(0, 100)
                    .takeWhile { it != 0.toByte() }
                    .toByteArray()
                    .toString(Charsets.UTF_8)
                    .trim()
                val prefix = header.copyOfRange(345, 500)
                    .takeWhile { it != 0.toByte() }
                    .toByteArray()
                    .toString(Charsets.UTF_8)
                    .trim()
                val fullName = if (prefix.isNotEmpty()) "$prefix/$rawName" else rawName
                val sizeStr = header.copyOfRange(124, 136)
                    .takeWhile { it != 0.toByte() }
                    .toByteArray()
                    .toString(Charsets.US_ASCII)
                    .trim()
                val entrySize = sizeStr.toLongOrNull(8) ?: 0L
                val typeFlag = header[156].toInt().toChar()

                if (fullName.isNotEmpty()) {
                    val target = resolveSafeChild(fullName)
                    if (typeFlag == '5' || fullName.endsWith("/")) {
                        target.mkdirs()
                    } else if (typeFlag == '0' || typeFlag == '\u0000') {
                        target.parentFile?.mkdirs()
                        var remaining = entrySize
                        BufferedOutputStream(FileOutputStream(target)).use { bos ->
                            while (remaining > 0L) {
                                val toRead = minOf(remaining, buffer.size.toLong()).toInt()
                                val n = input.read(buffer, 0, toRead)
                                if (n <= 0) break
                                bos.write(buffer, 0, n)
                                remaining -= n
                            }
                        }
                    } else {
                        var toSkip = entrySize
                        while (toSkip > 0L) {
                            val n = input.read(buffer, 0, minOf(toSkip, buffer.size.toLong()).toInt())
                            if (n <= 0) break
                            toSkip -= n
                        }
                    }
                } else if (entrySize > 0L) {
                    var toSkip = entrySize
                    while (toSkip > 0L) {
                        val n = input.read(buffer, 0, minOf(toSkip, buffer.size.toLong()).toInt())
                        if (n <= 0) break
                        toSkip -= n
                    }
                }

                val pad = ((512L - (entrySize % 512L)) % 512L).toInt()
                var padLeft = pad
                while (padLeft > 0) {
                    val n = input.read(buffer, 0, minOf(padLeft, buffer.size))
                    if (n <= 0) break
                    padLeft -= n
                }
            }
        }

        try {
            when {
                isZip -> {
                    ZipInputStream(BufferedInputStream(FileInputStream(archiveFile))).use { zis ->
                        while (true) {
                            val entry = zis.nextEntry ?: break
                            val entryName = entry.name
                            if (entryName.isNotBlank()) {
                                val outFile = resolveSafeChild(entryName)
                                if (entry.isDirectory || entryName.endsWith("/")) {
                                    outFile.mkdirs()
                                } else {
                                    outFile.parentFile?.mkdirs()
                                    BufferedOutputStream(FileOutputStream(outFile)).use { bos ->
                                        while (true) {
                                            val read = zis.read(buffer)
                                            if (read <= 0) break
                                            bos.write(buffer, 0, read)
                                        }
                                    }
                                }
                            }
                            zis.closeEntry()
                        }
                    }
                }
                isTarGz -> {
                    GZIPInputStream(BufferedInputStream(FileInputStream(archiveFile))).use { gis ->
                        extractTarStream(gis)
                    }
                }
                isTar -> {
                    BufferedInputStream(FileInputStream(archiveFile)).use { bis ->
                        extractTarStream(bis)
                    }
                }
                isPlainGz -> {
                    val innerName = archiveName.dropLast(3).ifBlank { "extracted_file" }
                    val outFile = resolveSafeChild(innerName)
                    outFile.parentFile?.mkdirs()
                    GZIPInputStream(BufferedInputStream(FileInputStream(archiveFile))).use { gis ->
                        BufferedOutputStream(FileOutputStream(outFile)).use { bos ->
                            while (true) {
                                val read = gis.read(buffer)
                                if (read <= 0) break
                                bos.write(buffer, 0, read)
                            }
                        }
                    }
                }
            }
            outputDir.setLastModified(System.currentTimeMillis())
            outputDir
        } catch (t: Throwable) {
            runCatching { outputDir.deleteRecursively() }
            throw t
        }
    }

    fun readTextFile(
        context: Context,
        parentHomeSegments: List<String>,
        fileName: String,
    ): Result<String> = runCatching {
        val file = resolveFile(context, parentHomeSegments, fileName)
        check(file.exists() && file.isFile) { "文件不存在" }
        check(file.length() <= MAX_EDITOR_FILE_BYTES) { "文件过大，暂不支持文本编辑" }
        file.readText(Charsets.UTF_8)
    }

    fun writeTextFile(
        context: Context,
        parentHomeSegments: List<String>,
        fileName: String,
        content: String,
    ): Result<Unit> = runCatching {
        val file = resolveFile(context, parentHomeSegments, fileName)
        file.parentFile?.mkdirs()
        file.writeText(content, Charsets.UTF_8)
        file.setLastModified(System.currentTimeMillis())
    }

    fun exportFilesToDirectory(
        context: Context,
        items: List<Pair<String, String>>,
        targetHomeSegments: List<String>,
    ): Result<Int> = runCatching {
        val now = System.currentTimeMillis()
        var count = 0
        for ((fileName, content) in items) {
            val target = resolveFile(context, targetHomeSegments, fileName)
            check(!target.exists()) { "目标目录存在同名文件：$fileName" }
            target.parentFile?.mkdirs()
            target.writeText(content, Charsets.UTF_8)
            target.setLastModified(now)
            count++
        }
        count
    }
}

object FileToolMockData {
    const val REAL_HOME_PATH = "/data/data/com.termux.x/files/home"
    const val PROJECT_STORAGE_DIR_NAME = "project-storage"
    const val REAL_PROJECT_STORAGE_PATH = "$REAL_HOME_PATH/$PROJECT_STORAGE_DIR_NAME"

    /**
     * 无 Context 兜底树（实际运行时由 RealFileStorage.ensureInitializedAndScan 从真实本地磁盘加载）。
     */
    fun initialHomeTree(): List<FileNode> {
        val pastMs = computeDemoPastTimestampMs()
        val demoBytes = RealFileStorage.DEMO_TEST_FILE_CONTENT.toByteArray(Charsets.UTF_8).size.toLong()
        return sortNodes(
            listOf(
                FileNode(
                    id = PROJECT_STORAGE_DIR_NAME,
                    name = PROJECT_STORAGE_DIR_NAME,
                    type = FileEntryType.Folder,
                    modifiedAtMs = pastMs,
                    modifiedTime = formatFullEntryTimestamp(pastMs),
                    children = emptyList(),
                ),
                FileNode(
                    id = RealFileStorage.DEMO_TEST_FILE_NAME,
                    name = RealFileStorage.DEMO_TEST_FILE_NAME,
                    type = FileEntryType.File,
                    sizeBytes = demoBytes,
                    sizeText = formatFileSize(demoBytes),
                    modifiedAtMs = pastMs,
                    modifiedTime = formatFullEntryTimestamp(pastMs),
                    content = RealFileStorage.DEMO_TEST_FILE_CONTENT,
                ),
            ),
        )
    }

    /**
     * 文件夹始终优先、文件在后；同类型内按指定排序规则排列（按大小排序时文件夹按子项数量排列），同值按名称升序稳定兜底。
     */
    fun sortNodes(
        nodes: List<FileNode>,
        sortOrder: EntrySortOrder = EntrySortOrder.NewestFirst,
    ): List<FileNode> {
        val comparator: Comparator<FileNode> = when (sortOrder) {
            EntrySortOrder.NewestFirst -> compareBy<FileNode>(
                { if (it.isDirectory) 0 else 1 },
                { -it.modifiedAtMs },
                { it.name.lowercase(Locale.ROOT) },
            )
            EntrySortOrder.OldestFirst -> compareBy<FileNode>(
                { if (it.isDirectory) 0 else 1 },
                { it.modifiedAtMs },
                { it.name.lowercase(Locale.ROOT) },
            )
            EntrySortOrder.NameAsc -> compareBy<FileNode>(
                { if (it.isDirectory) 0 else 1 },
                { it.name.lowercase(Locale.ROOT) },
            )
            EntrySortOrder.NameDesc -> compareBy<FileNode> { if (it.isDirectory) 0 else 1 }
                .thenByDescending { it.name.lowercase(Locale.ROOT) }
            EntrySortOrder.SizeDesc -> compareBy<FileNode> { if (it.isDirectory) 0 else 1 }
                .thenByDescending { if (it.isDirectory) it.itemCount.toLong() else it.sizeBytes }
                .thenBy { it.name.lowercase(Locale.ROOT) }
            EntrySortOrder.SizeAsc -> compareBy<FileNode> { if (it.isDirectory) 0 else 1 }
                .thenBy { if (it.isDirectory) it.itemCount.toLong() else it.sizeBytes }
                .thenBy { it.name.lowercase(Locale.ROOT) }
        }
        return nodes.sortedWith(comparator)
    }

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
                extract = !single.isDirectory && FileTypeFilter.isArchiveFileName(single.name),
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
                extract = false,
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
        sortOrder: EntrySortOrder = EntrySortOrder.NewestFirst,
        typeFilter: FileTypeFilter = FileTypeFilter.All,
    ): List<FileNode> {
        var current = homeRoot
        for (segment in homeSegments) {
            val match = current.firstOrNull { it.isDirectory && it.name == segment }
                ?: return emptyList()
            current = match.children
        }
        val filtered = current.filter { node ->
            (!directoriesOnly || node.isDirectory) &&
                !(excludeProjectStorageAtRoot && homeSegments.isEmpty() && node.name == PROJECT_STORAGE_DIR_NAME) &&
                typeFilter.matches(node)
        }
        return sortNodes(filtered, sortOrder)
    }

    /**
     * 递归搜索文件/目录，并按匹配程度从高到低排序（不再强行将目录置顶于文件之上）：
     * - 根目录默认 Global（跨 ~/home 与 ~/project-storage）；子目录默认 InDirectory（仅当前目录及全部子目录）；
     * - 支持通过 excludeMode 排除目录或排除文件。
     */
    fun searchNodes(
        homeRoot: List<FileNode>,
        currentHomeSegments: List<String>,
        section: FileToolSection,
        query: String,
        scope: FileSearchScope,
        excludeMode: FileSearchExcludeMode = FileSearchExcludeMode.None,
        typeFilter: FileTypeFilter = FileTypeFilter.All,
    ): List<FileSearchHit> {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) return emptyList()
        val queryLower = trimmedQuery.lowercase(Locale.ROOT)

        fun computeMatchScore(node: FileNode, depth: Int): Int {
            val nameLower = node.name.lowercase(Locale.ROOT)
            val matchIndex = nameLower.indexOf(queryLower)
            if (matchIndex < 0) return -1

            val dotIndex = if (!node.isDirectory) nameLower.lastIndexOf('.') else -1
            val stemLower = if (dotIndex > 0) nameLower.substring(0, dotIndex) else nameLower

            val tierScore = when {
                nameLower == queryLower -> 10_000
                stemLower == queryLower -> 8_500
                nameLower.startsWith(queryLower) -> 7_000
                matchIndex > 0 && nameLower[matchIndex - 1] in charArrayOf('_', '-', '.', ' ', '/') -> 5_500
                else -> 4_000
            }
            val coverageBonus = ((queryLower.length.toFloat() / nameLower.length.coerceAtLeast(1)) * 500f).toInt()
            val positionPenalty = (matchIndex * 12).coerceAtMost(360)
            val depthPenalty = (depth * 8).coerceAtMost(120)
            return tierScore + coverageBonus - positionPenalty - depthPenalty
        }

        val results = mutableListOf<FileSearchHit>()

        fun walk(
            entries: List<FileNode>,
            parentSegments: List<String>,
            excludeProjectStorageAtHomeRoot: Boolean,
        ) {
            for (node in entries) {
                val isProjectContainer = parentSegments.isEmpty() &&
                    node.isDirectory &&
                    node.name == PROJECT_STORAGE_DIR_NAME
                if (isProjectContainer && excludeProjectStorageAtHomeRoot) {
                    continue
                }
                if (!isProjectContainer && excludeMode.matches(node) && typeFilter.matches(node)) {
                    val score = computeMatchScore(node, parentSegments.size)
                    if (score >= 0) {
                        results.add(
                            FileSearchHit(
                                node = node,
                                parentHomeSegments = parentSegments,
                                displayParentPath = toDisplayPath(parentSegments),
                                matchScore = score,
                            ),
                        )
                    }
                }
                if (node.isDirectory && node.children.isNotEmpty()) {
                    walk(
                        entries = node.children,
                        parentSegments = parentSegments + node.name,
                        excludeProjectStorageAtHomeRoot = false,
                    )
                }
            }
        }

        when (scope) {
            FileSearchScope.InDirectory -> {
                var startEntries = homeRoot
                for (segment in currentHomeSegments) {
                    val match = startEntries.firstOrNull { it.isDirectory && it.name == segment }
                        ?: return emptyList()
                    startEntries = match.children
                }
                walk(
                    entries = startEntries,
                    parentSegments = currentHomeSegments,
                    excludeProjectStorageAtHomeRoot = (section == FileToolSection.Directory && currentHomeSegments.isEmpty()),
                )
            }
            FileSearchScope.Global -> {
                walk(
                    entries = homeRoot,
                    parentSegments = emptyList(),
                    excludeProjectStorageAtHomeRoot = false,
                )
            }
        }

        // 严格按匹配程度降序排列；同分按名称短优先、修改时间新优先、名称升序稳定兜底
        return results.sortedWith(
            compareByDescending<FileSearchHit> { it.matchScore }
                .thenBy { it.node.name.length }
                .thenByDescending { it.node.modifiedAtMs }
                .thenBy { it.node.name.lowercase(Locale.ROOT) }
                .thenBy { it.displayParentPath },
        )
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
     * 校验普通文件名是否带有有效后缀（必须包含非首尾的点号且后缀非空白）。
     */
    fun hasValidFileExtension(raw: String): Boolean {
        val trimmed = raw.trim()
        val dotIndex = trimmed.lastIndexOf('.')
        return dotIndex > 0 && dotIndex < trimmed.lastIndex && trimmed.substring(dotIndex + 1).isNotBlank()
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
     * 提取解压默认目标文件夹名称（自动剥离 .tar.gz / .tar.bz2 / .tar.xz 或单层压缩后缀）。
     */
    fun defaultExtractFolderName(archiveName: String): String {
        val lower = archiveName.lowercase(Locale.ROOT)
        val compoundSuffix = listOf(".tar.gz", ".tar.bz2", ".tar.xz", ".tar.zst")
            .firstOrNull { lower.endsWith(it) && archiveName.length > it.length }
        if (compoundSuffix != null) {
            return archiveName.dropLast(compoundSuffix.length)
        }
        val dotIndex = archiveName.lastIndexOf('.')
        return if (dotIndex > 0) archiveName.substring(0, dotIndex) else "${archiveName}_extracted"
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

        // 解压保存至指定目录
        if (purpose == DirectoryPickerPurpose.Extract) {
            val folderName = archiveFileName ?: return "解压目录名称无效"
            val targetChildren = resolveNodes(homeRoot, targetSegments)
            if (targetChildren.any { it.name == folderName }) {
                return "目标目录存在同名项"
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
    ): List<FileNode> {
        val now = System.currentTimeMillis()
        val fullTime = formatFullEntryTimestamp(now)
        return transformDirectoryChildren(homeRoot, parentHomeSegments) { children ->
            sortNodes(
                children.map { child ->
                    if (child.id == nodeId) {
                        child.copy(name = newName, modifiedAtMs = now, modifiedTime = fullTime)
                    } else {
                        child
                    }
                },
            )
        }
    }

    fun updateFileContentAtPath(
        homeRoot: List<FileNode>,
        parentHomeSegments: List<String>,
        nodeId: String,
        newContent: String,
    ): List<FileNode> {
        val bytes = newContent.toByteArray(Charsets.UTF_8).size.toLong()
        val now = System.currentTimeMillis()
        val fullTime = formatFullEntryTimestamp(now)
        return transformDirectoryChildren(homeRoot, parentHomeSegments) { children ->
            children.map { child ->
                if (child.id == nodeId && !child.isDirectory) {
                    child.copy(
                        content = newContent,
                        sizeBytes = bytes,
                        sizeText = formatFileSize(bytes),
                        modifiedAtMs = now,
                        modifiedTime = fullTime,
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

    fun cloneNodeWithFreshIds(node: FileNode, idGenerator: () -> String): FileNode {
        val now = System.currentTimeMillis()
        val fullTime = formatFullEntryTimestamp(now)
        return node.copy(
            id = idGenerator(),
            modifiedAtMs = now,
            modifiedTime = fullTime,
            children = node.children.map { cloneNodeWithFreshIds(it, idGenerator) },
        )
    }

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
