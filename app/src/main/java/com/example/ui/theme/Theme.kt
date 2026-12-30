package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = CrimsonPrimary,
    onPrimary = Color.White,
    primaryContainer = CrimsonContainer,
    onPrimaryContainer = OnCrimsonContainer,
    secondary = BlueprintNavy,
    onSecondary = Color.White,
    secondaryContainer = BlueprintSoft,
    onSecondaryContainer = BlueprintNavy,
    tertiary = EmeraldSuccess,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldSoft,
    onTertiaryContainer = EmeraldSuccess,
    background = SurfacePaper,
    onBackground = InkPrimary,
    surface = SurfaceCard,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceSubtle,
    onSurfaceVariant = InkSecondary,
    outline = OutlineSoft,
    error = DangerRed,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = CrimsonDarkPrimary,
    onPrimary = CrimsonDarkOnPrimary,
    primaryContainer = CrimsonDarkContainer,
    onPrimaryContainer = CrimsonContainer,
    secondary = Color(0xFF93C5FD),
    onSecondary = BlueprintNavy,
    secondaryContainer = Color(0xFF1E3A5F),
    onSecondaryContainer = BlueprintSoft,
    tertiary = Color(0xFF86EFAC),
    onTertiary = Color(0xFF052E16),
    tertiaryContainer = Color(0xFF14532D),
    onTertiaryContainer = EmeraldSoft,
    background = SurfaceDarkBg,
    onBackground = Color(0xFFF3F4F6),
    surface = SurfaceDarkCard,
    onSurface = Color(0xFFF3F4F6),
    surfaceVariant = SurfaceDarkVariant,
    onSurfaceVariant = Color(0xFFD1D5DB),
    outline = Color(0xFF3F3B3B),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF7F1D1D)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun BangChamCongTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
