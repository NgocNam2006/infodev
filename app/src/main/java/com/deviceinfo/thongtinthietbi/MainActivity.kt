package com.deviceinfo.thongtinthietbi

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.deviceinfo.thongtinthietbi.ui.DeviceViewModel
import com.deviceinfo.thongtinthietbi.ui.tabs.BatteryTab
import com.deviceinfo.thongtinthietbi.ui.tabs.CameraTab
import com.deviceinfo.thongtinthietbi.ui.tabs.DashboardTab
import com.deviceinfo.thongtinthietbi.ui.tabs.HardwareTab
import com.deviceinfo.thongtinthietbi.ui.tabs.NetworkTab
import com.deviceinfo.thongtinthietbi.ui.tabs.SensorsTab
import com.deviceinfo.thongtinthietbi.ui.tabs.SystemTab
import com.deviceinfo.thongtinthietbi.ui.theme.CardBg
import com.deviceinfo.thongtinthietbi.ui.theme.GreenPrimary
import com.deviceinfo.thongtinthietbi.ui.theme.SurfaceBg
import com.deviceinfo.thongtinthietbi.ui.theme.TextSecondary
import com.deviceinfo.thongtinthietbi.ui.theme.ThongTinThietBiTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ThongTinThietBiTheme {
                MainScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(vm: DeviceViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    val tabs = listOf(
        "Bảng điều khiển",
        "Phần cứng",
        "Hệ thống",
        "Pin",
        "Mạng",
        "Máy ảnh",
        "Cảm biến"
    )
    val pagerState = rememberPagerState(pageCount = { tabs.size })
    val scope = rememberCoroutineScope()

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
        containerColor = SurfaceBg,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = "Thông tin thiết bị",
                            color = GreenPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 21.sp
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = CardBg)
                )
                ScrollableTabRow(
                    selectedTabIndex = pagerState.currentPage,
                    containerColor = CardBg,
                    contentColor = GreenPrimary,
                    edgePadding = 12.dp,
                    indicator = { tabPositions ->
                        if (pagerState.currentPage < tabPositions.size) {
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[pagerState.currentPage]),
                                color = GreenPrimary
                            )
                        }
                    }
                ) {
                    tabs.forEachIndexed { index, title ->
                        val selected = pagerState.currentPage == index
                        Tab(
                            selected = selected,
                            onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                            text = {
                                Text(
                                    text = title,
                                    color = if (selected) GreenPrimary else TextSecondary,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 14.sp
                                )
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { page ->
            when (page) {
                0 -> DashboardTab(state) { targetTab ->
                    scope.launch { pagerState.animateScrollToPage(targetTab) }
                }
                1 -> HardwareTab(state.hardware)
                2 -> SystemTab(state.system)
                3 -> BatteryTab(state.battery, state.currentHistory)
                4 -> NetworkTab(state.network)
                5 -> CameraTab(state.cameras)
                6 -> SensorsTab(state.sensors)
            }
        }
    }
}
