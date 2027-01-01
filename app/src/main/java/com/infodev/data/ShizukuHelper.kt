package com.infodev.data

import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import rikka.shizuku.Shizuku
import java.io.File

data class ElevatedDeviceIds(
    val fastbootSerial: String? = null,
    val imei1: String? = null,
    val imei2: String? = null,
    val serialNumber: String? = null,
    val activationDate: String? = null
)

object ShizukuHelper {

    const val SHIZUKU_REQ_CODE = 1001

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

    fun requestPermission(context: Context, onRootIds: ((ElevatedDeviceIds) -> Unit)? = null) {
        try {
            if (Shizuku.pingBinder()) {
                if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                    Shizuku.requestPermission(SHIZUKU_REQ_CODE)
                }
                return
            }
            if (hasRootBinary()) {
                Thread {
                    val ids = readElevatedIdsViaRoot()
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        if (ids.fastbootSerial != null || ids.imei1 != null) {
                            onRootIds?.invoke(ids)
                            Toast.makeText(context, "Đã đọc thông tin qua quyền Root", Toast.LENGTH_SHORT).show()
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

    fun readElevatedIds(): ElevatedDeviceIds? {
        if (hasPermission()) {
            val viaShizuku = readElevatedIdsViaShizuku()
            if (viaShizuku != null) return viaShizuku
        }
        if (hasRootBinary()) {
            return readElevatedIdsViaRoot()
        }
        return null
    }

    private const val SHELL_SCRIPT =
        "FB=\$(getprop ro.boot.serialno); " +
        "SN=\$(getprop ro.serialno); " +
        "PSN=\$(getprop ro.ril.oem.psn); " +
        "[ -z \"\$PSN\" ] && PSN=\$(getprop ro.ril.oem.sno); " +
        "[ -z \"\$PSN\" ] && PSN=\$(getprop ro.ril.oem.sn); " +
        "[ -z \"\$PSN\" ] && PSN=\$(getprop ro.vendor.oem.psn); " +
        "[ -z \"\$PSN\" ] && PSN=\$(getprop ro.boot.psn); " +
        "[ -z \"\$PSN\" ] && PSN=\$(getprop persist.radio.psn); " +
        "[ -z \"\$PSN\" ] && PSN=\$(getprop persist.radio.sno); " +
        "[ -z \"\$PSN\" ] && PSN=\$(getprop ro.ril.factory_sn); " +
        "[ -z \"\$PSN\" ] && PSN=\$(getprop gsm.serial); " +
        "[ -z \"\$PSN\" ] && PSN=\$(getprop | grep -iE 'oem\\.psn|ril\\.oem\\.sn|\\.psn\\]' | head -n1 | sed -n 's/.*: \\[\\(.*\\)\\]/\\1/p'); " +
        "ACT=\$(getprop persist.sys.activate_date); " +
        "[ -z \"\$ACT\" ] && ACT=\$(getprop persist.sys.miui.activate_date); " +
        "[ -z \"\$ACT\" ] && ACT=\$(getprop persist.sys.miui_activate_time); " +
        "[ -z \"\$ACT\" ] && ACT=\$(getprop ro.ril.oem.activate_date); " +
        "[ -z \"\$ACT\" ] && ACT=\$(getprop ro.ril.miui.activate_date); " +
        "[ -z \"\$ACT\" ] && ACT=\$(getprop ro.boot.activate_date); " +
        "[ -z \"\$ACT\" ] && ACT=\$(getprop ro.vendor.mi.activate_date); " +
        "[ -z \"\$ACT\" ] && ACT=\$(getprop persist.radio.activate_date); " +
        "[ -z \"\$ACT\" ] && ACT=\$(getprop | grep -iE 'activate_date|activate_time|first_activate|warranty_date' | head -n1 | sed -n 's/.*: \\[\\(.*\\)\\]/\\1/p'); " +
        "[ -z \"\$ACT\" ] && ACT=\$(settings list global 2>/dev/null | grep -iE 'activate_date|activate_time|miui_activate' | head -n1 | cut -d= -f2-); " +
        "[ -z \"\$ACT\" ] && ACT=\$(settings list system 2>/dev/null | grep -iE 'activate_date|activate_time|miui_activate' | head -n1 | cut -d= -f2-); " +
        "[ -z \"\$ACT\" ] && ACT=\$(settings list secure 2>/dev/null | grep -iE 'activate_date|activate_time|miui_activate' | head -n1 | cut -d= -f2-); " +
        "echo FB=\$FB; " +
        "echo SN=\$SN; " +
        "echo PSN=\$PSN; " +
        "echo ACT=\$ACT; " +
        "echo P1=\$(getprop ro.ril.miui.imei0); " +
        "echo P2=\$(getprop ro.ril.miui.imei1); " +
        "echo S1=\$(service call iphonesubinfo 3 i32 0 2>/dev/null | tr '\\n' ' '); " +
        "echo S2=\$(service call iphonesubinfo 3 i32 1 2>/dev/null | tr '\\n' ' ')"

    private fun readElevatedIdsViaShizuku(): ElevatedDeviceIds? {
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply { isAccessible = true }

            val process = method.invoke(null, arrayOf("sh", "-c", SHELL_SCRIPT), null, null) as Process
            val out = process.inputStream.bufferedReader().use { it.readText() }
            process.waitFor()
            parseShellOutput(out)
        } catch (_: Exception) {
            null
        }
    }

    private fun readElevatedIdsViaRoot(): ElevatedDeviceIds {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", SHELL_SCRIPT))
            val out = process.inputStream.bufferedReader().use { it.readText() }
            val exit = process.waitFor()
            if (exit != 0) return ElevatedDeviceIds()
            parseShellOutput(out)
        } catch (_: Exception) {
            ElevatedDeviceIds()
        }
    }

    private fun parseShellOutput(out: String): ElevatedDeviceIds {
        val map = mutableMapOf<String, String>()
        out.lines().forEach { line ->
            val idx = line.indexOf('=')
            if (idx > 0) {
                map[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
            }
        }
        val fb = map["FB"]?.takeIf { it.isNotEmpty() && !it.equals("unknown", true) }
        val sn = map["SN"]?.takeIf { it.isNotEmpty() && !it.equals("unknown", true) }
        val psn = map["PSN"]?.takeIf { it.isNotEmpty() && !it.equals("unknown", true) && !it.endsWith("==") }
        val act = map["ACT"]?.takeIf { it.isNotEmpty() && !it.equals("null", true) && !it.equals("unknown", true) }

        val p1 = map["P1"]?.takeIf { it.length >= 14 }
        val p2 = map["P2"]?.takeIf { it.length >= 14 }
        val imei1 = p1 ?: parseServiceCallImei(map["S1"].orEmpty())
        val imei2 = p2 ?: parseServiceCallImei(map["S2"].orEmpty())

        return ElevatedDeviceIds(
            fastbootSerial = fb ?: sn,
            imei1 = imei1,
            imei2 = imei2,
            serialNumber = psn ?: sn ?: fb,
            activationDate = act
        )
    }

    private fun parseServiceCallImei(raw: String): String? {
        if (!raw.contains("Parcel(")) return null
        val sb = StringBuilder()
        Regex("'([^']*)'").findAll(raw).forEach { match ->
            for (ch in match.groupValues[1]) {
                if (ch in '0'..'9') sb.append(ch)
            }
        }
        val digits = sb.toString()
        return if (digits.length >= 14) digits else null
    }
}
