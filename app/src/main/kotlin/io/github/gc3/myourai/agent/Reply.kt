package io.github.gc3.myourai.agent

import io.github.gc3.myourai.providers.ChatEvent
import io.github.gc3.myourai.providers.ProviderFailure
import io.github.gc3.myourai.providers.ToolCall

data class Reply(
    val text: String = "",
    val finished: Boolean = false,
    val failure: ProviderFailure? = null,
    val detail: String? = null,
    val call: ToolCall? = null,
)

/** Each state of a reply as it streams. The last one is finished or has a failure. */
fun replies(events: Sequence<ChatEvent>): Sequence<Reply> = sequence {
    var reply = Reply()
    for (event in events) {
        reply = when (event) {
            is ChatEvent.Delta -> reply.copy(text = reply.text + event.text)
            is ChatEvent.Called -> reply.copy(call = event.call)
            ChatEvent.Done -> reply.copy(finished = true)
            is ChatEvent.Failed -> reply.copy(failure = event.failure, detail = event.detail)
        }
        yield(reply)
        if (reply.finished || reply.failure != null) return@sequence
    }
    yield(reply.copy(failure = ProviderFailure.Interrupted))
}
