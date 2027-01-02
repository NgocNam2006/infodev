package com.infodev.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.WindowManager

/**
 * Lightweight non-touchable full-screen visual enhancement overlay so
 * per-game Visual Styles ("saturated", "bright", "bright_saturated") produce
 * an unmistakable, real visual change on EVERY Android device (with or without Root).
 */
object VisualStyleOverlayHelper {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var overlayView: View? = null
    private var activeStyle: String = "none"

    fun applyStyle(context: Context, style: String) {
        val appCtx = context.applicationContext
        mainHandler.post {
            if (style == "none" || style.isBlank()) {
                clearInternal(appCtx)
                return@post
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(appCtx)) {
                return@post
            }
            val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return@post
            val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }

            val (topColor, botColor, brightnessOverride) = when (style) {
                "saturated" -> Triple(
                    Color.argb(24, 255, 118, 24),
                    Color.argb(20, 0, 180, 255),
                    WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                )
                "bright" -> Triple(
                    Color.argb(24, 255, 255, 255),
                    Color.argb(14, 224, 244, 255),
                    0.88f
                )
                "bright_saturated" -> Triple(
                    Color.argb(30, 255, 178, 64),
                    Color.argb(20, 255, 255, 255),
                    0.94f
                )
                else -> {
                    clearInternal(appCtx)
                    return@post
                }
            }

            val gradient = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(topColor, botColor)
            )
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                layoutType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                screenBrightness = brightnessOverride
            }

            val existing = overlayView
            if (existing != null) {
                existing.background = gradient
                runCatching { wm.updateViewLayout(existing, params) }
            } else {
                val view = View(appCtx).apply {
                    background = gradient
                    isClickable = false
                    isFocusable = false
                }
                val added = runCatching { wm.addView(view, params); true }.getOrDefault(false)
                if (added) overlayView = view
            }
            activeStyle = style
        }
    }

    fun clear(context: Context) {
        val appCtx = context.applicationContext
        mainHandler.post { clearInternal(appCtx) }
    }

    private fun clearInternal(appCtx: Context) {
        val view = overlayView ?: return
        val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        runCatching { wm?.removeView(view) }
        overlayView = null
        activeStyle = "none"
    }

    fun currentStyle(): String = activeStyle
}
