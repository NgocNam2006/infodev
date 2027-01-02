package com.infodev

import com.infodev.data.GameSessionRecord
import com.infodev.data.PerGameProfile
import com.infodev.data.ShizukuHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class GameSessionStatsTest {

    @Test
    fun perGameProfile_defaultsAreSafeAndNonIntrusive() {
        val p = PerGameProfile(packageName = "com.example.game")
        assertEquals(0, p.refreshRateHz)
        assertEquals("performance", p.gameMode)
        assertEquals(1.0f, p.downscaleRatio, 0.001f)
        assertEquals(0, p.defaultOverlayMode)
        assertFalse(p.autoRecord)
        assertEquals("web", p.bgMode)
        assertEquals("", p.customBgPath)
        assertEquals("", p.customBgUrl)
        assertEquals(0.45f, p.bgDimAlpha, 0.001f)
        assertEquals(0f, p.bgVerticalBias, 0.001f)
    }

    @Test
    fun gameSessionRecord_holdsOnePercentLowAndStability() {
        val rec = GameSessionRecord(
            id = 1000L,
            startedAtMs = 1000L,
            durationSec = 300,
            gamePackage = "com.riotgames.league",
            gameName = "TFT",
            avgFps = 59.2,
            onePercentLowFps = 52,
            minFps = 48,
            maxFps = 60,
            stabilityScore = 94,
            peakCpuTempC = 64.0,
            peakBatTempC = 37.5,
            avgPowerW = 3.8,
            peakPowerW = 5.1,
            batteryDropPercent = 4,
            fpsHistory = listOf(58, 60, 59, 52),
            tempHistory = listOf(35, 36, 37, 38)
        )
        assertEquals(52, rec.onePercentLowFps)
        assertEquals(94, rec.stabilityScore)
        assertEquals("TFT", rec.gameName)
    }

    @Test
    fun rootControlState_defaultsAreSafeAndUnlockedOnlyWithRoot() {
        val st = ShizukuHelper.RootControlState()
        assertFalse(st.hasRoot)
        assertFalse(st.minFreqBoostActive)
        assertEquals(128, st.readAheadKb)
        assertFalse(st.ioStatsDisabled)
        assertFalse(st.vmGamingActive)
        assertFalse(st.tcpLowLatencyActive)
    }

    @Test
    fun snapGameDownscale_matchesAndroidCmdGameSteps() {
        assertEquals("disable", ShizukuHelper.snapGameDownscale(1.0f))
        assertEquals("disable", ShizukuHelper.snapGameDownscale(0.99f))
        assertEquals("0.9", ShizukuHelper.snapGameDownscale(0.90f))
        assertEquals("0.85", ShizukuHelper.snapGameDownscale(0.85f))
        assertEquals("0.85", ShizukuHelper.snapGameDownscale(0.84f))
        assertEquals("0.7", ShizukuHelper.snapGameDownscale(0.70f))
        assertEquals("0.6", ShizukuHelper.snapGameDownscale(0.60f))
        assertEquals("0.3", ShizukuHelper.snapGameDownscale(0.20f))
        assertEquals("0.35", ShizukuHelper.snapGameDownscale(0.36f))
    }
}
