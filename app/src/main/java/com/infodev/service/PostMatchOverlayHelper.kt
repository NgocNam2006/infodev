package com.infodev.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.infodev.data.GameSessionRecord

/**
 * Displays a sleek auto-dismissing Post-Match Telemetry Summary Card overlay
 * whenever a recorded game session concludes.
 */
object PostMatchOverlayHelper {

    fun showSummaryCard(context: Context, rec: GameSessionRecord) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) return
        val appCtx = context.applicationContext
        val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        val mainHandler = Handler(Looper.getMainLooper())

        mainHandler.post {
            val d = appCtx.resources.displayMetrics.density
            fun dp(v: Int): Int = (v * d).toInt()

            val card = LinearLayout(appCtx).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor("#F50B111E"), Color.parseColor("#F5151E30"))
                ).apply {
                    cornerRadius = 18f * d
                    setStroke(dp(1), Color.parseColor("#8000E5FF"))
                }
                setPadding(dp(14), dp(10), dp(14), dp(10))
                alpha = 0f
                translationY = -20f * d
            }

            val topRow = LinearLayout(appCtx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val titleTv = TextView(appCtx).apply {
                val mins = rec.durationSec / 60
                val secs = rec.durationSec % 60
                val title = rec.gameName.ifEmpty { "Phiên Game" }
                text = "🏁 $title (${mins}m ${secs}s)"
                textSize = 12.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#00E5FF"))
                maxLines = 1
            }
            val closeTv = TextView(appCtx).apply {
                text = "✕"
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#94A3B8"))
                setPadding(dp(8), dp(2), dp(4), dp(2))
            }
            topRow.addView(titleTv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            topRow.addView(closeTv)
            card.addView(topRow)

            val statsTv = TextView(appCtx).apply {
                text = String.format(
                    "Avg %.1f FPS  •  1%% Low %d  •  Ổn định %d%%",
                    rec.avgFps, rec.onePercentLowFps, rec.stabilityScore
                )
                textSize = 11.5f
                typeface = Typeface.MONOSPACE
                setTextColor(Color.parseColor("#F8FAFC"))
            }
            card.addView(statsTv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) })

            val thermTv = TextView(appCtx).apply {
                text = String.format(
                    "Đỉnh CPU %.0f°C  •  Pin %.1f°C  •  Hao %d%%",
                    rec.peakCpuTempC, rec.peakBatTempC, rec.batteryDropPercent
                )
                textSize = 10.5f
                typeface = Typeface.MONOSPACE
                setTextColor(Color.parseColor("#10B981"))
            }
            card.addView(thermTv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(2) })

            val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                layoutType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = dp(46)
            }

            var removed = false
            val dismiss = {
                if (!removed) {
                    removed = true
                    card.animate().alpha(0f).translationY(-18f * d).setDuration(180L).withEndAction {
                        runCatching { wm.removeView(card) }
                    }.start()
                }
            }
            closeTv.setOnClickListener { dismiss() }
            card.setOnClickListener { dismiss() }

            runCatching { wm.addView(card, lp) }
            card.animate().alpha(1f).translationY(0f).setDuration(220L).start()
            mainHandler.postDelayed({ dismiss() }, 6000L)
        }
    }
}
