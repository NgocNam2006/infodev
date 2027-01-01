package com.infodev.data

import android.content.Context

data class GameSuiteConfig(
    val gamePackages: Set<String> = emptySet(),
    val autoLaunchHud: Boolean = false,
    val autoGameSpace: Boolean = true,
    val autoRecordSession: Boolean = false,
    val autoStopOnExit: Boolean = true
)

object GameSuitePrefs {
    private const val PREF_NAME = "infodev_game_suite"

    fun load(context: Context): GameSuiteConfig {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val pkgs = sp.getStringSet("gamePackages", emptySet())?.toSet() ?: emptySet()
        return GameSuiteConfig(
            gamePackages = pkgs,
            autoLaunchHud = sp.getBoolean("autoLaunchHud", false),
            autoGameSpace = sp.getBoolean("autoGameSpace", true),
            autoRecordSession = sp.getBoolean("autoRecordSession", false),
            autoStopOnExit = sp.getBoolean("autoStopOnExit", true)
        )
    }

    fun save(context: Context, cfg: GameSuiteConfig) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putStringSet("gamePackages", cfg.gamePackages)
            .putBoolean("autoLaunchHud", cfg.autoLaunchHud)
            .putBoolean("autoGameSpace", cfg.autoGameSpace)
            .putBoolean("autoRecordSession", cfg.autoRecordSession)
            .putBoolean("autoStopOnExit", cfg.autoStopOnExit)
            .apply()
    }
}
