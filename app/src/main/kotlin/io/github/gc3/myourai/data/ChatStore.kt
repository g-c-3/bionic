package io.github.gc3.myourai.data

/** A question that was answered. */
data class Exchange(val question: String, val answer: String, val savedAt: Long = 0)

/** The saved chat. Every call throws when the storage cannot be used. */
interface ChatStore {
    /** Oldest first. */
    suspend fun load(): List<Exchange>

    suspend fun add(exchange: Exchange)

    suspend fun clear()
}
