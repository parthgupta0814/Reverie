package com.parth.reverie.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.parth.reverie.domain.models.ThemeMode

@Immutable
data class ReverieExtendedColors(
    val secondaryBackground: Color,
    val cardBackground: Color,
    val subtleBorder: Color,
    val subtleBorderStrong: Color,
    val accent: Color,
    val gold: Color,
    val progressTrack: Color,
    val divider: Color,
    val darkFocusBackground: Color,
    val isDark: Boolean,
)

private val WarmLightExtendedColors = ReverieExtendedColors(
    secondaryBackground = ReveriePalette.SecondaryBackground,
    cardBackground = ReveriePalette.CardBackground,
    subtleBorder = ReveriePalette.SubtleBorder,
    subtleBorderStrong = ReveriePalette.SubtleBorderStrong,
    accent = ReveriePalette.Accent,
    gold = ReveriePalette.Gold,
    progressTrack = ReveriePalette.ProgressTrack,
    divider = ReveriePalette.Divider,
    darkFocusBackground = ReveriePalette.DarkFocusBackground,
    isDark = false,
)

private val DarkExtendedColors = ReverieExtendedColors(
    secondaryBackground = ReveriePalette.DarkSurface,
    cardBackground = ReveriePalette.DarkCard,
    subtleBorder = ReveriePalette.DarkBorder,
    subtleBorderStrong = Color(0xFF474352),
    accent = ReveriePalette.DarkAccent,
    gold = ReveriePalette.DarkGold,
    progressTrack = ReveriePalette.DarkProgressTrack,
    divider = Color(0xFF2C2935),
    darkFocusBackground = ReveriePalette.DarkFocusBackground,
    isDark = true,
)

private val WarmLightColorScheme = lightColorScheme(
    primary = ReveriePalette.PrimaryText,
    onPrimary = ReveriePalette.SecondaryBackground,
    primaryContainer = ReveriePalette.CardBackground,
    onPrimaryContainer = ReveriePalette.PrimaryText,
    secondary = ReveriePalette.Accent,
    onSecondary = ReveriePalette.SecondaryBackground,
    secondaryContainer = ReveriePalette.SoftPeachTint,
    onSecondaryContainer = ReveriePalette.PrimaryText,
    tertiary = ReveriePalette.Gold,
    onTertiary = ReveriePalette.PrimaryText,
    background = ReveriePalette.Background,
    onBackground = ReveriePalette.PrimaryText,
    surface = ReveriePalette.SecondaryBackground,
    onSurface = ReveriePalette.PrimaryText,
    surfaceVariant = ReveriePalette.CardBackground,
    onSurfaceVariant = ReveriePalette.SecondaryText,
    outline = ReveriePalette.SubtleBorder,
    outlineVariant = ReveriePalette.Divider,
    error = ReveriePalette.ErrorWarm,
    onError = ReveriePalette.OnErrorWarm,
)

private val WarmDarkColorScheme = darkColorScheme(
    primary = ReveriePalette.DarkPrimaryText,
    onPrimary = ReveriePalette.DarkFocusBackground,
    primaryContainer = ReveriePalette.DarkCard,
    onPrimaryContainer = ReveriePalette.DarkPrimaryText,
    secondary = ReveriePalette.DarkAccent,
    onSecondary = ReveriePalette.DarkFocusBackground,
    secondaryContainer = ReveriePalette.DarkSurface,
    onSecondaryContainer = ReveriePalette.DarkPrimaryText,
    tertiary = ReveriePalette.DarkGold,
    onTertiary = ReveriePalette.DarkFocusBackground,
    background = ReveriePalette.DarkFocusBackground,
    onBackground = ReveriePalette.DarkPrimaryText,
    surface = ReveriePalette.DarkSurface,
    onSurface = ReveriePalette.DarkPrimaryText,
    surfaceVariant = ReveriePalette.DarkCard,
    onSurfaceVariant = ReveriePalette.DarkSecondaryText,
    outline = ReveriePalette.DarkBorder,
    outlineVariant = Color(0xFF2C2935),
    error = Color(0xFFE08C7E),
    onError = ReveriePalette.DarkFocusBackground,
)

val LocalReverieColors = staticCompositionLocalOf { WarmLightExtendedColors }

object ReverieThemeDefaults {
    val colors: ReverieExtendedColors
        @Composable get() = LocalReverieColors.current
}

/**
 * Resolves dark mode respecting the user's theme preference.
 * Defaults to [ThemeMode.WARM_LIGHT] to preserve the warm editorial identity.
 */
@Composable
fun shouldUseDarkTheme(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.WARM_LIGHT -> false
    ThemeMode.DARK -> true
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun ReverieTheme(
    themeMode: ThemeMode = ThemeMode.WARM_LIGHT,
    content: @Composable () -> Unit,
) {
    val useDark = shouldUseDarkTheme(themeMode)
    val colorScheme = if (useDark) WarmDarkColorScheme else WarmLightColorScheme
    val extendedColors = if (useDark) DarkExtendedColors else WarmLightExtendedColors

    CompositionLocalProvider(LocalReverieColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ReverieTypography,
            shapes = ReverieShapes,
            content = content,
        )
    }
}
