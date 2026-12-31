package com.infodev.ui.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infodev.model.NetworkInfo
import com.infodev.ui.components.BentoCard
import com.infodev.ui.components.FeatureCheckRow
import com.infodev.ui.components.MonospaceBox
import com.infodev.ui.components.TelemetryRow
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary
import com.infodev.ui.theme.VioletAccent

@Composable
fun NetworkTab(net: NetworkInfo) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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
                    Column {
                        Text(
                            text = if (net.isWifiConnected) "${net.wifiSpeedMbps} Mbps" else net.activeType,
                            color = TextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        if (net.isWifiConnected) {
                            Text("${net.wifiStandard} • ${net.wifiSignalPercent}% (${net.wifiDbm} dBm)", color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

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
