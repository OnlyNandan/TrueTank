package com.truetank.app.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.truetank.app.ui.onboarding.OnboardingScreen
import com.truetank.app.ui.scan.QuickScanScreen
import com.truetank.app.ui.theme.EmeraldAccent
import com.truetank.app.ui.theme.LocalTrueTankColors

sealed class TrueTankRoute(val route: String, val label: String, val icon: ImageVector) {
    data object Map : TrueTankRoute("map", "Map", Icons.Rounded.Map)
    data object Dashboard : TrueTankRoute("dashboard", "Logbook", Icons.Rounded.Insights)
    data object Scan : TrueTankRoute("scan", "Scan", Icons.Rounded.Add)
    data object Garage : TrueTankRoute("garage", "Garage", Icons.Rounded.DirectionsCar)
    data object Community : TrueTankRoute("community", "Profile", Icons.Rounded.Person)
}

@Composable
fun TrueTankAppShell(
    isSeeded: Boolean,
    onboardingCompleted: Boolean,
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

    if (!onboardingCompleted) {
        OnboardingScreen()
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: TrueTankRoute.Map.route
    var preselectedStationId by remember { mutableStateOf<String?>(null) }
    val haptic = LocalHapticFeedback.current

    fun navigateTo(route: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Surface(color = colors.surface.copy(alpha = 0.96f)) {
                Box {
                    HorizontalDivider(thickness = 0.5.dp, color = colors.border)
                    NavigationBar(
                        containerColor = Color.Transparent,
                        contentColor = colors.textPrimary,
                        tonalElevation = 0.dp,
                        modifier = Modifier.height(78.dp)
                    ) {
                        val itemColors = NavigationBarItemDefaults.colors(
                            selectedIconColor = EmeraldAccent,
                            selectedTextColor = EmeraldAccent,
                            indicatorColor = Color.Transparent,
                            unselectedIconColor = colors.textSecondary,
                            unselectedTextColor = colors.textSecondary
                        )

                        NavigationBarItem(
                            selected = currentRoute == TrueTankRoute.Map.route,
                            onClick = { navigateTo(TrueTankRoute.Map.route) },
                            icon = { Icon(TrueTankRoute.Map.icon, contentDescription = "Map") },
                            label = { Text(TrueTankRoute.Map.label, fontSize = 10.sp, fontWeight = FontWeight.Medium) },
                            colors = itemColors
                        )

                        NavigationBarItem(
                            selected = currentRoute == TrueTankRoute.Dashboard.route,
                            onClick = { navigateTo(TrueTankRoute.Dashboard.route) },
                            icon = { Icon(TrueTankRoute.Dashboard.icon, contentDescription = "Logbook") },
                            label = { Text(TrueTankRoute.Dashboard.label, fontSize = 10.sp, fontWeight = FontWeight.Medium) },
                            colors = itemColors
                        )

                        // Sleek Apple-style pill action button in center
                        NavigationBarItem(
                            selected = currentRoute == TrueTankRoute.Scan.route,
                            onClick = { navigateTo(TrueTankRoute.Scan.route) },
                            icon = {
                                Surface(
                                    shape = CircleShape,
                                    color = EmeraldAccent,
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.Add,
                                            contentDescription = "Quick Scan",
                                            tint = Color(0xFF042F1E),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            },
                            label = {
                                Text(
                                    "Log",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (currentRoute == TrueTankRoute.Scan.route) EmeraldAccent else colors.textSecondary
                                )
                            },
                            colors = itemColors
                        )

                        NavigationBarItem(
                            selected = currentRoute == TrueTankRoute.Garage.route,
                            onClick = { navigateTo(TrueTankRoute.Garage.route) },
                            icon = { Icon(TrueTankRoute.Garage.icon, contentDescription = "Garage") },
                            label = { Text(TrueTankRoute.Garage.label, fontSize = 10.sp, fontWeight = FontWeight.Medium) },
                            colors = itemColors
                        )

                        NavigationBarItem(
                            selected = currentRoute == TrueTankRoute.Community.route,
                            onClick = { navigateTo(TrueTankRoute.Community.route) },
                            icon = { Icon(TrueTankRoute.Community.icon, contentDescription = "Profile") },
                            label = { Text(TrueTankRoute.Community.label, fontSize = 10.sp, fontWeight = FontWeight.Medium) },
                            colors = itemColors
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TrueTankRoute.Map.route,
            enterTransition = { fadeIn(tween(180)) },
            exitTransition = { fadeOut(tween(150)) },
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
