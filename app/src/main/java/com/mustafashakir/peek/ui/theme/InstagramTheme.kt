package com.mustafashakir.peek.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

@Immutable
data class InstagramColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val surfaceElevated: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val divider: Color,
    val accentBlue: Color,
    val accentBlueContainer: Color,
    val likeRed: Color,
    val verifiedBlue: Color,
    val closeFriendsGreen: Color,
    val shimmerBase: Color,
    val shimmerHighlight: Color,
    val chipBackground: Color,
    val onAccentBlue: Color,
)

val InstagramStoryGradientColors = listOf(
    Color(0xFFFEDA75),
    Color(0xFFFA7E1E),
    Color(0xFFD62976),
    Color(0xFF962FBF),
    Color(0xFF4F5BD5),
)

val InstagramStoryRingBrush: Brush = Brush.linearGradient(
    colors = InstagramStoryGradientColors,
)

val InstagramLightColors = InstagramColors(
    isDark = false,
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEFEFEF),
    surfaceElevated = Color(0xFFFAFAFA),
    textPrimary = Color(0xFF0C1014),
    textSecondary = Color(0xFF737373),
    textTertiary = Color(0xFFA8A8A8),
    divider = Color(0xFFDBDBDB),
    accentBlue = Color(0xFF0095F6),
    accentBlueContainer = Color(0xFFE8F5FE),
    likeRed = Color(0xFFFF3040),
    verifiedBlue = Color(0xFF0095F6),
    closeFriendsGreen = Color(0xFF1ED760),
    shimmerBase = Color(0xFFEFEFEF),
    shimmerHighlight = Color(0xFFF8F8F8),
    chipBackground = Color(0xFFEFEFEF),
    onAccentBlue = Color(0xFFFFFFFF),
)

val InstagramDarkColors = InstagramColors(
    isDark = true,
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceVariant = Color(0xFF262626),
    surfaceElevated = Color(0xFF161618),
    textPrimary = Color(0xFFF5F5F5),
    textSecondary = Color(0xFFA8A8A8),
    textTertiary = Color(0xFF737373),
    divider = Color(0xFF262626),
    accentBlue = Color(0xFF0095F6),
    accentBlueContainer = Color(0xFF0D2B42),
    likeRed = Color(0xFFFF3040),
    verifiedBlue = Color(0xFF0095F6),
    closeFriendsGreen = Color(0xFF1ED760),
    shimmerBase = Color(0xFF1C1C1E),
    shimmerHighlight = Color(0xFF2C2C2E),
    chipBackground = Color(0xFF262626),
    onAccentBlue = Color(0xFFFFFFFF),
)

val LocalInstagramColors = staticCompositionLocalOf { InstagramLightColors }
val LocalThemeMode = staticCompositionLocalOf { ThemeMode.SYSTEM }
val LocalSetThemeMode = staticCompositionLocalOf<(ThemeMode) -> Unit> { {} }
