package app.eyeshine.sensors

/**
 * Which directions a camera check has looked at, in 10° slices of compass bearing.
 * A slice counts once the camera has pointed into it, held reasonably steady, for
 * [dwellNeededMs] in total.
 */
class CoverageMap(val slices: Int = 36, private val dwellNeededMs: Long = 600) {
    private val dwell = LongArray(slices)

    val sliceDegrees: Float get() = 360f / slices

    @Synchronized
    fun add(azimuthDeg: Float, dtMs: Long) {
        if (dtMs <= 0 || azimuthDeg.isNaN()) return
        val idx = Math.floorMod((azimuthDeg / sliceDegrees).toInt(), slices)
        dwell[idx] += dtMs.coerceAtMost(250)
    }

    @Synchronized
    fun covered(): List<Boolean> = dwell.map { it >= dwellNeededMs }

    fun fraction(): Float = covered().count { it } / slices.toFloat()

    @Synchronized
    fun restore(covered: List<Boolean>) {
        covered.take(slices).forEachIndexed { i, c -> if (c) dwell[i] = maxOf(dwell[i], dwellNeededMs) }
    }
}
