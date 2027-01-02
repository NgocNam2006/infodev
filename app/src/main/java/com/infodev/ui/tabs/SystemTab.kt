package com.infodev.ui.tabs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.infodev.data.LogcatEntry
import com.infodev.data.SecurityAuditReport
import com.infodev.data.ShizukuHelper
import com.infodev.data.SystemProManager
import com.infodev.data.WakelockReport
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
import com.infodev.ui.theme.BentoBorder
import com.infodev.ui.theme.BentoCardAlt
import com.infodev.ui.theme.BentoCardBg
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.ObsidianBg
import com.infodev.ui.theme.RoseAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary
import com.infodev.ui.theme.VioletAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SystemTab(sys: SystemInfo, onExportSpecCard: (() -> Unit)? = null) {
    val context = LocalContext.current
    var showSensitiveIds by remember { mutableStateOf(false) }
    var secAudit by remember { mutableStateOf<SecurityAuditReport?>(null) }
    var expandAccApps by remember { mutableStateOf(false) }
    var expandOverlayApps by remember { mutableStateOf(false) }
    var wlReport by remember { mutableStateOf<WakelockReport?>(null) }
    var wlLoading by remember { mutableStateOf(false) }
    var showLogcatDialog by remember { mutableStateOf(false) }

    LaunchedEffect(sys.widevineSecurityLevel, sys.bootloaderState, sys.selinuxStatus) {
        Thread {
            val report = SystemProManager.runSecurityAudit(context, sys)
            Handler(Looper.getMainLooper()).post { secAudit = report }
        }.start()
    }

    if (showLogcatDialog) {
        LogcatViewerDialog(onDismiss = { showLogcatDialog = false })
    }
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

        // #22: Deep Security Audit & Watchdog
        item {
            val audit = secAudit
            val badgeText = audit?.let { "${it.score}/100" } ?: "..."
            val scoreColor = when {
                audit == null -> TextSecondary
                audit.score >= 80 -> EmeraldAccent
                audit.score >= 60 -> AmberAccent
                else -> RoseAccent
            }
            BentoCard(title = "Bảo mật & Watchdog", accent = scoreColor, badge = badgeText) {
                if (audit == null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CyanAccent)
                        Text("Đang kiểm tra Keystore, StrongBox & quyền nhạy cảm...", color = TextSecondary, fontSize = 12.sp)
                    }
                } else {
                    TelemetryRow("Đánh giá chung", "${audit.grade} (${audit.score}/100)", scoreColor)
                    TelemetryRow("StrongBox Chip", if (audit.hasStrongBox) "Có hỗ trợ" else "Không có", if (audit.hasStrongBox) EmeraldAccent else TextSecondary)
                    TelemetryRow("Keystore phần cứng", audit.keystoreDetail, if (audit.hasHardwareKeystore) EmeraldAccent else RoseAccent)
                    TelemetryRow("Widevine / HDCP", "${audit.widevineLevel} • ${audit.hdcpLevel}", CyanAccent)
                    TelemetryRow("Verified Boot (AVB)", audit.verifiedBoot)
                    TelemetryRow("SELinux", audit.selinuxStatus, if (audit.selinuxStatus.contains("Permissive", true)) AmberAccent else EmeraldAccent)

                    Spacer(modifier = Modifier.height(8.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(BentoCardAlt)
                            .clickable { expandAccApps = !expandAccApps }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Accessibility đang bật (${audit.enabledAccessibilityServices.size})",
                                color = if (audit.enabledAccessibilityServices.isNotEmpty()) AmberAccent else EmeraldAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                modifier = Modifier.weight(1f)
                            )
                            Text(if (expandAccApps) "Thu gọn" else "Xem", color = CyanAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        if (expandAccApps) {
                            Spacer(modifier = Modifier.height(4.dp))
                            if (audit.enabledAccessibilityServices.isEmpty()) {
                                Text("Không có dịch vụ Trợ năng nào đang hoạt động.", color = TextSecondary, fontSize = 11.sp)
                            } else {
                                audit.enabledAccessibilityServices.forEach { svc ->
                                    Text("• $svc", color = TextPrimary, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(BentoCardAlt)
                            .clickable { expandOverlayApps = !expandOverlayApps }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "App ngoài có quyền Overlay (${audit.thirdPartyOverlayApps.size})",
                                color = CyanAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                modifier = Modifier.weight(1f)
                            )
                            Text(if (expandOverlayApps) "Thu gọn" else "Xem", color = CyanAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        if (expandOverlayApps) {
                            Spacer(modifier = Modifier.height(4.dp))
                            if (audit.thirdPartyOverlayApps.isEmpty()) {
                                Text("Không có ứng dụng bên thứ 3 nào giữ quyền vẽ đè.", color = TextSecondary, fontSize = 11.sp)
                            } else {
                                audit.thirdPartyOverlayApps.take(20).forEach { app ->
                                    Text("• $app", color = TextPrimary, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, maxLines = 2)
                                }
                            }
                        }
                    }
                }
            }
        }

        // #9: Wakelock & Top CPU Drainers
        item {
            BentoCard(title = "Wakelock & Ăn CPU", accent = AmberAccent, badge = "Shizuku") {
                Text(
                    text = wlReport?.note ?: "Quét tiến trình ngốn CPU & Wakelock từ batterystats để dừng nhanh app ăn pin.",
                    color = TextSecondary,
                    fontSize = 11.5.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    enabled = !wlLoading,
                    onClick = {
                        wlLoading = true
                        Thread {
                            val rep = SystemProManager.collectWakelocksAndDrainers()
                            Handler(Looper.getMainLooper()).post {
                                wlReport = rep
                                wlLoading = false
                            }
                        }.start()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberAccent.copy(alpha = 0.2f), contentColor = AmberAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (wlLoading) "Đang quét..." else "Quét CPU & Wakelock", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, softWrap = false)
                }

                val rep = wlReport
                if (rep != null && rep.topProcesses.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("TOP TIẾN TRÌNH CPU", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    rep.topProcesses.forEach { p ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(BentoCardAlt)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                Text(p.processName, color = TextPrimary, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                Text("PID ${p.pid} • RAM ${p.memRes}", color = TextSecondary, fontSize = 10.sp, maxLines = 1)
                            }
                            Text(String.format("%.1f%%", p.cpuPercent), color = if (p.cpuPercent >= 25.0) RoseAccent else AmberAccent, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            if (p.isUserApp) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(RoseAccent.copy(alpha = 0.2f))
                                        .clickable {
                                            Thread {
                                                val ok = SystemProManager.forceStopPackage(p.processName)
                                                Handler(Looper.getMainLooper()).post {
                                                    Toast.makeText(context, if (ok) "Đã dừng ${p.processName.substringBefore(":")}" else "Không thể dừng tiến trình này", Toast.LENGTH_SHORT).show()
                                                }
                                            }.start()
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("Dừng", color = RoseAccent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
                if (rep != null && rep.wakeLocks.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("WAKELOCK ĐÁNG CHÚ Ý", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    rep.wakeLocks.forEach { w ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = (if (w.isPartial) "[P] " else "[K] ") + w.name,
                                color = if (w.isPartial) AmberAccent else TextSecondary,
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 2,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Text(
                                text = if (w.count > 0) "${w.durationText} (${w.count}x)" else w.durationText,
                                color = CyanAccent,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // #23: Live Logcat & Root dmesg Viewer
        item {
            BentoCard(title = "Logcat & dmesg", accent = CyanAccent, badge = "Pro Log") {
                Text(
                    text = "Xem nhật ký hệ thống Android (Logcat qua Shizuku) và Kernel log (dmesg khóa Root).",
                    color = TextSecondary,
                    fontSize = 11.5.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { showLogcatDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ObsidianBg),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.BugReport, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Mở trình xem Logcat / dmesg", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun LogcatViewerDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf("logcat") } // "logcat" or "dmesg"
    var minLevel by remember { mutableStateOf('W') }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var usedElevated by remember { mutableStateOf(false) }
    var entries by remember { mutableStateOf<List<LogcatEntry>>(emptyList()) }
    var dmesgText by remember { mutableStateOf("") }
    var hasRoot by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        hasRoot = withContext(Dispatchers.IO) { ShizukuHelper.hasVerifiedRootAccess() }
    }

    fun reload() {
        loading = true
        Thread {
            if (mode == "logcat") {
                val (elev, list) = SystemProManager.readLogcat(minLevel = minLevel, filterQuery = query, maxLines = 250)
                Handler(Looper.getMainLooper()).post {
                    usedElevated = elev
                    entries = list
                    loading = false
                }
            } else {
                val rootOk = ShizukuHelper.hasVerifiedRootAccess()
                val (_, txt) = SystemProManager.readRootDmesg(150)
                Handler(Looper.getMainLooper()).post {
                    hasRoot = rootOk
                    dmesgText = txt
                    loading = false
                }
            }
        }.start()
    }

    LaunchedEffect(mode, minLevel) {
        reload()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(18.dp))
                .background(BentoCardBg)
                .padding(14.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Trình xem Log hệ thống", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2, modifier = Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { reload() }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Tải lại", tint = CyanAccent, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = {
                            val raw = if (mode == "logcat") entries.joinToString("\n") { it.rawLine } else dmesgText
                            if (raw.isBlank()) {
                                Toast.makeText(context, "Chưa có log để xuất", Toast.LENGTH_SHORT).show()
                            } else {
                                SystemProManager.exportLogAndShare(context, raw, if (mode == "logcat") "InfoDev_Logcat" else "InfoDev_Dmesg")
                            }
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = "Xuất .log", tint = EmeraldAccent, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("logcat" to "Logcat [Shizuku]", "dmesg" to if (hasRoot) "dmesg [Root]" else "dmesg [Root 🔒]").forEach { (m, lbl) ->
                    val active = mode == m
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) CyanAccent.copy(alpha = 0.22f) else BentoCardAlt)
                            .clickable { mode = m }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(lbl, color = if (active) CyanAccent else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
            }

            if (mode == "logcat") {
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf('E', 'W', 'I', 'D', 'V').forEach { lvl ->
                        val active = minLevel == lvl
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (active) EmeraldAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                .clickable { minLevel = lvl }
                                .padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(lvl.toString(), color = if (active) EmeraldAccent else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Lọc package / từ khóa...", color = TextSecondary, fontSize = 12.sp, maxLines = 1) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanAccent,
                            unfocusedBorderColor = BentoBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { reload() },
                        colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = CyanAccent),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Lọc", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                Text(
                    text = if (usedElevated) "Nguồn: Shizuku/Root (${entries.size} dòng)" else "Không có Shizuku: chỉ đọc log của InfoDev (${entries.size} dòng)",
                    color = if (usedElevated) EmeraldAccent else AmberAccent,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianBg)
                    .padding(8.dp)
            ) {
                when {
                    loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = CyanAccent, strokeWidth = 2.dp)
                    }
                    mode == "dmesg" && !hasRoot -> Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(30.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Bị khóa: cần quyền Root (su uid=0)", color = AmberAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("Cấp quyền Root để xem log nhân Linux (dmesg).", color = TextSecondary, fontSize = 11.sp)
                    }
                    mode == "dmesg" -> {
                        val dmesgLines = remember(dmesgText) { dmesgText.lines() }
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            itemsIndexed(dmesgLines, key = { idx, _ -> "dmesg_$idx" }) { _, ln ->
                                Text(ln, color = CyanAccent, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace, lineHeight = 13.sp)
                            }
                        }
                    }
                    entries.isEmpty() -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Không có dòng log phù hợp bộ lọc.", color = TextSecondary, fontSize = 12.sp)
                    }
                    else -> LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        itemsIndexed(entries, key = { idx, e -> "log_${idx}_${e.pid}_${e.tag}" }) { _, e ->
                            val clr = when (e.level) {
                                'E', 'F', 'A' -> RoseAccent
                                'W' -> AmberAccent
                                'I' -> EmeraldAccent
                                else -> CyanAccent
                            }
                            Text(
                                text = "${e.level}/${e.tag}: ${e.message}",
                                color = clr,
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                lineHeight = 13.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = TextPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Đóng", maxLines = 1)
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
