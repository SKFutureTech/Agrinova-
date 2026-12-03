package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = EmeraldLeaf,
    onPrimary = Color.White,
    primaryContainer = SoftMint,
    onPrimaryContainer = ForestGreen,
    secondary = HarvestGold,
    onSecondary = Color.White,
    secondaryContainer = WarmAmber,
    onSecondaryContainer = Color(0xFF4A2500),
    tertiary = SkyWater,
    onTertiary = Color.White,
    tertiaryContainer = SoftSky,
    onTertiaryContainer = Color(0xFF00354F),
    error = TerracottaAlert,
    onError = Color.White,
    errorContainer = SoftCoral,
    onErrorContainer = Color(0xFF5F040C),
    background = CreamCanvas,
    onBackground = InkDark,
    surface = SurfaceCard,
    onSurface = InkDark,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = InkMuted,
    outline = OutlineSoft,
    outlineVariant = OutlineSoft
)

private val DarkColors = darkColorScheme(
    primary = MintGlow,
    onPrimary = ForestGreen,
    primaryContainer = EmeraldLeaf,
    onPrimaryContainer = SoftMint,
    secondary = AmberGlow,
    onSecondary = Color(0xFF3E2200),
    secondaryContainer = Color(0xFF5C3800),
    onSecondaryContainer = WarmAmber,
    tertiary = SkyGlow,
    onTertiary = Color(0xFF002B3F),
    tertiaryContainer = Color(0xFF004C6D),
    onTertiaryContainer = SoftSky,
    error = Color(0xFFFF8A80),
    onError = Color(0xFF5F040C),
    errorContainer = Color(0xFF7A141C),
    onErrorContainer = SoftCoral,
    background = DarkCanvas,
    onBackground = CreamInk,
    surface = DarkSurface,
    onSurface = CreamInk,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = MutedMintInk,
    outline = DarkOutline,
    outlineVariant = DarkOutline
)

private val AgriShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AgriNovaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    fontScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = agriNovaTypography(fontScale),
        shapes = AgriShapes,
        content = content
    )
}
