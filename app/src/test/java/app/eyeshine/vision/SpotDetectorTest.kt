package app.eyeshine.vision

import org.junit.Assert.assertEquals
import org.junit.Test

class SpotDetectorTest {
    private val config = SpotModelConfig(inputSize = 400, classes = 2, minScore = 0.4f, spots = mapOf(1 to 3))

    @Test
    fun `boxes come back in the size of the original picture`() {
        val found = SpotDetector.decode(floatArrayOf(-5f, 2f), floatArrayOf(0.5f, 0.5f, 0.2f, 0.4f), config, scale = 0.5f)
        val box = found.single()
        assertEquals(1, box.classId)
        assertEquals(0.88f, box.score, 0.01f)
        assertEquals(listOf(320f, 240f, 160f, 320f), listOf(box.x, box.y, box.w, box.h))
    }

    @Test
    fun `weak guesses are dropped`() {
        assertEquals(0, SpotDetector.decode(floatArrayOf(-5f, -1f), floatArrayOf(0.5f, 0.5f, 0.2f, 0.4f), config, scale = 1f).size)
    }

    @Test
    fun `overlapping boxes of one class are merged`() {
        val boxes = floatArrayOf(0.5f, 0.5f, 0.2f, 0.4f, 0.51f, 0.5f, 0.2f, 0.4f)
        assertEquals(1, SpotDetector.decode(floatArrayOf(-5f, 2f, -5f, 1f), boxes, config, scale = 1f).size)
    }

    @Test
    fun `one object that looks like two kinds of camera gets one box`() {
        val boxes = floatArrayOf(0.5f, 0.5f, 0.2f, 0.4f, 0.51f, 0.5f, 0.2f, 0.4f)
        val logits = floatArrayOf(1f, -5f, -5f, 2f)
        assertEquals(2, SpotDetector.decode(logits, boxes, config, scale = 1f).size)
        val cameras = config.copy(cameras = mapOf(0 to 0, 1 to 1))
        assertEquals(1, SpotDetector.decode(logits, boxes, cameras, scale = 1f).single().classId)
    }
}
