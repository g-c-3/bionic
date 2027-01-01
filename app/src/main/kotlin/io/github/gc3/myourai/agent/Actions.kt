package io.github.gc3.myourai.agent

import io.github.gc3.myourai.providers.ToolSpec
import io.github.gc3.myourai.providers.parseJson
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** What the model may ask the phone to do. Nothing here runs anything. */
sealed interface Action {
    data class Alarm(val time: LocalTime, val label: String) : Action
    /** [time] is null for an all-day event. */
    data class Event(val title: String, val day: LocalDate, val time: LocalTime?, val minutes: Int) : Action
    data class OpenApp(val name: String) : Action
}

sealed interface Checked {
    data class Ok(val action: Action) : Checked
    /** [reason] goes back to the model so it can ask or try again. */
    data class Refused(val reason: String) : Checked
}

private fun schema(properties: String, required: String) =
    """{"type":"object","properties":{$properties},"required":[$required]}"""

private fun field(name: String, about: String, type: String = "string") =
    """"$name":{"type":"$type","description":"$about"}"""

/** What the model is told it may ask for; [checkCall] holds it to this. */
val PHONE_TOOLS = listOf(
    ToolSpec(
        "set_alarm",
        "Set an alarm in the phone's clock app.",
        schema(field("time", "24-hour HH:MM") + "," + field("label", "Short name, optional"), "\"time\""),
    ),
    ToolSpec(
        "add_event",
        "Add an event to the user's calendar.",
        schema(
            field("title", "Short title") + "," +
                field("day", "As the user said it: today, tomorrow, a weekday, in N days, or YYYY-MM-DD") + "," +
                field("time", "Start, 24-hour HH:MM; leave out for all day") + "," +
                field("minutes", "Length, optional", "integer"),
            "\"title\",\"day\"",
        ),
    ),
    ToolSpec("open_app", "Open an app on the phone.", schema(field("name", "The app's name"), "\"name\"")),
)

private class Refusal(val reason: String) : Exception()

private const val MAX_TEXT = 100
private const val MAX_ARGUMENTS = 2000

/** The schema check for one tool call. Dates are worked out here from [now], never by the model. */
fun checkCall(tool: String, arguments: String, now: LocalDateTime): Checked = try {
    if (arguments.length > MAX_ARGUMENTS) throw Refusal("arguments too long")
    val given = try {
        parseJson(arguments) as? Map<*, *>
    } catch (e: IllegalArgumentException) {
        null
    } ?: throw Refusal("arguments are not a JSON object")
    Checked.Ok(
        when (tool) {
            "set_alarm" -> alarm(given.only("time", "label"))
            "add_event" -> event(given.only("title", "day", "time", "minutes"), now)
            "open_app" -> Action.OpenApp(given.only("name").text("name"))
            else -> throw Refusal("no such tool")
        },
    )
} catch (e: Refusal) {
    Checked.Refused(e.reason)
}

private fun Map<*, *>.only(vararg names: String): Map<*, *> {
    if (keys.any { it !in names }) throw Refusal("allowed arguments: ${names.joinToString()}")
    return this
}

private fun Map<*, *>.optional(name: String): String? {
    val value = this[name] ?: return null
    val text = (value as? String)?.trim() ?: throw Refusal("$name must be text")
    if (text.length > MAX_TEXT || text.any { it.isISOControl() }) throw Refusal("$name is too long or has line breaks")
    return text.ifEmpty { null }
}

private fun Map<*, *>.text(name: String) = optional(name) ?: throw Refusal("$name is missing")

private val CLOCK = Regex("([01]?\\d|2[0-3]):([0-5]\\d)")

private fun clock(text: String): LocalTime {
    val found = CLOCK.matchEntire(text) ?: throw Refusal("time must be 24-hour HH:MM")
    return LocalTime.of(found.groupValues[1].toInt(), found.groupValues[2].toInt())
}

private fun alarm(given: Map<*, *>) = Action.Alarm(clock(given.text("time")), given.optional("label").orEmpty())

private fun event(given: Map<*, *>, now: LocalDateTime): Action.Event {
    val title = given.text("title")
    val day = day(given.text("day"), now.toLocalDate())
    val time = given.optional("time")?.let { clock(it) }
    val past = if (time == null) day < now.toLocalDate() else day.atTime(time) < now
    if (past) throw Refusal("that is in the past")
    val minutes = when (val value = given["minutes"]) {
        null -> 60
        is Double -> value.toInt().takeIf { it.toDouble() == value && it in 1..1440 }
        else -> null
    } ?: throw Refusal("minutes must be a whole number from 1 to 1440")
    return Action.Event(title, day, time, minutes)
}

private val IN_DAYS = Regex("in (\\d{1,3}) days?")

/** "today", "tomorrow", a weekday (the next one after today), "in 3 days" or YYYY-MM-DD. */
private fun day(text: String, today: LocalDate): LocalDate {
    val said = text.lowercase()
    if (said == "today") return today
    if (said == "tomorrow") return today.plusDays(1)
    IN_DAYS.matchEntire(said)?.let { return today.plusDays(it.groupValues[1].toLong()) }
    DayOfWeek.entries.firstOrNull { it.name.lowercase() == said }?.let {
        return today.plusDays((it.value - today.dayOfWeek.value + 6) % 7 + 1L)
    }
    return try {
        LocalDate.parse(said)
    } catch (e: DateTimeException) {
        throw Refusal("day must be today, tomorrow, a weekday, \"in N days\" or YYYY-MM-DD")
    }
}

/** The installed app names that [wanted] can mean: exact ones first, otherwise those containing it. */
fun matchingApps(wanted: String, installed: List<String>): List<String> {
    fun plain(text: String) = text.lowercase().filter { it.isLetterOrDigit() }
    val asked = plain(wanted)
    if (asked.isEmpty()) return emptyList()
    return installed.filter { plain(it) == asked }.ifEmpty { installed.filter { asked in plain(it) } }
}
