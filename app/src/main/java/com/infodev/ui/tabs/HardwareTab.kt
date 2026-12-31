package com.infodev.ui.tabs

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infodev.model.HardwareInfo
import com.infodev.ui.components.BentoCard
import com.infodev.ui.components.ChipTag
import com.infodev.ui.components.FeatureCheckRow
import com.infodev.ui.components.InfoPairRow
import com.infodev.ui.components.MonospaceBox
import com.infodev.ui.components.TelemetryRow
import com.infodev.ui.components.UsageBar
import com.infodev.ui.theme.AmberAccent
import com.infodev.ui.theme.BentoCardAlt
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary
import com.infodev.ui.theme.VioletAccent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HardwareTab(hw: HardwareInfo) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            BentoCard(title = "Vi xử lý (SoC)", accent = CyanAccent, badge = "${hw.coreCount} NHÂN") {
                Text(hw.socName, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(BentoCardAlt)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("TÊN CPU", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(hw.socName, color = CyanAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Column(
                        modifier = Modifier
                            .weight(0.75f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(BentoCardAlt)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("MÃ CPU", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(hw.socCode.ifEmpty { hw.hardware }, color = EmeraldAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipTag("${hw.coreCount} nhân", CyanAccent)
                    ChipTag(if (hw.is64Bit) "64-bit" else "32-bit", EmeraldAccent)
                    ChipTag(hw.abi, VioletAccent)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BentoCardAlt)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("CỤM NHÂN CPU", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    hw.clusters.forEach { cluster ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(Color(cluster.colorHex))
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("${cluster.coreCount}× ${cluster.name}", color = TextPrimary, fontSize = 13.sp)
                            }
                            Text(
                                "${cluster.minMhz}-${cluster.maxMhz} MHz",
                                color = CyanAccent,
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                InfoPairRow("Nhà cung cấp", hw.socVendor, "Phần cứng", hw.hardware)
                InfoPairRow("Kiến trúc", hw.architecture, "Governor", hw.governor)
                TelemetryRow("ABI hỗ trợ", hw.supportedAbis)
            }
        }

        item {
            BentoCard(title = "Đồ họa (GPU)", accent = VioletAccent, badge = hw.gpuVendor) {
                Text(hw.gpuName, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                TelemetryRow("Tên GPU", hw.gpuName, VioletAccent)
                TelemetryRow("Nhà cung cấp", hw.gpuVendor)
                TelemetryRow("OpenGL", hw.openGlVersion)
                TelemetryRow("Vulkan API", if (hw.vulkanSupported) "Hỗ trợ" else "Không")
            }
        }

        item {
            BentoCard(title = "Màn hình", accent = CyanAccent, badge = "${hw.screenRefreshRateHz} Hz") {
                Text("${hw.screenWidth} × ${hw.screenHeight}", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipTag(String.format("%.2f\"", hw.screenInches), CyanAccent)
                    ChipTag("${hw.screenPpi} ppi (${hw.densityBucket})", EmeraldAccent)
                    if (hw.hdrCapabilities.isNotEmpty()) ChipTag("HDR", AmberAccent)
                }
                Spacer(modifier = Modifier.height(10.dp))
                TelemetryRow("Tỷ lệ khung hình", hw.aspectRatio)
                TelemetryRow("Tần số quét hỗ trợ", hw.supportedRefreshRates)
                TelemetryRow("Gam màu rộng", if (hw.wideColorGamut) "Có" else "Không")
                if (hw.hdrCapabilities.isNotEmpty()) {
                    TelemetryRow("HDR", hw.hdrCapabilities.joinToString(", "))
                }
            }
        }

        item {
            BentoCard(title = "Bộ nhớ & Lưu trữ", accent = EmeraldAccent) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("RAM (${hw.ramPercent}%)", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(String.format("%.2f / %.2f GB", hw.ramUsedGb, hw.ramTotalGb), color = EmeraldAccent, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                }
                Spacer(modifier = Modifier.height(5.dp))
                UsageBar(if (hw.ramTotalGb > 0) (hw.ramUsedGb / hw.ramTotalGb).toFloat() else 0f, EmeraldAccent)
                if (hw.zramTotalGb > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("ZRAM", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(String.format("%.2f / %.2f GB", hw.zramUsedGb, hw.zramTotalGb), color = CyanAccent, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    UsageBar((hw.zramUsedGb / hw.zramTotalGb).toFloat(), CyanAccent)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Lưu trữ (${hw.storagePercent}%)", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(String.format("%.0f / %.0f GB", hw.storageUsedGb, hw.storageTotalGb), color = VioletAccent, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                }
                Spacer(modifier = Modifier.height(5.dp))
                UsageBar(if (hw.storageTotalGb > 0) (hw.storageUsedGb / hw.storageTotalGb).toFloat() else 0f, VioletAccent)
                Spacer(modifier = Modifier.height(8.dp))
                TelemetryRow("Còn trống", String.format("%.2f GB", hw.storageFreeGb))
            }
        }

        item {
            BentoCard(title = "Bluetooth & Âm thanh", accent = CyanAccent) {
                FeatureCheckRow("Bluetooth LE", hw.bluetoothLe)
                FeatureCheckRow("LE 2M PHY (tốc độ cao)", hw.bluetoothLe2M)
                FeatureCheckRow("LE Coded PHY (tầm xa)", hw.bluetoothLeCoded)
                FeatureCheckRow("LE Audio", hw.bluetoothLeAudio)
                FeatureCheckRow("Âm thanh độ trễ thấp", hw.audioLowLatency)
                FeatureCheckRow("Hỗ trợ MIDI", hw.audioMidi)
                TelemetryRow("Tần số lấy mẫu", "${hw.audioOutputSampleRate / 1000} kHz")
                if (hw.audioCodecs.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    MonospaceBox("Audio: ${hw.audioCodecs.joinToString(", ")}")
                }
                if (hw.videoCodecs.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    MonospaceBox(hw.videoCodecs.joinToString("\n"))
                }
            }
        }

        item {
            BentoCard(title = "Tính năng phần cứng khác", accent = EmeraldAccent) {
                FeatureCheckRow("USB Host / OTG", hw.usbHost)
                FeatureCheckRow("Vân tay", hw.fingerprint)
                FeatureCheckRow("Nhận dạng khuôn mặt", hw.faceAuth)
                FeatureCheckRow("Hồng ngoại (IR)", hw.irBlaster)
                FeatureCheckRow("UWB", hw.uwb)
                FeatureCheckRow("NFC", hw.nfc)
                FeatureCheckRow("GPS", hw.gps)
            }
        }
    }
}
