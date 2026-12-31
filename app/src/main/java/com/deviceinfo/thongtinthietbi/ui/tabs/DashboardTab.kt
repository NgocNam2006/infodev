package com.deviceinfo.thongtinthietbi.ui.tabs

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deviceinfo.thongtinthietbi.model.DeviceDashboardState
import com.deviceinfo.thongtinthietbi.ui.components.AreaSparklineChart
import com.deviceinfo.thongtinthietbi.ui.components.DonutProgress
import com.deviceinfo.thongtinthietbi.ui.components.SectionCard
import com.deviceinfo.thongtinthietbi.ui.theme.CardBg
import com.deviceinfo.thongtinthietbi.ui.theme.GreenPrimary
import com.deviceinfo.thongtinthietbi.ui.theme.TextPrimary
import com.deviceinfo.thongtinthietbi.ui.theme.TextSecondary

@Composable
fun DashboardTab(
    state: DeviceDashboardState,
    onNavigateTab: (Int) -> Unit
) {
    val hw = state.hardware
    val bat = state.battery
    val net = state.network
    val sys = state.system

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. CPU Load Card
        item {
            SectionCard {
                Text(
                    text = "Tải CPU: ${hw.cpuLoadPercent}%",
                    color = GreenPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(modifier = Modifier.fillMaxWidth()) {
                    AreaSparklineChart(
                        values = if (state.cpuHistory.size >= 2) state.cpuHistory else listOf(10, hw.cpuLoadPercent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .align(Alignment.BottomCenter)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val freqs = hw.coreFreqs
                        for (row in 0 until (freqs.size + 1) / 2) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val left = freqs.getOrNull(row * 2)
                                val right = freqs.getOrNull(row * 2 + 1)
                                Text(
                                    text = left?.let { "${it.currentMhz} MHz" } ?: "",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = right?.let { "${it.currentMhz} MHz" } ?: "",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Pin & Mạng Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickMetricCard(
                    title = "Pin",
                    icon = Icons.Outlined.BatteryChargingFull,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigateTab(3) }
                ) {
                    Text(
                        text = "${bat.percent}%  ${String.format("%.0f", bat.temperatureC)}°C",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    Text(text = bat.statusText, fontSize = 13.sp, color = TextSecondary)
                    Text(text = "${bat.currentMa} mA", fontSize = 13.sp, color = TextSecondary)
                }

                QuickMetricCard(
                    title = "Mạng",
                    icon = Icons.Outlined.SignalCellularAlt,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigateTab(4) }
                ) {
                    val speed = if (net.isWifiConnected) "${net.wifiSpeedMbps} Mbps" else net.activeType
                    Text(
                        text = speed,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    val sub = if (net.isWifiConnected) "${net.wifiSignalPercent}%  ${net.wifiDbm} dBm" else net.phoneType
                    Text(text = sub, fontSize = 13.sp, color = TextSecondary)
                }
            }
        }

        // 3. Ứng dụng & Màn hình Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickMetricCard(
                    title = "Ứng dụng",
                    icon = Icons.Outlined.Apps,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${state.appCounts.total}",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Medium,
                            color = GreenPrimary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(text = "${state.appCounts.user} Ng.dùng", fontSize = 13.sp, color = TextPrimary)
                            Text(text = "${state.appCounts.system} Hệ thống", fontSize = 13.sp, color = TextPrimary)
                        }
                    }
                }

                QuickMetricCard(
                    title = "Màn hình",
                    icon = Icons.Outlined.PhoneAndroid,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigateTab(1) }
                ) {
                    Text(
                        text = "${hw.screenWidth} x ${hw.screenHeight} ${hw.screenRefreshRateHz}Hz",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    Text(text = "${hw.screenPpi} ppi", fontSize = 13.sp, color = TextSecondary)
                }
            }
        }

        // 4. RAM & Storage Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigateTab(1) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CardBg)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(text = "RAM", color = GreenPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DonutProgress(percent = hw.ramPercent, size = 56.dp, strokeWidth = 6.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = String.format("%.2f GB\nđã dùng", hw.ramUsedGb),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary,
                                    lineHeight = 16.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = String.format("%.2f GB tổng", hw.ramTotalGb),
                                    fontSize = 12.sp,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                Card(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigateTab(1) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CardBg)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(text = "Dung lượng lưu trữ", color = GreenPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DonutProgress(percent = hw.storagePercent, size = 56.dp, strokeWidth = 6.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = String.format("%.0f GB\nđã dùng", hw.storageUsedGb),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary,
                                    lineHeight = 16.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = String.format("%.0f GB tổng", hw.storageTotalGb),
                                    fontSize = 12.sp,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. 6 Quick Action Shortcuts
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShortcutTile("Kiểm tra", Icons.Outlined.Checklist, Modifier.weight(1f)) { onNavigateTab(6) }
                    ShortcutTile("Công cụ", Icons.Outlined.Build, Modifier.weight(1f)) { onNavigateTab(1) }
                    ShortcutTile("Thiết bị của tôi", Icons.Outlined.Smartphone, Modifier.weight(1f)) { onNavigateTab(2) }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShortcutTile("Bộ giám sát", Icons.Outlined.MonitorHeart, Modifier.weight(1f)) { onNavigateTab(1) }
                    ShortcutTile("Cảm biến", Icons.Outlined.Equalizer, Modifier.weight(1f)) { onNavigateTab(6) }
                    ShortcutTile("Giám sát pin", Icons.Outlined.Bolt, Modifier.weight(1f)) { onNavigateTab(3) }
                }
            }
        }

        // 6. Device Summary Card
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Smartphone,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = sys.deviceDisplayName,
                            color = GreenPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = hw.socName, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                        Text(text = "${sys.androidVersion} (${sys.androidCodename})", fontSize = 14.sp, color = TextPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = "Thời gian chạy: ${sys.uptimeFormatted}", fontSize = 13.sp, color = TextSecondary)
                        Text(text = "Ngủ sâu: ${sys.deepSleepFormatted}", fontSize = 13.sp, color = TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickMetricCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(text = title, color = GreenPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = GreenPrimary,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column { content() }
            }
        }
    }
}

@Composable
private fun ShortcutTile(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CardBg)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(imageVector = icon, contentDescription = null, tint = GreenPrimary, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = title, fontSize = 12.sp, color = TextPrimary, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}
