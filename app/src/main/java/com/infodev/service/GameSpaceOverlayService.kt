package com.infodev.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.infodev.MainActivity
import com.infodev.data.BatteryNetworkCollector
import com.infodev.data.CameraSensorCollector
import com.infodev.data.FloatingHudPrefs
import com.infodev.data.GameProfileManager
import com.infodev.data.GameSessionManager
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

    private var currentFpsText = "--"
    private var currentCpuLoad = 0
    private var currentRamPercent = 0
    private var currentBatPercent = 0
    private var currentBatTemp = 0.0
    private var currentCpuTemp = 0.0
    private var currentPkg = ""
    private var currentGameTitle = "Không gian trò chơi"
    private var boostModeActive = false
    private var dndActive = false
    private var brightnessLocked = false
    private var animDisabled = false
    private var shizukuReady = false
    private var rootVerified = false
    private var rootState = ShizukuHelper.RootControlState()
    private var lastDns = "Tự động"
    private var lastFlipCount: Long? = null
    private var lastFlipTimeMs = 0L
    private var lastSfFlipFps: Int? = null

    // Live UI references inside open panel
    private var tvHeaderTime: TextView? = null
    private var tvHeaderBat: TextView? = null
    private var tvHeroFps: TextView? = null
    private var tvHeroCpu: TextView? = null
    private var pbHeroCpu: ProgressBar? = null
    private var tvHeroRam: TextView? = null
    private var pbHeroRam: ProgressBar? = null
    private var btnBalanced: TextView? = null
    private var btnBoost: TextView? = null
    private var tabButtons = mutableListOf<TextView>()
    private var tabContentContainer: LinearLayout? = null

    private val poller = object : Runnable {
        override fun run() {
            if (!isRunning) return
            bgExecutor.execute {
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
                currentFpsText = when {
                    realFps != null -> "$realFps"
                    metrics.hasElevatedAccess -> "..."
                    else -> "${hw.screenRefreshRateHz}"
                }
                currentCpuLoad = hw.cpuLoadPercent
                currentRamPercent = hw.ramPercent
                currentBatPercent = bat.percent
                currentBatTemp = bat.temperatureC
                currentCpuTemp = cpuT

                val pkg = metrics.foregroundPackage
                if (!pkg.isNullOrEmpty() && pkg != packageName) {
                    currentPkg = pkg
                    currentGameTitle = runCatching {
                        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
                    }.getOrDefault(pkg)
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
                        handler.postDelayed(this, if (isPanelOpen) 1000L else 2500L)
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
        bgExecutor.execute { ShizukuHelper.enableTimestats() }
        handler.post(poller)
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        handler.removeCallbacks(poller)
        bgExecutor.shutdownNow()
        closePanel()
        handleView?.let { runCatching { windowManager?.removeView(it) } }
        handleView = null
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun overlayType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    /** Fixed non-draggable sleek bar on the left edge of the screen */
    private fun showLeftEdgeHandle() {
        if (handleView != null) return
        val wrapper = FrameLayout(this).apply {
            setPadding(0, dp(10), dp(14), dp(10))
        }
        val pill = View(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E600E5FF"))
                cornerRadii = floatArrayOf(0f, 0f, dp(6).toFloat(), dp(6).toFloat(), dp(6).toFloat(), dp(6).toFloat(), 0f, 0f)
                setStroke(1, Color.parseColor("#80FFFFFF"))
            }
        }
        wrapper.addView(pill, FrameLayout.LayoutParams(dp(5), dp(54), Gravity.START or Gravity.CENTER_VERTICAL))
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
        if (isPanelOpen) return
        isPanelOpen = true
        handleView?.visibility = View.GONE

        // Fullscreen dim backdrop: tapping outside panel closes it immediately
        val backdrop = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#66000000"))
            setOnClickListener { closePanel() }
        }

        val dm = resources.displayMetrics
        val isLandscape = dm.widthPixels > dm.heightPixels
        val panelWidth = if (isLandscape) {
            minOf(dp(360), (dm.widthPixels * 0.52f).toInt())
        } else {
            minOf(dp(336), (dm.widthPixels * 0.88f).toInt())
        }
        val panelMaxHeight = minOf(dp(540), (dm.heightPixels * 0.90f).toInt())

        val outerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true // Prevent clicks inside panel from closing backdrop
        }

        // Left Quick App Dock (fixed, matching Game Turbo left bar)
        val dockContainer = buildQuickDock()
        if (dockContainer != null) {
            outerRow.addView(dockContainer, LinearLayout.LayoutParams(dp(46), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(8)
            })
        }

        // Main Fixed Game Space Card
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F20F172A"))
                cornerRadius = dp(20).toFloat()
                setStroke(2, Color.parseColor("#6600E5FF"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            isClickable = true
        }

        // 1. Top 3 Tabs: Công cụ | Tối ưu | Trò chơi
        val tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        tabButtons.clear()
        val tabTitles = listOf("Công cụ", "Tối ưu", "Trò chơi")
        tabTitles.forEachIndexed { idx, title ->
            val tv = TextView(this).apply {
                text = title
                textSize = 13f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER
                setPadding(dp(6), dp(6), dp(6), dp(6))
                setOnClickListener {
                    activeTab = idx
                    updateTabButtonsUi()
                    renderActiveTabContent()
                }
            }
            tabButtons.add(tv)
            tabBar.addView(tv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        card.addView(tabBar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        // Scrollable Body inside fixed card
        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
        }
        val contentCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(6), 0, dp(2))
        }
        tabContentContainer = contentCol
        scroll.addView(contentCol)
        card.addView(scroll, LinearLayout.LayoutParams(panelWidth, panelMaxHeight - dp(56)))

        outerRow.addView(card)

        val rowParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.START or Gravity.CENTER_VERTICAL
        ).apply {
            marginStart = dp(10)
        }
        backdrop.addView(outerRow, rowParams)

        val bgParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        backdropView = backdrop
        runCatching { windowManager?.addView(backdrop, bgParams) }

        updateTabButtonsUi()
        renderActiveTabContent()
        bgExecutor.execute {
            shizukuReady = ShizukuHelper.hasPermission() || ShizukuHelper.hasVerifiedRootAccess()
            rootVerified = ShizukuHelper.hasVerifiedRootAccess(forceRecheck = true)
            if (rootVerified) rootState = ShizukuHelper.readRootControlState()
            if (shizukuReady) lastDns = ShizukuHelper.readPrivateDns()
            handler.post {
                if (isPanelOpen) renderActiveTabContent()
            }
        }
    }

    private fun closePanel() {
        if (!isPanelOpen) return
        isPanelOpen = false
        backdropView?.let { runCatching { windowManager?.removeView(it) } }
        backdropView = null
        tvHeaderTime = null
        tvHeaderBat = null
        tvHeroFps = null
        tvHeroCpu = null
        pbHeroCpu = null
        tvHeroRam = null
        pbHeroRam = null
        btnBalanced = null
        btnBoost = null
        tabContentContainer = null
        handleView?.visibility = View.VISIBLE
    }

    private fun buildQuickDock(): LinearLayout? {
        val suite = GameSuitePrefs.load(this)
        val pm = packageManager
        val games = suite.gamePackages.take(4)

        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E6131C2E"))
                cornerRadius = dp(18).toFloat()
                setStroke(1, Color.parseColor("#33FFFFFF"))
            }
            setPadding(dp(5), dp(8), dp(5), dp(8))
        }

        games.forEach { pkg ->
            val icon = runCatching { pm.getApplicationIcon(pkg) }.getOrNull()
            if (icon != null) {
                val iv = ImageView(this).apply {
                    setImageDrawable(icon)
                    setOnClickListener {
                        launchGameWithProfile(pkg)
                    }
                }
                dock.addView(iv, LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                    bottomMargin = dp(8)
                })
            }
        }

        // InfoDev Home button at bottom of dock
        val homeBtn = TextView(this).apply {
            text = "i"
            textSize = 15f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#00E5FF"))
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#2600E5FF"))
                cornerRadius = dp(10).toFloat()
            }
            setOnClickListener {
                closePanel()
                startActivity(Intent(this@GameSpaceOverlayService, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        dock.addView(homeBtn, LinearLayout.LayoutParams(dp(34), dp(34)))
        return dock
    }

    private fun updateTabButtonsUi() {
        tabButtons.forEachIndexed { idx, tv ->
            val selected = idx == activeTab
            tv.setTextColor(if (selected) Color.parseColor("#00E5FF") else Color.parseColor("#94A3B8"))
            tv.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
            tv.background = GradientDrawable().apply {
                setColor(if (selected) Color.parseColor("#1E293B") else Color.TRANSPARENT)
                cornerRadius = dp(10).toFloat()
            }
        }
    }

    private fun renderActiveTabContent() {
        val container = tabContentContainer ?: return
        container.removeAllViews()
        when (activeTab) {
            0 -> buildToolsTab(container)
            1 -> buildOptimizeTab(container)
            2 -> buildGamesTab(container)
        }
        updateLiveStatsUi()
    }

    private fun buildToolsTab(root: LinearLayout) {
        // Status strip: Time & Battery
        val topInfo = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), dp(4))
        }
        val tTime = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.parseColor("#94A3B8"))
            typeface = Typeface.MONOSPACE
        }
        val tTitle = TextView(this).apply {
            text = currentGameTitle
            textSize = 11f
            setTextColor(Color.parseColor("#E2E8F0"))
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            setPadding(dp(6), 0, dp(6), 0)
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

        // Hero Row: CPU | FPS Circle | RAM
        val heroBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#161E2E"))
                cornerRadius = dp(14).toFloat()
            }
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }

        // Left: CPU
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
        cpuCol.addView(pCpu, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(6)).apply { topMargin = dp(4) })

        // Center: Big FPS Circle
        val fpsCircle = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#0B1120"))
                setStroke(dp(3), Color.parseColor("#00E5FF"))
            }
        }
        val tFpsVal = TextView(this).apply {
            textSize = 20f
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor("#00E5FF"))
            gravity = Gravity.CENTER
        }
        val tFpsLbl = TextView(this).apply {
            text = "FPS"
            textSize = 9f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
        }
        tvHeroFps = tFpsVal
        fpsCircle.addView(tFpsVal)
        fpsCircle.addView(tFpsLbl)

        // Right: RAM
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
        ramCol.addView(pRam, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(6)).apply { topMargin = dp(4) })

        heroBox.addView(cpuCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        heroBox.addView(fpsCircle, LinearLayout.LayoutParams(dp(64), dp(64)).apply {
            marginStart = dp(8)
            marginEnd = dp(8)
        })
        heroBox.addView(ramCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(heroBox, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(8)
        })

        // Mode Switch: Cân bằng | Boost [Shizuku]
        val modeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#161E2E"))
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        val bBal = TextView(this).apply {
            text = "Cân bằng"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            maxLines = 1
            setPadding(0, dp(7), 0, dp(7))
            setOnClickListener {
                boostModeActive = false
                updateModeButtonsUi()
                runShizukuAction("Chế độ Cân bằng") {
                    if (currentPkg.isNotEmpty()) ShizukuHelper.setGameMode(currentPkg, "standard")
                    ShizukuHelper.setPeakRefreshRate(0)
                }
            }
        }
        val bBoost = TextView(this).apply {
            text = "Boost ⚡ [Shizuku]"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            maxLines = 1
            setPadding(0, dp(7), 0, dp(7))
            setOnClickListener {
                boostModeActive = true
                updateModeButtonsUi()
                runShizukuAction("Đã kích hoạt Boost (Performance + 120Hz)") {
                    if (currentPkg.isNotEmpty()) ShizukuHelper.setGameMode(currentPkg, "performance")
                    ShizukuHelper.setPeakRefreshRate(120)
                    ShizukuHelper.trimBackgroundApps()
                }
            }
        }
        btnBalanced = bBal
        btnBoost = bBoost
        modeRow.addView(bBal, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        modeRow.addView(bBoost, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(modeRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(8)
        })
        updateModeButtonsUi()

        // 2x2 Bento Feature Cards
        val hudCfg = FloatingHudPrefs.load(this)
        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(
            makeToolTile(
                title = "Cửa sổ nổi HUD",
                sub = if (FloatingMonitorService.isRunning) "Đang bật" else "Đang tắt",
                active = FloatingMonitorService.isRunning,
                tag = "Overlay"
            ) {
                if (FloatingMonitorService.isRunning) {
                    stopService(Intent(this, FloatingMonitorService::class.java))
                } else {
                    startService(Intent(this, FloatingMonitorService::class.java))
                }
                handler.postDelayed({ renderActiveTabContent() }, 200L)
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        )
        row1.addView(
            makeToolTile(
                title = "Tâm ngắm ảo",
                sub = if (hudCfg.crosshairEnabled) "Đang bật (${hudCfg.crosshairStyle})" else "Đang tắt",
                active = hudCfg.crosshairEnabled,
                tag = "HUD"
            ) {
                val cur = FloatingHudPrefs.load(this)
                FloatingHudPrefs.save(this, cur.copy(crosshairEnabled = !cur.crosshairEnabled))
                if (!FloatingMonitorService.isRunning) {
                    startService(Intent(this, FloatingMonitorService::class.java))
                }
                renderActiveTabContent()
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(row1, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(6)
        })

        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row2.addView(
            makeToolTile(
                title = "Ghi log FPS",
                sub = if (GameSessionManager.isRecording) "Đang ghi ●" else "Lưu Avg/1% Low",
                active = GameSessionManager.isRecording,
                tag = "Profiler"
            ) {
                if (GameSessionManager.isRecording) {
                    val saved = GameSessionManager.stopAndSave(this)
                    val msg = if (saved != null) "Đã lưu: Avg ${String.format("%.1f", saved.avgFps)} FPS" else "Đã dừng ghi"
                    toast(msg)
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
            makeToolTile(
                title = "Chống làm phiền",
                sub = if (dndActive) "Đang bật DND" else "Chặn thông báo",
                active = dndActive,
                tag = "Shizuku"
            ) {
                val next = !dndActive
                runShizukuAction(if (next) "Đã bật DND" else "Đã tắt DND") {
                    if (ShizukuHelper.setDndEnabled(next)) {
                        dndActive = next
                        handler.post { renderActiveTabContent() }
                    }
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(row2, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(8)
        })

        // Bottom Quick Strip (4 buttons)
        val bottomRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        bottomRow.addView(makeQuickAction("Khóa sáng\n[Shizuku]", brightnessLocked) {
            val next = !brightnessLocked
            runShizukuAction(if (next) "Đã khóa độ sáng" else "Bật sáng tự động") {
                if (ShizukuHelper.setBrightnessManualMode(next)) {
                    brightnessLocked = next
                    handler.post { renderActiveTabContent() }
                }
            }
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(4) })

        bottomRow.addView(makeQuickAction("Chụp MH\n[Shizuku]", false) {
            closePanel()
            handler.postDelayed({
                bgExecutor.execute {
                    val saved = ShizukuHelper.takeScreenshot()
                    handler.post { toast(if (saved != null) "Đã lưu ảnh: $saved" else "Cần Shizuku/Root để chụp MH") }
                }
            }, 250L)
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(4) })

        bottomRow.addView(makeQuickAction("Hiệu ứng 0x\n[Shizuku]", animDisabled) {
            val next = !animDisabled
            runShizukuAction(if (next) "Đã tắt hiệu ứng 0x" else "Khôi phục hiệu ứng 1x") {
                if (ShizukuHelper.setAnimationScale(if (next) "0" else "1")) {
                    animDisabled = next
                    handler.post { renderActiveTabContent() }
                }
            }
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
        // Section 1: Shizuku Optimizer
        root.addView(makeSectionHeader("TỐI ƯU QUA SHIZUKU", if (shizukuReady) "Sẵn sàng" else "Cần cấp Shizuku", "#00E5FF"))

        val actionRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actionRow.addView(
            makeToolTile("Dọn RAM & Cache", "Giải phóng nền", false, "Shizuku") {
                runShizukuAction("Đã dọn RAM & Cache nền") {
                    ShizukuHelper.trimBackgroundApps()
                    ShizukuHelper.trimDeviceCaches()
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        )
        actionRow.addView(
            makeToolTile("DNS 1.1.1.1", "Hiện tại: $lastDns", lastDns.contains("one.one", true), "Shizuku") {
                val toCloudflare = !lastDns.contains("one.one", true)
                runShizukuAction(if (toCloudflare) "Đã đặt DNS 1.1.1.1" else "Đã đặt DNS Tự động") {
                    if (toCloudflare) ShizukuHelper.setPrivateDns("hostname", "one.one.one.one")
                    else ShizukuHelper.setPrivateDns("opportunistic")
                    lastDns = ShizukuHelper.readPrivateDns()
                    handler.post { renderActiveTabContent() }
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(actionRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) })

        // Render Downscale [Shizuku]
        root.addView(makeMiniLabel("Độ phân giải Render (Downscale) [Shizuku]"))
        val dsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(1.0f to "100% Gốc", 0.85f to "85% Mượt", 0.70f to "70% Mát").forEachIndexed { idx, (ratio, lbl) ->
            dsRow.addView(makeQuickAction(lbl, false) {
                if (currentPkg.isEmpty()) {
                    toast("Chưa xác định được game đang chạy")
                } else {
                    runShizukuAction("Render $lbl cho $currentGameTitle") {
                        ShizukuHelper.applyGameGraphicsConfig(currentPkg, ratio)
                    }
                }
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { if (idx < 2) marginEnd = dp(5) })
        }
        root.addView(dsRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) })

        // Refresh Rate [Shizuku]
        root.addView(makeMiniLabel("Tần số quét màn hình [Shizuku]"))
        val hzRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(60 to "60Hz", 90 to "90Hz", 120 to "120Hz", 0 to "Auto").forEachIndexed { idx, (hz, lbl) ->
            hzRow.addView(makeQuickAction(lbl, false) {
                runShizukuAction("Đã đặt tần số quét: $lbl") {
                    ShizukuHelper.setPeakRefreshRate(hz)
                }
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { if (idx < 3) marginEnd = dp(5) })
        }
        root.addView(hzRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })

        // Section 2: Root-Only Controls (STRICTLY LOCKED unless rootVerified == true)
        root.addView(
            makeSectionHeader(
                "ĐIỀU KHIỂN KERNEL & SẠC",
                if (rootVerified) "Root OK ✓" else "Đã khóa 🔒 Cần Root",
                if (rootVerified) "#10B981" else "#F59E0B"
            )
        )

        val rootBanner = TextView(this).apply {
            text = if (rootVerified) {
                "Governor: ${rootState.governor} • Trần xung: ${rootState.maxFreqPercent}%"
            } else {
                "🔒 Tạm khóa: Tính năng CPU Governor, Trần xung & Sạc nhánh (Bypass Charging) chỉ mở khi thiết bị có quyền Root (su)."
            }
            textSize = 10.5f
            setTextColor(if (rootVerified) Color.parseColor("#10B981") else Color.parseColor("#F59E0B"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1A1F2E"))
                cornerRadius = dp(10).toFloat()
            }
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        root.addView(rootBanner, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })

        val rootAlpha = if (rootVerified) 1f else 0.42f
        val rootRow1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            alpha = rootAlpha
        }
        rootRow1.addView(
            makeToolTile(
                "Governor: Perf",
                if (rootVerified && rootState.governor.equals("performance", true)) "Đang bật" else "Schedutil/Perf",
                rootVerified && rootState.governor.equals("performance", true),
                "Root 🔒"
            ) {
                if (!rootVerified) {
                    toast("Tính năng này tạm khóa — Yêu cầu quyền Root (su)")
                } else {
                    val nextGov = if (rootState.governor.equals("performance", true)) "schedutil" else "performance"
                    bgExecutor.execute {
                        ShizukuHelper.setRootCpuGovernor(nextGov)
                        rootState = ShizukuHelper.readRootControlState()
                        handler.post {
                            toast("CPU Governor: $nextGov")
                            renderActiveTabContent()
                        }
                    }
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        )
        rootRow1.addView(
            makeToolTile(
                "Trần xung 85%",
                if (rootVerified && rootState.maxFreqPercent <= 88) "Đang giới hạn" else "Giảm nóng máy",
                rootVerified && rootState.maxFreqPercent <= 88,
                "Root 🔒"
            ) {
                if (!rootVerified) {
                    toast("Tính năng này tạm khóa — Yêu cầu quyền Root (su)")
                } else {
                    val target = if (rootState.maxFreqPercent <= 88) 100 else 85
                    bgExecutor.execute {
                        ShizukuHelper.setRootMaxFreqPercent(target)
                        rootState = ShizukuHelper.readRootControlState()
                        handler.post {
                            toast("Trần xung CPU: $target%")
                            renderActiveTabContent()
                        }
                    }
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(rootRow1, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })

        val bypassRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            alpha = rootAlpha
        }
        bypassRow.addView(
            makeToolTile(
                "Sạc nhánh (Bypass Charging)",
                when {
                    !rootVerified -> "Tạm khóa — Cần quyền Root (su)"
                    !rootState.bypassSupported -> "Kernel máy không hỗ trợ"
                    rootState.bypassActive -> "ĐANG BẬT (Ngắt sạc pin)"
                    else -> "Bấm để vừa sạc vừa chơi mát máy"
                },
                rootVerified && rootState.bypassActive,
                "Root 🔒"
            ) {
                if (!rootVerified) {
                    toast("Tính năng này tạm khóa — Yêu cầu quyền Root (su)")
                } else {
                    val next = !rootState.bypassActive
                    bgExecutor.execute {
                        val ok = ShizukuHelper.setRootBypassCharging(next)
                        rootState = ShizukuHelper.readRootControlState()
                        handler.post {
                            toast(if (ok) (if (next) "Đã bật Sạc nhánh" else "Đã tắt Sạc nhánh") else "Kernel không hỗ trợ")
                            renderActiveTabContent()
                        }
                    }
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
                        cornerRadius = dp(12).toFloat()
                    }
                    setPadding(dp(10), dp(8), dp(10), dp(8))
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
                    text = "$hzStr • Render $dsStr • ${prof.gameMode}"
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
                        cornerRadius = dp(8).toFloat()
                    }
                    setPadding(dp(10), dp(5), dp(10), dp(5))
                }
                card.addView(infoCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) })
                card.addView(playBtn)
                root.addView(card, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })
            }
        }

        val openHub = TextView(this).apply {
            text = "Mở Game Hub & Hồ sơ trong InfoDev"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#00E5FF"))
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1E293B"))
                cornerRadius = dp(10).toFloat()
            }
            setPadding(dp(10), dp(9), dp(10), dp(9))
            setOnClickListener {
                closePanel()
                startActivity(Intent(this@GameSpaceOverlayService, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        root.addView(openHub, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) })
    }

    private fun launchGameWithProfile(pkg: String) {
        closePanel()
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
        tvHeroFps?.text = currentFpsText
        tvHeroCpu?.text = "CPU $currentCpuLoad%"
        pbHeroCpu?.progress = currentCpuLoad
        tvHeroRam?.text = "RAM $currentRamPercent%"
        pbHeroRam?.progress = currentRamPercent
    }

    private fun updateModeButtonsUi() {
        btnBalanced?.apply {
            setTextColor(if (!boostModeActive) Color.parseColor("#0B1120") else Color.parseColor("#94A3B8"))
            background = GradientDrawable().apply {
                setColor(if (!boostModeActive) Color.parseColor("#00E5FF") else Color.TRANSPARENT)
                cornerRadius = dp(9).toFloat()
            }
        }
        btnBoost?.apply {
            setTextColor(if (boostModeActive) Color.parseColor("#FFFFFF") else Color.parseColor("#94A3B8"))
            background = GradientDrawable().apply {
                setColor(if (boostModeActive) Color.parseColor("#E11D48") else Color.TRANSPARENT)
                cornerRadius = dp(9).toFloat()
            }
        }
    }

    private fun makeToolTile(title: String, sub: String, active: Boolean, tag: String, onClick: () -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor(if (active) "#162A36" else "#161E2E"))
                cornerRadius = dp(12).toFloat()
                if (active) setStroke(1, Color.parseColor("#00E5FF"))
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
            top.addView(
                TextView(this@GameSpaceOverlayService).apply {
                    text = tag
                    textSize = 8.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor(if (tag.contains("Root")) "#F59E0B" else "#94A3B8"))
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#0F172A"))
                        cornerRadius = dp(6).toFloat()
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
                setColor(Color.parseColor(if (active) "#162A36" else "#161E2E"))
                cornerRadius = dp(10).toFloat()
                if (active) setStroke(1, Color.parseColor("#00E5FF"))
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
                        cornerRadius = dp(8).toFloat()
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
        bgExecutor.execute {
            block()
            handler.post { toast(successToast) }
        }
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}
