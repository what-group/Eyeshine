package app.eyeshine.vision

import kotlin.math.max
import kotlin.math.min

/** One kind of place, or of camera in plain sight, that the model sees, as the screen shows it. */
data class SpotGroup(
    val spot: Int,
    /** The boxes drawn for this place: its most confident few. */
    val boxes: List<SpotBox>,
    /** How many of this place the model sees, drawn or not. */
    val count: Int,
    val camera: Boolean = false,
) {
    /** Where the label goes: the biggest box. */
    val anchor: SpotBox get() = boxes.maxBy { it.area }
}

val SpotBox.area: Float get() = max(0f, right - left) * max(0f, bottom - top)

/**
 * Groups the model's boxes by place, so six lamps read "Lamp ×6" once instead of six labels
 * on top of each other.
 */
object SpotGroups {
    /**
     * Boxes of one place that mostly cover each other are one object seen twice, and merge.
     * Places come in order of their most confident box; [maxPlaces] of them are kept, each with
     * at most [maxBoxes] boxes drawn. Cameras in plain sight come first and are never left out.
     */
    fun of(boxes: List<SpotBox>, maxPlaces: Int = 4, maxBoxes: Int = 3): List<SpotGroup> =
        grouped(boxes.filter { it.camera }, maxBoxes) + grouped(boxes.filterNot { it.camera }, maxBoxes).take(maxPlaces)

    private fun grouped(boxes: List<SpotBox>, maxBoxes: Int): List<SpotGroup> =
        boxes.groupBy { it.spot }
            .map { (spot, list) ->
                val merged = merge(list).sortedByDescending { it.score }
                SpotGroup(spot, merged.take(maxBoxes), merged.size, list.first().camera)
            }
            .sortedByDescending { g -> g.boxes.maxOf { it.score } }

    private fun merge(boxes: List<SpotBox>): List<SpotBox> {
        val out = ArrayList<SpotBox>()
        for (b in boxes.sortedByDescending { it.area }) {
            val i = out.indexOfFirst { covered(it, b) > SAME_OBJECT }
            if (i < 0) {
                out += b
            } else {
                val a = out[i]
                out[i] = SpotBox(a.spot, max(a.score, b.score), min(a.left, b.left), min(a.top, b.top), max(a.right, b.right), max(a.bottom, b.bottom), a.camera)
            }
        }
        return out
    }

    /** How much of the smaller box the other one covers, from 0 to 1. */
    private fun covered(a: SpotBox, b: SpotBox): Float {
        val inter = max(0f, min(a.right, b.right) - max(a.left, b.left)) * max(0f, min(a.bottom, b.bottom) - max(a.top, b.top))
        val smaller = min(a.area, b.area)
        return if (smaller > 0f) inter / smaller else 0f
    }

    private const val SAME_OBJECT = 0.6f
}
