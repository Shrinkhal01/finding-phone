package app.findingphone.ring

import org.junit.Assert.assertEquals
import org.junit.Test

class RingSoundTest {
    @Test fun everySoundIsFoundByItsSavedId() {
        RingSound.entries.forEach { assertEquals(it, RingSound.fromId(it.id)) }
    }

    @Test fun unknownOrMissingIdFallsBackToTheDefault() {
        assertEquals(RingSound.DEFAULT, RingSound.fromId(null))
        assertEquals(RingSound.DEFAULT, RingSound.fromId("removed_sound"))
    }

    @Test fun savedIdsAreUnique() {
        assertEquals(RingSound.entries.size, RingSound.entries.map { it.id }.toSet().size)
    }
}
