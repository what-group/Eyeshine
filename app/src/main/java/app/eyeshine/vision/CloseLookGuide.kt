package app.eyeshine.vision

/**
 * The lens check's close look: the room's hiding spots one by one, each from three angles.
 * A lens only throws the torch back to you if you are inside its view, so the same spot is
 * checked from where a camera might be watching.
 *
 * An angle counts once the phone has been held steady on it for [holdMs]. With a rotation
 * sensor, the next angle only starts counting after the phone has turned at least
 * [newAngleDeg] from where the last one finished, which means the user really moved.
 * Without one, the angles are simply timed.
 */
class CloseLookGuide(
    val spots: List<String>,
    val anglesPerSpot: Int = 3,
    private val holdMs: Long = 3_000,
    private val newAngleDeg: Float = 8f,
    private val maxSteadyDps: Float = 25f,
) {
    enum class Event { ANGLE_DONE, SPOT_DONE, ALL_DONE }

    /**
     * A copy of the state for the screen. [angle] counts the angles already done; [position]
     * and [count] place the current spot among the ones picked.
     */
    data class View(
        val current: Int,
        val angle: Int,
        val progress: Float,
        val needsMove: Boolean,
        val done: List<Boolean>,
        val allDone: Boolean,
        val position: Int = current + 1,
        val count: Int = done.size,
    ) {
        val checked: Int get() = done.count { it }
    }

    private val angles = IntArray(spots.size)
    private val skipped = BooleanArray(spots.size)
    private val picked = BooleanArray(spots.size) { true }
    private val seen = BooleanArray(spots.size)
    private var heldMs = 0L
    private var lastAxis: Vec3? = null
    private var needsMove = false

    var current = 0
        private set

    /** The person has said which places this room has; until then every place counts. */
    var hasPicked = false
        private set

    val allDone: Boolean get() = spots.indices.none { open(it) }

    val currentSpot: String? get() = spots.getOrNull(current)

    val checked: Int get() = angles.count { it >= anglesPerSpot }

    /** How many places the close look goes through. */
    val pickedCount: Int get() = picked.count { it }

    fun isDone(i: Int): Boolean = angles.getOrElse(i) { 0 } >= anglesPerSpot

    fun isPicked(i: Int): Boolean = picked.getOrElse(i) { false }

    /** The hiding-spot model has boxed this place in the room. */
    fun seenByAi(i: Int): Boolean = seen.getOrElse(i) { false }

    fun noteSeen(i: Int) {
        if (i in spots.indices) seen[i] = true
    }

    private fun open(i: Int) = picked[i] && !isDone(i) && !skipped[i]

    fun view(): View = View(
        current = current,
        angle = angles.getOrElse(current) { 0 },
        progress = (heldMs.toFloat() / holdMs).coerceIn(0f, 1f),
        needsMove = needsMove,
        done = List(spots.size) { isDone(it) },
        allDone = allDone,
        // 1, 2, 3… in the order they're visited, wherever the close look started.
        position = (spots.indices.count { picked[it] && it != current && (isDone(it) || skipped[it]) } + 1).coerceAtMost(pickedCount.coerceAtLeast(1)),
        count = pickedCount,
    )

    /**
     * Only [places] get a close look: not every room has all of them. Starts at [first] if it
     * is one of them, otherwise at the first one not done yet.
     */
    fun pick(places: Set<Int>, first: Int? = null) {
        for (i in spots.indices) {
            picked[i] = i in places
            if (picked[i]) skipped[i] = false
        }
        hasPicked = true
        val start = first?.takeIf { it in places } ?: spots.indices.firstOrNull { open(it) } ?: places.minOrNull() ?: 0
        current = start
        restartAngle()
    }

    fun select(i: Int) {
        if (i !in spots.indices) return
        current = i
        picked[i] = true
        skipped[i] = false
        restartAngle()
    }

    /** Leaves this spot unchecked and moves to the next open one. */
    fun skip(): Event? {
        if (spots.isEmpty()) return null
        skipped[current] = true
        return advance()
    }

    /**
     * Call about every 100 ms with the time since the last call, how fast the phone is
     * turning, and where the camera points (null without a rotation sensor).
     */
    fun tick(dtMs: Long, turnDps: Float, axis: Vec3?): Event? {
        if (spots.isEmpty() || !open(current)) return null
        val last = lastAxis
        needsMove = angles[current] > 0 && axis != null && last != null && Directions.angleDeg(axis, last) < newAngleDeg
        if (needsMove || turnDps > maxSteadyDps) return null
        heldMs += dtMs.coerceIn(0L, 250L)
        if (heldMs < holdMs) return null
        heldMs = 0
        angles[current]++
        lastAxis = axis
        if (angles[current] < anglesPerSpot) return Event.ANGLE_DONE
        return advance() ?: Event.SPOT_DONE
    }

    /** Moves to the next open spot; ALL_DONE if there is none. */
    private fun advance(): Event? {
        val next = (1..spots.size).map { (current + it) % spots.size }.firstOrNull { open(it) }
        restartAngle()
        if (next == null) return Event.ALL_DONE
        current = next
        return null
    }

    private fun restartAngle() {
        heldMs = 0
        lastAxis = null
        needsMove = false
    }
}
