package com.infodev

import com.infodev.data.AppConfig
import com.infodev.data.AppPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AppConfigTest {

    @Test
    fun appConfig_defaultsMatchExpectations() {
        val cfg = AppConfig()
        assertEquals("cyan", cfg.accentPreset)
        assertFalse(cfg.amoledPureBlack)
        assertFalse(cfg.reduceMotion)
        assertEquals("vi", cfg.language)
        assertEquals(92, cfg.widgetBgAlpha)
        assertEquals("dark", cfg.themeMode)
        assertEquals("bento", cfg.uiStyle)
        assertFalse(cfg.useDynamicColor)
        assertEquals(true, cfg.showBottomNavBar)
        assertFalse(cfg.compactDashboard)
        assertFalse(cfg.gameHubGridMode)
        assertEquals("hero,ram_storage,cpu,bat_net,disp_apps,jumps", cfg.dashboardCardOrder)
    }

    @Test
    fun tr_returnsVietnameseByDefault() {
        assertEquals("Tổng quan", AppPrefs.tr("Tổng quan", "Dashboard"))
    }
}
