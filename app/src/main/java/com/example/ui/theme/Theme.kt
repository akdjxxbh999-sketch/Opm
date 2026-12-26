package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ThaiDubLightColorScheme = lightColorScheme(
    primary = SkyBlue,
    onPrimary = Color.White,
    primaryContainer = SkyBlueSoft,
    onPrimaryContainer = SkyBlueDeep,
    secondary = SoftLavender,
    onSecondary = Color.White,
    secondaryContainer = SoftLavenderSoft,
    onSecondaryContainer = SoftLavenderDeep,
    tertiary = CoralCue,
    onTertiary = Color.White,
    tertiaryContainer = CoralCueContainer,
    onTertiaryContainer = SkyBlueDeep,
    background = IosBackgroundMid,
    onBackground = TextPrimary,
    surface = GlassSurfaceStrong,
    onSurface = TextPrimary,
    surfaceVariant = GlassSurfaceSoft,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = IosBackgroundMid,
    surfaceContainer = GlassSurface,
    surfaceContainerHigh = GlassSurfaceStrong,
    surfaceContainerHighest = IosBackgroundBottom,
    outline = GlassBorder,
    outlineVariant = Color(0xFFEDF1F7),
    error = RoseError,
    onError = Color.White,
    errorContainer = RoseErrorSoft,
    onErrorContainer = RoseError,
)

private val ThaiDubShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun ThaiDubTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ThaiDubLightColorScheme,
        typography = ThaiDubTypography,
        shapes = ThaiDubShapes,
        content = content,
    )
}
