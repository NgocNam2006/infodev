package com.infodev

import com.infodev.data.OtaUpdater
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
