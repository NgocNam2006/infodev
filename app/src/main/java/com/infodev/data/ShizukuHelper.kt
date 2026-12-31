package com.infodev.data

import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import rikka.shizuku.Shizuku
import java.io.File

object ShizukuHelper {

    const val SHIZUKU_REQ_CODE = 1001

    fun isShizukuRunning(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (_: Exception) {
            false
        }
    }

    fun hasPermission(): Boolean {
        return try {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) {
            false
        }
    }

    fun hasRootBinary(): Boolean {
        return listOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/debug_ramdisk/su").any { File(it).exists() }
    }

    fun requestPermission(context: Context, onRootSerial: ((String?) -> Unit)? = null) {
        try {
            if (Shizuku.pingBinder()) {
                if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                    Shizuku.requestPermission(SHIZUKU_REQ_CODE)
                }
                return
            }
            if (hasRootBinary()) {
                Thread {
                    val serial = readFastbootSerialViaRoot()
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        if (serial != null) {
                            onRootSerial?.invoke(serial)
                            Toast.makeText(context, "Đã đọc Serial qua Root: $serial", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Không thể lấy quyền Root hoặc Shizuku", Toast.LENGTH_SHORT).show()
                        }
                    }
                }.start()
                return
            }
            val launch = context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
            if (launch != null) {
                Toast.makeText(context, "Vui lòng bật Shizuku hoặc cấp quyền Root", Toast.LENGTH_SHORT).show()
                context.startActivity(launch)
            } else {
                Toast.makeText(context, "Thiết bị chưa bật Shizuku và chưa có Root", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Lỗi: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun readFastbootSerial(): String? {
        if (hasPermission()) {
            val viaShizuku = readFastbootSerialViaShizuku()
            if (!viaShizuku.isNullOrBlank()) return viaShizuku
        }
        if (hasRootBinary()) {
            return readFastbootSerialViaRoot()
        }
        return null
    }

    private fun readFastbootSerialViaShizuku(): String? {
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply { isAccessible = true }

            val cmd = arrayOf("sh", "-c", "getprop ro.boot.serialno; getprop ro.serialno")
            val process = method.invoke(null, cmd, null, null) as Process
            val out = process.inputStream.bufferedReader().use { it.readText() }
            process.waitFor()
            out.lines().map { it.trim() }.firstOrNull { it.isNotEmpty() && !it.equals("unknown", true) }
        } catch (_: Exception) {
            null
        }
    }

    fun readFastbootSerialViaRoot(): String? {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "getprop ro.boot.serialno; getprop ro.serialno"))
            val out = process.inputStream.bufferedReader().use { it.readText() }
            val exit = process.waitFor()
            if (exit != 0) return null
            out.lines().map { it.trim() }.firstOrNull { it.isNotEmpty() && !it.equals("unknown", true) }
        } catch (_: Exception) {
            null
        }
    }
}
