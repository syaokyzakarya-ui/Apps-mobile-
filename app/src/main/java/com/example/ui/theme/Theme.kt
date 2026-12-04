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
    primary = NavyPrimary,
    onPrimary = Color.White,
    primaryContainer = NavyContainer,
    onPrimaryContainer = OnNavyContainer,
    secondary = SlateSecondary,
    onSecondary = Color.White,
    secondaryContainer = SlateContainer,
    onSecondaryContainer = OnSlateContainer,
    tertiary = AccentTeal,
    onTertiary = Color.White,
    tertiaryContainer = AccentTealContainer,
    onTertiaryContainer = NavyPrimary,
    background = SurfaceLight,
    onBackground = InkPrimary,
    surface = SurfaceCardLight,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = InkSecondary,
    outline = OutlineLight,
    outlineVariant = Color(0xFFE2E8F0),
    error = StatusRedText,
    onError = Color.White,
    errorContainer = StatusRedBg,
    onErrorContainer = StatusRedText
)

private val DarkColorScheme = darkColorScheme(
    primary = NavyDarkPrimary,
    onPrimary = NavyDarkOnPrimary,
    primaryContainer = NavyDarkContainer,
    onPrimaryContainer = Color(0xFFE0ECFF),
    secondary = Color(0xFF9FB9D6),
    onSecondary = NavyDarkOnPrimary,
    secondaryContainer = NavyDarkVariant,
    onSecondaryContainer = Color(0xFFD5E3F3),
    tertiary = Color(0xFF67E8F9),
    onTertiary = Color(0xFF083344),
    background = NavyDarkSurface,
    onBackground = Color(0xFFF1F5F9),
    surface = NavyDarkCard,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = NavyDarkVariant,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = OutlineDark,
    outlineVariant = Color(0xFF23354C),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF7F1D1D),
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFECACA)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun NikCheckerTheme(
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
