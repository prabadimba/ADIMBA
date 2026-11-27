package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.model.AppThemeMode

data class AdimbaSemanticColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val isDark: Boolean,
)

val LocalAdimbaColors = staticCompositionLocalOf {
    AdimbaSemanticColors(
        success = PosSuccessLight,
        successContainer = PosSuccessContainerLight,
        warning = PosWarningLight,
        warningContainer = PosWarningContainerLight,
        isDark = false,
    )
}

@Composable
fun AdimbaTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) AdimbaDarkColorScheme else AdimbaLightColorScheme
    val semanticColors = if (isDark) {
        AdimbaSemanticColors(
            success = PosSuccessDark,
            successContainer = PosSuccessContainerDark,
            warning = PosWarningDark,
            warningContainer = PosWarningContainerDark,
            isDark = true,
        )
    } else {
        AdimbaSemanticColors(
            success = PosSuccessLight,
            successContainer = PosSuccessContainerLight,
            warning = PosWarningLight,
            warningContainer = PosWarningContainerLight,
            isDark = false,
        )
    }

    CompositionLocalProvider(LocalAdimbaColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AdimbaTypography,
            content = content,
        )
    }
}
