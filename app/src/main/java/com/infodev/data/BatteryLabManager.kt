package com.infodev.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.infodev.R
import com.infodev.model.BatteryInfo
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

data class ChargeCurvePoint(
    val percent: Int,
    val powerW: Double,
    val currentMa: Int,
    val voltageV: Double,
    val tempC: Double,
    val timestampMs: Long
)

data class BatteryGuardConfig(
    val enabled: Boolean = false,
    val targetChargePercent: Int = 85,
    val maxTempAlertC: Double = 42.0,
    val soundAndVibeAlert: Boolean = true,
    val autoRootBypass: Boolean = false
)

data class BatteryLabSnapshot(
    val curvePoints: List<ChargeCurvePoint> = emptyList(),
    val peakPowerW: Double = 0.0,
    val avgPowerW: Double = 0.0,
    val minTempC: Double = 0.0,
    val maxTempC: Double = 0.0,
    val estimatedHealthPct: Int = -1,
    val screenOffDrainPerHour: Double = -1.0,
    val lastScreenOffMinutes: Int = 0,
    val totalSotMinutes: Int = 0,
    val autoBypassActive: Boolean = false
)

data class ChargerCableDetails(
    val plugLabel: String = "Không cắm sạc",
    val protocolName: String = "Chưa kết nối",
    val subProtocol: String = "",
    val negotiatedMaxVoltageV: Double = 0.0,
    val negotiatedMaxCurrentMa: Int = 0,
    val negotiatedMaxWattW: Double = 0.0,
    val livePowerW: Double = 0.0,
    val cableVerdict: String = "Cắm sạc để kiểm tra củ sạc & cáp"
)

object BatteryLabManager {
    private const val PREF_NAME = "infodev_battery_lab"
    private const val KEY_CURVE = "curve_points_json"
    private const val KEY_GUARD = "guard_config_json"
    private const val KEY_SCREEN = "screen_stats_json"
    private const val KEY_HEALTH = "health_est_json"
    private const val CHANNEL_ID = "infodev_battery_guard"

    private val lock = Any()
    @Volatile private var lastCurveRecordMs = 0L
    @Volatile private var targetAlertFired = false
    @Volatile private var tempAlertFired = false
    @Volatile private var autoBypassEngaged = false

    // --- Pure Testable Calculations ---

    fun estimateMinutesToFull(percent: Int, designMah: Int, currentMa: Int): Int {
        if (percent >= 100 || designMah <= 500) return 0
        val effMa = abs(currentMa)
        if (effMa < 100) return -1
        val remainingMah = designMah * ((100 - percent.coerceIn(0, 100)) / 100.0)
        // Taper factor accounts for CC-CV slowdown above 80%
        val taper = if (percent >= 80) 1.45 else 1.15
        return ((remainingMah / effMa) * 60.0 * taper).roundToInt().coerceIn(1, 1440)
    }

    fun computeDrainRatePerHour(startPct: Int, endPct: Int, durationMs: Long): Double {
        if (durationMs < 10 * 60 * 1000L) return -1.0
        val drop = (startPct - endPct).toDouble()
        if (drop < 0.0) return -1.0
        val hours = durationMs / 3_600_000.0
        return (drop / hours).coerceIn(0.0, 100.0)
    }

    private fun buildPdQcSub(
        rawUpper: String,
        maxVoltageV: Double,
        maxW: Double,
        defaultSub: String = ""
    ): String {
        val hasPps = rawUpper.contains("PPS") || (maxW >= 25.0 && maxVoltageV in 8.0..22.0)
        val hasPd = rawUpper.contains("PD")
        val hasQc = rawUpper.contains("QC") || rawUpper.contains("HVDCP")
        return when {
            hasPps && hasQc -> "USB-PD / PPS • QC"
            hasPps -> "USB-PD / PPS"
            hasPd && hasQc -> "USB-PD / QC"
            hasPd -> "USB-PD"
            hasQc -> "Quick Charge (QC)"
            else -> defaultSub
        }
    }

    fun classifyChargerProtocol(
        plugType: String,
        rawUsbType: String,
        maxVoltageV: Double,
        maxCurrentMa: Int,
        livePowerW: Double,
        batteryPercent: Int,
        deviceBrand: String = ""
    ): ChargerCableDetails {
        val absW = abs(livePowerW)
        val maxW = if (maxVoltageV > 0.0 && maxCurrentMa > 0) {
            maxVoltageV * (maxCurrentMa / 1000.0)
        } else 0.0
        val raw = rawUsbType.uppercase()
        val brand = deviceBrand.lowercase()

        if (plugType.isBlank() || plugType == "none") {
            return ChargerCableDetails(
                plugLabel = "Không cắm sạc",
                protocolName = "Chưa kết nối",
                subProtocol = "",
                livePowerW = 0.0,
                cableVerdict = "Cắm sạc để kiểm tra chuẩn sạc & cáp"
            )
        }

        val plugLabel = when (plugType) {
            "ac" -> "Củ sạc (Nguồn AC)"
            "usb" -> "Cổng USB (Máy tính / Hub)"
            "wireless" -> "Sạc không dây"
            "dock" -> "Đế sạc (Dock)"
            else -> plugType
        }

        val pdQcSub = buildPdQcSub(raw, maxVoltageV, maxW)

        val (protocol, subProtocol) = when {
            plugType == "wireless" && absW >= 12.0 -> "Sạc không dây nhanh" to "Qi Fast"
            plugType == "wireless" -> "Sạc không dây" to "Qi"

            // 1. Explicit protocol tokens from sysfs / OEM HAL
            raw.contains("UFCS") -> "UFCS" to (if (pdQcSub.isNotEmpty()) pdQcSub else "Universal Fast Charging")
            raw.contains("SUPERVOOC") || raw.contains("SVOOC") -> "SuperVOOC" to pdQcSub
            raw.contains("VOOC") || raw.contains("WARP") || raw.contains("DASH") -> "VOOC / Warp Charge" to pdQcSub
            raw.contains("FLASHCHARGE") || raw.contains("VIVO") || raw.contains("DUAL_ENGINE") -> "FlashCharge" to pdQcSub
            raw.contains("SCP") -> "SuperCharge (SCP)" to pdQcSub.ifEmpty { "Huawei / Honor SCP" }
            raw.contains("FCP") -> "Fast Charge (FCP)" to pdQcSub
            raw.contains("MIPPS") || raw.contains("MI_TURBO") || raw.contains("HYPERCHARGE") ->
                "HyperCharge (MiPPS)" to pdQcSub.ifEmpty { "USB-PD / PPS" }
            raw.contains("AFC") -> "Adaptive Fast Charge" to "Samsung AFC"
            raw.contains("PUMP_EXPRESS") || Regex("""\bPE\+?""").containsMatchIn(raw) ->
                "Pump Express (PE+)" to "MediaTek PE"

            // 2. Brand-aware + negotiated wattage inference when OEM sysfs is SELinux-blocked
            (brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco")) && (maxW >= 27.0 || absW >= 25.0) ->
                "HyperCharge (MiPPS)" to buildPdQcSub(raw, maxVoltageV, maxW, defaultSub = "USB-PD / PPS")
            (brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco")) && (maxW >= 18.0 || absW >= 15.0) ->
                "Mi Turbo Charge" to buildPdQcSub(raw, maxVoltageV, maxW, defaultSub = "USB-PD / QC")
            (brand.contains("oppo") || brand.contains("oneplus") || brand.contains("realme")) && (maxW >= 27.0 || absW >= 25.0) ->
                "SuperVOOC" to buildPdQcSub(raw, maxVoltageV, maxW, defaultSub = "USB-PD / PPS")
            (brand.contains("vivo") || brand.contains("iqoo")) && (maxW >= 27.0 || absW >= 25.0) ->
                "FlashCharge" to buildPdQcSub(raw, maxVoltageV, maxW, defaultSub = "USB-PD / PPS")
            (brand.contains("huawei") || brand.contains("honor")) && (maxW >= 22.0 || absW >= 20.0) ->
                "SuperCharge (SCP)" to buildPdQcSub(raw, maxVoltageV, maxW, defaultSub = "SCP / USB-PD")
            brand.contains("samsung") && (maxW >= 40.0 || absW >= 35.0) ->
                "Super Fast Charging 2.0" to "USB-PD / PPS"
            brand.contains("samsung") && (maxW >= 22.0 || absW >= 18.0) ->
                "Super Fast Charging" to "USB-PD / PPS"
            brand.contains("motorola") && (maxW >= 25.0 || absW >= 22.0) ->
                "TurboPower" to buildPdQcSub(raw, maxVoltageV, maxW, defaultSub = "USB-PD / PPS")

            // 3. Generic fallback
            raw.contains("PPS") || (maxW >= 25.0 && maxVoltageV in 8.0..22.0) ->
                "Sạc siêu nhanh" to "USB-PD / PPS"
            raw.contains("PD") -> "Sạc nhanh" to (if (raw.contains("QC") || raw.contains("HVDCP")) "USB-PD / QC" else "USB-PD")
            raw.contains("QC") || raw.contains("HVDCP") || maxW >= 18.0 ->
                "Sạc nhanh" to "Quick Charge (QC)"
            absW >= 14.0 -> "Sạc nhanh" to ""
            plugType == "usb" -> "USB tiêu chuẩn (5V)" to ""
            absW >= 7.5 -> "Sạc AC tiêu chuẩn" to ""
            else -> "Sạc chậm (5V)" to ""
        }

        val verdict = when {
            maxW >= 18.0 && absW < 8.0 && batteryPercent < 80 ->
                "Cảnh báo: Hỗ trợ ${String.format("%.0fW", maxW)} nhưng thực nạp ${String.format("%.1fW", absW)} — kiểm tra cáp/nhiệt độ"
            absW >= 40.0 -> "Cáp & củ sạc hoạt động tối ưu"
            absW >= 20.0 -> "Cáp & củ sạc đạt chuẩn sạc nhanh tốt"
            absW >= 10.0 -> "Ổn định (Sạc tiêu chuẩn)"
            batteryPercent >= 85 && absW > 0.5 -> "Đang giảm dòng bảo vệ pin (CV > 85%)"
            else -> "Tốc độ thấp — kiểm tra củ sạc hoặc cáp"
        }

        return ChargerCableDetails(
            plugLabel = plugLabel,
            protocolName = protocol,
            subProtocol = subProtocol,
            negotiatedMaxVoltageV = maxVoltageV,
            negotiatedMaxCurrentMa = maxCurrentMa,
            negotiatedMaxWattW = maxW,
            livePowerW = absW,
            cableVerdict = verdict
        )
    }

    // --- Guard Config Persistence ---

    fun loadGuardConfig(context: Context): BatteryGuardConfig {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_GUARD, null) ?: return BatteryGuardConfig()
        return runCatching {
            val o = JSONObject(raw)
            BatteryGuardConfig(
                enabled = o.optBoolean("enabled", false),
                targetChargePercent = o.optInt("targetPct", 85).coerceIn(60, 100),
                maxTempAlertC = o.optDouble("maxTempC", 42.0).coerceIn(36.0, 50.0),
                soundAndVibeAlert = o.optBoolean("soundVibe", true),
                autoRootBypass = o.optBoolean("autoRootBypass", false)
            )
        }.getOrElse { BatteryGuardConfig() }
    }

    fun saveGuardConfig(context: Context, cfg: BatteryGuardConfig) {
        val o = JSONObject().apply {
            put("enabled", cfg.enabled)
            put("targetPct", cfg.targetChargePercent.coerceIn(60, 100))
            put("maxTempC", cfg.maxTempAlertC.coerceIn(36.0, 50.0))
            put("soundVibe", cfg.soundAndVibeAlert)
            put("autoRootBypass", cfg.autoRootBypass)
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_GUARD, o.toString())
            .apply()
    }

    // --- Charging Curve & Health Tracking (#6, #7, #8) ---

    fun resetChargingCurve(context: Context) {
        synchronized(lock) {
            context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_CURVE)
                .apply()
            lastCurveRecordMs = 0L
        }
    }

    fun onScreenStateChanged(context: Context, screenOn: Boolean, currentPct: Int) {
        val now = System.currentTimeMillis()
        synchronized(lock) {
            val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            val o = runCatching { JSONObject(sp.getString(KEY_SCREEN, "{}") ?: "{}") }.getOrElse { JSONObject() }
            if (!screenOn) {
                val lastOnMs = o.optLong("lastOnMs", 0L)
                if (lastOnMs > 0L && now > lastOnMs) {
                    val deltaMin = ((now - lastOnMs) / 60_000L).toInt().coerceIn(0, 600)
                    o.put("totalSotMin", o.optInt("totalSotMin", 0) + deltaMin)
                }
                o.put("lastOffMs", now)
                o.put("lastOffPct", currentPct)
                o.put("lastOnMs", 0L)
            } else {
                val lastOffMs = o.optLong("lastOffMs", 0L)
                val lastOffPct = o.optInt("lastOffPct", -1)
                if (lastOffMs > 0L && lastOffPct >= 0 && now > lastOffMs) {
                    val durMs = now - lastOffMs
                    val rate = computeDrainRatePerHour(lastOffPct, currentPct, durMs)
                    if (rate >= 0.0) {
                        o.put("drainRatePerHr", rate)
                        o.put("lastOffMin", (durMs / 60_000L).toInt())
                    }
                }
                o.put("lastOnMs", now)
                o.put("lastOffMs", 0L)
            }
            sp.edit().putString(KEY_SCREEN, o.toString()).apply()
        }
    }

    fun onBatterySample(context: Context, bat: BatteryInfo) {
        val now = System.currentTimeMillis()
        // 1. Record charging curve point (#6)
        if (bat.isCharging && now - lastCurveRecordMs >= 5_000L) {
            synchronized(lock) {
                val points = loadCurvePointsLocked(context).toMutableList()
                val last = points.lastOrNull()
                if (last == null || last.percent != bat.percent || now - last.timestampMs >= 20_000L) {
                    points.add(
                        ChargeCurvePoint(
                            percent = bat.percent,
                            powerW = abs(bat.powerW),
                            currentMa = abs(bat.currentMa),
                            voltageV = bat.voltageV,
                            tempC = bat.temperatureC,
                            timestampMs = now
                        )
                    )
                    val trimmed = if (points.size > 120) points.takeLast(120) else points
                    saveCurvePointsLocked(context, trimmed)
                    lastCurveRecordMs = now
                }
            }
        }

        // 2. Track charge-counter delta for empirical health estimate (#7)
        updateHealthEstimate(context, bat)

        // 3. Battery Guard alerts & optional Root auto bypass (#8)
        val guard = loadGuardConfig(context)
        if (!bat.isCharging) {
            targetAlertFired = false
            tempAlertFired = false
            if (autoBypassEngaged && ShizukuHelper.hasVerifiedRootAccess()) {
                ShizukuHelper.setRootBypassCharging(false)
                autoBypassEngaged = false
            }
            return
        }

        if (guard.enabled) {
            if (bat.percent >= guard.targetChargePercent) {
                if (!targetAlertFired) {
                    targetAlertFired = true
                    postGuardAlert(
                        context,
                        title = "Pin đã đạt ${bat.percent}% (Mục tiêu ${guard.targetChargePercent}%)",
                        message = if (guard.autoRootBypass && ShizukuHelper.hasVerifiedRootAccess())
                            "Đang kích hoạt Sạc nhánh (Bypass Charging) để bảo vệ pin."
                        else
                            "Nên rút sạc để kéo dài tuổi thọ pin.",
                        soundAndVibe = guard.soundAndVibeAlert,
                        id = 3101
                    )
                }
                if (guard.autoRootBypass && !autoBypassEngaged && ShizukuHelper.hasVerifiedRootAccess()) {
                    if (ShizukuHelper.setRootBypassCharging(true)) {
                        autoBypassEngaged = true
                    }
                }
            } else if (autoBypassEngaged && bat.percent <= guard.targetChargePercent - 3 && ShizukuHelper.hasVerifiedRootAccess()) {
                ShizukuHelper.setRootBypassCharging(false)
                autoBypassEngaged = false
            }

            if (bat.temperatureC >= guard.maxTempAlertC && !tempAlertFired) {
                tempAlertFired = true
                postGuardAlert(
                    context,
                    title = "Cảnh báo pin nóng ${String.format("%.1f°C", bat.temperatureC)}",
                    message = "Nhiệt độ sạc vượt ngưỡng ${String.format("%.1f°C", guard.maxTempAlertC)}. Hãy giảm tải hoặc tháo ốp.",
                    soundAndVibe = guard.soundAndVibeAlert,
                    id = 3102
                )
            } else if (bat.temperatureC <= guard.maxTempAlertC - 2.0) {
                tempAlertFired = false
            }
        } else if (autoBypassEngaged && ShizukuHelper.hasVerifiedRootAccess()) {
            ShizukuHelper.setRootBypassCharging(false)
            autoBypassEngaged = false
        }
    }

    private fun updateHealthEstimate(context: Context, bat: BatteryInfo) {
        if (bat.designCapacityMah <= 500 || bat.chargeCounterMah <= 100) return
        synchronized(lock) {
            val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            val o = runCatching { JSONObject(sp.getString(KEY_HEALTH, "{}") ?: "{}") }.getOrElse { JSONObject() }
            if (bat.isCharging) {
                val startPct = o.optInt("startPct", -1)
                val startMah = o.optInt("startMah", -1)
                if (startPct < 0 || bat.percent < startPct) {
                    o.put("startPct", bat.percent)
                    o.put("startMah", bat.chargeCounterMah)
                } else if (bat.percent - startPct >= 15 && bat.chargeCounterMah > startMah) {
                    val deltaPct = bat.percent - startPct
                    val deltaMah = bat.chargeCounterMah - startMah
                    val estFullMah = (deltaMah * 100.0) / deltaPct
                    val empPct = ((estFullMah / bat.designCapacityMah) * 100.0).roundToInt().coerceIn(45, 100)
                    val blended = if (bat.healthPercent > 0) ((bat.healthPercent * 0.65) + (empPct * 0.35)).roundToInt() else empPct
                    o.put("estimatedPct", blended.coerceIn(45, 100))
                }
            } else {
                o.remove("startPct")
                o.remove("startMah")
            }
            sp.edit().putString(KEY_HEALTH, o.toString()).apply()
        }
    }

    fun getSnapshot(context: Context, bat: BatteryInfo): BatteryLabSnapshot {
        synchronized(lock) {
            val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            val points = loadCurvePointsLocked(context)
            val peakW = points.maxOfOrNull { it.powerW } ?: 0.0
            val avgW = if (points.isNotEmpty()) points.map { it.powerW }.average() else 0.0
            val minT = points.filter { it.tempC > 0 }.minOfOrNull { it.tempC } ?: 0.0
            val maxT = points.maxOfOrNull { it.tempC } ?: 0.0

            val screenObj = runCatching { JSONObject(sp.getString(KEY_SCREEN, "{}") ?: "{}") }.getOrElse { JSONObject() }
            val drainRate = screenObj.optDouble("drainRatePerHr", -1.0)
            val lastOffMin = screenObj.optInt("lastOffMin", 0)
            val sotMin = screenObj.optInt("totalSotMin", 0)

            val healthObj = runCatching { JSONObject(sp.getString(KEY_HEALTH, "{}") ?: "{}") }.getOrElse { JSONObject() }
            val empHealth = healthObj.optInt("estimatedPct", -1)
            val finalHealth = when {
                empHealth > 0 -> empHealth
                bat.healthPercent > 0 -> bat.healthPercent
                else -> -1
            }

            return BatteryLabSnapshot(
                curvePoints = points,
                peakPowerW = peakW,
                avgPowerW = avgW,
                minTempC = minT,
                maxTempC = maxT,
                estimatedHealthPct = finalHealth,
                screenOffDrainPerHour = drainRate,
                lastScreenOffMinutes = lastOffMin,
                totalSotMinutes = sotMin,
                autoBypassActive = autoBypassEngaged
            )
        }
    }

    private fun loadCurvePointsLocked(context: Context): List<ChargeCurvePoint> {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CURVE, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        ChargeCurvePoint(
                            percent = o.optInt("p"),
                            powerW = o.optDouble("w"),
                            currentMa = o.optInt("ma"),
                            voltageV = o.optDouble("v"),
                            tempC = o.optDouble("t"),
                            timestampMs = o.optLong("ts")
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun saveCurvePointsLocked(context: Context, points: List<ChargeCurvePoint>) {
        val arr = JSONArray()
        points.forEach { pt ->
            arr.put(
                JSONObject().apply {
                    put("p", pt.percent)
                    put("w", pt.powerW)
                    put("ma", pt.currentMa)
                    put("v", pt.voltageV)
                    put("t", pt.tempC)
                    put("ts", pt.timestampMs)
                }
            )
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CURVE, arr.toString())
            .apply()
    }

    private fun postGuardAlert(
        context: Context,
        title: String,
        message: String,
        soundAndVibe: Boolean,
        id: Int
    ) {
        if (soundAndVibe) {
            runCatching {
                val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
                tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 350)
            }
            runCatching {
                val v: Vibrator = if (Build.VERSION.SDK_INT >= 31) {
                    (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                }
                v.vibrate(VibrationEffect.createOneShot(300, 220))
            }
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(CHANNEL_ID, "Bảo vệ Pin InfoDev", NotificationManager.IMPORTANCE_HIGH)
            nm.createNotificationChannel(ch)
            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build()
            nm.notify(id, notif)
        }
    }
}
