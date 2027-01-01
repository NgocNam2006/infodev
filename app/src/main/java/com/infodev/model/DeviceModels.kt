package com.infodev.model

data class CpuCluster(
    val coreCount: Int,
    val name: String,
    val minMhz: Int,
    val maxMhz: Int,
    val colorHex: Long
)

data class CpuCoreFreq(
    val coreIndex: Int,
    val currentMhz: Int
)

data class HardwareInfo(
    val socName: String = "Không xác định",
    val socCode: String = "",
    val socVendor: String = "Không xác định",
    val hardware: String = "",
    val coreCount: Int = 8,
    val is64Bit: Boolean = true,
    val architecture: String = "",
    val abi: String = "",
    val supportedAbis: String = "",
    val governor: String = "",
    val clusters: List<CpuCluster> = emptyList(),
    val coreFreqs: List<CpuCoreFreq> = emptyList(),
    val cpuLoadPercent: Int = 0,
    val gpuName: String = "Không xác định",
    val gpuVendor: String = "Không xác định",
    val openGlVersion: String = "",
    val vulkanSupported: Boolean = false,
    val screenWidth: Int = 0,
    val screenHeight: Int = 0,
    val screenRefreshRateHz: Int = 60,
    val supportedRefreshRates: String = "60 Hz",
    val screenPpi: Int = 0,
    val screenInches: Double = 0.0,
    val aspectRatio: String = "",
    val densityDpi: Int = 0,
    val densityBucket: String = "",
    val wideColorGamut: Boolean = false,
    val hdrCapabilities: List<String> = emptyList(),
    val ramTotalGb: Double = 0.0,
    val ramUsedGb: Double = 0.0,
    val ramFreeGb: Double = 0.0,
    val ramPercent: Int = 0,
    val zramTotalGb: Double = 0.0,
    val zramUsedGb: Double = 0.0,
    val storageTotalGb: Double = 0.0,
    val storageUsedGb: Double = 0.0,
    val storageFreeGb: Double = 0.0,
    val storagePercent: Int = 0,
    val appsDataGb: Double = 0.0,
    val systemStorageGb: Double = 0.0,
    val bluetoothLe: Boolean = false,
    val bluetoothMultiAdv: Boolean = false,
    val bluetoothOffloadFilter: Boolean = false,
    val bluetoothOffloadScan: Boolean = false,
    val bluetoothPeriodicAdv: Boolean = false,
    val bluetoothExtendedAdv: Boolean = false,
    val bluetoothLe2M: Boolean = false,
    val bluetoothLeCoded: Boolean = false,
    val bluetoothLeAudio: Boolean = false,
    val audioLowLatency: Boolean = false,
    val audioPro: Boolean = false,
    val audioMidi: Boolean = false,
    val audioOutputSampleRate: Int = 48000,
    val audioCodecs: List<String> = emptyList(),
    val videoCodecs: List<String> = emptyList(),
    val usbHost: Boolean = false,
    val usbAccessory: Boolean = false,
    val fingerprint: Boolean = false,
    val faceAuth: Boolean = false,
    val irBlaster: Boolean = false,
    val uwb: Boolean = false,
    val nfc: Boolean = false,
    val nfcSecure: Boolean = false,
    val gps: Boolean = false
)

data class SystemInfo(
    val deviceDisplayName: String = "",
    val model: String = "",
    val product: String = "",
    val device: String = "",
    val board: String = "",
    val manufacturer: String = "",
    val brand: String = "",
    val sku: String = "",
    val baseband: String = "",
    val androidVersion: String = "",
    val androidCodename: String = "",
    val apiLevel: Int = 0,
    val securityPatch: String = "",
    val buildId: String = "",
    val buildDate: String = "",
    val arch: String = "",
    val instructionSet: String = "",
    val fingerprint: String = "",
    val kernelVersion: String = "",
    val projectTreble: Boolean = false,
    val dynamicPartitions: Boolean = false,
    val seamlessUpdates: Boolean = false,
    val activeSlot: String = "",
    val bootloaderState: String = "",
    val rootAccess: String = "Thiết bị chưa root",
    val playServicesVersion: String = "",
    val javaVm: String = "",
    val language: String = "",
    val timezone: String = "",
    val usbDebugging: Boolean = false,
    val developerOptions: Boolean = false,
    val widevineVendor: String = "",
    val widevineVersion: String = "",
    val widevineSecurityLevel: String = "",
    val widevineHdcp: String = "",
    val uptimeFormatted: String = "",
    val deepSleepFormatted: String = "",
    val romType: String = "",
    val romRegion: String = "",
    val romVersion: String = "",
    val romBuildTags: String = "",
    val bootloaderDetails: String = "",
    val verifiedBootState: String = "",
    val fastbootSerial: String = "N/A",
    val shizukuGranted: Boolean = false,
    val hardwareVersion: String = "",
    val activationDate: String = "",
    val imei1: String = "N/A",
    val imei2: String = "N/A",
    val deviceSn: String = "N/A",
    val selinuxStatus: String = "Không xác định",
    val avbStatus: String = "Không xác định",
    val rootModules: List<String> = emptyList()
)

data class BatteryInfo(
    val percent: Int = 0,
    val statusText: String = "Đang xả",
    val isCharging: Boolean = false,
    val temperatureC: Double = 0.0,
    val voltageV: Double = 0.0,
    val currentMa: Int = 0,
    val powerW: Double = 0.0,
    val technology: String = "Li-poly",
    val healthText: String = "Tốt",
    val designCapacityMah: Int = 0,
    val chargeCounterMah: Int = 0,
    val cycleCount: Int = -1,
    val chargeFullMah: Int = 0,
    val healthPercent: Int = -1,
    val chargingProtocol: String = "",
    val peakChargePowerW: Double = 0.0,
    val peakChargeCurrentMa: Int = 0,
    val thermalWarning: String = ""
)

data class SimInfo(
    val slot: Int,
    val state: String,
    val carrier: String,
    val mccMnc: String,
    val country: String,
    val roaming: Boolean,
    val networkType: String
)

data class NetworkInfo(
    val activeType: String = "Không kết nối",
    val isWifiConnected: Boolean = false,
    val wifiSpeedMbps: Int = 0,
    val wifiSignalPercent: Int = 0,
    val wifiDbm: Int = 0,
    val wifiSsid: String = "<Ẩn / Cần quyền vị trí>",
    val wifiBssid: String = "<Ẩn>",
    val wifiFreqMhz: Int = 0,
    val wifiChannel: Int = 0,
    val wifiStandard: String = "",
    val wifiIpv4: String = "",
    val wifiIpv6: String = "",
    val wifiGateway: String = "",
    val wifiNetmask: String = "",
    val wifiDns: List<String> = emptyList(),
    val wifi5GhzSupported: Boolean = false,
    val wifi6GhzSupported: Boolean = false,
    val wifiDirectSupported: Boolean = false,
    val wifiAwareSupported: Boolean = false,
    val isDualSim: Boolean = false,
    val phoneType: String = "GSM",
    val mobileConnected: Boolean = false,
    val mobileInterface: String = "",
    val mobileIp: String = "",
    val simList: List<SimInfo> = emptyList()
)

data class CameraDetail(
    val id: String,
    val title: String,
    val facing: String,
    val megapixels: String,
    val effectiveMegapixels: String,
    val aperture: String,
    val focalLength35mm: String,
    val hasOis: Boolean,
    val hasFlash: Boolean,
    val resolution: String,
    val maxResolution: String,
    val sensorSize: String,
    val pixelSize: String,
    val shutterSpeedRange: String,
    val isoRange: String,
    val videoProfiles: List<String>,
    val maxFps: Int,
    val hdrSupported: Boolean,
    val eisSupported: Boolean
)

data class SensorDetail(
    val name: String,
    val vendor: String,
    val type: Int,
    val typeName: String,
    val category: String,
    val resolution: Float,
    val maxRange: Float,
    val powerMa: Float,
    val isWakeUp: Boolean
)

data class ThermalZoneInfo(
    val zoneName: String,
    val type: String,
    val tempC: Double
)

data class AppCounts(
    val total: Int = 0,
    val user: Int = 0,
    val system: Int = 0
)

data class InstalledAppInfo(
    val name: String,
    val packageName: String,
    val versionName: String,
    val isSystemApp: Boolean,
    val sizeMb: Double
)

data class MonitorSample(
    val timestampMs: Long = System.currentTimeMillis(),
    val cpuLoad: Int = 0,
    val cpuTempC: Float = 0f,
    val gpuTempC: Float = 0f,
    val socTempC: Float = 0f,
    val batteryTempC: Float = 0f,
    val clusterAvgMhz: List<Int> = emptyList(),
    val coreMhz: List<Int> = emptyList(),
    val ramAvailGb: Float = 0f,
    val ramUsedGb: Float = 0f,
    val zramUsedGb: Float = 0f,
    val batteryPowerW: Float = 0f,
    val batteryCurrentMa: Int = 0,
    val batteryVoltageV: Float = 0f,
    val batteryChargeMah: Int = 0,
    val netRxKbps: Float = 0f,
    val netTxKbps: Float = 0f,
    val wifiDbm: Int = -100,
    val wifiMbps: Int = 0,
    val refreshRateHz: Int = 60
)

data class DeviceDashboardState(
    val hardware: HardwareInfo = HardwareInfo(),
    val system: SystemInfo = SystemInfo(),
    val battery: BatteryInfo = BatteryInfo(),
    val network: NetworkInfo = NetworkInfo(),
    val cameras: List<CameraDetail> = emptyList(),
    val sensors: List<SensorDetail> = emptyList(),
    val thermalZones: List<ThermalZoneInfo> = emptyList(),
    val sensorLiveValues: Map<Int, List<Float>> = emptyMap(),
    val appCounts: AppCounts = AppCounts(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val cpuHistory: List<Int> = emptyList(),
    val currentHistory: List<Int> = emptyList(),
    val monitorHistory: List<MonitorSample> = emptyList()
)
