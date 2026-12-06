package com.wifigamepad.controller.ui

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wifigamepad.controller.ui.connection.ConnectTab
import com.wifigamepad.controller.ui.settings.SettingsTab
import com.wifigamepad.controller.ui.theme.*

private enum class HomeTab(val label: String, val icon: ImageVector) {
    CONNECT("Connect",  Icons.Default.Link),
    SETTINGS("Settings", Icons.Default.Settings)
}

@Composable
fun HomeScreen(
    deepLinkUri: Uri?,
    onConnected: () -> Unit,
    navController: androidx.navigation.NavController
) {
    var selectedTab by remember { mutableStateOf(HomeTab.CONNECT) }

    Scaffold(
        containerColor = BackgroundDeep,
        bottomBar = {
            NavigationBar(
                containerColor = BackgroundCard,
                tonalElevation = 0.dp
            ) {
                HomeTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick  = { selectedTab = tab },
                        icon = {
                            Icon(tab.icon, contentDescription = tab.label,
                                modifier = Modifier.size(22.dp))
                        },
                        label = {
                            Text(tab.label, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor       = GreenAccent,
                            selectedTextColor       = GreenAccent,
                            unselectedIconColor     = TextMuted,
                            unselectedTextColor     = TextMuted,
                            indicatorColor          = GreenAccent.copy(alpha = 0.12f)
                        )
                    )
                }
            }
        }
    ) { padding ->
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "homeTab"
        ) { tab ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(BackgroundDeep)
            ) {
                when (tab) {
                    HomeTab.CONNECT  -> ConnectTab(
                        deepLinkUri = deepLinkUri,
                        onConnected = onConnected
                    )
                    HomeTab.SETTINGS -> SettingsTab(navController = navController)
                }
            }
        }
    }
}
