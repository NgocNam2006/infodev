package com.infodev

import com.infodev.data.BackupAndSnapshotManager
import com.infodev.data.DevicePerfSnapshot
import com.infodev.data.GameSessionManager
import com.infodev.data.GameSessionRecord
import com.infodev.data.SystemProManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemProAndBackupTest {

    @Test
    fun parseTopCpuProcesses_parsesAndSortsRealAndroid17Output() {
        val raw = """
            Tasks: 900 total, 7 running
              PID USER         PR  NI VIRT  RES  SHR S[%CPU] %MEM     TIME+ ARGS
            25365 u0_a347      10 -10  41G 239M 162M S  150   2.1  45:21.86 com.agy.mod
            15232 u0_a384      -2   0  19G 391M 259M R 50.0   3.4   0:06.68 com.zing.zalo
             2127 system       -3   0  13G  58M  37M R 45.0   0.5 297:29.70 surfaceflinger
            15872 shell        20   0  10G 3.6M 2.4M R 12.5   0.0   0:00.07 top -b -n 1 -m 8
        """.trimIndent()

        val list = SystemProManager.parseTopCpuProcesses(raw)
        assertEquals(3, list.size) // excludes 'top'
        assertEquals("com.agy.mod", list[0].processName)
        assertTrue(list[0].isUserApp)
        assertEquals(150.0, list[0].cpuPercent, 0.01)
        assertEquals("surfaceflinger", list[2].processName)
        assertFalse(list[2].isUserApp)
    }

    @Test
    fun parseWakelocks_parsesKernelAndPartialLocks() {
        val raw = """
            Kernel Wake lock qcom_rx_wakelock: 2m 39s 885ms (1618 times) realtime
            Wake lock u0a123 *gms_scheduler*: 12s 400ms (14 times) realtime
        """.trimIndent()
        val locks = SystemProManager.parseWakelocks(raw)
        assertEquals(2, locks.size)
        assertFalse(locks[0].isPartial)
        assertEquals(1618, locks[0].count)
        assertTrue(locks[1].isPartial)
        assertEquals(14, locks[1].count)
    }

    @Test
    fun parseArtCompileStatus_extractsFields() {
        val raw = "      arm64: [status=speed-profile] [reason=baseline] [primary-abi]"
        val info = SystemProManager.parseArtCompileStatus(raw)
        assertEquals("speed-profile", info.status)
        assertEquals("baseline", info.reason)
        assertEquals("arm64", info.abi)
    }

    @Test
    fun classifyAppAbi_handlesAllVariants() {
        assertEquals("64-bit (arm64-v8a)", SystemProManager.classifyAppAbi(listOf("arm64-v8a"), null))
        assertEquals("32-bit (armeabi-v7a)", SystemProManager.classifyAppAbi(listOf("armeabi-v7a"), null))
        assertEquals("Universal (64/32-bit)", SystemProManager.classifyAppAbi(listOf("arm64-v8a", "armeabi-v7a"), null))
        assertEquals("64-bit (arm64-v8a)", SystemProManager.classifyAppAbi(emptyList(), "/data/app/x/lib/arm64"))
        assertEquals("Java/Kotlin (Độc lập ABI)", SystemProManager.classifyAppAbi(emptyList(), "/data/app/x/lib"))
    }

    @Test
    fun computeSecurityScore_differentiatesStrongVsDegraded() {
        val (strong, strongGrade) = SystemProManager.computeSecurityScore(
            hasStrongBox = true,
            hasHardwareKeystore = true,
            isWidevineL1 = true,
            isBootLocked = true,
            isSelinuxEnforcing = true,
            accessibilityCount = 0,
            overlayCount = 1
        )
        assertEquals(100, strong)
        assertEquals("Bảo mật rất cao", strongGrade)

        val (weak, weakGrade) = SystemProManager.computeSecurityScore(
            hasStrongBox = false,
            hasHardwareKeystore = false,
            isWidevineL1 = false,
            isBootLocked = false,
            isSelinuxEnforcing = false,
            accessibilityCount = 2,
            overlayCount = 8
        )
        assertTrue(weak < 50)
        assertEquals("Rủi ro cao", weakGrade)
    }

    @Test
    fun parseLogcatLines_filtersByLevelAndKeyword() {
        val raw = """
            --------- beginning of main
            I/com.infodev( 5940): Sticky GC complete
            W/AudioTrack( 1234): Underrun detected
            E/GameEngine( 7777): Shader compile failed
        """.trimIndent()

        val warnsAndUp = SystemProManager.parseLogcatLines(raw, minLevel = 'W', query = "")
        assertEquals(2, warnsAndUp.size)

        val filtered = SystemProManager.parseLogcatLines(raw, minLevel = 'V', query = "shader")
        assertEquals(1, filtered.size)
        assertEquals('E', filtered[0].level)
        assertEquals("GameEngine", filtered[0].tag)
    }

    @Test
    fun advancedFrameMetricsAndCsvExport_areAccurate() {
        val fps = listOf(120, 118, 60, 35, 119, 120)
        val fts = listOf(8.3, 8.5, 16.6, 28.5, 8.4, 8.3)
        val adv = GameSessionManager.computeAdvancedFrameMetrics(fps, fts, stutterThresholdMs = 25.0)
        assertEquals(35, adv.pointOnePercentLowFps)
        assertEquals(16.66, adv.stutterPercent, 0.2)

        val rec = GameSessionRecord(
            id = 1L,
            startedAtMs = 1700000000000L,
            durationSec = 120,
            gamePackage = "com.example.game",
            gameName = "Delta, Force",
            avgFps = 95.5,
            onePercentLowFps = 62,
            minFps = 35,
            maxFps = 120,
            peakCpuTempC = 68.0,
            peakBatTempC = 39.5,
            avgPowerW = 5.4,
            peakPowerW = 7.2,
            batteryDropPercent = 3,
            fpsHistory = listOf(90, 95, 100),
            tempHistory = listOf(60, 64, 68),
            pointOnePercentLowFps = 35,
            stutterPercent = 1.5,
            frameTimeHistory = listOf(11, 10, 10)
        )
        val csv = GameSessionManager.buildSessionCsv(rec)
        assertTrue(csv.contains("# Game,Delta  Force"))
        assertTrue(csv.contains("sample_index,fps,frametime_ms,cpu_temp_c"))
        assertTrue(csv.contains("0,90,11,60"))
    }

    @Test
    fun backupValidationAndSnapshotCompare_workCorrectly() {
        val validJson = """{"schemaVersion":1,"appVersion":"1.3.4.3","prefs":{"infodev_app_prefs":{"theme":{"t":"str","v":"dark"}}}}"""
        assertTrue(BackupAndSnapshotManager.validateBackupJson(validJson).isSuccess)
        assertEquals(1, BackupAndSnapshotManager.validateBackupJson(validJson).getOrThrow())
        assertTrue(BackupAndSnapshotManager.validateBackupJson("""{"foo":"bar"}""").isFailure)

        val a = DevicePerfSnapshot("1", "Stock", 1L, "OS4.0", "6.1", "Android 17", "SD8s4", 98, 34.0, 22, 120.0, 5000, 55.0, 2100.0, 40000, 20.0, "TFT", 60.0, 50)
        val b = DevicePerfSnapshot("2", "KernelX", 2L, "OS4.1", "6.1+", "Android 17", "SD8s4", 98, 33.0, 12, 130.0, 5800, 64.0, 2400.0, 45000, 22.0, "TFT", 68.0, 58)
        val d = BackupAndSnapshotManager.compareSnapshots(a, b)
        assertEquals(800, d.gpuScoreDiff)
        assertEquals(-10, d.cpuThrottleDiff)
        assertEquals(300.0, d.seqReadDiffMbps, 0.01)
        assertEquals(5000, d.rand4kDiffIops)
        assertEquals(8.0, d.gameAvgFpsDiff, 0.01)
    }
}
