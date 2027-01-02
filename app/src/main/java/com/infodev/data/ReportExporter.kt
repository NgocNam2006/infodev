package com.infodev.data

import android.content.Context
import android.content.Intent
import com.infodev.model.DeviceDashboardState

object ReportExporter {

    fun buildMarkdownReport(state: DeviceDashboardState): String {
        val sys = state.system
        val hw = state.hardware
        val bat = state.battery
        val net = state.network

        return buildString {
            appendLine("# Báo cáo thiết bị — InfoDev v1.3.1.2")
            appendLine()
            appendLine("## 1. Thiết bị & ROM")
            appendLine("- **Tên máy**: ${sys.deviceDisplayName} (`${sys.model}`)")
            appendLine("- **Hệ điều hành**: ${sys.androidVersion} (${sys.androidCodename}) • API ${sys.apiLevel}")
            appendLine("- **Loại ROM**: ${sys.romType} (${sys.romRegion})")
            appendLine("- **Mã phiên bản ROM**: `${sys.romVersion}`")
            appendLine("- **Bootloader**: ${sys.bootloaderState}")
            appendLine("- **Chi tiết Bootloader**: `${sys.bootloaderDetails}`")
            appendLine("- **Root**: ${sys.rootAccess}")
            appendLine("- **Thời gian chạy**: ${sys.uptimeFormatted} | Ngủ sâu: ${sys.deepSleepFormatted}")
            appendLine()
            appendLine("## 2. Phần cứng")
            appendLine("- **CPU**: ${hw.socName} (`${hw.socCode}`) • ${hw.coreCount} nhân (${hw.architecture})")
            appendLine("- **GPU**: ${hw.gpuName} (${hw.openGlVersion})")
            appendLine("- **Màn hình**: ${hw.screenWidth}x${hw.screenHeight} @ ${hw.screenRefreshRateHz}Hz • ${hw.screenPpi} ppi")
            appendLine("- **RAM**: ${String.format("%.2f / %.2f GB (%d%%)", hw.ramUsedGb, hw.ramTotalGb, hw.ramPercent)}")
            appendLine("- **Lưu trữ**: ${String.format("%.1f / %.1f GB (%d%%)", hw.storageUsedGb, hw.storageTotalGb, hw.storagePercent)}")
            appendLine()
            appendLine("## 3. Pin & Mạng")
            appendLine("- **Pin**: ${bat.percent}% (${bat.statusText}) • ${String.format("%.1f°C", bat.temperatureC)} • ${bat.currentMa} mA • ${String.format("%.2fV", bat.voltageV)}")
            appendLine("- **Mạng**: ${net.activeType} • Wi-Fi ${net.wifiSpeedMbps} Mbps (${net.wifiDbm} dBm)")
            appendLine()
            appendLine("## 4. Máy ảnh & Cảm biến")
            state.cameras.forEach { cam ->
                appendLine("- **${cam.title}**: ${cam.megapixels} (${cam.maxResolution}) • Hiệu dụng: ${cam.effectiveMegapixels} • ${cam.aperture}")
            }
            appendLine("- **Tổng cảm biến HAL**: ${state.sensors.size} | **Thermal Zones**: ${state.thermalZones.size}")
        }
    }

    fun shareReport(context: Context, state: DeviceDashboardState) {
        val text = buildMarkdownReport(state)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "InfoDev Report - ${state.system.deviceDisplayName}")
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Chia sẻ báo cáo thiết bị").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
