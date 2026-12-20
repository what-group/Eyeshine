package app.eyeshine.vision

import android.os.SystemClock
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Something the model sees, in upright camera-image coordinates. [spot] indexes R.array.spots, or
 * R.array.cameras_short when it's a [camera] in plain sight.
 */
data class SpotBox(
    val spot: Int,
    val score: Float,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val camera: Boolean = false,
) {
    fun contains(x: Float, y: Float): Boolean = x in left..right && y in top..bottom
}

data class SpotOverlay(val imageWidth: Int, val imageHeight: Int, val boxes: List<SpotBox>)

/**
 * Runs [SpotDetector] a few times a second on its own thread, so the lens check's frames
 * are never held up by it, and steadies the boxes between runs.
 */
class SpotWatcher(
    private val detector: SpotDetector,
    private val sink: MutableStateFlow<SpotOverlay?>,
    private val intervalMs: Long = 350,
) {
    private class Track(val spot: Int, val camera: Boolean, var box: FloatArray, var score: Float, var seenAt: Long, var hits: Int)

    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val busy = AtomicBoolean(false)
    private val size = detector.size
    private val input = ByteArray(size * size * 3)
    private val tracks = ArrayList<Track>()
    @Volatile private var lastStart = 0L
    @Volatile private var closed = false

    /**
     * Called on the camera's analyzer thread. Copies the frame only when a run is due and
     * the model is idle, so [image] can be closed as soon as this returns.
     */
    fun offer(image: ImageProxy) {
        val now = SystemClock.elapsedRealtime()
        if (closed || now - lastStart < intervalMs || !busy.compareAndSet(false, true)) return
        lastStart = now
        val rotation = image.imageInfo.rotationDegrees
        val sideways = rotation == 90 || rotation == 270
        val uprightW = if (sideways) image.height else image.width
        val uprightH = if (sideways) image.width else image.height
        val scale = try {
            uprightInput(image, rotation, size, input)
        } catch (t: Throwable) {
            busy.set(false)
            return
        }
        executor.execute {
            try {
                if (closed) return@execute
                publish(detector.detect(input, scale), uprightW, uprightH)
            } catch (_: Throwable) {
                // A failed run just leaves the last boxes until they expire.
            } finally {
                busy.set(false)
            }
        }
    }

    private fun publish(found: List<SpotDetector.Detection>, w: Int, h: Int) {
        val now = SystemClock.elapsedRealtime()
        for (d in found) {
            val cameraName = detector.config.cameras[d.classId]
            val camera = cameraName != null
            val spot = cameraName ?: detector.config.spots[d.classId] ?: continue
            val box = floatArrayOf(d.x, d.y, d.x + d.w, d.y + d.h)
            val match = tracks.filter { it.spot == spot && it.camera == camera }.maxByOrNull { iou(it.box, box) }?.takeIf { iou(it.box, box) > MATCH_IOU }
            if (match != null) {
                for (k in 0..3) match.box[k] += (box[k] - match.box[k]) * SMOOTHING
                match.score = max(match.score * 0.9f, d.score)
                match.seenAt = now
                match.hits++
            } else {
                tracks += Track(spot, camera, box, d.score, now, 1)
            }
        }
        tracks.removeAll { now - it.seenAt > HOLD_MS }
        // A box seen once with a middling score is often a false start: wait for a second sighting.
        val shown = tracks.filter { it.hits >= 2 || it.score >= SURE_SCORE }.map {
            SpotBox(it.spot, it.score, it.box[0].coerceAtLeast(0f), it.box[1].coerceAtLeast(0f), min(it.box[2], w.toFloat()), min(it.box[3], h.toFloat()), it.camera)
        }
        if (!closed) sink.value = SpotOverlay(w, h, shown)
    }

    fun close() {
        closed = true
        executor.shutdown()
        sink.value = null
    }

    companion object {
        private const val MATCH_IOU = 0.2f
        private const val SMOOTHING = 0.6f
        private const val HOLD_MS = 1_200L
        private const val SURE_SCORE = 0.6f

        private fun iou(a: FloatArray, b: FloatArray): Float {
            val inter = max(0f, min(a[2], b[2]) - max(a[0], b[0])) * max(0f, min(a[3], b[3]) - max(a[1], b[1]))
            val union = (a[2] - a[0]) * (a[3] - a[1]) + (b[2] - b[0]) * (b[3] - b[1]) - inter
            return if (union > 0f) inter / union else 0f
        }

        /**
         * Writes the YUV frame upright, scaled and in BGR into [out] ([size]×[size]×3), grey
         * beyond the picture, the way the model was trained. Rotation follows
         * [VisionEngine.toBuffer]. Returns the scale from the upright frame to [out].
         */
        fun uprightInput(image: ImageProxy, rotation: Int, size: Int, out: ByteArray): Float {
            val w = image.width
            val h = image.height
            val rot = (rotation % 360 + 360) % 360
            val uw = if (rot == 90 || rot == 270) h else w
            val uh = if (rot == 90 || rot == 270) w else h
            val scale = size.toFloat() / max(uw, uh)
            val ow = min(size, (uw * scale).roundToInt())
            val oh = min(size, (uh * scale).roundToInt())
            out.fill(GREY)
            val yPlane = image.planes[0]
            val uPlane = image.planes[1]
            val vPlane = image.planes[2]
            val yBuf = yPlane.buffer
            val uBuf = uPlane.buffer
            val vBuf = vPlane.buffer
            val yRow = yPlane.rowStride
            val yPix = yPlane.pixelStride
            val uRow = uPlane.rowStride
            val uPix = uPlane.pixelStride
            val vRow = vPlane.rowStride
            val vPix = vPlane.pixelStride
            for (oy in 0 until oh) {
                val uy = ((oy + 0.5f) / scale).toInt().coerceIn(0, uh - 1)
                for (ox in 0 until ow) {
                    val ux = ((ox + 0.5f) / scale).toInt().coerceIn(0, uw - 1)
                    val sx: Int
                    val sy: Int
                    when (rot) {
                        90 -> { sx = uy; sy = h - 1 - ux }
                        180 -> { sx = w - 1 - ux; sy = h - 1 - uy }
                        270 -> { sx = w - 1 - uy; sy = ux }
                        else -> { sx = ux; sy = uy }
                    }
                    val y = yBuf.get(sy * yRow + sx * yPix).toInt() and 0xFF
                    val u = (uBuf.get((sy shr 1) * uRow + (sx shr 1) * uPix).toInt() and 0xFF) - 128
                    val v = (vBuf.get((sy shr 1) * vRow + (sx shr 1) * vPix).toInt() and 0xFF) - 128
                    val o = (oy * size + ox) * 3
                    out[o] = clamp(y + 1.772f * u)
                    out[o + 1] = clamp(y - 0.344136f * u - 0.714136f * v)
                    out[o + 2] = clamp(y + 1.402f * v)
                }
            }
            return scale
        }

        private const val GREY: Byte = 114

        private fun clamp(v: Float): Byte = v.roundToInt().coerceIn(0, 255).toByte()
    }
}
