package com.infodev.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.TrafficStats
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.infodev.data.BatteryNetworkCollector
import com.infodev.data.CameraSensorCollector
import com.infodev.data.FloatingHudPrefs
import com.infodev.data.GameSessionManager
import com.infodev.data.HardwareCollector
import com.infodev.data.ShizukuHelper
import java.util.concurrent.Executors
import kotlin.math.abs

class FloatingMonitorService : Service() {

    companion object {
        @Volatile
        var isRunning = false
    }

    private var windowManager: WindowManager? = null
    private var rootView: LinearLayout? = null
    private var rootBg: GradientDrawable? = null
    private var infoText: TextView? = null
    private var recBtn: TextView? = null
    private var crossBtn: TextView? = null
    private var sparklineView: FpsSparklineView? = null
    private var crosshairView: CrosshairOverlayView? = null
    private val handler = Handler(Looper.getMainLooper())
    private val bgExecutor = Executors.newSingleThreadExecutor()

    private var lastFlipCount: Long? = null
    private var lastFlipTimeMs: Long = 0L
    private var lastSfFlipFps: Int? = null
    private var lastRxBytes: Long = 0L
    private var lastTxBytes: Long = 0L
    private var lastNetTimeMs: Long = 0L
    private var lastBatPercent: Int = 0
    private var serviceStartMs: Long = 0L
    private val fpsRing = ArrayDeque<Int>(30)

    private val updater = object : Runnable {
        override fun run() {
            if (!isRunning || bgExecutor.isShutdown) return
            runCatching {
                bgExecutor.execute {
                    if (!isRunning) return@execute
                    val cfg = FloatingHudPrefs.load(this@FloatingMonitorService)
                    val nowMs = System.currentTimeMillis()
                    val metrics = ShizukuHelper.readOverlayMetrics()
                    val hw = HardwareCollector.collect(this@FloatingMonitorService, metrics.cpuStatLine)
                    val bat = BatteryNetworkCollector.collectBattery(this@FloatingMonitorService)
                    val zones = CameraSensorCollector.collectThermalZones(bat.temperatureC)
                    val cpuTemp = zones.firstOrNull { it.type.contains("CPU", true) }?.tempC ?: bat.temperatureC
                    val batTemp = bat.temperatureC
                    lastBatPercent = bat.percent
                    val throttling = HardwareCollector.isThermalThrottling(hw.coreFreqs, cpuTemp)

                // Network speed KB/s
                val curRx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
                val curTx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
                val netKbps = if (lastNetTimeMs > 0L && nowMs > lastNetTimeMs) {
                    val dtSec = (nowMs - lastNetTimeMs) / 1000.0
                    (((curRx - lastRxBytes).coerceAtLeast(0L) + (curTx - lastTxBytes).coerceAtLeast(0L)) / 1024.0) / dtSec
                } else 0.0
                lastRxBytes = curRx
                lastTxBytes = curTx
                lastNetTimeMs = nowMs

                // SurfaceFlinger page flip fallback
                val flip = metrics.pageFlipCount
                if (flip != null) {
                    val prevFlip = lastFlipCount
                    val dtMs = nowMs - lastFlipTimeMs
                    if (prevFlip != null && dtMs in 200L..5000L) {
                        val delta = if (flip >= prevFlip) flip - prevFlip else (0x1_0000_0000L - prevFlip) + flip
                        lastSfFlipFps = ((delta * 1000.0) / dtMs).toInt().coerceIn(0, 240)
                    }
                    lastFlipCount = flip
                    lastFlipTimeMs = nowMs
                }

                val realFps = metrics.latencyFps
                    ?: metrics.timestatsFps
                    ?: lastSfFlipFps
                    ?: metrics.kernelFps

                if (realFps != null) {
                    if (fpsRing.size >= 30) fpsRing.removeFirst()
                    fpsRing.addLast(realFps)
                }

                if (!metrics.foregroundPackage.isNullOrEmpty() && GameSessionManager.isRecording) {
                    val appLabel = runCatching {
                        val pm = packageManager
                        pm.getApplicationLabel(pm.getApplicationInfo(metrics.foregroundPackage, 0)).toString()
                    }.getOrDefault(metrics.foregroundPackage)
                    GameSessionManager.setActiveGame(metrics.foregroundPackage, appLabel)
                }

                if (GameSessionManager.isRecording) {
                    GameSessionManager.addSample(
                        fps = realFps,
                        frameTimeMs = metrics.frameTimeMs,
                        jitterMs = metrics.jitterMs,
                        cpuTempC = cpuTemp,
                        batTempC = batTemp,
                        powerW = bat.powerW,
                        batLevel = bat.percent,
                        isThrottling = throttling
                    )
                }

                val items = mutableListOf<String>()
                if (cfg.showFps) {
                    val fpsLabel = when {
                        realFps != null -> "FPS $realFps"
                        metrics.hasElevatedAccess -> "FPS ..."
                        else -> "${hw.screenRefreshRateHz}Hz"
                    }
                    items.add(fpsLabel)
                }
                if (cfg.showFrameTime && metrics.frameTimeMs != null) {
                    items.add("${String.format("%.1f", metrics.frameTimeMs)}ms")
                }
                if (cfg.showCpu) {
                    val cpuStr = if (cfg.showCpuTemp) {
                        "CPU ${hw.cpuLoadPercent}% (${String.format("%.0f°C", cpuTemp)})"
                    } else {
                        "CPU ${hw.cpuLoadPercent}%"
                    }
                    items.add(cpuStr)
                } else if (cfg.showCpuTemp) {
                    items.add("CPU ${String.format("%.0f°C", cpuTemp)}")
                }
                if (cfg.showGpu && metrics.gpuLoadPercent != null) {
                    items.add("GPU ${metrics.gpuLoadPercent}%")
                }
                if (cfg.showRam) {
                    items.add("RAM ${hw.ramPercent}%")
                }
                if (cfg.showBatTemp) {
                    items.add("PIN ${String.format("%.1f°C", batTemp)}")
                }
                if (cfg.showCurrent) {
                    items.add("${bat.currentMa}mA")
                }
                if (cfg.showPowerW) {
                    items.add("${String.format("%.1fW", abs(bat.powerW))}")
                }
                if (cfg.showNetSpeed) {
                    val netStr = if (netKbps >= 1024.0) {
                        String.format("%.1fMB/s", netKbps / 1024.0)
                    } else {
                        String.format("%.0fKB/s", netKbps)
                    }
                    items.add(netStr)
                }
                if (cfg.showMatchTimer) {
                    val baseStart = if (GameSessionManager.isRecording && GameSessionManager.currentStartMs > 0L) {
                        GameSessionManager.currentStartMs
                    } else {
                        serviceStartMs
                    }
                    val elapsedSec = ((nowMs - baseStart) / 1000L).toInt().coerceAtLeast(0)
                    items.add(String.format("%02d:%02d", elapsedSec / 60, elapsedSec % 60))
                }
                if (cfg.showThrottleBadge && throttling) {
                    items.add("THROTTLE")
                }
                if (bat.percent in 1..14 && !bat.isCharging) {
                    items.add("PIN YẾU ${bat.percent}%")
                }
                if (items.isEmpty()) items.add("InfoDev")

                val hudText = when (cfg.layoutMode) {
                    "horizontal" -> items.joinToString(" • ")
                    "vertical" -> items.joinToString("\n")
                    else -> {
                        val split = (items.size + 1) / 2
                        val line1 = items.take(split).joinToString(" • ")
                        val line2 = items.drop(split).joinToString(" • ")
                        if (line2.isNotEmpty()) "$line1\n$line2" else line1
                    }
                }

                val isWarning = throttling || batTemp >= 42.0 || (realFps != null && realFps in 1..29) || (bat.percent in 1..14 && !bat.isCharging)
                val sparkSnapshot = fpsRing.toList()
                val alphaInt = (cfg.bgAlpha * 255).toInt().coerceIn(70, 250)

                handler.post {
                    if (isRunning) {
                        infoText?.textSize = cfg.textSizeSp
                        infoText?.text = hudText
                        infoText?.setTextColor(
                            when {
                                batTemp >= 44.0 || throttling -> Color.parseColor("#FDA4AF")
                                else -> Color.parseColor("#F1F5F9")
                            }
                        )
                        rootBg?.setColor(Color.argb(alphaInt, 13, 17, 23))
                        rootBg?.setStroke(
                            2,
                            when {
                                GameSessionManager.isRecording -> Color.parseColor("#F43F5E")
                                isWarning -> Color.parseColor("#F59E0B")
                                else -> Color.parseColor("#00E5FF")
                            }
                        )
                        recBtn?.text = if (GameSessionManager.isRecording) " ■" else " ●"
                        recBtn?.setTextColor(
                            if (GameSessionManager.isRecording) Color.parseColor("#F43F5E") else Color.parseColor("#10B981")
                        )
                        crossBtn?.setTextColor(
                            if (cfg.crosshairEnabled) Color.parseColor("#00E5FF") else Color.parseColor("#64748B")
                        )
                        crosshairView?.updateConfig(cfg.crosshairEnabled, cfg.crosshairStyle, cfg.crosshairColorHex, cfg.crosshairSizeDp)
                        sparklineView?.visibility = if (cfg.showSparkline && sparkSnapshot.size >= 2) View.VISIBLE else View.GONE
                        sparklineView?.updateValues(sparkSnapshot)
                        handler.postDelayed(this, 500L)
                    }
                }
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        serviceStartMs = System.currentTimeMillis()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val initialCfg = FloatingHudPrefs.load(this)
        val alphaInt = (initialCfg.bgAlpha * 255).toInt().coerceIn(70, 250)

        val bg = GradientDrawable().apply {
            setColor(Color.argb(alphaInt, 13, 17, 23))
            cornerRadius = 28f
            setStroke(2, Color.parseColor("#00E5FF"))
        }
        rootBg = bg

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = bg
            setPadding(20, 12, 16, 12)
        }

        val spark = FpsSparklineView(this).apply {
            layoutParams = LinearLayout.LayoutParams(76, 36).apply {
                marginEnd = 12
            }
            visibility = View.GONE
        }

        val tv = TextView(this).apply {
            setTextColor(Color.parseColor("#F1F5F9"))
            textSize = initialCfg.textSizeSp
            typeface = Typeface.MONOSPACE
            text = "InfoDev..."
        }

        val cross = TextView(this).apply {
            setTextColor(if (initialCfg.crosshairEnabled) Color.parseColor("#00E5FF") else Color.parseColor("#64748B"))
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            text = " ⌖"
            setPadding(8, 0, 2, 0)
            setOnClickListener {
                val cur = FloatingHudPrefs.load(this@FloatingMonitorService)
                val next = cur.copy(crosshairEnabled = !cur.crosshairEnabled)
                FloatingHudPrefs.save(this@FloatingMonitorService, next)
                crosshairView?.updateConfig(next.crosshairEnabled, next.crosshairStyle, next.crosshairColorHex, next.crosshairSizeDp)
                setTextColor(if (next.crosshairEnabled) Color.parseColor("#00E5FF") else Color.parseColor("#64748B"))
            }
        }

        val rec = TextView(this).apply {
            setTextColor(Color.parseColor("#10B981"))
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            text = " ●"
            setPadding(8, 0, 4, 0)
            setOnClickListener {
                if (GameSessionManager.isRecording) {
                    val saved = GameSessionManager.stopAndSave(this@FloatingMonitorService)
                    val msg = if (saved != null) {
                        "Đã lưu phiên game: Avg ${String.format("%.1f", saved.avgFps)} FPS • 1% Low ${saved.onePercentLowFps} • Stability ${saved.stabilityScore}%"
                    } else {
                        "Đã dừng ghi phiên game"
                    }
                    Toast.makeText(this@FloatingMonitorService, msg, Toast.LENGTH_SHORT).show()
                } else {
                    GameSessionManager.startRecording(lastBatPercent)
                    Toast.makeText(this@FloatingMonitorService, "Bắt đầu ghi log phiên game...", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val closeBtn = TextView(this).apply {
            setTextColor(Color.parseColor("#F43F5E"))
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            text = "  ✕"
            setOnClickListener { stopSelf() }
        }

        container.addView(spark)
        container.addView(tv)
        container.addView(cross)
        container.addView(rec)
        container.addView(closeBtn)
        sparklineView = spark
        infoText = tv
        crossBtn = cross
        recBtn = rec
        rootView = container

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 180
        }

        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f

        container.setOnTouchListener(object : View.OnTouchListener {
            override fun onTouch(v: View?, event: MotionEvent?): Boolean {
                event ?: return false
                if (FloatingHudPrefs.load(this@FloatingMonitorService).locked) return false
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initX = params.x
                        initY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = initX + (event.rawX - touchX).toInt()
                        params.y = initY + (event.rawY - touchY).toInt()
                        windowManager?.updateViewLayout(container, params)
                        return true
                    }
                }
                return false
            }
        })

        // Add non-touchable center crosshair overlay
        val crossOverlay = CrosshairOverlayView(this).apply {
            updateConfig(initialCfg.crosshairEnabled, initialCfg.crosshairStyle, initialCfg.crosshairColorHex, initialCfg.crosshairSizeDp)
        }
        val crossParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }
        crosshairView = crossOverlay
        runCatching { windowManager?.addView(crossOverlay, crossParams) }

        windowManager?.addView(container, params)
        bgExecutor.execute { ShizukuHelper.enableTimestats() }
        handler.post(updater)
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        if (GameSessionManager.isRecording) {
            GameSessionManager.stopAndSave(this)
        }
        handler.removeCallbacks(updater)
        bgExecutor.shutdownNow()
        rootView?.let { runCatching { windowManager?.removeView(it) } }
        crosshairView?.let { runCatching { windowManager?.removeView(it) } }
    }

    private class CrosshairOverlayView(context: Context) : View(context) {
        private var enabledCross = false
        private var style = "cross"
        private var sizePx = 48
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
            strokeWidth = 4f
            style = Paint.Style.STROKE
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
            style = Paint.Style.FILL
        }

        fun updateConfig(enabled: Boolean, style: String, colorHex: String, sizeDp: Int) {
            val density = resources.displayMetrics.density
            val newSizePx = (sizeDp * density * 2).toInt().coerceAtLeast(24)
            val changed = enabledCross != enabled || this.style != style || sizePx != newSizePx
            enabledCross = enabled
            this.style = style
            sizePx = newSizePx
            runCatching {
                val col = Color.parseColor(colorHex)
                paint.color = col
                dotPaint.color = col
            }
            visibility = if (enabled) View.VISIBLE else View.GONE
            if (changed) requestLayout()
            invalidate()
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            setMeasuredDimension(sizePx, sizePx)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (!enabledCross) return
            val cx = width / 2f
            val cy = height / 2f
            val r = (minOf(width, height) / 2f) - 4f
            when (style) {
                "dot" -> canvas.drawCircle(cx, cy, (r * 0.28f).coerceAtLeast(4f), dotPaint)
                "circle_dot" -> {
                    canvas.drawCircle(cx, cy, r * 0.75f, paint)
                    canvas.drawCircle(cx, cy, (r * 0.20f).coerceAtLeast(3f), dotPaint)
                }
                else -> {
                    val gap = r * 0.28f
                    canvas.drawLine(cx - r, cy, cx - gap, cy, paint)
                    canvas.drawLine(cx + gap, cy, cx + r, cy, paint)
                    canvas.drawLine(cx, cy - r, cx, cy - gap, paint)
                    canvas.drawLine(cx, cy + gap, cx, cy + r, paint)
                    canvas.drawCircle(cx, cy, 2.5f, dotPaint)
                }
            }
        }
    }

    private class FpsSparklineView(context: Context) : View(context) {
        private var values: List<Int> = emptyList()
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.parseColor("#10B981")
        }
        private val path = Path()

        fun updateValues(list: List<Int>) {
            values = list
            val latest = list.lastOrNull() ?: 60
            linePaint.color = when {
                latest >= 50 -> Color.parseColor("#10B981")
                latest >= 30 -> Color.parseColor("#F59E0B")
                else -> Color.parseColor("#F43F5E")
            }
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (values.size < 2) return
            val w = width.toFloat()
            val h = height.toFloat()
            val maxV = (values.maxOrNull() ?: 60).coerceAtLeast(60).toFloat()
            path.reset()
            values.forEachIndexed { idx, v ->
                val x = (idx.toFloat() / (values.size - 1)) * w
                val y = h - ((v.coerceIn(0, maxV.toInt()) / maxV) * (h - 4f)) - 2f
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            canvas.drawPath(path, linePaint)
        }
    }
}
