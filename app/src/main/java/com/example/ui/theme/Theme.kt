package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class TidewayExtendedColors(
    val cardBorder: Color,
    val chartAccent: Color,
    val chartSecondary: Color,
    val heroTextPrimary: Color,
    val heroTextSecondary: Color,
    val uvLow: Color,
    val uvModerate: Color,
    val uvHigh: Color,
    val uvVeryHigh: Color,
    val uvExtreme: Color,
    val waterSafe: Color,
    val waterAdvisory: Color,
    val waterClosed: Color,
    val waterOffSeason: Color,
    val isDark: Boolean,
)

private val DarkExtendedColors = TidewayExtendedColors(
    cardBorder = DarkHairline,
    chartAccent = CoastalTealBright,
    chartSecondary = PacificCyanBright,
    heroTextPrimary = Color(0xFFF8FAFC),
    heroTextSecondary = Color(0xFFCBD5E1),
    uvLow = UvLowColor,
    uvModerate = UvModerateColor,
    uvHigh = UvHighColor,
    uvVeryHigh = UvVeryHighColor,
    uvExtreme = UvExtremeColor,
    waterSafe = WaterSafeColor,
    waterAdvisory = WaterAdvisoryColor,
    waterClosed = WaterClosedColor,
    waterOffSeason = WaterOffSeasonColor,
    isDark = true,
)

private val LightExtendedColors = TidewayExtendedColors(
    cardBorder = LightHairline,
    chartAccent = PacificTealDeep,
    chartSecondary = MarineBlueDeep,
    heroTextPrimary = Color(0xFFF8FAFC),
    heroTextSecondary = Color(0xFFE2E8F0),
    uvLow = Color(0xFF059669),
    uvModerate = Color(0xFFCA8A04),
    uvHigh = Color(0xFFEA580C),
    uvVeryHigh = Color(0xFFDC2626),
    uvExtreme = Color(0xFF9333EA),
    waterSafe = Color(0xFF059669),
    waterAdvisory = Color(0xFFD97706),
    waterClosed = Color(0xFFDC2626),
    waterOffSeason = Color(0xFF475569),
    isDark = false,
)

val LocalTidewayColors = staticCompositionLocalOf { DarkExtendedColors }

private val DarkColorScheme = darkColorScheme(
    primary = CoastalTealBright,
    onPrimary = Color(0xFF032026),
    primaryContainer = CoastalTealContainerDark,
    onPrimaryContainer = Color(0xFF99F6E4),
    secondary = PacificCyanBright,
    onSecondary = Color(0xFF062135),
    secondaryContainer = PacificCyanContainerDark,
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = DriftwoodAmberBright,
    onTertiary = Color(0xFF2B1B00),
    background = OceanSlateBg,
    onBackground = MistForeground,
    surface = OceanSlateSurface,
    onSurface = MistForeground,
    surfaceVariant = OceanSlateSurfaceElevated,
    onSurfaceVariant = HarborSlateMuted,
    surfaceContainerLowest = OceanSlateBg,
    surfaceContainerLow = OceanSlateSurface,
    surfaceContainer = OceanSlateSurfaceElevated,
    surfaceContainerHigh = OceanSlateSurfaceHighest,
    outline = Color(0xFF334E68),
    outlineVariant = DarkHairline,
)

private val LightColorScheme = lightColorScheme(
    primary = PacificTealDeep,
    onPrimary = Color.White,
    primaryContainer = PacificTealContainerLight,
    onPrimaryContainer = Color(0xFF04343D),
    secondary = MarineBlueDeep,
    onSecondary = Color.White,
    secondaryContainer = MarineBlueContainerLight,
    onSecondaryContainer = Color(0xFF0C2D42),
    tertiary = CoastalAmberDeep,
    onTertiary = Color.White,
    background = CoastalFogBg,
    onBackground = DeepInkForeground,
    surface = SeaGlassSurface,
    onSurface = DeepInkForeground,
    surfaceVariant = SeaFogSurfaceVariant,
    onSurfaceVariant = HarborGreyMuted,
    surfaceContainerLowest = SeaGlassSurface,
    surfaceContainerLow = Color(0xFFF7FAFC),
    surfaceContainer = SeaFogSurfaceVariant,
    surfaceContainerHigh = SeaFogSurfaceHighest,
    outline = Color(0xFF9FB3C8),
    outlineVariant = LightHairline,
)

object TidewayThemeTokens {
    val colors: TidewayExtendedColors
        @Composable get() = LocalTidewayColors.current
}

@Composable
fun TidewayTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalTidewayColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TidewayTypography,
            content = content,
        )
    }
}
