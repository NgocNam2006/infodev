package com.infodev.ui

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.TrafficStats
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.infodev.data.BatteryLabManager
import com.infodev.data.BatteryNetworkCollector
import com.infodev.data.CameraSensorCollector
import com.infodev.data.ElevatedDeviceIds
import com.infodev.data.HardwareCollector
import com.infodev.data.ShizukuHelper
import com.infodev.data.SystemCollector
import com.infodev.model.DeviceDashboardState
import com.infodev.model.HardwareInfo
import com.infodev.model.MonitorSample
import com.infodev.model.SystemInfo
import rikka.shizuku.Shizuku
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class DeviceViewModel(application: Application) : AndroidViewModel(application), SensorEventListener {

    private val _state = MutableStateFlow(DeviceDashboardState())
    val state: StateFlow<DeviceDashboardState> = _state.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val sensorManager = application.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val liveValues = ConcurrentHashMap<Int, List<Float>>()
    @Volatile
    private var cachedIds: ElevatedDeviceIds? = null
    @Volatile
    private var cachedChargerMap: Map<String, String> = emptyMap()
    @Volatile
    private var lastChargingState: Boolean? = null
    @Volatile
    private var cachedStaticHardware: HardwareInfo? = null
    @Volatile
    private var cachedStaticSystem: SystemInfo? = null
    @Volatile
    private var activeTabIndex: Int = 0
    @Volatile
    private var sensorsRegistered: Boolean = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val ctx = context ?: return
            val pct = _state.value.battery.percent
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON -> BatteryLabManager.onScreenStateChanged(ctx, screenOn = true, currentPct = pct)
                Intent.ACTION_SCREEN_OFF -> BatteryLabManager.onScreenStateChanged(ctx, screenOn = false, currentPct = pct)
            }
        }
    }

    private val shizukuPermListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == ShizukuHelper.SHIZUKU_REQ_CODE && grantResult == PackageManager.PERMISSION_GRANTED) {
            viewModelScope.launch(Dispatchers.IO) {
                cachedIds = ShizukuHelper.readElevatedIds()
                cachedChargerMap = ShizukuHelper.readChargerProtocolDetails()
                cachedStaticSystem = null
            }
        }
    }

    init {
        runCatching { Shizuku.addRequestPermissionResultListener(shizukuPermListener) }
        runCatching {
            val f = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
            }
            application.registerReceiver(screenReceiver, f)
        }
        loadStaticAndStartPolling()
    }

    fun setActiveTab(tabIndex: Int) {
        activeTabIndex = tabIndex
        if (tabIndex == 5 && !sensorsRegistered) {
            registerLiveSensors()
            sensorsRegistered = true
        } else if (tabIndex != 5 && sensorsRegistered) {
            sensorManager.unregisterListener(this)
            sensorsRegistered = false
        }
    }

    @Suppress("DEPRECATION")
    private fun registerLiveSensors() {
        val types = listOf(
            Sensor.TYPE_ACCELEROMETER,
            Sensor.TYPE_GYROSCOPE,
            Sensor.TYPE_MAGNETIC_FIELD,
            Sensor.TYPE_LIGHT,
            Sensor.TYPE_PROXIMITY,
            Sensor.TYPE_GRAVITY,
            Sensor.TYPE_PRESSURE,
            Sensor.TYPE_AMBIENT_TEMPERATURE,
            Sensor.TYPE_TEMPERATURE,
            Sensor.TYPE_STEP_COUNTER
        )
        types.forEach { t ->
            sensorManager.getDefaultSensor(t)?.let { s ->
                sensorManager.registerListener(this, s, SensorManager.SENSOR_DELAY_UI)
            }
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        liveValues[event.sensor.type] = event.values.toList()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    fun forceRefresh() {
        if (_isRefreshing.value) return
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            _isRefreshing.value = true
            try {
                if (ShizukuHelper.hasPermission() || ShizukuHelper.hasVerifiedRootAccess()) {
                    cachedIds = ShizukuHelper.readElevatedIds()
                    cachedChargerMap = ShizukuHelper.readChargerProtocolDetails()
                }
                val cameras = CameraSensorCollector.collectCameras(ctx)
                val sensors = CameraSensorCollector.collectSensors(ctx)
                val appCounts = SystemCollector.collectAppCounts(ctx)
                val installedApps = SystemCollector.collectInstalledApps(ctx)
                val hardware = HardwareCollector.collect(ctx)
                cachedStaticHardware = hardware
                val shizukuGranted = ShizukuHelper.hasPermission()
                val ids = cachedIds
                val serialReady = !ids?.fastbootSerial.isNullOrBlank()
                val rawSystem = SystemCollector.collect(ctx)
                cachedStaticSystem = rawSystem
                val resolvedActivation = SystemCollector.formatActivationDate(ids?.activationDate)
                    ?: rawSystem.activationDate.takeIf { it.isNotBlank() }
                    ?: if (shizukuGranted || serialReady) "Không có trong hệ thống" else "N/A (Bấm cấp Shizuku / Root)"
                val system = rawSystem.copy(
                    shizukuGranted = shizukuGranted || serialReady,
                    fastbootSerial = ids?.fastbootSerial ?: "N/A",
                    imei1 = ids?.imei1 ?: "N/A",
                    imei2 = ids?.imei2 ?: "N/A",
                    deviceSn = ids?.serialNumber ?: if (shizukuGranted || serialReady) "Không thể lấy được thông tin" else "N/A",
                    activationDate = resolvedActivation,
                    selinuxStatus = ids?.selinuxMode ?: rawSystem.selinuxStatus,
                    rootModules = ids?.rootModules ?: emptyList()
                )
                val battery = BatteryNetworkCollector.collectBattery(
                    context = ctx,
                    elevatedChargeFullMah = ids?.batteryChargeFullMah,
                    elevatedDesignMah = ids?.batteryDesignMah,
                    elevatedCycleCount = ids?.batteryCycleCount,
                    elevatedChargerMap = cachedChargerMap
                )
                BatteryLabManager.onBatterySample(ctx, battery)
                val network = BatteryNetworkCollector.collectNetwork(ctx)
                val thermalZones = CameraSensorCollector.collectThermalZones(battery.temperatureC)
                val prev = _state.value
                _state.value = prev.copy(
                    hardware = hardware,
                    system = system,
                    battery = battery,
                    network = network,
                    cameras = cameras,
                    sensors = sensors,
                    thermalZones = thermalZones,
                    sensorLiveValues = liveValues.toMap(),
                    appCounts = appCounts,
                    installedApps = installedApps
                )
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    private fun loadStaticAndStartPolling() {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val cameras = CameraSensorCollector.collectCameras(ctx)
            val sensors = CameraSensorCollector.collectSensors(ctx)
            val appCounts = SystemCollector.collectAppCounts(ctx)
            val installedApps = SystemCollector.collectInstalledApps(ctx)

            var prevRxBytes = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
            var prevTxBytes = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
            var prevTimeMs = System.currentTimeMillis()
            var tick = 0L

            while (isActive) {
                val baseHw = cachedStaticHardware ?: HardwareCollector.collect(ctx).also { cachedStaticHardware = it }
                val hardware = HardwareCollector.collectDynamic(
                    context = ctx,
                    base = baseHw,
                    refreshStorage = (tick % 20L == 0L)
                )
                val shizukuGranted = ShizukuHelper.hasPermission()
                val hasElevated = shizukuGranted || ShizukuHelper.hasVerifiedRootAccess()
                if ((shizukuGranted || ShizukuHelper.hasRootBinary()) && cachedIds == null) {
                    cachedIds = ShizukuHelper.readElevatedIds()
                }
                val battery = BatteryNetworkCollector.collectBattery(
                    context = ctx,
                    elevatedChargeFullMah = cachedIds?.batteryChargeFullMah,
                    elevatedDesignMah = cachedIds?.batteryDesignMah,
                    elevatedCycleCount = cachedIds?.batteryCycleCount,
                    elevatedChargerMap = cachedChargerMap
                )
                if (hasElevated && (lastChargingState != battery.isCharging || cachedChargerMap.isEmpty())) {
                    cachedChargerMap = ShizukuHelper.readChargerProtocolDetails()
                    lastChargingState = battery.isCharging
                }
                val ids = cachedIds
                val serialReady = !ids?.fastbootSerial.isNullOrBlank()
                val baseSys = cachedStaticSystem ?: SystemCollector.collect(ctx).also { cachedStaticSystem = it }
                val rawSystem = SystemCollector.refreshDynamicUptime(baseSys)
                val resolvedActivation = SystemCollector.formatActivationDate(ids?.activationDate)
                    ?: rawSystem.activationDate.takeIf { it.isNotBlank() }
                    ?: if (shizukuGranted || serialReady) "Không có trong hệ thống" else "N/A (Bấm cấp Shizuku / Root)"
                val system = rawSystem.copy(
                    shizukuGranted = shizukuGranted || serialReady,
                    fastbootSerial = ids?.fastbootSerial ?: "N/A",
                    imei1 = ids?.imei1 ?: "N/A",
                    imei2 = ids?.imei2 ?: "N/A",
                    deviceSn = ids?.serialNumber ?: if (shizukuGranted || serialReady) "Không thể lấy được thông tin" else "N/A",
                    activationDate = resolvedActivation,
                    selinuxStatus = ids?.selinuxMode ?: rawSystem.selinuxStatus,
                    rootModules = ids?.rootModules ?: emptyList()
                )
                BatteryLabManager.onBatterySample(ctx, battery)
                val network = BatteryNetworkCollector.collectNetwork(ctx)
                val thermalZones = CameraSensorCollector.collectThermalZones(battery.temperatureC)

                val nowMs = System.currentTimeMillis()
                val dtSec = ((nowMs - prevTimeMs).coerceAtLeast(500L)) / 1000f
                val curRx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
                val curTx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
                val rxKbps = ((curRx - prevRxBytes).coerceAtLeast(0L) / 1024f) / dtSec
                val txKbps = ((curTx - prevTxBytes).coerceAtLeast(0L) / 1024f) / dtSec
                prevRxBytes = curRx
                prevTxBytes = curTx
                prevTimeMs = nowMs

                val cpuTemp = thermalZones.firstOrNull { it.type.contains("CPU", true) }?.tempC?.toFloat() ?: battery.temperatureC.toFloat()
                val gpuTemp = thermalZones.firstOrNull { it.type.contains("GPU", true) }?.tempC?.toFloat() ?: cpuTemp
                val socTemp = thermalZones.firstOrNull { it.type.contains("SoC", true) }?.tempC?.toFloat() ?: cpuTemp

                var coreOffset = 0
                val clusterAvg = hardware.clusters.map { cluster ->
                    val slice = hardware.coreFreqs.drop(coreOffset).take(cluster.coreCount)
                    coreOffset += cluster.coreCount
                    if (slice.isNotEmpty()) slice.map { it.currentMhz }.average().toInt() else 0
                }

                val sample = MonitorSample(
                    timestampMs = nowMs,
                    cpuLoad = hardware.cpuLoadPercent,
                    cpuTempC = cpuTemp,
                    gpuTempC = gpuTemp,
                    socTempC = socTemp,
                    batteryTempC = battery.temperatureC.toFloat(),
                    clusterAvgMhz = clusterAvg,
                    coreMhz = hardware.coreFreqs.map { it.currentMhz },
                    ramAvailGb = hardware.ramFreeGb.toFloat(),
                    ramUsedGb = hardware.ramUsedGb.toFloat(),
                    zramUsedGb = hardware.zramUsedGb.toFloat(),
                    batteryPowerW = kotlin.math.abs(battery.powerW).toFloat(),
                    batteryCurrentMa = battery.currentMa,
                    batteryVoltageV = battery.voltageV.toFloat(),
                    batteryChargeMah = battery.chargeCounterMah,
                    netRxKbps = rxKbps,
                    netTxKbps = txKbps,
                    wifiDbm = network.wifiDbm,
                    wifiMbps = network.wifiSpeedMbps,
                    refreshRateHz = hardware.screenRefreshRateHz
                )

                val prev = _state.value
                val nextCpuHist = (prev.cpuHistory + hardware.cpuLoadPercent).takeLast(30)
                val nextCurHist = (prev.currentHistory + battery.currentMa).takeLast(30)
                val nextMonitorHist = (prev.monitorHistory + sample).takeLast(3600)

                _state.value = DeviceDashboardState(
                    hardware = hardware,
                    system = system,
                    battery = battery,
                    network = network,
                    cameras = cameras,
                    sensors = sensors,
                    thermalZones = thermalZones,
                    sensorLiveValues = if (activeTabIndex == 5) liveValues.toMap() else prev.sensorLiveValues,
                    appCounts = appCounts,
                    installedApps = installedApps,
                    cpuHistory = nextCpuHist,
                    currentHistory = nextCurHist,
                    monitorHistory = nextMonitorHist
                )
                tick++
                delay(500L)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        sensorManager.unregisterListener(this)
        runCatching { getApplication<Application>().unregisterReceiver(screenReceiver) }
        runCatching { Shizuku.removeRequestPermissionResultListener(shizukuPermListener) }
    }
}
