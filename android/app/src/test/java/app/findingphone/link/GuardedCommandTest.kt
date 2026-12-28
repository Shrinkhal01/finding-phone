package app.findingphone.link

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardedCommandTest {
    @Test fun anErrorInACommandIsLoggedNotThrown() {
        val log = mutableListOf<String>()
        runGuarded("command RING", log::add) { error("MediaPlayer exploded") }
        assertEquals(1, log.size)
        assertTrue(log[0].contains("command RING failed") && log[0].contains("MediaPlayer exploded"))
    }

    @Test fun aFineCommandLogsNothing() {
        val log = mutableListOf<String>()
        var ran = false
        runGuarded("command PING", log::add) { ran = true }
        assertTrue(ran && log.isEmpty())
    }
}
