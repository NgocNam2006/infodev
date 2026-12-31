package com.infodev.ui.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infodev.model.CameraDetail
import com.infodev.ui.components.BentoCard
import com.infodev.ui.components.ChipTag
import com.infodev.ui.components.FeatureCheckRow
import com.infodev.ui.components.MonospaceBox
import com.infodev.ui.components.TelemetryRow
import com.infodev.ui.theme.AmberAccent
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CameraTab(cameras: List<CameraDetail>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(cameras) { cam ->
            BentoCard(title = "${cam.title} (#${cam.id})", accent = EmeraldAccent, badge = cam.megapixels) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.CameraAlt, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(38.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(cam.megapixels, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        Text("${cam.aperture} • ${cam.focalLength35mm}", color = TextSecondary, fontSize = 13.sp)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (cam.hasOis) ChipTag("OIS", EmeraldAccent)
                    if (cam.hasFlash) ChipTag("Đèn flash", AmberAccent)
                    ChipTag("Max ${cam.maxFps} fps", CyanAccent)
                }
                Spacer(modifier = Modifier.height(10.dp))
                TelemetryRow("Cảm biến gốc (Max Res)", "${cam.megapixels} (${cam.maxResolution})")
                TelemetryRow("Megapixel hiệu dụng", "${cam.effectiveMegapixels} (${cam.resolution})")
                TelemetryRow("Kích cỡ cảm biến", cam.sensorSize)
                TelemetryRow("Kích cỡ pixel", cam.pixelSize)
                TelemetryRow("Tốc độ màn trập", cam.shutterSpeedRange)
                TelemetryRow("Dải ISO", cam.isoRange)
                FeatureCheckRow("Chống rung quang học (OIS)", cam.hasOis)
                FeatureCheckRow("Chống rung điện tử (EIS)", cam.eisSupported)
                if (cam.videoProfiles.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    MonospaceBox("Hồ sơ video:\n${cam.videoProfiles.joinToString("\n")}")
                }
            }
        }
    }
}
