package com.infodev.widget

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import com.infodev.data.BatteryNetworkCollector
import com.infodev.data.HardwareCollector
import com.infodev.data.SystemCollector

// 1. Widget Thông tin thiết bị (Modular)
class DeviceInfoWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val sys = SystemCollector.collect(context)
        val hw = HardwareCollector.collect(context)
        provideContent {
            WidgetCard(title = "Thiết bị", subtitle = "API ${sys.apiLevel}", accent = WidgetCyan) {
                WidgetModuleRow(
                    leftLabel = "Tên máy",
                    leftValue = sys.deviceDisplayName,
                    leftColor = WidgetCyan,
                    rightLabel = "Mã máy",
                    rightValue = sys.model,
                    rightColor = WidgetEmerald
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                WidgetModuleRow(
                    leftLabel = "Tên CPU",
                    leftValue = hw.socName,
                    rightLabel = "Mã CPU",
                    rightValue = hw.socCode.ifEmpty { hw.hardware }
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                WidgetModuleRow(
                    leftLabel = "GPU",
                    leftValue = hw.gpuName,
                    rightLabel = "Thời gian chạy",
                    rightValue = sys.uptimeFormatted
                )
            }
        }
    }
}

class DeviceInfoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DeviceInfoWidget()
}

// 2. Widget Pin (Modular)
class BatteryWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val bat = BatteryNetworkCollector.collectBattery(context)
        val batColor = if (bat.isCharging) WidgetEmerald else WidgetAmber
        provideContent {
            WidgetCard(title = "Pin & Năng lượng", subtitle = bat.statusText, accent = batColor) {
                WidgetModuleRow(
                    leftLabel = "Dung lượng",
                    leftValue = "${bat.percent}%",
                    leftColor = batColor,
                    rightLabel = "Nhiệt độ",
                    rightValue = String.format("%.1f °C", bat.temperatureC),
                    rightColor = WidgetAmber
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                WidgetModuleRow(
                    leftLabel = "Dòng điện",
                    leftValue = "${bat.currentMa} mA",
                    rightLabel = "Điện áp • Công suất",
                    rightValue = String.format("%.2fV • %.1fW", bat.voltageV, bat.powerW)
                )
            }
        }
    }
}

class BatteryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BatteryWidget()
}

// 3. Widget CPU (Modular)
class CpuWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val hw = HardwareCollector.collect(context)
        val avgMhz = if (hw.coreFreqs.isNotEmpty()) hw.coreFreqs.map { it.currentMhz }.average().toInt() else 0
        provideContent {
            WidgetCard(title = "CPU Telemetry", subtitle = "${hw.coreCount} nhân", accent = WidgetCyan) {
                WidgetModuleRow(
                    leftLabel = "Tải CPU",
                    leftValue = "${hw.cpuLoadPercent}%",
                    leftColor = WidgetCyan,
                    rightLabel = "Xung trung bình",
                    rightValue = "$avgMhz MHz"
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                WidgetModuleRow(
                    leftLabel = "Tên CPU",
                    leftValue = hw.socName,
                    rightLabel = "Mã CPU",
                    rightValue = hw.socCode.ifEmpty { hw.hardware }
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                WidgetModuleRow(
                    leftLabel = "GPU",
                    leftValue = hw.gpuName,
                    rightLabel = "Governor",
                    rightValue = hw.governor
                )
            }
        }
    }
}

class CpuWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CpuWidget()
}

// 4. Widget RAM & Lưu trữ (Modular)
class MemoryWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val hw = HardwareCollector.collect(context)
        provideContent {
            WidgetCard(title = "RAM & Lưu trữ", subtitle = "Bộ nhớ", accent = WidgetEmerald) {
                WidgetModuleRow(
                    leftLabel = "RAM (${hw.ramPercent}%)",
                    leftValue = String.format("%.1f / %.1f GB", hw.ramUsedGb, hw.ramTotalGb),
                    leftColor = WidgetEmerald,
                    rightLabel = "RAM trống",
                    rightValue = String.format("%.1f GB", hw.ramFreeGb)
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                WidgetModuleRow(
                    leftLabel = "Lưu trữ (${hw.storagePercent}%)",
                    leftValue = String.format("%.0f / %.0f GB", hw.storageUsedGb, hw.storageTotalGb),
                    leftColor = WidgetViolet,
                    rightLabel = "Còn trống",
                    rightValue = String.format("%.1f GB", hw.storageFreeGb)
                )
            }
        }
    }
}

class MemoryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MemoryWidget()
}

// 5. Widget Mạng (Modular)
class NetworkWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val net = BatteryNetworkCollector.collectNetwork(context)
        provideContent {
            WidgetCard(title = "Mạng & Kết nối", subtitle = net.activeType, accent = WidgetEmerald) {
                WidgetModuleRow(
                    leftLabel = "Tốc độ",
                    leftValue = if (net.isWifiConnected) "${net.wifiSpeedMbps} Mbps" else net.phoneType,
                    leftColor = WidgetEmerald,
                    rightLabel = "Tín hiệu",
                    rightValue = if (net.isWifiConnected) "${net.wifiSignalPercent}% (${net.wifiDbm}dBm)" else net.activeType
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                WidgetModuleRow(
                    leftLabel = "Kênh / Tần số",
                    leftValue = if (net.wifiFreqMhz > 0) "CH ${net.wifiChannel} • ${net.wifiFreqMhz}MHz" else "--",
                    rightLabel = "IPv4",
                    rightValue = net.wifiIpv4.ifEmpty { net.mobileIp.ifEmpty { "--" } }
                )
            }
        }
    }
}

class NetworkWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NetworkWidget()
}

// 6. Widget Tổng quan (Modular 2x2 Grid)
class OverviewWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val sys = SystemCollector.collect(context)
        val hw = HardwareCollector.collect(context)
        val bat = BatteryNetworkCollector.collectBattery(context)
        val net = BatteryNetworkCollector.collectNetwork(context)
        provideContent {
            WidgetCard(title = sys.deviceDisplayName, subtitle = sys.model, accent = WidgetCyan) {
                WidgetModuleRow(
                    leftLabel = "Pin (${bat.statusText})",
                    leftValue = "${bat.percent}% • ${String.format("%.0f°C", bat.temperatureC)}",
                    leftColor = WidgetAmber,
                    rightLabel = "RAM",
                    rightValue = "${hw.ramPercent}% (${String.format("%.1fG", hw.ramUsedGb)})",
                    rightColor = WidgetEmerald
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                WidgetModuleRow(
                    leftLabel = "Lưu trữ",
                    leftValue = "${hw.storagePercent}% (${String.format("%.0fG", hw.storageFreeGb)} trống)",
                    leftColor = WidgetViolet,
                    rightLabel = "Mạng",
                    rightValue = if (net.isWifiConnected) "Wi-Fi ${net.wifiSpeedMbps}M" else net.activeType,
                    rightColor = WidgetCyan
                )
            }
        }
    }
}

class OverviewWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = OverviewWidget()
}
