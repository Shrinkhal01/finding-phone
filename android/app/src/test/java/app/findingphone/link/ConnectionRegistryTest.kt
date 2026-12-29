package app.findingphone.link

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionRegistryTest {
    private val key = ByteArray(32) { it.toByte() }

    @Test fun lateDisconnectOfAnOldLinkKeepsTheNewLink() {
        val r = ConnectionRegistry(key)
        r.opened("mac")
        r.subscribe("mac", true)
        val first = r.verifier("mac")
        r.opened("mac") // the Mac reconnected before the old link's "disconnected" arrived
        r.subscribe("mac", true)
        val second = r.verifier("mac")
        assertNotSame(first, second)
        assertFalse(r.closed("mac", stillConnected = true)) // the stale event
        assertNotNull(r.verifier("mac"))
        assertTrue(r.isSubscribed("mac"))
    }

    @Test fun realDisconnectClearsEverything() {
        val r = ConnectionRegistry(key)
        r.opened("mac"); r.subscribe("mac", true)
        assertTrue(r.closed("mac", stillConnected = false))
        assertNull(r.verifier("mac"))
        assertEquals(emptyList<String>(), r.subscribers())
    }

    @Test fun aNewConnectionMustSubscribeAgain() {
        val r = ConnectionRegistry(key)
        r.opened("mac"); r.subscribe("mac", true)
        r.opened("mac")
        assertFalse(r.isSubscribed("mac"))
    }

    @Test fun subscribersIsACopy() {
        val r = ConnectionRegistry(key)
        r.opened("a"); r.subscribe("a", true)
        for (id in r.subscribers()) r.subscribe(id, false) // must not throw while changing
        assertEquals(emptyList<String>(), r.subscribers())
    }

    @Test fun aSilentConnectionIsNotHeardUntilItSendsARequest() {
        val r = ConnectionRegistry(key)
        r.opened("a")
        assertFalse(r.hasHeard("a"))
        r.heard("a")
        assertTrue(r.hasHeard("a"))
        r.opened("a") // a new connection starts silent again
        assertFalse(r.hasHeard("a"))
    }
}
