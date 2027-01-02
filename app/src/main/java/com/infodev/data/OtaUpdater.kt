package com.infodev.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

data class OtaReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseTitle: String,
    val changelogMd: String,
    val apkUrl: String,
    val apkName: String,
    val apkSizeBytes: Long,
    val publishedAt: String,
    val isUpdateAvailable: Boolean,
    val sha256Url: String = ""
)

object OtaUpdater {

    private const val RELEASES_API = "https://api.github.com/repos/NgocNam2006/infodev/releases"
    private const val MAX_APK_BYTES = 150L * 1024L * 1024L
    private const val MAX_SHA256_BYTES = 4096
    private const val MAX_REDIRECTS = 4
    private val TRUSTED_OTA_HOSTS = setOf(
        "github.com",
        "api.github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com"
    )

    internal fun isTrustedOtaUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return false
        return try {
            val uri = URI(trimmed)
            if (!uri.scheme.equals("https", ignoreCase = true)) return false
            if (!uri.userInfo.isNullOrEmpty()) return false
            val host = uri.host?.lowercase(Locale.US) ?: return false
            host in TRUSTED_OTA_HOSTS
        } catch (_: Exception) {
            false
        }
    }

    internal fun sanitizeApkFileName(rawName: String, tagName: String): String {
        val base = rawName.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .replace(Regex("\\.{2,}"), "_")
            .trim('.', '_', ' ')
        val fallbackTag = tagName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "latest" }
        val resolved = if (base.isBlank()) "InfoDev-$fallbackTag" else base
        return if (resolved.endsWith(".apk", ignoreCase = true)) resolved else "$resolved.apk"
    }

    internal fun parseExpectedSha256(content: String): String? {
        return Regex("\\b([a-fA-F0-9]{64})\\b").find(content)?.groupValues?.get(1)?.lowercase(Locale.US)
    }

    fun getCurrentVersionName(context: Context): String {
        return try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pInfo.versionName ?: "0.0.0"
        } catch (_: Exception) {
            "0.0.0"
        }
    }

    suspend fun checkLatestRelease(context: Context): Result<OtaReleaseInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(RELEASES_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github+json")
                connectTimeout = 10000
                readTimeout = 10000
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("GitHub API trả về mã lỗi HTTP $code")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val arr = JSONArray(body)
            if (arr.length() == 0) throw IllegalStateException("Chưa có bản phát hành nào trên GitHub.")

            var chosen: JSONObject? = null
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                if (!item.optBoolean("draft", false) && !item.optBoolean("prerelease", false)) {
                    chosen = item
                    break
                }
            }
            val rel = chosen ?: arr.getJSONObject(0)
            val tag = rel.optString("tag_name", "v0.0.0")
            val remoteVer = tag.removePrefix("v").substringBefore("-")
            val currentVer = getCurrentVersionName(context).removePrefix("v").substringBefore("-")

            val assets = rel.optJSONArray("assets") ?: JSONArray()
            var apkUrl = ""
            var apkName = ""
            var apkSize = 0L
            var sha256Url = ""
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                val name = a.optString("name", "")
                if (apkUrl.isEmpty() && name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = a.optString("browser_download_url", "")
                    apkName = name
                    apkSize = a.optLong("size", 0L)
                } else if (sha256Url.isEmpty() && name.endsWith(".sha256", ignoreCase = true)) {
                    sha256Url = a.optString("browser_download_url", "")
                }
            }

            OtaReleaseInfo(
                tagName = tag,
                versionName = tag.removePrefix("v"),
                releaseTitle = rel.optString("name", tag),
                changelogMd = rel.optString("body", "Không có ghi chú phát hành."),
                apkUrl = apkUrl,
                apkName = apkName,
                apkSizeBytes = apkSize,
                publishedAt = rel.optString("published_at", "").take(10),
                isUpdateAvailable = compareSemVer(remoteVer, currentVer) > 0,
                sha256Url = sha256Url
            )
        }
    }

    suspend fun downloadApk(
        context: Context,
        release: OtaReleaseInfo,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (release.apkUrl.isBlank()) throw IllegalStateException("Không tìm thấy file APK trong bản phát hành.")
            if (!isTrustedOtaUrl(release.apkUrl)) {
                throw SecurityException("URL tải OTA không thuộc máy chủ GitHub chính thức (HTTPS).")
            }
            val otaDir = File(context.cacheDir, "ota").apply {
                if (!exists()) mkdirs()
                listFiles()?.forEach { it.delete() }
            }
            val safeName = sanitizeApkFileName(release.apkName, release.tagName)
            val outFile = File(otaDir, safeName)
            if (!outFile.canonicalPath.startsWith(otaDir.canonicalPath + File.separator)) {
                throw SecurityException("Tên tệp APK không hợp lệ.")
            }

            val conn = openTrustedConnection(release.apkUrl.trim())
            val digest = MessageDigest.getInstance("SHA-256")
            try {
                val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.apkSizeBytes
                if (total > MAX_APK_BYTES) {
                    throw SecurityException("Kích thước APK vượt quá giới hạn an toàn 150 MB.")
                }
                conn.inputStream.use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buf = ByteArray(8192)
                        var downloaded = 0L
                        var lastPct = -1
                        while (true) {
                            val read = input.read(buf)
                            if (read == -1) break
                            downloaded += read
                            if (downloaded > MAX_APK_BYTES) {
                                throw SecurityException("Kích thước APK tải về vượt quá giới hạn an toàn 150 MB.")
                            }
                            digest.update(buf, 0, read)
                            output.write(buf, 0, read)
                            if (total > 0) {
                                val pct = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    withContext(Dispatchers.Main) { onProgress(pct) }
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                if (outFile.exists()) outFile.delete()
                throw e
            } finally {
                conn.disconnect()
            }

            val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
            if (release.sha256Url.isNotBlank() && isTrustedOtaUrl(release.sha256Url)) {
                val expectedSha256 = fetchExpectedSha256(release.sha256Url)
                if (expectedSha256 != null && !expectedSha256.equals(actualSha256, ignoreCase = true)) {
                    if (outFile.exists()) outFile.delete()
                    throw SecurityException("Mã SHA-256 của tệp APK không khớp với bản phát hành chính thức! Đã hủy cài đặt.")
                }
            }

            verifyDownloadedApkPackage(context, outFile)
            outFile
        }
    }

    private fun openTrustedConnection(initialUrl: String, maxRedirects: Int = MAX_REDIRECTS): HttpURLConnection {
        var currentUrl = initialUrl.trim()
        var redirects = 0
        while (true) {
            if (!isTrustedOtaUrl(currentUrl)) {
                throw SecurityException("Chuyển hướng tải OTA tới máy chủ không được tin cậy.")
            }
            val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15000
                readTimeout = 30000
            }
            val code = c.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val loc = c.getHeaderField("Location").orEmpty().trim()
                c.disconnect()
                if (loc.isEmpty() || redirects >= maxRedirects) {
                    throw SecurityException("Quá số lần chuyển hướng hoặc thiếu Location khi tải OTA.")
                }
                currentUrl = URI(currentUrl).resolve(loc).toString()
                redirects++
                continue
            }
            if (code !in 200..299) {
                c.disconnect()
                throw IllegalStateException("Tải OTA thất bại (HTTP $code).")
            }
            return c
        }
    }

    private fun fetchExpectedSha256(shaUrl: String): String? {
        return try {
            val conn = openTrustedConnection(shaUrl)
            try {
                val buf = ByteArray(MAX_SHA256_BYTES)
                val read = conn.inputStream.use { input ->
                    var offset = 0
                    while (offset < buf.size) {
                        val n = input.read(buf, offset, buf.size - offset)
                        if (n == -1) break
                        offset += n
                    }
                    offset
                }
                val text = String(buf, 0, read.coerceAtLeast(0), Charsets.UTF_8)
                parseExpectedSha256(text)
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun verifyDownloadedApkPackage(context: Context, apkFile: File) {
        val pm = context.packageManager
        val archiveInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, 0)
            ?: run {
                apkFile.delete()
                throw SecurityException("Tệp APK tải về không hợp lệ hoặc bị hỏng.")
            }
        if (archiveInfo.packageName != context.packageName) {
            apkFile.delete()
            throw SecurityException("Gói APK không khớp với com.infodev!")
        }
    }

    fun installApk(context: Context, apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    internal fun compareSemVer(remote: String, local: String): Int {
        val rParts = remote.split(".").map { it.toIntOrNull() ?: 0 }
        val lParts = local.split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r != l) return r.compareTo(l)
        }
        return 0
    }
}
