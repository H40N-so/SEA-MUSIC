package com.seamusic.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** Whether [ThemeMode] resolves to a dark UI on this device, right now. */
@Composable
fun ThemeMode.resolvesToDark(): Boolean = when (this) {
    ThemeMode.System -> isSystemInDarkTheme()
    ThemeMode.Light -> false
    ThemeMode.Dark, ThemeMode.Amoled -> true
}

@Composable
fun SeaMusicTheme(
    themeMode: ThemeMode = ThemeMode.System,
    accent: AccentOption = AccentOption.Sea,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = themeMode.resolvesToDark()
    val context = LocalContext.current
    val concreteMode = when {
        themeMode != ThemeMode.System -> themeMode
        dark -> ThemeMode.Dark
        else -> ThemeMode.Light
    }
    val scheme = when {
        !dynamicColor || Build.VERSION.SDK_INT < Build.VERSION_CODES.S ->
            buildColorScheme(concreteMode, accent)

        !dark -> dynamicLightColorScheme(context)
        themeMode == ThemeMode.Amoled -> dynamicDarkColorScheme(context).trueBlackSurfaces()
        else -> dynamicDarkColorScheme(context)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = SeaTypography,
        shapes = SeaShapes,
        content = content,
    )
}

/**
 * Material You keeps its wallpaper accent but the dark surfaces collapse to true
 * black, so the AMOLED setting still means what it says when dynamic colour is on.
 */
private fun ColorScheme.trueBlackSurfaces(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF080B0E),
    surfaceContainer = Color(0xFF0C1014),
    surfaceContainerHigh = Color(0xFF12171C),
    surfaceContainerHighest = Color(0xFF181E24),
)
