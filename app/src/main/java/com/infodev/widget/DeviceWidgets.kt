package com.infodev.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.infodev.MainActivity
import com.infodev.data.BatteryNetworkCollector
import com.infodev.data.GameProfileManager
import com.infodev.data.GameSessionManager
import com.infodev.data.GameSuitePrefs
import com.infodev.data.HardwareCollector
import com.infodev.data.ShizukuHelper
import com.infodev.data.SystemCollector
import com.infodev.service.AutoGameWatcherService
import com.infodev.service.FloatingMonitorService
import com.infodev.service.GameSpaceOverlayService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// 1. Widget Thông tin thiết bị (Modular)
class DeviceInfoWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val sys = SystemCollector.collect(context)
        val hw = HardwareCollector.collect(context)
        provideContent {
            WidgetCard(title = "Thiết bị", subtitle = "API ${sys.apiLevel}", accent = WidgetCyan) {
                WidgetModuleRow(
                    leftLabel = "Tên máy",
                    leftValue = sys.deviceDisplayName,
                    leftColor = WidgetCyan,
                    rightLabel = "Mã máy",
                    rightValue = sys.model,
                    rightColor = WidgetEmerald
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                WidgetModuleRow(
                    leftLabel = "Tên CPU",
                    leftValue = hw.socName,
                    rightLabel = "Mã CPU",
                    rightValue = hw.socCode.ifEmpty { hw.hardware }
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                WidgetModuleRow(
                    leftLabel = "GPU",
                    leftValue = hw.gpuName,
                    rightLabel = "Thời gian chạy",
                    rightValue = sys.uptimeFormatted
                )
            }
        }
    }
}

class DeviceInfoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DeviceInfoWidget()
}

// 2. Widget Pin (Modular)
class BatteryWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val bat = BatteryNetworkCollector.collectBattery(context)
        val batColor = if (bat.isCharging) WidgetEmerald else WidgetAmber
        provideContent {
            WidgetCard(title = "Pin & Năng lượng", subtitle = bat.statusText, accent = batColor) {
                WidgetModuleRow(
                    leftLabel = "Dung lượng",
                    leftValue = "${bat.percent}%",
                    leftColor = batColor,
                    rightLabel = "Nhiệt độ",
                    rightValue = String.format("%.1f °C", bat.temperatureC),
                    rightColor = WidgetAmber
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                WidgetModuleRow(
                    leftLabel = "Dòng điện",
                    leftValue = "${bat.currentMa} mA",
                    rightLabel = "Điện áp • Công suất",
                    rightValue = String.format("%.2fV • %.1fW", bat.voltageV, bat.powerW)
                )
            }
        }
    }
}

class BatteryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BatteryWidget()
}

// 3. Widget CPU (Modular)
class CpuWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val hw = HardwareCollector.collect(context)
        val avgMhz = if (hw.coreFreqs.isNotEmpty()) hw.coreFreqs.map { it.currentMhz }.average().toInt() else 0
        provideContent {
            WidgetCard(title = "CPU Telemetry", subtitle = "${hw.coreCount} nhân", accent = WidgetCyan) {
                WidgetModuleRow(
                    leftLabel = "Tải CPU",
                    leftValue = "${hw.cpuLoadPercent}%",
                    leftColor = WidgetCyan,
                    rightLabel = "Xung trung bình",
                    rightValue = "$avgMhz MHz"
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                WidgetModuleRow(
                    leftLabel = "Tên CPU",
                    leftValue = hw.socName,
                    rightLabel = "Mã CPU",
                    rightValue = hw.socCode.ifEmpty { hw.hardware }
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                WidgetModuleRow(
                    leftLabel = "GPU",
                    leftValue = hw.gpuName,
                    rightLabel = "Governor",
                    rightValue = hw.governor
                )
            }
        }
    }
}

class CpuWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CpuWidget()
}

// 4. Widget RAM & Lưu trữ (Modular)
class MemoryWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val hw = HardwareCollector.collect(context)
        provideContent {
            WidgetCard(title = "RAM & Lưu trữ", subtitle = "Bộ nhớ", accent = WidgetEmerald) {
                WidgetModuleRow(
                    leftLabel = "RAM (${hw.ramPercent}%)",
                    leftValue = String.format("%.1f / %.1f GB", hw.ramUsedGb, hw.ramTotalGb),
                    leftColor = WidgetEmerald,
                    rightLabel = "RAM trống",
                    rightValue = String.format("%.1f GB", hw.ramFreeGb)
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                WidgetModuleRow(
                    leftLabel = "Lưu trữ (${hw.storagePercent}%)",
                    leftValue = String.format("%.0f / %.0f GB", hw.storageUsedGb, hw.storageTotalGb),
                    leftColor = WidgetViolet,
                    rightLabel = "Còn trống",
                    rightValue = String.format("%.1f GB", hw.storageFreeGb)
                )
            }
        }
    }
}

class MemoryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MemoryWidget()
}

// 5. Widget Mạng (Modular)
class NetworkWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val net = BatteryNetworkCollector.collectNetwork(context)
        provideContent {
            WidgetCard(title = "Mạng & Kết nối", subtitle = net.activeType, accent = WidgetEmerald) {
                WidgetModuleRow(
                    leftLabel = "Tốc độ",
                    leftValue = if (net.isWifiConnected) "${net.wifiSpeedMbps} Mbps" else net.phoneType,
                    leftColor = WidgetEmerald,
                    rightLabel = "Tín hiệu",
                    rightValue = if (net.isWifiConnected) "${net.wifiSignalPercent}% (${net.wifiDbm}dBm)" else net.activeType
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                WidgetModuleRow(
                    leftLabel = "Kênh / Tần số",
                    leftValue = if (net.wifiFreqMhz > 0) "CH ${net.wifiChannel} • ${net.wifiFreqMhz}MHz" else "--",
                    rightLabel = "IPv4",
                    rightValue = net.wifiIpv4.ifEmpty { net.mobileIp.ifEmpty { "--" } }
                )
            }
        }
    }
}

class NetworkWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NetworkWidget()
}

// 6. Widget Tổng quan (Modular 2x2 Grid)
class OverviewWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val sys = SystemCollector.collect(context)
        val hw = HardwareCollector.collect(context)
        val bat = BatteryNetworkCollector.collectBattery(context)
        val net = BatteryNetworkCollector.collectNetwork(context)
        provideContent {
            WidgetCard(title = sys.deviceDisplayName, subtitle = sys.model, accent = WidgetCyan) {
                WidgetModuleRow(
                    leftLabel = "Pin (${bat.statusText})",
                    leftValue = "${bat.percent}% • ${String.format("%.0f°C", bat.temperatureC)}",
                    leftColor = WidgetAmber,
                    rightLabel = "RAM",
                    rightValue = "${hw.ramPercent}% (${String.format("%.1fG", hw.ramUsedGb)})",
                    rightColor = WidgetEmerald
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                WidgetModuleRow(
                    leftLabel = "Lưu trữ",
                    leftValue = "${hw.storagePercent}% (${String.format("%.0fG", hw.storageFreeGb)} trống)",
                    leftColor = WidgetViolet,
                    rightLabel = "Mạng",
                    rightValue = if (net.isWifiConnected) "Wi-Fi ${net.wifiSpeedMbps}M" else net.activeType,
                    rightColor = WidgetCyan
                )
            }
        }
    }
}

class OverviewWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = OverviewWidget()
}

// 7. Widget Kiểu Terminal (4x2)
class TerminalWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val sys = SystemCollector.collect(context)
        val hw = HardwareCollector.collect(context)
        val bat = BatteryNetworkCollector.collectBattery(context)
        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(WidgetBg)
                    .cornerRadius(18.dp)
                    .clickable(actionStartActivity<MainActivity>())
                    .padding(10.dp)
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("● ", style = TextStyle(color = WidgetRose, fontSize = 11.sp))
                    Text("● ", style = TextStyle(color = WidgetAmber, fontSize = 11.sp))
                    Text("● ", style = TextStyle(color = WidgetEmerald, fontSize = 11.sp))
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = "device_info.sh",
                        style = TextStyle(color = WidgetMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Text(
                        text = "↻",
                        style = TextStyle(color = WidgetCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        modifier = GlanceModifier
                            .background(WidgetModuleBg)
                            .cornerRadius(8.dp)
                            .clickable(actionRunCallback<RefreshAllWidgetsAction>())
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
                Spacer(modifier = GlanceModifier.height(6.dp))
                TermLine("Device", "${sys.deviceDisplayName} (${sys.model})", WidgetCyan)
                TermLine("System", "${sys.androidVersion} (API ${sys.apiLevel})", WidgetDark)
                TermLine("SOC", "${hw.socName} (${hw.socCode})", WidgetEmerald)
                TermLine("Battery", "${bat.percent}% ${String.format("%.1f°C", bat.temperatureC)} ${bat.statusText}", WidgetAmber)
                TermLine("Disk", String.format("%.1fG / %.0fG (%d%%)", hw.storageUsedGb, hw.storageTotalGb, hw.storagePercent), WidgetViolet)
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = "InfoDev@${sys.device}:~$ _",
                    style = TextStyle(color = WidgetEmerald, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun TermLine(key: String, value: String, color: androidx.glance.unit.ColorProvider) {
    Row(modifier = GlanceModifier.fillMaxWidth().padding(vertical = 1.dp)) {
        Text(
            text = key.padEnd(7, ' ') + ": ",
            style = TextStyle(color = WidgetMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace),
            maxLines = 1
        )
        Text(
            text = value,
            style = TextStyle(color = color, fontSize = 10.sp, fontFamily = FontFamily.Monospace),
            maxLines = 2
        )
    }
}

class TerminalWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TerminalWidget()
}

// 8. Widget RAM sử dụng (2x1 Compact)
class RamRingWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val hw = HardwareCollector.collect(context)
        provideContent {
            WidgetCard(title = "RAM sử dụng", accent = WidgetEmerald) {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(WidgetModuleBg)
                        .cornerRadius(14.dp)
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${hw.ramPercent}%",
                        style = TextStyle(color = WidgetEmerald, fontSize = 20.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                    Text(
                        text = String.format("%.1fG / %.1fG", hw.ramUsedGb, hw.ramTotalGb),
                        style = TextStyle(color = WidgetDark, fontSize = 10.sp, fontFamily = FontFamily.Monospace),
                        maxLines = 1
                    )
                    Text(
                        text = String.format("Trống %.1fG", hw.ramFreeGb),
                        style = TextStyle(color = WidgetMuted, fontSize = 9.sp),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

class RamRingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RamRingWidget()
}

// 9. Widget Tổng quan về thiết bị (4x2 3-Column Bento)
class BentoOverviewWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val sys = SystemCollector.collect(context)
        val hw = HardwareCollector.collect(context)
        val bat = BatteryNetworkCollector.collectBattery(context)
        val net = BatteryNetworkCollector.collectNetwork(context)
        val dateStr = SimpleDateFormat("EEE, dd/MM", Locale("vi", "VN")).format(Date())

        provideContent {
            WidgetCard(title = "Tổng quan về thiết bị", subtitle = dateStr, accent = WidgetCyan) {
                Row(modifier = GlanceModifier.fillMaxSize()) {
                    // Col 1: Connectivity & Battery
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        WidgetModuleTile(
                            label = "Wi-Fi",
                            value = if (net.isWifiConnected) "${net.wifiSpeedMbps}M" else "Tắt",
                            valueColor = if (net.isWifiConnected) WidgetEmerald else WidgetMuted,
                            modifier = GlanceModifier.fillMaxWidth()
                        )
                        Spacer(modifier = GlanceModifier.height(5.dp))
                        WidgetModuleTile(
                            label = "Pin",
                            value = "${bat.percent}%",
                            valueColor = WidgetAmber,
                            modifier = GlanceModifier.fillMaxWidth()
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    // Col 2: Device & SoC & Android
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        WidgetModuleTile(
                            label = sys.deviceDisplayName,
                            value = hw.socName,
                            valueColor = WidgetCyan,
                            modifier = GlanceModifier.fillMaxWidth()
                        )
                        Spacer(modifier = GlanceModifier.height(5.dp))
                        WidgetModuleTile(
                            label = "Hệ điều hành",
                            value = sys.androidVersion,
                            modifier = GlanceModifier.fillMaxWidth()
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    // Col 3: Storage Free & Model
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        WidgetModuleTile(
                            label = "Bộ nhớ trống",
                            value = String.format("%.1fG", hw.storageFreeGb),
                            valueColor = WidgetViolet,
                            modifier = GlanceModifier.fillMaxWidth()
                        )
                        Spacer(modifier = GlanceModifier.height(5.dp))
                        WidgetModuleTile(
                            label = sys.brand,
                            value = sys.model,
                            valueColor = WidgetEmerald,
                            modifier = GlanceModifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

class BentoOverviewWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BentoOverviewWidget()
}

private val GamePkgParamKey = ActionParameters.Key<String>("game_pkg")

class ToggleHudWidgetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } else {
            if (FloatingMonitorService.isRunning) {
                context.stopService(Intent(context, FloatingMonitorService::class.java))
            } else {
                context.startService(Intent(context, FloatingMonitorService::class.java))
            }
        }
        GameBoosterWidget().updateAll(context)
    }
}

class BoostRamWidgetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val ok = ShizukuHelper.trimBackgroundApps()
        ShizukuHelper.trimDeviceCaches()
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            Toast.makeText(
                context,
                if (ok) "InfoDev: Đã dọn RAM & Cache nền" else "Cần Shizuku/Root để dọn sâu RAM nền",
                Toast.LENGTH_SHORT
            ).show()
        }
        GameBoosterWidget().updateAll(context)
    }
}

class LaunchGameWidgetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val pkg = parameters[GamePkgParamKey] ?: return
        val profile = GameProfileManager.getProfile(context, pkg)
        GameProfileManager.applyProfile(context, profile)

        val canOverlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
        if (canOverlay && !GameSpaceOverlayService.isRunning) {
            context.startService(Intent(context, GameSpaceOverlayService::class.java))
        }
        if (profile.autoHud && canOverlay && !FloatingMonitorService.isRunning) {
            context.startService(Intent(context, FloatingMonitorService::class.java))
        }
        if (profile.autoRecord && !GameSessionManager.isRecording) {
            val bat = BatteryNetworkCollector.collectBattery(context)
            val label = runCatching {
                context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(pkg, 0)).toString()
            }.getOrDefault(pkg)
            GameSessionManager.startRecording(bat.percent, pkg, label)
        }
        AutoGameWatcherService.markLaunchedGame(context, pkg)
        val launch = context.packageManager.getLaunchIntentForPackage(pkg)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
        }
        GameBoosterWidget().updateAll(context)
    }
}

// 10. Widget Bảng điều khiển Game Booster (4x2)
class GameBoosterWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val hw = HardwareCollector.collect(context)
        val bat = BatteryNetworkCollector.collectBattery(context)
        val suite = GameSuitePrefs.load(context)
        val hudRunning = FloatingMonitorService.isRunning
        val pm = context.packageManager

        val topGames = suite.gamePackages.take(3).map { pkg ->
            val label = runCatching {
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            }.getOrDefault(pkg)
            pkg to label
        }

        provideContent {
            WidgetCard(
                title = "Game Booster",
                subtitle = "${String.format("%.1f°C", bat.temperatureC)} • ${bat.percent}%",
                accent = WidgetEmerald
            ) {
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    WidgetModuleTile(
                        label = if (hudRunning) "HUD ĐANG BẬT" else "BẬT HUD FPS",
                        value = if (hudRunning) "Bấm để tắt" else "Mở ngay",
                        valueColor = if (hudRunning) WidgetRose else WidgetCyan,
                        modifier = GlanceModifier
                            .defaultWeight()
                            .clickable(actionRunCallback<ToggleHudWidgetAction>())
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    WidgetModuleTile(
                        label = "DỌN RAM NỀN",
                        value = "RAM ${hw.ramPercent}%",
                        valueColor = WidgetEmerald,
                        modifier = GlanceModifier
                            .defaultWeight()
                            .clickable(actionRunCallback<BoostRamWidgetAction>())
                    )
                }
                Spacer(modifier = GlanceModifier.height(6.dp))
                if (topGames.isEmpty()) {
                    WidgetModuleTile(
                        label = "CHƯA CHỌN GAME",
                        value = "Bấm để thêm game vào Game Hub",
                        valueColor = WidgetMuted,
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .clickable(actionStartActivity<MainActivity>())
                    )
                } else {
                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        topGames.forEachIndexed { idx, (pkg, name) ->
                            if (idx > 0) Spacer(modifier = GlanceModifier.width(5.dp))
                            WidgetModuleTile(
                                label = "CHƠI + HUD",
                                value = name.take(10),
                                valueColor = WidgetAmber,
                                modifier = GlanceModifier
                                    .defaultWeight()
                                    .clickable(
                                        actionRunCallback<LaunchGameWidgetAction>(
                                            actionParametersOf(GamePkgParamKey to pkg)
                                        )
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

class GameBoosterWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GameBoosterWidget()
}
