package app.eyeshine.vision

import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfDouble
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.max
import kotlin.math.min

/**
 * Finds small, bright points in a grayscale frame (OpenCV): threshold relative to the
 * frame's own brightness, connected components, then keep only blobs that are small,
 * roughly round and much brighter than the area right around them. Lamps, windows and
 * screens are too big; edges and reflections along lines are too elongated.
 */
class BlobDetector {

    enum class Mode { IR, LENS }

    data class Blob(val x: Float, val y: Float, val area: Int, val peak: Int, val contrast: Float)

    data class Stats(val mean: Double, val std: Double, val tooNoisy: Boolean)

    /** Brightest value within [r] pixels of ([x], [y]) in the last frame [detect] read, or -1 off the frame. */
    fun maxNear(x: Int, y: Int, r: Int): Int {
        if (blur.empty()) return -1
        val x0 = max(0, x - r)
        val y0 = max(0, y - r)
        val x1 = min(width, x + r + 1)
        val y1 = min(height, y + r + 1)
        if (x0 >= x1 || y0 >= y1) return -1
        val win = blur.submat(y0, y1, x0, x1)
        val v = Core.minMaxLoc(win).maxVal.toInt()
        win.release()
        return v
    }

    private var width = 0
    private var height = 0
    private var src = Mat()
    private val blur = Mat()
    private val mask = Mat()
    private val labels = Mat()
    private val stats = Mat()
    private val centroids = Mat()
    private val mean = MatOfDouble()
    private val std = MatOfDouble()

    fun detect(luma: ByteArray, w: Int, h: Int, mode: Mode, maxBlobs: Int = 16): Pair<List<Blob>, Stats> {
        if (w != width || h != height) {
            src.release()
            src = Mat(h, w, CvType.CV_8UC1)
            width = w
            height = h
        }
        src.put(0, 0, luma)
        Imgproc.GaussianBlur(src, blur, Size(3.0, 3.0), 0.0)
        Core.meanStdDev(blur, mean, std)
        val m = mean.toArray().firstOrNull() ?: 0.0
        val s = std.toArray().firstOrNull() ?: 0.0
        val threshold = when (mode) {
            Mode.IR -> (m + 5 * s).coerceIn(100.0, 235.0)
            Mode.LENS -> (m + 6 * s).coerceIn(160.0, 245.0)
        }
        val minContrast = if (mode == Mode.IR) 45.0 else 60.0
        Imgproc.threshold(blur, mask, threshold, 255.0, Imgproc.THRESH_BINARY)
        val n = Imgproc.connectedComponentsWithStats(mask, labels, stats, centroids, 8, CvType.CV_32S)
        if (n - 1 > 400) return emptyList<Blob>() to Stats(m, s, tooNoisy = true)

        val maxArea = max(24, (w * h * 0.0015).toInt())
        val st = IntArray(n * 5)
        if (n > 0) stats.get(0, 0, st)
        val ce = DoubleArray(n * 2)
        if (n > 0) centroids.get(0, 0, ce)

        val blobs = ArrayList<Blob>()
        for (i in 1 until n) {
            val left = st[i * 5 + Imgproc.CC_STAT_LEFT]
            val top = st[i * 5 + Imgproc.CC_STAT_TOP]
            val bw = st[i * 5 + Imgproc.CC_STAT_WIDTH]
            val bh = st[i * 5 + Imgproc.CC_STAT_HEIGHT]
            val area = st[i * 5 + Imgproc.CC_STAT_AREA]
            if (area < 1 || area > maxArea) continue
            if (area > 6 && max(bw, bh) > 4 * max(1, min(bw, bh))) continue

            val pad = max(4, max(bw, bh))
            val x0 = max(0, left - pad)
            val y0 = max(0, top - pad)
            val x1 = min(w, left + bw + pad)
            val y1 = min(h, top + bh + pad)
            val ring = blur.submat(y0, y1, x0, x1)
            val inner = blur.submat(top, top + bh, left, left + bw)
            val ringSum = Core.sumElems(ring).`val`[0]
            val innerSum = Core.sumElems(inner).`val`[0]
            val peak = Core.minMaxLoc(inner).maxVal
            ring.release()
            inner.release()
            val ringCount = (x1 - x0) * (y1 - y0) - bw * bh
            val background = if (ringCount > 0) (ringSum - innerSum) / ringCount else m
            val contrast = peak - background
            if (contrast < minContrast) continue
            blobs += Blob(ce[i * 2].toFloat(), ce[i * 2 + 1].toFloat(), area, peak.toInt(), contrast.toFloat())
        }
        return blobs.sortedByDescending { it.contrast }.take(maxBlobs) to Stats(m, s, tooNoisy = false)
    }

    fun release() {
        listOf(src, blur, mask, labels, stats, centroids, mean, std).forEach { it.release() }
    }
}
