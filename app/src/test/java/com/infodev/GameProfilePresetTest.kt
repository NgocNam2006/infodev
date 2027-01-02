package com.infodev

import com.infodev.data.GameProfileManager
import com.infodev.data.PerGameProfile
import com.infodev.service.EdgeTouchGuardHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class GameProfilePresetTest {

    @Test
    fun resolveGpuPreset_returnsExpectedConfigForAllFivePresets() {
        val def = GameProfileManager.resolveGpuPreset("default")
        assertEquals(1.0f, def.downscaleRatio, 0.001f)
        assertEquals(0, def.refreshRateHz)
        assertEquals("standard", def.gameMode)

        val bat = GameProfileManager.resolveGpuPreset("battery")
        assertEquals(0.70f, bat.downscaleRatio, 0.001f)
        assertEquals(60, bat.refreshRateHz)
        assertEquals("battery", bat.gameMode)

        val bal = GameProfileManager.resolveGpuPreset("balanced")
        assertEquals(0.85f, bal.downscaleRatio, 0.001f)
        assertEquals(90, bal.refreshRateHz)
        assertEquals("standard", bal.gameMode)

        val hq = GameProfileManager.resolveGpuPreset("high_quality")
        assertEquals(1.0f, hq.downscaleRatio, 0.001f)
        assertEquals(120, hq.refreshRateHz)
        assertEquals("performance", hq.gameMode)

        val cust = GameProfileManager.resolveGpuPreset("custom", customDownscale = 0.60f, customHz = 90, customDriver = "angle")
        assertEquals(0.60f, cust.downscaleRatio, 0.001f)
        assertEquals(90, cust.refreshRateHz)
        assertEquals("angle", cust.driverMode)
    }

    @Test
    fun perGameProfile_hasSafeStudioDefaults() {
        val p = PerGameProfile(packageName = "com.example.game")
        assertEquals("none", p.visualStyle)
        assertEquals("default", p.gpuPreset)
        assertEquals(0, p.defaultOverlayMode)
        assertEquals(1, p.touchTrackingLevel)
        assertEquals(1, p.touchAntiJitterLevel)
        assertEquals(1, p.edgeRejectLevel)
        assertFalse(p.rootTouchBoostEnabled)
        assertEquals(12, EdgeTouchGuardHelper.edgeGuardWidthDp(0))
        assertEquals(22, EdgeTouchGuardHelper.edgeGuardWidthDp(1))
        assertEquals(34, EdgeTouchGuardHelper.edgeGuardWidthDp(2))
    }
}
