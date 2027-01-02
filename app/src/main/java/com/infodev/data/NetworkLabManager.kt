package com.infodev.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Build
import android.telephony.CellIdentityLte
import android.telephony.CellIdentityNr
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.roundToInt

data class GameServerTarget(
    val name: String,
    val region: String,
    val host: String,
    val port: Int = 443
)

data class GameServerPing(
    val name: String,
    val region: String,
    val host: String,
    val avgMs: Int,
    val minMs: Int,
    val maxMs: Int,
    val jitterMs: Int,
    val lossPercent: Int,
    val grade: String
)

data class WifiApEntry(
    val ssid: String,
    val bssid: String,
    val freqMhz: Int,
    val channel: Int,
    val band: String,
    val widthMhz: Int,
    val rssiDbm: Int,
    val standard: String,
    val isConnected: Boolean
)

data class WifiScanAnalysis(
    val aps: List<WifiApEntry> = emptyList(),
    val best24Channel: Int = 1,
    val best5Channel: Int = 36,
    val permissionMissing: Boolean = false
)

data class CellSignalDetails(
    val techLabel: String = "Không xác định",
    val bandLabel: String = "--",
    val pci: Int = -1,
    val arfcn: Int = -1,
    val rsrpDbm: Int = -140,
    val rsrqDb: Int = -20,
    val sinrDb: Int = -99,
    val quality: String = "Chưa có dữ liệu",
    val permissionMissing: Boolean = false
)

data class FirewallConfig(
    val enabled: Boolean = false,
    val whitelistChatApps: Boolean = true,
    val blockedPackages: Set<String> = emptySet()
)

data class SpeedBufferbloatResult(
    val idlePingMs: Int = -1,
    val loadedPingMs: Int = -1,
    val bloatDeltaMs: Int = 0,
    val downloadMbps: Double = 0.0,
    val uploadMbps: Double = 0.0,
    val grade: String = "--",
    val error: String = ""
)

object NetworkLabManager {
    private const val PREF_NAME = "infodev_network_lab"
    private const val KEY_FW = "firewall_config_json"

    val defaultChatWhitelist = listOf(
        "com.zing.zalo",
        "com.facebook.orca",
        "com.discord",
        "org.telegram.messenger"
    )

    val defaultGameServers = listOf(
        GameServerTarget("Garena VN (LQ / DF)", "VN / SEA", "103.28.54.16", 443),
        GameServerTarget("Riot Games (Tốc Chiến)", "SEA / SG", "104.18.10.207", 443),
        GameServerTarget("PUBG Mobile", "Asia", "49.51.132.100", 443),
        GameServerTarget("Genshin Impact", "Asia / JP", "47.90.135.75", 443),
        GameServerTarget("Mobile Legends", "SEA", "103.133.24.10", 443),
        GameServerTarget("Cloudflare Edge", "Anycast", "1.1.1.1", 443),
        GameServerTarget("Google Edge", "Anycast", "8.8.8.8", 443)
    )

    // --- Pure Testable Helpers ---

    fun gradePingMs(avgMs: Int, lossPercent: Int): String {
        return when {
            avgMs < 0 || lossPercent >= 50 -> "Mất gói"
            lossPercent >= 15 -> "Lag"
            avgMs <= 30 && lossPercent == 0 -> "Xuất sắc"
            avgMs <= 55 && lossPercent <= 5 -> "Tốt"
            avgMs <= 95 -> "Trung bình"
            else -> "Cao"
        }
    }

    fun recommendBestWifiChannel(channelsWithRssi: List<Pair<Int, Int>>, band: String): Int {
        val candidates = if (band == "5") listOf(36, 40, 44, 48, 149, 153, 157, 161) else listOf(1, 6, 11)
        var bestCh = candidates.first()
        var bestScore = Double.MAX_VALUE
        for (ch in candidates) {
            var score = 0.0
            for ((otherCh, rssi) in channelsWithRssi) {
                val dist = abs(ch - otherCh)
                val overlap = if (band == "5") {
                    if (dist == 0) 1.0 else if (dist <= 4) 0.35 else 0.0
                } else {
                    when {
                        dist == 0 -> 1.0
                        dist < 5 -> (5 - dist) / 5.0
                        else -> 0.0
                    }
                }
                if (overlap > 0.0) {
                    val weight = (rssi + 100).coerceIn(5, 80).toDouble()
                    score += overlap * weight
                }
            }
            if (score < bestScore) {
                bestScore = score
                bestCh = ch
            }
        }
        return bestCh
    }

    fun earfcnToLteBand(earfcn: Int): String = when (earfcn) {
        in 0..599 -> "B1 (2100 MHz)"
        in 1200..1949 -> "B3 (1800 MHz)"
        in 2750..3449 -> "B7 (2600 MHz)"
        in 3450..3799 -> "B8 (900 MHz)"
        in 6150..6449 -> "B20 (800 MHz)"
        in 9210..9659 -> "B28 (700 MHz)"
        in 38650..39649 -> "B40 (2300 MHz)"
        in 39650..41589 -> "B41 (2500 MHz)"
        else -> if (earfcn > 0) "EARFCN $earfcn" else "--"
    }

    fun nrarfcnToNrBand(nrarfcn: Int): String = when (nrarfcn) {
        in 422000..434000 -> "n1 (2100 MHz)"
        in 361000..376000 -> "n3 (1800 MHz)"
        in 151600..160600 -> "n28 (700 MHz)"
        in 499200..537999 -> "n41 (2500 MHz)"
        in 620000..653333 -> "n78 (3500 MHz)"
        in 653334..680000 -> "n77 (3700 MHz)"
        in 693334..733333 -> "n79 (4700 MHz)"
        else -> if (nrarfcn > 0) "NR $nrarfcn" else "--"
    }

    fun gradeBufferbloat(idleMs: Int, loadedMs: Int): String {
        if (idleMs < 0 || loadedMs < 0) return "--"
        val delta = (loadedMs - idleMs).coerceAtLeast(0)
        return when {
            delta < 5 -> "A+"
            delta < 30 -> "A"
            delta < 60 -> "B"
            delta < 200 -> "C"
            delta < 400 -> "D"
            else -> "F"
        }
    }

    // --- #11 Game Server Radar ---

    fun runGameServerRadar(onProgress: (List<GameServerPing>) -> Unit): List<GameServerPing> {
        val results = mutableListOf<GameServerPing>()
        for (target in defaultGameServers) {
            val r = ShizukuHelper.measureTcpPing(target.host, target.name, target.port, samples = 6)
            results.add(
                GameServerPing(
                    name = target.name,
                    region = target.region,
                    host = target.host,
                    avgMs = r.avgMs,
                    minMs = r.minMs,
                    maxMs = r.maxMs,
                    jitterMs = r.jitterMs,
                    lossPercent = r.lossPercent,
                    grade = gradePingMs(r.avgMs, r.lossPercent)
                )
            )
            onProgress(results.toList())
        }
        return results
    }

    // --- #12 Wi-Fi Analyzer ---

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun scanNearbyWifi(context: Context, connectedBssid: String = ""): WifiScanAnalysis {
        val hasLoc = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasLoc) return WifiScanAnalysis(permissionMissing = true)
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            ?: return WifiScanAnalysis()
        runCatching { wm.startScan() }
        val rawList = runCatching { wm.scanResults }.getOrNull().orEmpty()
        val entries = rawList.mapNotNull { sr ->
            val ch = freqToChannel(sr.frequency)
            if (ch <= 0) return@mapNotNull null
            val band = when {
                sr.frequency in 2400..2500 -> "2.4"
                sr.frequency in 5000..5900 -> "5"
                sr.frequency in 5925..7125 -> "6"
                else -> "2.4"
            }
            val widthMhz = when (sr.channelWidth) {
                ScanResult.CHANNEL_WIDTH_40MHZ -> 40
                ScanResult.CHANNEL_WIDTH_80MHZ -> 80
                ScanResult.CHANNEL_WIDTH_160MHZ -> 160
                ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> 160
                else -> 20
            }
            val std = if (Build.VERSION.SDK_INT >= 30) {
                when (sr.wifiStandard) {
                    7 -> "Wi-Fi 7"
                    6 -> "Wi-Fi 6"
                    5 -> "Wi-Fi 5"
                    4 -> "Wi-Fi 4"
                    else -> "802.11"
                }
            } else "802.11"
            val ssid = sr.SSID?.takeIf { it.isNotBlank() } ?: "<Ẩn SSID>"
            WifiApEntry(
                ssid = ssid,
                bssid = sr.BSSID.orEmpty(),
                freqMhz = sr.frequency,
                channel = ch,
                band = band,
                widthMhz = widthMhz,
                rssiDbm = sr.level,
                standard = std,
                isConnected = connectedBssid.isNotEmpty() && sr.BSSID.equals(connectedBssid, ignoreCase = true)
            )
        }.sortedByDescending { it.rssiDbm }

        val ch24 = entries.filter { it.band == "2.4" }.map { it.channel to it.rssiDbm }
        val ch5 = entries.filter { it.band == "5" }.map { it.channel to it.rssiDbm }
        return WifiScanAnalysis(
            aps = entries,
            best24Channel = recommendBestWifiChannel(ch24, "2.4"),
            best5Channel = recommendBestWifiChannel(ch5, "5"),
            permissionMissing = false
        )
    }

    private fun freqToChannel(freq: Int): Int = when {
        freq == 2484 -> 14
        freq in 2412..2472 -> (freq - 2412) / 5 + 1
        freq in 5180..5825 -> (freq - 5000) / 5
        freq in 5955..7115 -> (freq - 5950) / 5
        else -> 0
    }

    // --- #13 4G LTE / 5G NR Cell Signal Analyzer ---

    @SuppressLint("MissingPermission")
    fun collectCellSignalDetails(context: Context): CellSignalDetails {
        val hasLoc = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasPhone = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
        if (!hasLoc || !hasPhone) return CellSignalDetails(permissionMissing = true)

        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            ?: return CellSignalDetails()
        val cells = runCatching { tm.allCellInfo }.getOrNull().orEmpty()
        val registered = cells.filter { it.isRegistered }.ifEmpty { cells }

        if (Build.VERSION.SDK_INT >= 29) {
            val nr = registered.filterIsInstance<CellInfoNr>().firstOrNull()
            if (nr != null) {
                val id = nr.cellIdentity as? CellIdentityNr
                val sig = nr.cellSignalStrength as? CellSignalStrengthNr
                val rsrp = sig?.ssRsrp?.takeIf { it != Int.MAX_VALUE } ?: -140
                val rsrq = sig?.ssRsrq?.takeIf { it != Int.MAX_VALUE } ?: -20
                val sinr = sig?.ssSinr?.takeIf { it != Int.MAX_VALUE } ?: -99
                val arfcn = id?.nrarfcn?.takeIf { it != Int.MAX_VALUE } ?: -1
                val pci = id?.pci?.takeIf { it != Int.MAX_VALUE } ?: -1
                return CellSignalDetails(
                    techLabel = "5G NR",
                    bandLabel = nrarfcnToNrBand(arfcn),
                    pci = pci,
                    arfcn = arfcn,
                    rsrpDbm = rsrp,
                    rsrqDb = rsrq,
                    sinrDb = sinr,
                    quality = signalQualityLabel(rsrp)
                )
            }
        }

        val lte = registered.filterIsInstance<CellInfoLte>().firstOrNull()
        if (lte != null) {
            val id: CellIdentityLte = lte.cellIdentity
            val sig: CellSignalStrengthLte = lte.cellSignalStrength
            val rsrp = sig.rsrp.takeIf { it != Int.MAX_VALUE } ?: -140
            val rsrq = sig.rsrq.takeIf { it != Int.MAX_VALUE } ?: -20
            val sinr = sig.rssnr.takeIf { it != Int.MAX_VALUE } ?: -99
            val arfcn = id.earfcn.takeIf { it != Int.MAX_VALUE } ?: -1
            val pci = id.pci.takeIf { it != Int.MAX_VALUE } ?: -1
            return CellSignalDetails(
                techLabel = "4G LTE",
                bandLabel = earfcnToLteBand(arfcn),
                pci = pci,
                arfcn = arfcn,
                rsrpDbm = rsrp,
                rsrqDb = rsrq,
                sinrDb = sinr,
                quality = signalQualityLabel(rsrp)
            )
        }
        return CellSignalDetails(techLabel = "Không có tín hiệu LTE/5G")
    }

    private fun signalQualityLabel(rsrpDbm: Int): String = when {
        rsrpDbm > -85 -> "Rất mạnh"
        rsrpDbm > -95 -> "Tốt"
        rsrpDbm > -108 -> "Trung bình"
        rsrpDbm > -125 -> "Yếu"
        else -> "Chưa có dữ liệu"
    }

    // --- #14 Per-App NetPolicy Firewall Config ---

    fun loadFirewallConfig(context: Context): FirewallConfig {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_FW, null) ?: return FirewallConfig()
        return runCatching {
            val o = JSONObject(raw)
            val arr = o.optJSONArray("blocked") ?: JSONArray()
            val set = mutableSetOf<String>()
            for (i in 0 until arr.length()) {
                val p = arr.optString(i)
                if (p.isNotBlank()) set.add(p)
            }
            FirewallConfig(
                enabled = o.optBoolean("enabled", false),
                whitelistChatApps = o.optBoolean("wlChat", true),
                blockedPackages = set
            )
        }.getOrElse { FirewallConfig() }
    }

    fun saveFirewallConfig(context: Context, cfg: FirewallConfig) {
        val arr = JSONArray()
        cfg.blockedPackages.forEach { arr.put(it) }
        val o = JSONObject().apply {
            put("enabled", cfg.enabled)
            put("wlChat", cfg.whitelistChatApps)
            put("blocked", arr)
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FW, o.toString())
            .apply()
    }

    fun applyGamingFirewall(context: Context, gamePackages: Set<String>, cfg: FirewallConfig): Boolean {
        val white = gamePackages.toMutableList()
        if (cfg.whitelistChatApps) white.addAll(defaultChatWhitelist)
        val ok = ShizukuHelper.setPerAppBackgroundNetPolicy(
            enableGlobalRestrict = true,
            whitelistPackages = white,
            blacklistPackages = cfg.blockedPackages.toList()
        )
        if (ok) saveFirewallConfig(context, cfg.copy(enabled = true))
        return ok
    }

    fun disableGamingFirewall(context: Context, cfg: FirewallConfig): Boolean {
        val ok = ShizukuHelper.resetPerAppBackgroundNetPolicy(cfg.blockedPackages.toList())
        saveFirewallConfig(context, cfg.copy(enabled = false))
        return ok
    }

    // --- #15 Speed & Bufferbloat Test ---

    fun runSpeedAndBufferbloatTest(
        onStage: (String, Float) -> Unit,
        stopFlag: AtomicBoolean
    ): SpeedBufferbloatResult {
        try {
            onStage("Đo ping nghỉ (8 mẫu)...", 0.14f)
            val idle = ShizukuHelper.measureTcpPing("1.1.1.1", "CF", 443, samples = 8)
            val idleMs = idle.avgMs
            if (idleMs < 0) {
                return SpeedBufferbloatResult(error = "Không có kết nối Internet để đo.")
            }

            // Loaded ping collector running alongside DL/UL
            val loadedSamples = Collections.synchronizedList(mutableListOf<Int>())
            val pingRunning = AtomicBoolean(true)
            val pingThread = Thread {
                while (pingRunning.get() && !stopFlag.get() && !Thread.currentThread().isInterrupted) {
                    val t0 = System.nanoTime()
                    val ok = runCatching {
                        Socket().use { it.connect(InetSocketAddress("1.1.1.1", 443), 1200) }
                        true
                    }.getOrDefault(false)
                    if (ok) {
                        val ms = ((System.nanoTime() - t0) / 1_000_000L).toInt().coerceAtLeast(1)
                        loadedSamples.add(ms)
                    }
                    runCatching { Thread.sleep(160L) }
                }
            }.apply { start() }

            var dlMbps = 0.0
            var ulMbps = 0.0
            try {
                // Download 8 MB
                onStage("Đang tải xuống 8 MB + đo ping tải...", 0.42f)
                val dlUrls = listOf(
                    "https://speed.cloudflare.com/__down?bytes=8000000",
                    "https://proof.ovh.net/files/10Mb.dat"
                )
                for (u in dlUrls) {
                    if (stopFlag.get()) break
                    val got = runCatching {
                        val conn = (URL(u).openConnection() as HttpURLConnection).apply {
                            connectTimeout = 5000
                            readTimeout = 10000
                            requestMethod = "GET"
                        }
                        val buf = ByteArray(32 * 1024)
                        val t0 = System.nanoTime()
                        var bytes = 0L
                        BufferedInputStream(conn.inputStream).use { ins ->
                            while (!stopFlag.get() && bytes < 8_000_000L) {
                                val n = ins.read(buf)
                                if (n <= 0) break
                                bytes += n
                            }
                        }
                        conn.disconnect()
                        val dtSec = ((System.nanoTime() - t0) / 1_000_000_000.0).coerceAtLeast(0.05)
                        if (bytes > 200_000L) (bytes * 8.0) / (dtSec * 1_000_000.0) else 0.0
                    }.getOrDefault(0.0)
                    if (got > 0.1) {
                        dlMbps = got
                        break
                    }
                }

                // Upload 1.5 MB
                if (!stopFlag.get()) {
                    onStage("Đang tải lên 1.5 MB + đo ping tải...", 0.78f)
                    ulMbps = runCatching {
                        val payloadSize = 1_500_000
                        val chunk = ByteArray(32 * 1024) { 0x41 }
                        val conn = (URL("https://speed.cloudflare.com/__up").openConnection() as HttpURLConnection).apply {
                            connectTimeout = 5000
                            readTimeout = 10000
                            doOutput = true
                            requestMethod = "POST"
                            setFixedLengthStreamingMode(payloadSize)
                        }
                        val t0 = System.nanoTime()
                        var sent = 0
                        val out: OutputStream = conn.outputStream
                        while (sent < payloadSize && !stopFlag.get()) {
                            val n = minOf(chunk.size, payloadSize - sent)
                            out.write(chunk, 0, n)
                            sent += n
                        }
                        out.flush()
                        out.close()
                        conn.responseCode
                        conn.disconnect()
                        val dtSec = ((System.nanoTime() - t0) / 1_000_000_000.0).coerceAtLeast(0.05)
                        (sent * 8.0) / (dtSec * 1_000_000.0)
                    }.getOrDefault(0.0)
                }
            } finally {
                pingRunning.set(false)
                pingThread.interrupt()
            }

            onStage("Hoàn tất", 1f)
            val loadedAvg = synchronized(loadedSamples) {
                if (loadedSamples.isNotEmpty()) loadedSamples.average().roundToInt() else idleMs
            }
            val delta = (loadedAvg - idleMs).coerceAtLeast(0)
            return SpeedBufferbloatResult(
                idlePingMs = idleMs,
                loadedPingMs = loadedAvg,
                bloatDeltaMs = delta,
                downloadMbps = dlMbps,
                uploadMbps = ulMbps,
                grade = gradeBufferbloat(idleMs, loadedAvg)
            )
        } catch (e: Exception) {
            return SpeedBufferbloatResult(error = e.message ?: "Lỗi đo mạng")
        }
    }
}
