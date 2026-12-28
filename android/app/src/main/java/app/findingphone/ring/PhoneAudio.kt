package app.findingphone.ring

/** Do Not Disturb filter values, same numbers as NotificationManager.INTERRUPTION_FILTER_*. */
object Filter {
    const val UNKNOWN = 0
    const val ALL = 1
}

/** Everything Ringer needs from the phone. No Android types, so Ringer can be tested on the JVM. */
interface PhoneAudio {
    val maxAlarmVolume: Int
    var alarmVolume: Int
    val hasPolicyAccess: Boolean
    var interruptionFilter: Int
    fun startSound()
    fun stopSound()
    fun startAttention()   // vibrate and flash the torch; errors are ignored
    fun stopAttention()
}

/** Runs [block] once after [ms]. The returned function cancels it. */
fun interface Timeout {
    fun after(ms: Long, block: () -> Unit): () -> Unit
}
