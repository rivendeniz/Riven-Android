package com.example.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val RivenDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = ObsidianBlack,
    primaryContainer = NeonCyanContainer,
    onPrimaryContainer = NeonCyan,
    secondary = ElectricPurple,
    onSecondary = TextPrimary,
    secondaryContainer = ElectricPurpleContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = NeonCyanDim,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceVariant,
    outline = GlassBorderCyan,
    outlineVariant = Color(0xFF2B2B40),
    error = StatusError,
    onError = ObsidianBlack
)

private val RivenLightColorScheme = lightColorScheme(
    primary = NeonCyanDim,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD4F8FF),
    onPrimaryContainer = Color(0xFF002D36),
    secondary = ElectricPurpleDim,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0DBFF),
    onSecondaryContainer = Color(0xFF2D004F),
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnBackground,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF444B5E),
    error = StatusError,
    onError = Color.White
)

/**
 * Riven Launcher için dark-first Material 3 tema sarmalayıcısı.
 * Varsayılan olarak koyu (#0A0A0F) modda başlar ve Android 12+ cihazlarda
 * Material You dynamic color desteğini opsiyonel olarak sunar.
 */
@Composable
fun RivenLauncherTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> RivenDarkColorScheme
        else -> RivenLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = RivenTypography,
        shapes = RivenShapes,
        content = content
    )
}
