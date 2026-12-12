package com.minebox.launcher.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val BgDeep = Color(0xFF080C0A)
val BgBase = Color(0xFF0C110E)
val Surface1 = Color(0xFF151C18)
val Surface2 = Color(0xFF1D2721)
val Surface3 = Color(0xFF26332B)
val AccentGreen = Color(0xFF62E08C)
val AccentSoft = Color(0xFF9FE8B8)
val AccentDeep = Color(0xFF1F6B43)
val TextMain = Color(0xFFEAF4ED)
val TextSub = Color(0xFF9CB3A5)
val WarnAmber = Color(0xFFF4C15D)

private val DarkColors = darkColorScheme(
    primary = AccentGreen,
    onPrimary = Color(0xFF06170D),
    primaryContainer = AccentDeep,
    onPrimaryContainer = Color(0xFFDDFBE7),
    secondary = Color(0xFF7FD8C6),
    onSecondary = Color(0xFF04211B),
    tertiary = WarnAmber,
    onTertiary = Color(0xFF241A00),
    background = BgBase,
    onBackground = TextMain,
    surface = Surface1,
    onSurface = TextMain,
    surfaceVariant = Surface2,
    onSurfaceVariant = TextSub,
    surfaceContainer = Surface2,
    surfaceContainerHigh = Surface3,
    outline = Color(0xFF35473C),
    outlineVariant = Color(0xFF243029),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF3A0906)
)

private val MineBoxShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun MineBoxTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColors, shapes = MineBoxShapes, content = content)
}
