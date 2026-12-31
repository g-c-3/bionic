package io.github.gc3.myourai.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppPasscodeTest {
    private val salt = ByteArray(16) { it.toByte() }

    @Test
    fun onlyTheSameDigitsMatchAfterSaving() {
        val saved = AppPasscode.decode(AppPasscode.make("2580", salt).encode())
        assertTrue(saved.matches("2580"))
        assertFalse(saved.matches("2581"))
        assertFalse(saved.matches(""))
    }

    @Test
    fun takesFourToEightDigits() {
        assertTrue(AppPasscode.valid("1234"))
        assertTrue(AppPasscode.valid("12345678"))
        assertFalse(AppPasscode.valid("123"))
        assertFalse(AppPasscode.valid("123456789"))
        assertFalse(AppPasscode.valid("12a4"))
    }

    @Test
    fun waitsGrowAfterFiveWrongTriesAndStop() {
        var code = AppPasscode.make("2580", salt)
        val waits = (1..12).map {
            code = code.failed()
            code.waitSeconds()
        }
        assertEquals(listOf(0, 0, 0, 0, 30, 60, 120, 240, 480, 900, 900, 900), waits)
        assertEquals(0, code.cleared().waitSeconds())
        assertEquals(12, AppPasscode.decode(code.encode()).fails)
    }
}
