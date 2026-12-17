package app.eyeshine.sensors

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BeeperTest {
    @Test
    fun `beeps get faster as the magnetic reading rises`() {
        assertNull(Beeper.intervalMs(2f))
        val slow = Beeper.intervalMs(5f)!!
        val mid = Beeper.intervalMs(20f)!!
        val fast = Beeper.intervalMs(60f)!!
        assertTrue("$slow > $mid > $fast", slow > mid && mid > fast)
        assertEquals(70L, fast)
    }
}
