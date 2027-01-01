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
import com.infodev.data.GameSuitePrefs
import com.infodev.data.ShizukuHelper
import java.util.concurrent.Executors

class AutoGameWatcherService : Service() {

    companion object {
        @Volatile
        var isRunning = false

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

    private val pollTask = object : Runnable {
        override fun run() {
            if (!isRunning) return
            bgExecutor.execute {
                val cfg = GameSuitePrefs.load(this@AutoGameWatcherService)
                if (cfg.autoLaunchHud && cfg.gamePackages.isNotEmpty()) {
                    val fgPkg = detectForegroundPackage()
                    if (!fgPkg.isNullOrEmpty() && fgPkg != packageName && fgPkg != "com.android.systemui") {
                        if (cfg.gamePackages.contains(fgPkg)) {
                            if (autoActivatedGame != fgPkg) {
                                autoActivatedGame = fgPkg
                                val profile = GameProfileManager.getProfile(this@AutoGameWatcherService, fgPkg)
                                GameProfileManager.applyProfile(this@AutoGameWatcherService, profile)
                                val canOverlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this@AutoGameWatcherService)
                                if (cfg.autoGameSpace && canOverlay && !GameSpaceOverlayService.isRunning) {
                                    startService(Intent(this@AutoGameWatcherService, GameSpaceOverlayService::class.java))
                                }
                                if (profile.autoHud && canOverlay && !FloatingMonitorService.isRunning) {
                                    startService(Intent(this@AutoGameWatcherService, FloatingMonitorService::class.java))
                                }
                                if ((cfg.autoRecordSession || profile.autoRecord) && !GameSessionManager.isRecording) {
                                    val bat = BatteryNetworkCollector.collectBattery(this@AutoGameWatcherService)
                                    val label = runCatching {
                                        packageManager.getApplicationLabel(packageManager.getApplicationInfo(fgPkg, 0)).toString()
                                    }.getOrDefault(fgPkg)
                                    GameSessionManager.startRecording(bat.percent, fgPkg, label)
                                }
                            }
                        } else if (autoActivatedGame != null && cfg.autoStopOnExit) {
                            autoActivatedGame = null
                            GameProfileManager.restoreAfterGame(this@AutoGameWatcherService)
                            if (GameSessionManager.isRecording) {
                                GameSessionManager.stopAndSave(this@AutoGameWatcherService)
                            }
                            if (FloatingMonitorService.isRunning) {
                                stopService(Intent(this@AutoGameWatcherService, FloatingMonitorService::class.java))
                            }
                            if (GameSpaceOverlayService.isRunning) {
                                stopService(Intent(this@AutoGameWatcherService, GameSpaceOverlayService::class.java))
                            }
                        }
                    }
                }
                handler.post {
                    if (isRunning) handler.postDelayed(this, 2000L)
                }
            }
        }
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
        if (ShizukuHelper.hasPermission() || ShizukuHelper.hasRootBinary()) {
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
