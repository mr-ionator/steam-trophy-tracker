package io.github.mrionator.trophytracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Gold for earned achievements, used outside the color scheme as well. */
val Gold = Color(0xFFF2C14E)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF66C0F4),
    onPrimary = Color(0xFF00344F),
    primaryContainer = Color(0xFF1B4A66),
    onPrimaryContainer = Color(0xFFCDE5FF),
    secondary = Gold,
    onSecondary = Color(0xFF3D2E00),
    secondaryContainer = Color(0xFF574400),
    onSecondaryContainer = Color(0xFFFFE08A),
    background = Color(0xFF0E141B),
    onBackground = Color(0xFFE1E6EC),
    surface = Color(0xFF0E141B),
    onSurface = Color(0xFFE1E6EC),
    surfaceVariant = Color(0xFF2A3440),
    onSurfaceVariant = Color(0xFFB4BEC9),
    surfaceContainerLowest = Color(0xFF0A0F14),
    surfaceContainerLow = Color(0xFF141B23),
    surfaceContainer = Color(0xFF171F28),
    surfaceContainerHigh = Color(0xFF1F2933),
    surfaceContainerHighest = Color(0xFF2A3440),
    outline = Color(0xFF6D7884),
    outlineVariant = Color(0xFF3A4550),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF00658F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC7E7FF),
    onPrimaryContainer = Color(0xFF001E2E),
    secondary = Color(0xFF745B00),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE08A),
    onSecondaryContainer = Color(0xFF241A00),
)

@Composable
fun TrophyTrackerTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}
