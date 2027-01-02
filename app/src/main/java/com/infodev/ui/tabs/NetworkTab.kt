package com.infodev.ui.tabs

import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.infodev.data.CellSignalDetails
import com.infodev.data.FirewallConfig
import com.infodev.data.GameServerPing
import com.infodev.data.GameSuitePrefs
import com.infodev.data.NetworkLabManager
import com.infodev.data.ShizukuHelper
import com.infodev.data.SpeedBufferbloatResult
import com.infodev.data.WifiApEntry
import com.infodev.data.WifiScanAnalysis
import com.infodev.model.InstalledAppInfo
import com.infodev.model.NetworkInfo
import com.infodev.ui.components.BentoCard
import com.infodev.ui.components.FeatureCheckRow
import com.infodev.ui.components.MonospaceBox
import com.infodev.ui.components.TelemetryRow
import com.infodev.ui.theme.AmberAccent
import com.infodev.ui.theme.BentoCardAlt
import com.infodev.ui.theme.BentoCardBg
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.ObsidianBg
import com.infodev.ui.theme.RoseAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary
import com.infodev.ui.theme.VioletAccent
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.exp

@Composable
fun NetworkTab(
    net: NetworkInfo,
    installedApps: List<InstalledAppInfo> = emptyList(),
    shizukuGranted: Boolean = false
) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    // #11 Game Server Radar
    var radarRunning by remember { mutableStateOf(false) }
    var radarResults by remember { mutableStateOf<List<GameServerPing>>(emptyList()) }

    // #12 Wi-Fi Analyzer
    var wifiBand by remember { mutableStateOf("2.4") }
    var wifiAnalysis by remember { mutableStateOf<WifiScanAnalysis?>(null) }

    // #13 4G/5G NR Cell Signal
    var cellDetails by remember { mutableStateOf<CellSignalDetails?>(null) }

    // #15 Speed & Bufferbloat
    var speedRunning by remember { mutableStateOf(false) }
    var speedStage by remember { mutableStateOf("") }
    var speedProgress by remember { mutableFloatStateOf(0f) }
    var speedResult by remember { mutableStateOf<SpeedBufferbloatResult?>(null) }
    val speedStop = remember { AtomicBoolean(false) }

    // #14 Per-App NetPolicy Firewall
    var fwCfg by remember { mutableStateOf(NetworkLabManager.loadFirewallConfig(context)) }
    var showFwPicker by remember { mutableStateOf(false) }

    fun refreshRadio() {
        Thread {
            val w = NetworkLabManager.scanNearbyWifi(context, net.wifiBssid)
            val c = NetworkLabManager.collectCellSignalDetails(context)
            mainHandler.post {
                wifiAnalysis = w
                cellDetails = c
            }
        }.start()
    }

    LaunchedEffect(Unit) {
        refreshRadio()
    }

    if (showFwPicker) {
        val userApps = remember(installedApps) {
            installedApps.filter { !it.isSystemApp }.sortedBy { it.name.lowercase() }
        }
        Dialog(onDismissRequest = { showFwPicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(480.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(BentoCardBg)
                    .padding(16.dp)
            ) {
                Text("Chọn app chặn mạng nền", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("Các app này bị chặn dữ liệu nền khi bật Tường lửa.", color = TextSecondary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(userApps, key = { it.packageName }) { app ->
                        val checked = fwCfg.blockedPackages.contains(app.packageName)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val next = fwCfg.blockedPackages.toMutableSet()
                                    if (checked) next.remove(app.packageName) else next.add(app.packageName)
                                    val updated = fwCfg.copy(blockedPackages = next)
                                    fwCfg = updated
                                    NetworkLabManager.saveFirewallConfig(context, updated)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = null,
                                colors = CheckboxDefaults.colors(checkedColor = RoseAccent)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.name, color = TextPrimary, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(app.packageName, color = TextSecondary, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { showFwPicker = false },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ObsidianBg),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Xong (${fwCfg.blockedPackages.size} app)", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Active Connection Hero
        item {
            BentoCard(title = "Kết nối hiện tại", accent = EmeraldAccent, badge = net.activeType) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (net.isWifiConnected) Icons.Outlined.Wifi else Icons.Outlined.SignalCellularAlt,
                        contentDescription = null,
                        tint = EmeraldAccent,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (net.isWifiConnected) "${net.wifiSpeedMbps} Mbps" else net.activeType,
                            color = TextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        if (net.isWifiConnected) {
                            Text(
                                "${net.wifiStandard} • ${net.wifiSignalPercent}% (${net.wifiDbm} dBm)",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // #11 Game Server Ping Radar
        item {
            BentoCard(
                title = "Radar Ping Server Game",
                accent = CyanAccent,
                badge = if (radarRunning) "Đang quét" else if (radarResults.isNotEmpty()) "${radarResults.size} cụm" else "7 Server"
            ) {
                Button(
                    onClick = {
                        if (radarRunning) return@Button
                        radarRunning = true
                        radarResults = emptyList()
                        Thread {
                            NetworkLabManager.runGameServerRadar { partial ->
                                mainHandler.post { radarResults = partial }
                            }
                            mainHandler.post { radarRunning = false }
                        }.start()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ObsidianBg),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (radarRunning) "Đang đo 7 cụm server..." else "Quét Ping Server Game", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, softWrap = false)
                }
                if (radarResults.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    radarResults.forEach { p ->
                        val col = when {
                            p.avgMs < 0 || p.lossPercent >= 25 -> RoseAccent
                            p.avgMs <= 45 -> EmeraldAccent
                            p.avgMs <= 85 -> AmberAccent
                            else -> RoseAccent
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(BentoCardAlt)
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(p.name, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${p.region} • Jitter ±${p.jitterMs}ms • Loss ${p.lossPercent}%", color = TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(
                                text = if (p.avgMs >= 0) "${p.avgMs} ms" else "Timeout",
                                color = col,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // #15 Speed & Bufferbloat Test
        item {
            val sr = speedResult
            BentoCard(
                title = "Tốc độ Mạng & Bufferbloat",
                accent = VioletAccent,
                badge = sr?.takeIf { it.error.isEmpty() }?.let { "Hạng ${it.grade}" } ?: if (speedRunning) "Đang đo" else "Cloudflare"
            ) {
                if (speedRunning) {
                    Text(speedStage, color = CyanAccent, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { speedProgress },
                        color = VioletAccent,
                        trackColor = BentoCardAlt,
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
                    )
                } else if (sr != null) {
                    if (sr.error.isNotEmpty()) {
                        Text(sr.error, color = RoseAccent, fontSize = 12.sp)
                    } else {
                        TelemetryRow("Download / Upload", String.format("%.1f / %.1f Mbps", sr.downloadMbps, sr.uploadMbps), EmeraldAccent)
                        TelemetryRow("Ping nghỉ → Tải nặng", "${sr.idlePingMs} ms → ${sr.loadedPingMs} ms (+${sr.bloatDeltaMs} ms)", if (sr.bloatDeltaMs < 30) EmeraldAccent else if (sr.bloatDeltaMs < 100) AmberAccent else RoseAccent)
                        TelemetryRow("Đánh giá Bufferbloat", "Hạng ${sr.grade}", CyanAccent)
                    }
                } else {
                    Text("Đo tốc độ tải xuống/lên và độ tăng ping khi đường truyền tải nặng (hạng A+ → F).", color = TextSecondary, fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (speedRunning) {
                            speedStop.set(true)
                        } else {
                            speedStop.set(false)
                            speedRunning = true
                            speedStage = "Khởi tạo..."
                            speedProgress = 0.05f
                            Thread {
                                val res = NetworkLabManager.runSpeedAndBufferbloatTest(
                                    onStage = { st, pr -> mainHandler.post { speedStage = st; speedProgress = pr } },
                                    stopFlag = speedStop
                                )
                                mainHandler.post {
                                    if (!speedStop.get()) speedResult = res
                                    speedRunning = false
                                }
                            }.start()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (speedRunning) RoseAccent else BentoCardAlt,
                        contentColor = if (speedRunning) ObsidianBg else VioletAccent
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (speedRunning) "Hủy bài đo" else "Đo Speed & Bufferbloat", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, softWrap = false)
                }
            }
        }

        // #12 Wi-Fi Analyzer & Channel Overlap Map
        item {
            val wa = wifiAnalysis
            val bestCh = if (wifiBand == "5") wa?.best5Channel ?: 36 else wa?.best24Channel ?: 1
            val apsInBand = (wa?.aps.orEmpty()).filter { it.band == wifiBand }
            BentoCard(
                title = "Wi-Fi Analyzer & Kênh sóng",
                accent = EmeraldAccent,
                badge = "Gợi ý CH $bestCh"
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("2.4" to "2.4 GHz", "5" to "5 GHz").forEach { (b, lbl) ->
                        val active = wifiBand == b
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) EmeraldAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                .clickable { wifiBand = b }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(lbl, color = if (active) EmeraldAccent else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(BentoCardAlt)
                            .clickable { refreshRadio() }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Quét lại", tint = CyanAccent, modifier = Modifier.size(16.dp))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (wa?.permissionMissing == true) {
                    Text("Cần quyền Vị trí (Location) để quét kênh Wi-Fi xung quanh.", color = AmberAccent, fontSize = 12.sp)
                } else {
                    WifiChannelOverlapChart(aps = apsInBand, band = wifiBand, modifier = Modifier.fillMaxWidth().height(92.dp))
                    Spacer(modifier = Modifier.height(6.dp))
                    if (apsInBand.isEmpty()) {
                        Text("Chưa có mạng Wi-Fi $wifiBand GHz nào trong kết quả quét.", color = TextSecondary, fontSize = 11.5.sp)
                    } else {
                        apsInBand.take(6).forEach { ap ->
                            TelemetryRow(
                                label = "${if (ap.isConnected) "● " else ""}${ap.ssid}",
                                value = "CH ${ap.channel} • ${ap.widthMhz}MHz • ${ap.rssiDbm} dBm",
                                valueColor = if (ap.isConnected) EmeraldAccent else CyanAccent
                            )
                        }
                    }
                }
            }
        }

        // #13 Detailed 4G LTE / 5G NR Cell Signal Analyzer
        item {
            val cd = cellDetails
            BentoCard(
                title = "Phân tích Sóng 4G / 5G NR",
                accent = VioletAccent,
                badge = cd?.techLabel ?: "--"
            ) {
                if (cd?.permissionMissing == true) {
                    Text("Cần quyền Vị trí & Điện thoại để đọc băng tần RSRP/RSRQ/SINR.", color = AmberAccent, fontSize = 12.sp)
                } else if (cd != null && cd.rsrpDbm > -140) {
                    TelemetryRow("Băng tần / Band", cd.bandLabel, CyanAccent)
                    TelemetryRow("PCI / ARFCN", "${cd.pci} / ${cd.arfcn}", TextPrimary)
                    TelemetryRow("RSRP (Cường độ)", "${cd.rsrpDbm} dBm (${cd.quality})", EmeraldAccent)
                    TelemetryRow("RSRQ / SINR", "${cd.rsrqDb} dB / ${if (cd.sinrDb > -90) "${cd.sinrDb} dB" else "--"}", VioletAccent)
                } else {
                    Text("Chưa phát hiện sóng LTE/5G đang hoạt động (kiểm tra SIM hoặc bật dữ liệu di động).", color = TextSecondary, fontSize = 12.sp)
                }
            }
        }

        // #14 Per-App NetPolicy Firewall (Shizuku)
        item {
            val elevated = shizukuGranted || ShizukuHelper.hasPermission() || ShizukuHelper.hasVerifiedRootAccess()
            BentoCard(
                title = "Tường lửa Mạng nền (NetPolicy)",
                accent = if (fwCfg.enabled) RoseAccent else AmberAccent,
                badge = if (fwCfg.enabled) "ĐANG BẬT" else if (elevated) "Shizuku" else "Cần Shizuku"
            ) {
                Text(
                    text = "Chặn mạng nền các app đã chọn và chỉ whitelist Game + app chat khi chơi.",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (fwCfg.whitelistChatApps) EmeraldAccent.copy(alpha = 0.2f) else BentoCardAlt)
                            .clickable {
                                val next = fwCfg.copy(whitelistChatApps = !fwCfg.whitelistChatApps)
                                fwCfg = next
                                NetworkLabManager.saveFirewallConfig(context, next)
                            }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (fwCfg.whitelistChatApps) "✓ Giữ Zalo/Discord" else "Giữ Zalo/Discord",
                            color = if (fwCfg.whitelistChatApps) EmeraldAccent else TextSecondary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(BentoCardAlt)
                            .clickable { showFwPicker = true }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "App chặn (${fwCfg.blockedPackages.size})",
                            color = CyanAccent,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    enabled = elevated,
                    onClick = {
                        val games = GameSuitePrefs.load(context).gamePackages
                        Thread {
                            val ok = if (fwCfg.enabled) {
                                NetworkLabManager.disableGamingFirewall(context, fwCfg)
                            } else {
                                NetworkLabManager.applyGamingFirewall(context, games, fwCfg)
                            }
                            mainHandler.post {
                                fwCfg = NetworkLabManager.loadFirewallConfig(context)
                                Toast.makeText(
                                    context,
                                    if (ok) {
                                        if (fwCfg.enabled) "Đã bật Tường lửa mạng Gaming!" else "Đã tắt Tường lửa mạng"
                                    } else "Không thể áp dụng netpolicy",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }.start()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (fwCfg.enabled) RoseAccent else BentoCardAlt,
                        contentColor = if (fwCfg.enabled) ObsidianBg else CyanAccent
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        when {
                            !elevated -> "Cần cấp quyền Shizuku"
                            fwCfg.enabled -> "Tắt Tường lửa mạng nền"
                            else -> "Bật Tường lửa mạng Gaming"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // Wi-Fi & DHCP Details
        item {
            BentoCard(title = "Wi-Fi & DHCP", accent = CyanAccent) {
                TelemetryRow("Trạng thái", if (net.isWifiConnected) "Đã kết nối" else "Ngắt kết nối")
                TelemetryRow("SSID", net.wifiSsid)
                TelemetryRow("BSSID", net.wifiBssid)
                TelemetryRow("Tần số / Kênh", if (net.wifiFreqMhz > 0) "${net.wifiFreqMhz} MHz (CH ${net.wifiChannel})" else "--")
                TelemetryRow("Cổng kết nối", net.wifiGateway.ifEmpty { "--" })
                TelemetryRow("Mặt nạ mạng", net.wifiNetmask.ifEmpty { "--" })
                net.wifiDns.forEachIndexed { idx, dns ->
                    TelemetryRow("DNS ${idx + 1}", dns)
                }
                TelemetryRow("IPv4", net.wifiIpv4.ifEmpty { "--" })
                if (net.wifiIpv6.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    MonospaceBox("IPv6: ${net.wifiIpv6}")
                }
                Spacer(modifier = Modifier.height(8.dp))
                FeatureCheckRow("Wi-Fi Direct", net.wifiDirectSupported)
                FeatureCheckRow("Wi-Fi Aware", net.wifiAwareSupported)
                FeatureCheckRow("Băng tần 5GHz", net.wifi5GhzSupported)
                FeatureCheckRow("Băng tần 6GHz", net.wifi6GhzSupported)
            }
        }

        // Mobile & SIM
        item {
            BentoCard(title = "Di động & SIM", accent = VioletAccent) {
                TelemetryRow("SIM kép", if (net.isDualSim) "Có" else "Không")
                TelemetryRow("Loại mạng", net.phoneType)
                TelemetryRow("Dữ liệu di động", if (net.mobileConnected) "Đã kết nối" else "Không kết nối")
                if (net.mobileInterface.isNotEmpty()) TelemetryRow("Giao diện", net.mobileInterface)
                if (net.mobileIp.isNotEmpty()) TelemetryRow("IP di động", net.mobileIp)

                net.simList.forEach { sim ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("SIM ${sim.slot}", color = VioletAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    TelemetryRow("Nhà mạng", sim.carrier)
                    TelemetryRow("MCC/MNC", sim.mccMnc)
                    TelemetryRow("Quốc gia", sim.country)
                    TelemetryRow("Chuyển vùng", if (sim.roaming) "Có" else "Không")
                }
            }
        }
    }
}

@Composable
private fun WifiChannelOverlapChart(
    aps: List<WifiApEntry>,
    band: String,
    modifier: Modifier = Modifier
) {
    val palette = listOf(CyanAccent, EmeraldAccent, AmberAccent, VioletAccent, RoseAccent)
    val minCh = if (band == "5") 32f else -1f
    val maxCh = if (band == "5") 169f else 15f
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianBg)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            aps.take(8).forEachIndexed { idx, ap ->
                val color = if (ap.isConnected) EmeraldAccent else palette[idx % palette.size]
                val strength = ((ap.rssiDbm + 100f) / 65f).coerceIn(0.15f, 0.95f)
                val centerX = ((ap.channel - minCh) / (maxCh - minCh)).coerceIn(0f, 1f) * w
                val halfSpread = if (band == "5") w * 0.05f else w * 0.14f
                val path = Path()
                val steps = 28
                for (i in 0..steps) {
                    val t = (i.toFloat() / steps) * 2f - 1f // -1..1
                    val x = (centerX + t * halfSpread).coerceIn(0f, w)
                    val y = h - (h * strength * exp(-2.8 * t * t).toFloat())
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path = path, color = color.copy(alpha = if (ap.isConnected) 0.95f else 0.65f), style = Stroke(width = if (ap.isConnected) 4f else 2.5f))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val labels = if (band == "5") listOf("CH36", "CH64", "CH100", "CH149", "CH165") else listOf("CH1", "CH6", "CH11")
            labels.forEach {
                Text(it, color = TextSecondary.copy(alpha = 0.7f), fontSize = 9.sp, fontFamily = FontFamily.Monospace)
            }
        }
    }
}
