package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val VoxelColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = ObsidianBg,
    secondary = AmberAccent,
    onSecondary = ObsidianBg,
    tertiary = SkyAccent,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    error = CrimsonHealth,
    outline = ObsidianHudBorder
)

@Composable
fun RusthyVoxelTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VoxelColorScheme,
        typography = Typography,
        content = content
    )
}
