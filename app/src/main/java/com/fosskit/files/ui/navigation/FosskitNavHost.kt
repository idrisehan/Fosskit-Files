package com.fosskit.files.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.fosskit.files.data.PreferencesManager
import com.fosskit.files.data.UserPreferences
import com.fosskit.files.ui.screens.AboutSettingsScreen
import com.fosskit.files.ui.screens.AppearanceSettingsScreen
import com.fosskit.files.ui.screens.BrowserScreen
import com.fosskit.files.ui.screens.DisplaySettingsScreen
import com.fosskit.files.ui.screens.HomeScreen
import com.fosskit.files.ui.screens.SettingsScreen
import com.fosskit.files.ui.screens.StorageSettingsScreen
import com.fosskit.files.ui.screens.TextViewerScreen

@Composable
fun FosskitNavHost(
    navController: NavHostController,
    preferences: UserPreferences,
    preferencesManager: PreferencesManager
) {
    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None }
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                preferences = preferences,
                preferencesManager = preferencesManager,
                onOpenBrowser = { path, category ->
                    navController.navigate(Routes.browser(path = path, category = category))
                },
                onOpenTextFile = { path ->
                    navController.navigate(Routes.textViewer(path))
                },
                onOpenSettings = {
                    navController.navigate(Routes.SETTINGS)
                }
            )
        }

        composable(
            route = Routes.BROWSER,
            arguments = listOf(
                navArgument("path") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("category") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val path = backStackEntry.arguments?.getString("path").orEmpty()
            val category = backStackEntry.arguments?.getString("category").orEmpty()
            BrowserScreen(
                initialPath = path.ifBlank { null },
                category = category.ifBlank { null },
                preferences = preferences,
                preferencesManager = preferencesManager,
                onOpenTextFile = { filePath ->
                    navController.navigate(Routes.textViewer(filePath))
                },
                onBack = { navController.popBackStack() },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }

        composable(
            route = Routes.TEXT_VIEWER,
            arguments = listOf(
                navArgument("path") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val path = backStackEntry.arguments?.getString("path").orEmpty()
            TextViewerScreen(
                filePath = path,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onNavigateSubPage = { route -> navController.navigate(route) }
            )
        }

        composable(Routes.SETTINGS_APPEARANCE) {
            AppearanceSettingsScreen(
                preferences = preferences,
                preferencesManager = preferencesManager,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS_DISPLAY) {
            DisplaySettingsScreen(
                preferences = preferences,
                preferencesManager = preferencesManager,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS_STORAGE) {
            StorageSettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS_ABOUT) {
            AboutSettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}