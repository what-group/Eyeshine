package app.eyeshine.vision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

/** Light levels from what auto-exposure settled on, measured on a Galaxy A14 5G (f/1.8), 20 December 2026. */
class ExposureTest {
    @Test
    fun `the lit café night mode marked lamps in reads as plenty of light`() {
        val brightest = Exposure(timeNs = 20_000_000, iso = 146, aeState = Exposure.AE_CONVERGED, aperture = 1.8f)
        val dimmest = Exposure(timeNs = 40_000_000, iso = 525, aeState = Exposure.AE_CONVERGED, aperture = 1.8f)
        assertEquals(6.8, brightest.ev100, 0.1)
        assertEquals(4.0, dimmest.ev100, 0.1)
    }

    @Test
    fun `a dark room is far below, where the exposure runs out`() {
        val dark = Exposure(timeNs = 66_666_667, iso = 3200, aeState = Exposure.AE_FLASH_REQUIRED, aperture = 1.8f)
        assertEquals(0.6, dark.ev100, 0.1)
        assertFalse(dark.settled)
        assertTrue(dark.converged)
    }

    @Test
    fun `the room's light reads the same whether exposure is automatic or set by hand`() {
        // Lit café: auto-exposure holds the picture near mid-grey…
        val auto = Exposure(timeNs = 20_000_000, iso = 400, aeState = Exposure.AE_CONVERGED, aperture = 1.8f)
        assertTrue(auto.sceneEv(105.0) > 4)
        // …while 1/1000 s at ISO 100, set by hand, leaves it almost black, yet the room is just as lit.
        val byHand = Exposure(timeNs = 1_000_000, iso = 100, aeState = null, aperture = 1.8f)
        assertTrue(byHand.sceneEv(14.0) > 4)
        // A dark room stays dark at the longest exposure, automatic or not.
        val longest = Exposure(timeNs = 100_000_000, iso = 3200, aeState = null, aperture = 1.8f)
        assertTrue(longest.sceneEv(20.0) < 0)
    }

    @Test
    fun `the same room reads the same on a lens that lets in less light`() {
        val wide = Exposure(timeNs = 10_000_000, iso = 400, aeState = Exposure.AE_CONVERGED, aperture = 1.8f)
        val narrow = Exposure(timeNs = 10_000_000, iso = (400 * (2.4 / 1.8) * (2.4 / 1.8)).roundToInt(), aeState = Exposure.AE_CONVERGED, aperture = 2.4f)
        assertEquals(wide.ev100, narrow.ev100, 0.05)
    }
}
