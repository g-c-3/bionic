package io.github.gc3.myourai.data

import io.github.gc3.myourai.providers.jsonString
import io.github.gc3.myourai.providers.parseJson

const val MAX_FACTS = 50
private const val MAX_FACT = 200
/** Short enough that an answer and its label fit in one fact. */
const val MAX_ANSWER = 160

private val REQUEST = Regex(
    "(?:(?:can|could|will) you |please )*remember(?:(?: that|:) +| +(?=(?:my|i|i'm|i’m) ))(.+)",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
)

/** The thing the user asks to have remembered, or null for an ordinary message. */
fun factToRemember(text: String): String? {
    val trimmed = text.trim()
    if (trimmed.endsWith('?')) return null
    return REQUEST.matchEntire(trimmed)?.let { cleanFact(it.groupValues[1]) }?.ifEmpty { null }
}

/** One line of limited length. */
fun cleanFact(text: String): String =
    text.replace(Regex("[\\p{Cc}\\p{Zl}\\p{Zp}\\s]+"), " ").trim().take(MAX_FACT).trim()

/** Facts made from the answers to the getting-to-know-you questions. A blank answer makes none. */
fun aboutFacts(work: String, day: String, help: String): List<String> =
    listOf("My work or study" to work, "My usual day" to day, "I want help with" to help).mapNotNull { (label, answer) ->
        cleanFact(answer).take(MAX_ANSWER).trim().ifEmpty { null }?.let { "$label: $it" }
    }

/** What the user asked to have remembered, oldest first. */
data class Memory(val facts: List<String> = emptyList()) {
    val isFull: Boolean get() = facts.size >= MAX_FACTS

    /** Unchanged for empty text, a fact already there, or a full memory. */
    fun add(text: String): Memory {
        val fact = cleanFact(text)
        return if (fact.isEmpty() || fact in facts || isFull) this else Memory(facts + fact)
    }

    fun hasRoomFor(count: Int): Boolean = facts.size + count <= MAX_FACTS

    fun addAll(texts: List<String>): Memory = texts.fold(this, Memory::add)

    fun replace(old: String, text: String): Memory {
        val fact = cleanFact(text)
        return if (fact.isEmpty()) this else Memory(facts.map { if (it == old) fact else it }.distinct())
    }

    fun remove(fact: String): Memory = Memory(facts - fact)

    fun encode(): String = facts.joinToString(",", "[", "]") { jsonString(it) }

    companion object {
        fun decode(text: String): Memory {
            val list = requireNotNull(parseJson(text) as? List<*>)
            return Memory(list.map { requireNotNull(it as? String) })
        }
    }
}
