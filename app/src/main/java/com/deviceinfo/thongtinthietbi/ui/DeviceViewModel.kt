package com.deviceinfo.thongtinthietbi.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.deviceinfo.thongtinthietbi.data.BatteryNetworkCollector
import com.deviceinfo.thongtinthietbi.data.CameraSensorCollector
import com.deviceinfo.thongtinthietbi.data.HardwareCollector
import com.deviceinfo.thongtinthietbi.data.SystemCollector
import com.deviceinfo.thongtinthietbi.model.DeviceDashboardState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class DeviceViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(DeviceDashboardState())
    val state: StateFlow<DeviceDashboardState> = _state.asStateFlow()

    init {
        loadStaticAndStartPolling()
    }

    private fun loadStaticAndStartPolling() {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val cameras = CameraSensorCollector.collectCameras(ctx)
            val sensors = CameraSensorCollector.collectSensors(ctx)
            val appCounts = SystemCollector.collectAppCounts(ctx)

            while (isActive) {
                val hardware = HardwareCollector.collect(ctx)
                val system = SystemCollector.collect(ctx)
                val battery = BatteryNetworkCollector.collectBattery(ctx)
                val network = BatteryNetworkCollector.collectNetwork(ctx)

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
                    appCounts = appCounts,
                    cpuHistory = nextCpuHist,
                    currentHistory = nextCurHist
                )
                delay(1500L)
            }
        }
    }
}
