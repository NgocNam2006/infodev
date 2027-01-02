package com.infodev.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infodev.model.ThermalZoneInfo
import com.infodev.ui.theme.AmberAccent
import com.infodev.ui.theme.BentoBorder
import com.infodev.ui.theme.BentoCardAlt
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.RoseAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary

private val ThermalOrange = Color(0xFFFB923C)

private fun thermalColorFor(tempC: Double): Color = when {
    tempC >= 46.0 -> RoseAccent
    tempC >= 40.0 -> ThermalOrange
    tempC >= 34.0 -> AmberAccent
    else -> EmeraldAccent
}

@Composable
fun ThermalHeatmapCard(
    thermalZones: List<ThermalZoneInfo>,
    batteryTempC: Double,
    compact: Boolean = false
) {
    val socTemp = thermalZones.firstOrNull {
        it.type.contains("soc", true) || it.type.contains("cpu", true)
    }?.tempC ?: (batteryTempC + 2.5)
    val gpuTemp = thermalZones.firstOrNull {
        it.type.contains("gpu", true)
    }?.tempC ?: (socTemp - 1.0)
    val pmicTemp = thermalZones.firstOrNull {
        it.type.contains("pmic", true) || it.type.contains("chg", true) || it.type.contains("charger", true)
    }?.tempC ?: (batteryTempC + 0.8)
    val skinTemp = thermalZones.firstOrNull {
        it.type.contains("skin", true) || it.type.contains("quiet", true) || it.type.contains("xo", true)
    }?.tempC ?: batteryTempC

    val peak = listOf(socTemp, gpuTemp, pmicTemp, skinTemp, batteryTempC).maxOrNull() ?: batteryTempC
    val peakColor = thermalColorFor(peak)

    BentoCard(
        title = "Bản đồ Nhiệt độ",
        accent = peakColor,
        badge = "Đỉnh ${String.format("%.1f°C", peak)}",
        compact = compact
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Stylized phone chassis thermal silhouette
            Box(
                modifier = Modifier
                    .width(if (compact) 76.dp else 90.dp)
                    .height(if (compact) 130.dp else 156.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(BentoCardAlt)
                    .border(1.dp, BentoBorder, RoundedCornerShape(16.dp))
                    .padding(6.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val w = size.width
                    val h = size.height
                    // Soft chassis inner outline
                    drawRoundRect(
                        color = BentoBorder.copy(alpha = 0.7f),
                        topLeft = Offset(2f, 2f),
                        size = Size(w - 4f, h - 4f),
                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx())
                    )
                    // SoC / CPU upper-center spot
                    val cSoc = thermalColorFor(socTemp)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(cSoc.copy(alpha = 0.78f), Color.Transparent),
                            center = Offset(w * 0.50f, h * 0.25f),
                            radius = w * 0.52f
                        ),
                        center = Offset(w * 0.50f, h * 0.25f),
                        radius = w * 0.52f
                    )
                    // GPU upper-right spot
                    val cGpu = thermalColorFor(gpuTemp)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(cGpu.copy(alpha = 0.58f), Color.Transparent),
                            center = Offset(w * 0.68f, h * 0.36f),
                            radius = w * 0.42f
                        ),
                        center = Offset(w * 0.68f, h * 0.36f),
                        radius = w * 0.42f
                    )
                    // Battery center-lower spot
                    val cBat = thermalColorFor(batteryTempC)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(cBat.copy(alpha = 0.65f), Color.Transparent),
                            center = Offset(w * 0.48f, h * 0.66f),
                            radius = w * 0.58f
                        ),
                        center = Offset(w * 0.48f, h * 0.66f),
                        radius = w * 0.58f
                    )
                    // PMIC / Charger bottom spot
                    val cPmic = thermalColorFor(pmicTemp)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(cPmic.copy(alpha = 0.55f), Color.Transparent),
                            center = Offset(w * 0.50f, h * 0.88f),
                            radius = w * 0.36f
                        ),
                        center = Offset(w * 0.50f, h * 0.88f),
                        radius = w * 0.36f
                    )
                    // Camera island hint
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.28f),
                        topLeft = Offset(w * 0.14f, h * 0.08f),
                        size = Size(w * 0.32f, h * 0.18f),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }

            // Legend Grid
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                val items = listOf(
                    "SoC / CPU" to socTemp,
                    "GPU" to gpuTemp,
                    "Pin" to batteryTempC,
                    "Sạc / PMIC" to pmicTemp,
                    "Vỏ / Skin" to skinTemp
                )
                items.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pair.forEach { (label, temp) ->
                            val c = thermalColorFor(temp)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BentoCardAlt)
                                    .border(0.8.dp, c.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 9.dp, vertical = 6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = label,
                                        color = TextSecondary,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = String.format("%.1f°C", temp),
                                    color = c,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
                // Gradient scale bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Mát", color = EmeraldAccent, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(CyanAccent, EmeraldAccent, AmberAccent, ThermalOrange, RoseAccent)
                                )
                            )
                    )
                    Text("Nóng", color = RoseAccent, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
