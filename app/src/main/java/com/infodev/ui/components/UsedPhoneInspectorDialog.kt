package com.infodev.ui.components

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.infodev.data.AppPrefs
import com.infodev.model.DeviceDashboardState
import com.infodev.ui.theme.AmberAccent
import com.infodev.ui.theme.BentoCardAlt
import com.infodev.ui.theme.BentoCardBg
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.ObsidianBg
import com.infodev.ui.theme.RoseAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary

/**
 * Interactive 7-step Used Phone & Hardware Health Inspector for InfoDev v1.0.
 */
@Composable
fun UsedPhoneInspectorDialog(
    state: DeviceDashboardState,
    onOpenDeadPixel: () -> Unit,
    onOpenTouchTest: () -> Unit,
    onTriggerVibe: () -> Unit,
    onToggleTorch: () -> Unit,
    onPlayTone: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    var screenPassed by remember { mutableStateOf<Boolean?>(null) }
    var touchPassed by remember { mutableStateOf<Boolean?>(null) }
    var audioVibePassed by remember { mutableStateOf<Boolean?>(null) }

    val cameraAutoOk = state.cameras.size >= 2
    val sensorAutoOk = state.sensors.size >= 5
    val batteryAutoOk = state.battery.healthPercent == 0 || state.battery.healthPercent >= 80
    val romBootAutoOk = !state.system.bootloaderState.contains("Mở khóa", ignoreCase = true) &&
        !state.system.bootloaderState.contains("Unlock", ignoreCase = true)

    val checks = listOf(
        screenPassed == true,
        touchPassed == true,
        audioVibePassed == true,
        cameraAutoOk,
        sensorAutoOk,
        batteryAutoOk,
        romBootAutoOk
    )
    val score = ((checks.count { it } * 100.0) / checks.size).toInt().coerceIn(0, 100)
    val scoreColor = when {
        score >= 85 -> EmeraldAccent
        score >= 60 -> AmberAccent
        else -> RoseAccent
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(20.dp))
                .background(BentoCardBg)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                ) {
                    Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = AppPrefs.tr("Kiểm tra Máy cũ (7 bước)", "Device Inspector (7 Steps)"),
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "$score/100",
                    color = scoreColor,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(scoreColor.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${state.system.deviceDisplayName} (${state.system.model}) • ${state.hardware.socName}",
                color = CyanAccent,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(10.dp))

            // 1. Screen dead pixels
            InspectorManualStepRow(
                stepNum = "1",
                title = AppPrefs.tr("Màn hình & Điểm chết", "Display & Dead Pixels"),
                subtitle = "${state.hardware.screenWidth}x${state.hardware.screenHeight} • ${state.hardware.screenRefreshRateHz}Hz",
                passed = screenPassed,
                actionLabel = AppPrefs.tr("Test màu", "Test Colors"),
                onAction = {
                    onDismiss()
                    onOpenDeadPixel()
                },
                onSetPass = { screenPassed = it }
            )

            // 2. Multi-touch & Touch Hz
            InspectorManualStepRow(
                stepNum = "2",
                title = AppPrefs.tr("Cảm ứng & Touch Hz", "Multi-Touch & Hz"),
                subtitle = AppPrefs.tr("Vuốt kiểm tra điểm liệt & Hz", "Verify touch points & sampling rate"),
                passed = touchPassed,
                actionLabel = AppPrefs.tr("Test chạm", "Touch Test"),
                onAction = {
                    onDismiss()
                    onOpenTouchTest()
                },
                onSetPass = { touchPassed = it }
            )

            // 3. Speaker, Vibration, Flash
            InspectorManualStepRow(
                stepNum = "3",
                title = AppPrefs.tr("Loa 880Hz, Rung & Flash", "Speaker, Vibe & Flash"),
                subtitle = AppPrefs.tr("Chạm nút để phát thử & kiểm chứng", "Tap controls below to verify"),
                passed = audioVibePassed,
                actionLabel = AppPrefs.tr("Phát 880Hz", "Play 880Hz"),
                onAction = {
                    onPlayTone()
                    onTriggerVibe()
                    onToggleTorch()
                },
                onSetPass = { audioVibePassed = it }
            )

            // 4. Camera2 auto
            InspectorAutoStepRow(
                stepNum = "4",
                title = AppPrefs.tr("Camera2 Trước / Sau", "Front & Rear Cameras"),
                detail = AppPrefs.tr("Phát hiện ${state.cameras.size} ống kính", "Detected ${state.cameras.size} lenses"),
                ok = cameraAutoOk
            )

            // 5. Sensors HAL auto
            InspectorAutoStepRow(
                stepNum = "5",
                title = AppPrefs.tr("Cảm biến phần cứng (HAL)", "Hardware Sensors (HAL)"),
                detail = AppPrefs.tr("${state.sensors.size} cảm biến • ${state.thermalZones.size} vùng nhiệt", "${state.sensors.size} sensors • ${state.thermalZones.size} thermal zones"),
                ok = sensorAutoOk
            )

            // 6. Battery Health auto
            InspectorAutoStepRow(
                stepNum = "6",
                title = AppPrefs.tr("Sức khỏe Pin & Sạc", "Battery Health & Cycles"),
                detail = buildString {
                    append(if (state.battery.healthPercent > 0) "${state.battery.healthPercent}% sức khỏe" else state.battery.healthText)
                    if (state.battery.cycleCount >= 0) append(" • ${state.battery.cycleCount} chu kỳ")
                },
                ok = batteryAutoOk
            )

            // 7. ROM & Bootloader TEE auto
            InspectorAutoStepRow(
                stepNum = "7",
                title = AppPrefs.tr("ROM & Bootloader TEE", "ROM & Bootloader TEE"),
                detail = "${state.system.romType} • ${state.system.bootloaderState}",
                ok = romBootAutoOk
            )

            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val report = buildString {
                            appendLine("# Phiếu Kiểm Tra Thiết Bị InfoDev v1.0")
                            appendLine("- **Máy**: ${state.system.deviceDisplayName} (`${state.system.model}`)")
                            appendLine("- **Chip / RAM**: ${state.hardware.socName} • ${state.hardware.ramTotalGb} GB")
                            appendLine("- **Điểm tổng**: **$score / 100**")
                            appendLine("- **1. Màn hình**: ${if (screenPassed == true) "Đạt ✓" else "Chưa xác nhận"}")
                            appendLine("- **2. Cảm ứng Touch Hz**: ${if (touchPassed == true) "Đạt ✓" else "Chưa xác nhận"}")
                            appendLine("- **3. Loa / Rung / Flash**: ${if (audioVibePassed == true) "Đạt ✓" else "Chưa xác nhận"}")
                            appendLine("- **4. Camera (${state.cameras.size})**: ${if (cameraAutoOk) "Đạt ✓" else "Cảnh báo ⚠"}")
                            appendLine("- **5. Cảm biến (${state.sensors.size})**: ${if (sensorAutoOk) "Đạt ✓" else "Cảnh báo ⚠"}")
                            appendLine("- **6. Pin**: ${state.battery.healthText} (${if (state.battery.healthPercent > 0) "${state.battery.healthPercent}%" else "N/A"})")
                            appendLine("- **7. ROM & Bootloader**: ${state.system.romType} (${state.system.romVersion}) • ${state.system.bootloaderState}")
                        }
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Phiếu kiểm tra ${state.system.deviceDisplayName}")
                            putExtra(Intent.EXTRA_TEXT, report)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, AppPrefs.tr("Chia sẻ phiếu kiểm tra", "Share Inspection Report")))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ObsidianBg),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(AppPrefs.tr("Xuất phiếu", "Export Report"), fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                }
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = TextPrimary),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(AppPrefs.tr("Đóng", "Close"), fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun InspectorManualStepRow(
    stepNum: String,
    title: String,
    subtitle: String,
    passed: Boolean?,
    actionLabel: String,
    onAction: () -> Unit,
    onSetPass: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(BentoCardAlt)
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("$stepNum. $title", color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = TextSecondary, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(CyanAccent.copy(alpha = 0.16f))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text(actionLabel, color = CyanAccent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val okSel = passed == true
            val failSel = passed == false
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (okSel) EmeraldAccent.copy(alpha = 0.22f) else BentoCardBg)
                    .clickable { onSetPass(true) }
                    .padding(vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(AppPrefs.tr("✓ Đạt", "✓ Pass"), color = if (okSel) EmeraldAccent else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (failSel) RoseAccent.copy(alpha = 0.22f) else BentoCardBg)
                    .clickable { onSetPass(false) }
                    .padding(vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(AppPrefs.tr("✕ Lỗi", "✕ Issue"), color = if (failSel) RoseAccent else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

@Composable
private fun InspectorAutoStepRow(
    stepNum: String,
    title: String,
    detail: String,
    ok: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(BentoCardAlt)
            .padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text("$stepNum. $title", color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, color = if (ok) EmeraldAccent else AmberAccent, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(
            imageVector = if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
            contentDescription = null,
            tint = if (ok) EmeraldAccent else AmberAccent,
            modifier = Modifier.size(18.dp)
        )
    }
}
