package app.eyeshine.sensors

import android.view.Surface
import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenRotationTest {
    @Test
    fun `gravity points down the screen whichever way the phone is turned`() {
        val down = 0f to 9.8f
        assertEquals(down, ScreenRotation.turnVector(0f, 9.8f, Surface.ROTATION_0))
        assertEquals(down, ScreenRotation.turnVector(-9.8f, 0f, Surface.ROTATION_90).positiveZero())
        assertEquals(down, ScreenRotation.turnVector(0f, -9.8f, Surface.ROTATION_180).positiveZero())
        assertEquals(down, ScreenRotation.turnVector(9.8f, 0f, Surface.ROTATION_270).positiveZero())
    }

    private fun Pair<Float, Float>.positiveZero() = (first + 0f) to (second + 0f)
}
