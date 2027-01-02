package com.infodev.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.infodev.model.DeviceDashboardState
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DevicePerfSnapshot(
    val id: String,
    val label: String,
    val createdAtMs: Long,
    val romVersion: String,
    val kernelVersion: String,
    val androidVersion: String,
    val cpuModel: String,
    val batteryHealthPct: Int,
    val batteryTempC: Double,
    val cpuThrottleDropPct: Int,
    val cpuPeakGips: Double,
    val gpuScore: Int,
    val gpuAvgFps: Double,
    val seqReadMbps: Double,
    val rand4kReadIops: Int,
    val ramCopyGbps: Double,
    val lastGameName: String,
    val lastGameAvgFps: Double,
    val lastGameOnePctLow: Int
)

data class SnapshotDelta(
    val gpuScoreDiff: Int,
    val cpuThrottleDiff: Int,
    val seqReadDiffMbps: Double,
    val rand4kDiffIops: Int,
    val batteryHealthDiff: Int,
    val gameAvgFpsDiff: Double
)

object BackupAndSnapshotManager {
    const val BACKUP_SCHEMA_VERSION = 1
    private const val MAX_BACKUP_JSON_BYTES = 2 * 1024 * 1024
    private const val SNAPSHOT_FILE = "perf_snapshots.json"
    private const val PREF_LATEST_BENCH = "infodev_latest_bench"

    // Exact SharedPreferences names discovered across app/src/main/
    val BACKUP_PREF_NAMES = listOf(
        "infodev_app_prefs",
        "infodev_game_suite",
        "infodev_per_game_profiles",
        "infodev_hud_v2",
        "infodev_battery_lab",
        "infodev_thermal_rules",
        "infodev_network_lab",
        "infodev_debloat_trash",
        PREF_LATEST_BENCH
    )

    // --- Pure Testable Helpers ---

    fun validateBackupJson(jsonStr: String): Result<Int> {
        return runCatching {
            require(jsonStr.length <= MAX_BACKUP_JSON_BYTES) {
                "File sao lưu vượt quá giới hạn an toàn 2 MB."
            }
            val root = JSONObject(jsonStr)
            val schema = root.optInt("schemaVersion", -1)
            require(schema >= 1) { "File JSON không phải bản sao lưu InfoDev hợp lệ (thiếu schemaVersion)." }
            val prefsObj = root.optJSONObject("prefs")
                ?: throw IllegalArgumentException("File sao lưu thiếu mục 'prefs'.")
            prefsObj.length()
        }
    }

    fun compareSnapshots(a: DevicePerfSnapshot, b: DevicePerfSnapshot): SnapshotDelta {
        return SnapshotDelta(
            gpuScoreDiff = b.gpuScore - a.gpuScore,
            cpuThrottleDiff = b.cpuThrottleDropPct - a.cpuThrottleDropPct,
            seqReadDiffMbps = b.seqReadMbps - a.seqReadMbps,
            rand4kDiffIops = b.rand4kReadIops - a.rand4kReadIops,
            batteryHealthDiff = b.batteryHealthPct - a.batteryHealthPct,
            gameAvgFpsDiff = b.lastGameAvgFps - a.lastGameAvgFps
        )
    }

    // --- #24: Export / Import All InfoDev Config JSON ---

    fun exportAllConfigJson(context: Context, appVersion: String = "1.3.4.5"): String {
        val prefsRoot = JSONObject()
        BACKUP_PREF_NAMES.forEach { prefName ->
            val sp = context.getSharedPreferences(prefName, Context.MODE_PRIVATE)
            val all = sp.all
            if (all.isNotEmpty()) {
                val bucket = JSONObject()
                all.forEach { (k, v) ->
                    val entry = JSONObject()
                    when (v) {
                        is String -> {
                            entry.put("t", "str")
                            entry.put("v", v)
                        }
                        is Int -> {
                            entry.put("t", "int")
                            entry.put("v", v)
                        }
                        is Long -> {
                            entry.put("t", "long")
                            entry.put("v", v)
                        }
                        is Float -> {
                            entry.put("t", "float")
                            entry.put("v", v.toDouble())
                        }
                        is Boolean -> {
                            entry.put("t", "bool")
                            entry.put("v", v)
                        }
                        is Set<*> -> {
                            entry.put("t", "set")
                            val arr = JSONArray()
                            v.forEach { item -> if (item is String) arr.put(item) }
                            entry.put("v", arr)
                        }
                    }
                    if (entry.has("t")) bucket.put(k, entry)
                }
                prefsRoot.put(prefName, bucket)
            }
        }
        return JSONObject().apply {
            put("schemaVersion", BACKUP_SCHEMA_VERSION)
            put("appVersion", appVersion)
            put("exportedAtMs", System.currentTimeMillis())
            put("prefs", prefsRoot)
        }.toString(2)
    }

    fun importAllConfigJson(context: Context, jsonStr: String): Result<Int> {
        val valid = validateBackupJson(jsonStr)
        if (valid.isFailure) return Result.failure(valid.exceptionOrNull()!!)
        return runCatching {
            val root = JSONObject(jsonStr)
            val prefsObj = root.getJSONObject("prefs")
            var restoredKeys = 0
            val allowed = BACKUP_PREF_NAMES.toSet()
            val names = prefsObj.keys()
            while (names.hasNext()) {
                val prefName = names.next()
                if (prefName !in allowed) continue
                val bucket = prefsObj.optJSONObject(prefName) ?: continue
                val editor = context.getSharedPreferences(prefName, Context.MODE_PRIVATE).edit()
                val keys = bucket.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val entry = bucket.optJSONObject(key) ?: continue
                    when (entry.optString("t")) {
                        "str" -> {
                            editor.putString(key, entry.optString("v"))
                            restoredKeys++
                        }
                        "int" -> {
                            editor.putInt(key, entry.optInt("v"))
                            restoredKeys++
                        }
                        "long" -> {
                            editor.putLong(key, entry.optLong("v"))
                            restoredKeys++
                        }
                        "float" -> {
                            editor.putFloat(key, entry.optDouble("v").toFloat())
                            restoredKeys++
                        }
                        "bool" -> {
                            editor.putBoolean(key, entry.optBoolean("v"))
                            restoredKeys++
                        }
                        "set" -> {
                            val arr = entry.optJSONArray("v") ?: JSONArray()
                            val set = mutableSetOf<String>()
                            for (i in 0 until arr.length()) {
                                set.add(arr.optString(i))
                            }
                            editor.putStringSet(key, set)
                            restoredKeys++
                        }
                    }
                }
                editor.apply()
            }
            // Reload in-memory AppPrefs state so theme/language apply immediately
            AppPrefs.load(context)
            restoredKeys
        }
    }

    fun shareBackupJson(context: Context): Boolean {
        return runCatching {
            val json = exportAllConfigJson(context)
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val outFile = File(dir, "InfoDev_Backup_$stamp.json")
            outFile.writeText(json)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "Bản sao lưu cấu hình InfoDev ($stamp)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Chia sẻ bản sao lưu JSON").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }

    // --- #25: Latest Bench Recording & ROM/Kernel Snapshots ---

    fun recordLatestCpuBench(context: Context, summary: CpuThrottleSummary) {
        context.getSharedPreferences(PREF_LATEST_BENCH, Context.MODE_PRIVATE).edit()
            .putInt("cpuThrottleDropPct", summary.throttlePercent)
            .putFloat("cpuPeakGips", summary.peakGips.toFloat())
            .apply()
    }

    fun recordLatestGpuBench(context: Context, result: GpuBenchResult) {
        context.getSharedPreferences(PREF_LATEST_BENCH, Context.MODE_PRIVATE).edit()
            .putInt("gpuScore", result.score)
            .putFloat("gpuAvgFps", result.avgFps.toFloat())
            .apply()
    }

    fun recordLatestStorageBench(context: Context, result: StorageRamBenchResult) {
        context.getSharedPreferences(PREF_LATEST_BENCH, Context.MODE_PRIVATE).edit()
            .putFloat("seqReadMbps", result.seqReadMbps.toFloat())
            .putInt("rand4kReadIops", result.rand4kReadIops)
            .putFloat("ramCopyGbps", result.ramCopyGbps.toFloat())
            .apply()
    }

    fun captureCurrentSnapshot(
        context: Context,
        state: DeviceDashboardState,
        customLabel: String
    ): DevicePerfSnapshot {
        val sp = context.getSharedPreferences(PREF_LATEST_BENCH, Context.MODE_PRIVATE)
        val latestGame = GameSessionManager.loadSessions(context).firstOrNull()
        val now = System.currentTimeMillis()
        val stamp = SimpleDateFormat("dd/MM HH:mm", Locale.US).format(Date(now))
        val snap = DevicePerfSnapshot(
            id = now.toString(),
            label = customLabel.trim().ifBlank { "Bản chụp $stamp" },
            createdAtMs = now,
            romVersion = state.system.romVersion.ifBlank { state.system.buildId },
            kernelVersion = state.system.kernelVersion.substringBefore(" ").ifBlank { state.system.kernelVersion.take(32) },
            androidVersion = state.system.androidVersion,
            cpuModel = state.hardware.socName.ifBlank { state.hardware.socCode },
            batteryHealthPct = state.battery.healthPercent,
            batteryTempC = state.battery.temperatureC,
            cpuThrottleDropPct = sp.getInt("cpuThrottleDropPct", 0),
            cpuPeakGips = sp.getFloat("cpuPeakGips", 0f).toDouble(),
            gpuScore = sp.getInt("gpuScore", 0),
            gpuAvgFps = sp.getFloat("gpuAvgFps", 0f).toDouble(),
            seqReadMbps = sp.getFloat("seqReadMbps", 0f).toDouble(),
            rand4kReadIops = sp.getInt("rand4kReadIops", 0),
            ramCopyGbps = sp.getFloat("ramCopyGbps", 0f).toDouble(),
            lastGameName = latestGame?.gameName.orEmpty(),
            lastGameAvgFps = latestGame?.avgFps ?: 0.0,
            lastGameOnePctLow = latestGame?.onePercentLowFps ?: 0
        )
        val list = loadSnapshots(context).toMutableList()
        list.add(0, snap)
        saveSnapshots(context, list.take(25))
        return snap
    }

    fun loadSnapshots(context: Context): List<DevicePerfSnapshot> {
        val f = File(context.filesDir, SNAPSHOT_FILE)
        if (!f.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(f.readText())
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                DevicePerfSnapshot(
                    id = o.optString("id"),
                    label = o.optString("label"),
                    createdAtMs = o.optLong("createdAtMs"),
                    romVersion = o.optString("romVersion"),
                    kernelVersion = o.optString("kernelVersion"),
                    androidVersion = o.optString("androidVersion"),
                    cpuModel = o.optString("cpuModel"),
                    batteryHealthPct = o.optInt("batteryHealthPct"),
                    batteryTempC = o.optDouble("batteryTempC"),
                    cpuThrottleDropPct = o.optInt("cpuThrottleDropPct"),
                    cpuPeakGips = o.optDouble("cpuPeakGips"),
                    gpuScore = o.optInt("gpuScore"),
                    gpuAvgFps = o.optDouble("gpuAvgFps"),
                    seqReadMbps = o.optDouble("seqReadMbps"),
                    rand4kReadIops = o.optInt("rand4kReadIops"),
                    ramCopyGbps = o.optDouble("ramCopyGbps"),
                    lastGameName = o.optString("lastGameName"),
                    lastGameAvgFps = o.optDouble("lastGameAvgFps"),
                    lastGameOnePctLow = o.optInt("lastGameOnePctLow")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun deleteSnapshot(context: Context, id: String) {
        saveSnapshots(context, loadSnapshots(context).filterNot { it.id == id })
    }

    private fun saveSnapshots(context: Context, list: List<DevicePerfSnapshot>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("label", s.label)
                    put("createdAtMs", s.createdAtMs)
                    put("romVersion", s.romVersion)
                    put("kernelVersion", s.kernelVersion)
                    put("androidVersion", s.androidVersion)
                    put("cpuModel", s.cpuModel)
                    put("batteryHealthPct", s.batteryHealthPct)
                    put("batteryTempC", s.batteryTempC)
                    put("cpuThrottleDropPct", s.cpuThrottleDropPct)
                    put("cpuPeakGips", s.cpuPeakGips)
                    put("gpuScore", s.gpuScore)
                    put("gpuAvgFps", s.gpuAvgFps)
                    put("seqReadMbps", s.seqReadMbps)
                    put("rand4kReadIops", s.rand4kReadIops)
                    put("ramCopyGbps", s.ramCopyGbps)
                    put("lastGameName", s.lastGameName)
                    put("lastGameAvgFps", s.lastGameAvgFps)
                    put("lastGameOnePctLow", s.lastGameOnePctLow)
                }
            )
        }
        runCatching { File(context.filesDir, SNAPSHOT_FILE).writeText(arr.toString()) }
    }
}
