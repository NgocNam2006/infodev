package com.infodev.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.infodev.data.AppConfig

var ObsidianBg by mutableStateOf(Color(0xFF0B0F17))
    private set
var BentoCardBg by mutableStateOf(Color(0xFF131926))
    private set
var BentoCardAlt by mutableStateOf(Color(0xFF1A2233))
    private set
var BentoBorder by mutableStateOf(Color(0xFF263147))
    private set

var CyanAccent by mutableStateOf(Color(0xFF00E5FF))
    private set
val EmeraldAccent = Color(0xFF10B981)
val AmberAccent = Color(0xFFF59E0B)
val RoseAccent = Color(0xFFF43F5E)
val VioletAccent = Color(0xFF8B5CF6)

val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF94A3B8)

fun accentColorForPreset(preset: String): Color = when (preset) {
    "crimson" -> Color(0xFFF43F5E)
    "violet" -> Color(0xFFA855F7)
    "emerald" -> Color(0xFF10B981)
    else -> Color(0xFF00E5FF)
}

fun applyAppThemeConfig(cfg: AppConfig) {
    CyanAccent = accentColorForPreset(cfg.accentPreset)
    if (cfg.amoledPureBlack) {
        ObsidianBg = Color(0xFF000000)
        BentoCardBg = Color(0xFF0A0D14)
        BentoCardAlt = Color(0xFF121722)
        BentoBorder = Color(0xFF1F2937)
    } else {
        ObsidianBg = Color(0xFF0B0F17)
        BentoCardBg = Color(0xFF131926)
        BentoCardAlt = Color(0xFF1A2233)
        BentoBorder = Color(0xFF263147)
    }
}

@Composable
fun ThongTinThietBiTheme(
    appConfig: AppConfig = AppConfig(),
    content: @Composable () -> Unit
) {
    applyAppThemeConfig(appConfig)
    val colors = darkColorScheme(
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
    MaterialTheme(
        colorScheme = colors,
        content = content
    )
}
