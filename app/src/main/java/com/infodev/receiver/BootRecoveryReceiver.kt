package com.infodev.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.infodev.data.GameProfileManager
import com.infodev.data.GameSpaceRestoreManager

/**
 * Ensures any temporary Boost / Ultra / GameProfile changes are safely restored to baseline
 * if the device reboots or crashes unexpectedly while optimizations were active.
 */
class BootRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val pendingResult = goAsync()
            val appCtx = context.applicationContext
            Thread {
                try {
                    if (GameSpaceRestoreManager.hasPendingChanges(appCtx)) {
                        GameSpaceRestoreManager.restoreAll(appCtx)
                    }
                    GameProfileManager.restoreAfterGame(appCtx)
                } finally {
                    pendingResult.finish()
                }
            }.start()
        }
    }
}
