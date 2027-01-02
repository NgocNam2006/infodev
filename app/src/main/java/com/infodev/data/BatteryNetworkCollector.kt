package com.infodev.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.infodev.model.BatteryInfo
import com.infodev.model.NetworkInfo
import com.infodev.model.SimInfo
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.NetworkInterface
import kotlin.math.abs

object BatteryNetworkCollector {

    @Volatile
    private var peakChargePowerW: Double = 0.0
    @Volatile
    private var peakChargeCurrentMa: Int = 0

    fun collectBattery(
        context: Context,
        elevatedChargeFullMah: Int? = null,
        elevatedDesignMah: Int? = null,
        elevatedCycleCount: Int? = null,
        elevatedChargerMap: Map<String, String> = emptyMap()
    ): BatteryInfo {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val percent = if (level >= 0 && scale > 0) (level * 100) / scale else 0

        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
            ?: BatteryManager.BATTERY_STATUS_UNKNOWN
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val statusText = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Đang sạc"
            BatteryManager.BATTERY_STATUS_FULL -> "Đã đầy"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Đang xả"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Không sạc"
            else -> "Không xác định"
        }

        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = tempTenths / 10.0

        val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val voltageV = voltageMv / 1000.0

        val currentUa = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val currentMa = if (abs(currentUa) > 10000) currentUa / 1000 else currentUa
        val powerW = voltageV * (currentMa / 1000.0)

        val tech = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "Li-poly"
        val health = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD)
        val healthText = when (health) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Tốt"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Quá nhiệt"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Hỏng"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Quá áp"
            BatteryManager.BATTERY_HEALTH_COLD -> "Quá lạnh"
            else -> "Bình thường"
        }

        val chargeCounterUah = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        val chargeCounterMah = if (chargeCounterUah > 0) chargeCounterUah / 1000 else 0

        val sysfsFull = readSysfsMah("/sys/class/power_supply/battery/charge_full")
        val sysfsDesign = readSysfsMah("/sys/class/power_supply/battery/charge_full_design")
        val sysfsCycle = runCatching {
            java.io.File("/sys/class/power_supply/battery/cycle_count").readText().trim().toIntOrNull()
        }.getOrNull()

        val designCapacityMah = elevatedDesignMah ?: sysfsDesign ?: readDesignCapacityMah(context)
        val chargeFullMah = elevatedChargeFullMah ?: sysfsFull ?: 0

        val healthPercent = if (chargeFullMah > 500 && designCapacityMah > 500) {
            ((chargeFullMah * 100.0) / designCapacityMah).toInt().coerceIn(1, 100)
        } else {
            -1
        }

        val intentCycle = if (Build.VERSION.SDK_INT >= 34) {
            intent?.getIntExtra("android.os.extra.CYCLE_COUNT", -1) ?: -1
        } else -1
        val cycleCount = when {
            intentCycle >= 0 -> intentCycle
            elevatedCycleCount != null && elevatedCycleCount >= 0 -> elevatedCycleCount
            sysfsCycle != null && sysfsCycle >= 0 -> sysfsCycle
            else -> -1
        }

        val absW = abs(powerW)
        val absMa = abs(currentMa)
        if (isCharging) {
            if (absW > peakChargePowerW) peakChargePowerW = absW
            if (absMa > peakChargeCurrentMa) peakChargeCurrentMa = absMa
        } else {
            peakChargePowerW = 0.0
            peakChargeCurrentMa = 0
        }

        val chargingProtocol = if (isCharging) {
            when {
                absW >= 45.0 -> "Siêu sạc nhanh (HyperCharge / Turbo)"
                absW >= 25.0 -> "Sạc nhanh công suất cao (PD / QC)"
                absW >= 14.0 -> "Sạc nhanh (Fast Charge)"
                absW >= 7.5 -> "Sạc tiêu chuẩn"
                absW > 0.5 -> "Sạc chậm (Kiểm tra cáp / củ sạc)"
                else -> "Đang ổn định dòng"
            }
        } else ""

        val thermalWarning = when {
            tempC >= 45.0 -> "Cảnh báo quá nhiệt nghiêm trọng (${String.format("%.1f", tempC)}°C)"
            tempC >= 42.0 -> "Cảnh báo pin nóng (${String.format("%.1f", tempC)}°C)"
            else -> ""
        }

        val pluggedExtra = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val plugType = when {
            (pluggedExtra and BatteryManager.BATTERY_PLUGGED_AC) != 0 -> "ac"
            (pluggedExtra and BatteryManager.BATTERY_PLUGGED_USB) != 0 -> "usb"
            (pluggedExtra and BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0 -> "wireless"
            Build.VERSION.SDK_INT >= 17 && (pluggedExtra and BatteryManager.BATTERY_PLUGGED_DOCK) != 0 -> "dock"
            elevatedChargerMap["ac_powered"] == "true" -> "ac"
            elevatedChargerMap["wireless_powered"] == "true" -> "wireless"
            elevatedChargerMap["usb_powered"] == "true" -> "usb"
            else -> "none"
        }

        val intentMaxCurUa = intent?.getIntExtra("max_charging_current", 0) ?: 0
        val intentMaxVolUv = intent?.getIntExtra("max_charging_voltage", 0) ?: 0
        val mapMaxCurUa = elevatedChargerMap["max_current_ua"]?.toIntOrNull()
            ?: elevatedChargerMap["usb_current_max"]?.toIntOrNull()
            ?: 0
        val mapMaxVolUv = elevatedChargerMap["max_voltage_uv"]?.toIntOrNull()
            ?: elevatedChargerMap["usb_voltage_max"]?.toIntOrNull()
            ?: 0
        val rawMaxCur = if (mapMaxCurUa > intentMaxCurUa) mapMaxCurUa else intentMaxCurUa
        val rawMaxVol = if (mapMaxVolUv > intentMaxVolUv) mapMaxVolUv else intentMaxVolUv
        val negotiatedMaxCurrentMa = when {
            rawMaxCur > 10_000 -> rawMaxCur / 1000
            rawMaxCur > 0 -> rawMaxCur
            else -> 0
        }
        val negotiatedMaxVoltageV = when {
            rawMaxVol > 100_000 -> rawMaxVol / 1_000_000.0
            rawMaxVol > 1_000 -> rawMaxVol / 1_000.0
            rawMaxVol > 0 -> rawMaxVol.toDouble()
            else -> 0.0
        }
        val rawUsbType = buildString {
            elevatedChargerMap["qcom_real_type"]?.let { append(it).append(' ') }
            elevatedChargerMap["oem_charger_type"]?.let { append(it).append(' ') }
            elevatedChargerMap["usb_real_type"]?.let { append(it).append(' ') }
            elevatedChargerMap["usb_usb_type"]?.let { append(it).append(' ') }
            elevatedChargerMap["usb_type"]?.let { append(it).append(' ') }
            elevatedChargerMap["usb_adapter_type"]?.let { append(it).append(' ') }
            elevatedChargerMap["usb_fastcharge_mode"]?.let { if (it != "0") append("FASTCHARGE_").append(it).append(' ') }
            elevatedChargerMap["usb_ufcs_active"]?.let { if (it != "0" && it.isNotBlank()) append("UFCS ") }
            elevatedChargerMap["usb_voocchg_ing"]?.let { if (it != "0" && it.isNotBlank()) append("VOOC ") }
            elevatedChargerMap["usb_quick_charge_type"]?.let { if (it != "0") append("QC").append(it).append(' ') }
            if (elevatedChargerMap["usb_pd_active"]?.let { it != "0" && it.isNotBlank() } == true ||
                elevatedChargerMap["usb_pd_verifed"]?.let { it != "0" && it.isNotBlank() } == true ||
                elevatedChargerMap["usb_pd_verified"]?.let { it != "0" && it.isNotBlank() } == true
            ) append("PD ")
            if (elevatedChargerMap["usb_pps_active"]?.let { it != "0" && it.isNotBlank() } == true) append("PPS ")
            elevatedChargerMap["bat_charge_type"]?.let { append(it) }
        }.trim()

        return BatteryInfo(
            percent = percent,
            statusText = statusText,
            isCharging = isCharging,
            temperatureC = tempC,
            voltageV = voltageV,
            currentMa = currentMa,
            powerW = powerW,
            technology = tech,
            healthText = healthText,
            designCapacityMah = designCapacityMah,
            chargeCounterMah = chargeCounterMah,
            cycleCount = cycleCount,
            chargeFullMah = chargeFullMah,
            healthPercent = healthPercent,
            chargingProtocol = chargingProtocol,
            peakChargePowerW = peakChargePowerW,
            peakChargeCurrentMa = peakChargeCurrentMa,
            thermalWarning = thermalWarning,
            plugType = plugType,
            negotiatedMaxCurrentMa = negotiatedMaxCurrentMa,
            negotiatedMaxVoltageV = negotiatedMaxVoltageV,
            rawUsbType = rawUsbType
        )
    }

    private fun readSysfsMah(path: String): Int? {
        val raw = runCatching { java.io.File(path).readText().trim().toLongOrNull() }.getOrNull() ?: return null
        val mah = if (raw > 100_000L) (raw / 1000L).toInt() else raw.toInt()
        return mah.takeIf { it > 500 }
    }

    private fun readDesignCapacityMah(context: Context): Int {
        return try {
            val powerProfileClass = Class.forName("com.android.internal.os.PowerProfile")
            val constructor = powerProfileClass.getConstructor(Context::class.java)
            val profile = constructor.newInstance(context)
            val method = powerProfileClass.getMethod("getBatteryCapacity")
            (method.invoke(profile) as? Double)?.toInt() ?: 0
        } catch (_: Exception) {
            0
        }
    }

    @Suppress("DEPRECATION")
    fun collectNetwork(context: Context): NetworkInfo {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager

        val activeNet = cm.activeNetwork
        val caps = cm.getNetworkCapabilities(activeNet)
        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val isCell = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true

        val activeType = when {
            isWifi -> "Wi-Fi"
            isCell -> "Di động"
            else -> "Không kết nối"
        }

        val wifiInfo = wm.connectionInfo
        val rssi = wifiInfo?.rssi ?: -127
        val signalPct = if (rssi > -120) WifiManager.calculateSignalLevel(rssi, 100) else 0
        val freq = wifiInfo?.frequency ?: 0
        val channel = freqToChannel(freq)
        val wifiStd = if (Build.VERSION.SDK_INT >= 30) {
            when (wifiInfo?.wifiStandard) {
                4 -> "Wireless N (802.11n)"
                5 -> "Wi-Fi 5 (802.11ac)"
                6 -> "Wi-Fi 6 (802.11ax)"
                7 -> "Wi-Fi 7 (802.11be)"
                else -> "802.11"
            }
        } else "802.11"

        val linkProps = cm.getLinkProperties(activeNet)
        val dnsList = linkProps?.dnsServers?.mapNotNull { it.hostAddress } ?: emptyList()
        val gateway = linkProps?.routes?.firstOrNull { it.isDefaultRoute }?.gateway?.hostAddress ?: ""

        var ipv4 = ""
        var ipv6 = ""
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val intf = interfaces.nextElement()
                if (!intf.isUp || intf.isLoopback) continue
                val addrs = intf.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && ipv4.isEmpty()) {
                        ipv4 = addr.hostAddress ?: ""
                    } else if (addr is Inet6Address && !addr.isLinkLocalAddress && ipv6.isEmpty()) {
                        ipv6 = addr.hostAddress ?: ""
                    }
                }
            }
        } catch (_: Exception) {
        }

        val hasLoc = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val ssid = if (hasLoc && wifiInfo?.ssid != null && wifiInfo.ssid != "<unknown ssid>") {
            wifiInfo.ssid.removeSurrounding("\"")
        } else "Cần quyền vị trí"

        val simList = mutableListOf<SimInfo>()
        val hasPhone = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
        if (hasPhone && Build.VERSION.SDK_INT >= 22) {
            try {
                val sm = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as SubscriptionManager
                val subs = sm.activeSubscriptionInfoList ?: emptyList()
                for (sub in subs) {
                    simList.add(
                        SimInfo(
                            slot = sub.simSlotIndex + 1,
                            state = "Sẵn sàng",
                            carrier = sub.carrierName?.toString() ?: "Không xác định",
                            mccMnc = "${sub.mccString ?: ""}${sub.mncString ?: ""}",
                            country = sub.countryIso?.uppercase() ?: "",
                            roaming = tm.isNetworkRoaming,
                            networkType = if (isCell) "LTE / 5G" else "Sẵn sàng"
                        )
                    )
                }
            } catch (_: Exception) {
            }
        }

        return NetworkInfo(
            activeType = activeType,
            isWifiConnected = isWifi,
            wifiSpeedMbps = wifiInfo?.linkSpeed?.coerceAtLeast(0) ?: 0,
            wifiSignalPercent = signalPct,
            wifiDbm = if (rssi > -120) rssi else 0,
            wifiSsid = ssid,
            wifiBssid = if (hasLoc) wifiInfo?.bssid ?: "<Ẩn>" else "Cần quyền vị trí",
            wifiFreqMhz = freq,
            wifiChannel = channel,
            wifiStandard = wifiStd,
            wifiIpv4 = ipv4,
            wifiIpv6 = ipv6,
            wifiGateway = gateway,
            wifiNetmask = if (isWifi) "255.255.255.0" else "",
            wifiDns = dnsList,
            wifi5GhzSupported = wm.is5GHzBandSupported,
            wifi6GhzSupported = if (Build.VERSION.SDK_INT >= 30) wm.is6GHzBandSupported else false,
            wifiDirectSupported = context.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT),
            wifiAwareSupported = if (Build.VERSION.SDK_INT >= 26) context.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI_AWARE) else false,
            isDualSim = tm.phoneCount > 1,
            phoneType = if (tm.phoneType == TelephonyManager.PHONE_TYPE_CDMA) "CDMA" else "GSM",
            mobileConnected = isCell,
            mobileInterface = linkProps?.interfaceName ?: "",
            mobileIp = if (isCell) ipv4 else "",
            simList = simList
        )
    }

    private fun freqToChannel(freq: Int): Int = when {
        freq == 2484 -> 14
        freq in 2412..2472 -> (freq - 2412) / 5 + 1
        freq in 5180..5825 -> (freq - 5000) / 5
        freq in 5955..7115 -> (freq - 5950) / 5
        else -> 0
    }
}
