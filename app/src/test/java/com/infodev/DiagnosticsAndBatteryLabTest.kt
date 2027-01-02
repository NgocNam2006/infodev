package com.infodev

import com.infodev.data.BatteryLabManager
import com.infodev.data.DiagnosticsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsAndBatteryLabTest {

    @Test
    fun computeThrottlingStats_detectsSevereThrottle() {
        val summary = DiagnosticsEngine.computeThrottlingStats(
            gipsSamples = listOf(100.0, 98.0, 95.0, 62.0, 60.0, 58.0),
            clockRetentionPct = listOf(100, 96, 92, 65, 62, 60)
        )
        assertEquals(41, summary.throttlePercent)
        assertEquals(60, summary.minRetentionPct)
        assertTrue(summary.grade.contains("Throttle", ignoreCase = true))
    }

    @Test
    fun computeGpuBenchStats_calculatesFpsAndScore() {
        val frames = List(98) { 16.67 } + listOf(25.0, 33.33)
        val res = DiagnosticsEngine.computeGpuBenchStats(frames, startTempC = 32.0, peakTempC = 38.5)
        assertTrue(res.avgFps in 56.0..61.0)
        assertEquals(30, res.onePercentLowFps)
        assertEquals(100, res.totalFrames)
        assertEquals(6.5, res.tempDeltaC, 0.01)
        assertTrue(res.score > 2000)
    }

    @Test
    fun gpuLoadSpecFor_scalesMonotonicallyFrom10xTo500x() {
        val list = DiagnosticsEngine.GPU_LOAD_MULTIPLIERS
        assertEquals(listOf(10, 30, 60, 100, 150, 200, 250, 300, 350, 400, 450, 500), list)
        var prevSteps = 0
        var prevTris = 0
        list.forEach { m ->
            val s = DiagnosticsEngine.gpuLoadSpecFor(m)
            assertEquals(m, s.multiplier)
            assertTrue("Steps should increase at ${m}x", s.totalRaymarchSteps > prevSteps)
            assertTrue("Triangles should increase at ${m}x", s.totalTriangles > prevTris)
            prevSteps = s.totalRaymarchSteps
            prevTris = s.totalTriangles
        }
        val maxSpec = DiagnosticsEngine.gpuLoadSpecFor(500)
        assertEquals(640, maxSpec.totalRaymarchSteps)
        assertEquals(268_800, maxSpec.totalTriangles)
    }

    @Test
    fun gradeStorageBench_classifiesUfsTiers() {
        assertEquals("UFS 4.0 / Flagship", DiagnosticsEngine.gradeStorageBench(2800.0, 50000))
        assertEquals("UFS 3.1 / Nhanh", DiagnosticsEngine.gradeStorageBench(1700.0, 20000))
        assertEquals("UFS 2.2 / Khá", DiagnosticsEngine.gradeStorageBench(800.0, 6000))
        assertEquals("eMMC / Cơ bản", DiagnosticsEngine.gradeStorageBench(250.0, 2000))
    }

    @Test
    fun estimateMinutesToFull_handlesChargingAndFull() {
        assertEquals(0, BatteryLabManager.estimateMinutesToFull(100, 5000, 3000))
        assertEquals(-1, BatteryLabManager.estimateMinutesToFull(50, 5000, 50))
        val mins = BatteryLabManager.estimateMinutesToFull(50, 5000, 2500)
        assertTrue(mins in 60..80)
    }

    @Test
    fun computeDrainRatePerHour_validatesWindowAndRate() {
        assertEquals(-1.0, BatteryLabManager.computeDrainRatePerHour(80, 78, 5 * 60_000L), 0.001)
        val rate = BatteryLabManager.computeDrainRatePerHour(90, 86, 4 * 3_600_000L)
        assertEquals(1.0, rate, 0.01)
    }

    @Test
    fun classifyChargerProtocol_detectsPpsAndSlowCable() {
        val pps = BatteryLabManager.classifyChargerProtocol(
            plugType = "ac",
            rawUsbType = "USB_PD PPS",
            maxVoltageV = 11.0,
            maxCurrentMa = 6000,
            livePowerW = 55.0,
            batteryPercent = 40
        )
        assertEquals("Củ sạc (Nguồn AC)", pps.plugLabel)
        assertEquals("Sạc siêu nhanh", pps.protocolName)
        assertEquals("USB-PD / PPS", pps.subProtocol)
        assertEquals(66.0, pps.negotiatedMaxWattW, 0.1)

        val usb = BatteryLabManager.classifyChargerProtocol("usb", "", 5.0, 500, 2.5, 50)
        assertEquals("Cổng USB (Máy tính / Hub)", usb.plugLabel)
        val wireless = BatteryLabManager.classifyChargerProtocol("wireless", "", 0.0, 0, 10.0, 50)
        assertEquals("Sạc không dây", wireless.plugLabel)
        val dock = BatteryLabManager.classifyChargerProtocol("dock", "", 0.0, 0, 5.0, 50)
        assertEquals("Đế sạc (Dock)", dock.plugLabel)

        val slow = BatteryLabManager.classifyChargerProtocol(
            plugType = "ac",
            rawUsbType = "PD",
            maxVoltageV = 9.0,
            maxCurrentMa = 3000,
            livePowerW = 5.0,
            batteryPercent = 35
        )
        assertTrue(slow.cableVerdict.startsWith("Cảnh báo: Hỗ trợ"))
    }

    @Test
    fun classifyChargerProtocol_detectsOemProtocolsAndSubtitle() {
        val mi = BatteryLabManager.classifyChargerProtocol(
            plugType = "ac",
            rawUsbType = "USB_PD PPS",
            maxVoltageV = 17.0,
            maxCurrentMa = 4500,
            livePowerW = 11.9,
            batteryPercent = 70,
            deviceBrand = "Redmi Xiaomi"
        )
        assertEquals("HyperCharge (MiPPS)", mi.protocolName)
        assertTrue(mi.subProtocol.contains("PPS"))

        val ufcs = BatteryLabManager.classifyChargerProtocol(
            plugType = "ac",
            rawUsbType = "UFCS PD",
            maxVoltageV = 11.0,
            maxCurrentMa = 4000,
            livePowerW = 33.0,
            batteryPercent = 40
        )
        assertEquals("UFCS", ufcs.protocolName)
        assertTrue(ufcs.subProtocol.contains("PD"))

        val vooc = BatteryLabManager.classifyChargerProtocol(
            plugType = "ac",
            rawUsbType = "SUPERVOOC",
            maxVoltageV = 11.0,
            maxCurrentMa = 6500,
            livePowerW = 60.0,
            batteryPercent = 30
        )
        assertEquals("SuperVOOC", vooc.protocolName)

        val flash = BatteryLabManager.classifyChargerProtocol(
            plugType = "ac",
            rawUsbType = "FLASHCHARGE QC",
            maxVoltageV = 11.0,
            maxCurrentMa = 4000,
            livePowerW = 36.0,
            batteryPercent = 35
        )
        assertEquals("FlashCharge", flash.protocolName)
        assertTrue(flash.subProtocol.contains("QC"))

        val scp = BatteryLabManager.classifyChargerProtocol(
            plugType = "ac",
            rawUsbType = "SCP",
            maxVoltageV = 10.0,
            maxCurrentMa = 4000,
            livePowerW = 35.0,
            batteryPercent = 45
        )
        assertEquals("SuperCharge (SCP)", scp.protocolName)
    }
}
