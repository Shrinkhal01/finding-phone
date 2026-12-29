package app.findingphone.link

/**
 * What the phone remembers about each connected Mac: its challenge and whether it asked for status
 * updates. Keyed by the Mac's address, so a late "disconnected" for an old connection must not wipe a
 * new connection from the same Mac: the caller says whether that Mac is still connected.
 */
class ConnectionRegistry(private var key: ByteArray) {
    fun rekey(newKey: ByteArray) {
        key = newKey
        clear()
    }

    private val verifiers = HashMap<String, CommandVerifier>()
    private val subscribed = HashSet<String>()
    private val heard = HashSet<String>()

    /** A new connection starts clean: new challenge state, and it must ask for updates again. */
    fun opened(id: String) {
        verifiers[id] = CommandVerifier(key)
        subscribed.remove(id)
        heard.remove(id)
    }

    /** The Mac sent a request (read, write or subscribe) on this connection. */
    fun heard(id: String) { heard.add(id) }

    fun hasHeard(id: String) = id in heard

    /** True when the state was removed. False when [stillConnected]: a newer connection owns it. */
    fun closed(id: String, stillConnected: Boolean): Boolean {
        if (stillConnected) return false
        verifiers.remove(id)
        subscribed.remove(id)
        heard.remove(id)
        return true
    }

    fun verifier(id: String): CommandVerifier? = verifiers[id]

    fun subscribe(id: String, on: Boolean) {
        if (on) subscribed.add(id) else subscribed.remove(id)
    }

    fun isSubscribed(id: String) = id in subscribed

    /** A copy, so notifying while connections change is safe. */
    fun subscribers(): List<String> = subscribed.toList()

    fun clear() {
        verifiers.clear()
        subscribed.clear()
        heard.clear()
    }
}
