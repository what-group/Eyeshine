package app.eyeshine.vision

import app.eyeshine.radio.ScanBudget
import app.eyeshine.sensors.CoverageMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class GeometryAndBudgetTest {

    /** Rotation about the world Z axis (yaw) followed by tilt about X, row-major. */
    private fun rotation(yawDeg: Double, pitchDeg: Double): FloatArray {
        val y = Math.toRadians(yawDeg)
        val p = Math.toRadians(pitchDeg)
        val rz = arrayOf(doubleArrayOf(cos(y), -sin(y), 0.0), doubleArrayOf(sin(y), cos(y), 0.0), doubleArrayOf(0.0, 0.0, 1.0))
        val rx = arrayOf(doubleArrayOf(1.0, 0.0, 0.0), doubleArrayOf(0.0, cos(p), -sin(p)), doubleArrayOf(0.0, sin(p), cos(p)))
        val m = FloatArray(9)
        for (i in 0..2) for (j in 0..2) m[i * 3 + j] = (0..2).sumOf { rz[i][it] * rx[it][j] }.toFloat()
        return m
    }

    @Test
    fun `phone upright facing north looks north`() {
        // Device held upright in portrait: device -Z (back camera) points to world +Y (north).
        val r = rotation(0.0, 90.0)
        val axis = Directions.cameraAxis(r, front = false)
        assertEquals(0f, Directions.elevation(axis), 0.5f)
        val az = Directions.azimuth(axis)
        assertTrue("azimuth $az", az < 0.5f || az > 359.5f)
    }

    @Test
    fun `ray and project are inverses for both cameras`() {
        val r = rotation(37.0, 70.0)
        for (front in listOf(false, true)) {
            val p = ImagePoint(410f, 120f)
            val dir = Directions.ray(r, p, 240f, 320f, 500f, front)
            val back = Directions.project(r, dir, 240f, 320f, 500f, front)
            assertNotNull(back)
            assertEquals(p.x, back!!.x, 0.05f)
            assertEquals(p.y, back.y, 0.05f)
        }
    }

    @Test
    fun `buffer and upright coordinates round trip`() {
        for (rot in listOf(0, 90, 180, 270)) {
            val up = VisionEngine.toUpright(100f, 50f, 640, 480, rot)
            val buf = VisionEngine.toBuffer(up, 640, 480, rot)
            assertEquals(100f, buf.x, 0.01f)
            assertEquals(50f, buf.y, 0.01f)
        }
    }

    @Test
    fun `compass points`() {
        assertEquals("N", Directions.compassPoint(2f))
        assertEquals("E", Directions.compassPoint(91f))
        assertEquals("NW", Directions.compassPoint(320f))
    }

    @Test
    fun `scan budget allows four scans in two minutes`() {
        var now = 0L
        val b = ScanBudget({ now })
        repeat(4) { assertTrue(b.canScan()); b.record(); now += 1_000 }
        assertFalse(b.canScan())
        assertEquals(120_000L, b.nextAllowedAt())
        assertEquals(116_000L, b.waitForMs(1))
        now = 121_000
        assertTrue(b.canScan())
        assertEquals(2, b.remaining())
    }

    @Test
    fun `throttled scan fills the budget`() {
        var now = 5_000L
        val b = ScanBudget({ now })
        b.markThrottled()
        assertFalse(b.canScan())
        now += 120_001
        assertTrue(b.canScan())
    }

    @Test
    fun `coverage slices need dwell time`() {
        val c = CoverageMap(dwellNeededMs = 600)
        repeat(5) { c.add(5f, 100) }
        assertFalse(c.covered()[0])
        repeat(2) { c.add(8f, 100) }
        assertTrue(c.covered()[0])
        c.add(355f, 700)
        assertFalse(c.covered()[35]) // one sample is capped at 250 ms
        assertEquals(1f / 36f, c.fraction(), 0.001f)
    }
}
