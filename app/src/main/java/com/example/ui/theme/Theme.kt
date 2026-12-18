package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VolumeLightColorScheme = lightColorScheme(
    primary = AccentIndigo,
    onPrimary = SurfacePureWhite,
    primaryContainer = AccentIceContainer,
    onPrimaryContainer = AccentCobaltDark,
    secondary = AccentCobalt,
    onSecondary = SurfacePureWhite,
    secondaryContainer = SurfaceMutedChip,
    onSecondaryContainer = InkObsidian,
    tertiary = StatusEmerald,
    onTertiary = SurfacePureWhite,
    tertiaryContainer = StatusEmeraldBg,
    onTertiaryContainer = StatusEmerald,
    error = StatusMuteRed,
    onError = SurfacePureWhite,
    errorContainer = StatusMuteRedBg,
    onErrorContainer = StatusMuteRed,
    background = CanvasPorcelain,
    onBackground = InkObsidian,
    surface = SurfacePureWhite,
    onSurface = InkObsidian,
    surfaceVariant = SurfaceMutedChip,
    onSurfaceVariant = InkSlate,
    outline = OutlineHairline,
    outlineVariant = OutlineStrong
)

private val VolumeShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun VolumeControllerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VolumeLightColorScheme,
        typography = VolumeTypography,
        shapes = VolumeShapes,
        content = content
    )
}
