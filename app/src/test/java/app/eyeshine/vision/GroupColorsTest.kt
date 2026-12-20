package app.eyeshine.vision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class GroupColorsTest {
    private val tv = 4
    private val lamp = 5
    private val shelf = 11

    @Test
    fun `places on screen together never share a color`() {
        val colors = GroupColors(4).of(listOf(tv, lamp, shelf, 8))
        assertEquals(4, colors.values.distinct().size)
    }

    @Test
    fun `a place keeps its color when the order changes or it leaves for a moment`() {
        val colors = GroupColors(4)
        val first = colors.of(listOf(tv, lamp))
        assertEquals(first, colors.of(listOf(lamp, tv)))
        colors.of(listOf(lamp, shelf))
        assertEquals(first[tv], colors.of(listOf(tv, lamp)).getValue(tv))
    }

    @Test
    fun `a color is used again once its place is gone and none are left`() {
        val colors = GroupColors(2)
        val first = colors.of(listOf(tv, lamp))
        val next = colors.of(listOf(lamp, shelf))
        assertEquals(first[lamp], next[lamp])
        assertEquals(first[tv], next[shelf])
        assertNotEquals(next[lamp], next[shelf])
    }
}
