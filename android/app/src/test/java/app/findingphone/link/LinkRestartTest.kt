package app.findingphone.link

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkRestartTest {
    @Test fun openingTheAppWhileBroadcastingLeavesTheServerAlone() = assertFalse(LinkRestart.needed(active = true, advertising = true))
    @Test fun aDeadBroadcastRebuildsIt() = assertTrue(LinkRestart.needed(active = true, advertising = false))
    @Test fun anIdleServerIsLeftAlone() = assertFalse(LinkRestart.needed(active = false, advertising = false))
}
