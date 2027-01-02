package com.infodev.data

import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Build
import android.os.storage.StorageManager
import com.infodev.service.EdgeTouchGuardHelper
import com.infodev.service.VisualStyleOverlayHelper
import org.json.JSONObject
import java.io.File

data class GpuPresetConfig(
    val downscaleRatio: Float,
    val refreshRateHz: Int,
    val gameMode: String,
    val driverMode: String
)

data class PerGameProfile(
    val packageName: String,
    val refreshRateHz: Int = 0, // 0 = auto, 60, 90, 120
    val gameMode: String = "performance", // performance, standard, battery
    val downscaleRatio: Float = 1.0f, // 1.0, 0.85, 0.70, 0.60
    val disableAnimations: Boolean = true,
    val disableWindowBlurs: Boolean = false,
    val fixedPerformanceMode: Boolean = false,
    val wifiLowLatency: Boolean = false,
    val pauseAutoSync: Boolean = false,
    val lockRotation: Boolean = false,
    val touchBoost: Boolean = false,
    val driverMode: String = "default", // default, prerelease, angle
    val enableDnd: Boolean = false,
    val lockBrightness: Boolean = false,
    val enableCrosshair: Boolean = false,
    val restrictSocialApps: Boolean = false,
    val keepScreenOn: Boolean = false,
    val autoHud: Boolean = true,
    val autoRecord: Boolean = false,
    val defaultOverlayMode: Int = 0, // 0: Cân bằng, 1: Boost [Shizuku], 2: Ultra [Root]
    val bgMode: String = "web", // "web", "custom", "default"
    val customBgPath: String = "",
    val customBgUrl: String = "",
    val bgDimAlpha: Float = 0.45f,
    val bgVerticalBias: Float = 0f,
    // v1.3.4 Performance Studio fields
    val visualStyle: String = "none", // "none", "saturated", "bright", "bright_saturated"
    val gpuPreset: String = "default", // "default", "battery", "balanced", "high_quality", "custom"
    val touchTrackingEnabled: Boolean = false,
    val touchTrackingLevel: Int = 1, // 0: Thấp, 1: Trung bình, 2: Cao
    val touchAntiJitterEnabled: Boolean = false,
    val touchAntiJitterLevel: Int = 1, // 0: Thấp, 1: Trung bình, 2: Cao
    val edgeRejectEnabled: Boolean = false,
    val edgeRejectLevel: Int = 1, // 0: Nhỏ (12dp), 1: Vừa (22dp), 2: Lớn (34dp)
    val rootTouchBoostEnabled: Boolean = false // Root kernel touch sample-rate / game mode
)

data class AppStorageBreakdown(
    val apkMb: Double = 0.0,
    val dataMb: Double = 0.0,
    val cacheMb: Double = 0.0,
    val totalMb: Double = 0.0
)

object GameProfileManager {
    private const val PREF_PROFILES = "infodev_per_game_profiles"
    private const val PREF_RESTORE = "infodev_game_restore_state"

    // Pure testable resolver
    fun resolveGpuPreset(
        preset: String,
        customDownscale: Float = 1.0f,
        customHz: Int = 0,
        customDriver: String = "default"
    ): GpuPresetConfig = when (preset) {
        "battery" -> GpuPresetConfig(0.70f, 60, "battery", "default")
        "balanced" -> GpuPresetConfig(0.85f, 90, "standard", "default")
        "high_quality" -> GpuPresetConfig(1.0f, 120, "performance", "default")
        "custom" -> GpuPresetConfig(
            downscaleRatio = customDownscale.coerceIn(0.60f, 1.0f),
            refreshRateHz = customHz,
            gameMode = "performance",
            driverMode = customDriver.ifBlank { "default" }
        )
        else -> GpuPresetConfig(1.0f, 0, "standard", "default")
    }

    fun loadAllProfiles(context: Context): Map<String, PerGameProfile> {
        val sp = context.getSharedPreferences(PREF_PROFILES, Context.MODE_PRIVATE)
        val raw = sp.getString("profiles_json", "{}") ?: "{}"
        val out = mutableMapOf<String, PerGameProfile>()
        runCatching {
            val root = JSONObject(raw)
            val keys = root.keys()
            while (keys.hasNext()) {
                val pkg = keys.next()
                val o = root.getJSONObject(pkg)
                out[pkg] = PerGameProfile(
                    packageName = pkg,
                    refreshRateHz = o.optInt("refreshRateHz", 0),
                    gameMode = o.optString("gameMode", "performance"),
                    downscaleRatio = o.optDouble("downscaleRatio", 1.0).toFloat(),
                    disableAnimations = o.optBoolean("disableAnimations", true),
                    disableWindowBlurs = o.optBoolean("disableWindowBlurs", false),
                    fixedPerformanceMode = o.optBoolean("fixedPerformanceMode", false),
                    wifiLowLatency = o.optBoolean("wifiLowLatency", false),
                    pauseAutoSync = o.optBoolean("pauseAutoSync", false),
                    lockRotation = o.optBoolean("lockRotation", false),
                    touchBoost = o.optBoolean("touchBoost", false),
                    driverMode = o.optString("driverMode", "default"),
                    enableDnd = o.optBoolean("enableDnd", false),
                    lockBrightness = o.optBoolean("lockBrightness", false),
                    enableCrosshair = o.optBoolean("enableCrosshair", false),
                    restrictSocialApps = o.optBoolean("restrictSocialApps", false),
                    keepScreenOn = o.optBoolean("keepScreenOn", false),
                    autoHud = o.optBoolean("autoHud", true),
                    autoRecord = o.optBoolean("autoRecord", false),
                    defaultOverlayMode = o.optInt("defaultOverlayMode", 0).coerceIn(0, 2),
                    bgMode = o.optString("bgMode", "web"),
                    customBgPath = o.optString("customBgPath", ""),
                    customBgUrl = o.optString("customBgUrl", ""),
                    bgDimAlpha = o.optDouble("bgDimAlpha", 0.45).toFloat().coerceIn(0.10f, 0.85f),
                    bgVerticalBias = o.optDouble("bgVerticalBias", 0.0).toFloat().coerceIn(-1f, 1f),
                    visualStyle = o.optString("visualStyle", "none"),
                    gpuPreset = o.optString("gpuPreset", "default"),
                    touchTrackingEnabled = o.optBoolean("touchTrackingEnabled", false),
                    touchTrackingLevel = o.optInt("touchTrackingLevel", 1).coerceIn(0, 2),
                    touchAntiJitterEnabled = o.optBoolean("touchAntiJitterEnabled", false),
                    touchAntiJitterLevel = o.optInt("touchAntiJitterLevel", 1).coerceIn(0, 2),
                    edgeRejectEnabled = o.optBoolean("edgeRejectEnabled", false),
                    edgeRejectLevel = o.optInt("edgeRejectLevel", 1).coerceIn(0, 2),
                    rootTouchBoostEnabled = o.optBoolean("rootTouchBoostEnabled", false)
                )
            }
        }
        return out
    }

    fun getProfile(context: Context, packageName: String): PerGameProfile {
        return loadAllProfiles(context)[packageName] ?: PerGameProfile(packageName = packageName)
    }

    fun saveProfile(context: Context, profile: PerGameProfile) {
        val all = loadAllProfiles(context).toMutableMap()
        all[profile.packageName] = profile
        val root = JSONObject()
        all.forEach { (pkg, p) ->
            root.put(pkg, JSONObject().apply {
                put("refreshRateHz", p.refreshRateHz)
                put("gameMode", p.gameMode)
                put("downscaleRatio", p.downscaleRatio.toDouble())
                put("disableAnimations", p.disableAnimations)
                put("disableWindowBlurs", p.disableWindowBlurs)
                put("fixedPerformanceMode", p.fixedPerformanceMode)
                put("wifiLowLatency", p.wifiLowLatency)
                put("pauseAutoSync", p.pauseAutoSync)
                put("lockRotation", p.lockRotation)
                put("touchBoost", p.touchBoost)
                put("driverMode", p.driverMode)
                put("enableDnd", p.enableDnd)
                put("lockBrightness", p.lockBrightness)
                put("enableCrosshair", p.enableCrosshair)
                put("restrictSocialApps", p.restrictSocialApps)
                put("keepScreenOn", p.keepScreenOn)
                put("autoHud", p.autoHud)
                put("autoRecord", p.autoRecord)
                put("defaultOverlayMode", p.defaultOverlayMode)
                put("bgMode", p.bgMode)
                put("customBgPath", p.customBgPath)
                put("customBgUrl", p.customBgUrl)
                put("bgDimAlpha", p.bgDimAlpha.coerceIn(0.10f, 0.85f).toDouble())
                put("bgVerticalBias", p.bgVerticalBias.coerceIn(-1f, 1f).toDouble())
                put("visualStyle", p.visualStyle)
                put("gpuPreset", p.gpuPreset)
                put("touchTrackingEnabled", p.touchTrackingEnabled)
                put("touchTrackingLevel", p.touchTrackingLevel.coerceIn(0, 2))
                put("touchAntiJitterEnabled", p.touchAntiJitterEnabled)
                put("touchAntiJitterLevel", p.touchAntiJitterLevel.coerceIn(0, 2))
                put("edgeRejectEnabled", p.edgeRejectEnabled)
                put("edgeRejectLevel", p.edgeRejectLevel.coerceIn(0, 2))
                put("rootTouchBoostEnabled", p.rootTouchBoostEnabled)
            })
        }
        context.getSharedPreferences(PREF_PROFILES, Context.MODE_PRIVATE)
            .edit()
            .putString("profiles_json", root.toString())
            .apply()
    }

    private val heavySocialPackages = listOf(
        "com.facebook.katana",
        "com.ss.android.ugc.trill",
        "com.zhiliaoapp.musically",
        "com.shopee.vn",
        "com.lazada.android",
        "com.instagram.android"
    )

    fun applyProfile(context: Context, profile: PerGameProfile) {
        GameSpaceRestoreManager.ensureBaselineCaptured(context)
        val restoreSp = context.getSharedPreferences(PREF_RESTORE, Context.MODE_PRIVATE).edit()
        restoreSp.putBoolean("active", true)
        restoreSp.putString("pkg", profile.packageName)

        // Works even WITHOUT Shizuku if standard permissions (DND / WRITE_SETTINGS) are granted
        if (profile.enableDnd && ShizukuHelper.setDndStandardOrElevated(context, true) == 1) {
            restoreSp.putBoolean("changedDnd", true)
        }
        if (profile.lockBrightness && ShizukuHelper.setBrightnessManualStandardOrElevated(context, true) == 1) {
            restoreSp.putBoolean("changedBright", true)
        }
        if (profile.lockRotation && ShizukuHelper.setLockRotationStandardOrElevated(context, true) == 1) {
            restoreSp.putBoolean("changedRot", true)
        }
        if (profile.pauseAutoSync && ShizukuHelper.setAutoSyncEnabled(false, context)) {
            restoreSp.putBoolean("changedSync", true)
        }
        if (profile.wifiLowLatency && ShizukuHelper.setWifiLowLatency(true, context)) {
            restoreSp.putBoolean("changedWifi", true)
        }

        // Visual Style overlay works on EVERY Android device (with or without Root/Shizuku)
        if (profile.visualStyle != "none") {
            VisualStyleOverlayHelper.applyStyle(context, profile.visualStyle)
            restoreSp.putBoolean("changedVisualOverlay", true)
            if (profile.visualStyle == "bright" || profile.visualStyle == "bright_saturated") {
                val (bMode, bVal) = ShizukuHelper.readBrightnessModeAndValue(context)
                restoreSp.putInt("origBrightMode", bMode)
                restoreSp.putInt("origBrightVal", bVal)
                restoreSp.putBoolean("changedVisualBright", true)
            }
        } else {
            VisualStyleOverlayHelper.clear(context)
        }

        // Physical palm-rejection edge overlay works on EVERY device (with or without Shizuku/Root)
        if (profile.edgeRejectEnabled) {
            EdgeTouchGuardHelper.applyGuard(context, profile.edgeRejectLevel, previewVisible = false)
        } else {
            EdgeTouchGuardHelper.clear(context)
        }

        val hasElev = ShizukuHelper.hasPermission() || ShizukuHelper.hasVerifiedRootAccess()
        val hasRoot = ShizukuHelper.hasVerifiedRootAccess()

        if (hasElev) {
            val vtSnap = ShizukuHelper.readVisualAndTouchSnapshot()
            if (vtSnap.isNotEmpty()) {
                restoreSp.putString("vtSnapJson", JSONObject(vtSnap).toString())
            }

            // Apply Performance Mode preset (Balanced / Boost / Ultra) immediately
            if (profile.defaultOverlayMode >= 1) {
                val keys = if (profile.defaultOverlayMode == 2 && hasRoot) {
                    arrayOf("changedFixedPerf", "changedWifiLl", "changedBlurs", "changedAnim", "changedRefreshRate", "changedRootCpu", "changedRootGpu", "changedRootIo", "changedRootTcp")
                } else {
                    arrayOf("changedFixedPerf", "changedWifiLl", "changedBlurs", "changedAnim")
                }
                GameSpaceRestoreManager.markChanged(context, *keys, gamePkg = profile.packageName)
                ShizukuHelper.setFixedPerformanceMode(true)
                ShizukuHelper.setWifiLowLatency(true, context)
                ShizukuHelper.setDisableWindowBlurs(true)
                ShizukuHelper.setAnimationScale("0")
                if (profile.defaultOverlayMode == 2 && hasRoot) {
                    ShizukuHelper.setRootCpuGovernor("performance")
                    ShizukuHelper.setRootMaxFreqPercent(100)
                    ShizukuHelper.setRootGpuBoost(true)
                    ShizukuHelper.setRootIoScheduler("none")
                    ShizukuHelper.setRootTcpCongestion("bbr")
                }
            }

            // Apply real GPU Quality Preset (Default / Battery / Balanced / High Quality / Custom)
            val gpuCfg = resolveGpuPreset(
                preset = profile.gpuPreset,
                customDownscale = profile.downscaleRatio,
                customHz = profile.refreshRateHz,
                customDriver = profile.driverMode
            )
            val effGameMode = if (profile.defaultOverlayMode >= 1) "performance" else gpuCfg.gameMode
            val effHz = if (gpuCfg.refreshRateHz > 0) gpuCfg.refreshRateHz else profile.refreshRateHz
            ShizukuHelper.setGameMode(profile.packageName, effGameMode)
            if (gpuCfg.downscaleRatio < 0.99f || effHz > 0) {
                ShizukuHelper.applyGameGraphicsConfig(profile.packageName, gpuCfg.downscaleRatio, effHz)
            }
            if (effHz > 0) {
                ShizukuHelper.setPeakRefreshRate(effHz)
                restoreSp.putBoolean("changedHz", true)
            }
            if (gpuCfg.driverMode != "default") {
                ShizukuHelper.setGameDriverMode(profile.packageName, gpuCfg.driverMode)
                restoreSp.putBoolean("changedDriver", true)
            }

            // Real display color/saturation enhancement
            if (profile.visualStyle != "none") {
                if (ShizukuHelper.applyVisualStyleElevated(profile.visualStyle)) {
                    restoreSp.putBoolean("changedVisualSys", true)
                }
            }

            // Real touch feedback / edge Back gesture / mouse pointer tuning
            if (profile.touchTrackingEnabled || profile.touchAntiJitterEnabled || profile.edgeRejectEnabled) {
                if (ShizukuHelper.applyTouchTuningElevated(
                        profile.touchTrackingEnabled,
                        profile.touchTrackingLevel,
                        profile.touchAntiJitterEnabled,
                        profile.touchAntiJitterLevel,
                        profile.edgeRejectEnabled,
                        profile.edgeRejectLevel
                    )
                ) {
                    restoreSp.putBoolean("changedTouchTuning", true)
                }
            } else if (profile.touchBoost) {
                ShizukuHelper.setTouchAndEdgeProtection(true)
                restoreSp.putBoolean("changedTouch", true)
            }

            if (profile.rootTouchBoostEnabled && hasRoot) {
                if (ShizukuHelper.setRootKernelTouchBoost(true)) {
                    restoreSp.putBoolean("changedRootTouch", true)
                }
            }

            if (profile.disableAnimations) {
                ShizukuHelper.setAnimationScale("0")
                restoreSp.putBoolean("changedAnim", true)
            }
            if (profile.disableWindowBlurs) {
                ShizukuHelper.setDisableWindowBlurs(true)
                restoreSp.putBoolean("changedBlurs", true)
            }
            if (profile.fixedPerformanceMode) {
                ShizukuHelper.setFixedPerformanceMode(true)
                restoreSp.putBoolean("changedFixedPerf", true)
            }
            if (profile.restrictSocialApps) {
                ShizukuHelper.setBackgroundRestricted(heavySocialPackages, true)
                restoreSp.putBoolean("changedSocial", true)
            }
        }
        restoreSp.apply()

        if (profile.enableCrosshair) {
            val hudCfg = FloatingHudPrefs.load(context)
            if (!hudCfg.crosshairEnabled) {
                FloatingHudPrefs.save(context, hudCfg.copy(crosshairEnabled = true))
            }
        }
    }

    fun restoreAfterGame(context: Context) {
        VisualStyleOverlayHelper.clear(context)
        EdgeTouchGuardHelper.clear(context)
        val sp = context.getSharedPreferences(PREF_RESTORE, Context.MODE_PRIVATE)
        if (!sp.getBoolean("active", false)) return
        val pkg = sp.getString("pkg", "").orEmpty()

        if (sp.getBoolean("changedDnd", false)) ShizukuHelper.setDndStandardOrElevated(context, false)
        if (sp.getBoolean("changedBright", false)) ShizukuHelper.setBrightnessManualStandardOrElevated(context, false)
        if (sp.getBoolean("changedVisualBright", false)) {
            ShizukuHelper.restoreBrightnessExactStandardOrElevated(
                context,
                sp.getInt("origBrightMode", 1),
                sp.getInt("origBrightVal", 128)
            )
        }
        if (sp.getBoolean("changedRot", false)) ShizukuHelper.setLockRotationStandardOrElevated(context, false)
        if (sp.getBoolean("changedWifi", false)) ShizukuHelper.setWifiLowLatency(false, context)
        if (sp.getBoolean("changedSync", false)) ShizukuHelper.setAutoSyncEnabled(true, context)

        if (ShizukuHelper.hasPermission() || ShizukuHelper.hasVerifiedRootAccess()) {
            val vtSnapMap = runCatching {
                val obj = JSONObject(sp.getString("vtSnapJson", "{}") ?: "{}")
                val map = mutableMapOf<String, String>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    map[k] = obj.optString(k)
                }
                map
            }.getOrDefault(emptyMap())

            if (sp.getBoolean("changedVisualSys", false)) {
                ShizukuHelper.restoreVisualStyleElevated(vtSnapMap)
            }
            if (sp.getBoolean("changedTouchTuning", false)) {
                ShizukuHelper.restoreTouchTuningElevated(vtSnapMap)
            }
            if (sp.getBoolean("changedRootTouch", false)) {
                ShizukuHelper.setRootKernelTouchBoost(false)
            }
            if (sp.getBoolean("changedHz", false)) ShizukuHelper.setPeakRefreshRate(0)
            if (sp.getBoolean("changedAnim", false)) ShizukuHelper.setAnimationScale("1")
            if (sp.getBoolean("changedBlurs", false)) ShizukuHelper.setDisableWindowBlurs(false)
            if (sp.getBoolean("changedFixedPerf", false)) ShizukuHelper.setFixedPerformanceMode(false)
            if (sp.getBoolean("changedTouch", false)) ShizukuHelper.setTouchAndEdgeProtection(false)
            if (sp.getBoolean("changedDriver", false) && pkg.isNotEmpty()) ShizukuHelper.setGameDriverMode(pkg, "default")
            if (sp.getBoolean("changedSocial", false)) ShizukuHelper.setBackgroundRestricted(heavySocialPackages, false)
            if (pkg.isNotEmpty()) ShizukuHelper.resetGameGraphicsConfig(pkg)
        }
        sp.edit().clear().apply()
    }

    fun queryAppStorage(context: Context, packageName: String): AppStorageBreakdown {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ssm = context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
            if (ssm != null) {
                val res = runCatching {
                    val ai = context.packageManager.getApplicationInfo(packageName, 0)
                    val stats = ssm.queryStatsForPackage(StorageManager.UUID_DEFAULT, packageName, android.os.Process.myUserHandle())
                    val apkMb = stats.appBytes / (1024.0 * 1024.0)
                    val cacheMb = stats.cacheBytes / (1024.0 * 1024.0)
                    val dataMb = (stats.dataBytes - stats.cacheBytes).coerceAtLeast(0L) / (1024.0 * 1024.0)
                    val obbFile = File(ai.sourceDir).parentFile
                    val obbExtra = obbFile?.length()?.let { 0.0 } ?: 0.0
                    AppStorageBreakdown(
                        apkMb = apkMb + obbExtra,
                        dataMb = dataMb,
                        cacheMb = cacheMb,
                        totalMb = apkMb + dataMb + cacheMb
                    )
                }.getOrNull()
                if (res != null && res.totalMb > 0.0) return res
            }
        }
        return runCatching {
            val ai = context.packageManager.getApplicationInfo(packageName, 0)
            val apkMb = File(ai.sourceDir).length() / (1024.0 * 1024.0)
            AppStorageBreakdown(apkMb = apkMb, totalMb = apkMb)
        }.getOrDefault(AppStorageBreakdown())
    }
}
