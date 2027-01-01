package com.infodev.ui.tabs

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.infodev.data.FloatingHudPrefs
import com.infodev.data.GameCardExporter
import com.infodev.data.GameSessionManager
import com.infodev.data.GameSuitePrefs
import com.infodev.data.ShizukuHelper
import com.infodev.model.DeviceDashboardState
import com.infodev.service.AutoGameWatcherService
import com.infodev.service.FloatingMonitorService
import com.infodev.ui.components.BentoCard
import com.infodev.ui.components.NeonWaveformChart
import com.infodev.ui.components.TelemetryRow
import com.infodev.ui.theme.AmberAccent
import com.infodev.ui.theme.BentoCardAlt
import com.infodev.ui.theme.BentoCardBg
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.ObsidianBg
import com.infodev.ui.theme.RoseAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary
import com.infodev.ui.theme.VioletAccent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameHubTab(state: DeviceDashboardState) {
    val context = LocalContext.current
    var suiteCfg by remember { mutableStateOf(GameSuitePrefs.load(context)) }
    var hudCfg by remember { mutableStateOf(FloatingHudPrefs.load(context)) }
    var sessions by remember { mutableStateOf(GameSessionManager.loadSessions(context)) }
    var showAppPicker by remember { mutableStateOf(false) }
    var compareIdxA by remember { mutableIntStateOf(0) }
    var compareIdxB by remember { mutableIntStateOf(if (sessions.size > 1) 1 else 0) }
    var selectedGameForProfile by remember {
        mutableStateOf(suiteCfg.gamePackages.firstOrNull().orEmpty())
    }

    fun updateSuite(newCfg: com.infodev.data.GameSuiteConfig) {
        suiteCfg = newCfg
        GameSuitePrefs.save(context, newCfg)
        if (newCfg.autoLaunchHud) {
            if (!AutoGameWatcherService.isRunning) {
                context.startService(Intent(context, AutoGameWatcherService::class.java))
            }
        } else if (AutoGameWatcherService.isRunning) {
            context.stopService(Intent(context, AutoGameWatcherService::class.java))
        }
    }

    fun updateHud(newCfg: com.infodev.data.FloatingHudConfig) {
        hudCfg = newCfg
        FloatingHudPrefs.save(context, newCfg)
    }

    val userApps = remember(state.installedApps) {
        state.installedApps.filter { !it.isSystem }.sortedBy { it.appName.lowercase() }
    }
    val selectedGames = remember(userApps, suiteCfg.gamePackages) {
        userApps.filter { suiteCfg.gamePackages.contains(it.packageName) }
    }

    if (showAppPicker) {
        Dialog(onDismissRequest = { showAppPicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(500.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(BentoCardBg)
                    .padding(16.dp)
            ) {
                Text("Chọn danh sách Game", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("InfoDev sẽ tự bật HUD khi bạn mở các game này.", color = TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(userApps, key = { it.packageName }) { app ->
                        val checked = suiteCfg.gamePackages.contains(app.packageName)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val next = suiteCfg.gamePackages.toMutableSet()
                                    if (checked) next.remove(app.packageName) else next.add(app.packageName)
                                    updateSuite(suiteCfg.copy(gamePackages = next))
                                    if (selectedGameForProfile.isEmpty()) selectedGameForProfile = app.packageName
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = null,
                                colors = CheckboxDefaults.colors(checkedColor = EmeraldAccent)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.appName, color = TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(app.packageName, color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { showAppPicker = false },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ObsidianBg),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Xong (${suiteCfg.gamePackages.size} game)", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Auto Game Launcher & Trigger
        item {
            BentoCard(
                title = "Auto Game Trigger & Launcher",
                accent = EmeraldAccent,
                badge = "${selectedGames.size} game"
            ) {
                Text(
                    text = "Tự động bật Cửa sổ nổi HUD và ghi log FPS khi bạn mở game, hoặc bấm Mở nhanh từ đây.",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GameChip("Tự bật HUD", suiteCfg.autoLaunchHud) {
                        val nextOn = !suiteCfg.autoLaunchHud
                        if (nextOn && !AutoGameWatcherService.hasUsageAccess(context) && !ShizukuHelper.hasPermission() && !ShizukuHelper.hasRootBinary()) {
                            Toast.makeText(context, "Vui lòng cấp quyền Truy cập sử dụng (Usage Access) hoặc Shizuku", Toast.LENGTH_LONG).show()
                            runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                        }
                        updateSuite(suiteCfg.copy(autoLaunchHud = nextOn))
                    }
                    GameChip("Tự ghi log", suiteCfg.autoRecordSession) {
                        updateSuite(suiteCfg.copy(autoRecordSession = !suiteCfg.autoRecordSession))
                    }
                    GameChip("Tắt khi thoát", suiteCfg.autoStopOnExit) {
                        updateSuite(suiteCfg.copy(autoStopOnExit = !suiteCfg.autoStopOnExit))
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { showAppPicker = true },
                    colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = CyanAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.SportsEsports, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Chọn Game từ danh sách ứng dụng", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }

                if (selectedGames.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    selectedGames.forEach { game ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(BentoCardAlt)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(game.appName, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(game.packageName, color = TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
                                        context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                                    } else {
                                        if (!FloatingMonitorService.isRunning) {
                                            context.startService(Intent(context, FloatingMonitorService::class.java))
                                        }
                                        if (!GameSessionManager.isRecording) {
                                            GameSessionManager.startRecording(state.battery.percent, game.packageName, game.appName)
                                        }
                                        val launch = context.packageManager.getLaunchIntentForPackage(game.packageName)
                                        if (launch != null) context.startActivity(launch)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent, contentColor = ObsidianBg),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Chơi + HUD", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 2. Tâm ngắm ảo & Chỉ số Game HUD
        item {
            BentoCard(
                title = "Tâm ngắm ảo (Crosshair) & Chỉ số Game",
                accent = CyanAccent,
                badge = if (hudCfg.crosshairEnabled) "BẬT" else "TẮT"
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GameChip("Tâm ngắm ảo", hudCfg.crosshairEnabled) {
                        updateHud(hudCfg.copy(crosshairEnabled = !hudCfg.crosshairEnabled))
                    }
                    GameChip("Frame Time (ms)", hudCfg.showFrameTime) {
                        updateHud(hudCfg.copy(showFrameTime = !hudCfg.showFrameTime))
                    }
                    GameChip("Đồng hồ trận", hudCfg.showMatchTimer) {
                        updateHud(hudCfg.copy(showMatchTimer = !hudCfg.showMatchTimer))
                    }
                    GameChip("Cảnh báo Throttle", hudCfg.showThrottleBadge) {
                        updateHud(hudCfg.copy(showThrottleBadge = !hudCfg.showThrottleBadge))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Kiểu tâm ngắm & Màu sắc", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("cross" to "Chữ thập", "dot" to "Chấm", "circle_dot" to "Vòng + Chấm").forEach { (st, lbl) ->
                        val active = hudCfg.crosshairStyle == st
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) CyanAccent.copy(alpha = 0.2f) else BentoCardAlt)
                                .clickable { updateHud(hudCfg.copy(crosshairStyle = st)) }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(lbl, color = if (active) CyanAccent else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf("#00E5FF" to "Cyan", "#10B981" to "Xanh lá", "#F43F5E" to "Đỏ", "#F59E0B" to "Vàng").forEach { (hex, name) ->
                        val active = hudCfg.crosshairColorHex == hex
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) Color(android.graphics.Color.parseColor(hex)).copy(alpha = 0.28f) else BentoCardAlt)
                                .clickable { updateHud(hudCfg.copy(crosshairColorHex = hex)) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(name, color = Color(android.graphics.Color.parseColor(hex)), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Kích thước tâm ngắm", color = TextSecondary, fontSize = 12.sp)
                    Text("${hudCfg.crosshairSizeDp} dp", color = CyanAccent, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
                Slider(
                    value = hudCfg.crosshairSizeDp.toFloat(),
                    onValueChange = { updateHud(hudCfg.copy(crosshairSizeDp = it.toInt())) },
                    valueRange = 8f..34f,
                    colors = SliderDefaults.colors(thumbColor = CyanAccent, activeTrackColor = CyanAccent)
                )
            }
        }

        // 3. Hồ sơ hiệu năng Game qua Shizuku / Root
        item {
            val elevated = state.system.shizukuGranted
            BentoCard(
                title = "Hồ sơ hiệu năng (Shizuku / Root)",
                accent = AmberAccent,
                badge = if (elevated) "SẴN SÀNG" else "CẦN SHIZUKU"
            ) {
                if (!elevated) {
                    Text(
                        text = "Cấp quyền Shizuku hoặc Root để ép Game Performance Mode, tần số quét màn hình và dọn RAM nền.",
                        color = AmberAccent,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { ShizukuHelper.requestPermission(context) },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberAccent, contentColor = ObsidianBg),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cấp quyền Shizuku / Root", fontWeight = FontWeight.Bold)
                    }
                } else {
                    if (selectedGames.isNotEmpty()) {
                        val targetPkg = selectedGameForProfile.ifEmpty { selectedGames.first().packageName }
                        Text("Game mục tiêu: $targetPkg", color = CyanAccent, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("performance" to "Hiệu năng", "standard" to "Cân bằng", "battery" to "Tiết kiệm").forEach { (m, l) ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(BentoCardAlt)
                                        .clickable {
                                            Thread {
                                                val ok = ShizukuHelper.setGameMode(targetPkg, m)
                                                android.os.Handler(android.os.Looper.getMainLooper()).post {
                                                    Toast.makeText(context, if (ok) "Đã đặt Game Mode: $l" else "Thất bại", Toast.LENGTH_SHORT).show()
                                                }
                                            }.start()
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(l, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    Text("Tần số quét màn hình", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(60 to "60Hz", 90 to "90Hz", 120 to "120Hz", 0 to "Mặc định").forEach { (hz, lbl) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(BentoCardAlt)
                                    .clickable {
                                        Thread {
                                            val ok = ShizukuHelper.setPeakRefreshRate(hz)
                                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                                Toast.makeText(context, if (ok) "Đã đặt tần số quét: $lbl" else "Thất bại", Toast.LENGTH_SHORT).show()
                                            }
                                        }.start()
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lbl, color = CyanAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(BentoCardAlt)
                                .clickable {
                                    Thread {
                                        ShizukuHelper.setAnimationScale("0")
                                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                                            Toast.makeText(context, "Đã tắt hiệu ứng chuyển cảnh (0x)", Toast.LENGTH_SHORT).show()
                                        }
                                    }.start()
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Tắt hiệu ứng (0x)", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(BentoCardAlt)
                                .clickable {
                                    Thread {
                                        ShizukuHelper.setAnimationScale("1")
                                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                                            Toast.makeText(context, "Đã khôi phục hiệu ứng (1x)", Toast.LENGTH_SHORT).show()
                                        }
                                    }.start()
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Khôi phục (1x)", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(EmeraldAccent.copy(alpha = 0.2f))
                                .clickable {
                                    Thread {
                                        ShizukuHelper.trimBackgroundApps()
                                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                                            Toast.makeText(context, "Đã dọn tiến trình nền!", Toast.LENGTH_SHORT).show()
                                        }
                                    }.start()
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Dọn RAM nền", color = EmeraldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 4. So sánh 2 phiên chơi game (A/B Compare)
        if (sessions.size >= 2) {
            item {
                val safeA = compareIdxA.coerceIn(0, sessions.lastIndex)
                val safeB = compareIdxB.coerceIn(0, sessions.lastIndex)
                val sA = sessions[safeA]
                val sB = sessions[safeB]
                val sdf = remember { SimpleDateFormat("dd/MM HH:mm", Locale("vi", "VN")) }

                BentoCard(title = "So sánh 2 phiên (A / B Benchmark)", accent = VioletAccent) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(BentoCardAlt)
                                .clickable { compareIdxA = (safeA + 1) % sessions.size }
                                .padding(8.dp)
                        ) {
                            Text(
                                text = "Phiên A (#${safeA + 1}): ${sdf.format(Date(sA.startedAtMs))}",
                                color = CyanAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(BentoCardAlt)
                                .clickable { compareIdxB = (safeB + 1) % sessions.size }
                                .padding(8.dp)
                        ) {
                            Text(
                                text = "Phiên B (#${safeB + 1}): ${sdf.format(Date(sB.startedAtMs))}",
                                color = AmberAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    val dFps = sB.avgFps - sA.avgFps
                    val dLow = sB.onePercentLowFps - sA.onePercentLowFps
                    val dStab = sB.stabilityScore - sA.stabilityScore
                    val dTemp = sB.peakBatTempC - sA.peakBatTempC
                    val dPow = sB.avgPowerW - sA.avgPowerW
                    TelemetryRow(
                        "Avg FPS (A → B)",
                        "${String.format("%.1f", sA.avgFps)} → ${String.format("%.1f", sB.avgFps)} (${if (dFps >= 0) "+" else ""}${String.format("%.1f", dFps)})",
                        if (dFps >= 0) EmeraldAccent else RoseAccent
                    )
                    TelemetryRow(
                        "1% Low FPS",
                        "${sA.onePercentLowFps} → ${sB.onePercentLowFps} (${if (dLow >= 0) "+" else ""}$dLow)",
                        if (dLow >= 0) EmeraldAccent else RoseAccent
                    )
                    TelemetryRow(
                        "Stability Score",
                        "${sA.stabilityScore}% → ${sB.stabilityScore}% (${if (dStab >= 0) "+" else ""}$dStab%)",
                        if (dStab >= 0) EmeraldAccent else RoseAccent
                    )
                    TelemetryRow(
                        "Nhiệt Pin đỉnh",
                        "${String.format("%.1f", sA.peakBatTempC)}°C → ${String.format("%.1f", sB.peakBatTempC)}°C (${if (dTemp >= 0) "+" else ""}${String.format("%.1f", dTemp)}°C)",
                        if (dTemp <= 0) EmeraldAccent else AmberAccent
                    )
                    TelemetryRow(
                        "Công suất TB",
                        "${String.format("%.1f", sA.avgPowerW)}W → ${String.format("%.1f", sB.avgPowerW)}W (${if (dPow >= 0) "+" else ""}${String.format("%.1f", dPow)}W)",
                        CyanAccent
                    )
                }
            }
        }

        // 5. Danh sách phiên chơi game & Xuất PNG Benchmark Card
        item {
            val sdf = remember { SimpleDateFormat("dd/MM HH:mm", Locale("vi", "VN")) }
            BentoCard(
                title = "Lịch sử phiên chơi game (${sessions.size})",
                accent = EmeraldAccent
            ) {
                if (sessions.isEmpty()) {
                    Text(
                        text = "Chưa có phiên nào được ghi. Bấm nút ● trên cửa sổ nổi hoặc bật Auto Game Trigger để bắt đầu.",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                } else {
                    sessions.forEach { s ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BentoCardAlt)
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${s.gameName.ifBlank { "Phiên Game" }} • ${sdf.format(Date(s.startedAtMs))}",
                                        color = TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Avg ${String.format("%.1f", s.avgFps)} FPS • 1% Low ${s.onePercentLowFps} • Stability ${s.stabilityScore}%",
                                        color = EmeraldAccent,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Row {
                                    IconButton(
                                        onClick = { GameCardExporter.exportAndShare(context, state, s) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Outlined.Image, contentDescription = "Xuất ảnh PNG", tint = EmeraldAccent, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { GameSessionManager.shareSessionJson(context, s) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Outlined.Share, contentDescription = "Xuất JSON", tint = CyanAccent, modifier = Modifier.size(17.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            GameSessionManager.deleteSession(context, s.id)
                                            sessions = GameSessionManager.loadSessions(context)
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "Xóa", tint = RoseAccent, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            TelemetryRow("Frame Time / Jitter", "${String.format("%.1f", s.avgFrameTimeMs)}ms ± ${String.format("%.1f", s.jitterMs)}ms • Drops ${s.frameDrops}", CyanAccent)
                            TelemetryRow("Nhiệt CPU / Pin đỉnh", "${String.format("%.0f°C", s.peakCpuTempC)} / ${String.format("%.1f°C", s.peakBatTempC)} • Sụt ${s.batteryDropPercent}%", AmberAccent)
                            if (s.throttledSamples > 0) {
                                val tCpu = s.throttleStartCpuTempC?.let { "${String.format("%.0f", it)}°C" } ?: "?"
                                TelemetryRow("Thermal Throttle", "Phát hiện ${s.throttledSamples} mẫu (từ CPU $tCpu)", RoseAccent)
                            }
                            if (s.fpsHistory.size >= 2) {
                                Spacer(modifier = Modifier.height(6.dp))
                                NeonWaveformChart(
                                    values = s.fpsHistory,
                                    maxValue = (s.fpsHistory.maxOrNull() ?: 60).coerceAtLeast(60).toFloat(),
                                    lineColor = EmeraldAccent,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GameChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) EmeraldAccent.copy(alpha = 0.22f) else BentoCardAlt)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = if (selected) "✓ $label" else label,
            color = if (selected) EmeraldAccent else TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
