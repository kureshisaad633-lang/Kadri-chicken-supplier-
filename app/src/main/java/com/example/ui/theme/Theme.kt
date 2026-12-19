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

private val KadriLightColorScheme = lightColorScheme(
    primary = CrimsonPrimary,
    onPrimary = Color.White,
    primaryContainer = CrimsonContainer,
    onPrimaryContainer = OnCrimsonContainer,
    secondary = SaffronSecondary,
    onSecondary = Color.White,
    secondaryContainer = SaffronContainer,
    onSecondaryContainer = OnSaffronContainer,
    tertiary = FreshGreenTertiary,
    onTertiary = Color.White,
    tertiaryContainer = FreshGreenContainer,
    onTertiaryContainer = OnFreshGreenContainer,
    background = CreamBackground,
    onBackground = InkOnBackground,
    surface = CreamSurface,
    onSurface = InkOnBackground,
    surfaceVariant = CreamSurfaceLow,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = CreamSurfaceLow,
    surfaceContainer = CreamSurfaceMid,
    surfaceContainerHigh = CreamSurfaceHigh,
    surfaceContainerHighest = WarmOutlineVariant,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant,
    error = StatusError,
    onError = Color.White,
    errorContainer = StatusErrorContainer,
    onErrorContainer = OnCrimsonContainer
)

private val KadriDarkColorScheme = darkColorScheme(
    primary = DarkCrimsonPrimary,
    onPrimary = DarkOnCrimson,
    primaryContainer = DarkCrimsonContainer,
    onPrimaryContainer = CrimsonContainer,
    secondary = DarkSaffron,
    onSecondary = DarkOnSaffron,
    secondaryContainer = DarkSaffronContainer,
    onSecondaryContainer = SaffronContainer,
    tertiary = DarkFreshGreen,
    onTertiary = Color(0xFF003919),
    tertiaryContainer = DarkFreshGreenContainer,
    onTertiaryContainer = FreshGreenContainer,
    background = DarkBackground,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceMid,
    onSurfaceVariant = DarkInkMuted,
    surfaceContainerLowest = Color(0xFF120E0C),
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = Color(0xFF423630),
    outline = DarkOutline,
    outlineVariant = Color(0xFF3E332C)
)

val KadriShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KadriChickenTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) KadriDarkColorScheme else KadriLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = KadriTypography,
        shapes = KadriShapes,
        content = content
    )
}
