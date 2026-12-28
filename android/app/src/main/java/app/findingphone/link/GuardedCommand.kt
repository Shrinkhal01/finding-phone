package app.findingphone.link

/** Runs [block]; an error is written to the log and stops there, so one bad step cannot break the Bluetooth server. */
fun runGuarded(what: String, log: (String) -> Unit, block: () -> Unit) {
    try {
        block()
    } catch (e: Exception) {
        log("$what failed: ${e.javaClass.simpleName}: ${e.message}")
    }
}
