package com.infodev.service

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.infodev.data.BatteryNetworkCollector
import com.infodev.data.CameraSensorCollector
import com.infodev.data.HardwareCollector
import com.infodev.data.ShizukuHelper
import java.util.concurrent.Executors

class FloatingMonitorService : Service() {

    companion object {
        @Volatile
        var isRunning = false
    }

    private var windowManager: WindowManager? = null
    private var rootView: LinearLayout? = null
    private var infoText: TextView? = null
    private val handler = Handler(Looper.getMainLooper())
    private val bgExecutor = Executors.newSingleThreadExecutor()
    private var frameCount = 0
    private var lastFpsTimeNs = 0L
    @Volatile
    private var choreographerFps = 0
    @Volatile
    private var choreographerActive = false
    private var lastFlipCount: Long? = null
    private var lastFlipTimeMs: Long = 0L
    private var lastSfFps: Int? = null

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isRunning || !choreographerActive) return
            if (lastFpsTimeNs == 0L) {
                lastFpsTimeNs = frameTimeNanos
            } else {
                frameCount++
                val diffNs = frameTimeNanos - lastFpsTimeNs
                if (diffNs >= 500_000_000L) {
                    choreographerFps = ((frameCount * 1_000_000_000L) / diffNs).toInt().coerceIn(0, 240)
                    frameCount = 0
                    lastFpsTimeNs = frameTimeNanos
                }
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private val updater = object : Runnable {
        override fun run() {
            if (!isRunning) return
            bgExecutor.execute {
                val hw = HardwareCollector.collect(this@FloatingMonitorService)
                val bat = BatteryNetworkCollector.collectBattery(this@FloatingMonitorService)
                val zones = CameraSensorCollector.collectThermalZones(bat.temperatureC)
                val cpuTemp = zones.firstOrNull { it.type.contains("CPU", true) }?.tempC ?: bat.temperatureC
                val batTemp = bat.temperatureC

                val nowMs = System.currentTimeMillis()
                val metrics = ShizukuHelper.readOverlayMetrics()
                val flip = metrics.pageFlipCount
                if (flip != null) {
                    if (choreographerActive) {
                        choreographerActive = false
                        handler.post { Choreographer.getInstance().removeFrameCallback(frameCallback) }
                    }
                    val prevFlip = lastFlipCount
                    val dtMs = nowMs - lastFlipTimeMs
                    if (prevFlip != null && dtMs in 200L..5000L) {
                        val delta = if (flip >= prevFlip) {
                            flip - prevFlip
                        } else {
                            (0x1_0000_0000L - prevFlip) + flip
                        }
                        val sfFps = ((delta * 1000.0) / dtMs).toInt().coerceIn(0, 240)
                        lastSfFps = sfFps
                    }
                    lastFlipCount = flip
                    lastFlipTimeMs = nowMs
                } else if (!choreographerActive) {
                    choreographerActive = true
                    handler.post { Choreographer.getInstance().postFrameCallback(frameCallback) }
                }

                val gpuLoad = metrics.gpuLoadPercent
                val gpuText = if (gpuLoad != null) "${gpuLoad}%" else "N/A"
                val fpsText = when {
                    lastSfFps != null -> "${lastSfFps}"
                    flip != null -> "..."
                    choreographerFps > 0 -> "$choreographerFps"
                    else -> "${hw.screenRefreshRateHz.toInt()}"
                }
                val hud = "FPS $fpsText • CPU ${hw.cpuLoadPercent}% (${String.format("%.0f°C", cpuTemp)}) • GPU $gpuText\n" +
                    "RAM ${hw.ramPercent}% • PIN ${String.format("%.1f°C", batTemp)} • ${bat.currentMa}mA"
                handler.post {
                    if (isRunning) {
                        infoText?.text = hud
                        handler.postDelayed(this, 750L)
                    }
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val bg = GradientDrawable().apply {
            setColor(Color.parseColor("#E60D1117"))
            cornerRadius = 32f
            setStroke(2, Color.parseColor("#00E5FF"))
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = bg
            setPadding(24, 14, 18, 14)
        }

        val tv = TextView(this).apply {
            setTextColor(Color.parseColor("#F1F5F9"))
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setText("InfoDev...")
        }

        val closeBtn = TextView(this).apply {
            setTextColor(Color.parseColor("#F43F5E"))
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setText("  ✕")
            setOnClickListener { stopSelf() }
        }

        container.addView(tv)
        container.addView(closeBtn)
        infoText = tv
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

        windowManager?.addView(container, params)
        handler.post(updater)
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        choreographerActive = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        handler.removeCallbacks(updater)
        bgExecutor.shutdownNow()
        rootView?.let { windowManager?.removeView(it) }
    }
}
