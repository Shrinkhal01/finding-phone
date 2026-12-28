package app.findingphone.link

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdvertiseRetryTest {
    @Test fun startsAtTwoSecondsAndDoubles() {
        assertEquals(2_000L, AdvertiseRetry.delayMs(1))
        assertEquals(4_000L, AdvertiseRetry.delayMs(2))
        assertEquals(8_000L, AdvertiseRetry.delayMs(3))
    }

    @Test fun capsAtOneMinuteAndNeverGivesUp() {
        assertEquals(60_000L, AdvertiseRetry.delayMs(7))
        assertEquals(60_000L, AdvertiseRetry.delayMs(1_000))
        assertTrue(AdvertiseRetry.delayMs(0) > 0)
    }
}
