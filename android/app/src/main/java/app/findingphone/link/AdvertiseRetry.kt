package app.findingphone.link

/** How long to wait before trying to broadcast again. Never gives up: a finder must keep trying. */
object AdvertiseRetry {
    private const val FIRST_MS = 2_000L
    private const val MAX_MS = 60_000L

    /** [failures] is how many starts in a row have failed, at least 1. 2 s, 4 s, 8 s ... then every 60 s. */
    fun delayMs(failures: Int): Long {
        val doublings = (failures - 1).coerceIn(0, 10)
        return minOf(MAX_MS, FIRST_MS shl doublings)
    }
}
