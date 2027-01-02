package com.infodev.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infodev.data.AppConfig
import com.infodev.data.FloatingHudConfig
import com.infodev.data.HudPillFormatter
import com.infodev.data.HudValueTone
import com.infodev.model.DeviceDashboardState
import com.infodev.ui.theme.AmberAccent
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.RoseAccent
import com.infodev.ui.theme.accentColorForPreset

@Composable
fun HudLivePreviewBox(
    hudCfg: FloatingHudConfig,
    state: DeviceDashboardState,
    modifier: Modifier = Modifier
) {
    val cpuTemp = state.thermalZones.firstOrNull { it.type.contains("cpu", true) }?.tempC ?: (state.battery.temperatureC + 10.0)
    val gpuTemp = state.thermalZones.firstOrNull { it.type.contains("gpu", true) }?.tempC ?: (cpuTemp - 4.0)
    val items = HudPillFormatter.buildSingleRowItems(
        cfg = hudCfg,
        cpuPct = state.hardware.cpuLoadPercent,
        cpuTempC = cpuTemp,
        gpuPct = 48,
        gpuTempC = gpuTemp,
        ramPct = state.hardware.ramPercent,
        batPct = state.battery.percent,
        batTempC = state.battery.temperatureC,
        isCharging = state.battery.isCharging,
        powerW = state.battery.powerW,
        currentMa = state.battery.currentMa,
        frameTimeMs = 16.6,
        netKbps = 420.0,
        matchElapsedSec = 272,
        throttling = false
    )

    val crossColor = runCatching { Color(android.graphics.Color.parseColor(hudCfg.crosshairColorHex)) }
        .getOrDefault(CyanAccent)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF0A101D), Color(0xFF162138), Color(0xFF0F172A))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
    ) {
        Text(
            text = "XEM TRƯỚC HUD (1 HÀNG)",
            color = Color.White.copy(alpha = 0.32f),
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(horizontal = 8.dp, vertical = 5.dp)
        )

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

        // Ultra-slim single-row capsule pill preview (scrollable horizontally inside preview box)
        val fontSp = (hudCfg.textSizeSp * 0.94f).coerceIn(7.5f, 12.0f).sp
        val labelSp = (fontSp.value * 0.80f).sp
        Row(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = 8.dp)
                .horizontalScroll(rememberScrollState())
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xFF141820).copy(alpha = hudCfg.bgAlpha.coerceIn(0.30f, 0.98f)))
                .border(0.9.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(999.dp))
                .padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Status glowing dot
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF22C55E).copy(alpha = 0.30f)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF22C55E))
                )
            }
            Spacer(modifier = Modifier.width(4.dp))

            if (hudCfg.showFps) {
                Text(
                    text = "${state.hardware.screenRefreshRateHz.coerceAtMost(60)}",
                    color = Color(0xFFF8FAFC),
                    fontSize = (fontSp.value * 1.14f).sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = "FPS",
                    color = Color(0xFF94A3B8),
                    fontSize = (fontSp.value * 0.74f).sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false
                )
            }

            if (hudCfg.showSparkline) {
                Spacer(modifier = Modifier.width(4.dp))
                Canvas(modifier = Modifier.width(34.dp).height(12.dp)) {
                    val baseY = size.height - 1f
                    drawLine(
                        color = Color.White.copy(alpha = 0.22f),
                        start = Offset(0f, baseY),
                        end = Offset(size.width, baseY),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f), 0f)
                    )
                    val pts = listOf(0.55f, 0.58f, 0.85f, 0.58f, 0.55f, 0.56f, 0.55f)
                    val p = Path()
                    pts.forEachIndexed { idx, v ->
                        val x = idx * (size.width / (pts.size - 1))
                        val y = (baseY - v * (size.height - 2.dp.toPx())).coerceIn(1f, baseY)
                        if (idx == 0) p.moveTo(x, y) else p.lineTo(x, y)
                    }
                    drawPath(p, color = Color(0xFF22C55E), style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round))
                }
            }

            if ((hudCfg.showFps || hudCfg.showSparkline) && items.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 5.dp)
                        .width(1.dp)
                        .height(10.dp)
                        .background(Color.White.copy(alpha = 0.20f))
                )
            }

            var prevGroup = -1
            items.forEachIndexed { idx, item ->
                if (idx > 0) {
                    if (item.group != prevGroup) {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 5.dp)
                                .width(1.dp)
                                .height(10.dp)
                                .background(Color.White.copy(alpha = 0.20f))
                        )
                    } else {
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                }
                if (item.label.isNotEmpty()) {
                    Text(
                        text = item.label,
                        color = Color(0xFF94A3B8),
                        fontSize = labelSp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(modifier = Modifier.width(2.5.dp))
                }
                val vColor = when (item.tone) {
                    HudValueTone.EMERALD -> Color(0xFF34D399)
                    HudValueTone.CYAN -> Color(0xFF22D3EE)
                    HudValueTone.AMBER -> Color(0xFFFBBF24)
                    HudValueTone.ROSE -> Color(0xFFFB7185)
                    HudValueTone.NORMAL -> Color(0xFFF8FAFC)
                }
                Text(
                    text = item.value,
                    color = vColor,
                    fontSize = fontSp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false
                )
                prevGroup = item.group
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
                    maxLines = 2,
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
