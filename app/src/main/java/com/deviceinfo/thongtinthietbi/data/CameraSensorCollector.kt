package com.deviceinfo.thongtinthietbi.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.params.StreamConfigurationMap
import android.media.CamcorderProfile
import android.os.Build
import com.deviceinfo.thongtinthietbi.model.CameraDetail
import com.deviceinfo.thongtinthietbi.model.SensorDetail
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
                val mpValue = if (pixelArray != null) {
                    (pixelArray.width.toLong() * pixelArray.height.toLong()) / 1_000_000.0
                } else 0.0
                val mpStr = if (mpValue >= 1.0) "${mpValue.roundToInt()} MP" else String.format("%.1f MP", mpValue)
                val resStr = if (pixelArray != null) "${pixelArray.width}x${pixelArray.height}" else "Không xác định"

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

                val pixelSizeStr = if (physicalSize != null && pixelArray != null && pixelArray.width > 0) {
                    val um = (physicalSize.width * 1000.0) / pixelArray.width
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
                        aperture = apertureStr,
                        focalLength35mm = focal35,
                        hasOis = hasOis,
                        hasFlash = hasFlash,
                        resolution = resStr,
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
                resolution = sensor.resolution,
                maxRange = sensor.maximumRange,
                powerMa = sensor.power,
                isWakeUp = sensor.isWakeUpSensor
            )
        }
    }

    private fun mapSensorTypeName(type: Int, stringType: String): String = when (type) {
        Sensor.TYPE_ACCELEROMETER -> "Gia tốc kế"
        Sensor.TYPE_MAGNETIC_FIELD -> "Cảm ứng từ trường"
        Sensor.TYPE_GYROSCOPE -> "Con quay hồi chuyển"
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
        Sensor.TYPE_AMBIENT_TEMPERATURE -> "Nhiệt độ"
        else -> stringType.substringAfterLast('.').replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
}
