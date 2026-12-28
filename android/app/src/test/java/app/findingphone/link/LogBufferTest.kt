package app.findingphone.link

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogBufferTest {
    @Test fun keepsOnlyTheNewestLinesWithinTheLimit() {
        val b = LogBuffer(maxChars = 30)
        repeat(10) { b.add("line $it") }
        val text = b.text()
        assertTrue(text.endsWith("line 9"))
        assertFalse(text.contains("line 0"))
        assertTrue(text.length <= 30)
    }

    @Test fun reloadsWhatWasSaved() {
        val b = LogBuffer(100)
        b.add("a"); b.add("b")
        val again = LogBuffer(100).also { it.load(b.text()) }
        assertEquals("a\nb", again.text())
    }
}
