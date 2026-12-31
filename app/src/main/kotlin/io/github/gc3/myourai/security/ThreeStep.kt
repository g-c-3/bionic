package io.github.gc3.myourai.security

import java.security.MessageDigest

const val QUESTIONS = 5
const val COLOURS_IN_CODE = 3
const val RESET_WAIT = 24 * 60 * 60 * 1000L

enum class Step { PASSCODE, QUESTION, COLOUR }

class Question(val text: String, val answer: ByteArray)

/**
 * The 24 hours before a forgotten lock can be replaced. Counted on the time since the phone started, which setting the
 * clock cannot move. Time with the phone off is not counted.
 */
data class ResetWait(val served: Long, val seenAt: Long, val boot: Int) {
    fun advanced(now: Long, bootNow: Int): ResetWait {
        // After a restart, everything since the start is later than the last look.
        val passed = if (bootNow == boot && now >= seenAt) now - seenAt else now
        return ResetWait(served + passed, now, bootNow)
    }

    val left: Long get() = (RESET_WAIT - served).coerceAtLeast(0)
}

/** The lock on everything browsed: a passcode, five questions and three colours in order (decision 48). */
data class ThreeStep(
    private val salt: ByteArray,
    private val passcode: ByteArray,
    val questions: List<Question>,
    private val colours: List<Int>,
    val fails: Int = 0,
    val reset: ResetWait? = null,
) {
    /**
     * [turn] is which of the three steps the colour came as, from 0: the colour asked for is the one in that place.
     * All three are checked whatever the others say.
     */
    fun matches(digits: String, question: Int, answer: String, turn: Int, colour: Int): Boolean {
        val first = MessageDigest.isEqual(passcode, slowHash(digits, salt))
        val second = MessageDigest.isEqual(questions[question].answer, slowHash(normal(answer), salt))
        val third = colours[turn] == colour
        return first and second and third
    }

    fun encode(): ByteArray {
        val wait = reset?.let { "${it.served},${it.seenAt},${it.boot}" } ?: "-"
        val head = listOf("1", salt.hex(), passcode.hex(), "$fails", wait, colours.joinToString(","))
        val asked = questions.map { "${it.text.toByteArray().hex()} ${it.answer.hex()}" }
        return (head + asked).joinToString("\n").toByteArray()
    }

    companion object {
        /** Capitals and extra spaces do not count. */
        fun normal(answer: String) = answer.trim().lowercase().split(Regex("\\s+")).joinToString(" ")

        fun make(digits: String, asked: List<Pair<String, String>>, colours: List<Int>, salt: ByteArray): ThreeStep {
            require(AppPasscode.valid(digits))
            require(asked.size == QUESTIONS && asked.all { it.first.isNotBlank() && it.second.isNotBlank() })
            require(colours.size == COLOURS_IN_CODE && colours.toSet().size == COLOURS_IN_CODE)
            val questions = asked.map { Question(it.first.trim(), slowHash(normal(it.second), salt)) }
            return ThreeStep(salt, slowHash(digits, salt), questions, colours)
        }

        /** Throws on anything [encode] did not write. */
        fun decode(bytes: ByteArray): ThreeStep {
            val lines = String(bytes).split("\n")
            require(lines.size == 6 + QUESTIONS && lines[0] == "1") { "unknown lock record" }
            val wait = lines[4].takeIf { it != "-" }?.split(",")
            return ThreeStep(
                salt = lines[1].unhex(),
                passcode = lines[2].unhex(),
                questions = lines.drop(6).map { line ->
                    val (text, answer) = line.split(" ")
                    Question(String(text.unhex()), answer.unhex())
                },
                colours = lines[5].split(",").map { it.toInt() },
                fails = lines[3].toInt(),
                reset = wait?.let { ResetWait(it[0].toLong(), it[1].toLong(), it[2].toInt()) },
            )
        }
    }
}
