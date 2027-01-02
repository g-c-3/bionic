package io.github.gc3.myourai.money

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Currency

/** How many decimals an ISO 4217 currency has; null when [code] is not a currency. */
fun decimalsOf(code: String): Int? = try {
    Currency.getInstance(code).defaultFractionDigits.takeIf { it >= 0 }
} catch (e: IllegalArgumentException) {
    null
}

/** [minor] of [from] in [to], where one [from] is [rate] of [to]. Halves round up. Null when it cannot be done. */
fun convert(minor: Long, from: String, to: String, rate: BigDecimal): Long? {
    val fromDecimals = decimalsOf(from) ?: return null
    val toDecimals = decimalsOf(to) ?: return null
    if (rate.signum() <= 0) return null
    val result = BigDecimal.valueOf(minor, fromDecimals).multiply(rate)
        .setScale(toDecimals, RoundingMode.HALF_UP).unscaledValue()
    return if (result.bitLength() < 64) result.toLong() else null
}
