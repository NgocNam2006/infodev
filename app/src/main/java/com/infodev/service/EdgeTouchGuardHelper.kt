package com.infodev.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/**
 * Physical palm-rejection edge overlay strips that actually absorb accidental edge touches
 * while leaving the left-center Game Space handle completely unobstructed.
 */
object EdgeTouchGuardHelper {

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private val activeViews = mutableListOf<View>()
    @Volatile
    private var activeLevel: Int = -1

    fun edgeGuardWidthDp(level: Int): Int = when (level.coerceIn(0, 2)) {
        0 -> 12
        1 -> 22
        else -> 34
    }

    fun applyGuard(context: Context, level: Int, previewVisible: Boolean = false) {
        val appCtx = context.applicationContext
        mainHandler.post {
            clearInternal(appCtx)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(appCtx)) {
                return@post
            }
            val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return@post
            val density = appCtx.resources.displayMetrics.density
            val screenH = appCtx.resources.displayMetrics.heightPixels
            val widthPx = (edgeGuardWidthDp(level) * density).toInt().coerceAtLeast(8)
            val halfLeftH = (screenH * 0.36f).toInt().coerceAtLeast(120)

            val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }

            fun makeStrip(gravity: Int, heightPx: Int, isLeft: Boolean): View {
                val bg = if (previewVisible) {
                    GradientDrawable().apply {
                        setColor(Color.argb(92, 0, 229, 255))
                        setStroke((1.5f * density).toInt().coerceAtLeast(1), Color.argb(210, 0, 229, 255))
                    }
                } else {
                    GradientDrawable().apply {
                        setColor(Color.TRANSPARENT)
                    }
                }
                val v = View(appCtx).apply {
                    background = bg
                    setOnTouchListener { _, _ -> true }
                }
                val params = WindowManager.LayoutParams(
                    widthPx,
                    heightPx,
                    layoutType,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    this.gravity = gravity
                    x = 0
                    y = 0
                }
                if (runCatching { wm.addView(v, params); true }.getOrDefault(false)) {
                    activeViews.add(v)
                }
                return v
            }

            // Left-Top & Left-Bottom (leaves middle gap free for Game Space left edge handle)
            makeStrip(Gravity.TOP or Gravity.START, halfLeftH, isLeft = true)
            makeStrip(Gravity.BOTTOM or Gravity.START, halfLeftH, isLeft = true)
            // Right edge full strip
            makeStrip(Gravity.TOP or Gravity.END, WindowManager.LayoutParams.MATCH_PARENT, isLeft = false)

            activeLevel = level.coerceIn(0, 2)
        }
    }

    fun clear(context: Context) {
        val appCtx = context.applicationContext
        mainHandler.post { clearInternal(appCtx) }
    }

    private fun clearInternal(appCtx: Context) {
        if (activeViews.isEmpty()) return
        val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        activeViews.forEach { v -> runCatching { wm?.removeView(v) } }
        activeViews.clear()
        activeLevel = -1
    }

    fun currentLevel(): Int = activeLevel
}
