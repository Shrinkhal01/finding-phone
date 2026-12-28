package app.findingphone.link

import java.security.SecureRandom
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommandVerifierTest {
    // protocol.md test vectors
    private val key = ByteArray(32) { it.toByte() }
    private val challenge = hex("a0a1a2a3a4a5a6a7a8a9aaabacadaeaf")

    /** A SecureRandom that always returns the vector challenge. */
    private val fixed = object : SecureRandom() {
        override fun nextBytes(bytes: ByteArray) { challenge.copyInto(bytes) }
    }

    private fun verifier(k: ByteArray = key) = CommandVerifier(k, fixed)
    private fun hex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }

    @Test fun base32AndTagMatchVectors() {
        assertEquals("AAAQEAYEAUDAOCAJBIFQYDIOB4IBCEQTCQKRMFYYDENBWHA5DYPQ", Base32.encode(key))
        assertArrayEquals(key, Base32.decode("aaaq-eayE AUDA OCAJ BIFQ YDIO B4IB CEQT CQKR MFYY DENB WHA5 DYPQ"))
        assertEquals("8d964742", Wire.tag(key).hex())
    }

    @Test fun signingMatchesVectors() {
        assertEquals("0201d6371557cd7f478cc49dbe7ed74ee662", Wire.commandBytes(Command.RING, key, challenge).hex())
        assertEquals("0202ad5fcdc8f1d6c7c8ac4d364a4e3b43dd", Wire.commandBytes(Command.STOP, key, challenge).hex())
        assertEquals("0203cb807cf4c8c5a7af583ef14cc075b8d7", Wire.commandBytes(Command.PING, key, challenge).hex())
    }

    @Test fun acceptsAllThreeVectors() {
        for ((cmd, h) in listOf(
            Command.RING to "0201d6371557cd7f478cc49dbe7ed74ee662",
            Command.STOP to "0202ad5fcdc8f1d6c7c8ac4d364a4e3b43dd",
            Command.PING to "0203cb807cf4c8c5a7af583ef14cc075b8d7",
        )) {
            val v = verifier()
            v.issueChallenge()
            assertEquals(cmd, v.verify(hex(h)))
        }
    }

    @Test fun rejectsWrongKey() {
        val v = verifier(ByteArray(32) { 9 })
        v.issueChallenge()
        assertNull(v.verify(hex("0201d6371557cd7f478cc49dbe7ed74ee662")))
    }

    @Test fun rejectsWrongLengthVersionAndCommand() {
        val good = hex("0201d6371557cd7f478cc49dbe7ed74ee662")
        for (bad in listOf(
            good.copyOf(17),
            good + byteArrayOf(0),
            good.copyOf().also { it[0] = 1 },
            good.copyOf().also { it[1] = 4 },
            good.copyOf().also { it[1] = 0 },
        )) {
            val v = verifier()
            v.issueChallenge()
            assertNull(bad.hex(), v.verify(bad))
        }
    }

    @Test fun rejectsTamperedSignature() {
        val v = verifier()
        v.issueChallenge()
        val bad = hex("0201d6371557cd7f478cc49dbe7ed74ee662").also { it[17] = (it[17] + 1).toByte() }
        assertNull(v.verify(bad))
    }

    @Test fun rejectsWhenNoChallengeWasRead() {
        assertNull(verifier().verify(hex("0201d6371557cd7f478cc49dbe7ed74ee662")))
    }

    @Test fun rejectsReusedChallenge() {
        val v = verifier()
        v.issueChallenge()
        assertEquals(Command.RING, v.verify(hex("0201d6371557cd7f478cc49dbe7ed74ee662")))
        assertNull(v.verify(hex("0201d6371557cd7f478cc49dbe7ed74ee662")))
    }

    @Test fun rejectedAttemptAlsoDiscardsChallenge() {
        val v = verifier()
        v.issueChallenge()
        assertNull(v.verify(hex("0201000000000000000000000000000000ff")))
        assertNull(v.verify(hex("0201d6371557cd7f478cc49dbe7ed74ee662")))
    }

    @Test fun pairingParsesQrAndTypedForms() {
        val text = "AAAQEAYEAUDAOCAJBIFQYDIOB4IBCEQTCQKRMFYYDENBWHA5DYPQ"
        assertArrayEquals(key, Pairing.parse("findingphone:2:$text"))
        assertArrayEquals(key, Pairing.parse(" aaaq eayE-auda ocaj bifq ydio b4ib ceqt cqkr mfyy denb wha5 dypq "))
        assertNull(Pairing.parse("findingphone:2:AAAQ"))
        assertNull(Pairing.parse("not a key!"))
    }
}
