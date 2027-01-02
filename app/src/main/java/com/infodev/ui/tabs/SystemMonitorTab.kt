package com.infodev.ui.tabs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infodev.model.DeviceDashboardState
import com.infodev.model.MonitorSample
import com.infodev.ui.components.BentoCard
import com.infodev.ui.components.SegmentedPillBar
import com.infodev.ui.components.UsageBar
import com.infodev.ui.theme.AmberAccent
import com.infodev.ui.theme.BentoBorder
import com.infodev.ui.theme.BentoCardAlt
import com.infodev.ui.theme.BentoCardBg
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.RoseAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary
import com.infodev.ui.theme.VioletAccent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun SystemMonitorTab(state: DeviceDashboardState) {
    val windows = listOf(
        "1m" to 60_000L,
        "2m" to 120_000L,
        "5m" to 300_000L,
        "10m" to 600_000L,
        "15m" to 900_000L,
        "30m" to 1_800_000L
    )
    var selectedWinIdx by remember { mutableIntStateOf(1) } // Default 2m
    val subTabs = listOf("CPU", "GPU", "Bộ nhớ", "Pin", "Mạng", "Nhiệt độ")
    var selectedSubTab by remember { mutableIntStateOf(0) }
    var cpuFreqMode by remember { mutableIntStateOf(0) } // 0 = Theo cụm, 1 = Theo lõi

    val (winLabel, windowMs) = windows[selectedWinIdx]
    val nowMs = state.monitorHistory.lastOrNull()?.timestampMs ?: System.currentTimeMillis()
    val windowStartMs = nowMs - windowMs
    val samples = remember(state.monitorHistory, windowStartMs) {
        state.monitorHistory.filter { it.timestampMs >= windowStartMs }
    }
    val timestamps = remember(samples) { samples.map { it.timestampMs } }
    val latest = samples.lastOrNull() ?: MonitorSample()

    Column(modifier = Modifier.fillMaxSize()) {
        // Time window selector (1m, 2m, 5m, 10m, 15m, 30m)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            windows.forEachIndexed { idx, (label, _) ->
                val active = idx == selectedWinIdx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) CyanAccent.copy(alpha = 0.2f) else BentoCardBg)
                        .clickable { selectedWinIdx = idx }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (active) CyanAccent else TextSecondary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        // 6 Monitor Sub-tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            subTabs.forEachIndexed { idx, title ->
                val active = idx == selectedSubTab
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (active) EmeraldAccent.copy(alpha = 0.18f) else BentoCardBg,
                    border = BorderStroke(1.dp, if (active) EmeraldAccent else BentoBorder),
                    modifier = Modifier.clickable { selectedSubTab = idx }
                ) {
                    Text(
                        text = title,
                        color = if (active) EmeraldAccent else TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedSubTab) {
                // 0: CPU
                0 -> {
                    item {
                        MonitorChartCard(
                            title = "Tải CPU",
                            valueText = "${latest.cpuLoad}%",
                            values = samples.map { it.cpuLoad.toFloat() },
                            minVal = 0f,
                            maxVal = 100f,
                            unit = "%",
                            winLabel = winLabel,
                            timestamps = timestamps,
                            windowStartMs = windowStartMs,
                            windowMs = windowMs,
                            color = CyanAccent
                        )
                    }
                    item {
                        MonitorChartCard(
                            title = "Nhiệt độ CPU",
                            valueText = "${latest.cpuTempC.toInt()}°C",
                            values = samples.map { it.cpuTempC },
                            minVal = 20f,
                            maxVal = 90f,
                            unit = "°C",
                            winLabel = winLabel,
                            timestamps = timestamps,
                            windowStartMs = windowStartMs,
                            windowMs = windowMs,
                            color = AmberAccent,
                            warningThreshold = 80f
                        )
                    }
                    item {
                        SegmentedPillBar(
                            options = listOf("Theo cụm", "Theo lõi"),
                            selectedIndex = cpuFreqMode,
                            onSelect = { cpuFreqMode = it }
                        )
                    }
                    if (cpuFreqMode == 0) {
                        val clusters = state.hardware.clusters
                        items(clusters.size, key = { "cluster_$it" }) { idx ->
                            val c = clusters[idx]
                            val vals = samples.map { s -> (s.clusterAvgMhz.getOrNull(idx) ?: 0).toFloat() }
                            val curMhz = latest.clusterAvgMhz.getOrNull(idx) ?: 0
                            MonitorChartCard(
                                title = "${c.name} (${c.coreCount} lõi)",
                                valueText = "$curMhz MHz",
                                values = vals,
                                minVal = c.minMhz.toFloat(),
                                maxVal = c.maxMhz.toFloat().coerceAtLeast(c.minMhz + 100f),
                                unit = "",
                                winLabel = winLabel,
                                timestamps = timestamps,
                                windowStartMs = windowStartMs,
                                windowMs = windowMs,
                                color = Color(c.colorHex)
                            )
                        }
                    } else {
                        val coreCount = state.hardware.coreCount
                        items(coreCount, key = { "core_$it" }) { coreIdx ->
                            val vals = samples.map { s -> (s.coreMhz.getOrNull(coreIdx) ?: 0).toFloat() }
                            val curMhz = latest.coreMhz.getOrNull(coreIdx) ?: 0
                            MonitorChartCard(
                                title = "Lõi CPU #$coreIdx",
                                valueText = "$curMhz MHz",
                                values = vals,
                                minVal = 300f,
                                maxVal = 3400f,
                                unit = "",
                                winLabel = winLabel,
                                timestamps = timestamps,
                                windowStartMs = windowStartMs,
                                windowMs = windowMs,
                                color = CyanAccent
                            )
                        }
                    }
                }

                // 1: GPU
                1 -> {
                    item {
                        BentoCard(title = state.hardware.gpuName, accent = VioletAccent, badge = state.hardware.gpuVendor) {
                            Text("Giám sát đồ họa thời gian thực", color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                    item {
                        MonitorChartCard(
                            title = "Nhiệt độ GPU",
                            valueText = "${latest.gpuTempC.toInt()}°C",
                            values = samples.map { it.gpuTempC },
                            minVal = 20f,
                            maxVal = 90f,
                            unit = "°C",
                            winLabel = winLabel,
                            timestamps = timestamps,
                            windowStartMs = windowStartMs,
                            windowMs = windowMs,
                            color = AmberAccent,
                            warningThreshold = 80f
                        )
                    }
                    item {
                        MonitorChartCard(
                            title = "Tốc độ khung hình",
                            valueText = "${latest.refreshRateHz} Hz",
                            values = samples.map { it.refreshRateHz.toFloat() },
                            minVal = 0f,
                            maxVal = 144f,
                            unit = " Hz",
                            winLabel = winLabel,
                            timestamps = timestamps,
                            windowStartMs = windowStartMs,
                            windowMs = windowMs,
                            color = EmeraldAccent
                        )
                    }
                }

                // 2: Bộ nhớ
                2 -> {
                    val hw = state.hardware
                    item {
                        BentoCard(title = "Bộ nhớ sử dụng", accent = EmeraldAccent) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("RAM khả dụng", color = TextSecondary, fontSize = 12.sp)
                                Text(String.format("%.2f / %.2f GB", hw.ramFreeGb, hw.ramTotalGb), color = EmeraldAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            UsageBar(if (hw.ramTotalGb > 0) (hw.ramUsedGb / hw.ramTotalGb).toFloat() else 0f, EmeraldAccent)
                            if (hw.zramTotalGb > 0) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("ZRAM đã dùng", color = TextSecondary, fontSize = 12.sp)
                                    Text(String.format("%.2f / %.2f GB", hw.zramUsedGb, hw.zramTotalGb), color = VioletAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                UsageBar((hw.zramUsedGb / hw.zramTotalGb).toFloat(), VioletAccent)
                            }
                        }
                    }
                    item {
                        MonitorChartCard(
                            title = "Bộ nhớ khả dụng",
                            valueText = String.format("%.2f GB", latest.ramAvailGb),
                            values = samples.map { it.ramAvailGb },
                            minVal = 0f,
                            maxVal = hw.ramTotalGb.toFloat().coerceAtLeast(4f),
                            unit = " GB",
                            winLabel = winLabel,
                            timestamps = timestamps,
                            windowStartMs = windowStartMs,
                            windowMs = windowMs,
                            color = EmeraldAccent
                        )
                    }
                    item {
                        MonitorChartCard(
                            title = "Bộ nhớ đã dùng",
                            valueText = String.format("%.2f GB", latest.ramUsedGb),
                            values = samples.map { it.ramUsedGb },
                            minVal = 0f,
                            maxVal = hw.ramTotalGb.toFloat().coerceAtLeast(4f),
                            unit = " GB",
                            winLabel = winLabel,
                            timestamps = timestamps,
                            windowStartMs = windowStartMs,
                            windowMs = windowMs,
                            color = CyanAccent
                        )
                    }
                    if (hw.zramTotalGb > 0) {
                        item {
                            MonitorChartCard(
                                title = "ZRAM đã dùng",
                                valueText = String.format("%.2f GB", latest.zramUsedGb),
                                values = samples.map { it.zramUsedGb },
                                minVal = 0f,
                                maxVal = hw.zramTotalGb.toFloat().coerceAtLeast(2f),
                                unit = " GB",
                                winLabel = winLabel,
                                color = VioletAccent
                            )
                        }
                    }
                }

                // 3: Pin
                3 -> {
                    val bat = state.battery
                    item {
                        BentoCard(title = "${bat.statusText} • ${bat.percent}%", accent = AmberAccent) {
                            Text(String.format("%.1f°C • %.3f V • %d mA", bat.temperatureC, bat.voltageV, bat.currentMa), color = TextPrimary, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                    item {
                        MonitorChartCard(
                            title = "Tiêu thụ pin",
                            valueText = String.format("%.2f W", latest.batteryPowerW),
                            values = samples.map { it.batteryPowerW },
                            minVal = 0f,
                            maxVal = (samples.maxOfOrNull { it.batteryPowerW } ?: 10f).coerceAtLeast(10f),
                            unit = " W",
                            winLabel = winLabel,
                            timestamps = timestamps,
                            windowStartMs = windowStartMs,
                            windowMs = windowMs,
                            color = EmeraldAccent
                        )
                    }
                    item {
                        MonitorChartCard(
                            title = "Dòng điện",
                            valueText = "${latest.batteryCurrentMa} mA",
                            values = samples.map { it.batteryCurrentMa.toFloat() },
                            minVal = -3000f,
                            maxVal = 6000f,
                            unit = " mA",
                            winLabel = winLabel,
                            timestamps = timestamps,
                            windowStartMs = windowStartMs,
                            windowMs = windowMs,
                            color = CyanAccent
                        )
                    }
                    item {
                        MonitorChartCard(
                            title = "Điện áp pin",
                            valueText = String.format("%.3f V", latest.batteryVoltageV),
                            values = samples.map { it.batteryVoltageV },
                            minVal = 3.0f,
                            maxVal = 4.6f,
                            unit = " V",
                            winLabel = winLabel,
                            timestamps = timestamps,
                            windowStartMs = windowStartMs,
                            windowMs = windowMs,
                            color = EmeraldAccent
                        )
                    }
                    item {
                        MonitorChartCard(
                            title = "Nhiệt độ pin",
                            valueText = String.format("%.1f°C", latest.batteryTempC),
                            values = samples.map { it.batteryTempC },
                            minVal = 20f,
                            maxVal = 50f,
                            unit = "°C",
                            winLabel = winLabel,
                            timestamps = timestamps,
                            windowStartMs = windowStartMs,
                            windowMs = windowMs,
                            color = AmberAccent,
                            warningThreshold = 42f
                        )
                    }
                }

                // 4: Mạng
                4 -> {
                    val net = state.network
                    item {
                        BentoCard(title = "${net.activeType} • ${if (net.isWifiConnected) "Đã kết nối" else net.phoneType}", accent = CyanAccent) {
                            Text(
                                text = if (net.isWifiConnected) "${net.wifiStandard} • ${net.wifiFreqMhz} MHz • CH ${net.wifiChannel}" else net.mobileInterface,
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                    item {
                        MonitorChartCard(
                            title = "Tải xuống mạng",
                            valueText = String.format("%.1f KB/s", latest.netRxKbps),
                            values = samples.map { it.netRxKbps },
                            minVal = 0f,
                            maxVal = (samples.maxOfOrNull { it.netRxKbps } ?: 100f).coerceAtLeast(100f),
                            unit = " KB/s",
                            winLabel = winLabel,
                            timestamps = timestamps,
                            windowStartMs = windowStartMs,
                            windowMs = windowMs,
                            color = EmeraldAccent
                        )
                    }
                    item {
                        MonitorChartCard(
                            title = "Tải lên mạng",
                            valueText = String.format("%.1f KB/s", latest.netTxKbps),
                            values = samples.map { it.netTxKbps },
                            minVal = 0f,
                            maxVal = (samples.maxOfOrNull { it.netTxKbps } ?: 100f).coerceAtLeast(100f),
                            unit = " KB/s",
                            winLabel = winLabel,
                            color = AmberAccent
                        )
                    }
                    if (net.isWifiConnected) {
                        item {
                            MonitorChartCard(
                                title = "Tín hiệu Wi-Fi",
                                valueText = "${latest.wifiDbm} dBm • ${net.wifiSignalPercent}%",
                                values = samples.map { it.wifiDbm.toFloat() },
                                minVal = -110f,
                                maxVal = -30f,
                                unit = " dBm",
                                winLabel = winLabel,
                                color = CyanAccent
                            )
                        }
                        item {
                            MonitorChartCard(
                                title = "Tốc độ liên kết Wi-Fi",
                                valueText = "${latest.wifiMbps} Mbps",
                                values = samples.map { it.wifiMbps.toFloat() },
                                minVal = 0f,
                                maxVal = (samples.maxOfOrNull { it.wifiMbps.toFloat() } ?: 866f).coerceAtLeast(300f),
                                unit = " Mbps",
                                winLabel = winLabel,
                                color = VioletAccent
                            )
                        }
                    }
                }

                // 5: Nhiệt độ
                5 -> {
                    item {
                        MonitorChartCard(
                            title = "CPU",
                            valueText = "${latest.cpuTempC.toInt()}°C",
                            values = samples.map { it.cpuTempC },
                            minVal = 25f,
                            maxVal = 90f,
                            unit = "°C",
                            winLabel = winLabel,
                            timestamps = timestamps,
                            windowStartMs = windowStartMs,
                            windowMs = windowMs,
                            color = CyanAccent,
                            warningThreshold = 80f
                        )
                    }
                    item {
                        MonitorChartCard(
                            title = "GPU",
                            valueText = "${latest.gpuTempC.toInt()}°C",
                            values = samples.map { it.gpuTempC },
                            minVal = 25f,
                            maxVal = 90f,
                            unit = "°C",
                            winLabel = winLabel,
                            timestamps = timestamps,
                            windowStartMs = windowStartMs,
                            windowMs = windowMs,
                            color = VioletAccent,
                            warningThreshold = 80f
                        )
                    }
                    item {
                        MonitorChartCard(
                            title = "SoC",
                            valueText = "${latest.socTempC.toInt()}°C",
                            values = samples.map { it.socTempC },
                            minVal = 25f,
                            maxVal = 90f,
                            unit = "°C",
                            winLabel = winLabel,
                            timestamps = timestamps,
                            windowStartMs = windowStartMs,
                            windowMs = windowMs,
                            color = EmeraldAccent,
                            warningThreshold = 80f
                        )
                    }
                    item {
                        MonitorChartCard(
                            title = "Pin",
                            valueText = String.format("%.1f°C", latest.batteryTempC),
                            values = samples.map { it.batteryTempC },
                            minVal = 20f,
                            maxVal = 50f,
                            unit = "°C",
                            winLabel = winLabel,
                            timestamps = timestamps,
                            windowStartMs = windowStartMs,
                            windowMs = windowMs,
                            color = AmberAccent,
                            warningThreshold = 42f
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonitorChartCard(
    title: String,
    valueText: String,
    values: List<Float>,
    minVal: Float,
    maxVal: Float,
    unit: String,
    winLabel: String,
    timestamps: List<Long> = emptyList(),
    windowStartMs: Long = 0L,
    windowMs: Long = 120_000L,
    color: Color,
    warningThreshold: Float? = null
) {
    val haptics = LocalHapticFeedback.current
    var scrubbedIndex by remember { mutableStateOf<Int?>(null) }
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    fun nearestIndex(touchX: Float, widthPx: Float): Int? {
        if (values.size < 2 || timestamps.size != values.size || windowMs <= 0L || widthPx <= 0f) return null
        val targetMs = windowStartMs + ((touchX / widthPx).coerceIn(0f, 1f) * windowMs).toLong()
        var best = 0
        var bestDiff = Long.MAX_VALUE
        timestamps.forEachIndexed { idx, ts ->
            val d = abs(ts - targetMs)
            if (d < bestDiff) {
                bestDiff = d
                best = idx
            }
        }
        return best
    }

    val activeScrubIdx = scrubbedIndex?.takeIf { it in values.indices && it in timestamps.indices }
    val headerDisplay = if (activeScrubIdx != null) {
        val vStr = if (unit == "°C" || unit == "W") String.format("%.1f", values[activeScrubIdx]) else values[activeScrubIdx].toInt().toString()
        "${timeFmt.format(Date(timestamps[activeScrubIdx]))} • $vStr$unit"
    } else valueText

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = BentoCardBg,
        border = BorderStroke(1.dp, if (activeScrubIdx != null) color.copy(alpha = 0.55f) else BentoBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    maxLines = 1
                )
                Text(
                    text = headerDisplay,
                    color = color,
                    fontSize = if (activeScrubIdx != null) 12.sp else 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .width(60.dp)
                        .height(104.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    val mid = (minVal + maxVal) / 2f
                    Text("${maxVal.toInt()}$unit", color = TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
                    Text("${mid.toInt()}$unit", color = TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
                    Text("${minVal.toInt()}$unit", color = TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(104.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(BentoCardAlt)
                        .pointerInput(values, timestamps, windowStartMs, windowMs) {
                            detectTapGestures { offset ->
                                val idx = nearestIndex(offset.x, size.width.toFloat())
                                scrubbedIndex = if (scrubbedIndex == idx) null else idx
                                if (idx != null) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        .pointerInput(values, timestamps, windowStartMs, windowMs) {
                            detectHorizontalDragGestures(
                                onDragStart = { offset ->
                                    val idx = nearestIndex(offset.x, size.width.toFloat())
                                    scrubbedIndex = idx
                                    if (idx != null) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                                onHorizontalDrag = { change, _ ->
                                    val idx = nearestIndex(change.position.x, size.width.toFloat())
                                    if (idx != null && idx != scrubbedIndex) {
                                        scrubbedIndex = idx
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                                onDragEnd = { scrubbedIndex = null },
                                onDragCancel = { scrubbedIndex = null }
                            )
                        }
                        .padding(6.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val range = (maxVal - minVal).coerceAtLeast(1f)

                        if (warningThreshold != null && warningThreshold in minVal..maxVal) {
                            val warnY = h - ((warningThreshold - minVal) / range) * h
                            drawLine(
                                color = RoseAccent.copy(alpha = 0.6f),
                                start = Offset(0f, warnY),
                                end = Offset(w, warnY),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                            )
                        }

                        if (values.size >= 2 && timestamps.size == values.size && windowMs > 0L) {
                            val linePath = Path()
                            val fillPath = Path()
                            var firstX = 0f
                            var lastX = w
                            values.forEachIndexed { idx, v ->
                                val x = (((timestamps[idx] - windowStartMs).toFloat() / windowMs.toFloat()).coerceIn(0f, 1f)) * w
                                val norm = ((v - minVal) / range).coerceIn(0f, 1f)
                                val y = h - norm * h
                                if (idx == 0) {
                                    firstX = x
                                    linePath.moveTo(x, y)
                                    fillPath.moveTo(x, h)
                                    fillPath.lineTo(x, y)
                                } else {
                                    linePath.lineTo(x, y)
                                    fillPath.lineTo(x, y)
                                }
                                if (idx == values.lastIndex) {
                                    lastX = x
                                    fillPath.lineTo(lastX, h)
                                    fillPath.lineTo(firstX, h)
                                    fillPath.close()
                                }
                            }
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(color.copy(alpha = 0.28f), Color.Transparent)
                                )
                            )
                            drawPath(
                                path = linePath,
                                color = color,
                                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                            )

                            if (activeScrubIdx != null) {
                                val sx = (((timestamps[activeScrubIdx] - windowStartMs).toFloat() / windowMs.toFloat()).coerceIn(0f, 1f)) * w
                                val snorm = ((values[activeScrubIdx] - minVal) / range).coerceIn(0f, 1f)
                                val sy = h - snorm * h
                                drawLine(
                                    color = color.copy(alpha = 0.78f),
                                    start = Offset(sx, 0f),
                                    end = Offset(sx, h),
                                    strokeWidth = 1.4.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                                )
                                drawCircle(color = color.copy(alpha = 0.35f), radius = 8.dp.toPx(), center = Offset(sx, sy))
                                drawCircle(color = color, radius = 4.dp.toPx(), center = Offset(sx, sy))
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 60.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("$winLabel trước", color = TextSecondary, fontSize = 10.sp, maxLines = 1)
                Text("Kéo xem • Bây giờ", color = TextSecondary, fontSize = 9.5.sp, maxLines = 2)
            }
        }
    }
}
