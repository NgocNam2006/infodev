package com.infodev.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ObsidianBg = Color(0xFF0B0F17)
val BentoCardBg = Color(0xFF131926)
val BentoCardAlt = Color(0xFF1A2233)
val BentoBorder = Color(0xFF263147)

val CyanAccent = Color(0xFF00E5FF)
val EmeraldAccent = Color(0xFF10B981)
val AmberAccent = Color(0xFFF59E0B)
val RoseAccent = Color(0xFFF43F5E)
val VioletAccent = Color(0xFF8B5CF6)

val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF94A3B8)

private val DarkTelemetryColors = darkColorScheme(
    primary = CyanAccent,
    onPrimary = ObsidianBg,
    secondary = EmeraldAccent,
    onSecondary = ObsidianBg,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = BentoCardBg,
    onSurface = TextPrimary,
    surfaceVariant = BentoCardAlt,
    onSurfaceVariant = TextSecondary
)

@Composable
fun ThongTinThietBiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkTelemetryColors,
        content = content
    )
}
