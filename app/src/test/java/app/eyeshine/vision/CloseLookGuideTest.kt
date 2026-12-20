package app.eyeshine.vision

import app.eyeshine.vision.CloseLookGuide.Event
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class CloseLookGuideTest {

    /** Ticks every 100 ms for [ms], like the camera screen does. */
    private fun hold(g: CloseLookGuide, ms: Long, axis: Vec3?, turnDps: Float = 0f): List<Event> {
        val events = mutableListOf<Event>()
        var t = 0L
        while (t < ms) {
            g.tick(100, turnDps, axis)?.let { events += it }
            t += 100
        }
        return events
    }

    /** A level direction at [azDeg] from north. */
    private fun dir(azDeg: Double): Vec3 {
        val a = Math.toRadians(azDeg)
        return Vec3(sin(a).toFloat(), cos(a).toFloat(), 0f)
    }

    @Test
    fun `without a rotation sensor three timed holds check a spot`() {
        val g = CloseLookGuide(listOf("Clock", "Mirror"))
        assertEquals(listOf(Event.ANGLE_DONE, Event.ANGLE_DONE, Event.SPOT_DONE), hold(g, 9_000, axis = null))
        assertEquals(1, g.current)
        assertEquals(1, g.checked)
    }

    @Test
    fun `the next angle waits until the phone has really moved`() {
        val g = CloseLookGuide(listOf("Clock"))
        assertEquals(listOf(Event.ANGLE_DONE), hold(g, 3_000, dir(0.0)))
        // Barely turned: the user hasn't stepped to the side yet.
        assertTrue(hold(g, 5_000, dir(3.0)).isEmpty())
        assertTrue(g.view().needsMove)
        assertEquals(listOf(Event.ANGLE_DONE), hold(g, 3_000, dir(25.0)))
        assertEquals(listOf(Event.ALL_DONE), hold(g, 3_000, dir(-25.0)))
        assertTrue(g.allDone)
        assertEquals(1, g.checked)
    }

    @Test
    fun `turning fast doesn't count as holding`() {
        val g = CloseLookGuide(listOf("Clock"))
        assertTrue(hold(g, 5_000, axis = null, turnDps = 60f).isEmpty())
        assertEquals(0, g.view().angle)
    }

    @Test
    fun `skipping moves on, and skipping the last spot ends the look`() {
        val g = CloseLookGuide(listOf("A", "B"))
        assertNull(g.skip())
        assertEquals(1, g.current)
        assertEquals(Event.ALL_DONE, g.skip())
        assertTrue(g.allDone)
        assertEquals(0, g.checked)
    }

    @Test
    fun `picking a skipped spot opens it again`() {
        val g = CloseLookGuide(listOf("A", "B"))
        g.skip()
        g.select(0)
        assertEquals(0, g.current)
        assertEquals(listOf(Event.ANGLE_DONE, Event.ANGLE_DONE), hold(g, 6_000, axis = null))
    }

    @Test
    fun `only the places ticked for this room are looked at`() {
        val g = CloseLookGuide(listOf("Smoke detector", "Clock", "Charger", "Mirror"))
        g.pick(setOf(1, 3))
        assertEquals(1, g.current)
        assertEquals(2, g.view().count)
        assertEquals(1, g.view().position)
        assertEquals(listOf(Event.ANGLE_DONE, Event.ANGLE_DONE, Event.SPOT_DONE), hold(g, 9_000, axis = null))
        assertEquals(3, g.current)
        assertEquals(2, g.view().position)
        assertEquals(listOf(Event.ANGLE_DONE, Event.ANGLE_DONE, Event.ALL_DONE), hold(g, 9_000, axis = null))
        assertTrue(g.allDone)
        assertEquals(2, g.checked)
    }

    @Test
    fun `the close look can start at the place that was tapped`() {
        val g = CloseLookGuide(listOf("A", "B", "C"))
        g.pick(setOf(0, 2), first = 2)
        assertEquals(2, g.current)
        assertEquals(1, g.view().position)
    }

    @Test
    fun `tapping a place that wasn't ticked adds it`() {
        val g = CloseLookGuide(listOf("A", "B", "C"))
        g.pick(setOf(0))
        g.select(2)
        assertTrue(g.isPicked(2))
        assertEquals(2, g.pickedCount)
    }
}
