package com.infodev.ui.tabs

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infodev.data.AppPrefs
import com.infodev.model.BatteryInfo
import com.infodev.model.ThermalZoneInfo
import com.infodev.ui.components.BentoCard
import com.infodev.ui.components.NeonWaveformChart
import com.infodev.ui.components.TelemetryGauge
import com.infodev.ui.components.TelemetryRow
import com.infodev.ui.components.ThermalHeatmapCard
import com.infodev.ui.theme.AmberAccent
import com.infodev.ui.theme.BentoCardAlt
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.RoseAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary
import kotlin.math.abs

@Composable
fun BatteryTab(
    bat: BatteryInfo,
    currentHistory: List<Int>,
    thermalZones: List<ThermalZoneInfo> = emptyList()
) {
    val accent = if (bat.isCharging) EmeraldAccent else AmberAccent
    var chargeWattScaled by remember { mutableStateOf<List<Int>>(emptyList()) }
    var peakSessionW by remember { mutableDoubleStateOf(0.0) }
    var minSessionTemp by remember { mutableDoubleStateOf(99.0) }
    var maxSessionTemp by remember { mutableDoubleStateOf(0.0) }

    LaunchedEffect(bat.powerW, bat.currentMa, bat.isCharging, bat.temperatureC) {
        if (bat.isCharging) {
            val w = abs(bat.powerW)
            val scaled = (w * 10.0).toInt().coerceAtLeast(0)
            chargeWattScaled = (chargeWattScaled + scaled).takeLast(90)
            if (w > peakSessionW) peakSessionW = w
            if (bat.temperatureC > 0 && bat.temperatureC < minSessionTemp) minSessionTemp = bat.temperatureC
            if (bat.temperatureC > maxSessionTemp) maxSessionTemp = bat.temperatureC
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (bat.thermalWarning.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(RoseAccent.copy(alpha = 0.16f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "⚠ ${bat.thermalWarning}",
                        color = RoseAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        item {
            BentoCard(title = "Năng lượng", accent = accent, badge = bat.statusText) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TelemetryGauge(percent = bat.percent, color = accent, size = 82.dp, strokeWidth = 8.dp)
                    Spacer(modifier = Modifier.width(18.dp))
                    Column {
                        Text(
                            text = "${String.format("%.1f", bat.temperatureC)} °C",
                            color = if (bat.temperatureC >= 42.0) RoseAccent else TextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "${String.format("%.3f", bat.voltageV)} V  •  ${String.format("%.2f", abs(bat.powerW))} W",
                            color = TextSecondary,
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        if (bat.chargingProtocol.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = bat.chargingProtocol,
                                color = if (bat.chargingProtocol.contains("chậm", true)) AmberAccent else EmeraldAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Dòng điện tức thời", color = TextSecondary, fontSize = 12.sp)
                    Text("${bat.currentMa} mA", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
                Spacer(modifier = Modifier.height(6.dp))
                val absHist = currentHistory.map { abs(it) }
                val maxMa = (absHist.maxOrNull() ?: 3000).coerceAtLeast(1000).toFloat()
                NeonWaveformChart(
                    values = if (absHist.size >= 2) absHist else listOf(0, abs(bat.currentMa)),
                    maxValue = maxMa,
                    lineColor = accent,
                    interactive = true,
                    unit = " mA",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(75.dp)
                )
                if (bat.isCharging && (bat.peakChargePowerW > 0.0 || bat.peakChargeCurrentMa > 0)) {
                    Spacer(modifier = Modifier.height(10.dp))
                    TelemetryRow(
                        "Công suất sạc đỉnh",
                        "${String.format("%.1f", bat.peakChargePowerW)} W (${bat.peakChargeCurrentMa} mA)",
                        CyanAccent
                    )
                }
            }
        }

        item {
            val healthBadge = if (bat.healthPercent > 0) "${bat.healthPercent}%" else bat.healthText
            BentoCard(title = "Sức khỏe pin", accent = EmeraldAccent, badge = healthBadge) {
                TelemetryRow("Công nghệ", bat.technology)
                TelemetryRow("Tình trạng", bat.healthText)
                if (bat.healthPercent > 0) {
                    val healthColor = when {
                        bat.healthPercent >= 85 -> EmeraldAccent
                        bat.healthPercent >= 75 -> AmberAccent
                        else -> RoseAccent
                    }
                    TelemetryRow("Độ chai pin ước tính", "${bat.healthPercent}% sức khỏe", healthColor)
                }
                TelemetryRow(
                    "Dung lượng thiết kế",
                    if (bat.designCapacityMah > 0) "${bat.designCapacityMah} mAh" else "Không xác định"
                )
                if (bat.chargeFullMah > 0) {
                    TelemetryRow("Dung lượng thực tế", "${bat.chargeFullMah} mAh", CyanAccent)
                }
                TelemetryRow(
                    "Bộ đếm sạc hiện tại",
                    if (bat.chargeCounterMah > 0) "${bat.chargeCounterMah} mAh" else "Không xác định"
                )
                TelemetryRow(
                    "Chu kỳ sạc (Cycle Count)",
                    if (bat.cycleCount >= 0) "${bat.cycleCount} chu kỳ" else "Không hỗ trợ / Cần Shizuku",
                    if (bat.cycleCount >= 0) EmeraldAccent else TextSecondary
                )
            }
        }

        // Charging Curve Lab (v1.0)
        item {
            BentoCard(
                title = AppPrefs.tr("Phòng Lab Đường cong Sạc", "Charging Curve Lab"),
                accent = CyanAccent,
                badge = if (bat.isCharging) "${chargeWattScaled.size} mẫu" else AppPrefs.tr("Chờ cắm sạc", "Standby")
            ) {
                if (chargeWattScaled.isEmpty()) {
                    Text(
                        text = AppPrefs.tr(
                            "Cắm sạc để ghi nhận đường cong công suất nạp (W) và độ tăng nhiệt theo thời gian thực.",
                            "Plug in charger to record real-time charging wattage curve (W) and thermal profile."
                        ),
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                } else {
                    val curW = abs(bat.powerW)
                    TelemetryRow(AppPrefs.tr("Công suất hiện tại", "Live Charging Power"), String.format("%.2f W", curW), EmeraldAccent)
                    TelemetryRow(AppPrefs.tr("Đỉnh công suất phiên", "Session Peak Power"), String.format("%.2f W", peakSessionW), CyanAccent)
                    if (maxSessionTemp > 0.0) {
                        val tempMinStr = if (minSessionTemp < 90.0) String.format("%.1f", minSessionTemp) else "--"
                        TelemetryRow(AppPrefs.tr("Biên độ nhiệt sạc", "Charging Temp Range"), "$tempMinStr -> ${String.format("%.1f°C", maxSessionTemp)}", AmberAccent)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    val maxChart = ((chargeWattScaled.maxOrNull() ?: 100).coerceAtLeast(100)).toFloat()
                    NeonWaveformChart(
                        values = if (chargeWattScaled.size >= 2) chargeWattScaled else listOf(0, chargeWattScaled.first()),
                        maxValue = maxChart,
                        lineColor = EmeraldAccent,
                        interactive = true,
                        valueFormatter = { String.format("%.1f W", it / 10.0) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(74.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(BentoCardAlt)
                            .clickable {
                                chargeWattScaled = emptyList()
                                peakSessionW = 0.0
                                minSessionTemp = 99.0
                                maxSessionTemp = 0.0
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(AppPrefs.tr("Xóa đồ thị phiên sạc", "Reset Curve"), color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }

        if (thermalZones.isNotEmpty()) {
            item(key = "bat_thermal_map") {
                ThermalHeatmapCard(
                    thermalZones = thermalZones,
                    batteryTempC = bat.temperatureC,
                    compact = true
                )
            }
        }
    }
}
