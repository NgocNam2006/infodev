package com.infodev.data

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.max
import org.json.JSONObject

object GameArtCache {
    private const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
    private const val MAX_IMAGE_REDIRECTS = 3
    private val iconCache: LruCache<String, ImageBitmap> by lazy { LruCache(180) }
    private val bgCache: LruCache<String, ImageBitmap> by lazy { LruCache(32) }

    internal fun isSafeHttpsImageUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return false
        return try {
            val uri = URI(trimmed)
            if (!uri.scheme.equals("https", ignoreCase = true)) return false
            if (!uri.userInfo.isNullOrEmpty()) return false
            val host = uri.host?.lowercase(Locale.US)?.trim('[', ']') ?: return false
            if (host.isBlank()) return false
            if (host == "localhost" ||
                host.endsWith(".local") ||
                host.endsWith(".localhost") ||
                host.endsWith(".internal")
            ) return false
            // Block IPv6 loopback / unspecified / link-local / ULA
            if (host == "::1" || host == "::" ||
                host.startsWith("fe80:") || host.startsWith("fc") || host.startsWith("fd")
            ) return false
            // Block bare integer or hex IPv4 representations without dots
            if (!host.contains('.') && !host.contains(':')) return false
            if (host.startsWith("127.") ||
                host.startsWith("10.") ||
                host.startsWith("192.168.") ||
                host.startsWith("169.254.") ||
                host.startsWith("0.")
            ) return false
            val parts = host.split('.')
            if (parts.size == 4 && parts.all { it.toIntOrNull() != null }) {
                val p0 = parts[0].toInt()
                val p1 = parts[1].toInt()
                if (p0 == 172 && p1 in 16..31) return false
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun getCachedIcon(pkg: String): ImageBitmap? = iconCache.get(pkg)

    private fun bgDir(context: Context): File {
        val dir = File(context.filesDir, "game_bgs")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun safeKey(pkg: String): String =
        pkg.replace(Regex("[^a-zA-Z0-9._-]"), "_")

    fun webCacheFile(context: Context, pkg: String): File =
        File(bgDir(context), "web_${safeKey(pkg)}.jpg")

    private fun webMissMarker(context: Context, pkg: String): File =
        File(bgDir(context), "web_${safeKey(pkg)}.miss")

    fun loadAppIcon(context: Context, pkg: String, sizePx: Int = 128): ImageBitmap? {
        iconCache.get(pkg)?.let { return it }
        return try {
            val drawable = context.packageManager.getApplicationIcon(pkg)
            val bmp = drawableToBitmap(drawable, sizePx)
            val img = bmp.asImageBitmap()
            iconCache.put(pkg, img)
            img
        } catch (_: PackageManager.NameNotFoundException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun drawableToBitmap(drawable: Drawable, targetSize: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            if (src.width <= targetSize * 2 && src.height <= targetSize * 2) return src
            val ratio = targetSize.toFloat() / max(src.width, src.height).coerceAtLeast(1)
            return Bitmap.createScaledBitmap(
                src,
                (src.width * ratio).toInt().coerceAtLeast(1),
                (src.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        }
        val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: targetSize
        val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: targetSize
        val scale = targetSize.toFloat() / max(w, h).coerceAtLeast(1)
        val outW = (w * scale).toInt().coerceAtLeast(targetSize / 2).coerceAtMost(targetSize)
        val outH = (h * scale).toInt().coerceAtLeast(targetSize / 2).coerceAtMost(targetSize)
        val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bmp
    }

    fun loadCachedBg(path: String): ImageBitmap? {
        if (path.isBlank()) return null
        bgCache.get(path)?.let { return it }
        val file = File(path)
        if (!file.exists() || file.length() <= 0L) return null
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, opts)
            val maxDim = max(opts.outWidth, opts.outHeight)
            val sample = if (maxDim > 1280) (maxDim / 1080).coerceAtLeast(2) else 1
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeFile(path, decodeOpts) ?: return null
            val img = bmp.asImageBitmap()
            bgCache.put(path, img)
            img
        } catch (_: Exception) {
            null
        }
    }

    fun evictBgCache(path: String) {
        if (path.isNotBlank()) bgCache.remove(path)
    }

    fun saveCustomBgFromUri(context: Context, pkg: String, uri: Uri): String? {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return null
            if (bytes.isEmpty()) return null

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val maxDim = max(bounds.outWidth, bounds.outHeight)
            val sample = if (maxDim > 1440) (maxDim / 1280).coerceAtLeast(2) else 1
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null

            val finalBmp = downscaleIfNeeded(decoded, 1280)
            // Remove older custom bgs for this package to avoid orphan storage bloat
            val prefix = "custom_${safeKey(pkg)}_"
            bgDir(context).listFiles()?.forEach { f ->
                if (f.name.startsWith(prefix)) {
                    bgCache.remove(f.absolutePath)
                    f.delete()
                }
            }
            val outFile = File(bgDir(context), "${prefix}${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                finalBmp.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }
            if (finalBmp !== decoded) finalBmp.recycle()
            decoded.recycle()
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun clearWebCache(context: Context, pkg: String) {
        val f = webCacheFile(context, pkg)
        bgCache.remove(f.absolutePath)
        if (f.exists()) f.delete()
        val m = webMissMarker(context, pkg)
        if (m.exists()) m.delete()
    }

    fun fetchAndCacheWebBg(
        context: Context,
        pkg: String,
        appName: String,
        customUrl: String = "",
        forceRefresh: Boolean = false
    ): String? {
        val outFile = webCacheFile(context, pkg)
        val missFile = webMissMarker(context, pkg)
        if (!forceRefresh) {
            if (outFile.exists() && outFile.length() > 1024L) return outFile.absolutePath
            if (customUrl.isBlank() && missFile.exists() &&
                (System.currentTimeMillis() - missFile.lastModified() < 12L * 3600L * 1000L)
            ) {
                return null
            }
        } else {
            clearWebCache(context, pkg)
        }

        val candidates = mutableListOf<String>()
        if (isSafeHttpsImageUrl(customUrl)) {
            candidates.add(customUrl.trim())
        }

        // 1. Try Google Play Store og:image / header art
        if (candidates.isEmpty()) {
            fetchPlayStoreArtUrl(pkg)?.let { candidates.add(it) }
        }
        // 2. Fallback to iTunes Search API high-res artwork (works well for popular games)
        if (candidates.isEmpty() && appName.isNotBlank()) {
            fetchItunesArtUrl(appName)?.let { candidates.add(it) }
        }

        for (imgUrl in candidates) {
            if (downloadAndSaveImage(imgUrl, outFile)) {
                bgCache.remove(outFile.absolutePath)
                if (missFile.exists()) missFile.delete()
                return outFile.absolutePath
            }
        }

        if (customUrl.isBlank()) {
            try { missFile.writeText(System.currentTimeMillis().toString()) } catch (_: Exception) {}
        }
        return null
    }

    private fun fetchPlayStoreArtUrl(pkg: String): String? {
        return try {
            val url = URL("https://play.google.com/store/apps/details?id=${URLEncoder.encode(pkg, "UTF-8")}&hl=en")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 5500
                readTimeout = 5500
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return null
            }
            val html = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val ogMatch = Regex(
                """<meta\s+property=["']og:image["']\s+content=["']([^"']+)["']""",
                RegexOption.IGNORE_CASE
            ).find(html) ?: Regex(
                """<meta\s+content=["']([^"']+)["']\s+property=["']og:image["']""",
                RegexOption.IGNORE_CASE
            ).find(html)
            val raw = ogMatch?.groupValues?.getOrNull(1)?.replace("&amp;", "&") ?: return null
            // Upscale Play Store CDN suffix to crisp 512px/1024px if present
            if (raw.contains("play-lh.googleusercontent.com")) {
                raw.replace(Regex("""=w\d+-h\d+.*$"""), "=w720-h720-rw")
                    .replace(Regex("""=s\d+.*$"""), "=s720-rw")
            } else raw
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchItunesArtUrl(appName: String): String? {
        return try {
            val q = URLEncoder.encode(appName, "UTF-8")
            val url = URL("https://itunes.apple.com/search?term=$q&entity=software&limit=1")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return null
            }
            val jsonStr = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val arr = JSONObject(jsonStr).optJSONArray("results") ?: return null
            if (arr.length() == 0) return null
            val item = arr.getJSONObject(0)
            item.optString("artworkUrl512").ifBlank { item.optString("artworkUrl100") }.ifBlank { null }
        } catch (_: Exception) {
            null
        }
    }

    private fun downloadAndSaveImage(imgUrl: String, destFile: File): Boolean {
        return try {
            var currentUrl = imgUrl.trim()
            var conn: HttpURLConnection? = null
            var redirects = 0
            while (true) {
                if (!isSafeHttpsImageUrl(currentUrl)) return false
                val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6000
                    readTimeout = 7000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "InfoDev/1.3.4.5")
                }
                val code = c.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = c.getHeaderField("Location").orEmpty().trim()
                    c.disconnect()
                    if (loc.isEmpty() || redirects >= MAX_IMAGE_REDIRECTS) return false
                    currentUrl = URI(currentUrl).resolve(loc).toString()
                    redirects++
                    continue
                }
                if (code !in 200..299) {
                    c.disconnect()
                    return false
                }
                conn = c
                break
            }
            val bytes = try {
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                conn.inputStream.use { input ->
                    while (true) {
                        val read = input.read(buf)
                        if (read == -1) break
                        total += read
                        if (total > MAX_IMAGE_BYTES) return false
                        out.write(buf, 0, read)
                    }
                }
                out.toByteArray()
            } finally {
                conn.disconnect()
            }
            if (bytes.size < 512) return false

            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return false
            val scaled = downscaleIfNeeded(bmp, 1280)
            FileOutputStream(destFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }
            if (scaled !== bmp) scaled.recycle()
            bmp.recycle()
            destFile.exists() && destFile.length() > 512
        } catch (_: Exception) {
            false
        }
    }

    private fun downscaleIfNeeded(src: Bitmap, maxDimPx: Int): Bitmap {
        val m = max(src.width, src.height)
        if (m <= maxDimPx) return src
        val ratio = maxDimPx.toFloat() / m
        return Bitmap.createScaledBitmap(
            src,
            (src.width * ratio).toInt().coerceAtLeast(1),
            (src.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
}
