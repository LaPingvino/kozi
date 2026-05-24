package com.kozi.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Curated Harmonious Cyber-Organic Palette (Dark Theme First)
val DarkBackground = Color(0xFF0A0E17) // Ultra-deep dark blue
val DarkSurface = Color(0xFF131B2E)    // Premium deep navy card surface
val NeonCyan = Color(0xFF00E5FF)       // Primary action (Active connections)
val NeonCoffee = Color(0xFFFFB300)     // Warm coffee gold (Proximity Match)
val NeonGreen = Color(0xFF00E676)      // Match/Online status
val MutedSlate = Color(0xFF607D8B)     // Dormant status / subtext
val TextWhite = Color(0xFFF5F5F7)
val TextGray = Color(0xFF90A4AE)

private val DarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    secondary = NeonCoffee,
    tertiary = NeonGreen,
    background = DarkBackground,
    surface = DarkSurface,
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    onBackground = TextWhite,
    onSurface = TextWhite
)

val KoziTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        letterSpacing = 0.5.sp,
        color = TextWhite
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        color = TextWhite
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        letterSpacing = 0.25.sp,
        color = TextWhite
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        color = TextGray
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        color = MutedSlate
    )
)

@Composable
fun KoziTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // We enforce Dark Mode for Kozi's premium aesthetic
    val colorScheme = DarkColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = KoziTypography,
        content = content
    )
}
