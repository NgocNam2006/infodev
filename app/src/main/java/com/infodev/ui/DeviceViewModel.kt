package com.infodev.ui

import android.app.Application
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.infodev.data.BatteryNetworkCollector
import com.infodev.data.CameraSensorCollector
import com.infodev.data.HardwareCollector
import com.infodev.data.SystemCollector
import com.infodev.model.DeviceDashboardState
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

    private val sensorManager = application.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val liveValues = ConcurrentHashMap<Int, List<Float>>()

    init {
        registerLiveSensors()
        loadStaticAndStartPolling()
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

    private fun loadStaticAndStartPolling() {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val cameras = CameraSensorCollector.collectCameras(ctx)
            val sensors = CameraSensorCollector.collectSensors(ctx)
            val appCounts = SystemCollector.collectAppCounts(ctx)
            val installedApps = SystemCollector.collectInstalledApps(ctx)

            while (isActive) {
                val hardware = HardwareCollector.collect(ctx)
                val system = SystemCollector.collect(ctx)
                val battery = BatteryNetworkCollector.collectBattery(ctx)
                val network = BatteryNetworkCollector.collectNetwork(ctx)
                val thermalZones = CameraSensorCollector.collectThermalZones(battery.temperatureC)

                val prev = _state.value
                val nextCpuHist = (prev.cpuHistory + hardware.cpuLoadPercent).takeLast(30)
                val nextCurHist = (prev.currentHistory + battery.currentMa).takeLast(30)

                _state.value = DeviceDashboardState(
                    hardware = hardware,
                    system = system,
                    battery = battery,
                    network = network,
                    cameras = cameras,
                    sensors = sensors,
                    thermalZones = thermalZones,
                    sensorLiveValues = liveValues.toMap(),
                    appCounts = appCounts,
                    installedApps = installedApps,
                    cpuHistory = nextCpuHist,
                    currentHistory = nextCurHist
                )
                delay(1500L)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        sensorManager.unregisterListener(this)
    }
}
