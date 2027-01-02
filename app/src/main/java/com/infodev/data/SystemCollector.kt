package com.infodev.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.media.MediaDrm
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.infodev.model.AppCounts
import com.infodev.model.InstalledAppInfo
import com.infodev.model.SystemInfo
import java.io.File
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.cert.X509Certificate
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

        val rootExists = listOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/data/adb/ksu", "/data/adb/magisk", "/data/adb/ap").any { File(it).exists() }
        val romInfo = detectRomInfo()
        val deepBootloader = detectDeepBootloader(romInfo.type == "ROM Mod", rootExists)

        val mfg = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
        val marketName = listOf(
            getSystemProperty("ro.product.marketname"),
            getSystemProperty("ro.product.odm.marketname"),
            getSystemProperty("ro.product.vendor.marketname"),
            getSystemProperty("ro.oppo.market.name"),
            getSystemProperty("ro.vivo.market.name"),
            getSystemProperty("ro.config.marketing_name"),
            getSystemProperty("persist.sys.device_name"),
            runCatching { Settings.Global.getString(context.contentResolver, "device_name") }.getOrNull().orEmpty()
        ).firstOrNull { it.isNotBlank() } ?: Build.MODEL

        val fullDisplayName = if (marketName.startsWith(mfg, ignoreCase = true)) {
            marketName
        } else {
            "$mfg $marketName"
        }

        val hwVer = listOf(
            getSystemProperty("ro.boot.hwversion"),
            getSystemProperty("ro.build.hardware.version"),
            getSystemProperty("ro.boot.hwlevel")
        ).filter { it.isNotBlank() }.distinct().joinToString(" • ").ifEmpty { Build.HARDWARE }

        val activationDate = readActivationDate(context)
        val selinuxStatus = when (runCatching { File("/sys/fs/selinux/enforce").readText().trim() }.getOrNull()) {
            "1" -> "Enforcing"
            "0" -> "Permissive"
            else -> "Enforcing (Mặc định)"
        }
        val verityMode = getSystemProperty("ro.boot.veritymode").ifEmpty { "enforcing" }
        val avbVer = getSystemProperty("ro.boot.vbmeta.avb_version")
        val avbState = getSystemProperty("ro.boot.vbmeta.device_state")
        val avbStatus = buildString {
            append("DM-Verity: $verityMode")
            if (avbVer.isNotEmpty()) append(" • AVB $avbVer")
            if (avbState.isNotEmpty()) append(" ($avbState)")
        }

        return SystemInfo(
            deviceDisplayName = fullDisplayName,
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
            bootloaderState = deepBootloader.status,
            rootAccess = if (rootExists) "Đã phát hiện Root / ADB-SU" else "Không phát hiện su",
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
            romBuildTags = "${Build.TAGS ?: "unknown"} • ${Build.TYPE}",
            bootloaderDetails = deepBootloader.details,
            verifiedBootState = deepBootloader.verifiedState,
            hardwareVersion = hwVer,
            activationDate = activationDate,
            selinuxStatus = selinuxStatus,
            avbStatus = avbStatus
        )
    }

    private fun readActivationDate(context: Context): String {
        val raw = listOf(
            getSystemProperty("persist.sys.activate_date"),
            getSystemProperty("persist.sys.miui.activate_date"),
            getSystemProperty("persist.sys.miui_activate_time"),
            getSystemProperty("ro.ril.oem.activate_date"),
            getSystemProperty("ro.ril.miui.activate_date"),
            getSystemProperty("ro.boot.activate_date"),
            getSystemProperty("ro.vendor.mi.activate_date"),
            getSystemProperty("persist.radio.activate_date"),
            getSystemProperty("ro.oem.activate_date"),
            runCatching { Settings.Global.getString(context.contentResolver, "activate_date") }.getOrNull().orEmpty(),
            runCatching { Settings.Global.getString(context.contentResolver, "miui_activate_time") }.getOrNull().orEmpty(),
            runCatching { Settings.System.getString(context.contentResolver, "miui_activate_time") }.getOrNull().orEmpty(),
            runCatching { Settings.Secure.getString(context.contentResolver, "miui_activate_time") }.getOrNull().orEmpty()
        ).firstOrNull { it.isNotBlank() && !it.equals("null", true) }
        return formatActivationDate(raw) ?: ""
    }

    fun formatActivationDate(raw: String?): String? {
        val v = raw?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) } ?: return null
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale("vi", "VN"))
        // Epoch seconds (10 digits) or millis (13 digits)
        v.toLongOrNull()?.let { num ->
            val ms = when {
                num in 1_000_000_000L..9_999_999_999L -> num * 1000L
                num >= 1_000_000_000_000L -> num
                else -> 0L
            }
            if (ms > 0L) return runCatching { sdf.format(Date(ms)) }.getOrNull()
        }
        // yyyy/MM/dd or yyyy-MM-dd
        Regex("""^(\d{4})[-/](\d{1,2})[-/](\d{1,2})""").find(v)?.let { m ->
            val (y, mo, d) = m.destructured
            return "${d.padStart(2, '0')}/${mo.padStart(2, '0')}/$y"
        }
        // yyyyMMdd
        Regex("""^(\d{4})(\d{2})(\d{2})$""").find(v)?.let { m ->
            val (y, mo, d) = m.destructured
            return "$d/$mo/$y"
        }
        return v
    }

    private data class BootloaderCheck(val status: String, val verifiedState: String, val details: String)

    private fun detectDeepBootloader(isModRom: Boolean, rootExists: Boolean): BootloaderCheck {
        val flashLocked = getSystemProperty("ro.boot.flash.locked")
        val verifiedBoot = getSystemProperty("ro.boot.verifiedbootstate")
        val vbmetaState = getSystemProperty("ro.boot.vbmeta.device_state")
        val verityMode = getSystemProperty("ro.boot.veritymode")
        val oemUnlock = getSystemProperty("sys.oem_unlock_allowed")
        val cmdline = runCatching { File("/proc/cmdline").readText() }.getOrDefault("")

        val cmdUnlocked = cmdline.contains("androidboot.flash.locked=0") ||
            cmdline.contains("androidboot.verifiedbootstate=orange") ||
            cmdline.contains("androidboot.verifiedbootstate=yellow") ||
            cmdline.contains("androidboot.vbmeta.device_state=unlocked")

        val propUnlocked = flashLocked == "0" ||
            verifiedBoot.equals("orange", true) ||
            verifiedBoot.equals("yellow", true) ||
            vbmetaState.equals("unlocked", true) ||
            verityMode.equals("disabled", true)

        val keyboxOrModSpoof = (isModRom || rootExists) && (flashLocked == "1" || verifiedBoot.equals("green", true))
        val teeAttestation = checkHardwareKeyAttestation()

        val status = when {
            cmdUnlocked || propUnlocked || teeAttestation == false -> "Đã mở khóa (Unlocked)"
            keyboxOrModSpoof -> "Đã mở khóa (Nghi giả mạo / Keybox Spoof)"
            flashLocked == "1" && verifiedBoot.equals("green", true) -> "Đã khóa (Locked • Green)"
            flashLocked == "1" -> "Đã khóa (Locked)"
            else -> "Không xác định"
        }

        val details = buildString {
            append("flash.locked=${flashLocked.ifEmpty { "?" }}")
            append(" | verifiedboot=${verifiedBoot.ifEmpty { "?" }}")
            append(" | verity=${verityMode.ifEmpty { "?" }}")
            if (vbmetaState.isNotEmpty()) append(" | vbmeta=$vbmetaState")
            if (oemUnlock.isNotEmpty()) append(" | oem_unlock=$oemUnlock")
            if (cmdUnlocked) append(" | cmdline=unlocked")
            if (teeAttestation != null) append(" | TEE_locked=$teeAttestation")
            if (keyboxOrModSpoof) append(" | cross-check=ROM Mod/Root")
        }

        return BootloaderCheck(
            status = status,
            verifiedState = verifiedBoot.ifEmpty { "Không rõ" },
            details = details
        )
    }

    /**
     * Queries Android KeyStore Hardware Key Attestation (OID 1.3.6.1.4.1.11129.2.1.17)
     * to check TEE-reported deviceLocked flag if available. Returns null if unavailable.
     */
    private fun checkHardwareKeyAttestation(): Boolean? {
        return try {
            val alias = "infodev_attest_probe"
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (ks.containsAlias(alias)) ks.deleteEntry(alias)
            val kpg = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore")
            val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
                .setDigests(KeyProperties.DIGEST_SHA256)
                .setAttestationChallenge("infodev_probe".toByteArray())
                .build()
            kpg.initialize(spec)
            kpg.generateKeyPair()
            val cert = ks.getCertificateChain(alias)?.firstOrNull() as? X509Certificate
            val extBytes = cert?.getExtensionValue("1.3.6.1.4.1.11129.2.1.17")
            ks.deleteEntry(alias)
            if (extBytes == null || extBytes.size < 16) return null
            // Locate ASN.1 context-specific tag [704] (RootOfTrust): 0xBF 0x85 0x40
            // Inside RootOfTrust SEQUENCE: verifiedBootKey (OCTET STRING), deviceLocked (BOOLEAN 0x01 0x01 0x00/0xFF), verifiedBootState (ENUMERATED 0x0A 0x01 <state>)
            for (i in 0 until extBytes.size - 10) {
                if (extBytes[i] == 0xBF.toByte() && extBytes[i + 1] == 0x85.toByte() && extBytes[i + 2] == 0x40.toByte()) {
                    val searchEnd = (i + 96).coerceAtMost(extBytes.size - 6)
                    for (j in (i + 3) until searchEnd) {
                        if (extBytes[j] == 0x01.toByte() && extBytes[j + 1] == 0x01.toByte() &&
                            extBytes[j + 3] == 0x0A.toByte() && extBytes[j + 4] == 0x01.toByte()
                        ) {
                            val lockedVal = extBytes[j + 2].toInt() and 0xFF
                            val bootState = extBytes[j + 5].toInt() and 0xFF
                            // bootState: 0=Verified (Locked), 1=SelfSigned, 2=Unverified (Unlocked), 3=Failed
                            if (lockedVal == 0x00 || bootState == 0x02 || bootState == 0x03) return false
                            if (lockedVal == 0xFF && bootState == 0x00) return true
                        }
                    }
                    break
                }
            }
            null
        } catch (_: Exception) {
            null
        }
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
        val oplusVer = getSystemProperty("ro.build.version.oplusrom").ifEmpty { getSystemProperty("ro.build.version.opporom") }
        val vivoVer = getSystemProperty("ro.vivo.os.build.display.id").ifEmpty { getSystemProperty("ro.vivo.os.version") }
        val magicVer = getSystemProperty("ro.build.version.magic").ifEmpty { getSystemProperty("ro.build.version.emui") }
        val buildHost = getSystemProperty("ro.build.host")
        val custVariant = getSystemProperty("ro.miui.cust_variant")
        val hwc = getSystemProperty("ro.boot.hwc")

        val codeSource = listOf(hyperOsVer, incremental, Build.DISPLAY, Build.FINGERPRINT).firstOrNull { it.isNotEmpty() } ?: Build.DISPLAY

        // 1. Custom / Mod ROM checks (hypervs, hyperur, projectryuu, xiaomi.eu, vsteam, etc. -> "ROM Mod")
        // Official Xiaomi HyperOS / MIUI code format: OS4.0.4.0.XOLCNXM or V14.0.5.0.TLCMIXM (3-char android+device + 2-char region + 2-char carrier)
        val officialXiaomiRegex = Regex("^(OS|V)\\d+(\\.\\d+){2,3}\\.[A-Z]{3}(CN|MI|EU|IN|RU|ID|TW|TR|JP|KR|DC|KD|LM|SB)[A-Z]{2}$")
        val officialXiaomiDevRegex = Regex("^(OS|V)\\d+(\\.\\d+){2,4}\\.(DEV|BETA)$")
        val isOfficialHyperOsCode = hyperOsVer.isNotEmpty() &&
            (officialXiaomiRegex.matches(hyperOsVer) || officialXiaomiDevRegex.matches(hyperOsVer))
        val isNonStandardHyperOsCode = hyperOsVer.isNotEmpty() && !isOfficialHyperOsCode
        val isHyperOsMismatch = hyperOsVer.isNotEmpty() && incremental.isNotEmpty() &&
            hyperOsVer != incremental && !isOfficialHyperOsCode

        val modKeywords = listOf(
            "hypervs", "hyperur", "projectryuu", "ryuu", "vsteam",
            "xiaomi.eu", "miui.eu", "hyperos.eu", "eliterom", "miuipulse",
            "hypertn", "miuipro", "lineageos", "crdroid", "evolutionx",
            "pixelexperience", "derpfest", "cherishos"
        )
        val allBuildText = listOf(hyperOsVer, incremental, Build.DISPLAY, Build.FINGERPRINT, buildHost, custVariant, customVer).joinToString(" ")
        val hasModKeyword = modKeywords.any { allBuildText.contains(it, ignoreCase = true) } ||
            Regex(".*\\.VS\\d+.*", RegexOption.IGNORE_CASE).matches(hyperOsVer)
        val hasCustomProp = lineageVer.isNotEmpty() || crDroidVer.isNotEmpty() ||
            evoVer.isNotEmpty() || pixelOsVer.isNotEmpty() || customVer.isNotEmpty()
        val isNonOfficialBuild = Build.TAGS?.contains("test-keys", true) == true

        val isModRom = hasCustomProp || hasModKeyword || isHyperOsMismatch || isNonStandardHyperOsCode || isNonOfficialBuild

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

        if (isModRom) {
            val modVersion = listOf(
                lineageVer, crDroidVer, evoVer, pixelOsVer, customVer, hyperOsVer, Build.DISPLAY
            ).firstOrNull { it.isNotEmpty() } ?: codeSource
            val versionWithBase = if (incremental.isNotEmpty() && modVersion != incremental) {
                "$modVersion (Base: $incremental)"
            } else {
                modVersion
            }
            return RomDetection(
                type = "ROM Mod",
                region = region,
                version = versionWithBase
            )
        }

        // 3. Stock ROM skin & version
        val skin = when {
            hyperOsVer.isNotEmpty() -> "HyperOS"
            miuiVer.isNotEmpty() -> "MIUI"
            oneUiVer.isNotEmpty() -> "One UI"
            oplusVer.isNotEmpty() -> "ColorOS / OxygenOS"
            vivoVer.isNotEmpty() -> "OriginOS / FuntouchOS"
            magicVer.isNotEmpty() -> "MagicOS / EMUI"
            else -> "Stock Android"
        }

        val versionStr = when {
            hyperOsVer.isNotEmpty() -> "$skin $hyperOsVer"
            miuiVer.isNotEmpty() -> "$skin $miuiVer ($incremental)"
            oneUiVer.isNotEmpty() -> "$skin ($incremental)"
            oplusVer.isNotEmpty() -> "$skin $oplusVer ($incremental)"
            vivoVer.isNotEmpty() -> "$skin $vivoVer"
            magicVer.isNotEmpty() -> "$skin $magicVer"
            else -> Build.DISPLAY.ifEmpty { incremental }
        }

        return RomDetection(
            type = "ROM Stock ($skin)",
            region = region,
            version = versionStr
        )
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

    fun collectInstalledApps(context: Context): List<InstalledAppInfo> {
        return try {
            val pm = context.packageManager
            val packages = pm.getInstalledPackages(0)
            packages.mapNotNull { pInfo ->
                val appInfo = pInfo.applicationInfo ?: return@mapNotNull null
                val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val label = appInfo.loadLabel(pm).toString().ifBlank { pInfo.packageName }
                val apkSizeMb = runCatching {
                    File(appInfo.sourceDir).length() / (1024.0 * 1024.0)
                }.getOrDefault(0.0)
                @Suppress("DEPRECATION")
                val isGameFlag = (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                val isGameCat = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    appInfo.category == ApplicationInfo.CATEGORY_GAME
                InstalledAppInfo(
                    name = label,
                    packageName = pInfo.packageName,
                    versionName = pInfo.versionName ?: "--",
                    isSystemApp = isSys,
                    sizeMb = apkSizeMb,
                    isGame = isGameCat || isGameFlag
                )
            }.sortedBy { it.name.lowercase() }
        } catch (_: Exception) {
            emptyList()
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

    fun refreshDynamicUptime(base: SystemInfo): SystemInfo {
        val uptimeMs = SystemClock.elapsedRealtime()
        val awakeMs = SystemClock.uptimeMillis()
        val deepSleepMs = (uptimeMs - awakeMs).coerceAtLeast(0L)
        val deepSleepPct = if (uptimeMs > 0) ((deepSleepMs * 100) / uptimeMs).toInt() else 0
        return base.copy(
            uptimeFormatted = formatDuration(uptimeMs),
            deepSleepFormatted = "${formatDuration(deepSleepMs)} ($deepSleepPct%)"
        )
    }

    private fun formatDuration(ms: Long): String {
        val totalSec = ms / 1000
        val days = totalSec / 86400
        val hours = (totalSec % 86400) / 3600
        val minutes = (totalSec % 3600) / 60
        val seconds = totalSec % 60
        return buildString {
            if (days > 0) append("${days}d ")
            if (hours > 0) append("${hours}h ")
            if (minutes > 0) append("${minutes}m ")
            append("${seconds}s")
        }.trim()
    }

    fun getAndroidCodename(sdk: Int): String = when (sdk) {
        26, 27 -> "Oreo"
        28 -> "Pie"
        29 -> "Quince Tart"
        30 -> "Red Velvet Cake"
        31 -> "Snow Cone"
        32 -> "Snow Cone v2"
        33 -> "Tiramisu"
        34 -> "Upside Down Cake"
        35 -> "Vanilla Ice Cream"
        36 -> "Baklava"
        37 -> "Cinnamon Bun"
        else -> "API $sdk"
    }
}
