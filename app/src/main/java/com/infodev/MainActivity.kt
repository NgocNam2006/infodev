package com.infodev

import android.Manifest
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Copyright
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.SettingsSuggest
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.infodev.data.AppPrefs
import com.infodev.data.GameProfileManager
import com.infodev.data.GameSpaceRestoreManager
import com.infodev.data.OtaReleaseInfo
import com.infodev.data.OtaUpdater
import com.infodev.data.ReportExporter
import com.infodev.data.SpecCardExporter
import com.infodev.service.AutoGameWatcherService
import com.infodev.service.GameSpaceOverlayService
import com.infodev.ui.DeviceViewModel
import com.infodev.ui.components.OtaUpdateDialog
import com.infodev.ui.tabs.AppsTab
import com.infodev.ui.tabs.BatteryTab
import com.infodev.ui.tabs.CameraTab
import com.infodev.ui.tabs.CopyrightDonateTab
import com.infodev.ui.tabs.DashboardTab
import com.infodev.ui.tabs.GameHubTab
import com.infodev.ui.tabs.HardwareTab
import com.infodev.ui.tabs.HardwareTestTab
import com.infodev.ui.tabs.NetworkTab
import com.infodev.ui.tabs.SensorsTab
import com.infodev.ui.tabs.SystemMonitorTab
import com.infodev.ui.tabs.SystemTab
import com.infodev.ui.theme.BentoBorder
import com.infodev.ui.theme.BentoCardBg
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.ObsidianBg
import com.infodev.ui.theme.RoseAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary
import com.infodev.ui.theme.ThongTinThietBiTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppPrefs.load(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            val appCfg by AppPrefs.state.collectAsState()
            ThongTinThietBiTheme(appConfig = appCfg) {
                MainScreen()
            }
        }
    }
}

private data class DrawerNavItem(val label: String, val icon: ImageVector, val topBarTitle: String = label.substringBefore(" ("))

@Composable
fun MainScreen(vm: DeviceViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    val appCfg by AppPrefs.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    var selectedTab by remember { mutableIntStateOf(0) }
    var otaRelease by remember { mutableStateOf<OtaReleaseInfo?>(null) }
    var showOtaDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!GameSpaceOverlayService.isRunning && !AutoGameWatcherService.isRunning) {
            Thread {
                if (GameSpaceRestoreManager.hasPendingChanges(context)) {
                    GameSpaceRestoreManager.restoreAll(context)
                }
                GameProfileManager.restoreAfterGame(context)
            }.start()
        }
        OtaUpdater.checkLatestRelease(context).onSuccess { rel ->
            otaRelease = rel
            if (rel.isUpdateAvailable) {
                showOtaDialog = true
            }
        }
    }

    if (showOtaDialog && otaRelease != null) {
        OtaUpdateDialog(release = otaRelease!!, onDismiss = { showOtaDialog = false })
    }

    val isEn = appCfg.language == "en"
    val navItems = if (isEn) {
        listOf(
            DrawerNavItem("Overview", Icons.Outlined.Dashboard),
            DrawerNavItem("Hardware", Icons.Outlined.Memory),
            DrawerNavItem("System Monitor", Icons.Outlined.MonitorHeart),
            DrawerNavItem("Battery & Power", Icons.Outlined.BatteryChargingFull),
            DrawerNavItem("Network & SIM", Icons.Outlined.Wifi),
            DrawerNavItem("Sensors & Temp", Icons.Outlined.Sensors),
            DrawerNavItem("Camera (${state.cameras.size})", Icons.Outlined.CameraAlt),
            DrawerNavItem("Apps (${state.appCounts.total})", Icons.Outlined.Apps),
            DrawerNavItem("Tests & HUD", Icons.Outlined.Build, "Tests & HUD"),
            DrawerNavItem("Game Hub", Icons.Outlined.SportsEsports, "Game Hub"),
            DrawerNavItem("System & ROM", Icons.Outlined.SettingsSuggest, "System"),
            DrawerNavItem("Settings & Info", Icons.Outlined.Copyright, "Settings & v1.0")
        )
    } else {
        listOf(
            DrawerNavItem("Tổng quan", Icons.Outlined.Dashboard),
            DrawerNavItem("Phần cứng", Icons.Outlined.Memory),
            DrawerNavItem("Giám sát hệ thống", Icons.Outlined.MonitorHeart),
            DrawerNavItem("Pin & Năng lượng", Icons.Outlined.BatteryChargingFull),
            DrawerNavItem("Mạng & SIM", Icons.Outlined.Wifi),
            DrawerNavItem("Cảm biến & Nhiệt độ", Icons.Outlined.Sensors),
            DrawerNavItem("Máy ảnh (${state.cameras.size})", Icons.Outlined.CameraAlt),
            DrawerNavItem("Ứng dụng (${state.appCounts.total})", Icons.Outlined.Apps),
            DrawerNavItem("Kiểm tra & Cửa sổ nổi", Icons.Outlined.Build, "Kiểm tra & HUD"),
            DrawerNavItem("Game Hub & Benchmark", Icons.Outlined.SportsEsports, "Game Hub"),
            DrawerNavItem("Hệ thống & ROM", Icons.Outlined.SettingsSuggest, "Hệ thống"),
            DrawerNavItem("Cài đặt & Bản quyền", Icons.Outlined.Copyright, "Cài đặt & v1.0")
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    LaunchedEffect(Unit) {
        val perms = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.READ_PHONE_STATE
        )
        if (Build.VERSION.SDK_INT >= 31) {
            perms.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = BentoCardBg,
                drawerContentColor = TextPrimary,
                modifier = Modifier.width(290.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 16.dp, horizontal = 12.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "InfoDev",
                                color = TextPrimary,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = EmeraldAccent.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = "v1.0.2",
                                    color = EmeraldAccent,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = state.system.deviceDisplayName.ifEmpty { "Thông tin thiết bị" },
                            color = CyanAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = BentoBorder)
                    Spacer(modifier = Modifier.height(8.dp))

                    navItems.forEachIndexed { idx, item ->
                        val selected = selectedTab == idx
                        NavigationDrawerItem(
                            selected = selected,
                            onClick = {
                                selectedTab = idx
                                scope.launch { drawerState.close() }
                            },
                            icon = {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = item.label,
                                    fontSize = 14.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = CyanAccent.copy(alpha = 0.16f),
                                selectedIconColor = CyanAccent,
                                selectedTextColor = CyanAccent,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    ) {
        Scaffold(
            containerColor = ObsidianBg,
            topBar = {
                Surface(
                    color = ObsidianBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Menu,
                                    contentDescription = "Menu",
                                    tint = CyanAccent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = navItems.getOrNull(selectedTab)?.topBarTitle ?: "InfoDev",
                                        color = TextPrimary,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = EmeraldAccent.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.4f))
                                    ) {
                                        Text(
                                            text = "v1.0.2",
                                            color = EmeraldAccent,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = state.system.deviceDisplayName.ifEmpty { "Đang đọc thiết bị..." },
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (otaRelease?.isUpdateAvailable == true) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = EmeraldAccent.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.5f)),
                                    modifier = Modifier.clickable { showOtaDialog = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.SystemUpdate,
                                            contentDescription = "OTA Update",
                                            tint = EmeraldAccent,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = otaRelease!!.tagName,
                                            color = EmeraldAccent,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = { ReportExporter.shareReport(context, state) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = "Xuất báo cáo",
                                    tint = CyanAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = RoseAccent.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, RoseAccent.copy(alpha = 0.4f)),
                                modifier = Modifier.clickable { selectedTab = 11 }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.FavoriteBorder,
                                        contentDescription = "Donate",
                                        tint = RoseAccent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Donate",
                                        color = RoseAccent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
            ) {
                when (selectedTab) {
                    0 -> DashboardTab(state) { navTarget, _ -> selectedTab = navTarget }
                    1 -> HardwareTab(state.hardware)
                    2 -> SystemMonitorTab(state)
                    3 -> BatteryTab(state.battery, state.currentHistory)
                    4 -> NetworkTab(state.network)
                    5 -> SensorsTab(state.sensors, state.thermalZones, state.sensorLiveValues)
                    6 -> CameraTab(state.cameras)
                    7 -> AppsTab(state.installedApps, state.appCounts)
                    8 -> HardwareTestTab(currentBatPercent = state.battery.percent, state = state)
                    9 -> GameHubTab(state)
                    10 -> SystemTab(state.system, onExportSpecCard = { SpecCardExporter.exportAndShare(context, state) })
                    11 -> CopyrightDonateTab()
                }
            }
        }
    }
}
