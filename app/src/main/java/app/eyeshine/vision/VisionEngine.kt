package app.eyeshine.vision

import app.eyeshine.model.VisionKind
import app.eyeshine.model.VisionMark
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max

enum class TorchPhase { NONE, ON, OFF, TRANSITION }

/** One camera frame, already reduced to its luminance plane. */
class FrameInput(
    val luma: ByteArray,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int,
    val nanos: Long,
    /** Device rotation matrix at capture time; null if the phone has no rotation sensor. */
    val rotation: FloatArray?,
    /** Focal length in pixels for this buffer at zoom 1. */
    val focalPx: Float,
    val zoom: Float,
    val front: Boolean,
    val torchPhase: TorchPhase,
    val torchCycle: Int,
)

/** What the overlay draws, in upright image coordinates. */
data class VisionOverlay(
    val imageWidth: Int,
    val imageHeight: Int,
    val candidates: List<ImagePoint>,
    val marks: List<ImagePoint>,
    val tooBright: Boolean,
    val torchOn: Boolean,
)

/**
 * Turns frames into marks.
 *
 * IR: a small light point that stays in view in the dark for over a second.
 * LENS: a glint that is bright only while the torch is on (dark in the torch-off
 * frames), seen across several blink cycles, and fixed in the room as the phone moves.
 *
 * Points are tracked as world directions (from the rotation sensor), so a point stays
 * the same point while the user pans, and each mark can be pointed at again later.
 */
class VisionEngine(
    val kind: VisionKind,
    private val onMark: (VisionMark, FrameInput, ImagePoint) -> String?,
) {
    private class Track(val id: Int, var dir: Vec3, val startNs: Long, val startAxis: Vec3) {
        var lastSeenNs = startNs
        var hits = 1
        var visible = 1
        var peak = 0
        var area = 0
        val onCycles = HashSet<Int>()
        var offChecks = 0
        var offHits = 0
        var lastOffCheckCycle = -1
        var lastOffHitCycle = -1
        var maxMoveDeg = 0f
        var confirmed = false
    }

    private val detector = BlobDetector()
    private val tracks = ArrayList<Track>()
    private val marks = ArrayList<Pair<VisionMark, Vec3>>()
    private var nextId = 1

    private val _overlay = MutableStateFlow<VisionOverlay?>(null)
    val overlay: StateFlow<VisionOverlay?> = _overlay.asStateFlow()

    val markCount: Int get() = synchronized(marks) { marks.size }

    fun markDirections(): List<Vec3> = synchronized(marks) { marks.map { it.second } }

    fun process(f: FrameInput) {
        val upright = f.rotationDegrees % 180 != 0
        val uw = if (upright) f.height else f.width
        val uh = if (upright) f.width else f.height
        val cx = uw / 2f
        val cy = uh / 2f
        val focal = f.focalPx * f.zoom
        val r = f.rotation ?: Directions.IDENTITY
        val axis = Directions.cameraAxis(r, f.front)
        val matchDeg = max(0.8f, 2.5f / f.zoom)

        val skip = kind == VisionKind.LENS && (f.torchPhase == TorchPhase.TRANSITION || f.torchPhase == TorchPhase.NONE)
        val mode = if (kind == VisionKind.IR) BlobDetector.Mode.IR else BlobDetector.Mode.LENS
        val (found, stats) = if (skip) emptyList<BlobDetector.Blob>() to null else detector.detect(f.luma, f.width, f.height, mode)
        // With the lights on, every shiny edge looks like a small light. Nothing counts until it is dark.
        val lit = kind == VisionKind.IR && (stats?.mean ?: 0.0) > LIT_MEAN
        val blobs = if (lit) emptyList() else found
        if (lit) tracks.clear()
        val points = blobs.map { toUpright(it.x, it.y, f.width, f.height, f.rotationDegrees) }
        val dirs = points.map { Directions.ray(r, it, cx, cy, focal, f.front) }

        when {
            skip -> Unit
            kind == VisionKind.IR -> trackIr(f, blobs, dirs, matchDeg, r, cx, cy, focal, uw, uh, axis, points)
            f.torchPhase == TorchPhase.ON -> trackLensOn(f, blobs, dirs, matchDeg, axis)
            f.torchPhase == TorchPhase.OFF -> checkLensOff(f, dirs, matchDeg, r, cx, cy, focal, uw, uh)
        }
        if (kind == VisionKind.LENS && f.torchPhase == TorchPhase.ON) confirmLens(f, r, cx, cy, focal)

        val markPoints = synchronized(marks) {
            marks.mapNotNull { Directions.project(r, it.second, cx, cy, focal, f.front) }
                .filter { it.x in 0f..uw.toFloat() && it.y in 0f..uh.toFloat() }
        }
        if (!skip) {
            _overlay.value = VisionOverlay(
                imageWidth = uw,
                imageHeight = uh,
                candidates = points,
                marks = markPoints,
                tooBright = lit,
                torchOn = f.torchPhase == TorchPhase.ON,
            )
        } else {
            _overlay.value = _overlay.value?.copy(marks = markPoints)
        }
    }

    private fun associate(dirs: List<Vec3>, blobs: List<BlobDetector.Blob>, f: FrameInput, matchDeg: Float, axis: Vec3, onMatch: (Track, Int) -> Unit) {
        val used = HashSet<Track>()
        dirs.forEachIndexed { i, d ->
            val best = tracks.filter { it !in used }.minByOrNull { Directions.angleDeg(it.dir, d) }
            if (best != null && Directions.angleDeg(best.dir, d) <= matchDeg) {
                used += best
                best.dir = (best.dir * 0.7f + d * 0.3f).normalized()
                best.lastSeenNs = f.nanos
                best.hits++
                best.peak = max(best.peak, blobs[i].peak)
                best.area = max(best.area, blobs[i].area)
                best.maxMoveDeg = max(best.maxMoveDeg, Directions.angleDeg(best.startAxis, axis))
                onMatch(best, i)
            } else if (tracks.size < 48) {
                val t = Track(nextId++, d, f.nanos, axis).apply {
                    peak = blobs[i].peak
                    area = blobs[i].area
                }
                tracks += t
                used += t
                onMatch(t, i)
            }
        }
    }

    private fun trackIr(
        f: FrameInput, blobs: List<BlobDetector.Blob>, dirs: List<Vec3>, matchDeg: Float,
        r: FloatArray, cx: Float, cy: Float, focal: Float, uw: Int, uh: Int, axis: Vec3, points: List<ImagePoint>,
    ) {
        val matched = HashSet<Track>()
        associate(dirs, blobs, f, matchDeg, axis) { t, _ -> matched += t }
        for (t in tracks) {
            if (t in matched) {
                t.visible++
            } else if (inFrame(r, t.dir, cx, cy, focal, uw, uh, f.front)) {
                t.visible++
            }
        }
        tracks.removeAll { f.nanos - it.lastSeenNs > 600_000_000L }
        for (t in tracks) {
            if (t.confirmed) continue
            val ageS = (f.nanos - t.startNs) / 1e9f
            if (ageS >= 1.2f && t.hits >= 8 && t.hits >= 0.6f * t.visible) {
                t.confirmed = true
                val idx = dirs.indexOfFirst { Directions.angleDeg(it, t.dir) <= matchDeg }
                emit(t, f, ageS, if (idx >= 0) points[idx] else null)
            }
        }
    }

    private fun trackLensOn(f: FrameInput, blobs: List<BlobDetector.Blob>, dirs: List<Vec3>, matchDeg: Float, axis: Vec3) {
        associate(dirs, blobs, f, matchDeg, axis) { t, _ -> t.onCycles += f.torchCycle }
        // A glint that keeps disappearing in torch-off frames is a reflection; one that
        // stays bright with the torch off is a light source and is dropped.
        tracks.removeAll {
            f.nanos - it.lastSeenNs > 2_000_000_000L || (it.offChecks >= 3 && it.offHits > it.offChecks / 2)
        }
    }

    private fun checkLensOff(f: FrameInput, dirs: List<Vec3>, matchDeg: Float, r: FloatArray, cx: Float, cy: Float, focal: Float, uw: Int, uh: Int) {
        // One verdict per blink cycle and track: was it still bright with the torch off?
        for (t in tracks) {
            if (!inFrame(r, t.dir, cx, cy, focal, uw, uh, f.front)) continue
            if (t.lastOffCheckCycle != f.torchCycle) {
                t.lastOffCheckCycle = f.torchCycle
                t.offChecks++
            }
            if (t.lastOffHitCycle != f.torchCycle && dirs.any { Directions.angleDeg(it, t.dir) <= matchDeg * 1.5f }) {
                t.lastOffHitCycle = f.torchCycle
                t.offHits++
            }
        }
    }

    private fun confirmLens(f: FrameInput, r: FloatArray, cx: Float, cy: Float, focal: Float) {
        val hasMotionSensor = f.rotation != null
        for (t in tracks) {
            if (t.confirmed) continue
            val ageS = (f.nanos - t.startNs) / 1e9f
            val cyclesNeeded = if (hasMotionSensor) 3 else 4
            val movedEnough = !hasMotionSensor || t.maxMoveDeg >= 1.5f
            if (ageS >= 1.0f && t.onCycles.size >= cyclesNeeded && t.offChecks >= 2 &&
                t.offHits * 3 <= t.offChecks && movedEnough
            ) {
                t.confirmed = true
                val p = Directions.project(r, t.dir, cx, cy, focal, f.front)
                emit(t, f, ageS, p)
            }
        }
    }

    private fun emit(t: Track, f: FrameInput, ageS: Float, at: ImagePoint?) {
        val duplicate = synchronized(marks) { marks.any { Directions.angleDeg(it.second, t.dir) < 3f } }
        if (duplicate) return
        val absolute = f.rotation != null
        val mark = VisionMark(
            id = t.id,
            kind = kind,
            azimuth = if (absolute) Directions.azimuth(t.dir) else null,
            elevation = if (absolute) Directions.elevation(t.dir) else null,
            seconds = ageS,
            peak = t.peak,
            area = t.area,
            seenAt = System.currentTimeMillis(),
        )
        val path = onMark(mark, f, at ?: ImagePoint(f.width / 2f, f.height / 2f))
        synchronized(marks) { marks += mark.copy(imagePath = path) to t.dir }
    }

    private fun inFrame(r: FloatArray, dir: Vec3, cx: Float, cy: Float, focal: Float, uw: Int, uh: Int, front: Boolean): Boolean {
        val p = Directions.project(r, dir, cx, cy, focal, front) ?: return false
        return p.x in 8f..(uw - 8f) && p.y in 8f..(uh - 8f)
    }

    fun release() = detector.release()

    companion object {
        private const val LIT_MEAN = 110.0

        /** Buffer coordinates to upright-image coordinates for a frame rotation. */
        fun toUpright(x: Float, y: Float, w: Int, h: Int, rotation: Int): ImagePoint = when ((rotation % 360 + 360) % 360) {
            90 -> ImagePoint(h - 1 - y, x)
            180 -> ImagePoint(w - 1 - x, h - 1 - y)
            270 -> ImagePoint(y, w - 1 - x)
            else -> ImagePoint(x, y)
        }

        /** Upright-image coordinates back to buffer coordinates. */
        fun toBuffer(p: ImagePoint, w: Int, h: Int, rotation: Int): ImagePoint = when ((rotation % 360 + 360) % 360) {
            90 -> ImagePoint(p.y, h - 1 - p.x)
            180 -> ImagePoint(w - 1 - p.x, h - 1 - p.y)
            270 -> ImagePoint(w - 1 - p.y, p.x)
            else -> p
        }
    }
}
