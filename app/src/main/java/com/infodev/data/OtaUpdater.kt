package com.infodev.data

import android.content.Context
import android.content.Intent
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
import java.net.URL

data class OtaReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseTitle: String,
    val changelogMd: String,
    val apkUrl: String,
    val apkName: String,
    val apkSizeBytes: Long,
    val publishedAt: String,
    val isUpdateAvailable: Boolean
)

object OtaUpdater {

    private const val RELEASES_API = "https://api.github.com/repos/NgocNam2006/infodev/releases"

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
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                val name = a.optString("name", "")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = a.optString("browser_download_url", "")
                    apkName = name
                    apkSize = a.optLong("size", 0L)
                    break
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
                isUpdateAvailable = compareSemVer(remoteVer, currentVer) > 0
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
            val otaDir = File(context.cacheDir, "ota").apply {
                if (!exists()) mkdirs()
                listFiles()?.forEach { it.delete() }
            }
            val outFile = File(otaDir, release.apkName.ifEmpty { "InfoDev-${release.tagName}.apk" })

            val conn = (URL(release.apkUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15000
                readTimeout = 30000
            }
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.apkSizeBytes
            conn.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buf = ByteArray(8192)
                    var downloaded = 0L
                    var lastPct = -1
                    while (true) {
                        val read = input.read(buf)
                        if (read == -1) break
                        output.write(buf, 0, read)
                        downloaded += read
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
            conn.disconnect()
            outFile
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
