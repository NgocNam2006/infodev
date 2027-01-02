package com.infodev.data

import android.content.Context
import org.json.JSONObject

data class ThermalRuleConfig(
    val enabled: Boolean = false,
    val hotTriggerTempC: Double = 41.0,
    val coolRestoreTempC: Double = 37.5,
    val targetDownHz: Int = 90,
    val disableFixedPerfOnHot: Boolean = true,
    val rootCapCpu85OnHot: Boolean = false
)

enum class ThermalRuleAction {
    NONE,
    STEP_DOWN_HOT,
    RESTORE_COOL
}

object ThermalRuleEngine {
    private const val PREF_NAME = "infodev_thermal_rules"
    private const val KEY_JSON = "rule_config_json"

    /**
     * Pure hysteresis state machine for dynamic thermal optimization (#17).
     */
    fun evaluateThermalRule(
        config: ThermalRuleConfig,
        currentBatTempC: Double,
        isCurrentlyThrottled: Boolean
    ): ThermalRuleAction {
        if (!config.enabled || currentBatTempC <= 0.0) return ThermalRuleAction.NONE
        return when {
            !isCurrentlyThrottled && currentBatTempC >= config.hotTriggerTempC -> ThermalRuleAction.STEP_DOWN_HOT
            isCurrentlyThrottled && currentBatTempC <= config.coolRestoreTempC -> ThermalRuleAction.RESTORE_COOL
            else -> ThermalRuleAction.NONE
        }
    }

    fun loadConfig(context: Context): ThermalRuleConfig {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_JSON, null) ?: return ThermalRuleConfig()
        return runCatching {
            val o = JSONObject(raw)
            ThermalRuleConfig(
                enabled = o.optBoolean("enabled", false),
                hotTriggerTempC = o.optDouble("hotC", 41.0).coerceIn(37.0, 46.0),
                coolRestoreTempC = o.optDouble("coolC", 37.5).coerceIn(33.0, 42.0),
                targetDownHz = o.optInt("downHz", 90).let { if (it == 60) 60 else 90 },
                disableFixedPerfOnHot = o.optBoolean("disFixedPerf", true),
                rootCapCpu85OnHot = o.optBoolean("rootCap85", false)
            )
        }.getOrElse { ThermalRuleConfig() }
    }

    fun saveConfig(context: Context, cfg: ThermalRuleConfig) {
        val o = JSONObject().apply {
            put("enabled", cfg.enabled)
            put("hotC", cfg.hotTriggerTempC.coerceIn(37.0, 46.0))
            put("coolC", cfg.coolRestoreTempC.coerceIn(33.0, 42.0))
            put("downHz", if (cfg.targetDownHz == 60) 60 else 90)
            put("disFixedPerf", cfg.disableFixedPerfOnHot)
            put("rootCap85", cfg.rootCapCpu85OnHot)
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_JSON, o.toString())
            .apply()
    }
}
