package com.infodev.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class GameSessionRecord(
    val id: Long,
    val startedAtMs: Long,
    val durationSec: Int,
    val gamePackage: String = "",
    val gameName: String = "",
    val avgFps: Double,
    val onePercentLowFps: Int,
    val minFps: Int,
    val maxFps: Int,
    val avgFrameTimeMs: Double = 0.0,
    val jitterMs: Double = 0.0,
    val frameDrops: Int = 0,
    val stabilityScore: Int = 100,
    val peakCpuTempC: Double,
    val peakBatTempC: Double,
    val throttledSamples: Int = 0,
    val throttleStartCpuTempC: Double? = null,
    val throttleStartBatTempC: Double? = null,
    val avgPowerW: Double,
    val peakPowerW: Double,
    val batteryDropPercent: Int,
    val fpsHistory: List<Int>,
    val tempHistory: List<Int>
)

object GameSessionManager {
    private const val FILE_NAME = "game_sessions.json"

    @Volatile
    var isRecording: Boolean = false
        private set

    @Volatile
    var currentStartMs: Long = 0L
        private set

    private var startBatLevel: Int = 0
    private var lastBatLevel: Int = 0
    private var activePackage: String = ""
    private var activeGameName: String = ""
    private val fpsSamples = mutableListOf<Int>()
    private val frameTimeSamples = mutableListOf<Double>()
    private val jitterSamples = mutableListOf<Double>()
    private val cpuTempSamples = mutableListOf<Double>()
    private val batTempSamples = mutableListOf<Double>()
    private val powerSamples = mutableListOf<Double>()
    private var throttledCount: Int = 0
    private var firstThrottleCpuTemp: Double? = null
    private var firstThrottleBatTemp: Double? = null

    @Synchronized
    fun startRecording(currentBatLevel: Int, gamePackage: String = "", gameName: String = "") {
        currentStartMs = System.currentTimeMillis()
        startBatLevel = currentBatLevel
        lastBatLevel = currentBatLevel
        activePackage = gamePackage
        activeGameName = gameName
        fpsSamples.clear()
        frameTimeSamples.clear()
        jitterSamples.clear()
        cpuTempSamples.clear()
        batTempSamples.clear()
        powerSamples.clear()
        throttledCount = 0
        firstThrottleCpuTemp = null
        firstThrottleBatTemp = null
        isRecording = true
    }

    @Synchronized
    fun setActiveGame(pkg: String, name: String) {
        if (activePackage.isEmpty() && pkg.isNotEmpty()) {
            activePackage = pkg
            activeGameName = name
        }
    }

    @Synchronized
    fun addSample(
        fps: Int?,
        frameTimeMs: Double? = null,
        jitterMs: Double? = null,
        cpuTempC: Double,
        batTempC: Double,
        powerW: Double,
        batLevel: Int,
        isThrottling: Boolean = false
    ) {
        if (!isRecording) return
        if (fps != null && fps > 0) fpsSamples.add(fps)
        if (frameTimeMs != null && frameTimeMs > 0.0) frameTimeSamples.add(frameTimeMs)
        if (jitterMs != null && jitterMs >= 0.0) jitterSamples.add(jitterMs)
        cpuTempSamples.add(cpuTempC)
        batTempSamples.add(batTempC)
        powerSamples.add(abs(powerW))
        lastBatLevel = batLevel
        if (isThrottling) {
            throttledCount++
            if (firstThrottleCpuTemp == null) firstThrottleCpuTemp = cpuTempC
            if (firstThrottleBatTemp == null) firstThrottleBatTemp = batTempC
        }
    }

    @Synchronized
    fun stopAndSave(context: Context): GameSessionRecord? {
        if (!isRecording) return null
        isRecording = false
        val durationSec = (((System.currentTimeMillis() - currentStartMs) / 1000L).toInt()).coerceAtLeast(1)
        if (cpuTempSamples.isEmpty() && fpsSamples.isEmpty()) return null

        val sortedFps = fpsSamples.sorted()
        val avgFps = if (sortedFps.isNotEmpty()) sortedFps.average() else 0.0
        val onePctCount = (sortedFps.size * 0.01).toInt().coerceAtLeast(1)
        val onePctLow = if (sortedFps.isNotEmpty()) sortedFps.take(onePctCount).average().toInt() else 0
        val minFps = sortedFps.firstOrNull() ?: 0
        val maxFps = sortedFps.lastOrNull() ?: 0

        val avgFt = if (frameTimeSamples.isNotEmpty()) {
            frameTimeSamples.average()
        } else if (avgFps > 0.0) {
            1000.0 / avgFps
        } else 0.0

        val avgJitter = if (jitterSamples.isNotEmpty()) jitterSamples.average() else 0.0
        val dropThreshold = if (avgFps >= 48.0) (avgFps * 0.78).toInt() else 25
        val drops = fpsSamples.count { it in 1 until dropThreshold }

        val stability = if (fpsSamples.size >= 2 && avgFps > 0.0) {
            val lowRatio = (onePctLow.toDouble() / avgFps).coerceIn(0.0, 1.0)
            val dropPenalty = ((drops.toDouble() / fpsSamples.size) * 40.0).coerceIn(0.0, 40.0)
            val jitterPenalty = (avgJitter * 1.5).coerceIn(0.0, 20.0)
            ((lowRatio * 100.0) - dropPenalty * 0.5 - jitterPenalty * 0.5).toInt().coerceIn(10, 100)
        } else 100

        val peakCpu = cpuTempSamples.maxOrNull() ?: 0.0
        val peakBat = batTempSamples.maxOrNull() ?: 0.0
        val avgPower = if (powerSamples.isNotEmpty()) powerSamples.average() else 0.0
        val peakPower = powerSamples.maxOrNull() ?: 0.0
        val batDrop = (startBatLevel - lastBatLevel).coerceAtLeast(0)

        val record = GameSessionRecord(
            id = currentStartMs,
            startedAtMs = currentStartMs,
            durationSec = durationSec,
            gamePackage = activePackage,
            gameName = activeGameName,
            avgFps = avgFps,
            onePercentLowFps = onePctLow,
            minFps = minFps,
            maxFps = maxFps,
            avgFrameTimeMs = avgFt,
            jitterMs = avgJitter,
            frameDrops = drops,
            stabilityScore = stability,
            peakCpuTempC = peakCpu,
            peakBatTempC = peakBat,
            throttledSamples = throttledCount,
            throttleStartCpuTempC = firstThrottleCpuTemp,
            throttleStartBatTempC = firstThrottleBatTemp,
            avgPowerW = avgPower,
            peakPowerW = peakPower,
            batteryDropPercent = batDrop,
            fpsHistory = downsample(fpsSamples, 48),
            tempHistory = downsample(cpuTempSamples.map { it.toInt() }, 48)
        )

        val all = loadSessions(context).toMutableList()
        all.add(0, record)
        saveSessions(context, all.take(25))
        return record
    }

    private fun downsample(list: List<Int>, maxPoints: Int): List<Int> {
        if (list.size <= maxPoints) return list
        val step = list.size.toDouble() / maxPoints
        return List(maxPoints) { idx -> list[(idx * step).toInt().coerceIn(0, list.lastIndex)] }
    }

    fun loadSessions(context: Context): List<GameSessionRecord> {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val fArr = o.optJSONArray("fpsHistory") ?: JSONArray()
                val tArr = o.optJSONArray("tempHistory") ?: JSONArray()
                GameSessionRecord(
                    id = o.optLong("id"),
                    startedAtMs = o.optLong("startedAtMs"),
                    durationSec = o.optInt("durationSec"),
                    gamePackage = o.optString("gamePackage", ""),
                    gameName = o.optString("gameName", ""),
                    avgFps = o.optDouble("avgFps"),
                    onePercentLowFps = o.optInt("onePercentLowFps"),
                    minFps = o.optInt("minFps"),
                    maxFps = o.optInt("maxFps"),
                    avgFrameTimeMs = o.optDouble("avgFrameTimeMs", 0.0),
                    jitterMs = o.optDouble("jitterMs", 0.0),
                    frameDrops = o.optInt("frameDrops", 0),
                    stabilityScore = o.optInt("stabilityScore", 100),
                    peakCpuTempC = o.optDouble("peakCpuTempC"),
                    peakBatTempC = o.optDouble("peakBatTempC"),
                    throttledSamples = o.optInt("throttledSamples", 0),
                    throttleStartCpuTempC = if (o.has("throttleStartCpuTempC")) o.optDouble("throttleStartCpuTempC") else null,
                    throttleStartBatTempC = if (o.has("throttleStartBatTempC")) o.optDouble("throttleStartBatTempC") else null,
                    avgPowerW = o.optDouble("avgPowerW"),
                    peakPowerW = o.optDouble("peakPowerW"),
                    batteryDropPercent = o.optInt("batteryDropPercent"),
                    fpsHistory = List(fArr.length()) { j -> fArr.optInt(j) },
                    tempHistory = List(tArr.length()) { j -> tArr.optInt(j) }
                )
            }
        }.getOrDefault(emptyList())
    }

    fun deleteSession(context: Context, id: Long) {
        val remaining = loadSessions(context).filterNot { it.id == id }
        saveSessions(context, remaining)
    }

    private fun saveSessions(context: Context, list: List<GameSessionRecord>) {
        val arr = JSONArray()
        list.forEach { s -> arr.put(toJson(s)) }
        runCatching { File(context.filesDir, FILE_NAME).writeText(arr.toString()) }
    }

    fun toJson(s: GameSessionRecord): JSONObject {
        return JSONObject().apply {
            put("id", s.id)
            put("startedAtMs", s.startedAtMs)
            put("durationSec", s.durationSec)
            put("gamePackage", s.gamePackage)
            put("gameName", s.gameName)
            put("avgFps", s.avgFps)
            put("onePercentLowFps", s.onePercentLowFps)
            put("minFps", s.minFps)
            put("maxFps", s.maxFps)
            put("avgFrameTimeMs", s.avgFrameTimeMs)
            put("jitterMs", s.jitterMs)
            put("frameDrops", s.frameDrops)
            put("stabilityScore", s.stabilityScore)
            put("peakCpuTempC", s.peakCpuTempC)
            put("peakBatTempC", s.peakBatTempC)
            put("throttledSamples", s.throttledSamples)
            s.throttleStartCpuTempC?.let { put("throttleStartCpuTempC", it) }
            s.throttleStartBatTempC?.let { put("throttleStartBatTempC", it) }
            put("avgPowerW", s.avgPowerW)
            put("peakPowerW", s.peakPowerW)
            put("batteryDropPercent", s.batteryDropPercent)
            put("fpsHistory", JSONArray(s.fpsHistory))
            put("tempHistory", JSONArray(s.tempHistory))
        }
    }

    fun shareSessionJson(context: Context, session: GameSessionRecord) {
        runCatching {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(session.startedAtMs))
            val outFile = File(dir, "InfoDev_Session_$stamp.json")
            outFile.writeText(toJson(session).toString(2))
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "InfoDev Game Session — Avg ${String.format("%.1f", session.avgFps)} FPS | 1% Low ${session.onePercentLowFps} FPS | Stability ${session.stabilityScore}% | Peak CPU ${String.format("%.0f", session.peakCpuTempC)}°C"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Xuất báo cáo phiên chơi game").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
