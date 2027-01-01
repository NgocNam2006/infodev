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
    val widgetBgAlpha: Int = 92 // 35..100 percent
)

object AppPrefs {
    private const val PREF_NAME = "infodev_app_prefs"

    private val _state = MutableStateFlow(AppConfig())
    val state: StateFlow<AppConfig> = _state.asStateFlow()

    fun load(context: Context): AppConfig {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val cfg = AppConfig(
            accentPreset = sp.getString("accentPreset", "cyan") ?: "cyan",
            amoledPureBlack = sp.getBoolean("amoledPureBlack", false),
            reduceMotion = sp.getBoolean("reduceMotion", false),
            language = sp.getString("language", "vi") ?: "vi",
            widgetBgAlpha = sp.getInt("widgetBgAlpha", 92).coerceIn(35, 100)
        )
        _state.value = cfg
        return cfg
    }

    fun save(context: Context, cfg: AppConfig) {
        val normalized = cfg.copy(widgetBgAlpha = cfg.widgetBgAlpha.coerceIn(35, 100))
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putString("accentPreset", normalized.accentPreset)
            .putBoolean("amoledPureBlack", normalized.amoledPureBlack)
            .putBoolean("reduceMotion", normalized.reduceMotion)
            .putString("language", normalized.language)
            .putInt("widgetBgAlpha", normalized.widgetBgAlpha)
            .apply()
        _state.value = normalized
    }

    fun isEnglish(): Boolean = _state.value.language == "en"

    fun tr(vi: String, en: String): String = if (_state.value.language == "en") en else vi
}
