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
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.infodev.data.BatteryNetworkCollector
import com.infodev.data.CameraSensorCollector
import com.infodev.data.HardwareCollector

class FloatingMonitorService : Service() {

    companion object {
        @Volatile
        var isRunning = false
    }

    private var windowManager: WindowManager? = null
    private var rootView: LinearLayout? = null
    private var infoText: TextView? = null
    private val handler = Handler(Looper.getMainLooper())

    private val updater = object : Runnable {
        override fun run() {
            val hw = HardwareCollector.collect(this@FloatingMonitorService)
            val bat = BatteryNetworkCollector.collectBattery(this@FloatingMonitorService)
            val zones = CameraSensorCollector.collectThermalZones(bat.temperatureC)
            val cpuTemp = zones.firstOrNull { it.type.contains("CPU", true) }?.tempC ?: bat.temperatureC
            infoText?.text = "CPU ${hw.cpuLoadPercent}% • ${String.format("%.0f°C", cpuTemp)} • RAM ${hw.ramPercent}% • ${bat.currentMa}mA"
            handler.postDelayed(this, 1500L)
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

        val text = TextView(this).apply {
            setTextColor(Color.parseColor("#F1F5F9"))
            textSize = 12f
            typeface = Typeface.MONOSPACE
            text = "InfoDev..."
        }

        val closeBtn = TextView(this).apply {
            setTextColor(Color.parseColor("#F43F5E"))
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            text = "  ✕"
            setOnClickListener { stopSelf() }
        }

        container.addView(text)
        container.addView(closeBtn)
        infoText = text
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
        handler.removeCallbacks(updater)
        rootView?.let { windowManager?.removeView(it) }
    }
}
