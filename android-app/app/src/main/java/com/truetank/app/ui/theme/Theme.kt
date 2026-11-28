package com.truetank.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class TrueTankColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val emerald: Color = EmeraldAccent,
    val electricBlue: Color = ElectricBlueAccent,
    val amber: Color = AmberAccent,
    val crimson: Color = CrimsonAccent
)

val LocalTrueTankColors = staticCompositionLocalOf {
    TrueTankColors(
        isDark = true,
        background = ObsidianBg,
        surface = ObsidianSurface,
        surfaceElevated = ObsidianSurfaceElevated,
        border = ObsidianBorder,
        textPrimary = ObsidianTextPrimary,
        textSecondary = ObsidianTextSecondary
    )
}

private val DarkScheme = darkColorScheme(
    primary = EmeraldAccent,
    onPrimary = Color(0xFF042F1E),
    secondary = ElectricBlueAccent,
    onSecondary = Color.White,
    tertiary = AmberAccent,
    background = ObsidianBg,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = ObsidianTextSecondary,
    outline = ObsidianBorder,
    error = CrimsonAccent
)

private val LightScheme = lightColorScheme(
    primary = EmeraldAccent,
    onPrimary = Color.White,
    secondary = ElectricBlueAccent,
    onSecondary = Color.White,
    tertiary = AmberAccent,
    background = DaylightBg,
    onBackground = DaylightTextPrimary,
    surface = DaylightSurface,
    onSurface = DaylightTextPrimary,
    surfaceVariant = DaylightSurfaceElevated,
    onSurfaceVariant = DaylightTextSecondary,
    outline = DaylightBorder,
    error = CrimsonAccent
)

@Composable
fun TrueTankTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) {
        TrueTankColors(
            isDark = true,
            background = ObsidianBg,
            surface = ObsidianSurface,
            surfaceElevated = ObsidianSurfaceElevated,
            border = ObsidianBorder,
            textPrimary = ObsidianTextPrimary,
            textSecondary = ObsidianTextSecondary
        )
    } else {
        TrueTankColors(
            isDark = false,
            background = DaylightBg,
            surface = DaylightSurface,
            surfaceElevated = DaylightSurfaceElevated,
            border = DaylightBorder,
            textPrimary = DaylightTextPrimary,
            textSecondary = DaylightTextSecondary
        )
    }

    CompositionLocalProvider(LocalTrueTankColors provides palette) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkScheme else LightScheme,
            typography = TrueTankTypography,
            content = content
        )
    }
}

