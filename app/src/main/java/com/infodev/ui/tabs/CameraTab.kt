package com.infodev.ui.tabs

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infodev.model.CameraDetail
import com.infodev.ui.components.BentoCard
import com.infodev.ui.components.ChipTag
import com.infodev.ui.components.FeatureCheckRow
import com.infodev.ui.components.MonospaceBox
import com.infodev.ui.components.ShimmerPlaceholderCard
import com.infodev.ui.components.TelemetryRow
import com.infodev.ui.theme.AmberAccent
import com.infodev.ui.theme.BentoBorder
import com.infodev.ui.theme.BentoCardBg
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary

private fun inferLensChipLabel(cam: CameraDetail): String {
    if (cam.title.contains("trước", true) || cam.title.contains("front", true) || cam.title.contains("selfie", true)) {
        return "Selfie"
    }
    val mm = Regex("""(\d+(?:\.\d+)?)""").find(cam.focalLength35mm)?.groupValues?.getOrNull(1)?.toFloatOrNull()
        ?: return "#${cam.id}"
    return when {
        mm < 18f -> "0.6x"
        mm <= 34f -> "1x"
        mm <= 65f -> "2x"
        mm <= 110f -> "3x"
        else -> "5x"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CameraTab(cameras: List<CameraDetail>) {
    val haptics = LocalHapticFeedback.current
    var selectedIdx by remember { mutableIntStateOf(0) } // cameras.size means "Tất cả"

    val lensLabels = remember(cameras) {
        val raw = cameras.map { inferLensChipLabel(it) }
        val counts = mutableMapOf<String, Int>()
        raw.mapIndexed { idx, base ->
            val seen = (counts[base] ?: 0) + 1
            counts[base] = seen
            val total = raw.count { it == base }
            if (total > 1) "$base #${cameras[idx].id}" else base
        }
    }

    if (cameras.isEmpty()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { ShimmerPlaceholderCard(height = 180.dp) }
            item { ShimmerPlaceholderCard(height = 160.dp) }
        }
        return
    }

    val safeSelected = selectedIdx.coerceIn(0, cameras.size)

    Column(modifier = Modifier.fillMaxSize()) {
        // Camera Lens Selector Bar (0.6x • 1x • 2x • Selfie • Tất cả)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            cameras.forEachIndexed { idx, cam ->
                val active = safeSelected == idx
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (active) EmeraldAccent.copy(alpha = 0.22f) else BentoCardBg)
                        .border(1.dp, if (active) EmeraldAccent else BentoBorder, RoundedCornerShape(50))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedIdx = idx
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${lensLabels[idx]} • ${cam.megapixels}",
                        color = if (active) EmeraldAccent else TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            val allActive = safeSelected == cameras.size
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (allActive) CyanAccent.copy(alpha = 0.20f) else BentoCardBg)
                    .border(1.dp, if (allActive) CyanAccent else BentoBorder, RoundedCornerShape(50))
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedIdx = cameras.size
                    }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Tất cả (${cameras.size})",
                    color = if (allActive) CyanAccent else TextSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = if (allActive) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        AnimatedContent(
            targetState = safeSelected,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "cameraLens",
            modifier = Modifier.weight(1f)
        ) { target ->
            val listToShow = if (target < cameras.size) listOf(cameras[target]) else cameras
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(listToShow, key = { it.id }) { cam ->
                    BentoCard(title = "${cam.title} (#${cam.id})", accent = EmeraldAccent, badge = cam.megapixels) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.CameraAlt, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(38.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(cam.megapixels, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                Text("${cam.aperture} • ${cam.focalLength35mm}", color = TextSecondary, fontSize = 13.sp)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (cam.hasOis) ChipTag("OIS", EmeraldAccent)
                            if (cam.hasFlash) ChipTag("Đèn flash", AmberAccent)
                            ChipTag("Max ${cam.maxFps} fps", CyanAccent)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        TelemetryRow("Cảm biến gốc (Max Res)", "${cam.megapixels} (${cam.maxResolution})")
                        TelemetryRow("Megapixel hiệu dụng", "${cam.effectiveMegapixels} (${cam.resolution})")
                        TelemetryRow("Kích cỡ cảm biến", cam.sensorSize)
                        TelemetryRow("Kích cỡ pixel", cam.pixelSize)
                        TelemetryRow("Tốc độ màn trập", cam.shutterSpeedRange)
                        TelemetryRow("Dải ISO", cam.isoRange)
                        FeatureCheckRow("Chống rung quang học (OIS)", cam.hasOis)
                        FeatureCheckRow("Chống rung điện tử (EIS)", cam.eisSupported)
                        if (cam.videoProfiles.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            MonospaceBox("Hồ sơ video:\n${cam.videoProfiles.joinToString("\n")}")
                        }
                    }
                }
            }
        }
    }
}
