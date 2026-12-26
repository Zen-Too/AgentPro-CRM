package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorSurfaceLowLight = androidx.compose.ui.graphics.Color(0xFFF9FBFD)
private val ColorSurfaceHighLight = androidx.compose.ui.graphics.Color(0xFFE5ECF3)
private val ColorOnPrimaryDark = androidx.compose.ui.graphics.Color(0xFF061E35)

private val LightColorScheme = lightColorScheme(
    primary = SapphireNavy,
    onPrimary = CrispWhite,
    primaryContainer = SapphireContainerLight,
    onPrimaryContainer = OnSapphireContainerLight,
    secondary = BurnishedGold,
    onSecondary = CrispWhite,
    secondaryContainer = ChampagneContainerLight,
    onSecondaryContainer = OnChampagneContainerLight,
    tertiary = SlateTeal,
    onTertiary = CrispWhite,
    tertiaryContainer = TealContainerLight,
    onTertiaryContainer = OnTealContainerLight,
    background = AlabasterBg,
    onBackground = InkPrimary,
    surface = CrispWhite,
    onSurface = InkPrimary,
    surfaceVariant = SoftTintSurface,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = CrispWhite,
    surfaceContainerLow = ColorSurfaceLowLight,
    surfaceContainer = SoftTintSurface,
    surfaceContainerHigh = ColorSurfaceHighLight,
    surfaceContainerHighest = HairlineLight,
    outline = HairlineLight,
    outlineVariant = HairlineVariantLight,
    error = CrimsonError,
    onError = CrispWhite,
    errorContainer = CrimsonContainerLight,
    onErrorContainer = OnCrimsonContainerLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = SapphireSkyDark,
    onPrimary = ColorOnPrimaryDark,
    primaryContainer = SapphireContainerDark,
    onPrimaryContainer = OnSapphireContainerDark,
    secondary = BurnishedGoldDark,
    onSecondary = OnChampagneContainerLight,
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = OnGoldContainerDark,
    tertiary = SlateTealDark,
    onTertiary = OnTealContainerLight,
    tertiaryContainer = TealContainerDark,
    onTertiaryContainer = OnTealContainerDark,
    background = MidnightBg,
    onBackground = DarkInkPrimary,
    surface = DeepSlateSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = ElevatedSlate,
    onSurfaceVariant = DarkInkSecondary,
    surfaceContainerLowest = MidnightBg,
    surfaceContainerLow = DeepSlateSurface,
    surfaceContainer = ElevatedSlate,
    surfaceContainerHigh = HairlineVariantDark,
    surfaceContainerHighest = HairlineDark,
    outline = HairlineDark,
    outlineVariant = HairlineVariantDark,
    error = CrimsonErrorDark,
    onError = OnCrimsonContainerLight,
    errorContainer = CrimsonContainerDark,
    onErrorContainer = OnCrimsonContainerDark,
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AgentProTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
