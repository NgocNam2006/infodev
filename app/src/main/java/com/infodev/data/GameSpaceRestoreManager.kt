package com.infodev.data

import android.content.ContentResolver
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists the exact device baseline BEFORE Game Space (Boost / Ultra / Optimize toggles)
 * modifies any system or kernel parameter, and restores every modified parameter when:
 * - Switching back to Balanced mode
 * - Exiting the boosted game
 * - Closing Game Space (Overlay Service destroyed)
 */
object GameSpaceRestoreManager {

    private const val PREF_NAME = "infodev_gamespace_baseline"
    private const val KEY_JSON = "baseline_state"
    private val lock = Any()

    private fun loadJson(context: Context): JSONObject {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_JSON, null) ?: return JSONObject()
        return runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
    }

    private fun saveJson(context: Context, obj: JSONObject) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_JSON, obj.toString())
            .commit()
    }

    /**
     * Ensures baseline values are captured once per active Boost/tweak session.
     * Safe to call repeatedly — only populates fields that aren't already captured.
     */
    fun ensureBaselineCaptured(context: Context) {
        synchronized(lock) {
            val obj = loadJson(context)
            if (obj.optBoolean("captured", false)) return

            obj.put("captured", true)
            obj.put("origDnd", ShizukuHelper.isDndActive(context))
            val (bMode, bVal) = ShizukuHelper.readBrightnessModeAndValue(context)
            obj.put("origBrightMode", bMode)
            obj.put("origBrightVal", bVal)
            obj.put("origRotLocked", ShizukuHelper.isRotationLocked(context))
            obj.put("origAutoSync", runCatching { ContentResolver.getMasterSyncAutomatically() }.getOrDefault(true))

            if (ShizukuHelper.hasPermission() || ShizukuHelper.hasVerifiedRootAccess()) {
                val snap = ShizukuHelper.readElevatedSettingsSnapshot()
                val snapJson = JSONObject()
                snap.forEach { (k, v) -> snapJson.put(k, v) }
                obj.put("elevatedSnap", snapJson)
            }

            if (ShizukuHelper.hasVerifiedRootAccess()) {
                val rs = ShizukuHelper.readRootControlState()
                obj.put("rootCaptured", true)
                obj.put("origGov", rs.governor)
                obj.put("origMaxPct", rs.maxFreqPercent)
                obj.put("origGpuBoost", rs.gpuBoostActive)
                obj.put("origIo", rs.ioScheduler)
                obj.put("origTcp", rs.tcpCongestion)
                obj.put("origBypass", rs.bypassActive)
                obj.put("origMinFreq", rs.minFreqBoostActive)
                obj.put("origReadAhead", rs.readAheadKb)
                obj.put("origIoStats", rs.ioStatsDisabled)
                obj.put("origVmGaming", rs.vmGamingActive)
                obj.put("origTcpLl", rs.tcpLowLatencyActive)
            }

            saveJson(context, obj)
        }
    }

    fun markChanged(context: Context, vararg keys: String, gamePkg: String? = null) {
        ensureBaselineCaptured(context)
        synchronized(lock) {
            val obj = loadJson(context)
            keys.forEach { k -> obj.put(k, true) }
            if (!gamePkg.isNullOrBlank()) {
                val arr = obj.optJSONArray("dirtyPkgs") ?: JSONArray()
                var exists = false
                for (i in 0 until arr.length()) {
                    if (arr.optString(i) == gamePkg) {
                        exists = true
                        break
                    }
                }
                if (!exists) arr.put(gamePkg)
                obj.put("dirtyPkgs", arr)
            }
            saveJson(context, obj)
        }
    }

    fun hasPendingChanges(context: Context): Boolean {
        synchronized(lock) {
            val obj = loadJson(context)
            return obj.optBoolean("captured", false) && (
                obj.optBoolean("changedDnd") ||
                obj.optBoolean("changedBright") ||
                obj.optBoolean("changedRot") ||
                obj.optBoolean("changedRefreshRate") ||
                obj.optBoolean("changedBlurs") ||
                obj.optBoolean("changedFixedPerf") ||
                obj.optBoolean("changedWifiLl") ||
                obj.optBoolean("changedAutoSync") ||
                obj.optBoolean("changedTouch") ||
                obj.optBoolean("changedAnim") ||
                obj.optBoolean("changedDns") ||
                obj.optBoolean("changedDriver") ||
                obj.optBoolean("changedFreezer") ||
                obj.optBoolean("changedBleScan") ||
                obj.optBoolean("changedHaptics") ||
                obj.optBoolean("changedHwOverlays") ||
                obj.optBoolean("changedBgNetRestrict") ||
                obj.optBoolean("changedBgLimit") ||
                obj.optBoolean("changedPowerThrottle") ||
                obj.optBoolean("changedRootCpu") ||
                obj.optBoolean("changedRootGpu") ||
                obj.optBoolean("changedRootIo") ||
                obj.optBoolean("changedRootTcp") ||
                obj.optBoolean("changedRootBypass") ||
                obj.optBoolean("changedRootMinFreq") ||
                obj.optBoolean("changedRootReadAhead") ||
                obj.optBoolean("changedRootIoStats") ||
                obj.optBoolean("changedRootVm") ||
                obj.optBoolean("changedRootTcpLl") ||
                obj.optBoolean("changedRootHwOverlays") ||
                (obj.optJSONArray("dirtyPkgs")?.length() ?: 0) > 0
            )
        }
    }

    /**
     * Restores all settings touched by Boost / Ultra / Optimize back to their captured baseline.
     * Clears the baseline record afterwards so clean future sessions re-snapshot fresh values.
     */
    fun restoreAll(context: Context): Boolean {
        val obj: JSONObject
        synchronized(lock) {
            obj = loadJson(context)
            if (!obj.optBoolean("captured", false)) return false
            context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        }

        var restoredAny = false
        com.infodev.service.BoostModeTileService.boostActive = false

        // 1. Standard Android settings (work via WRITE_SETTINGS / DND Policy OR Shizuku)
        if (obj.optBoolean("changedDnd", false)) {
            ShizukuHelper.setDndStandardOrElevated(context, obj.optBoolean("origDnd", false))
            restoredAny = true
        }
        if (obj.optBoolean("changedBright", false)) {
            ShizukuHelper.restoreBrightnessExactStandardOrElevated(
                context,
                obj.optInt("origBrightMode", 1),
                obj.optInt("origBrightVal", 128)
            )
            restoredAny = true
        }
        if (obj.optBoolean("changedRot", false)) {
            ShizukuHelper.setLockRotationStandardOrElevated(context, obj.optBoolean("origRotLocked", false))
            restoredAny = true
        }
        if (obj.optBoolean("changedAutoSync", false)) {
            ShizukuHelper.setAutoSyncEnabled(obj.optBoolean("origAutoSync", true), context)
            restoredAny = true
        }
        if (obj.optBoolean("changedWifiLl", false)) {
            ShizukuHelper.setWifiLowLatency(false, context)
            restoredAny = true
        }

        // 2. Shizuku / ADB settings
        if (ShizukuHelper.hasPermission() || ShizukuHelper.hasVerifiedRootAccess()) {
            val snap = obj.optJSONObject("elevatedSnap") ?: JSONObject()

            if (obj.optBoolean("changedRefreshRate", false)) {
                ShizukuHelper.restoreSettingValue("system", "peak_refresh_rate", snap.optString("peak_refresh_rate", "null"))
                ShizukuHelper.restoreSettingValue("system", "min_refresh_rate", snap.optString("min_refresh_rate", "null"))
                ShizukuHelper.restoreSettingValue("system", "user_refresh_rate", snap.optString("user_refresh_rate", "null"))
                ShizukuHelper.restoreSettingValue("secure", "miui_refresh_rate", snap.optString("miui_refresh_rate", "null"))
                restoredAny = true
            }
            if (obj.optBoolean("changedBlurs", false)) {
                ShizukuHelper.restoreSettingValue("global", "disable_window_blurs", snap.optString("disable_window_blurs", "null"))
                restoredAny = true
            }
            if (obj.optBoolean("changedFixedPerf", false)) {
                ShizukuHelper.setFixedPerformanceMode(false)
                restoredAny = true
            }
            if (obj.optBoolean("changedWifiLl", false)) {
                ShizukuHelper.restoreSettingValue("global", "wifi_scan_always_enabled", snap.optString("wifi_scan_always_enabled", "1"))
                restoredAny = true
            }
            if (obj.optBoolean("changedTouch", false)) {
                ShizukuHelper.restoreSettingValue("system", "pointer_speed", snap.optString("pointer_speed", "0"))
                ShizukuHelper.restoreSettingValue("secure", "back_gesture_inset_scale_left", snap.optString("back_left", "null"))
                ShizukuHelper.restoreSettingValue("secure", "back_gesture_inset_scale_right", snap.optString("back_right", "null"))
                restoredAny = true
            }
            if (obj.optBoolean("changedAnim", false)) {
                ShizukuHelper.restoreSettingValue("global", "window_animation_scale", snap.optString("anim_win", "1.0"))
                ShizukuHelper.restoreSettingValue("global", "transition_animation_scale", snap.optString("anim_trans", "1.0"))
                ShizukuHelper.restoreSettingValue("global", "animator_duration_scale", snap.optString("anim_dur", "1.0"))
                restoredAny = true
            }
            if (obj.optBoolean("changedDns", false)) {
                ShizukuHelper.restoreSettingValue("global", "private_dns_mode", snap.optString("dns_mode", "opportunistic"))
                ShizukuHelper.restoreSettingValue("global", "private_dns_specifier", snap.optString("dns_spec", "null"))
                restoredAny = true
            }
            if (obj.optBoolean("changedDriver", false)) {
                ShizukuHelper.restoreSettingValue("global", "angle_gl_driver_selection_pkgs", snap.optString("angle_pkgs", "null"))
                ShizukuHelper.restoreSettingValue("global", "angle_gl_driver_selection_values", snap.optString("angle_vals", "null"))
                restoredAny = true
            }
            if (obj.optBoolean("changedFreezer", false)) {
                ShizukuHelper.restoreSettingValue("global", "cached_apps_freezer", snap.optString("cached_apps_freezer", "null"))
                restoredAny = true
            }
            if (obj.optBoolean("changedBleScan", false)) {
                ShizukuHelper.restoreSettingValue("global", "ble_scan_always_enabled", snap.optString("ble_scan_always_enabled", "1"))
                restoredAny = true
            }
            if (obj.optBoolean("changedHaptics", false)) {
                ShizukuHelper.restoreSettingValue("system", "haptic_feedback_enabled", snap.optString("haptic_feedback_enabled", "1"))
                ShizukuHelper.restoreSettingValue("system", "sound_effects_enabled", snap.optString("sound_effects_enabled", "1"))
                restoredAny = true
            }
            if (obj.optBoolean("changedBgNetRestrict", false)) {
                ShizukuHelper.setBackgroundNetRestricted(false)
                restoredAny = true
            }
            if (obj.optBoolean("changedHwOverlays", false) && ShizukuHelper.hasVerifiedRootAccess()) {
                ShizukuHelper.setRootDisableHwOverlays(false)
                restoredAny = true
            }
            if (obj.optBoolean("changedBgLimit", false)) {
                ShizukuHelper.restoreSettingValue("global", "activity_manager_constants", snap.optString("activity_manager_constants", "null"))
                restoredAny = true
            }
            if (obj.optBoolean("changedPowerThrottle", false)) {
                ShizukuHelper.restoreSettingValue("global", "adaptive_battery_management_enabled", snap.optString("adaptive_battery_management_enabled", "1"))
                ShizukuHelper.restoreSettingValue("global", "low_power", snap.optString("low_power", "0"))
                restoredAny = true
            }

            val dirtyPkgs = obj.optJSONArray("dirtyPkgs")
            if (dirtyPkgs != null) {
                for (i in 0 until dirtyPkgs.length()) {
                    val pkg = dirtyPkgs.optString(i)
                    if (pkg.isNotEmpty()) {
                        ShizukuHelper.setGameMode(pkg, "standard")
                        ShizukuHelper.resetGameGraphicsConfig(pkg)
                        restoredAny = true
                    }
                }
            }
        }

        // 3. Root (su uid=0) settings
        if (obj.optBoolean("rootCaptured", false) && ShizukuHelper.hasVerifiedRootAccess()) {
            if (obj.optBoolean("changedRootCpu", false)) {
                val origGov = obj.optString("origGov", "schedutil").takeIf { it.isNotBlank() && it != "N/A" } ?: "schedutil"
                val origPct = obj.optInt("origMaxPct", 100).coerceIn(50, 100)
                ShizukuHelper.setRootCpuGovernor(origGov)
                ShizukuHelper.setRootMaxFreqPercent(origPct)
                restoredAny = true
            }
            if (obj.optBoolean("changedRootGpu", false)) {
                ShizukuHelper.setRootGpuBoost(obj.optBoolean("origGpuBoost", false))
                restoredAny = true
            }
            if (obj.optBoolean("changedRootIo", false)) {
                val origIo = obj.optString("origIo", "kyber")
                if (origIo.isNotBlank() && origIo != "N/A") {
                    ShizukuHelper.setRootIoScheduler(origIo)
                    restoredAny = true
                }
            }
            if (obj.optBoolean("changedRootTcp", false)) {
                val origTcp = obj.optString("origTcp", "cubic")
                if (origTcp.isNotBlank() && origTcp != "N/A") {
                    ShizukuHelper.setRootTcpCongestion(origTcp)
                    restoredAny = true
                }
            }
            if (obj.optBoolean("changedRootBypass", false)) {
                ShizukuHelper.setRootBypassCharging(obj.optBoolean("origBypass", false))
                restoredAny = true
            }
            if (obj.optBoolean("changedRootMinFreq", false)) {
                ShizukuHelper.setRootMinFreqBoost(obj.optBoolean("origMinFreq", false))
                restoredAny = true
            }
            if (obj.optBoolean("changedRootReadAhead", false)) {
                ShizukuHelper.setRootIoReadAhead(obj.optInt("origReadAhead", 128))
                restoredAny = true
            }
            if (obj.optBoolean("changedRootIoStats", false)) {
                ShizukuHelper.setRootIoNoStats(obj.optBoolean("origIoStats", false))
                restoredAny = true
            }
            if (obj.optBoolean("changedRootVm", false)) {
                ShizukuHelper.setRootVmGamingTune(obj.optBoolean("origVmGaming", false))
                restoredAny = true
            }
            if (obj.optBoolean("changedRootTcpLl", false)) {
                ShizukuHelper.setRootTcpLowLatency(obj.optBoolean("origTcpLl", false))
                restoredAny = true
            }
            if (obj.optBoolean("changedRootHwOverlays", false)) {
                ShizukuHelper.setRootDisableHwOverlays(false)
                restoredAny = true
            }
        }

        return restoredAny
    }
}
