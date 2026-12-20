package app.eyeshine.explain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLanguageTest {
    @Test
    fun `an english answer is not accepted on a hindi phone`() {
        assertFalse(AppLanguage.isWrittenIn(hindi = true, "Check the charger by hand."))
        assertTrue(AppLanguage.isWrittenIn(hindi = true, "चार्जर को पास से देखें। CAM-7F21 का सिग्नल तेज़ है।"))
    }

    @Test
    fun `a hindi answer is not accepted on an english phone`() {
        assertTrue(AppLanguage.isWrittenIn(hindi = false, "Check the charger by hand."))
        assertFalse(AppLanguage.isWrittenIn(hindi = false, "चार्जर को पास से देखें।"))
    }
}
