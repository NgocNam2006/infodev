package com.infodev.service

import android.animation.ValueAnimator
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.infodev.MainActivity
import com.infodev.data.BatteryNetworkCollector
import com.infodev.data.CameraSensorCollector
import com.infodev.data.FloatingHudPrefs
import com.infodev.data.GameProfileManager
import com.infodev.data.GameSessionManager
import com.infodev.data.GameSpaceRestoreManager
import com.infodev.data.GameSuitePrefs
import com.infodev.data.HardwareCollector
import com.infodev.data.ShizukuHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class GameSpaceOverlayService : Service() {

    companion object {
        @Volatile
        var isRunning = false
    }

    private var windowManager: WindowManager? = null
    private var handleView: View? = null
    private var backdropView: FrameLayout? = null
    private var isPanelOpen = false
    private var activeTab = 0 // 0: Công cụ, 1: Tối ưu, 2: Trò chơi

    private val handler = Handler(Looper.getMainLooper())
    private val bgExecutor = Executors.newSingleThreadExecutor()

    private var currentFpsNum = 60
    private var currentFpsText = "--"
    private var currentFrameMs = "--"
    private var currentCpuLoad = 0
    private var currentRamPercent = 0
    private var currentBatPercent = 0
    private var currentBatTemp = 0.0
    private var currentCpuTemp = 0.0
    private var currentPkg = ""
    private var currentGameTitle = "Không gian trò chơi"
    private var perfModeLevel = 0 // 0: Cân bằng, 1: Boost [Shizuku], 2: Ultra [Root]
    private var dndActive = false
    private var brightnessLocked = false
    private var animDisabled = false
    private var blurDisabled = false
    private var fixedPerfActive = false
    private var wifiLowLatActive = false
    private var syncPaused = false
    private var rotationLocked = false
    private var touchBoostActive = false
    private var keepScreenOn = false
    private var brightnessPercent = 60
    private var showTouchTestPad = false
    private var touchTestHz = 0
    private var touchTestPeakHz = 0
    private var touchPrevNs = 0L
    private var inlinePingText = "10 gói + Loss %"
    private var inlinePingRunning = false
    private var inlineIoText = "Đo đọc MB/s"
    private var inlineIoRunning = false
    private var shizukuReady = false
    private var rootVerified = false
    private var rootState = ShizukuHelper.RootControlState()
    private var lastDns = "Tự động"
    private var lastFlipCount: Long? = null
    private var lastFlipTimeMs = 0L
    private var lastSfFlipFps: Int? = null

    private var tvHeaderTime: TextView? = null
    private var tvHeaderBat: TextView? = null
    private var fpsGaugeView: FpsGaugeView? = null
    private var tvHeroCpu: TextView? = null
    private var pbHeroCpu: ProgressBar? = null
    private var tvHeroRam: TextView? = null
    private var pbHeroRam: ProgressBar? = null
    private var btnBalanced: TextView? = null
    private var btnBoost: TextView? = null
    private var btnUltra: TextView? = null
    private var tabButtons = mutableListOf<TextView>()
    private var tabIndicators = mutableListOf<View>()
    private var tabContentContainer: LinearLayout? = null
    private var panelCard: LinearLayout? = null
    private var dockContainerRef: LinearLayout? = null
    private var heroBoxRef: LinearLayout? = null
    private var isModeAnimating = false
    private var modeSweepAnimator: ValueAnimator? = null
    private var modePulseAnimator: ValueAnimator? = null
    private var currentGlowPhase = 0f
    private var activeBoostedGamePkg: String? = null
    private var boostExitMissCount = 0

    private fun isIgnoredSysPkg(pkg: String): Boolean {
        return pkg == "com.android.systemui" ||
            pkg == "android" ||
            pkg.contains("permissioncontroller", ignoreCase = true)
    }

    private fun isLauncherOrHomePkg(pkg: String): Boolean {
        return pkg.contains("launcher", ignoreCase = true) ||
            pkg.contains("home", ignoreCase = true) ||
            pkg.contains("trebuchet", ignoreCase = true)
    }

    private fun queryUsageForegroundPkg(): String? {
        if (!AutoGameWatcherService.hasUsageAccess(this)) return null
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val now = System.currentTimeMillis()
        val events = usm.queryEvents(now - 8_000L, now)
        val ev = UsageEvents.Event()
        var lastPkg: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(ev)
            if (ev.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                (Build.VERSION.SDK_INT >= 29 && ev.eventType == UsageEvents.Event.ACTIVITY_RESUMED)
            ) {
                lastPkg = ev.packageName
            }
        }
        return lastPkg
    }

    private val poller = object : Runnable {
        override fun run() {
            if (!isRunning || bgExecutor.isShutdown) return
            runCatching {
                bgExecutor.execute {
                    if (!isRunning) return@execute
                    val nowMs = System.currentTimeMillis()
                    val metrics = ShizukuHelper.readOverlayMetrics()
                    val hw = HardwareCollector.collect(this@GameSpaceOverlayService, metrics.cpuStatLine)
                    val bat = BatteryNetworkCollector.collectBattery(this@GameSpaceOverlayService)
                    val zones = CameraSensorCollector.collectThermalZones(bat.temperatureC)
                    val cpuT = zones.firstOrNull { it.type.contains("CPU", true) }?.tempC ?: bat.temperatureC

                    val flip = metrics.pageFlipCount
                    if (flip != null) {
                        val prev = lastFlipCount
                        val dt = nowMs - lastFlipTimeMs
                        if (prev != null && dt in 200L..5000L) {
                            val delta = if (flip >= prev) flip - prev else (0x1_0000_0000L - prev) + flip
                            lastSfFlipFps = ((delta * 1000.0) / dt).toInt().coerceIn(0, 240)
                        }
                        lastFlipCount = flip
                        lastFlipTimeMs = nowMs
                    }

                    val realFps = metrics.latencyFps ?: metrics.timestatsFps ?: lastSfFlipFps ?: metrics.kernelFps
                    currentFpsNum = realFps ?: hw.screenRefreshRateHz
                    currentFpsText = when {
                        realFps != null -> "$realFps"
                        metrics.hasElevatedAccess -> "..."
                        else -> "${hw.screenRefreshRateHz}"
                    }
                    currentFrameMs = metrics.frameTimeMs?.let { String.format("%.1f ms", it) }
                        ?: if (realFps != null && realFps > 0) String.format("%.1f ms", 1000.0 / realFps) else "${hw.screenRefreshRateHz} Hz"

                    currentCpuLoad = hw.cpuLoadPercent
                    currentRamPercent = hw.ramPercent
                    currentBatPercent = bat.percent
                    currentBatTemp = bat.temperatureC
                    currentCpuTemp = cpuT

                    val pkg = metrics.foregroundPackage ?: queryUsageForegroundPkg()
                    if (!pkg.isNullOrEmpty() && !isIgnoredSysPkg(pkg)) {
                        if (pkg != packageName && !isLauncherOrHomePkg(pkg)) {
                            currentPkg = pkg
                            currentGameTitle = runCatching {
                                packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
                            }.getOrDefault(pkg)
                        }

                        val hasCustomTweaks = perfModeLevel > 0 || GameSpaceRestoreManager.hasPendingChanges(this@GameSpaceOverlayService)
                        if (hasCustomTweaks) {
                            if (pkg != packageName && !isLauncherOrHomePkg(pkg)) {
                                if (activeBoostedGamePkg == null || activeBoostedGamePkg == pkg) {
                                    activeBoostedGamePkg = pkg
                                    boostExitMissCount = 0
                                } else {
                                    boostExitMissCount++
                                }
                            } else if (activeBoostedGamePkg != null) {
                                boostExitMissCount++
                            }

                            val exitedToLauncherOrSelf = pkg == packageName || isLauncherOrHomePkg(pkg)
                            if (activeBoostedGamePkg != null && (exitedToLauncherOrSelf || boostExitMissCount >= 2)) {
                                val wasBoostOrUltra = perfModeLevel > 0
                                val restored = GameSpaceRestoreManager.restoreAll(this@GameSpaceOverlayService)
                                GameProfileManager.restoreAfterGame(this@GameSpaceOverlayService)
                                activeBoostedGamePkg = null
                                boostExitMissCount = 0
                                dndActive = ShizukuHelper.isDndActive(this@GameSpaceOverlayService)
                                brightnessLocked = ShizukuHelper.isBrightnessManual(this@GameSpaceOverlayService)
                                rotationLocked = ShizukuHelper.isRotationLocked(this@GameSpaceOverlayService)
                                brightnessPercent = ShizukuHelper.readScreenBrightnessPercent(this@GameSpaceOverlayService)
                                blurDisabled = false
                                fixedPerfActive = false
                                wifiLowLatActive = false
                                syncPaused = false
                                touchBoostActive = false
                                handler.post {
                                    if (isRunning) {
                                        if (wasBoostOrUltra || restored) {
                                            toast("Đã thoát game — Khôi phục cài đặt về ban đầu")
                                        }
                                        if (isPanelOpen) {
                                            if (wasBoostOrUltra) triggerModeTransition(0)
                                            renderActiveTabContent()
                                        } else {
                                            perfModeLevel = 0
                                        }
                                    }
                                }
                            }
                        } else {
                            activeBoostedGamePkg = null
                            boostExitMissCount = 0
                        }
                    }

                    shizukuReady = ShizukuHelper.hasPermission() || ShizukuHelper.hasVerifiedRootAccess()
                    rootVerified = ShizukuHelper.hasVerifiedRootAccess()
                    if (isPanelOpen && rootVerified) {
                        rootState = ShizukuHelper.readRootControlState()
                    }
                    if (isPanelOpen && shizukuReady) {
                        lastDns = ShizukuHelper.readPrivateDns()
                    }

                    handler.post {
                        if (isRunning && isPanelOpen) {
                            updateLiveStatsUi()
                        }
                        if (isRunning) {
                            handler.postDelayed(this, if (isPanelOpen) 500L else 1500L)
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
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        showLeftEdgeHandle()
        if (!bgExecutor.isShutdown) {
            runCatching { bgExecutor.execute { ShizukuHelper.enableTimestats() } }
        }
        handler.post(poller)
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        handler.removeCallbacks(poller)
        bgExecutor.shutdownNow()
        closePanel(restoreHandle = false)
        handleView?.let { runCatching { windowManager?.removeView(it) } }
        handleView = null
        val appCtx = applicationContext
        Thread {
            GameSpaceRestoreManager.restoreAll(appCtx)
        }.start()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun dpf(v: Float): Float = v * resources.displayMetrics.density

    private fun overlayType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun showLeftEdgeHandle() {
        if (handleView != null) return
        val wrapper = FrameLayout(this).apply {
            setPadding(0, dp(12), dp(16), dp(12))
        }
        val pill = View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#00E5FF"), Color.parseColor("#3B82F6"), Color.parseColor("#F43F5E"))
            ).apply {
                cornerRadii = floatArrayOf(0f, 0f, dpf(6f), dpf(6f), dpf(6f), dpf(6f), 0f, 0f)
                alpha = 230
            }
        }
        wrapper.addView(pill, FrameLayout.LayoutParams(dp(5), dp(58), Gravity.START or Gravity.CENTER_VERTICAL))
        wrapper.setOnClickListener { openPanel() }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            x = 0
            y = 0
        }
        handleView = wrapper
        runCatching { windowManager?.addView(wrapper, params) }
    }

    private fun openPanel() {
        if (isPanelOpen || !isRunning) return
        isPanelOpen = true
        handleView?.visibility = View.GONE

        val backdrop = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#7A030712"))
            setOnClickListener { closePanel(restoreHandle = true) }
        }

        val dm = resources.displayMetrics
        val isLandscape = dm.widthPixels > dm.heightPixels
        val panelWidth = if (isLandscape) {
            minOf(dp(376), (dm.widthPixels * 0.50f).toInt())
        } else {
            minOf(dp(336), (dm.widthPixels * 0.85f).toInt())
        }
        val panelMaxHeight = minOf(dp(560), (dm.heightPixels * 0.90f).toInt())

        val outerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
        }

        // Sleek Translucent Quick Dock on left
        val dockContainer = buildQuickDock()
        dockContainerRef = dockContainer
        outerRow.addView(dockContainer, LinearLayout.LayoutParams(dp(48), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            marginEnd = dp(8)
        })

        // Glassmorphic Gradient Main Card (fixed, non-draggable)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#F50C1220"), Color.parseColor("#F5131B2E"), Color.parseColor("#F50B111E"))
            ).apply {
                cornerRadius = dpf(22f)
                setStroke(dp(1), Color.parseColor("#4D00E5FF"))
            }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            isClickable = true
        }
        panelCard = card

        // Stylized Tab Bar with active glowing underline indicator
        val tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#66090D16"))
                cornerRadius = dpf(12f)
                setStroke(1, Color.parseColor("#22FFFFFF"))
            }
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }
        tabButtons.clear()
        tabIndicators.clear()
        val tabTitles = listOf("Công cụ", "Tối ưu", "Trò chơi")
        tabTitles.forEachIndexed { idx, title ->
            val tabCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setOnClickListener {
                    activeTab = idx
                    updateTabButtonsUi()
                    renderActiveTabContent()
                }
            }
            val tv = TextView(this).apply {
                text = title
                textSize = 12.5f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(6), dp(4), dp(4))
            }
            val bar = View(this)
            tabButtons.add(tv)
            tabIndicators.add(bar)
            tabCol.addView(tv)
            tabCol.addView(bar, LinearLayout.LayoutParams(dp(22), dp(2)).apply { bottomMargin = dp(2) })
            tabBar.addView(tabCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        card.addView(tabBar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val contentCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, dp(2))
        }
        tabContentContainer = contentCol
        scroll.addView(contentCol)
        card.addView(scroll, LinearLayout.LayoutParams(panelWidth, panelMaxHeight - dp(62)))

        outerRow.addView(card)

        val rowParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.START or Gravity.CENTER_VERTICAL
        ).apply { marginStart = dp(10) }
        backdrop.addView(outerRow, rowParams)

        val flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            (if (keepScreenOn) WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON else 0)
        val bgParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType(),
            flags,
            PixelFormat.TRANSLUCENT
        )
        backdropView = backdrop
        runCatching { windowManager?.addView(backdrop, bgParams) }

        updateTabButtonsUi()
        renderActiveTabContent()
        startModeAmbientPulse()

        if (!bgExecutor.isShutdown) {
            runCatching {
                bgExecutor.execute {
                    dndActive = ShizukuHelper.isDndActive(this@GameSpaceOverlayService)
                    brightnessLocked = ShizukuHelper.isBrightnessManual(this@GameSpaceOverlayService)
                    rotationLocked = ShizukuHelper.isRotationLocked(this@GameSpaceOverlayService)
                    brightnessPercent = ShizukuHelper.readScreenBrightnessPercent(this@GameSpaceOverlayService)
                    shizukuReady = ShizukuHelper.hasPermission() || ShizukuHelper.hasVerifiedRootAccess()
                    rootVerified = ShizukuHelper.hasVerifiedRootAccess(forceRecheck = true)
                    if (rootVerified) rootState = ShizukuHelper.readRootControlState()
                    if (shizukuReady) lastDns = ShizukuHelper.readPrivateDns()
                    handler.post {
                        if (isPanelOpen && isRunning) renderActiveTabContent()
                    }
                }
            }
        }
    }

    private fun closePanel(restoreHandle: Boolean = true) {
        if (!isPanelOpen) return
        isPanelOpen = false
        modeSweepAnimator?.cancel()
        modeSweepAnimator = null
        modePulseAnimator?.cancel()
        modePulseAnimator = null
        isModeAnimating = false
        backdropView?.let { runCatching { windowManager?.removeView(it) } }
        backdropView = null
        panelCard = null
        dockContainerRef = null
        heroBoxRef = null
        tvHeaderTime = null
        tvHeaderBat = null
        fpsGaugeView = null
        tvHeroCpu = null
        pbHeroCpu = null
        tvHeroRam = null
        pbHeroRam = null
        btnBalanced = null
        btnBoost = null
        btnUltra = null
        tabContentContainer = null
        if (restoreHandle) {
            handleView?.visibility = View.VISIBLE
        }
    }

    private fun buildQuickDock(): LinearLayout {
        val suite = GameSuitePrefs.load(this)
        val pm = packageManager
        val games = suite.gamePackages.take(4)

        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#EB131C2E"), Color.parseColor("#EB0A0F1A"))
            ).apply {
                cornerRadius = dpf(20f)
                setStroke(1, Color.parseColor("#3800E5FF"))
            }
            setPadding(dp(6), dp(8), dp(6), dp(8))
        }

        games.forEach { pkg ->
            val icon = runCatching { pm.getApplicationIcon(pkg) }.getOrNull()
            if (icon != null) {
                val frame = FrameLayout(this).apply {
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#22FFFFFF"))
                        cornerRadius = dpf(11f)
                    }
                    setPadding(dp(3), dp(3), dp(3), dp(3))
                    setOnClickListener { launchGameWithProfile(pkg) }
                }
                val iv = ImageView(this).apply { setImageDrawable(icon) }
                frame.addView(iv, FrameLayout.LayoutParams(dp(30), dp(30)))
                dock.addView(frame, LinearLayout.LayoutParams(dp(36), dp(36)).apply { bottomMargin = dp(7) })
            }
        }

        val homeBtn = TextView(this).apply {
            text = "⌂"
            textSize = 16f
            setTextColor(Color.parseColor("#00E5FF"))
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#2600E5FF"))
                cornerRadius = dpf(11f)
                setStroke(1, Color.parseColor("#4D00E5FF"))
            }
            setOnClickListener {
                closePanel(restoreHandle = true)
                startActivity(Intent(this@GameSpaceOverlayService, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        dock.addView(homeBtn, LinearLayout.LayoutParams(dp(36), dp(36)))
        return dock
    }

    private fun modeAccentHex(): String = when (perfModeLevel) {
        1 -> "#FB7185"
        2 -> if (rootVerified) "#C084FC" else "#00E5FF"
        else -> "#00E5FF"
    }

    private fun updateTabButtonsUi() {
        val accentHex = modeAccentHex()
        val tabSelBg = when (perfModeLevel) {
            1 -> "#38121B"
            2 -> if (rootVerified) "#2E1247" else "#1E293B"
            else -> "#1E293B"
        }
        tabButtons.forEachIndexed { idx, tv ->
            val selected = idx == activeTab
            tv.setTextColor(if (selected) Color.parseColor(accentHex) else Color.parseColor("#94A3B8"))
            tv.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
            val parentCol = tv.parent as? LinearLayout
            parentCol?.background = GradientDrawable().apply {
                setColor(if (selected) Color.parseColor(tabSelBg) else Color.TRANSPARENT)
                cornerRadius = dpf(9f)
            }
            tabIndicators.getOrNull(idx)?.background = GradientDrawable().apply {
                setColor(if (selected) Color.parseColor(accentHex) else Color.TRANSPARENT)
                cornerRadius = dpf(2f)
            }
        }
    }

    private fun renderActiveTabContent() {
        val container = tabContentContainer ?: return
        container.removeAllViews()
        if (showTouchTestPad) {
            buildTouchTestPad(container)
            applyModeThemeUi(currentGlowPhase)
            updateLiveStatsUi()
            return
        }
        when (activeTab) {
            0 -> buildToolsTab(container)
            1 -> buildOptimizeTab(container)
            2 -> buildGamesTab(container)
        }
        applyModeThemeUi(currentGlowPhase)
        updateTabButtonsUi()
        updateLiveStatsUi()
    }

    private fun buildTouchTestPad(root: LinearLayout) {
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        header.addView(
            TextView(this).apply {
                text = "Đo Touch Sampling Rate [Chuẩn]"
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#00E5FF"))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        )
        header.addView(
            TextView(this).apply {
                text = "✕ Quay lại"
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#F8FAFC"))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#334155"))
                    cornerRadius = dpf(8f)
                }
                setPadding(dp(10), dp(5), dp(10), dp(5))
                setOnClickListener {
                    showTouchTestPad = false
                    renderActiveTabContent()
                }
            }
        )
        root.addView(header)

        val readout = TextView(this).apply {
            text = "Hiện tại: $touchTestHz Hz  •  Đỉnh: $touchTestPeakHz Hz"
            textSize = 13f
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor("#10B981"))
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(8))
        }
        root.addView(readout)

        val pad = TextView(this).apply {
            text = "Vuốt ngón tay liên tục trong vùng này\nđể đo tốc độ lấy mẫu cảm ứng thực tế (Hz)"
            textSize = 11.5f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#990F172A"))
                cornerRadius = dpf(16f)
                setStroke(dp(1), Color.parseColor("#6600E5FF"))
            }
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setOnTouchListener { v, event ->
                v.parent?.requestDisallowInterceptTouchEvent(true)
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        touchPrevNs = event.eventTime * 1_000_000L
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val hCount = event.historySize
                        for (h in 0 until hCount) {
                            val tNs = event.getHistoricalEventTime(h) * 1_000_000L
                            val dtNs = tNs - touchPrevNs
                            if (dtNs in 1_000_000L..120_000_000L) {
                                val inst = (1_000_000_000.0 / dtNs).toInt().coerceIn(30, 1000)
                                touchTestHz = ((touchTestHz * 3) + inst) / 4
                                if (touchTestHz > touchTestPeakHz) touchTestPeakHz = touchTestHz
                            }
                            touchPrevNs = tNs
                        }
                        val nowNs = event.eventTime * 1_000_000L
                        val dtNs = nowNs - touchPrevNs
                        if (dtNs in 1_000_000L..120_000_000L) {
                            val inst = (1_000_000_000.0 / dtNs).toInt().coerceIn(30, 1000)
                            touchTestHz = if (touchTestHz == 0) inst else ((touchTestHz * 3) + inst) / 4
                            if (touchTestHz > touchTestPeakHz) touchTestPeakHz = touchTestHz
                        }
                        touchPrevNs = nowNs
                        readout.text = "Hiện tại: $touchTestHz Hz  •  Đỉnh: $touchTestPeakHz Hz"
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                    }
                }
                true
            }
        }
        root.addView(pad, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(220)).apply { bottomMargin = dp(8) })

        val resetBtn = TextView(this).apply {
            text = "Đặt lại đỉnh (Reset Peak)"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#CBD5E1"))
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1E293B"))
                cornerRadius = dpf(10f)
            }
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setOnClickListener {
                touchTestHz = 0
                touchTestPeakHz = 0
                readout.text = "Hiện tại: 0 Hz  •  Đỉnh: 0 Hz"
            }
        }
        root.addView(resetBtn)
    }

    private fun buildToolsTab(root: LinearLayout) {
        // Top Header Strip
        val topInfo = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), dp(6))
        }
        val tTime = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.parseColor("#94A3B8"))
            typeface = Typeface.MONOSPACE
        }
        val tTitle = TextView(this).apply {
            text = currentGameTitle
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#F8FAFC"))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            setPadding(dp(8), 0, dp(8), 0)
        }
        val tBat = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.parseColor("#10B981"))
            typeface = Typeface.MONOSPACE
        }
        tvHeaderTime = tTime
        tvHeaderBat = tBat
        topInfo.addView(tTime)
        topInfo.addView(tTitle, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        topInfo.addView(tBat)
        root.addView(topInfo)

        // Hero Glass Card: CPU | Canvas FPS Arc Gauge | RAM
        val heroBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#99161E2E"), Color.parseColor("#CC1E293B"), Color.parseColor("#99161E2E"))
            ).apply {
                cornerRadius = dpf(16f)
                setStroke(1, Color.parseColor("#30FFFFFF"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        heroBoxRef = heroBox

        val cpuCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val tCpu = TextView(this).apply {
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#F1F5F9"))
            maxLines = 1
        }
        val pCpu = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progressDrawable.setColorFilter(Color.parseColor("#F59E0B"), android.graphics.PorterDuff.Mode.SRC_IN)
        }
        tvHeroCpu = tCpu
        pbHeroCpu = pCpu
        cpuCol.addView(tCpu)
        cpuCol.addView(pCpu, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(6)).apply { topMargin = dp(5) })

        val gauge = FpsGaugeView(this)
        fpsGaugeView = gauge

        val ramCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val tRam = TextView(this).apply {
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#F1F5F9"))
            gravity = Gravity.END
            maxLines = 1
        }
        val pRam = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progressDrawable.setColorFilter(Color.parseColor("#10B981"), android.graphics.PorterDuff.Mode.SRC_IN)
        }
        tvHeroRam = tRam
        pbHeroRam = pRam
        ramCol.addView(tRam)
        ramCol.addView(pRam, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(6)).apply { topMargin = dp(5) })

        heroBox.addView(cpuCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        heroBox.addView(gauge, LinearLayout.LayoutParams(dp(78), dp(74)).apply {
            marginStart = dp(8)
            marginEnd = dp(8)
        })
        heroBox.addView(ramCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(heroBox, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(8)
        })

        // Mode Switch: Cân bằng | Boost [Shizuku] | Ultra [Root 🔒]
        val modeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#800F172A"))
                cornerRadius = dpf(12f)
                setStroke(1, Color.parseColor("#26FFFFFF"))
            }
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        val bBal = TextView(this).apply {
            text = "Cân bằng"
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(4), dp(7), dp(4), dp(7))
            setOnClickListener {
                triggerModeTransition(0)
                if (bgExecutor.isShutdown) return@setOnClickListener
                bgExecutor.execute {
                    GameSpaceRestoreManager.restoreAll(this@GameSpaceOverlayService)
                    GameProfileManager.restoreAfterGame(this@GameSpaceOverlayService)
                    activeBoostedGamePkg = null
                    boostExitMissCount = 0
                    dndActive = ShizukuHelper.isDndActive(this@GameSpaceOverlayService)
                    brightnessLocked = ShizukuHelper.isBrightnessManual(this@GameSpaceOverlayService)
                    rotationLocked = ShizukuHelper.isRotationLocked(this@GameSpaceOverlayService)
                    brightnessPercent = ShizukuHelper.readScreenBrightnessPercent(this@GameSpaceOverlayService)
                    blurDisabled = false
                    fixedPerfActive = false
                    wifiLowLatActive = false
                    syncPaused = false
                    touchBoostActive = false
                    if (shizukuReady) lastDns = ShizukuHelper.readPrivateDns()
                    if (rootVerified) rootState = ShizukuHelper.readRootControlState()
                    handler.post { toast("Đã chuyển Cân bằng & khôi phục cài đặt gốc") }
                }
            }
        }
        val bBoost = TextView(this).apply {
            text = "Boost ⚡"
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(4), dp(7), dp(4), dp(7))
            setOnClickListener {
                if (!shizukuReady) {
                    toast("Chế độ Boost cần Shizuku hoặc Root")
                    return@setOnClickListener
                }
                triggerModeTransition(1)
                runShizukuAction("Boost [Shizuku]: Performance + 120Hz + Wi-Fi LL!") {
                    val targetPkg = currentPkg.takeIf { it.isNotEmpty() && !isLauncherOrHomePkg(it) && it != packageName }
                    GameSpaceRestoreManager.markChanged(
                        this@GameSpaceOverlayService,
                        "changedFixedPerf",
                        "changedWifiLl",
                        "changedBlurs",
                        "changedRefreshRate",
                        gamePkg = targetPkg
                    )
                    if (targetPkg != null) activeBoostedGamePkg = targetPkg
                    if (targetPkg != null) ShizukuHelper.setGameMode(targetPkg, "performance")
                    ShizukuHelper.setFixedPerformanceMode(true)
                    ShizukuHelper.setWifiLowLatency(true)
                    ShizukuHelper.setDisableWindowBlurs(true)
                    ShizukuHelper.setPeakRefreshRate(120)
                    ShizukuHelper.trimBackgroundApps()
                    fixedPerfActive = true
                    wifiLowLatActive = true
                    blurDisabled = true
                }
            }
        }
        val bUltra = TextView(this).apply {
            text = if (rootVerified) "Ultra 🔥" else "Ultra 🔒"
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(4), dp(7), dp(4), dp(7))
            setOnClickListener {
                if (!rootVerified) {
                    toast("Ultra Boost tạm khóa — Yêu cầu quyền Root (su uid=0)")
                    return@setOnClickListener
                }
                triggerModeTransition(2)
                runRootAction {
                    val targetPkg = currentPkg.takeIf { it.isNotEmpty() && !isLauncherOrHomePkg(it) && it != packageName }
                    GameSpaceRestoreManager.markChanged(
                        this@GameSpaceOverlayService,
                        "changedFixedPerf",
                        "changedWifiLl",
                        "changedBlurs",
                        "changedRefreshRate",
                        "changedRootCpu",
                        "changedRootGpu",
                        "changedRootIo",
                        "changedRootTcp",
                        gamePkg = targetPkg
                    )
                    if (targetPkg != null) activeBoostedGamePkg = targetPkg
                    if (targetPkg != null) ShizukuHelper.setGameMode(targetPkg, "performance")
                    ShizukuHelper.setFixedPerformanceMode(true)
                    ShizukuHelper.setWifiLowLatency(true)
                    ShizukuHelper.setDisableWindowBlurs(true)
                    ShizukuHelper.setPeakRefreshRate(120)
                    ShizukuHelper.trimBackgroundApps()
                    ShizukuHelper.setRootCpuGovernor("performance")
                    ShizukuHelper.setRootMaxFreqPercent(100)
                    ShizukuHelper.setRootGpuBoost(true)
                    ShizukuHelper.setRootIoScheduler("none")
                    ShizukuHelper.setRootTcpCongestion("bbr")
                    ShizukuHelper.setRootDropCaches()
                    fixedPerfActive = true
                    wifiLowLatActive = true
                    blurDisabled = true
                    "Ultra Boost [Root]: Max CPU/GPU + BBR + 120Hz!"
                }
            }
        }
        btnBalanced = bBal
        btnBoost = bBoost
        btnUltra = bUltra
        modeRow.addView(bBal, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        modeRow.addView(bBoost, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        modeRow.addView(bUltra, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(modeRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(3)
        })
        root.addView(TextView(this).apply {
            text = "Cân bằng • Boost [Shizuku] • Ultra [${if (rootVerified) "Root OK" else "Root 🔒"}]"
            textSize = 9.5f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, 0, 0, dp(7))
        })
        updateModeButtonsUi()

        // 2x2 Bento Feature Tiles
        val hudCfg = FloatingHudPrefs.load(this)
        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(
            makeToolTile("Cửa sổ nổi HUD", if (FloatingMonitorService.isRunning) "Đang hiển thị" else "Đang tắt", FloatingMonitorService.isRunning, "HUD") {
                if (FloatingMonitorService.isRunning) stopService(Intent(this, FloatingMonitorService::class.java))
                else startService(Intent(this, FloatingMonitorService::class.java))
                handler.postDelayed({ renderActiveTabContent() }, 200L)
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        )
        row1.addView(
            makeToolTile("Tâm ngắm ảo", if (hudCfg.crosshairEnabled) "Bật (${hudCfg.crosshairStyle})" else "Đang tắt", hudCfg.crosshairEnabled, "HUD") {
                val cur = FloatingHudPrefs.load(this)
                FloatingHudPrefs.save(this, cur.copy(crosshairEnabled = !cur.crosshairEnabled))
                if (!FloatingMonitorService.isRunning) startService(Intent(this, FloatingMonitorService::class.java))
                renderActiveTabContent()
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(row1, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })

        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row2.addView(
            makeToolTile("Ghi log FPS", if (GameSessionManager.isRecording) "Đang ghi ●" else "Thủ công", GameSessionManager.isRecording, "Log") {
                if (GameSessionManager.isRecording) {
                    val saved = GameSessionManager.stopAndSave(this)
                    toast(if (saved != null) "Đã lưu: Avg ${String.format("%.1f", saved.avgFps)} FPS" else "Đã dừng ghi")
                } else {
                    if (!FloatingMonitorService.isRunning) startService(Intent(this, FloatingMonitorService::class.java))
                    GameSessionManager.startRecording(currentBatPercent, currentPkg, currentGameTitle)
                    toast("Bắt đầu ghi log phiên game...")
                }
                renderActiveTabContent()
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        )
        row2.addView(
            makeToolTile("Chống làm phiền", if (dndActive) "Đang chặn DND" else "Tắt thông báo", dndActive, "Chuẩn") {
                val next = !dndActive
                if (bgExecutor.isShutdown) return@makeToolTile
                bgExecutor.execute {
                    GameSpaceRestoreManager.ensureBaselineCaptured(this@GameSpaceOverlayService)
                    val res = ShizukuHelper.setDndStandardOrElevated(this@GameSpaceOverlayService, next)
                    if (res == 1) GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedDnd")
                    handler.post {
                        when (res) {
                            1 -> {
                                dndActive = next
                                toast(if (next) "Đã bật Chống làm phiền (DND)" else "Đã tắt DND")
                                renderActiveTabContent()
                            }
                            -1 -> {
                                closePanel(restoreHandle = true)
                                toast("Vui lòng cấp quyền Không làm phiền cho InfoDev")
                                runCatching {
                                    startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            }
                            else -> toast("Thiết bị không hỗ trợ")
                        }
                    }
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(row2, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) })

        // Brightness Quick Bar [Chuẩn]
        val brightCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#B3161E2E"))
                cornerRadius = dpf(12f)
                setStroke(1, Color.parseColor("#20FFFFFF"))
            }
            setPadding(dp(10), dp(7), dp(10), dp(6))
        }
        val brightTop = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val tvBrightVal = TextView(this).apply {
            text = "Độ sáng: $brightnessPercent% [Chuẩn]"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#F1F5F9"))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        brightTop.addView(tvBrightVal, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) })
        brightTop.addView(TextView(this).apply {
            text = if (brightnessLocked) "Khóa sáng ✓" else "Khóa sáng"
            textSize = 10f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(if (brightnessLocked) "#10B981" else "#94A3B8"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor(if (brightnessLocked) "#14332B" else "#0F172A"))
                cornerRadius = dpf(8f)
                setStroke(1, Color.parseColor(if (brightnessLocked) "#8010B981" else "#26FFFFFF"))
            }
            setPadding(dp(7), dp(3), dp(7), dp(3))
            maxLines = 1
            setOnClickListener {
                val next = !brightnessLocked
                if (bgExecutor.isShutdown) return@setOnClickListener
                bgExecutor.execute {
                    GameSpaceRestoreManager.ensureBaselineCaptured(this@GameSpaceOverlayService)
                    val res = ShizukuHelper.setBrightnessManualStandardOrElevated(this@GameSpaceOverlayService, next)
                    if (res == 1) GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedBright")
                    handler.post {
                        when (res) {
                            1 -> {
                                brightnessLocked = next
                                toast(if (next) "Đã khóa sáng thủ công" else "Đã bật sáng tự động")
                                renderActiveTabContent()
                            }
                            -1 -> {
                                closePanel(restoreHandle = true)
                                toast("Vui lòng bật Sửa đổi cài đặt hệ thống cho InfoDev")
                                runCatching {
                                    startActivity(
                                        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName"))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        })
        brightCard.addView(brightTop)

        val seek = SeekBar(this).apply {
            max = 100
            progress = brightnessPercent.coerceIn(5, 100)
            progressDrawable.setColorFilter(Color.parseColor("#00E5FF"), android.graphics.PorterDuff.Mode.SRC_IN)
            thumb.setColorFilter(Color.parseColor("#00E5FF"), android.graphics.PorterDuff.Mode.SRC_IN)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    val pct = progress.coerceIn(5, 100)
                    brightnessPercent = pct
                    tvBrightVal.text = "Độ sáng: $pct% [Chuẩn]"
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}

                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    val pct = brightnessPercent.coerceIn(5, 100)
                    if (bgExecutor.isShutdown) return
                    bgExecutor.execute {
                        GameSpaceRestoreManager.ensureBaselineCaptured(this@GameSpaceOverlayService)
                        val res = ShizukuHelper.setScreenBrightnessPercentStandardOrElevated(this@GameSpaceOverlayService, pct)
                        if (res == 1) GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedBright")
                        handler.post {
                            if (res == 1) {
                                brightnessLocked = true
                            } else if (res == -1) {
                                closePanel(restoreHandle = true)
                                toast("Vui lòng bật Sửa đổi cài đặt hệ thống cho InfoDev")
                                runCatching {
                                    startActivity(
                                        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName"))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                        }
                    }
                }
            })
        }
        brightCard.addView(seek, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(2) })
        root.addView(brightCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })

        // Bottom 4-Action Quick Bar
        val bottomRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        bottomRow.addView(makeQuickAction("Đo Touch Hz\n[Chuẩn]", false) {
            showTouchTestPad = true
            renderActiveTabContent()
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(4) })

        bottomRow.addView(makeQuickAction("Chụp MH\n[Shizuku]", false) {
            closePanel(restoreHandle = true)
            handler.postDelayed({
                if (!bgExecutor.isShutdown) {
                    bgExecutor.execute {
                        val saved = ShizukuHelper.takeScreenshot()
                        handler.post { toast(if (saved != null) "Đã lưu ảnh: $saved" else "Cần Shizuku/Root để chụp MH") }
                    }
                }
            }, 250L)
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(4) })

        bottomRow.addView(makeQuickAction("Giữ sáng\n[Chuẩn]", keepScreenOn) {
            keepScreenOn = !keepScreenOn
            backdropView?.let { bd ->
                val lp = bd.layoutParams as WindowManager.LayoutParams
                lp.flags = if (keepScreenOn) {
                    lp.flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                } else {
                    lp.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON.inv()
                }
                runCatching { windowManager?.updateViewLayout(bd, lp) }
            }
            toast(if (keepScreenOn) "Đã bật giữ sáng màn hình" else "Đã tắt giữ sáng màn hình")
            renderActiveTabContent()
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(4) })

        bottomRow.addView(makeQuickAction("Khóa HUD\n[HUD]", hudCfg.locked) {
            val cur = FloatingHudPrefs.load(this)
            val next = !cur.locked
            FloatingHudPrefs.save(this, cur.copy(locked = next))
            toast(if (next) "Đã khóa vị trí HUD" else "Đã mở khóa vị trí HUD")
            renderActiveTabContent()
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        root.addView(bottomRow)
    }

    private fun buildOptimizeTab(root: LinearLayout) {
        // Section 0: Standard Android Optimizations (NO Shizuku / Root required)
        root.addView(makeSectionHeader("TỐI ƯU CHUẨN (KHÔNG SHIZUKU)", "Sẵn sàng ✓", "#10B981"))

        val stdRow1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        stdRow1.addView(
            makeToolTile(
                "Tập trung 1 chạm",
                "DND + Khóa sáng + Xoay",
                dndActive && brightnessLocked && rotationLocked,
                "Chuẩn"
            ) {
                if (bgExecutor.isShutdown) return@makeToolTile
                bgExecutor.execute {
                    GameSpaceRestoreManager.ensureBaselineCaptured(this@GameSpaceOverlayService)
                    val r1 = ShizukuHelper.setDndStandardOrElevated(this@GameSpaceOverlayService, true)
                    val r2 = ShizukuHelper.setBrightnessManualStandardOrElevated(this@GameSpaceOverlayService, true)
                    val r3 = ShizukuHelper.setLockRotationStandardOrElevated(this@GameSpaceOverlayService, true)
                    if (r1 == 1) GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedDnd")
                    if (r2 == 1) GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedBright")
                    if (r3 == 1) GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedRot")
                    handler.post {
                        if (r1 == 1) dndActive = true
                        if (r2 == 1) brightnessLocked = true
                        if (r3 == 1) rotationLocked = true
                        if (r1 == -1) {
                            closePanel(restoreHandle = true)
                            toast("Vui lòng cấp quyền Không làm phiền (DND) cho InfoDev")
                            runCatching {
                                startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        } else if (r2 == -1 || r3 == -1) {
                            closePanel(restoreHandle = true)
                            toast("Vui lòng bật Sửa đổi cài đặt hệ thống cho InfoDev")
                            runCatching {
                                startActivity(
                                    Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        } else {
                            toast("Đã bật Tập trung: DND + Khóa sáng + Khóa xoay!")
                            renderActiveTabContent()
                        }
                    }
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        )
        stdRow1.addView(
            makeToolTile("Khóa xoay MH", if (rotationLocked) "Đang khóa xoay" else "Cố định hướng", rotationLocked, "Chuẩn") {
                val next = !rotationLocked
                if (bgExecutor.isShutdown) return@makeToolTile
                bgExecutor.execute {
                    GameSpaceRestoreManager.ensureBaselineCaptured(this@GameSpaceOverlayService)
                    val res = ShizukuHelper.setLockRotationStandardOrElevated(this@GameSpaceOverlayService, next)
                    if (res == 1) GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedRot")
                    handler.post {
                        when (res) {
                            1 -> {
                                rotationLocked = next
                                toast(if (next) "Đã khóa xoay màn hình" else "Đã mở tự động xoay")
                                renderActiveTabContent()
                            }
                            -1 -> {
                                closePanel(restoreHandle = true)
                                toast("Vui lòng bật Sửa đổi cài đặt hệ thống cho InfoDev")
                                runCatching {
                                    startActivity(
                                        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName"))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(stdRow1, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })

        val stdRow2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        stdRow2.addView(
            makeToolTile(
                "Ping & Loss",
                if (inlinePingRunning) "Đang đo 10 gói..." else inlinePingText,
                false,
                "Chuẩn"
            ) {
                if (inlinePingRunning || bgExecutor.isShutdown) return@makeToolTile
                inlinePingRunning = true
                renderActiveTabContent()
                bgExecutor.execute {
                    val p = ShizukuHelper.measureTcpPing("1.1.1.1", "Cloudflare", 53, 10)
                    handler.post {
                        inlinePingRunning = false
                        inlinePingText = if (p.avgMs >= 0) "${p.avgMs}ms • Loss ${p.lossPercent}%" else "Timeout (100% loss)"
                        renderActiveTabContent()
                    }
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        )
        stdRow2.addView(
            makeToolTile(
                "Tốc độ Đọc I/O",
                if (inlineIoRunning) "Đang test I/O..." else inlineIoText,
                false,
                "Chuẩn"
            ) {
                if (inlineIoRunning || bgExecutor.isShutdown) return@makeToolTile
                inlineIoRunning = true
                renderActiveTabContent()
                bgExecutor.execute {
                    val mbps = ShizukuHelper.measureStorageReadMbps(this@GameSpaceOverlayService)
                    handler.post {
                        inlineIoRunning = false
                        inlineIoText = String.format("%.0f MB/s", mbps)
                        renderActiveTabContent()
                    }
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(stdRow2, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })

        val stdRow3 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        stdRow3.addView(
            makeToolTile(
                "Đo Touch Rate",
                if (touchTestPeakHz > 0) "Đỉnh: $touchTestPeakHz Hz" else "Chạm để test Hz",
                false,
                "Chuẩn"
            ) {
                showTouchTestPad = true
                renderActiveTabContent()
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        )
        stdRow3.addView(
            makeToolTile("Khóa sáng", if (brightnessLocked) "Sáng thủ công ✓" else "Tắt tự động sáng", brightnessLocked, "Chuẩn") {
                val next = !brightnessLocked
                if (bgExecutor.isShutdown) return@makeToolTile
                bgExecutor.execute {
                    GameSpaceRestoreManager.ensureBaselineCaptured(this@GameSpaceOverlayService)
                    val res = ShizukuHelper.setBrightnessManualStandardOrElevated(this@GameSpaceOverlayService, next)
                    if (res == 1) GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedBright")
                    handler.post {
                        if (res == 1) {
                            brightnessLocked = next
                            toast(if (next) "Đã khóa sáng thủ công" else "Đã bật sáng tự động")
                            renderActiveTabContent()
                        } else if (res == -1) {
                            closePanel(restoreHandle = true)
                            toast("Vui lòng bật Sửa đổi cài đặt hệ thống cho InfoDev")
                            runCatching {
                                startActivity(
                                    Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    }
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(stdRow3, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })

        // Section 1: Shizuku Comprehensive Optimizations
        root.addView(makeSectionHeader("TỐI ƯU QUA SHIZUKU", if (shizukuReady) "Sẵn sàng ✓" else "Cần Shizuku", "#00E5FF"))

        val rowA = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        rowA.addView(
            makeToolTile("Dọn RAM & Cache", "Xóa app ngầm", false, "Shizuku") {
                runShizukuAction("Đã dọn RAM & Trim Cache") {
                    ShizukuHelper.trimBackgroundApps()
                    ShizukuHelper.trimDeviceCaches()
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        )
        rowA.addView(
            makeToolTile("DNS 1.1.1.1", "Hiện tại: $lastDns", lastDns.contains("one.one", true), "Shizuku") {
                val toCf = !lastDns.contains("one.one", true)
                runShizukuAction(if (toCf) "Đã đặt DNS 1.1.1.1" else "Đã đặt DNS Tự động") {
                    GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedDns")
                    if (toCf) ShizukuHelper.setPrivateDns("hostname", "one.one.one.one")
                    else ShizukuHelper.setPrivateDns("opportunistic")
                    lastDns = ShizukuHelper.readPrivateDns()
                    handler.post { renderActiveTabContent() }
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(rowA, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })

        val rowB = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        rowB.addView(
            makeToolTile("Fixed Perf Mode", if (fixedPerfActive) "Đang bật" else "Giữ xung cao", fixedPerfActive, "Shizuku") {
                val next = !fixedPerfActive
                runShizukuAction(if (next) "Đã bật Fixed Performance Mode" else "Đã tắt Fixed Perf Mode") {
                    GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedFixedPerf")
                    if (ShizukuHelper.setFixedPerformanceMode(next)) {
                        fixedPerfActive = next
                        handler.post { renderActiveTabContent() }
                    }
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        )
        rowB.addView(
            makeToolTile("Wi-Fi Low Latency", if (wifiLowLatActive) "Đang bật" else "Giảm jitter ping", wifiLowLatActive, "Shizuku") {
                val next = !wifiLowLatActive
                runShizukuAction(if (next) "Đã bật Wi-Fi Low-Latency" else "Đã tắt Wi-Fi Low-Latency") {
                    GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedWifiLl")
                    if (ShizukuHelper.setWifiLowLatency(next)) {
                        wifiLowLatActive = next
                        handler.post { renderActiveTabContent() }
                    }
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(rowB, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })

        val rowC = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        rowC.addView(
            makeToolTile("Tắt Blur nền UI", if (blurDisabled) "Đang tắt Blur" else "Nhẹ GPU hơn", blurDisabled, "Shizuku") {
                val next = !blurDisabled
                runShizukuAction(if (next) "Đã tắt Window Blur" else "Đã bật lại Window Blur") {
                    GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedBlurs")
                    if (ShizukuHelper.setDisableWindowBlurs(next)) {
                        blurDisabled = next
                        handler.post { renderActiveTabContent() }
                    }
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        )
        rowC.addView(
            makeToolTile("Tạm dừng Sync", if (syncPaused) "Đang tạm dừng" else "Chặn đồng bộ", syncPaused, "Shizuku") {
                val next = !syncPaused
                runShizukuAction(if (next) "Đã tạm dừng Auto-Sync" else "Đã bật lại Auto-Sync") {
                    GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedAutoSync")
                    if (ShizukuHelper.setAutoSyncEnabled(!next)) {
                        syncPaused = next
                        handler.post { renderActiveTabContent() }
                    }
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(rowC, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })

        val rowD = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        rowD.addView(
            makeToolTile("Chạm & Chống vuốt", if (touchBoostActive) "Đang bật" else "Giảm vuốt nhầm", touchBoostActive, "Shizuku") {
                val next = !touchBoostActive
                runShizukuAction(if (next) "Đã bật Touch Boost & Chống vuốt cạnh" else "Đã khôi phục mặc định") {
                    GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedTouch")
                    if (ShizukuHelper.setTouchAndEdgeProtection(next)) {
                        touchBoostActive = next
                        handler.post { renderActiveTabContent() }
                    }
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        )
        rowD.addView(
            makeToolTile("Kịch bản Mát máy", "60Hz + Tắt Blur + DND", false, "Shizuku") {
                runShizukuAction("Đã kích hoạt kịch bản Mát máy!") {
                    GameSpaceRestoreManager.markChanged(
                        this@GameSpaceOverlayService,
                        "changedRefreshRate",
                        "changedFixedPerf",
                        "changedBlurs",
                        "changedDnd"
                    )
                    ShizukuHelper.setPeakRefreshRate(60)
                    ShizukuHelper.setFixedPerformanceMode(false)
                    ShizukuHelper.setDisableWindowBlurs(true)
                    ShizukuHelper.setDndStandardOrElevated(this@GameSpaceOverlayService, true)
                    ShizukuHelper.trimBackgroundApps()
                    blurDisabled = true
                    fixedPerfActive = false
                    dndActive = true
                    handler.post { renderActiveTabContent() }
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(rowD, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) })

        // Render Downscale [Shizuku]
        root.addView(makeMiniLabel("Độ phân giải Render (Downscale) [Shizuku]"))
        val dsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(1.0f to "100%", 0.85f to "85%", 0.70f to "70%", 0.60f to "60%").forEachIndexed { idx, (ratio, lbl) ->
            dsRow.addView(makeQuickAction(lbl, false) {
                if (currentPkg.isEmpty()) toast("Chưa xác định được game đang chạy")
                else runShizukuAction("Render $lbl cho $currentGameTitle") {
                    GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, gamePkg = currentPkg)
                    ShizukuHelper.applyGameGraphicsConfig(currentPkg, ratio)
                }
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { if (idx < 3) marginEnd = dp(4) })
        }
        root.addView(dsRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) })

        // Refresh Rate [Shizuku]
        root.addView(makeMiniLabel("Tần số quét & Driver/Shader [Shizuku]"))
        val hzRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(60 to "60Hz", 90 to "90Hz", 120 to "120Hz", 0 to "Auto").forEachIndexed { idx, (hz, lbl) ->
            hzRow.addView(makeQuickAction(lbl, false) {
                runShizukuAction("Tần số quét: $lbl") {
                    GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedRefreshRate")
                    ShizukuHelper.setPeakRefreshRate(hz)
                }
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { if (idx < 3) marginEnd = dp(4) })
        }
        root.addView(hzRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })

        val drvRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        drvRow.addView(makeQuickAction("Driver ANGLE", false) {
            if (currentPkg.isEmpty()) toast("Chưa nhận diện game")
            else runShizukuAction("Đã đặt ANGLE Driver cho $currentGameTitle") {
                GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedDriver")
                ShizukuHelper.setGameDriverMode(currentPkg, "angle")
            }
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(4) })
        drvRow.addView(makeQuickAction("Driver Gốc", false) {
            if (currentPkg.isEmpty()) toast("Chưa nhận diện game")
            else runShizukuAction("Đã khôi phục Driver mặc định") { ShizukuHelper.setGameDriverMode(currentPkg, "default") }
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(4) })
        drvRow.addView(makeQuickAction("Compile AOT", false) {
            if (currentPkg.isEmpty()) toast("Chưa nhận diện game")
            else runShizukuAction("Đã biên dịch AOT Everything!") { ShizukuHelper.compileGameProfile(currentPkg, "everything") }
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(drvRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })

        // Section 2: Root-Only Kernel & Hardware Tuning (STRICTLY LOCKED unless rootVerified)
        root.addView(
            makeSectionHeader(
                "KERNEL & PHẦN CỨNG",
                if (rootVerified) "Root OK ✓" else "Đã khóa 🔒 Cần Root",
                if (rootVerified) "#10B981" else "#F59E0B"
            )
        )

        val rootBanner = TextView(this).apply {
            text = if (rootVerified) {
                "Gov: ${rootState.governor} • Trần: ${rootState.maxFreqPercent}% • IO: ${rootState.ioScheduler} • TCP: ${rootState.tcpCongestion}"
            } else {
                "🔒 Tạm khóa toàn bộ mục này: yêu cầu quyền Root (su uid=0). Shizuku (ADB) không đủ quyền ghi sysfs kernel."
            }
            textSize = 10f
            setTextColor(if (rootVerified) Color.parseColor("#10B981") else Color.parseColor("#F59E0B"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1A1F2E"))
                cornerRadius = dpf(10f)
                setStroke(1, Color.parseColor(if (rootVerified) "#4010B981" else "#40F59E0B"))
            }
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        root.addView(rootBanner, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })

        val rootAlpha = if (rootVerified) 1f else 0.42f
        val rootRow1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; alpha = rootAlpha }
        rootRow1.addView(
            makeToolTile("CPU Perf Gov", if (rootVerified && rootState.governor.equals("performance", true)) "Performance" else "Schedutil/Perf", rootVerified && rootState.governor.equals("performance", true), "Root 🔒") {
                runRootAction {
                    GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedRootCpu")
                    val nextGov = if (rootState.governor.equals("performance", true)) "schedutil" else "performance"
                    ShizukuHelper.setRootCpuGovernor(nextGov)
                    "CPU Governor: $nextGov"
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        )
        rootRow1.addView(
            makeToolTile("Trần xung 85%", if (rootVerified && rootState.maxFreqPercent <= 88) "Đang giới hạn" else "Giảm nóng máy", rootVerified && rootState.maxFreqPercent <= 88, "Root 🔒") {
                runRootAction {
                    GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedRootCpu")
                    val target = if (rootState.maxFreqPercent <= 88) 100 else 85
                    ShizukuHelper.setRootMaxFreqPercent(target)
                    "Trần xung CPU: $target%"
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(rootRow1, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })

        val rootRow2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; alpha = rootAlpha }
        rootRow2.addView(
            makeToolTile("GPU Max Boost", if (rootVerified && rootState.gpuBoostActive) "Đang khóa xung GPU" else "Chống tụt xung GPU", rootVerified && rootState.gpuBoostActive, "Root 🔒") {
                runRootAction {
                    GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedRootGpu")
                    val next = !rootState.gpuBoostActive
                    ShizukuHelper.setRootGpuBoost(next)
                    if (next) "Đã bật GPU Max Boost" else "Đã tắt GPU Boost"
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        )
        rootRow2.addView(
            makeToolTile("Dọn PageCache", "echo 3 > drop_caches", false, "Root 🔒") {
                runRootAction {
                    ShizukuHelper.setRootDropCaches()
                    "Đã giải phóng Kernel PageCache!"
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(rootRow2, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })

        val rootRow3 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; alpha = rootAlpha }
        rootRow3.addView(
            makeToolTile("I/O Kyber/None", "Hiện tại: ${rootState.ioScheduler}", rootVerified && rootState.ioScheduler == "none", "Root 🔒") {
                runRootAction {
                    GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedRootIo")
                    val next = if (rootState.ioScheduler == "none") "kyber" else "none"
                    ShizukuHelper.setRootIoScheduler(next)
                    "I/O Scheduler: $next"
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        )
        rootRow3.addView(
            makeToolTile("TCP BBR Lag", "Hiện tại: ${rootState.tcpCongestion}", rootVerified && rootState.tcpCongestion == "bbr", "Root 🔒") {
                runRootAction {
                    GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedRootTcp")
                    val next = if (rootState.tcpCongestion == "bbr") "cubic" else "bbr"
                    val ok = ShizukuHelper.setRootTcpCongestion(next)
                    if (ok) "TCP Congestion: $next" else "Kernel không hỗ trợ $next"
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(rootRow3, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })

        val bypassRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; alpha = rootAlpha }
        bypassRow.addView(
            makeToolTile(
                "Sạc nhánh (Bypass Charging)",
                when {
                    !rootVerified -> "Tạm khóa — Cần quyền Root (su)"
                    !rootState.bypassSupported -> "Kernel máy không hỗ trợ node"
                    rootState.bypassActive -> "ĐANG BẬT (Ngắt sạc pin)"
                    else -> "Vừa sạc vừa chơi mát máy"
                },
                rootVerified && rootState.bypassActive,
                "Root 🔒"
            ) {
                runRootAction {
                    GameSpaceRestoreManager.markChanged(this@GameSpaceOverlayService, "changedRootBypass")
                    val next = !rootState.bypassActive
                    val ok = ShizukuHelper.setRootBypassCharging(next)
                    if (ok) (if (next) "Đã bật Sạc nhánh" else "Đã tắt Sạc nhánh") else "Kernel không hỗ trợ"
                }
            },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )
        root.addView(bypassRow)
    }

    private fun buildGamesTab(root: LinearLayout) {
        val suite = GameSuitePrefs.load(this)
        val pm = packageManager
        val games = suite.gamePackages.toList()

        root.addView(makeSectionHeader("DANH SÁCH TRÒ CHƠI", "${games.size} game", "#10B981"))

        if (games.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "Chưa có game nào được chọn. Bấm nút bên dưới để mở Game Hub và thêm game yêu thích."
                textSize = 11.5f
                setTextColor(Color.parseColor("#94A3B8"))
                setPadding(dp(4), dp(8), dp(4), dp(10))
            }
            root.addView(emptyTv)
        } else {
            games.forEach { pkg ->
                val name = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
                val prof = GameProfileManager.getProfile(this, pkg)
                val hzStr = if (prof.refreshRateHz > 0) "${prof.refreshRateHz}Hz" else "Auto"
                val dsStr = "${(prof.downscaleRatio * 100).toInt()}%"
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#161E2E"))
                        cornerRadius = dpf(13f)
                        setStroke(1, Color.parseColor("#24FFFFFF"))
                    }
                    setPadding(dp(10), dp(9), dp(10), dp(9))
                    setOnClickListener { launchGameWithProfile(pkg) }
                }
                val infoCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                infoCol.addView(TextView(this).apply {
                    text = name
                    textSize = 13f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#F1F5F9"))
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                infoCol.addView(TextView(this).apply {
                    text = "$hzStr • Render $dsStr • ${prof.gameMode}" + if (prof.autoRecord) " • Log" else ""
                    textSize = 10f
                    setTextColor(Color.parseColor("#00E5FF"))
                    typeface = Typeface.MONOSPACE
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                val playBtn = TextView(this).apply {
                    text = "▶ Mở"
                    textSize = 11f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#0B1120"))
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#10B981"))
                        cornerRadius = dpf(8f)
                    }
                    setPadding(dp(10), dp(5), dp(10), dp(5))
                }
                card.addView(infoCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) })
                card.addView(playBtn)
                root.addView(card, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })
            }
        }

        val openHub = TextView(this).apply {
            text = "Mở Game Hub & Hồ sơ chi tiết"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#00E5FF"))
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1E293B"))
                cornerRadius = dpf(11f)
                setStroke(1, Color.parseColor("#4D00E5FF"))
            }
            setPadding(dp(10), dp(9), dp(10), dp(9))
            setOnClickListener {
                closePanel(restoreHandle = true)
                startActivity(Intent(this@GameSpaceOverlayService, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        root.addView(openHub, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) })
    }

    private fun launchGameWithProfile(pkg: String) {
        closePanel(restoreHandle = true)
        if (bgExecutor.isShutdown) return
        bgExecutor.execute {
            val prof = GameProfileManager.getProfile(this, pkg)
            GameProfileManager.applyProfile(this, prof)
            handler.post {
                if (prof.autoHud && !FloatingMonitorService.isRunning) {
                    startService(Intent(this, FloatingMonitorService::class.java))
                }
                if (prof.autoRecord && !GameSessionManager.isRecording) {
                    val label = runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
                    GameSessionManager.startRecording(currentBatPercent, pkg, label)
                }
                AutoGameWatcherService.markLaunchedGame(this, pkg)
                val launch = packageManager.getLaunchIntentForPackage(pkg)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(launch)
                }
            }
        }
    }

    private fun updateLiveStatsUi() {
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        tvHeaderTime?.text = sdf.format(Date())
        tvHeaderBat?.text = "${currentBatPercent}% • ${String.format("%.1f°C", currentBatTemp)}"
        tvHeaderBat?.setTextColor(if (currentBatTemp >= 42.0) Color.parseColor("#F43F5E") else Color.parseColor("#10B981"))
        if (!isModeAnimating) {
            fpsGaugeView?.update(currentFpsNum, currentFpsText, currentFrameMs)
            tvHeroCpu?.text = "CPU $currentCpuLoad%"
            pbHeroCpu?.progress = currentCpuLoad
            tvHeroRam?.text = "RAM $currentRamPercent%"
            pbHeroRam?.progress = currentRamPercent
        }
    }

    private fun applyModeThemeUi(glowPhase: Float = 0f) {
        val phase = glowPhase.coerceIn(0f, 1f)
        val effectiveMode = if (perfModeLevel == 2 && !rootVerified) 0 else perfModeLevel

        panelCard?.background = when (effectiveMode) {
            1 -> {
                val strokeAlpha = (135 + (phase * 120f).toInt()).coerceIn(100, 255)
                GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor("#F529070D"), Color.parseColor("#F5460B17"), Color.parseColor("#F51C0509"))
                ).apply {
                    cornerRadius = dpf(22f)
                    setStroke(dp(1) + if (phase > 0.55f) 1 else 0, Color.argb(strokeAlpha, 239, 68, 68))
                }
            }
            2 -> {
                val strokeAlpha = (145 + (phase * 110f).toInt()).coerceIn(110, 255)
                GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor("#F51E0935"), Color.parseColor("#F5380F61"), Color.parseColor("#F5150624"))
                ).apply {
                    cornerRadius = dpf(22f)
                    setStroke(dp(1) + if (phase > 0.55f) 1 else 0, Color.argb(strokeAlpha, 192, 132, 252))
                }
            }
            else -> GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#F50C1220"), Color.parseColor("#F5131B2E"), Color.parseColor("#F50B111E"))
            ).apply {
                cornerRadius = dpf(22f)
                setStroke(dp(1), Color.parseColor("#4D00E5FF"))
            }
        }

        dockContainerRef?.background = when (effectiveMode) {
            1 -> GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#EB330A12"), Color.parseColor("#EB1B0509"))
            ).apply {
                cornerRadius = dpf(20f)
                setStroke(1, Color.parseColor("#88EF4444"))
            }
            2 -> GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#EB270B42"), Color.parseColor("#EB140624"))
            ).apply {
                cornerRadius = dpf(20f)
                setStroke(1, Color.parseColor("#88C084FC"))
            }
            else -> GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#EB131C2E"), Color.parseColor("#EB0A0F1A"))
            ).apply {
                cornerRadius = dpf(20f)
                setStroke(1, Color.parseColor("#3800E5FF"))
            }
        }

        heroBoxRef?.background = when (effectiveMode) {
            1 -> {
                val strokeAlpha = (110 + (phase * 135f).toInt()).coerceIn(90, 255)
                GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#B83D0D17"), Color.parseColor("#E6631524"), Color.parseColor("#B83D0D17"))
                ).apply {
                    cornerRadius = dpf(16f)
                    setStroke(dp(1), Color.argb(strokeAlpha, 248, 113, 113))
                }
            }
            2 -> {
                val strokeAlpha = (120 + (phase * 130f).toInt()).coerceIn(90, 255)
                GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#B82C0D4A"), Color.parseColor("#E64F1980"), Color.parseColor("#B82C0D4A"))
                ).apply {
                    cornerRadius = dpf(16f)
                    setStroke(dp(1), Color.argb(strokeAlpha, 192, 132, 252))
                }
            }
            else -> GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#99161E2E"), Color.parseColor("#CC1E293B"), Color.parseColor("#99161E2E"))
            ).apply {
                cornerRadius = dpf(16f)
                setStroke(1, Color.parseColor("#30FFFFFF"))
            }
        }

        when (effectiveMode) {
            1 -> {
                pbHeroCpu?.progressDrawable?.setColorFilter(Color.parseColor("#FB923C"), android.graphics.PorterDuff.Mode.SRC_IN)
                pbHeroRam?.progressDrawable?.setColorFilter(Color.parseColor("#F43F5E"), android.graphics.PorterDuff.Mode.SRC_IN)
            }
            2 -> {
                pbHeroCpu?.progressDrawable?.setColorFilter(Color.parseColor("#C084FC"), android.graphics.PorterDuff.Mode.SRC_IN)
                pbHeroRam?.progressDrawable?.setColorFilter(Color.parseColor("#E879F9"), android.graphics.PorterDuff.Mode.SRC_IN)
            }
            else -> {
                pbHeroCpu?.progressDrawable?.setColorFilter(Color.parseColor("#F59E0B"), android.graphics.PorterDuff.Mode.SRC_IN)
                pbHeroRam?.progressDrawable?.setColorFilter(Color.parseColor("#10B981"), android.graphics.PorterDuff.Mode.SRC_IN)
            }
        }
        fpsGaugeView?.setModeVisual(effectiveMode, phase)
    }

    private fun startModeAmbientPulse() {
        modePulseAnimator?.cancel()
        modePulseAnimator = null
        val effectiveMode = if (perfModeLevel == 2 && !rootVerified) 0 else perfModeLevel
        if (effectiveMode == 0 || !isPanelOpen) {
            currentGlowPhase = 0f
            applyModeThemeUi(0f)
            return
        }
        modePulseAnimator = ValueAnimator.ofFloat(0.15f, 1f).apply {
            duration = 1100L
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener { anim ->
                if (!isPanelOpen || isModeAnimating) return@addUpdateListener
                currentGlowPhase = anim.animatedValue as Float
                applyModeThemeUi(currentGlowPhase)
            }
            start()
        }
    }

    private fun triggerModeTransition(newLevel: Int) {
        perfModeLevel = newLevel
        modeSweepAnimator?.cancel()
        modePulseAnimator?.cancel()

        updateModeButtonsUi()
        updateTabButtonsUi()
        applyModeThemeUi(1f)

        val startCpu = pbHeroCpu?.progress ?: currentCpuLoad
        val startRam = pbHeroRam?.progress ?: currentRamPercent
        val startFps = currentFpsNum

        isModeAnimating = true
        modeSweepAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 500L // exact 0.5s reset-to-zero and ramp-up animation
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                if (!isPanelOpen) return@addUpdateListener
                val f = anim.animatedValue as Float
                val dropFraction = 0.28f
                val dispCpu: Int
                val dispRam: Int
                val dispFps: Int

                if (f <= dropFraction) {
                    val t = 1f - (f / dropFraction)
                    dispCpu = (startCpu * t).toInt().coerceAtLeast(0)
                    dispRam = (startRam * t).toInt().coerceAtLeast(0)
                    dispFps = (startFps * t).toInt().coerceAtLeast(0)
                } else {
                    val t = ((f - dropFraction) / (1f - dropFraction)).coerceIn(0f, 1f)
                    dispCpu = (currentCpuLoad * t).toInt().coerceIn(0, 100)
                    dispRam = (currentRamPercent * t).toInt().coerceIn(0, 100)
                    dispFps = (currentFpsNum * t).toInt().coerceAtLeast(0)
                }

                val bump = kotlin.math.sin(f * Math.PI).toFloat()
                heroBoxRef?.scaleX = 1f + 0.025f * bump
                heroBoxRef?.scaleY = 1f + 0.025f * bump
                currentGlowPhase = bump
                if (perfModeLevel > 0) applyModeThemeUi(bump)

                tvHeroCpu?.text = "CPU $dispCpu%"
                pbHeroCpu?.progress = dispCpu
                tvHeroRam?.text = "RAM $dispRam%"
                pbHeroRam?.progress = dispRam
                val dispMs = if (dispFps > 0) String.format("%.1f ms", 1000.0 / dispFps) else "0.0 ms"
                fpsGaugeView?.update(dispFps, "$dispFps", dispMs)

                if (f >= 0.999f) {
                    isModeAnimating = false
                    heroBoxRef?.scaleX = 1f
                    heroBoxRef?.scaleY = 1f
                    updateLiveStatsUi()
                    startModeAmbientPulse()
                }
            }
            start()
        }
    }

    private fun updateModeButtonsUi() {
        btnBalanced?.apply {
            val active = perfModeLevel == 0
            setTextColor(if (active) Color.parseColor("#0B1120") else Color.parseColor("#94A3B8"))
            background = GradientDrawable().apply {
                setColor(if (active) Color.parseColor("#00E5FF") else Color.TRANSPARENT)
                cornerRadius = dpf(9f)
            }
        }
        btnBoost?.apply {
            val active = perfModeLevel == 1
            setTextColor(if (active) Color.parseColor("#FFFFFF") else Color.parseColor("#94A3B8"))
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                if (active) intArrayOf(Color.parseColor("#F59E0B"), Color.parseColor("#EF4444"))
                else intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT)
            ).apply { cornerRadius = dpf(9f) }
        }
        btnUltra?.apply {
            val active = perfModeLevel == 2 && rootVerified
            text = if (rootVerified) "Ultra 🔥" else "Ultra 🔒"
            alpha = if (rootVerified) 1f else 0.48f
            setTextColor(if (active) Color.parseColor("#FFFFFF") else if (rootVerified) Color.parseColor("#FDA4AF") else Color.parseColor("#94A3B8"))
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                if (active) intArrayOf(Color.parseColor("#9333EA"), Color.parseColor("#E11D48"))
                else intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT)
            ).apply { cornerRadius = dpf(9f) }
        }
    }

    private fun makeToolTile(title: String, sub: String, active: Boolean, tag: String, onClick: () -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor(if (active) "#162A38" else "#B3161E2E"))
                cornerRadius = dpf(13f)
                setStroke(1, Color.parseColor(if (active) "#8000E5FF" else "#20FFFFFF"))
            }
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setOnClickListener { onClick() }

            val top = LinearLayout(this@GameSpaceOverlayService).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            top.addView(
                TextView(this@GameSpaceOverlayService).apply {
                    text = title
                    textSize = 11.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor(if (active) "#00E5FF" else "#F1F5F9"))
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(4) }
            )
            val tagColor = when {
                tag.contains("Root") -> "#F59E0B"
                tag.contains("Shizuku") -> "#38BDF8"
                else -> "#10B981"
            }
            top.addView(
                TextView(this@GameSpaceOverlayService).apply {
                    text = tag
                    textSize = 8.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor(tagColor))
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#CC0A0F1A"))
                        cornerRadius = dpf(6f)
                    }
                    setPadding(dp(5), dp(2), dp(5), dp(2))
                    maxLines = 1
                }
            )
            addView(top)
            addView(TextView(this@GameSpaceOverlayService).apply {
                text = sub
                textSize = 10f
                setTextColor(Color.parseColor("#94A3B8"))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(3) })
        }
    }

    private fun makeQuickAction(label: String, active: Boolean, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 10f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(if (active) "#00E5FF" else "#CBD5E1"))
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor(if (active) "#162A38" else "#B3161E2E"))
                cornerRadius = dpf(10f)
                setStroke(1, Color.parseColor(if (active) "#8000E5FF" else "#1FFFFFFF"))
            }
            setPadding(dp(4), dp(7), dp(4), dp(7))
            setOnClickListener { onClick() }
        }
    }

    private fun makeSectionHeader(title: String, badge: String, hexColor: String): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(2), 0, dp(6))
            addView(
                TextView(this@GameSpaceOverlayService).apply {
                    text = title
                    textSize = 11f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor(hexColor))
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
            )
            addView(
                TextView(this@GameSpaceOverlayService).apply {
                    text = badge
                    textSize = 10f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor(hexColor))
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#1A2234"))
                        cornerRadius = dpf(8f)
                    }
                    setPadding(dp(8), dp(3), dp(8), dp(3))
                    maxLines = 1
                }
            )
        }
    }

    private fun makeMiniLabel(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 0, 0, dp(4))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
    }

    private fun runShizukuAction(successToast: String, block: () -> Unit) {
        if (!shizukuReady) {
            toast("Tính năng này cần cấp quyền Shizuku hoặc Root")
            return
        }
        if (bgExecutor.isShutdown) return
        bgExecutor.execute {
            block()
            handler.post { toast(successToast) }
        }
    }

    private fun runRootAction(block: () -> String) {
        if (!rootVerified) {
            toast("Tính năng này tạm khóa — Yêu cầu quyền Root (su)")
            return
        }
        if (bgExecutor.isShutdown) return
        bgExecutor.execute {
            val msg = block()
            rootState = ShizukuHelper.readRootControlState()
            handler.post {
                toast(msg)
                if (isPanelOpen) renderActiveTabContent()
            }
        }
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    /** Custom radial 270-degree Canvas FPS Gauge */
    private class FpsGaugeView(context: Context) : View(context) {
        private var fpsNum = 60
        private var fpsText = "--"
        private var subText = "-- ms"
        private var modeLevel = 0
        private var auraPhase = 0f

        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            color = Color.parseColor("#2A354D")
        }
        private val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        private val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8FAFC")
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        private val rect = RectF()

        fun setModeVisual(mode: Int, phase: Float) {
            modeLevel = mode
            auraPhase = phase
            invalidate()
        }

        fun update(fps: Int, label: String, sub: String) {
            fpsNum = fps
            fpsText = label
            subText = sub
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val d = resources.displayMetrics.density
            val stroke = 5.5f * d
            val pad = stroke / 2f + 2f * d
            val size = minOf(width, height).toFloat()
            val left = (width - size) / 2f + pad
            val top = (height - size) / 2f + pad
            rect.set(left, top, left + size - pad * 2f, top + size - pad * 2f)

            trackPaint.strokeWidth = stroke
            trackPaint.color = when (modeLevel) {
                1 -> Color.parseColor("#4D1822")
                2 -> Color.parseColor("#3E1A59")
                else -> Color.parseColor("#2A354D")
            }
            arcPaint.strokeWidth = stroke

            if (modeLevel > 0) {
                val auraAlpha = (45 + (auraPhase * 75f).toInt()).coerceIn(35, 130)
                auraPaint.strokeWidth = stroke + 4.5f * d
                auraPaint.color = if (modeLevel == 1) Color.argb(auraAlpha, 239, 68, 68) else Color.argb(auraAlpha, 168, 85, 247)
                canvas.drawArc(rect, 135f, 270f, false, auraPaint)
            }

            canvas.drawArc(rect, 135f, 270f, false, trackPaint)

            val ratio = if (fpsNum <= 0) 0f else (fpsNum.toFloat() / 120f).coerceIn(0.05f, 1f)
            if (ratio > 0f) {
                val (cStart, cEnd) = when (modeLevel) {
                    1 -> Color.parseColor("#F59E0B") to Color.parseColor("#EF4444")
                    2 -> Color.parseColor("#A855F7") to Color.parseColor("#EC4899")
                    else -> Color.parseColor("#00E5FF") to when {
                        fpsNum >= 50 -> Color.parseColor("#10B981")
                        fpsNum >= 30 -> Color.parseColor("#F59E0B")
                        else -> Color.parseColor("#F43F5E")
                    }
                }
                arcPaint.shader = LinearGradient(rect.left, rect.bottom, rect.right, rect.top, cStart, cEnd, Shader.TileMode.CLAMP)
                canvas.drawArc(rect, 135f, 270f * ratio, false, arcPaint)
            }

            valPaint.textSize = 18f * d
            canvas.drawText(fpsText, width / 2f, height / 2f + 4f * d, valPaint)

            subPaint.textSize = 8.5f * d
            canvas.drawText(subText, width / 2f, height - 4f * d, subPaint)
        }
    }
}
