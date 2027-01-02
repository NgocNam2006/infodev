package com.infodev.service

import android.app.AppOpsManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Process
import android.provider.Settings
import com.infodev.data.BatteryNetworkCollector
import com.infodev.data.GameProfileManager
import com.infodev.data.GameSessionManager
import com.infodev.data.GameSpaceRestoreManager
import com.infodev.data.GameSuitePrefs
import com.infodev.data.ShizukuHelper
import java.util.concurrent.Executors

class AutoGameWatcherService : Service() {

    companion object {
        @Volatile
        var isRunning = false

        @Volatile
        private var pendingLaunchedPkg: String? = null
        @Volatile
        private var pendingLaunchedAtMs: Long = 0L
        @Volatile
        private var oneShotWatchOnly: Boolean = false

        fun markLaunchedGame(context: Context, pkg: String) {
            pendingLaunchedPkg = pkg
            pendingLaunchedAtMs = System.currentTimeMillis()
            oneShotWatchOnly = !GameSuitePrefs.load(context).autoLaunchHud
            if (!isRunning) {
                context.startService(Intent(context, AutoGameWatcherService::class.java))
            }
        }

        fun hasUsageAccess(context: Context): Boolean {
            return try {
                val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
                } else {
                    @Suppress("DEPRECATION")
                    appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
                }
                mode == AppOpsManager.MODE_ALLOWED
            } catch (_: Exception) {
                false
            }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val bgExecutor = Executors.newSingleThreadExecutor()
    private var autoActivatedGame: String? = null
    private var nonGameMissCount = 0

    private val pollTask = object : Runnable {
        override fun run() {
            if (!isRunning || bgExecutor.isShutdown) return
            runCatching {
                bgExecutor.execute {
                    if (!isRunning) return@execute
                    val cfg = GameSuitePrefs.load(this@AutoGameWatcherService)
                    val pendingPkg = pendingLaunchedPkg
                    if (pendingPkg != null && autoActivatedGame != pendingPkg) {
                        autoActivatedGame = pendingPkg
                        nonGameMissCount = 0
                    }

                    val inGrace = (System.currentTimeMillis() - pendingLaunchedAtMs) < 4500L
                    val fgPkg = detectForegroundPackage()

                    val shouldWatch = cfg.autoLaunchHud || cfg.autoGameSpace || autoActivatedGame != null
                    if (shouldWatch && !fgPkg.isNullOrEmpty() && !isIgnoredSystemWindow(fgPkg)) {
                        val isTargetGame = cfg.gamePackages.contains(fgPkg) || (autoActivatedGame != null && fgPkg == autoActivatedGame)

                        if (isTargetGame) {
                            nonGameMissCount = 0
                            if (autoActivatedGame != fgPkg) {
                                autoActivatedGame = fgPkg
                                pendingLaunchedPkg = null
                                val profile = GameProfileManager.getProfile(this@AutoGameWatcherService, fgPkg)
                                GameProfileManager.applyProfile(this@AutoGameWatcherService, profile)

                                val canOverlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this@AutoGameWatcherService)
                                if (cfg.autoGameSpace && canOverlay) {
                                    val gsIntent = Intent(this@AutoGameWatcherService, GameSpaceOverlayService::class.java).apply {
                                        putExtra(GameSpaceOverlayService.EXTRA_DEFAULT_MODE, profile.defaultOverlayMode)
                                        putExtra(GameSpaceOverlayService.EXTRA_GAME_PKG, fgPkg)
                                    }
                                    startService(gsIntent)
                                }
                                if (profile.autoHud && canOverlay && !FloatingMonitorService.isRunning) {
                                    startService(Intent(this@AutoGameWatcherService, FloatingMonitorService::class.java))
                                }
                                // Only auto-start logging if explicitly enabled in this game's PerGameProfile
                                if (profile.autoRecord && !GameSessionManager.isRecording) {
                                    val bat = BatteryNetworkCollector.collectBattery(this@AutoGameWatcherService)
                                    val label = runCatching {
                                        packageManager.getApplicationLabel(packageManager.getApplicationInfo(fgPkg, 0)).toString()
                                    }.getOrDefault(fgPkg)
                                    GameSessionManager.startRecording(bat.percent, fgPkg, label)
                                }
                            }
                        } else if (autoActivatedGame != null && !inGrace && (cfg.autoStopOnExit || oneShotWatchOnly)) {
                            nonGameMissCount++
                            // Require 2 consecutive non-game samples (or immediate if Launcher) to close cleanly
                            val isLauncher = fgPkg.contains("launcher", true) || fgPkg.contains("home", true)
                            if (isLauncher || nonGameMissCount >= 2) {
                                autoActivatedGame = null
                                pendingLaunchedPkg = null
                                nonGameMissCount = 0
                                GameProfileManager.restoreAfterGame(this@AutoGameWatcherService)
                                GameSpaceRestoreManager.restoreAll(this@AutoGameWatcherService)
                                VisualStyleOverlayHelper.clear(this@AutoGameWatcherService)
                                EdgeTouchGuardHelper.clear(this@AutoGameWatcherService)
                                if (GameSessionManager.isRecording) {
                                    val saved = GameSessionManager.stopAndSave(this@AutoGameWatcherService)
                                    if (saved != null) {
                                        PostMatchOverlayHelper.showSummaryCard(this@AutoGameWatcherService, saved)
                                    }
                                }
                                if (FloatingMonitorService.isRunning) {
                                    stopService(Intent(this@AutoGameWatcherService, FloatingMonitorService::class.java))
                                }
                                if (GameSpaceOverlayService.isRunning) {
                                    stopService(Intent(this@AutoGameWatcherService, GameSpaceOverlayService::class.java))
                                }
                                if (oneShotWatchOnly && !cfg.autoLaunchHud) {
                                    oneShotWatchOnly = false
                                    handler.post { stopSelf() }
                                    return@execute
                                }
                            }
                        }
                    }

                    handler.post {
                        if (isRunning) handler.postDelayed(this, 1500L)
                    }
                }
            }
        }
    }

    private fun isIgnoredSystemWindow(pkg: String): Boolean {
        return pkg == "com.android.systemui" ||
            pkg.contains("permissioncontroller", ignoreCase = true) ||
            pkg == "android"
    }

    private fun detectForegroundPackage(): String? {
        if (hasUsageAccess(this)) {
            val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            if (usm != null) {
                val now = System.currentTimeMillis()
                val events = usm.queryEvents(now - 10_000L, now)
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
                if (!lastPkg.isNullOrEmpty()) return lastPkg
            }
        }
        if (ShizukuHelper.hasPermission() || ShizukuHelper.hasVerifiedRootAccess()) {
            return ShizukuHelper.readForegroundPackage()
        }
        return null
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        handler.post(pollTask)
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        handler.removeCallbacks(pollTask)
        bgExecutor.shutdownNow()
    }
}
