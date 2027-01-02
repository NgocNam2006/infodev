package com.infodev.ui.tabs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.infodev.data.AppPrefs
import com.infodev.data.ShizukuHelper
import com.infodev.model.DeviceDashboardState
import com.infodev.ui.components.AnimatedIntText
import com.infodev.ui.components.BentoCard
import com.infodev.ui.components.BrandLogoBadge
import com.infodev.ui.components.ChipTag
import com.infodev.ui.components.NeonWaveformChart
import com.infodev.ui.components.TelemetryGauge
import com.infodev.ui.components.TelemetryRow
import com.infodev.ui.components.androidLogoForSdk
import com.infodev.ui.components.cpuLogoFor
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

private val ALL_DASH_KEYS = listOf("hero", "ram_storage", "cpu", "bat_net", "disp_apps", "jumps")

private fun dashCardLabel(key: String): String = when (key) {
    "hero" -> "Thông tin thiết bị"
    "ram_storage" -> "RAM & Lưu trữ"
    "cpu" -> "CPU Telemetry"
    "bat_net" -> "Pin & Mạng"
    "disp_apps" -> "Màn hình & Ứng dụng"
    "jumps" -> "Lối tắt nhanh"
    else -> key
}

@Composable
fun DashboardTab(
    state: DeviceDashboardState,
    onNavigate: (navIndex: Int, subIndex: Int) -> Unit
) {
    val hw = state.hardware
    val bat = state.battery
    val net = state.network
    val sys = state.system
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val appCfg by AppPrefs.state.collectAsState()
    val compact = appCfg.compactDashboard
    var showCustomizeDialog by remember { mutableStateOf(false) }

    val orderedKeys = remember(appCfg.dashboardCardOrder) {
        val parsed = appCfg.dashboardCardOrder.split(",").map { it.trim() }.filter { it in ALL_DASH_KEYS }
        val missing = ALL_DASH_KEYS.filter { it !in parsed }
        parsed + missing
    }
    val hiddenKeys = remember(appCfg.dashboardHiddenCards) {
        appCfg.dashboardHiddenCards.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
    }
    val visibleKeys = orderedKeys.filter { it !in hiddenKeys }

    if (showCustomizeDialog) {
        DashboardCustomizeDialog(
            order = orderedKeys,
            hidden = hiddenKeys,
            onDismiss = { showCustomizeDialog = false },
            onSave = { newOrder, newHidden ->
                AppPrefs.save(
                    context,
                    appCfg.copy(
                        dashboardCardOrder = newOrder.joinToString(","),
                        dashboardHiddenCards = newHidden.joinToString(",")
                    )
                )
                showCustomizeDialog = false
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
    ) {
        // Top Utility Bar: Compact / Cozy toggle + Customize Cards
        item(key = "dash_toolbar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (compact) CyanAccent.copy(alpha = 0.16f) else BentoCardBg,
                    border = BorderStroke(1.dp, if (compact) CyanAccent.copy(alpha = 0.45f) else BentoBorder),
                    modifier = Modifier.clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        AppPrefs.save(context, appCfg.copy(compactDashboard = !compact))
                    }
                ) {
                    Text(
                        text = if (compact) "Bố cục: Gọn" else "Bố cục: Đầy đủ",
                        color = if (compact) CyanAccent else TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = BentoCardBg,
                    border = BorderStroke(1.dp, BentoBorder),
                    modifier = Modifier.clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showCustomizeDialog = true
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.DashboardCustomize, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Tùy biến thẻ",
                            color = CyanAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        visibleKeys.forEach { key ->
            when (key) {
                "hero" -> item(key = "card_hero") {
                    val cpuLogo = cpuLogoFor(hw.socName, hw.socVendor, hw.socCode)
                    val androidLogo = androidLogoForSdk(sys.apiLevel)
                    BentoCard(
                        title = "Thông tin thiết bị",
                        accent = CyanAccent,
                        badge = "${sys.androidVersion} • API ${sys.apiLevel}",
                        compact = compact
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BrandPhoneSilhouette(
                                brand = "${sys.manufacturer} ${sys.brand} ${sys.deviceDisplayName}",
                                accent = CyanAccent,
                                modifier = Modifier.size(width = 48.dp, height = 66.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sys.deviceDisplayName.ifEmpty { "Thiết bị Android" },
                                    color = TextPrimary,
                                    fontSize = if (compact) 15.5.sp else 17.5.sp,
                                    lineHeight = 22.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                ChipTag("Mã: ${sys.model}", EmeraldAccent)
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            if (!sys.shizukuGranted) {
                                                ShizukuHelper.requestPermission(context)
                                            } else if (sys.fastbootSerial != "N/A") {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText("Fastboot Serial", sys.fastbootSerial))
                                                Toast.makeText(context, "Đã sao chép Serial: ${sys.fastbootSerial}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                ) {
                                    ChipTag(
                                        text = if (sys.shizukuGranted) {
                                            "Serial: ${sys.fastbootSerial} ⎘"
                                        } else {
                                            "Serial: N/A (Cấp quyền)"
                                        },
                                        color = if (sys.shizukuGranted) CyanAccent else AmberAccent
                                    )
                                }
                            }
                        }

                        // Official CPU logo + full SoC name strip (prevents truncation)
                        Spacer(modifier = Modifier.height(if (compact) 7.dp else 10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(BentoCardAlt)
                                .clickable { onNavigate(1, 0) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (cpuLogo != null) {
                                BrandLogoBadge(
                                    resId = cpuLogo,
                                    contentDescription = hw.socName,
                                    isSquare = false,
                                    sizeDp = 24.dp
                                )
                            }
                            Text(
                                text = hw.socName,
                                color = CyanAccent,
                                fontSize = 12.5.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (hw.socCode.isNotBlank()) {
                                ChipTag(hw.socCode, CyanAccent)
                            }
                        }

                        // Official Android logo + version codename strip
                        Spacer(modifier = Modifier.height(if (compact) 7.dp else 10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(BentoCardAlt)
                                .clickable { onNavigate(10, 0) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BrandLogoBadge(
                                resId = androidLogo.resId,
                                contentDescription = sys.androidVersion,
                                isSquare = androidLogo.isSquare,
                                sizeDp = 30.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sys.androidVersion,
                                    color = TextPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = sys.androidCodename,
                                    color = EmeraldAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            ChipTag("API ${sys.apiLevel}", EmeraldAccent)
                        }

                        // 4-in-1 Live Mini-Gauge Strip
                        Spacer(modifier = Modifier.height(if (compact) 8.dp else 12.dp))
                        val tempInt = bat.temperatureC.toInt().coerceIn(0, 60)
                        val tempColor = when {
                            bat.temperatureC >= 42.0 -> RoseAccent
                            bat.temperatureC >= 37.0 -> AmberAccent
                            else -> EmeraldAccent
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(BentoCardAlt)
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            MiniPassportGauge("CPU", hw.cpuLoadPercent, CyanAccent, Modifier.weight(1f)) { onNavigate(2, 0) }
                            MiniPassportGauge("RAM", hw.ramPercent, EmeraldAccent, Modifier.weight(1f)) { onNavigate(1, 0) }
                            MiniPassportGauge("PIN", bat.percent, AmberAccent, Modifier.weight(1f)) { onNavigate(3, 0) }
                            MiniPassportGauge(
                                label = "NHIỆT",
                                percent = ((tempInt / 60f) * 100f).toInt().coerceIn(0, 100),
                                color = tempColor,
                                centerText = "${String.format("%.0f°", bat.temperatureC)}",
                                modifier = Modifier.weight(1f)
                            ) { onNavigate(5, 0) }
                        }

                        if (!compact) {
                            Spacer(modifier = Modifier.height(8.dp))
                            TelemetryRow("Loại ROM", "${sys.romType} • ${sys.romRegion}")
                            TelemetryRow("Mã ROM", sys.romVersion, CyanAccent)
                            TelemetryRow("Thời gian chạy", sys.uptimeFormatted)
                            TelemetryRow("Ngủ sâu", sys.deepSleepFormatted)
                        }
                    }
                }

                "ram_storage" -> item(key = "card_ram_storage") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
                    ) {
                        BentoCard(
                            title = "RAM",
                            accent = EmeraldAccent,
                            compact = compact,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigate(1, 0) }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TelemetryGauge(percent = hw.ramPercent, color = EmeraldAccent, size = if (compact) 46.dp else 52.dp, strokeWidth = 5.5.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = String.format("%.1f GB", hw.ramUsedGb),
                                        color = TextPrimary,
                                        fontSize = if (compact) 13.sp else 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = String.format("/ %.1f GB", hw.ramTotalGb),
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        BentoCard(
                            title = "Lưu trữ",
                            accent = VioletAccent,
                            compact = compact,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigate(1, 0) }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TelemetryGauge(percent = hw.storagePercent, color = VioletAccent, size = if (compact) 46.dp else 52.dp, strokeWidth = 5.5.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = String.format("%.0f GB", hw.storageUsedGb),
                                        color = TextPrimary,
                                        fontSize = if (compact) 13.sp else 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = String.format("/ %.0f GB", hw.storageTotalGb),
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

                "cpu" -> item(key = "card_cpu") {
                    BentoCard(
                        title = "CPU Telemetry",
                        accent = CyanAccent,
                        badge = "${hw.cpuLoadPercent}% LOAD",
                        compact = compact,
                        modifier = Modifier.clickable { onNavigate(2, 0) }
                    ) {
                        NeonWaveformChart(
                            values = if (state.cpuHistory.size >= 2) state.cpuHistory else listOf(10, hw.cpuLoadPercent),
                            lineColor = CyanAccent,
                            interactive = true,
                            unit = "%",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (compact) 62.dp else 80.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val freqs = hw.coreFreqs
                        for (row in 0 until (freqs.size + 3) / 4) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.5.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                for (col in 0 until 4) {
                                    val core = freqs.getOrNull(row * 4 + col)
                                    if (core != null) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(BentoCardAlt)
                                                .padding(vertical = 5.dp, horizontal = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("C${core.coreIndex}", fontSize = 9.5.sp, color = TextSecondary, maxLines = 1)
                                                AnimatedIntText(
                                                    value = core.currentMhz,
                                                    color = CyanAccent,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                "bat_net" -> item(key = "card_bat_net") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
                    ) {
                        BentoCard(
                            title = "Pin",
                            accent = AmberAccent,
                            compact = compact,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigate(3, 0) }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.BatteryChargingFull, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(26.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                AnimatedIntText(
                                    value = bat.percent,
                                    suffix = "%",
                                    color = TextPrimary,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            Text("${String.format("%.1f", bat.temperatureC)}°C • ${bat.currentMa} mA", color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(bat.statusText, color = AmberAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        BentoCard(
                            title = "Mạng",
                            accent = EmeraldAccent,
                            compact = compact,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigate(4, 0) }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Wifi, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(26.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (net.isWifiConnected) "${net.wifiSpeedMbps}" else "--",
                                    color = TextPrimary,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = if (net.isWifiConnected) "Mbps • ${net.wifiDbm} dBm" else net.activeType,
                                color = TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(net.activeType, color = EmeraldAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                "disp_apps" -> item(key = "card_disp_apps") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
                    ) {
                        BentoCard(
                            title = "Màn hình",
                            accent = CyanAccent,
                            compact = compact,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigate(1, 0) }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("${hw.screenRefreshRateHz} Hz", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("${hw.screenWidth} × ${hw.screenHeight}", color = TextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${hw.screenPpi} ppi", color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        BentoCard(
                            title = "Ứng dụng",
                            accent = VioletAccent,
                            compact = compact,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigate(7, 0) }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Apps, contentDescription = null, tint = VioletAccent, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                AnimatedIntText(value = state.appCounts.total, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("${state.appCounts.user} người dùng", color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${state.appCounts.system} hệ thống", color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                "jumps" -> item(key = "card_jumps") {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickJumpTile("Giám sát", Icons.Outlined.Memory, CyanAccent, Modifier.weight(1f)) { onNavigate(2, 0) }
                        QuickJumpTile("Kiểm tra", Icons.Outlined.Build, AmberAccent, Modifier.weight(1f)) { onNavigate(8, 0) }
                        QuickJumpTile("Cảm biến", Icons.Outlined.Sensors, VioletAccent, Modifier.weight(1f)) { onNavigate(5, 0) }
                        QuickJumpTile("Máy ảnh", Icons.Outlined.CameraAlt, EmeraldAccent, Modifier.weight(1f)) { onNavigate(6, 0) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniPassportGauge(
    label: String,
    percent: Int,
    color: Color,
    modifier: Modifier = Modifier,
    centerText: String? = null,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TelemetryGauge(
            percent = percent,
            color = color,
            size = 46.dp,
            strokeWidth = 4.5.dp,
            centerText = centerText
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(label, color = TextSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun BrandPhoneSilhouette(
    brand: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val b = brand.lowercase()
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Outer body
        drawRoundRect(
            color = accent.copy(alpha = 0.14f),
            topLeft = Offset(2f, 2f),
            size = Size(w - 4f, h - 4f),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
        )
        drawRoundRect(
            color = accent.copy(alpha = 0.72f),
            topLeft = Offset(2f, 2f),
            size = Size(w - 4f, h - 4f),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
            style = Stroke(width = 1.6.dp.toPx())
        )

        // Camera island motif by OEM
        when {
            b.contains("pixel") -> {
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(w * 0.14f, h * 0.16f),
                    size = Size(w * 0.72f, h * 0.14f),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
            }
            b.contains("samsung") -> {
                listOf(0.16f, 0.27f, 0.38f).forEach { yFrac ->
                    drawCircle(color = accent, radius = w * 0.08f, center = Offset(w * 0.28f, h * yFrac))
                }
            }
            b.contains("vivo") || b.contains("oppo") || b.contains("oneplus") -> {
                drawCircle(color = accent.copy(alpha = 0.85f), radius = w * 0.22f, center = Offset(w * 0.5f, h * 0.26f), style = Stroke(width = 1.5.dp.toPx()))
                drawCircle(color = accent, radius = w * 0.07f, center = Offset(w * 0.42f, h * 0.24f))
                drawCircle(color = accent, radius = w * 0.07f, center = Offset(w * 0.58f, h * 0.24f))
            }
            else -> {
                // Xiaomi / Redmi / generic squircle camera island
                drawRoundRect(
                    color = accent.copy(alpha = 0.28f),
                    topLeft = Offset(w * 0.16f, h * 0.10f),
                    size = Size(w * 0.36f, h * 0.26f),
                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                )
                drawCircle(color = accent, radius = w * 0.075f, center = Offset(w * 0.34f, h * 0.17f))
                drawCircle(color = accent, radius = w * 0.065f, center = Offset(w * 0.34f, h * 0.29f))
            }
        }
        // Bottom indicator bar
        drawRoundRect(
            color = accent.copy(alpha = 0.55f),
            topLeft = Offset(w * 0.30f, h * 0.86f),
            size = Size(w * 0.40f, h * 0.035f),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
    }
}

@Composable
private fun DashboardCustomizeDialog(
    order: List<String>,
    hidden: Set<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>, Set<String>) -> Unit
) {
    var localOrder by remember { mutableStateOf(order) }
    var localHidden by remember { mutableStateOf(hidden) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(BentoCardBg)
                .padding(16.dp)
        ) {
            Text("Tùy biến thẻ Tổng quan", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text("Ẩn/hiện hoặc sắp xếp thứ tự các thẻ Bento.", color = TextSecondary, fontSize = 11.5.sp)
            Spacer(modifier = Modifier.height(10.dp))

            localOrder.forEachIndexed { idx, key ->
                val isHidden = key in localHidden
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(BentoCardAlt)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            localHidden = if (isHidden) localHidden - key else localHidden + key
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = if (isHidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = "Ẩn/Hiện",
                            tint = if (isHidden) TextSecondary else EmeraldAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = dashCardLabel(key),
                        color = if (isHidden) TextSecondary else TextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                    )
                    IconButton(
                        enabled = idx > 0,
                        onClick = {
                            val mut = localOrder.toMutableList()
                            val tmp = mut[idx - 1]
                            mut[idx - 1] = mut[idx]
                            mut[idx] = tmp
                            localOrder = mut
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Outlined.ArrowUpward,
                            contentDescription = "Lên",
                            tint = if (idx > 0) CyanAccent else TextSecondary.copy(alpha = 0.3f),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(
                        enabled = idx < localOrder.lastIndex,
                        onClick = {
                            val mut = localOrder.toMutableList()
                            val tmp = mut[idx + 1]
                            mut[idx + 1] = mut[idx]
                            mut[idx] = tmp
                            localOrder = mut
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Outlined.ArrowDownward,
                            contentDescription = "Xuống",
                            tint = if (idx < localOrder.lastIndex) CyanAccent else TextSecondary.copy(alpha = 0.3f),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = TextSecondary),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Đóng", maxLines = 1)
                }
                Button(
                    onClick = { onSave(localOrder, localHidden) },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ObsidianBg),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Lưu bố cục", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun QuickJumpTile(
    label: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = BentoCardBg,
        border = BorderStroke(1.dp, BentoBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 11.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(21.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = label, color = TextPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
        }
    }
}
