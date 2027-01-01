package io.github.gc3.myourai.agent

import io.github.gc3.myourai.providers.ApiKey
import io.github.gc3.myourai.providers.ChatEvent
import io.github.gc3.myourai.providers.KeyRing
import io.github.gc3.myourai.providers.ProviderFailure
import io.github.gc3.myourai.providers.ToolCall

sealed interface TurnEvent {
    /** The whole answer so far. */
    data class Writing(val text: String) : TurnEvent
    data class Finished(val text: String, val call: ToolCall? = null) : TurnEvent
    /** The answer starts again on [to]; drop what [from] wrote. */
    data class Switched(val from: ApiKey, val failure: ProviderFailure, val to: ApiKey) : TurnEvent
    /** Another company takes over (see [takeAutoTurn]); drop what was written. */
    data class Moved(val key: ApiKey, val failure: ProviderFailure, val to: String) : TurnEvent
    data class Failed(val key: ApiKey, val failure: ProviderFailure, val detail: String?) : TurnEvent
    data object NoUsableKey : TurnEvent
}

private val ProviderFailure.isTheKeys: Boolean
    get() = this == ProviderFailure.KeyRejected || this == ProviderFailure.QuotaExhausted ||
        this == ProviderFailure.NoCredit || this is ProviderFailure.RateLimited

/** One answer from one company, moving to its next key when a key is the problem (decision 26). */
fun takeTurn(
    start: KeyRing,
    providerId: String,
    now: () -> Long,
    ask: (ApiKey) -> Sequence<ChatEvent>,
    keep: (KeyRing) -> Unit,
): Sequence<TurnEvent> = sequence {
    var ring = start
    val tried = mutableSetOf<String>()
    var key = ring.next(providerId, now())
    if (key == null) yield(TurnEvent.NoUsableKey)
    while (key != null) {
        val current = key
        key = null
        tried += current.id
        ring = ring.used(current)
        keep(ring)
        for (reply in replies(ask(current))) {
            val failure = reply.failure
            if (failure != null) {
                ring = ring.failed(current.id, failure, now())
                keep(ring)
                val other = ring.next(providerId, now())?.takeIf { failure.isTheKeys && it.id !in tried }
                if (other == null) {
                    yield(TurnEvent.Failed(current, failure, reply.detail))
                } else {
                    yield(TurnEvent.Switched(current, failure, other))
                    key = other
                }
            } else if (reply.finished) {
                yield(TurnEvent.Finished(reply.text, reply.call))
            } else {
                yield(TurnEvent.Writing(reply.text))
            }
        }
    }
}
