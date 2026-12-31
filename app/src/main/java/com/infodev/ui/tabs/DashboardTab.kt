package com.infodev.ui.tabs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DeviceThermostat
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infodev.data.ShizukuHelper
import com.infodev.model.DeviceDashboardState
import com.infodev.ui.components.BentoCard
import com.infodev.ui.components.ChipTag
import com.infodev.ui.components.NeonWaveformChart
import com.infodev.ui.components.TelemetryGauge
import com.infodev.ui.components.TelemetryRow
import com.infodev.ui.theme.AmberAccent
import com.infodev.ui.theme.BentoBorder
import com.infodev.ui.theme.BentoCardAlt
import com.infodev.ui.theme.BentoCardBg
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary
import com.infodev.ui.theme.VioletAccent

@Composable
fun DashboardTab(
    state: DeviceDashboardState,
    onNavigate: (navIndex: Int, subIndex: Int) -> Unit
) {
    val hw = state.hardware
    val bat = state.battery
    val net = state.network
    val sys = state.system
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Device Identity + Uptime Banner
        item {
            BentoCard(
                title = "Thiết bị",
                accent = CyanAccent,
                badge = "${sys.androidVersion} • API ${sys.apiLevel}"
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(CyanAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Smartphone, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(30.dp))
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = sys.deviceDisplayName,
                            color = TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ChipTag("Mã: ${sys.model}", EmeraldAccent)
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    if (!sys.shizukuGranted) {
                                        ShizukuHelper.requestPermission(context)
                                    } else if (sys.fastbootSerial != "N/A") {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Fastboot Serial", sys.fastbootSerial))
                                        Toast.makeText(context, "Đã sao chép Serial: ${sys.fastbootSerial}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                        ) {
                            ChipTag(
                                text = if (sys.shizukuGranted) {
                                    "Serial fastboot: ${sys.fastbootSerial} ⎘"
                                } else {
                                    "Serial fastboot: N/A (Bấm cấp Shizuku / Root)"
                                },
                                color = if (sys.shizukuGranted) CyanAccent else AmberAccent
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${hw.socName} (${hw.socCode})",
                            color = CyanAccent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                TelemetryRow("Loại ROM", "${sys.romType} • ${sys.romRegion}")
                TelemetryRow("Mã ROM", sys.romVersion, CyanAccent)
                TelemetryRow("Thời gian chạy", sys.uptimeFormatted)
                TelemetryRow("Ngủ sâu", sys.deepSleepFormatted)
            }
        }

        // Bento Row: RAM Gauge + Storage Gauge
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BentoCard(
                    title = "RAM",
                    accent = EmeraldAccent,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigate(1, 0) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TelemetryGauge(percent = hw.ramPercent, color = EmeraldAccent, size = 62.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = String.format("%.1f GB", hw.ramUsedGb),
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = String.format("/ %.1f GB", hw.ramTotalGb),
                                color = TextSecondary,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                BentoCard(
                    title = "Lưu trữ",
                    accent = VioletAccent,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigate(1, 0) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TelemetryGauge(percent = hw.storagePercent, color = VioletAccent, size = 62.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = String.format("%.0f GB", hw.storageUsedGb),
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = String.format("/ %.0f GB", hw.storageTotalGb),
                                color = TextSecondary,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }

        // CPU Live Telemetry + Core Chips
        item {
            BentoCard(
                title = "CPU Telemetry",
                accent = CyanAccent,
                badge = "${hw.cpuLoadPercent}% LOAD",
                modifier = Modifier.clickable { onNavigate(2, 0) }
            ) {
                NeonWaveformChart(
                    values = if (state.cpuHistory.size >= 2) state.cpuHistory else listOf(10, hw.cpuLoadPercent),
                    lineColor = CyanAccent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                val freqs = hw.coreFreqs
                for (row in 0 until (freqs.size + 3) / 4) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (col in 0 until 4) {
                            val core = freqs.getOrNull(row * 4 + col)
                            if (core != null) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(BentoCardAlt)
                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("C${core.coreIndex}", fontSize = 10.sp, color = TextSecondary)
                                        Text(
                                            "${core.currentMhz}",
                                            fontSize = 12.sp,
                                            color = CyanAccent,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Bento Row: Battery & Network
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BentoCard(
                    title = "Pin",
                    accent = AmberAccent,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigate(3, 0) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.BatteryChargingFull, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(28.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${bat.percent}%",
                            color = TextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("${String.format("%.1f", bat.temperatureC)}°C • ${bat.currentMa} mA", color = TextSecondary, fontSize = 12.sp)
                    Text(bat.statusText, color = AmberAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                BentoCard(
                    title = "Mạng",
                    accent = EmeraldAccent,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigate(4, 0) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Wifi, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(28.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (net.isWifiConnected) "${net.wifiSpeedMbps}" else "--",
                            color = TextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (net.isWifiConnected) "Mbps • ${net.wifiDbm} dBm" else net.activeType,
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Text(net.activeType, color = EmeraldAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Bento Row: Display & Apps
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BentoCard(
                    title = "Màn hình",
                    accent = CyanAccent,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigate(1, 0) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("${hw.screenRefreshRateHz} Hz", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("${hw.screenWidth} × ${hw.screenHeight}", color = TextSecondary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                    Text("${hw.screenPpi} ppi", color = TextSecondary, fontSize = 12.sp)
                }

                BentoCard(
                    title = "Ứng dụng",
                    accent = VioletAccent,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigate(7, 0) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Apps, contentDescription = null, tint = VioletAccent, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("${state.appCounts.total}", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("${state.appCounts.user} người dùng", color = TextSecondary, fontSize = 12.sp)
                    Text("${state.appCounts.system} hệ thống", color = TextSecondary, fontSize = 12.sp)
                }
            }
        }

        // Quick Telemetry Jump Pills
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickJumpTile("Giám sát", Icons.Outlined.Memory, CyanAccent, Modifier.weight(1f)) { onNavigate(2, 0) }
                QuickJumpTile("Kiểm tra", Icons.Outlined.Build, AmberAccent, Modifier.weight(1f)) { onNavigate(8, 0) }
                QuickJumpTile("Cảm biến", Icons.Outlined.Sensors, VioletAccent, Modifier.weight(1f)) { onNavigate(5, 0) }
                QuickJumpTile("Máy ảnh", Icons.Outlined.CameraAlt, EmeraldAccent, Modifier.weight(1f)) { onNavigate(6, 0) }
            }
        }
    }
}

@Composable
private fun QuickJumpTile(
    label: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = BentoCardBg,
        border = BorderStroke(1.dp, BentoBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(5.dp))
            Text(text = label, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}
