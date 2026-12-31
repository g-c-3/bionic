package io.github.gc3.myourai.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreeStepTest {
    private val asked = (1..5).map { "Question $it?" to "Answer $it" }
    private val lock = ThreeStep.make("2580", asked, listOf(4, 7, 9), ByteArray(16) { it.toByte() })

    @Test
    fun allThreeMustBeRightAndTheColourGoesByTheTurn() {
        val saved = ThreeStep.decode(lock.encode())
        assertEquals("Question 3?", saved.questions[2].text)
        assertTrue(saved.matches("2580", 2, "  ANSWER   3 ", 0, 4))
        assertTrue(saved.matches("2580", 2, "answer 3", 1, 7))
        assertTrue(saved.matches("2580", 2, "answer 3", 2, 9))
        assertFalse(saved.matches("2580", 2, "answer 3", 1, 4))
        assertFalse(saved.matches("2581", 2, "answer 3", 0, 4))
        assertFalse(saved.matches("2580", 2, "answer 4", 0, 4))
    }

    @Test
    fun failsAndAWaitingResetAreKept() {
        val saved = ThreeStep.decode(lock.copy(fails = 6, reset = ResetWait(5, 6, 7)).encode())
        assertEquals(6, saved.fails)
        assertEquals(ResetWait(5, 6, 7), saved.reset)
    }

    @Test
    fun theWaitCountsOnlyTimeSinceStartAndSurvivesRestarts() {
        val start = ResetWait(0, 1_000, 3)
        assertEquals(4_000, start.advanced(5_000, 3).served)
        // Restarted: only the time since the new start is added.
        assertEquals(4_500, start.advanced(5_000, 3).advanced(500, 4).served)
        assertEquals(0, ResetWait(0, 0, 1).advanced(RESET_WAIT, 1).left)
        assertEquals(1, ResetWait(0, 0, 1).advanced(RESET_WAIT - 1, 1).left)
    }
}
