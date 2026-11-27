package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

enum class AppThemeMode(val storageKey: String, val label: String) {
    SYSTEM("SYSTEM", "Sesuai Sistem"),
    LIGHT("LIGHT", "Terang"),
    DARK("DARK", "Gelap");

    companion object {
        fun fromStorageKey(key: String?): AppThemeMode {
            return entries.firstOrNull { it.storageKey == key } ?: SYSTEM
        }
    }
}

private val LightColorScheme = lightColorScheme(
    primary = RetailPrimary,
    onPrimary = RetailOnPrimary,
    primaryContainer = RetailPrimaryContainer,
    onPrimaryContainer = RetailOnPrimaryContainer,
    secondary = RetailSecondary,
    onSecondary = RetailOnSecondary,
    secondaryContainer = RetailSecondaryContainer,
    onSecondaryContainer = RetailOnSecondaryContainer,
    tertiary = RetailTertiary,
    onTertiary = RetailOnTertiary,
    tertiaryContainer = RetailTertiaryContainer,
    onTertiaryContainer = RetailOnTertiaryContainer,
    background = RetailBackground,
    onBackground = RetailOnBackground,
    surface = RetailSurface,
    onSurface = RetailOnSurface,
    surfaceVariant = RetailSurfaceVariant,
    onSurfaceVariant = RetailOnSurfaceVariant,
    surfaceContainer = RetailSurfaceContainer,
    surfaceContainerHigh = RetailSurfaceContainerHigh,
    outline = RetailOutline,
    outlineVariant = RetailOutlineVariant,
    error = ErrorCrimson,
    onError = ErrorOnCrimson,
    errorContainer = ErrorContainerLight,
    onErrorContainer = ErrorOnContainerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkRetailPrimary,
    onPrimary = DarkRetailOnPrimary,
    primaryContainer = DarkRetailPrimaryContainer,
    onPrimaryContainer = DarkRetailOnPrimaryContainer,
    secondary = DarkRetailSecondary,
    onSecondary = DarkRetailOnSecondary,
    secondaryContainer = DarkRetailSecondaryContainer,
    onSecondaryContainer = DarkRetailOnSecondaryContainer,
    tertiary = DarkRetailTertiary,
    onTertiary = DarkRetailOnTertiary,
    tertiaryContainer = DarkRetailTertiaryContainer,
    onTertiaryContainer = DarkRetailOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

val AdimbaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun AdimbaTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val colorScheme = if (useDarkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AdimbaTypography,
        shapes = AdimbaShapes,
        content = content
    )
}
