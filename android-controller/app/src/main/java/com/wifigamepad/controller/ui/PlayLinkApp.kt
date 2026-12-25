package com.wifigamepad.controller.ui

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.wifigamepad.controller.ui.controller.ControllerScreen
import com.wifigamepad.controller.ui.controller.LayoutCustomizerScreen

object Routes {
    const val HOME        = "home"
    const val CONTROLLER  = "controller"
    const val CUSTOMIZER  = "customizer"
}

@Composable
fun PlayLinkApp(navController: NavHostController, deepLinkIntent: Intent?) {
    val deepLinkUri: Uri? = deepLinkIntent
        ?.takeIf { it.action == Intent.ACTION_VIEW }
        ?.data?.takeIf { it.scheme == "wfgp" }

    NavHost(navController = navController, startDestination = Routes.HOME) {

        // Home: portrait, bottom-nav tabs (Connect | Settings)
        composable(Routes.HOME) {
            LockOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
            HomeScreen(
                deepLinkUri = deepLinkUri,
                navController = navController,
                onConnected = {
                    navController.navigate(Routes.CONTROLLER) {
                        popUpTo(Routes.HOME) { inclusive = false }
                    }
                }
            )
        }

        // Controller: landscape
        composable(Routes.CONTROLLER) {
            LockOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
            ControllerScreen(
                onDisconnected = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.HOME) { inclusive = true }
                    }
                },
                // "Back" leaves the controller screen for the home/landing screen
                // WITHOUT disconnecting — the socket (a Hilt singleton) stays alive
                // regardless of back-stack shape. We pop back to the existing HOME
                // entry instead of pushing a new one, so repeated connect/back
                // cycles don't leak HOME+CONTROLLER pairs onto the stack.
                onBackToHome = {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                },
                onNavigateCustomizer = { navController.navigate(Routes.CUSTOMIZER) }
            )
        }

        // Customizer: landscape (accessible from both controller menu AND settings tab)
        composable(Routes.CUSTOMIZER) {
            LockOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
            LayoutCustomizerScreen(onBack = { navController.popBackStack() })
        }
    }
}

@Composable
private fun LockOrientation(orientation: Int) {
    val activity = LocalContext.current as? Activity ?: return
    SideEffect {
        if (activity.requestedOrientation != orientation)
            activity.requestedOrientation = orientation
    }
}
