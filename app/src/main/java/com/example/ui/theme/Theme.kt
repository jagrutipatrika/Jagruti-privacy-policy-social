package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val JagrutiLightColorScheme = lightColorScheme(
    primary = ForestGreen,
    onPrimary = CrispPaper,
    primaryContainer = SageContainer,
    onPrimaryContainer = OnSageContainer,
    secondary = BurnishedGold,
    onSecondary = CrispPaper,
    secondaryContainer = GoldWashContainer,
    onSecondaryContainer = OnGoldWashContainer,
    tertiary = DeepForest,
    onTertiary = CrispPaper,
    background = WarmCream,
    onBackground = CharcoalInk,
    surface = PalmLeafParchment,
    onSurface = CharcoalInk,
    surfaceVariant = SoftStoneSurface,
    onSurfaceVariant = MutedInk,
    surfaceContainerLowest = CrispPaper,
    surfaceContainerLow = PalmLeafParchment,
    surfaceContainer = SoftStoneSurface,
    outline = HairlineOutline,
    outlineVariant = HairlineOutline,
    error = CrimsonError,
    onError = CrispPaper
)

private val JagrutiDarkColorScheme = darkColorScheme(
    primary = DarkForestPrimary,
    onPrimary = DeepForest,
    primaryContainer = DarkForestContainer,
    onPrimaryContainer = SageContainer,
    secondary = DarkGoldSecondary,
    onSecondary = OnGoldWashContainer,
    secondaryContainer = DarkGoldContainer,
    onSecondaryContainer = GoldWashContainer,
    background = DarkSurface,
    onBackground = DarkCreamText,
    surface = DarkSurfaceElevated,
    onSurface = DarkCreamText,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkMutedText,
    surfaceContainerLowest = DarkSurface,
    surfaceContainerLow = DarkSurfaceElevated,
    outline = MutedInk
)

val JagrutiShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun JagrutiPatrikaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // Use Jagruti Patrika's signature Forest Green, Antique Gold, and Warm Cream editorial palette
    val colorScheme = if (darkTheme) JagrutiDarkColorScheme else JagrutiLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = JagrutiShapes,
        content = content
    )
}
