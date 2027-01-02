package com.infodev.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import androidx.core.content.FileProvider
import com.infodev.model.SystemInfo
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class TopCpuProcess(
    val pid: Int,
    val user: String,
    val cpuPercent: Double,
    val memRes: String,
    val processName: String,
    val isUserApp: Boolean
)

data class WakeLockEntry(
    val name: String,
    val durationText: String,
    val count: Int,
    val isPartial: Boolean
)

data class WakelockReport(
    val hasShellAccess: Boolean,
    val topProcesses: List<TopCpuProcess>,
    val wakeLocks: List<WakeLockEntry>,
    val note: String
)

data class ArtCompileInfo(
    val status: String,
    val reason: String,
    val abi: String,
    val raw: String
)

data class DebloatedAppEntry(
    val packageName: String,
    val appName: String,
    val removedAtMs: Long
)

data class SecurityAuditReport(
    val score: Int,
    val grade: String,
    val hasStrongBox: Boolean,
    val hasHardwareKeystore: Boolean,
    val keystoreDetail: String,
    val widevineLevel: String,
    val hdcpLevel: String,
    val verifiedBoot: String,
    val selinuxStatus: String,
    val enabledAccessibilityServices: List<String>,
    val thirdPartyOverlayApps: List<String>
)

data class LogcatEntry(
    val level: Char,
    val tag: String,
    val pid: String,
    val message: String,
    val rawLine: String
)

object SystemProManager {

    private const val PREF_DEBLOAT_TRASH = "infodev_debloat_trash"
    private const val KEY_TRASH_JSON = "trash_list_json"
    private const val KEYSTORE_PROBE_ALIAS = "infodev_ks_probe"

    private val CRITICAL_PACKAGES = setOf(
        "com.infodev",
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.shell"
    )

    private val PKG_REGEX = Regex("^[a-zA-Z0-9._-]+$")
    private val WAKELOCK_REGEX = Regex("""^(?:Kernel )?Wake lock\s+(?:\S+\s+)?(.+?):\s+(.+?)\s+\((\d+)\s+times?\)""")
    private val LOGCAT_BRIEF_REGEX = Regex("""^([VDIWEFA])/([^(\s]+)\s*\(\s*(\d+)\):\s?(.*)$""")

    // --- Pure Testable Helpers ---

    fun parseTopCpuProcesses(raw: String): List<TopCpuProcess> {
        val out = mutableListOf<TopCpuProcess>()
        raw.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach
            val cols = line.split(Regex("\\s+"))
            if (cols.size < 12) return@forEach
            val pid = cols[0].toIntOrNull() ?: return@forEach
            val user = cols[1]
            val res = cols[5]
            val cpuPct = cols[8].replace(",", ".").toDoubleOrNull() ?: return@forEach
            val args = cols.subList(11, cols.size).joinToString(" ")
            val procName = args.substringBefore(" ").ifBlank { args }
            if (procName == "top" || procName.startsWith("sh ")) return@forEach
            val basePkg = procName.substringBefore(":")
            val isUserApp = user.startsWith("u0_a") && basePkg.contains(".") && !basePkg.startsWith("[")
            out.add(
                TopCpuProcess(
                    pid = pid,
                    user = user,
                    cpuPercent = cpuPct,
                    memRes = res,
                    processName = procName,
                    isUserApp = isUserApp
                )
            )
        }
        return out.sortedByDescending { it.cpuPercent }
    }

    fun parseWakelocks(raw: String): List<WakeLockEntry> {
        val out = mutableListOf<WakeLockEntry>()
        raw.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (!line.contains("Wake lock", ignoreCase = true)) return@forEach
            val isPartial = !line.startsWith("Kernel Wake lock", ignoreCase = true)
            val m = WAKELOCK_REGEX.find(line)
            if (m != null) {
                val name = m.groupValues[1].trim().removePrefix("u0a").trim()
                val dur = m.groupValues[2].trim()
                val count = m.groupValues[3].toIntOrNull() ?: 0
                out.add(WakeLockEntry(name = name, durationText = dur, count = count, isPartial = isPartial))
            } else if (line.contains(":")) {
                val cleaned = line.removePrefix("Kernel Wake lock").removePrefix("Wake lock").trim()
                val name = cleaned.substringBefore(":").trim()
                val rest = cleaned.substringAfter(":").substringBefore("realtime").trim()
                if (name.isNotEmpty() && rest.isNotEmpty()) {
                    out.add(WakeLockEntry(name = name, durationText = rest, count = 0, isPartial = isPartial))
                }
            }
        }
        return out
    }

    fun parseArtCompileStatus(raw: String): ArtCompileInfo {
        val status = Regex("""status=([^\]]+)""").find(raw)?.groupValues?.get(1)?.trim() ?: "unknown"
        val reason = Regex("""reason=([^\]]+)""").find(raw)?.groupValues?.get(1)?.trim() ?: "unknown"
        val abi = Regex("""^\s*([a-z0-9_]+):\s*\[status=""", RegexOption.MULTILINE)
            .find(raw)?.groupValues?.get(1)?.trim() ?: "arm64"
        return ArtCompileInfo(
            status = status,
            reason = reason,
            abi = abi,
            raw = raw.trim().take(240)
        )
    }

    fun classifyAppAbi(libEntries: List<String>, nativeLibDir: String?): String {
        val normalized = libEntries.map { it.lowercase(Locale.US) }.toSet()
        val has64 = normalized.contains("arm64-v8a") || normalized.contains("x86_64")
        val has32 = normalized.contains("armeabi-v7a") || normalized.contains("armeabi") || normalized.contains("x86")
        if (has64 && has32) return "Universal (64/32-bit)"
        if (has64) return "64-bit (arm64-v8a)"
        if (has32) return "32-bit (armeabi-v7a)"

        val dir = nativeLibDir?.lowercase(Locale.US).orEmpty()
        return when {
            dir.contains("arm64") || dir.contains("x86_64") -> "64-bit (arm64-v8a)"
            dir.contains("/arm") || dir.contains("/x86") -> "32-bit (armeabi-v7a)"
            else -> "Java/Kotlin (Độc lập ABI)"
        }
    }

    fun computeSecurityScore(
        hasStrongBox: Boolean,
        hasHardwareKeystore: Boolean,
        isWidevineL1: Boolean,
        isBootLocked: Boolean,
        isSelinuxEnforcing: Boolean,
        accessibilityCount: Int,
        overlayCount: Int
    ): Pair<Int, String> {
        var score = 100
        if (!hasHardwareKeystore) score -= 22
        if (!hasStrongBox) score -= 6
        if (!isWidevineL1) score -= 12
        if (!isBootLocked) score -= 18
        if (!isSelinuxEnforcing) score -= 20
        score -= (accessibilityCount.coerceAtMost(4) * 5)
        score -= ((overlayCount - 3).coerceAtLeast(0).coerceAtMost(6) * 2)
        val clamped = score.coerceIn(0, 100)
        val grade = when {
            clamped >= 88 -> "Bảo mật rất cao"
            clamped >= 70 -> "An toàn"
            clamped >= 50 -> "Cần lưu ý"
            else -> "Rủi ro cao"
        }
        return clamped to grade
    }

    private fun logLevelPriority(c: Char): Int = when (c.uppercaseChar()) {
        'V' -> 0
        'D' -> 1
        'I' -> 2
        'W' -> 3
        'E' -> 4
        'F', 'A' -> 5
        else -> 1
    }

    fun parseLogcatLines(raw: String, minLevel: Char = 'V', query: String = ""): List<LogcatEntry> {
        val minPrio = logLevelPriority(minLevel)
        val q = query.trim().lowercase(Locale.US)
        val out = mutableListOf<LogcatEntry>()
        raw.lineSequence().forEach { line ->
            val trimmed = line.trimEnd()
            if (trimmed.isEmpty() || trimmed.startsWith("--------- beginning of")) return@forEach
            val m = LOGCAT_BRIEF_REGEX.find(trimmed)
            val entry = if (m != null) {
                LogcatEntry(
                    level = m.groupValues[1].first(),
                    tag = m.groupValues[2].trim(),
                    pid = m.groupValues[3].trim(),
                    message = m.groupValues[4],
                    rawLine = trimmed
                )
            } else {
                LogcatEntry(level = 'I', tag = "sys", pid = "", message = trimmed, rawLine = trimmed)
            }
            if (logLevelPriority(entry.level) < minPrio) return@forEach
            if (q.isNotEmpty() && !entry.rawLine.lowercase(Locale.US).contains(q)) return@forEach
            out.add(entry)
        }
        return out
    }

    // --- #9: Wakelocks & Top CPU Drainers ---

    fun collectWakelocksAndDrainers(): WakelockReport {
        if (!ShizukuHelper.hasShizukuOrRoot()) {
            return WakelockReport(
                hasShellAccess = false,
                topProcesses = emptyList(),
                wakeLocks = emptyList(),
                note = "Cần cấp quyền Shizuku hoặc Root để quét top CPU & Wakelock."
            )
        }
        val topRaw = ShizukuHelper.execShellCommand("top -b -n 1 -m 14 2>/dev/null | head -n 22").orEmpty()
        val wlRaw = ShizukuHelper.execShellCommand(
            "dumpsys batterystats --charged 2>/dev/null | awk '/All partial wake locks:/,/^$/' | head -n 20; " +
                "dumpsys batterystats --charged 2>/dev/null | grep 'Kernel Wake lock' | head -n 10"
        ).orEmpty()

        val procs = parseTopCpuProcesses(topRaw).take(10)
        val locks = parseWakelocks(wlRaw).take(12)
        val note = if (procs.isEmpty() && locks.isEmpty()) {
            "Không đọc được dữ liệu từ shell (thử khởi động lại Shizuku)."
        } else {
            "Đã quét ${procs.size} tiến trình CPU • ${locks.size} wakelock."
        }
        return WakelockReport(
            hasShellAccess = true,
            topProcesses = procs,
            wakeLocks = locks,
            note = note
        )
    }

    fun forceStopPackage(rawProcessOrPkg: String): Boolean {
        val pkg = rawProcessOrPkg.substringBefore(":").trim()
        if (!PKG_REGEX.matches(pkg) || pkg in CRITICAL_PACKAGES) return false
        if (!ShizukuHelper.hasShizukuOrRoot()) return false
        val out = ShizukuHelper.execShellCommand("am force-stop $pkg 2>&1; echo EXIT:$?") ?: return false
        return out.contains("EXIT:0")
    }

    // --- #20: Game ART Compile Status & Cache Cleaner ---

    fun queryArtCompileStatus(pkg: String): ArtCompileInfo {
        if (!PKG_REGEX.matches(pkg) || !ShizukuHelper.hasShizukuOrRoot()) {
            return ArtCompileInfo("N/A", "Cần Shizuku/Root", "arm64", "")
        }
        val out = ShizukuHelper.execShellCommand("dumpsys package $pkg 2>/dev/null | grep -m 4 'status='").orEmpty()
        if (out.isBlank()) {
            return ArtCompileInfo("unknown", "Không có dữ liệu dexopt", "arm64", "")
        }
        return parseArtCompileStatus(out)
    }

    fun clearSingleGameCache(pkg: String): Pair<Boolean, String> {
        if (!PKG_REGEX.matches(pkg)) return false to "Package không hợp lệ"
        if (!ShizukuHelper.hasShizukuOrRoot()) return false to "Cần Shizuku hoặc Root"

        val extCleared = ShizukuHelper.execShellCommand(
            "rm -rf /sdcard/Android/data/$pkg/cache/* /sdcard/Android/data/$pkg/code_cache/* 2>&1; echo DONE"
        )?.contains("DONE") == true

        val intCleared = if (ShizukuHelper.hasVerifiedRootAccess()) {
            ShizukuHelper.execRootCommand(
                "rm -rf /data/data/$pkg/cache/* /data/data/$pkg/code_cache/* 2>&1; echo DONE"
            )?.contains("DONE") == true
        } else false

        return when {
            extCleared && intCleared -> true to "Đã dọn sạch cache ngoài & trong (Root) của game!"
            extCleared -> true to "Đã dọn cache ngoài (Android/data/cache)!"
            else -> false to "Không thể dọn cache (kiểm tra quyền Shizuku)"
        }
    }

    // --- #21: Safe Debloater, Freeze & Trash ---

    fun setPackageFrozen(pkg: String, freeze: Boolean): Boolean {
        if (!PKG_REGEX.matches(pkg) || pkg in CRITICAL_PACKAGES) return false
        if (!ShizukuHelper.hasShizukuOrRoot()) return false
        val cmd = if (freeze) "pm disable-user --user 0 $pkg" else "pm enable $pkg"
        val out = ShizukuHelper.execShellCommand("$cmd 2>&1") ?: return false
        return out.contains("new state", ignoreCase = true) || out.contains("enabled", ignoreCase = true) || out.contains("disabled", ignoreCase = true)
    }

    fun uninstallSafeUser0(context: Context, pkg: String, appName: String): Boolean {
        if (!PKG_REGEX.matches(pkg) || pkg in CRITICAL_PACKAGES) return false
        if (!ShizukuHelper.hasShizukuOrRoot()) return false
        val out = ShizukuHelper.execShellCommand("pm uninstall -k --user 0 $pkg 2>&1") ?: return false
        if (out.contains("Success", ignoreCase = true)) {
            val current = loadDebloatTrash(context).filterNot { it.packageName == pkg }.toMutableList()
            current.add(0, DebloatedAppEntry(packageName = pkg, appName = appName, removedAtMs = System.currentTimeMillis()))
            saveDebloatTrash(context, current)
            return true
        }
        return false
    }

    fun restoreDebloatedApp(context: Context, pkg: String): Boolean {
        if (!PKG_REGEX.matches(pkg) || !ShizukuHelper.hasShizukuOrRoot()) return false
        val out = ShizukuHelper.execShellCommand("cmd package install-existing $pkg 2>&1") ?: return false
        if (out.contains("installed", ignoreCase = true) || out.contains("Success", ignoreCase = true)) {
            val remaining = loadDebloatTrash(context).filterNot { it.packageName == pkg }
            saveDebloatTrash(context, remaining)
            return true
        }
        return false
    }

    fun loadDebloatTrash(context: Context): List<DebloatedAppEntry> {
        val raw = context.getSharedPreferences(PREF_DEBLOAT_TRASH, Context.MODE_PRIVATE)
            .getString(KEY_TRASH_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                DebloatedAppEntry(
                    packageName = o.optString("packageName"),
                    appName = o.optString("appName"),
                    removedAtMs = o.optLong("removedAtMs")
                )
            }.filter { it.packageName.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    fun saveDebloatTrash(context: Context, list: List<DebloatedAppEntry>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("packageName", e.packageName)
                    put("appName", e.appName)
                    put("removedAtMs", e.removedAtMs)
                }
            )
        }
        context.getSharedPreferences(PREF_DEBLOAT_TRASH, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TRASH_JSON, arr.toString())
            .apply()
    }

    // --- #22: Deep Security Audit & Watchdog ---

    fun runSecurityAudit(context: Context, sys: SystemInfo): SecurityAuditReport {
        val pm = context.packageManager
        val hasStrongBox = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            pm.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)

        var hasHwKeystore = false
        var ksDetail = "Không xác định"
        runCatching {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (ks.containsAlias(KEYSTORE_PROBE_ALIAS)) ks.deleteEntry(KEYSTORE_PROBE_ALIAS)
            val kpg = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore")
            val spec = KeyGenParameterSpec.Builder(
                KEYSTORE_PROBE_ALIAS,
                KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
            )
                .setDigests(KeyProperties.DIGEST_SHA256)
                .build()
            kpg.initialize(spec)
            val pair = kpg.generateKeyPair()
            val kf = KeyFactory.getInstance(pair.private.algorithm, "AndroidKeyStore")
            val keyInfo = kf.getKeySpec(pair.private, KeyInfo::class.java)
            hasHwKeystore = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                keyInfo.securityLevel == KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT ||
                    keyInfo.securityLevel == KeyProperties.SECURITY_LEVEL_STRONGBOX
            } else {
                @Suppress("DEPRECATION")
                keyInfo.isInsideSecurityHardware
            }
            ksDetail = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                when (keyInfo.securityLevel) {
                    KeyProperties.SECURITY_LEVEL_STRONGBOX -> "StrongBox (Chip bảo mật riêng)"
                    KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT -> "TEE Hardware-backed"
                    else -> "Software Keystore"
                }
            } else {
                if (hasHwKeystore) "Hardware-backed (TEE)" else "Software Keystore"
            }
            ks.deleteEntry(KEYSTORE_PROBE_ALIAS)
        }

        // Accessibility Watchdog
        val accRaw = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        }.getOrNull().orEmpty()
        val accList = accRaw.split(':')
            .map { it.substringBefore('/').trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .map { pkg ->
                runCatching {
                    val label = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                    "$label ($pkg)"
                }.getOrDefault(pkg)
            }

        // Third-party Overlay Watchdog
        val overlayList = runCatching {
            val pkgs = pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
            pkgs.mapNotNull { pi ->
                val ai = pi.applicationInfo ?: return@mapNotNull null
                val isSys = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                if (isSys || pi.packageName == context.packageName) return@mapNotNull null
                val reqs = pi.requestedPermissions ?: return@mapNotNull null
                if ("android.permission.SYSTEM_ALERT_WINDOW" in reqs) {
                    val label = pm.getApplicationLabel(ai).toString()
                    "$label (${pi.packageName})"
                } else null
            }.sorted()
        }.getOrDefault(emptyList())

        val isL1 = sys.widevineSecurityLevel.contains("L1", ignoreCase = true)
        val isBootLocked = !sys.bootloaderState.contains("mở khóa", ignoreCase = true) &&
            !sys.bootloaderState.contains("unlocked", ignoreCase = true)
        val isEnforcing = sys.selinuxStatus.contains("Enforcing", ignoreCase = true)

        val (score, grade) = computeSecurityScore(
            hasStrongBox = hasStrongBox,
            hasHardwareKeystore = hasHwKeystore,
            isWidevineL1 = isL1,
            isBootLocked = isBootLocked,
            isSelinuxEnforcing = isEnforcing,
            accessibilityCount = accList.size,
            overlayCount = overlayList.size
        )

        return SecurityAuditReport(
            score = score,
            grade = grade,
            hasStrongBox = hasStrongBox,
            hasHardwareKeystore = hasHwKeystore,
            keystoreDetail = ksDetail,
            widevineLevel = sys.widevineSecurityLevel,
            hdcpLevel = sys.widevineHdcp,
            verifiedBoot = sys.avbStatus,
            selinuxStatus = sys.selinuxStatus,
            enabledAccessibilityServices = accList,
            thirdPartyOverlayApps = overlayList
        )
    }

    // --- #23: Live Logcat & Root dmesg Viewer ---

    fun readLogcat(
        minLevel: Char = 'W',
        filterQuery: String = "",
        maxLines: Int = 250
    ): Pair<Boolean, List<LogcatEntry>> {
        val safeLines = maxLines.coerceIn(50, 500)
        val elevated = ShizukuHelper.hasShizukuOrRoot()
        val raw = if (elevated) {
            ShizukuHelper.execShellCommand("logcat -d -t $safeLines -v brief 2>/dev/null").orEmpty()
        } else {
            runCatching {
                val proc = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-t", "120", "-v", "brief"))
                val txt = proc.inputStream.bufferedReader().use { it.readText() }
                proc.waitFor()
                txt
            }.getOrDefault("")
        }
        return elevated to parseLogcatLines(raw, minLevel, filterQuery)
    }

    fun readRootDmesg(maxLines: Int = 150): Pair<Boolean, String> {
        if (!ShizukuHelper.hasVerifiedRootAccess()) {
            return false to "Bị khóa: cần quyền Root (su uid=0) để đọc nhân Linux dmesg."
        }
        val safeLines = maxLines.coerceIn(40, 300)
        val out = ShizukuHelper.execRootCommand("dmesg -T 2>/dev/null | tail -n $safeLines || dmesg 2>/dev/null | tail -n $safeLines")
        return if (!out.isNullOrBlank()) {
            true to out.trim()
        } else {
            false to "Không đọc được dmesg từ kernel."
        }
    }

    fun exportLogAndShare(context: Context, content: String, prefix: String): Boolean {
        return runCatching {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val outFile = File(dir, "${prefix}_${stamp}.log")
            outFile.writeText(content)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "InfoDev $prefix log ($stamp)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Xuất file log").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }
}
