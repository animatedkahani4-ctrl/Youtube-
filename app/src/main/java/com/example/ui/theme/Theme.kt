package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = StudioRedDark,
    onPrimary = Color.White,
    primaryContainer = StudioRedDarkContainer,
    onPrimaryContainer = StudioRedDarkOnContainer,
    secondary = StudioWhiteAccent,
    onSecondary = StudioOnWhiteAccent,
    secondaryContainer = StudioSecondaryDarkContainer,
    onSecondaryContainer = StudioOnSecondaryDarkContainer,
    tertiary = StudioAmberDark,
    onTertiary = Color(0xFF1F0E00),
    tertiaryContainer = StudioAmberDarkContainer,
    onTertiaryContainer = StudioAmberDarkOnContainer,
    background = StudioDarkBackground,
    onBackground = StudioDarkOnSurface,
    surface = StudioDarkSurface,
    onSurface = StudioDarkOnSurface,
    surfaceVariant = StudioDarkSurfaceHigh,
    onSurfaceVariant = StudioDarkOnSurfaceVariant,
    surfaceContainerLowest = StudioDarkSurfaceLowest,
    surfaceContainerLow = StudioDarkSurfaceLow,
    surfaceContainer = StudioDarkSurfaceContainer,
    surfaceContainerHigh = StudioDarkSurfaceHigh,
    surfaceContainerHighest = StudioDarkSurfaceHighest,
    outline = StudioDarkOutline,
    outlineVariant = StudioDarkOutlineVariant,
    error = StudioErrorDark,
    onError = Color.White,
    errorContainer = StudioErrorDarkContainer,
    onErrorContainer = Color(0xFFFFDAD6),
)

private val LightColorScheme = lightColorScheme(
    primary = StudioRedLight,
    onPrimary = Color.White,
    primaryContainer = StudioRedLightContainer,
    onPrimaryContainer = StudioRedLightOnContainer,
    secondary = StudioCharcoalAccent,
    onSecondary = Color.White,
    secondaryContainer = StudioSecondaryLightContainer,
    onSecondaryContainer = StudioOnSecondaryLightContainer,
    tertiary = StudioAmberLight,
    onTertiary = Color.White,
    tertiaryContainer = StudioAmberLightContainer,
    onTertiaryContainer = StudioAmberLightOnContainer,
    background = StudioLightBackground,
    onBackground = StudioLightOnSurface,
    surface = StudioLightSurface,
    onSurface = StudioLightOnSurface,
    surfaceVariant = StudioLightSurfaceHigh,
    onSurfaceVariant = StudioLightOnSurfaceVariant,
    surfaceContainerLowest = StudioLightSurfaceLowest,
    surfaceContainerLow = StudioLightSurfaceLow,
    surfaceContainer = StudioLightSurfaceContainer,
    surfaceContainerHigh = StudioLightSurfaceHigh,
    surfaceContainerHighest = StudioLightSurfaceHighest,
    outline = StudioLightOutline,
    outlineVariant = StudioLightOutlineVariant,
    error = StudioErrorLight,
    onError = Color.White,
    errorContainer = StudioErrorLightContainer,
    onErrorContainer = Color(0xFF410002),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun YTExtractorTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
