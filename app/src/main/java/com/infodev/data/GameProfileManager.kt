package com.infodev.data

import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Build
import android.os.storage.StorageManager
import org.json.JSONObject
import java.io.File

data class PerGameProfile(
    val packageName: String,
    val refreshRateHz: Int = 0, // 0 = auto, 60, 90, 120
    val gameMode: String = "performance", // performance, standard, battery
    val downscaleRatio: Float = 1.0f, // 1.0, 0.85, 0.70
    val disableAnimations: Boolean = true,
    val enableDnd: Boolean = false,
    val lockBrightness: Boolean = false,
    val enableCrosshair: Boolean = false,
    val restrictSocialApps: Boolean = false,
    val autoHud: Boolean = true,
    val autoRecord: Boolean = true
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
                    enableDnd = o.optBoolean("enableDnd", false),
                    lockBrightness = o.optBoolean("lockBrightness", false),
                    enableCrosshair = o.optBoolean("enableCrosshair", false),
                    restrictSocialApps = o.optBoolean("restrictSocialApps", false),
                    autoHud = o.optBoolean("autoHud", true),
                    autoRecord = o.optBoolean("autoRecord", true)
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
                put("enableDnd", p.enableDnd)
                put("lockBrightness", p.lockBrightness)
                put("enableCrosshair", p.enableCrosshair)
                put("restrictSocialApps", p.restrictSocialApps)
                put("autoHud", p.autoHud)
                put("autoRecord", p.autoRecord)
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
        val restoreSp = context.getSharedPreferences(PREF_RESTORE, Context.MODE_PRIVATE).edit()
        restoreSp.putBoolean("active", true)
        restoreSp.putString("pkg", profile.packageName)

        if (ShizukuHelper.hasPermission() || ShizukuHelper.hasVerifiedRootAccess()) {
            ShizukuHelper.setGameMode(profile.packageName, profile.gameMode)
            if (profile.downscaleRatio < 0.99f || profile.refreshRateHz > 0) {
                ShizukuHelper.applyGameGraphicsConfig(profile.packageName, profile.downscaleRatio, profile.refreshRateHz)
            }
            if (profile.refreshRateHz > 0) {
                ShizukuHelper.setPeakRefreshRate(profile.refreshRateHz)
                restoreSp.putBoolean("changedHz", true)
            }
            if (profile.disableAnimations) {
                ShizukuHelper.setAnimationScale("0")
                restoreSp.putBoolean("changedAnim", true)
            }
            if (profile.enableDnd) {
                ShizukuHelper.setDndEnabled(true)
                restoreSp.putBoolean("changedDnd", true)
            }
            if (profile.lockBrightness) {
                ShizukuHelper.setBrightnessManualMode(true)
                restoreSp.putBoolean("changedBright", true)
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
        val sp = context.getSharedPreferences(PREF_RESTORE, Context.MODE_PRIVATE)
        if (!sp.getBoolean("active", false)) return
        val pkg = sp.getString("pkg", "").orEmpty()

        if (ShizukuHelper.hasPermission() || ShizukuHelper.hasVerifiedRootAccess()) {
            if (sp.getBoolean("changedHz", false)) ShizukuHelper.setPeakRefreshRate(0)
            if (sp.getBoolean("changedAnim", false)) ShizukuHelper.setAnimationScale("1")
            if (sp.getBoolean("changedDnd", false)) ShizukuHelper.setDndEnabled(false)
            if (sp.getBoolean("changedBright", false)) ShizukuHelper.setBrightnessManualMode(false)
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
