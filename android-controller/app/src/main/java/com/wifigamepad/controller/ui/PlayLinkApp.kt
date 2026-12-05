package com.wifigamepad.controller.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.wifigamepad.controller.ui.connection.ConnectionScreen
import com.wifigamepad.controller.ui.controller.ControllerScreen
import com.wifigamepad.controller.ui.settings.SettingsScreen

object Routes {
    const val CONNECTION = "connection"
    const val CONTROLLER = "controller"
    const val SETTINGS   = "settings"
}

@Composable
fun PlayLinkApp(
    navController: NavHostController,
    deepLinkIntent: Intent?
) {
    val deepLinkUri: Uri? = deepLinkIntent
        ?.takeIf { it.action == Intent.ACTION_VIEW }
        ?.data
        ?.takeIf { it.scheme == "wfgp" }

    NavHost(navController = navController, startDestination = Routes.CONNECTION) {

        composable(Routes.CONNECTION) {
            ConnectionScreen(
                deepLinkUri = deepLinkUri,
                onConnected = {
                    navController.navigate(Routes.CONTROLLER) {
                        popUpTo(Routes.CONNECTION) { inclusive = true }
                    }
                },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }

        composable(Routes.CONTROLLER) {
            ControllerScreen(
                onDisconnected = {
                    navController.navigate(Routes.CONNECTION) {
                        popUpTo(Routes.CONTROLLER) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
