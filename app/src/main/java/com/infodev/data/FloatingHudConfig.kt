package com.infodev.data

import android.content.Context
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class HudValueTone { NORMAL, EMERALD, CYAN, AMBER, ROSE }

data class HudPillItem(
    val group: Int,
    val label: String,
    val value: String,
    val tone: HudValueTone = HudValueTone.NORMAL
)

data class FloatingHudConfig(
    val showFps: Boolean = true,
    val showFrameTime: Boolean = false,
    val showCpu: Boolean = true,
    val showCpuTemp: Boolean = true,
    val showGpu: Boolean = true,
    val showGpuTemp: Boolean = true,
    val showRam: Boolean = true,
    val showBatPercent: Boolean = true,
    val showBatTemp: Boolean = true,
    val showCurrent: Boolean = false,
    val showPowerW: Boolean = true,
    val showNetSpeed: Boolean = false,
    val showMatchTimer: Boolean = false,
    val showThrottleBadge: Boolean = true,
    val showSparkline: Boolean = true,
    val layoutMode: String = "single_row",
    val textSizeSp: Float = 9.5f,
    val bgAlpha: Float = 0.86f,
    val locked: Boolean = false,
    val crosshairEnabled: Boolean = false,
    val crosshairStyle: String = "cross", // "dot", "cross", "circle_dot"
    val crosshairColorHex: String = "#00E5FF",
    val crosshairSizeDp: Int = 18
)

object HudPillFormatter {
    fun buildSingleRowItems(
        cfg: FloatingHudConfig,
        cpuPct: Int,
        cpuTempC: Double,
        gpuPct: Int?,
        gpuTempC: Double?,
        ramPct: Int,
        batPct: Int,
        batTempC: Double,
        isCharging: Boolean,
        powerW: Double,
        currentMa: Int,
        frameTimeMs: Double?,
        netKbps: Double,
        matchElapsedSec: Int,
        throttling: Boolean
    ): List<HudPillItem> {
        val out = mutableListOf<HudPillItem>()

        // Group 1: Compute (CPU, GPU, RAM)
        if (cfg.showCpu || cfg.showCpuTemp) {
            val parts = mutableListOf<String>()
            if (cfg.showCpu) parts.add("${cpuPct}%")
            if (cfg.showCpuTemp) parts.add("${cpuTempC.roundToInt()}°")
            val tone = when {
                cfg.showCpuTemp && cpuTempC >= 78.0 -> HudValueTone.ROSE
                cfg.showCpuTemp && cpuTempC >= 62.0 -> HudValueTone.AMBER
                else -> HudValueTone.NORMAL
            }
            out.add(HudPillItem(group = 1, label = "CPU", value = parts.joinToString(" "), tone = tone))
        }

        if (cfg.showGpu || cfg.showGpuTemp) {
            val parts = mutableListOf<String>()
            if (cfg.showGpu && gpuPct != null) parts.add("${gpuPct}%")
            val gTemp = gpuTempC ?: if (gpuPct == null && cfg.showGpuTemp) cpuTempC else null
            if (cfg.showGpuTemp && gTemp != null) parts.add("${gTemp.roundToInt()}°")
            if (parts.isNotEmpty()) {
                val tone = when {
                    cfg.showGpuTemp && gTemp != null && gTemp >= 78.0 -> HudValueTone.ROSE
                    cfg.showGpuTemp && gTemp != null && gTemp >= 62.0 -> HudValueTone.AMBER
                    else -> HudValueTone.NORMAL
                }
                out.add(HudPillItem(group = 1, label = "GPU", value = parts.joinToString(" "), tone = tone))
            }
        }

        if (cfg.showRam) {
            val tone = if (ramPct >= 88) HudValueTone.AMBER else HudValueTone.NORMAL
            out.add(HudPillItem(group = 1, label = "RAM", value = "${ramPct}%", tone = tone))
        }

        // Group 2: Power & Battery (PIN, SẠC/XẢ, mA)
        if (cfg.showBatPercent || cfg.showBatTemp) {
            val parts = mutableListOf<String>()
            if (cfg.showBatPercent) parts.add("${batPct}%")
            if (cfg.showBatTemp) parts.add("${batTempC.roundToInt()}°")
            val tone = when {
                (cfg.showBatTemp && batTempC >= 43.0) || (cfg.showBatPercent && batPct in 1..14 && !isCharging) -> HudValueTone.ROSE
                cfg.showBatTemp && batTempC >= 39.0 -> HudValueTone.AMBER
                else -> HudValueTone.NORMAL
            }
            out.add(HudPillItem(group = 2, label = "PIN", value = parts.joinToString(" "), tone = tone))
        }

        if (cfg.showPowerW) {
            val absW = abs(powerW)
            val label = if (isCharging) "SẠC" else "XẢ"
            val sign = if (isCharging) "+" else "-"
            val tone = when {
                isCharging -> HudValueTone.EMERALD
                absW >= 8.0 -> HudValueTone.AMBER
                else -> HudValueTone.NORMAL
            }
            out.add(
                HudPillItem(
                    group = 2,
                    label = label,
                    value = "$sign${String.format(Locale.US, "%.1f", absW)}W",
                    tone = tone
                )
            )
        }

        if (cfg.showCurrent) {
            val tone = if (isCharging) HudValueTone.EMERALD else HudValueTone.NORMAL
            out.add(HudPillItem(group = 2, label = "", value = "${currentMa}mA", tone = tone))
        }

        // Group 3: Extras (optional)
        if (cfg.showFrameTime && frameTimeMs != null && frameTimeMs > 0.0) {
            out.add(
                HudPillItem(
                    group = 3,
                    label = "FT",
                    value = "${String.format(Locale.US, "%.1f", frameTimeMs)}ms",
                    tone = HudValueTone.CYAN
                )
            )
        }
        if (cfg.showNetSpeed) {
            val netVal = if (netKbps >= 1024.0) {
                "${String.format(Locale.US, "%.1f", netKbps / 1024.0)}MB/s"
            } else {
                "${netKbps.roundToInt()}KB/s"
            }
            out.add(HudPillItem(group = 3, label = "NET", value = netVal, tone = HudValueTone.CYAN))
        }
        if (cfg.showMatchTimer) {
            val mm = (matchElapsedSec.coerceAtLeast(0)) / 60
            val ss = (matchElapsedSec.coerceAtLeast(0)) % 60
            out.add(HudPillItem(group = 3, label = "", value = String.format(Locale.US, "%02d:%02d", mm, ss)))
        }
        if (cfg.showThrottleBadge && throttling) {
            out.add(HudPillItem(group = 3, label = "", value = "THROTTLE", tone = HudValueTone.ROSE))
        }

        return out
    }
}

object FloatingHudPrefs {
    private const val PREF_NAME = "infodev_hud_v2"

    fun load(context: Context): FloatingHudConfig {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val rawSize = if (sp.contains("textSizeSp_v3")) {
            sp.getFloat("textSizeSp_v3", 9.5f)
        } else {
            9.5f
        }
        return FloatingHudConfig(
            showFps = sp.getBoolean("showFps", true),
            showFrameTime = sp.getBoolean("showFrameTime", false),
            showCpu = sp.getBoolean("showCpu", true),
            showCpuTemp = sp.getBoolean("showCpuTemp", true),
            showGpu = sp.getBoolean("showGpu", true),
            showGpuTemp = sp.getBoolean("showGpuTemp", true),
            showRam = sp.getBoolean("showRam", true),
            showBatPercent = sp.getBoolean("showBatPercent", true),
            showBatTemp = sp.getBoolean("showBatTemp", true),
            showCurrent = sp.getBoolean("showCurrent", false),
            showPowerW = sp.getBoolean("showPowerW", true),
            showNetSpeed = sp.getBoolean("showNetSpeed", false),
            showMatchTimer = sp.getBoolean("showMatchTimer", false),
            showThrottleBadge = sp.getBoolean("showThrottleBadge", true),
            showSparkline = sp.getBoolean("showSparkline", true),
            layoutMode = "single_row",
            textSizeSp = rawSize.coerceIn(7.5f, 13.0f),
            bgAlpha = sp.getFloat("bgAlpha", 0.86f).coerceIn(0.30f, 0.98f),
            locked = sp.getBoolean("locked", false),
            crosshairEnabled = sp.getBoolean("crosshairEnabled", false),
            crosshairStyle = sp.getString("crosshairStyle", "cross") ?: "cross",
            crosshairColorHex = sp.getString("crosshairColorHex", "#00E5FF") ?: "#00E5FF",
            crosshairSizeDp = sp.getInt("crosshairSizeDp", 18).coerceIn(8, 36)
        )
    }

    fun save(context: Context, cfg: FloatingHudConfig) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("showFps", cfg.showFps)
            .putBoolean("showFrameTime", cfg.showFrameTime)
            .putBoolean("showCpu", cfg.showCpu)
            .putBoolean("showCpuTemp", cfg.showCpuTemp)
            .putBoolean("showGpu", cfg.showGpu)
            .putBoolean("showGpuTemp", cfg.showGpuTemp)
            .putBoolean("showRam", cfg.showRam)
            .putBoolean("showBatPercent", cfg.showBatPercent)
            .putBoolean("showBatTemp", cfg.showBatTemp)
            .putBoolean("showCurrent", cfg.showCurrent)
            .putBoolean("showPowerW", cfg.showPowerW)
            .putBoolean("showNetSpeed", cfg.showNetSpeed)
            .putBoolean("showMatchTimer", cfg.showMatchTimer)
            .putBoolean("showThrottleBadge", cfg.showThrottleBadge)
            .putBoolean("showSparkline", cfg.showSparkline)
            .putString("layoutMode", "single_row")
            .putFloat("textSizeSp_v3", cfg.textSizeSp.coerceIn(7.5f, 13.0f))
            .putFloat("bgAlpha", cfg.bgAlpha.coerceIn(0.30f, 0.98f))
            .putBoolean("locked", cfg.locked)
            .putBoolean("crosshairEnabled", cfg.crosshairEnabled)
            .putString("crosshairStyle", cfg.crosshairStyle)
            .putString("crosshairColorHex", cfg.crosshairColorHex)
            .putInt("crosshairSizeDp", cfg.crosshairSizeDp.coerceIn(8, 36))
            .apply()
    }
}
