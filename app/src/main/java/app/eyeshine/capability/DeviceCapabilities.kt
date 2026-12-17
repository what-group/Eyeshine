package app.eyeshine.capability

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.os.Build
import android.os.VibratorManager
import android.os.Vibrator
import kotlin.math.sqrt

/**
 * What this phone has. Checked on first run; the app switches on the extras it can.
 * Every phone on Android 10+: Wi-Fi + Bluetooth, rear camera + torch, light sensor,
 * accelerometer. Extras: language model, manual camera control, gyroscope map,
 * telephoto zoom or strong vibration.
 */
data class DeviceCapabilities(
    val sdk: Int,
    val release: String,
    val model: String,
    val wifi: Boolean,
    val ble: Boolean,
    val rearCamera: Boolean,
    val frontCamera: Boolean,
    val torch: Boolean,
    val lightSensor: Boolean,
    val accelerometer: Boolean,
    val gyroscope: Boolean,
    val rotationVector: Boolean,
    val hardwareLevel: String,
    val manualSensor: Boolean,
    val telephoto: Boolean,
    val vibrator: Boolean,
    val amplitudeControl: Boolean,
    val totalRamBytes: Long,
    val supports64BitModelRuntime: Boolean,
    val socManufacturer: String?,
    val socModel: String?,
    val mediaPerformanceClass: Int,
) {
    val ramGb: Double get() = totalRamBytes / 1_000_000_000.0

    /** "GPU or NPU + 6 GB RAM". 6 GB phones report about 5.5 GB usable. */
    val languageModelCapable: Boolean get() = totalRamBytes >= 5_400_000_000L && supports64BitModelRuntime

    /** "Longer exposures for the IR check on Camera2 FULL or LEVEL_3 phones". */
    val manualCameraControl: Boolean get() = manualSensor && (hardwareLevel == "FULL" || hardwareLevel == "LEVEL_3")

    val directionMap: Boolean get() = gyroscope && rotationVector

    val strongVibration: Boolean get() = vibrator && amplitudeControl

    companion object {
        fun probe(context: Context): DeviceCapabilities {
            val pm = context.packageManager
            val sm = context.getSystemService(SensorManager::class.java)
            val am = context.getSystemService(ActivityManager::class.java)
            val mem = ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
            val vib: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Vibrator::class.java)
            }
            val cam = probeCameras(context)
            return DeviceCapabilities(
                sdk = Build.VERSION.SDK_INT,
                release = Build.VERSION.RELEASE ?: "",
                model = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                wifi = pm.hasSystemFeature(PackageManager.FEATURE_WIFI),
                ble = pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE),
                rearCamera = cam.rear,
                frontCamera = cam.front,
                torch = cam.torch,
                lightSensor = sm?.getDefaultSensor(Sensor.TYPE_LIGHT) != null,
                accelerometer = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null,
                gyroscope = sm?.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null,
                rotationVector = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null ||
                    sm?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) != null,
                hardwareLevel = cam.level,
                manualSensor = cam.manual,
                telephoto = cam.telephoto,
                vibrator = vib?.hasVibrator() == true,
                amplitudeControl = vib?.hasAmplitudeControl() == true,
                totalRamBytes = mem.totalMem,
                supports64BitModelRuntime = Build.SUPPORTED_ABIS.any { it == "arm64-v8a" || it == "x86_64" },
                socManufacturer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MANUFACTURER else null,
                socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL else null,
                mediaPerformanceClass = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.VERSION.MEDIA_PERFORMANCE_CLASS else 0,
            )
        }

        private data class CameraInfo(
            val rear: Boolean = false,
            val front: Boolean = false,
            val torch: Boolean = false,
            val level: String = "NONE",
            val manual: Boolean = false,
            val telephoto: Boolean = false,
        )

        private fun probeCameras(context: Context): CameraInfo = try {
            val cm = context.getSystemService(CameraManager::class.java) ?: return CameraInfo()
            var info = CameraInfo()
            var mainEq: Float? = null
            val backEquivalents = mutableListOf<Float>()
            for (id in cm.cameraIdList) {
                val ch = cm.getCameraCharacteristics(id)
                when (ch.get(CameraCharacteristics.LENS_FACING)) {
                    CameraMetadata.LENS_FACING_FRONT -> info = info.copy(front = true)
                    CameraMetadata.LENS_FACING_BACK -> {
                        val first = !info.rear
                        val caps = ch.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?.toSet().orEmpty()
                        if (first) {
                            info = info.copy(
                                rear = true,
                                torch = ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true,
                                level = levelName(ch.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)),
                                manual = CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR in caps,
                            )
                            mainEq = equivalentFocal(ch)
                        }
                        equivalentFocal(ch)?.let { backEquivalents += it }
                        for (physical in ch.physicalCameraIds) {
                            runCatching { equivalentFocal(cm.getCameraCharacteristics(physical)) }.getOrNull()?.let { backEquivalents += it }
                        }
                    }
                }
            }
            val main = mainEq
            info.copy(telephoto = main != null && backEquivalents.any { it >= main * 1.8f })
        } catch (_: Exception) {
            CameraInfo()
        }

        /** 35 mm-equivalent focal length, used to spot a telephoto lens. */
        private fun equivalentFocal(ch: CameraCharacteristics): Float? {
            val f = ch.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.maxOrNull() ?: return null
            val size = ch.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE) ?: return null
            val diag = sqrt(size.width * size.width + size.height * size.height)
            return if (diag > 0f) f * 43.27f / diag else null
        }

        private fun levelName(level: Int?): String = when (level) {
            CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
            CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
            CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
            CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
            CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "EXTERNAL"
            else -> "UNKNOWN"
        }
    }
}
