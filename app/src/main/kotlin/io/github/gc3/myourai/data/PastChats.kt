package io.github.gc3.myourai.data

import java.time.Instant
import java.time.ZoneId

/** A request to see saved chats. It is answered on the phone, without a model. */
data class PastRequest(val topic: String?, val daysAgo: Long?)

private const val SHOWN = 10

private val REQUEST = Regex(
    "(?:(?:can|could|will) you |please )*show (?:me )?(?:(?:the|our|my|all) )*(?:(?:previous|earlier|past|old|last) )?" +
        "(?:chats?|conversations?|messages)(?: (?:about|on|mentioning) (.+?))?(?: (?:from )?(today|yesterday))?" +
        "(?: please)?[.?! ]*",
    RegexOption.IGNORE_CASE,
)

private val SMALL_WORDS = setOf("a", "an", "the", "my", "our")

/** Null when [text] is an ordinary message. Only the whole message counts, so questions are not caught. */
fun pastRequest(text: String): PastRequest? {
    val match = REQUEST.matchEntire(text.trim()) ?: return null
    val (topic, day) = match.destructured
    return PastRequest(
        topic.trim().ifEmpty { null },
        when (day.lowercase()) {
            "today" -> 0L
            "yesterday" -> 1L
            else -> null
        },
    )
}

/** The latest saved exchanges that fit, oldest first. A topic matches by its words, not its meaning. */
fun find(saved: List<Exchange>, request: PastRequest, now: Long, zone: ZoneId): List<Exchange> {
    val day = request.daysAgo?.let { Instant.ofEpochMilli(now).atZone(zone).toLocalDate().minusDays(it) }
    val words = request.topic.orEmpty().lowercase().split(' ').filter { it.isNotEmpty() && it !in SMALL_WORDS }
    return saved.filter { exchange ->
        val text = "${exchange.question} ${exchange.answer}".lowercase()
        (day == null || Instant.ofEpochMilli(exchange.savedAt).atZone(zone).toLocalDate() == day) &&
            words.all { it in text }
    }.takeLast(SHOWN)
}
