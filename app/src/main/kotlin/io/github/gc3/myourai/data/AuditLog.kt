package io.github.gc3.myourai.data

import io.github.gc3.myourai.providers.jsonString
import io.github.gc3.myourai.providers.parseJson

/** The oldest entries drop off past this. */
const val MAX_LOG = 200

enum class Outcome(val key: String) { SENT("sent"), FAILED("failed"), CANCELLED("cancelled") }

/** One action the user was asked about, and what came of it. */
data class LogEntry(val at: Long, val what: String, val outcome: Outcome)

/** Oldest first. */
data class AuditLog(val entries: List<LogEntry> = emptyList()) {
    fun add(entry: LogEntry): AuditLog = AuditLog((entries + entry).takeLast(MAX_LOG))

    fun encode(): String = entries.joinToString(",", "[", "]") {
        """{"at":${it.at},"what":${jsonString(it.what)},"outcome":${jsonString(it.outcome.key)}}"""
    }

    companion object {
        /** Throws on anything it did not write, so that a damaged log is never written over. */
        fun decode(text: String): AuditLog = AuditLog(
            requireNotNull(parseJson(text) as? List<*>).map { item ->
                val entry = requireNotNull(item as? Map<*, *>)
                LogEntry(
                    requireNotNull(entry["at"] as? Double).toLong(),
                    requireNotNull(entry["what"] as? String),
                    requireNotNull(Outcome.entries.firstOrNull { it.key == entry["outcome"] }),
                )
            },
        )
    }
}
