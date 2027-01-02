package com.infodev.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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

var TextPrimary by mutableStateOf(Color(0xFFF1F5F9))
    private set
var TextSecondary by mutableStateOf(Color(0xFF94A3B8))
    private set

var CurrentUiStyle by mutableStateOf("bento")
    private set
var IsLightTheme by mutableStateOf(false)
    private set

fun accentColorForPreset(preset: String): Color = when (preset) {
    "crimson" -> Color(0xFFF43F5E)
    "violet" -> Color(0xFFA855F7)
    "emerald" -> Color(0xFF10B981)
    else -> Color(0xFF00E5FF)
}

fun resolveDarkMode(themeMode: String, systemDark: Boolean): Boolean = when (themeMode) {
    "light" -> false
    "system" -> systemDark
    else -> true
}

fun applyAppThemeConfig(
    cfg: AppConfig,
    isDark: Boolean = true,
    dynamicPrimary: Color? = null
) {
    IsLightTheme = !isDark
    CurrentUiStyle = cfg.uiStyle
    val resolvedAccent = dynamicPrimary ?: if (!isDark && cfg.accentPreset == "cyan") {
        Color(0xFF0891B2)
    } else {
        accentColorForPreset(cfg.accentPreset)
    }
    CyanAccent = resolvedAccent

    if (!isDark) {
        if (cfg.uiStyle == "cyber") {
            ObsidianBg = Color(0xFFEFF3F8)
            BentoCardBg = Color(0xFFFBFDFE)
            BentoCardAlt = Color(0xFFE5EDF6)
            BentoBorder = resolvedAccent.copy(alpha = 0.40f)
        } else {
            ObsidianBg = Color(0xFFF3F6FB)
            BentoCardBg = Color(0xFFFFFFFF)
            BentoCardAlt = Color(0xFFE9F0F8)
            BentoBorder = Color(0xFFD3DFEE)
        }
        TextPrimary = Color(0xFF0F172A)
        TextSecondary = Color(0xFF475569)
    } else {
        TextPrimary = Color(0xFFF1F5F9)
        TextSecondary = Color(0xFF94A3B8)
        when {
            cfg.uiStyle == "cyber" -> {
                ObsidianBg = if (cfg.amoledPureBlack) Color(0xFF000000) else Color(0xFF05070B)
                BentoCardBg = Color(0xFF0B0F17)
                BentoCardAlt = Color(0xFF121826)
                BentoBorder = resolvedAccent.copy(alpha = 0.28f)
            }
            cfg.amoledPureBlack -> {
                ObsidianBg = Color(0xFF000000)
                BentoCardBg = Color(0xFF0A0D14)
                BentoCardAlt = Color(0xFF121722)
                BentoBorder = Color(0xFF1F2937)
            }
            else -> {
                ObsidianBg = Color(0xFF0B0F17)
                BentoCardBg = Color(0xFF131926)
                BentoCardAlt = Color(0xFF1A2233)
                BentoBorder = Color(0xFF263147)
            }
        }
    }
}

@Composable
fun ThongTinThietBiTheme(
    appConfig: AppConfig = AppConfig(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val isDark = resolveDarkMode(appConfig.themeMode, systemDark)
    val dynamicScheme = if (appConfig.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else null

    applyAppThemeConfig(
        cfg = appConfig,
        isDark = isDark,
        dynamicPrimary = dynamicScheme?.primary
    )

    val colors = if (isDark) {
        darkColorScheme(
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
    } else {
        lightColorScheme(
            primary = CyanAccent,
            onPrimary = Color.White,
            secondary = EmeraldAccent,
            onSecondary = Color.White,
            background = ObsidianBg,
            onBackground = TextPrimary,
            surface = BentoCardBg,
            onSurface = TextPrimary,
            surfaceVariant = BentoCardAlt,
            onSurfaceVariant = TextSecondary
        )
    }
    MaterialTheme(
        colorScheme = colors,
        content = content
    )
}
