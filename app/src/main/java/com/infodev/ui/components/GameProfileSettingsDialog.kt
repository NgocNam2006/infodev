package com.infodev.ui.components

import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.infodev.data.AppStorageBreakdown
import com.infodev.data.ArtCompileInfo
import com.infodev.data.GameProfileManager
import com.infodev.data.PerGameProfile
import com.infodev.data.ShizukuHelper
import com.infodev.data.SystemProManager
import com.infodev.service.EdgeTouchGuardHelper
import com.infodev.service.VisualStyleOverlayHelper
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GameProfileSettingsDialog(
    packageName: String,
    gameName: String,
    initialProfile: PerGameProfile,
    storage: AppStorageBreakdown?,
    hasRoot: Boolean,
    onOpenBgPicker: (() -> Unit)?,
    onStorageUpdated: (AppStorageBreakdown) -> Unit,
    onSave: (PerGameProfile) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var prof by remember(packageName) { mutableStateOf(initialProfile) }
    var activeSection by remember { mutableIntStateOf(0) } // 0: Hiệu năng, 1: Màn hình, 2: Cảm ứng, 3: Tăng cường, 4: DND, 5: Khởi chạy
    var artInfo by remember(packageName) { mutableStateOf<ArtCompileInfo?>(null) }

    LaunchedEffect(packageName) {
        Thread {
            val info = SystemProManager.queryArtCompileStatus(packageName)
            Handler(Looper.getMainLooper()).post { artInfo = info }
        }.start()
    }

    // Dynamic accent color matching the selected performance mode (Balanced = Cyan, Boost = Red, Ultra = Purple)
    val targetModeAccent = when (prof.defaultOverlayMode) {
        1 -> RoseAccent
        2 -> VioletAccent
        else -> CyanAccent
    }
    val modeAccent by animateColorAsState(
        targetValue = targetModeAccent,
        animationSpec = tween(260),
        label = "modeAccent"
    )

    val sections = listOf(
        "Hiệu năng",
        "Màn hình",
        "Cảm ứng",
        "Tăng cường",
        "DND",
        "Khởi chạy"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        ConfigureFullscreenDialogWindow()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Quay lại",
                        tint = TextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(
                        text = "Cài đặt hiệu năng",
                        color = TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = gameName.ifBlank { packageName },
                        color = modeAccent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(modeAccent.copy(alpha = 0.22f))
                        .border(1.dp, modeAccent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .clickable {
                            GameProfileManager.saveProfile(context, prof)
                            onSave(prof)
                            Toast.makeText(context, "Đã lưu hồ sơ $gameName", Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Lưu",
                        color = modeAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
            }

            // 2-Pane Split Layout (Left Sidebar + Right Animated Content)
            Row(modifier = Modifier.fillMaxSize()) {
                // Left Sidebar Rail (concise labels, ZERO truncation)
                Column(
                    modifier = Modifier
                        .width(90.dp)
                        .fillMaxHeight()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    sections.forEachIndexed { idx, label ->
                        val selected = activeSection == idx
                        val tabAccent = if (idx == 0) modeAccent else CyanAccent
                        val bgColor by animateColorAsState(
                            targetValue = if (selected) tabAccent.copy(alpha = 0.20f) else Color.Transparent,
                            animationSpec = tween(220),
                            label = "railBg_$idx"
                        )
                        val txtColor by animateColorAsState(
                            targetValue = if (selected) tabAccent else TextSecondary,
                            animationSpec = tween(220),
                            label = "railTxt_$idx"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(bgColor, bgColor.copy(alpha = if (selected) 0.04f else 0f))
                                    )
                                )
                                .clickable { activeSection = idx }
                                .padding(vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(if (selected) 20.dp else 0.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(tabAccent)
                            )
                            Text(
                                text = label,
                                color = txtColor,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                lineHeight = 15.sp,
                                modifier = Modifier.padding(start = 10.dp, end = 6.dp)
                            )
                        }
                    }
                }

                // Right Content Pane with smooth transition
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(end = 12.dp, bottom = 12.dp)
                ) {
                    AnimatedContent(
                        targetState = activeSection,
                        transitionSpec = {
                            (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 18 }) togetherWith fadeOut(tween(150))
                        },
                        label = "profileSectionAnim"
                    ) { section ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(top = 4.dp, bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            when (section) {
                                // =========================================
                                // TAB 0: HIỆU NĂNG (Pentagon Radar + 3 Modes)
                                // =========================================
                                0 -> {
                                    PerformancePentagonRadar(
                                        mode = prof.defaultOverlayMode,
                                        accent = modeAccent
                                    )

                                    ModeOptionCard(
                                        title = "Chế độ Cân bằng",
                                        subtitle = "Cân bằng hiệu năng và điện năng, cho cả độ mượt và thời lượng pin.",
                                        badge = "Chuẩn",
                                        selected = prof.defaultOverlayMode == 0,
                                        accent = CyanAccent,
                                        locked = false,
                                        onClick = { prof = prof.copy(defaultOverlayMode = 0, gameMode = "standard") }
                                    )

                                    ModeOptionCard(
                                        title = "Chế độ Boost ⚡",
                                        subtitle = "Tăng tốc CPU/GPU, giảm độ trễ mạng & khóa hiệu năng cao khi vào game.",
                                        badge = "Shizuku",
                                        selected = prof.defaultOverlayMode == 1,
                                        accent = RoseAccent,
                                        locked = false,
                                        onClick = { prof = prof.copy(defaultOverlayMode = 1, gameMode = "performance") }
                                    )

                                    ModeOptionCard(
                                        title = if (hasRoot) "Chế độ Ultra 🔥" else "Chế độ Ultra 🔒",
                                        subtitle = "Ép xung tối đa (Governor performance, GPU Boost, I/O none, TCP BBR) — tăng nhiệt & tiêu thụ pin.",
                                        badge = if (hasRoot) "Root" else "Khóa Root",
                                        selected = prof.defaultOverlayMode == 2,
                                        accent = VioletAccent,
                                        locked = !hasRoot,
                                        onClick = {
                                            if (!hasRoot) {
                                                Toast.makeText(context, "Chế độ Ultra yêu cầu quyền Root (su uid=0)", Toast.LENGTH_SHORT).show()
                                            } else {
                                                prof = prof.copy(defaultOverlayMode = 2, gameMode = "performance")
                                            }
                                        }
                                    )

                                    Text(
                                        text = "Chế độ đã chọn sẽ tự động áp dụng ngay khi mở game và khôi phục về mặc định khi thoát.",
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                }

                                // =========================================
                                // TAB 1: MÀN HÌNH (Visual Styles + GPU Radar)
                                // =========================================
                                1 -> {
                                    Text("Màn hình", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(BentoCardBg)
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "Phong cách hình ảnh",
                                            color = TextPrimary,
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Điều chỉnh màu sắc, độ rực và độ sáng game trực tiếp (áp dụng thật qua lớp lọc màn hình & Display HAL khi vào game).",
                                            color = TextSecondary,
                                            fontSize = 11.5.sp,
                                            lineHeight = 16.sp
                                        )

                                        val styles = listOf(
                                            "none" to "Không",
                                            "saturated" to "Bão hòa",
                                            "bright" to "Sáng",
                                            "bright_saturated" to "Độ sáng & bão hòa"
                                        )
                                        styles.chunked(2).forEach { rowPair ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                rowPair.forEach { (key, label) ->
                                                    val active = prof.visualStyle == key
                                                    Column(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clickable {
                                                                prof = prof.copy(visualStyle = key)
                                                                // Live instant preview feedback for 1.6s when tapped
                                                                VisualStyleOverlayHelper.applyStyle(context, key)
                                                                if (key != "none") {
                                                                    Handler(Looper.getMainLooper()).postDelayed({
                                                                        if (VisualStyleOverlayHelper.currentStyle() == key) {
                                                                            VisualStyleOverlayHelper.clear(context)
                                                                        }
                                                                    }, 1500L)
                                                                }
                                                            },
                                                        horizontalAlignment = Alignment.CenterHorizontally
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .aspectRatio(1.62f)
                                                                .clip(RoundedCornerShape(12.dp))
                                                                .border(
                                                                    width = if (active) 2.2.dp else 1.dp,
                                                                    color = if (active) Color(0xFF3B82F6) else Color.White.copy(alpha = 0.12f),
                                                                    shape = RoundedCornerShape(12.dp)
                                                                )
                                                        ) {
                                                            VisualStylePreviewThumb(style = key, modifier = Modifier.fillMaxSize())
                                                        }
                                                        Spacer(modifier = Modifier.height(6.dp))
                                                        Text(
                                                            text = label,
                                                            color = if (active) Color(0xFF60A5FA) else TextSecondary,
                                                            fontSize = 11.5.sp,
                                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                            textAlign = TextAlign.Center,
                                                            lineHeight = 14.sp
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Text("Cài đặt GPU", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(BentoCardBg)
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            listOf(
                                                "default" to "Mặc định",
                                                "battery" to "Tiết kiệm pin",
                                                "balanced" to "Cân bằng",
                                                "high_quality" to "Chất lượng cao",
                                                "custom" to "Tùy chỉnh"
                                            ).forEach { (preset, lbl) ->
                                                val active = prof.gpuPreset == preset
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(9.dp))
                                                        .background(if (active) Color.White.copy(alpha = 0.18f) else BentoCardAlt)
                                                        .clickable {
                                                            val resolved = GameProfileManager.resolveGpuPreset(
                                                                preset, prof.downscaleRatio, prof.refreshRateHz, prof.driverMode
                                                            )
                                                            prof = prof.copy(
                                                                gpuPreset = preset,
                                                                downscaleRatio = if (preset == "custom") prof.downscaleRatio else resolved.downscaleRatio,
                                                                refreshRateHz = if (preset == "custom") prof.refreshRateHz else resolved.refreshRateHz
                                                            )
                                                        }
                                                        .padding(horizontal = 11.dp, vertical = 7.dp)
                                                ) {
                                                    Text(
                                                        text = lbl,
                                                        color = if (active) TextPrimary else TextSecondary,
                                                        fontSize = 11.5.sp,
                                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }

                                        GpuTriangleRadar(preset = prof.gpuPreset, downscale = prof.downscaleRatio)

                                        if (prof.gpuPreset == "custom") {
                                            Text("Độ phân giải Render", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                listOf(1.0f to "100%", 0.85f to "85%", 0.70f to "70%", 0.60f to "60%").forEach { (r, l) ->
                                                    val active = kotlin.math.abs(prof.downscaleRatio - r) < 0.02f
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(if (active) VioletAccent.copy(alpha = 0.25f) else BentoCardAlt)
                                                            .clickable { prof = prof.copy(downscaleRatio = r) }
                                                            .padding(vertical = 7.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(l, color = if (active) VioletAccent else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                                    }
                                                }
                                            }
                                            Text("Tần số quét màn hình", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                listOf(0 to "Auto", 60 to "60Hz", 90 to "90Hz", 120 to "120Hz").forEach { (hz, l) ->
                                                    val active = prof.refreshRateHz == hz
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(if (active) CyanAccent.copy(alpha = 0.25f) else BentoCardAlt)
                                                            .clickable { prof = prof.copy(refreshRateHz = hz) }
                                                            .padding(vertical = 7.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(l, color = if (active) CyanAccent else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                                    }
                                                }
                                            }
                                            Text("Driver đồ họa [Shizuku]", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                listOf("default" to "Mặc định", "prerelease" to "Prerelease", "angle" to "ANGLE").forEach { (d, l) ->
                                                    val active = prof.driverMode == d
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(if (active) EmeraldAccent.copy(alpha = 0.24f) else BentoCardAlt)
                                                            .clickable { prof = prof.copy(driverMode = d) }
                                                            .padding(vertical = 7.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(l, color = if (active) EmeraldAccent else TextSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                                    }
                                                }
                                            }
                                        }

                                        Text(
                                            text = "Mẹo:\n1. Cài đặt chỉ áp dụng cho game này khi mở qua Game Hub / Tự nhận diện.\n2. Mức Render thấp hơn giúp tăng FPS & giảm nhiệt nhưng giảm độ sắc nét.",
                                            color = TextSecondary,
                                            fontSize = 10.5.sp,
                                            lineHeight = 15.sp
                                        )
                                    }
                                }

                                // =========================================
                                // TAB 2: CẢM ỨNG (100% Real-Effect Controls)
                                // =========================================
                                2 -> {
                                    TouchStepperCard(
                                        title = "Chặn chạm vô tình 2 cạnh [Chuẩn + Shizuku]",
                                        subtitle = "Dựng dải chắn chạm vật lý vô hình ở 2 mép màn hình (12 / 22 / 34 dp) + thu hẹp vuốt Back. Chạm mức để xem trước vùng chặn.",
                                        checked = prof.edgeRejectEnabled,
                                        level = prof.edgeRejectLevel,
                                        labels = listOf("Nhỏ (12dp)", "Vừa (22dp)", "Lớn (34dp)"),
                                        onCheckedChange = { enabled ->
                                            prof = prof.copy(edgeRejectEnabled = enabled)
                                            if (enabled) {
                                                EdgeTouchGuardHelper.applyGuard(context, prof.edgeRejectLevel, previewVisible = true)
                                                Handler(Looper.getMainLooper()).postDelayed({
                                                    EdgeTouchGuardHelper.clear(context)
                                                }, 1300L)
                                            } else {
                                                EdgeTouchGuardHelper.clear(context)
                                            }
                                        },
                                        onLevelChange = { lvl ->
                                            prof = prof.copy(edgeRejectLevel = lvl)
                                            EdgeTouchGuardHelper.applyGuard(context, lvl, previewVisible = true)
                                            Handler(Looper.getMainLooper()).postDelayed({
                                                EdgeTouchGuardHelper.clear(context)
                                            }, 1300L)
                                        }
                                    )
                                    TouchStepperCard(
                                        title = "Phản hồi chạm & Thời gian nhấn [Shizuku]",
                                        subtitle = "Chỉnh ngưỡng nhấn giữ / đa chạm (200 / 300 / 450 ms) và tắt rung/âm thanh chạm khi chơi để giảm độ trễ thao tác.",
                                        checked = prof.touchAntiJitterEnabled,
                                        level = prof.touchAntiJitterLevel,
                                        labels = listOf("200ms", "300ms", "450ms"),
                                        onCheckedChange = { prof = prof.copy(touchAntiJitterEnabled = it) },
                                        onLevelChange = { prof = prof.copy(touchAntiJitterLevel = it) }
                                    )
                                    StudioSwitchCard(
                                        title = if (hasRoot) "Tăng quét cảm ứng Kernel [Root]" else "Tăng quét cảm ứng Kernel [Root 🔒]",
                                        subtitle = "Ghi trực tiếp node driver cảm ứng (bump_sample_rate / game_switch_enable). Chỉ hoạt động trên máy đã Root (su uid=0).",
                                        checked = hasRoot && prof.rootTouchBoostEnabled,
                                        onCheckedChange = { next ->
                                            if (!hasRoot) {
                                                Toast.makeText(context, "Tính năng ghi node Kernel Touch yêu cầu quyền Root (su uid=0)", Toast.LENGTH_SHORT).show()
                                            } else {
                                                prof = prof.copy(rootTouchBoostEnabled = next)
                                            }
                                        }
                                    )
                                    TouchStepperCard(
                                        title = "Tốc độ con trỏ (Chuột / Touchpad) [Shizuku]",
                                        subtitle = "Chỉ tác động đến chuột Bluetooth/OTG hoặc bàn di chuột — không đổi độ nhạy cảm ứng ngón tay.",
                                        checked = prof.touchTrackingEnabled,
                                        level = prof.touchTrackingLevel,
                                        labels = listOf("Thấp", "Trung bình", "Cao"),
                                        onCheckedChange = { prof = prof.copy(touchTrackingEnabled = it) },
                                        onLevelChange = { prof = prof.copy(touchTrackingLevel = it) }
                                    )
                                }

                                // =========================================
                                // TAB 3: TĂNG CƯỜNG
                                // =========================================
                                3 -> {
                                    StudioSwitchCard("Tắt hiệu ứng 0x [Shizuku]", "Loại bỏ animation chuyển cảnh giúp phản hồi tức thì.", prof.disableAnimations) {
                                        prof = prof.copy(disableAnimations = it)
                                    }
                                    StudioSwitchCard("Tắt Window Blur [Shizuku]", "Giảm tải GPU nền cho các lớp kính mờ hệ thống.", prof.disableWindowBlurs) {
                                        prof = prof.copy(disableWindowBlurs = it)
                                    }
                                    StudioSwitchCard("Fixed Performance [Shizuku]", "Khóa xung ổn định khi chơi game nặng.", prof.fixedPerformanceMode) {
                                        prof = prof.copy(fixedPerformanceMode = it)
                                    }
                                    StudioSwitchCard("Wi-Fi Low-Latency", "Khóa chế độ Wi-Fi độ trễ thấp khi vào trận.", prof.wifiLowLatency) {
                                        prof = prof.copy(wifiLowLatency = it)
                                    }
                                    StudioSwitchCard("Tạm dừng Auto-Sync", "Ngăn đồng bộ tài khoản ngầm gây giật FPS.", prof.pauseAutoSync) {
                                        prof = prof.copy(pauseAutoSync = it)
                                    }
                                    StudioSwitchCard("Giữ sáng màn hình", "Không tự tắt màn hình trong lúc chơi.", prof.keepScreenOn) {
                                        prof = prof.copy(keepScreenOn = it)
                                    }

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(BentoCardBg)
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("Biên dịch ART & Cache", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                        artInfo?.let { art ->
                                            Text(
                                                text = "ART (${art.abi}): ${art.status} • ${art.reason}",
                                                color = if (art.status.contains("speed") || art.status.contains("everything")) EmeraldAccent else AmberAccent,
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = {
                                                    Toast.makeText(context, "Đang compile speed-profile...", Toast.LENGTH_SHORT).show()
                                                    Thread {
                                                        val ok = ShizukuHelper.compileGameProfile(packageName, "speed-profile")
                                                        Handler(Looper.getMainLooper()).post {
                                                            Toast.makeText(context, if (ok) "Compile speed-profile OK!" else "Cần Shizuku/Root", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }.start()
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = AmberAccent),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Profile", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                            }
                                            Button(
                                                onClick = {
                                                    Toast.makeText(context, "Đang compile Full AOT...", Toast.LENGTH_SHORT).show()
                                                    Thread {
                                                        val ok = ShizukuHelper.compileGameProfile(packageName, "everything")
                                                        Handler(Looper.getMainLooper()).post {
                                                            Toast.makeText(context, if (ok) "Compile Full AOT OK!" else "Cần Shizuku/Root", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }.start()
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = EmeraldAccent),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Full AOT", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                            }
                                        }
                                        Button(
                                            onClick = {
                                                Thread {
                                                    val (_, msg) = SystemProManager.clearSingleGameCache(packageName)
                                                    val upd = GameProfileManager.queryAppStorage(context, packageName)
                                                    Handler(Looper.getMainLooper()).post {
                                                        onStorageUpdated(upd)
                                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                    }
                                                }.start()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = CyanAccent),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Dọn Cache / Shader Game", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                        }
                                    }
                                }

                                // =========================================
                                // TAB 4: DND
                                // =========================================
                                4 -> {
                                    StudioSwitchCard("Chống làm phiền (DND)", "Tắt tiếng thông báo khi đang trong trận.", prof.enableDnd) {
                                        prof = prof.copy(enableDnd = it)
                                    }
                                    StudioSwitchCard("Hạn chế ứng dụng MXH", "Chặn Facebook, TikTok, Shopee, Instagram chạy nền.", prof.restrictSocialApps) {
                                        prof = prof.copy(restrictSocialApps = it)
                                    }
                                    StudioSwitchCard("Khóa độ sáng tự động", "Chặn cảm biến ánh sáng làm tối màn hình đột ngột.", prof.lockBrightness) {
                                        prof = prof.copy(lockBrightness = it)
                                    }
                                    StudioSwitchCard("Khóa xoay màn hình", "Giữ cố định hướng màn hình khi đang chơi.", prof.lockRotation) {
                                        prof = prof.copy(lockRotation = it)
                                    }
                                    StudioSwitchCard("Tâm ngắm ảo (Crosshair)", "Tự động bật tâm ngắm giữa màn hình khi mở game.", prof.enableCrosshair) {
                                        prof = prof.copy(enableCrosshair = it)
                                    }
                                }

                                // =========================================
                                // TAB 5: KHỞI CHẠY
                                // =========================================
                                else -> {
                                    StudioSwitchCard("Tự bật HUD 1 hàng", "Tự hiển thị thanh chỉ số siêu gọn khi vào game.", prof.autoHud) {
                                        prof = prof.copy(autoHud = it)
                                    }
                                    StudioSwitchCard("Tự ghi log FPS", "Tự lưu phiên chơi để phân tích 0.1% Low & CSV.", prof.autoRecord) {
                                        prof = prof.copy(autoRecord = it)
                                    }
                                    if (onOpenBgPicker != null) {
                                        Button(
                                            onClick = onOpenBgPicker,
                                            colors = ButtonDefaults.buttonColors(containerColor = BentoCardBg, contentColor = CyanAccent),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Đổi nền thẻ Game", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                        }
                                    }
                                    if (storage != null && storage.totalMb > 0.0) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(BentoCardBg)
                                                .padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text("DUNG LƯỢNG GAME", color = TextSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                            TelemetryRow("APK", String.format("%.1f MB", storage.apkMb))
                                            TelemetryRow("Dữ liệu", String.format("%.1f MB", storage.dataMb))
                                            TelemetryRow("Cache", String.format("%.1f MB", storage.cacheMb))
                                            TelemetryRow("Tổng cộng", String.format("%.2f GB", storage.totalMb / 1024.0), modeAccent)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeOptionCard(
    title: String,
    subtitle: String,
    badge: String,
    selected: Boolean,
    accent: Color,
    locked: Boolean,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = when {
            locked -> BentoCardAlt.copy(alpha = 0.55f)
            selected -> accent.copy(alpha = 0.16f)
            else -> BentoCardBg
        },
        animationSpec = tween(220),
        label = "modeCardBg"
    )
    val border by animateColorAsState(
        targetValue = if (selected && !locked) accent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.08f),
        animationSpec = tween(220),
        label = "modeCardBorder"
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.2.dp, border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = title,
                    color = when {
                        locked -> TextSecondary
                        selected -> accent
                        else -> TextPrimary
                    },
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold
                )
                if (locked) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(15.dp))
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(accent.copy(alpha = if (selected) 0.25f else 0.12f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(badge, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
        }
        Text(
            text = subtitle,
            color = if (selected && !locked) accent.copy(alpha = 0.85f) else TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun PerformancePentagonRadar(mode: Int, accent: Color) {
    // 5 axes: Top (Chất lượng), TopRight (Độ mượt), BotRight (Pin), BotLeft (Nhiệt), TopLeft (Điều khiển)
    val targets = when (mode) {
        1 -> listOf(0.84f, 0.92f, 0.88f, 0.72f, 0.90f) // Boost
        2 -> listOf(0.98f, 1.00f, 0.96f, 0.86f, 0.98f) // Ultra
        else -> listOf(0.70f, 0.72f, 0.56f, 0.44f, 0.74f) // Balanced
    }
    val animated = targets.mapIndexed { i, t ->
        animateFloatAsState(
            targetValue = t,
            animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.78f),
            label = "radar_$i"
        ).value
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Chất lượng hình ảnh", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f + 4f
                val radius = minOf(size.width * 0.30f, size.height * 0.41f)
                val angles = List(5) { i -> -PI / 2.0 + i * (2.0 * PI / 5.0) }

                // Side glowing telemetry arcs
                val arcRect = Size(radius * 2.55f, radius * 2.1f)
                val arcTL = Offset(cx - arcRect.width / 2f, cy - arcRect.height / 2f)
                drawArc(
                    color = accent.copy(alpha = 0.55f),
                    startAngle = 148f,
                    sweepAngle = 64f,
                    useCenter = false,
                    topLeft = arcTL,
                    size = arcRect,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = accent.copy(alpha = 0.55f),
                    startAngle = -32f,
                    sweepAngle = 64f,
                    useCenter = false,
                    topLeft = arcTL,
                    size = arcRect,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
                // Dashed outer side arcs
                val dashRect = Size(radius * 2.82f, radius * 2.34f)
                val dashTL = Offset(cx - dashRect.width / 2f, cy - dashRect.height / 2f)
                val dashFx = PathEffect.dashPathEffect(floatArrayOf(4f, 6f), 0f)
                drawArc(accent.copy(alpha = 0.35f), 152f, 56f, false, dashTL, dashRect, style = Stroke(1.2.dp.toPx(), pathEffect = dashFx))
                drawArc(accent.copy(alpha = 0.35f), -28f, 56f, false, dashTL, dashRect, style = Stroke(1.2.dp.toPx(), pathEffect = dashFx))

                // Concentric pentagon grid rings
                listOf(0.34f, 0.67f, 1.0f).forEach { ring ->
                    val p = Path()
                    angles.forEachIndexed { idx, a ->
                        val x = cx + (radius * ring * cos(a)).toFloat()
                        val y = cy + (radius * ring * sin(a)).toFloat()
                        if (idx == 0) p.moveTo(x, y) else p.lineTo(x, y)
                    }
                    p.close()
                    drawPath(p, color = Color.White.copy(alpha = 0.08f), style = Stroke(width = 1.dp.toPx()))
                }
                angles.forEach { a ->
                    drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(cx, cy),
                        end = Offset(cx + (radius * cos(a)).toFloat(), cy + (radius * sin(a)).toFloat()),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Filled animated polygon
                val poly = Path()
                val pts = angles.mapIndexed { idx, a ->
                    val r = radius * animated[idx]
                    Offset(cx + (r * cos(a)).toFloat(), cy + (r * sin(a)).toFloat())
                }
                pts.forEachIndexed { idx, pt -> if (idx == 0) poly.moveTo(pt.x, pt.y) else poly.lineTo(pt.x, pt.y) }
                poly.close()
                drawPath(
                    poly,
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.42f), accent.copy(alpha = 0.14f)),
                        center = Offset(cx, cy),
                        radius = radius
                    )
                )
                drawPath(poly, color = accent.copy(alpha = 0.82f), style = Stroke(width = 1.6.dp.toPx()))
                pts.forEach { pt -> drawCircle(color = accent, radius = 3.dp.toPx(), center = pt) }
            }

            // Left / Right Labels
            Text("Điều khiển", color = TextSecondary, fontSize = 10.5.sp, modifier = Modifier.align(Alignment.CenterStart).padding(start = 2.dp, bottom = 28.dp))
            Text("Độ mượt", color = TextSecondary, fontSize = 10.5.sp, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 6.dp, bottom = 28.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(0.68f),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Nhiệt", color = TextSecondary, fontSize = 11.sp)
            Text("Pin", color = TextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun GpuTriangleRadar(preset: String, downscale: Float) {
    // 3 axes: Top (Chất lượng hình ảnh), BottomLeft (FPS tối đa), BottomRight (Thời lượng pin)
    val targets = when (preset) {
        "battery" -> listOf(0.45f, 0.55f, 0.96f)
        "balanced" -> listOf(0.75f, 0.78f, 0.74f)
        "high_quality" -> listOf(0.98f, 0.95f, 0.40f)
        "custom" -> listOf(downscale.coerceIn(0.45f, 1.0f), (1.35f - downscale * 0.4f).coerceIn(0.55f, 1.0f), (1.4f - downscale * 0.85f).coerceIn(0.35f, 0.95f))
        else -> listOf(0.68f, 0.82f, 0.65f)
    }
    val anim = targets.mapIndexed { i, t ->
        animateFloatAsState(
            targetValue = t,
            animationSpec = spring(stiffness = Spring.StiffnessLow),
            label = "gpuTri_$i"
        ).value
    }
    val triColor = Color(0xFF3B82F6)
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Chất lượng hình ảnh", color = TextSecondary, fontSize = 11.sp)
        Canvas(modifier = Modifier.fillMaxWidth().height(136.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f + 16f
            val radius = minOf(size.width * 0.28f, size.height * 0.56f)
            val angles = listOf(-PI / 2.0, PI / 2.0 + PI / 3.0, PI / 2.0 - PI / 3.0)

            // Side arcs
            val arcSz = Size(radius * 2.4f, radius * 1.9f)
            val arcTL = Offset(cx - arcSz.width / 2f, cy - arcSz.height / 2f - 8f)
            drawArc(triColor.copy(alpha = 0.45f), 150f, 60f, false, arcTL, arcSz, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
            drawArc(triColor.copy(alpha = 0.45f), -30f, 60f, false, arcTL, arcSz, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))

            // Grid triangles
            listOf(0.45f, 0.78f, 1.0f).forEach { ring ->
                val p = Path()
                angles.forEachIndexed { idx, a ->
                    val x = cx + (radius * ring * cos(a)).toFloat()
                    val y = cy + (radius * ring * sin(a)).toFloat()
                    if (idx == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
                drawPath(p, color = Color.White.copy(alpha = 0.08f), style = Stroke(1.dp.toPx()))
            }

            // Data triangle
            val pts = angles.mapIndexed { idx, a ->
                val r = radius * anim[idx]
                Offset(cx + (r * cos(a)).toFloat(), cy + (r * sin(a)).toFloat())
            }
            val poly = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                lineTo(pts[1].x, pts[1].y)
                lineTo(pts[2].x, pts[2].y)
                close()
            }
            drawPath(poly, triColor.copy(alpha = 0.28f))
            drawPath(poly, triColor.copy(alpha = 0.85f), style = Stroke(1.5.dp.toPx()))
            pts.forEach { drawCircle(triColor, 3.dp.toPx(), it) }
        }
        Row(modifier = Modifier.fillMaxWidth(0.84f), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("FPS tối đa", color = TextSecondary, fontSize = 11.sp)
            Text("Thời lượng pin", color = TextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun VisualStylePreviewThumb(style: String, modifier: Modifier = Modifier) {
    // Procedural vibrant anime-valley scene with distinct real visual style palettes
    val pal = when (style) {
        "saturated" -> listOf(
            Color(0xFF0A6CFF), Color(0xFF4AD2FF),
            Color(0xFF1EA896), Color(0xFF28965A),
            Color(0xFF6CF230), Color(0xFF0099FF)
        )
        "bright" -> listOf(
            Color(0xFF8CD3FF), Color(0xFFEAF7FF),
            Color(0xFF89D5C9), Color(0xFF9CD98E),
            Color(0xFFD4F59A), Color(0xFF7AD7F0)
        )
        "bright_saturated" -> listOf(
            Color(0xFF1E9BFF), Color(0xFFB3E8FF),
            Color(0xFF43D9BD), Color(0xFF5CE667),
            Color(0xFFC2FF4D), Color(0xFF2AC9FF)
        )
        else -> listOf(
            Color(0xFF4A92C2), Color(0xFFA7D3E8),
            Color(0xFF6B9E94), Color(0xFF72A368),
            Color(0xFF9CCB77), Color(0xFF53A1C7)
        )
    }
    val skyTop = pal[0]
    val skyBot = pal[1]
    val hillFar = pal[2]
    val hillMid = pal[3]
    val grass = pal[4]
    val water = pal[5]
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Sky gradient
        drawRect(Brush.verticalGradient(listOf(skyTop, skyBot)))
        // Clouds
        drawOval(Color.White.copy(alpha = 0.75f), Offset(w * 0.08f, h * 0.14f), Size(w * 0.30f, h * 0.14f))
        drawOval(Color.White.copy(alpha = 0.65f), Offset(w * 0.58f, h * 0.10f), Size(w * 0.32f, h * 0.16f))
        // Far mountain
        val mFar = Path().apply {
            moveTo(0f, h * 0.62f)
            lineTo(w * 0.25f, h * 0.36f)
            lineTo(w * 0.52f, h * 0.56f)
            lineTo(w * 0.80f, h * 0.32f)
            lineTo(w, h * 0.54f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(mFar, hillFar)
        // Lake
        drawOval(water, Offset(w * 0.12f, h * 0.58f), Size(w * 0.72f, h * 0.30f))
        // Mid hill
        val mMid = Path().apply {
            moveTo(0f, h * 0.72f)
            lineTo(w * 0.32f, h * 0.56f)
            lineTo(w * 0.66f, h * 0.78f)
            lineTo(w, h * 0.62f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(mMid, hillMid)
        // Foreground grass
        drawRoundRect(
            color = grass,
            topLeft = Offset(-10f, h * 0.78f),
            size = Size(w + 20f, h * 0.35f),
            cornerRadius = CornerRadius(40f, 40f)
        )
        // Stylized windmill silhouette on right
        drawRect(Color.White.copy(alpha = 0.85f), Offset(w * 0.72f, h * 0.34f), Size(w * 0.06f, h * 0.28f))
        drawLine(Color.White.copy(alpha = 0.9f), Offset(w * 0.68f, h * 0.26f), Offset(w * 0.82f, h * 0.44f), strokeWidth = 2.dp.toPx())
        drawLine(Color.White.copy(alpha = 0.9f), Offset(w * 0.82f, h * 0.26f), Offset(w * 0.68f, h * 0.44f), strokeWidth = 2.dp.toPx())
    }
}

@Composable
private fun TouchStepperCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    level: Int,
    labels: List<String>,
    onCheckedChange: (Boolean) -> Unit,
    onLevelChange: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BentoCardBg)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(title, color = TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, lineHeight = 19.sp)
                Spacer(modifier = Modifier.height(3.dp))
                Text(subtitle, color = TextSecondary, fontSize = 11.5.sp, lineHeight = 16.sp)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Color(0xFF3B82F6)
                )
            )
        }
        // 3-stop discrete pill track
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .clip(RoundedCornerShape(50))
                    .background(BentoCardAlt),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    (0..2).forEach { idx ->
                        val active = checked && level == idx
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(if (active) Color.White else Color.Transparent)
                                .clickable {
                                    if (!checked) onCheckedChange(true)
                                    onLevelChange(idx)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (active) 7.dp else 5.dp)
                                    .clip(CircleShape)
                                    .background(if (active) Color(0xFF3B82F6) else TextSecondary.copy(alpha = 0.6f))
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                labels.forEachIndexed { idx, lbl ->
                    Text(
                        text = lbl,
                        color = if (checked && level == idx) Color(0xFF60A5FA) else TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (checked && level == idx) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.clickable {
                            if (!checked) onCheckedChange(true)
                            onLevelChange(idx)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioSwitchCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BentoCardBg)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp)
            Text(subtitle, color = TextSecondary, fontSize = 11.sp, lineHeight = 15.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = CyanAccent
            )
        )
    }
}
