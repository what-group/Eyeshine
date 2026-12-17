package app.eyeshine.vision

import android.content.Context
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.util.Size
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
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
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.min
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
        executor: Executor,
        analyzer: ImageAnalysis.Analyzer,
    ): Camera? {
        val p = awaitProvider()
        val selector = if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        if (!p.hasCamera(selector)) return null
        val aspect = AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
        val previewBuilder = Preview.Builder()
            .setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(aspect).build())
        watchActiveLens(previewBuilder)
        val preview = previewBuilder.build()
        preview.setSurfaceProvider(previewView.surfaceProvider)
        val analysis = ImageAnalysis.Builder()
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
     * Long exposure for the IR check (Camera2 manual sensor control), auto-exposure lock so
     * the lens check's torch blinking doesn't make exposure swing, and noise reduction off
     * so the phone's processing doesn't smooth tiny points of light away.
     */
    fun setCaptureOptions(longExposure: Boolean, aeLock: Boolean, noiseReductionOff: Boolean = false) {
        val cam = camera ?: return
        val control = Camera2CameraControl.from(cam.cameraControl)
        if (!longExposure && !aeLock && !noiseReductionOff) {
            control.clearCaptureRequestOptions()
            return
        }
        val b = CaptureRequestOptions.Builder()
        if (longExposure) {
            val info = Camera2CameraInfo.from(cam.cameraInfo)
            val expRange = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
            val isoRange = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
            if (expRange != null && isoRange != null) {
                val exposure = min(expRange.upper, 100_000_000L) // up to 1/10 s
                val iso = min(isoRange.upper, 3200)
                b.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_OFF)
                b.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, exposure)
                b.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, iso)
                b.setCaptureRequestOption(CaptureRequest.SENSOR_FRAME_DURATION, exposure)
            }
        }
        if (aeLock) b.setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, true)
        if (noiseReductionOff) {
            b.setCaptureRequestOption(CaptureRequest.NOISE_REDUCTION_MODE, CameraMetadata.NOISE_REDUCTION_MODE_OFF)
        }
        control.setCaptureRequestOptions(b.build())
    }

    /** Focal length in pixels of the analysis buffer (long side = sensor x), at zoom 1. */
    fun focalPx(bufferWidth: Int, bufferHeight: Int): Float {
        val fallback = (bufferWidth / 2f) / tan(Math.toRadians(34.0)).toFloat()
        val cam = camera ?: return fallback
        return try {
            val info = Camera2CameraInfo.from(cam.cameraInfo)
            val focal = info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
            val physical = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
            val pixels = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
            val active = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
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
}
