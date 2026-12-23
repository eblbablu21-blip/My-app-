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

private val LightColorScheme = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = ForestOnPrimary,
    primaryContainer = SageContainer,
    onPrimaryContainer = SageOnContainer,
    secondary = TerracottaSecondary,
    onSecondary = TerracottaOnSecondary,
    secondaryContainer = BlushContainer,
    onSecondaryContainer = BlushOnContainer,
    tertiary = ChampagneTertiary,
    onTertiary = ChampagneOnTertiary,
    tertiaryContainer = CreamGoldContainer,
    onTertiaryContainer = CreamGoldOnContainer,
    background = AlabasterBackground,
    onBackground = CharcoalOnBackground,
    surface = AlabasterBackground,
    onSurface = CharcoalOnBackground,
    surfaceVariant = StoneSurface,
    onSurfaceVariant = WarmTaupe,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = StoneSurfaceLow,
    surfaceContainer = StoneSurface,
    surfaceContainerHigh = StoneSurfaceHigh,
    surfaceContainerHighest = StoneSurfaceHighest,
    outline = StoneOutline,
    outlineVariant = LinenHairline,
    error = RoseError,
    onError = Color.White,
    errorContainer = RoseErrorContainer,
    onErrorContainer = RoseOnErrorContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkSagePrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkSageContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkBlushSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkBlushContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkGoldTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = Color(0xFF4F3814),
    onTertiaryContainer = Color(0xFFF6E3C3),
    background = DarkForestBackground,
    onBackground = DarkOnSurface,
    surface = DarkForestBackground,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurface,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF0D120F),
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC)
)

val PetalShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PetalAtelierTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = PetalShapes,
        content = content
    )
}
