package com.infodev

import com.infodev.data.FloatingHudConfig
import com.infodev.data.HudPillFormatter
import com.infodev.data.HudValueTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatingHudFormatterTest {

    @Test
    fun defaultConfig_showsAllRequestedMetricsInSingleRowWithNoChinese() {
        val cfg = FloatingHudConfig()
        assertEquals("single_row", cfg.layoutMode)
        assertTrue(cfg.textSizeSp <= 10.0f)

        val items = HudPillFormatter.buildSingleRowItems(
            cfg = cfg,
            cpuPct = 70,
            cpuTempC = 66.0,
            gpuPct = 48,
            gpuTempC = 58.0,
            ramPct = 71,
            batPct = 84,
            batTempC = 35.0,
            isCharging = false,
            powerW = 5.9,
            currentMa = -1450,
            frameTimeMs = 16.6,
            netKbps = 250.0,
            matchElapsedSec = 95,
            throttling = false
        )

        val cpu = items.first { it.label == "CPU" }
        assertEquals("70% 66°", cpu.value)
        assertEquals(HudValueTone.AMBER, cpu.tone)

        val gpu = items.first { it.label == "GPU" }
        assertEquals("48% 58°", gpu.value)

        val ram = items.first { it.label == "RAM" }
        assertEquals("71%", ram.value)

        val pin = items.first { it.label == "PIN" }
        assertEquals("84% 35°", pin.value)

        val pwr = items.first { it.label == "XẢ" }
        assertEquals("-5.9W", pwr.value)

        // Ensure zero Chinese characters and zero newlines
        val cjkRegex = Regex("[\\u4E00-\\u9FFF]")
        items.forEach {
            assertFalse("Chinese detected in label: ${it.label}", cjkRegex.containsMatchIn(it.label))
            assertFalse("Chinese detected in value: ${it.value}", cjkRegex.containsMatchIn(it.value))
            assertFalse(it.label.contains('\n'))
            assertFalse(it.value.contains('\n'))
        }
    }

    @Test
    fun individualToggles_hideAndShowEachSubMetricCleanly() {
        val cfg = FloatingHudConfig(
            showCpu = false,
            showCpuTemp = true,
            showGpu = false,
            showGpuTemp = true,
            showRam = false,
            showBatPercent = true,
            showBatTemp = false,
            showPowerW = true
        )
        val items = HudPillFormatter.buildSingleRowItems(
            cfg = cfg,
            cpuPct = 50,
            cpuTempC = 60.0,
            gpuPct = 40,
            gpuTempC = 55.0,
            ramPct = 62,
            batPct = 90,
            batTempC = 34.0,
            isCharging = true,
            powerW = 18.4,
            currentMa = 4500,
            frameTimeMs = null,
            netKbps = 0.0,
            matchElapsedSec = 0,
            throttling = false
        )

        assertEquals("60°", items.first { it.label == "CPU" }.value)
        assertEquals("55°", items.first { it.label == "GPU" }.value)
        assertTrue(items.none { it.label == "RAM" })
        assertEquals("90%", items.first { it.label == "PIN" }.value)
        val chg = items.first { it.label == "SẠC" }
        assertEquals("+18.4W", chg.value)
        assertEquals(HudValueTone.EMERALD, chg.tone)
    }

    @Test
    fun disablingPowerAndGpu_omitsBothEntries() {
        val cfg = FloatingHudConfig(
            showGpu = false,
            showGpuTemp = false,
            showPowerW = false,
            showBatPercent = false,
            showBatTemp = false
        )
        val items = HudPillFormatter.buildSingleRowItems(
            cfg = cfg,
            cpuPct = 20,
            cpuTempC = 40.0,
            gpuPct = 30,
            gpuTempC = 38.0,
            ramPct = 55,
            batPct = 70,
            batTempC = 32.0,
            isCharging = false,
            powerW = 3.0,
            currentMa = -700,
            frameTimeMs = null,
            netKbps = 0.0,
            matchElapsedSec = 0,
            throttling = false
        )
        assertEquals(2, items.size) // only CPU and RAM
    }
}
