package app.eyeshine.vision

/**
 * Gives each kind of place on the camera picture its own color, by number. A place keeps its color
 * while it comes and goes, until another place needs it, so boxes don't change color every frame.
 */
class GroupColors(private val count: Int) {
    private var held: Map<Int, Int> = emptyMap()

    fun of(spots: List<Int>): Map<Int, Int> {
        val shown = spots.distinct().take(count)
        val next = LinkedHashMap(held.filterKeys { it in shown })
        for (spot in shown - next.keys) next[spot] = freeColor(next.values)
        held = next + held.filter { (spot, color) -> spot !in next && color !in next.values }
        return next
    }

    /** Best one nobody has had, then one whose place has gone. */
    private fun freeColor(taken: Collection<Int>): Int {
        val free = (0 until count).filter { it !in taken }
        return free.firstOrNull { it !in held.values } ?: free.first()
    }
}
