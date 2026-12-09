package com.termux.x.update

import android.content.ActivityNotFoundException
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.IOException
import kotlinx.coroutines.launch

@Composable
internal fun AppUpdatePrompt(
    request: Int,
    showNotice: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val updates = remember(context) { AppUpdates(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var available by remember { mutableStateOf<AppRelease?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var showDetails by remember { mutableStateOf(false) }
    var dismissedVersion by remember { mutableStateOf<Long?>(null) }
    val check by rememberUpdatedState<(Boolean) -> Unit> { manual ->
        if (manual) showDetails = true
        if (!checking && !downloading) {
            checking = true
            message = null
            scope.launch {
                try {
                    val newer = updates.check(manual)
                    if (newer != null || manual) available = newer
                    if (manual && newer == null) message = "当前没有适用于此设备的更新。"
                } catch (_: IOException) {
                    if (showDetails) message = "无法连接发布仓库，请稍后重试。"
                } catch (_: org.json.JSONException) {
                    if (showDetails) message = "无法读取发布信息。"
                } finally {
                    checking = false
                }
            }
        }
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) check(false)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(request) {
        if (request > 0) check(true)
    }

    val release = available
    if (showNotice && !showDetails && release != null && dismissedVersion != release.versionCode) {
        Snackbar(
            modifier = modifier.padding(horizontal = 12.dp),
            action = { TextButton(onClick = { showDetails = true }) { Text("查看") } },
            dismissAction = { TextButton(onClick = { dismissedVersion = release.versionCode }) { Text("稍后") } },
        ) { Text("Termux-X 有新版本") }
    }
    if (showDetails) {
        fun dismiss() {
            if (!downloading) {
                dismissedVersion = release?.versionCode
                showDetails = false
            }
        }
        AlertDialog(
            onDismissRequest = ::dismiss,
            title = { Text(release?.name ?: "应用更新") },
            text = {
                Text(when {
                    downloading -> "正在下载并校验安装包…"
                    checking -> "正在检查更新…"
                    message != null -> message.orEmpty()
                    release != null -> "安装包约 ${(release.bytes + 524_288) / 1_048_576} MB。安装时正在运行的终端会话可能会中断。"
                    else -> "当前没有适用于此设备的更新。"
                })
            },
            confirmButton = {
                if (release != null && !checking) {
                    TextButton(enabled = !downloading, onClick = {
                        if (!updates.canInstall()) {
                            try {
                                context.startActivity(updates.installationSettings())
                                message = "在系统中允许安装应用，返回后再点「下载并安装」。"
                            } catch (_: ActivityNotFoundException) {
                                message = "请在系统设置中允许安装应用。"
                            }
                        } else {
                            downloading = true
                            message = null
                            scope.launch {
                                try {
                                    val apk = updates.download(release)
                                    context.startActivity(updates.installer(apk))
                                    dismissedVersion = release.versionCode
                                    showDetails = false
                                } catch (error: IOException) {
                                    message = error.localizedMessage ?: "无法下载更新。"
                                } catch (_: ActivityNotFoundException) {
                                    message = "无法打开系统安装器。"
                                } catch (_: SecurityException) {
                                    message = "系统未授予安装权限。"
                                } finally {
                                    downloading = false
                                }
                            }
                        }
                    }) { Text("下载并安装") }
                }
            },
            dismissButton = { TextButton(enabled = !downloading, onClick = ::dismiss) { Text("关闭") } },
        )
    }
}
