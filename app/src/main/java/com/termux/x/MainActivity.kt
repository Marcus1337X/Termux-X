package com.termux.x

import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.termux.x.backend.SharedTerminalService
import com.termux.x.backend.SharedTermuxEnvironment
import com.termux.x.ui.model.NotesSession
import com.termux.x.ui.TerminalScreen
import com.termux.x.ui.TerminalStartStatus
import com.termux.x.ui.theme.TermuxXTheme

class MainActivity : ComponentActivity() {
    private var terminalService by mutableStateOf<SharedTerminalService?>(null)
    private var environmentError by mutableStateOf<String?>(null)
    private var bound = false

    private val terminalConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            val service = (binder as SharedTerminalService.LocalBinder).service
            service.ensureSession()
            terminalService = service
        }

        override fun onServiceDisconnected(name: ComponentName) {
            bound = false
            terminalService = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotesSession.open(this)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }

        setContent {
            TermuxXTheme {
                val service = terminalService
                val error = environmentError
                when {
                    !BuildConfig.COEXIST_BUILD -> TerminalScreen()
                    service != null -> TerminalScreen(service)
                    else -> TerminalStartStatus(error, if (error != null) ::connect else null)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (BuildConfig.COEXIST_BUILD) connect()
    }

    override fun onDestroy() {
        if (bound) unbindService(terminalConnection)
        super.onDestroy()
    }

    private fun connect() {
        if (bound) return
        environmentError = SharedTermuxEnvironment.unavailableReason(this)
        if (environmentError != null) return

        val intent = Intent(this, SharedTerminalService::class.java)
        ContextCompat.startForegroundService(this, intent)
        bound = bindService(intent, terminalConnection, BIND_AUTO_CREATE)
        if (!bound) environmentError = "无法连接 Termux-X 会话服务。"
    }
}
