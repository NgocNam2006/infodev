package com.deviceinfo.thongtinthietbi.data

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
import com.deviceinfo.thongtinthietbi.model.BatteryInfo
import com.deviceinfo.thongtinthietbi.model.NetworkInfo
import com.deviceinfo.thongtinthietbi.model.SimInfo
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.NetworkInterface
import kotlin.math.abs

object BatteryNetworkCollector {

    fun collectBattery(context: Context): BatteryInfo {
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
        val designCapacityMah = readDesignCapacityMah(context)

        val cycleCount = if (Build.VERSION.SDK_INT >= 34) {
            intent?.getIntExtra("android.os.extra.CYCLE_COUNT", -1) ?: -1
        } else -1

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
            cycleCount = cycleCount
        )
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
