package com.infodev.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppConfig(
    val accentPreset: String = "cyan", // cyan, crimson, violet, emerald
    val amoledPureBlack: Boolean = false,
    val reduceMotion: Boolean = false,
    val language: String = "vi", // vi, en
    val widgetBgAlpha: Int = 92, // 35..100 percent
    val themeMode: String = "dark", // dark, light, system
    val uiStyle: String = "bento", // bento, glass, cyber
    val useDynamicColor: Boolean = false,
    val showBottomNavBar: Boolean = true,
    val compactDashboard: Boolean = false,
    val dashboardCardOrder: String = "hero,ram_storage,cpu,bat_net,disp_apps,jumps",
    val dashboardHiddenCards: String = "",
    val gameHubGridMode: Boolean = false
)

object AppPrefs {
    private const val PREF_NAME = "infodev_app_prefs"
    const val DEFAULT_DASHBOARD_ORDER = "hero,ram_storage,cpu,bat_net,disp_apps,jumps"

    private val _state = MutableStateFlow(AppConfig())
    val state: StateFlow<AppConfig> = _state.asStateFlow()

    fun load(context: Context): AppConfig {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val cfg = AppConfig(
            accentPreset = sp.getString("accentPreset", "cyan") ?: "cyan",
            amoledPureBlack = sp.getBoolean("amoledPureBlack", false),
            reduceMotion = sp.getBoolean("reduceMotion", false),
            language = sp.getString("language", "vi") ?: "vi",
            widgetBgAlpha = sp.getInt("widgetBgAlpha", 92).coerceIn(35, 100),
            themeMode = sp.getString("themeMode", "dark") ?: "dark",
            uiStyle = sp.getString("uiStyle", "bento") ?: "bento",
            useDynamicColor = sp.getBoolean("useDynamicColor", false),
            showBottomNavBar = sp.getBoolean("showBottomNavBar", true),
            compactDashboard = sp.getBoolean("compactDashboard", false),
            dashboardCardOrder = sp.getString("dashboardCardOrder", DEFAULT_DASHBOARD_ORDER)
                ?.takeIf { it.isNotBlank() } ?: DEFAULT_DASHBOARD_ORDER,
            dashboardHiddenCards = sp.getString("dashboardHiddenCards", "") ?: "",
            gameHubGridMode = sp.getBoolean("gameHubGridMode", false)
        )
        _state.value = cfg
        return cfg
    }

    fun save(context: Context, cfg: AppConfig) {
        val normalized = cfg.copy(
            widgetBgAlpha = cfg.widgetBgAlpha.coerceIn(35, 100),
            themeMode = if (cfg.themeMode in setOf("dark", "light", "system")) cfg.themeMode else "dark",
            uiStyle = if (cfg.uiStyle in setOf("bento", "glass", "cyber")) cfg.uiStyle else "bento",
            dashboardCardOrder = cfg.dashboardCardOrder.takeIf { it.isNotBlank() } ?: DEFAULT_DASHBOARD_ORDER
        )
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putString("accentPreset", normalized.accentPreset)
            .putBoolean("amoledPureBlack", normalized.amoledPureBlack)
            .putBoolean("reduceMotion", normalized.reduceMotion)
            .putString("language", normalized.language)
            .putInt("widgetBgAlpha", normalized.widgetBgAlpha)
            .putString("themeMode", normalized.themeMode)
            .putString("uiStyle", normalized.uiStyle)
            .putBoolean("useDynamicColor", normalized.useDynamicColor)
            .putBoolean("showBottomNavBar", normalized.showBottomNavBar)
            .putBoolean("compactDashboard", normalized.compactDashboard)
            .putString("dashboardCardOrder", normalized.dashboardCardOrder)
            .putString("dashboardHiddenCards", normalized.dashboardHiddenCards)
            .putBoolean("gameHubGridMode", normalized.gameHubGridMode)
            .apply()
        _state.value = normalized
    }

    fun isEnglish(): Boolean = _state.value.language == "en"

    fun tr(vi: String, en: String): String = if (_state.value.language == "en") en else vi
}
