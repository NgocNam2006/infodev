package com.infodev.ui.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infodev.model.SensorDetail
import com.infodev.model.ThermalZoneInfo
import com.infodev.ui.components.BentoCard
import com.infodev.ui.components.MonospaceBox
import com.infodev.ui.components.ShimmerPlaceholderCard
import com.infodev.ui.components.TelemetryRow
import com.infodev.ui.components.ThermalHeatmapCard
import com.infodev.ui.theme.AmberAccent
import com.infodev.ui.theme.BentoCardAlt
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.RoseAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary
import com.infodev.ui.theme.VioletAccent

@Composable
fun SensorsTab(
    sensors: List<SensorDetail>,
    thermalZones: List<ThermalZoneInfo>,
    liveValues: Map<Int, List<Float>>,
    batteryTempC: Double = 32.0
) {
    val haptics = LocalHapticFeedback.current
    val filters = listOf("Tất cả", "Nhiệt độ", "Chuyển động", "Môi trường", "Wake-up")
    var selectedFilter by remember { mutableStateOf("Tất cả") }

    val filteredSensors = remember(sensors, selectedFilter) {
        when (selectedFilter) {
            "Nhiệt độ" -> sensors.filter { it.category == "Nhiệt độ" || it.typeName.contains("Nhiệt độ", true) }
            "Chuyển động" -> sensors.filter { it.category == "Chuyển động" }
            "Môi trường" -> sensors.filter { it.category == "Môi trường" }
            "Wake-up" -> sensors.filter { it.isWakeUp }
            else -> sensors
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filters.forEach { f ->
                    val active = f == selectedFilter
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (active) CyanAccent.copy(alpha = 0.2f) else BentoCardAlt)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedFilter = f
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = f,
                            color = if (active) CyanAccent else TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        if (sensors.isEmpty() && thermalZones.isEmpty()) {
            item { ShimmerPlaceholderCard(height = 170.dp) }
            item { ShimmerPlaceholderCard(height = 120.dp) }
            item { ShimmerPlaceholderCard(height = 120.dp) }
        }

        // Visual Thermal Heatmap Card
        if (selectedFilter == "Tất cả" || selectedFilter == "Nhiệt độ") {
            item(key = "thermal_heatmap") {
                ThermalHeatmapCard(thermalZones = thermalZones, batteryTempC = batteryTempC)
            }
        }

        // Thermal Zones Section (Nhiệt độ phần cứng & Pin)
        if ((selectedFilter == "Tất cả" || selectedFilter == "Nhiệt độ") && thermalZones.isNotEmpty()) {
            item {
                BentoCard(
                    title = "Cảm biến nhiệt độ (Thermal Zones)",
                    accent = AmberAccent,
                    badge = "${thermalZones.size} VÙNG"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (row in 0 until (thermalZones.size + 1) / 2) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val left = thermalZones.getOrNull(row * 2)
                                val right = thermalZones.getOrNull(row * 2 + 1)
                                if (left != null) ThermalChip(left, Modifier.weight(1f))
                                if (right != null) ThermalChip(right, Modifier.weight(1f))
                                else Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Hardware Sensors List with Live Readings
        items(filteredSensors) { sensor ->
            val values = liveValues[sensor.type]
            val accent = when {
                sensor.isWakeUp -> VioletAccent
                sensor.category == "Môi trường" -> AmberAccent
                else -> CyanAccent
            }

            BentoCard(
                title = sensor.typeName,
                accent = accent,
                badge = if (sensor.isWakeUp) "WAKE-UP" else sensor.category
            ) {
                Text(sensor.name, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                if (!values.isNullOrEmpty()) {
                    val formatted = values.take(3).mapIndexed { idx, v ->
                        val axis = listOf("X", "Y", "Z").getOrElse(idx) { "V$idx" }
                        "$axis: ${String.format("%.2f", v)}"
                    }.joinToString("  |  ")
                    MonospaceBox("Dữ liệu trực tiếp: $formatted")
                    Spacer(modifier = Modifier.height(8.dp))
                }
                TelemetryRow("Nhà sản xuất", sensor.vendor)
                TelemetryRow("Độ phân giải", "${sensor.resolution}")
                TelemetryRow("Phạm vi tối đa", "${sensor.maxRange}")
                TelemetryRow("Dòng tiêu thụ", String.format("%.3f mA", sensor.powerMa))
            }
        }
    }
}

@Composable
private fun ThermalChip(zone: ThermalZoneInfo, modifier: Modifier = Modifier) {
    val tempColor = when {
        zone.tempC >= 55.0 -> RoseAccent
        zone.tempC >= 40.0 -> AmberAccent
        else -> EmeraldAccent
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(BentoCardAlt)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = zone.type,
            color = TextSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = String.format("%.1f°C", zone.tempC),
            color = tempColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            softWrap = false
        )
    }
}
