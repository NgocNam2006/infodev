package com.infodev.ui.tabs

import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.infodev.data.AppPrefs
import com.infodev.data.BatteryNetworkCollector
import com.infodev.data.CameraSensorCollector
import com.infodev.data.FloatingHudPrefs
import com.infodev.data.GameSessionManager
import com.infodev.data.HardwareCollector
import com.infodev.model.DeviceDashboardState
import com.infodev.service.FloatingMonitorService
import com.infodev.ui.components.BentoCard
import com.infodev.ui.components.HudLivePreviewBox
import com.infodev.ui.components.NeonWaveformChart
import com.infodev.ui.components.TelemetryRow
import com.infodev.ui.components.UsedPhoneInspectorDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.infodev.ui.theme.AmberAccent
import com.infodev.ui.theme.BentoCardAlt
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.ObsidianBg
import com.infodev.ui.theme.RoseAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary
import com.infodev.ui.theme.VioletAccent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HardwareTestTab(currentBatPercent: Int = 0, state: DeviceDashboardState? = null) {
    val context = LocalContext.current
    var screenTestColorIdx by remember { mutableIntStateOf(-1) }
    var showMultiTouch by remember { mutableStateOf(false) }
    var showInspector by remember { mutableStateOf(false) }
    var torchOn by remember { mutableStateOf(false) }
    var proximityVal by remember { mutableFloatStateOf(-1f) }
    var overlayRunning by remember { mutableStateOf(FloatingMonitorService.isRunning) }
    var hudCfg by remember { mutableStateOf(FloatingHudPrefs.load(context)) }
    var isRecording by remember { mutableStateOf(GameSessionManager.isRecording) }
    var sessions by remember { mutableStateOf(GameSessionManager.loadSessions(context)) }

    var stressRunning by remember { mutableStateOf(false) }
    var stressDurationSec by remember { mutableIntStateOf(15) }
    var stressElapsedSec by remember { mutableIntStateOf(0) }
    var stressRetentionHist by remember { mutableStateOf<List<Int>>(emptyList()) }
    var stressTempStart by remember { mutableDoubleStateOf(0.0) }
    var stressTempPeak by remember { mutableDoubleStateOf(0.0) }

    LaunchedEffect(stressRunning, stressDurationSec) {
        if (!stressRunning) return@LaunchedEffect
        val stopFlag = AtomicBoolean(false)
        val workers = mutableListOf<Thread>()
        val coreWorkers = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)
        repeat(coreWorkers) {
            val t = Thread {
                var x = 1.0001
                while (!stopFlag.get() && !Thread.currentThread().isInterrupted) {
                    x = kotlin.math.sqrt(x * 1.000001 + 0.123456)
                    if (x > 1e6) x = 1.0001
                }
            }.apply { priority = Thread.MIN_PRIORITY; start() }
            workers.add(t)
        }
        try {
            stressElapsedSec = 0
            stressRetentionHist = emptyList()
            stressTempStart = 0.0
            stressTempPeak = 0.0
            for (sec in 1..stressDurationSec) {
                if (!stressRunning) break
                delay(1000L)
                val (retentionPct, cpuTemp) = withContext(Dispatchers.IO) {
                    val hw = HardwareCollector.collect(context)
                    val bat = BatteryNetworkCollector.collectBattery(context)
                    val zones = CameraSensorCollector.collectThermalZones(bat.temperatureC)
                    val cTemp = zones.firstOrNull { it.type.contains("CPU", true) }?.tempC ?: bat.temperatureC
                    val totalWeightedMax = hw.clusters.sumOf { it.coreCount * it.maxMhz }
                    val totalClusterCores = hw.clusters.sumOf { it.coreCount }
                    val avgMax = if (totalClusterCores > 0 && totalWeightedMax > 0) {
                        totalWeightedMax.toDouble() / totalClusterCores.toDouble()
                    } else {
                        (hw.coreFreqs.maxOfOrNull { it.currentMhz } ?: 2000).toDouble().coerceAtLeast(1.0)
                    }
                    val avgCur = if (hw.coreFreqs.isNotEmpty()) hw.coreFreqs.map { it.currentMhz }.average() else 0.0
                    val pct = ((avgCur / avgMax) * 100.0).toInt().coerceIn(5, 100)
                    pct to cTemp
                }
                if (sec == 1) stressTempStart = cpuTemp
                if (cpuTemp > stressTempPeak) stressTempPeak = cpuTemp
                stressElapsedSec = sec
                stressRetentionHist = stressRetentionHist + retentionPct
            }
        } finally {
            stopFlag.set(true)
            workers.forEach { it.interrupt() }
            stressRunning = false
        }
    }

    fun updateHud(newCfg: com.infodev.data.FloatingHudConfig) {
        hudCfg = newCfg
        FloatingHudPrefs.save(context, newCfg)
    }

    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val prox = sm.getDefaultSensor(Sensor.TYPE_PROXIMITY)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                proximityVal = event?.values?.firstOrNull() ?: -1f
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (prox != null) {
            sm.registerListener(listener, prox, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose {
            sm.unregisterListener(listener)
        }
    }

    val testColors = listOf(Color.Red, Color.Green, Color.Blue, Color.White, Color.Black)
    if (screenTestColorIdx in testColors.indices) {
        Dialog(
            onDismissRequest = { screenTestColorIdx = -1 },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(testColors[screenTestColorIdx])
                    .clickable {
                        if (screenTestColorIdx < testColors.lastIndex) screenTestColorIdx++
                        else screenTestColorIdx = -1
                    },
                contentAlignment = Alignment.BottomCenter
            ) {
                Text(
                    text = "Chạm để đổi màu (${screenTestColorIdx + 1}/${testColors.size})",
                    color = if (testColors[screenTestColorIdx] == Color.White) Color.Black else Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(bottom = 36.dp)
                )
            }
        }
    }

    if (showMultiTouch) {
        var touchPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
        var touchHz by remember { mutableIntStateOf(0) }
        var peakTouchHz by remember { mutableIntStateOf(0) }
        Dialog(
            onDismissRequest = { showMultiTouch = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg)
                    .pointerInput(Unit) {
                        var windowStartNs = 0L
                        var eventCount = 0
                        awaitPointerEventScope {
                            while (true) {
                                val ev = awaitPointerEvent()
                                touchPoints = ev.changes.filter { it.pressed }.map { it.position }
                                if (touchPoints.isNotEmpty()) {
                                    val nowNs = System.nanoTime()
                                    if (windowStartNs == 0L) {
                                        windowStartNs = nowNs
                                        eventCount = 1
                                    } else {
                                        eventCount++
                                        val diffNs = nowNs - windowStartNs
                                        if (diffNs >= 400_000_000L) {
                                            val hz = ((eventCount * 1_000_000_000L) / diffNs).toInt().coerceIn(0, 1000)
                                            touchHz = hz
                                            if (hz > peakTouchHz) peakTouchHz = hz
                                            windowStartNs = nowNs
                                            eventCount = 0
                                        }
                                    }
                                } else {
                                    windowStartNs = 0L
                                    eventCount = 0
                                }
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    touchPoints.forEach { pt ->
                        drawCircle(color = CyanAccent.copy(alpha = 0.25f), radius = 90f, center = pt)
                        drawCircle(color = CyanAccent, radius = 32f, center = pt)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Điểm chạm: ${touchPoints.size}",
                            color = CyanAccent,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "Touch Rate: $touchHz Hz (Đỉnh: $peakTouchHz Hz)",
                            color = EmeraldAccent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Button(
                        onClick = { showMultiTouch = false },
                        colors = ButtonDefaults.buttonColors(containerColor = RoseAccent)
                    ) {
                        Text("Đóng")
                    }
                }
            }
        }
    }

    if (showInspector && state != null) {
        UsedPhoneInspectorDialog(
            state = state,
            onOpenDeadPixel = { screenTestColorIdx = 0 },
            onOpenTouchTest = { showMultiTouch = true },
            onTriggerVibe = { triggerVibration(context) },
            onToggleTorch = {
                torchOn = !torchOn
                toggleTorch(context, torchOn)
            },
            onPlayTone = { playTestTone() },
            onDismiss = { showInspector = false }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 0. Inspector 1.0 & Thermal Throttling Stress Lab (v1.0)
        if (state != null) {
            item {
                BentoCard(
                    title = AppPrefs.tr("Kiểm tra Máy cũ & Stress Lab", "Inspector & Stress Lab"),
                    accent = EmeraldAccent,
                    badge = "v1.0"
                ) {
                    Text(
                        text = AppPrefs.tr(
                            "Quy trình kiểm tra 7 bước khi mua máy cũ kèm bài test giữ xung CPU Thermal Throttling.",
                            "7-step used-device health checklist plus real-time CPU Thermal Throttling test."
                        ),
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { showInspector = true },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent, contentColor = ObsidianBg),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(AppPrefs.tr("Mở Kiểm tra Máy cũ (7 bước)", "Open 7-Step Device Inspector"), fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (stressRunning) {
                                    stressRunning = false
                                } else {
                                    stressDurationSec = 15
                                    stressRunning = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (stressRunning && stressDurationSec == 15) RoseAccent else BentoCardAlt,
                                contentColor = if (stressRunning && stressDurationSec == 15) ObsidianBg else CyanAccent
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (stressRunning && stressDurationSec == 15) "Dừng (${stressElapsedSec}s)" else "Stress Nhanh 15s",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                maxLines = 1
                            )
                        }
                        Button(
                            onClick = {
                                if (stressRunning) {
                                    stressRunning = false
                                } else {
                                    stressDurationSec = 60
                                    stressRunning = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (stressRunning && stressDurationSec == 60) RoseAccent else BentoCardAlt,
                                contentColor = if (stressRunning && stressDurationSec == 60) ObsidianBg else AmberAccent
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (stressRunning && stressDurationSec == 60) "Dừng (${stressElapsedSec}s)" else "Throttling 60s",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                maxLines = 1
                            )
                        }
                    }

                    if (stressRetentionHist.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val avgRet = stressRetentionHist.average().toInt()
                        val minRet = stressRetentionHist.min()
                        TelemetryRow(AppPrefs.tr("Tiến độ", "Progress"), "$stressElapsedSec / $stressDurationSec s", CyanAccent)
                        TelemetryRow(
                            AppPrefs.tr("Giữ xung TB / Thấp nhất", "Avg / Min Clock Retention"),
                            "$avgRet% (Min $minRet%)",
                            if (avgRet >= 80) EmeraldAccent else AmberAccent
                        )
                        TelemetryRow(
                            AppPrefs.tr("Nhiệt độ CPU (Đầu -> Đỉnh)", "CPU Temp (Start -> Peak)"),
                            "${String.format("%.1f", stressTempStart)}°C -> ${String.format("%.1f°C", stressTempPeak)}",
                            if (stressTempPeak >= 78.0) RoseAccent else AmberAccent
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        NeonWaveformChart(
                            values = if (stressRetentionHist.size >= 2) stressRetentionHist else listOf(0, stressRetentionHist.first()),
                            maxValue = 100f,
                            lineColor = if (avgRet >= 80) EmeraldAccent else AmberAccent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp)
                        )
                    }
                }
            }
        }
        // Floating Overlay Monitor Pro
        item {
            BentoCard(
                title = "Cửa sổ nổi Pro",
                accent = CyanAccent,
                badge = if (overlayRunning) "ĐANG BẬT" else "TẮT"
            ) {
                Text(
                    text = "Tùy biến chỉ số hiển thị, bố cục ngang/dọc, cỡ chữ, độ mờ, biểu đồ FPS mini và khóa vị trí khi chơi game.",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (state != null) {
                    HudLivePreviewBox(hudCfg = hudCfg, state = state)
                    Spacer(modifier = Modifier.height(10.dp))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                            } else {
                                if (overlayRunning) {
                                    context.stopService(Intent(context, FloatingMonitorService::class.java))
                                    overlayRunning = false
                                } else {
                                    context.startService(Intent(context, FloatingMonitorService::class.java))
                                    overlayRunning = true
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (overlayRunning) RoseAccent else EmeraldAccent,
                            contentColor = ObsidianBg
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.MonitorHeart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (overlayRunning) "Tắt HUD" else "Bật HUD",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                    Button(
                        onClick = { updateHud(hudCfg.copy(locked = !hudCfg.locked)) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (hudCfg.locked) AmberAccent else BentoCardAlt,
                            contentColor = if (hudCfg.locked) ObsidianBg else TextPrimary
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            if (hudCfg.locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (hudCfg.locked) "Đã khóa" else "Khóa", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Bố cục hiển thị", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("horizontal" to "1 dòng", "two_line" to "2 dòng", "vertical" to "Dọc").forEach { (mode, label) ->
                        val active = hudCfg.layoutMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) CyanAccent.copy(alpha = 0.2f) else BentoCardAlt)
                                .clickable { updateHud(hudCfg.copy(layoutMode = mode)) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (active) CyanAccent else TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Chỉ số hiển thị", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HudToggleChip("FPS", hudCfg.showFps) { updateHud(hudCfg.copy(showFps = !hudCfg.showFps)) }
                    HudToggleChip("Frame Time", hudCfg.showFrameTime) { updateHud(hudCfg.copy(showFrameTime = !hudCfg.showFrameTime)) }
                    HudToggleChip("Sparkline FPS", hudCfg.showSparkline) { updateHud(hudCfg.copy(showSparkline = !hudCfg.showSparkline)) }
                    HudToggleChip("CPU %", hudCfg.showCpu) { updateHud(hudCfg.copy(showCpu = !hudCfg.showCpu)) }
                    HudToggleChip("Nhiệt CPU", hudCfg.showCpuTemp) { updateHud(hudCfg.copy(showCpuTemp = !hudCfg.showCpuTemp)) }
                    HudToggleChip("GPU %", hudCfg.showGpu) { updateHud(hudCfg.copy(showGpu = !hudCfg.showGpu)) }
                    HudToggleChip("RAM %", hudCfg.showRam) { updateHud(hudCfg.copy(showRam = !hudCfg.showRam)) }
                    HudToggleChip("Nhiệt Pin", hudCfg.showBatTemp) { updateHud(hudCfg.copy(showBatTemp = !hudCfg.showBatTemp)) }
                    HudToggleChip("Dòng mA", hudCfg.showCurrent) { updateHud(hudCfg.copy(showCurrent = !hudCfg.showCurrent)) }
                    HudToggleChip("Công suất W", hudCfg.showPowerW) { updateHud(hudCfg.copy(showPowerW = !hudCfg.showPowerW)) }
                    HudToggleChip("Mạng KB/s", hudCfg.showNetSpeed) { updateHud(hudCfg.copy(showNetSpeed = !hudCfg.showNetSpeed)) }
                    HudToggleChip("Đồng hồ trận", hudCfg.showMatchTimer) { updateHud(hudCfg.copy(showMatchTimer = !hudCfg.showMatchTimer)) }
                    HudToggleChip("Cảnh báo Throttle", hudCfg.showThrottleBadge) { updateHud(hudCfg.copy(showThrottleBadge = !hudCfg.showThrottleBadge)) }
                    HudToggleChip("Tâm ngắm ảo", hudCfg.crosshairEnabled) { updateHud(hudCfg.copy(crosshairEnabled = !hudCfg.crosshairEnabled)) }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Cỡ chữ", color = TextSecondary, fontSize = 12.sp)
                    Text("${String.format("%.1f", hudCfg.textSizeSp)} sp", color = CyanAccent, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
                Slider(
                    value = hudCfg.textSizeSp,
                    onValueChange = { updateHud(hudCfg.copy(textSizeSp = it)) },
                    valueRange = 9.5f..15.5f,
                    colors = SliderDefaults.colors(thumbColor = CyanAccent, activeTrackColor = CyanAccent)
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Độ đậm nền", color = TextSecondary, fontSize = 12.sp)
                    Text("${(hudCfg.bgAlpha * 100).toInt()}%", color = CyanAccent, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
                Slider(
                    value = hudCfg.bgAlpha,
                    onValueChange = { updateHud(hudCfg.copy(bgAlpha = it)) },
                    valueRange = 0.35f..0.95f,
                    colors = SliderDefaults.colors(thumbColor = CyanAccent, activeTrackColor = CyanAccent)
                )
            }
        }

        // Game Session Profiler
        item {
            BentoCard(
                title = "Ghi log phiên game",
                accent = VioletAccent,
                badge = if (isRecording) "ĐANG GHI" else "${sessions.size} phiên"
            ) {
                Text(
                    text = "Ghi lại FPS trung bình, 1% Low FPS, nhiệt độ CPU/Pin đỉnh, công suất W và độ sụt pin trong suốt trận game (bấm ● trên HUD hoặc nút dưới).",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (isRecording) {
                            GameSessionManager.stopAndSave(context)
                            isRecording = false
                            sessions = GameSessionManager.loadSessions(context)
                        } else {
                            if (!overlayRunning && (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context))) {
                                context.startService(Intent(context, FloatingMonitorService::class.java))
                                overlayRunning = true
                            }
                            GameSessionManager.startRecording(currentBatPercent)
                            isRecording = true
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRecording) RoseAccent else VioletAccent,
                        contentColor = ObsidianBg
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        if (isRecording) Icons.Outlined.Stop else Icons.Outlined.FiberManualRecord,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isRecording) "Dừng & Lưu phiên chơi game" else "Bắt đầu ghi phiên chơi game",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                if (sessions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    val sdf = remember { SimpleDateFormat("dd/MM HH:mm", Locale("vi", "VN")) }
                    sessions.take(5).forEach { s ->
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
                                Column {
                                    Text(
                                        text = "${sdf.format(Date(s.startedAtMs))} • ${s.durationSec / 60}m ${s.durationSec % 60}s",
                                        color = TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Avg ${String.format("%.1f", s.avgFps)} FPS • 1% Low ${s.onePercentLowFps} FPS",
                                        color = EmeraldAccent,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Row {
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
                            TelemetryRow("Nhiệt CPU / Pin đỉnh", "${String.format("%.0f°C", s.peakCpuTempC)} / ${String.format("%.1f°C", s.peakBatTempC)}", AmberAccent)
                            TelemetryRow("Công suất TB / Đỉnh", "${String.format("%.1fW", s.avgPowerW)} / ${String.format("%.1fW", s.peakPowerW)} • Sụt ${s.batteryDropPercent}%", CyanAccent)
                            if (s.fpsHistory.size >= 2) {
                                Spacer(modifier = Modifier.height(6.dp))
                                NeonWaveformChart(
                                    values = s.fpsHistory,
                                    maxValue = (s.fpsHistory.maxOrNull() ?: 60).coerceAtLeast(60).toFloat(),
                                    lineColor = EmeraldAccent,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Display & Multi-touch Tests
        item {
            BentoCard(title = "Kiểm tra Màn hình & Cảm ứng", accent = EmeraldAccent) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { screenTestColorIdx = 0 },
                        colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = CyanAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Điểm chết", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { showMultiTouch = true },
                        colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = EmeraldAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Đa chạm", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Vibration, Flashlight, Speaker Tests
        item {
            BentoCard(title = "Kiểm tra Phần cứng khác", accent = AmberAccent) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { triggerVibration(context) },
                            colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = AmberAccent),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Vibration, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Test Rung", fontSize = 13.sp)
                        }
                        Button(
                            onClick = {
                                torchOn = !torchOn
                                toggleTorch(context, torchOn)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (torchOn) AmberAccent else BentoCardAlt,
                                contentColor = if (torchOn) ObsidianBg else TextPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.FlashlightOn, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (torchOn) "Tắt Đèn" else "Đèn pin", fontSize = 13.sp)
                        }
                    }

                    Button(
                        onClick = { playTestTone() },
                        colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = VioletAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Phát âm thanh kiểm tra loa (880 Hz)", fontSize = 13.sp)
                    }
                }
            }
        }

        // Proximity Live Test
        item {
            BentoCard(title = "Cảm biến tiệm cận (Proximity)", accent = VioletAccent) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BentoCardAlt)
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Sensors, contentDescription = null, tint = VioletAccent)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Che cảm biến phía trên màn hình", color = TextSecondary, fontSize = 13.sp)
                    }
                    Text(
                        text = if (proximityVal < 0f) "--" else if (proximityVal < 2f) "GẦN (${proximityVal})" else "XA (${proximityVal})",
                        color = if (proximityVal in 0f..2f) AmberAccent else EmeraldAccent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

private fun triggerVibration(context: Context) {
    try {
        if (Build.VERSION.SDK_INT >= 31) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator.vibrate(VibrationEffect.createOneShot(400, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            v.vibrate(VibrationEffect.createOneShot(400, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    } catch (_: Exception) {
    }
}

private fun toggleTorch(context: Context, enabled: Boolean) {
    try {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = cm.cameraIdList.firstOrNull() ?: return
        cm.setTorchMode(id, enabled)
    } catch (_: Exception) {
    }
}

private fun playTestTone() {
    try {
        val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 80)
        tg.startTone(ToneGenerator.TONE_DTMF_1, 350)
    } catch (_: Exception) {
    }
}

@Composable
private fun HudToggleChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) CyanAccent.copy(alpha = 0.22f) else BentoCardAlt)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = if (selected) "✓ $label" else label,
            color = if (selected) CyanAccent else TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
