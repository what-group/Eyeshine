package app.eyeshine.vision

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import app.eyeshine.model.VisionKind
import app.eyeshine.model.VisionMark
import app.eyeshine.sensors.OrientationMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.min

/**
 * Blinks the torch for the lens check. Frames are labelled ON / OFF only once the torch
 * has had time to settle after a toggle; frames in between are ignored.
 */
class TorchBlinker(
    private val scope: CoroutineScope,
    private val setTorch: (Boolean) -> Unit,
    private val halfPeriodMs: Long = 400,
    private val settleMs: Long = 200,
) {
    @Volatile private var on = false
    @Volatile private var toggledAtNs = 0L
    @Volatile var cycle = 0
        private set
    private var job: Job? = null

    val running: Boolean get() = job?.isActive == true

    fun start() {
        if (running) return
        job = scope.launch {
            while (isActive) {
                on = !on
                if (on) cycle++
                toggledAtNs = SystemClock.elapsedRealtimeNanos()
                setTorch(on)
                delay(halfPeriodMs)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        on = false
        setTorch(false)
    }

    fun phaseAt(nanos: Long): TorchPhase {
        if (!running) return TorchPhase.NONE
        val sinceToggleMs = (nanos - toggledAtNs) / 1_000_000
        return when {
            sinceToggleMs < settleMs -> TorchPhase.TRANSITION
            on -> TorchPhase.ON
            else -> TorchPhase.OFF
        }
    }
}

/**
 * Glue between CameraX and the vision engines: copies the Y plane, attaches the
 * orientation and torch phase, runs the active engine, and saves an evidence crop for
 * every new mark.
 */
class VisionSession(
    private val rig: CameraRig,
    private val orientation: OrientationMonitor,
    private val evidenceDir: File,
    private val onMark: (VisionMark) -> Unit,
) {
    val executor: ExecutorService = Executors.newSingleThreadExecutor()

    private val ir = VisionEngine(VisionKind.IR, ::saveEvidence)
    private val lens = VisionEngine(VisionKind.LENS, ::saveEvidence)

    @Volatile var kind: VisionKind = VisionKind.IR
    @Volatile var blinker: TorchBlinker? = null

    private val _overlay = MutableStateFlow<VisionOverlay?>(null)
    val overlay: StateFlow<VisionOverlay?> = _overlay.asStateFlow()

    private val _spots = MutableStateFlow<SpotOverlay?>(null)

    /** Places the hiding-spot model points at during the lens check, if it's enabled. */
    val spots: StateFlow<SpotOverlay?> = _spots.asStateFlow()

    @Volatile private var spotWatcher: SpotWatcher? = null

    /** Starts pointing out hiding spots in the lens check. */
    fun enableSpots(detector: SpotDetector) {
        if (closed || spotWatcher != null) return
        spotWatcher = SpotWatcher(detector, _spots)
    }

    private var buffer = ByteArray(0)
    private var focal = 0f
    private var focalFor = 0
    @Volatile private var closed = false

    fun engine(k: VisionKind) = if (k == VisionKind.IR) ir else lens

    val analyzer = ImageAnalysis.Analyzer { image ->
        try {
            if (!closed) analyze(image)
        } catch (_: Throwable) {
            // A bad frame must never crash the check.
        } finally {
            image.close()
        }
    }

    private fun analyze(image: ImageProxy) {
        val now = SystemClock.elapsedRealtimeNanos()
        val w = image.width
        val h = image.height
        val plane = image.planes[0]
        val buf = plane.buffer
        val rowStride = plane.rowStride
        if (buffer.size != w * h) buffer = ByteArray(w * h)
        buf.rewind()
        if (rowStride == w) {
            buf.get(buffer, 0, w * h)
        } else {
            for (row in 0 until h) {
                buf.position(row * rowStride)
                buf.get(buffer, row * w, w)
            }
        }
        if (focalFor != w) {
            focal = rig.focalPx(w, h)
            focalFor = w
        }
        val k = kind
        val b = blinker
        val frame = FrameInput(
            luma = buffer,
            width = w,
            height = h,
            rotationDegrees = image.imageInfo.rotationDegrees,
            nanos = now,
            rotation = orientation.rotation(),
            focalPx = focal,
            zoom = rig.zoomRatio,
            front = rig.front,
            torchPhase = if (k == VisionKind.LENS) b?.phaseAt(now) ?: TorchPhase.NONE else TorchPhase.NONE,
            torchCycle = b?.cycle ?: 0,
            exposure = rig.exposure,
        )
        val engine = engine(k)
        engine.process(frame)
        _overlay.value = engine.overlay.value
        // Objects can't be recognised in the dark of the night-vision check.
        if (k == VisionKind.LENS) spotWatcher?.offer(image)
    }

    private fun saveEvidence(mark: VisionMark, f: FrameInput, at: ImagePoint): String? {
        val path = runCatching {
            val p = VisionEngine.toBuffer(at, f.width, f.height, f.rotationDegrees)
            val bmp = crop(f.luma, f.width, f.height, p.x, p.y, f.rotationDegrees)
            evidenceDir.mkdirs()
            val file = File(evidenceDir, "${mark.kind.name.lowercase()}_${mark.seenAt}_${mark.id}.png")
            file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            file.absolutePath
        }.getOrNull()
        onMark(mark.copy(imagePath = path))
        return path
    }

    fun close() {
        closed = true
        spotWatcher?.close()
        blinker?.stop()
        executor.execute {
            ir.release()
            lens.release()
        }
        executor.shutdown()
    }

    companion object {
        /** Grayscale crop around a point with a yellow ring, rotated upright. */
        fun crop(luma: ByteArray, w: Int, h: Int, cx: Float, cy: Float, rotation: Int): Bitmap {
            val cw = min(w, 240)
            val ch = min(h, 180)
            val x0 = (cx - cw / 2f).toInt().coerceIn(0, w - cw)
            val y0 = (cy - ch / 2f).toInt().coerceIn(0, h - ch)
            val pixels = IntArray(cw * ch) { i ->
                val v = luma[(y0 + i / cw) * w + x0 + i % cw].toInt() and 0xFF
                (0xFF shl 24) or (v shl 16) or (v shl 8) or v
            }
            val bmp = Bitmap.createBitmap(pixels, cw, ch, Bitmap.Config.ARGB_8888).copy(Bitmap.Config.ARGB_8888, true)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
                color = 0xFFF0B41C.toInt()
            }
            Canvas(bmp).drawCircle(cx - x0, cy - y0, 16f, paint)
            if (rotation % 360 == 0) return bmp
            val m = Matrix().apply { postRotate(rotation.toFloat()) }
            return Bitmap.createBitmap(bmp, 0, 0, cw, ch, m, true)
        }
    }
}
