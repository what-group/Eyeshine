package app.eyeshine.vision

import android.content.Context
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.util.Size
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.camera2.interop.applyCamera2InteropAsync
import androidx.camera.camera2.interop.cameraCharacteristics
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.tan

/**
 * CameraX binding for the IR and lens checks: preview, a 640x480 analysis stream and,
 * when the camera can run all three at once, full-resolution evidence photos.
 */
@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
class CameraRig(private val context: Context) {
    private var provider: ProcessCameraProvider? = null
    private var imageCapture: ImageCapture? = null

    var camera: Camera? = null
        private set
    var front: Boolean = false
        private set

    /**
     * The physical lens a multi-camera is using right now (wide, telephoto…), as Android
     * reports it. Null when the phone doesn't say.
     */
    @Volatile
    var activePhysicalId: String? = null
        private set

    val photoAvailable: Boolean get() = imageCapture != null && camera != null

    /** The latest frame's exposure as the camera reports it; null until it does. */
    @Volatile
    var exposure: Exposure? = null
        private set

    /**
     * Waits for auto-exposure to settle on the scene (or decide it is too dark), at most
     * [timeoutMs]. The first moments are skipped: until a new request reaches the camera, its
     * results still describe the old one.
     */
    suspend fun awaitExposureSettled(timeoutMs: Long = 1_500L) {
        withTimeoutOrNull(timeoutMs) {
            delay(300)
            while (exposure?.converged != true) delay(50)
        }
    }

    private suspend fun awaitProvider(): ProcessCameraProvider = provider ?: suspendCancellableCoroutine { cont ->
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                cont.resume(future.get().also { provider = it })
            } catch (e: Exception) {
                cont.resumeWithException(e)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    suspend fun bind(
        owner: LifecycleOwner,
        previewView: PreviewView,
        useFront: Boolean,
        rotation: Int,
        executor: Executor,
        analyzer: ImageAnalysis.Analyzer,
    ): Camera? {
        val p = awaitProvider()
        val selector = if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        if (!p.hasCamera(selector)) return null
        val aspect = AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
        val previewBuilder = Preview.Builder()
            .setTargetRotation(rotation)
            .setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(aspect).build())
        watchActiveLens(previewBuilder)
        val preview = previewBuilder.build()
        preview.setSurfaceProvider(previewView.surfaceProvider)
        val analysis = ImageAnalysis.Builder()
            .setTargetRotation(rotation)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(aspect)
                    .setResolutionStrategy(
                        ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                    )
                    .build(),
            )
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
            .build()
        analysis.setAnalyzer(executor, analyzer)
        val capture = ImageCapture.Builder()
            .setTargetRotation(rotation)
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setFlashMode(ImageCapture.FLASH_MODE_OFF)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(aspect)
                    .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
                    .build(),
            )
            .build()
        p.unbindAll()
        front = useFront
        activePhysicalId = null
        // Photos are an extra: a camera that can't run three streams at once binds without them.
        val withPhotos = runCatching { p.bindToLifecycle(owner, selector, preview, analysis, capture) }.getOrNull()
        imageCapture = if (withPhotos != null) capture else null
        camera = withPhotos ?: run {
            p.unbindAll()
            p.bindToLifecycle(owner, selector, preview, analysis)
        }
        return camera
    }

    fun unbind() {
        provider?.unbindAll()
        camera = null
        imageCapture = null
    }

    /** Reads which physical lens is active from each frame's capture result (Android 10+). */
    @Suppress("DEPRECATION")
    private fun watchActiveLens(builder: Preview.Builder) {
        runCatching {
            Camera2Interop.Extender(builder).setSessionCaptureCallback(
                object : CameraCaptureSession.CaptureCallback() {
                    override fun onCaptureCompleted(session: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult) {
                        result.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID)?.let { activePhysicalId = it }
                        val time = result.get(CaptureResult.SENSOR_EXPOSURE_TIME)
                        val iso = result.get(CaptureResult.SENSOR_SENSITIVITY)
                        val aperture = result.get(CaptureResult.LENS_APERTURE)?.takeIf { it > 0f } ?: Exposure.DEFAULT_APERTURE
                        exposure = if (time != null && iso != null && time > 0 && iso > 0) {
                            Exposure(time, iso, result.get(CaptureResult.CONTROL_AE_STATE), aperture)
                        } else {
                            null
                        }
                    }
                },
            )
        }
    }

    /** A full-resolution photo for the evidence record; null if this camera can't take one. */
    suspend fun takePhoto(file: File): String? {
        val ic = imageCapture ?: return null
        if (camera == null) return null
        file.parentFile?.mkdirs()
        return withTimeoutOrNull(6_000L) {
            suspendCancellableCoroutine { cont ->
                val options = ImageCapture.OutputFileOptions.Builder(file).build()
                val callback = object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        if (cont.isActive) cont.resume(file.absolutePath)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
                runCatching { ic.takePicture(options, ContextCompat.getMainExecutor(context), callback) }
                    .onFailure { if (cont.isActive) cont.resume(null) }
            }
        }
    }

    val hasTorch: Boolean get() = camera?.cameraInfo?.hasFlashUnit() == true

    fun setTorch(on: Boolean) {
        val cam = camera ?: return
        if (cam.cameraInfo.hasFlashUnit()) cam.cameraControl.enableTorch(on)
    }

    val zoomRatio: Float get() = camera?.cameraInfo?.zoomState?.value?.zoomRatio ?: 1f
    val maxZoom: Float get() = camera?.cameraInfo?.zoomState?.value?.maxZoomRatio ?: 1f

    fun setZoom(ratio: Float) {
        camera?.cameraControl?.setZoomRatio(ratio.coerceIn(1f, maxZoom))
    }

    /**
     * What this camera lets the app set, read from its characteristics: exposure compensation and
     * zoom on nearly every phone, focus on many, ISO and shutter only with manual sensor control
     * (as [DeviceCapabilities.manualCameraControl] counts it), aperture on the few with several.
     */
    fun abilities(): CameraAbilities? {
        val cam = camera ?: return null
        return runCatching {
            val ch = cam.cameraInfo.cameraCharacteristics
            val ev = ch.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)
            val caps = ch.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?.toSet().orEmpty()
            val level = ch.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)
            val fullLevel = level == CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_FULL || level == CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_3
            val afModes = ch.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)?.toSet().orEmpty()
            val minFocus = ch.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f
            val calibrated = ch.get(CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION) !=
                CameraMetadata.LENS_INFO_FOCUS_DISTANCE_CALIBRATION_UNCALIBRATED
            val iso = ch.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
            val exposure = ch.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
            val manualSensor = CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR in caps && fullLevel && iso != null && exposure != null
            val fps = ch.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
                ?.minWithOrNull(compareBy<android.util.Range<Int>>({ it.lower }, { -it.upper }))
            CameraAbilities(
                evSteps = (ev?.lower ?: 0)..(ev?.upper ?: 0),
                evStep = ch.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP)?.toFloat() ?: 0f,
                maxZoom = maxZoom,
                minFocusDiopters = minFocus,
                manualFocus = minFocus > 0f && CameraMetadata.CONTROL_AF_MODE_OFF in afModes && (manualSensor || calibrated),
                tapFocus = CameraMetadata.CONTROL_AF_MODE_AUTO in afModes,
                manualSensor = manualSensor,
                isoRange = (iso?.lower ?: 100)..(iso?.upper ?: 100),
                exposureRangeNs = (exposure?.lower ?: 1_000_000L)..(exposure?.upper ?: 1_000_000L),
                apertures = ch.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)?.toList().orEmpty(),
                slowestFps = fps?.let { it.lower..it.upper },
            )
        }.getOrNull()
    }

    /**
     * Exposes and focuses the frames as [plan] says. Auto-exposure is locked for the lens check so
     * the torch blinking doesn't make it swing; noise reduction goes off so the phone's processing
     * doesn't smooth tiny points of light away.
     */
    fun apply(plan: CapturePlan) {
        val cam = camera ?: return
        val last = exposure
        cam.cameraControl.applyCamera2InteropAsync {
            clearAllCaptureRequestOptions()
            if (plan.manualExposure) {
                // With auto-exposure off both values are needed; the one not chosen stays where auto had it.
                val time = plan.exposureNs ?: last?.timeNs ?: DEFAULT_EXPOSURE_NS
                setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_OFF)
                setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, time)
                setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, plan.iso ?: last?.iso ?: DEFAULT_ISO)
                setCaptureRequestOption(CaptureRequest.SENSOR_FRAME_DURATION, max(time, MIN_FRAME_NS))
            } else {
                if (plan.evStep != 0) setCaptureRequestOption(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, plan.evStep)
                plan.fps?.let { setCaptureRequestOption(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, android.util.Range(it.first, it.last)) }
                if (plan.aeLock) setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, true)
            }
            plan.focusDiopters?.let {
                setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_OFF)
                setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, it)
            }
            plan.aperture?.let { setCaptureRequestOption(CaptureRequest.LENS_APERTURE, it) }
            if (plan.noiseReductionOff) {
                setCaptureRequestOption(CaptureRequest.NOISE_REDUCTION_MODE, CameraMetadata.NOISE_REDUCTION_MODE_OFF)
            }
        }
    }

    /** Focuses where the picture was tapped ([x], [y] in [view]'s pixels), leaving exposure alone. */
    fun focusAt(view: PreviewView, x: Float, y: Float) {
        val cam = camera ?: return
        val point = view.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF).setAutoCancelDuration(4, TimeUnit.SECONDS).build()
        runCatching { cam.cameraControl.startFocusAndMetering(action) }
    }

    /** Focal length in pixels of the analysis buffer (long side = sensor x), at zoom 1. */
    fun focalPx(bufferWidth: Int, bufferHeight: Int): Float {
        val fallback = (bufferWidth / 2f) / tan(Math.toRadians(34.0)).toFloat()
        val cam = camera ?: return fallback
        return try {
            val info = cam.cameraInfo.cameraCharacteristics
            val focal = info.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
            val physical = info.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
            val pixels = info.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
            val active = info.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
            if (focal == null || physical == null || pixels == null || active == null || pixels.width == 0) return fallback
            val pitchMm = physical.width / pixels.width
            val focalSensorPx = focal / pitchMm
            val aw = active.width().toFloat()
            val ah = active.height().toFloat()
            val bufAspect = bufferWidth.toFloat() / bufferHeight
            val cropW = if (aw / ah > bufAspect) ah * bufAspect else aw
            (focalSensorPx * bufferWidth / cropW).takeIf { it.isFinite() && it > 50f } ?: fallback
        } catch (_: Exception) {
            fallback
        }
    }

    private companion object {
        const val DEFAULT_EXPOSURE_NS = 33_000_000L
        const val DEFAULT_ISO = 400

        /** 30 frames a second at most when exposure is set by hand. */
        const val MIN_FRAME_NS = 33_333_333L
    }
}
