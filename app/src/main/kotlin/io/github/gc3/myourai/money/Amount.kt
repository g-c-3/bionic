package io.github.gc3.myourai.money

import java.math.BigDecimal

// Commas must group thousands (1,000,000) or lakhs (10,00,000), so that "12,50" is never read as 1250.
private val AMOUNT = Regex(
    "(\\d+|\\d{1,3}(?:,\\d{3})+|\\d{1,2}(?:,\\d{2})*,\\d{3})(\\.\\d+)?\\s*(k|thousand|lakhs?|crores?|million)?",
)

private fun factor(word: String): BigDecimal = BigDecimal(
    when {
        word.isEmpty() -> 1L
        word == "k" || word == "thousand" -> 1_000L
        word.startsWith("lakh") -> 100_000L
        word.startsWith("crore") -> 10_000_000L
        else -> 1_000_000L
    },
)

/**
 * An amount as said, in minor units (paise, cents). [decimals] is how many the currency has. Null when it is not a
 * positive amount that fits exactly: it is then asked for again, never rounded or guessed.
 */
fun minorUnits(said: String, decimals: Int): Long? {
    val found = AMOUNT.matchEntire(said.trim().lowercase()) ?: return null
    val (whole, part, word) = found.destructured
    val minor = BigDecimal(whole.replace(",", "") + part).multiply(factor(word)).movePointRight(decimals)
    return try {
        minor.longValueExact().takeIf { it > 0 }
    } catch (e: ArithmeticException) {
        null
    }
}
