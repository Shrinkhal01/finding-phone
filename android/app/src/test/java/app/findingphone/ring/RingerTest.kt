package app.findingphone.ring

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeAudio(
    override var alarmVolume: Int = 2,
    override var interruptionFilter: Int = Filter.ALL,
    override val hasPolicyAccess: Boolean = true,
) : PhoneAudio {
    override val maxAlarmVolume = 7
    var sounding = false
    var attention = false
    override fun startSound() { sounding = true }
    override fun stopSound() { sounding = false }
    override fun startAttention() { attention = true }
    override fun stopAttention() { attention = false }
}

private class MemoryStore : SettingsStore {
    var saved: Saved? = null
    override fun load() = saved
    override fun save(saved: Saved) { this.saved = saved }
    override fun clear() { saved = null }
}

private class FakeTimeout : Timeout {
    var pending: (() -> Unit)? = null
    var lastMs = 0L
    override fun after(ms: Long, block: () -> Unit): () -> Unit {
        lastMs = ms
        pending = block
        return { pending = null }
    }
    fun fire() { pending?.also { pending = null }?.invoke() }
}

class RingerTest {
    private val none = 3 // INTERRUPTION_FILTER_NONE, "total silence"

    @Test fun startIsLoudAndStopPutsBothBack() {
        val a = FakeAudio(alarmVolume = 2, interruptionFilter = none)
        val r = Ringer(a, MemoryStore(), FakeTimeout())
        r.start()
        assertEquals(7, a.alarmVolume)
        assertEquals(Filter.ALL, a.interruptionFilter)
        assertTrue(a.sounding && a.attention && r.isRinging)
        r.stop()
        assertEquals(2, a.alarmVolume)
        assertEquals(none, a.interruptionFilter)
        assertFalse(a.sounding || a.attention || r.isRinging)
    }

    @Test fun stopTwiceRestoresOnce() {
        val a = FakeAudio(alarmVolume = 2)
        val r = Ringer(a, MemoryStore(), FakeTimeout())
        r.start()
        r.stop()
        a.alarmVolume = 5 // the person changes it afterwards
        r.stop()
        assertEquals(5, a.alarmVolume)
    }

    @Test fun startTwiceKeepsTheOriginalValues() {
        val a = FakeAudio(alarmVolume = 2)
        val r = Ringer(a, MemoryStore(), FakeTimeout())
        r.start()
        r.start()
        r.stop()
        assertEquals(2, a.alarmVolume)
    }

    @Test fun killedWhileRingingIsRestoredOnNextStart() {
        val a = FakeAudio(alarmVolume = 2, interruptionFilter = none)
        val store = MemoryStore()
        Ringer(a, store, FakeTimeout()).start() // process dies here, no stop()
        assertEquals(7, a.alarmVolume)
        Ringer(a, store, FakeTimeout()).start() // new process, new Ringer
        // the saved values are the original ones, not the loud ones
        assertEquals(Saved(2, none), store.saved)
        Ringer(a, store, FakeTimeout()).stop()
        assertEquals(2, a.alarmVolume)
        assertEquals(none, a.interruptionFilter)
    }

    @Test fun leavesDoNotDisturbAloneWithoutPolicyAccess() {
        val a = FakeAudio(interruptionFilter = none, hasPolicyAccess = false)
        val r = Ringer(a, MemoryStore(), FakeTimeout())
        r.start()
        assertEquals(none, a.interruptionFilter)
        assertTrue(a.sounding)
    }

    @Test fun doesNotTouchFilterWhenAlreadyAll() {
        val a = FakeAudio(interruptionFilter = Filter.ALL)
        val store = MemoryStore()
        Ringer(a, store, FakeTimeout()).start()
        assertEquals(null, store.saved?.filter)
    }

    @Test fun stopsByItselfAfterTwoMinutes() {
        val a = FakeAudio()
        val t = FakeTimeout()
        val r = Ringer(a, MemoryStore(), t)
        r.start()
        assertEquals(120_000L, t.lastMs)
        t.fire()
        assertFalse(r.isRinging || a.sounding)
        assertEquals(2, a.alarmVolume)
    }

    @Test fun ringAgainWhileRingingRestartsTheAutoStop() {
        val t = FakeTimeout()
        val r = Ringer(FakeAudio(), MemoryStore(), t)
        r.start()
        t.lastMs = 0
        r.start()
        assertEquals(120_000L, t.lastMs)
        assertTrue(r.isRinging)
    }

    @Test fun tellsTheListenerAboutEveryChangeOnce() {
        val t = FakeTimeout()
        val r = Ringer(FakeAudio(), MemoryStore(), t)
        val seen = mutableListOf<Boolean>()
        r.onChanged = { seen += it }
        r.start(); r.start(); t.fire(); r.stop()
        assertEquals(listOf(true, false), seen)
    }
}
