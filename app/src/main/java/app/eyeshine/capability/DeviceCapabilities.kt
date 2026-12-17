package app.eyeshine.capability

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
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
 * What this phone has. Checked when the app starts; each feature switches itself on or
 * off from this, so the same app runs on an old phone and does more on a new one.
 * Every phone on Android 10+: Wi-Fi + Bluetooth, rear camera + torch, light sensor,
 * accelerometer. Extras: language model, pro camera controls, gyroscope map, compass,
 * telephoto lens, strong vibration, high-resolution evidence photos.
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
    /** Gyroscope-only orientation (no compass), for the magnetic unplug test. */
    val gameRotationVector: Boolean,
    val magnetometer: Boolean,
    val hardwareLevel: String,
    val manualSensor: Boolean,
    /** The camera can switch noise reduction off, so faint IR points aren't smoothed away. */
    val noiseReductionOff: Boolean,
    /** Zoom ratio of the closest telephoto lens to the main camera (e.g. 3.0), if any. */
    val teleRatio: Float?,
    /** 35 mm-equivalent focal length of the main rear camera and of each rear lens by camera id. */
    val mainEquivalentMm: Float?,
    val lensEquivalentsMm: Map<String, Float>,
    /** Largest still photo the main rear camera offers, in megapixels. */
    val photoMegapixels: Float,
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

    val telephoto: Boolean get() = teleRatio != null

    /** Long exposures and/or noise reduction off for the IR check. */
    val proCamera: Boolean get() = manualCameraControl || noiseReductionOff

    /** Zoom of the physical lens [cameraId] relative to the main camera, if known. */
    fun lensRatio(cameraId: String?): Float? {
        val main = mainEquivalentMm ?: return null
        val lens = lensEquivalentsMm[cameraId ?: return null] ?: return null
        return lens / main
    }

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
                gameRotationVector = sm?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) != null,
                magnetometer = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) != null ||
                    sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED) != null,
                hardwareLevel = cam.level,
                manualSensor = cam.manual,
                noiseReductionOff = cam.noiseReductionOff,
                teleRatio = cam.teleRatio,
                mainEquivalentMm = cam.mainEquivalentMm,
                lensEquivalentsMm = cam.lensEquivalentsMm,
                photoMegapixels = cam.photoMegapixels,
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
            val noiseReductionOff: Boolean = false,
            val teleRatio: Float? = null,
            val mainEquivalentMm: Float? = null,
            val lensEquivalentsMm: Map<String, Float> = emptyMap(),
            val photoMegapixels: Float = 0f,
        )

        private fun probeCameras(context: Context): CameraInfo = try {
            val cm = context.getSystemService(CameraManager::class.java) ?: return CameraInfo()
            var info = CameraInfo()
            var mainEq: Float? = null
            val lenses = mutableMapOf<String, Float>()
            for (id in cm.cameraIdList) {
                val ch = cm.getCameraCharacteristics(id)
                when (ch.get(CameraCharacteristics.LENS_FACING)) {
                    CameraMetadata.LENS_FACING_FRONT -> info = info.copy(front = true)
                    CameraMetadata.LENS_FACING_BACK -> {
                        val first = !info.rear
                        val caps = ch.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?.toSet().orEmpty()
                        if (first) {
                            val nrModes = ch.get(CameraCharacteristics.NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES)?.toSet().orEmpty()
                            info = info.copy(
                                rear = true,
                                torch = ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true,
                                level = levelName(ch.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)),
                                manual = CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR in caps,
                                noiseReductionOff = CameraMetadata.NOISE_REDUCTION_MODE_OFF in nrModes,
                                photoMegapixels = largestJpegMegapixels(ch),
                            )
                            mainEq = equivalentFocal(ch)
                        }
                        equivalentFocal(ch)?.let { lenses[id] = it }
                        // The lenses behind a multi-camera, which the phone switches between as it zooms.
                        for (physical in ch.physicalCameraIds) {
                            runCatching { equivalentFocal(cm.getCameraCharacteristics(physical)) }.getOrNull()?.let { lenses[physical] = it }
                        }
                    }
                }
            }
            val main = mainEq
            // The closest telephoto (3× rather than 10×): steadier to hold on a spot.
            val tele = if (main == null) null else lenses.values.filter { it >= main * 1.8f }.minOrNull()?.let { it / main }
            info.copy(teleRatio = tele, mainEquivalentMm = main, lensEquivalentsMm = lenses)
        } catch (_: Exception) {
            CameraInfo()
        }

        private fun largestJpegMegapixels(ch: CameraCharacteristics): Float {
            val map = ch.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP) ?: return 0f
            val sizes = map.getOutputSizes(ImageFormat.JPEG) ?: return 0f
            val pixels = sizes.maxOfOrNull { it.width.toLong() * it.height } ?: 0L
            return pixels / 1_000_000f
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
