package com.termux.x.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray

class UpdateFileProvider : FileProvider()

internal data class AppRelease(
    val versionCode: Long,
    val name: String,
    val tag: String,
    val asset: String,
    val bytes: Long,
    val digest: String,
)

internal class AppUpdates(private val context: Context) {
    private val packages = context.packageManager
    private val preferences = context.getSharedPreferences("termux_x_updates", Context.MODE_PRIVATE)

    suspend fun check(force: Boolean): AppRelease? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val lastAttempt = preferences.getLong("last_attempt", 0)
        if (!force && now - lastAttempt in 0 until CHECK_INTERVAL_MS) return@withContext null
        preferences.edit().putLong("last_attempt", now).apply()
        val installed = packages.getPackageInfo(context.packageName, 0)
        val releases = open("https://api.github.com/repos/$REPO/releases?per_page=30")
        val payload = try {
            releases.inputStream.use { it.bufferedReader().readText() }
        } finally {
            releases.disconnect()
        }
        selectRelease(JSONArray(payload), installed.code, Build.SUPPORTED_ABIS.asList())
    }

    fun canInstall(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || packages.canRequestPackageInstalls()

    fun installationSettings(): Intent = Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.fromParts("package", context.packageName, null),
    )

    suspend fun download(release: AppRelease): File = withContext(Dispatchers.IO) {
        val folder = File(context.cacheDir, "termux-x-updates").apply { mkdirs() }
        val result = File(folder, "${release.tag}.apk")
        val partial = File.createTempFile("update-", ".apk", folder)
        try {
            val connection = open("https://github.com/$REPO/releases/download/${release.tag}/${release.asset}")
            val sha256 = MessageDigest.getInstance("SHA-256")
            try {
                connection.inputStream.use { input ->
                    partial.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var total = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            total += read
                            if (total > release.bytes) throw IOException("安装包大小不符")
                            sha256.update(buffer, 0, read)
                            output.write(buffer, 0, read)
                        }
                        if (total != release.bytes) throw IOException("安装包下载不完整")
                    }
                }
            } finally {
                connection.disconnect()
            }
            val actualDigest = sha256.digest().joinToString("") { "%02x".format(it) }
            if (actualDigest != release.digest) throw IOException("安装包校验失败")
            verifyPackage(partial, release)
            if (!partial.renameTo(result)) throw IOException("无法保存更新包")
            folder.listFiles()?.filter { it != result && tagPattern.matches(it.nameWithoutExtension) }?.forEach { it.delete() }
            result
        } finally {
            partial.delete()
        }
    }

    fun installer(apk: File): Intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(
            FileProvider.getUriForFile(context, "${context.packageName}.termuxx.updates", apk),
            "application/vnd.android.package-archive",
        )
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    @Suppress("DEPRECATION")
    private fun verifyPackage(apk: File, release: AppRelease) {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else PackageManager.GET_SIGNATURES
        val installed = packages.getPackageInfo(context.packageName, flags)
        val incoming = packages.getPackageArchiveInfo(apk.path, flags) ?: throw IOException("无法读取安装包")
        if (incoming.packageName != installed.packageName || incoming.code != release.versionCode ||
            (incoming.applicationInfo?.minSdkVersion ?: 0) > Build.VERSION.SDK_INT ||
            incoming.code <= installed.code || incoming.signers.isEmpty() || incoming.signers != installed.signers
        ) throw IOException("安装包的包名、版本或签名不匹配")
    }

    private val PackageInfo.code: Long
        @Suppress("DEPRECATION") get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) longVersionCode else versionCode.toLong()

    private val PackageInfo.signers: Set<android.content.pm.Signature>
        @Suppress("DEPRECATION") get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            signingInfo?.apkContentsSigners.orEmpty().toSet()
        } else signatures.orEmpty().toSet()

    private fun open(url: String): HttpsURLConnection = (URL(url).openConnection() as HttpsURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 20_000
        setRequestProperty("User-Agent", "Termux-X-Update")
    }

    companion object {
        private const val REPO = "Marcus1337X/Termux-X"
        private const val CHECK_INTERVAL_MS = 12 * 60 * 60 * 1000L
        private const val MAX_APK_BYTES = 256L * 1024 * 1024
        private val tagPattern = Regex("termux-x-([1-9][0-9]*)")
        private val sha256Pattern = Regex("sha256:([a-f0-9]{64})")

        internal fun selectRelease(releases: JSONArray, installed: Long, abis: List<String>): AppRelease? {
            val assetNames = (abis + "universal").map { "Termux-X-$it.apk" }
            var latest: AppRelease? = null
            for (index in 0 until releases.length()) {
                val release = releases.getJSONObject(index)
                val tag = release.optString("tag_name")
                val version = tagPattern.matchEntire(tag)?.groupValues?.get(1)?.toLongOrNull() ?: continue
                if (release.optBoolean("draft") || version <= installed || version <= (latest?.versionCode ?: 0L)) continue
                val assets = release.optJSONArray("assets") ?: continue
                val selected = assetNames.firstNotNullOfOrNull { name ->
                    (0 until assets.length()).asSequence().map(assets::getJSONObject).firstOrNull {
                        it.optString("name") == name && it.optString("state") == "uploaded" &&
                            it.optLong("size") in 1..MAX_APK_BYTES && sha256Pattern.matches(it.optString("digest"))
                    }
                } ?: continue
                latest = AppRelease(version, release.optString("name").ifBlank { tag }, tag,
                    selected.getString("name"), selected.getLong("size"),
                    selected.getString("digest").removePrefix("sha256:"))
            }
            return latest
        }
    }
}
