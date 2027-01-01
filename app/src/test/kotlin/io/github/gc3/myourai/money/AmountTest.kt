package io.github.gc3.myourai.money

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountTest {
    @Test
    fun readsAmounts() {
        assertEquals(500_000L, minorUnits("5000", 2))
        assertEquals(10_000_000L, minorUnits("1,00,000", 2))
        assertEquals(100_000_000L, minorUnits("1,000,000", 2))
        assertEquals(1_250L, minorUnits("12.50", 2))
        assertEquals(15_000_000L, minorUnits("1.5 lakh", 2))
        assertEquals(500_000L, minorUnits("5K", 2))
        assertEquals(700L, minorUnits("700", 0))
    }

    @Test
    fun refusesWhatItCannotReadExactly() {
        for (said in listOf("", "0", "-5", "12,50", "1.234", "five", "5 apples", "99999999999999999999")) {
            assertNull(said, minorUnits(said, 2))
        }
    }
}
