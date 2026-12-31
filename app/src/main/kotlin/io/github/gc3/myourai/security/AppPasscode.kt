package io.github.gc3.myourai.security

import java.security.MessageDigest
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private const val ITERATIONS = 200_000
private const val FREE_TRIES = 5
private const val FIRST_WAIT = 30
private const val LONGEST_WAIT = 900

/** What is kept of the app's passcode: never the digits, only a salted hash, and the wrong tries in a row. */
class AppPasscode(private val salt: ByteArray, private val hash: ByteArray, val fails: Int) {
    fun matches(digits: String): Boolean = MessageDigest.isEqual(hash, derive(digits, salt))

    fun failed() = AppPasscode(salt, hash, fails + 1)

    fun cleared() = AppPasscode(salt, hash, 0)

    /** Seconds to wait before the next try. */
    fun waitSeconds(): Int =
        if (fails < FREE_TRIES) 0 else minOf(LONGEST_WAIT, FIRST_WAIT shl minOf(fails - FREE_TRIES, 5))

    fun encode(): ByteArray = "1\n${salt.hex()}\n${hash.hex()}\n$fails".toByteArray()

    companion object {
        val LENGTH = 4..8

        fun valid(digits: String) = digits.length in LENGTH && digits.all { it in '0'..'9' }

        fun make(digits: String, salt: ByteArray): AppPasscode {
            require(valid(digits))
            return AppPasscode(salt, derive(digits, salt), 0)
        }

        /** Throws on anything [encode] did not write. */
        fun decode(bytes: ByteArray): AppPasscode {
            val parts = String(bytes).split("\n")
            require(parts.size == 4 && parts[0] == "1") { "unknown passcode record" }
            return AppPasscode(parts[1].unhex(), parts[2].unhex(), parts[3].toInt())
        }

        private fun derive(digits: String, salt: ByteArray): ByteArray =
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(PBEKeySpec(digits.toCharArray(), salt, ITERATIONS, 256))
                .encoded

        private fun ByteArray.hex() = joinToString("") { "%02x".format(it.toInt() and 0xff) }

        private fun String.unhex() = chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }
}
