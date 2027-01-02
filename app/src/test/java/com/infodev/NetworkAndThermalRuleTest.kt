package com.infodev

import com.infodev.data.NetworkLabManager
import com.infodev.data.ThermalRuleAction
import com.infodev.data.ThermalRuleConfig
import com.infodev.data.ThermalRuleEngine
import org.junit.Assert.assertEquals
import org.junit.Test

class NetworkAndThermalRuleTest {

    @Test
    fun gradePingMs_classifiesLatencyAndLoss() {
        assertEquals("Xuất sắc", NetworkLabManager.gradePingMs(22, 0))
        assertEquals("Tốt", NetworkLabManager.gradePingMs(48, 0))
        assertEquals("Trung bình", NetworkLabManager.gradePingMs(80, 0))
        assertEquals("Cao", NetworkLabManager.gradePingMs(120, 0))
        assertEquals("Lag", NetworkLabManager.gradePingMs(40, 20))
        assertEquals("Mất gói", NetworkLabManager.gradePingMs(-1, 100))
    }

    @Test
    fun recommendBestWifiChannel_avoidsCrowdedChannels() {
        val crowded24 = listOf(1 to -45, 2 to -50, 6 to -55, 6 to -60)
        assertEquals(11, NetworkLabManager.recommendBestWifiChannel(crowded24, "2.4"))

        val crowded5 = listOf(36 to -50, 40 to -52, 44 to -55, 48 to -55, 149 to -55, 153 to -58, 157 to -60)
        assertEquals(161, NetworkLabManager.recommendBestWifiChannel(crowded5, "5"))
    }

    @Test
    fun bandConverters_mapLteAndNrBands() {
        assertEquals("B3 (1800 MHz)", NetworkLabManager.earfcnToLteBand(1300))
        assertEquals("B1 (2100 MHz)", NetworkLabManager.earfcnToLteBand(100))
        assertEquals("B40 (2300 MHz)", NetworkLabManager.earfcnToLteBand(39000))
        assertEquals("n78 (3500 MHz)", NetworkLabManager.nrarfcnToNrBand(632000))
        assertEquals("n41 (2500 MHz)", NetworkLabManager.nrarfcnToNrBand(510000))
        assertEquals("n28 (700 MHz)", NetworkLabManager.nrarfcnToNrBand(155000))
    }

    @Test
    fun gradeBufferbloat_matchesStandardTiers() {
        assertEquals("A+", NetworkLabManager.gradeBufferbloat(20, 22))
        assertEquals("A", NetworkLabManager.gradeBufferbloat(20, 38))
        assertEquals("B", NetworkLabManager.gradeBufferbloat(20, 65))
        assertEquals("C", NetworkLabManager.gradeBufferbloat(20, 140))
        assertEquals("D", NetworkLabManager.gradeBufferbloat(20, 280))
        assertEquals("F", NetworkLabManager.gradeBufferbloat(20, 520))
    }

    @Test
    fun evaluateThermalRule_respectsHysteresis() {
        val cfg = ThermalRuleConfig(enabled = true, hotTriggerTempC = 41.0, coolRestoreTempC = 37.5)
        assertEquals(ThermalRuleAction.NONE, ThermalRuleEngine.evaluateThermalRule(cfg, 39.5, false))
        assertEquals(ThermalRuleAction.STEP_DOWN_HOT, ThermalRuleEngine.evaluateThermalRule(cfg, 41.2, false))
        assertEquals(ThermalRuleAction.NONE, ThermalRuleEngine.evaluateThermalRule(cfg, 41.5, true))
        assertEquals(ThermalRuleAction.NONE, ThermalRuleEngine.evaluateThermalRule(cfg, 38.5, true))
        assertEquals(ThermalRuleAction.RESTORE_COOL, ThermalRuleEngine.evaluateThermalRule(cfg, 37.4, true))

        val disabled = cfg.copy(enabled = false)
        assertEquals(ThermalRuleAction.NONE, ThermalRuleEngine.evaluateThermalRule(disabled, 45.0, false))
    }
}
