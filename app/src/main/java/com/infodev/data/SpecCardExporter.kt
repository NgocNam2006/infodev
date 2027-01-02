package com.infodev.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.infodev.model.DeviceDashboardState
import java.io.File
import java.io.FileOutputStream

object SpecCardExporter {

    fun exportAndShare(context: Context, state: DeviceDashboardState) {
        runCatching {
            val bmp = renderSpecCard(state)
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = state.system.model.replace(Regex("[^A-Za-z0-9_-]"), "_").ifEmpty { "Device" }
            val outFile = File(dir, "InfoDev_${safeName}_SpecCard.png")
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            bmp.recycle()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "Thông số ${state.system.deviceDisplayName} — tạo bởi InfoDev v1.3.3.1")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Chia sẻ ảnh cấu hình máy").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun renderSpecCard(state: DeviceDashboardState): Bitmap {
        val w = 1080
        val h = 1380
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(Color.parseColor("#090D16"), Color.parseColor("#0F172A"), Color.parseColor("#0B1120")),
                null,
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#131C2E")
            style = Paint.Style.FILL
        }
        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8FAFC")
            textSize = 52f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 28f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1F5F9")
            textSize = 30f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        val sys = state.system
        val hw = state.hardware
        val bat = state.battery

        // Header
        c.drawText("INFODEV • DEVICE SPECIFICATION CARD", 56f, 88f, accentPaint)
        c.drawText(sys.deviceDisplayName.take(28), 56f, 158f, titlePaint)
        c.drawText(
            "Model: ${sys.model}  •  ${sys.androidVersion} (API ${sys.apiLevel})  •  ${sys.romType}",
            56f, 206f, subPaint
        )

        fun drawBox(x: Float, y: Float, bw: Float, bh: Float, title: String, accentHex: String, lines: List<String>) {
            val rect = RectF(x, y, x + bw, y + bh)
            c.drawRoundRect(rect, 28f, 28f, cardBg)
            cardBorder.color = Color.parseColor(accentHex)
            cardBorder.alpha = 90
            c.drawRoundRect(rect, 28f, 28f, cardBorder)

            labelPaint.color = Color.parseColor(accentHex)
            c.drawText(title, x + 32f, y + 52f, labelPaint)
            var ty = y + 102f
            lines.forEach { ln ->
                c.drawText(ln.take(44), x + 32f, ty, valuePaint)
                ty += 42f
            }
        }

        // Row 1: SoC & GPU
        drawBox(
            56f, 246f, 968f, 200f,
            "CHIPSET & ĐỒ HỌA", "#00E5FF",
            listOf(
                "SoC: ${hw.socName} (${hw.socCode})",
                "GPU: ${hw.gpuName} • ${hw.coreCount} nhân (${hw.architecture})",
                "OpenGL: ${hw.openGlVersion} • Vulkan: ${if (hw.vulkanSupported) "Hỗ trợ" else "Không"}"
            )
        )

        // Row 2: RAM & Storage (2 columns)
        drawBox(
            56f, 472f, 470f, 185f,
            "BỘ NHỚ RAM", "#10B981",
            listOf(
                String.format("%.1f / %.1f GB (%d%%)", hw.ramUsedGb, hw.ramTotalGb, hw.ramPercent),
                String.format("ZRAM: %.1f / %.1f GB", hw.zramUsedGb, hw.zramTotalGb)
            )
        )
        drawBox(
            554f, 472f, 470f, 185f,
            "LƯU TRỮ TRONG", "#8B5CF6",
            listOf(
                String.format("%.1f / %.1f GB (%d%%)", hw.storageUsedGb, hw.storageTotalGb, hw.storagePercent),
                "Màn hình: ${hw.screenWidth}×${hw.screenHeight} @ ${hw.screenRefreshRateHz}Hz"
            )
        )

        // Row 3: Battery & Health
        val healthStr = if (bat.healthPercent > 0) "${bat.healthPercent}% (${bat.chargeFullMah}/${bat.designCapacityMah} mAh)" else "${bat.designCapacityMah} mAh"
        val cycleStr = if (bat.cycleCount >= 0) " • ${bat.cycleCount} chu kỳ" else ""
        drawBox(
            56f, 683f, 968f, 195f,
            "PIN & NĂNG LƯỢNG", "#F59E0B",
            listOf(
                "Mức pin: ${bat.percent}% (${bat.statusText}) • ${String.format("%.1f°C", bat.temperatureC)} • ${String.format("%.2fV", bat.voltageV)}",
                "Sức khỏe: $healthStr$cycleStr",
                "Công nghệ: ${bat.technology} • Dòng: ${bat.currentMa} mA (${String.format("%.1fW", kotlin.math.abs(bat.powerW))})"
            )
        )

        // Row 4: ROM & Security
        drawBox(
            56f, 904f, 968f, 240f,
            "HỆ THỐNG, ROM & BẢO MẬT", "#F43F5E",
            listOf(
                "ROM: ${sys.romType} • ${sys.romRegion}",
                "Mã ROM: ${sys.romVersion}",
                "Bootloader: ${sys.bootloaderState}",
                "SELinux: ${sys.selinuxStatus} • ${sys.avbStatus}"
            )
        )

        // Row 5: Kernel & Camera summary
        val mainCam = state.cameras.firstOrNull()?.let { "${it.megapixels} (${it.aperture})" } ?: "N/A"
        drawBox(
            56f, 1170f, 968f, 125f,
            "KERNEL & CAMERA", "#38BDF8",
            listOf(
                "Kernel: ${sys.kernelVersion.take(36)}  •  Cam chính: $mainCam"
            )
        )

        // Watermark Footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 22f
            typeface = Typeface.MONOSPACE
        }
        c.drawText("Generated by InfoDev v1.3.3.1  •  ngocnam2006.github.io/infodev", 56f, 1345f, footerPaint)

        return bmp
    }
}
