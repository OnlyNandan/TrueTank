package com.truetank.app.ui.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.truetank.app.ui.community.CommunityScreen
import com.truetank.app.ui.dashboard.DashboardScreen
import com.truetank.app.ui.garage.GarageScreen
import com.truetank.app.ui.map.MapScreen
import com.truetank.app.ui.scan.QuickScanScreen
import com.truetank.app.ui.theme.EmeraldAccent
import com.truetank.app.ui.theme.LocalTrueTankColors

sealed class TrueTankRoute(val route: String, val label: String, val icon: ImageVector) {
    data object Map : TrueTankRoute("map", "Map", Icons.Default.Map)
    data object Dashboard : TrueTankRoute("dashboard", "Cockpit", Icons.Default.Speed)
    data object Scan : TrueTankRoute("scan", "Scan", Icons.Default.Add)
    data object Garage : TrueTankRoute("garage", "Garage", Icons.Default.DirectionsCar)
    data object Community : TrueTankRoute("community", "Community", Icons.Default.Groups)
}

@Composable
fun TrueTankAppShell(
    isSeeded: Boolean,
    isDarkTheme: Boolean,
    onToggleTheme: (Boolean) -> Unit
) {
    val colors = LocalTrueTankColors.current
    if (!isSeeded) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = EmeraldAccent)
        }
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: TrueTankRoute.Map.route
    var preselectedStationId by remember { mutableStateOf<String?>(null) }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = colors.background,
        bottomBar = {
            Box {
                Surface(
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    NavigationBar(
                        containerColor = colors.surface,
                        contentColor = colors.textPrimary,
                        tonalElevation = 0.dp
                    ) {
                        val leftTabs = listOf(TrueTankRoute.Map, TrueTankRoute.Dashboard)
                        val rightTabs = listOf(TrueTankRoute.Garage, TrueTankRoute.Community)
                        val itemColors = NavigationBarItemDefaults.colors(
                            selectedIconColor = EmeraldAccent,
                            selectedTextColor = EmeraldAccent,
                            indicatorColor = EmeraldAccent.copy(alpha = 0.14f),
                            unselectedIconColor = colors.textSecondary,
                            unselectedTextColor = colors.textSecondary
                        )

                        leftTabs.forEach { tab ->
                            NavigationBarItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateTo(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, fontSize = 11.sp, fontWeight = FontWeight.Medium) },
                                colors = itemColors
                            )
                        }

                        // Spacer slot for raised center FAB
                        NavigationBarItem(
                            selected = currentRoute == TrueTankRoute.Scan.route,
                            onClick = { navigateTo(TrueTankRoute.Scan.route) },
                            icon = { Box(modifier = Modifier.size(24.dp)) },
                            label = { Text("Scan", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                            colors = itemColors
                        )

                        rightTabs.forEach { tab ->
                            NavigationBarItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateTo(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, fontSize = 11.sp, fontWeight = FontWeight.Medium) },
                                colors = itemColors
                            )
                        }
                    }
                }

                // Glowing emerald halo + raised Scan FAB
                Surface(
                    shape = CircleShape,
                    color = EmeraldAccent.copy(alpha = 0.22f),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-22).dp)
                        .size(66.dp)
                ) {}

                FloatingActionButton(
                    onClick = { navigateTo(TrueTankRoute.Scan.route) },
                    shape = CircleShape,
                    containerColor = EmeraldAccent,
                    contentColor = Color(0xFF042F1E),
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 8.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-17).dp)
                        .size(56.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Quick Scan", modifier = Modifier.size(28.dp))
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TrueTankRoute.Map.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(TrueTankRoute.Map.route) {
                MapScreen(
                    onLogRefuelAtStation = { stationId ->
                        preselectedStationId = stationId
                        navigateTo(TrueTankRoute.Scan.route)
                    }
                )
            }
            composable(TrueTankRoute.Dashboard.route) { DashboardScreen() }
            composable(TrueTankRoute.Scan.route) {
                QuickScanScreen(
                    preselectedStationId = preselectedStationId,
                    onConsumePreselectedStation = { preselectedStationId = null }
                )
            }
            composable(TrueTankRoute.Garage.route) { GarageScreen() }
            composable(TrueTankRoute.Community.route) {
                CommunityScreen(
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = onToggleTheme
                )
            }
        }
    }
}
