package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ZepiFilmColorScheme = darkColorScheme(
    primary = CinemaGold,
    onPrimary = ObsidianVoid,
    primaryContainer = CinemaGoldContainer,
    onPrimaryContainer = CinemaGoldLight,
    secondary = AiCyan,
    onSecondary = ObsidianVoid,
    secondaryContainer = AiCyanContainer,
    onSecondaryContainer = AiCyan,
    tertiary = StudioEmerald,
    onTertiary = ObsidianVoid,
    tertiaryContainer = StudioEmeraldContainer,
    onTertiaryContainer = StudioEmerald,
    error = DirectorCoral,
    onError = ObsidianVoid,
    errorContainer = DirectorCoralContainer,
    onErrorContainer = Color(0xFFFFD9DF),
    background = ObsidianVoid,
    onBackground = StudioTextPrimary,
    surface = ObsidianSurface,
    onSurface = StudioTextPrimary,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = StudioTextSecondary,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianElevated,
    surfaceContainerHigh = ObsidianContainerHigh,
    outline = StudioOutline,
    outlineVariant = StudioOutlineVariant,
)

private val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ZepiFilmTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ZepiFilmColorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
