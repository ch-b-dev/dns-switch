package com.boufnar.dnsswitch.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val Light = lightColorScheme(
    primary = Color(0xFF12803C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC9F2D5),
    onPrimaryContainer = Color(0xFF00210F),
    secondaryContainer = Color(0xFFE6E6E6),
    onSecondaryContainer = Color(0xFF0F0F0F),
    background = Color.White,
    onBackground = Color(0xFF0F0F0F),
    surface = Color.White,
    onSurface = Color(0xFF0F0F0F),
    onSurfaceVariant = Color(0xFF606060),
    outline = Color(0xFF8A8A8A),
    outlineVariant = Color(0xFFDDDDDD),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F7F7),
    surfaceContainer = Color(0xFFFAFAFA),
    surfaceContainerHigh = Color(0xFFF2F2F2),
    surfaceContainerHighest = Color(0xFFE8E8E8),
    inverseSurface = Color(0xFF1C1C1C),
    inverseOnSurface = Color(0xFFF1F1F1),
    inversePrimary = Color(0xFF3DDC74)
)

private val Dark = darkColorScheme(
    primary = Color(0xFF3DDC74),
    onPrimary = Color(0xFF00290F),
    primaryContainer = Color(0xFF0B4A24),
    onPrimaryContainer = Color(0xFFC9F2D5),
    secondaryContainer = Color(0xFF2A2A2A),
    onSecondaryContainer = Color(0xFFF1F1F1),
    background = Color.Black,
    onBackground = Color(0xFFF1F1F1),
    surface = Color.Black,
    onSurface = Color(0xFFF1F1F1),
    onSurfaceVariant = Color(0xFFAAAAAA),
    outline = Color(0xFF717171),
    outlineVariant = Color(0xFF2C2C2C),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0F0F0F),
    surfaceContainer = Color(0xFF121212),
    surfaceContainerHigh = Color(0xFF1C1C1C),
    surfaceContainerHighest = Color(0xFF272727),
    inverseSurface = Color(0xFF2E2E2E),
    inverseOnSurface = Color(0xFFF1F1F1),
    inversePrimary = Color(0xFF3DDC74)
)

/** Messages at the bottom use the smallest shape. */
private val Rounded = Shapes(extraSmall = RoundedCornerShape(18.dp))

/** The look of Cactus: black or white with one green accent. Follows the phone's light or dark mode. */
@Composable
fun DnsTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, shapes = Rounded, content = content)
}
