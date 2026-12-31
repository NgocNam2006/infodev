package com.deviceinfo.thongtinthietbi.ui.tabs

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deviceinfo.thongtinthietbi.model.NetworkInfo
import com.deviceinfo.thongtinthietbi.ui.components.FeatureCheckRow
import com.deviceinfo.thongtinthietbi.ui.components.InfoSingleRow
import com.deviceinfo.thongtinthietbi.ui.components.MonospaceBox
import com.deviceinfo.thongtinthietbi.ui.components.SectionCard
import com.deviceinfo.thongtinthietbi.ui.theme.GreenPrimary
import com.deviceinfo.thongtinthietbi.ui.theme.TextPrimary
import com.deviceinfo.thongtinthietbi.ui.theme.TextSecondary

@Composable
fun NetworkTab(net: NetworkInfo) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Kết nối tổng quan
        item {
            SectionCard(title = "Kết nối") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (net.isWifiConnected) Icons.Outlined.Wifi else Icons.Outlined.SignalCellularAlt,
                        contentDescription = null,
                        tint = GreenPrimary,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(net.activeType, color = GreenPrimary, fontSize = 24.sp, fontWeight = FontWeight.Medium)
                        if (net.isWifiConnected) {
                            Text("${net.wifiSpeedMbps} Mbps", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text(net.wifiStandard, fontSize = 13.sp, color = TextSecondary)
                            Text("${net.wifiSignalPercent}%  ${net.wifiDbm} dBm", fontSize = 14.sp, color = TextPrimary)
                        }
                    }
                }
            }
        }

        // Wi-Fi chi tiết
        item {
            SectionCard(title = "Wi-Fi") {
                InfoSingleRow("Trạng thái", if (net.isWifiConnected) "Đã kết nối" else "Ngắt kết nối")
                InfoSingleRow("Mạng (SSID)", net.wifiSsid)
                InfoSingleRow("BSSID", net.wifiBssid)
                InfoSingleRow("Tốc độ liên kết", "${net.wifiSpeedMbps} Mbps")
                InfoSingleRow("Cường độ tín hiệu", "${net.wifiDbm} dBm")
                InfoSingleRow("Tần số", if (net.wifiFreqMhz > 0) "${net.wifiFreqMhz} MHz" else "--")
                InfoSingleRow("Kênh", if (net.wifiChannel > 0) "${net.wifiChannel}" else "--")
                InfoSingleRow("Tiêu chuẩn", net.wifiStandard)

                Spacer(modifier = Modifier.height(10.dp))
                Text("DHCP & IP", color = GreenPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(6.dp))
                InfoSingleRow("Cổng kết nối", net.wifiGateway.ifEmpty { "--" })
                InfoSingleRow("Mặt nạ mạng", net.wifiNetmask.ifEmpty { "--" })
                net.wifiDns.forEachIndexed { idx, dns ->
                    InfoSingleRow("DNS${idx + 1}", dns)
                }
                InfoSingleRow("Địa chỉ IPv4", net.wifiIpv4.ifEmpty { "--" })
                if (net.wifiIpv6.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("IPv6", color = TextSecondary, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    MonospaceBox(net.wifiIpv6)
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Phần cứng Wi-Fi", color = GreenPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(6.dp))
                FeatureCheckRow("Hỗ trợ Wi-Fi Direct", net.wifiDirectSupported)
                FeatureCheckRow("Hỗ trợ Wi-Fi Aware", net.wifiAwareSupported)
                FeatureCheckRow("Hỗ trợ băng tần 5GHz", net.wifi5GhzSupported)
                FeatureCheckRow("Hỗ trợ băng tần 6GHz", net.wifi6GhzSupported)
            }
        }

        // Di động & SIM
        item {
            SectionCard(title = "Di động") {
                InfoSingleRow("SIM kép", if (net.isDualSim) "Có" else "Không")
                InfoSingleRow("Loại điện thoại", net.phoneType)
                InfoSingleRow("Trạng thái dữ liệu", if (net.mobileConnected) "Đã kết nối" else "Không kết nối")
                if (net.mobileInterface.isNotEmpty()) {
                    InfoSingleRow("Giao diện", net.mobileInterface)
                }
                if (net.mobileIp.isNotEmpty()) {
                    InfoSingleRow("Địa chỉ IP", net.mobileIp)
                }

                net.simList.forEach { sim ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("SIM ${sim.slot}", color = GreenPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Spacer(modifier = Modifier.height(4.dp))
                    InfoSingleRow("Trạng thái", sim.state)
                    InfoSingleRow("Nhà mạng", sim.carrier)
                    InfoSingleRow("Mã nhà mạng", sim.mccMnc)
                    InfoSingleRow("Quốc gia", sim.country)
                    InfoSingleRow("Chuyển vùng", if (sim.roaming) "Có" else "Không")
                    InfoSingleRow("Loại mạng", sim.networkType)
                }
            }
        }
    }
}
