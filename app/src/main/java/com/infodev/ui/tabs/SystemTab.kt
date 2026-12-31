package com.infodev.ui.tabs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infodev.data.ShizukuHelper
import com.infodev.model.SystemInfo
import com.infodev.ui.components.BentoCard
import com.infodev.ui.components.ChipTag
import com.infodev.ui.components.FeatureCheckRow
import com.infodev.ui.components.InfoPairRow
import com.infodev.ui.components.MonospaceBox
import com.infodev.ui.components.TelemetryRow
import com.infodev.ui.theme.AmberAccent
import com.infodev.ui.theme.BentoCardAlt
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary
import com.infodev.ui.theme.VioletAccent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SystemTab(sys: SystemInfo) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            BentoCard(title = "Kiểm tra ROM", accent = CyanAccent, badge = sys.romRegion) {
                TelemetryRow("Loại ROM", sys.romType, CyanAccent)
                TelemetryRow("Khu vực / Phiên bản", sys.romRegion)
                TelemetryRow("Mã phiên bản ROM", sys.romVersion, EmeraldAccent)
                TelemetryRow("Build Tags", sys.romBuildTags)
            }
        }

        item {
            BentoCard(title = "Thông tin máy", accent = CyanAccent) {
                Text(sys.deviceDisplayName, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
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
                        Text("TÊN MÁY", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(sys.deviceDisplayName, color = CyanAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Column(
                        modifier = Modifier
                            .weight(0.75f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(BentoCardAlt)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("MÃ MÁY", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(sys.model, color = EmeraldAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(BentoCardAlt)
                        .clickable {
                            if (!sys.shizukuGranted) {
                                ShizukuHelper.requestPermission(context)
                            } else if (sys.fastbootSerial != "N/A") {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Fastboot Serial", sys.fastbootSerial))
                                Toast.makeText(context, "Đã sao chép Serial: ${sys.fastbootSerial}", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("SERIAL FASTBOOT (SHIZUKU / ROOT)", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (sys.shizukuGranted) sys.fastbootSerial else "N/A (Bấm cấp Shizuku / Root)",
                            color = if (sys.shizukuGranted) CyanAccent else AmberAccent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    if (sys.shizukuGranted && sys.fastbootSerial != "N/A") {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "Sao chép Serial",
                            tint = CyanAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                InfoPairRow("Sản phẩm", sys.product, "Thiết bị", sys.device)
                InfoPairRow("Bo mạch", sys.board, "SKU", sys.sku)
                InfoPairRow("Nhà sản xuất", sys.manufacturer, "Thương hiệu", sys.brand)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Baseband", color = TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(4.dp))
                MonospaceBox(sys.baseband)
            }
        }

        item {
            BentoCard(title = "Hệ điều hành", accent = EmeraldAccent, badge = "API ${sys.apiLevel}") {
                Text("${sys.androidVersion} (${sys.androidCodename})", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipTag("API ${sys.apiLevel}", EmeraldAccent)
                    ChipTag(sys.arch, CyanAccent)
                    ChipTag(sys.instructionSet, VioletAccent)
                }
                Spacer(modifier = Modifier.height(10.dp))
                TelemetryRow("Vá bảo mật", sys.securityPatch)
                TelemetryRow("Bản dựng", sys.buildId)
                TelemetryRow("Ngày tạo", sys.buildDate)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Fingerprint", color = TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(4.dp))
                MonospaceBox(sys.fingerprint)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Kernel", color = TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(4.dp))
                MonospaceBox(sys.kernelVersion)
            }
        }

        item {
            BentoCard(title = "Cập nhật & Bảo mật", accent = VioletAccent) {
                FeatureCheckRow("Project Treble", sys.projectTreble)
                FeatureCheckRow("Phân vùng động", sys.dynamicPartitions)
                FeatureCheckRow("Cập nhật liền mạch (A/B)", sys.seamlessUpdates)
                TelemetryRow("Khe hoạt động", sys.activeSlot)
                TelemetryRow("Bootloader", sys.bootloaderState, if (sys.bootloaderState.contains("mở khóa", true)) com.infodev.ui.theme.AmberAccent else EmeraldAccent)
                if (sys.bootloaderDetails.isNotEmpty()) {
                    MonospaceBox(sys.bootloaderDetails)
                }
                TelemetryRow("Quyền Root", sys.rootAccess)
            }
        }

        item {
            BentoCard(title = "Môi trường & Widevine DRM", accent = CyanAccent) {
                TelemetryRow("Google Play Services", sys.playServicesVersion)
                TelemetryRow("Máy ảo Java", sys.javaVm)
                TelemetryRow("Ngôn ngữ", sys.language)
                TelemetryRow("Múi giờ", sys.timezone)
                TelemetryRow("Gỡ lỗi USB", if (sys.usbDebugging) "Đã bật" else "Đã tắt")
                TelemetryRow("Widevine", "${sys.widevineVendor} (${sys.widevineSecurityLevel})")
                TelemetryRow("Phiên bản DRM", sys.widevineVersion)
                TelemetryRow("HDCP tối đa", sys.widevineHdcp)
            }
        }
    }
}
