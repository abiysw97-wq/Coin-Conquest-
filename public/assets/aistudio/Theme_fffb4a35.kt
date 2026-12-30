package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorShadeHighLight = androidx.compose.ui.graphics.Color(0xFFE6EAE6)
private val ColorShadeHighDark = androidx.compose.ui.graphics.Color(0xFF28342E)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = PureWhite,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldOnContainer,
    secondary = AmberSecondary,
    onSecondary = PureWhite,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = AmberOnContainer,
    tertiary = TealTertiary,
    onTertiary = PureWhite,
    background = WarmAlabaster,
    onBackground = InkDark,
    surface = PureWhite,
    onSurface = InkDark,
    surfaceVariant = SoftSageSurface,
    onSurfaceVariant = MutedPine,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = PureWhite,
    surfaceContainer = SoftSageSurface,
    surfaceContainerHigh = ColorShadeHighLight,
    outline = OutlineLight,
    outlineVariant = HairlineLight,
    error = RoseError,
    onError = PureWhite,
    errorContainer = RoseErrorContainer,
    onErrorContainer = RoseError
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = EmeraldOnPrimaryDark,
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = EmeraldOnContainerDark,
    secondary = AmberSecondaryDark,
    onSecondary = AmberOnContainer,
    secondaryContainer = AmberContainerDark,
    onSecondaryContainer = AmberOnContainerDark,
    tertiary = TealTertiaryDark,
    onTertiary = EmeraldOnPrimaryDark,
    background = DeepPineNight,
    onBackground = MistWhite,
    surface = CharcoalPine,
    onSurface = MistWhite,
    surfaceVariant = ElevatedPine,
    onSurfaceVariant = SoftLichen,
    surfaceContainerLowest = DeepPineNight,
    surfaceContainerLow = CharcoalPine,
    surfaceContainer = ElevatedPine,
    surfaceContainerHigh = ColorShadeHighDark,
    outline = OutlineDark,
    outlineVariant = HairlineDark,
    error = RoseErrorDark,
    onError = RoseErrorContainerDark,
    errorContainer = RoseErrorContainerDark,
    onErrorContainer = RoseErrorDark
)

val SnapLedgerShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SnapLedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SnapLedgerTypography,
        shapes = SnapLedgerShapes,
        content = content
    )
}
