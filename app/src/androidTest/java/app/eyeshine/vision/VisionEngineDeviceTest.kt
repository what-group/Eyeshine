package app.eyeshine.vision

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.eyeshine.model.VisionKind
import app.eyeshine.model.VisionMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.OpenCVLoader
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Runs the OpenCV detector and the IR / lens rules on synthetic frames. OpenCV's native
 * library only exists on Android, so this is an instrumented test.
 */
@RunWith(AndroidJUnit4::class)
class VisionEngineDeviceTest {
    private val w = 640
    private val h = 480
    private val rotationDegrees = 90 // portrait phone, landscape sensor
    private val focal = 500f
    private val frameNs = 33_000_000L

    @Before
    fun loadOpenCv() {
        assertTrue(OpenCVLoader.initLocal())
    }

    /** Phone upright in portrait, turned [yawDeg] about the vertical axis. */
    private fun rotation(yawDeg: Double): FloatArray {
        val y = Math.toRadians(yawDeg)
        val p = Math.toRadians(90.0)
        val rz = arrayOf(doubleArrayOf(cos(y), -sin(y), 0.0), doubleArrayOf(sin(y), cos(y), 0.0), doubleArrayOf(0.0, 0.0, 1.0))
        val rx = arrayOf(doubleArrayOf(1.0, 0.0, 0.0), doubleArrayOf(0.0, cos(p), -sin(p)), doubleArrayOf(0.0, sin(p), cos(p)))
        val m = FloatArray(9)
        for (i in 0..2) for (j in 0..2) m[i * 3 + j] = (0..2).sumOf { rz[i][it] * rx[it][j] }.toFloat()
        return m
    }

    /** A dark frame with small bright points, plus an optional big bright patch (a lamp). */
    private fun frame(points: List<ImagePoint>, lamp: Boolean = false, level: Int = 14, value: Int = 250): ByteArray {
        val b = ByteArray(w * h) { level.toByte() }
        for (p in points) {
            val cx = p.x.roundToInt()
            val cy = p.y.roundToInt()
            for (dy in -1..1) for (dx in -1..1) {
                val x = cx + dx
                val y = cy + dy
                if (x in 0 until w && y in 0 until h) b[y * w + x] = value.toByte()
            }
        }
        if (lamp) for (y in 100 until 180) for (x in 100 until 180) b[y * w + x] = 250.toByte()
        return b
    }

    /** Buffer position of a world-fixed direction for a given phone rotation. */
    private fun bufferPoint(r: FloatArray, dir: Vec3): ImagePoint {
        val uw = h.toFloat()
        val uh = w.toFloat()
        val p = Directions.project(r, dir, uw / 2, uh / 2, focal, front = false)!!
        return VisionEngine.toBuffer(p, w, h, rotationDegrees)
    }

    private fun input(luma: ByteArray, i: Int, r: FloatArray?, phase: TorchPhase = TorchPhase.NONE, cycle: Int = 0, exposure: Exposure? = null) =
        FrameInput(luma, w, h, rotationDegrees, i * frameNs, r, focal, 1f, false, phase, cycle, exposure)

    private fun engine(kind: VisionKind, marks: MutableList<VisionMark>) =
        VisionEngine(kind) { m, _, _ -> marks += m; null }

    @Test
    fun detectorFindsASmallBrightPoint() {
        val (blobs, stats) = BlobDetector().detect(frame(listOf(ImagePoint(320f, 240f))), w, h, BlobDetector.Mode.IR)
        assertEquals(1, blobs.size)
        assertEquals(320f, blobs[0].x, 1f)
        assertEquals(240f, blobs[0].y, 1f)
        assertTrue(stats.mean < 20)
    }

    @Test
    fun steadyIrPointIsMarkedOnce() {
        val marks = mutableListOf<VisionMark>()
        val e = engine(VisionKind.IR, marks)
        val r = rotation(0.0)
        val f = frame(listOf(ImagePoint(300f, 200f)))
        repeat(80) { e.process(input(f, it, r)) }
        assertEquals(1, marks.size)
        assertEquals(VisionKind.IR, marks[0].kind)
    }

    @Test
    fun nothingIsMarkedWhileTheLightsAreOn() {
        val marks = mutableListOf<VisionMark>()
        val e = engine(VisionKind.IR, marks)
        val lit = frame(listOf(ImagePoint(300f, 200f), ImagePoint(100f, 90f)), level = 130)
        repeat(80) { e.process(input(lit, it, rotation(0.0))) }
        assertEquals(0, marks.size)
        assertTrue(e.overlay.value!!.tooBright)
    }

    /**
     * Auto-exposure holds a lit room at mid-grey (a Galaxy A14 5G averaged 100–109 in a café), so
     * the picture alone looks dark; the exposure it settled on shows the lights are on.
     */
    @Test
    fun nothingIsMarkedWhenAutoExposureShowsTheLightsAreOn() {
        val marks = mutableListOf<VisionMark>()
        val e = engine(VisionKind.IR, marks)
        val lit = frame(listOf(ImagePoint(300f, 200f), ImagePoint(100f, 90f)), level = 100)
        val cafe = Exposure(timeNs = 20_000_000, iso = 400, aeState = Exposure.AE_CONVERGED)
        repeat(80) { e.process(input(lit, it, rotation(0.0), exposure = cafe)) }
        assertEquals(0, marks.size)
        assertTrue(e.overlay.value!!.tooBright)
    }

    @Test
    fun aDarkRoomIsCheckedWhenAutoExposureRunsOut() {
        val marks = mutableListOf<VisionMark>()
        val e = engine(VisionKind.IR, marks)
        val f = frame(listOf(ImagePoint(300f, 200f)))
        val dark = Exposure(timeNs = 66_666_667, iso = 3200, aeState = Exposure.AE_FLASH_REQUIRED)
        repeat(80) { e.process(input(f, it, rotation(0.0), exposure = dark)) }
        assertEquals(1, marks.size)
        assertTrue(!e.overlay.value!!.tooBright)
    }

    @Test
    fun flickeringPointIsNotMarked() {
        val marks = mutableListOf<VisionMark>()
        val e = engine(VisionKind.IR, marks)
        val r = rotation(0.0)
        val on = frame(listOf(ImagePoint(300f, 200f)))
        val off = frame(emptyList())
        repeat(90) { e.process(input(if (it % 3 == 0) on else off, it, r)) }
        assertEquals(0, marks.size)
    }

    @Test
    fun lampIsTooBigToBeAMark() {
        val marks = mutableListOf<VisionMark>()
        val e = engine(VisionKind.IR, marks)
        val f = frame(emptyList(), lamp = true)
        repeat(80) { e.process(input(f, it, rotation(0.0))) }
        assertEquals(0, marks.size)
    }

    /** Blink cycles of 6 torch-on and 6 torch-off frames while the phone turns slowly. */
    private fun runLens(glintWhenOff: Boolean): List<VisionMark> =
        runLensScene(on = { frame(listOf(it)) }, off = { frame(if (glintWhenOff) listOf(it) else emptyList()) }).first

    /** The same blinking and turning; [on] and [off] draw a frame with the fixed spot at the given point. */
    private fun runLensScene(on: (ImagePoint) -> ByteArray, off: (ImagePoint) -> ByteArray): Pair<List<VisionMark>, VisionEngine> {
        val marks = mutableListOf<VisionMark>()
        val e = engine(VisionKind.LENS, marks)
        val target = Directions.fromAzEl(-2f, 3f) // fixed spot in the room
        var i = 0
        for (cycle in 1..7) {
            for (phase in listOf(TorchPhase.ON, TorchPhase.OFF)) {
                repeat(6) {
                    val r = rotation(i * 0.06) // ~4.5° over the test
                    val p = bufferPoint(r, target)
                    e.process(input(if (phase == TorchPhase.ON) on(p) else off(p), i, r, phase, cycle))
                    i++
                }
            }
        }
        return marks to e
    }

    @Test
    fun glintOnlyWithTheTorchIsMarkedAsALens() {
        val marks = runLens(glintWhenOff = false)
        assertEquals(1, marks.size)
        assertEquals(VisionKind.LENS, marks[0].kind)
        // The mark points back at the spot in the room.
        assertEquals(-2f + 360f, marks[0].azimuth!!, 1.5f)
    }

    @Test
    fun lightThatStaysOnWithTheTorchOffIsNotALens() {
        assertEquals(0, runLens(glintWhenOff = true).size)
    }

    /**
     * A lamp in a lit room that the torch makes a little brighter: with the torch off it is just as
     * bright, but no longer stands out enough to pass the contrast test. It must not count as gone.
     */
    @Test
    fun aLampThatDimsSlightlyWithTheTorchOffIsNotALens() {
        val (marks, _) = runLensScene(
            on = { frame(listOf(it), level = 190, value = 255) },
            off = { frame(listOf(it), level = 190, value = 245) },
        )
        assertEquals(0, marks.size)
    }

    @Test
    fun aGlintInALitRoomIsStillALens() {
        val (marks, _) = runLensScene(
            on = { frame(listOf(it), level = 150, value = 255) },
            off = { frame(emptyList(), level = 150) },
        )
        assertEquals(1, marks.size)
    }

    /** Exposure locked while facing something dark, then turned to a lit room. */
    @Test
    fun aWashedOutPictureMarksNothingAndAsksToMeterAgain() {
        val (marks, e) = runLensScene(
            on = { frame(listOf(it), level = 180, value = 255) },
            off = { frame(emptyList(), level = 240) },
        )
        assertEquals(0, marks.size)
        assertTrue(e.overlay.value!!.washedOut)
    }
}
