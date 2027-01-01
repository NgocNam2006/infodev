package com.infodev.data

import android.content.Context

data class FloatingHudConfig(
    val showFps: Boolean = true,
    val showCpu: Boolean = true,
    val showCpuTemp: Boolean = true,
    val showGpu: Boolean = true,
    val showRam: Boolean = true,
    val showBatTemp: Boolean = true,
    val showCurrent: Boolean = true,
    val showPowerW: Boolean = false,
    val showNetSpeed: Boolean = false,
    val showSparkline: Boolean = true,
    val layoutMode: String = "two_line", // "horizontal", "two_line", "vertical"
    val textSizeSp: Float = 11.5f,
    val bgAlpha: Float = 0.85f,
    val locked: Boolean = false
)

object FloatingHudPrefs {
    private const val PREF_NAME = "infodev_hud_v2"

    fun load(context: Context): FloatingHudConfig {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return FloatingHudConfig(
            showFps = sp.getBoolean("showFps", true),
            showCpu = sp.getBoolean("showCpu", true),
            showCpuTemp = sp.getBoolean("showCpuTemp", true),
            showGpu = sp.getBoolean("showGpu", true),
            showRam = sp.getBoolean("showRam", true),
            showBatTemp = sp.getBoolean("showBatTemp", true),
            showCurrent = sp.getBoolean("showCurrent", true),
            showPowerW = sp.getBoolean("showPowerW", false),
            showNetSpeed = sp.getBoolean("showNetSpeed", false),
            showSparkline = sp.getBoolean("showSparkline", true),
            layoutMode = sp.getString("layoutMode", "two_line") ?: "two_line",
            textSizeSp = sp.getFloat("textSizeSp", 11.5f).coerceIn(9.5f, 16f),
            bgAlpha = sp.getFloat("bgAlpha", 0.85f).coerceIn(0.30f, 0.98f),
            locked = sp.getBoolean("locked", false)
        )
    }

    fun save(context: Context, cfg: FloatingHudConfig) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("showFps", cfg.showFps)
            .putBoolean("showCpu", cfg.showCpu)
            .putBoolean("showCpuTemp", cfg.showCpuTemp)
            .putBoolean("showGpu", cfg.showGpu)
            .putBoolean("showRam", cfg.showRam)
            .putBoolean("showBatTemp", cfg.showBatTemp)
            .putBoolean("showCurrent", cfg.showCurrent)
            .putBoolean("showPowerW", cfg.showPowerW)
            .putBoolean("showNetSpeed", cfg.showNetSpeed)
            .putBoolean("showSparkline", cfg.showSparkline)
            .putString("layoutMode", cfg.layoutMode)
            .putFloat("textSizeSp", cfg.textSizeSp)
            .putFloat("bgAlpha", cfg.bgAlpha)
            .putBoolean("locked", cfg.locked)
            .apply()
    }
}
