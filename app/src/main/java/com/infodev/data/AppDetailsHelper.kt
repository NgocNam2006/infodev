package com.infodev.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.core.content.FileProvider
import com.infodev.model.InstalledAppInfo
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

data class AppFullDetails(
    val packageName: String,
    val name: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val firstInstallMs: Long,
    val lastUpdateMs: Long,
    val sha256Signature: String,
    val sourceDir: String,
    val storage: AppStorageBreakdown,
    val permissions: List<String>,
    val sensitivePermissions: Set<String>,
    val abiLabel: String = "Không rõ",
    val isDisabled: Boolean = false
)

object AppDetailsHelper {

    private val SENSITIVE_KEYWORDS = listOf(
        "CAMERA",
        "RECORD_AUDIO",
        "ACCESS_FINE_LOCATION",
        "ACCESS_COARSE_LOCATION",
        "ACCESS_BACKGROUND_LOCATION",
        "READ_CONTACTS",
        "READ_SMS",
        "SEND_SMS",
        "READ_CALL_LOG",
        "READ_PHONE_STATE",
        "SYSTEM_ALERT_WINDOW",
        "REQUEST_INSTALL_PACKAGES",
        "READ_EXTERNAL_STORAGE",
        "MANAGE_EXTERNAL_STORAGE"
    )

    @Suppress("DEPRECATION")
    fun loadDetails(context: Context, app: InstalledAppInfo): AppFullDetails {
        val pm = context.packageManager
        val flags = PackageManager.GET_PERMISSIONS or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val pi = runCatching { pm.getPackageInfo(app.packageName, flags) }.getOrNull()
        val ai = pi?.applicationInfo
        val verCode = if (pi == null) 0L else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pi.longVersionCode
            else pi.versionCode.toLong()
        }
        val minSdk = if (ai != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) ai.minSdkVersion else 0
        val targetSdk = ai?.targetSdkVersion ?: 0

        val sigBytes: ByteArray? = runCatching {
            if (pi == null) null
            else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pi.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
                    ?: pi.signingInfo?.signingCertificateHistory?.firstOrNull()?.toByteArray()
            } else {
                pi.signatures?.firstOrNull()?.toByteArray()
            }
        }.getOrNull()

        val sha256 = if (sigBytes != null) {
            runCatching {
                val digest = MessageDigest.getInstance("SHA-256").digest(sigBytes)
                digest.joinToString(":") { String.format("%02X", it) }
            }.getOrDefault("Không xác định")
        } else "Không xác định"

        val perms = pi?.requestedPermissions?.toList()?.sorted() ?: emptyList()
        val sensitive = perms.filter { p -> SENSITIVE_KEYWORDS.any { k -> p.contains(k, ignoreCase = true) } }.toSet()
        val storage = GameProfileManager.queryAppStorage(context, app.packageName)

        val srcDir = ai?.sourceDir.orEmpty()
        val libEntries = if (srcDir.isNotBlank()) {
            runCatching {
                ZipFile(srcDir).use { zip ->
                    val dirs = mutableSetOf<String>()
                    val entries = zip.entries()
                    while (entries.hasMoreElements()) {
                        val name = entries.nextElement().name
                        if (name.startsWith("lib/")) {
                            val parts = name.split('/')
                            if (parts.size >= 2 && parts[1].isNotBlank()) {
                                dirs.add(parts[1])
                            }
                        }
                    }
                    dirs.toList()
                }
            }.getOrDefault(emptyList())
        } else emptyList()
        val abiLabel = SystemProManager.classifyAppAbi(libEntries, ai?.nativeLibraryDir)
        val isDisabled = ai?.enabled == false

        return AppFullDetails(
            packageName = app.packageName,
            name = app.name,
            versionName = pi?.versionName ?: app.versionName,
            versionCode = verCode,
            minSdk = minSdk,
            targetSdk = targetSdk,
            firstInstallMs = pi?.firstInstallTime ?: 0L,
            lastUpdateMs = pi?.lastUpdateTime ?: 0L,
            sha256Signature = sha256,
            sourceDir = srcDir,
            storage = storage,
            permissions = perms,
            sensitivePermissions = sensitive,
            abiLabel = abiLabel,
            isDisabled = isDisabled
        )
    }

    fun exportApkAndShare(context: Context, app: InstalledAppInfo, sourceDir: String): Boolean {
        return try {
            val srcPath = sourceDir.ifBlank {
                context.packageManager.getApplicationInfo(app.packageName, 0).sourceDir
            }
            val srcFile = File(srcPath)
            if (!srcFile.exists() || !srcFile.canRead()) {
                return false
            }
            val exportDir = File(context.cacheDir, "exports")
            if (!exportDir.exists()) exportDir.mkdirs()
            val safeName = app.name.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { app.packageName }
            val outFile = File(exportDir, "${safeName}-${app.versionName}.apk")
            srcFile.copyTo(outFile, overwrite = true)

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Chia sẻ APK: ${app.name}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            Toast.makeText(context, "Lỗi xuất APK: ${e.message}", Toast.LENGTH_SHORT).show()
            false
        }
    }
}
