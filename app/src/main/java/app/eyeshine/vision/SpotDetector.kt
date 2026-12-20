package app.eyeshine.vision

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * Describes the model in assets/models. [spots] maps its class ids to places in R.array.spots, and
 * [cameras] the ones that are a camera, or have one, to names in R.array.cameras_short.
 */
@Serializable
data class SpotModelConfig(
    val inputSize: Int,
    val classes: Int,
    val minScore: Float,
    val spots: Map<Int, Int>,
    val cameras: Map<Int, Int> = emptyMap(),
)

/**
 * Finds objects where cameras are often hidden, and cameras in plain sight, with a small D-FINE
 * model. It only points at them and never makes a finding: the lens and night checks do that.
 */
class SpotDetector(private val env: OrtEnvironment, private val session: OrtSession, val config: SpotModelConfig) {

    /** A box in the coordinates of the image before it was scaled into the model. */
    data class Detection(val classId: Int, val score: Float, val x: Float, val y: Float, val w: Float, val h: Float)

    val size: Int = config.inputSize
    private val pixels = ByteBuffer.allocateDirect(CHANNELS * size * size * Float.SIZE_BYTES).order(ByteOrder.nativeOrder()).asFloatBuffer()

    /** Runs the model on a [size]×[size] BGR picture that holds the frame scaled by [scale] at its top left. */
    fun detect(bgr: ByteArray, scale: Float): List<Detection> = synchronized(this) {
        fill(bgr)
        OnnxTensor.createTensor(env, pixels, longArrayOf(1, CHANNELS.toLong(), size.toLong(), size.toLong())).use { input ->
            session.run(mapOf(INPUT to input)).use { decode(it.floats(LOGITS), it.floats(BOXES), config, scale) }
        }
    }

    private fun fill(bgr: ByteArray) {
        val plane = size * size
        for (i in 0 until plane) for (c in 0 until CHANNELS) {
            pixels.put(c * plane + i, (bgr[i * CHANNELS + 2 - c].toInt() and 0xFF) / 255f)
        }
    }

    private fun OrtSession.Result.floats(name: String): FloatArray {
        val buffer = (get(name).get() as OnnxTensor).floatBuffer
        return FloatArray(buffer.remaining()).also(buffer::get)
    }

    companion object {
        private const val CONFIG = "models/hiding_spots.json"
        private const val MODEL = "models/hiding_spots.onnx"
        private const val INPUT = "pixel_values"
        private const val LOGITS = "logits"
        private const val BOXES = "pred_boxes"
        private const val CHANNELS = 3
        private const val THREADS = 2
        private const val OVERLAP = 0.45f

        private val json = Json { ignoreUnknownKeys = true }

        /** Null if the model can't be loaded; the camera then works without it. */
        fun load(context: Context): SpotDetector? = runCatching {
            val config = json.decodeFromString<SpotModelConfig>(context.assets.open(CONFIG).bufferedReader().use { it.readText() })
            val env = OrtEnvironment.getEnvironment()
            SpotDetector(env, env.createSession(context.assets.open(MODEL).use { it.readBytes() }, options()), config)
        }.getOrNull()

        private fun options() = OrtSession.SessionOptions().apply {
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.BASIC_OPT)
            setIntraOpNumThreads(THREADS)
        }

        /** Turns the model's class scores and centre-based boxes into boxes in the unscaled picture. */
        fun decode(logits: FloatArray, boxes: FloatArray, config: SpotModelConfig, scale: Float): List<Detection> {
            val floor = ln(config.minScore / (1 - config.minScore))
            val found = (0 until logits.size / config.classes).mapNotNull { row ->
                val best = (0 until config.classes).maxBy { logits[row * config.classes + it] }
                val logit = logits[row * config.classes + best]
                if (logit < floor) null else boxAt(boxes, row, best, 1 / (1 + exp(-logit)), config.inputSize / scale)
            }
            return suppress(found, config.cameras.keys)
        }

        private fun boxAt(boxes: FloatArray, row: Int, classId: Int, score: Float, side: Float): Detection {
            val (cx, cy, w, h) = boxes.slice(row * 4 until row * 4 + 4).map { it * side }
            return Detection(classId, score, cx - w / 2, cy - h / 2, w, h)
        }

        /** Keeps the best box of each class where boxes of that class overlap. One object can look like two kinds of [cameras], so those count as one class. */
        private fun suppress(found: List<Detection>, cameras: Set<Int>): List<Detection> {
            fun same(a: Detection, b: Detection) = a.classId == b.classId || (a.classId in cameras && b.classId in cameras)
            val kept = ArrayList<Detection>()
            for (d in found.sortedByDescending { it.score }) {
                if (kept.none { same(it, d) && iou(it, d) > OVERLAP }) kept += d
            }
            return kept
        }

        private fun iou(a: Detection, b: Detection): Float {
            val inter = max(0f, min(a.x + a.w, b.x + b.w) - max(a.x, b.x)) * max(0f, min(a.y + a.h, b.y + b.h) - max(a.y, b.y))
            val union = a.w * a.h + b.w * b.h - inter
            return if (union > 0f) inter / union else 0f
        }
    }
}
