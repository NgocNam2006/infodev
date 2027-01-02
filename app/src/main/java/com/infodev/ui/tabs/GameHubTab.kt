package com.infodev.ui.tabs

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.infodev.data.AppPrefs
import com.infodev.data.AppStorageBreakdown
import com.infodev.data.FloatingHudPrefs
import com.infodev.data.ArtCompileInfo
import com.infodev.data.GameCardExporter
import com.infodev.data.GameProfileManager
import com.infodev.data.GameSessionManager
import com.infodev.data.GameSpaceRestoreManager
import com.infodev.data.GameSuitePrefs
import com.infodev.data.NetworkLabManager
import com.infodev.data.PerGameProfile
import com.infodev.data.ShizukuHelper
import com.infodev.data.SystemProManager
import com.infodev.data.ThermalRuleEngine
import com.infodev.model.DeviceDashboardState
import com.infodev.model.InstalledAppInfo
import com.infodev.service.AutoGameWatcherService
import com.infodev.service.FloatingMonitorService
import com.infodev.service.GameSpaceOverlayService
import com.infodev.ui.components.BentoCard
import com.infodev.ui.components.GameBgPickerDialog
import com.infodev.ui.components.GameSpaceBannerCard
import com.infodev.ui.components.GameSpaceGridCard
import com.infodev.ui.components.HudLivePreviewBox
import com.infodev.ui.components.NeonWaveformChart
import com.infodev.ui.components.TelemetryRow
import com.infodev.ui.components.rememberAppIconBitmap
import com.infodev.ui.theme.AmberAccent
import com.infodev.ui.theme.BentoCardAlt
import com.infodev.ui.theme.BentoCardBg
import com.infodev.ui.theme.CyanAccent
import com.infodev.ui.theme.EmeraldAccent
import com.infodev.ui.theme.ObsidianBg
import com.infodev.ui.theme.RoseAccent
import com.infodev.ui.theme.TextPrimary
import com.infodev.ui.theme.TextSecondary
import com.infodev.ui.theme.VioletAccent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameHubTab(state: DeviceDashboardState) {
    val context = LocalContext.current
    val appCfg by AppPrefs.state.collectAsState()
    var suiteCfg by remember { mutableStateOf(GameSuitePrefs.load(context)) }
    var hudCfg by remember { mutableStateOf(FloatingHudPrefs.load(context)) }
    var profiles by remember { mutableStateOf(GameProfileManager.loadAllProfiles(context)) }
    var sessions by remember { mutableStateOf(GameSessionManager.loadSessions(context)) }

    // Sub-tab navigation: 0 = Trò chơi (Library), 1 = HUD & Space, 2 = Tối ưu, 3 = Nhật ký
    var activeSubTab by remember { mutableIntStateOf(0) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var dockFilterPkg by remember { mutableStateOf<String?>(null) }

    var showAppPicker by remember { mutableStateOf(false) }
    var editingProfilePkg by remember { mutableStateOf<String?>(null) }
    var editingProfileName by remember { mutableStateOf("") }
    var editingBgGame by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var bgRefreshNonce by remember { mutableIntStateOf(0) }

    var storageCache by remember { mutableStateOf<Map<String, AppStorageBreakdown>>(emptyMap()) }
    var compareIdxA by remember { mutableIntStateOf(0) }
    var compareIdxB by remember { mutableIntStateOf(if (sessions.size > 1) 1 else 0) }
    var sessionGameFilter by remember { mutableStateOf("Tất cả") }
    var selectedGameForProfile by remember {
        mutableStateOf(suiteCfg.gamePackages.firstOrNull().orEmpty())
    }

    var currentDns by remember { mutableStateOf("Đang kiểm tra...") }
    var pingResults by remember { mutableStateOf<List<ShizukuHelper.PingResult>>(emptyList()) }
    var pingRunning by remember { mutableStateOf(false) }
    var ioReadMbps by remember { mutableStateOf<Double?>(null) }
    var ioRunning by remember { mutableStateOf(false) }
    var rootState by remember { mutableStateOf(ShizukuHelper.RootControlState(hasRoot = false)) }
    var gameSpaceRunning by remember { mutableStateOf(GameSpaceOverlayService.isRunning) }

    var stdDndActive by remember { mutableStateOf(ShizukuHelper.isDndActive(context)) }
    var stdBrightManual by remember { mutableStateOf(ShizukuHelper.isBrightnessManual(context)) }
    var stdRotLocked by remember { mutableStateOf(ShizukuHelper.isRotationLocked(context)) }
    var stdBrightPercent by remember { mutableIntStateOf(ShizukuHelper.readScreenBrightnessPercent(context)) }
    var showTouchRateDialog by remember { mutableStateOf(false) }

    var shizBlurDisabled by remember { mutableStateOf(false) }
    var shizFixedPerf by remember { mutableStateOf(false) }
    var shizWifiLl by remember { mutableStateOf(false) }
    var shizSyncPaused by remember { mutableStateOf(false) }
    var shizTouchBoost by remember { mutableStateOf(false) }
    var shizFreezer by remember { mutableStateOf(false) }
    var shizBleOff by remember { mutableStateOf(false) }
    var shizHapticsOff by remember { mutableStateOf(false) }
    var shizBgNetRestrict by remember { mutableStateOf(false) }
    var shizBgLimit by remember { mutableStateOf(false) }
    var shizNoPowerThrottle by remember { mutableStateOf(false) }
    var rootHwOverlayOff by remember { mutableStateOf(false) }

    fun refreshElevatedInfo() {
        Thread {
            val dns = ShizukuHelper.readPrivateDns()
            val rState = ShizukuHelper.readRootControlState()
            Handler(Looper.getMainLooper()).post {
                currentDns = dns
                rootState = rState
            }
        }.start()
    }

    LaunchedEffect(Unit) {
        refreshElevatedInfo()
    }

    fun updateSuite(newCfg: com.infodev.data.GameSuiteConfig) {
        suiteCfg = newCfg
        GameSuitePrefs.save(context, newCfg)
        if (newCfg.autoLaunchHud) {
            if (!AutoGameWatcherService.isRunning) {
                context.startService(Intent(context, AutoGameWatcherService::class.java))
            }
        } else if (AutoGameWatcherService.isRunning) {
            context.stopService(Intent(context, AutoGameWatcherService::class.java))
        }
    }

    fun updateHud(newCfg: com.infodev.data.FloatingHudConfig) {
        hudCfg = newCfg
        FloatingHudPrefs.save(context, newCfg)
    }

    fun launchGameWithProfile(game: InstalledAppInfo, prof: PerGameProfile) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
            )
            return
        }
        Thread { GameProfileManager.applyProfile(context, prof) }.start()
        if (suiteCfg.autoGameSpace && !GameSpaceOverlayService.isRunning) {
            context.startService(Intent(context, GameSpaceOverlayService::class.java))
            gameSpaceRunning = true
        }
        if (prof.autoHud && !FloatingMonitorService.isRunning) {
            context.startService(Intent(context, FloatingMonitorService::class.java))
        }
        if (prof.autoRecord && !GameSessionManager.isRecording) {
            GameSessionManager.startRecording(state.battery.percent, game.packageName, game.name)
        }
        AutoGameWatcherService.markLaunchedGame(context, game.packageName)
        val launch = context.packageManager.getLaunchIntentForPackage(game.packageName)
        if (launch != null) {
            context.startActivity(launch)
        } else {
            Toast.makeText(context, "Không tìm thấy Activity khởi chạy cho ${game.name}", Toast.LENGTH_SHORT).show()
        }
    }

    val userApps = remember(state.installedApps) {
        state.installedApps
            .filter { !it.isSystemApp }
            .sortedWith(
                compareByDescending<InstalledAppInfo> { it.isGame }
                    .thenBy { it.name.lowercase() }
            )
    }
    val gameOnlyApps = remember(userApps) {
        userApps.filter { it.isGame }
    }
    val selectedGames = remember(userApps, suiteCfg.gamePackages) {
        userApps.filter { suiteCfg.gamePackages.contains(it.packageName) }
    }
    val displayedLibraryGames = remember(selectedGames, searchQuery, dockFilterPkg) {
        val q = searchQuery.trim().lowercase()
        selectedGames.filter { game ->
            val matchDock = dockFilterPkg == null || game.packageName == dockFilterPkg
            val matchQuery = q.isEmpty() ||
                game.name.lowercase().contains(q) ||
                game.packageName.lowercase().contains(q)
            matchDock && matchQuery
        }
    }

    LaunchedEffect(selectedGames) {
        if (dockFilterPkg != null && selectedGames.none { it.packageName == dockFilterPkg }) {
            dockFilterPkg = null
        }
        if (selectedGames.isNotEmpty()) {
            Thread {
                val map = mutableMapOf<String, AppStorageBreakdown>()
                selectedGames.forEach { g ->
                    map[g.packageName] = GameProfileManager.queryAppStorage(context, g.packageName)
                }
                Handler(Looper.getMainLooper()).post {
                    storageCache = map
                }
            }.start()
        }
    }

    // Dialog: App Picker
    if (showAppPicker) {
        var filterGameOnly by remember { mutableStateOf(gameOnlyApps.isNotEmpty()) }
        var pickerQuery by remember { mutableStateOf("") }
        val baseList = if (filterGameOnly && gameOnlyApps.isNotEmpty()) gameOnlyApps else userApps
        val displayedApps = remember(baseList, pickerQuery) {
            val q = pickerQuery.trim()
            if (q.isEmpty()) baseList
            else baseList.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.packageName.contains(q, ignoreCase = true)
            }
        }
        Dialog(onDismissRequest = { showAppPicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(540.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(BentoCardBg)
                    .padding(16.dp)
            ) {
                Text("Chọn danh sách Game", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("Tự nhận diện theo CATEGORY_GAME (${gameOnlyApps.size} game).", color = TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(ObsidianBg)
                        .border(1.dp, CyanAccent.copy(alpha = 0.22f), RoundedCornerShape(11.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (pickerQuery.isEmpty()) {
                            Text("Tìm tên game / app hoặc package...", color = TextSecondary.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        BasicTextField(
                            value = pickerQuery,
                            onValueChange = { pickerQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(color = TextPrimary, fontSize = 12.5.sp),
                            cursorBrush = SolidColor(CyanAccent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (pickerQuery.isNotEmpty()) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "Xóa",
                            tint = TextSecondary,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { pickerQuery = "" }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (filterGameOnly) EmeraldAccent.copy(alpha = 0.22f) else BentoCardAlt)
                            .clickable { filterGameOnly = true }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Game (${gameOnlyApps.size})",
                            color = if (filterGameOnly) EmeraldAccent else TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (!filterGameOnly) CyanAccent.copy(alpha = 0.22f) else BentoCardAlt)
                            .clickable { filterGameOnly = false }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Tất cả (${userApps.size})",
                            color = if (!filterGameOnly) CyanAccent else TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(displayedApps, key = { it.packageName }) { app ->
                        val checked = suiteCfg.gamePackages.contains(app.packageName)
                        val iconBmp = rememberAppIconBitmap(app.packageName)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val next = suiteCfg.gamePackages.toMutableSet()
                                    if (checked) next.remove(app.packageName) else next.add(app.packageName)
                                    updateSuite(suiteCfg.copy(gamePackages = next))
                                    if (selectedGameForProfile.isEmpty()) selectedGameForProfile = app.packageName
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = null,
                                colors = CheckboxDefaults.colors(checkedColor = EmeraldAccent)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(BentoCardAlt),
                                contentAlignment = Alignment.Center
                            ) {
                                if (iconBmp != null) {
                                    Image(
                                        bitmap = iconBmp,
                                        contentDescription = app.name,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(9.dp))
                                    )
                                } else {
                                    Icon(Icons.Outlined.SportsEsports, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(18.dp))
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                Text(app.name, color = TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(app.packageName, color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (app.isGame) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(EmeraldAccent.copy(alpha = 0.16f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("GAME", color = EmeraldAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { showAppPicker = false },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ObsidianBg),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Xong (${suiteCfg.gamePackages.size} game)", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }

    // Dialog: Touch Rate Tester
    if (showTouchRateDialog) {
        var touchPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
        var touchHz by remember { mutableIntStateOf(0) }
        var peakTouchHz by remember { mutableIntStateOf(0) }
        Dialog(
            onDismissRequest = { showTouchRateDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg)
                    .pointerInput(Unit) {
                        var windowStartNs = 0L
                        var eventCount = 0
                        awaitEachGesture {
                            while (true) {
                                val ev = awaitPointerEvent()
                                touchPoints = ev.changes.filter { it.pressed }.map { it.position }
                                if (touchPoints.isNotEmpty()) {
                                    val nowNs = System.nanoTime()
                                    if (windowStartNs == 0L) {
                                        windowStartNs = nowNs
                                        eventCount = 1
                                    } else {
                                        eventCount++
                                        val diffNs = nowNs - windowStartNs
                                        if (diffNs >= 400_000_000L) {
                                            val hz = ((eventCount * 1_000_000_000L) / diffNs).toInt().coerceIn(0, 1000)
                                            touchHz = hz
                                            if (hz > peakTouchHz) peakTouchHz = hz
                                            windowStartNs = nowNs
                                            eventCount = 0
                                        }
                                    }
                                } else {
                                    windowStartNs = 0L
                                    eventCount = 0
                                }
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    touchPoints.forEach { pt ->
                        drawCircle(color = CyanAccent.copy(alpha = 0.25f), radius = 90f, center = pt)
                        drawCircle(color = CyanAccent, radius = 32f, center = pt)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Touch Sampling Rate",
                            color = CyanAccent,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Hiện tại: $touchHz Hz • Đỉnh: $peakTouchHz Hz",
                            color = EmeraldAccent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "Vuốt liên tục để đo tần số lấy mẫu cảm ứng (Chuẩn).",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Button(
                        onClick = { showTouchRateDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = TextPrimary)
                    ) {
                        Text("Đóng", maxLines = 1)
                    }
                }
            }
        }
    }

    // Dialog: Per-App Background Picker (Web Logo / Gallery Upload / Custom URL / Cyber)
    val bgTargetGame = editingBgGame
    if (bgTargetGame != null) {
        val profNow = profiles[bgTargetGame.packageName] ?: PerGameProfile(packageName = bgTargetGame.packageName)
        GameBgPickerDialog(
            game = bgTargetGame,
            profile = profNow,
            onDismiss = { editingBgGame = null },
            onUpdateProfile = { updated, bump ->
                GameProfileManager.saveProfile(context, updated)
                profiles = GameProfileManager.loadAllProfiles(context)
                if (bump) bgRefreshNonce++
            }
        )
    }

    // Dialog: Per-Game Profile
    if (editingProfilePkg != null) {
        val pkg = editingProfilePkg!!
        var prof by remember(pkg) {
            mutableStateOf(profiles[pkg] ?: GameProfileManager.getProfile(context, pkg))
        }
        val sb = storageCache[pkg]
        var artInfo by remember(pkg) { mutableStateOf<ArtCompileInfo?>(null) }
        LaunchedEffect(pkg) {
            Thread {
                val info = SystemProManager.queryArtCompileStatus(pkg)
                Handler(Looper.getMainLooper()).post { artInfo = info }
            }.start()
        }
        Dialog(onDismissRequest = { editingProfilePkg = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(BentoCardBg)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text("Hồ sơ riêng: $editingProfileName", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(pkg, color = CyanAccent, fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (sb != null && sb.totalMb > 0) {
                    Text(
                        text = String.format("Dung lượng: %.2f GB (APK %.0fMB • Data %.0fMB • Cache %.0fMB)", sb.totalMb / 1024.0, sb.apkMb, sb.dataMb, sb.cacheMb),
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
                artInfo?.let { art ->
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "ART Dexopt (${art.abi}): ${art.status} • ${art.reason}",
                        color = if (art.status.contains("speed") || art.status.contains("everything")) EmeraldAccent else AmberAccent,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Quick Background button inside profile too
                val matchingGame = selectedGames.find { it.packageName == pkg }
                if (matchingGame != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { editingBgGame = matchingGame },
                        colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = CyanAccent),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Đổi nền thẻ Game (Logo Web / Upload ảnh)", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Tần số quét màn hình", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Auto", 60 to "60Hz", 90 to "90Hz", 120 to "120Hz").forEach { (hz, lbl) ->
                        val active = prof.refreshRateHz == hz
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) CyanAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                .clickable { prof = prof.copy(refreshRateHz = hz) }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(lbl, color = if (active) CyanAccent else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Chế độ Không gian game tự động", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val rootOk = rootState.hasRoot
                    listOf(
                        Triple(0, "Cân bằng", EmeraldAccent),
                        Triple(1, "Boost ⚡", AmberAccent),
                        Triple(2, if (rootOk) "Ultra" else "Ultra 🔒", VioletAccent)
                    ).forEach { (modeIdx, lbl, accent) ->
                        val active = prof.defaultOverlayMode == modeIdx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    when {
                                        modeIdx == 2 && !rootOk -> BentoCardAlt.copy(alpha = 0.55f)
                                        active -> accent.copy(alpha = 0.24f)
                                        else -> BentoCardAlt
                                    }
                                )
                                .clickable {
                                    if (modeIdx == 2 && !rootOk) {
                                        Toast.makeText(context, "Ultra cần quyền Root (su uid=0)", Toast.LENGTH_SHORT).show()
                                    } else {
                                        prof = prof.copy(defaultOverlayMode = modeIdx)
                                    }
                                }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                lbl,
                                color = when {
                                    modeIdx == 2 && !rootOk -> TextSecondary.copy(alpha = 0.5f)
                                    active -> accent
                                    else -> TextSecondary
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Game Mode", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("performance" to "Hiệu năng", "standard" to "Cân bằng", "battery" to "Tiết kiệm").forEach { (m, l) ->
                        val active = prof.gameMode == m
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) EmeraldAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                .clickable { prof = prof.copy(gameMode = m) }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(l, color = if (active) EmeraldAccent else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Độ phân giải Render (Downscale)", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1.0f to "100%", 0.85f to "85%", 0.70f to "70%", 0.60f to "60%").forEach { (r, l) ->
                        val active = kotlin.math.abs(prof.downscaleRatio - r) < 0.02f
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) VioletAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                .clickable { prof = prof.copy(downscaleRatio = r) }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(l, color = if (active) VioletAccent else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Driver đồ họa [Shizuku]", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("default" to "Mặc định", "prerelease" to "Prerelease", "angle" to "ANGLE").forEach { (d, l) ->
                        val active = prof.driverMode == d
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) CyanAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                .clickable { prof = prof.copy(driverMode = d) }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(l, color = if (active) CyanAccent else TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Tối ưu & Tự động (DND/Sáng/Xoay chạy không cần Shizuku)", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    GameChip("Tắt hiệu ứng 0x", prof.disableAnimations) { prof = prof.copy(disableAnimations = !prof.disableAnimations) }
                    GameChip("Tắt Blur nền", prof.disableWindowBlurs) { prof = prof.copy(disableWindowBlurs = !prof.disableWindowBlurs) }
                    GameChip("Fixed Perf", prof.fixedPerformanceMode) { prof = prof.copy(fixedPerformanceMode = !prof.fixedPerformanceMode) }
                    GameChip("Wi-Fi Low-Latency", prof.wifiLowLatency) { prof = prof.copy(wifiLowLatency = !prof.wifiLowLatency) }
                    GameChip("Tạm dừng Sync", prof.pauseAutoSync) { prof = prof.copy(pauseAutoSync = !prof.pauseAutoSync) }
                    GameChip("Khóa xoay", prof.lockRotation) { prof = prof.copy(lockRotation = !prof.lockRotation) }
                    GameChip("Chạm & Cạnh", prof.touchBoost) { prof = prof.copy(touchBoost = !prof.touchBoost) }
                    GameChip("DND", prof.enableDnd) { prof = prof.copy(enableDnd = !prof.enableDnd) }
                    GameChip("Khóa sáng", prof.lockBrightness) { prof = prof.copy(lockBrightness = !prof.lockBrightness) }
                    GameChip("Hạn chế MXH", prof.restrictSocialApps) { prof = prof.copy(restrictSocialApps = !prof.restrictSocialApps) }
                    GameChip("Giữ sáng MH", prof.keepScreenOn) { prof = prof.copy(keepScreenOn = !prof.keepScreenOn) }
                    GameChip("Tâm ngắm ảo", prof.enableCrosshair) { prof = prof.copy(enableCrosshair = !prof.enableCrosshair) }
                    GameChip("Tự bật HUD", prof.autoHud) { prof = prof.copy(autoHud = !prof.autoHud) }
                    GameChip("Tự ghi log FPS", prof.autoRecord) { prof = prof.copy(autoRecord = !prof.autoRecord) }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = {
                            Toast.makeText(context, "Đang compile speed-profile...", Toast.LENGTH_SHORT).show()
                            Thread {
                                val ok = ShizukuHelper.compileGameProfile(pkg, "speed-profile")
                                Handler(Looper.getMainLooper()).post {
                                    Toast.makeText(context, if (ok) "Compile speed-profile OK!" else "Cần Shizuku/Root", Toast.LENGTH_SHORT).show()
                                }
                            }.start()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = AmberAccent),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Compile Profile", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = {
                            Toast.makeText(context, "Đang compile toàn bộ AOT...", Toast.LENGTH_SHORT).show()
                            Thread {
                                val ok = ShizukuHelper.compileGameProfile(pkg, "everything")
                                Handler(Looper.getMainLooper()).post {
                                    Toast.makeText(context, if (ok) "Compile Everything AOT OK!" else "Cần Shizuku/Root", Toast.LENGTH_SHORT).show()
                                }
                            }.start()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = EmeraldAccent),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Compile Full AOT", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = {
                        Thread {
                            val (_, msg) = SystemProManager.clearSingleGameCache(pkg)
                            val updatedStorage = GameProfileManager.queryAppStorage(context, pkg)
                            Handler(Looper.getMainLooper()).post {
                                storageCache = storageCache + (pkg to updatedStorage)
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        }.start()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = CyanAccent),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Dọn Cache / Shader Game [Shizuku]", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { editingProfilePkg = null },
                        colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = TextSecondary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Đóng", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            GameProfileManager.saveProfile(context, prof)
                            profiles = GameProfileManager.loadAllProfiles(context)
                            editingProfilePkg = null
                            Toast.makeText(context, "Đã lưu hồ sơ $editingProfileName", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent, contentColor = ObsidianBg),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Lưu hồ sơ", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }

    // Main Game Space Layout (Header + Icon Dock + 4 SubTabs + Tab Content)
    Column(modifier = Modifier.fillMaxSize()) {
        // 1. Top GAME SPACE Header (Xiaomi Game Space inspired)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianBg)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "GAME HUB",
                        color = TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = 0.8.sp,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (gameSpaceRunning) EmeraldAccent.copy(alpha = 0.18f) else BentoCardAlt)
                            .clickable {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
                                    context.startActivity(
                                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                                    )
                                } else {
                                    if (gameSpaceRunning) {
                                        context.stopService(Intent(context, GameSpaceOverlayService::class.java))
                                        gameSpaceRunning = false
                                    } else {
                                        context.startService(Intent(context, GameSpaceOverlayService::class.java))
                                        gameSpaceRunning = true
                                    }
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (gameSpaceRunning) "SIDEBAR: BẬT" else "SIDEBAR: TẮT",
                            color = if (gameSpaceRunning) EmeraldAccent else TextSecondary,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = {
                            showSearchBar = !showSearchBar
                            if (!showSearchBar) searchQuery = ""
                            if (showSearchBar) activeSubTab = 0
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = if (showSearchBar) Icons.Outlined.Close else Icons.Outlined.Search,
                            contentDescription = "Tìm game",
                            tint = if (showSearchBar) CyanAccent else TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { activeSubTab = if (activeSubTab == 1) 0 else 1 },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Cài đặt HUD & Không gian",
                            tint = if (activeSubTab == 1) CyanAccent else TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Optional expandable Search Bar
            if (showSearchBar) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BentoCardBg)
                        .border(1.dp, CyanAccent.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text("Tìm tên game hoặc package...", color = TextSecondary.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1)
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(color = TextPrimary, fontSize = 12.5.sp),
                            cursorBrush = SolidColor(CyanAccent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "Xóa",
                            tint = TextSecondary,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { searchQuery = "" }
                        )
                    }
                }
            }

            // 2. Horizontal Game Icon Dock Strip ([⊞] + Game Icons + [+])
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item(key = "dock_all") {
                    val allSelected = dockFilterPkg == null && activeSubTab == 0
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(if (allSelected) Color(0xFF1F232C) else BentoCardBg)
                            .border(
                                width = if (allSelected) 1.6.dp else 1.dp,
                                color = if (allSelected) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(13.dp)
                            )
                            .clickable {
                                dockFilterPkg = null
                                activeSubTab = 0
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.GridView,
                            contentDescription = "Tất cả",
                            tint = if (allSelected) Color.White else TextSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                items(selectedGames, key = { "dock_${it.packageName}" }) { game ->
                    val isSelected = dockFilterPkg == game.packageName
                    val iconBmp = rememberAppIconBitmap(game.packageName)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(BentoCardBg)
                            .border(
                                width = if (isSelected) 1.8.dp else 1.dp,
                                color = if (isSelected) CyanAccent else Color.White.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(13.dp)
                            )
                            .clickable {
                                dockFilterPkg = if (dockFilterPkg == game.packageName) null else game.packageName
                                activeSubTab = 0
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (iconBmp != null) {
                            Image(
                                bitmap = iconBmp,
                                contentDescription = game.name,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(2.dp)
                                    .clip(RoundedCornerShape(11.dp))
                            )
                        } else {
                            Icon(Icons.Outlined.SportsEsports, contentDescription = game.name, tint = CyanAccent, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                item(key = "dock_add") {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(BentoCardBg)
                            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(13.dp))
                            .clickable { showAppPicker = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Thêm game",
                            tint = TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // 3. Clean 4-Tab Sub-Navigation Strip
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(BentoCardBg)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    0 to "Trò chơi",
                    1 to "HUD",
                    2 to "Tối ưu",
                    3 to "Nhật ký"
                ).forEach { (idx, title) ->
                    val selected = activeSubTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) CyanAccent.copy(alpha = 0.2f) else Color.Transparent)
                            .clickable { activeSubTab = idx }
                            .padding(vertical = 7.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            color = if (selected) CyanAccent else TextSecondary,
                            fontSize = 10.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Sub-tab Content Area
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeSubTab) {
                // ==========================================
                // SUBTAB 0: THƯ VIỆN GAME (WIDE BANNER CARDS)
                // ==========================================
                0 -> {
                    item(key = "library_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val titleTxt = if (dockFilterPkg != null) {
                                val focused = selectedGames.find { it.packageName == dockFilterPkg }?.name ?: "Đã chọn"
                                focused
                            } else {
                                "Tất cả trò chơi (${displayedLibraryGames.size})"
                            }
                            Text(
                                text = titleTxt,
                                color = TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = { AppPrefs.save(context, appCfg.copy(gameHubGridMode = !appCfg.gameHubGridMode)) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = if (appCfg.gameHubGridMode) Icons.Outlined.ViewAgenda else Icons.Outlined.GridView,
                                        contentDescription = "Đổi kiểu hiển thị",
                                        tint = CyanAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = if (dockFilterPkg != null) "Xem tất cả" else "Quản lý",
                                    color = CyanAccent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            if (dockFilterPkg != null) dockFilterPkg = null
                                            else showAppPicker = true
                                        }
                                        .padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    if (selectedGames.isEmpty()) {
                        item(key = "empty_games") {
                            BentoCard(
                                title = "Chưa có Game nào",
                                accent = EmeraldAccent,
                                badge = "0 game"
                            ) {
                                Text(
                                    text = "Thêm các tựa game của bạn để tự động tải Logo/Banner Web hoặc upload ảnh nền tùy chỉnh, bật HUD và tối ưu hiệu năng khi chơi.",
                                    color = TextSecondary,
                                    fontSize = 12.sp
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = { showAppPicker = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ObsidianBg),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Chọn Game từ máy", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                                }
                            }
                        }
                    } else if (displayedLibraryGames.isEmpty()) {
                        item(key = "empty_search") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(BentoCardBg)
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Không tìm thấy game khớp với \"$searchQuery\"", color = TextSecondary, fontSize = 12.sp)
                            }
                        }
                    } else if (appCfg.gameHubGridMode) {
                        val rows = displayedLibraryGames.chunked(2)
                        items(rows.size, key = { "grid_row_$it" }) { rowIdx ->
                            val pair = rows[rowIdx]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { game ->
                                    val prof = profiles[game.packageName] ?: PerGameProfile(packageName = game.packageName)
                                    GameSpaceGridCard(
                                        game = game,
                                        profile = prof,
                                        bgRefreshNonce = bgRefreshNonce,
                                        modifier = Modifier.weight(1f),
                                        onEditBg = { editingBgGame = game },
                                        onEditProfile = {
                                            editingProfilePkg = game.packageName
                                            editingProfileName = game.name
                                        },
                                        onLaunch = { launchGameWithProfile(game, prof) }
                                    )
                                }
                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    } else {
                        items(displayedLibraryGames, key = { "card_${it.packageName}" }) { game ->
                            val prof = profiles[game.packageName] ?: PerGameProfile(packageName = game.packageName)
                            val st = storageCache[game.packageName]
                            GameSpaceBannerCard(
                                game = game,
                                profile = prof,
                                storage = st,
                                bgRefreshNonce = bgRefreshNonce,
                                onEditBg = { editingBgGame = game },
                                onEditProfile = {
                                    editingProfilePkg = game.packageName
                                    editingProfileName = game.name
                                },
                                onLaunch = { launchGameWithProfile(game, prof) }
                            )
                        }
                    }
                }

                // ==========================================
                // SUBTAB 1: HUD & KHÔNG GIAN TRÒ CHƠI
                // ==========================================
                1 -> {
                    item(key = "hud_space_trigger") {
                        BentoCard(
                            title = "Không gian Game & Tự động",
                            accent = EmeraldAccent,
                            badge = if (gameSpaceRunning) "ĐANG BẬT" else "TẮT"
                        ) {
                            Text(
                                text = "Tự động áp dụng Hồ sơ game, bật Không gian trò chơi dạng thanh bên cạnh trái và tự khôi phục khi thoát game.",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                GameChip("Tự bật HUD + Hồ sơ", suiteCfg.autoLaunchHud) {
                                    val nextOn = !suiteCfg.autoLaunchHud
                                    if (nextOn && !AutoGameWatcherService.hasUsageAccess(context) && !ShizukuHelper.hasPermission() && !ShizukuHelper.hasRootBinary()) {
                                        Toast.makeText(context, "Vui lòng cấp quyền Truy cập sử dụng (Usage Access) hoặc Shizuku", Toast.LENGTH_LONG).show()
                                        runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                                    }
                                    updateSuite(suiteCfg.copy(autoLaunchHud = nextOn))
                                }
                                GameChip("Tự bật Không gian game", suiteCfg.autoGameSpace) {
                                    updateSuite(suiteCfg.copy(autoGameSpace = !suiteCfg.autoGameSpace))
                                }
                                GameChip("Tự tắt khi thoát game", suiteCfg.autoStopOnExit) {
                                    updateSuite(suiteCfg.copy(autoStopOnExit = !suiteCfg.autoStopOnExit))
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Lưu ý: Ghi log phiên FPS chỉ tự động chạy nếu bật \"Tự ghi log FPS\" trong Hồ sơ từng game.",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
                                            context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                                        } else {
                                            if (gameSpaceRunning) {
                                                context.stopService(Intent(context, GameSpaceOverlayService::class.java))
                                                gameSpaceRunning = false
                                            } else {
                                                context.startService(Intent(context, GameSpaceOverlayService::class.java))
                                                gameSpaceRunning = true
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (gameSpaceRunning) RoseAccent else CyanAccent,
                                        contentColor = ObsidianBg
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = if (gameSpaceRunning) "Tắt Sidebar Game" else "Bật Sidebar Game",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                Button(
                                    onClick = { showAppPicker = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = CyanAccent),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.SportsEsports, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Chọn Game", fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }

                    item(key = "hud_crosshair") {
                        BentoCard(
                            title = "Tâm ngắm & Chỉ số HUD",
                            accent = CyanAccent,
                            badge = if (hudCfg.crosshairEnabled) "BẬT" else "TẮT"
                        ) {
                            HudLivePreviewBox(hudCfg = hudCfg, state = state)
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                GameChip("Tâm ngắm ảo", hudCfg.crosshairEnabled) {
                                    updateHud(hudCfg.copy(crosshairEnabled = !hudCfg.crosshairEnabled))
                                }
                                GameChip("Frame Time (ms)", hudCfg.showFrameTime) {
                                    updateHud(hudCfg.copy(showFrameTime = !hudCfg.showFrameTime))
                                }
                                GameChip("Đồng hồ trận", hudCfg.showMatchTimer) {
                                    updateHud(hudCfg.copy(showMatchTimer = !hudCfg.showMatchTimer))
                                }
                                GameChip("Cảnh báo Throttle", hudCfg.showThrottleBadge) {
                                    updateHud(hudCfg.copy(showThrottleBadge = !hudCfg.showThrottleBadge))
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Kiểu tâm ngắm & Màu sắc", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("cross" to "Chữ thập", "dot" to "Chấm", "circle_dot" to "Vòng + Chấm").forEach { (st, lbl) ->
                                    val active = hudCfg.crosshairStyle == st
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (active) CyanAccent.copy(alpha = 0.2f) else BentoCardAlt)
                                            .clickable { updateHud(hudCfg.copy(crosshairStyle = st)) }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(lbl, color = if (active) CyanAccent else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                listOf("#00E5FF" to "Cyan", "#10B981" to "Xanh lá", "#F43F5E" to "Đỏ", "#F59E0B" to "Vàng").forEach { (hex, name) ->
                                    val active = hudCfg.crosshairColorHex == hex
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (active) Color(android.graphics.Color.parseColor(hex)).copy(alpha = 0.28f) else BentoCardAlt)
                                            .clickable { updateHud(hudCfg.copy(crosshairColorHex = hex)) }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(name, color = Color(android.graphics.Color.parseColor(hex)), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Kích thước tâm ngắm", color = TextSecondary, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f).padding(end = 8.dp))
                                Text("${hudCfg.crosshairSizeDp} dp", color = CyanAccent, fontSize = 12.sp, fontFamily = FontFamily.Monospace, maxLines = 1, softWrap = false)
                            }
                            Slider(
                                value = hudCfg.crosshairSizeDp.toFloat(),
                                onValueChange = { updateHud(hudCfg.copy(crosshairSizeDp = it.toInt())) },
                                valueRange = 8f..34f,
                                colors = SliderDefaults.colors(thumbColor = CyanAccent, activeTrackColor = CyanAccent)
                            )
                        }
                    }
                }

                // ==========================================
                // SUBTAB 2: TỐI ƯU, PING, DNS & ROOT KERNEL
                // ==========================================
                2 -> {
                    item(key = "opt_standard_shizuku") {
                        val elevated = state.system.shizukuGranted
                        BentoCard(
                            title = "Tối ưu & Ping Mạng",
                            accent = CyanAccent,
                            badge = if (elevated) "Shizuku" else "Chuẩn ✓"
                        ) {
                            Text(
                                text = "Tối ưu Chuẩn (Không cần Shizuku / Root)",
                                color = EmeraldAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    Triple("DND", stdDndActive) {
                                        val next = !stdDndActive
                                        Thread {
                                            val res = ShizukuHelper.setDndStandardOrElevated(context, next)
                                            Handler(Looper.getMainLooper()).post {
                                                when (res) {
                                                    1 -> {
                                                        stdDndActive = next
                                                        Toast.makeText(context, if (next) "Đã bật DND" else "Đã tắt DND", Toast.LENGTH_SHORT).show()
                                                    }
                                                    -1 -> {
                                                        Toast.makeText(context, "Vui lòng cấp quyền DND cho InfoDev", Toast.LENGTH_LONG).show()
                                                        runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
                                                    }
                                                }
                                            }
                                        }.start()
                                    },
                                    Triple("Khóa sáng", stdBrightManual) {
                                        val next = !stdBrightManual
                                        Thread {
                                            val res = ShizukuHelper.setBrightnessManualStandardOrElevated(context, next)
                                            Handler(Looper.getMainLooper()).post {
                                                when (res) {
                                                    1 -> {
                                                        stdBrightManual = next
                                                        Toast.makeText(context, if (next) "Đã khóa sáng thủ công" else "Đã bật sáng tự động", Toast.LENGTH_SHORT).show()
                                                    }
                                                    -1 -> {
                                                        Toast.makeText(context, "Vui lòng cấp quyền Sửa đổi cài đặt hệ thống", Toast.LENGTH_LONG).show()
                                                        runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))) }
                                                    }
                                                }
                                            }
                                        }.start()
                                    },
                                    Triple("Khóa xoay", stdRotLocked) {
                                        val next = !stdRotLocked
                                        Thread {
                                            val res = ShizukuHelper.setLockRotationStandardOrElevated(context, next)
                                            Handler(Looper.getMainLooper()).post {
                                                when (res) {
                                                    1 -> {
                                                        stdRotLocked = next
                                                        Toast.makeText(context, if (next) "Đã khóa xoay màn hình" else "Đã mở tự xoay", Toast.LENGTH_SHORT).show()
                                                    }
                                                    -1 -> {
                                                        Toast.makeText(context, "Vui lòng cấp quyền Sửa đổi cài đặt hệ thống", Toast.LENGTH_LONG).show()
                                                        runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))) }
                                                    }
                                                }
                                            }
                                        }.start()
                                    }
                                ).forEach { (label, active, onTap) ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (active) EmeraldAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                            .clickable { onTap() }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (active) EmeraldAccent else TextPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(CyanAccent.copy(alpha = 0.16f))
                                        .clickable { showTouchRateDialog = true }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Touch Hz",
                                        color = CyanAccent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Độ sáng màn hình [Chuẩn]",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    text = "$stdBrightPercent%",
                                    color = CyanAccent,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Slider(
                                value = stdBrightPercent.toFloat(),
                                onValueChange = { stdBrightPercent = it.toInt().coerceIn(5, 100) },
                                onValueChangeFinished = {
                                    val target = stdBrightPercent
                                    Thread {
                                        val res = ShizukuHelper.setScreenBrightnessPercentStandardOrElevated(context, target)
                                        Handler(Looper.getMainLooper()).post {
                                            if (res == 1) {
                                                stdBrightManual = true
                                            } else if (res == -1) {
                                                Toast.makeText(context, "Vui lòng cấp quyền Sửa đổi cài đặt hệ thống", Toast.LENGTH_LONG).show()
                                                runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))) }
                                            }
                                        }
                                    }.start()
                                },
                                valueRange = 5f..100f,
                                colors = SliderDefaults.colors(thumbColor = CyanAccent, activeTrackColor = CyanAccent)
                            )

                            Spacer(modifier = Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        pingRunning = true
                                        Thread {
                                            val res = listOf(
                                                ShizukuHelper.measureTcpPing("1.1.1.1", "Cloudflare (1.1.1.1)"),
                                                ShizukuHelper.measureTcpPing("8.8.8.8", "Google DNS (8.8.8.8)"),
                                                ShizukuHelper.measureTcpPing("94.140.14.14", "AdGuard DNS")
                                            )
                                            Handler(Looper.getMainLooper()).post {
                                                pingResults = res
                                                pingRunning = false
                                            }
                                        }.start()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = CyanAccent),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (pingRunning) "Đang đo..." else "Đo Ping & Jitter", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                }
                                Button(
                                    onClick = {
                                        Thread {
                                            val ramOk = ShizukuHelper.trimBackgroundApps()
                                            val cacheOk = ShizukuHelper.trimDeviceCaches()
                                            Handler(Looper.getMainLooper()).post {
                                                Toast.makeText(
                                                    context,
                                                    if (ramOk || cacheOk) "Đã dọn RAM nền & Trim Cache (1GB)" else "Cần Shizuku hoặc Root",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }.start()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent.copy(alpha = 0.2f), contentColor = EmeraldAccent),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Dọn RAM + Cache", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                }
                            }

                            if (pingResults.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                pingResults.forEach { p ->
                                    val pColor = when {
                                        p.avgMs < 0 -> RoseAccent
                                        p.avgMs <= 35 -> EmeraldAccent
                                        p.avgMs <= 80 -> AmberAccent
                                        else -> RoseAccent
                                    }
                                    TelemetryRow(
                                        p.label,
                                        if (p.avgMs >= 0) "${p.avgMs}ms (${p.minMs}-${p.maxMs}) • Loss ${p.lossPercent}%" else "Timeout (100% loss)",
                                        pColor
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    ioRunning = true
                                    Thread {
                                        val mbps = ShizukuHelper.measureStorageReadMbps(context)
                                        Handler(Looper.getMainLooper()).post {
                                            ioReadMbps = mbps
                                            ioRunning = false
                                        }
                                    }.start()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = VioletAccent),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = when {
                                        ioRunning -> "Đang đo I/O..."
                                        ioReadMbps != null -> String.format("I/O Read: %.0f MB/s", ioReadMbps)
                                        else -> "Test tốc độ đọc I/O"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            if (elevated) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Kịch bản nhanh 1 chạm [Shizuku]", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("cool" to "Mát máy", "balanced" to "Cân bằng", "esports" to "Leo Rank ⚡").forEach { (preset, lbl) ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (preset == "esports") RoseAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                                .clickable {
                                                    Thread {
                                                        when (preset) {
                                                            "cool" -> {
                                                                ShizukuHelper.setPeakRefreshRate(60)
                                                                ShizukuHelper.setFixedPerformanceMode(false)
                                                                ShizukuHelper.setDisableWindowBlurs(true)
                                                                ShizukuHelper.setDndEnabled(true)
                                                            }
                                                            "balanced" -> {
                                                                ShizukuHelper.setPeakRefreshRate(0)
                                                                ShizukuHelper.setFixedPerformanceMode(false)
                                                                ShizukuHelper.setDisableWindowBlurs(false)
                                                                ShizukuHelper.trimBackgroundApps()
                                                            }
                                                            else -> {
                                                                ShizukuHelper.setPeakRefreshRate(120)
                                                                ShizukuHelper.setFixedPerformanceMode(true)
                                                                ShizukuHelper.setWifiLowLatency(true, context)
                                                                ShizukuHelper.setDisableWindowBlurs(true)
                                                                ShizukuHelper.setAnimationScale("0")
                                                                ShizukuHelper.setAutoSyncEnabled(false, context)
                                                                ShizukuHelper.trimBackgroundApps()
                                                                ShizukuHelper.trimDeviceCaches()
                                                            }
                                                        }
                                                        Handler(Looper.getMainLooper()).post {
                                                            Toast.makeText(context, "Đã kích hoạt kịch bản: $lbl", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }.start()
                                                }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(lbl, color = if (preset == "esports") RoseAccent else CyanAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Private DNS (Giảm lag mạng)",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    text = currentDns,
                                    color = CyanAccent,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    Triple("hostname", "one.one.one.one", "1.1.1.1"),
                                    Triple("hostname", "dns.google", "Google"),
                                    Triple("hostname", "dns.adguard.com", "AdGuard"),
                                    Triple("opportunistic", "", "Tự động")
                                ).forEach { (mode, spec, lbl) ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(BentoCardAlt)
                                            .clickable {
                                                Thread {
                                                    val ok = ShizukuHelper.setPrivateDns(mode, spec)
                                                    val dnsNow = ShizukuHelper.readPrivateDns()
                                                    Handler(Looper.getMainLooper()).post {
                                                        currentDns = dnsNow
                                                        Toast.makeText(context, if (ok) "Đã đặt DNS: $lbl" else "Cần Shizuku/Root", Toast.LENGTH_SHORT).show()
                                                    }
                                                }.start()
                                            }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(lbl, color = TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }
                                }
                            }

                            if (!elevated) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = { ShizukuHelper.requestPermission(context) },
                                    colors = ButtonDefaults.buttonColors(containerColor = AmberAccent, contentColor = ObsidianBg),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Outlined.Dns, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Cấp quyền Shizuku để mở khóa tối ưu", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                                }
                            } else {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Tần số quét & Hiệu ứng toàn hệ thống", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(60 to "60Hz", 90 to "90Hz", 120 to "120Hz", 0 to "Auto").forEach { (hz, lbl) ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(BentoCardAlt)
                                                .clickable {
                                                    Thread {
                                                        val ok = ShizukuHelper.setPeakRefreshRate(hz)
                                                        Handler(Looper.getMainLooper()).post {
                                                            Toast.makeText(context, if (ok) "Tần số quét: $lbl" else "Thất bại", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }.start()
                                                }
                                                .padding(vertical = 7.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(lbl, color = CyanAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(BentoCardAlt)
                                            .clickable {
                                                Thread {
                                                    ShizukuHelper.setAnimationScale("0")
                                                    Handler(Looper.getMainLooper()).post {
                                                        Toast.makeText(context, "Đã tắt hiệu ứng (0x)", Toast.LENGTH_SHORT).show()
                                                    }
                                                }.start()
                                            }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("Hiệu ứng 0x", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(BentoCardAlt)
                                            .clickable {
                                                Thread {
                                                    ShizukuHelper.setAnimationScale("1")
                                                    Handler(Looper.getMainLooper()).post {
                                                        Toast.makeText(context, "Khôi phục hiệu ứng (1x)", Toast.LENGTH_SHORT).show()
                                                    }
                                                }.start()
                                            }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("Khôi phục 1x", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Công tắc nhanh Shizuku", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        Triple("Tắt Blur", shizBlurDisabled) {
                                            val next = !shizBlurDisabled
                                            Thread {
                                                if (ShizukuHelper.setDisableWindowBlurs(next)) {
                                                    Handler(Looper.getMainLooper()).post {
                                                        shizBlurDisabled = next
                                                        Toast.makeText(context, if (next) "Đã tắt Window Blur" else "Đã bật Blur", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }.start()
                                        },
                                        Triple("Fixed Perf", shizFixedPerf) {
                                            val next = !shizFixedPerf
                                            Thread {
                                                if (ShizukuHelper.setFixedPerformanceMode(next)) {
                                                    Handler(Looper.getMainLooper()).post {
                                                        shizFixedPerf = next
                                                        Toast.makeText(context, if (next) "Đã bật Fixed Perf" else "Đã tắt Fixed Perf", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }.start()
                                        },
                                        Triple("Wi-Fi LL", shizWifiLl) {
                                            val next = !shizWifiLl
                                            Thread {
                                                GameSpaceRestoreManager.markChanged(context, "changedWifiLl")
                                                val ok = ShizukuHelper.setWifiLowLatency(next, context)
                                                Handler(Looper.getMainLooper()).post {
                                                    if (ok) {
                                                        shizWifiLl = next
                                                        Toast.makeText(context, if (next) "Đã bật Wi-Fi Low-Latency" else "Đã tắt Wi-Fi LL", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        Toast.makeText(context, "Không thể bật Wi-Fi Low-Latency", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }.start()
                                        }
                                    ).forEach { (lbl, active, onTap) ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (active) CyanAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                                .clickable { onTap() }
                                                .padding(vertical = 7.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(lbl, color = if (active) CyanAccent else TextPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        Triple("Tạm dừng Sync", shizSyncPaused) {
                                            val next = !shizSyncPaused
                                            Thread {
                                                GameSpaceRestoreManager.markChanged(context, "changedAutoSync")
                                                val ok = ShizukuHelper.setAutoSyncEnabled(!next, context)
                                                Handler(Looper.getMainLooper()).post {
                                                    if (ok) {
                                                        shizSyncPaused = next
                                                        Toast.makeText(context, if (next) "Đã tạm dừng Sync" else "Đã bật Auto-Sync", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        Toast.makeText(context, "Không thể đổi trạng thái Sync", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }.start()
                                        },
                                        Triple("Chạm & Chống vuốt", shizTouchBoost) {
                                            val next = !shizTouchBoost
                                            Thread {
                                                if (ShizukuHelper.setTouchAndEdgeProtection(next)) {
                                                    Handler(Looper.getMainLooper()).post {
                                                        shizTouchBoost = next
                                                        Toast.makeText(context, if (next) "Đã bật Touch Boost" else "Đã khôi phục chạm", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }.start()
                                        }
                                    ).forEach { (lbl, active, onTap) ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (active) CyanAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                                .clickable { onTap() }
                                                .padding(vertical = 7.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(lbl, color = if (active) CyanAccent else TextPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Tối ưu hiệu năng nâng cao [Shizuku] (+6)", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(6.dp))
                                val shizNewItems = listOf(
                                    Triple("Đóng băng App", shizFreezer) {
                                        val next = !shizFreezer
                                        Thread {
                                            GameSpaceRestoreManager.markChanged(context, "changedFreezer")
                                            if (ShizukuHelper.setCachedAppsFreezer(next)) {
                                                Handler(Looper.getMainLooper()).post {
                                                    shizFreezer = next
                                                    Toast.makeText(context, if (next) "Đã bật đóng băng App nền" else "Đã tắt đóng băng App nền", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }.start()
                                    },
                                    Triple("Tắt BLE nền", shizBleOff) {
                                        val next = !shizBleOff
                                        Thread {
                                            GameSpaceRestoreManager.markChanged(context, "changedBleScan")
                                            if (ShizukuHelper.setBleScanDisabled(next)) {
                                                Handler(Looper.getMainLooper()).post {
                                                    shizBleOff = next
                                                    Toast.makeText(context, if (next) "Đã tắt quét BLE nền" else "Đã bật quét BLE nền", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }.start()
                                    },
                                    Triple("Tắt Rung chạm", shizHapticsOff) {
                                        val next = !shizHapticsOff
                                        Thread {
                                            GameSpaceRestoreManager.markChanged(context, "changedHaptics")
                                            if (ShizukuHelper.setHapticsAndTouchSoundDisabled(next)) {
                                                Handler(Looper.getMainLooper()).post {
                                                    shizHapticsOff = next
                                                    Toast.makeText(context, if (next) "Đã tắt rung & âm chạm" else "Đã bật rung & âm chạm", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }.start()
                                    },
                                    Triple("Chặn mạng nền", shizBgNetRestrict) {
                                        val next = !shizBgNetRestrict
                                        val gamePkg = selectedGameForProfile.ifBlank { selectedGames.firstOrNull()?.packageName }
                                        Thread {
                                            GameSpaceRestoreManager.markChanged(context, "changedBgNetRestrict")
                                            val ok = ShizukuHelper.setBackgroundNetRestricted(next, gamePkg)
                                            Handler(Looper.getMainLooper()).post {
                                                if (ok) {
                                                    shizBgNetRestrict = next
                                                    Toast.makeText(context, if (next) "Đã chặn mạng nền app khác" else "Đã tắt chặn mạng nền", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    Toast.makeText(context, "Thiết bị không hỗ trợ netpolicy", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }.start()
                                    },
                                    Triple("Giới hạn nền", shizBgLimit) {
                                        val next = !shizBgLimit
                                        Thread {
                                            GameSpaceRestoreManager.markChanged(context, "changedBgLimit")
                                            if (ShizukuHelper.setBgProcessLimit(if (next) 4 else null)) {
                                                Handler(Looper.getMainLooper()).post {
                                                    shizBgLimit = next
                                                    Toast.makeText(context, if (next) "Giới hạn tối đa 4 App nền" else "Khôi phục giới hạn App nền", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }.start()
                                    },
                                    Triple("Tắt Hạn chế Pin", shizNoPowerThrottle) {
                                        val next = !shizNoPowerThrottle
                                        Thread {
                                            GameSpaceRestoreManager.markChanged(context, "changedPowerThrottle")
                                            if (ShizukuHelper.setDisablePowerThrottle(next)) {
                                                Handler(Looper.getMainLooper()).post {
                                                    shizNoPowerThrottle = next
                                                    Toast.makeText(context, if (next) "Đã tắt hạn chế pin thích ứng" else "Đã bật lại hạn chế pin", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }.start()
                                    }
                                )
                                shizNewItems.chunked(2).forEachIndexed { rIdx, pair ->
                                    if (rIdx > 0) Spacer(modifier = Modifier.height(6.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        pair.forEach { (lbl, active, onTap) ->
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (active) EmeraldAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                                    .clickable { onTap() }
                                                    .padding(horizontal = 6.dp, vertical = 7.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    lbl,
                                                    color = if (active) EmeraldAccent else TextPrimary,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = {
                                        Thread {
                                            val ok = GameSpaceRestoreManager.restoreAll(context)
                                            Handler(Looper.getMainLooper()).post {
                                                shizBlurDisabled = false
                                                shizFixedPerf = false
                                                shizWifiLl = false
                                                shizSyncPaused = false
                                                shizTouchBoost = false
                                                shizFreezer = false
                                                shizBleOff = false
                                                shizHapticsOff = false
                                                shizBgNetRestrict = false
                                                shizBgLimit = false
                                                shizNoPowerThrottle = false
                                                rootHwOverlayOff = false
                                                refreshElevatedInfo()
                                                Toast.makeText(context, if (ok) "Đã khôi phục toàn bộ cài đặt gốc!" else "Không có tinh chỉnh nào cần khôi phục", Toast.LENGTH_SHORT).show()
                                            }
                                        }.start()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = AmberAccent),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Khôi phục cài đặt mặc định", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }

                    item(key = "opt_thermal_rules") {
                        var trCfg by remember { mutableStateOf(ThermalRuleEngine.loadConfig(context)) }
                        var fwCfg by remember { mutableStateOf(NetworkLabManager.loadFirewallConfig(context)) }
                        val elevated = state.system.shizukuGranted || ShizukuHelper.hasPermission() || ShizukuHelper.hasVerifiedRootAccess()
                        val rootOk = rootState.hasRoot
                        BentoCard(
                            title = "Luật Nhiệt độ & Tường lửa",
                            accent = if (trCfg.enabled) EmeraldAccent else CyanAccent,
                            badge = if (trCfg.enabled) "Tự động" else "Tắt"
                        ) {
                            Text(
                                text = "Tự hạ Hz / tắt Fixed Perf khi pin nóng và tự khôi phục khi máy mát (áp dụng trong Game Space).",
                                color = TextSecondary,
                                fontSize = 11.5.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                GameChip(if (trCfg.enabled) "Luật nhiệt: BẬT" else "Bật luật nhiệt", trCfg.enabled) {
                                    val next = trCfg.copy(enabled = !trCfg.enabled)
                                    trCfg = next
                                    ThermalRuleEngine.saveConfig(context, next)
                                }
                                GameChip("Tắt Fixed Perf", trCfg.disableFixedPerfOnHot) {
                                    val next = trCfg.copy(disableFixedPerfOnHot = !trCfg.disableFixedPerfOnHot)
                                    trCfg = next
                                    ThermalRuleEngine.saveConfig(context, next)
                                }
                                GameChip(if (rootOk) "Hạ CPU 85% [Root]" else "CPU 85% [Root 🔒]", rootOk && trCfg.rootCapCpu85OnHot) {
                                    if (!rootOk) {
                                        Toast.makeText(context, "Cần quyền Root (su uid=0)", Toast.LENGTH_SHORT).show()
                                    } else {
                                        val next = trCfg.copy(rootCapCpu85OnHot = !trCfg.rootCapCpu85OnHot)
                                        trCfg = next
                                        ThermalRuleEngine.saveConfig(context, next)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(40.0, 41.0, 42.0, 43.0).forEach { t ->
                                    val active = kotlin.math.abs(trCfg.hotTriggerTempC - t) < 0.1
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (active) RoseAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                            .clickable {
                                                val next = trCfg.copy(hotTriggerTempC = t, coolRestoreTempC = t - 3.5)
                                                trCfg = next
                                                ThermalRuleEngine.saveConfig(context, next)
                                            }
                                            .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("${t.toInt()}°C", color = if (active) RoseAccent else TextPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(90 to "Hạ 90Hz", 60 to "Hạ 60Hz").forEach { (hz, lbl) ->
                                    val active = trCfg.targetDownHz == hz
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (active) AmberAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                            .clickable {
                                                val next = trCfg.copy(targetDownHz = hz)
                                                trCfg = next
                                                ThermalRuleEngine.saveConfig(context, next)
                                            }
                                            .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(lbl, color = if (active) AmberAccent else TextPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (fwCfg.enabled) RoseAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                        .clickable(enabled = elevated) {
                                            val games = suiteCfg.gamePackages
                                            Thread {
                                                val ok = if (fwCfg.enabled) {
                                                    NetworkLabManager.disableGamingFirewall(context, fwCfg)
                                                } else {
                                                    NetworkLabManager.applyGamingFirewall(context, games, fwCfg)
                                                }
                                                Handler(Looper.getMainLooper()).post {
                                                    fwCfg = NetworkLabManager.loadFirewallConfig(context)
                                                    Toast.makeText(
                                                        context,
                                                        if (ok) {
                                                            if (fwCfg.enabled) "Đã bật Tường lửa mạng Gaming" else "Đã tắt Tường lửa"
                                                        } else "Không hỗ trợ netpolicy",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }.start()
                                        }
                                        .padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        if (fwCfg.enabled) "Tường lửa: BẬT" else "Tường lửa [Shizuku]",
                                        color = if (fwCfg.enabled) RoseAccent else CyanAccent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    item(key = "opt_root_kernel") {
                        val isRootUnlocked = rootState.hasRoot
                        BentoCard(
                            title = "Kernel & Bypass (Root)",
                            accent = if (isRootUnlocked) RoseAccent else AmberAccent,
                            badge = if (isRootUnlocked) "Root OK" else "Khóa 🔒"
                        ) {
                            if (!isRootUnlocked) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(AmberAccent.copy(alpha = 0.14f))
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(22.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Tính năng bị khóa — Yêu cầu quyền Root (su uid=0)",
                                            color = AmberAccent,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Shizuku (ADB) không đủ quyền ghi trực tiếp sysfs CPU Governor, trần xung nhịp, ZRAM Swappiness và Sạc nhánh (Bypass Charging).",
                                            color = TextSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = {
                                        Toast.makeText(context, "Đang kiểm tra quyền Root (su)...", Toast.LENGTH_SHORT).show()
                                        refreshElevatedInfo()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = BentoCardAlt, contentColor = AmberAccent),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Kiểm tra & Mở khóa quyền Root", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                                }
                            }

                            Column(modifier = Modifier.alpha(if (isRootUnlocked) 1f else 0.35f)) {
                                if (isRootUnlocked) {
                                    TelemetryRow("CPU Governor", rootState.governor, CyanAccent)
                                    TelemetryRow("Trần xung CPU", "${rootState.maxFreqPercent}%", EmeraldAccent)
                                    TelemetryRow("I/O • TCP", "${rootState.ioScheduler} • ${rootState.tcpCongestion}", CyanAccent)
                                    TelemetryRow("RA • VM • TCP-LL", "${rootState.readAheadKb}KB • ${if (rootState.vmGamingActive) "Game" else "Std"} • ${if (rootState.tcpLowLatencyActive) "LL" else "Std"}", EmeraldAccent)
                                    if (rootState.swappiness >= 0) {
                                        TelemetryRow("ZRAM Swappiness", "${rootState.swappiness}", VioletAccent)
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                }

                                Text("CPU Governor", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("schedutil" to "Schedutil", "performance" to "Performance", "powersave" to "Powersave").forEach { (g, lbl) ->
                                        val active = isRootUnlocked && rootState.governor.equals(g, true)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (active) RoseAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                                .clickable(enabled = isRootUnlocked) {
                                                    Thread {
                                                        ShizukuHelper.setRootCpuGovernor(g)
                                                        refreshElevatedInfo()
                                                    }.start()
                                                }
                                                .padding(vertical = 7.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(lbl, color = if (active) RoseAccent else TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Khóa trần xung CPU (Chống nóng / Throttle)", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(100 to "100% Max", 85 to "85% Mát", 70 to "70% Pin").forEach { (pct, lbl) ->
                                        val active = isRootUnlocked && kotlin.math.abs(rootState.maxFreqPercent - pct) <= 4
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (active) EmeraldAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                                .clickable(enabled = isRootUnlocked) {
                                                    Thread {
                                                        ShizukuHelper.setRootMaxFreqPercent(pct)
                                                        refreshElevatedInfo()
                                                    }.start()
                                                }
                                                .padding(vertical = 7.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(lbl, color = if (active) EmeraldAccent else TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Text("ZRAM Swappiness", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(60 to "60 Ít nén", 100 to "100 Vừa", 160 to "160 Nén").forEach { (sw, lbl) ->
                                        val active = isRootUnlocked && rootState.swappiness == sw
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (active) VioletAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                                .clickable(enabled = isRootUnlocked) {
                                                    Thread {
                                                        ShizukuHelper.setRootSwappiness(sw)
                                                        refreshElevatedInfo()
                                                    }.start()
                                                }
                                                .padding(vertical = 7.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(lbl, color = if (active) VioletAccent else TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Text("GPU Boost & Kernel Cache", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isRootUnlocked && rootState.gpuBoostActive) RoseAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                            .clickable(enabled = isRootUnlocked) {
                                                Thread {
                                                    ShizukuHelper.setRootGpuBoost(!rootState.gpuBoostActive)
                                                    refreshElevatedInfo()
                                                }.start()
                                            }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            if (isRootUnlocked && rootState.gpuBoostActive) "GPU Boost: BẬT" else "GPU Max Boost",
                                            color = if (isRootUnlocked && rootState.gpuBoostActive) RoseAccent else TextPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(BentoCardAlt)
                                            .clickable(enabled = isRootUnlocked) {
                                                Thread {
                                                    val ok = ShizukuHelper.setRootDropCaches()
                                                    Handler(Looper.getMainLooper()).post {
                                                        Toast.makeText(context, if (ok) "Đã xóa Kernel PageCache!" else "Thất bại", Toast.LENGTH_SHORT).show()
                                                    }
                                                }.start()
                                            }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("Xóa PageCache", color = CyanAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Text("I/O Scheduler & TCP Congestion", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("none" to "none", "kyber" to "kyber", "mq-deadline" to "deadline").forEach { (sched, lbl) ->
                                        val active = isRootUnlocked && rootState.ioScheduler == sched
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (active) EmeraldAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                                .clickable(enabled = isRootUnlocked) {
                                                    Thread {
                                                        ShizukuHelper.setRootIoScheduler(sched)
                                                        refreshElevatedInfo()
                                                    }.start()
                                                }
                                                .padding(horizontal = 3.dp, vertical = 7.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(lbl, color = if (active) EmeraldAccent else TextPrimary, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isRootUnlocked && rootState.tcpCongestion == "bbr") CyanAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                            .clickable(enabled = isRootUnlocked) {
                                                val nextTcp = if (rootState.tcpCongestion == "bbr") "cubic" else "bbr"
                                                Thread {
                                                    ShizukuHelper.setRootTcpCongestion(nextTcp)
                                                    refreshElevatedInfo()
                                                }.start()
                                            }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("TCP BBR", color = if (isRootUnlocked && rootState.tcpCongestion == "bbr") CyanAccent else TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Tối ưu Kernel & Độ trễ nâng cao [Root] (+6)", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(5.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isRootUnlocked && rootState.minFreqBoostActive) RoseAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                            .clickable(enabled = isRootUnlocked) {
                                                val next = !rootState.minFreqBoostActive
                                                Thread {
                                                    GameSpaceRestoreManager.markChanged(context, "changedRootMinFreq")
                                                    ShizukuHelper.setRootMinFreqBoost(next)
                                                    refreshElevatedInfo()
                                                }.start()
                                            }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            if (isRootUnlocked && rootState.minFreqBoostActive) "Xung đáy 50%: BẬT" else "Xung đáy CPU 50%",
                                            color = if (isRootUnlocked && rootState.minFreqBoostActive) RoseAccent else TextPrimary,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(BentoCardAlt)
                                            .clickable(enabled = isRootUnlocked) {
                                                val targetPkg = selectedGameForProfile.ifBlank { selectedGames.firstOrNull()?.packageName.orEmpty() }
                                                if (targetPkg.isBlank()) {
                                                    Toast.makeText(context, "Chưa chọn game nào trong Game Hub", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    Thread {
                                                        val ok = ShizukuHelper.setRootReniceGame(targetPkg)
                                                        Handler(Looper.getMainLooper()).post {
                                                            Toast.makeText(context, if (ok) "Đã ưu tiên CPU/IO -15 cho $targetPkg" else "Game chưa đang chạy", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }.start()
                                                }
                                            }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("Ưu tiên Game (-15)", color = CyanAccent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isRootUnlocked && rootState.readAheadKb >= 1024) EmeraldAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                            .clickable(enabled = isRootUnlocked) {
                                                val target = if (rootState.readAheadKb >= 1024) 128 else 2048
                                                Thread {
                                                    GameSpaceRestoreManager.markChanged(context, "changedRootReadAhead")
                                                    ShizukuHelper.setRootIoReadAhead(target)
                                                    refreshElevatedInfo()
                                                }.start()
                                            }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("Readahead ${if (rootState.readAheadKb >= 1024) "2MB ✓" else "2048KB"}", color = if (isRootUnlocked && rootState.readAheadKb >= 1024) EmeraldAccent else TextPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isRootUnlocked && rootState.ioStatsDisabled) VioletAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                            .clickable(enabled = isRootUnlocked) {
                                                val next = !rootState.ioStatsDisabled
                                                Thread {
                                                    GameSpaceRestoreManager.markChanged(context, "changedRootIoStats")
                                                    ShizukuHelper.setRootIoNoStats(next)
                                                    refreshElevatedInfo()
                                                }.start()
                                            }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(if (isRootUnlocked && rootState.ioStatsDisabled) "I/O Stats: TẮT" else "Tắt I/O Stats", color = if (isRootUnlocked && rootState.ioStatsDisabled) VioletAccent else TextPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isRootUnlocked && rootState.vmGamingActive) EmeraldAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                            .clickable(enabled = isRootUnlocked) {
                                                val next = !rootState.vmGamingActive
                                                Thread {
                                                    GameSpaceRestoreManager.markChanged(context, "changedRootVm")
                                                    ShizukuHelper.setRootVmGamingTune(next)
                                                    refreshElevatedInfo()
                                                }.start()
                                            }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(if (isRootUnlocked && rootState.vmGamingActive) "VM Gaming: BẬT" else "VM Gaming Cache", color = if (isRootUnlocked && rootState.vmGamingActive) EmeraldAccent else TextPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isRootUnlocked && rootState.tcpLowLatencyActive) CyanAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                            .clickable(enabled = isRootUnlocked) {
                                                val next = !rootState.tcpLowLatencyActive
                                                Thread {
                                                    GameSpaceRestoreManager.markChanged(context, "changedRootTcpLl")
                                                    val ok = ShizukuHelper.setRootTcpLowLatency(next)
                                                    refreshElevatedInfo()
                                                    Handler(Looper.getMainLooper()).post {
                                                        if (!ok) Toast.makeText(context, "Kernel không hỗ trợ node TCP-LL", Toast.LENGTH_SHORT).show()
                                                    }
                                                }.start()
                                            }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(if (isRootUnlocked && rootState.tcpLowLatencyActive) "TCP Low-Lat: BẬT" else "TCP Low-Latency", color = if (isRootUnlocked && rootState.tcpLowLatencyActive) CyanAccent else TextPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isRootUnlocked && rootHwOverlayOff) RoseAccent.copy(alpha = 0.22f) else BentoCardAlt)
                                        .clickable(enabled = isRootUnlocked) {
                                            val next = !rootHwOverlayOff
                                            Thread {
                                                GameSpaceRestoreManager.markChanged(context, "changedRootHwOverlays")
                                                val ok = ShizukuHelper.setRootDisableHwOverlays(next)
                                                Handler(Looper.getMainLooper()).post {
                                                    if (ok) {
                                                        rootHwOverlayOff = next
                                                        Toast.makeText(context, if (next) "Đã tắt HW Overlays (GPU Compose)" else "Đã bật lại HW Overlays", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        Toast.makeText(context, "SurfaceFlinger từ chối (cần Root uid=0)", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }.start()
                                        }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        if (isRootUnlocked && rootHwOverlayOff) "HW Overlay: TẮT (GPU Compose)" else "Tắt HW Overlay (Root)",
                                        color = if (isRootUnlocked && rootHwOverlayOff) RoseAccent else TextPrimary,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    enabled = isRootUnlocked && rootState.bypassSupported,
                                    onClick = {
                                        val nextBypass = !rootState.bypassActive
                                        Thread {
                                            val ok = ShizukuHelper.setRootBypassCharging(nextBypass)
                                            refreshElevatedInfo()
                                            Handler(Looper.getMainLooper()).post {
                                                Toast.makeText(
                                                    context,
                                                    if (ok) {
                                                        if (nextBypass) "Đã BẬT Sạc nhánh (Bypass Charging)" else "Đã TẮT Sạc nhánh"
                                                    } else {
                                                        "Kernel không hỗ trợ node Sạc nhánh"
                                                    },
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }.start()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isRootUnlocked && rootState.bypassActive) EmeraldAccent else BentoCardAlt,
                                        contentColor = if (isRootUnlocked && rootState.bypassActive) ObsidianBg else TextPrimary
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Outlined.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = when {
                                            !isRootUnlocked -> "Sạc nhánh Bypass Charging (Đã khóa)"
                                            !rootState.bypassSupported -> "Bypass Charging (Máy không có node)"
                                            rootState.bypassActive -> "Bypass Charging: ĐANG BẬT (Bấm tắt)"
                                            else -> "Bật Sạc nhánh (Bypass Charging)"
                                        },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // ==========================================
                // SUBTAB 3: NHẬT KÝ FPS & SO SÁNH A/B
                // ==========================================
                else -> {
                    if (sessions.size >= 2) {
                        item(key = "sessions_compare") {
                            val safeA = compareIdxA.coerceIn(0, sessions.lastIndex)
                            val safeB = compareIdxB.coerceIn(0, sessions.lastIndex)
                            val sA = sessions[safeA]
                            val sB = sessions[safeB]
                            val sdf = remember { SimpleDateFormat("dd/MM HH:mm", Locale("vi", "VN")) }

                            BentoCard(title = "So sánh 2 phiên (A / B)", accent = VioletAccent) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(BentoCardAlt)
                                            .clickable { compareIdxA = (safeA + 1) % sessions.size }
                                            .padding(8.dp)
                                    ) {
                                        Text(
                                            text = "A (#${safeA + 1}): ${sdf.format(Date(sA.startedAtMs))}",
                                            color = CyanAccent,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(BentoCardAlt)
                                            .clickable { compareIdxB = (safeB + 1) % sessions.size }
                                            .padding(8.dp)
                                    ) {
                                        Text(
                                            text = "B (#${safeB + 1}): ${sdf.format(Date(sB.startedAtMs))}",
                                            color = AmberAccent,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                val dFps = sB.avgFps - sA.avgFps
                                val dLow = sB.onePercentLowFps - sA.onePercentLowFps
                                val dStab = sB.stabilityScore - sA.stabilityScore
                                val dTemp = sB.peakBatTempC - sA.peakBatTempC
                                val dPow = sB.avgPowerW - sA.avgPowerW
                                TelemetryRow(
                                    "Avg FPS (A → B)",
                                    "${String.format("%.1f", sA.avgFps)} → ${String.format("%.1f", sB.avgFps)} (${if (dFps >= 0) "+" else ""}${String.format("%.1f", dFps)})",
                                    if (dFps >= 0) EmeraldAccent else RoseAccent
                                )
                                TelemetryRow(
                                    "1% Low FPS",
                                    "${sA.onePercentLowFps} → ${sB.onePercentLowFps} (${if (dLow >= 0) "+" else ""}$dLow)",
                                    if (dLow >= 0) EmeraldAccent else RoseAccent
                                )
                                TelemetryRow(
                                    "Stability Score",
                                    "${sA.stabilityScore}% → ${sB.stabilityScore}% (${if (dStab >= 0) "+" else ""}$dStab%)",
                                    if (dStab >= 0) EmeraldAccent else RoseAccent
                                )
                                TelemetryRow(
                                    "Nhiệt Pin đỉnh",
                                    "${String.format("%.1f", sA.peakBatTempC)}°C → ${String.format("%.1f", sB.peakBatTempC)}°C (${if (dTemp >= 0) "+" else ""}${String.format("%.1f", dTemp)}°C)",
                                    if (dTemp <= 0) EmeraldAccent else AmberAccent
                                )
                                TelemetryRow(
                                    "Công suất TB",
                                    "${String.format("%.1f", sA.avgPowerW)}W → ${String.format("%.1f", sB.avgPowerW)}W (${if (dPow >= 0) "+" else ""}${String.format("%.1f", dPow)}W)",
                                    CyanAccent
                                )
                            }
                        }
                    }

                    item(key = "sessions_filter") {
                        val gameNames = remember(sessions) {
                            listOf("Tất cả") + sessions.map { it.gameName.ifBlank { "Phiên Game" } }.distinct()
                        }
                        if (gameNames.size > 2) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
                            ) {
                                items(gameNames) { gName ->
                                    GameChip(gName, sessionGameFilter == gName) { sessionGameFilter = gName }
                                }
                            }
                        }
                    }

                    item(key = "sessions_history") {
                        val sdf = remember { SimpleDateFormat("dd/MM HH:mm", Locale("vi", "VN")) }
                        val visibleSessions = remember(sessions, sessionGameFilter) {
                            if (sessionGameFilter == "Tất cả") sessions
                            else sessions.filter { it.gameName.ifBlank { "Phiên Game" } == sessionGameFilter }
                        }
                        BentoCard(
                            title = "Lịch sử phiên FPS",
                            accent = EmeraldAccent,
                            badge = "${visibleSessions.size} phiên"
                        ) {
                            if (visibleSessions.isEmpty()) {
                                Text(
                                    text = "Chưa có phiên nào được ghi. Bấm nút ● trên cửa sổ nổi hoặc bật \"Tự ghi log FPS\" trong Hồ sơ của từng game.",
                                    color = TextSecondary,
                                    fontSize = 12.sp
                                )
                            } else {
                                visibleSessions.forEach { s ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 5.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(BentoCardAlt)
                                            .padding(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                                Text(
                                                    text = "${s.gameName.ifBlank { "Phiên Game" }} • ${sdf.format(Date(s.startedAtMs))}",
                                                    color = TextPrimary,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "Avg ${String.format("%.1f", s.avgFps)} • 1% ${s.onePercentLowFps} • 0.1% ${if (s.pointOnePercentLowFps > 0) s.pointOnePercentLowFps else s.minFps}",
                                                    color = EmeraldAccent,
                                                    fontSize = 11.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(AmberAccent.copy(alpha = 0.2f))
                                                        .clickable {
                                                            val ok = GameSessionManager.shareSessionCsv(context, s)
                                                            if (!ok) Toast.makeText(context, "Không thể xuất CSV", Toast.LENGTH_SHORT).show()
                                                        }
                                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                                ) {
                                                    Text("CSV", color = AmberAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                                }
                                                IconButton(
                                                    onClick = { GameCardExporter.exportAndShare(context, state, s) },
                                                    modifier = Modifier.size(30.dp)
                                                ) {
                                                    Icon(Icons.Outlined.Image, contentDescription = "Xuất ảnh PNG", tint = EmeraldAccent, modifier = Modifier.size(17.dp))
                                                }
                                                IconButton(
                                                    onClick = { GameSessionManager.shareSessionJson(context, s) },
                                                    modifier = Modifier.size(30.dp)
                                                ) {
                                                    Icon(Icons.Outlined.Share, contentDescription = "Xuất JSON", tint = CyanAccent, modifier = Modifier.size(16.dp))
                                                }
                                                IconButton(
                                                    onClick = {
                                                        GameSessionManager.deleteSession(context, s.id)
                                                        sessions = GameSessionManager.loadSessions(context)
                                                    },
                                                    modifier = Modifier.size(30.dp)
                                                ) {
                                                    Icon(Icons.Outlined.Delete, contentDescription = "Xóa", tint = RoseAccent, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        TelemetryRow("Frame Time / Jitter", "${String.format("%.1f", s.avgFrameTimeMs)}ms ± ${String.format("%.1f", s.jitterMs)}ms • Drops ${s.frameDrops}", CyanAccent)
                                        TelemetryRow("Stutter (>25ms) / Stability", "${String.format("%.1f%%", s.stutterPercent)} • ${s.stabilityScore}%", if (s.stutterPercent > 8.0) RoseAccent else EmeraldAccent)
                                        TelemetryRow("Nhiệt CPU / Pin đỉnh", "${String.format("%.0f°C", s.peakCpuTempC)} / ${String.format("%.1f°C", s.peakBatTempC)} • Sụt ${s.batteryDropPercent}%", AmberAccent)
                                        if (s.throttledSamples > 0) {
                                            val tCpu = s.throttleStartCpuTempC?.let { "${String.format("%.0f", it)}°C" } ?: "?"
                                            TelemetryRow("Thermal Throttle", "Phát hiện ${s.throttledSamples} mẫu (từ CPU $tCpu)", RoseAccent)
                                        }
                                        if (s.fpsHistory.size >= 2) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text("BIỂU ĐỒ FPS", color = TextSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                            NeonWaveformChart(
                                                values = s.fpsHistory,
                                                maxValue = (s.fpsHistory.maxOrNull() ?: 60).coerceAtLeast(60).toFloat(),
                                                lineColor = EmeraldAccent,
                                                interactive = true,
                                                unit = " FPS",
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(46.dp)
                                            )
                                        }
                                        if (s.frameTimeHistory.size >= 2) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text("BIỂU ĐỒ FRAMETIME (ms)", color = TextSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                            NeonWaveformChart(
                                                values = s.frameTimeHistory,
                                                maxValue = (s.frameTimeHistory.maxOrNull() ?: 33).coerceAtLeast(33).toFloat(),
                                                lineColor = AmberAccent,
                                                interactive = true,
                                                unit = " ms",
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(42.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GameChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) EmeraldAccent.copy(alpha = 0.22f) else BentoCardAlt)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = if (selected) "✓ $label" else label,
            color = if (selected) EmeraldAccent else TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}
