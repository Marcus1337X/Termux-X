package com.termux.x

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.termux.x.ui.TerminalScreen
import com.termux.x.ui.theme.TermuxXTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        // 仅支持 Android 16 (API 36)，直接启用全屏挖孔延伸与无对比度遮罩
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        window.isStatusBarContrastEnforced = false
        window.isNavigationBarContrastEnforced = false

        setContent {
            TermuxXTheme {
                TerminalScreen()
            }
        }
    }
}
