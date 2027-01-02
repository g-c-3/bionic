package io.github.gc3.myourai.providers

import io.github.gc3.myourai.money.decimalsOf
import java.io.IOException
import java.math.BigDecimal
import java.time.DateTimeException
import java.time.LocalDate

/** One unit of the asked currency in the other, and the day the rate is from. */
data class Rate(val value: BigDecimal, val day: LocalDate)

fun interface RateSource {
    /** Null when no rate can be had; the user then types it. */
    fun rate(from: String, to: String, day: LocalDate): Rate?
}

/** Connection register 4: sends the two currency codes and the day, nothing else. */
class Frankfurter(private val http: HttpProbe) : RateSource {
    override fun rate(from: String, to: String, day: LocalDate): Rate? {
        if (decimalsOf(from) == null || decimalsOf(to) == null) return null
        return try {
            http.get("https://api.frankfurter.dev/v2/rate/$from/$to?date=$day", emptyMap()).use { reply ->
                if (reply.status == 200) read(reply.body.readText(), from, to, day) else null
            }
        } catch (e: IOException) {
            null
        }
    }

    private fun read(body: String, from: String, to: String, asked: LocalDate): Rate? = try {
        val given = parseJson(body) as? Map<*, *>
        val value = (given?.get("rate") as? Double)?.takeIf { it > 0 && it.isFinite() }
        val day = (given?.get("date") as? String)?.let(LocalDate::parse)
        if (value == null || day == null || day > asked || given["base"] != from || given["quote"] != to) {
            null
        } else {
            Rate(BigDecimal.valueOf(value), day)
        }
    } catch (e: IllegalArgumentException) {
        null
    } catch (e: DateTimeException) {
        null
    }
}
