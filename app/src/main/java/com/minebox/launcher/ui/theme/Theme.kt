package com.minebox.launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val MineGreen = Color(0xFF5BE37D)
val MineGreenDark = Color(0xFF27A35C)
val MineBlue = Color(0xFF6FD3FF)
val MineAmber = Color(0xFFFFC857)
val MineRed = Color(0xFFFF6B6B)
val MineBg = Color(0xFF0B1210)
val MineSurface = Color(0xFF111B17)
val MineSurfaceHigh = Color(0xFF182620)
val MineOutline = Color(0xFF2E4239)
val MineText = Color(0xFFE6F1EA)
val MineTextDim = Color(0xFFA3B7AC)

private val MineBoxColors = darkColorScheme(
    primary = MineGreen,
    onPrimary = Color(0xFF00210B),
    primaryContainer = Color(0xFF153B25),
    onPrimaryContainer = Color(0xFFBDF7CE),
    secondary = MineBlue,
    onSecondary = Color(0xFF00263A),
    secondaryContainer = Color(0xFF123244),
    onSecondaryContainer = Color(0xFFC3EBFF),
    tertiary = MineAmber,
    onTertiary = Color(0xFF2B1D00),
    tertiaryContainer = Color(0xFF3E2E05),
    onTertiaryContainer = Color(0xFFFFE5A9),
    background = MineBg,
    onBackground = MineText,
    surface = MineSurface,
    onSurface = MineText,
    surfaceVariant = MineSurfaceHigh,
    onSurfaceVariant = MineTextDim,
    outline = MineOutline,
    outlineVariant = Color(0xFF22332C),
    error = MineRed,
    onError = Color(0xFF2B0000),
    errorContainer = Color(0xFF4A1515),
    onErrorContainer = Color(0xFFFFD7D7)
)

private val MineBoxTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 34.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold
    ),
    headlineSmall = TextStyle(
        fontSize = 21.sp,
        lineHeight = 27.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleLarge = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontSize = 13.5.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelMedium = TextStyle(
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun MineBoxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MineBoxColors,
        typography = MineBoxTypography,
        content = content
    )
}
