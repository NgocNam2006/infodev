package com.deviceinfo.thongtinthietbi.widget

import android.content.Context
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.deviceinfo.thongtinthietbi.data.BatteryNetworkCollector
import com.deviceinfo.thongtinthietbi.data.HardwareCollector
import com.deviceinfo.thongtinthietbi.data.SystemCollector

// 1. Widget Thông tin thiết bị
class DeviceInfoWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val sys = SystemCollector.collect(context)
        val hw = HardwareCollector.collect(context)
        provideContent {
            WidgetCard(title = "Thông tin thiết bị", subtitle = "API ${sys.apiLevel}") {
                Text(
                    text = sys.deviceDisplayName,
                    style = TextStyle(color = WidgetDark, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                )
                WidgetMetricRow("Chip xử lý", hw.socName)
                WidgetMetricRow("Hệ điều hành", "${sys.androidVersion} (${sys.androidCodename})")
                WidgetMetricRow("Thời gian chạy", sys.uptimeFormatted)
            }
        }
    }
}

class DeviceInfoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DeviceInfoWidget()
}

// 2. Widget Pin
class BatteryWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val bat = BatteryNetworkCollector.collectBattery(context)
        provideContent {
            WidgetCard(title = "Pin", subtitle = bat.statusText) {
                Text(
                    text = "${bat.percent}%",
                    style = TextStyle(color = WidgetGreen, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                )
                WidgetMetricRow("Nhiệt độ", String.format("%.1f °C", bat.temperatureC))
                WidgetMetricRow("Dòng điện", "${bat.currentMa} mA")
                WidgetMetricRow("Điện áp / Công suất", String.format("%.2f V • %.1f W", bat.voltageV, bat.powerW))
            }
        }
    }
}

class BatteryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BatteryWidget()
}

// 3. Widget CPU
class CpuWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val hw = HardwareCollector.collect(context)
        val avgMhz = if (hw.coreFreqs.isNotEmpty()) hw.coreFreqs.map { it.currentMhz }.average().toInt() else 0
        provideContent {
            WidgetCard(title = "CPU", subtitle = "${hw.coreCount} nhân") {
                Text(
                    text = "${hw.cpuLoadPercent}%",
                    style = TextStyle(color = WidgetGreen, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                )
                WidgetMetricRow("SoC", hw.socName)
                WidgetMetricRow("Xung trung bình", "$avgMhz MHz")
                WidgetMetricRow("Governor", hw.governor)
            }
        }
    }
}

class CpuWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CpuWidget()
}

// 4. Widget RAM & Lưu trữ
class MemoryWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val hw = HardwareCollector.collect(context)
        provideContent {
            WidgetCard(title = "RAM & Lưu trữ") {
                WidgetMetricRow(
                    "RAM (${hw.ramPercent}%)",
                    String.format("%.1f / %.1f GB", hw.ramUsedGb, hw.ramTotalGb)
                )
                WidgetMetricRow(
                    "Lưu trữ (${hw.storagePercent}%)",
                    String.format("%.0f / %.0f GB", hw.storageUsedGb, hw.storageTotalGb)
                )
                WidgetMetricRow(
                    "Còn trống",
                    String.format("%.1f GB", hw.storageFreeGb)
                )
            }
        }
    }
}

class MemoryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MemoryWidget()
}

// 5. Widget Mạng
class NetworkWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val net = BatteryNetworkCollector.collectNetwork(context)
        provideContent {
            WidgetCard(title = "Mạng", subtitle = net.activeType) {
                val speed = if (net.isWifiConnected) "${net.wifiSpeedMbps} Mbps" else net.phoneType
                Text(
                    text = speed,
                    style = TextStyle(color = WidgetGreen, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                )
                WidgetMetricRow("Tín hiệu", if (net.isWifiConnected) "${net.wifiSignalPercent}% (${net.wifiDbm} dBm)" else "--")
                WidgetMetricRow("IPv4", net.wifiIpv4.ifEmpty { net.mobileIp.ifEmpty { "--" } })
            }
        }
    }
}

class NetworkWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NetworkWidget()
}

// 6. Widget Tổng quan
class OverviewWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val sys = SystemCollector.collect(context)
        val hw = HardwareCollector.collect(context)
        val bat = BatteryNetworkCollector.collectBattery(context)
        val net = BatteryNetworkCollector.collectNetwork(context)
        provideContent {
            WidgetCard(title = sys.deviceDisplayName, subtitle = sys.androidVersion) {
                WidgetMetricRow("Pin", "${bat.percent}% (${bat.statusText}, ${String.format("%.0f°C", bat.temperatureC)})")
                WidgetMetricRow("RAM", String.format("%.1f / %.1f GB (%d%%)", hw.ramUsedGb, hw.ramTotalGb, hw.ramPercent))
                WidgetMetricRow("Lưu trữ", String.format("%.0f / %.0f GB (%d%%)", hw.storageUsedGb, hw.storageTotalGb, hw.storagePercent))
                WidgetMetricRow("Mạng", if (net.isWifiConnected) "Wi-Fi ${net.wifiSpeedMbps} Mbps" else net.activeType)
            }
        }
    }
}

class OverviewWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = OverviewWidget()
}
