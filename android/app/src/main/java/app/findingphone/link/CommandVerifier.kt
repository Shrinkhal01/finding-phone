package app.findingphone.link

import java.security.SecureRandom

/**
 * One per Bluetooth connection. Hands out a challenge, then accepts exactly one command signed
 * over it. The challenge is discarded after every attempt, accepted or not (protocol.md).
 */
class CommandVerifier(
    private val key: ByteArray,
    private val random: SecureRandom = SecureRandom(),
) {
    private var challenge: ByteArray? = null

    fun issueChallenge(): ByteArray =
        ByteArray(Wire.CHALLENGE_LENGTH).also { random.nextBytes(it); challenge = it }

    /** The accepted command, or null when the write must be rejected with error 0x80. */
    fun verify(data: ByteArray): Command? {
        val issued = challenge
        challenge = null
        if (issued == null || data.size != Wire.COMMAND_LENGTH) return null
        if ((data[0].toInt() and 0xFF) != Wire.VERSION) return null
        val cmd = Command.fromCode(data[1].toInt() and 0xFF) ?: return null
        return if (Wire.sameBytes(Wire.commandBytes(cmd, key, issued), data)) cmd else null
    }
}
