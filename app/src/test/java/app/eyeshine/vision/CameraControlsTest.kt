package app.eyeshine.vision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraControlsTest {
    /** A Galaxy A14 5G's main camera: exposure compensation and focus, no manual ISO or shutter. */
    private val a14 = CameraAbilities(
        evSteps = -20..20, evStep = 0.1f, maxZoom = 10f, minFocusDiopters = 10f, manualFocus = true, tapFocus = true,
        manualSensor = false, isoRange = 25..3200, exposureRangeNs = 30_000L..100_000_000L, apertures = listOf(1.8f),
        slowestFps = 15..30,
    )

    /** A phone with full manual control. */
    private val pro = a14.copy(manualSensor = true, isoRange = 50..6400, exposureRangeNs = 10_000L..500_000_000L)

    @Test
    fun `night mode exposes as long as each phone allows`() {
        val auto = CapturePlan.of(night = true, abilities = a14, manual = ManualSettings(), aeLock = false, noiseReductionOff = true)
        assertNull(auto.iso)
        assertEquals(15..30, auto.fps)
        assertEquals(0.65f, auto.focusDiopters!!, 1e-3f)

        val manual = CapturePlan.of(night = true, abilities = pro, manual = ManualSettings(), aeLock = false, noiseReductionOff = true)
        assertEquals(3200, manual.iso)
        assertEquals(100_000_000L, manual.exposureNs)

        val front = CapturePlan.of(night = true, abilities = pro, manual = ManualSettings(), aeLock = false, noiseReductionOff = true, allowLongExposure = false)
        assertNull(front.iso)
    }

    @Test
    fun `the lens check meters, then locks, unless exposure is set by hand`() {
        val auto = CapturePlan.of(night = false, abilities = a14, manual = ManualSettings(), aeLock = true, noiseReductionOff = true)
        assertTrue(auto.aeLock)
        assertNull(auto.fps)
        assertNull(auto.focusDiopters)

        val byHand = CapturePlan.of(night = false, abilities = pro, manual = ManualSettings(iso = 400, exposureNs = 8_000_000L), aeLock = true, noiseReductionOff = true)
        assertFalse(byHand.aeLock)
        assertEquals(400, byHand.iso)
    }

    @Test
    fun `hand-picked values win over auto`() {
        val plan = CapturePlan.of(night = true, abilities = pro, manual = ManualSettings(evStep = -10, focusDiopters = 2f, iso = 800), aeLock = false, noiseReductionOff = false)
        assertEquals(-10, plan.evStep)
        assertEquals(2f, plan.focusDiopters!!, 1e-3f)
        assertEquals(800, plan.iso)
        // ISO set by hand turns the automatic long exposure off; the shutter keeps auto's last value.
        assertNull(plan.exposureNs)
    }

    @Test
    fun `each dial offers only what the camera can do`() {
        // ±2 EV in 0.1 steps: every 0.3 EV, plus both ends.
        assertEquals(listOf(-20, -18, -15, -12, -9, -6, -3, 0, 3, 6, 9, 12, 15, 18, 20), Dials.ev(a14))
        assertEquals(25, Dials.iso(a14).first())
        assertEquals(3200, Dials.iso(a14).last())
        assertEquals("1/8000", Dials.formatShutter(Dials.shutter(pro).first()))
        assertEquals("1/4", Dials.formatShutter(Dials.shutter(pro).last()))
        assertEquals(1f, Dials.zoom(a14).first())
        assertEquals(10f, Dials.zoom(a14).last())
        assertEquals("∞", Dials.formatFocus(Dials.focus(a14).first()))
        assertEquals("0.1 m", Dials.formatFocus(Dials.focus(a14).last()))
        assertFalse(a14.aperture)
    }

    @Test
    fun `values read the way photographers write them`() {
        assertEquals("+0.3", Dials.formatEv(3, a14))
        assertEquals("−1.0", Dials.formatEv(-10, a14))
        assertEquals("0", Dials.formatEv(0, a14))
        assertEquals("1.5 m", Dials.formatFocus(1 / 1.5f))
        assertEquals("2.0×", Dials.formatZoom(2f))
        assertEquals("f/1.8", Dials.formatAperture(1.8f))
    }
}
