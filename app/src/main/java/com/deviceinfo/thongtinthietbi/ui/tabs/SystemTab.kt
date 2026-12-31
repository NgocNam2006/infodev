package com.deviceinfo.thongtinthietbi.ui.tabs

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deviceinfo.thongtinthietbi.model.SystemInfo
import com.deviceinfo.thongtinthietbi.ui.components.ChipTag
import com.deviceinfo.thongtinthietbi.ui.components.FeatureCheckRow
import com.deviceinfo.thongtinthietbi.ui.components.InfoPairRow
import com.deviceinfo.thongtinthietbi.ui.components.InfoSingleRow
import com.deviceinfo.thongtinthietbi.ui.components.MonospaceBox
import com.deviceinfo.thongtinthietbi.ui.components.SectionCard
import com.deviceinfo.thongtinthietbi.ui.theme.GreenPrimary
import com.deviceinfo.thongtinthietbi.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SystemTab(sys: SystemInfo) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Thiết bị
        item {
            SectionCard(title = "Thiết bị") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Smartphone, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(52.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(sys.deviceDisplayName, color = GreenPrimary, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(modifier = Modifier.height(10.dp))
                InfoPairRow("Kiểu máy", sys.model, "Sản phẩm", sys.product)
                InfoPairRow("Thiết bị", sys.device, "Bo mạch", sys.board)
                InfoPairRow("Nhà sản xuất", sys.manufacturer, "Thương hiệu", sys.brand)
                InfoSingleRow("SKU", sys.sku)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Baseband", color = TextSecondary, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(4.dp))
                MonospaceBox(sys.baseband)
            }
        }

        // Hệ điều hành
        item {
            SectionCard(title = "Hệ điều hành") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Android, contentDescription = null, tint = GreenPrimary, modifier = Modifier.size(52.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(sys.androidVersion, color = GreenPrimary, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                        Text("(${sys.androidCodename})", color = GreenPrimary, fontSize = 18.sp)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipTag("API ${sys.apiLevel}")
                    ChipTag(sys.arch)
                    ChipTag(sys.instructionSet)
                }
                Spacer(modifier = Modifier.height(10.dp))
                InfoSingleRow("Vá bảo mật", sys.securityPatch)
                InfoSingleRow("Bản dựng", sys.buildId)
                InfoSingleRow("Ngày tạo bản dựng", sys.buildDate)
                InfoSingleRow("Kiến trúc", sys.arch)
                InfoSingleRow("Kiến trúc tập lệnh", sys.instructionSet)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Vân tay bản dựng", color = TextSecondary, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(4.dp))
                MonospaceBox(sys.fingerprint)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Kernel", color = TextSecondary, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(4.dp))
                MonospaceBox(sys.kernelVersion)
            }
        }

        // Cập nhật
        item {
            SectionCard(title = "Cập nhật") {
                InfoSingleRow("Phiên bản hiện tại", "${sys.androidVersion} (${sys.androidCodename})")
                FeatureCheckRow("Project Treble", sys.projectTreble)
                FeatureCheckRow("Phân vùng động", sys.dynamicPartitions)
                FeatureCheckRow("Cập nhật liền mạch", sys.seamlessUpdates)
                InfoSingleRow("Khe hoạt động", sys.activeSlot)
            }
        }

        // Bảo mật
        item {
            SectionCard(title = "Bảo mật") {
                InfoPairRow("Bootloader", sys.bootloaderState, "Truy cập root", sys.rootAccess)
            }
        }

        // Môi trường chạy & Môi trường
        item {
            SectionCard(title = "Môi trường chạy & Môi trường") {
                InfoSingleRow("Dịch vụ Google Play", sys.playServicesVersion)
                InfoSingleRow("Máy ảo Java", sys.javaVm)
                InfoSingleRow("Ngôn ngữ", sys.language)
                InfoSingleRow("Múi giờ", sys.timezone)
                InfoSingleRow("Gỡ lỗi USB", if (sys.usbDebugging) "Đã bật" else "Đã tắt")
                InfoSingleRow("Tùy chọn nhà phát triển", if (sys.developerOptions) "Đã bật" else "Đã tắt")
            }
        }

        // DRM
        item {
            SectionCard(title = "DRM (Widevine)") {
                InfoSingleRow("Nhà cung cấp", sys.widevineVendor)
                InfoSingleRow("Phiên bản", sys.widevineVersion)
                InfoSingleRow("Cấp độ bảo mật", sys.widevineSecurityLevel)
                InfoSingleRow("Cấp độ HDCP tối đa", sys.widevineHdcp)
            }
        }
    }
}
