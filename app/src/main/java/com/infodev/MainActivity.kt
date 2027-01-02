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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import com.infodev.ui.theme.IsLightTheme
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
                val light = IsLightTheme
                LaunchedEffect(light) {
                    enableEdgeToEdge(
                        statusBarStyle = if (light) {
                            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.dark(Color.TRANSPARENT)
                        },
                        navigationBarStyle = if (light) {
                            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.dark(Color.TRANSPARENT)
                        }
                    )
                }
                MainScreen()
            }
        }
    }
}

private data class DrawerNavItem(val label: String, val icon: ImageVector, val topBarTitle: String = label.substringBefore(" ("))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(vm: DeviceViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    val isRefreshing by vm.isRefreshing.collectAsState()
    val appCfg by AppPrefs.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    var selectedTab by remember { mutableIntStateOf(0) }
    var topBarCollapsed by remember { mutableStateOf(false) }
    var otaRelease by remember { mutableStateOf<OtaReleaseInfo?>(null) }
    var showOtaDialog by remember { mutableStateOf(false) }

    val collapseConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -28f && !topBarCollapsed) topBarCollapsed = true
                else if (available.y > 28f && topBarCollapsed) topBarCollapsed = false
                return Offset.Zero
            }
        }
    }

    LaunchedEffect(selectedTab) {
        vm.setActiveTab(selectedTab)
    }

    LaunchedEffect(selectedTab) {
        topBarCollapsed = false
    }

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
            DrawerNavItem("Tests & Benchmark", Icons.Outlined.Build, "Tests"),
            DrawerNavItem("Game Hub & Space", Icons.Outlined.SportsEsports, "Game Hub"),
            DrawerNavItem("System & ROM", Icons.Outlined.SettingsSuggest, "System"),
            DrawerNavItem("Settings & Info", Icons.Outlined.Copyright, "Settings")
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
            DrawerNavItem("Kiểm tra & Benchmark", Icons.Outlined.Build, "Kiểm tra"),
            DrawerNavItem("Game Hub & Không gian", Icons.Outlined.SportsEsports, "Game Hub"),
            DrawerNavItem("Hệ thống & ROM", Icons.Outlined.SettingsSuggest, "Hệ thống"),
            DrawerNavItem("Cài đặt & Bản quyền", Icons.Outlined.Copyright, "Cài đặt")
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

    fun selectTab(idx: Int) {
        topBarCollapsed = false
        if (selectedTab != idx) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            selectedTab = idx
        }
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
                                    text = "v1.3.4.5",
                                    color = EmeraldAccent,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = state.system.deviceDisplayName.ifEmpty { "Thông tin thiết bị" },
                            color = CyanAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(color = BentoBorder)
                    Spacer(modifier = Modifier.height(4.dp))

                    navItems.forEachIndexed { idx, item ->
                        val sectionHeader = when (idx) {
                            0 -> if (isEn) "OVERVIEW & MONITOR" else "GIÁM SÁT & TỔNG QUAN"
                            3 -> if (isEn) "HARDWARE & SENSORS" else "PHẦN CỨNG & CẢM BIẾN"
                            7 -> if (isEn) "APPS, BENCHMARK & GAME" else "ỨNG DỤNG, BENCHMARK & GAME"
                            10 -> if (isEn) "SYSTEM & SETTINGS" else "HỆ THỐNG & CÀI ĐẶT"
                            else -> null
                        }
                        if (sectionHeader != null) {
                            Text(
                                text = sectionHeader,
                                color = TextSecondary.copy(alpha = 0.78f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 4.dp)
                            )
                        }
                        val selected = selectedTab == idx
                        NavigationDrawerItem(
                            selected = selected,
                            onClick = {
                                selectTab(idx)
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
                                    fontSize = 13.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 2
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
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .padding(vertical = 1.5.dp)
                                .then(
                                    if (selected) Modifier.border(
                                        1.dp,
                                        CyanAccent.copy(alpha = 0.30f),
                                        RoundedCornerShape(12.dp)
                                    ) else Modifier
                                )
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
                    Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = if (topBarCollapsed) 6.dp else 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    scope.launch { drawerState.open() }
                                },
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
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    if (otaRelease?.isUpdateAvailable == true) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = EmeraldAccent.copy(alpha = 0.18f),
                                            border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.55f)),
                                            modifier = Modifier.clickable { showOtaDialog = true }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.SystemUpdate,
                                                    contentDescription = "OTA Update",
                                                    tint = EmeraldAccent,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text(
                                                    text = otaRelease!!.tagName,
                                                    color = EmeraldAccent,
                                                    fontSize = 10.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    } else {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = EmeraldAccent.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.4f))
                                        ) {
                                            Text(
                                                text = "v1.3.4.5",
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
                                }
                                AnimatedVisibility(
                                    visible = !topBarCollapsed || appCfg.reduceMotion,
                                    enter = expandVertically(tween(160)) + fadeIn(tween(160)),
                                    exit = shrinkVertically(tween(160)) + fadeOut(tween(160))
                                ) {
                                    if (!topBarCollapsed) {
                                        Text(
                                            text = state.system.deviceDisplayName.ifEmpty { "Đang đọc thiết bị..." },
                                            color = TextSecondary,
                                            fontSize = 11.sp,
                                            maxLines = 2
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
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
                                modifier = Modifier.clickable { selectTab(11) }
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
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = BentoBorder.copy(alpha = 0.45f), thickness = 0.8.dp)
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .nestedScroll(collapseConnection)
            ) {
                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        vm.forceRefresh()
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    val bottomSpace = if (appCfg.showBottomNavBar) 72.dp else 0.dp
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            if (appCfg.reduceMotion) {
                                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            } else {
                                val dir = if (targetState >= initialState) 1 else -1
                                (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 14 * dir }) togetherWith
                                    (fadeOut(tween(150)) + slideOutHorizontally(tween(150)) { -it / 18 * dir })
                            }
                        },
                        label = "tabTransition",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = bottomSpace)
                    ) { tab ->
                        when (tab) {
                            0 -> DashboardTab(state) { navTarget, _ -> selectTab(navTarget) }
                            1 -> HardwareTab(state.hardware)
                            2 -> SystemMonitorTab(state)
                            3 -> BatteryTab(state.battery, state.currentHistory, state.thermalZones)
                            4 -> NetworkTab(state.network, state.installedApps, state.system.shizukuGranted)
                            5 -> SensorsTab(state.sensors, state.thermalZones, state.sensorLiveValues, state.battery.temperatureC)
                            6 -> CameraTab(state.cameras)
                            7 -> AppsTab(state.installedApps, state.appCounts)
                            8 -> HardwareTestTab(currentBatPercent = state.battery.percent, state = state)
                            9 -> GameHubTab(state)
                            10 -> SystemTab(state.system, onExportSpecCard = { SpecCardExporter.exportAndShare(context, state) })
                            11 -> CopyrightDonateTab(state)
                        }
                    }
                }

                // Floating Bottom Pill Navigation Bar
                if (appCfg.showBottomNavBar) {
                    FloatingPillBottomBar(
                        selectedTab = selectedTab,
                        isEn = isEn,
                        onSelectTab = { selectTab(it) },
                        onOpenMenu = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch { drawerState.open() }
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingPillBottomBar(
    selectedTab: Int,
    isEn: Boolean,
    onSelectTab: (Int) -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val quickItems = listOf(
        Triple(0, if (isEn) "Home" else "Tổng quan", Icons.Outlined.Dashboard),
        Triple(1, if (isEn) "HW" else "Phần cứng", Icons.Outlined.Memory),
        Triple(2, if (isEn) "Live" else "Giám sát", Icons.Outlined.MonitorHeart),
        Triple(9, "Game", Icons.Outlined.SportsEsports)
    )
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(50),
        color = BentoCardBg.copy(alpha = if (IsLightTheme) 0.94f else 0.92f),
        border = BorderStroke(1.dp, BentoBorder),
        shadowElevation = if (IsLightTheme) 8.dp else 12.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            quickItems.forEach { (idx, label, icon) ->
                val active = selectedTab == idx
                val pillBg by animateColorAsState(
                    targetValue = if (active) CyanAccent.copy(alpha = 0.16f) else androidx.compose.ui.graphics.Color.Transparent,
                    animationSpec = tween(180),
                    label = "pillBg"
                )
                val contentTint by animateColorAsState(
                    targetValue = if (active) CyanAccent else TextSecondary,
                    animationSpec = tween(180),
                    label = "pillTint"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(pillBg)
                        .clickable { onSelectTab(idx) }
                        .padding(vertical = 5.dp, horizontal = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = contentTint,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = label,
                            color = contentTint,
                            fontSize = 9.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .weight(0.85f)
                    .clip(RoundedCornerShape(50))
                    .clickable { onOpenMenu() }
                    .padding(vertical = 5.dp, horizontal = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.Menu,
                        contentDescription = "Menu",
                        tint = TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "Menu",
                        color = TextSecondary,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
