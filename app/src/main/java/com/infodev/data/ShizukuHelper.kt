package com.infodev.data

import android.app.NotificationManager
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import rikka.shizuku.Shizuku
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket

data class ElevatedDeviceIds(
    val fastbootSerial: String? = null,
    val imei1: String? = null,
    val imei2: String? = null,
    val serialNumber: String? = null,
    val activationDate: String? = null,
    val batteryChargeFullMah: Int? = null,
    val batteryDesignMah: Int? = null,
    val batteryCycleCount: Int? = null,
    val selinuxMode: String? = null,
    val rootModules: List<String> = emptyList()
)

object ShizukuHelper {

    const val SHIZUKU_REQ_CODE = 1001

    fun hasPermission(): Boolean {
        return try {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) {
            false
        }
    }

    fun hasRootBinary(): Boolean {
        return listOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/debug_ramdisk/su").any { File(it).exists() }
    }

    @Volatile
    private var cachedRootVerified: Boolean? = null

    fun hasVerifiedRootAccess(forceRecheck: Boolean = false): Boolean {
        if (!forceRecheck && cachedRootVerified != null) return cachedRootVerified!!
        if (!hasRootBinary()) {
            cachedRootVerified = false
            return false
        }
        val ok = runCatching {
            val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
            val out = proc.inputStream.bufferedReader().use { it.readText() }
            val exit = proc.waitFor()
            exit == 0 && out.contains("uid=0")
        }.getOrDefault(false)
        cachedRootVerified = ok
        return ok
    }

    fun runRootOnlyCommand(cmd: String): String? {
        if (!hasVerifiedRootAccess()) return null
        return runCatching {
            val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
            val out = proc.inputStream.bufferedReader().use { it.readText() }
            val exit = proc.waitFor()
            if (exit == 0) out else null
        }.getOrNull()
    }

    fun requestPermission(context: Context, onRootIds: ((ElevatedDeviceIds) -> Unit)? = null) {
        try {
            if (Shizuku.pingBinder()) {
                if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                    Shizuku.requestPermission(SHIZUKU_REQ_CODE)
                }
                return
            }
            if (hasRootBinary()) {
                Thread {
                    val ids = readElevatedIdsViaRoot()
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        if (ids.fastbootSerial != null || ids.imei1 != null) {
                            onRootIds?.invoke(ids)
                            Toast.makeText(context, "Đã đọc thông tin qua quyền Root", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Không thể lấy quyền Root hoặc Shizuku", Toast.LENGTH_SHORT).show()
                        }
                    }
                }.start()
                return
            }
            val launch = context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
            if (launch != null) {
                Toast.makeText(context, "Vui lòng bật Shizuku hoặc cấp quyền Root", Toast.LENGTH_SHORT).show()
                context.startActivity(launch)
            } else {
                Toast.makeText(context, "Thiết bị chưa bật Shizuku và chưa có Root", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Lỗi: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun readElevatedIds(): ElevatedDeviceIds? {
        if (hasPermission()) {
            val viaShizuku = readElevatedIdsViaShizuku()
            if (viaShizuku != null) return viaShizuku
        }
        if (hasRootBinary()) {
            return readElevatedIdsViaRoot()
        }
        return null
    }

    private const val SHELL_SCRIPT =
        "FB=\$(getprop ro.boot.serialno); " +
        "SN=\$(getprop ro.serialno); " +
        "PSN=\$(getprop ro.ril.oem.psn); " +
        "[ -z \"\$PSN\" ] && PSN=\$(getprop ro.ril.oem.sno); " +
        "[ -z \"\$PSN\" ] && PSN=\$(getprop persist.radio.sno); " +
        "ACT=\$(getprop persist.sys.activate_date); " +
        "[ -z \"\$ACT\" ] && ACT=\$(getprop persist.sys.miui.activate_date); " +
        "[ -z \"\$ACT\" ] && ACT=\$(getprop persist.sys.miui_activate_time); " +
        "[ -z \"\$ACT\" ] && ACT=\$(getprop ro.ril.oem.activate_date); " +
        "[ -z \"\$ACT\" ] && ACT=\$(getprop ro.ril.miui.activate_date); " +
        "[ -z \"\$ACT\" ] && ACT=\$(getprop ro.boot.activate_date); " +
        "[ -z \"\$ACT\" ] && ACT=\$(getprop ro.vendor.mi.activate_date); " +
        "[ -z \"\$ACT\" ] && ACT=\$(getprop persist.radio.activate_date); " +
        "[ -z \"\$ACT\" ] && ACT=\$(getprop | grep -iE 'activate_date|activate_time|first_activate|warranty_date' | head -n1 | sed -n 's/.*: \\[\\(.*\\)\\]/\\1/p'); " +
        "[ -z \"\$ACT\" ] && ACT=\$(settings list global 2>/dev/null | grep -iE 'activate_date|activate_time|miui_activate' | head -n1 | cut -d= -f2-); " +
        "[ -z \"\$ACT\" ] && ACT=\$(settings list system 2>/dev/null | grep -iE 'activate_date|activate_time|miui_activate' | head -n1 | cut -d= -f2-); " +
        "[ -z \"\$ACT\" ] && ACT=\$(settings list secure 2>/dev/null | grep -iE 'activate_date|activate_time|miui_activate' | head -n1 | cut -d= -f2-); " +
        "echo FB=\$FB; " +
        "echo SN=\$SN; " +
        "echo PSN=\$PSN; " +
        "echo ACT=\$ACT; " +
        "echo P1=\$(getprop ro.ril.miui.imei0); " +
        "echo P2=\$(getprop ro.ril.miui.imei1); " +
        "echo S1=\$(service call iphonesubinfo 3 i32 0 2>/dev/null | tr '\\n' ' '); " +
        "echo S2=\$(service call iphonesubinfo 3 i32 1 2>/dev/null | tr '\\n' ' '); " +
        "echo BFULL=\$(cat /sys/class/power_supply/battery/charge_full 2>/dev/null); " +
        "echo BDES=\$(cat /sys/class/power_supply/battery/charge_full_design 2>/dev/null); " +
        "echo BCYC=\$(cat /sys/class/power_supply/battery/cycle_count 2>/dev/null); " +
        "echo SELINUX=\$(getenforce 2>/dev/null); " +
        "echo MODS=\$(ls -1 /data/adb/modules 2>/dev/null | tr '\\n' ',')"

    private fun readElevatedIdsViaShizuku(): ElevatedDeviceIds? {
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply { isAccessible = true }

            val process = method.invoke(null, arrayOf("sh", "-c", SHELL_SCRIPT), null, null) as Process
            val out = process.inputStream.bufferedReader().use { it.readText() }
            process.waitFor()
            parseShellOutput(out)
        } catch (_: Exception) {
            null
        }
    }

    private fun readElevatedIdsViaRoot(): ElevatedDeviceIds {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", SHELL_SCRIPT))
            val out = process.inputStream.bufferedReader().use { it.readText() }
            val exit = process.waitFor()
            if (exit != 0) return ElevatedDeviceIds()
            parseShellOutput(out)
        } catch (_: Exception) {
            ElevatedDeviceIds()
        }
    }

    private fun parseShellOutput(out: String): ElevatedDeviceIds {
        val map = mutableMapOf<String, String>()
        out.lines().forEach { line ->
            val idx = line.indexOf('=')
            if (idx > 0) {
                map[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
            }
        }
        val fb = map["FB"]?.takeIf { it.isNotEmpty() && !it.equals("unknown", true) }
        val sn = map["SN"]?.takeIf { it.isNotEmpty() && !it.equals("unknown", true) }
        val psn = map["PSN"]?.takeIf { it.isNotEmpty() && !it.equals("unknown", true) && !it.endsWith("==") }
        val act = map["ACT"]?.takeIf { it.isNotEmpty() && !it.equals("null", true) && !it.equals("unknown", true) }

        val p1 = map["P1"]?.takeIf { it.length >= 14 }
        val p2 = map["P2"]?.takeIf { it.length >= 14 }
        val imei1 = p1 ?: parseServiceCallImei(map["S1"].orEmpty())
        val imei2 = p2 ?: parseServiceCallImei(map["S2"].orEmpty())

        val bFullRaw = map["BFULL"]?.toLongOrNull()
        val bFullMah = bFullRaw?.let { if (it > 100_000L) (it / 1000L).toInt() else it.toInt() }?.takeIf { it > 500 }
        val bDesRaw = map["BDES"]?.toLongOrNull()
        val bDesMah = bDesRaw?.let { if (it > 100_000L) (it / 1000L).toInt() else it.toInt() }?.takeIf { it > 500 }
        val bCyc = map["BCYC"]?.toIntOrNull()?.takeIf { it >= 0 }
        val selinux = map["SELINUX"]?.takeIf { it.isNotBlank() }
        val mods = map["MODS"]?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()

        return ElevatedDeviceIds(
            fastbootSerial = fb ?: sn,
            imei1 = imei1,
            imei2 = imei2,
            serialNumber = psn,
            activationDate = act,
            batteryChargeFullMah = bFullMah,
            batteryDesignMah = bDesMah,
            batteryCycleCount = bCyc,
            selinuxMode = selinux,
            rootModules = mods
        )
    }

    private fun parseServiceCallImei(raw: String): String? {
        if (!raw.contains("Parcel(")) return null
        val sb = StringBuilder()
        Regex("'([^']*)'").findAll(raw).forEach { match ->
            for (ch in match.groupValues[1]) {
                if (ch in '0'..'9') sb.append(ch)
            }
        }
        val digits = sb.toString()
        return if (digits.length >= 14) digits else null
    }

    data class OverlayMetrics(
        val latencyFps: Int? = null,
        val frameTimeMs: Double? = null,
        val jitterMs: Double? = null,
        val timestatsFps: Int? = null,
        val pageFlipCount: Long? = null,
        val kernelFps: Int? = null,
        val gpuLoadPercent: Int? = null,
        val cpuStatLine: String? = null,
        val foregroundPackage: String? = null,
        val hasElevatedAccess: Boolean = false
    )

    fun enableTimestats() {
        runElevatedCommand("dumpsys SurfaceFlinger --timestats -enable >/dev/null 2>&1")
    }

    fun readForegroundPackage(): String? {
        val out = runElevatedCommand(
            "dumpsys window displays 2>/dev/null | grep -E 'mCurrentFocus|mFocusedApp' | grep -oE '[a-zA-Z0-9_]+(\\.[a-zA-Z0-9_]+)+/' | grep -vE 'com\\.android\\.systemui/' | tail -n1 | tr -d '/'"
        ) ?: return null
        return out.trim().takeIf { it.isNotEmpty() }
    }

    @Volatile
    private var wifiLowLatLock: WifiManager.WifiLock? = null

    fun snapGameDownscale(ratio: Float): String {
        if (ratio >= 0.99f) return "disable"
        val clamped = ratio.coerceIn(0.30f, 0.90f)
        val snapped = (kotlin.math.round(clamped * 20f) / 20f).coerceIn(0.30f, 0.90f)
        return String.format(java.util.Locale.US, "%.2f", snapped).trimEnd('0').trimEnd('.')
    }

    private fun hasCommandError(output: String?): Boolean {
        if (output == null) return true
        return output.contains("Error", ignoreCase = true) ||
            output.contains("Exception", ignoreCase = true) ||
            output.contains("Unknown", ignoreCase = true) ||
            output.contains("Operation not permitted", ignoreCase = true) ||
            output.contains("not of game type", ignoreCase = true) ||
            output.contains("unsupported", ignoreCase = true) ||
            output.contains("Invalid", ignoreCase = true)
    }

    fun setGameMode(packageName: String, mode: String): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        val safePkg = packageName.replace(Regex("[^a-zA-Z0-9._]"), "")
        if (safePkg.isBlank()) return false
        val safeMode = when (mode.lowercase(java.util.Locale.US)) {
            "performance", "standard", "battery", "custom" -> mode.lowercase(java.util.Locale.US)
            else -> "standard"
        }
        val out = runElevatedCommand("cmd game mode $safeMode $safePkg 2>&1")
        if (!hasCommandError(out)) return true
        if (safeMode == "performance") {
            val fallbackOut = runElevatedCommand("cmd game mode custom $safePkg 2>&1")
            return !hasCommandError(fallbackOut)
        }
        return false
    }

    fun setPeakRefreshRate(hz: Int): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        val out = if (hz <= 0) {
            runElevatedCommand(
                "settings delete system peak_refresh_rate >/dev/null 2>&1; " +
                "settings delete system min_refresh_rate >/dev/null 2>&1; " +
                "settings delete system user_refresh_rate >/dev/null 2>&1; " +
                "settings delete secure miui_refresh_rate >/dev/null 2>&1; echo OK"
            )
        } else {
            val safeHz = hz.coerceIn(30, 240)
            runElevatedCommand(
                "settings put system peak_refresh_rate ${safeHz}.0 >/dev/null 2>&1; " +
                "settings put system min_refresh_rate ${safeHz}.0 >/dev/null 2>&1; " +
                "settings put system user_refresh_rate $safeHz >/dev/null 2>&1; " +
                "settings put secure miui_refresh_rate $safeHz >/dev/null 2>&1; echo OK"
            )
        }
        return out?.contains("OK") == true
    }

    fun setAnimationScale(scale: String): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        val safeScale = scale.replace(Regex("[^0-9.]"), "").ifBlank { "1.0" }
        val out = runElevatedCommand(
            "settings put global window_animation_scale $safeScale && " +
            "settings put global transition_animation_scale $safeScale && " +
            "settings put global animator_duration_scale $safeScale && echo OK"
        )
        return out?.contains("OK") == true
    }

    fun trimBackgroundApps(): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        val heavyPkgs = listOf(
            "com.facebook.katana",
            "com.ss.android.ugc.trill",
            "com.zhiliaoapp.musically",
            "com.shopee.vn",
            "com.lazada.android",
            "com.instagram.android"
        )
        val idleCmds = heavyPkgs.joinToString(" ") {
            "am make-uid-idle --user current $it >/dev/null 2>&1;"
        }
        val out = runElevatedCommand("am kill-all >/dev/null 2>&1; $idleCmds echo OK")
        return out?.contains("OK") == true
    }

    fun takeScreenshot(): String? {
        if (!hasPermission() && !hasVerifiedRootAccess()) return null
        val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date())
        val path = "/sdcard/Pictures/InfoDev_$stamp.png"
        val out = runElevatedCommand("mkdir -p /sdcard/Pictures && screencap -p '$path' && echo OK")
        return if (out?.contains("OK") == true) path else null
    }

    fun setDndEnabled(enabled: Boolean): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        val mode = if (enabled) "priority" else "off"
        val out = runElevatedCommand("cmd notification set_dnd $mode >/dev/null 2>&1 && echo OK")
        return out?.contains("OK") == true
    }

    /** Works WITHOUT Shizuku if user grants Notification Policy Access; uses Shizuku if available */
    fun setDndStandardOrElevated(context: Context, enabled: Boolean): Int {
        if (hasPermission() || hasVerifiedRootAccess()) {
            setDndEnabled(enabled)
            return 1
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (nm != null) {
                if (nm.isNotificationPolicyAccessGranted) {
                    runCatching {
                        nm.setInterruptionFilter(
                            if (enabled) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                            else NotificationManager.INTERRUPTION_FILTER_ALL
                        )
                    }
                    return 1
                }
                return -1
            }
        }
        return 0
    }

    fun setBrightnessManualMode(manual: Boolean): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        val mode = if (manual) "0" else "1"
        val out = runElevatedCommand("settings put system screen_brightness_mode $mode && echo OK")
        return out?.contains("OK") == true
    }

    /** Works WITHOUT Shizuku if WRITE_SETTINGS is granted; uses Shizuku if available */
    fun setBrightnessManualStandardOrElevated(context: Context, manual: Boolean): Int {
        if (hasPermission() || hasVerifiedRootAccess()) {
            setBrightnessManualMode(manual)
            return 1
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.System.canWrite(context)) {
            val mode = if (manual) Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL else Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
            runCatching { Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, mode) }
            return 1
        }
        return -1
    }

    fun setLockRotationStandardOrElevated(context: Context, lockCurrent: Boolean): Int {
        if (hasPermission() || hasVerifiedRootAccess()) {
            setLockRotation(lockCurrent)
            return 1
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.System.canWrite(context)) {
            runCatching {
                Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (lockCurrent) 0 else 1)
            }
            return 1
        }
        return -1
    }

    fun readScreenBrightnessPercent(context: Context): Int {
        val raw = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        }.getOrDefault(128)
        return ((raw.coerceIn(10, 255) * 100) / 255).coerceIn(5, 100)
    }

    fun setScreenBrightnessPercentStandardOrElevated(context: Context, percent: Int): Int {
        val value255 = ((percent.coerceIn(5, 100) * 255) / 100).coerceIn(10, 255)
        if (hasPermission() || hasVerifiedRootAccess()) {
            runElevatedCommand(
                "settings put system screen_brightness_mode 0; " +
                "settings put system screen_brightness $value255"
            )
            return 1
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.System.canWrite(context)) {
            runCatching {
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value255)
            }
            return 1
        }
        return -1
    }

    fun isDndActive(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val filter = nm?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
            return filter != NotificationManager.INTERRUPTION_FILTER_ALL
        }
        return false
    }

    fun isBrightnessManual(context: Context): Boolean {
        return runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 1) == 0
        }.getOrDefault(false)
    }

    fun isRotationLocked(context: Context): Boolean {
        return runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1) == 0
        }.getOrDefault(false)
    }

    fun setBackgroundRestricted(packages: List<String>, restrict: Boolean): Int {
        if (!hasPermission() && !hasVerifiedRootAccess()) return 0
        val appOpsMode = if (restrict) "ignore" else "allow"
        val bucket = if (restrict) "restricted" else "active"
        var count = 0
        packages.forEach { pkg ->
            val safePkg = pkg.replace(Regex("[^a-zA-Z0-9._]"), "")
            if (safePkg.isNotBlank()) {
                runElevatedCommand(
                    "cmd appops set $safePkg RUN_IN_BACKGROUND $appOpsMode >/dev/null 2>&1; " +
                    "am set-standby-bucket $safePkg $bucket >/dev/null 2>&1"
                )
                count++
            }
        }
        return count
    }

    fun applyGameGraphicsConfig(packageName: String, downscaleRatio: Float, fps: Int = 0): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        val safePkg = packageName.replace(Regex("[^a-zA-Z0-9._]"), "")
        if (safePkg.isBlank()) return false
        val dsArg = snapGameDownscale(downscaleRatio)
        val fpsArg = if (fps > 0) "--fps ${fps.coerceIn(30, 144)} " else ""
        val outSet = runElevatedCommand("cmd game set --downscale $dsArg $fpsArg$safePkg 2>&1")
        if (hasCommandError(outSet)) return false
        val outMode = runElevatedCommand("cmd game mode custom $safePkg 2>&1")
        return !hasCommandError(outMode)
    }

    fun resetGameGraphicsConfig(packageName: String): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        val safePkg = packageName.replace(Regex("[^a-zA-Z0-9._]"), "")
        if (safePkg.isBlank()) return false
        val out = runElevatedCommand("cmd game reset $safePkg 2>&1")
        return !hasCommandError(out)
    }

    fun compileGameProfile(packageName: String, mode: String = "speed-profile"): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        val safeMode = if (mode == "everything") "everything" else "speed-profile"
        val out = runElevatedCommand("cmd package compile -m $safeMode -f $packageName 2>&1")
        return out?.contains("Success", ignoreCase = true) == true
    }

    fun setDisableWindowBlurs(disable: Boolean): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        runElevatedCommand("settings put global disable_window_blurs ${if (disable) 1 else 0}")
        return true
    }

    fun setFixedPerformanceMode(enabled: Boolean): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        runElevatedCommand("cmd power set-fixed-performance-mode-enabled ${if (enabled) "true" else "false"} >/dev/null 2>&1")
        if (enabled) runElevatedCommand("cmd power set-mode 0 >/dev/null 2>&1")
        return true
    }

    fun setWifiLowLatency(enabled: Boolean, context: Context? = null): Boolean {
        var lockOk = false
        if (context != null) {
            lockOk = runCatching {
                val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                if (wm != null) {
                    if (enabled) {
                        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                        } else {
                            @Suppress("DEPRECATION")
                            WifiManager.WIFI_MODE_FULL_HIGH_PERF
                        }
                        val lock = wifiLowLatLock ?: wm.createWifiLock(mode, "InfoDev:GameWifiLL").apply {
                            setReferenceCounted(false)
                            wifiLowLatLock = this
                        }
                        if (!lock.isHeld) lock.acquire()
                        lock.isHeld
                    } else {
                        wifiLowLatLock?.let { if (it.isHeld) it.release() }
                        wifiLowLatLock = null
                        true
                    }
                } else false
            }.getOrDefault(false)
        }

        val shellOk = if (hasPermission() || hasVerifiedRootAccess()) {
            val cmd = if (enabled) {
                "cmd wifi set-scan-always-available disabled >/dev/null 2>&1; " +
                "settings put global wifi_scan_always_enabled 0 >/dev/null 2>&1; " +
                "cmd wifi set-connected-score 60 >/dev/null 2>&1; echo OK"
            } else {
                "cmd wifi set-scan-always-available enabled >/dev/null 2>&1; " +
                "settings put global wifi_scan_always_enabled 1 >/dev/null 2>&1; " +
                "cmd wifi reset-connected-score >/dev/null 2>&1; echo OK"
            }
            runElevatedCommand(cmd)?.contains("OK") == true
        } else {
            false
        }
        return lockOk || shellOk
    }

    fun setAutoSyncEnabled(enabled: Boolean, context: Context? = null): Boolean {
        return runCatching {
            ContentResolver.setMasterSyncAutomatically(enabled)
            ContentResolver.getMasterSyncAutomatically() == enabled
        }.getOrDefault(false)
    }

    fun setBackgroundNetRestricted(enable: Boolean, whitelistPkg: String? = null): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        val safePkg = whitelistPkg?.replace(Regex("[^a-zA-Z0-9._]"), "").orEmpty()
        val whitelistGameCmd = if (safePkg.isNotEmpty()) {
            "GAME_UID=\$(cmd package list packages -U $safePkg 2>/dev/null | sed -n 's/.*uid:\\([0-9]*\\).*/\\1/p' | head -n1); " +
            "[ -n \"\$GAME_UID\" ] && cmd netpolicy add restrict-background-whitelist \"\$GAME_UID\" >/dev/null 2>&1; "
        } else ""
        val target = if (enable) "true" else "false"
        val expect = if (enable) "enabled" else "disabled"
        val cmd = if (enable) {
            "SELF_UID=\$(cmd package list packages -U com.infodev 2>/dev/null | sed -n 's/.*uid:\\([0-9]*\\).*/\\1/p' | head -n1); " +
            "[ -n \"\$SELF_UID\" ] && cmd netpolicy add restrict-background-whitelist \"\$SELF_UID\" >/dev/null 2>&1; " +
            whitelistGameCmd +
            "cmd netpolicy set restrict-background $target 2>&1; " +
            "cmd netpolicy get restrict-background 2>&1"
        } else {
            "cmd netpolicy set restrict-background $target 2>&1; " +
            "cmd netpolicy get restrict-background 2>&1"
        }
        val out = runElevatedCommand(cmd) ?: return false
        return out.contains(expect, ignoreCase = true)
    }

    fun setLockRotation(lockCurrent: Boolean): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        runElevatedCommand("settings put system accelerometer_rotation ${if (lockCurrent) 0 else 1}")
        return true
    }

    fun setTouchAndEdgeProtection(boost: Boolean): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        if (boost) {
            runElevatedCommand(
                "settings put system pointer_speed 7; " +
                "settings put secure back_gesture_inset_scale_left 0; " +
                "settings put secure back_gesture_inset_scale_right 0"
            )
        } else {
            runElevatedCommand(
                "settings put system pointer_speed 0; " +
                "settings delete secure back_gesture_inset_scale_left; " +
                "settings delete secure back_gesture_inset_scale_right"
            )
        }
        return true
    }

    fun setGameDriverMode(packageName: String, driver: String): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        when (driver) {
            "angle" -> runElevatedCommand(
                "settings put global angle_gl_driver_selection_pkgs $packageName; " +
                "settings put global angle_gl_driver_selection_values angle"
            )
            "prerelease" -> runElevatedCommand(
                "settings put global updatable_driver_prerelease_opt_in_apps $packageName; " +
                "settings delete global angle_gl_driver_selection_pkgs"
            )
            else -> runElevatedCommand(
                "settings delete global angle_gl_driver_selection_pkgs; " +
                "settings delete global angle_gl_driver_selection_values; " +
                "settings delete global updatable_driver_prerelease_opt_in_apps"
            )
        }
        return true
    }

    fun measureStorageReadMbps(context: Context): Double {
        return runCatching {
            val f = File(context.cacheDir, "io_bench.tmp")
            val chunk = ByteArray(1024 * 1024) { 0x5A }
            java.io.FileOutputStream(f).use { fos ->
                repeat(8) { fos.write(chunk) }
                fos.fd.sync()
            }
            val t0 = System.nanoTime()
            val buf = ByteArray(64 * 1024)
            var total = 0L
            java.io.FileInputStream(f).use { fis ->
                while (true) {
                    val n = fis.read(buf)
                    if (n <= 0) break
                    total += n
                }
            }
            val dtSec = ((System.nanoTime() - t0) / 1_000_000_000.0).coerceAtLeast(0.001)
            f.delete()
            (total / (1024.0 * 1024.0)) / dtSec
        }.getOrDefault(0.0)
    }

    fun trimDeviceCaches(): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        val out = runElevatedCommand("pm trim-caches 1073741824 >/dev/null 2>&1 && echo OK")
        return out?.contains("OK") == true
    }

    fun setPrivateDns(mode: String, specifier: String = ""): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        val out = if (mode == "hostname" && specifier.isNotBlank()) {
            val safeSpec = specifier.replace(Regex("[^a-zA-Z0-9.-]"), "")
            runElevatedCommand("settings put global private_dns_mode hostname && settings put global private_dns_specifier $safeSpec && echo OK")
        } else {
            val safeMode = when (mode) { "off", "opportunistic", "hostname" -> mode else -> "opportunistic" }
            runElevatedCommand("settings put global private_dns_mode $safeMode && echo OK")
        }
        return out?.contains("OK") == true
    }

    fun readPrivateDns(): String {
        val out = runElevatedCommand("echo M=\$(settings get global private_dns_mode); echo S=\$(settings get global private_dns_specifier)") ?: return "Cần Shizuku"
        var m = ""
        var s = ""
        out.lines().forEach {
            if (it.startsWith("M=")) m = it.substringAfter("M=").trim()
            if (it.startsWith("S=")) s = it.substringAfter("S=").trim()
        }
        return when (m) {
            "hostname" -> if (s.isNotEmpty() && s != "null") s else "Riêng tư"
            "off" -> "Tắt"
            else -> "Tự động"
        }
    }

    data class PingResult(
        val host: String,
        val label: String,
        val avgMs: Int,
        val jitterMs: Int,
        val minMs: Int = 0,
        val maxMs: Int = 0,
        val lossPercent: Int = 0
    )

    fun measureTcpPing(host: String, label: String, port: Int = 53, samples: Int = 10): PingResult {
        val times = mutableListOf<Long>()
        repeat(samples) {
            val t0 = System.nanoTime()
            val ok = runCatching {
                Socket().use { sock ->
                    sock.connect(InetSocketAddress(host, port), 1200)
                }
                true
            }.getOrDefault(false)
            val dtMs = (System.nanoTime() - t0) / 1_000_000L
            if (ok) times.add(dtMs.coerceAtLeast(1L))
        }
        val lossPct = (((samples - times.size) * 100.0) / samples).toInt().coerceIn(0, 100)
        if (times.isEmpty()) return PingResult(host, label, -1, 0, 0, 0, 100)
        val avg = times.average().toInt()
        val minV = times.min().toInt()
        val maxV = times.max().toInt()
        val jitter = if (times.size >= 2) maxV - minV else 0
        return PingResult(host, label, avg, jitter, minV, maxV, lossPct)
    }

    // --- Group 3B: 6 Advanced Shizuku Performance Optimizations (v1.2.1 / fixed v1.2.1.2) ---
    fun setCachedAppsFreezer(enable: Boolean): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        val v = if (enable) "enabled" else "device_default"
        return runElevatedCommand("settings put global cached_apps_freezer $v && echo OK")?.contains("OK") == true
    }

    fun setBleScanDisabled(disable: Boolean): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        val v = if (disable) "0" else "1"
        return runElevatedCommand("settings put global ble_scan_always_enabled $v && echo OK")?.contains("OK") == true
    }

    fun setHapticsAndTouchSoundDisabled(disable: Boolean): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        val v = if (disable) "0" else "1"
        return runElevatedCommand("settings put system haptic_feedback_enabled $v && settings put system sound_effects_enabled $v && echo OK")?.contains("OK") == true
    }

    fun setRootDisableHwOverlays(disable: Boolean): Boolean {
        if (!hasVerifiedRootAccess()) return false
        val v = if (disable) "1" else "0"
        val out = runRootOnlyCommand("service call SurfaceFlinger 1008 i32 $v 2>&1") ?: return false
        return out.contains("Parcel(") &&
            !out.contains("Error", ignoreCase = true) &&
            !out.contains("Operation not permitted", ignoreCase = true)
    }

    fun setDisableHwOverlays(disable: Boolean): Boolean {
        return setRootDisableHwOverlays(disable)
    }

    fun setBgProcessLimit(limit: Int?): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        val cmd = if (limit != null) {
            val safe = limit.coerceIn(2, 32)
            "settings put global activity_manager_constants max_cached_processes=$safe && am kill-all && echo OK"
        } else {
            "settings delete global activity_manager_constants >/dev/null 2>&1; echo OK"
        }
        return runElevatedCommand(cmd)?.contains("OK") == true
    }

    fun setDisablePowerThrottle(disable: Boolean): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        val cmd = if (disable) {
            "settings put global low_power 0; settings put global adaptive_battery_management_enabled 0; cmd power set-adaptive-power-saver-enabled false >/dev/null 2>&1; echo OK"
        } else {
            "settings put global adaptive_battery_management_enabled 1; cmd power set-adaptive-power-saver-enabled true >/dev/null 2>&1; echo OK"
        }
        return runElevatedCommand(cmd)?.contains("OK") == true
    }

    // --- Group 4: Root-Only Advanced Controls (STRICTLY LOCKED unless hasVerifiedRootAccess() == true) ---
    data class RootControlState(
        val hasRoot: Boolean = false,
        val governor: String = "N/A",
        val maxFreqPercent: Int = 100,
        val gpuBoostActive: Boolean = false,
        val bypassSupported: Boolean = false,
        val bypassActive: Boolean = false,
        val swappiness: Int = -1,
        val ioScheduler: String = "N/A",
        val tcpCongestion: String = "N/A",
        val minFreqBoostActive: Boolean = false,
        val readAheadKb: Int = 128,
        val ioStatsDisabled: Boolean = false,
        val vmGamingActive: Boolean = false,
        val tcpLowLatencyActive: Boolean = false
    )

    fun readRootControlState(): RootControlState {
        if (!hasVerifiedRootAccess(forceRecheck = true)) return RootControlState(hasRoot = false)
        val script =
            "GOV=\$(cat /sys/devices/system/cpu/cpufreq/policy0/scaling_governor 2>/dev/null); " +
            "HWMAX=\$(cat /sys/devices/system/cpu/cpufreq/policy0/cpuinfo_max_freq 2>/dev/null); " +
            "CURMAX=\$(cat /sys/devices/system/cpu/cpufreq/policy0/scaling_max_freq 2>/dev/null); " +
            "HWMIN=\$(cat /sys/devices/system/cpu/cpufreq/policy0/cpuinfo_min_freq 2>/dev/null); " +
            "CURMIN=\$(cat /sys/devices/system/cpu/cpufreq/policy0/scaling_min_freq 2>/dev/null); " +
            "PCT=100; [ -n \"\$HWMAX\" ] && [ \"\$HWMAX\" -gt 0 ] 2>/dev/null && [ -n \"\$CURMAX\" ] && PCT=\$((CURMAX * 100 / HWMAX)); " +
            "MINF=0; [ -n \"\$HWMIN\" ] && [ \"\$HWMIN\" -gt 0 ] 2>/dev/null && [ -n \"\$CURMIN\" ] && [ \"\$((CURMIN * 100))\" -gt \"\$((HWMIN * 125))\" ] 2>/dev/null && MINF=1; " +
            "GPUB=\$(cat /sys/class/kgsl/kgsl-3d0/force_clk_on 2>/dev/null); " +
            "BYP_SUP=0; BYP_ACT=0; " +
            "if [ -w /sys/class/power_supply/battery/input_suspend ]; then BYP_SUP=1; [ \"\$(cat /sys/class/power_supply/battery/input_suspend 2>/dev/null)\" = '1' ] && BYP_ACT=1; " +
            "elif [ -w /sys/class/power_supply/battery/charging_enabled ]; then BYP_SUP=1; [ \"\$(cat /sys/class/power_supply/battery/charging_enabled 2>/dev/null)\" = '0' ] && BYP_ACT=1; fi; " +
            "SWAP=\$(cat /proc/sys/vm/swappiness 2>/dev/null); " +
            "IOSCH=\$(cat /sys/block/sda/queue/scheduler 2>/dev/null | sed -n 's/.*\\[\\([^]]*\\)\\].*/\\1/p'); " +
            "[ -z \"\$IOSCH\" ] && IOSCH=\$(cat /sys/block/mmcblk0/queue/scheduler 2>/dev/null | sed -n 's/.*\\[\\([^]]*\\)\\].*/\\1/p'); " +
            "RA=\$(cat /sys/block/sda/queue/read_ahead_kb 2>/dev/null); [ -z \"\$RA\" ] && RA=\$(cat /sys/block/mmcblk0/queue/read_ahead_kb 2>/dev/null); " +
            "IOST=\$(cat /sys/block/sda/queue/iostats 2>/dev/null); [ -z \"\$IOST\" ] && IOST=\$(cat /sys/block/mmcblk0/queue/iostats 2>/dev/null); " +
            "VFS=\$(cat /proc/sys/vm/vfs_cache_pressure 2>/dev/null); " +
            "TCP=\$(cat /proc/sys/net/ipv4/tcp_congestion_control 2>/dev/null); " +
            "TCPLL=\$(cat /proc/sys/net/ipv4/tcp_low_latency 2>/dev/null); " +
            "echo GOV=\$GOV; echo PCT=\$PCT; echo MINF=\$MINF; echo GPUB=\$GPUB; echo BYPSUP=\$BYP_SUP; echo BYPACT=\$BYP_ACT; echo SWAP=\$SWAP; echo IO=\$IOSCH; echo RA=\$RA; echo IOST=\$IOST; echo VFS=\$VFS; echo TCP=\$TCP; echo TCPLL=\$TCPLL"
        val out = runRootOnlyCommand(script) ?: return RootControlState(hasRoot = false)
        val map = mutableMapOf<String, String>()
        out.lines().forEach {
            val idx = it.indexOf('=')
            if (idx > 0) map[it.substring(0, idx).trim()] = it.substring(idx + 1).trim()
        }
        return RootControlState(
            hasRoot = true,
            governor = map["GOV"]?.ifEmpty { "schedutil" } ?: "schedutil",
            maxFreqPercent = map["PCT"]?.toIntOrNull()?.coerceIn(30, 100) ?: 100,
            gpuBoostActive = map["GPUB"] == "1",
            bypassSupported = map["BYPSUP"] == "1",
            bypassActive = map["BYPACT"] == "1",
            swappiness = map["SWAP"]?.toIntOrNull() ?: -1,
            ioScheduler = map["IO"]?.ifEmpty { "N/A" } ?: "N/A",
            tcpCongestion = map["TCP"]?.ifEmpty { "N/A" } ?: "N/A",
            minFreqBoostActive = map["MINF"] == "1",
            readAheadKb = map["RA"]?.toIntOrNull()?.coerceIn(128, 4096) ?: 128,
            ioStatsDisabled = map["IOST"] == "0",
            vmGamingActive = (map["VFS"]?.toIntOrNull() ?: 100) <= 60,
            tcpLowLatencyActive = map["TCPLL"] == "1"
        )
    }

    fun setRootMinFreqBoost(enable: Boolean): Boolean {
        if (!hasVerifiedRootAccess()) return false
        val cmd = if (enable) {
            "WROTE=0; for p in /sys/devices/system/cpu/cpufreq/policy*; do " +
                "HW=\$(cat \"\$p/cpuinfo_max_freq\" 2>/dev/null); " +
                "if [ -n \"\$HW\" ] && [ \"\$HW\" -gt 0 ] 2>/dev/null; then " +
                "TARGET=\$((HW * 50 / 100)); BEST=''; " +
                "for f in \$(cat \"\$p/scaling_available_frequencies\" 2>/dev/null); do [ \"\$f\" -le \"\$TARGET\" ] 2>/dev/null && BEST=\$f; done; " +
                "[ -z \"\$BEST\" ] && BEST=\$(cat \"\$p/cpuinfo_min_freq\" 2>/dev/null); " +
                "[ -n \"\$BEST\" ] && [ -w \"\$p/scaling_min_freq\" ] && echo \"\$BEST\" > \"\$p/scaling_min_freq\" 2>/dev/null && WROTE=\$((WROTE + 1)); fi; done; " +
                "[ \"\$WROTE\" -gt 0 ] && echo OK || echo NONE"
        } else {
            "WROTE=0; for p in /sys/devices/system/cpu/cpufreq/policy*; do " +
                "MINF=\$(cat \"\$p/cpuinfo_min_freq\" 2>/dev/null); " +
                "[ -n \"\$MINF\" ] && [ -w \"\$p/scaling_min_freq\" ] && echo \"\$MINF\" > \"\$p/scaling_min_freq\" 2>/dev/null && WROTE=\$((WROTE + 1)); done; " +
                "[ \"\$WROTE\" -gt 0 ] && echo OK || echo NONE"
        }
        return runRootOnlyCommand(cmd)?.contains("OK") == true
    }

    fun setRootReniceGame(packageName: String): Boolean {
        if (!hasVerifiedRootAccess()) return false
        val safePkg = packageName.replace(Regex("[^a-zA-Z0-9._]"), "")
        if (safePkg.isBlank()) return false
        val cmd =
            "PIDS=\$(pidof $safePkg 2>/dev/null); " +
            "COUNT=0; for PID in \$PIDS; do " +
            "  renice -n -15 -p \$PID >/dev/null 2>&1; " +
            "  ionice -c 1 -n 0 -p \$PID >/dev/null 2>&1; " +
            "  COUNT=\$((COUNT + 1)); " +
            "done; [ \$COUNT -gt 0 ] && echo OK || echo NONE"
        return runRootOnlyCommand(cmd)?.contains("OK") == true
    }

    fun setRootIoReadAhead(kb: Int): Boolean {
        if (!hasVerifiedRootAccess()) return false
        val safeKb = kb.coerceIn(128, 4096)
        val cmd =
            "WROTE=0; for q in /sys/block/sda/queue/read_ahead_kb /sys/block/sdb/queue/read_ahead_kb /sys/block/mmcblk0/queue/read_ahead_kb /sys/block/dm-*/queue/read_ahead_kb; do " +
            "  [ -w \"\$q\" ] && echo $safeKb > \"\$q\" 2>/dev/null && WROTE=\$((WROTE + 1)); " +
            "done; [ \"\$WROTE\" -gt 0 ] && echo OK || echo NONE"
        return runRootOnlyCommand(cmd)?.contains("OK") == true
    }

    fun setRootIoNoStats(disableStats: Boolean): Boolean {
        if (!hasVerifiedRootAccess()) return false
        val v = if (disableStats) "0" else "1"
        val cmd =
            "WROTE=0; for d in /sys/block/*/queue; do " +
            "  [ -w \"\$d/iostats\" ] && echo $v > \"\$d/iostats\" 2>/dev/null && WROTE=\$((WROTE + 1)); " +
            "  [ -w \"\$d/add_random\" ] && echo $v > \"\$d/add_random\" 2>/dev/null && WROTE=\$((WROTE + 1)); " +
            "done; [ \"\$WROTE\" -gt 0 ] && echo OK || echo NONE"
        return runRootOnlyCommand(cmd)?.contains("OK") == true
    }

    fun setRootVmGamingTune(enable: Boolean): Boolean {
        if (!hasVerifiedRootAccess()) return false
        val cmd = if (enable) {
            "WROTE=0; " +
                "echo 50 > /proc/sys/vm/vfs_cache_pressure 2>/dev/null && WROTE=\$((WROTE + 1)); " +
                "echo 0 > /proc/sys/vm/page-cluster 2>/dev/null && WROTE=\$((WROTE + 1)); " +
                "echo 10 > /proc/sys/vm/dirty_background_ratio 2>/dev/null && WROTE=\$((WROTE + 1)); " +
                "echo 20 > /proc/sys/vm/dirty_ratio 2>/dev/null && WROTE=\$((WROTE + 1)); " +
                "[ \"\$WROTE\" -gt 0 ] && echo OK || echo NONE"
        } else {
            "WROTE=0; " +
                "echo 100 > /proc/sys/vm/vfs_cache_pressure 2>/dev/null && WROTE=\$((WROTE + 1)); " +
                "echo 3 > /proc/sys/vm/page-cluster 2>/dev/null && WROTE=\$((WROTE + 1)); " +
                "[ \"\$WROTE\" -gt 0 ] && echo OK || echo NONE"
        }
        return runRootOnlyCommand(cmd)?.contains("OK") == true
    }

    fun setRootTcpLowLatency(enable: Boolean): Boolean {
        if (!hasVerifiedRootAccess()) return false
        val cmd = if (enable) {
            "WROTE=0; " +
                "echo 1 > /proc/sys/net/ipv4/tcp_low_latency 2>/dev/null && WROTE=\$((WROTE + 1)); " +
                "echo 3 > /proc/sys/net/ipv4/tcp_fastopen 2>/dev/null && WROTE=\$((WROTE + 1)); " +
                "echo 0 > /proc/sys/net/ipv4/tcp_slow_start_after_idle 2>/dev/null && WROTE=\$((WROTE + 1)); " +
                "[ \"\$WROTE\" -gt 0 ] && echo OK || echo NONE"
        } else {
            "WROTE=0; " +
                "echo 0 > /proc/sys/net/ipv4/tcp_low_latency 2>/dev/null && WROTE=\$((WROTE + 1)); " +
                "echo 1 > /proc/sys/net/ipv4/tcp_slow_start_after_idle 2>/dev/null && WROTE=\$((WROTE + 1)); " +
                "[ \"\$WROTE\" -gt 0 ] && echo OK || echo NONE"
        }
        return runRootOnlyCommand(cmd)?.contains("OK") == true
    }

    fun setRootGpuBoost(enable: Boolean): Boolean {
        if (!hasVerifiedRootAccess()) return false
        val v = if (enable) "1" else "0"
        val cmd =
            "WROTE=0; " +
            "if [ -d /sys/class/kgsl/kgsl-3d0 ]; then " +
            "  [ -w /sys/class/kgsl/kgsl-3d0/force_clk_on ] && echo $v > /sys/class/kgsl/kgsl-3d0/force_clk_on 2>/dev/null && WROTE=\$((WROTE + 1)); " +
            "  [ -w /sys/class/kgsl/kgsl-3d0/force_bus_on ] && echo $v > /sys/class/kgsl/kgsl-3d0/force_bus_on 2>/dev/null && WROTE=\$((WROTE + 1)); " +
            "  if [ '$v' = '1' ]; then [ -w /sys/class/kgsl/kgsl-3d0/min_pwrlevel ] && echo 0 > /sys/class/kgsl/kgsl-3d0/min_pwrlevel 2>/dev/null && WROTE=\$((WROTE + 1)); " +
            "  else [ -w /sys/class/kgsl/kgsl-3d0/min_pwrlevel ] && echo 6 > /sys/class/kgsl/kgsl-3d0/min_pwrlevel 2>/dev/null && WROTE=\$((WROTE + 1)); fi; " +
            "fi; " +
            "for d in /sys/class/devfreq/*kgsl* /sys/class/devfreq/*mali* /sys/class/devfreq/*gpu*; do " +
            "  if [ -w \"\$d/governor\" ]; then echo ${if (enable) "performance" else "msm-adreno-tz"} > \"\$d/governor\" 2>/dev/null && WROTE=\$((WROTE + 1)); fi; " +
            "done; [ \"\$WROTE\" -gt 0 ] && echo OK || echo NONE"
        return runRootOnlyCommand(cmd)?.contains("OK") == true
    }

    fun setRootDropCaches(): Boolean {
        if (!hasVerifiedRootAccess()) return false
        return runRootOnlyCommand("sync && echo 3 > /proc/sys/vm/drop_caches && echo OK")?.contains("OK") == true
    }

    fun setRootIoScheduler(sched: String): Boolean {
        if (!hasVerifiedRootAccess()) return false
        return runRootOnlyCommand(
            "for q in /sys/block/sda/queue/scheduler /sys/block/sdb/queue/scheduler /sys/block/mmcblk0/queue/scheduler; do " +
            "  [ -w \"\$q\" ] && echo $sched > \"\$q\" 2>/dev/null; " +
            "done; echo OK"
        )?.contains("OK") == true
    }

    fun setRootTcpCongestion(algo: String): Boolean {
        if (!hasVerifiedRootAccess()) return false
        return runRootOnlyCommand("echo $algo > /proc/sys/net/ipv4/tcp_congestion_control 2>/dev/null && echo OK")?.contains("OK") == true
    }

    fun setRootCpuGovernor(gov: String): Boolean {
        if (!hasVerifiedRootAccess()) return false
        return runRootOnlyCommand(
            "for p in /sys/devices/system/cpu/cpufreq/policy*; do echo $gov > \"\$p/scaling_governor\" 2>/dev/null; done; echo OK"
        ) != null
    }

    fun setRootMaxFreqPercent(pct: Int): Boolean {
        if (!hasVerifiedRootAccess()) return false
        val safePct = pct.coerceIn(50, 100)
        return runRootOnlyCommand(
            "for p in /sys/devices/system/cpu/cpufreq/policy*; do " +
            "HW=\$(cat \"\$p/cpuinfo_max_freq\" 2>/dev/null); " +
            "if [ -n \"\$HW\" ] && [ \"\$HW\" -gt 0 ] 2>/dev/null; then " +
            "TARGET=\$((HW * $safePct / 100)); " +
            "BEST=''; for f in \$(cat \"\$p/scaling_available_frequencies\" 2>/dev/null); do [ \"\$f\" -le \"\$TARGET\" ] 2>/dev/null && BEST=\$f; done; " +
            "[ -z \"\$BEST\" ] && BEST=\$TARGET; " +
            "echo \"\$BEST\" > \"\$p/scaling_max_freq\" 2>/dev/null; fi; done; echo OK"
        ) != null
    }

    fun setRootBypassCharging(enableBypass: Boolean): Boolean {
        if (!hasVerifiedRootAccess()) return false
        val suspendVal = if (enableBypass) "1" else "0"
        val chargeEnabledVal = if (enableBypass) "0" else "1"
        val res = runRootOnlyCommand(
            "if [ -e /sys/class/power_supply/battery/input_suspend ]; then echo $suspendVal > /sys/class/power_supply/battery/input_suspend && echo OK; " +
            "elif [ -e /sys/class/power_supply/battery/charging_enabled ]; then echo $chargeEnabledVal > /sys/class/power_supply/battery/charging_enabled && echo OK; fi"
        )
        return res?.contains("OK") == true
    }

    fun setRootSwappiness(value: Int): Boolean {
        if (!hasVerifiedRootAccess()) return false
        val v = value.coerceIn(10, 200)
        return runRootOnlyCommand("echo $v > /proc/sys/vm/swappiness && echo OK")?.contains("OK") == true
    }

    fun readProcStatCpuLine(): String? {
        val out = runElevatedCommand("head -n 1 /proc/stat 2>/dev/null") ?: return null
        return out.lines().firstOrNull { it.startsWith("cpu ") }?.trim()
    }

    private const val OVERLAY_METRICS_SCRIPT =
        "PKG=\$(dumpsys window displays 2>/dev/null | grep -E 'mCurrentFocus|mFocusedApp' | grep -oE '[a-zA-Z0-9_]+(\\.[a-zA-Z0-9_]+)+/' | grep -vE 'com\\.infodev/|com\\.android\\.systemui/' | tail -n1 | tr -d '/'); " +
        "echo PKG=\$PKG; " +
        "LAYERS=\$(dumpsys SurfaceFlinger --list 2>/dev/null); " +
        "LAYER=''; " +
        "if [ -n \"\$PKG\" ]; then " +
        "  LAYER=\$(printf '%s\\n' \"\$LAYERS\" | grep -F \"\$PKG\" | grep -i 'SurfaceView' | grep -vi 'Background' | grep -i 'BLAST' | tail -n1); " +
        "  [ -z \"\$LAYER\" ] && LAYER=\$(printf '%s\\n' \"\$LAYERS\" | grep -F \"\$PKG\" | grep -i 'SurfaceView' | grep -vi 'Background' | tail -n1); " +
        "  [ -z \"\$LAYER\" ] && LAYER=\$(printf '%s\\n' \"\$LAYERS\" | grep -F \"\$PKG\" | grep -viE 'Background|Bounds|Leash' | tail -n1); " +
        "fi; " +
        "if [ -z \"\$LAYER\" ]; then " +
        "  LAYER=\$(printf '%s\\n' \"\$LAYERS\" | grep -i 'SurfaceView' | grep -viE 'Background|com\\.infodev|systemui|Wallpaper' | grep -i 'BLAST' | tail -n1); " +
        "  [ -z \"\$LAYER\" ] && LAYER=\$(printf '%s\\n' \"\$LAYERS\" | grep -i 'SurfaceView' | grep -viE 'Background|com\\.infodev|systemui|Wallpaper' | tail -n1); " +
        "fi; " +
        "LAT_LINES=0; " +
        "if [ -n \"\$LAYER\" ]; then " +
        "  LAT_OUT=\$(dumpsys SurfaceFlinger --latency \"\$LAYER\" 2>/dev/null); " +
        "  LAT_LINES=\$(printf '%s\\n' \"\$LAT_OUT\" | wc -l); " +
        "  echo '---LATENCY_START---'; " +
        "  printf '%s\\n' \"\$LAT_OUT\"; " +
        "  echo '---LATENCY_END---'; " +
        "fi; " +
        "echo FLIP=\$(service call SurfaceFlinger 1013 2>/dev/null | tr '\\n' ' '); " +
        "echo STAT=\$(head -n 1 /proc/stat 2>/dev/null); " +
        "KFPS=''; " +
        "for f in /sys/class/drm/sde-crtc-0/measured_fps /sys/devices/virtual/graphics/fb0/measured_fps; do " +
        "  if [ -r \"\$f\" ]; then KFPS=\$(cat \"\$f\" 2>/dev/null); [ -n \"\$KFPS\" ] && break; fi; done; " +
        "echo KFPS=\$KFPS; " +
        "G=''; " +
        "for p in /sys/class/kgsl/kgsl-3d0/gpu_busy_percentage /sys/class/kgsl/kgsl-3d0/devfreq/gpu_load /sys/class/misc/mali0/device/utilization /sys/module/ged/parameters/gpu_loading /proc/mali/utilization /sys/kernel/gpu/gpu_busy /sys/devices/platform/soc/*.qcom,kgsl-3d0/kgsl/kgsl-3d0/gpu_busy_percentage; do " +
        "if [ -r \"\$p\" ]; then G=\$(cat \"\$p\" 2>/dev/null); [ -n \"\$G\" ] && break; fi; done; " +
        "if [ -z \"\$G\" ] && [ -r /sys/class/kgsl/kgsl-3d0/gpubusy ]; then " +
        "read B T < /sys/class/kgsl/kgsl-3d0/gpubusy 2>/dev/null; " +
        "[ -n \"\$T\" ] && [ \"\$T\" -gt 0 ] 2>/dev/null && G=\$((B * 100 / T)); fi; " +
        "if [ -z \"\$G\" ] && [ -r /sys/class/kgsl/kgsl-3d0/gpuclk ] && [ -r /sys/class/kgsl/kgsl-3d0/max_gpuclk ]; then " +
        "C=\$(cat /sys/class/kgsl/kgsl-3d0/gpuclk 2>/dev/null); M=\$(cat /sys/class/kgsl/kgsl-3d0/max_gpuclk 2>/dev/null); " +
        "[ -n \"\$M\" ] && [ \"\$M\" -gt 0 ] 2>/dev/null && G=\$((C * 100 / M)); fi; " +
        "if [ -z \"\$G\" ] && [ -r /sys/class/kgsl/kgsl-3d0/clock_mhz ] && [ -r /sys/class/kgsl/kgsl-3d0/max_clock_mhz ]; then " +
        "C=\$(cat /sys/class/kgsl/kgsl-3d0/clock_mhz 2>/dev/null); M=\$(cat /sys/class/kgsl/kgsl-3d0/max_clock_mhz 2>/dev/null); " +
        "[ -n \"\$M\" ] && [ \"\$M\" -gt 0 ] 2>/dev/null && G=\$((C * 100 / M)); fi; " +
        "if [ -z \"\$G\" ]; then for d in /sys/class/kgsl/kgsl-3d0/devfreq /sys/class/devfreq/*kgsl* /sys/class/devfreq/*gpu* /sys/class/devfreq/*mali*; do " +
        "if [ -r \"\$d/cur_freq\" ] && [ -r \"\$d/max_freq\" ]; then " +
        "C=\$(cat \"\$d/cur_freq\" 2>/dev/null); M=\$(cat \"\$d/max_freq\" 2>/dev/null); " +
        "if [ -n \"\$M\" ] && [ \"\$M\" -gt 0 ] 2>/dev/null; then G=\$((C * 100 / M)); break; fi; fi; done; fi; " +
        "echo GPU=\$G; " +
        "if [ \"\$LAT_LINES\" -lt 3 ] 2>/dev/null || [ -z \"\$G\" ]; then " +
        "  TS_DUMP=\$(dumpsys SurfaceFlinger --timestats -dump 2>/dev/null); " +
        "  dumpsys SurfaceFlinger --timestats -clear >/dev/null 2>&1; " +
        "  TS_FPS=\$(printf '%s\\n' \"\$TS_DUMP\" | grep -m1 'averageFPS' | tr -d ' '); " +
        "  TS_GPU=\$(printf '%s\\n' \"\$TS_DUMP\" | grep -A 2 -m1 'gpuToCpu histogram' | grep -oE '[0-9]+ms=[0-9]+' | tr '\\n' ' '); " +
        "  TS_PTP=\$(printf '%s\\n' \"\$TS_DUMP\" | grep -A 2 -m1 'presentToPresent histogram' | grep -oE '[0-9]+ms=[0-9]+' | tr '\\n' ' '); " +
        "  echo TSFPS=\$TS_FPS; " +
        "  echo TSGPU=\$TS_GPU; " +
        "  echo TSPTP=\$TS_PTP; " +
        "  if [ -z \"\$G\" ]; then " +
        "    DS_GPU=''; " +
        "    for svc in joyose miui.powerkeeper powerkeeper thermalservice hardware_properties miui.perf perfservice; do " +
        "      DS_GPU=\$(dumpsys \"\$svc\" 2>/dev/null | grep -iE 'gpu[_ ]?(load|busy|util|usage|percent)[[:space:]]*[:=][[:space:]]*[0-9]+' | head -n1); " +
        "      [ -n \"\$DS_GPU\" ] && break; " +
        "    done; " +
        "    echo DSGPU=\$DS_GPU; " +
        "  fi; " +
        "  if [ -z \"\$G\" ] && [ -z \"\$TS_GPU\" ] && [ -z \"\$DS_GPU\" ] && [ -n \"\$PKG\" ]; then " +
        "    echo '---GFX_START---'; " +
        "    dumpsys gfxinfo \"\$PKG\" framestats 2>/dev/null | grep -A 15 -- '---PROFILEDATA---'; " +
        "    echo '---GFX_END---'; " +
        "  fi; " +
        "fi"

    fun execShellCommand(cmd: String): String? = runElevatedCommand(cmd)

    fun execRootCommand(cmd: String): String? = runRootOnlyCommand(cmd)

    fun hasShizukuOrRoot(): Boolean = hasPermission() || hasVerifiedRootAccess()

    private fun runElevatedCommand(cmd: String): String? {
        return when {
            hasPermission() -> runCatching {
                val method = Shizuku::class.java.getDeclaredMethod(
                    "newProcess",
                    Array<String>::class.java,
                    Array<String>::class.java,
                    String::class.java
                ).apply { isAccessible = true }
                val proc = method.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process
                val txt = proc.inputStream.bufferedReader().use { it.readText() }
                proc.waitFor()
                txt
            }.getOrNull()
            hasVerifiedRootAccess() -> runCatching {
                val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
                val txt = proc.inputStream.bufferedReader().use { it.readText() }
                proc.waitFor()
                txt
            }.getOrNull()
            else -> null
        }
    }

    fun readOverlayMetrics(): OverlayMetrics {
        val directGpu = readDirectGpuLoadPercent()
        val out = runElevatedCommand(OVERLAY_METRICS_SCRIPT)

        if (out.isNullOrBlank()) {
            return OverlayMetrics(gpuLoadPercent = directGpu, hasElevatedAccess = false)
        }

        val latencyLines = mutableListOf<String>()
        val gfxLines = mutableListOf<String>()
        var inLatency = false
        var inGfx = false
        var flipRaw = ""
        var tsRaw = ""
        var tsGpuRaw = ""
        var tsPtpRaw = ""
        var dsGpuRaw = ""
        var kfpsRaw = ""
        var gpuRaw = ""
        var statRaw = ""
        var pkgRaw = ""

        out.lines().forEach { line ->
            when {
                line == "---LATENCY_START---" -> inLatency = true
                line == "---LATENCY_END---" -> inLatency = false
                line == "---GFX_START---" -> inGfx = true
                line == "---GFX_END---" -> inGfx = false
                inLatency -> latencyLines.add(line)
                inGfx -> gfxLines.add(line)
                line.startsWith("PKG=") -> pkgRaw = line.substringAfter("PKG=").trim()
                line.startsWith("FLIP=") -> flipRaw = line.substringAfter("FLIP=").trim()
                line.startsWith("STAT=") -> statRaw = line.substringAfter("STAT=").trim()
                line.startsWith("TSFPS=") -> tsRaw = line.substringAfter("TSFPS=").trim()
                line.startsWith("TSGPU=") -> tsGpuRaw = line.substringAfter("TSGPU=").trim()
                line.startsWith("TSPTP=") -> tsPtpRaw = line.substringAfter("TSPTP=").trim()
                line.startsWith("DSGPU=") -> dsGpuRaw = line.substringAfter("DSGPU=").trim()
                line.startsWith("KFPS=") -> kfpsRaw = line.substringAfter("KFPS=").trim()
                line.startsWith("GPU=") -> gpuRaw = line.substringAfter("GPU=").trim()
            }
        }

        val latencyStats = parseLatencyStats(latencyLines)
        val latencyFps = latencyStats?.first
        val timestatsFps = Regex("([0-9]+(?:\\.[0-9]+)?)").find(tsRaw)?.groupValues?.get(1)?.toDoubleOrNull()?.let {
            kotlin.math.round(it).toInt().coerceIn(0, 240)
        }
        val flipCount = parseSurfaceFlingerFlipCount(flipRaw)
        val kernelFps = Regex("([0-9]+(?:\\.[0-9]+)?)").find(kfpsRaw)?.groupValues?.get(1)?.toDoubleOrNull()?.let {
            kotlin.math.round(it).toInt().coerceIn(0, 240)
        }

        val effectiveFps = latencyFps ?: timestatsFps ?: kernelFps
        val hardwareGpuPct = directGpu ?: Regex("\\d+").find(gpuRaw)?.value?.toIntOrNull()?.coerceIn(0, 100)
        val dumpsysGpuPct = Regex("gpu[_ ]?(?:load|busy|util|usage|percent)\\s*[:=]\\s*(\\d{1,3})", RegexOption.IGNORE_CASE)
            .find(dsGpuRaw)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(0, 100)
        val estimatedGpuPct = hardwareGpuPct
            ?: dumpsysGpuPct
            ?: estimateGpuPercentFromTimestats(tsGpuRaw, tsPtpRaw, effectiveFps)
            ?: estimateGpuPercentFromGfxInfo(gfxLines, effectiveFps)

        return OverlayMetrics(
            latencyFps = latencyFps,
            frameTimeMs = latencyStats?.second,
            jitterMs = latencyStats?.third,
            timestatsFps = timestatsFps,
            pageFlipCount = flipCount,
            kernelFps = kernelFps,
            gpuLoadPercent = estimatedGpuPct,
            cpuStatLine = statRaw.takeIf { it.startsWith("cpu ") },
            foregroundPackage = pkgRaw.takeIf { it.isNotEmpty() },
            hasElevatedAccess = true
        )
    }

    private fun parseHistogramAvgMs(raw: String): Double? {
        if (raw.isBlank()) return null
        var weightedSum = 0.0
        var totalCount = 0L
        Regex("(\\d+)ms=(\\d+)").findAll(raw).forEach { m ->
            val ms = m.groupValues[1].toDoubleOrNull() ?: return@forEach
            val cnt = m.groupValues[2].toLongOrNull() ?: return@forEach
            if (cnt > 0L) {
                weightedSum += ms * cnt
                totalCount += cnt
            }
        }
        return if (totalCount > 0L) weightedSum / totalCount else null
    }

    private fun estimateGpuPercentFromTimestats(tsGpuRaw: String, tsPtpRaw: String, fps: Int?): Int? {
        val avgGpuMs = parseHistogramAvgMs(tsGpuRaw) ?: return null
        val frameIntervalMs = parseHistogramAvgMs(tsPtpRaw)?.takeIf { it >= 4.0 }
            ?: fps?.takeIf { it > 0 }?.let { 1000.0 / it }
            ?: 16.67
        return kotlin.math.round((avgGpuMs / frameIntervalMs) * 100.0).toInt().coerceIn(0, 100)
    }

    private fun estimateGpuPercentFromGfxInfo(lines: List<String>, fps: Int?): Int? {
        val headerIdx = lines.indexOfFirst { it.contains("GpuCompleted") && it.contains("IssueDrawCommandsStart") }
        if (headerIdx < 0) return null
        val headers = lines[headerIdx].split(",").map { it.trim() }
        val flagsIdx = headers.indexOf("Flags")
        val issueIdx = headers.indexOf("IssueDrawCommandsStart")
        val gpuDoneIdx = headers.indexOf("GpuCompleted")
        if (issueIdx < 0 || gpuDoneIdx < 0) return null

        val gpuDurationsMs = mutableListOf<Double>()
        for (i in (headerIdx + 1) until lines.size) {
            val cols = lines[i].split(",").map { it.trim() }
            if (cols.size <= maxOf(issueIdx, gpuDoneIdx)) continue
            if (flagsIdx >= 0 && (cols[flagsIdx].toLongOrNull() ?: 1L) != 0L) continue
            val startNs = cols[issueIdx].toLongOrNull() ?: continue
            val endNs = cols[gpuDoneIdx].toLongOrNull() ?: continue
            if (endNs > startNs && (endNs - startNs) < 500_000_000L) {
                gpuDurationsMs.add((endNs - startNs) / 1_000_000.0)
            }
        }
        if (gpuDurationsMs.isEmpty()) return null
        val avgGpuMs = gpuDurationsMs.average()
        val frameIntervalMs = fps?.takeIf { it > 0 }?.let { 1000.0 / it } ?: 16.67
        return kotlin.math.round((avgGpuMs / frameIntervalMs) * 100.0).toInt().coerceIn(0, 100)
    }

    private fun parseLatencyStats(lines: List<String>): Triple<Int, Double, Double>? {
        if (lines.size < 2) return null
        val presentTimes = mutableListOf<Long>()
        // Line 0 is the display refresh period in ns; lines 1..127 are desired\tactual\tready
        for (i in 1 until lines.size) {
            val parts = lines[i].trim().split(Regex("\\s+"))
            if (parts.size >= 3) {
                val actual = parts[1].toLongOrNull() ?: continue
                if (actual > 0L && actual != Long.MAX_VALUE) {
                    presentTimes.add(actual)
                }
            }
        }
        if (presentTimes.isEmpty()) return null
        presentTimes.sort()
        val nowNs = System.nanoTime()
        val maxTs = presentTimes.last()
        if (nowNs - maxTs > 1_500_000_000L) return null

        val windowStart = maxTs - 1_000_000_000L
        val recent = presentTimes.filter { it >= windowStart }
        if (recent.size < 2) return if (nowNs - maxTs <= 1_000_000_000L) Triple(1, 1000.0, 0.0) else null
        val spanNs = recent.last() - recent.first()
        if (spanNs < 100_000_000L) return null

        val fps = kotlin.math.round(((recent.size - 1) * 1_000_000_000.0) / spanNs).toInt().coerceIn(0, 240)
        val intervalsMs = mutableListOf<Double>()
        for (i in 1 until recent.size) {
            val dtMs = (recent[i] - recent[i - 1]) / 1_000_000.0
            if (dtMs in 1.0..500.0) intervalsMs.add(dtMs)
        }
        val avgFrameMs = if (intervalsMs.isNotEmpty()) intervalsMs.average() else if (fps > 0) 1000.0 / fps else 16.67
        val jitterMs = if (intervalsMs.size >= 2) {
            val variance = intervalsMs.sumOf { (it - avgFrameMs) * (it - avgFrameMs) } / intervalsMs.size
            kotlin.math.sqrt(variance)
        } else 0.0

        return Triple(fps, avgFrameMs, jitterMs)
    }

    private fun parseSurfaceFlingerFlipCount(raw: String): Long? {
        val parcelIdx = raw.indexOf("Parcel(")
        if (parcelIdx < 0) return null
        val sub = raw.substring(parcelIdx + 7)
        val endIdx = sub.indexOf('\'').takeIf { it >= 0 } ?: sub.indexOf(')').takeIf { it >= 0 } ?: sub.length
        val hexWords = Regex("\\b([0-9a-fA-F]{8})\\b")
            .findAll(sub.substring(0, endIdx))
            .map { it.groupValues[1] }
            .toList()
        if (hexWords.isEmpty()) return null
        val target = if (hexWords.size >= 2 && hexWords[0] == "00000000") hexWords[1] else hexWords[0]
        return target.toLongOrNull(16)
    }

    private fun readDirectGpuLoadPercent(): Int? {
        val directPaths = listOf(
            "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage",
            "/sys/class/kgsl/kgsl-3d0/devfreq/gpu_load",
            "/sys/class/misc/mali0/device/utilization",
            "/sys/module/ged/parameters/gpu_loading",
            "/sys/kernel/gpu/gpu_busy"
        )
        for (path in directPaths) {
            val raw = runCatching { File(path).readText().trim() }.getOrNull()
            val parsed = raw?.let { Regex("\\d+").find(it)?.value?.toIntOrNull() }
            if (parsed != null) return parsed.coerceIn(0, 100)
        }
        runCatching {
            val parts = File("/sys/class/kgsl/kgsl-3d0/gpubusy").readText().trim().split(Regex("\\s+"))
            if (parts.size >= 2) {
                val busy = parts[0].toLongOrNull() ?: 0L
                val total = parts[1].toLongOrNull() ?: 0L
                if (total > 0L) return ((busy * 100L) / total).toInt().coerceIn(0, 100)
            }
        }
        runCatching {
            val cur = File("/sys/class/kgsl/kgsl-3d0/gpuclk").readText().trim().toLongOrNull() ?: 0L
            val max = File("/sys/class/kgsl/kgsl-3d0/max_gpuclk").readText().trim().toLongOrNull() ?: 0L
            if (max > 0L) return ((cur * 100L) / max).toInt().coerceIn(0, 100)
        }
        return null
    }

    fun readBrightnessModeAndValue(context: Context): Pair<Int, Int> {
        val mode = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 1)
        }.getOrDefault(1)
        val val255 = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        }.getOrDefault(128)
        return mode to val255
    }

    fun restoreBrightnessExactStandardOrElevated(context: Context, mode: Int, value255: Int): Boolean {
        val safeVal = value255.coerceIn(10, 255)
        val safeMode = if (mode == 0) 0 else 1
        if (hasPermission() || hasVerifiedRootAccess()) {
            runElevatedCommand(
                "settings put system screen_brightness $safeVal; " +
                "settings put system screen_brightness_mode $safeMode"
            )
            return true
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.System.canWrite(context)) {
            runCatching {
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, safeVal)
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, safeMode)
            }
            return true
        }
        return false
    }

    fun readElevatedSettingsSnapshot(): Map<String, String> {
        if (!hasPermission() && !hasVerifiedRootAccess()) return emptyMap()
        val script =
            "echo peak_refresh_rate=\$(settings get system peak_refresh_rate 2>/dev/null); " +
            "echo min_refresh_rate=\$(settings get system min_refresh_rate 2>/dev/null); " +
            "echo user_refresh_rate=\$(settings get system user_refresh_rate 2>/dev/null); " +
            "echo miui_refresh_rate=\$(settings get secure miui_refresh_rate 2>/dev/null); " +
            "echo disable_window_blurs=\$(settings get global disable_window_blurs 2>/dev/null); " +
            "echo wifi_scan_always_enabled=\$(settings get global wifi_scan_always_enabled 2>/dev/null); " +
            "echo pointer_speed=\$(settings get system pointer_speed 2>/dev/null); " +
            "echo back_left=\$(settings get secure back_gesture_inset_scale_left 2>/dev/null); " +
            "echo back_right=\$(settings get secure back_gesture_inset_scale_right 2>/dev/null); " +
            "echo anim_win=\$(settings get global window_animation_scale 2>/dev/null); " +
            "echo anim_trans=\$(settings get global transition_animation_scale 2>/dev/null); " +
            "echo anim_dur=\$(settings get global animator_duration_scale 2>/dev/null); " +
            "echo dns_mode=\$(settings get global private_dns_mode 2>/dev/null); " +
            "echo dns_spec=\$(settings get global private_dns_specifier 2>/dev/null); " +
            "echo angle_pkgs=\$(settings get global angle_gl_driver_selection_pkgs 2>/dev/null); " +
            "echo angle_vals=\$(settings get global angle_gl_driver_selection_values 2>/dev/null); " +
            "echo cached_apps_freezer=\$(settings get global cached_apps_freezer 2>/dev/null); " +
            "echo ble_scan_always_enabled=\$(settings get global ble_scan_always_enabled 2>/dev/null); " +
            "echo haptic_feedback_enabled=\$(settings get system haptic_feedback_enabled 2>/dev/null); " +
            "echo sound_effects_enabled=\$(settings get system sound_effects_enabled 2>/dev/null); " +
            "echo activity_manager_constants=\$(settings get global activity_manager_constants 2>/dev/null); " +
            "echo adaptive_battery_management_enabled=\$(settings get global adaptive_battery_management_enabled 2>/dev/null); " +
            "echo low_power=\$(settings get global low_power 2>/dev/null)"
        val out = runElevatedCommand(script) ?: return emptyMap()
        val map = mutableMapOf<String, String>()
        out.lines().forEach { line ->
            val idx = line.indexOf('=')
            if (idx > 0) {
                map[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
            }
        }
        return map
    }

    fun restoreSettingValue(namespace: String, key: String, rawValue: String?) {
        if (!hasPermission() && !hasVerifiedRootAccess()) return
        val ns = when (namespace) {
            "system", "global", "secure" -> namespace
            else -> return
        }
        if (rawValue.isNullOrBlank() || rawValue == "null") {
            runElevatedCommand("settings delete $ns $key >/dev/null 2>&1")
        } else {
            val safe = rawValue.replace("'", "")
            runElevatedCommand("settings put $ns $key '$safe' >/dev/null 2>&1")
        }
    }

    fun readChargerProtocolDetails(): Map<String, String> {
        if (!hasPermission() && !hasVerifiedRootAccess()) return emptyMap()
        val script =
            "DB=\$(dumpsys battery 2>/dev/null); " +
            "echo max_current_ua=\$(printf '%s\\n' \"\$DB\" | sed -n 's/.*Max charging current: *\\([0-9-]*\\).*/\\1/p' | head -n1); " +
            "echo max_voltage_uv=\$(printf '%s\\n' \"\$DB\" | sed -n 's/.*Max charging voltage: *\\([0-9-]*\\).*/\\1/p' | head -n1); " +
            "echo ac_powered=\$(printf '%s\\n' \"\$DB\" | sed -n 's/.*AC powered: *\\([a-z]*\\).*/\\1/p' | head -n1); " +
            "echo usb_powered=\$(printf '%s\\n' \"\$DB\" | sed -n 's/.*USB powered: *\\([a-z]*\\).*/\\1/p' | head -n1); " +
            "echo wireless_powered=\$(printf '%s\\n' \"\$DB\" | sed -n 's/.*Wireless powered: *\\([a-z]*\\).*/\\1/p' | head -n1); " +
            "echo charging_policy=\$(printf '%s\\n' \"\$DB\" | sed -n 's/.*Charging policy: *\\([0-9-]*\\).*/\\1/p' | head -n1); " +
            "for k in type real_type usb_type pd_active pps_active pd_verifed pd_verified fastcharge_mode ufcs_active adapter_type voocchg_ing current_max voltage_max quick_charge_type; do " +
            "  V=''; [ -r \"/sys/class/power_supply/usb/\$k\" ] && V=\$(cat \"/sys/class/power_supply/usb/\$k\" 2>/dev/null | tr '\\n' ' '); " +
            "  [ -n \"\$V\" ] && echo \"usb_\$k=\$V\"; " +
            "done; " +
            "if [ -r /sys/class/qcom-battery/real_type ]; then " +
            "  echo \"qcom_real_type=\$(cat /sys/class/qcom-battery/real_type 2>/dev/null | tr '\\n' ' ')\"; " +
            "fi; " +
            "if [ -r /sys/class/oplus_chg/usb/usb_type ]; then " +
            "  echo \"oem_charger_type=\$(cat /sys/class/oplus_chg/usb/usb_type 2>/dev/null | tr '\\n' ' ')\"; " +
            "elif [ -r /sys/class/hw_power/charger/charger_type ]; then " +
            "  echo \"oem_charger_type=\$(cat /sys/class/hw_power/charger/charger_type 2>/dev/null | tr '\\n' ' ')\"; " +
            "fi; " +
            "if [ -r /sys/class/power_supply/battery/charge_type ]; then " +
            "  echo \"bat_charge_type=\$(cat /sys/class/power_supply/battery/charge_type 2>/dev/null | tr '\\n' ' ')\"; " +
            "fi"
        val out = runElevatedCommand(script) ?: return emptyMap()
        val map = mutableMapOf<String, String>()
        out.lines().forEach { line ->
            val idx = line.indexOf('=')
            if (idx > 0) {
                val k = line.substring(0, idx).trim()
                val v = line.substring(idx + 1).trim()
                if (v.isNotEmpty() && v != "null") map[k] = v
            }
        }
        return map
    }

    // --- #14 Per-App NetPolicy Firewall (Shizuku / Root) ---

    fun setPerAppBackgroundNetPolicy(
        enableGlobalRestrict: Boolean,
        whitelistPackages: List<String>,
        blacklistPackages: List<String>
    ): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        val safeWhite = (whitelistPackages + "com.infodev")
            .map { it.replace(Regex("[^a-zA-Z0-9._]"), "") }
            .filter { it.isNotBlank() }
            .distinct()
        val safeBlack = blacklistPackages
            .map { it.replace(Regex("[^a-zA-Z0-9._]"), "") }
            .filter { it.isNotBlank() && it != "com.infodev" && !safeWhite.contains(it) }
            .distinct()

        val sb = StringBuilder()
        safeWhite.forEach { pkg ->
            sb.append("UID=\$(cmd package list packages -U $pkg 2>/dev/null | sed -n 's/.*uid:\\([0-9]*\\).*/\\1/p' | head -n1); ")
            sb.append("[ -n \"\$UID\" ] && cmd netpolicy add restrict-background-whitelist \"\$UID\" >/dev/null 2>&1; ")
        }
        safeBlack.forEach { pkg ->
            sb.append("UID=\$(cmd package list packages -U $pkg 2>/dev/null | sed -n 's/.*uid:\\([0-9]*\\).*/\\1/p' | head -n1); ")
            sb.append("[ -n \"\$UID\" ] && cmd netpolicy add restrict-background-blacklist \"\$UID\" >/dev/null 2>&1; ")
        }
        val target = if (enableGlobalRestrict) "true" else "false"
        val expect = if (enableGlobalRestrict) "enabled" else "disabled"
        sb.append("cmd netpolicy set restrict-background $target 2>&1; ")
        sb.append("cmd netpolicy get restrict-background 2>&1")
        val out = runElevatedCommand(sb.toString()) ?: return false
        return out.contains(expect, ignoreCase = true)
    }

    fun resetPerAppBackgroundNetPolicy(blacklistPackages: List<String>): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        val sb = StringBuilder()
        blacklistPackages.map { it.replace(Regex("[^a-zA-Z0-9._]"), "") }.filter { it.isNotBlank() }.distinct().forEach { pkg ->
            sb.append("UID=\$(cmd package list packages -U $pkg 2>/dev/null | sed -n 's/.*uid:\\([0-9]*\\).*/\\1/p' | head -n1); ")
            sb.append("[ -n \"\$UID\" ] && cmd netpolicy remove restrict-background-blacklist \"\$UID\" >/dev/null 2>&1; ")
        }
        sb.append("cmd netpolicy set restrict-background false 2>&1; cmd netpolicy get restrict-background 2>&1")
        val out = runElevatedCommand(sb.toString()) ?: return false
        return out.contains("disabled", ignoreCase = true)
    }

    // --- #16 Freeform Mini-App Launcher (Shizuku windowingMode=5 with standard fallback) ---

    fun launchAppInFreeform(context: Context, packageName: String): Boolean {
        val safePkg = packageName.replace(Regex("[^a-zA-Z0-9._]"), "")
        if (safePkg.isBlank()) return false
        val launchIntent = context.packageManager.getLaunchIntentForPackage(safePkg) ?: return false
        val comp = launchIntent.component
        if ((hasPermission() || hasVerifiedRootAccess()) && comp != null) {
            val cmd =
                "settings put global enable_freeform_support 1 >/dev/null 2>&1; " +
                "settings put global force_resizable_activities 1 >/dev/null 2>&1; " +
                "am start --windowingMode 5 -n ${comp.packageName}/${comp.className} 2>&1"
            val out = runElevatedCommand(cmd)
            if (out != null && !out.contains("Error", ignoreCase = true) && !out.contains("Exception", ignoreCase = true)) {
                return true
            }
        }
        return runCatching {
            launchIntent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
            val opts = android.app.ActivityOptions.makeBasic()
            val dm = context.resources.displayMetrics
            val w = (dm.widthPixels * 0.56f).toInt().coerceAtLeast(360)
            val h = (dm.heightPixels * 0.62f).toInt().coerceAtLeast(480)
            val left = ((dm.widthPixels - w) / 2).coerceAtLeast(16)
            val top = ((dm.heightPixels - h) / 2).coerceAtLeast(48)
            opts.setLaunchBounds(android.graphics.Rect(left, top, left + w, top + h))
            context.startActivity(launchIntent, opts.toBundle())
            true
        }.getOrDefault(false)
    }

    // --- v1.3.4 Visual Style & Touch Tuning (Real System + HyperOS APIs) ---

    fun readVisualAndTouchSnapshot(): Map<String, String> {
        if (!hasPermission() && !hasVerifiedRootAccess()) return emptyMap()
        val script =
            "echo display_color_mode=\$(settings get system display_color_mode 2>/dev/null); " +
            "echo screen_optimize_mode=\$(settings get system screen_optimize_mode 2>/dev/null); " +
            "echo screen_color_level=\$(settings get system screen_color_level 2>/dev/null); " +
            "echo pointer_speed=\$(settings get system pointer_speed 2>/dev/null); " +
            "echo long_press_timeout=\$(settings get secure long_press_timeout 2>/dev/null); " +
            "echo multi_press_timeout=\$(settings get secure multi_press_timeout 2>/dev/null); " +
            "echo haptic_feedback_enabled=\$(settings get system haptic_feedback_enabled 2>/dev/null); " +
            "echo sound_effects_enabled=\$(settings get system sound_effects_enabled 2>/dev/null); " +
            "echo back_left=\$(settings get secure back_gesture_inset_scale_left 2>/dev/null); " +
            "echo back_right=\$(settings get secure back_gesture_inset_scale_right 2>/dev/null)"
        val out = runElevatedCommand(script) ?: return emptyMap()
        val map = mutableMapOf<String, String>()
        out.lines().forEach { line ->
            val idx = line.indexOf('=')
            if (idx > 0) {
                map[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
            }
        }
        return map
    }

    fun applyVisualStyleElevated(style: String): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        val cmd = when (style) {
            "saturated" ->
                "settings put system screen_optimize_mode 1 >/dev/null 2>&1; " +
                "settings put system display_color_mode 258 >/dev/null 2>&1; " +
                "cmd color_display set-saturation 100 >/dev/null 2>&1; " +
                "echo OK"
            "bright" ->
                "settings put system screen_optimize_mode 2 >/dev/null 2>&1; " +
                "settings put system screen_color_level 2 >/dev/null 2>&1; " +
                "settings put system screen_brightness_mode 0 >/dev/null 2>&1; " +
                "settings put system screen_brightness 224 >/dev/null 2>&1; " +
                "echo OK"
            "bright_saturated" ->
                "settings put system screen_optimize_mode 1 >/dev/null 2>&1; " +
                "settings put system display_color_mode 258 >/dev/null 2>&1; " +
                "cmd color_display set-saturation 100 >/dev/null 2>&1; " +
                "settings put system screen_brightness_mode 0 >/dev/null 2>&1; " +
                "settings put system screen_brightness 240 >/dev/null 2>&1; " +
                "echo OK"
            else -> return false
        }
        return runElevatedCommand(cmd)?.contains("OK") == true
    }

    fun restoreVisualStyleElevated(snap: Map<String, String>) {
        if (!hasPermission() && !hasVerifiedRootAccess()) return
        if (snap.containsKey("display_color_mode")) restoreSettingValue("system", "display_color_mode", snap["display_color_mode"])
        if (snap.containsKey("screen_optimize_mode")) restoreSettingValue("system", "screen_optimize_mode", snap["screen_optimize_mode"])
        if (snap.containsKey("screen_color_level")) restoreSettingValue("system", "screen_color_level", snap["screen_color_level"])
        runElevatedCommand("cmd color_display set-saturation 100 >/dev/null 2>&1")
    }

    fun applyTouchTuningElevated(
        mousePointerEnabled: Boolean,
        mousePointerLevel: Int,
        touchResponseEnabled: Boolean,
        touchResponseLevel: Int,
        edgeEnabled: Boolean,
        edgeLevel: Int
    ): Boolean {
        if (!hasPermission() && !hasVerifiedRootAccess()) return false
        val sb = StringBuilder()
        if (mousePointerEnabled) {
            val speed = when (mousePointerLevel.coerceIn(0, 2)) {
                0 -> -2
                1 -> 2
                else -> 6
            }
            sb.append("settings put system pointer_speed $speed >/dev/null 2>&1; ")
        }
        if (touchResponseEnabled) {
            val timeoutMs = when (touchResponseLevel.coerceIn(0, 2)) {
                0 -> 200
                1 -> 300
                else -> 450
            }
            sb.append("settings put secure long_press_timeout $timeoutMs >/dev/null 2>&1; ")
            sb.append("settings put secure multi_press_timeout $timeoutMs >/dev/null 2>&1; ")
            sb.append("settings put system haptic_feedback_enabled 0 >/dev/null 2>&1; ")
            sb.append("settings put system sound_effects_enabled 0 >/dev/null 2>&1; ")
        }
        if (edgeEnabled) {
            val scale = when (edgeLevel.coerceIn(0, 2)) {
                0 -> "0.5"
                1 -> "0.2"
                else -> "0.0"
            }
            sb.append("settings put secure back_gesture_inset_scale_left $scale >/dev/null 2>&1; ")
            sb.append("settings put secure back_gesture_inset_scale_right $scale >/dev/null 2>&1; ")
        }
        if (sb.isEmpty()) return false
        sb.append("echo OK")
        return runElevatedCommand(sb.toString())?.contains("OK") == true
    }

    fun restoreTouchTuningElevated(snap: Map<String, String>) {
        if (!hasPermission() && !hasVerifiedRootAccess()) return
        if (snap.containsKey("pointer_speed")) restoreSettingValue("system", "pointer_speed", snap["pointer_speed"])
        if (snap.containsKey("long_press_timeout")) restoreSettingValue("secure", "long_press_timeout", snap["long_press_timeout"])
        if (snap.containsKey("multi_press_timeout")) restoreSettingValue("secure", "multi_press_timeout", snap["multi_press_timeout"])
        if (snap.containsKey("haptic_feedback_enabled")) restoreSettingValue("system", "haptic_feedback_enabled", snap["haptic_feedback_enabled"])
        if (snap.containsKey("sound_effects_enabled")) restoreSettingValue("system", "sound_effects_enabled", snap["sound_effects_enabled"])
        if (snap.containsKey("back_left")) restoreSettingValue("secure", "back_gesture_inset_scale_left", snap["back_left"])
        if (snap.containsKey("back_right")) restoreSettingValue("secure", "back_gesture_inset_scale_right", snap["back_right"])
    }

    fun setRootKernelTouchBoost(enable: Boolean): Boolean {
        if (!hasVerifiedRootAccess()) return false
        val v = if (enable) "1" else "0"
        val cmd =
            "WROTE=0; " +
            "for p in " +
            "/sys/class/touch/touch_dev/bump_sample_rate " +
            "/sys/devices/virtual/touch/touch_dev/bump_sample_rate " +
            "/proc/touchpanel/game_switch_enable " +
            "/sys/devices/platform/goodix_ts.0/game_mode; do " +
            "  if [ -w \"\$p\" ]; then echo $v > \"\$p\" 2>/dev/null && WROTE=1; fi; " +
            "done; echo WROTE=\$WROTE"
        return runRootOnlyCommand(cmd)?.contains("WROTE=1") == true
    }
}
