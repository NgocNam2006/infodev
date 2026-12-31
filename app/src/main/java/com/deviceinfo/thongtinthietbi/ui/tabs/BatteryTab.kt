package com.deviceinfo.thongtinthietbi.ui.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deviceinfo.thongtinthietbi.model.BatteryInfo
import com.deviceinfo.thongtinthietbi.ui.components.AreaSparklineChart
import com.deviceinfo.thongtinthietbi.ui.components.InfoPairRow
import com.deviceinfo.thongtinthietbi.ui.components.InfoSingleRow
import com.deviceinfo.thongtinthietbi.ui.components.SectionCard
import com.deviceinfo.thongtinthietbi.ui.theme.GreenPrimary
import com.deviceinfo.thongtinthietbi.ui.theme.TextPrimary
import com.deviceinfo.thongtinthietbi.ui.theme.TextSecondary
import kotlin.math.abs

@Composable
fun BatteryTab(bat: BatteryInfo, currentHistory: List<Int>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Trạng thái
        item {
            SectionCard(title = "Trạng thái") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${bat.percent}%",
                        color = GreenPrimary,
                        fontSize = 48.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.width(24.dp))
                    Column {
                        Text(text = bat.statusText, color = GreenPrimary, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${String.format("%.1f", bat.temperatureC)}°C   ${String.format("%.3f", bat.voltageV)} V   ${String.format("%.2f", bat.powerW)} W",
                            fontSize = 15.sp,
                            color = TextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Dòng điện", color = TextSecondary, fontSize = 13.sp)
                    Text("${bat.currentMa} mA", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                val absHist = currentHistory.map { abs(it) }
                val maxMa = (absHist.maxOrNull() ?: 3000).coerceAtLeast(1000).toFloat()
                AreaSparklineChart(
                    values = if (absHist.size >= 2) absHist else listOf(0, abs(bat.currentMa)),
                    maxValue = maxMa,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(70.dp)
                )
            }
        }

        // Thông tin
        item {
            SectionCard(title = "Thông tin") {
                InfoPairRow("Công nghệ", bat.technology, "Tình trạng", bat.healthText)
            }
        }

        // Dung lượng & tình trạng
        item {
            SectionCard(title = "Dung lượng & tình trạng") {
                InfoPairRow(
                    "Dung lượng thiết kế",
                    if (bat.designCapacityMah > 0) "${bat.designCapacityMah} mAh" else "Không xác định",
                    "Bộ đếm sạc",
                    if (bat.chargeCounterMah > 0) "${bat.chargeCounterMah} mAh" else "Không xác định"
                )
                if (bat.cycleCount >= 0) {
                    InfoSingleRow("Chu kỳ sạc", "${bat.cycleCount}")
                }
            }
        }
    }
}
