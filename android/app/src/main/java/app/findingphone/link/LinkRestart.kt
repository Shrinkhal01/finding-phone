package app.findingphone.link

/**
 * When the Bluetooth server must be torn down and rebuilt: only when it should be broadcasting and is not.
 * A new pairing key or an unpair does not need it ([BleLink.rekey], [BleLink.idle]), and rebuilding it for no
 * reason, such as every time the app is opened, re-registers the phone's Bluetooth service, which moves its
 * entries under a Mac that remembers the old ones and leaves the new server unanswered.
 */
object LinkRestart {
    fun needed(active: Boolean, advertising: Boolean): Boolean = active && !advertising
}
