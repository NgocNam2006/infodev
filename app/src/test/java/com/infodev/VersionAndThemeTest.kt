package com.infodev

import com.infodev.data.OtaUpdater
import com.infodev.data.SystemCollector
import com.infodev.ui.theme.accentColorForPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionAndThemeTest {

    @Test
    fun compareSemVer_majorUpgradeOverBeta() {
        assertTrue(OtaUpdater.compareSemVer("1.0.0", "0.4.4.8") > 0)
        assertTrue(OtaUpdater.compareSemVer("1.0", "0.4.4.8") > 0)
        assertTrue(OtaUpdater.compareSemVer("1.0.1", "1.0.0") > 0)
        assertEquals(0, OtaUpdater.compareSemVer("1.0.0", "1.0"))
        assertTrue(OtaUpdater.compareSemVer("0.4.4.8", "1.0.0") < 0)
        assertTrue(OtaUpdater.compareSemVer("1.1.0", "1.0.2") > 0)
        assertTrue(OtaUpdater.compareSemVer("1.2.0", "1.1.0") > 0)
        assertTrue(OtaUpdater.compareSemVer("1.2.1", "1.2.0") > 0)
        assertTrue(OtaUpdater.compareSemVer("1.2.1.1", "1.2.1") > 0)
        assertTrue(OtaUpdater.compareSemVer("1.2.1.2", "1.2.1.1") > 0)
        assertTrue(OtaUpdater.compareSemVer("1.3.0", "1.2.1.2") > 0)
        assertTrue(OtaUpdater.compareSemVer("1.3.1", "1.3.0") > 0)
        assertTrue(OtaUpdater.compareSemVer("1.3.1.2", "1.3.1") > 0)
        assertTrue(OtaUpdater.compareSemVer("1.3.4.1", "1.3.4") > 0)
        assertTrue(OtaUpdater.compareSemVer("1.3.4.2", "1.3.4.1") > 0)
        assertTrue(OtaUpdater.compareSemVer("1.3.4.3", "1.3.4.2") > 0)
        assertTrue(OtaUpdater.compareSemVer("1.3.4.4", "1.3.4.3") > 0)
        assertTrue(OtaUpdater.compareSemVer("1.3.4.5", "1.3.4.4") > 0)
    }

    @Test
    fun androidCodename_matchesOfficialSources() {
        assertEquals("Oreo", SystemCollector.getAndroidCodename(26))
        assertEquals("Oreo", SystemCollector.getAndroidCodename(27))
        assertEquals("Pie", SystemCollector.getAndroidCodename(28))
        assertEquals("Quince Tart", SystemCollector.getAndroidCodename(29))
        assertEquals("Red Velvet Cake", SystemCollector.getAndroidCodename(30))
        assertEquals("Snow Cone", SystemCollector.getAndroidCodename(31))
        assertEquals("Snow Cone v2", SystemCollector.getAndroidCodename(32))
        assertEquals("Tiramisu", SystemCollector.getAndroidCodename(33))
        assertEquals("Upside Down Cake", SystemCollector.getAndroidCodename(34))
        assertEquals("Vanilla Ice Cream", SystemCollector.getAndroidCodename(35))
        assertEquals("Baklava", SystemCollector.getAndroidCodename(36))
        assertEquals("Cinnamon Bun", SystemCollector.getAndroidCodename(37))
    }

    @Test
    fun themeAccentPresets_areDistinct() {
        val cyan = accentColorForPreset("cyan")
        val crimson = accentColorForPreset("crimson")
        val violet = accentColorForPreset("violet")
        val emerald = accentColorForPreset("emerald")
        assertNotEquals(cyan, crimson)
        assertNotEquals(crimson, violet)
        assertNotEquals(violet, emerald)
    }
}
