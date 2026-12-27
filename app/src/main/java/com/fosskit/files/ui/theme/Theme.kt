package com.fosskit.files.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.fosskit.files.data.AccentPalette
import com.fosskit.files.data.AppThemeMode

@Composable
fun FosskitFilesTheme(
    themeMode: AppThemeMode = AppThemeMode.OLED,
    accentPalette: AccentPalette = AccentPalette.MONOCHROME,
    content: @Composable () -> Unit
) {
    val isLight = themeMode == AppThemeMode.LIGHT
    val isMonochrome = accentPalette == AccentPalette.MONOCHROME
    val rawAccent = Color(accentPalette.hex)

    val primaryColor = if (isLight && isMonochrome) Color(0xFF111111) else rawAccent
    val onPrimaryColor = when {
        isLight && isMonochrome -> Color.White
        !isLight && isMonochrome -> Color.Black
        else -> Color.White
    }

    val colorScheme = if (isLight) {
        val containerColor = if (isMonochrome) Color(0xFFE6E6E6) else primaryColor.copy(alpha = 0.14f)
        val onContainerColor = if (isMonochrome) LightTextPrimary else primaryColor

        lightColorScheme(
            primary = primaryColor,
            onPrimary = onPrimaryColor,
            primaryContainer = containerColor,
            onPrimaryContainer = onContainerColor,
            secondary = primaryColor,
            onSecondary = onPrimaryColor,
            secondaryContainer = containerColor,
            onSecondaryContainer = onContainerColor,
            tertiary = primaryColor,
            onTertiary = onPrimaryColor,
            background = LightBackground,
            onBackground = LightTextPrimary,
            surface = LightSurface,
            onSurface = LightTextPrimary,
            surfaceContainer = LightSurfaceContainer,
            surfaceVariant = LightSurfaceVariant,
            onSurfaceVariant = LightTextSecondary,
            outline = LightOutline,
            surfaceTint = Color.Transparent
        )
    } else {
        val bg = if (themeMode == AppThemeMode.OLED) OledBackground else DarkBackground
        val surface = if (themeMode == AppThemeMode.OLED) OledSurface else DarkSurface
        val container = if (themeMode == AppThemeMode.OLED) OledSurfaceContainer else DarkSurfaceContainer
        val variant = if (themeMode == AppThemeMode.OLED) OledSurfaceVariant else DarkSurfaceVariant
        val outline = if (themeMode == AppThemeMode.OLED) OledOutline else DarkOutline

        val accentContainer = if (isMonochrome) variant else primaryColor.copy(alpha = 0.18f)
        val onAccentContainer = if (isMonochrome) DarkTextPrimary else primaryColor

        darkColorScheme(
            primary = primaryColor,
            onPrimary = onPrimaryColor,
            primaryContainer = accentContainer,
            onPrimaryContainer = onAccentContainer,
            secondary = primaryColor,
            onSecondary = onPrimaryColor,
            secondaryContainer = accentContainer,
            onSecondaryContainer = onAccentContainer,
            tertiary = primaryColor,
            onTertiary = onPrimaryColor,
            background = bg,
            onBackground = DarkTextPrimary,
            surface = surface,
            onSurface = DarkTextPrimary,
            surfaceContainer = container,
            surfaceVariant = variant,
            onSurfaceVariant = DarkTextSecondary,
            outline = outline,
            surfaceTint = Color.Transparent
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            window.navigationBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = isLight
                isAppearanceLightNavigationBars = isLight
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FosskitTypography,
        content = content
    )
}