package com.anonymouschat.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Official App Color Palette
object AppColors {
    val Background = Color(0xFF0A0A0F)
    val Surface = Color(0xFF13131F)

    val PurplePrimary = Color(0xFF7C3AED)
    val PurpleLight = Color(0xFFA855F7)
    val PurpleDark = Color(0xFF4C1D95)
    val TextMuted = Color(0xA6987CC7)

    val ElectricBlue = Color(0xFF0D17CE)
    val SubtitleMuted = Color(0xFF6B5A8E) }

private val DarkColorScheme = darkColorScheme(
    primary = AppColors.PurplePrimary,
    secondary = AppColors.PurpleLight,
    tertiary = AppColors.ElectricBlue,
    background = AppColors.Background,
    surface = AppColors.Surface,
    onPrimary = Color.White,
    onBackground = Color.White,
    onSurface = Color.White
)

@Composable
fun WorldChatTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        content = content
    )
}