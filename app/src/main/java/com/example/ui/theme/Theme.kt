package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.domain.model.ThemeMode

private val ObsidianDarkColorScheme = darkColorScheme(
    primary = CyanPrimary,
    onPrimary = OnCyan,
    primaryContainer = CyanContainer,
    onPrimaryContainer = OnCyanContainer,
    secondary = TealSecondary,
    onSecondary = OnCyan,
    secondaryContainer = TealContainer,
    onSecondaryContainer = OnTealContainer,
    tertiary = CyanPrimaryMuted,
    onTertiary = OnCyan,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = PureOledBlack,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = StatusOfflineRed,
    onError = Color.White,
    errorContainer = StatusErrorContainer,
    onErrorContainer = OnErrorColor
)

private val PureOledColorScheme = ObsidianDarkColorScheme.copy(
    background = PureOledBlack,
    surface = Color(0xFF06080C),
    surfaceContainerLow = Color(0xFF080C12),
    surfaceContainer = Color(0xFF0D141E),
    surfaceContainerHigh = Color(0xFF131D2B)
)

private val CrispLightColorScheme = lightColorScheme(
    primary = CyanDarkPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC2F3FC),
    onPrimaryContainer = Color(0xFF001F25),
    secondary = Color(0xFF2B6770),
    onSecondary = Color.White,
    background = LightSurface,
    onBackground = Color(0xFF0D1821),
    surface = Color.White,
    onSurface = Color(0xFF0D1821),
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF475B6E),
    outline = Color(0xFFB5C7D6),
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

val TohidShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TohidVoiceTheme(
    themeMode: ThemeMode = ThemeMode.OBSIDIAN_DARK,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        ThemeMode.OBSIDIAN_DARK -> ObsidianDarkColorScheme
        ThemeMode.PURE_OLED -> PureOledColorScheme
        ThemeMode.SYSTEM -> if (isSystemInDarkTheme()) ObsidianDarkColorScheme else CrispLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = TohidTypography,
        shapes = TohidShapes,
        content = content
    )
}
