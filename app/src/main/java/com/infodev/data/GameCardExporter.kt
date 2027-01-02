package com.infodev.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.infodev.model.DeviceDashboardState
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object GameCardExporter {

    fun exportAndShare(context: Context, state: DeviceDashboardState, session: GameSessionRecord) {
        runCatching {
            val bmp = renderGameCard(state, session)
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(session.startedAtMs))
            val outFile = File(dir, "InfoDev_GameBenchmark_$stamp.png")
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            bmp.recycle()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "InfoDev Game Benchmark (${state.system.deviceDisplayName}) — Avg ${String.format("%.1f", session.avgFps)} FPS | 1% Low ${session.onePercentLowFps} | Stability ${session.stabilityScore}%"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Chia sẻ ảnh kết quả trận game").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun renderGameCard(state: DeviceDashboardState, s: GameSessionRecord): Bitmap {
        val w = 1080
        val h = 1380
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(Color.parseColor("#080C14"), Color.parseColor("#0F172A"), Color.parseColor("#0A101D")),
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
            color = Color.parseColor("#10B981")
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8FAFC")
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 26f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bigMetricPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8FAFC")
            textSize = 54f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            textSize = 28f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("vi", "VN"))
        val gameTitle = s.gameName.ifBlank { "Game Benchmark Session" }
        c.drawText("INFODEV • GAME BENCHMARK REPORT", 56f, 84f, accentPaint)
        c.drawText(gameTitle.take(28), 56f, 150f, titlePaint)
        c.drawText(
            "${state.system.deviceDisplayName} • ${state.hardware.socName} • ${sdf.format(Date(s.startedAtMs))}",
            56f, 196f, subPaint
        )

        fun drawStatBox(x: Float, y: Float, bw: Float, bh: Float, title: String, value: String, sub: String, hex: String) {
            val rect = RectF(x, y, x + bw, y + bh)
            c.drawRoundRect(rect, 24f, 24f, cardBg)
            cardBorder.color = Color.parseColor(hex)
            cardBorder.alpha = 110
            c.drawRoundRect(rect, 24f, 24f, cardBorder)
            labelPaint.color = Color.parseColor(hex)
            c.drawText(title, x + 28f, y + 48f, labelPaint)
            bigMetricPaint.color = Color.parseColor("#F8FAFC")
            c.drawText(value, x + 28f, y + 118f, bigMetricPaint)
            c.drawText(sub, x + 28f, y + 158f, subPaint)
        }

        // Row 1: 3 KPI boxes
        drawStatBox(
            56f, 232f, 306f, 185f,
            "AVG FPS", String.format("%.1f", s.avgFps),
            "Min ${s.minFps} • Max ${s.maxFps}", "#10B981"
        )
        drawStatBox(
            387f, 232f, 306f, 185f,
            "1% LOW FPS", "${s.onePercentLowFps}",
            "Drops: ${s.frameDrops} lần", "#00E5FF"
        )
        drawStatBox(
            718f, 232f, 306f, 185f,
            "STABILITY", "${s.stabilityScore}%",
            "FT ${String.format("%.1f", s.avgFrameTimeMs)}ms ± ${String.format("%.1f", s.jitterMs)}", "#8B5CF6"
        )

        // Row 2: FPS & Temp Chart Box
        val chartRect = RectF(56f, 444f, 1024f, 824f)
        c.drawRoundRect(chartRect, 28f, 28f, cardBg)
        cardBorder.color = Color.parseColor("#10B981")
        cardBorder.alpha = 90
        c.drawRoundRect(chartRect, 28f, 28f, cardBorder)
        labelPaint.color = Color.parseColor("#10B981")
        c.drawText("BIỂU ĐỒ FPS (XANH) & NHIỆT ĐỘ CPU (CAM)", 88f, 496f, labelPaint)

        val cx = 90f
        val cy = 530f
        val cw = 900f
        val ch = 250f
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            strokeWidth = 2f
        }
        for (g in 0..4) {
            val gy = cy + (ch * g / 4f)
            c.drawLine(cx, gy, cx + cw, gy, gridPaint)
        }
        if (s.fpsHistory.size >= 2) {
            val maxFps = (s.fpsHistory.maxOrNull() ?: 60).coerceAtLeast(60).toFloat()
            val fpsPath = Path()
            s.fpsHistory.forEachIndexed { idx, v ->
                val px = cx + (idx.toFloat() / (s.fpsHistory.size - 1)) * cw
                val py = cy + ch - ((v.coerceIn(0, maxFps.toInt()) / maxFps) * ch)
                if (idx == 0) fpsPath.moveTo(px, py) else fpsPath.lineTo(px, py)
            }
            val fpsLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#10B981")
                style = Paint.Style.STROKE
                strokeWidth = 6f
            }
            c.drawPath(fpsPath, fpsLinePaint)
        }
        if (s.tempHistory.size >= 2) {
            val tempPath = Path()
            s.tempHistory.forEachIndexed { idx, v ->
                val px = cx + (idx.toFloat() / (s.tempHistory.size - 1)) * cw
                val norm = ((v - 25).coerceIn(0, 75)) / 75f
                val py = cy + ch - (norm * ch)
                if (idx == 0) tempPath.moveTo(px, py) else tempPath.lineTo(px, py)
            }
            val tempLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F59E0B")
                style = Paint.Style.STROKE
                strokeWidth = 4f
            }
            c.drawPath(tempPath, tempLinePaint)
        }

        // Row 3: Thermals & Power & Throttle
        val infoRect = RectF(56f, 854f, 1024f, 1280f)
        c.drawRoundRect(infoRect, 28f, 28f, cardBg)
        cardBorder.color = Color.parseColor("#F59E0B")
        cardBorder.alpha = 90
        c.drawRoundRect(infoRect, 28f, 28f, cardBorder)
        labelPaint.color = Color.parseColor("#F59E0B")
        c.drawText("NHIỆT ĐỘ, NĂNG LƯỢNG & THROTTLING", 88f, 906f, labelPaint)

        val throttleText = if (s.throttledSamples > 0) {
            val tCpu = s.throttleStartCpuTempC?.let { "${String.format("%.0f", it)}°C" } ?: "?"
            "Phát hiện giảm xung nhiệt (${s.throttledSamples} mẫu, từ CPU $tCpu)"
        } else {
            "Không bị giảm xung nhiệt (Ổn định)"
        }
        val lines = listOf(
            "Thời lượng trận  : ${s.durationSec / 60}m ${s.durationSec % 60}s",
            "Nhiệt CPU / Pin  : Đỉnh ${String.format("%.0f°C", s.peakCpuTempC)} CPU  •  ${String.format("%.1f°C", s.peakBatTempC)} Pin",
            "Công suất tiêu thụ: TB ${String.format("%.1fW", s.avgPowerW)}  •  Đỉnh ${String.format("%.1fW", s.peakPowerW)}",
            "Độ sụt pin       : -${s.batteryDropPercent}%",
            "Thermal Throttle : $throttleText",
            "Hệ điều hành/ROM : ${state.system.androidVersion} • ${state.system.romType}"
        )
        var ty = 964f
        lines.forEach { ln ->
            c.drawText(ln, 88f, ty, valuePaint)
            ty += 52f
        }

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 22f
            typeface = Typeface.MONOSPACE
        }
        c.drawText("Generated by InfoDev v1.3.4.2  •  ngocnam2006.github.io/infodev", 56f, 1344f, footerPaint)
        return bmp
    }
}
