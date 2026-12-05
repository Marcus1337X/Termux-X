package com.termux.x

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.termux.x.ui.TerminalScreen
import com.termux.x.ui.theme.TermuxXTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val darkBarColor = Color.parseColor("#141614")
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(darkBarColor),
            navigationBarStyle = SystemBarStyle.dark(darkBarColor),
        )
        setContent {
            TermuxXTheme {
                TerminalScreen()
            }
        }
    }
}
