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
    primary = OrangeTerracotta,
    onPrimary = Color.White,
    primaryContainer = OrangeSoftContainer,
    onPrimaryContainer = OnOrangeSoftContainer,
    secondary = SaffronAmber,
    onSecondary = Color.White,
    secondaryContainer = SaffronContainer,
    onSecondaryContainer = OnSaffronContainer,
    tertiary = OliveSage,
    onTertiary = Color.White,
    tertiaryContainer = OliveSageContainer,
    onTertiaryContainer = OnOliveSageContainer,
    background = WarmIvory,
    onBackground = EspressoInk,
    surface = WarmIvory,
    onSurface = EspressoInk,
    surfaceVariant = WarmSand,
    onSurfaceVariant = EspressoMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = WarmCream,
    surfaceContainer = WarmSand,
    surfaceContainerHigh = WarmSandHigh,
    outline = WarmOutline,
    outlineVariant = WarmOutlineSubtle,
    error = StatusPendingRed,
    onError = Color.White,
    errorContainer = StatusPendingBg,
    onErrorContainer = StatusPendingRed
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkOrangePrimary,
    onPrimary = DarkOnOrangePrimary,
    primaryContainer = DarkOrangeContainer,
    onPrimaryContainer = OrangeSoftContainer,
    secondary = SaffronContainer,
    onSecondary = OnSaffronContainer,
    secondaryContainer = Color(0xFF5A3100),
    onSecondaryContainer = SaffronContainer,
    tertiary = Color(0xFF93D6B1),
    onTertiary = Color(0xFF003823),
    background = DarkEspressoBg,
    onBackground = DarkTextPrimary,
    surface = DarkEspressoSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkEspressoCard,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = Color(0xFF140D09),
    surfaceContainerLow = DarkEspressoSurface,
    surfaceContainer = DarkEspressoCard,
    surfaceContainerHigh = Color(0xFF3C2B22),
    outline = DarkOutline,
    outlineVariant = Color(0xFF3E2E26),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

val HotelOrangeShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HotelOrangeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = HotelOrangeTypography,
        shapes = HotelOrangeShapes,
        content = content
    )
}
