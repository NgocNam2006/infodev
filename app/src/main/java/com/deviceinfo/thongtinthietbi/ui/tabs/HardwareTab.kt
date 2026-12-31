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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PhoneAndroid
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
import com.deviceinfo.thongtinthietbi.model.HardwareInfo
import com.deviceinfo.thongtinthietbi.ui.components.ChipTag
import com.deviceinfo.thongtinthietbi.ui.components.FeatureCheckRow
import com.deviceinfo.thongtinthietbi.ui.components.InfoPairRow
import com.deviceinfo.thongtinthietbi.ui.components.InfoSingleRow
import com.deviceinfo.thongtinthietbi.ui.components.MonospaceBox
import com.deviceinfo.thongtinthietbi.ui.components.SectionCard
import com.deviceinfo.thongtinthietbi.ui.components.UsageBar
import com.deviceinfo.thongtinthietbi.ui.theme.GreenPrimary
import com.deviceinfo.thongtinthietbi.ui.theme.TextPrimary
import com.deviceinfo.thongtinthietbi.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HardwareTab(hw: HardwareInfo) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Vi xử lý (CPU)
        item {
            SectionCard(title = "Vi xử lý") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Memory, contentDescription = null, tint = GreenPrimary, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(text = hw.socName, color = GreenPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipTag("${hw.coreCount} nhân")
                    ChipTag(if (hw.is64Bit) "64-bit" else "32-bit")
                    ChipTag(hw.abi)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFF3F4F3))
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Cấu hình CPU", color = TextSecondary, fontSize = 13.sp)
                        hw.clusters.forEach { cluster ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(Color(cluster.colorHex))
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("${cluster.coreCount}× ${cluster.name}", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                }
                                Text("${cluster.minMhz}-${cluster.maxMhz} MHz", fontSize = 14.sp, color = TextPrimary)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                InfoPairRow("Nhà cung cấp", hw.socVendor, "Phần cứng", hw.hardware)
                InfoPairRow("Kiến trúc", hw.architecture, "ABI", hw.abi)
                InfoPairRow("Governor", hw.governor, "ABI hỗ trợ", hw.supportedAbis)
            }
        }

        // GPU & API đồ họa
        item {
            SectionCard(title = "GPU") {
                Text(text = hw.gpuName, color = GreenPrimary, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(8.dp))
                InfoPairRow("Nhà cung cấp", hw.gpuVendor, "OpenGL", hw.openGlVersion)
                InfoSingleRow("Hỗ trợ Vulkan", if (hw.vulkanSupported) "Có" else "Không")
            }
        }

        // Màn hình
        item {
            SectionCard(title = "Màn hình") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, tint = GreenPrimary, modifier = Modifier.size(44.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("${hw.screenWidth} x ${hw.screenHeight}", color = GreenPrimary, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                        Text("${hw.screenRefreshRateHz} Hz • ${hw.screenPpi} ppi", fontSize = 14.sp, color = TextPrimary)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipTag(String.format("%.2f\"", hw.screenInches))
                    ChipTag(hw.densityBucket)
                    if (hw.hdrCapabilities.isNotEmpty()) ChipTag("HDR")
                }
                Spacer(modifier = Modifier.height(10.dp))
                InfoPairRow(
                    "Độ phân giải hiện tại", "${hw.screenWidth} x ${hw.screenHeight} @ ${hw.screenRefreshRateHz} Hz",
                    "Kích thước", String.format("%.2f in", hw.screenInches)
                )
                InfoPairRow(
                    "Tỷ lệ khung hình", hw.aspectRatio,
                    "Tần số quét hỗ trợ", hw.supportedRefreshRates
                )
                InfoPairRow(
                    "Mật độ (dpi)", "${hw.densityDpi} dpi (${hw.densityBucket})",
                    "Gam màu rộng", if (hw.wideColorGamut) "Có" else "Không"
                )
                if (hw.hdrCapabilities.isNotEmpty()) {
                    InfoSingleRow("Hỗ trợ HDR", hw.hdrCapabilities.joinToString("\n"))
                }
            }
        }

        // Bộ nhớ (RAM & ZRAM)
        item {
            SectionCard(title = "Bộ nhớ") {
                InfoSingleRow("Dung lượng RAM", String.format("%.2f GB", hw.ramTotalGb))
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("RAM", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                    Text(String.format("%.2f GB tổng", hw.ramTotalGb), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(modifier = Modifier.height(4.dp))
                UsageBar(if (hw.ramTotalGb > 0) (hw.ramUsedGb / hw.ramTotalGb).toFloat() else 0f)
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(String.format("%.2f GB đã dùng", hw.ramUsedGb), fontSize = 12.sp, color = TextSecondary)
                    Text(String.format("%.2f GB còn trống", hw.ramFreeGb), fontSize = 12.sp, color = TextSecondary)
                }
                if (hw.zramTotalGb > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("ZRAM", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        Text(String.format("%.2f GB tổng", hw.zramTotalGb), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    UsageBar((hw.zramUsedGb / hw.zramTotalGb).toFloat())
                }
            }
        }

        // Dung lượng lưu trữ
        item {
            SectionCard(title = "Dung lượng lưu trữ") {
                InfoSingleRow("Kích cỡ", String.format("%.0f GB", hw.storageTotalGb))
                Spacer(modifier = Modifier.height(6.dp))
                UsageBar(if (hw.storageTotalGb > 0) (hw.storageUsedGb / hw.storageTotalGb).toFloat() else 0f)
                Spacer(modifier = Modifier.height(8.dp))
                InfoSingleRow("Ứng dụng và dữ liệu", String.format("%.1f GB", hw.appsDataGb))
                InfoSingleRow("Hệ thống", String.format("%.1f GB", hw.systemStorageGb))
                InfoSingleRow("Còn trống", String.format("%.2f GB", hw.storageFreeGb))
            }
        }

        // Bluetooth
        item {
            SectionCard(title = "Bluetooth") {
                Text("Tính năng Bluetooth 4 & 5", color = GreenPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(6.dp))
                FeatureCheckRow("Bluetooth LE (Năng lượng thấp)", hw.bluetoothLe)
                FeatureCheckRow("Đa quảng bá", hw.bluetoothMultiAdv)
                FeatureCheckRow("Bộ lọc giảm tải", hw.bluetoothOffloadFilter)
                FeatureCheckRow("Quét giảm tải hàng loạt", hw.bluetoothOffloadScan)
                FeatureCheckRow("Quảng bá định kỳ LE", hw.bluetoothPeriodicAdv)
                FeatureCheckRow("Quảng bá mở rộng LE", hw.bluetoothExtendedAdv)
                FeatureCheckRow("LE 2M PHY (tốc độ cao)", hw.bluetoothLe2M)
                FeatureCheckRow("LE Coded PHY (tầm xa)", hw.bluetoothLeCoded)
                FeatureCheckRow("Hỗ trợ LE Audio", hw.bluetoothLeAudio)
            }
        }

        // Âm thanh & Codecs
        item {
            SectionCard(title = "Âm thanh & Bộ mã hóa") {
                FeatureCheckRow("Âm thanh độ trễ thấp", hw.audioLowLatency)
                FeatureCheckRow("Hỗ trợ âm thanh chuyên nghiệp", hw.audioPro)
                FeatureCheckRow("Hỗ trợ MIDI", hw.audioMidi)
                InfoSingleRow("Tần số lấy mẫu đầu ra", "${hw.audioOutputSampleRate / 1000} kHz")
                if (hw.audioCodecs.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Bộ mã hóa âm thanh", color = GreenPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Spacer(modifier = Modifier.height(4.dp))
                    MonospaceBox(hw.audioCodecs.joinToString(", "))
                }
                if (hw.videoCodecs.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Bộ mã hóa video", color = GreenPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Spacer(modifier = Modifier.height(4.dp))
                    MonospaceBox(hw.videoCodecs.joinToString("\n"))
                }
            }
        }

        // Khác
        item {
            SectionCard(title = "Khác") {
                FeatureCheckRow("Hỗ trợ USB host", hw.usbHost)
                FeatureCheckRow("Hỗ trợ phụ kiện USB", hw.usbAccessory)
                FeatureCheckRow("Vân tay", hw.fingerprint)
                FeatureCheckRow("Nhận dạng khuôn mặt", hw.faceAuth)
                FeatureCheckRow("Máy phát hồng ngoại", hw.irBlaster)
                FeatureCheckRow("Hỗ trợ UWB", hw.uwb)
                FeatureCheckRow("Hỗ trợ NFC", hw.nfc)
                FeatureCheckRow("Hỗ trợ NFC an toàn", hw.nfcSecure)
                FeatureCheckRow("GPS", hw.gps)
            }
        }
    }
}
