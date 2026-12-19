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

private val AquaLightColorScheme = lightColorScheme(
    primary = AquaOceanPrimary,
    onPrimary = AquaPureWhite,
    primaryContainer = AquaMistLight,
    onPrimaryContainer = AquaOceanDark,
    secondary = AquaCyanAccent,
    onSecondary = AquaPureWhite,
    secondaryContainer = Color(0xFFD6F4FF),
    onSecondaryContainer = Color(0xFF003549),
    tertiary = Color(0xFF00838F),
    onTertiary = AquaPureWhite,
    background = AquaIceSurface,
    onBackground = Color(0xFF0D1B2A),
    surface = AquaPureWhite,
    onSurface = Color(0xFF0D1B2A),
    surfaceVariant = Color(0xFFE5EFFA),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
    error = AquaError,
    onError = AquaPureWhite
)

private val AquaDarkColorScheme = darkColorScheme(
    primary = AquaCyanBright,
    onPrimary = Color(0xFF002546),
    primaryContainer = Color(0xFF004582),
    onPrimaryContainer = Color(0xFFD1E9FF),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF002A3A),
    secondaryContainer = Color(0xFF083D56),
    onSecondaryContainer = Color(0xFFC2EDFF),
    tertiary = Color(0xFF4DD0E1),
    onTertiary = Color(0xFF00272B),
    background = AquaNightBg,
    onBackground = Color(0xFFE8F1FA),
    surface = AquaNightSurface,
    onSurface = Color(0xFFE8F1FA),
    surfaceVariant = AquaNightCard,
    onSurfaceVariant = Color(0xFF9FB3C8),
    outline = Color(0xFF28425E),
    outlineVariant = Color(0xFF1A314A),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A)
)

val AquaPureShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AquaPureTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) AquaDarkColorScheme else AquaLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AquaPureTypography,
        shapes = AquaPureShapes,
        content = content
    )
}
