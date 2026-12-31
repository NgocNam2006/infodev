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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.SettingsSuggest
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.infodev.data.OtaReleaseInfo
import com.infodev.data.OtaUpdater
import com.infodev.ui.DeviceViewModel
import com.infodev.ui.components.OtaUpdateDialog
import com.infodev.ui.components.SegmentedPillBar
import com.infodev.ui.tabs.AppsTab
import com.infodev.ui.tabs.BatteryTab
import com.infodev.ui.tabs.CameraTab
import com.infodev.ui.tabs.CopyrightDonateTab
import com.infodev.ui.tabs.DashboardTab
import com.infodev.ui.tabs.HardwareTab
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            ThongTinThietBiTheme {
                MainScreen()
            }
        }
    }
}

private data class NavItem(val label: String, val icon: ImageVector)

@Composable
fun MainScreen(vm: DeviceViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    var selectedNav by remember { mutableIntStateOf(0) }
    var hwSubTab by remember { mutableIntStateOf(0) }
    var connSubTab by remember { mutableIntStateOf(0) }
    var sensorSubTab by remember { mutableIntStateOf(0) }
    var sysSubTab by remember { mutableIntStateOf(0) }
    var otaRelease by remember { mutableStateOf<OtaReleaseInfo?>(null) }
    var showOtaDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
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

    val navItems = listOf(
        NavItem("Tổng quan", Icons.Outlined.Dashboard),
        NavItem("Phần cứng", Icons.Outlined.Memory),
        NavItem("Pin & Mạng", Icons.Outlined.WifiTethering),
        NavItem("Cảm biến", Icons.Outlined.Sensors),
        NavItem("Ứng dụng", Icons.Outlined.Apps),
        NavItem("Hệ thống", Icons.Outlined.SettingsSuggest)
    )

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
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "InfoDev",
                                color = TextPrimary,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = CyanAccent.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = "v0.2.6",
                                    color = EmeraldAccent,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = state.system.deviceDisplayName.ifEmpty { "Đang đọc thiết bị..." },
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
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
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = RoseAccent.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, RoseAccent.copy(alpha = 0.4f)),
                            modifier = Modifier.clickable {
                                selectedNav = 5
                                sysSubTab = 1
                            }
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
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = BentoCardBg,
                            border = BorderStroke(1.dp, BentoBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(EmeraldAccent)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "LIVE",
                                    color = EmeraldAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            Column {
                HorizontalDivider(thickness = 1.dp, color = BentoBorder)
                NavigationBar(
                    containerColor = BentoCardBg,
                    tonalElevation = 0.dp
                ) {
                navItems.forEachIndexed { idx, item ->
                    val selected = selectedNav == idx
                    NavigationBarItem(
                        selected = selected,
                        onClick = { selectedNav = idx },
                        icon = {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        label = {
                            Text(
                                text = item.label,
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = CyanAccent,
                            selectedTextColor = CyanAccent,
                            indicatorColor = CyanAccent.copy(alpha = 0.14f),
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary
                        )
                    )
                }
            }
        }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedNav) {
                0 -> DashboardTab(state) { navTarget, subTarget ->
                    selectedNav = navTarget
                    if (navTarget == 1) hwSubTab = subTarget
                    if (navTarget == 2) connSubTab = subTarget
                    if (navTarget == 3) sensorSubTab = subTarget
                }
                1 -> Column(modifier = Modifier.fillMaxSize()) {
                    SegmentedPillBar(
                        options = listOf("Phần cứng", "Giám sát hệ thống"),
                        selectedIndex = hwSubTab,
                        onSelect = { hwSubTab = it },
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                    if (hwSubTab == 0) HardwareTab(state.hardware)
                    else SystemMonitorTab(state)
                }
                2 -> Column(modifier = Modifier.fillMaxSize()) {
                    SegmentedPillBar(
                        options = listOf("Pin & Năng lượng", "Mạng & SIM"),
                        selectedIndex = connSubTab,
                        onSelect = { connSubTab = it },
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                    if (connSubTab == 0) BatteryTab(state.battery, state.currentHistory)
                    else NetworkTab(state.network)
                }
                3 -> Column(modifier = Modifier.fillMaxSize()) {
                    SegmentedPillBar(
                        options = listOf("Cảm biến & Nhiệt độ", "Máy ảnh (${state.cameras.size})"),
                        selectedIndex = sensorSubTab,
                        onSelect = { sensorSubTab = it },
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                    if (sensorSubTab == 0) SensorsTab(state.sensors, state.thermalZones, state.sensorLiveValues)
                    else CameraTab(state.cameras)
                }
                4 -> AppsTab(state.installedApps, state.appCounts)
                5 -> Column(modifier = Modifier.fillMaxSize()) {
                    SegmentedPillBar(
                        options = listOf("Hệ thống", "Copyright & Donate"),
                        selectedIndex = sysSubTab,
                        onSelect = { sysSubTab = it },
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                    if (sysSubTab == 0) SystemTab(state.system)
                    else CopyrightDonateTab()
                }
            }
        }
    }
}
