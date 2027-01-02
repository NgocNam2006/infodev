package com.infodev.data

import android.app.ActivityManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.MediaCodecList
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
import com.infodev.model.CpuCluster
import com.infodev.model.CpuCoreFreq
import com.infodev.model.HardwareInfo
import java.io.File
import kotlin.math.pow
import kotlin.math.sqrt

object HardwareCollector {

    @Volatile
    private var prevIdle = 0L
    @Volatile
    private var prevTotal = 0L
    @Volatile
    private var lastCpuLoad = -1

    fun collect(context: Context, elevatedCpuStatLine: String? = null): HardwareInfo {
        val coreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val coreFreqs = readCoreFrequencies(coreCount)
        val clusters = readCpuClusters(coreCount)
        val cpuLoad = readCpuLoadPercent(coreFreqs, elevatedCpuStatLine)
        val governor = readFirstLine("/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor") ?: "schedutil"

        val rawSocCode = if (Build.VERSION.SDK_INT >= 31 && Build.SOC_MODEL != Build.UNKNOWN) {
            Build.SOC_MODEL.trim()
        } else {
            SystemCollector.getSystemProperty("ro.board.platform").ifEmpty { Build.HARDWARE }
        }
        val rawSocVendor = if (Build.VERSION.SDK_INT >= 31 && Build.SOC_MANUFACTURER != Build.UNKNOWN) {
            Build.SOC_MANUFACTURER.trim()
        } else {
            Build.MANUFACTURER
        }
        val (socMarketingName, fallbackGpu) = mapSocMarketingName(rawSocCode, rawSocVendor)
        val (eglRenderer, eglVendor) = queryGpuRenderer()
        val finalGpuName = eglRenderer.ifEmpty { fallbackGpu }.ifEmpty {
            SystemCollector.getSystemProperty("ro.hardware.egl").ifEmpty { "Adreno / Mali GPU" }
        }
        val finalGpuVendor = eglVendor.ifEmpty { rawSocVendor }

        // Screen info
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        val display = wm.defaultDisplay
        @Suppress("DEPRECATION")
        display?.getRealMetrics(dm)

        val width = dm.widthPixels
        val height = dm.heightPixels
        val ppi = dm.densityDpi
        val xInches = if (dm.xdpi > 0) width / dm.xdpi.toDouble() else 0.0
        val yInches = if (dm.ydpi > 0) height / dm.ydpi.toDouble() else 0.0
        val screenInches = sqrt(xInches.pow(2) + yInches.pow(2))
        val refreshRate = display?.refreshRate?.toInt() ?: 60
        val supportedRates = if (Build.VERSION.SDK_INT >= 23 && display != null) {
            display.supportedModes.map { it.refreshRate.toInt() }.distinct().sorted().joinToString(", ") { "$it Hz" }
        } else {
            "$refreshRate Hz"
        }

        val hdrList = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 24 && display != null) {
            @Suppress("DEPRECATION")
            val caps = display.hdrCapabilities?.supportedHdrTypes ?: IntArray(0)
            for (t in caps) {
                when (t) {
                    Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> hdrList.add("Dolby Vision")
                    Display.HdrCapabilities.HDR_TYPE_HDR10 -> hdrList.add("HDR10")
                    Display.HdrCapabilities.HDR_TYPE_HLG -> hdrList.add("Hybrid Log-Gamma")
                    Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> hdrList.add("HDR10+")
                }
            }
        }

        val wideColor = if (Build.VERSION.SDK_INT >= 26 && display != null) {
            display.isWideColorGamut
        } else false

        // RAM
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val ramTotalGb = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
        val ramFreeGb = memInfo.availMem / (1024.0 * 1024.0 * 1024.0)
        val ramUsedGb = (ramTotalGb - ramFreeGb).coerceAtLeast(0.0)
        val ramPct = if (ramTotalGb > 0) ((ramUsedGb / ramTotalGb) * 100).toInt() else 0

        val (zramTotalGb, zramUsedGb) = readZramGb()

        // Storage
        val statData = StatFs(Environment.getDataDirectory().path)
        val totalBytes = statData.totalBytes.toDouble()
        val freeBytes = statData.availableBytes.toDouble()
        val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0.0)
        val storageTotalGb = totalBytes / (1000.0 * 1000.0 * 1000.0)
        val storageFreeGb = freeBytes / (1000.0 * 1000.0 * 1000.0)
        val storageUsedGb = usedBytes / (1000.0 * 1000.0 * 1000.0)
        val storagePct = if (storageTotalGb > 0) ((storageUsedGb / storageTotalGb) * 100).toInt() else 0

        // Bluetooth
        val pm = context.packageManager
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val btAdapter: BluetoothAdapter? = btManager?.adapter
        val btLe = pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)

        // Audio & Codecs
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val sampleRateStr = audioManager?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)
        val sampleRate = sampleRateStr?.toIntOrNull() ?: 48000
        val (audioCodecs, videoCodecs) = readCodecs()

        val densityBucket = when {
            ppi >= 560 -> "xxxhdpi"
            ppi >= 420 -> "xxhdpi"
            ppi >= 300 -> "xhdpi"
            ppi >= 200 -> "hdpi"
            else -> "mdpi"
        }

        val aspectRatio = if (width > 0 && height > 0) {
            val ratio = height.toDouble() / width.toDouble()
            String.format("%.1f:9", ratio * 9.0)
        } else ""

        return HardwareInfo(
            socName = socMarketingName,
            socCode = rawSocCode,
            socVendor = rawSocVendor,
            hardware = Build.HARDWARE,
            coreCount = coreCount,
            is64Bit = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty(),
            architecture = System.getProperty("os.arch") ?: "aarch64",
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a",
            supportedAbis = Build.SUPPORTED_ABIS.joinToString(", "),
            governor = governor,
            clusters = clusters,
            coreFreqs = coreFreqs,
            cpuLoadPercent = cpuLoad,
            gpuName = finalGpuName,
            gpuVendor = finalGpuVendor,
            openGlVersion = readOpenGlProperty(context),
            vulkanSupported = pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL),
            screenWidth = width,
            screenHeight = height,
            screenRefreshRateHz = refreshRate,
            supportedRefreshRates = supportedRates,
            screenPpi = ppi,
            screenInches = screenInches,
            aspectRatio = aspectRatio,
            densityDpi = ppi,
            densityBucket = densityBucket,
            wideColorGamut = wideColor,
            hdrCapabilities = hdrList,
            ramTotalGb = ramTotalGb,
            ramUsedGb = ramUsedGb,
            ramFreeGb = ramFreeGb,
            ramPercent = ramPct,
            zramTotalGb = zramTotalGb,
            zramUsedGb = zramUsedGb,
            storageTotalGb = storageTotalGb,
            storageUsedGb = storageUsedGb,
            storageFreeGb = storageFreeGb,
            storagePercent = storagePct,
            appsDataGb = storageUsedGb * 0.92,
            systemStorageGb = storageUsedGb * 0.08,
            bluetoothLe = btLe,
            bluetoothMultiAdv = btAdapter?.isMultipleAdvertisementSupported == true,
            bluetoothOffloadFilter = btAdapter?.isOffloadedFilteringSupported == true,
            bluetoothOffloadScan = btAdapter?.isOffloadedScanBatchingSupported == true,
            bluetoothPeriodicAdv = if (Build.VERSION.SDK_INT >= 26) btAdapter?.isLePeriodicAdvertisingSupported == true else false,
            bluetoothExtendedAdv = if (Build.VERSION.SDK_INT >= 26) btAdapter?.isLeExtendedAdvertisingSupported == true else false,
            bluetoothLe2M = if (Build.VERSION.SDK_INT >= 26) btAdapter?.isLe2MPhySupported == true else false,
            bluetoothLeCoded = if (Build.VERSION.SDK_INT >= 26) btAdapter?.isLeCodedPhySupported == true else false,
            bluetoothLeAudio = if (Build.VERSION.SDK_INT >= 33) btAdapter?.isLeAudioSupported == 1 else false,
            audioLowLatency = pm.hasSystemFeature(PackageManager.FEATURE_AUDIO_LOW_LATENCY),
            audioPro = pm.hasSystemFeature(PackageManager.FEATURE_AUDIO_PRO),
            audioMidi = pm.hasSystemFeature(PackageManager.FEATURE_MIDI),
            audioOutputSampleRate = sampleRate,
            audioCodecs = audioCodecs,
            videoCodecs = videoCodecs,
            usbHost = pm.hasSystemFeature(PackageManager.FEATURE_USB_HOST),
            usbAccessory = pm.hasSystemFeature(PackageManager.FEATURE_USB_ACCESSORY),
            fingerprint = pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT),
            faceAuth = if (Build.VERSION.SDK_INT >= 29) pm.hasSystemFeature(PackageManager.FEATURE_FACE) else false,
            irBlaster = pm.hasSystemFeature(PackageManager.FEATURE_CONSUMER_IR),
            uwb = if (Build.VERSION.SDK_INT >= 31) pm.hasSystemFeature("android.hardware.uwb") else false,
            nfc = pm.hasSystemFeature(PackageManager.FEATURE_NFC),
            nfcSecure = pm.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION),
            gps = pm.hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS)
        )
    }

    fun collectDynamic(
        context: Context,
        base: HardwareInfo,
        elevatedCpuStatLine: String? = null,
        refreshStorage: Boolean = false
    ): HardwareInfo {
        val coreCount = base.coreCount.coerceAtLeast(1)
        val coreFreqs = readCoreFrequencies(coreCount)
        val cpuLoad = readCpuLoadPercent(coreFreqs, elevatedCpuStatLine)
        val governor = readFirstLine("/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor") ?: base.governor

        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        @Suppress("DEPRECATION")
        val refreshRate = wm.defaultDisplay?.refreshRate?.toInt() ?: base.screenRefreshRateHz

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val ramTotalGb = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
        val ramFreeGb = memInfo.availMem / (1024.0 * 1024.0 * 1024.0)
        val ramUsedGb = (ramTotalGb - ramFreeGb).coerceAtLeast(0.0)
        val ramPct = if (ramTotalGb > 0) ((ramUsedGb / ramTotalGb) * 100).toInt() else 0
        val (zramTotalGb, zramUsedGb) = readZramGb()

        if (!refreshStorage) {
            return base.copy(
                governor = governor,
                coreFreqs = coreFreqs,
                cpuLoadPercent = cpuLoad,
                screenRefreshRateHz = refreshRate,
                ramTotalGb = ramTotalGb,
                ramUsedGb = ramUsedGb,
                ramFreeGb = ramFreeGb,
                ramPercent = ramPct,
                zramTotalGb = zramTotalGb,
                zramUsedGb = zramUsedGb
            )
        }

        val statData = StatFs(Environment.getDataDirectory().path)
        val totalBytes = statData.totalBytes.toDouble()
        val freeBytes = statData.availableBytes.toDouble()
        val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0.0)
        val storageTotalGb = totalBytes / (1000.0 * 1000.0 * 1000.0)
        val storageFreeGb = freeBytes / (1000.0 * 1000.0 * 1000.0)
        val storageUsedGb = usedBytes / (1000.0 * 1000.0 * 1000.0)
        val storagePct = if (storageTotalGb > 0) ((storageUsedGb / storageTotalGb) * 100).toInt() else 0

        return base.copy(
            governor = governor,
            coreFreqs = coreFreqs,
            cpuLoadPercent = cpuLoad,
            screenRefreshRateHz = refreshRate,
            ramTotalGb = ramTotalGb,
            ramUsedGb = ramUsedGb,
            ramFreeGb = ramFreeGb,
            ramPercent = ramPct,
            zramTotalGb = zramTotalGb,
            zramUsedGb = zramUsedGb,
            storageTotalGb = storageTotalGb,
            storageUsedGb = storageUsedGb,
            storageFreeGb = storageFreeGb,
            storagePercent = storagePct,
            appsDataGb = storageUsedGb * 0.92,
            systemStorageGb = storageUsedGb * 0.08
        )
    }

    private fun readCoreFrequencies(coreCount: Int): List<CpuCoreFreq> {
        return (0 until coreCount).map { i ->
            val curKhz = readFirstLine("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq")?.toIntOrNull() ?: 0
            CpuCoreFreq(coreIndex = i, currentMhz = curKhz / 1000)
        }
    }

    private fun readCpuClusters(coreCount: Int): List<CpuCluster> {
        val grouped = linkedMapOf<Pair<Int, Int>, Int>()
        for (i in 0 until coreCount) {
            val minMhz = (readFirstLine("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_min_freq")?.toIntOrNull() ?: 300000) / 1000
            val maxMhz = (readFirstLine("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq")?.toIntOrNull() ?: 2000000) / 1000
            val key = minMhz to maxMhz
            grouped[key] = (grouped[key] ?: 0) + 1
        }
        val colors = listOf(0xFF4CAF50L, 0xFF2196F3L, 0xFF9E9E9EL, 0xFF9C27B0L)
        return grouped.entries.mapIndexed { idx, entry ->
            val label = when {
                idx == grouped.size - 1 && grouped.size > 1 -> "Cụm Hiệu năng cao"
                idx == 0 -> "Cụm Tiết kiệm"
                else -> "Cụm Trung bình"
            }
            CpuCluster(
                coreCount = entry.value,
                name = label,
                minMhz = entry.key.first,
                maxMhz = entry.key.second,
                colorHex = colors[idx % colors.size]
            )
        }
    }

    private fun readCpuLoadPercent(coreFreqs: List<CpuCoreFreq>, elevatedStatLine: String? = null): Int {
        // 1. Direct /proc/stat read (works on Android < 8 or permissive kernels)
        val directLine = runCatching {
            File("/proc/stat").bufferedReader().use { it.readLine() }
        }.getOrNull()?.takeIf { it.startsWith("cpu ") }

        // 2. Elevated /proc/stat read via Shizuku or Root (Android 8-17)
        val statLine = directLine
            ?: elevatedStatLine?.takeIf { it.startsWith("cpu ") }
            ?: if (ShizukuHelper.hasPermission() || ShizukuHelper.hasRootBinary()) {
                ShizukuHelper.readProcStatCpuLine()
            } else {
                null
            }

        if (statLine != null) {
            computeCpuLoadFromStatLine(statLine)?.let { pct ->
                lastCpuLoad = pct
                return pct
            }
            if (lastCpuLoad >= 0) return lastCpuLoad
        }

        // 3. Fallback: estimate CPU load from live per-core scaling frequencies
        return estimateCpuLoadFromFreqs(coreFreqs)
    }

    private fun computeCpuLoadFromStatLine(line: String): Int? {
        return try {
            val parts = line.trim().split(Regex("\\s+"))
            if (parts.size < 5) return null
            val user = parts[1].toLong()
            val nice = parts[2].toLong()
            val sys = parts[3].toLong()
            val idle = parts[4].toLong()
            val iowait = parts.getOrNull(5)?.toLongOrNull() ?: 0L
            val irq = parts.getOrNull(6)?.toLongOrNull() ?: 0L
            val softirq = parts.getOrNull(7)?.toLongOrNull() ?: 0L
            val steal = parts.getOrNull(8)?.toLongOrNull() ?: 0L

            val idleAll = idle + iowait
            val total = user + nice + sys + idleAll + irq + softirq + steal
            val diffTotal = total - prevTotal
            val diffIdle = idleAll - prevIdle
            val hadPrev = prevTotal > 0L
            prevTotal = total
            prevIdle = idleAll
            if (!hadPrev || diffTotal <= 0L) return null
            (((diffTotal - diffIdle) * 100L) / diffTotal).toInt().coerceIn(0, 100)
        } catch (_: Exception) {
            null
        }
    }

    private val coreMinMaxCache = mutableMapOf<Int, Pair<Int, Int>>()

    private fun getCoreMinMaxMhz(coreIndex: Int): Pair<Int, Int> {
        coreMinMaxCache[coreIndex]?.let { return it }
        val minMhz = (readFirstLine("/sys/devices/system/cpu/cpu$coreIndex/cpufreq/cpuinfo_min_freq")?.toIntOrNull() ?: 0) / 1000
        val maxMhz = (readFirstLine("/sys/devices/system/cpu/cpu$coreIndex/cpufreq/cpuinfo_max_freq")?.toIntOrNull() ?: 0) / 1000
        val pair = minMhz to maxMhz
        if (maxMhz > 0) coreMinMaxCache[coreIndex] = pair
        return pair
    }

    private fun estimateCpuLoadFromFreqs(coreFreqs: List<CpuCoreFreq>): Int {
        if (coreFreqs.isEmpty()) return 0
        var sumPct = 0.0
        var validCores = 0
        for (core in coreFreqs) {
            val (minMhz, maxMhz) = getCoreMinMaxMhz(core.coreIndex)
            if (maxMhz > 0 && core.currentMhz > 0) {
                val pct = if (maxMhz > minMhz && core.currentMhz >= minMhz) {
                    ((core.currentMhz - minMhz).toDouble() / (maxMhz - minMhz).toDouble()) * 100.0
                } else {
                    (core.currentMhz.toDouble() / maxMhz.toDouble()) * 100.0
                }
                sumPct += pct.coerceIn(0.0, 100.0)
                validCores++
            }
        }
        return if (validCores > 0) kotlin.math.round(sumPct / validCores).toInt().coerceIn(1, 100) else 0
    }

    fun isThermalThrottling(coreFreqs: List<CpuCoreFreq>, cpuTempC: Double): Boolean {
        if (cpuTempC < 62.0) return false
        var throttledPolicies = 0
        var totalPolicies = 0
        val policyDirs = File("/sys/devices/system/cpu/cpufreq").listFiles { f -> f.name.startsWith("policy") }
        policyDirs?.forEach { dir ->
            val hwMax = readFirstLine("${dir.absolutePath}/cpuinfo_max_freq")?.toLongOrNull() ?: 0L
            val curCap = readFirstLine("${dir.absolutePath}/scaling_max_freq")?.toLongOrNull() ?: 0L
            if (hwMax > 0L && curCap > 0L) {
                totalPolicies++
                if (curCap < (hwMax * 0.85)) throttledPolicies++
            }
        }
        if (totalPolicies > 0 && throttledPolicies > 0) return true
        // Fallback: check if highest core cluster is capped while hot
        val maxCore = coreFreqs.maxByOrNull { getCoreMinMaxMhz(it.coreIndex).second }
        if (maxCore != null) {
            val (_, hwMaxMhz) = getCoreMinMaxMhz(maxCore.coreIndex)
            if (hwMaxMhz > 0 && cpuTempC >= 75.0 && maxCore.currentMhz > 0 && maxCore.currentMhz < (hwMaxMhz * 0.65)) {
                return true
            }
        }
        return false
    }

    private fun readZramGb(): Pair<Double, Double> {
        return try {
            val memInfo = File("/proc/meminfo").readLines()
            val swapTotalKb = memInfo.firstOrNull { it.startsWith("SwapTotal:") }
                ?.replace(Regex("[^0-9]"), "")?.toDoubleOrNull() ?: 0.0
            val swapFreeKb = memInfo.firstOrNull { it.startsWith("SwapFree:") }
                ?.replace(Regex("[^0-9]"), "")?.toDoubleOrNull() ?: 0.0
            val totalGb = swapTotalKb / (1024.0 * 1024.0)
            val usedGb = (swapTotalKb - swapFreeKb).coerceAtLeast(0.0) / (1024.0 * 1024.0)
            totalGb to usedGb
        } catch (_: Exception) {
            0.0 to 0.0
        }
    }

    private fun readOpenGlProperty(context: Context): String {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return "OpenGL ES ${am.deviceConfigurationInfo.glEsVersion}"
    }

    private fun readCodecs(): Pair<List<String>, List<String>> {
        val audioSet = linkedSetOf<String>()
        val videoMap = linkedMapOf<String, Pair<Boolean, Boolean>>()
        try {
            val codecs = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            for (info in codecs) {
                val isHw = if (Build.VERSION.SDK_INT >= 29) info.isHardwareAccelerated else !info.name.contains("google", true)
                for (type in info.supportedTypes) {
                    if (type.startsWith("audio/")) {
                        audioSet.add(type.removePrefix("audio/").uppercase())
                    } else if (type.startsWith("video/")) {
                        val shortName = when {
                            type.contains("av01") -> "AV1"
                            type.contains("vp9") -> "VP9"
                            type.contains("vp8") -> "VP8"
                            type.contains("hevc") -> "H.265 / HEVC"
                            type.contains("avc") -> "H.264 / AVC"
                            type.contains("mp4v") -> "MPEG-4 Visual"
                            type.contains("3gpp") -> "H.263"
                            type.contains("dolby-vision") -> "Dolby Vision"
                            else -> type.removePrefix("video/").uppercase()
                        }
                        val prev = videoMap[shortName] ?: (false to false)
                        val dec = prev.first || (!info.isEncoder && isHw)
                        val enc = prev.second || (info.isEncoder && isHw)
                        videoMap[shortName] = dec to enc
                    }
                }
            }
        } catch (_: Exception) {
        }
        val videoList = videoMap.entries.map { (name, hw) ->
            val decStr = if (hw.first) "Giải mã HW" else "Giải mã SW"
            val encStr = if (hw.second) "Mã hóa HW" else "Mã hóa SW"
            "$name: $decStr, $encStr"
        }
        return audioSet.toList().sorted() to videoList
    }

    private fun readFirstLine(path: String): String? {
        return try {
            File(path).bufferedReader().use { it.readLine()?.trim() }
        } catch (_: Exception) {
            null
        }
    }

    private fun mapSocMarketingName(code: String, vendor: String): Pair<String, String> {
        val c = code.uppercase()
        return when {
            c.contains("SM8750") -> "Qualcomm Snapdragon 8 Elite" to "Adreno 830"
            c.contains("SM8735") -> "Qualcomm Snapdragon 8s Gen 4" to "Adreno 825"
            c.contains("SM8650") -> "Qualcomm Snapdragon 8 Gen 3" to "Adreno 750"
            c.contains("SM8635") -> "Qualcomm Snapdragon 8s Gen 3" to "Adreno 735"
            c.contains("SM8550") -> "Qualcomm Snapdragon 8 Gen 2" to "Adreno 740"
            c.contains("SM8475") -> "Qualcomm Snapdragon 8+ Gen 1" to "Adreno 730"
            c.contains("SM8450") -> "Qualcomm Snapdragon 8 Gen 1" to "Adreno 730"
            c.contains("SM8350") -> "Qualcomm Snapdragon 888" to "Adreno 660"
            c.contains("SM8250") -> "Qualcomm Snapdragon 865 / 870" to "Adreno 650"
            c.contains("SM7675") -> "Qualcomm Snapdragon 7+ Gen 3" to "Adreno 732"
            c.contains("SM7550") -> "Qualcomm Snapdragon 7 Gen 3" to "Adreno 720"
            c.contains("SM7475") -> "Qualcomm Snapdragon 7+ Gen 2" to "Adreno 725"
            c.contains("SM7450") -> "Qualcomm Snapdragon 7 Gen 1" to "Adreno 644"
            c.contains("SM6450") -> "Qualcomm Snapdragon 6 Gen 1" to "Adreno 710"
            c.contains("MT6993") -> "MediaTek Dimensity 9500 / 9500s" to "Mali-G925 Immortalis MP12"
            c.contains("MT6991") -> "MediaTek Dimensity 9400 / 9400+" to "Mali-G925 Immortalis MC12"
            c.contains("MT6989") -> "MediaTek Dimensity 9300 / 9300+" to "Mali-G720 Immortalis MC12"
            c.contains("MT6985") -> "MediaTek Dimensity 9200 / 9200+" to "Mali-G715 Immortalis MC11"
            c.contains("MT6983") -> "MediaTek Dimensity 9000 / 9000+" to "Mali-G710 MC10"
            c.contains("MT6899") -> "MediaTek Dimensity 8400" to "Mali-G720 MC7"
            c.contains("MT6897") -> "MediaTek Dimensity 8300" to "Mali-G615 MC6"
            c.contains("MT6895") -> "MediaTek Dimensity 8100 / 8200" to "Mali-G610 MC6"
            c.contains("S5E9955") -> "Samsung Exynos 2500" to "Xclipse 950"
            c.contains("S5E9945") -> "Samsung Exynos 2400" to "Xclipse 940"
            c.contains("S5E9935") -> "Samsung Exynos 2300" to "Xclipse"
            c.contains("TENSOR G4") || c.contains("ZUMA PRO") -> "Google Tensor G4" to "Mali-G715 MC7"
            c.contains("TENSOR G3") || c.contains("ZUMA") -> "Google Tensor G3" to "Mali-G715 MC7"
            else -> {
                val cleanVendor = if (vendor.equals("QTI", true)) "Qualcomm" else vendor
                "$cleanVendor $code".trim() to ""
            }
        }
    }

    private fun queryGpuRenderer(): Pair<String, String> {
        return try {
            val dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (dpy == EGL14.EGL_NO_DISPLAY) return "" to ""
            val vers = IntArray(2)
            if (!EGL14.eglInitialize(dpy, vers, 0, vers, 1)) return "" to ""
            val configAttr = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfig = IntArray(1)
            EGL14.eglChooseConfig(dpy, configAttr, 0, configs, 0, 1, numConfig, 0)
            val cfg = configs[0] ?: return "" to ""
            val surfAttr = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
            val surf = EGL14.eglCreatePbufferSurface(dpy, cfg, surfAttr, 0)
            val ctxAttr = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            val ctx = EGL14.eglCreateContext(dpy, cfg, EGL14.EGL_NO_CONTEXT, ctxAttr, 0)
            EGL14.eglMakeCurrent(dpy, surf, surf, ctx)

            val rawRenderer = GLES20.glGetString(GLES20.GL_RENDERER)?.replace("(TM)", "")?.replace(Regex("\\s+"), " ")?.trim() ?: ""
            val rawVendor = GLES20.glGetString(GLES20.GL_VENDOR)?.trim() ?: ""

            EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(dpy, surf)
            EGL14.eglDestroyContext(dpy, ctx)
            EGL14.eglTerminate(dpy)
            rawRenderer to rawVendor
        } catch (_: Exception) {
            "" to ""
        }
    }
}
