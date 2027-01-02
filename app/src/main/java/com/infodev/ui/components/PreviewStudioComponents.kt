package com.infodev.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infodev.data.AppConfig
import com.infodev.data.FloatingHudConfig
import com.infodev.model.DeviceDashboardState
import com.infodev.ui.theme.AmberAccent
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.RoseAccent
import com.infodev.ui.theme.VioletAccent
import com.infodev.ui.theme.accentColorForPreset
import kotlin.math.abs

@Composable
fun HudLivePreviewBox(
    hudCfg: FloatingHudConfig,
    state: DeviceDashboardState,
    modifier: Modifier = Modifier
) {
    val metrics = buildList {
        if (hudCfg.showFps) add("FPS ${state.hardware.screenRefreshRateHz}" to EmeraldAccent)
        if (hudCfg.showFrameTime) add("16.6ms" to CyanAccent)
        if (hudCfg.showCpu) add("CPU ${state.hardware.cpuLoadPercent}%" to CyanAccent)
        if (hudCfg.showCpuTemp) {
            val cTemp = state.thermalZones.firstOrNull { it.type.contains("cpu", true) }?.tempC ?: (state.battery.temperatureC + 4)
            add("${cTemp.toInt()}°C" to AmberAccent)
        }
        if (hudCfg.showGpu) add("GPU 48%" to VioletAccent)
        if (hudCfg.showRam) add("RAM ${state.hardware.ramPercent}%" to EmeraldAccent)
        if (hudCfg.showBatTemp) add("Pin ${String.format("%.1f", state.battery.temperatureC)}°C" to AmberAccent)
        if (hudCfg.showCurrent) add("${state.battery.currentMa}mA" to RoseAccent)
        if (hudCfg.showPowerW) add("${String.format("%.1f", abs(state.battery.powerW))}W" to AmberAccent)
        if (hudCfg.showNetSpeed) add("1.2MB/s" to CyanAccent)
        if (hudCfg.showMatchTimer) add("04:32" to Color.White)
    }

    val crossColor = runCatching { Color(android.graphics.Color.parseColor(hudCfg.crosshairColorHex)) }
        .getOrDefault(CyanAccent)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(112.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF0A101D), Color(0xFF162138), Color(0xFF0F172A))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
    ) {
        // Subtle game-horizon grid motif
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawLine(
                color = Color.White.copy(alpha = 0.05f),
                start = Offset(0f, h * 0.65f),
                end = Offset(w, h * 0.65f),
                strokeWidth = 1.dp.toPx()
            )
            for (i in 1..4) {
                val x = w * (i / 5f)
                drawLine(
                    color = Color.White.copy(alpha = 0.035f),
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }

        Text(
            text = "LIVE HUD PREVIEW",
            color = Color.White.copy(alpha = 0.35f),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
        )

        // Crosshair preview in center
        if (hudCfg.crosshairEnabled) {
            Canvas(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(hudCfg.crosshairSizeDp.dp)
            ) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val r = size.minDimension / 2f
                when (hudCfg.crosshairStyle) {
                    "dot" -> drawCircle(color = crossColor, radius = 3.dp.toPx(), center = Offset(cx, cy))
                    "circle_dot" -> {
                        drawCircle(color = crossColor, radius = r * 0.78f, center = Offset(cx, cy), style = Stroke(width = 1.6.dp.toPx()))
                        drawCircle(color = crossColor, radius = 2.dp.toPx(), center = Offset(cx, cy))
                    }
                    else -> {
                        drawLine(crossColor, Offset(0f, cy), Offset(size.width, cy), strokeWidth = 1.8.dp.toPx())
                        drawLine(crossColor, Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 1.8.dp.toPx())
                    }
                }
            }
        }

        // Floating HUD pill mock
        val fontSp = (hudCfg.textSizeSp * 0.85f).coerceIn(8.5f, 12.5f).sp
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF05080F).copy(alpha = hudCfg.bgAlpha.coerceIn(0.30f, 0.98f)))
                .border(0.8.dp, CyanAccent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val shown = if (metrics.isEmpty()) listOf("HUD" to CyanAccent) else metrics
                when (hudCfg.layoutMode) {
                    "horizontal" -> {
                        Text(
                            text = shown.joinToString(" • ") { it.first },
                            color = Color.White,
                            fontSize = fontSp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    "vertical" -> {
                        shown.take(4).forEach { (txt, clr) ->
                            Text(
                                text = txt,
                                color = clr,
                                fontSize = fontSp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                    else -> {
                        val half = ((shown.size + 1) / 2).coerceAtLeast(1)
                        val row1 = shown.take(half)
                        val row2 = shown.drop(half)
                        Text(
                            text = row1.joinToString(" • ") { it.first },
                            color = EmeraldAccent,
                            fontSize = fontSp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (row2.isNotEmpty()) {
                            Text(
                                text = row2.joinToString(" • ") { it.first },
                                color = Color.White.copy(alpha = 0.88f),
                                fontSize = fontSp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (hudCfg.showSparkline) {
                    Canvas(
                        modifier = Modifier
                            .width(92.dp)
                            .height(10.dp)
                    ) {
                        val pts = listOf(0.45f, 0.72f, 0.58f, 0.84f, 0.76f, 0.90f, 0.80f)
                        val p = Path()
                        pts.forEachIndexed { idx, v ->
                            val x = idx * (size.width / (pts.size - 1))
                            val y = size.height * (1f - v)
                            if (idx == 0) p.moveTo(x, y) else p.lineTo(x, y)
                        }
                        drawPath(p, color = EmeraldAccent, style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round))
                    }
                }
            }
        }
    }
}

@Composable
fun WidgetLivePreviewCard(
    appCfg: AppConfig,
    state: DeviceDashboardState,
    modifier: Modifier = Modifier
) {
    val accent = accentColorForPreset(appCfg.accentPreset)
    val bgBase = when {
        appCfg.themeMode == "light" -> Color(0xFFFFFFFF)
        appCfg.amoledPureBlack -> Color(0xFF000000)
        else -> Color(0xFF0F172A)
    }
    val textMain = if (appCfg.themeMode == "light") Color(0xFF0F172A) else Color(0xFFF1F5F9)
    val textSub = if (appCfg.themeMode == "light") Color(0xFF475569) else Color(0xFF94A3B8)
    val alpha = (appCfg.widgetBgAlpha / 100f).coerceIn(0.35f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(accent.copy(alpha = 0.35f), Color(0xFF1E293B), Color(0xFF0F172A))
                )
            )
            .padding(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(bgBase.copy(alpha = alpha))
                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = state.system.deviceDisplayName.ifBlank { "InfoDev Device" },
                    color = textMain,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                )
                Text(
                    text = "LIVE • ${appCfg.widgetBgAlpha}%",
                    color = accent,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    Triple("CPU", "${state.hardware.cpuLoadPercent}%", accent),
                    Triple("RAM", "${state.hardware.ramPercent}%", EmeraldAccent),
                    Triple("PIN", "${state.battery.percent}%", AmberAccent),
                    Triple("NHIỆT", "${String.format("%.1f°", state.battery.temperatureC)}", RoseAccent)
                ).forEach { (lbl, valTxt, clr) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(textMain.copy(alpha = 0.06f))
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(lbl, color = textSub, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(valTxt, color = clr, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}
