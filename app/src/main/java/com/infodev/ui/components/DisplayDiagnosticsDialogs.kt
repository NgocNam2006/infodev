package com.infodev.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.opengl.GLSurfaceView
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.infodev.data.BatteryNetworkCollector
import com.infodev.data.CameraSensorCollector
import com.infodev.data.DiagnosticsEngine
import com.infodev.data.GpuBenchResult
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

@Composable
internal fun ConfigureFullscreenDialogWindow() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.parent as? DialogWindowProvider)?.window
        if (window != null) {
            window.setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT
            )
            WindowCompat.setDecorFitsSystemWindows(window, false)
        }
        onDispose {}
    }
}

/**
 * #1 Full-screen 5-mode Display & Touch Diagnostics Suite
 * Modes: 0=Dead Pixel (8 colors), 1=OLED Burn-in, 2=Gray Uniformity, 3=Touch Grid (12x20), 4=Multi-touch 10-finger + Hz
 */
@Composable
fun DisplayDiagnosticsDialog(
    initialMode: Int = 0,
    onDismiss: () -> Unit
) {
    var mode by remember { mutableIntStateOf(initialMode.coerceIn(0, 4)) }
    var solidIdx by remember { mutableIntStateOf(0) }
    var burnInIdx by remember { mutableIntStateOf(0) }
    var grayIdx by remember { mutableIntStateOf(0) }

    val gridCols = 12
    val gridRows = 20
    var touchedCells by remember { mutableStateOf<Set<Int>>(emptySet()) }

    var touchPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var touchHz by remember { mutableIntStateOf(0) }
    var peakTouchHz by remember { mutableIntStateOf(0) }

    val solidColors = listOf(
        Color.Red to "Đỏ (R)",
        Color.Green to "Xanh lá (G)",
        Color.Blue to "Xanh dương (B)",
        Color.White to "Trắng",
        Color.Black to "Đen",
        Color.Yellow to "Vàng",
        Color.Cyan to "Cyan",
        Color.Magenta to "Magenta"
    )
    val grayLevels = listOf(0.05f, 0.12f, 0.25f, 0.50f, 0.75f, -1f) // -1f = gradient banding

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        ConfigureFullscreenDialogWindow()
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            when (mode) {
                0 -> {
                    val (col, label) = solidColors[solidIdx]
                    val fg = if (col == Color.White || col == Color.Yellow || col == Color.Cyan) Color.Black else Color.White
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(col)
                            .clickable { solidIdx = (solidIdx + 1) % solidColors.size },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$label (${solidIdx + 1}/${solidColors.size})\nChạm để đổi màu",
                            color = fg.copy(alpha = 0.7f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                1 -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { burnInIdx = (burnInIdx + 1) % 3 }
                    ) {
                        when (burnInIdx) {
                            0 -> Canvas(modifier = Modifier.fillMaxSize()) {
                                val cell = 48f
                                val cols = (size.width / cell).toInt() + 1
                                val rows = (size.height / cell).toInt() + 1
                                for (r in 0..rows) {
                                    for (c in 0..cols) {
                                        val color = if ((r + c) % 2 == 0) Color(0xFFCCCCCC) else Color(0xFF222222)
                                        drawRect(color, Offset(c * cell, r * cell), Size(cell, cell))
                                    }
                                }
                            }
                            1 -> Row(modifier = Modifier.fillMaxSize()) {
                                listOf(Color.Red, Color.Green, Color.Blue, Color.White).forEach {
                                    Box(modifier = Modifier.weight(1f).fillMaxHeight().background(it))
                                }
                            }
                            else -> Box(modifier = Modifier.fillMaxSize().background(Color(0xFF808080)))
                        }
                        Text(
                            text = when (burnInIdx) {
                                0 -> "Burn-in: Bàn cờ (Chạm đổi mẫu)"
                                1 -> "Burn-in: Thanh RGB (Chạm đổi mẫu)"
                                else -> "Burn-in: Xám 50% (Soi lưu ảnh)"
                            },
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.65f))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
                2 -> {
                    val lvl = grayLevels[grayIdx]
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { grayIdx = (grayIdx + 1) % grayLevels.size }
                    ) {
                        if (lvl < 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Brush.verticalGradient(listOf(Color.Black, Color(0xFF808080), Color.White)))
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize().background(Color(lvl, lvl, lvl)))
                        }
                        Text(
                            text = if (lvl < 0f) "Gradient Banding (Chạm đổi)" else "Xám ${(lvl * 100).roundToInt()}% (Soi ám/loang OLED)",
                            color = if (lvl > 0.6f) Color.Black else Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.45f))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
                3 -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ObsidianBg)
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val added = mutableSetOf<Int>()
                                        ev.changes.filter { it.pressed }.forEach { ch ->
                                            val c = ((ch.position.x / size.width.coerceAtLeast(1)) * gridCols).toInt().coerceIn(0, gridCols - 1)
                                            val r = ((ch.position.y / size.height.coerceAtLeast(1)) * gridRows).toInt().coerceIn(0, gridRows - 1)
                                            added.add(r * gridCols + c)
                                        }
                                        if (added.isNotEmpty()) touchedCells = touchedCells + added
                                    }
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cw = size.width / gridCols
                            val ch = size.height / gridRows
                            for (r in 0 until gridRows) {
                                for (c in 0 until gridCols) {
                                    val idx = r * gridCols + c
                                    val hit = touchedCells.contains(idx)
                                    drawRect(
                                        color = if (hit) EmeraldAccent.copy(alpha = 0.72f) else Color(0xFF141C2B),
                                        topLeft = Offset(c * cw + 1f, r * ch + 1f),
                                        size = Size(cw - 2f, ch - 2f)
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = 36.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.75f))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Ô đã chạm: ${touchedCells.size}/${gridCols * gridRows}",
                                color = EmeraldAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = "Reset",
                                color = CyanAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.clickable { touchedCells = emptySet() }
                            )
                        }
                    }
                }
                else -> {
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
                                drawCircle(color = CyanAccent.copy(alpha = 0.25f), radius = 92f, center = pt)
                                drawCircle(color = CyanAccent, radius = 32f, center = pt)
                            }
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = 36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.7f))
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Điểm chạm: ${touchPoints.size} / 10 ngón",
                                color = CyanAccent,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "Touch Rate: $touchHz Hz • Đỉnh: $peakTouchHz Hz",
                                color = EmeraldAccent,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            // Floating compact mode selector bar at top
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 14.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("Màu", "Burn-in", "Xám", "Lưới", "Đa điểm").forEachIndexed { idx, lbl ->
                    val active = mode == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) CyanAccent.copy(alpha = 0.26f) else Color.Transparent)
                            .clickable { mode = idx }
                            .padding(vertical = 6.dp, horizontal = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = lbl,
                            color = if (active) CyanAccent else Color.White.copy(alpha = 0.78f),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            softWrap = false
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(RoseAccent.copy(alpha = 0.28f))
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Đóng", tint = RoseAccent, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

/**
 * #2 Audio, Speaker Stereo L/R, Frequency Sweep, 165Hz Water Cleaner, Live Mic Meter & Haptics Lab
 */
@Composable
fun AudioHapticLabDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val audioStop = remember { AtomicBoolean(false) }
    var audioBusy by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Sẵn sàng kiểm tra loa & micro") }
    var sweepHz by remember { mutableIntStateOf(0) }
    var cleanProgress by remember { mutableFloatStateOf(0f) }

    val micMonitor = remember { DiagnosticsEngine.MicLevelMonitor(context) }
    var micActive by remember { mutableStateOf(false) }
    var micDb by remember { mutableDoubleStateOf(0.0) }
    var micBars by remember { mutableStateOf(List(24) { 0f }) }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val ok = micMonitor.start { db, norm ->
                micDb = db
                micBars = (micBars.drop(1) + norm)
            }
            micActive = ok
            if (!ok) Toast.makeText(context, "Không thể mở Micro", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Cần quyền Micro để đo sóng âm", Toast.LENGTH_SHORT).show()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            audioStop.set(true)
            micMonitor.stop()
        }
    }

    fun startStereo(channel: String, label: String) {
        if (audioBusy) return
        audioBusy = true
        statusText = "Đang phát: $label (660 Hz)"
        Thread {
            DiagnosticsEngine.playStereoTone(channel, 660, 950)
            audioBusy = false
            statusText = "Đã phát xong $label"
        }.start()
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(BentoCardBg)
                .border(1.dp, CyanAccent.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Loa, Micro & Rung Haptic",
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = "Đóng", tint = TextSecondary, modifier = Modifier.size(18.dp))
                }
            }

            Text(statusText, color = CyanAccent, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace, maxLines = 2)

            // Stereo L / R / Both
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("L" to "Loa Trái (L)", "R" to "Loa Phải (R)", "BOTH" to "Cả 2 (Stereo)").forEach { (ch, lbl) ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(BentoCardAlt)
                            .clickable(enabled = !audioBusy) { startStereo(ch, lbl) }
                            .padding(vertical = 9.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(lbl, color = TextPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                    }
                }
            }

            // Frequency Sweep + Speaker Water Eject 165Hz
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (audioBusy) {
                            audioStop.set(true)
                        } else {
                            audioStop.set(false)
                            audioBusy = true
                            statusText = "Quét tần số 80Hz → 12kHz..."
                            Thread {
                                DiagnosticsEngine.runFrequencySweep(80, 12000, 3500, { hz -> sweepHz = hz }, audioStop)
                                audioBusy = false
                                statusText = "Hoàn tất quét dải tần"
                            }.start()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = VioletAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        if (audioBusy && sweepHz > 0) "${sweepHz}Hz" else "Quét tần số",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Button(
                    onClick = {
                        if (audioBusy) {
                            audioStop.set(true)
                        } else {
                            audioStop.set(false)
                            audioBusy = true
                            cleanProgress = 0f
                            statusText = "Đẩy nước / bụi loa (165Hz)..."
                            Thread {
                                DiagnosticsEngine.runSpeakerCleaner(10000, { p -> cleanProgress = p }, audioStop)
                                audioBusy = false
                                cleanProgress = 0f
                                statusText = "Đã hoàn tất đẩy nước loa!"
                            }.start()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanAccent.copy(alpha = 0.2f), contentColor = CyanAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.WaterDrop, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        if (cleanProgress > 0f) "${(cleanProgress * 100).roundToInt()}%" else "Đẩy nước 165Hz",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (cleanProgress > 0f) {
                LinearProgressIndicator(
                    progress = { cleanProgress },
                    color = CyanAccent,
                    trackColor = BentoCardAlt,
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
                )
            }

            // Live Mic Meter
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianBg)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (micActive) "Micro: ${String.format("%.1f", micDb)} dB" else "Kiểm tra Micro (Live)",
                        color = if (micActive) EmeraldAccent else TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        maxLines = 2
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (micActive) RoseAccent.copy(alpha = 0.22f) else EmeraldAccent.copy(alpha = 0.2f))
                            .clickable {
                                if (micActive) {
                                    micMonitor.stop()
                                    micActive = false
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        val ok = micMonitor.start { db, norm ->
                                            micDb = db
                                            micBars = (micBars.drop(1) + norm)
                                        }
                                        micActive = ok
                                    } else {
                                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Mic, contentDescription = null, tint = if (micActive) RoseAccent else EmeraldAccent, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (micActive) "Dừng" else "Bật Mic", color = if (micActive) RoseAccent else EmeraldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().height(34.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    micBars.forEach { v ->
                        val hFrac = v.coerceIn(0.08f, 1f)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(hFrac)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    when {
                                        v > 0.78f -> RoseAccent
                                        v > 0.45f -> AmberAccent
                                        else -> EmeraldAccent
                                    }
                                )
                        )
                    }
                }
            }

            // Haptics Patterns
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Vibration, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Mô-tơ rung (Haptic Patterns)", color = TextSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("click" to "Nhẹ", "double" to "Kép", "heavy" to "Mạnh", "ramp" to "Sóng").forEach { (pat, lbl) ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(AmberAccent.copy(alpha = 0.16f))
                            .clickable { DiagnosticsEngine.triggerHapticPattern(context, pat) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(lbl, color = AmberAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

/**
 * #4 OpenGL ES 2.0 3D GPU & Frame Pacing Benchmark Dialog
 */
@Composable
fun GpuBenchmarkDialog(
    onResultSaved: (GpuBenchResult) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var durationSec by remember { mutableIntStateOf(30) }
    var running by remember { mutableStateOf(true) }
    var elapsedSec by remember { mutableIntStateOf(0) }
    var liveFps by remember { mutableIntStateOf(0) }
    var liveTemp by remember { mutableDoubleStateOf(0.0) }
    var startTemp by remember { mutableDoubleStateOf(0.0) }
    var peakTemp by remember { mutableDoubleStateOf(0.0) }
    var finalResult by remember { mutableStateOf<GpuBenchResult?>(null) }

    val frameTimesMs = remember { Collections.synchronizedList(mutableListOf<Double>()) }
    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }
    var loadMultiplier by remember { mutableIntStateOf(30) }
    val spec = remember(loadMultiplier) { DiagnosticsEngine.gpuLoadSpecFor(loadMultiplier) }
    var showFloatingPanel by remember { mutableStateOf(true) }
    var panelOffsetX by remember { mutableFloatStateOf(0f) }
    var panelOffsetY by remember { mutableFloatStateOf(0f) }

    val tierAccent = when {
        loadMultiplier <= 30 -> CyanAccent
        loadMultiplier <= 150 -> AmberAccent
        loadMultiplier <= 350 -> RoseAccent
        else -> VioletAccent
    }

    LaunchedEffect(running, durationSec, loadMultiplier) {
        if (!running) return@LaunchedEffect
        frameTimesMs.clear()
        elapsedSec = 0
        finalResult = null
        val t0 = withContext(Dispatchers.IO) {
            val b = BatteryNetworkCollector.collectBattery(context)
            val z = CameraSensorCollector.collectThermalZones(b.temperatureC)
            z.firstOrNull { it.type.contains("GPU", true) }?.tempC ?: b.temperatureC
        }
        startTemp = t0
        peakTemp = t0
        liveTemp = t0

        for (sec in 1..durationSec) {
            if (!running) break
            delay(1000L)
            elapsedSec = sec
            val recent = synchronized(frameTimesMs) { frameTimesMs.takeLast(60) }
            if (recent.isNotEmpty()) {
                liveFps = (1000.0 / recent.average()).roundToInt().coerceIn(0, 240)
            }
            val tNow = withContext(Dispatchers.IO) {
                val b = BatteryNetworkCollector.collectBattery(context)
                val z = CameraSensorCollector.collectThermalZones(b.temperatureC)
                z.firstOrNull { it.type.contains("GPU", true) }?.tempC ?: b.temperatureC
            }
            liveTemp = tNow
            if (tNow > peakTemp) peakTemp = tNow
        }

        val snap = synchronized(frameTimesMs) { frameTimesMs.toList() }
        val res = DiagnosticsEngine.computeGpuBenchStats(snap, startTemp, peakTemp)
        finalResult = res
        onResultSaved(res)
        running = false
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { glViewRef?.onPause() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        ConfigureFullscreenDialogWindow()
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF070B14))) {
            key(loadMultiplier) {
                AndroidView(
                    factory = { ctx ->
                        GLSurfaceView(ctx).apply {
                            setEGLContextClientVersion(2)
                            setRenderer(
                                DiagnosticsEngine.GpuBenchmarkRenderer(loadMultiplier = loadMultiplier) { dtMs ->
                                    if (running) frameTimesMs.add(dtMs)
                                }
                            )
                            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                            glViewRef = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Top HUD (status bar safe, compact)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = if (running) "GPU 3D ${loadMultiplier}× • ${elapsedSec}s/${durationSec}s" else "Hoàn tất GPU 3D ${loadMultiplier}×",
                        color = tierAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2
                    )
                    Text(
                        text = "FPS: $liveFps  •  ${String.format("%.1f°C", liveTemp)}",
                        color = EmeraldAccent,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (showFloatingPanel) CyanAccent.copy(alpha = 0.22f) else BentoCardAlt)
                        .clickable { showFloatingPanel = !showFloatingPanel }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (showFloatingPanel) "Ẩn" else "Bảng",
                        color = if (showFloatingPanel) CyanAccent else TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = "Đóng", tint = RoseAccent, modifier = Modifier.size(20.dp))
                }
            }

            // Compact, evenly aligned Draggable Floating Control Window (4×3 grid: 10×..500×)
            val res = finalResult
            if (res == null && showFloatingPanel) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 324.dp)
                        .fillMaxWidth(0.90f)
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 28.dp)
                        .offset { IntOffset(panelOffsetX.roundToInt(), panelOffsetY.roundToInt()) }
                        .clip(RoundedCornerShape(16.dp))
                        .background(BentoCardBg.copy(alpha = 0.90f))
                        .border(1.dp, tierAccent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                panelOffsetX = (panelOffsetX + dragAmount.x).coerceIn(-300f, 300f)
                                panelOffsetY = (panelOffsetY + dragAmount.y).coerceIn(-900f, 120f)
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Compact Header Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(TextSecondary.copy(alpha = 0.6f))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Mức tải ${loadMultiplier}× • ${spec.totalTriangles / 1000}kΔ • ${spec.totalRaymarchSteps}st",
                            color = TextSecondary,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f).padding(end = 6.dp)
                        )
                        Text(
                            text = "—",
                            color = TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(BentoCardAlt)
                                .clickable { showFloatingPanel = false }
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (elapsedSec.toFloat() / durationSec.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        color = tierAccent,
                        trackColor = Color.White.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp))
                    )
                    // 4×3 uniform multiplier grid (10×..500×)
                    DiagnosticsEngine.GPU_LOAD_MULTIPLIERS.chunked(4).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            rowItems.forEach { m ->
                                val active = loadMultiplier == m
                                val mAccent = when {
                                    m <= 30 -> CyanAccent
                                    m <= 150 -> AmberAccent
                                    m <= 350 -> RoseAccent
                                    else -> VioletAccent
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (active) mAccent.copy(alpha = 0.28f) else BentoCardAlt)
                                        .border(
                                            width = if (active) 1.dp else 0.dp,
                                            color = if (active) mAccent.copy(alpha = 0.7f) else Color.Transparent,
                                            shape = RoundedCornerShape(7.dp)
                                        )
                                        .clickable {
                                            if (loadMultiplier != m) loadMultiplier = m
                                        }
                                        .padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${m}×",
                                        color = if (active) mAccent else TextPrimary,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                    // Duration row
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf(30 to "30s", 60 to "60s", 180 to "3 phút").forEach { (sec, lbl) ->
                            val active = durationSec == sec
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (active) CyanAccent.copy(alpha = 0.25f) else BentoCardAlt)
                                    .clickable {
                                        if (durationSec != sec) durationSec = sec
                                    }
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lbl, color = if (active) CyanAccent else TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            } else if (res != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 40.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(BentoCardBg.copy(alpha = 0.94f))
                        .border(1.dp, EmeraldAccent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Kết quả GPU 3D ${loadMultiplier}× (${res.totalFrames} frames)", color = EmeraldAccent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    TelemetryRow("Điểm GPU", "${res.score} điểm", CyanAccent)
                    TelemetryRow("Avg FPS / 1% Low", "${String.format("%.1f", res.avgFps)} / ${res.onePercentLowFps} FPS", EmeraldAccent)
                    TelemetryRow("Ổn định khung hình", "${res.stabilityPercent}% (Min ${res.minFps} / Max ${res.maxFps})", VioletAccent)
                    TelemetryRow("Nhiệt độ (Δ)", "${String.format("%.1f°C", res.startTempC)} → ${String.format("%.1f°C", res.peakTempC)} (+${String.format("%.1f°C", res.tempDeltaC)})", AmberAccent)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                finalResult = null
                                running = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = CyanAccent),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Chạy lại", maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent, contentColor = ObsidianBg),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Đóng", maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
