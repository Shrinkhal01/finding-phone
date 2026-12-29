package app.findingphone.link

/**
 * Decides whether the phone may rebuild its Bluetooth service because a Mac connected and sent nothing.
 * Limited, so a device in range that connects and stays silent cannot make it rebuild without end:
 * at least [minGapMs] apart and at most [max] in [windowMs].
 */
class HealLimiter(
    private val max: Int = 4,
    private val windowMs: Long = 10 * 60_000L,
    private val minGapMs: Long = 5_000L,
) {
    private val times = ArrayDeque<Long>()

    /** True and recorded when a rebuild may happen at [nowMs]. */
    fun allow(nowMs: Long): Boolean {
        while (times.isNotEmpty() && nowMs - times.first() >= windowMs) times.removeFirst()
        if (times.isNotEmpty() && nowMs - times.last() < minGapMs) return false
        if (times.size >= max) return false
        times.addLast(nowMs)
        return true
    }
}
