package com.minebox.launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val GreenDark = Color(0xFF0E1F14)
val GreenPrimary = Color(0xFF5FE07A)
val GreenAccent = Color(0xFF43A047)
val GreenDeep = Color(0xFF1B5E20)
val SurfaceDark = Color(0xFF14281C)
val OnSurface = Color(0xFFE8F5E9)

private val DarkColors = darkColorScheme(
    primary = GreenPrimary,
    onPrimary = Color(0xFF05210B),
    primaryContainer = GreenDeep,
    onPrimaryContainer = OnSurface,
    secondary = GreenAccent,
    onSecondary = Color.White,
    background = GreenDark,
    onBackground = OnSurface,
    surface = SurfaceDark,
    onSurface = OnSurface,
    surfaceVariant = Color(0xFF1E3A28),
    onSurfaceVariant = Color(0xFFB9D6BB),
    error = Color(0xFFEF5350)
)

@Composable
fun MineBoxTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColors, content = content)
}
