package com.deviceinfo.thongtinthietbi.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val GreenPrimary = Color(0xFF2E7D32)
val GreenLight = Color(0xFF4CAF50)
val GreenSoft = Color(0xFFE8F5E9)
val SurfaceBg = Color(0xFFF3F5F3)
val CardBg = Color(0xFFFFFFFF)
val TextPrimary = Color(0xFF1A1C1A)
val TextSecondary = Color(0xFF5F6368)
val GrayMuted = Color(0xFFE0E2E0)

private val LightColors = lightColorScheme(
    primary = GreenPrimary,
    onPrimary = Color.White,
    primaryContainer = GreenSoft,
    onPrimaryContainer = GreenPrimary,
    background = SurfaceBg,
    onBackground = TextPrimary,
    surface = CardBg,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFFEDF1ED),
    onSurfaceVariant = TextSecondary
)

@Composable
fun ThongTinThietBiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        content = content
    )
}
