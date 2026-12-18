package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val KesifColorScheme = lightColorScheme(
    primary = LagoonBlue,
    onPrimary = CloudCream,
    primaryContainer = Color(0xFFD2F4FC),
    onPrimaryContainer = DeepLagoonInk,
    secondary = MeadowGreen,
    onSecondary = CloudCream,
    secondaryContainer = Color(0xFFD6F8E3),
    onSecondaryContainer = DeepLagoonInk,
    tertiary = SunAmber,
    onTertiary = DeepLagoonInk,
    tertiaryContainer = SandWarm,
    onTertiaryContainer = DeepLagoonInk,
    background = CloudCream,
    onBackground = DeepLagoonInk,
    surface = CloudCream,
    onSurface = DeepLagoonInk,
    surfaceVariant = SandWarm,
    onSurfaceVariant = MutedSlate,
    error = CoralBerry,
    onError = CloudCream
)

private val KesifShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = KesifColorScheme,
        typography = Typography,
        shapes = KesifShapes,
        content = content
    )
}
