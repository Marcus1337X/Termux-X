package com.termux.x.ui.model

import android.content.Context
import android.os.Build
import android.system.Os
import android.system.OsConstants
import androidx.compose.runtime.Immutable
import com.termux.x.BuildConfig
import com.termux.x.backend.SharedTermuxEnvironment
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.TimeZone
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
    val knownChildCount: Int? = null,
    val childrenUnlisted: Boolean = false,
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

    val fullModifiedTime: String
        get() = if (modifiedTime.isEmpty() && modifiedAtMs > 0L) {
            formatFullEntryTimestamp(modifiedAtMs)
        } else {
            modifiedTime
        }

    val itemCount: Int
        get() = knownChildCount ?: children.size

    val displaySize: String
        get() = if (isDirectory) {
            if (childrenUnlisted && knownChildCount == null) "" else "$itemCount 项"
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

private class SmartTimestampCache {
    var cachedOffsetMs: Long = 0L
    var cachedZoneCheckMs: Long = 0L
    var cachedNowDay: Long = Long.MIN_VALUE
    var cachedNowYear: Int = 0
}

private val entryTimestampCache = object : ThreadLocal<SmartTimestampCache>() {
    override fun initialValue(): SmartTimestampCache = SmartTimestampCache()
}

private const val MILLIS_PER_DAY = 86_400_000L

/**
 * Hinnant civil-from-days 算法：O(1) 纯整数算术将 Unix epoch day 转为 (year, month 1..12, day 1..31)，
 * 零 Calendar / TimeZone 克隆开销。
 */
private fun epochDayToYearMonthDay(epochDay: Long): Long {
    val z = epochDay + 719468L
    val era = (if (z >= 0L) z else z - 146096L) / 146097L
    val doe = z - era * 146097L
    val yoe = (doe - doe / 1460L + doe / 36524L - doe / 146096L) / 365L
    var y = yoe + era * 400L
    val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
    val mp = (5L * doy + 2L) / 153L
    val d = (doy - (153L * mp + 2L) / 5L + 1L).toInt()
    val m = (mp + if (mp < 10L) 3L else -9L).toInt()
    if (m <= 2) y += 1L
    return (y shl 16) or ((m.toLong() and 0xFFL) shl 8) or (d.toLong() and 0xFFL)
}

private val fullDateTimeFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

/**
 * 统一时间显示规则：
 * - 当天操作：具体时间（如 11:55、01:12）
 * - 当年且超过当天：月不补零、日补两位（如 1/05、12/01）
 * - 跨年：开头加年份（如 2025/1/09）
 */
fun formatSmartEntryTimestamp(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    val cache = checkNotNull(entryTimestampCache.get())
    if (kotlin.math.abs(nowMillis - cache.cachedZoneCheckMs) > 60_000L || cache.cachedNowDay == Long.MIN_VALUE) {
        val tz = TimeZone.getDefault()
        cache.cachedOffsetMs = tz.getOffset(nowMillis).toLong()
        cache.cachedZoneCheckMs = nowMillis
        val nowLocal = nowMillis + cache.cachedOffsetMs
        val nowDay = Math.floorDiv(nowLocal, MILLIS_PER_DAY)
        if (nowDay != cache.cachedNowDay) {
            cache.cachedNowDay = nowDay
            cache.cachedNowYear = (epochDayToYearMonthDay(nowDay) ushr 16).toInt()
        }
    }
    val localMs = millis + cache.cachedOffsetMs
    val day = Math.floorDiv(localMs, MILLIS_PER_DAY)
    if (day == cache.cachedNowDay) {
        val rem = Math.floorMod(localMs, MILLIS_PER_DAY)
        val hour = (rem / 3_600_000L).toInt()
        val minute = ((rem % 3_600_000L) / 60_000L).toInt()
        val chars = CharArray(5)
        chars[0] = ('0'.code + hour / 10).toChar()
        chars[1] = ('0'.code + hour % 10).toChar()
        chars[2] = ':'
        chars[3] = ('0'.code + minute / 10).toChar()
        chars[4] = ('0'.code + minute % 10).toChar()
        return String(chars)
    }
    val packed = epochDayToYearMonthDay(day)
    val year = (packed ushr 16).toInt()
    val month = ((packed ushr 8) and 0xFFL).toInt()
    val dom = (packed and 0xFFL).toInt()
    val chars = CharArray(10)
    var p = 0
    if (year != cache.cachedNowYear) {
        var y = year
        if (y in 1000..9999) {
            chars[p++] = ('0'.code + y / 1000).toChar()
            y %= 1000
            chars[p++] = ('0'.code + y / 100).toChar()
            y %= 100
            chars[p++] = ('0'.code + y / 10).toChar()
            chars[p++] = ('0'.code + y % 10).toChar()
            chars[p++] = '/'
        } else {
            return "$year/$month/${if (dom < 10) "0$dom" else "$dom"}"
        }
    }
    if (month >= 10) {
        chars[p++] = ('0'.code + month / 10).toChar()
        chars[p++] = ('0'.code + month % 10).toChar()
    } else {
        chars[p++] = ('0'.code + month).toChar()
    }
    chars[p++] = '/'
    chars[p++] = ('0'.code + dom / 10).toChar()
    chars[p++] = ('0'.code + dom % 10).toChar()
    return String(chars, 0, p)
}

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
 * 共存构建使用宿主的 HOME，预览构建使用自身的 files/home。项目位于 HOME 下的 project-storage。
 */
object RealFileStorage {
    private const val HOME_DIR_NAME = "home"
    private const val INIT_MARKER_NAME = ".home_initialized_v1"
    private const val MAX_SCAN_DEPTH = 24
    private const val MAX_EDITOR_FILE_BYTES = 4L * 1024L * 1024L

    internal const val LEGACY_SAMPLE_NAME = "Test.md"
    internal val LEGACY_SAMPLE_CONTENT = """
# Test

这是一个用于验证目录、编辑器与时间显示规则的测试文件。
    """.trimIndent()

    fun homeDir(context: Context): File =
        if (BuildConfig.COEXIST_BUILD) SharedTermuxEnvironment.home else File(context.filesDir, HOME_DIR_NAME)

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

    fun initialize(context: Context) {
        val localHome = File(context.filesDir, HOME_DIR_NAME)
        if (File(context.filesDir, INIT_MARKER_NAME).isFile && !isSymbolicLink(localHome)) {
            val sample = File(localHome, LEGACY_SAMPLE_NAME)
            runCatching {
                val status = Os.lstat(sample.absolutePath)
                if (OsConstants.S_ISREG(status.st_mode) &&
                    status.st_size == LEGACY_SAMPLE_CONTENT.toByteArray(Charsets.UTF_8).size.toLong() &&
                    sample.readText(Charsets.UTF_8) == LEGACY_SAMPLE_CONTENT
                ) {
                    sample.delete()
                }
            }
        }
        if (!BuildConfig.COEXIST_BUILD) {
            localHome.mkdirs()
            projectStorageDir(context).mkdirs()
        }
    }

    fun scanHomeTree(context: Context): List<FileNode> =
        scanChildren(homeDir(context), emptyList(), depth = 0)

    /** Lists the current directory without opening any of its children. */
    fun scanDirectory(
        context: Context,
        homeSegments: List<String>,
        previousEntries: List<FileNode> = emptyList(),
    ): List<FileNode> {
        val directory = resolveFile(context, homeSegments)
        if (FileToolMockData.isProjectStorageRoot(homeSegments) && !directory.exists()) return emptyList()
        val files = directory.listFiles() ?: error("无法读取目录：${directory.absolutePath}")
        val entries = scanChildren(
            dir = directory,
            parentSegments = homeSegments,
            depth = 0,
            depthLimit = 1,
            files = files,
            previousById = previousEntries.associateBy { it.id },
        )
        return if (entries.size == previousEntries.size &&
            entries.indices.all { entries[it] === previousEntries[it] }
        ) previousEntries else entries
    }

    fun loadDirectoryCounts(
        context: Context,
        homeSegments: List<String>,
        entries: List<FileNode>,
    ): List<FileNode> {
        val directory by lazy(LazyThreadSafetyMode.NONE) { resolveFile(context, homeSegments) }
        var updated: MutableList<FileNode>? = null
        entries.forEachIndexed { index, node ->
            if (Thread.currentThread().isInterrupted) throw InterruptedException()
            if (!node.childrenUnlisted || node.knownChildCount != null) return@forEachIndexed
            val child = File(directory, node.name)
            if (isSymbolicLink(child)) return@forEachIndexed
            val count = child.list()?.size ?: return@forEachIndexed
            val result = updated ?: entries.toMutableList().also { updated = it }
            result[index] = node.copy(knownChildCount = count)
        }
        return updated ?: entries
    }

    fun countDirectChildren(context: Context, homeSegments: List<String>): Int {
        val directory = resolveFile(context, homeSegments)
        if (!directory.isDirectory || isSymbolicLink(directory)) return 0
        return directory.list()?.size ?: 0
    }

    private class FlatSearchIndex(
        val rootKey: String,
        val builtAtMs: Long,
        val dirSegments: Array<List<String>>,
        val names: Array<String>,
        val parentDirIdx: IntArray,
        val flags: ByteArray, // bit0 = isDir, bit1 = isSymlink
        val sizes: LongArray,
        val modMs: LongArray,
        val modes: IntArray,
        val count: Int,
    )

    private const val SEARCH_INDEX_TTL_MS = 15_000L
    @Volatile
    private var cachedSearchIndex: FlatSearchIndex? = null

    fun invalidateSearchIndex() {
        cachedSearchIndex = null
    }

    private fun getOrBuildFlatIndex(
        rootDir: File,
        startSegments: List<String>,
        excludeProjectAtRoot: Boolean,
    ): FlatSearchIndex {
        val rootKey = "${rootDir.absolutePath}|${startSegments.joinToString("/")}|$excludeProjectAtRoot"
        val now = System.currentTimeMillis()
        val existing = cachedSearchIndex
        if (existing != null && existing.rootKey == rootKey && (now - existing.builtAtMs) < SEARCH_INDEX_TTL_MS) {
            return existing
        }

        val dirSegList = ArrayList<List<String>>(512)
        var namesArr = arrayOfNulls<String>(2048)
        var parentArr = IntArray(2048)
        var flagsArr = ByteArray(2048)
        var sizesArr = LongArray(2048)
        var modArr = LongArray(2048)
        var modesArr = IntArray(2048)
        var count = 0
        val fallbackNow = System.currentTimeMillis()

        fun ensureCapacity(needed: Int) {
            if (needed <= namesArr.size) return
            val next = (namesArr.size * 2).coerceAtLeast(needed)
            namesArr = namesArr.copyOf(next)
            parentArr = parentArr.copyOf(next)
            flagsArr = flagsArr.copyOf(next)
            sizesArr = sizesArr.copyOf(next)
            modArr = modArr.copyOf(next)
            modesArr = modesArr.copyOf(next)
        }

        fun walk(dir: File, parentSegments: List<String>, depth: Int, excludeProject: Boolean) {
            if (depth >= MAX_SCAN_DEPTH) return
            val names = dir.list() ?: return
            val dirPath = dir.absolutePath
            val pathPrefix = if (dirPath.endsWith(File.separatorChar)) dirPath else "$dirPath/"
            val dirIdx = dirSegList.size
            dirSegList.add(parentSegments)

            var subDirs: ArrayList<Pair<String, String>>? = null
            for (name in names) {
                if (Thread.currentThread().isInterrupted) throw InterruptedException()
                val isProjectContainer = parentSegments.isEmpty() && name == FileToolMockData.PROJECT_STORAGE_DIR_NAME
                if (isProjectContainer && excludeProject) continue

                val fullPath = pathPrefix + name
                val linkStat = runCatching { Os.lstat(fullPath) }.getOrNull() ?: continue
                val isSymlink = OsConstants.S_ISLNK(linkStat.st_mode)
                val stat = if (isSymlink) runCatching { Os.stat(fullPath) }.getOrNull() ?: linkStat else linkStat
                val isDir = OsConstants.S_ISDIR(stat.st_mode)

                if (!isProjectContainer) {
                    ensureCapacity(count + 1)
                    namesArr[count] = name
                    parentArr[count] = dirIdx
                    var f = 0
                    if (isDir) f = f or 1
                    if (isSymlink) f = f or 2
                    flagsArr[count] = f.toByte()
                    sizesArr[count] = if (isDir || OsConstants.S_ISLNK(stat.st_mode)) 0L else stat.st_size.coerceAtLeast(0L)
                    val modifiedAt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        stat.st_mtim.tv_sec * 1000L + stat.st_mtim.tv_nsec / 1_000_000L
                    } else {
                        File(fullPath).lastModified()
                    }
                    modArr[count] = modifiedAt.takeIf { it > 0L } ?: fallbackNow
                    modesArr[count] = stat.st_mode
                    count++
                }
                if (isDir && !isSymlink && depth + 1 < MAX_SCAN_DEPTH) {
                    if (subDirs == null) subDirs = ArrayList(8)
                    subDirs.add(name to fullPath)
                }
            }
            if (subDirs != null) {
                for ((subName, subPath) in subDirs) {
                    walk(File(subPath), parentSegments + subName, depth + 1, false)
                }
            }
        }

        walk(rootDir, startSegments, startSegments.size, excludeProjectAtRoot)

        @Suppress("UNCHECKED_CAST")
        val built = FlatSearchIndex(
            rootKey = rootKey,
            builtAtMs = System.currentTimeMillis(),
            dirSegments = dirSegList.toTypedArray(),
            names = namesArr.copyOf(count) as Array<String>,
            parentDirIdx = parentArr.copyOf(count),
            flags = flagsArr.copyOf(count),
            sizes = sizesArr.copyOf(count),
            modMs = modArr.copyOf(count),
            modes = modesArr.copyOf(count),
            count = count,
        )
        cachedSearchIndex = built
        return built
    }

    /**
     * 轻量扁平索引搜索：首次搜索建立极简扁平元数据数组（零 FileNode / 权限字符串 / 目录排序开销），
     * 后续按键与筛选切换零系统调用直接 O(N) 扫描，仅对最终命中项构造 FileNode。
     */
    fun searchFiles(
        context: Context,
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
        val asciiQuery = queryLower.all { it.code < 128 }

        val rootDir: File
        val startSegments: List<String>
        val excludeProjectAtRoot: Boolean
        when (scope) {
            FileSearchScope.Global -> {
                rootDir = homeDir(context)
                startSegments = emptyList()
                excludeProjectAtRoot = false
            }
            FileSearchScope.InDirectory -> {
                var dir = homeDir(context)
                for (segment in currentHomeSegments) {
                    dir = File(dir, segment)
                    if (isSymbolicLink(dir)) return emptyList()
                }
                rootDir = resolveFile(context, currentHomeSegments)
                startSegments = currentHomeSegments
                excludeProjectAtRoot = section == FileToolSection.Directory && currentHomeSegments.isEmpty()
            }
        }

        val index = getOrBuildFlatIndex(rootDir, startSegments, excludeProjectAtRoot)
        val results = ArrayList<FileSearchHit>(64)
        val names = index.names
        val parentIdx = index.parentDirIdx
        val flags = index.flags
        val sizes = index.sizes
        val mods = index.modMs
        val modes = index.modes
        val dirSegs = index.dirSegments
        val displayParents = arrayOfNulls<String>(dirSegs.size)
        val idPrefixes = arrayOfNulls<String>(dirSegs.size)

        for (i in 0 until index.count) {
            if ((i and 0x3FF) == 0 && Thread.currentThread().isInterrupted) throw InterruptedException()
            val f = flags[i].toInt()
            val isDir = (f and 1) != 0
            val modeOk = when (excludeMode) {
                FileSearchExcludeMode.None -> true
                FileSearchExcludeMode.ExcludeDirectories -> !isDir
                FileSearchExcludeMode.ExcludeFiles -> isDir
            }
            if (!modeOk) continue
            val name = names[i]
            val dIdx = parentIdx[i]
            val parentSegments = dirSegs[dIdx]
            val score = FileToolMockData.computeSearchMatchScore(name, isDir, queryLower, parentSegments.size, asciiQuery)
            if (score < 0) continue

            val isSymlink = (f and 2) != 0
            val isUnderProjectRoot =
                parentSegments.size == 1 && parentSegments[0] == FileToolMockData.PROJECT_STORAGE_DIR_NAME
            val entryType = when {
                !isDir -> FileEntryType.File
                isUnderProjectRoot -> FileEntryType.ProjectFolder
                else -> FileEntryType.Folder
            }
            val idPrefix = idPrefixes[dIdx] ?: (if (parentSegments.isEmpty()) "" else parentSegments.joinToString("/", postfix = "/")).also { idPrefixes[dIdx] = it }
            val node = FileNode(
                id = idPrefix + name,
                name = name,
                type = entryType,
                sizeBytes = sizes[i],
                modifiedAtMs = mods[i],
                permissions = formatPosixPermissions(modes[i]),
                content = "",
                children = emptyList(),
                knownChildCount = null,
                childrenUnlisted = isDir && !isSymlink,
            )
            if (typeFilter.matches(node)) {
                val displayParent = displayParents[dIdx]
                    ?: FileToolMockData.toDisplayPath(parentSegments).also { displayParents[dIdx] = it }
                results.add(
                    FileSearchHit(
                        node = node,
                        parentHomeSegments = parentSegments,
                        displayParentPath = displayParent,
                        matchScore = score,
                    ),
                )
            }
        }

        results.sortWith(FileToolMockData.SEARCH_HIT_COMPARATOR)
        return results
    }

    fun scanSearchDirectory(context: Context, segments: List<String>): List<FileNode> {
        var directory = homeDir(context)
        for (segment in segments) {
            directory = File(directory, segment)
            if (isSymbolicLink(directory)) return emptyList()
        }
        return scanChildren(resolveFile(context, segments), segments, depth = segments.size)
    }

    fun scanDirectoryTree(context: Context, homeSegments: List<String>): List<FileNode> =
        scanChildren(resolveFile(context, homeSegments), homeSegments, depth = 0)

    private fun scanChildren(
        dir: File,
        parentSegments: List<String>,
        depth: Int,
        depthLimit: Int = MAX_SCAN_DEPTH,
        files: Array<File>? = null,
        previousById: Map<String, FileNode> = emptyMap(),
    ): List<FileNode> {
        if (depth >= depthLimit) return emptyList()
        val rawFiles = files ?: dir.listFiles() ?: return emptyList()
        val isUnderProjectRoot =
            parentSegments.size == 1 && parentSegments[0] == FileToolMockData.PROJECT_STORAGE_DIR_NAME
        val idPrefix = if (parentSegments.isEmpty()) "" else parentSegments.joinToString("/", postfix = "/")
        val nodes = rawFiles.mapNotNull { file ->
            if (Thread.currentThread().isInterrupted) throw InterruptedException()
            val path = file.absolutePath
            val linkStat = runCatching { Os.lstat(path) }.getOrNull() ?: return@mapNotNull null
            val isSymlink = OsConstants.S_ISLNK(linkStat.st_mode)
            val stat = if (isSymlink) runCatching { Os.stat(path) }.getOrNull() ?: linkStat else linkStat
            val relId = idPrefix + file.name
            val isDir = OsConstants.S_ISDIR(stat.st_mode)
            val entryType = when {
                !isDir -> FileEntryType.File
                isUnderProjectRoot -> FileEntryType.ProjectFolder
                else -> FileEntryType.Folder
            }
            val sizeBytes = if (isDir || OsConstants.S_ISLNK(stat.st_mode)) 0L else stat.st_size.coerceAtLeast(0L)
            val modifiedAt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                stat.st_mtim.tv_sec * 1000L + stat.st_mtim.tv_nsec / 1_000_000L
            } else {
                file.lastModified()
            }
            val modMs = modifiedAt.takeIf { it > 0L } ?: System.currentTimeMillis()
            val canReadChildren = isDir && !isSymlink && depth + 1 < depthLimit
            val childrenUnlisted = isDir && !isSymlink && !canReadChildren
            val permissions = formatPosixPermissions(stat.st_mode)
            val cached = previousById[relId]?.takeIf { it.modifiedAtMs == modMs }
            if (cached != null && cached.type == entryType && cached.sizeBytes == sizeBytes &&
                cached.permissions == permissions && cached.childrenUnlisted == childrenUnlisted
            ) return@mapNotNull cached

            val children = if (canReadChildren) {
                scanChildren(file, parentSegments + file.name, depth + 1, depthLimit)
            } else {
                emptyList()
            }
            FileNode(
                id = relId,
                name = file.name,
                type = entryType,
                sizeBytes = sizeBytes,
                modifiedAtMs = modMs,
                permissions = permissions,
                content = "",
                children = children,
                knownChildCount = if (childrenUnlisted) cached?.knownChildCount else null,
                childrenUnlisted = childrenUnlisted,
            )
        }
        return FileToolMockData.sortNodes(nodes)
    }

    private fun isSymbolicLink(file: File): Boolean =
        runCatching { OsConstants.S_ISLNK(Os.lstat(file.absolutePath).st_mode) }.getOrDefault(false)

    private fun formatPosixPermissions(statMode: Int): String {
        val mode = statMode and 0b111_111_111
        return when (mode) {
            0b110_100_100 -> "rw-r--r-- (0644)"
            0b111_101_101 -> "rwxr-xr-x (0755)"
            0b110_000_000 -> "rw------- (0600)"
            0b111_000_000 -> "rwx------ (0700)"
            0b110_110_100 -> "rw-rw-r-- (0664)"
            0b111_111_101 -> "rwxrwxr-x (0775)"
            0b110_110_000 -> "rw-rw---- (0660)"
            0b111_111_000 -> "rwxrwx--- (0770)"
            0b110_100_000 -> "rw-r----- (0640)"
            0b111_101_000 -> "rwxr-x--- (0750)"
            0b100_100_100 -> "r--r--r-- (0444)"
            0b110_110_110 -> "rw-rw-rw- (0666)"
            0b111_111_111 -> "rwxrwxrwx (0777)"
            else -> {
                val rwx = CharArray(9)
                for (bit in 8 downTo 0) {
                    rwx[8 - bit] = if (mode and (1 shl bit) == 0) '-' else "rwx"[(8 - bit) % 3]
                }
                "${String(rwx)} (${mode.toString(8).padStart(4, '0')})"
            }
        }
    }

    private fun removeTree(file: File) {
        val mode = Os.lstat(file.absolutePath).st_mode
        if (OsConstants.S_ISDIR(mode)) {
            val children = checkNotNull(file.listFiles()) { "无法读取目录：${file.name}" }
            children.forEach(::removeTree)
        }
        check(file.delete()) { "删除失败：${file.name}" }
    }

    private fun copyTree(source: File, target: File) {
        val mode = Os.lstat(source.absolutePath).st_mode
        when {
            OsConstants.S_ISLNK(mode) -> Os.symlink(Os.readlink(source.absolutePath), target.absolutePath)
            OsConstants.S_ISDIR(mode) -> {
                check(target.mkdir()) { "无法创建目录：${target.name}" }
                val children = checkNotNull(source.listFiles()) { "无法读取目录：${source.name}" }
                children.forEach { copyTree(it, File(target, it.name)) }
            }
            OsConstants.S_ISREG(mode) -> source.copyTo(target)
            else -> error("暂不支持复制该文件类型：${source.name}")
        }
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
            Os.rename(src.absolutePath, dst.absolutePath)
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
                removeTree(target)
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
            copyTree(src, dst)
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
                copyTree(src, dst)
                removeTree(src)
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
                    val mode = Os.lstat(file.absolutePath).st_mode
                    check(OsConstants.S_ISDIR(mode) || OsConstants.S_ISREG(mode)) {
                        "无法压缩符号链接或特殊文件：${file.name}"
                    }
                    if (OsConstants.S_ISDIR(mode)) {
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

        val MAX_EXTRACT_BYTES = 512L * 1024L * 1024L
        val MAX_EXTRACT_ENTRIES = 50_000
        var totalExtractedBytes = 0L
        var totalExtractedEntries = 0

        fun checkExtractLimits(addedBytes: Int) {
            if (Thread.currentThread().isInterrupted) throw InterruptedException()
            totalExtractedBytes += addedBytes
            check(totalExtractedBytes <= MAX_EXTRACT_BYTES) { "压缩包解压体积超出安全上限" }
        }

        fun checkEntryLimit() {
            if (Thread.currentThread().isInterrupted) throw InterruptedException()
            totalExtractedEntries++
            check(totalExtractedEntries <= MAX_EXTRACT_ENTRIES) { "压缩包条目数量超出安全上限" }
        }

        fun extractTarStream(input: InputStream) {
            val header = ByteArray(512)
            var pendingLongName: String? = null
            while (true) {
                if (Thread.currentThread().isInterrupted) throw InterruptedException()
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
                val sizeStr = header.copyOfRange(124, 136)
                    .takeWhile { it != 0.toByte() }
                    .toByteArray()
                    .toString(Charsets.US_ASCII)
                    .trim()
                val entrySize = sizeStr.toLongOrNull(8) ?: 0L
                val typeFlag = header[156].toInt().toChar()

                if (typeFlag == 'L' && entrySize in 1L..65_536L) {
                    val nameBytes = ByteArray(entrySize.toInt())
                    var readOff = 0
                    while (readOff < nameBytes.size) {
                        val n = input.read(nameBytes, readOff, nameBytes.size - readOff)
                        if (n <= 0) break
                        readOff += n
                    }
                    pendingLongName = nameBytes.takeWhile { it != 0.toByte() }.toByteArray().toString(Charsets.UTF_8).trim()
                } else {
                    val fullName = pendingLongName ?: if (prefix.isNotEmpty()) "$prefix/$rawName" else rawName
                    pendingLongName = null

                    if (fullName.isNotEmpty()) {
                        checkEntryLimit()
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
                                    checkExtractLimits(n)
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
                                checkEntryLimit()
                                val outFile = resolveSafeChild(entryName)
                                if (entry.isDirectory || entryName.endsWith("/")) {
                                    outFile.mkdirs()
                                } else {
                                    outFile.parentFile?.mkdirs()
                                    BufferedOutputStream(FileOutputStream(outFile)).use { bos ->
                                        while (true) {
                                            val read = zis.read(buffer)
                                            if (read <= 0) break
                                            checkExtractLimits(read)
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
                    checkEntryLimit()
                    val innerName = archiveName.dropLast(3).ifBlank { "extracted_file" }
                    val outFile = resolveSafeChild(innerName)
                    outFile.parentFile?.mkdirs()
                    GZIPInputStream(BufferedInputStream(FileInputStream(archiveFile))).use { gis ->
                        BufferedOutputStream(FileOutputStream(outFile)).use { bos ->
                            while (true) {
                                val read = gis.read(buffer)
                                if (read <= 0) break
                                checkExtractLimits(read)
                                bos.write(buffer, 0, read)
                            }
                        }
                    }
                }
            }
            outputDir.setLastModified(System.currentTimeMillis())
            outputDir
        } catch (t: Throwable) {
            runCatching { removeTree(outputDir) }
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
        val len = file.length()
        check(len <= MAX_EDITOR_FILE_BYTES) { "文件过大，暂不支持文本编辑" }
        if (len > 0L) {
            val probeSize = minOf(len, 8192L).toInt()
            val probe = ByteArray(probeSize)
            val read = FileInputStream(file).use { it.read(probe) }
            for (i in 0 until read) {
                check(probe[i].toInt() != 0) { "检测到二进制内容，暂不支持以文本编辑" }
            }
        }
        file.readText(Charsets.UTF_8)
    }

    fun writeTextFile(
        context: Context,
        parentHomeSegments: List<String>,
        fileName: String,
        content: String,
    ): Result<Unit> = runCatching {
        val file = resolveFile(context, parentHomeSegments, fileName)
        val parent = file.parentFile
        parent?.mkdirs()
        val existingMode = runCatching { Os.lstat(file.absolutePath).st_mode and 0b111_111_111 }.getOrNull()
        val isSymlink = isSymbolicLink(file)
        if (!isSymlink && parent != null) {
            val temp = File(parent, ".${file.name}.${System.nanoTime()}.tmp")
            try {
                temp.writeText(content, Charsets.UTF_8)
                if (existingMode != null) {
                    runCatching { Os.chmod(temp.absolutePath, existingMode) }
                }
                try {
                    Os.rename(temp.absolutePath, file.absolutePath)
                } catch (_: Throwable) {
                    if (!temp.renameTo(file)) {
                        file.writeText(content, Charsets.UTF_8)
                        temp.delete()
                    }
                }
            } catch (t: Throwable) {
                runCatching { temp.delete() }
                throw t
            }
        } else {
            file.writeText(content, Charsets.UTF_8)
        }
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

    private val SORT_NEWEST_FIRST = Comparator<FileNode> { a, b ->
        val dirCmp = (if (a.isDirectory) 0 else 1) - (if (b.isDirectory) 0 else 1)
        if (dirCmp != 0) return@Comparator dirCmp
        val timeCmp = b.modifiedAtMs.compareTo(a.modifiedAtMs)
        if (timeCmp != 0) return@Comparator timeCmp
        a.name.compareTo(b.name, ignoreCase = true)
    }

    private val SORT_OLDEST_FIRST = Comparator<FileNode> { a, b ->
        val dirCmp = (if (a.isDirectory) 0 else 1) - (if (b.isDirectory) 0 else 1)
        if (dirCmp != 0) return@Comparator dirCmp
        val timeCmp = a.modifiedAtMs.compareTo(b.modifiedAtMs)
        if (timeCmp != 0) return@Comparator timeCmp
        a.name.compareTo(b.name, ignoreCase = true)
    }

    private val SORT_NAME_ASC = Comparator<FileNode> { a, b ->
        val dirCmp = (if (a.isDirectory) 0 else 1) - (if (b.isDirectory) 0 else 1)
        if (dirCmp != 0) return@Comparator dirCmp
        a.name.compareTo(b.name, ignoreCase = true)
    }

    private val SORT_NAME_DESC = Comparator<FileNode> { a, b ->
        val dirCmp = (if (a.isDirectory) 0 else 1) - (if (b.isDirectory) 0 else 1)
        if (dirCmp != 0) return@Comparator dirCmp
        b.name.compareTo(a.name, ignoreCase = true)
    }

    private val SORT_SIZE_DESC = Comparator<FileNode> { a, b ->
        val dirCmp = (if (a.isDirectory) 0 else 1) - (if (b.isDirectory) 0 else 1)
        if (dirCmp != 0) return@Comparator dirCmp
        val aSize = if (a.isDirectory) a.itemCount.toLong() else a.sizeBytes
        val bSize = if (b.isDirectory) b.itemCount.toLong() else b.sizeBytes
        val sizeCmp = bSize.compareTo(aSize)
        if (sizeCmp != 0) return@Comparator sizeCmp
        a.name.compareTo(b.name, ignoreCase = true)
    }

    private val SORT_SIZE_ASC = Comparator<FileNode> { a, b ->
        val dirCmp = (if (a.isDirectory) 0 else 1) - (if (b.isDirectory) 0 else 1)
        if (dirCmp != 0) return@Comparator dirCmp
        val aSize = if (a.isDirectory) a.itemCount.toLong() else a.sizeBytes
        val bSize = if (b.isDirectory) b.itemCount.toLong() else b.sizeBytes
        val sizeCmp = aSize.compareTo(bSize)
        if (sizeCmp != 0) return@Comparator sizeCmp
        a.name.compareTo(b.name, ignoreCase = true)
    }

    internal val SEARCH_HIT_COMPARATOR = Comparator<FileSearchHit> { a, b ->
        val scoreCmp = b.matchScore.compareTo(a.matchScore)
        if (scoreCmp != 0) return@Comparator scoreCmp
        val lenCmp = a.node.name.length.compareTo(b.node.name.length)
        if (lenCmp != 0) return@Comparator lenCmp
        val timeCmp = b.node.modifiedAtMs.compareTo(a.node.modifiedAtMs)
        if (timeCmp != 0) return@Comparator timeCmp
        val nameCmp = a.node.name.compareTo(b.node.name, ignoreCase = true)
        if (nameCmp != 0) return@Comparator nameCmp
        a.displayParentPath.compareTo(b.displayParentPath)
    }

    /**
     * 文件夹始终优先、文件在后；同类型内按指定排序规则排列（按大小排序时文件夹按子项数量排列），同值按名称升序稳定兜底。
     */
    fun sortNodes(
        nodes: List<FileNode>,
        sortOrder: EntrySortOrder = EntrySortOrder.NewestFirst,
    ): List<FileNode> {
        if (nodes.size <= 1) return nodes
        val comparator = when (sortOrder) {
            EntrySortOrder.NewestFirst -> SORT_NEWEST_FIRST
            EntrySortOrder.OldestFirst -> SORT_OLDEST_FIRST
            EntrySortOrder.NameAsc -> SORT_NAME_ASC
            EntrySortOrder.NameDesc -> SORT_NAME_DESC
            EntrySortOrder.SizeDesc -> SORT_SIZE_DESC
            EntrySortOrder.SizeAsc -> SORT_SIZE_ASC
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
     * 生成真实绝对路径（不带 ~ 别名）。
     */
    fun toRealAbsolutePath(homeSegments: List<String>, nodeName: String? = null): String {
        val all = if (nodeName != null) homeSegments + nodeName else homeSegments
        return if (all.isEmpty()) REAL_HOME_PATH else "$REAL_HOME_PATH/${all.joinToString("/")}"
    }

    /** Display the short path used by the file browser, search and directory picker. */
    fun toDisplayPath(homeSegments: List<String>): String {
        val isProjectPath = homeSegments.firstOrNull() == PROJECT_STORAGE_DIR_NAME
        val section = if (isProjectPath) FileToolSection.Project else FileToolSection.Directory
        val relative = if (isProjectPath) homeSegments.drop(1) else homeSegments
        return if (relative.isEmpty()) section.rootDisplayPath
        else section.rootDisplayPath + "/" + relative.joinToString("/")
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

    private fun indexOfAsciiIgnoreCase(name: String, queryLower: String): Int {
        val qLen = queryLower.length
        val maxStart = name.length - qLen
        if (maxStart < 0) return -1
        val firstLower = queryLower[0].code
        val firstUpper = if (firstLower in 'a'.code..'z'.code) firstLower - 32 else firstLower
        var i = 0
        while (i <= maxStart) {
            val c = name[i].code
            if (c == firstLower || c == firstUpper) {
                var j = 1
                while (j < qLen) {
                    var nc = name[i + j].code
                    if (nc in 'A'.code..'Z'.code) nc += 32
                    if (nc != queryLower[j].code) break
                    j++
                }
                if (j == qLen) return i
            }
            i++
        }
        return -1
    }

    private fun isPureAscii(s: String): Boolean {
        for (i in 0 until s.length) {
            if (s[i].code >= 128) return false
        }
        return true
    }

    internal fun computeSearchMatchScore(
        name: String,
        isDirectory: Boolean,
        queryLower: String,
        depth: Int,
        asciiQuery: Boolean = isPureAscii(queryLower),
    ): Int {
        val matchIndex = if (asciiQuery) {
            indexOfAsciiIgnoreCase(name, queryLower)
        } else {
            name.indexOf(queryLower, ignoreCase = true)
        }
        if (matchIndex < 0) return -1

        val nameLen = name.length
        val queryLen = queryLower.length
        val dotIndex = if (!isDirectory) name.lastIndexOf('.') else -1
        val stemLen = if (dotIndex > 0) dotIndex else nameLen

        val tierScore = when {
            nameLen == queryLen -> 10_000
            stemLen == queryLen && matchIndex == 0 -> 8_500
            matchIndex == 0 -> 7_000
            matchIndex > 0 && isSearchWordBoundary(name[matchIndex - 1]) -> 5_500
            else -> 4_000
        }
        val coverageBonus = ((queryLen.toFloat() / nameLen.coerceAtLeast(1)) * 500f).toInt()
        val positionPenalty = (matchIndex * 12).coerceAtMost(360)
        val depthPenalty = (depth * 8).coerceAtMost(120)
        return tierScore + coverageBonus - positionPenalty - depthPenalty
    }

    private fun isSearchWordBoundary(c: Char): Boolean =
        c == '_' || c == '-' || c == '.' || c == ' ' || c == '/'

    /**
     * 递归搜索文件/目录，并按匹配程度从高到低排序（不再强行将目录置顶于文件之上）：
     * - 根目录默认 Global（跨 HOME 与 ~/project-storage）；子目录默认 InDirectory（仅当前目录及全部子目录）；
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
        startsAtCurrentDirectory: Boolean = false,
    ): List<FileSearchHit> {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) return emptyList()
        val queryLower = trimmedQuery.lowercase(Locale.ROOT)
        val asciiQuery = queryLower.all { it.code < 128 }

        val results = ArrayList<FileSearchHit>(64)

        fun walk(
            entries: List<FileNode>,
            parentSegments: List<String>,
            excludeProjectStorageAtHomeRoot: Boolean,
        ) {
            var cachedDisplayParent: String? = null
            for (node in entries) {
                if (Thread.currentThread().isInterrupted) throw InterruptedException()
                val isProjectContainer = parentSegments.isEmpty() &&
                    node.isDirectory &&
                    node.name == PROJECT_STORAGE_DIR_NAME
                if (isProjectContainer && excludeProjectStorageAtHomeRoot) {
                    continue
                }
                if (!isProjectContainer && excludeMode.matches(node) && typeFilter.matches(node)) {
                    val score = computeSearchMatchScore(node.name, node.isDirectory, queryLower, parentSegments.size, asciiQuery)
                    if (score >= 0) {
                        val displayParent = cachedDisplayParent
                            ?: toDisplayPath(parentSegments).also { cachedDisplayParent = it }
                        results.add(
                            FileSearchHit(
                                node = node,
                                parentHomeSegments = parentSegments,
                                displayParentPath = displayParent,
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
                for (segment in if (startsAtCurrentDirectory) emptyList() else currentHomeSegments) {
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
        results.sortWith(SEARCH_HIT_COMPARATOR)
        return results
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
    ): String? = validateTransferTargetEntries(
        purpose = purpose,
        targetEntries = resolveNodes(homeRoot, targetSegments),
        sourceParentSegments = sourceParentSegments,
        sourceNodes = sourceNodes,
        targetSegments = targetSegments,
        archiveFileName = archiveFileName,
    )

    fun validateTransferTargetEntries(
        purpose: DirectoryPickerPurpose,
        targetEntries: List<FileNode>,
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
            if (targetEntries.any { it.name == zipName }) {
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
            if (targetEntries.any { it.name == folderName }) {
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

        if (targetEntries.isNotEmpty()) {
            val existingNames = HashSet<String>(targetEntries.size * 2)
            for (entry in targetEntries) existingNames.add(entry.name)
            if (sourceNodes.any { it.name in existingNames }) {
                return "目标目录存在同名项"
            }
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
