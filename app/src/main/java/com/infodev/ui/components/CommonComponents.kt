package com.infodev.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infodev.data.AppPrefs
import com.infodev.ui.theme.BentoBorder
import com.infodev.ui.theme.BentoCardAlt
import com.infodev.ui.theme.BentoCardBg
import com.infodev.ui.theme.CurrentUiStyle
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.IsLightTheme
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun BentoCard(
    title: String? = null,
    accent: Color = CyanAccent,
    badge: String? = null,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val style = CurrentUiStyle
    val shape = when (style) {
        "glass" -> RoundedCornerShape(22.dp)
        "cyber" -> RoundedCornerShape(10.dp)
        else -> RoundedCornerShape(20.dp)
    }
    val containerColor = when (style) {
        "glass" -> BentoCardBg.copy(alpha = if (IsLightTheme) 0.80f else 0.72f)
        else -> BentoCardBg
    }
    val borderStroke = when (style) {
        "glass" -> BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    accent.copy(alpha = 0.45f),
                    BentoBorder.copy(alpha = 0.25f),
                    accent.copy(alpha = 0.16f)
                )
            )
        )
        "cyber" -> BorderStroke(1.dp, accent.copy(alpha = 0.40f))
        else -> BorderStroke(1.dp, BentoBorder)
    }
    val shadow = if (style == "bento" && IsLightTheme) 3.dp else 0.dp
    val pad = if (compact) 12.dp else 16.dp

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = containerColor,
        border = borderStroke,
        shadowElevation = shadow
    ) {
        Box {
            if (style == "cyber") {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val step = 14.dp.toPx()
                    val dotColor = if (IsLightTheme) Color.Black.copy(alpha = 0.045f) else Color.White.copy(alpha = 0.04f)
                    var x = step / 2f
                    while (x < size.width) {
                        var y = step / 2f
                        while (y < size.height) {
                            drawCircle(color = dotColor, radius = 1.dp.toPx(), center = Offset(x, y))
                            y += step
                        }
                        x += step
                    }
                }
            }
            Column {
                if (title != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (style == "cyber") 1.5.dp else 2.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(accent.copy(alpha = 0.75f), Color.Transparent)
                                )
                            )
                    )
                }
                Column(modifier = Modifier.padding(pad)) {
                    if (title != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = if (badge != null) 8.dp else 0.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(if (style == "cyber") 6.dp else 8.dp)
                                        .clip(if (style == "cyber") RoundedCornerShape(2.dp) else CircleShape)
                                        .background(accent)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = title.uppercase(),
                                    color = accent,
                                    fontSize = if (compact) 11.sp else 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = if (style == "cyber") FontFamily.Monospace else null,
                                    letterSpacing = 0.8.sp,
                                    maxLines = 2
                                )
                            }
                            if (badge != null) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = accent.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = badge,
                                        color = accent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = if (style == "cyber") FontFamily.Monospace else null,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(if (compact) 8.dp else 12.dp))
                    }
                    content()
                }
            }
        }
    }
}

@Composable
fun AnimatedIntText(
    value: Int,
    suffix: String = "",
    color: Color = TextPrimary,
    fontSize: TextUnit = 14.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    fontFamily: FontFamily? = FontFamily.Monospace,
    modifier: Modifier = Modifier
) {
    val cfg by AppPrefs.state.collectAsState()
    val shown = if (cfg.reduceMotion) {
        value
    } else {
        val anim by animateIntAsState(
            targetValue = value,
            animationSpec = tween(durationMillis = 360),
            label = "animInt"
        )
        anim
    }
    Text(
        text = "$shown$suffix",
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
    )
}

@Composable
fun AnimatedFloatText(
    value: Float,
    formatter: (Float) -> String,
    color: Color = TextPrimary,
    fontSize: TextUnit = 14.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    fontFamily: FontFamily? = FontFamily.Monospace,
    modifier: Modifier = Modifier
) {
    val cfg by AppPrefs.state.collectAsState()
    val shown = if (cfg.reduceMotion) {
        value
    } else {
        val anim by animateFloatAsState(
            targetValue = value,
            animationSpec = tween(durationMillis = 360),
            label = "animFloat"
        )
        anim
    }
    Text(
        text = formatter(shown),
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
    )
}

@Composable
fun ShimmerPlaceholderCard(
    height: Dp = 96.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerShift"
    )
    val base = BentoCardBg
    val highlight = BentoCardAlt
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(18.dp))
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(base, highlight, base),
                    start = Offset(shift, 0f),
                    end = Offset(shift + 320f, 160f)
                )
            )
            .border(1.dp, BentoBorder, RoundedCornerShape(18.dp))
    )
}

@Composable
fun SegmentedPillBar(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = BentoCardBg,
        border = BorderStroke(1.dp, BentoBorder)
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEachIndexed { idx, label ->
                val selected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) CyanAccent.copy(alpha = 0.18f) else Color.Transparent)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(idx)
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (selected) CyanAccent else TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
fun TelemetryRow(label: String, value: String, valueColor: Color = TextPrimary) {
    Layout(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.5.dp),
        content = {
            Text(
                text = label,
                color = TextSecondary,
                fontSize = 12.5.sp,
                lineHeight = 16.sp
            )
            Text(
                text = value,
                color = valueColor,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.End
            )
        }
    ) { measurables, constraints ->
        val maxW = constraints.maxWidth.coerceAtLeast(1)
        val gapPx = 10.dp.roundToPx()
        val labelCapPx = (maxW * 0.58f).toInt().coerceAtLeast(1)
        val minValRoomPx = (maxW * 0.36f).toInt()

        var labelPlaceable = measurables[0].measure(Constraints(minWidth = 0, maxWidth = labelCapPx))
        var remW = maxW - labelPlaceable.width - gapPx
        if (remW < minValRoomPx) {
            val balancedLabelMax = (maxW * 0.46f).toInt().coerceAtLeast(1)
            labelPlaceable = measurables[0].measure(Constraints(minWidth = 0, maxWidth = balancedLabelMax))
            remW = (maxW - labelPlaceable.width - gapPx).coerceAtLeast(1)
        }
        val valuePlaceable = measurables[1].measure(Constraints(minWidth = 0, maxWidth = remW))
        val height = maxOf(labelPlaceable.height, valuePlaceable.height)
        layout(maxW, height) {
            labelPlaceable.placeRelative(0, (height - labelPlaceable.height) / 2)
            valuePlaceable.placeRelative(maxW - valuePlaceable.width, (height - valuePlaceable.height) / 2)
        }
    }
}

@Composable
fun InfoPairRow(
    leftLabel: String,
    leftValue: String,
    rightLabel: String? = null,
    rightValue: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = leftLabel, color = TextSecondary, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = leftValue, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        if (rightLabel != null && rightValue != null) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = rightLabel, color = TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = rightValue, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun FeatureCheckRow(label: String, supported: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (supported) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
            contentDescription = null,
            tint = if (supported) EmeraldAccent else Color(0xFF64748B),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            color = if (supported) TextPrimary else TextSecondary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun ChipTag(text: String, color: Color = CyanAccent) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun MonospaceBox(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(BentoCardAlt)
            .padding(12.dp)
    ) {
        Text(
            text = text,
            color = CyanAccent.copy(alpha = 0.92f),
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            lineHeight = 18.sp
        )
    }
}

@Composable
fun TelemetryGauge(
    percent: Int,
    color: Color = CyanAccent,
    size: Dp = 68.dp,
    strokeWidth: Dp = 7.dp,
    centerText: String? = null
) {
    val cfg by AppPrefs.state.collectAsState()
    val animatedPercent = if (cfg.reduceMotion) {
        percent.coerceIn(0, 100).toFloat()
    } else {
        val anim by animateFloatAsState(
            targetValue = percent.coerceIn(0, 100).toFloat(),
            animationSpec = tween(durationMillis = 480),
            label = "gauge"
        )
        anim
    }
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sweep = (animatedPercent / 100f) * 270f
            val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = BentoBorder,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                style = stroke
            )
            drawArc(
                color = color,
                startAngle = 135f,
                sweepAngle = sweep,
                useCenter = false,
                style = stroke
            )
        }
        if (centerText != null) {
            Text(
                text = centerText,
                fontSize = if (size < 58.dp) 11.sp else 14.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                softWrap = false
            )
        } else {
            AnimatedIntText(
                value = percent,
                suffix = "%",
                fontSize = if (size < 58.dp) 11.sp else 14.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        }
    }
}

@Composable
fun NeonWaveformChart(
    values: List<Int>,
    maxValue: Float = 100f,
    lineColor: Color = CyanAccent,
    modifier: Modifier = Modifier,
    interactive: Boolean = false,
    unit: String = "",
    valueFormatter: ((Int) -> String)? = null
) {
    val haptics = LocalHapticFeedback.current
    var scrubbedIndex by remember { mutableStateOf<Int?>(null) }

    val gestureMod = if (interactive && values.size >= 2) {
        modifier
            .pointerInput(values) {
                detectTapGestures { offset ->
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val idx = ((offset.x / w) * (values.size - 1)).roundToInt().coerceIn(0, values.lastIndex)
                    scrubbedIndex = if (scrubbedIndex == idx) null else idx
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
            .pointerInput(values) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        scrubbedIndex = ((offset.x / w) * (values.size - 1)).roundToInt().coerceIn(0, values.lastIndex)
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    onHorizontalDrag = { change, _ ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val idx = ((change.position.x / w) * (values.size - 1)).roundToInt().coerceIn(0, values.lastIndex)
                        if (idx != scrubbedIndex) {
                            scrubbedIndex = idx
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onDragEnd = { scrubbedIndex = null },
                    onDragCancel = { scrubbedIndex = null }
                )
            }
    } else modifier

    Box(modifier = gestureMod) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (values.size < 2) return@Canvas
            val w = size.width
            val h = size.height
            val stepX = w / (values.size - 1).coerceAtLeast(1)

            val linePath = Path()
            val fillPath = Path()

            values.forEachIndexed { idx, v ->
                val x = idx * stepX
                val normalized = (v.toFloat() / maxValue).coerceIn(0f, 1f)
                val y = h - (normalized * h)
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
                if (idx == values.lastIndex) {
                    fillPath.lineTo(x, h)
                    fillPath.close()
                }
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.30f), Color.Transparent)
                )
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )

            val sIdx = scrubbedIndex?.takeIf { it in values.indices }
            if (sIdx != null) {
                val sx = sIdx * stepX
                val norm = (values[sIdx].toFloat() / maxValue).coerceIn(0f, 1f)
                val sy = h - (norm * h)
                drawLine(
                    color = lineColor.copy(alpha = 0.7f),
                    start = Offset(sx, 0f),
                    end = Offset(sx, h),
                    strokeWidth = 1.2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                )
                drawCircle(color = lineColor.copy(alpha = 0.35f), radius = 8.dp.toPx(), center = Offset(sx, sy))
                drawCircle(color = lineColor, radius = 4.dp.toPx(), center = Offset(sx, sy))
            }
        }

        val sIdx = scrubbedIndex?.takeIf { it in values.indices }
        if (interactive && sIdx != null) {
            val label = valueFormatter?.invoke(values[sIdx]) ?: "${values[sIdx]}$unit"
            Surface(
                shape = RoundedCornerShape(50),
                color = BentoCardBg.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, lineColor.copy(alpha = 0.65f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
            ) {
                Text(
                    text = "#${sIdx + 1} • $label",
                    color = lineColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
fun UsageBar(usedFraction: Float, barColor: Color = CyanAccent, height: Dp = 8.dp) {
    val cfg by AppPrefs.state.collectAsState()
    val animatedFraction = if (cfg.reduceMotion) {
        usedFraction.coerceIn(0f, 1f)
    } else {
        val anim by animateFloatAsState(
            targetValue = usedFraction.coerceIn(0f, 1f),
            animationSpec = tween(durationMillis = 480),
            label = "usageBar"
        )
        anim
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(BentoCardAlt)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animatedFraction)
                .height(height)
                .clip(CircleShape)
                .background(barColor)
        )
    }
}
