package com.deviceinfo.thongtinthietbi.ui.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deviceinfo.thongtinthietbi.model.CameraDetail
import com.deviceinfo.thongtinthietbi.ui.components.ChipTag
import com.deviceinfo.thongtinthietbi.ui.components.FeatureCheckRow
import com.deviceinfo.thongtinthietbi.ui.components.InfoPairRow
import com.deviceinfo.thongtinthietbi.ui.components.InfoSingleRow
import com.deviceinfo.thongtinthietbi.ui.components.MonospaceBox
import com.deviceinfo.thongtinthietbi.ui.components.SectionCard
import com.deviceinfo.thongtinthietbi.ui.theme.GreenPrimary
import com.deviceinfo.thongtinthietbi.ui.theme.TextPrimary
import com.deviceinfo.thongtinthietbi.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CameraTab(cameras: List<CameraDetail>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GreenPrimary)
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Số megapixel đầy đủ và số lượng máy ảnh phụ thuộc vào thông số API Camera2 của thiết bị.",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        items(cameras) { cam ->
            SectionCard(title = "${cam.title} (#${cam.id})") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.CameraAlt, contentDescription = null, tint = GreenPrimary, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(cam.megapixels, color = GreenPrimary, fontSize = 24.sp, fontWeight = FontWeight.Medium)
                        Text("${cam.aperture} • ${cam.focalLength35mm}", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (cam.hasOis) ChipTag("OIS")
                    if (cam.hasFlash) ChipTag("Đèn nháy")
                }
                Spacer(modifier = Modifier.height(10.dp))
                InfoPairRow("Độ phân giải", cam.resolution, "Kích cỡ cảm biến", cam.sensorSize)
                InfoPairRow("Kích cỡ pixel", cam.pixelSize, "Tiêu cự tương đương 35mm", cam.focalLength35mm)
                InfoPairRow("Tốc độ màn trập", cam.shutterSpeedRange, "Dải độ nhạy sáng ISO", cam.isoRange)
                InfoSingleRow("Chống rung quang học", if (cam.hasOis) "Có" else "Không")
            }
        }

        if (cameras.isNotEmpty()) {
            item {
                SectionCard(title = "Ghi video") {
                    cameras.forEach { cam ->
                        Text("${cam.title} (#${cam.id})", color = GreenPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Hồ sơ", color = TextSecondary, fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        MonospaceBox(cam.videoProfiles.joinToString("\n"))
                        Spacer(modifier = Modifier.height(6.dp))
                        InfoSingleRow("Tốc độ khung hình tối đa", "${cam.maxFps} fps")
                        FeatureCheckRow("Chống rung video điện tử", cam.eisSupported)
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }
        }
    }
}
