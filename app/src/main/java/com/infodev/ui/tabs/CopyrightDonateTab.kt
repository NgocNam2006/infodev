package com.infodev.ui.tabs

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Copyright
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infodev.R
import com.infodev.data.AppPrefs
import com.infodev.data.BackupAndSnapshotManager
import com.infodev.data.DevicePerfSnapshot
import com.infodev.data.OtaReleaseInfo
import com.infodev.data.OtaUpdater
import com.infodev.model.DeviceDashboardState
import com.infodev.ui.components.BentoCard
import com.infodev.ui.components.OtaUpdateDialog
import com.infodev.ui.components.TelemetryRow
import com.infodev.ui.components.WidgetLivePreviewCard
import com.infodev.ui.theme.AmberAccent
import com.infodev.ui.theme.BentoBorder
import com.infodev.ui.theme.BentoCardAlt
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.ObsidianBg
import com.infodev.ui.theme.RoseAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary
import com.infodev.ui.theme.VioletAccent
import com.infodev.widget.refreshAllInfoDevWidgets
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CopyrightDonateTab(state: DeviceDashboardState = DeviceDashboardState()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appCfg by AppPrefs.state.collectAsState()
    var checkingOta by remember { mutableStateOf(false) }
    var otaDialogRelease by remember { mutableStateOf<OtaReleaseInfo?>(null) }
    var snapshots by remember { mutableStateOf<List<DevicePerfSnapshot>>(BackupAndSnapshotManager.loadSnapshots(context)) }
    var snapshotLabel by remember { mutableStateOf("") }
    var snapIdxA by remember { mutableIntStateOf(0) }
    var snapIdxB by remember { mutableIntStateOf(1) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val json = BackupAndSnapshotManager.exportAllConfigJson(context)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Đã sao lưu cấu hình InfoDev thành công!", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, "Lỗi lưu file: ${err.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val res = BackupAndSnapshotManager.importAllConfigJson(context, json)
                res.onSuccess { count ->
                    scope.launch { refreshAllInfoDevWidgets(context) }
                    Toast.makeText(context, "Đã khôi phục $count mục cấu hình!", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, "File không hợp lệ: ${err.message}", Toast.LENGTH_SHORT).show()
                }
            }.onFailure { err ->
                Toast.makeText(context, "Lỗi đọc file: ${err.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    if (otaDialogRelease != null) {
        OtaUpdateDialog(release = otaDialogRelease!!, onDismiss = { otaDialogRelease = null })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 0. Personalization, Theme Engine 3.0 & Widget Studio (v1.1)
        item {
            BentoCard(
                title = AppPrefs.tr("Giao diện & Widget Studio", "Theme & Widget Studio"),
                accent = CyanAccent,
                badge = "Bento 3.0"
            ) {
                Text(
                    text = AppPrefs.tr("Chế độ màu", "Theme Mode"),
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "dark" to AppPrefs.tr("Tối", "Dark"),
                        "light" to AppPrefs.tr("Sáng", "Light"),
                        "system" to AppPrefs.tr("Hệ thống", "System")
                    ).forEach { (key, lbl) ->
                        val active = appCfg.themeMode == key
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) CyanAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                .clickable { AppPrefs.save(context, appCfg.copy(themeMode = key)) }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(lbl, color = if (active) CyanAccent else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = AppPrefs.tr("Phong cách thẻ (UI Style)", "Card UI Style"),
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "bento" to "Bento 3.0",
                        "glass" to AppPrefs.tr("Kính mờ", "Glass"),
                        "cyber" to "Cyber"
                    ).forEach { (key, lbl) ->
                        val active = appCfg.uiStyle == key
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) VioletAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                .clickable { AppPrefs.save(context, appCfg.copy(uiStyle = key)) }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(lbl, color = if (active) VioletAccent else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = AppPrefs.tr("Màu chủ đạo (Accent)", "Accent Color"),
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        Triple("cyan", "Cyan", Color(0xFF00E5FF)),
                        Triple("crimson", "Crimson", Color(0xFFF43F5E)),
                        Triple("violet", "Violet", Color(0xFFA855F7)),
                        Triple("emerald", "Emerald", Color(0xFF10B981))
                    ).forEach { (key, lbl, clr) ->
                        val active = !appCfg.useDynamicColor && appCfg.accentPreset == key
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) clr.copy(alpha = 0.24f) else BentoCardAlt)
                                .clickable { AppPrefs.save(context, appCfg.copy(accentPreset = key, useDynamicColor = false)) }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(lbl, color = if (active) clr else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = AppPrefs.tr("Material You (Màu theo hình nền)", "Material You Dynamic Color"),
                            color = TextPrimary,
                            fontSize = 12.5.sp,
                            maxLines = 2,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Switch(
                            checked = appCfg.useDynamicColor,
                            onCheckedChange = { checked ->
                                AppPrefs.save(context, appCfg.copy(useDynamicColor = checked))
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = CyanAccent, checkedTrackColor = CyanAccent.copy(alpha = 0.3f))
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = AppPrefs.tr("Nền AMOLED Thuần đen (#000000)", "Pure Black AMOLED (#000000)"),
                        color = TextPrimary,
                        fontSize = 12.5.sp,
                        maxLines = 2,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Switch(
                        checked = appCfg.amoledPureBlack,
                        onCheckedChange = { checked ->
                            AppPrefs.save(context, appCfg.copy(amoledPureBlack = checked))
                            scope.launch { refreshAllInfoDevWidgets(context) }
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = CyanAccent, checkedTrackColor = CyanAccent.copy(alpha = 0.3f))
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = AppPrefs.tr("Thanh điều hướng nổi (Bottom Bar)", "Floating Bottom Pill Bar"),
                        color = TextPrimary,
                        fontSize = 12.5.sp,
                        maxLines = 2,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Switch(
                        checked = appCfg.showBottomNavBar,
                        onCheckedChange = { checked ->
                            AppPrefs.save(context, appCfg.copy(showBottomNavBar = checked))
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = CyanAccent, checkedTrackColor = CyanAccent.copy(alpha = 0.3f))
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = AppPrefs.tr("Giảm hiệu ứng chuyển động", "Reduce Motion"),
                        color = TextPrimary,
                        fontSize = 12.5.sp,
                        maxLines = 2,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Switch(
                        checked = appCfg.reduceMotion,
                        onCheckedChange = { checked ->
                            AppPrefs.save(context, appCfg.copy(reduceMotion = checked))
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = CyanAccent, checkedTrackColor = CyanAccent.copy(alpha = 0.3f))
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = AppPrefs.tr("Ngôn ngữ ứng dụng", "App Language"),
                        color = TextPrimary,
                        fontSize = 12.5.sp,
                        maxLines = 2,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("vi" to "Tiếng Việt", "en" to "English").forEach { (code, lbl) ->
                            val active = appCfg.language == code
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) CyanAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                    .clickable { AppPrefs.save(context, appCfg.copy(language = code)) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(lbl, color = if (active) CyanAccent else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                WidgetLivePreviewCard(appCfg = appCfg, state = state)
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = AppPrefs.tr("Độ mờ nền Glance Widget", "Widget Background Opacity"),
                        color = TextSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 2,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Text("${appCfg.widgetBgAlpha}%", color = CyanAccent, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = appCfg.widgetBgAlpha.toFloat(),
                    onValueChange = { AppPrefs.save(context, appCfg.copy(widgetBgAlpha = it.toInt().coerceIn(35, 100))) },
                    onValueChangeFinished = { scope.launch { refreshAllInfoDevWidgets(context) } },
                    valueRange = 35f..100f,
                    colors = SliderDefaults.colors(thumbColor = CyanAccent, activeTrackColor = CyanAccent)
                )
            }
        }

        // 0b. #24 Backup & Restore InfoDev JSON
        item {
            BentoCard(
                title = AppPrefs.tr("Sao lưu & Khôi phục JSON", "Backup & Restore JSON"),
                accent = CyanAccent,
                badge = "Config"
            ) {
                Text(
                    text = AppPrefs.tr(
                        "Xuất hoặc nhập toàn bộ giao diện, hồ sơ game, cấu hình HUD, ngưỡng pin, luật nhiệt & danh sách Debloater.",
                        "Export or restore themes, game profiles, HUD settings, battery guard, thermal rules & debloat trash."
                    ),
                    color = TextSecondary,
                    fontSize = 11.5.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { exportBackupLauncher.launch("infodev_backup_v1.3.4.4.json") },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ObsidianBg),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 9.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Lưu JSON", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/*")) },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent.copy(alpha = 0.2f), contentColor = EmeraldAccent),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 9.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Khôi phục", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = {
                            val ok = BackupAndSnapshotManager.shareBackupJson(context)
                            if (!ok) Toast.makeText(context, "Không thể chia sẻ JSON", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = TextPrimary),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = "Chia sẻ", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // 0c. #25 ROM & Kernel Performance Snapshot Compare
        item {
            val sdf = remember { SimpleDateFormat("dd/MM HH:mm", Locale("vi", "VN")) }
            BentoCard(
                title = AppPrefs.tr("So sánh Bản chụp Hiệu năng", "ROM & Kernel Snapshots"),
                accent = VioletAccent,
                badge = "${snapshots.size} bản"
            ) {
                Text(
                    text = "Lưu điểm chuẩn (CPU/GPU/UFS/Game FPS + ROM/Kernel) để so sánh trước và sau khi cập nhật ROM hoặc Kernel.",
                    color = TextSecondary,
                    fontSize = 11.5.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = snapshotLabel,
                        onValueChange = { snapshotLabel = it },
                        placeholder = { Text("VD: Stock OS4 / Kernel mới", color = TextSecondary, fontSize = 11.5.sp, maxLines = 2) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VioletAccent,
                            unfocusedBorderColor = BentoBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            BackupAndSnapshotManager.captureCurrentSnapshot(context, state, snapshotLabel)
                            snapshots = BackupAndSnapshotManager.loadSnapshots(context)
                            snapshotLabel = ""
                            Toast.makeText(context, "Đã lưu bản chụp hiệu năng!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VioletAccent, contentColor = ObsidianBg),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Chụp", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }

                if (snapshots.size >= 2) {
                    val safeA = snapIdxA.coerceIn(0, snapshots.lastIndex)
                    val safeB = snapIdxB.coerceIn(0, snapshots.lastIndex)
                    val sA = snapshots[safeA]
                    val sB = snapshots[safeB]
                    val delta = BackupAndSnapshotManager.compareSnapshots(sA, sB)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(BentoCardAlt)
                                .clickable { snapIdxA = (safeA + 1) % snapshots.size }
                                .padding(8.dp)
                        ) {
                            Text("A: ${sA.label}", color = CyanAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(BentoCardAlt)
                                .clickable { snapIdxB = (safeB + 1) % snapshots.size }
                                .padding(8.dp)
                        ) {
                            Text("B: ${sB.label}", color = AmberAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    TelemetryRow("GPU 3D Score", "${sA.gpuScore} → ${sB.gpuScore} (${if (delta.gpuScoreDiff >= 0) "+" else ""}${delta.gpuScoreDiff})", if (delta.gpuScoreDiff >= 0) EmeraldAccent else RoseAccent)
                    TelemetryRow("CPU Throttle %", "${sA.cpuThrottleDropPct}% → ${sB.cpuThrottleDropPct}% (${if (delta.cpuThrottleDiff >= 0) "+" else ""}${delta.cpuThrottleDiff}%)", if (delta.cpuThrottleDiff <= 0) EmeraldAccent else RoseAccent)
                    TelemetryRow("UFS Seq Read", "${String.format("%.0f", sA.seqReadMbps)} → ${String.format("%.0f", sB.seqReadMbps)} MB/s", if (delta.seqReadDiffMbps >= 0) EmeraldAccent else AmberAccent)
                    TelemetryRow("Random 4K IOPS", "${sA.rand4kReadIops} → ${sB.rand4kReadIops}", if (delta.rand4kDiffIops >= 0) EmeraldAccent else AmberAccent)
                    TelemetryRow("Game Avg FPS", "${String.format("%.1f", sA.lastGameAvgFps)} → ${String.format("%.1f", sB.lastGameAvgFps)}", if (delta.gameAvgFpsDiff >= 0) EmeraldAccent else RoseAccent)
                }

                if (snapshots.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    snapshots.take(6).forEach { s ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(BentoCardAlt)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                Text("${s.label} • ${sdf.format(Date(s.createdAtMs))}", color = TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                                Text("${s.romVersion} • GPU ${s.gpuScore} • UFS ${String.format("%.0f", s.seqReadMbps)}MB/s", color = TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 2)
                            }
                            IconButton(
                                onClick = {
                                    BackupAndSnapshotManager.deleteSnapshot(context, s.id)
                                    snapshots = BackupAndSnapshotManager.loadSnapshots(context)
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Xóa", tint = RoseAccent, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // 1. Copyright & Author Card
        item {
            BentoCard(title = AppPrefs.tr("Bản quyền & Tác giả", "Copyright & Author"), accent = CyanAccent, badge = "v1.3.4.4") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(CyanAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Copyright, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(26.dp))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(AppPrefs.tr("InfoDev — Thông tin thiết bị", "InfoDev — Device Telemetry"), color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text("© 2026–2027 Hồ Ngọc Nam (NgocNam2006)", color = CyanAccent, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                TelemetryRow(AppPrefs.tr("Tác giả", "Author"), "Hồ Ngọc Nam (NgocNam2006)")
                TelemetryRow("Package ID", "com.infodev")
                TelemetryRow(AppPrefs.tr("Phiên bản", "Version"), "1.3.4.4 (OTA SHA-256 Checksum & TopBar Fix)")
                TelemetryRow(AppPrefs.tr("Giấy phép", "License"), "MIT License (App & Web)")
                TelemetryRow(AppPrefs.tr("Nền tảng", "Stack"), "Kotlin • Jetpack Compose • Glance")
                TelemetryRow("Website", "ngocnam2006.github.io/infodev", CyanAccent)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = AppPrefs.tr(
                        "Miễn trừ: Phần mềm cung cấp nguyên trạng (\"AS IS\"). Thông số phụ thuộc HAL OEM; mọi tinh chỉnh Shizuku hoặc Root (su uid=0) là quyết định tự nguyện của người dùng.",
                        "Disclaimer: Provided \"AS IS\". Telemetry depends on OEM HAL; elevated Shizuku/Root adjustments are executed solely at user discretion."
                    ),
                    color = TextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    enabled = !checkingOta,
                    onClick = {
                        checkingOta = true
                        scope.launch {
                            val res = OtaUpdater.checkLatestRelease(context)
                            checkingOta = false
                            res.onSuccess { rel ->
                                otaDialogRelease = rel
                            }.onFailure { err ->
                                Toast.makeText(context, "Lỗi kiểm tra OTA: ${err.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanAccent.copy(alpha = 0.16f),
                        contentColor = CyanAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (checkingOta) AppPrefs.tr("Đang kiểm tra GitHub Releases...", "Checking GitHub Releases...") else AppPrefs.tr("Kiểm tra cập nhật OTA (GitHub)", "Check OTA Update (GitHub)"),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://ngocnam2006.github.io/infodev/#security"))
                            context.startActivity(intent)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldAccent.copy(alpha = 0.16f),
                            contentColor = EmeraldAccent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(AppPrefs.tr("Web & Pháp lý", "Web & Legal"), fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1)
                    }
                    Button(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/NgocNam2006/infodev"))
                            context.startActivity(intent)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VioletAccent.copy(alpha = 0.18f),
                            contentColor = VioletAccent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("GitHub", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }

        // 1b. Security Policy Card (v1.3.4.2)
        item {
            BentoCard(
                title = AppPrefs.tr("Chính sách Bảo mật", "Security Policy"),
                accent = EmeraldAccent,
                badge = "HTTPS • ZERO TELEMETRY"
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(EmeraldAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.Security,
                            contentDescription = null,
                            tint = EmeraldAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = AppPrefs.tr(
                            "Cơ chế bảo vệ đang bật mặc định trên thiết bị của bạn (không gửi dữ liệu ra ngoài).",
                            "Active local-first protections enabled by default (zero external data collection)."
                        ),
                        color = TextSecondary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                TelemetryRow(
                    AppPrefs.tr("Telemetry & Tracking", "Telemetry & Tracking"),
                    AppPrefs.tr("Không thu thập (100% cục bộ)", "None (100% local)"),
                    EmeraldAccent
                )
                TelemetryRow(
                    AppPrefs.tr("Mạng & Sao lưu", "Network & Backup"),
                    AppPrefs.tr("Chỉ HTTPS • Chặn ADB Backup", "HTTPS-only • ADB Backup blocked"),
                    CyanAccent
                )
                TelemetryRow(
                    AppPrefs.tr("Xác thực OTA", "OTA Verification"),
                    AppPrefs.tr("Whitelist GitHub + SHA-256 File", "GitHub Allowlist + SHA-256 File"),
                    EmeraldAccent
                )
                TelemetryRow(
                    AppPrefs.tr("Ảnh nền & JSON", "Art Cache & JSON"),
                    AppPrefs.tr("Chặn SSRF nội bộ • Giới hạn 8MB / 2MB", "SSRF blocked • 8MB / 2MB cap")
                )
                TelemetryRow(
                    AppPrefs.tr("Lớp phủ & Cảm ứng", "Overlays & Touch"),
                    AppPrefs.tr("Không ghi log chạm / màn hình", "No touch or screen logging")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/NgocNam2006/infodev/blob/main/SECURITY.md")
                        )
                        context.startActivity(intent)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldAccent.copy(alpha = 0.16f),
                        contentColor = EmeraldAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = AppPrefs.tr("Xem đầy đủ SECURITY.md (GitHub)", "Read full SECURITY.md (GitHub)"),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }
            }
        }

        // 2. Donate MoMo QR Card
        item {
            BentoCard(title = "Ủng hộ phát triển (Donate)", accent = RoseAccent, badge = "MOMO • VIETQR") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Favorite, contentDescription = null, tint = RoseAccent, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Nếu bạn thấy InfoDev hữu ích, hãy mời tác giả một ly cà phê qua MoMo nhé!",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFFFDEBF4))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.qr_momo_donate),
                        contentDescription = "QR Donate MoMo HO NGOC NAM",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth(0.82f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(14.dp))
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Chủ tài khoản: HO NGOC NAM",
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Hỗ trợ quét bằng MoMo & ứng dụng ngân hàng (VietQR / Napas 247)",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { saveQrToGallery(context) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldAccent,
                        contentColor = ObsidianBg
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Lưu ảnh QR về máy để quét MoMo", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

private fun saveQrToGallery(context: Context) {
    try {
        val bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.qr_momo_donate)
        val filename = "InfoDev_MoMo_QR_${System.currentTimeMillis()}.jpg"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/InfoDev")
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
                }
            }
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "InfoDev")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, filename)
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
            }
        }
        Toast.makeText(context, "Đã lưu ảnh QR MoMo vào thư viện ảnh!", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        Toast.makeText(context, "Không thể lưu ảnh: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}
