package app.eyeshine.vision

import org.junit.Assert.assertEquals
import org.junit.Test

class SpotGroupsTest {
    private val lamp = 5
    private val frame = 8

    private fun box(spot: Int, x: Float, score: Float = 0.5f, size: Float = 40f) = SpotBox(spot, score, x, 100f, x + size, 100f + size)

    @Test
    fun `six lamps across the ceiling are one place with a count`() {
        val lamps = (0 until 6).map { box(lamp, it * 60f, score = 0.4f + it * 0.05f) }
        val groups = SpotGroups.of(lamps + box(frame, 500f, score = 0.9f))
        assertEquals(listOf(frame, lamp), groups.map { it.spot })
        val lampGroup = groups.single { it.spot == lamp }
        assertEquals(6, lampGroup.count)
        // Only the most confident few are drawn.
        assertEquals(3, lampGroup.boxes.size)
        assertEquals(0.65f, lampGroup.boxes.first().score, 1e-4f)
    }

    @Test
    fun `the same lamp seen twice is one lamp`() {
        val big = box(lamp, 100f, size = 80f)
        val inside = box(lamp, 110f, size = 50f)
        val groups = SpotGroups.of(listOf(big, inside))
        assertEquals(1, groups.single().count)
        assertEquals(100f, groups.single().anchor.left, 1e-4f)
    }

    @Test
    fun `only the most confident places get a label`() {
        val boxes = (0 until 7).map { box(spot = it, x = it * 70f, score = 0.3f + it * 0.1f) }
        assertEquals(listOf(6, 5, 4, 3), SpotGroups.of(boxes).map { it.spot })
    }

    @Test
    fun `a camera in plain sight is never crowded out, or mixed with a place`() {
        val places = (0 until 6).map { box(spot = it, x = it * 70f, score = 0.9f) }
        val camera = box(spot = 0, x = 600f, score = 0.4f).copy(camera = true)
        val groups = SpotGroups.of(places + camera)
        assertEquals(5, groups.size)
        assertEquals(listOf(camera), groups.first().boxes)
        assertEquals(listOf(true, false, false, false, false), groups.map { it.camera })
    }
}
