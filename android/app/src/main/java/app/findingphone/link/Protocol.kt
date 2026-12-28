package app.findingphone.link

import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Constants and signing from docs/plans/protocol.md (version 2). Change that file first. */
object Wire {
    const val SERVICE = "b4ebbba5-9670-4c01-a81a-b0f597a0e31c"
    const val CHALLENGE = "6f0d9c52-3f0e-4b8e-9d5c-7a1c2e84b310"
    const val COMMAND = "be515e3c-f27c-4c8b-a5d3-06f0e20969e7"
    const val STATUS = "fdd607ed-2338-4207-8b21-0650c5a96e52"
    const val CLIENT_CONFIG = "00002902-0000-1000-8000-00805f9b34fb"
    const val COMPANY_ID = 0xFFFF
    const val VERSION = 2
    const val KEY_LENGTH = 32
    const val CHALLENGE_LENGTH = 16
    const val COMMAND_LENGTH = 18
    const val ERROR_REJECTED = 0x80
    const val STATUS_IDLE: Byte = 0
    const val STATUS_RINGING: Byte = 1

    /** A connection that has sent no valid command for this long is dropped. */
    const val FIRST_COMMAND_TIMEOUT_MS = 10_000L
    /** After an accepted command, the limit is this long after the last one. */
    const val IDLE_TIMEOUT_MS = 5 * 60_000L

    private fun hmac(key: ByteArray, message: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(key, "HmacSHA256"))
            doFinal(message)
        }

    /** First 4 bytes of HMAC(key, "fp2-device-tag"): what the phone broadcasts. */
    fun tag(key: ByteArray): ByteArray = hmac(key, "fp2-device-tag".toByteArray()).copyOf(4)

    /** The 18 bytes the Mac writes. Used by the verifier and by tests. */
    fun commandBytes(cmd: Command, key: ByteArray, challenge: ByteArray): ByteArray {
        val head = byteArrayOf(VERSION.toByte(), cmd.code.toByte())
        val sig = hmac(key, "fp2-command".toByteArray() + head + challenge).copyOf(16)
        return head + sig
    }

    fun sameBytes(a: ByteArray, b: ByteArray) = MessageDigest.isEqual(a, b)
}

enum class Command(val code: Int) {
    RING(1), STOP(2), PING(3);

    companion object {
        fun fromCode(code: Int): Command? = entries.firstOrNull { it.code == code }
    }
}

/** Reads what the pairing QR or the typed code holds: `findingphone:2:<key>` or just the key. */
object Pairing {
    private const val PREFIX = "findingphone:2:"

    fun parse(text: String): ByteArray? {
        val body = text.trim().let { if (it.lowercase().startsWith(PREFIX)) it.substring(PREFIX.length) else it }
        return Base32.decode(body)?.takeIf { it.size == Wire.KEY_LENGTH }
    }
}
