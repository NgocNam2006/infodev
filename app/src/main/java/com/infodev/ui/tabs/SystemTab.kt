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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.infodev.ui.components.BrandLogoBadge
import com.infodev.ui.components.ChipTag
import com.infodev.ui.components.FeatureCheckRow
import com.infodev.ui.components.InfoPairRow
import com.infodev.ui.components.MonospaceBox
import com.infodev.ui.components.TelemetryRow
import com.infodev.ui.components.androidLogoForSdk
import com.infodev.ui.theme.AmberAccent
import com.infodev.ui.theme.BentoCardAlt
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.ObsidianBg
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary
import com.infodev.ui.theme.VioletAccent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SystemTab(sys: SystemInfo, onExportSpecCard: (() -> Unit)? = null) {
    val context = LocalContext.current
    var showSensitiveIds by remember { mutableStateOf(false) }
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
                TelemetryRow("Phiên bản phần cứng", sys.hardwareVersion, CyanAccent)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (sys.activationDate.startsWith("N/A")) {
                                Modifier.clickable { ShizukuHelper.requestPermission(context) }
                            } else {
                                Modifier
                            }
                        )
                ) {
                    TelemetryRow(
                        label = "Ngày kích hoạt",
                        value = sys.activationDate,
                        valueColor = if (sys.activationDate.startsWith("N/A")) AmberAccent else EmeraldAccent
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text("Phiên bản dải tần cơ sở (Baseband)", color = TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(4.dp))
                MonospaceBox(sys.baseband)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Phiên bản Kernel", color = TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(4.dp))
                MonospaceBox(sys.kernelVersion)
            }
        }

        item {
            BentoCard(title = "Định danh thiết bị (IMEI & S/N)", accent = VioletAccent) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (showSensitiveIds) "Đang hiển thị thông tin nhạy cảm" else "Mặc định ẩn để bảo mật",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(BentoCardAlt)
                            .clickable { showSensitiveIds = !showSensitiveIds }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (showSensitiveIds) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (showSensitiveIds) "Ẩn" else "Hiện",
                            tint = CyanAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (showSensitiveIds) "Ẩn" else "Hiện",
                            color = CyanAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                SensitiveIdRow(
                    label = "IMEI 1",
                    value = sys.imei1,
                    revealed = showSensitiveIds,
                    shizukuGranted = sys.shizukuGranted,
                    context = context
                )
                Spacer(modifier = Modifier.height(8.dp))
                SensitiveIdRow(
                    label = "IMEI 2",
                    value = sys.imei2,
                    revealed = showSensitiveIds,
                    shizukuGranted = sys.shizukuGranted,
                    context = context
                )
                Spacer(modifier = Modifier.height(8.dp))
                SensitiveIdRow(
                    label = "S/N (Serial Number)",
                    value = sys.deviceSn,
                    revealed = showSensitiveIds,
                    shizukuGranted = sys.shizukuGranted,
                    context = context
                )
            }
        }

        item {
            val androidLogo = androidLogoForSdk(sys.apiLevel)
            BentoCard(title = "Hệ điều hành", accent = EmeraldAccent, badge = "API ${sys.apiLevel}") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BrandLogoBadge(
                        resId = androidLogo.resId,
                        contentDescription = sys.androidVersion,
                        isSquare = androidLogo.isSquare,
                        sizeDp = 46.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(sys.androidVersion, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = sys.androidCodename,
                            color = EmeraldAccent,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipTag("API ${sys.apiLevel}", EmeraldAccent)
                    ChipTag(sys.arch, CyanAccent)
                    ChipTag(sys.instructionSet, VioletAccent)
                }
                Spacer(modifier = Modifier.height(10.dp))
                TelemetryRow("Tên riêng (Codename)", sys.androidCodename, EmeraldAccent)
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
                TelemetryRow(
                    "SELinux",
                    sys.selinuxStatus,
                    if (sys.selinuxStatus.contains("Permissive", true)) AmberAccent else EmeraldAccent
                )
                TelemetryRow("AVB / DM-Verity", sys.avbStatus)
                TelemetryRow("Quyền Root", sys.rootAccess)
                if (sys.rootModules.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Module Magisk / KernelSU (${sys.rootModules.size})", color = TextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    MonospaceBox(sys.rootModules.joinToString(", "))
                }
                if (onExportSpecCard != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onExportSpecCard,
                        colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ObsidianBg),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Xuất ảnh cấu hình máy (Spec Card PNG)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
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

@Composable
private fun SensitiveIdRow(
    label: String,
    value: String,
    revealed: Boolean,
    shizukuGranted: Boolean,
    context: Context
) {
    val isUnavailable = value == "N/A" || value.isBlank() || value.startsWith("Không thể")
    val isAvailable = !isUnavailable
    val displayText = when {
        !revealed -> "•••••••••••••••"
        isAvailable -> value
        value.startsWith("Không thể") -> value
        !shizukuGranted -> "N/A (Bấm cấp Shizuku / Root)"
        else -> "Không thể lấy được thông tin"
    }
    val textColor = when {
        !revealed -> TextSecondary
        isAvailable -> CyanAccent
        !shizukuGranted -> AmberAccent
        else -> TextSecondary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(BentoCardAlt)
            .clickable {
                if (!isAvailable && !shizukuGranted) {
                    ShizukuHelper.requestPermission(context)
                } else if (isAvailable) {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText(label, value))
                    Toast.makeText(context, "Đã sao chép $label", Toast.LENGTH_SHORT).show()
                }
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = displayText,
                color = textColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
        if (isAvailable) {
            Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = "Sao chép $label",
                tint = CyanAccent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
