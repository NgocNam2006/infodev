package com.infodev.ui.tabs

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Copyright
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infodev.R
import com.infodev.data.OtaReleaseInfo
import com.infodev.data.OtaUpdater
import com.infodev.ui.components.BentoCard
import com.infodev.ui.components.OtaUpdateDialog
import com.infodev.ui.components.TelemetryRow
import kotlinx.coroutines.launch
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.ObsidianBg
import com.infodev.ui.theme.RoseAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary
import com.infodev.ui.theme.VioletAccent
import java.io.File
import java.io.FileOutputStream

@Composable
fun CopyrightDonateTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var checkingOta by remember { mutableStateOf(false) }
    var otaDialogRelease by remember { mutableStateOf<OtaReleaseInfo?>(null) }

    if (otaDialogRelease != null) {
        OtaUpdateDialog(release = otaDialogRelease!!, onDismiss = { otaDialogRelease = null })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Copyright & Author Card
        item {
            BentoCard(title = "Bản quyền & Tác giả", accent = CyanAccent, badge = "v0.2.6.1") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(CyanAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Copyright, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(26.dp))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("InfoDev — Thông tin thiết bị", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text("© 2026 Hồ Ngọc Nam (NgocNam2006)", color = CyanAccent, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                TelemetryRow("Tác giả", "Hồ Ngọc Nam")
                TelemetryRow("Package ID", "com.infodev")
                TelemetryRow("Phiên bản", "0.2.6.1 (Official)")
                TelemetryRow("Nền tảng", "Kotlin • Jetpack Compose • Glance")
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    enabled = !checkingOta,
                    onClick = {
                        checkingOta = true
                        scope.launch {
                            val res = OtaUpdater.checkLatestRelease(context)
                            checkingOta = false
                            res.onSuccess { rel ->
                                otaDialogRelease = rel
                            }.onFailure { err ->
                                Toast.makeText(context, "Lỗi kiểm tra OTA: ${err.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanAccent.copy(alpha = 0.16f),
                        contentColor = CyanAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (checkingOta) "Đang kiểm tra GitHub Releases..." else "Kiểm tra cập nhật OTA (GitHub)",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/NgocNam2006/infodev"))
                        context.startActivity(intent)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VioletAccent.copy(alpha = 0.18f),
                        contentColor = VioletAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Mã nguồn GitHub: NgocNam2006/infodev", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }

        // 2. Donate MoMo QR Card
        item {
            BentoCard(title = "Ủng hộ phát triển (Donate)", accent = RoseAccent, badge = "MOMO • VIETQR") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Favorite, contentDescription = null, tint = RoseAccent, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Nếu bạn thấy InfoDev hữu ích, hãy mời tác giả một ly cà phê qua MoMo nhé!",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFFFDEBF4))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.qr_momo_donate),
                        contentDescription = "QR Donate MoMo HO NGOC NAM",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth(0.82f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(14.dp))
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Chủ tài khoản: HO NGOC NAM",
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Hỗ trợ quét bằng MoMo & ứng dụng ngân hàng (VietQR / Napas 247)",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    enabled = !checkingOta,
                    onClick = {
                        checkingOta = true
                        scope.launch {
                            val res = OtaUpdater.checkLatestRelease(context)
                            checkingOta = false
                            res.onSuccess { rel ->
                                otaDialogRelease = rel
                            }.onFailure { err ->
                                Toast.makeText(context, "Lỗi kiểm tra OTA: ${err.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanAccent.copy(alpha = 0.16f),
                        contentColor = CyanAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (checkingOta) "Đang kiểm tra GitHub Releases..." else "Kiểm tra cập nhật OTA (GitHub)",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { saveQrToGallery(context) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldAccent,
                        contentColor = ObsidianBg
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Lưu ảnh QR về máy để quét MoMo", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

private fun saveQrToGallery(context: Context) {
    try {
        val bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.qr_momo_donate)
        val filename = "InfoDev_MoMo_QR_${System.currentTimeMillis()}.jpg"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/InfoDev")
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
                }
            }
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "InfoDev")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, filename)
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
            }
        }
        Toast.makeText(context, "Đã lưu ảnh QR MoMo vào thư viện ảnh!", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        Toast.makeText(context, "Không thể lưu ảnh: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}
