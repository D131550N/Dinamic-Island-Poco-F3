package com.ilha.dinamica.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val HyperBlue = Color(0xFF3482FF)

private val Dark = darkColorScheme(
    primary = Color(0xFF7FA8FF),
    onPrimary = Color(0xFF002A75),
    primaryContainer = Color(0xFF1E3F8A),
    onPrimaryContainer = Color(0xFFDCE4FF),
    secondary = Color(0xFFB5C4FF),
    secondaryContainer = Color(0xFF26304A),
    onSecondaryContainer = Color(0xFFDCE2FA),
    tertiary = Color(0xFF6EE7A8),
    background = Color(0xFF0E0F13),
    onBackground = Color(0xFFE4E5EC),
    surface = Color(0xFF0E0F13),
    onSurface = Color(0xFFE4E5EC),
    surfaceVariant = Color(0xFF1E2028),
    onSurfaceVariant = Color(0xFFB0B3C0),
    surfaceContainerLowest = Color(0xFF0A0B0E),
    surfaceContainerLow = Color(0xFF15161B),
    surfaceContainer = Color(0xFF191A20),
    surfaceContainerHigh = Color(0xFF202128),
    surfaceContainerHighest = Color(0xFF272932),
    outline = Color(0xFF3A3D48),
    outlineVariant = Color(0xFF2A2C35),
    error = Color(0xFFFF6B6B),
)

private val Light = lightColorScheme(
    primary = HyperBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FF),
    onPrimaryContainer = Color(0xFF001A4D),
    secondary = Color(0xFF4F5B7A),
    secondaryContainer = Color(0xFFE3E8F7),
    onSecondaryContainer = Color(0xFF1A2236),
    tertiary = Color(0xFF16A34A),
    background = Color(0xFFF6F7FB),
    onBackground = Color(0xFF15171C),
    surface = Color(0xFFF6F7FB),
    onSurface = Color(0xFF15171C),
    surfaceVariant = Color(0xFFE9EBF2),
    onSurfaceVariant = Color(0xFF555A68),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF0F2F8),
    surfaceContainerHighest = Color(0xFFE8EBF3),
    outline = Color(0xFFC3C7D3),
    outlineVariant = Color(0xFFDDE0E8),
)

@Composable
fun IslandTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(26.dp),
        ),
        content = content,
    )
}
