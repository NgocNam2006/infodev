package com.infodev.service

import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.infodev.R
import com.infodev.data.GameSpaceRestoreManager
import com.infodev.data.ShizukuHelper

/** Quick Settings Tile 1: Toggle Không gian trò chơi (Game Space Overlay) */
class GameSpaceTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        if (GameSpaceOverlayService.isRunning) {
            stopService(Intent(this, GameSpaceOverlayService::class.java))
            syncTile(false)
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivityAndCollapseCompat(permIntent)
                return
            }
            startService(Intent(this, GameSpaceOverlayService::class.java))
            syncTile(true)
        }
    }

    private fun syncTile(forceState: Boolean? = null) {
        val t = qsTile ?: return
        val active = forceState ?: GameSpaceOverlayService.isRunning
        t.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = "Game Space"
        t.icon = Icon.createWithResource(this, R.mipmap.ic_launcher)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            t.subtitle = if (active) "Đang bật" else "Đang tắt"
        }
        t.updateTile()
    }
}

/** Quick Settings Tile 2: Toggle Cửa sổ nổi HUD Telemetry */
class FloatingHudTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        if (FloatingMonitorService.isRunning) {
            stopService(Intent(this, FloatingMonitorService::class.java))
            syncTile(false)
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivityAndCollapseCompat(permIntent)
                return
            }
            startService(Intent(this, FloatingMonitorService::class.java))
            syncTile(true)
        }
    }

    private fun syncTile(forceState: Boolean? = null) {
        val t = qsTile ?: return
        val active = forceState ?: FloatingMonitorService.isRunning
        t.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = "HUD Monitor"
        t.icon = Icon.createWithResource(this, R.mipmap.ic_launcher)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            t.subtitle = if (active) "Đang chạy" else "Đang tắt"
        }
        t.updateTile()
    }
}

/** Quick Settings Tile 3: Toggle Boost Mode ⚡ (Shizuku/Root) */
class BoostModeTileService : TileService() {

    companion object {
        @Volatile
        var boostActive = false
    }

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        val hasElev = ShizukuHelper.hasPermission() || ShizukuHelper.hasVerifiedRootAccess()
        if (!hasElev) {
            Toast.makeText(this, "Boost ⚡ cần cấp quyền Shizuku hoặc Root", Toast.LENGTH_SHORT).show()
            syncTile()
            return
        }
        val next = !boostActive
        boostActive = next
        syncTile()
        Thread {
            if (next) {
                GameSpaceRestoreManager.markChanged(
                    applicationContext,
                    "changedFixedPerf",
                    "changedWifiLl",
                    "changedBlurs",
                    "changedRefreshRate"
                )
                ShizukuHelper.setFixedPerformanceMode(true)
                ShizukuHelper.setWifiLowLatency(true, applicationContext)
                ShizukuHelper.setDisableWindowBlurs(true)
                ShizukuHelper.setPeakRefreshRate(120)
                ShizukuHelper.trimBackgroundApps()
            } else {
                GameSpaceRestoreManager.restoreAll(applicationContext)
            }
        }.start()
    }

    private fun syncTile() {
        val t = qsTile ?: return
        t.state = if (boostActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = "Boost ⚡"
        t.icon = Icon.createWithResource(this, R.mipmap.ic_launcher)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            t.subtitle = if (boostActive) "Đang kích hoạt" else "Cân bằng"
        }
        t.updateTile()
    }
}

private fun TileService.startActivityAndCollapseCompat(intent: Intent) {
    if (Build.VERSION.SDK_INT >= 34) {
        val pi = android.app.PendingIntent.getActivity(
            this,
            0,
            intent,
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )
        startActivityAndCollapse(pi)
    } else {
        @Suppress("DEPRECATION")
        startActivityAndCollapse(intent)
    }
}
