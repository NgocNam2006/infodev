package com.infodev.ui.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infodev.model.BatteryInfo
import com.infodev.ui.components.BentoCard
import com.infodev.ui.components.NeonWaveformChart
import com.infodev.ui.components.TelemetryGauge
import com.infodev.ui.components.TelemetryRow
import com.infodev.ui.theme.AmberAccent
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.RoseAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary
import kotlin.math.abs

@Composable
fun BatteryTab(bat: BatteryInfo, currentHistory: List<Int>) {
    val accent = if (bat.isCharging) EmeraldAccent else AmberAccent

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
            BentoCard(title = "Thông số & Sức khỏe pin", accent = EmeraldAccent, badge = healthBadge) {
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
    }
}
