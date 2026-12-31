package io.github.gc3.myourai.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockAfterTest {
    @Test
    fun locksOnceTheChosenTimeHasPassed() {
        assertTrue(LockAfter.AT_ONCE.locks(0))
        assertFalse(LockAfter.FIVE_MINUTES.locks(299_999))
        assertTrue(LockAfter.FIVE_MINUTES.locks(300_000))
        assertFalse(LockAfter.SCREEN_OFF.locks(Long.MAX_VALUE))
    }

    @Test
    fun anUnknownChoiceIsTheStrictest() {
        assertEquals(LockAfter.AT_ONCE, LockAfter.from(null))
        assertEquals(LockAfter.AT_ONCE, LockAfter.from("NEVER"))
        assertEquals(LockAfter.ONE_MINUTE, LockAfter.from("ONE_MINUTE"))
    }
}
