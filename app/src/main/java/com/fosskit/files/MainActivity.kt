package com.fosskit.files

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import com.fosskit.files.data.PreferencesManager
import com.fosskit.files.data.UserPreferences
import com.fosskit.files.ui.navigation.FosskitNavHost
import com.fosskit.files.ui.theme.FosskitFilesTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val preferencesManager = remember { PreferencesManager(applicationContext) }
            val preferences by preferencesManager.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = UserPreferences()
            )
            val navController = rememberNavController()

            FosskitFilesTheme(
                themeMode = preferences.themeMode,
                accentPalette = preferences.accentPalette
            ) {
                FosskitNavHost(
                    navController = navController,
                    preferences = preferences,
                    preferencesManager = preferencesManager
                )
            }
        }
    }
}