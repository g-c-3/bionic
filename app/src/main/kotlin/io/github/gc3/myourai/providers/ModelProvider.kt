package io.github.gc3.myourai.providers

enum class Role { USER, ASSISTANT }

data class ChatMessage(val role: Role, val text: String)

/** A function the model may ask for. [parameters] is a JSON Schema. */
data class ToolSpec(val name: String, val description: String, val parameters: String)

/** What the model asked for, unchecked. */
data class ToolCall(val name: String, val arguments: String)

data class ChatRequest(
    val system: String,
    val messages: List<ChatMessage>,
    val tools: List<ToolSpec> = emptyList(),
)

sealed interface ChatEvent {
    data class Delta(val text: String) : ChatEvent
    data class Called(val call: ToolCall) : ChatEvent
    data object Done : ChatEvent
    /** [detail] is the provider's own words, for the screen only, with the key removed. */
    data class Failed(val failure: ProviderFailure, val detail: String? = null) : ChatEvent
}

/** The only way the app talks to a model. Adapters are the sole code that knows a provider. */
interface ModelProvider {
    /** Blocks while the reply streams, so collect it off the main thread. */
    fun stream(request: ChatRequest): Sequence<ChatEvent>
}
