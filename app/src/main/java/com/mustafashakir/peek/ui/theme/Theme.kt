package com.mustafashakir.peek.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val InstagramLightColorScheme = lightColorScheme(
    primary = InstagramLightColors.accentBlue,
    onPrimary = Color.White,
    secondary = InstagramLightColors.textPrimary,
    onSecondary = Color.White,
    background = InstagramLightColors.background,
    onBackground = InstagramLightColors.textPrimary,
    surface = InstagramLightColors.surface,
    onSurface = InstagramLightColors.textPrimary,
    surfaceVariant = InstagramLightColors.surfaceVariant,
    onSurfaceVariant = InstagramLightColors.textSecondary,
    outline = InstagramLightColors.divider,
)

private val InstagramDarkColorScheme = darkColorScheme(
    primary = InstagramDarkColors.accentBlue,
    onPrimary = Color.White,
    secondary = InstagramDarkColors.textPrimary,
    onSecondary = Color.Black,
    background = InstagramDarkColors.background,
    onBackground = InstagramDarkColors.textPrimary,
    surface = InstagramDarkColors.surface,
    onSurface = InstagramDarkColors.textPrimary,
    surfaceVariant = InstagramDarkColors.surfaceVariant,
    onSurfaceVariant = InstagramDarkColors.textSecondary,
    outline = InstagramDarkColors.divider,
)

@Composable
fun PeekTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeModeChange: (ThemeMode) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val effectiveDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> darkTheme
    }
    val igColors = if (effectiveDark) InstagramDarkColors else InstagramLightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !effectiveDark
            controller.isAppearanceLightNavigationBars = !effectiveDark
        }
    }

    CompositionLocalProvider(
        LocalInstagramColors provides igColors,
        LocalThemeMode provides themeMode,
        LocalSetThemeMode provides onThemeModeChange,
    ) {
        MaterialTheme(
            colorScheme = if (effectiveDark) InstagramDarkColorScheme else InstagramLightColorScheme,
            typography = Typography(),
            content = content,
        )
    }
}
