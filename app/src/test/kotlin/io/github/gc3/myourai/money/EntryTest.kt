package io.github.gc3.myourai.money

import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EntryTest {
    private val today = LocalDate.of(2027, 1, 2) // a Saturday

    private fun check(more: String) =
        checkEntry("""{"kind":"expense","amount":"1,200","category":"Groceries"$more}""", today, "INR")

    private fun day(said: String) = (check(""","day":"$said"""") as EntryCheck.Ok).entry.day

    @Test
    fun readsAnEntry() {
        assertEquals(EntryCheck.Ok(Entry(false, 120_000L, "INR", today, "Groceries", "")), check(""))
    }

    @Test
    fun readsAnotherCurrency() {
        assertEquals("USD", (check(""","currency":"usd"""") as EntryCheck.Ok).entry.currency)
    }

    @Test
    fun convertsExactly() {
        assertEquals(106_313L, convert(1_250L, "USD", "INR", BigDecimal("85.05")))
        assertEquals(5_700L, convert(100L, "JPY", "INR", BigDecimal("0.57")))
        assertEquals(null, convert(100L, "USD", "INR", BigDecimal.ZERO))
    }

    @Test
    fun worksOutPastDays() {
        assertEquals(LocalDate.of(2027, 1, 1), day("yesterday"))
        assertEquals(LocalDate.of(2027, 1, 1), day("Friday"))
        assertEquals(LocalDate.of(2026, 12, 26), day("saturday"))
        assertEquals(LocalDate.of(2026, 12, 30), day("3 days ago"))
        assertEquals(LocalDate.of(2026, 12, 20), day("2026-12-20"))
    }

    @Test
    fun refusesWhatIsUnclear() {
        for (more in listOf(""","day":"tomorrow"""", ""","day":"2027-01-03"""", ""","total":"5"""", ""","note":5""", ""","currency":"rupees"""")) {
            assertTrue(more, check(more) is EntryCheck.Refused)
        }
        for (arguments in listOf("[]", "{", """{"kind":"loan","amount":"5","category":"x"}""",
            """{"kind":"expense","category":"x"}""", """{"kind":"expense","amount":"5"}""")) {
            assertTrue(arguments, checkEntry(arguments, today, "INR") is EntryCheck.Refused)
        }
    }
}
