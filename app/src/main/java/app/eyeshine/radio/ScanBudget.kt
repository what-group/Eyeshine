package app.eyeshine.radio

/**
 * Android lets a foreground app start four Wi-Fi scans every two minutes. The unplug
 * test needs two, so the app keeps count and shows a countdown instead of silently
 * getting stale results.
 */
class ScanBudget(
    private val clock: () -> Long,
    val maxScans: Int = 4,
    val windowMs: Long = 120_000,
) {
    private val starts = ArrayDeque<Long>()

    @Synchronized
    fun remaining(): Int {
        prune()
        return maxScans - starts.size
    }

    @Synchronized
    fun canScan(): Boolean = remaining() > 0

    @Synchronized
    fun record() {
        prune()
        starts.addLast(clock())
    }

    /** When the next scan may start; now if one is available. */
    @Synchronized
    fun nextAllowedAt(): Long {
        prune()
        return if (starts.size < maxScans) clock() else starts.first() + windowMs
    }

    /** Time until [count] scans are available, e.g. 2 for the unplug test. */
    @Synchronized
    fun waitForMs(count: Int): Long {
        prune()
        val free = maxScans - starts.size
        if (free >= count) return 0
        val needToExpire = count - free
        val expiresAt = starts.elementAt(needToExpire - 1) + windowMs
        return (expiresAt - clock()).coerceAtLeast(0)
    }

    /** Android refused a scan we thought was allowed (e.g. scans from before the app started). */
    @Synchronized
    fun markThrottled() {
        val now = clock()
        while (starts.size < maxScans) starts.addLast(now)
    }

    private fun prune() {
        val cutoff = clock() - windowMs
        while (starts.isNotEmpty() && starts.first() <= cutoff) starts.removeFirst()
    }
}
