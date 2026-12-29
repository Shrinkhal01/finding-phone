package app.findingphone.link

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HealLimiterTest {
    @Test fun firstRebuildIsAllowed() = assertTrue(HealLimiter().allow(0))

    @Test fun rebuildsCannotFollowEachOtherClosely() {
        val h = HealLimiter()
        assertTrue(h.allow(0))
        assertFalse(h.allow(4_999))
        assertTrue(h.allow(5_000))
    }

    @Test fun noMoreThanFourInTenMinutes() {
        val h = HealLimiter()
        for (i in 0 until 4) assertTrue(h.allow(i * 10_000L))
        assertFalse(h.allow(60_000))
        assertFalse(h.allow(599_999))
    }

    @Test fun allowedAgainWhenTheWindowHasPassed() {
        val h = HealLimiter()
        for (i in 0 until 4) h.allow(i * 10_000L)
        assertTrue(h.allow(600_000))
    }
}
