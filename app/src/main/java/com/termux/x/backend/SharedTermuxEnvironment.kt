package com.termux.x.backend

import android.content.Context
import android.content.pm.PackageManager
import android.os.Process
import com.termux.shared.termux.TermuxConstants
import java.io.File

/** The temporary build runs against the environment initialized by GitHub Termux. */
internal object SharedTermuxEnvironment {
    const val HOST_PACKAGE = TermuxConstants.TERMUX_PACKAGE_NAME
    val home: File get() = TermuxConstants.TERMUX_HOME_DIR

    fun unavailableReason(context: Context): String? {
        val packages = context.packageManager
        val host = try {
            @Suppress("DEPRECATION")
            packages.getApplicationInfo(HOST_PACKAGE, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            return "请先安装 GitHub 版 Termux。"
        }

        if (!host.enabled) return "请先启用原版 Termux。"
        if (host.uid != Process.myUid() ||
            packages.checkSignatures(context.packageName, HOST_PACKAGE) != PackageManager.SIGNATURE_MATCH
        ) {
            return "Termux-X 与原版 Termux 的签名或共享 UID 不匹配。"
        }
        if (!home.isDirectory || !home.canRead() || !home.canWrite() ||
            !File(TermuxConstants.TERMUX_BIN_PREFIX_DIR, "login").canExecute()
        ) {
            return "请先在原版 Termux 中完成初始化，再返回重试。"
        }
        return null
    }
}
