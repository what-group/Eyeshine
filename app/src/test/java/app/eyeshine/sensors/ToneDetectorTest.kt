package app.eyeshine.sensors

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class ToneDetectorTest {
    private val rate = 48_000

    /** Feeds [seconds] of audio: noise, plus a sine of [hz] while [toneOn] says so. */
    private fun run(seconds: Float, hz: Double?, amplitude: Double = 0.01, toneOn: (Float) -> Boolean = { true }): ToneDetector {
        val d = ToneDetector(rate)
        val random = Random(7)
        val block = FloatArray(d.fftSize)
        var n = 0L
        val blocks = (seconds * rate / d.fftSize).toInt()
        repeat(blocks) {
            for (i in block.indices) {
                val t = n / rate.toDouble()
                val tone = if (hz != null && toneOn(t.toFloat())) amplitude * sin(2 * PI * hz * t) else 0.0
                block[i] = (tone + (random.nextDouble() - 0.5) * 0.002).toFloat()
                n++
            }
            d.process(block)
        }
        return d
    }

    @Test
    fun `a steady high tone is confirmed at its frequency`() {
        val d = run(4f, 18_500.0)
        val tone = d.confirmed.single()
        assertEquals(18.5f, tone.khz, 0.03f)
        assertTrue("lasted ${d.secondsOf(tone)} s", d.secondsOf(tone) > 3f)
        assertTrue(tone.peakAboveDb > 18f)
    }

    @Test
    fun `noise alone has no tone`() {
        assertTrue(run(4f, null).confirmed.isEmpty())
    }

    @Test
    fun `a short chirp is not a steady tone`() {
        assertTrue(run(4f, 19_200.0) { it < 0.8f }.confirmed.isEmpty())
    }

    @Test
    fun `a tone people can hear is outside the band`() {
        assertTrue(run(4f, 9_000.0, amplitude = 0.2).confirmed.isEmpty())
    }

    @Test
    fun `the live frame points at the tone`() {
        val d = ToneDetector(rate)
        val block = FloatArray(d.fftSize) { (0.02 * sin(2 * PI * 20_100.0 * it / rate)).toFloat() + if (it % 2 == 0) 0.0005f else -0.0005f }
        val frame = d.process(block)
        assertEquals(20.1f, frame.peakKhz ?: 0f, 0.03f)
        assertTrue(frame.levels.any { it > 18f })
    }
}
