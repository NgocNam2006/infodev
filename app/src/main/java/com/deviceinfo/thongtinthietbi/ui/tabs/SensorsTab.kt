package com.deviceinfo.thongtinthietbi.ui.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.deviceinfo.thongtinthietbi.model.SensorDetail
import com.deviceinfo.thongtinthietbi.ui.components.InfoSingleRow
import com.deviceinfo.thongtinthietbi.ui.components.SectionCard

@Composable
fun SensorsTab(sensors: List<SensorDetail>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(sensors) { sensor ->
            SectionCard(title = sensor.name) {
                InfoSingleRow("Nhà sản xuất", sensor.vendor)
                InfoSingleRow("Loại", sensor.typeName)
                InfoSingleRow("Độ phân giải", "${sensor.resolution}")
                InfoSingleRow("Phạm vi tối đa", "${sensor.maxRange}")
                InfoSingleRow("Dòng điện tiêu thụ", String.format("%.3f mA", sensor.powerMa))
                InfoSingleRow("Cảm biến đánh thức", if (sensor.isWakeUp) "Có" else "Không")
            }
        }
    }
}
