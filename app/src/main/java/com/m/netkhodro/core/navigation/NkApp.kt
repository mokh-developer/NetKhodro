package com.m.netkhodro.core.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.m.netkhodro.core.designsystem.theme.NkColors
import com.m.netkhodro.core.domain.model.RecordTypes
import com.m.netkhodro.feature.achievements.presentation.AchievementsScreen
import com.m.netkhodro.feature.assistant.presentation.AssistantScreen
import com.m.netkhodro.feature.authentication.presentation.AuthScreen
import com.m.netkhodro.feature.authentication.presentation.SplashScreen
import com.m.netkhodro.feature.components.presentation.PartFormScreen
import com.m.netkhodro.feature.dashboard.presentation.DashboardScreen
import com.m.netkhodro.feature.expenses.presentation.ExpenseFormScreen
import com.m.netkhodro.feature.expenses.presentation.ExpensesScreen
import com.m.netkhodro.feature.inspections.presentation.InspectionScreen
import com.m.netkhodro.feature.maintenance.presentation.MaintenanceScreen
import com.m.netkhodro.feature.maintenance.presentation.PlanFormScreen
import com.m.netkhodro.feature.maintenance.presentation.RecordFormScreen
import com.m.netkhodro.feature.onboarding.presentation.OnboardingScreen
import com.m.netkhodro.feature.profile.presentation.AboutScreen
import com.m.netkhodro.feature.profile.presentation.HelpScreen
import com.m.netkhodro.feature.profile.presentation.ProfileScreen
import com.m.netkhodro.feature.reminders.presentation.CalendarScreen
import com.m.netkhodro.feature.reports.presentation.ReportsScreen
import com.m.netkhodro.feature.settings.presentation.SettingsScreen
import com.m.netkhodro.feature.vehicles.presentation.OdometerScreen
import com.m.netkhodro.feature.vehicles.presentation.TimelineScreen
import com.m.netkhodro.feature.vehicles.presentation.VehicleFormScreen
import com.m.netkhodro.feature.vehicles.presentation.VehicleProfileScreen

private data class BottomItem(val route: String, val label: String, val icon: ImageVector)

private val bottomItems = listOf(
    BottomItem(Routes.HOME, "خانه", Icons.Filled.Home),
    BottomItem(Routes.MAINTENANCE, "نگهداری", Icons.Filled.Build),
    BottomItem(Routes.EXPENSES, "هزینه‌ها", Icons.Filled.Wallet),
    BottomItem(Routes.REPORTS, "گزارش‌ها", Icons.Filled.BarChart),
    BottomItem(Routes.PROFILE, "پروفایل", Icons.Filled.Person)
)

private fun NavHostController.openRoute(route: String) {
    if (route in Routes.bottomNavRoutes) {
        navigate(route) {
            popUpTo(graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    } else {
        navigate(route) { launchSingleTop = true }
    }
}

@Composable
fun NkApp(appViewModel: AppViewModel = hiltViewModel()) {
    val startState by appViewModel.appState.collectAsStateWithLifecycle()
    val navController = rememberNavController()

    // React to login/logout changes.
    LaunchedEffect(startState.loading, startState.loggedIn, startState.onboardingDone) {
        if (startState.loading) return@LaunchedEffect
        val route = navController.currentDestination?.route
        when {
            !startState.loggedIn && route != Routes.LOGIN -> {
                navController.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
            }
            startState.loggedIn && !startState.onboardingDone && route != Routes.ONBOARDING -> {
                navController.navigate(Routes.ONBOARDING) { popUpTo(0) { inclusive = true } }
            }
            startState.loggedIn && startState.onboardingDone &&
                (route == Routes.SPLASH || route == Routes.LOGIN || route == Routes.ONBOARDING) -> {
                navController.navigate(Routes.HOME) { popUpTo(0) { inclusive = true } }
            }
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in Routes.bottomNavRoutes

    Scaffold(
        containerColor = NkColors.Background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = NkColors.Surface, tonalElevation = 0.dp) {
                    bottomItems.forEach { item ->
                        val selected = currentRoute == item.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) navController.openRoute(item.route)
                            },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = NkColors.Primary,
                                selectedTextColor = NkColors.Primary,
                                indicatorColor = NkColors.PrimarySoft,
                                unselectedIconColor = NkColors.TextSecondary,
                                unselectedTextColor = NkColors.TextSecondary
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            NavHost(navController = navController, startDestination = Routes.SPLASH) {
                composable(Routes.SPLASH) { SplashScreen() }
                composable(Routes.LOGIN) {
                    AuthScreen(onLoggedIn = { /* AppViewModel state change drives navigation */ })
                }
                composable(Routes.ONBOARDING) {
                    OnboardingScreen(onFinished = { /* AppViewModel state change drives navigation */ })
                }

                // Bottom navigation tabs
                composable(Routes.HOME) {
                    DashboardScreen(onNavigate = { navController.openRoute(it) })
                }
                composable(Routes.MAINTENANCE) {
                    MaintenanceScreen(onNavigate = { navController.openRoute(it) })
                }
                composable(Routes.EXPENSES) {
                    ExpensesScreen(onNavigate = { navController.openRoute(it) })
                }
                composable(Routes.REPORTS) {
                    ReportsScreen(onNavigate = { navController.openRoute(it) })
                }
                composable(Routes.PROFILE) {
                    ProfileScreen(onNavigate = { navController.openRoute(it) })
                }

                // Vehicles
                composable(
                    route = Routes.VEHICLE_FORM,
                    arguments = listOf(
                        navArgument("vehicleId") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        }
                    )
                ) {
                    VehicleFormScreen(
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() }
                    )
                }
                composable(
                    route = Routes.VEHICLE_PROFILE,
                    arguments = listOf(navArgument("vehicleId") { type = NavType.StringType })
                ) {
                    VehicleProfileScreen(
                        onBack = { navController.popBackStack() },
                        onEdit = { id -> navController.navigate(Routes.vehicleForm(id)) },
                        onOpenTimeline = { id -> navController.navigate(Routes.timeline(id)) },
                        onDeleted = { navController.popBackStack() }
                    )
                }
                composable(
                    route = Routes.TIMELINE,
                    arguments = listOf(navArgument("vehicleId") { type = NavType.StringType })
                ) {
                    TimelineScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.ODOMETER_FORM) {
                    OdometerScreen(onBack = { navController.popBackStack() })
                }

                // Maintenance
                composable(
                    route = Routes.RECORD_FORM,
                    arguments = listOf(
                        navArgument("type") {
                            type = NavType.StringType
                            defaultValue = RecordTypes.SERVICE
                        },
                        navArgument("recordId") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        }
                    )
                ) {
                    RecordFormScreen(
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() }
                    )
                }
                composable(Routes.PLAN_FORM) {
                    PlanFormScreen(
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() }
                    )
                }
                composable(Routes.PART_FORM) {
                    PartFormScreen(
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() }
                    )
                }
                composable(Routes.INSPECTION_FORM) {
                    InspectionScreen(
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() }
                    )
                }

                // Expenses
                composable(
                    route = Routes.EXPENSE_FORM,
                    arguments = listOf(
                        navArgument("expenseId") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        }
                    )
                ) {
                    ExpenseFormScreen(
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() }
                    )
                }

                // Secondary screens
                composable(Routes.CALENDAR) {
                    CalendarScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.ASSISTANT) {
                    AssistantScreen(
                        onBack = { navController.popBackStack() },
                        onNavigate = { navController.openRoute(it) }
                    )
                }
                composable(Routes.ACHIEVEMENTS) {
                    AchievementsScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.ABOUT) {
                    AboutScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.HELP) {
                    HelpScreen(onBack = { navController.popBackStack() })
                }
            }
        }
    }
}
