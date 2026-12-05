package com.wifigamepad.controller

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.navigation.compose.rememberNavController
import com.wifigamepad.controller.ui.PlayLinkApp
import com.wifigamepad.controller.ui.theme.PlayLinkTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Keep screen on while app is active (controller use case)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            PlayLinkTheme {
                val navController = rememberNavController()
                PlayLinkApp(
                    navController = navController,
                    deepLinkIntent = intent
                )
            }
        }
    }

    // Handle QR deep link when app is already running
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}
