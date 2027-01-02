package com.infodev.ui.tabs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infodev.data.AppDetailsHelper
import com.infodev.data.AppFullDetails
import com.infodev.data.DebloatedAppEntry
import com.infodev.data.SystemProManager
import com.infodev.model.AppCounts
import com.infodev.model.InstalledAppInfo
import com.infodev.ui.components.BentoCard
import com.infodev.ui.components.ChipTag
import com.infodev.ui.components.ShimmerPlaceholderCard
import com.infodev.ui.components.TelemetryRow
import com.infodev.ui.components.rememberAppIconBitmap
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppsTab(apps: List<InstalledAppInfo>, counts: AppCounts) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var showSystemApps by remember { mutableStateOf(true) }
    var inspectingApp by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var debloatTrash by remember { mutableStateOf<List<DebloatedAppEntry>>(SystemProManager.loadDebloatTrash(context)) }
    var expandTrash by remember { mutableStateOf(false) }
    var confirmUninstall by remember { mutableStateOf(false) }

    val filtered = remember(apps, query, showSystemApps) {
        apps.filter { app ->
            val matchSystem = showSystemApps || !app.isSystemApp
            val q = query.trim()
            val matchQuery = q.isEmpty() ||
                app.name.contains(q, ignoreCase = true) ||
                app.packageName.contains(q, ignoreCase = true)
            matchSystem && matchQuery
        }
    }

    if (inspectingApp != null) {
        val target = inspectingApp!!
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var details by remember(target.packageName) { mutableStateOf<AppFullDetails?>(null) }
        var showPerms by remember(target.packageName) { mutableStateOf(false) }
        val iconBmp = rememberAppIconBitmap(target.packageName)

        LaunchedEffect(target.packageName) {
            Thread {
                val loaded = AppDetailsHelper.loadDetails(context, target)
                Handler(Looper.getMainLooper()).post { details = loaded }
            }.start()
        }

        ModalBottomSheet(
            onDismissRequest = {
                confirmUninstall = false
                inspectingApp = null
            },
            sheetState = sheetState,
            containerColor = BentoCardBg,
            contentColor = TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 6.dp)
                    .padding(bottom = 24.dp)
            ) {
                // Header
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(BentoCardAlt),
                        contentAlignment = Alignment.Center
                    ) {
                        if (iconBmp != null) {
                            Image(
                                bitmap = iconBmp,
                                contentDescription = target.name,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        } else {
                            Icon(Icons.Outlined.Android, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(30.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = target.name,
                            color = TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = target.packageName,
                            color = CyanAccent,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "v${details?.versionName ?: target.versionName}" +
                                (details?.versionCode?.takeIf { it > 0 }?.let { " ($it)" } ?: ""),
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                val d = details
                if (d == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp, color = CyanAccent)
                    }
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ChipTag(if (target.isSystemApp) "Hệ thống" else "Người dùng", if (target.isSystemApp) VioletAccent else EmeraldAccent)
                        if (target.isGame) ChipTag("GAME", EmeraldAccent)
                        if (d.minSdk > 0) ChipTag("Min SDK ${d.minSdk}", CyanAccent)
                        if (d.targetSdk > 0) ChipTag("Target SDK ${d.targetSdk}", AmberAccent)
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(BentoCardAlt)
                            .padding(12.dp)
                    ) {
                        Text("DUNG LƯỢNG LƯU TRỮ", color = TextSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        TelemetryRow("APK", String.format("%.1f MB", d.storage.apkMb))
                        TelemetryRow("Dữ liệu (Data)", String.format("%.1f MB", d.storage.dataMb))
                        TelemetryRow("Bộ nhớ đệm (Cache)", String.format("%.1f MB", d.storage.cacheMb))
                        TelemetryRow("Tổng cộng", String.format("%.1f MB", d.storage.totalMb), CyanAccent)
                        TelemetryRow(
                            "Kiến trúc ABI",
                            d.abiLabel,
                            when {
                                d.abiLabel.startsWith("64-bit") -> EmeraldAccent
                                d.abiLabel.startsWith("32-bit") -> AmberAccent
                                else -> CyanAccent
                            }
                        )
                        if (d.isDisabled) {
                            TelemetryRow("Trạng thái", "Đang bị đóng băng (Disabled)", RoseAccent)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(BentoCardAlt)
                            .clickable {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("SHA-256", d.sha256Signature))
                                Toast.makeText(context, "Đã sao chép chữ ký SHA-256", Toast.LENGTH_SHORT).show()
                            }
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("CHỮ KÝ SHA-256 (CHẠM ĐỂ COPY)", color = TextSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(14.dp))
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = d.sha256Signature,
                            color = EmeraldAccent,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(BentoCardAlt)
                            .clickable { showPerms = !showPerms }
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Quyền yêu cầu (${d.permissions.size}) • Nhạy cảm: ${d.sensitivePermissions.size}",
                                color = if (d.sensitivePermissions.isNotEmpty()) AmberAccent else TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (showPerms) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = null,
                                tint = TextSecondary
                            )
                        }
                        if (showPerms && d.permissions.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            d.permissions.forEach { perm ->
                                val isSens = perm in d.sensitivePermissions
                                Text(
                                    text = "• ${perm.substringAfterLast('.')}",
                                    color = if (isSens) AmberAccent else TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = if (isSens) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.padding(vertical = 1.5.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val launchIntent = remember(target.packageName) {
                            context.packageManager.getLaunchIntentForPackage(target.packageName)
                        }
                        if (launchIntent != null) {
                            Button(
                                onClick = {
                                    inspectingApp = null
                                    runCatching { context.startActivity(launchIntent) }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent, contentColor = ObsidianBg),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Mở App", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                        Button(
                            onClick = {
                                Thread {
                                    val ok = AppDetailsHelper.exportApkAndShare(context, target, d.sourceDir)
                                    if (!ok) {
                                        Handler(Looper.getMainLooper()).post {
                                            Toast.makeText(context, "Không thể đọc APK nguồn", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }.start()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CyanAccent.copy(alpha = 0.2f), contentColor = CyanAccent),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Xuất APK", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                        Button(
                            onClick = {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.parse("package:${target.packageName}")
                                }
                                context.startActivity(intent)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = TextPrimary),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Cài đặt", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }

                    // #21: Shizuku Pro Freeze / Safe Uninstall
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val nextFreeze = !d.isDisabled
                                Thread {
                                    val ok = SystemProManager.setPackageFrozen(target.packageName, nextFreeze)
                                    val reloaded = if (ok) AppDetailsHelper.loadDetails(context, target) else d
                                    Handler(Looper.getMainLooper()).post {
                                        if (ok) {
                                            details = reloaded
                                            Toast.makeText(context, if (nextFreeze) "Đã đóng băng ${target.name}" else "Đã mở lại ${target.name}", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, "Cần quyền Shizuku/Root hoặc app hệ thống được bảo vệ", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }.start()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AmberAccent.copy(alpha = 0.2f), contentColor = AmberAccent),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.AcUnit, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (d.isDisabled) "Mở lại [Shizuku]" else "Đóng băng", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                        Button(
                            onClick = { confirmUninstall = !confirmUninstall },
                            colors = ButtonDefaults.buttonColors(containerColor = RoseAccent.copy(alpha = 0.2f), contentColor = RoseAccent),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Gỡ User 0", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }

                    if (confirmUninstall) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(RoseAccent.copy(alpha = 0.14f))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "Gỡ an toàn \"${target.name}\" cho User 0? Dữ liệu được giữ lại (-k) và có thể khôi phục 1 chạm trong Thùng rác Debloater.",
                                color = TextPrimary,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { confirmUninstall = false },
                                    colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = TextSecondary),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Hủy", maxLines = 1, fontSize = 11.sp) }
                                Button(
                                    onClick = {
                                        Thread {
                                            val ok = SystemProManager.uninstallSafeUser0(context, target.packageName, target.name)
                                            Handler(Looper.getMainLooper()).post {
                                                if (ok) {
                                                    debloatTrash = SystemProManager.loadDebloatTrash(context)
                                                    confirmUninstall = false
                                                    inspectingApp = null
                                                    Toast.makeText(context, "Đã gỡ an toàn & lưu vào Thùng rác!", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    Toast.makeText(context, "Gỡ thất bại (cần Shizuku/Root hoặc app được bảo vệ)", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }.start()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = RoseAccent, contentColor = ObsidianBg),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Xác nhận gỡ", maxLines = 1, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Tìm tên ứng dụng hoặc package...", color = TextSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = CyanAccent) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Xóa tìm kiếm", tint = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = BentoCardBg,
                    unfocusedContainerColor = BentoCardBg,
                    focusedBorderColor = CyanAccent,
                    unfocusedBorderColor = BentoBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = BentoCardBg,
                border = BorderStroke(1.dp, BentoBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showSystemApps = !showSystemApps }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Hiện ứng dụng hệ thống", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "${counts.user} người dùng • ${counts.system} hệ thống",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                    Switch(
                        checked = showSystemApps,
                        onCheckedChange = { showSystemApps = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = BentoCardBg,
                            checkedTrackColor = CyanAccent
                        )
                    )
                }
            }
        }

        if (debloatTrash.isNotEmpty()) {
            item(key = "debloat_trash") {
                BentoCard(title = "Thùng rác Debloater", accent = RoseAccent, badge = "${debloatTrash.size} app") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandTrash = !expandTrash },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (expandTrash) "Bấm Khôi phục để cài lại (User 0)" else "Nhấn để xem & khôi phục 1 chạm",
                            color = TextSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (expandTrash) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null,
                            tint = RoseAccent
                        )
                    }
                    if (expandTrash) {
                        Spacer(modifier = Modifier.height(6.dp))
                        debloatTrash.forEach { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BentoCardAlt)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                    Text(entry.appName.ifBlank { entry.packageName }, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(entry.packageName, color = TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(EmeraldAccent.copy(alpha = 0.2f))
                                        .clickable {
                                            Thread {
                                                val ok = SystemProManager.restoreDebloatedApp(context, entry.packageName)
                                                Handler(Looper.getMainLooper()).post {
                                                    if (ok) {
                                                        debloatTrash = SystemProManager.loadDebloatTrash(context)
                                                        Toast.makeText(context, "Đã khôi phục ${entry.appName}!", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        Toast.makeText(context, "Khôi phục thất bại (cần Shizuku/Root)", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }.start()
                                        }
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Outlined.RestoreFromTrash, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(14.dp))
                                        Text("Khôi phục", color = EmeraldAccent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (apps.isEmpty()) {
            items(4) { ShimmerPlaceholderCard(height = 76.dp) }
        } else {
            items(filtered, key = { it.packageName }) { app ->
                val accent = if (app.isSystemApp) VioletAccent else EmeraldAccent
                val iconBmp = rememberAppIconBitmap(app.packageName)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { inspectingApp = app },
                    shape = RoundedCornerShape(16.dp),
                    color = BentoCardBg,
                    border = BorderStroke(1.dp, BentoBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (iconBmp != null) BentoCardAlt else accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (iconBmp != null) {
                                Image(
                                    bitmap = iconBmp,
                                    contentDescription = app.name,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(11.dp))
                                )
                            } else {
                                Icon(Icons.Outlined.Android, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.name,
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = app.packageName,
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                ChipTag(if (app.isSystemApp) "Hệ thống" else "Người dùng", accent)
                                Text(
                                    text = "v${app.versionName} • ${String.format("%.1f MB", app.sizeMb)}",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
