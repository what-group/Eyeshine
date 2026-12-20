package app.eyeshine.vision

import app.eyeshine.model.VisionKind
import app.eyeshine.model.VisionMark
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.tan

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
    /** What auto-exposure chose for this frame, when the camera reports it. */
    val exposure: Exposure? = null,
)

/** The camera's exposure for a frame, from its capture result. */
data class Exposure(val timeNs: Long, val iso: Int, val aeState: Int?, val aperture: Float = DEFAULT_APERTURE) {
    /**
     * How much light the scene has, as photographers count it (EV at ISO 100): the same on any
     * phone, whatever its lens and sensor. About 0 in a dark room, 5–7 in a lit one.
     */
    val ev100: Double get() = ln(100.0 * aperture * aperture / (timeNs / 1e9 * iso).coerceAtLeast(1e-9)) / ln(2.0)

    /**
     * The room's light level, from this exposure and how bright the picture came out: auto-exposure
     * holds the picture near mid-grey, so there it is about [ev100]; with exposure set by hand the
     * brightness says how far off mid-grey the room is. The picture's values follow light to about
     * the power 1/2.2, hence the factor.
     */
    fun sceneEv(meanLuma: Double): Double = ev100 + 2.2 * ln(meanLuma.coerceIn(4.0, 250.0) / MID_GREY) / ln(2.0)

    /** Auto-exposure has finished adjusting (converged or locked). */
    val settled: Boolean get() = aeState == AE_CONVERGED || aeState == AE_LOCKED

    /** Auto-exposure has finished searching: it found a good exposure, or the scene is too dark for one. */
    val converged: Boolean get() = aeState == AE_CONVERGED || aeState == AE_FLASH_REQUIRED

    companion object {
        // CaptureResult.CONTROL_AE_STATE values.
        const val AE_CONVERGED = 2
        const val AE_LOCKED = 3
        const val AE_FLASH_REQUIRED = 4

        /** Most phone main cameras are about f/1.8; used when the camera doesn't say. */
        const val DEFAULT_APERTURE = 1.8f

        /** Where auto-exposure puts an average room, on the 0–255 scale. */
        private const val MID_GREY = 118.0
    }
}

/** What the overlay draws, in upright image coordinates. */
data class VisionOverlay(
    val imageWidth: Int,
    val imageHeight: Int,
    val candidates: List<ImagePoint>,
    val marks: List<ImagePoint>,
    val tooBright: Boolean,
    val torchOn: Boolean,
    /** The lens check's picture has been washed out for a while: exposure needs metering again. */
    val washedOut: Boolean = false,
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

        /** Brightness in the last torch-on frame it was seen in. */
        var lastOnPeak = Int.MAX_VALUE
    }

    private val detector = BlobDetector()
    private val tracks = ArrayList<Track>()
    private val marks = ArrayList<Pair<VisionMark, Vec3>>()
    private var nextId = 1

    private val _overlay = MutableStateFlow<VisionOverlay?>(null)
    val overlay: StateFlow<VisionOverlay?> = _overlay.asStateFlow()

    val markCount: Int get() = synchronized(marks) { marks.size }

    fun markDirections(): List<Vec3> = synchronized(marks) { marks.map { it.second } }

    @Volatile private var forgetRequested = false
    private var washedStreak = 0

    /** Drops the points being followed (marks stay), from the next frame on. Call after the exposure changes. */
    fun forgetTracks() {
        forgetRequested = true
    }

    fun process(f: FrameInput) {
        if (forgetRequested) {
            forgetRequested = false
            tracks.clear()
            washedStreak = 0
        }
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
        // With the lights on, every lamp, window and shiny edge looks like a small light. Nothing
        // counts until it is dark.
        val lit = kind == VisionKind.IR && stats != null && lightsOn(stats.mean, f.exposure)
        // Exposure locked while the phone faced something dark, then turned to a lit room: the
        // picture is washed out and every bright patch looks like a glint. Those frames don't count.
        val washed = kind == VisionKind.LENS && f.torchPhase == TorchPhase.OFF && stats != null && stats.mean > WASHED_OUT_MEAN
        if (kind == VisionKind.LENS && f.torchPhase == TorchPhase.OFF && stats != null) washedStreak = if (washed) washedStreak + 1 else 0
        val washedOut = washedStreak >= WASHED_OUT_FRAMES
        if (washedOut) tracks.clear()
        val blobs = if (lit || washedOut) emptyList() else found
        if (lit) tracks.clear()
        val points = blobs.map { toUpright(it.x, it.y, f.width, f.height, f.rotationDegrees) }
        val dirs = points.map { Directions.ray(r, it, cx, cy, focal, f.front) }

        when {
            skip -> Unit
            kind == VisionKind.IR -> trackIr(f, blobs, dirs, matchDeg, r, cx, cy, focal, uw, uh, axis, points)
            f.torchPhase == TorchPhase.ON -> trackLensOn(f, blobs, dirs, matchDeg, axis)
            // A frame too busy to read says nothing about what went dark.
            f.torchPhase == TorchPhase.OFF -> if (stats?.tooNoisy != true && !washed) checkLensOff(f, dirs, matchDeg, r, cx, cy, focal, uw, uh)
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
                candidates = candidates(r, cx, cy, focal, uw, uh, f.front),
                marks = markPoints,
                tooBright = lit,
                torchOn = f.torchPhase == TorchPhase.ON,
                washedOut = washedOut,
            )
        } else {
            _overlay.value = _overlay.value?.copy(marks = markPoints)
        }
    }

    /**
     * The points still being weighed, for the screen: seen over a few torch blinks (at night, a
     * few frames) and not ruled out as a light. At most [MAX_CANDIDATES], so a bright room doesn't
     * fill the picture with rings that come and go every frame.
     */
    private fun candidates(r: FloatArray, cx: Float, cy: Float, focal: Float, uw: Int, uh: Int, front: Boolean): List<ImagePoint> =
        tracks.asSequence()
            .filter { !it.confirmed && promising(it) }
            .sortedByDescending { if (kind == VisionKind.LENS) it.onCycles.size else it.hits }
            .mapNotNull { t -> Directions.project(r, t.dir, cx, cy, focal, front)?.takeIf { it.x in 0f..uw.toFloat() && it.y in 0f..uh.toFloat() } }
            .take(MAX_CANDIDATES)
            .toList()

    private fun promising(t: Track): Boolean = when (kind) {
        VisionKind.LENS -> t.onCycles.size >= 2 && !(t.offChecks > 0 && t.offHits * 2 > t.offChecks)
        VisionKind.IR -> t.hits >= 4
    }

    private var litStreak = 0
    private var darkStreak = 0
    private var litState = false

    /**
     * True while the lights are on, held for a few frames so the message doesn't flicker. A
     * fixed long exposure makes a lit room bright. Auto-exposure brightens any room to mid-grey,
     * so the room's light level is worked out from the exposure instead, on phones that report it.
     */
    private fun lightsOn(mean: Double, exposure: Exposure?): Boolean {
        val now = mean > LIT_MEAN || (exposure != null && exposure.sceneEv(mean) > LIT_EV)
        if (now) {
            litStreak++
            darkStreak = 0
        } else {
            darkStreak++
            litStreak = 0
        }
        if (!litState && litStreak >= LIT_FRAMES) litState = true
        if (litState && darkStreak >= DARK_FRAMES) litState = false
        return litState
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
        associate(dirs, blobs, f, matchDeg, axis) { t, i ->
            t.onCycles += f.torchCycle
            t.lastOnPeak = blobs[i].peak
        }
        // A glint that keeps disappearing in torch-off frames is a reflection; one that
        // stays bright with the torch off is a light source and is dropped.
        tracks.removeAll {
            f.nanos - it.lastSeenNs > 2_000_000_000L || (it.offChecks >= 3 && it.offHits > it.offChecks / 2)
        }
    }

    private fun checkLensOff(f: FrameInput, dirs: List<Vec3>, matchDeg: Float, r: FloatArray, cx: Float, cy: Float, focal: Float, uw: Int, uh: Int) {
        // One verdict per blink cycle and track: was it still bright with the torch off? Its
        // brightness is read where it was, not looked for as a neat small point: with the torch
        // off a lamp or a bright window often stops passing the size and contrast tests, though
        // it is just as bright.
        val radius = (focal * tan(Math.toRadians(matchDeg.toDouble()))).toInt().coerceAtLeast(3)
        for (t in tracks) {
            val p = Directions.project(r, t.dir, cx, cy, focal, f.front) ?: continue
            if (p.x !in 8f..(uw - 8f) || p.y !in 8f..(uh - 8f)) continue
            if (t.lastOffCheckCycle != f.torchCycle) {
                t.lastOffCheckCycle = f.torchCycle
                t.offChecks++
            }
            val b = toBuffer(p, f.width, f.height, f.rotationDegrees)
            val offPeak = detector.maxNear(b.x.toInt(), b.y.toInt(), radius)
            val stillBright = offPeak >= t.lastOnPeak - LIT_DROP
            val near = dirs.any { Directions.angleDeg(it, t.dir) <= matchDeg * 1.5f }
            if (t.lastOffHitCycle != f.torchCycle && (near || stillBright)) {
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

        /**
         * Auto-exposure settling on more light than this means the lights are on. In a café lit by
         * lamps and dusk light, a Galaxy A14 5G settled at EV 4–6.8 while holding the picture at
         * mid-grey; in the dark its exposure runs out at about EV 0.6 (1/15 s, ISO 3200, f/1.8).
         */
        private const val LIT_EV = 2.0
        private const val LIT_FRAMES = 3
        private const val DARK_FRAMES = 10

        /**
         * A torch glint loses most of its brightness when the torch goes off; a lamp or a lit
         * window loses little. On a Galaxy A14 5G a spot that was marked as a lens read 253 with
         * the torch on and 254 with it off.
         */
        private const val LIT_DROP = 30

        /** Torch-off frames this bright on average are washed out (a well-exposed room averages about 100–130). */
        private const val WASHED_OUT_MEAN = 220.0
        private const val WASHED_OUT_FRAMES = 6

        private const val MAX_CANDIDATES = 5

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
