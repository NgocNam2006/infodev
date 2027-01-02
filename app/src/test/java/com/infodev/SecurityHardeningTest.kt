package com.infodev

import com.infodev.data.BackupAndSnapshotManager
import com.infodev.data.GameArtCache
import com.infodev.data.OtaUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityHardeningTest {

    @Test
    fun isTrustedOtaUrl_allowsOnlyOfficialGitHubHttps() {
        assertTrue(
            OtaUpdater.isTrustedOtaUrl(
                "https://github.com/NgocNam2006/infodev/releases/download/v1.3.4.2/InfoDev-v1.3.4.2.apk"
            )
        )
        assertTrue(
            OtaUpdater.isTrustedOtaUrl(
                "https://objects.githubusercontent.com/github-production-release-asset/12345"
            )
        )
        assertTrue(
            OtaUpdater.isTrustedOtaUrl(
                "https://release-assets.githubusercontent.com/github-production-release-asset/12345"
            )
        )
        assertTrue(
            OtaUpdater.isTrustedOtaUrl(
                "https://api.github.com/repos/NgocNam2006/infodev/releases"
            )
        )

        assertFalse(OtaUpdater.isTrustedOtaUrl("http://github.com/NgocNam2006/infodev/releases/download/v1/a.apk"))
        assertFalse(OtaUpdater.isTrustedOtaUrl("https://evil.com/github.com/app.apk"))
        assertFalse(OtaUpdater.isTrustedOtaUrl("https://github.com.evil.com/app.apk"))
        assertFalse(OtaUpdater.isTrustedOtaUrl("https://user:pass@github.com/NgocNam2006/infodev/a.apk"))
        assertFalse(OtaUpdater.isTrustedOtaUrl(""))
        assertFalse(OtaUpdater.isTrustedOtaUrl("not a valid url"))
    }

    @Test
    fun sanitizeApkFileName_preventsPathTraversal() {
        assertEquals("evil.apk", OtaUpdater.sanitizeApkFileName("../../evil.apk", "v1.3.4.2"))
        assertEquals("passwd.apk", OtaUpdater.sanitizeApkFileName("/etc/passwd", "v1.3.4.2"))
        assertEquals("InfoDev-v1.3.4.2.apk", OtaUpdater.sanitizeApkFileName("", "v1.3.4.2"))
        assertEquals("InfoDev-v1.3.4.2.apk", OtaUpdater.sanitizeApkFileName("..\\..\\..", "v1.3.4.2"))
        assertEquals("My_App_1.3.apk", OtaUpdater.sanitizeApkFileName("My App:1.3.apk", "v1.3.4.2"))
    }

    @Test
    fun isSafeHttpsImageUrl_blocksCleartextAndPrivateHosts() {
        assertTrue(GameArtCache.isSafeHttpsImageUrl("https://play-lh.googleusercontent.com/abc.png"))
        assertTrue(GameArtCache.isSafeHttpsImageUrl("https://cdn.example.com/bg.jpg"))

        assertFalse(GameArtCache.isSafeHttpsImageUrl("http://example.com/a.jpg"))
        assertFalse(GameArtCache.isSafeHttpsImageUrl("https://user:pass@example.com/a.jpg"))
        assertFalse(GameArtCache.isSafeHttpsImageUrl("https://localhost/a.png"))
        assertFalse(GameArtCache.isSafeHttpsImageUrl("https://127.0.0.1/a.png"))
        assertFalse(GameArtCache.isSafeHttpsImageUrl("https://192.168.1.1/a.png"))
        assertFalse(GameArtCache.isSafeHttpsImageUrl("https://10.0.0.5/a.png"))
        assertFalse(GameArtCache.isSafeHttpsImageUrl("https://172.16.0.1/a.png"))
        assertFalse(GameArtCache.isSafeHttpsImageUrl("https://169.254.169.254/latest/meta-data"))
        assertFalse(GameArtCache.isSafeHttpsImageUrl("https://[::1]/a.png"))
        assertFalse(GameArtCache.isSafeHttpsImageUrl("https://router.local/a.png"))
        assertFalse(GameArtCache.isSafeHttpsImageUrl("https://2130706433/a.png"))
        assertFalse(GameArtCache.isSafeHttpsImageUrl(""))
    }

    @Test
    fun parseExpectedSha256_extractsValid64HexHash() {
        val sample = "22CC47D0A2A004554100D089BF41B5B616973D643B964D265F5B6816AAAE96F1  InfoDev-v1.3.4.3.apk\n"
        assertEquals(
            "22cc47d0a2a004554100d089bf41b5b616973d643b964d265f5b6816aaae96f1",
            OtaUpdater.parseExpectedSha256(sample)
        )
        assertEquals(null, OtaUpdater.parseExpectedSha256("not a valid checksum"))
    }

    @Test
    fun validateBackupJson_rejectsOversizedPayload() {
        val oversized = "a".repeat(2 * 1024 * 1024 + 10)
        assertTrue(BackupAndSnapshotManager.validateBackupJson(oversized).isFailure)
    }
}
