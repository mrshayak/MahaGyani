package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: SYSTEM
    }
}

val LocalMahaColors = staticCompositionLocalOf { MahaLightColors }

object MahaTheme {
    val colors: MahaColors
        @Composable
        @ReadOnlyComposable
        get() = LocalMahaColors.current
}

private fun toLightColorScheme(c: MahaColors) = lightColorScheme(
    primary = c.primary,
    onPrimary = c.onPrimary,
    primaryContainer = c.primaryContainer,
    onPrimaryContainer = c.onPrimaryContainer,
    secondary = c.saffron,
    onSecondary = c.primaryDeep,
    secondaryContainer = c.saffronSoft,
    onSecondaryContainer = c.saffronText,
    tertiary = c.primaryLight,
    onTertiary = c.onPrimary,
    tertiaryContainer = c.primaryContainer,
    onTertiaryContainer = c.onPrimaryContainer,
    background = c.background,
    onBackground = c.textPrimary,
    surface = c.surface,
    onSurface = c.textPrimary,
    surfaceVariant = c.surfaceVariant,
    onSurfaceVariant = c.textSecondary,
    outline = c.outline,
    outlineVariant = c.outline,
    error = c.danger,
    onError = c.onPrimary,
    errorContainer = c.dangerTint,
    onErrorContainer = c.danger,
)

private fun toDarkColorScheme(c: MahaColors) = darkColorScheme(
    primary = c.primary,
    onPrimary = c.onPrimary,
    primaryContainer = c.primaryContainer,
    onPrimaryContainer = c.onPrimaryContainer,
    secondary = c.saffron,
    onSecondary = c.background,
    secondaryContainer = c.saffronSoft,
    onSecondaryContainer = c.saffronText,
    tertiary = c.primaryLight,
    onTertiary = c.background,
    tertiaryContainer = c.primaryContainer,
    onTertiaryContainer = c.onPrimaryContainer,
    background = c.background,
    onBackground = c.textPrimary,
    surface = c.surface,
    onSurface = c.textPrimary,
    surfaceVariant = c.surfaceVariant,
    onSurfaceVariant = c.textSecondary,
    outline = c.outline,
    outlineVariant = c.outline,
    error = c.danger,
    onError = c.background,
    errorContainer = c.dangerTint,
    onErrorContainer = c.danger,
)

private val MahaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun MahaMarathonTheme(
    isHindi: Boolean = false,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val mahaColors = if (useDark) MahaDarkColors else MahaLightColors
    val colorScheme = if (useDark) toDarkColorScheme(mahaColors) else toLightColorScheme(mahaColors)

    CompositionLocalProvider(LocalMahaColors provides mahaColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildAppTypography(isHindi = isHindi, colors = mahaColors),
            shapes = MahaShapes,
            content = content,
        )
    }
}
