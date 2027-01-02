package io.github.gc3.myourai.providers

import java.io.IOException
import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExchangeRatesTest {
    private val day = LocalDate.of(2027, 1, 2)
    private val good = """{"date":"2027-01-01","base":"USD","quote":"INR","rate":90.25}"""

    private fun answering(status: Int, body: String) =
        Frankfurter { _, _ -> HttpReply(status, null, body.reader().buffered()) }

    @Test
    fun readsARate() {
        var asked = ""
        val source = Frankfurter { url, headers ->
            asked = url + headers
            HttpReply(200, null, good.reader().buffered())
        }
        assertEquals(Rate(BigDecimal("90.25"), LocalDate.of(2027, 1, 1)), source.rate("USD", "INR", day))
        assertEquals("https://api.frankfurter.dev/v2/rate/USD/INR?date=2027-01-02{}", asked)
    }

    @Test
    fun givesNothingWhenUnsure() {
        assertNull("status", answering(404, good).rate("USD", "INR", day))
        assertNull("other pair", answering(200, good).rate("EUR", "INR", day))
        assertNull("later day", answering(200, good).rate("USD", "INR", LocalDate.of(2026, 12, 1)))
        assertNull("not json", answering(200, "<html>").rate("USD", "INR", day))
        assertNull("no network", Frankfurter { _, _ -> throw IOException() }.rate("USD", "INR", day))
        assertNull("bad code", answering(200, good).rate("U/D", "INR", day))
    }
}
