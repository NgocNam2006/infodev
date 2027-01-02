package com.infodev.ui.tabs

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.infodev.data.AppPrefs
import com.infodev.data.BatteryLabManager
import com.infodev.data.ShizukuHelper
import com.infodev.model.BatteryInfo
import com.infodev.model.ThermalZoneInfo
import com.infodev.ui.components.BentoCard
import com.infodev.ui.components.NeonWaveformChart
import com.infodev.ui.components.TelemetryGauge
import com.infodev.ui.components.TelemetryRow
import com.infodev.ui.components.ThermalHeatmapCard
import com.infodev.ui.theme.AmberAccent
import com.infodev.ui.theme.BentoCardAlt
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.RoseAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary
import com.infodev.ui.theme.VioletAccent
import kotlin.math.abs

@Composable
fun BatteryTab(
    bat: BatteryInfo,
    currentHistory: List<Int>,
    thermalZones: List<ThermalZoneInfo> = emptyList()
) {
    val context = LocalContext.current
    val accent = if (bat.isCharging) EmeraldAccent else AmberAccent
    var curveResetNonce by remember { mutableIntStateOf(0) }
    var guardCfg by remember { mutableStateOf(BatteryLabManager.loadGuardConfig(context)) }
    val rootUnlocked = remember(bat.isCharging) { ShizukuHelper.hasVerifiedRootAccess() }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(context, "Chưa cấp quyền thông báo cho Cảnh báo Pin", Toast.LENGTH_SHORT).show()
        }
    }

    val labSnap = remember(bat.percent, bat.powerW, bat.isCharging, curveResetNonce) {
        BatteryLabManager.getSnapshot(context, bat)
    }
    val chargerDetails = remember(bat.plugType, bat.rawUsbType, bat.negotiatedMaxVoltageV, bat.negotiatedMaxCurrentMa, bat.powerW, bat.percent) {
        BatteryLabManager.classifyChargerProtocol(
            plugType = bat.plugType,
            rawUsbType = bat.rawUsbType,
            maxVoltageV = bat.negotiatedMaxVoltageV,
            maxCurrentMa = bat.negotiatedMaxCurrentMa,
            livePowerW = bat.powerW,
            batteryPercent = bat.percent,
            deviceBrand = "${Build.BRAND} ${Build.MANUFACTURER}"
        )
    }
    val minsToFull = if (bat.isCharging) {
        BatteryLabManager.estimateMinutesToFull(bat.percent, bat.designCapacityMah, bat.currentMa)
    } else -1

    fun updateGuard(next: com.infodev.data.BatteryGuardConfig) {
        guardCfg = next
        BatteryLabManager.saveGuardConfig(context, next)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (bat.thermalWarning.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(RoseAccent.copy(alpha = 0.16f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "⚠ ${bat.thermalWarning}",
                        color = RoseAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Live Battery Hero
        item {
            BentoCard(title = "Năng lượng", accent = accent, badge = bat.statusText) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TelemetryGauge(percent = bat.percent, color = accent, size = 82.dp, strokeWidth = 8.dp)
                    Spacer(modifier = Modifier.width(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${String.format("%.1f", bat.temperatureC)} °C",
                            color = if (bat.temperatureC >= 42.0) RoseAccent else TextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "${String.format("%.3f", bat.voltageV)} V  •  ${String.format("%.2f", abs(bat.powerW))} W",
                            color = TextSecondary,
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        if (bat.isCharging && chargerDetails.protocolName != "Chưa kết nối") {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = chargerDetails.protocolName,
                                color = if (chargerDetails.protocolName.contains("chậm", true)) AmberAccent else EmeraldAccent,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (chargerDetails.subProtocol.isNotEmpty()) {
                                Text(
                                    text = chargerDetails.subProtocol,
                                    color = CyanAccent.copy(alpha = 0.85f),
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else if (bat.chargingProtocol.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = bat.chargingProtocol,
                                color = if (bat.chargingProtocol.contains("chậm", true)) AmberAccent else EmeraldAccent,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Dòng điện tức thời", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f).padding(end = 8.dp), maxLines = 1)
                    Text("${bat.currentMa} mA", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, maxLines = 1, softWrap = false)
                }
                Spacer(modifier = Modifier.height(6.dp))
                val absHist = currentHistory.map { abs(it) }
                val maxMa = (absHist.maxOrNull() ?: 3000).coerceAtLeast(1000).toFloat()
                NeonWaveformChart(
                    values = if (absHist.size >= 2) absHist else listOf(0, abs(bat.currentMa)),
                    maxValue = maxMa,
                    lineColor = accent,
                    interactive = true,
                    unit = " mA",
                    modifier = Modifier.fillMaxWidth().height(72.dp)
                )
                if (bat.isCharging && minsToFull > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TelemetryRow(
                        "Dự báo đầy 100%",
                        if (minsToFull >= 60) "${minsToFull / 60}h ${minsToFull % 60}m" else "${minsToFull} phút",
                        EmeraldAccent
                    )
                }
            }
        }

        // #10 Charger & Multi-Protocol Analyzer
        item {
            BentoCard(
                title = "Bộ sạc & Chuẩn sạc",
                accent = CyanAccent,
                badge = if (bat.isCharging) String.format("%.1f W", abs(bat.powerW)) else "Chờ sạc"
            ) {
                TelemetryRow("Nguồn cắm", chargerDetails.plugLabel, if (bat.isCharging) EmeraldAccent else TextSecondary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.5.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = "Chuẩn sạc",
                        color = TextSecondary,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = chargerDetails.protocolName,
                            color = CyanAccent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (chargerDetails.subProtocol.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(1.dp))
                            Text(
                                text = chargerDetails.subProtocol,
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (chargerDetails.negotiatedMaxWattW > 0.0) {
                    TelemetryRow(
                        "Đàm phán",
                        String.format("%.1f V • %d mA (%.0f W)", chargerDetails.negotiatedMaxVoltageV, chargerDetails.negotiatedMaxCurrentMa, chargerDetails.negotiatedMaxWattW),
                        VioletAccent
                    )
                }
                TelemetryRow(
                    "Đánh giá cáp",
                    chargerDetails.cableVerdict,
                    if (chargerDetails.cableVerdict.startsWith("Cảnh báo")) RoseAccent else EmeraldAccent
                )
            }
        }

        // #7 Battery Health, Screen-off Drain & SOT
        item {
            val shownHealth = if (labSnap.estimatedHealthPct > 0) labSnap.estimatedHealthPct else bat.healthPercent
            val healthBadge = if (shownHealth > 0) "$shownHealth%" else bat.healthText
            BentoCard(title = "Sức khỏe pin & Hao chờ", accent = EmeraldAccent, badge = healthBadge) {
                TelemetryRow("Công nghệ", bat.technology)
                if (shownHealth > 0) {
                    val healthColor = when {
                        shownHealth >= 85 -> EmeraldAccent
                        shownHealth >= 75 -> AmberAccent
                        else -> RoseAccent
                    }
                    TelemetryRow("Độ chai pin", "$shownHealth% sức khỏe", healthColor)
                }
                TelemetryRow(
                    "Dung lượng",
                    "${if (bat.designCapacityMah > 0) "${bat.designCapacityMah} mAh" else "--"} / ${if (bat.chargeFullMah > 0) "${bat.chargeFullMah} mAh" else "--"}",
                    CyanAccent
                )
                TelemetryRow(
                    "Chu kỳ sạc",
                    if (bat.cycleCount >= 0) "${bat.cycleCount} chu kỳ" else "Cần Shizuku / Không hỗ trợ",
                    if (bat.cycleCount >= 0) EmeraldAccent else TextSecondary
                )
                TelemetryRow(
                    "Hao tắt màn",
                    if (labSnap.screenOffDrainPerHour >= 0.0)
                        String.format("%.2f %%/giờ (%dp)", labSnap.screenOffDrainPerHour, labSnap.lastScreenOffMinutes)
                    else "Đang tích lũy (>10 phút nghỉ)",
                    if (labSnap.screenOffDrainPerHour in 0.0..1.2) EmeraldAccent else AmberAccent
                )
                if (labSnap.totalSotMinutes > 0) {
                    TelemetryRow(
                        "Sáng MH (SOT)",
                        "${labSnap.totalSotMinutes / 60}h ${labSnap.totalSotMinutes % 60}m",
                        CyanAccent
                    )
                }
            }
        }

        // #6 Persistent Charging Curve Logger
        item {
            val pts = labSnap.curvePoints
            BentoCard(
                title = AppPrefs.tr("Đường cong Sạc (Lưu trữ)", "Charging Curve Lab"),
                accent = CyanAccent,
                badge = "${pts.size} mốc"
            ) {
                if (pts.isEmpty()) {
                    Text(
                        text = "Cắm sạc để tự động ghi và lưu đường cong công suất (W), dòng (mA), nhiệt độ theo từng % pin.",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                } else {
                    val wattScaled = pts.map { (it.powerW * 10.0).toInt().coerceAtLeast(0) }
                    TelemetryRow("Đỉnh / Trung bình", String.format("%.1f W / %.1f W", labSnap.peakPowerW, labSnap.avgPowerW), EmeraldAccent)
                    if (labSnap.maxTempC > 0.0) {
                        TelemetryRow("Nhiệt sạc (Thấp → Cao)", "${String.format("%.1f", labSnap.minTempC)}°C → ${String.format("%.1f°C", labSnap.maxTempC)}", AmberAccent)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    NeonWaveformChart(
                        values = if (wattScaled.size >= 2) wattScaled else listOf(0, wattScaled.first()),
                        maxValue = (wattScaled.maxOrNull() ?: 100).coerceAtLeast(100).toFloat(),
                        lineColor = EmeraldAccent,
                        interactive = true,
                        valueFormatter = { String.format("%.1f W", it / 10.0) },
                        modifier = Modifier.fillMaxWidth().height(76.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(BentoCardAlt)
                            .clickable {
                                BatteryLabManager.resetChargingCurve(context)
                                curveResetNonce++
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Xóa lịch sử đường cong", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        // #8 Battery Guard & Auto Root Bypass Charging
        item {
            BentoCard(
                title = "Bảo vệ Pin & Sạc nhánh",
                accent = if (guardCfg.enabled) EmeraldAccent else AmberAccent,
                badge = if (labSnap.autoBypassActive) "Bypass ON" else if (guardCfg.enabled) "Đang canh" else "Tắt"
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Bật cảnh báo bảo vệ pin", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Báo khi đầy ngưỡng hoặc quá nóng", color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Switch(
                        checked = guardCfg.enabled,
                        onCheckedChange = { enable ->
                            if (enable && Build.VERSION.SDK_INT >= 33 &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            updateGuard(guardCfg.copy(enabled = enable))
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = EmeraldAccent)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text("Ngưỡng % pin mục tiêu", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(80, 85, 90, 95).forEach { pct ->
                        val active = guardCfg.targetChargePercent == pct
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) EmeraldAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                .clickable { updateGuard(guardCfg.copy(targetChargePercent = pct)) }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("$pct%", color = if (active) EmeraldAccent else TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text("Cảnh báo nhiệt độ sạc", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(40.0, 42.0, 44.0).forEach { t ->
                        val active = abs(guardCfg.maxTempAlertC - t) < 0.1
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) RoseAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                .clickable { updateGuard(guardCfg.copy(maxTempAlertC = t)) }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${t.toInt()}°C", color = if (active) RoseAccent else TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Âm thanh & Rung cảnh báo",
                        color = TextPrimary,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Switch(
                        checked = guardCfg.soundAndVibeAlert,
                        onCheckedChange = { updateGuard(guardCfg.copy(soundAndVibeAlert = it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = CyanAccent)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = if (rootUnlocked) "Auto Bypass Charging (Root)" else "Auto Bypass (Root 🔒)",
                            color = if (rootUnlocked) TextPrimary else TextSecondary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (rootUnlocked) "Tự ngắt nạp pin ở ${guardCfg.targetChargePercent}%" else "Yêu cầu quyền Root (su uid=0)",
                            color = if (rootUnlocked) TextSecondary else AmberAccent,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Switch(
                        enabled = rootUnlocked,
                        checked = rootUnlocked && guardCfg.autoRootBypass,
                        onCheckedChange = { updateGuard(guardCfg.copy(autoRootBypass = it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = RoseAccent)
                    )
                }
            }
        }

        if (thermalZones.isNotEmpty()) {
            item(key = "bat_thermal_map") {
                ThermalHeatmapCard(
                    thermalZones = thermalZones,
                    batteryTempC = bat.temperatureC,
                    compact = true
                )
            }
        }
    }
}
