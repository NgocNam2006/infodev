package com.infodev.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.TrafficStats
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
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
import com.infodev.data.HudPillFormatter
import com.infodev.data.HudValueTone
import com.infodev.data.ShizukuHelper
import java.util.concurrent.Executors

class FloatingMonitorService : Service() {

    companion object {
        @Volatile
        var isRunning = false
    }

    private var windowManager: WindowManager? = null
    private var rootView: LinearLayout? = null
    private var rootBg: GradientDrawable? = null
    private var statusDot: StatusDotView? = null
    private var fpsText: TextView? = null
    private var sparklineView: FpsSparklineView? = null
    private var fpsDivider: View? = null
    private var metricsText: TextView? = null
    private var actDivider: View? = null
    private var recBtn: TextView? = null
    private var crossBtn: TextView? = null
    private var closeBtn: TextView? = null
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
    private val fpsRing = ArrayDeque<Int>(24)

    private fun dp(v: Float): Int = (v * resources.displayMetrics.density).toInt().coerceAtLeast(1)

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
                    val gpuTemp = zones.firstOrNull {
                        it.type.contains("GPU", true) || it.type.contains("gpuss", true)
                    }?.tempC ?: cpuTemp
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
                        if (fpsRing.size >= 24) fpsRing.removeFirst()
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

                    val baseStart = if (GameSessionManager.isRecording && GameSessionManager.currentStartMs > 0L) {
                        GameSessionManager.currentStartMs
                    } else serviceStartMs
                    val elapsedSec = ((nowMs - baseStart) / 1000L).toInt().coerceAtLeast(0)

                    val pillItems = HudPillFormatter.buildSingleRowItems(
                        cfg = cfg,
                        cpuPct = hw.cpuLoadPercent,
                        cpuTempC = cpuTemp,
                        gpuPct = metrics.gpuLoadPercent,
                        gpuTempC = gpuTemp,
                        ramPct = hw.ramPercent,
                        batPct = bat.percent,
                        batTempC = batTemp,
                        isCharging = bat.isCharging,
                        powerW = bat.powerW,
                        currentMa = bat.currentMa,
                        frameTimeMs = metrics.frameTimeMs,
                        netKbps = netKbps,
                        matchElapsedSec = elapsedSec,
                        throttling = throttling
                    )

                    val dotHex = when {
                        GameSessionManager.isRecording -> "#F43F5E"
                        throttling || batTemp >= 43.0 || (realFps != null && realFps in 1..29) -> "#F43F5E"
                        batTemp >= 39.0 || (realFps != null && realFps in 30..49) -> "#F59E0B"
                        else -> "#22C55E"
                    }

                    val isWarning = throttling || batTemp >= 42.0 || (realFps != null && realFps in 1..29) || (bat.percent in 1..14 && !bat.isCharging)
                    val sparkSnapshot = fpsRing.toList()
                    val alphaInt = (cfg.bgAlpha * 255).toInt().coerceIn(76, 250)

                    val fpsNumStr = when {
                        realFps != null -> realFps.toString()
                        metrics.hasElevatedAccess -> "--"
                        else -> hw.screenRefreshRateHz.toString()
                    }
                    val fpsUnitStr = when {
                        realFps != null || metrics.hasElevatedAccess -> " FPS"
                        else -> " Hz"
                    }
                    val fpsSpan = SpannableStringBuilder().apply {
                        val s0 = length
                        append(fpsNumStr)
                        setSpan(StyleSpan(Typeface.BOLD), s0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        setSpan(RelativeSizeSpan(1.14f), s0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        setSpan(ForegroundColorSpan(Color.parseColor("#F8FAFC")), s0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

                        val s1 = length
                        append(fpsUnitStr)
                        setSpan(RelativeSizeSpan(0.76f), s1, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        setSpan(ForegroundColorSpan(Color.parseColor("#94A3B8")), s1, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

                        if (bat.isCharging) {
                            val s2 = length
                            append(" ⚡")
                            setSpan(RelativeSizeSpan(0.78f), s2, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            setSpan(ForegroundColorSpan(Color.parseColor("#FACC15")), s2, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                    }

                    val metricsSpan = SpannableStringBuilder()
                    var prevGroup = -1
                    pillItems.forEachIndexed { idx, item ->
                        if (idx > 0) {
                            if (item.group != prevGroup) {
                                val d0 = metricsSpan.length
                                metricsSpan.append("  |  ")
                                metricsSpan.setSpan(ForegroundColorSpan(Color.parseColor("#475569")), d0, metricsSpan.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            } else {
                                metricsSpan.append("  ")
                            }
                        }
                        if (item.label.isNotEmpty()) {
                            val l0 = metricsSpan.length
                            metricsSpan.append(item.label)
                            metricsSpan.setSpan(RelativeSizeSpan(0.80f), l0, metricsSpan.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            metricsSpan.setSpan(ForegroundColorSpan(Color.parseColor("#94A3B8")), l0, metricsSpan.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            metricsSpan.append(" ")
                        }
                        val v0 = metricsSpan.length
                        metricsSpan.append(item.value)
                        metricsSpan.setSpan(StyleSpan(Typeface.BOLD), v0, metricsSpan.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        val vColor = when (item.tone) {
                            HudValueTone.EMERALD -> Color.parseColor("#34D399")
                            HudValueTone.CYAN -> Color.parseColor("#22D3EE")
                            HudValueTone.AMBER -> Color.parseColor("#FBBF24")
                            HudValueTone.ROSE -> Color.parseColor("#FB7185")
                            HudValueTone.NORMAL -> Color.parseColor("#F8FAFC")
                        }
                        metricsSpan.setSpan(ForegroundColorSpan(vColor), v0, metricsSpan.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        prevGroup = item.group
                    }

                    handler.post {
                        if (isRunning) {
                            val baseSize = cfg.textSizeSp.coerceIn(7.5f, 13.0f)
                            statusDot?.setDotColor(Color.parseColor(dotHex))
                            fpsText?.visibility = if (cfg.showFps) View.VISIBLE else View.GONE
                            fpsText?.textSize = baseSize
                            fpsText?.text = fpsSpan

                            val showSpark = cfg.showSparkline
                            sparklineView?.visibility = if (showSpark) View.VISIBLE else View.GONE
                            sparklineView?.updateValues(
                                if (sparkSnapshot.size >= 2) sparkSnapshot else listOf(realFps ?: 60, realFps ?: 60)
                            )

                            val hasLeft = cfg.showFps || showSpark
                            val hasMetrics = pillItems.isNotEmpty()
                            fpsDivider?.visibility = if (hasLeft && hasMetrics) View.VISIBLE else View.GONE
                            metricsText?.visibility = if (hasMetrics) View.VISIBLE else View.GONE
                            metricsText?.textSize = baseSize
                            metricsText?.text = metricsSpan

                            rootBg?.setColor(Color.argb(alphaInt, 20, 24, 32))
                            rootBg?.setStroke(
                                dp(1f),
                                when {
                                    GameSessionManager.isRecording -> Color.parseColor("#CCFB7185")
                                    isWarning -> Color.parseColor("#CCFBBF24")
                                    else -> Color.parseColor("#38FFFFFF")
                                }
                            )
                            recBtn?.text = if (GameSessionManager.isRecording) "■" else "●"
                            recBtn?.setTextColor(
                                if (GameSessionManager.isRecording) Color.parseColor("#FB7185") else Color.parseColor("#34D399")
                            )
                            crossBtn?.visibility = if (cfg.crosshairEnabled) View.VISIBLE else View.GONE
                            crosshairView?.updateConfig(cfg.crosshairEnabled, cfg.crosshairStyle, cfg.crosshairColorHex, cfg.crosshairSizeDp)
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
        val alphaInt = (initialCfg.bgAlpha * 255).toInt().coerceIn(76, 250)

        val bg = GradientDrawable().apply {
            setColor(Color.argb(alphaInt, 20, 24, 32))
            cornerRadius = 999f
            setStroke(dp(1f), Color.parseColor("#38FFFFFF"))
        }
        rootBg = bg

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = bg
            setPadding(dp(7f), dp(3f), dp(6f), dp(3f))
        }

        val dot = StatusDotView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(9f), dp(9f)).apply {
                marginEnd = dp(4f)
            }
        }

        val fpsTv = TextView(this).apply {
            includeFontPadding = false
            maxLines = 1
            isSingleLine = true
            typeface = Typeface.MONOSPACE
            textSize = initialCfg.textSizeSp
            setTextColor(Color.parseColor("#F8FAFC"))
            text = "-- FPS"
        }

        val spark = FpsSparklineView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38f), dp(13f)).apply {
                marginStart = dp(4f)
            }
        }

        val div1 = View(this).apply {
            setBackgroundColor(Color.parseColor("#2EFFFFFF"))
            layoutParams = LinearLayout.LayoutParams(dp(1f), dp(10f)).apply {
                marginStart = dp(5f)
                marginEnd = dp(5f)
            }
        }

        val metricsTv = TextView(this).apply {
            includeFontPadding = false
            maxLines = 1
            isSingleLine = true
            typeface = Typeface.MONOSPACE
            textSize = initialCfg.textSizeSp
            setTextColor(Color.parseColor("#F8FAFC"))
            text = ""
        }

        val div2 = View(this).apply {
            setBackgroundColor(Color.parseColor("#2EFFFFFF"))
            layoutParams = LinearLayout.LayoutParams(dp(1f), dp(10f)).apply {
                marginStart = dp(5f)
                marginEnd = dp(3f)
            }
        }

        val cross = TextView(this).apply {
            includeFontPadding = false
            setTextColor(Color.parseColor("#22D3EE"))
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            text = "⌖"
            setPadding(dp(2.5f), 0, dp(2.5f), 0)
            visibility = if (initialCfg.crosshairEnabled) View.VISIBLE else View.GONE
            setOnClickListener {
                val cur = FloatingHudPrefs.load(this@FloatingMonitorService)
                val next = cur.copy(crosshairEnabled = !cur.crosshairEnabled)
                FloatingHudPrefs.save(this@FloatingMonitorService, next)
                crosshairView?.updateConfig(next.crosshairEnabled, next.crosshairStyle, next.crosshairColorHex, next.crosshairSizeDp)
                visibility = if (next.crosshairEnabled) View.VISIBLE else View.GONE
            }
        }

        val rec = TextView(this).apply {
            includeFontPadding = false
            setTextColor(Color.parseColor("#34D399"))
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            text = "●"
            setPadding(dp(3f), 0, dp(2f), 0)
            setOnClickListener {
                if (GameSessionManager.isRecording) {
                    val saved = GameSessionManager.stopAndSave(this@FloatingMonitorService)
                    val msg = if (saved != null) {
                        "Đã lưu phiên: Avg ${String.format("%.1f", saved.avgFps)} FPS • 1% Low ${saved.onePercentLowFps}"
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

        val close = TextView(this).apply {
            includeFontPadding = false
            setTextColor(Color.parseColor("#FB7185"))
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            text = "✕"
            setPadding(dp(3f), 0, dp(2f), 0)
            setOnClickListener { stopSelf() }
        }

        container.addView(dot)
        container.addView(fpsTv)
        container.addView(spark)
        container.addView(div1)
        container.addView(metricsTv)
        container.addView(div2)
        container.addView(cross)
        container.addView(rec)
        container.addView(close)

        statusDot = dot
        fpsText = fpsTv
        sparklineView = spark
        fpsDivider = div1
        metricsText = metricsTv
        actDivider = div2
        crossBtn = cross
        recBtn = rec
        closeBtn = close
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
            x = dp(12f)
            y = dp(40f)
        }

        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f

        container.setOnTouchListener { _, event ->
            if (FloatingHudPrefs.load(this@FloatingMonitorService).locked) return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x
                    initY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initX + (event.rawX - touchX).toInt()
                    params.y = initY + (event.rawY - touchY).toInt()
                    runCatching { windowManager?.updateViewLayout(container, params) }
                    true
                }
                else -> false
            }
        }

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

    private class StatusDotView(context: Context) : View(context) {
        private var coreColor = Color.parseColor("#22C55E")
        private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        fun setDotColor(color: Int) {
            if (coreColor == color) return
            coreColor = color
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            val r = minOf(width, height) / 2f
            haloPaint.color = Color.argb(72, Color.red(coreColor), Color.green(coreColor), Color.blue(coreColor))
            corePaint.color = coreColor
            canvas.drawCircle(cx, cy, r, haloPaint)
            canvas.drawCircle(cx, cy, r * 0.56f, corePaint)
        }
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
        private var activeColor = Color.parseColor("#22C55E")
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.4f * context.resources.displayMetrics.density
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = activeColor
        }
        private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f * context.resources.displayMetrics.density
            color = Color.parseColor("#38FFFFFF")
            pathEffect = DashPathEffect(floatArrayOf(3f, 3f), 0f)
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val linePath = Path()
        private val fillPath = Path()

        fun updateValues(list: List<Int>) {
            values = list
            val latest = list.lastOrNull() ?: 60
            activeColor = when {
                latest >= 50 -> Color.parseColor("#22C55E")
                latest >= 30 -> Color.parseColor("#F59E0B")
                else -> Color.parseColor("#F43F5E")
            }
            linePaint.color = activeColor
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val baseY = h - 1.5f
            canvas.drawLine(0f, baseY, w, baseY, basePaint)
            if (values.size < 2) return

            val maxV = (values.maxOrNull() ?: 60).coerceAtLeast(60).toFloat()
            linePath.reset()
            fillPath.reset()
            values.forEachIndexed { idx, v ->
                val x = (idx.toFloat() / (values.size - 1)) * w
                val y = (baseY - ((v.coerceIn(0, maxV.toInt()) / maxV) * (h - 4f))).coerceIn(1.5f, baseY)
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, baseY)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(w, baseY)
            fillPath.close()

            fillPaint.shader = LinearGradient(
                0f, 0f, 0f, baseY,
                Color.argb(70, Color.red(activeColor), Color.green(activeColor), Color.blue(activeColor)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(fillPath, fillPaint)
            canvas.drawPath(linePath, linePaint)
        }
    }
}
