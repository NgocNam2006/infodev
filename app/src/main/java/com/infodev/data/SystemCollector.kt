package com.infodev.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.media.MediaDrm
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import com.infodev.model.AppCounts
import com.infodev.model.SystemInfo
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

object SystemCollector {

    fun collect(context: Context): SystemInfo {
        val uptimeMs = SystemClock.elapsedRealtime()
        val awakeMs = SystemClock.uptimeMillis()
        val deepSleepMs = (uptimeMs - awakeMs).coerceAtLeast(0L)
        val deepSleepPct = if (uptimeMs > 0) ((deepSleepMs * 100) / uptimeMs).toInt() else 0

        val widevineInfo = readWidevineInfo()
        val kernel = readKernelVersion()
        val activeSlot = getSystemProperty("ro.boot.slot_suffix")
        val treble = getSystemProperty("ro.treble.enabled") == "true"
        val dynamicPart = getSystemProperty("ro.boot.dynamic_partitions") == "true"
        val abUpdate = getSystemProperty("ro.build.ab_update") == "true"
        val bootloader = getSystemProperty("ro.boot.flash.locked")
        val bootloaderText = when (bootloader) {
            "1" -> "Đã khóa"
            "0" -> "Đã mở khóa"
            else -> "Không xác định"
        }

        val usbDebug = try {
            Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        } catch (_: Exception) {
            false
        }
        val devOptions = try {
            Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
        } catch (_: Exception) {
            false
        }

        val playServicesVersion = try {
            val pInfo = context.packageManager.getPackageInfo("com.google.android.gms", 0)
            pInfo.versionName ?: "Không có"
        } catch (_: Exception) {
            "Không có"
        }

        val buildDateFormatted = try {
            val sdf = SimpleDateFormat("dd 'thg' MM, yyyy HH:mm:ss", Locale("vi", "VN"))
            sdf.format(Date(Build.TIME))
        } catch (_: Exception) {
            ""
        }

        val rootExists = listOf("/system/bin/su", "/system/xbin/su", "/sbin/su").any { File(it).exists() }
        val romInfo = detectRomInfo()

        return SystemInfo(
            deviceDisplayName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
            model = Build.MODEL,
            product = Build.PRODUCT,
            device = Build.DEVICE,
            board = Build.BOARD,
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            brand = Build.BRAND.replaceFirstChar { it.uppercase() },
            sku = if (Build.VERSION.SDK_INT >= 31) Build.SKU else Build.HARDWARE,
            baseband = Build.getRadioVersion() ?: "Không xác định",
            androidVersion = "Android ${Build.VERSION.RELEASE}",
            androidCodename = getAndroidCodename(Build.VERSION.SDK_INT),
            apiLevel = Build.VERSION.SDK_INT,
            securityPatch = Build.VERSION.SECURITY_PATCH,
            buildId = Build.DISPLAY,
            buildDate = buildDateFormatted,
            arch = System.getProperty("os.arch") ?: "aarch64",
            instructionSet = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a",
            fingerprint = Build.FINGERPRINT,
            kernelVersion = kernel,
            projectTreble = treble,
            dynamicPartitions = dynamicPart,
            seamlessUpdates = abUpdate,
            activeSlot = activeSlot.ifEmpty { "Không áp dụng" },
            bootloaderState = bootloaderText,
            rootAccess = if (rootExists) "Đã root" else "Thiết bị chưa root",
            playServicesVersion = playServicesVersion,
            javaVm = System.getProperty("java.vm.version")?.let { "ART $it" } ?: "ART",
            language = "${Locale.getDefault().displayLanguage} (${Locale.getDefault().displayCountry})",
            timezone = TimeZone.getDefault().id,
            usbDebugging = usbDebug,
            developerOptions = devOptions,
            widevineVendor = widevineInfo.first,
            widevineVersion = widevineInfo.second,
            widevineSecurityLevel = widevineInfo.third,
            widevineHdcp = widevineInfo.fourth,
            uptimeFormatted = formatDuration(uptimeMs),
            deepSleepFormatted = "${formatDuration(deepSleepMs)} ($deepSleepPct%)",
            romType = romInfo.type,
            romRegion = romInfo.region,
            romVersion = romInfo.version,
            romBuildTags = "${Build.TAGS ?: "unknown"} • ${Build.TYPE}"
        )
    }

    private data class RomDetection(val type: String, val region: String, val version: String)

    private fun detectRomInfo(): RomDetection {
        val hyperOsVer = getSystemProperty("ro.mi.os.version.incremental")
        val miuiVer = getSystemProperty("ro.miui.ui.version.name")
        val incremental = getSystemProperty("ro.build.version.incremental")
        val lineageVer = getSystemProperty("ro.lineage.display.version").ifEmpty { getSystemProperty("ro.lineage.version") }
        val crDroidVer = getSystemProperty("ro.crdroid.version")
        val evoVer = getSystemProperty("ro.evolution.version")
        val pixelOsVer = getSystemProperty("ro.pixelos.version")
        val customVer = getSystemProperty("ro.modversion")
        val oneUiVer = getSystemProperty("ro.build.version.oneui")
        val oplusVer = getSystemProperty("ro.build.version.oplusrom")
        val buildHost = getSystemProperty("ro.build.host")
        val custVariant = getSystemProperty("ro.miui.cust_variant")
        val hwc = getSystemProperty("ro.boot.hwc")

        val codeSource = listOf(hyperOsVer, incremental, Build.DISPLAY, Build.FINGERPRINT).firstOrNull { it.isNotEmpty() } ?: Build.DISPLAY

        // 1. Custom / Mod ROM checks
        val isHyperOsMismatch = hyperOsVer.isNotEmpty() && incremental.isNotEmpty() && hyperOsVer != incremental
        val isNonStandardHyperOsCode = hyperOsVer.isNotEmpty() && !Regex(".*\\.[A-Z]{4}(CN|MI|EU|IN|RU|ID|TW|TR|JP|KR)XM$").matches(hyperOsVer)

        val customName = when {
            lineageVer.isNotEmpty() -> "LineageOS" to lineageVer
            crDroidVer.isNotEmpty() -> "crDroid" to crDroidVer
            evoVer.isNotEmpty() -> "Evolution X" to evoVer
            pixelOsVer.isNotEmpty() -> "PixelOS" to pixelOsVer
            customVer.isNotEmpty() -> "Custom ROM" to customVer
            Regex(".*\\.VS\\d+.*", RegexOption.IGNORE_CASE).matches(hyperOsVer) ||
                hyperOsVer.contains("vsteam", true) || Build.DISPLAY.contains("vsteam", true) ->
                "VsTeam • HyperOS" to buildHyperOsModVersion(hyperOsVer, incremental)
            hyperOsVer.contains("elite", true) || Build.DISPLAY.contains("elite", true) ->
                "EliteROM • HyperOS" to buildHyperOsModVersion(hyperOsVer, incremental)
            hyperOsVer.contains("pulse", true) || Build.DISPLAY.contains("pulse", true) ->
                "Pulse • HyperOS" to buildHyperOsModVersion(hyperOsVer, incremental)
            Build.FINGERPRINT.contains("xiaomi.eu", true) || buildHost.contains("xiaomi.eu", true) || custVariant.equals("eu", true) ->
                "Xiaomi.eu" to buildHyperOsModVersion(hyperOsVer, incremental)
            isHyperOsMismatch || isNonStandardHyperOsCode ->
                "HyperOS Mod" to buildHyperOsModVersion(hyperOsVer, incremental)
            Build.TAGS?.contains("test-keys", true) == true || Build.TYPE != "user" ->
                "Custom (${Build.TYPE})" to (hyperOsVer.ifEmpty { incremental.ifEmpty { Build.DISPLAY } })
            else -> null
        }

        // 2. Region detection (Xiaomi 7-char code, Samsung CSC, or hardware HWC)
        val regionSource = listOf(incremental, hyperOsVer, Build.FINGERPRINT).joinToString(" ")
        val region = when {
            Regex("CN[A-Z]{2}").containsMatchIn(regionSource) -> "China (Nội địa TQ)"
            Regex("MI[A-Z]{2}").containsMatchIn(regionSource) -> "Global (Quốc tế)"
            Regex("EU[A-Z]{2}").containsMatchIn(regionSource) -> "EEA / EU (Châu Âu)"
            Regex("IN[A-Z]{2}").containsMatchIn(regionSource) -> "India (Ấn Độ)"
            Regex("RU[A-Z]{2}").containsMatchIn(regionSource) -> "Russia (Nga)"
            Regex("ID[A-Z]{2}").containsMatchIn(regionSource) -> "Indonesia"
            Regex("TW[A-Z]{2}").containsMatchIn(regionSource) -> "Taiwan (Đài Loan)"
            Regex("TR[A-Z]{2}").containsMatchIn(regionSource) -> "Turkey (Thổ Nhĩ Kỳ)"
            Regex("JP[A-Z]{2}").containsMatchIn(regionSource) -> "Japan (Nhật Bản)"
            hwc.equals("CN", true) -> "China (Nội địa)"
            hwc.equals("GL", true) || hwc.equals("GLOBAL", true) -> "Global (Quốc tế)"
            else -> getSystemProperty("ro.csc.country_code").ifEmpty { "Quốc tế / Mặc định" }
        }

        if (customName != null) {
            return RomDetection(
                type = "ROM Mod (${customName.first})",
                region = region,
                version = customName.second.ifEmpty { codeSource }
            )
        }

        // 3. Stock ROM skin & version
        val skin = when {
            hyperOsVer.isNotEmpty() -> "HyperOS"
            miuiVer.isNotEmpty() -> "MIUI"
            oneUiVer.isNotEmpty() -> "One UI"
            oplusVer.isNotEmpty() -> "ColorOS / OxygenOS"
            else -> "Stock Android"
        }

        val versionStr = when {
            hyperOsVer.isNotEmpty() -> "$skin $hyperOsVer"
            miuiVer.isNotEmpty() -> "$skin $miuiVer ($incremental)"
            oneUiVer.isNotEmpty() -> "$skin ($incremental)"
            oplusVer.isNotEmpty() -> "$skin $oplusVer ($incremental)"
            else -> Build.DISPLAY.ifEmpty { incremental }
        }

        return RomDetection(
            type = "ROM Stock ($skin)",
            region = region,
            version = versionStr
        )
    }

    private fun buildHyperOsModVersion(hyperOsVer: String, incremental: String): String {
        val main = hyperOsVer.ifEmpty { incremental.ifEmpty { Build.DISPLAY } }
        return if (hyperOsVer.isNotEmpty() && incremental.isNotEmpty() && hyperOsVer != incremental) {
            "$main (Base: $incremental)"
        } else {
            main
        }
    }

    fun collectAppCounts(context: Context): AppCounts {
        return try {
            val apps = context.packageManager.getInstalledApplications(0)
            var systemCount = 0
            var userCount = 0
            for (app in apps) {
                if ((app.flags and ApplicationInfo.FLAG_SYSTEM) != 0) {
                    systemCount++
                } else {
                    userCount++
                }
            }
            AppCounts(total = apps.size, user = userCount, system = systemCount)
        } catch (_: Exception) {
            AppCounts()
        }
    }

    private fun readKernelVersion(): String {
        return try {
            File("/proc/version").readText().trim()
                .removePrefix("Linux version ")
                .take(120)
        } catch (_: Exception) {
            System.getProperty("os.version") ?: ""
        }
    }

    private data class Quad(val first: String, val second: String, val third: String, val fourth: String)

    private fun readWidevineInfo(): Quad {
        return try {
            val widevineUuid = UUID(-0x121074568629b532L, -0x5c37d8232ae2de13L)
            val drm = MediaDrm(widevineUuid)
            val vendor = drm.getPropertyString(MediaDrm.PROPERTY_VENDOR)
            val version = drm.getPropertyString(MediaDrm.PROPERTY_VERSION)
            val security = drm.getPropertyString("securityLevel")
            val hdcp = drm.getPropertyString("maxHdcpLevel")
            drm.close()
            Quad(vendor, version, security, hdcp)
        } catch (_: Exception) {
            Quad("Google", "Không xác định", "L3", "Không hỗ trợ")
        }
    }

    fun getSystemProperty(key: String): String {
        return try {
            val clazz = Class.forName("android.os.SystemProperties")
            val method = clazz.getMethod("get", String::class.java)
            (method.invoke(null, key) as? String)?.trim() ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    private fun formatDuration(ms: Long): String {
        val totalSec = ms / 1000
        val days = totalSec / 86400
        val hours = (totalSec % 86400) / 3600
        val minutes = (totalSec % 3600) / 60
        val seconds = totalSec % 60
        return buildString {
            if (days > 0) append("${days}ngày ")
            if (hours > 0) append("${hours}giờ ")
            if (minutes > 0) append("${minutes}phút ")
            append("${seconds}giây")
        }.trim()
    }

    private fun getAndroidCodename(sdk: Int): String = when (sdk) {
        26, 27 -> "Oreo"
        28 -> "Pie"
        29 -> "Android 10"
        30 -> "Red Velvet Cake"
        31, 32 -> "Snow Cone"
        33 -> "Tiramisu"
        34 -> "Upside Down Cake"
        35 -> "Vanilla Ice Cream"
        36 -> "Baklava"
        else -> "Android $sdk"
    }
}
