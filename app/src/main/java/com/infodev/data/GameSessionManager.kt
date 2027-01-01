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
    val avgFps: Double,
    val onePercentLowFps: Int,
    val minFps: Int,
    val maxFps: Int,
    val peakCpuTempC: Double,
    val peakBatTempC: Double,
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

    private var startMs: Long = 0L
    private var startBatLevel: Int = 0
    private var lastBatLevel: Int = 0
    private val fpsSamples = mutableListOf<Int>()
    private val cpuTempSamples = mutableListOf<Double>()
    private val batTempSamples = mutableListOf<Double>()
    private val powerSamples = mutableListOf<Double>()

    @Synchronized
    fun startRecording(currentBatLevel: Int) {
        startMs = System.currentTimeMillis()
        startBatLevel = currentBatLevel
        lastBatLevel = currentBatLevel
        fpsSamples.clear()
        cpuTempSamples.clear()
        batTempSamples.clear()
        powerSamples.clear()
        isRecording = true
    }

    @Synchronized
    fun addSample(fps: Int?, cpuTempC: Double, batTempC: Double, powerW: Double, batLevel: Int) {
        if (!isRecording) return
        if (fps != null && fps > 0) fpsSamples.add(fps)
        cpuTempSamples.add(cpuTempC)
        batTempSamples.add(batTempC)
        powerSamples.add(abs(powerW))
        lastBatLevel = batLevel
    }

    @Synchronized
    fun stopAndSave(context: Context): GameSessionRecord? {
        if (!isRecording) return null
        isRecording = false
        val durationSec = (((System.currentTimeMillis() - startMs) / 1000L).toInt()).coerceAtLeast(1)
        if (cpuTempSamples.isEmpty() && fpsSamples.isEmpty()) return null

        val sortedFps = fpsSamples.sorted()
        val avgFps = if (sortedFps.isNotEmpty()) sortedFps.average() else 0.0
        val onePctCount = (sortedFps.size * 0.01).toInt().coerceAtLeast(1)
        val onePctLow = if (sortedFps.isNotEmpty()) sortedFps.take(onePctCount).average().toInt() else 0
        val minFps = sortedFps.firstOrNull() ?: 0
        val maxFps = sortedFps.lastOrNull() ?: 0

        val peakCpu = cpuTempSamples.maxOrNull() ?: 0.0
        val peakBat = batTempSamples.maxOrNull() ?: 0.0
        val avgPower = if (powerSamples.isNotEmpty()) powerSamples.average() else 0.0
        val peakPower = powerSamples.maxOrNull() ?: 0.0
        val batDrop = (startBatLevel - lastBatLevel).coerceAtLeast(0)

        val record = GameSessionRecord(
            id = startMs,
            startedAtMs = startMs,
            durationSec = durationSec,
            avgFps = avgFps,
            onePercentLowFps = onePctLow,
            minFps = minFps,
            maxFps = maxFps,
            peakCpuTempC = peakCpu,
            peakBatTempC = peakBat,
            avgPowerW = avgPower,
            peakPowerW = peakPower,
            batteryDropPercent = batDrop,
            fpsHistory = downsample(fpsSamples, 48),
            tempHistory = downsample(cpuTempSamples.map { it.toInt() }, 48)
        )

        val all = loadSessions(context).toMutableList()
        all.add(0, record)
        saveSessions(context, all.take(20))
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
                    avgFps = o.optDouble("avgFps"),
                    onePercentLowFps = o.optInt("onePercentLowFps"),
                    minFps = o.optInt("minFps"),
                    maxFps = o.optInt("maxFps"),
                    peakCpuTempC = o.optDouble("peakCpuTempC"),
                    peakBatTempC = o.optDouble("peakBatTempC"),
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
            put("avgFps", s.avgFps)
            put("onePercentLowFps", s.onePercentLowFps)
            put("minFps", s.minFps)
            put("maxFps", s.maxFps)
            put("peakCpuTempC", s.peakCpuTempC)
            put("peakBatTempC", s.peakBatTempC)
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
                    "InfoDev Game Session — Avg ${String.format("%.1f", session.avgFps)} FPS | 1% Low ${session.onePercentLowFps} FPS | Peak CPU ${String.format("%.0f", session.peakCpuTempC)}°C | Peak Pin ${String.format("%.1f", session.peakBatTempC)}°C"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Xuất báo cáo phiên chơi game").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
