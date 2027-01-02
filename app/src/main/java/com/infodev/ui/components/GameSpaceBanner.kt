package com.infodev.ui.components

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.infodev.data.AppStorageBreakdown
import com.infodev.data.GameArtCache
import com.infodev.data.PerGameProfile
import com.infodev.model.InstalledAppInfo
import com.infodev.ui.theme.BentoCardAlt
import com.infodev.ui.theme.BentoCardBg
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.ObsidianBg
import com.infodev.ui.theme.RoseAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary
import com.infodev.ui.theme.VioletAccent

@Composable
fun rememberAppIconBitmap(packageName: String): ImageBitmap? {
    val context = LocalContext.current
    var iconBmp by remember(packageName) { mutableStateOf(GameArtCache.getCachedIcon(packageName)) }
    LaunchedEffect(packageName) {
        if (iconBmp == null) {
            Thread {
                val loaded = GameArtCache.loadAppIcon(context, packageName, 144)
                Handler(Looper.getMainLooper()).post { iconBmp = loaded }
            }.start()
        }
    }
    return iconBmp
}

@Composable
fun GameSpaceBannerCard(
    game: InstalledAppInfo,
    profile: PerGameProfile,
    storage: AppStorageBreakdown?,
    bgRefreshNonce: Int,
    onEditBg: () -> Unit,
    onEditProfile: () -> Unit,
    onLaunch: () -> Unit
) {
    val context = LocalContext.current
    val appIcon = rememberAppIconBitmap(game.packageName)
    var bgBitmap by remember(game.packageName, profile.bgMode, profile.customBgPath, profile.customBgUrl, bgRefreshNonce) {
        mutableStateOf<ImageBitmap?>(null)
    }

    LaunchedEffect(game.packageName, profile.bgMode, profile.customBgPath, profile.customBgUrl, bgRefreshNonce) {
        when (profile.bgMode) {
            "custom" -> {
                if (profile.customBgPath.isNotBlank()) {
                    Thread {
                        val loaded = GameArtCache.loadCachedBg(profile.customBgPath)
                        Handler(Looper.getMainLooper()).post { bgBitmap = loaded }
                    }.start()
                }
            }
            "web" -> {
                Thread {
                    val localFirst = GameArtCache.webCacheFile(context, game.packageName)
                    if (localFirst.exists() && localFirst.length() > 1024L && profile.customBgUrl.isBlank()) {
                        val cached = GameArtCache.loadCachedBg(localFirst.absolutePath)
                        if (cached != null) {
                            Handler(Looper.getMainLooper()).post { bgBitmap = cached }
                            return@Thread
                        }
                    }
                    val fetchedPath = GameArtCache.fetchAndCacheWebBg(
                        context = context,
                        pkg = game.packageName,
                        appName = game.name,
                        customUrl = profile.customBgUrl
                    )
                    val loaded = fetchedPath?.let { GameArtCache.loadCachedBg(it) }
                    Handler(Looper.getMainLooper()).post { bgBitmap = loaded }
                }.start()
            }
            else -> bgBitmap = null
        }
    }

    val accentColor = when (profile.defaultOverlayMode) {
        1 -> RoseAccent
        2 -> VioletAccent
        else -> CyanAccent
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(164.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF17191E))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
            .clickable { onLaunch() }
    ) {
        // 1. Background layer: Uploaded Image / Web Logo Art / Cyber Default Backdrop
        if (bgBitmap != null) {
            Image(
                bitmap = bgBitmap!!,
                contentDescription = game.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Moody atmospheric dark wash + cyber contrast gradient
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x660D1017),
                                Color(0x4D0D1017),
                                Color(0xE60B0D12)
                            )
                        )
                    )
            )
        } else {
            CyberBackdropCanvas(accentColor = RoseAccent)
            // Centered watermark game icon like Xiaomi Game Space emblem
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 18.dp)
                    .size(64.dp),
                contentAlignment = Alignment.Center
            ) {
                if (appIcon != null) {
                    Image(
                        bitmap = appIcon,
                        contentDescription = null,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .alpha(0.24f)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.SportsEsports,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.16f),
                        modifier = Modifier.size(52.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Transparent,
                                Color(0xCC0A0C10)
                            )
                        )
                    )
            )
        }

        // 2. Top-left compact spec pill + Top-right background/profile quick buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val hzTxt = if (profile.refreshRateHz > 0) "${profile.refreshRateHz}Hz" else "Auto"
            val dsTxt = "${(profile.downscaleRatio * 100).toInt()}%"
            val modeLbl = when (profile.defaultOverlayMode) {
                1 -> "Boost"
                2 -> "Ultra"
                else -> "Cân bằng"
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0x990B0E14))
                    .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "$hzTxt • $dsTxt • $modeLbl",
                    color = accentColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x990B0E14))
                        .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
                        .clickable { onEditBg() }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Image, contentDescription = "Nền", tint = TextPrimary, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Nền", color = TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x990B0E14))
                        .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
                        .clickable { onEditProfile() }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Tune, contentDescription = "Hồ sơ", tint = CyanAccent, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Hồ sơ", color = CyanAccent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        // 3. Bottom Bar: App Icon + Title/Size + Launch Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (appIcon != null) {
                Image(
                    bitmap = appIcon,
                    contentDescription = game.name,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(11.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(BentoCardAlt),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.SportsEsports, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(22.dp))
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Text(
                    text = game.name,
                    color = Color.White,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sizeStr = if (storage != null && storage.totalMb > 0) {
                    if (storage.totalMb >= 1024.0) String.format("%.1f GB", storage.totalMb / 1024.0)
                    else String.format("%.0f MB", storage.totalMb)
                } else ""
                val bgSrcStr = when (profile.bgMode) {
                    "custom" -> "Ảnh tùy chỉnh"
                    "web" -> if (bgBitmap != null) "Logo Web" else "Cyber Default"
                    else -> "Cyber Default"
                }
                val sub = listOfNotNull(sizeStr.takeIf { it.isNotEmpty() }, bgSrcStr).joinToString(" • ")
                Text(
                    text = sub,
                    color = Color.White.copy(alpha = 0.70f),
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.16f))
                    .border(0.9.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(50))
                    .clickable { onLaunch() }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "Khởi chạy",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun CyberBackdropCanvas(accentColor: Color) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF212329), Color(0xFF14161B), Color(0xFF191B22)),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )
        // Top-right angled cyber neon beam (like Game Space banner)
        val topPath = Path().apply {
            moveTo(w * 0.45f, 0f)
            lineTo(w * 0.72f, h * 0.16f)
            lineTo(w, h * 0.16f)
        }
        drawPath(
            path = topPath,
            color = accentColor.copy(alpha = 0.55f),
            style = Stroke(width = 3.5f)
        )
        val glowPath = Path().apply {
            moveTo(w * 0.45f, 0f)
            lineTo(w * 0.72f, h * 0.16f)
            lineTo(w, h * 0.16f)
        }
        drawPath(
            path = glowPath,
            color = accentColor.copy(alpha = 0.14f),
            style = Stroke(width = 14f)
        )

        // Subtle left-to-mid geometric trace line
        val leftTrace = Path().apply {
            moveTo(0f, h * 0.54f)
            lineTo(w * 0.28f, h * 0.54f)
            lineTo(w * 0.40f, h * 0.88f)
        }
        drawPath(
            path = leftTrace,
            color = Color.White.copy(alpha = 0.10f),
            style = Stroke(width = 2.2f)
        )

        // Right secondary diagonal accent
        val rightTrace = Path().apply {
            moveTo(w * 0.74f, h * 0.34f)
            lineTo(w * 0.83f, h * 0.24f)
            lineTo(w, h * 0.24f)
        }
        drawPath(
            path = rightTrace,
            color = accentColor.copy(alpha = 0.28f),
            style = Stroke(width = 2.2f)
        )
    }
}

@Composable
fun GameBgPickerDialog(
    game: InstalledAppInfo,
    profile: PerGameProfile,
    onDismiss: () -> Unit,
    onUpdateProfile: (PerGameProfile, Boolean) -> Unit
) {
    val context = LocalContext.current
    var urlInput by remember(profile.packageName) { mutableStateOf(profile.customBgUrl) }
    var busy by remember { mutableStateOf(false) }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            busy = true
            Thread {
                val savedPath = GameArtCache.saveCustomBgFromUri(context, game.packageName, uri)
                Handler(Looper.getMainLooper()).post {
                    busy = false
                    if (savedPath != null) {
                        val updated = profile.copy(bgMode = "custom", customBgPath = savedPath)
                        onUpdateProfile(updated, true)
                        Toast.makeText(context, "Đã đặt ảnh nền tùy chỉnh cho ${game.name}", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    } else {
                        Toast.makeText(context, "Không thể đọc ảnh đã chọn", Toast.LENGTH_SHORT).show()
                    }
                }
            }.start()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(BentoCardBg)
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Image, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Nền thẻ Game",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = game.name,
                        color = CyanAccent,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (busy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = CyanAccent)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text("Nguồn ảnh nền hiện tại", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "web" to "Logo Web",
                    "custom" to "Ảnh máy",
                    "default" to "Cyber"
                ).forEach { (mode, label) ->
                    val active = profile.bgMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) CyanAccent.copy(alpha = 0.22f) else BentoCardAlt)
                            .border(
                                1.dp,
                                if (active) CyanAccent.copy(alpha = 0.6f) else Color.Transparent,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable(enabled = !busy) {
                                when (mode) {
                                    "custom" -> galleryPicker.launch("image/*")
                                    "web" -> {
                                        onUpdateProfile(profile.copy(bgMode = "web"), true)
                                        onDismiss()
                                    }
                                    else -> {
                                        onUpdateProfile(profile.copy(bgMode = "default"), true)
                                        onDismiss()
                                    }
                                }
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (active) CyanAccent else TextSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = { galleryPicker.launch("image/*") },
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent.copy(alpha = 0.2f), contentColor = EmeraldAccent),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Upload ảnh từ thư viện máy", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }

            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    busy = true
                    Thread {
                        val path = GameArtCache.fetchAndCacheWebBg(
                            context = context,
                            pkg = game.packageName,
                            appName = game.name,
                            customUrl = urlInput.trim(),
                            forceRefresh = true
                        )
                        Handler(Looper.getMainLooper()).post {
                            busy = false
                            if (path != null) {
                                onUpdateProfile(profile.copy(bgMode = "web", customBgUrl = urlInput.trim()), true)
                                Toast.makeText(context, "Đã tải Logo/Banner Web cho ${game.name}", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            } else {
                                Toast.makeText(context, "Không tìm thấy ảnh Web — thử dán URL hoặc Upload ảnh", Toast.LENGTH_LONG).show()
                            }
                        }
                    }.start()
                },
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = CyanAccent),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Tải lại Logo Web (Play Store / App Store)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Hoặc dán URL ảnh Web trực tiếp (https://...)", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(5.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianBg)
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                ) {
                    if (urlInput.isEmpty()) {
                        Text("https://example.com/banner.jpg", color = TextSecondary.copy(alpha = 0.55f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    BasicTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        singleLine = true,
                        textStyle = TextStyle(color = TextPrimary, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace),
                        cursorBrush = SolidColor(CyanAccent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(CyanAccent)
                        .clickable(enabled = !busy && urlInput.trim().startsWith("http")) {
                            val trimmed = urlInput.trim()
                            busy = true
                            Thread {
                                val path = GameArtCache.fetchAndCacheWebBg(
                                    context = context,
                                    pkg = game.packageName,
                                    appName = game.name,
                                    customUrl = trimmed,
                                    forceRefresh = true
                                )
                                Handler(Looper.getMainLooper()).post {
                                    busy = false
                                    if (path != null) {
                                        onUpdateProfile(profile.copy(bgMode = "web", customBgUrl = trimmed), true)
                                        Toast.makeText(context, "Đã áp dụng URL ảnh nền!", Toast.LENGTH_SHORT).show()
                                        onDismiss()
                                    } else {
                                        Toast.makeText(context, "Không thể tải ảnh từ URL này", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }.start()
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.CloudDownload, contentDescription = "Tải URL", tint = ObsidianBg, modifier = Modifier.size(16.dp))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = TextSecondary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Đóng", fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}
