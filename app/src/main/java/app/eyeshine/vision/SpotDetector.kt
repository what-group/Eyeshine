package app.eyeshine.vision

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfByte
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.dnn.Dnn
import org.opencv.dnn.Net
import org.opencv.imgproc.Imgproc
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Describes the hiding-spot model in assets/models. [spots] maps the model's class ids to
 * places in the close-look list (R.array.spots), so a model trained on more of those places
 * only needs a new .onnx file and a new map here.
 */
@Serializable
data class SpotModelConfig(
    val format: String = "yolox",
    val inputSize: Int = 416,
    val classes: Int = 80,
    val minScore: Float = 0.4f,
    val spots: Map<Int, Int> = emptyMap(),
)

/**
 * Finds objects where cameras are often hidden (clocks, TVs, plants, shelves…) with a small
 * YOLOX model run by OpenCV's DNN module, which the app already ships for the vision checks.
 *
 * The model only points at places worth a close look. It never makes a finding: the lens
 * and night-vision checks decide what is flagged.
 */
class SpotDetector(private val net: Net, val config: SpotModelConfig) {

    /** A box in the coordinates of the image before it was scaled into the model. */
    data class Detection(val classId: Int, val score: Float, val x: Float, val y: Float, val w: Float, val h: Float)

    val size: Int = config.inputSize

    private val gridX: FloatArray
    private val gridY: FloatArray
    private val stride: FloatArray

    init {
        val strides = intArrayOf(8, 16, 32)
        val count = strides.sumOf { (size / it) * (size / it) }
        gridX = FloatArray(count)
        gridY = FloatArray(count)
        stride = FloatArray(count)
        var i = 0
        for (s in strides) {
            val n = size / s
            for (y in 0 until n) for (x in 0 until n) {
                gridX[i] = x.toFloat()
                gridY[i] = y.toFloat()
                stride[i] = s.toFloat()
                i++
            }
        }
    }

    /**
     * Runs the model on [input], a [size]×[size] 8-bit BGR image holding the picture scaled
     * by [scale] at its top left (the rest grey). Returns boxes in the unscaled picture.
     */
    fun detect(input: Mat, scale: Float): List<Detection> = synchronized(this) {
        val blob = Dnn.blobFromImage(input, 1.0, Size(size.toDouble(), size.toDouble()), Scalar(0.0, 0.0, 0.0), false, false)
        try {
            net.setInput(blob)
            val out = net.forward()
            try {
                val data = FloatArray(out.total().toInt())
                out.reshape(1, 1).get(0, 0, data)
                decode(data, scale)
            } finally {
                out.release()
            }
        } finally {
            blob.release()
        }
    }

    /** Decodes YOLOX's raw output: per anchor, the box offsets, objectness, then class scores. */
    fun decode(data: FloatArray, scale: Float): List<Detection> {
        val step = 5 + config.classes
        val anchors = min(data.size / step, stride.size)
        val found = ArrayList<Detection>()
        for (i in 0 until anchors) {
            val o = i * step
            val objectness = data[o + 4]
            if (objectness < config.minScore) continue
            var best = 0
            var bestP = 0f
            for (c in 0 until config.classes) {
                val p = data[o + 5 + c]
                if (p > bestP) {
                    bestP = p
                    best = c
                }
            }
            val score = objectness * bestP
            if (score < config.minScore) continue
            val s = stride[i]
            val cx = (data[o] + gridX[i]) * s
            val cy = (data[o + 1] + gridY[i]) * s
            val w = exp(data[o + 2]) * s
            val h = exp(data[o + 3]) * s
            found += Detection(best, score, (cx - w / 2) / scale, (cy - h / 2) / scale, w / scale, h / scale)
        }
        return suppress(found)
    }

    companion object {
        private const val CONFIG = "models/hiding_spots.json"
        private const val MODEL = "models/hiding_spots.onnx"
        private const val OVERLAP = 0.45f

        private val json = Json { ignoreUnknownKeys = true }

        /** Null if the model is missing or OpenCV can't read it; the camera then works without it. */
        fun load(context: Context): SpotDetector? = runCatching {
            val config = json.decodeFromString<SpotModelConfig>(context.assets.open(CONFIG).bufferedReader().use { it.readText() })
            if (config.format != "yolox") return null
            val bytes = context.assets.open(MODEL).use { it.readBytes() }
            val net = Dnn.readNetFromONNX(MatOfByte(*bytes))
            if (net.empty()) null else SpotDetector(net, config)
        }.getOrNull()

        /** Scales any BGR picture into a [size]×[size] model input; returns it with the scale used. */
        fun letterbox(bgr: Mat, size: Int): Pair<Mat, Float> {
            val scale = size.toFloat() / max(bgr.cols(), bgr.rows())
            val w = min(size, (bgr.cols() * scale).roundToInt())
            val h = min(size, (bgr.rows() * scale).roundToInt())
            val out = Mat(size, size, CvType.CV_8UC3, Scalar(114.0, 114.0, 114.0))
            val resized = Mat()
            Imgproc.resize(bgr, resized, Size(w.toDouble(), h.toDouble()), 0.0, 0.0, Imgproc.INTER_LINEAR)
            resized.copyTo(out.submat(Rect(0, 0, w, h)))
            resized.release()
            return out to scale
        }

        /** Keeps the best box of each class where boxes of that class overlap. */
        fun suppress(found: List<Detection>): List<Detection> {
            val kept = ArrayList<Detection>()
            for (d in found.sortedByDescending { it.score }) {
                if (kept.none { it.classId == d.classId && iou(it, d) > OVERLAP }) kept += d
            }
            return kept
        }

        fun iou(a: Detection, b: Detection): Float {
            val x0 = max(a.x, b.x)
            val y0 = max(a.y, b.y)
            val x1 = min(a.x + a.w, b.x + b.w)
            val y1 = min(a.y + a.h, b.y + b.h)
            val inter = max(0f, x1 - x0) * max(0f, y1 - y0)
            val union = a.w * a.h + b.w * b.h - inter
            return if (union > 0f) inter / union else 0f
        }
    }
}
