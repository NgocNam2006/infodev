package com.infodev.data

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.params.StreamConfigurationMap
import android.media.CamcorderProfile
import android.os.Build
import com.infodev.model.CameraDetail
import com.infodev.model.SensorDetail
import com.infodev.model.ThermalZoneInfo
import java.io.File
import kotlin.math.roundToInt
import kotlin.math.sqrt

object CameraSensorCollector {

    fun collectCameras(context: Context): List<CameraDetail> {
        val list = mutableListOf<CameraDetail>()
        try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            for (id in cm.cameraIdList) {
                val chars = cm.getCameraCharacteristics(id)
                val facingInt = chars.get(CameraCharacteristics.LENS_FACING)
                val facing = when (facingInt) {
                    CameraCharacteristics.LENS_FACING_BACK -> "Máy ảnh chính (Sau)"
                    CameraCharacteristics.LENS_FACING_FRONT -> "Máy ảnh trước"
                    else -> "Camera #$id"
                }

                val pixelArray = chars.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
                val effectiveMpValue = if (pixelArray != null) {
                    (pixelArray.width.toLong() * pixelArray.height.toLong()) / 1_000_000.0
                } else 0.0
                val effectiveMpStr = if (effectiveMpValue >= 1.0) {
                    String.format("%.1f MP", effectiveMpValue).replace(".0 MP", " MP")
                } else {
                    String.format("%.1f MP", effectiveMpValue)
                }
                val resStr = if (pixelArray != null) "${pixelArray.width}x${pixelArray.height}" else "Không xác định"

                // Check Android 12+ (API 31+) Ultra High Resolution / Maximum Resolution (Quad-Bayer 50MP / 20MP / 108MP / 200MP)
                var maxArray = if (Build.VERSION.SDK_INT >= 31) {
                    chars.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE_MAXIMUM_RESOLUTION)
                } else null

                if (Build.VERSION.SDK_INT >= 31) {
                    val maxStreamMap = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP_MAXIMUM_RESOLUTION)
                    val maxJpeg = maxStreamMap?.getOutputSizes(ImageFormat.JPEG)?.maxByOrNull { it.width.toLong() * it.height.toLong() }
                    if (maxJpeg != null && (maxArray == null || maxJpeg.width.toLong() * maxJpeg.height > maxArray.width.toLong() * maxArray.height)) {
                        maxArray = maxJpeg
                    }
                }

                val apertures = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
                val apertureStr = apertures?.firstOrNull()?.let { "f/$it" } ?: "f/--"

                val focalLengths = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                val physicalSize = chars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
                val focal35 = if (focalLengths != null && focalLengths.isNotEmpty() && physicalSize != null && physicalSize.width > 0) {
                    val diag35 = sqrt(36.0 * 36.0 + 24.0 * 24.0)
                    val diagSensor = sqrt(physicalSize.width * physicalSize.width.toDouble() + physicalSize.height * physicalSize.height.toDouble())
                    val cropFactor = diag35 / diagSensor
                    "${(focalLengths[0] * cropFactor).roundToInt()} mm"
                } else "26 mm"

                val fullSize = maxArray ?: pixelArray
                val binnedPixelUm = if (physicalSize != null && pixelArray != null && pixelArray.width > 0) {
                    (physicalSize.width * 1000.0) / pixelArray.width
                } else 0.0

                // On Xiaomi / OEM HALs where 3rdhighResolutionBlob is disabled, Camera2 only exposes 4-in-1 binned size
                // (e.g. 4096x3072 @ 1.60um for 50MP 0.80um, or 2592x1944 @ 1.40um for 20MP 0.70um)
                val isQuadBayerBinned = (maxArray == null || (pixelArray != null && maxArray.width <= pixelArray.width)) &&
                    Build.VERSION.SDK_INT >= 30 &&
                    binnedPixelUm >= 1.30 &&
                    effectiveMpValue in 4.8..16.5

                val fullWidth = if (isQuadBayerBinned && fullSize != null) fullSize.width * 2 else fullSize?.width ?: 0
                val fullHeight = if (isQuadBayerBinned && fullSize != null) fullSize.height * 2 else fullSize?.height ?: 0
                val fullMpValue = if (fullWidth > 0 && fullHeight > 0) {
                    (fullWidth.toLong() * fullHeight.toLong()) / 1_000_000.0
                } else effectiveMpValue

                val mpStr = when {
                    fullMpValue >= 198.0 && fullMpValue <= 205.0 -> "200 MP"
                    fullMpValue >= 105.0 && fullMpValue <= 112.0 -> "108 MP"
                    fullMpValue >= 62.0 && fullMpValue <= 66.0 -> "64 MP"
                    fullMpValue >= 48.0 && fullMpValue <= 52.0 -> "50 MP"
                    fullMpValue >= 46.5 && fullMpValue < 48.0 -> "48 MP"
                    fullMpValue >= 19.0 && fullMpValue <= 21.5 -> "20 MP"
                    fullMpValue >= 1.0 -> "${fullMpValue.roundToInt()} MP"
                    else -> String.format("%.1f MP", fullMpValue)
                }
                val maxResStr = if (fullWidth > 0 && fullHeight > 0) "${fullWidth}x${fullHeight}" else resStr

                val pixelSizeStr = if (physicalSize != null && fullWidth > 0) {
                    val um = (physicalSize.width * 1000.0) / fullWidth
                    String.format("%.2f µm", um)
                } else "0.8 µm"

                val oisModes = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
                val hasOis = oisModes?.any { it == CameraCharacteristics.LENS_OPTICAL_STABILIZATION_MODE_ON } == true
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true

                val expRange = chars.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
                val shutterStr = if (expRange != null) {
                    val minDenom = (1_000_000_000L / expRange.lower.coerceAtLeast(1L))
                    val maxSec = expRange.upper / 1_000_000_000.0
                    "1/$minDenom - ${String.format("%.1f", maxSec)} s"
                } else "Không xác định"

                val isoRange = chars.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
                val isoStr = if (isoRange != null) "${isoRange.lower} - ${isoRange.upper}" else "Không xác định"

                val map: StreamConfigurationMap? = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                val fpsRanges = chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
                val maxFps = fpsRanges?.maxOfOrNull { it.upper } ?: 30

                val camIdInt = id.toIntOrNull()
                val profiles = mutableListOf<String>()
                if (camIdInt != null) {
                    @Suppress("DEPRECATION")
                    if (Build.VERSION.SDK_INT >= 30 && CamcorderProfile.hasProfile(camIdInt, CamcorderProfile.QUALITY_8KUHD)) {
                        profiles.add("8K @ 24 fps")
                    }
                    @Suppress("DEPRECATION")
                    if (CamcorderProfile.hasProfile(camIdInt, CamcorderProfile.QUALITY_2160P)) {
                        profiles.add("4K @ 24, 30 fps")
                    }
                    @Suppress("DEPRECATION")
                    if (CamcorderProfile.hasProfile(camIdInt, CamcorderProfile.QUALITY_1080P)) {
                        profiles.add("1080p @ 24, 30, 60 fps")
                    }
                    @Suppress("DEPRECATION")
                    if (CamcorderProfile.hasProfile(camIdInt, CamcorderProfile.QUALITY_720P)) {
                        profiles.add("720p @ 30, 60, 120 fps")
                    }
                }
                if (profiles.isEmpty() && map != null) {
                    profiles.add("1080p @ 30 fps")
                }

                val eisModes = chars.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)
                val eisSupported = eisModes?.any { it != CameraCharacteristics.CONTROL_VIDEO_STABILIZATION_MODE_OFF } == true

                list.add(
                    CameraDetail(
                        id = id,
                        title = facing,
                        facing = facing,
                        megapixels = mpStr,
                        effectiveMegapixels = effectiveMpStr,
                        aperture = apertureStr,
                        focalLength35mm = focal35,
                        hasOis = hasOis,
                        hasFlash = hasFlash,
                        resolution = resStr,
                        maxResolution = maxResStr,
                        sensorSize = if (physicalSize != null) String.format("%.2f x %.2f mm", physicalSize.width, physicalSize.height) else "--",
                        pixelSize = pixelSizeStr,
                        shutterSpeedRange = shutterStr,
                        isoRange = isoStr,
                        videoProfiles = profiles,
                        maxFps = maxFps,
                        hdrSupported = true,
                        eisSupported = eisSupported
                    )
                )
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun collectSensors(context: Context): List<SensorDetail> {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        return sm.getSensorList(Sensor.TYPE_ALL).map { sensor ->
            SensorDetail(
                name = sensor.name,
                vendor = sensor.vendor,
                type = sensor.type,
                typeName = mapSensorTypeName(sensor.type, sensor.stringType),
                category = mapSensorCategory(sensor.type, sensor.stringType),
                resolution = sensor.resolution,
                maxRange = sensor.maximumRange,
                powerMa = sensor.power,
                isWakeUp = sensor.isWakeUpSensor
            )
        }
    }

    fun collectThermalZones(batteryTempC: Double): List<ThermalZoneInfo> {
        val zones = mutableListOf<ThermalZoneInfo>()
        if (batteryTempC > 0.0) {
            zones.add(ThermalZoneInfo("battery", "Pin (Battery)", batteryTempC))
        }
        try {
            val thermalDir = File("/sys/class/thermal")
            val dirs = thermalDir.listFiles { f -> f.isDirectory && f.name.startsWith("thermal_zone") }
                ?.sortedBy { it.name.removePrefix("thermal_zone").toIntOrNull() ?: 999 }
                ?: emptyList()
            for (dir in dirs) {
                val type = runCatching { File(dir, "type").readText().trim() }.getOrNull() ?: continue
                val rawTemp = runCatching { File(dir, "temp").readText().trim().toDoubleOrNull() }.getOrNull() ?: continue
                val tempC = if (rawTemp > 1000.0 || rawTemp < -1000.0) rawTemp / 1000.0 else rawTemp
                if (tempC in -30.0..130.0 && tempC != 0.0) {
                    zones.add(ThermalZoneInfo(dir.name, formatThermalType(type), tempC))
                }
                if (zones.size >= 24) break
            }
        } catch (_: Exception) {
        }
        return zones
    }

    private fun formatThermalType(raw: String): String = when {
        raw.contains("cpu", true) -> "CPU ($raw)"
        raw.contains("gpu", true) -> "GPU ($raw)"
        raw.contains("skin", true) || raw.contains("shell", true) -> "Vỏ máy ($raw)"
        raw.contains("batt", true) -> "Pin ($raw)"
        raw.contains("pmic", true) -> "PMIC ($raw)"
        raw.contains("soc", true) -> "SoC ($raw)"
        else -> raw
    }

    @Suppress("DEPRECATION")
    private fun mapSensorCategory(type: Int, stringType: String): String = when (type) {
        Sensor.TYPE_AMBIENT_TEMPERATURE, Sensor.TYPE_TEMPERATURE,
        Sensor.TYPE_LIGHT, Sensor.TYPE_PRESSURE, Sensor.TYPE_RELATIVE_HUMIDITY -> "Môi trường"
        Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_ACCELEROMETER_UNCALIBRATED,
        Sensor.TYPE_GYROSCOPE, Sensor.TYPE_GYROSCOPE_UNCALIBRATED,
        Sensor.TYPE_GRAVITY, Sensor.TYPE_LINEAR_ACCELERATION,
        Sensor.TYPE_ROTATION_VECTOR, Sensor.TYPE_GAME_ROTATION_VECTOR,
        Sensor.TYPE_STEP_DETECTOR, Sensor.TYPE_STEP_COUNTER,
        Sensor.TYPE_SIGNIFICANT_MOTION -> "Chuyển động"
        Sensor.TYPE_MAGNETIC_FIELD, Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED,
        Sensor.TYPE_PROXIMITY -> "Vị trí & Tiệm cận"
        else -> if (stringType.contains("temp", true)) "Nhiệt độ" else "OEM / Khác"
    }

    @Suppress("DEPRECATION")
    private fun mapSensorTypeName(type: Int, stringType: String): String = when (type) {
        Sensor.TYPE_ACCELEROMETER -> "Gia tốc kế"
        Sensor.TYPE_ACCELEROMETER_UNCALIBRATED -> "Gia tốc kế (Chưa hiệu chuẩn)"
        Sensor.TYPE_MAGNETIC_FIELD -> "Cảm ứng từ trường"
        Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED -> "Từ trường (Chưa hiệu chuẩn)"
        Sensor.TYPE_GYROSCOPE -> "Con quay hồi chuyển"
        Sensor.TYPE_GYROSCOPE_UNCALIBRATED -> "Con quay (Chưa hiệu chuẩn)"
        Sensor.TYPE_LIGHT -> "Ánh sáng"
        Sensor.TYPE_PRESSURE -> "Áp suất"
        Sensor.TYPE_PROXIMITY -> "Tiệm cận"
        Sensor.TYPE_GRAVITY -> "Trọng lực"
        Sensor.TYPE_LINEAR_ACCELERATION -> "Gia tốc tuyến tính"
        Sensor.TYPE_ROTATION_VECTOR -> "Vector xoay"
        Sensor.TYPE_GAME_ROTATION_VECTOR -> "Vector xoay trò chơi"
        Sensor.TYPE_STEP_DETECTOR -> "Dò bước đi"
        Sensor.TYPE_STEP_COUNTER -> "Đếm bước đi"
        Sensor.TYPE_SIGNIFICANT_MOTION -> "Chuyển động đáng chú ý"
        Sensor.TYPE_AMBIENT_TEMPERATURE -> "Nhiệt độ môi trường"
        Sensor.TYPE_TEMPERATURE -> "Nhiệt độ thiết bị"
        Sensor.TYPE_RELATIVE_HUMIDITY -> "Độ ẩm tương đối"
        Sensor.TYPE_HEART_RATE -> "Nhịp tim"
        else -> stringType.substringAfterLast('.').replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
}
