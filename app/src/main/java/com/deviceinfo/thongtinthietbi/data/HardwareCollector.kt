package com.deviceinfo.thongtinthietbi.data

import android.app.ActivityManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.MediaCodecList
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
import com.deviceinfo.thongtinthietbi.model.CpuCluster
import com.deviceinfo.thongtinthietbi.model.CpuCoreFreq
import com.deviceinfo.thongtinthietbi.model.HardwareInfo
import java.io.File
import kotlin.math.pow
import kotlin.math.sqrt

object HardwareCollector {

    private var prevIdle = 0L
    private var prevTotal = 0L

    fun collect(context: Context): HardwareInfo {
        val coreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val coreFreqs = readCoreFrequencies(coreCount)
        val clusters = readCpuClusters(coreCount)
        val cpuLoad = readCpuLoadPercent()
        val governor = readFirstLine("/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor") ?: "schedutil"

        val socName = if (Build.VERSION.SDK_INT >= 31 && Build.SOC_MODEL != Build.UNKNOWN) {
            "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}".trim()
        } else {
            SystemCollector.getSystemProperty("ro.board.platform").ifEmpty { Build.HARDWARE }
        }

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
            socName = socName,
            socVendor = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MANUFACTURER else Build.MANUFACTURER,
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
            gpuName = SystemCollector.getSystemProperty("ro.hardware.egl").ifEmpty { "Adreno / Mali GPU" },
            gpuVendor = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MANUFACTURER else Build.MANUFACTURER,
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

    private fun readCpuLoadPercent(): Int {
        return try {
            val line = File("/proc/stat").bufferedReader().use { it.readLine() } ?: return 0
            val parts = line.trim().split(Regex("\\s+"))
            if (parts.size < 5) return 0
            val user = parts[1].toLong()
            val nice = parts[2].toLong()
            val sys = parts[3].toLong()
            val idle = parts[4].toLong()
            val iowait = parts.getOrNull(5)?.toLongOrNull() ?: 0L
            val irq = parts.getOrNull(6)?.toLongOrNull() ?: 0L
            val softirq = parts.getOrNull(7)?.toLongOrNull() ?: 0L

            val total = user + nice + sys + idle + iowait + irq + softirq
            val diffTotal = total - prevTotal
            val diffIdle = idle - prevIdle
            prevTotal = total
            prevIdle = idle
            if (diffTotal <= 0) return 15
            (((diffTotal - diffIdle) * 100) / diffTotal).toInt().coerceIn(0, 100)
        } catch (_: Exception) {
            15
        }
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
}
