package io.github.gc3.myourai.money

import io.github.gc3.myourai.providers.parseJson
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.LocalDate

/** An expense or income that passed the check. Nothing is saved until the user confirms it. */
data class Entry(
    val income: Boolean, val amountMinor: Long, val currency: String, val day: LocalDate, val category: String, val note: String,
)

sealed interface EntryCheck {
    data class Ok(val entry: Entry) : EntryCheck
    data class Refused(val reason: String) : EntryCheck
}

private val ALLOWED = setOf("kind", "amount", "currency", "day", "category", "note")
private val DAYS_AGO = Regex("(\\d{1,3}) days? ago")

/** The schema check for a proposed entry. The amount and day are read here, never by the model. */
fun checkEntry(arguments: String, today: LocalDate, home: String): EntryCheck {
    fun no(reason: String) = EntryCheck.Refused(reason)
    if (arguments.length > 2000) return no("arguments too long")
    val given = try {
        parseJson(arguments) as? Map<*, *>
    } catch (e: IllegalArgumentException) {
        null
    } ?: return no("arguments are not a JSON object")
    if (given.keys.any { it !in ALLOWED }) return no("allowed arguments: ${ALLOWED.joinToString()}")
    val text = given.entries.associate { (key, value) ->
        val said = (value as? String)?.trim() ?: return no("$key must be text")
        if (said.length > 100 || said.any { it.isISOControl() }) return no("$key is too long or has line breaks")
        key as String to said
    }
    val income = when (text["kind"]) {
        "expense" -> false
        "income" -> true
        else -> return no("kind must be expense or income")
    }
    val code = text["currency"].orEmpty().ifEmpty { home }.uppercase()
    val decimals = decimalsOf(code) ?: return no("currency must be a 3-letter code such as USD")
    val amount = minorUnits(text["amount"].orEmpty(), decimals) ?: return no("amount is missing or unclear")
    val day = pastDay(text["day"].orEmpty().lowercase(), today) ?: return no("day is unclear")
    if (day > today) return no("that day is in the future")
    val category = text["category"].orEmpty().ifEmpty { return no("category is missing") }
    return EntryCheck.Ok(Entry(income, amount, code, day, category, text["note"].orEmpty()))
}

/** Empty or "today", "yesterday", a weekday (the last one before today), "N days ago" or YYYY-MM-DD. */
private fun pastDay(said: String, today: LocalDate): LocalDate? {
    if (said.isEmpty() || said == "today") return today
    if (said == "yesterday") return today.minusDays(1)
    DAYS_AGO.matchEntire(said)?.let { return today.minusDays(it.groupValues[1].toLong()) }
    DayOfWeek.entries.firstOrNull { it.name.lowercase() == said }?.let {
        return today.minusDays((today.dayOfWeek.value - it.value + 6) % 7 + 1L)
    }
    return try {
        LocalDate.parse(said)
    } catch (e: DateTimeException) {
        null
    }
}
