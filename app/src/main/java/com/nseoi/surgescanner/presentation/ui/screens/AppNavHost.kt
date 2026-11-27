package com.nseoi.surgescanner.presentation.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nseoi.surgescanner.presentation.ScannerViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    val scannerVm: ScannerViewModel = viewModel()
    val items = listOf(
        NavItem("home", "Home", Icons.Default.Home),
        NavItem("instruments", "F&O List", Icons.Default.Storage),
        NavItem("scanner", "OI Scanner", Icons.Default.TrendingUp),
        NavItem("value", "OI Value", Icons.Default.List),
        NavItem("settings", "Settings", Icons.Default.Settings)
    )

    Scaffold(
        bottomBar = {
            NavigationBar {
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val current = navBackStackEntry?.destination?.route
                items.forEach { item ->
                    NavigationBarItem(
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label) },
                        selected = current == item.route,
                        onClick = { navController.navigate(item.route) { launchSingleTop = true } }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(padding)
        ) {
            composable("home") {
                HomeDashboardScreen(
                    onConnect = { navController.navigate("settings") { launchSingleTop = true } },
                    onOpenInstruments = { navController.navigate("instruments") { launchSingleTop = true } }
                )
            }
            composable("instruments") { InstrumentsScreen() }
            composable("scanner") { LiveOiScannerScreen(scannerVm) }
            composable("value") { OiValueSurgeScreen(scannerVm) }
            composable("settings") { SettingsScreen() }
        }
    }
}

private data class NavItem(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)
