package io.github.gc3.myourai.agent

import io.github.gc3.myourai.providers.ChatMessage
import io.github.gc3.myourai.providers.ChatRequest
import io.github.gc3.myourai.providers.Role
import io.github.gc3.myourai.providers.ToolSpec

/** Only the latest messages go out, to spare free limits. */
private const val SENT_HISTORY = 20

/** What was said so far. A question that got no answer is not kept. */
class Conversation {
    private val history = mutableListOf<ChatMessage>()

    fun request(system: String, question: String, tools: List<ToolSpec> = emptyList()): ChatRequest =
        ChatRequest(system, history.takeLast(SENT_HISTORY) + ChatMessage(Role.USER, question), tools)

    fun clear() = history.clear()

    fun answered(question: String, answer: String) {
        history.add(ChatMessage(Role.USER, question))
        history.add(ChatMessage(Role.ASSISTANT, answer))
    }
}
