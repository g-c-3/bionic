package io.github.gc3.myourai.providers

import java.io.IOException

data class Endpoint(
    val id: String,
    val name: String,
    val company: String,
    val baseUrl: String,
    val model: String,
    /** Extra fields for every request, as JSON members starting with a comma. */
    val extra: String = "",
) {
    val host: String get() = baseUrl.removePrefix("https://").substringBefore('/')
}

/** From the provider's documentation (decision 25). */
val GROK = Endpoint("grok", "Grok", "xAI", "https://api.grok.com/v1", "grok-4.7")
val GEMINI = Endpoint(
    "gemini",
    "Gemini",
    "Google",
    "https://generativelanguage.googleapis.com/v1beta/openai",
    "gemini-3.5-flash-lite",
)
val GROQ = Endpoint("groq", "Groq", "Groq", "https://api.groq.com/openai/v1", "openai/gpt-oss-120b")
// The standard model: Meta trains on what is sent to its "-contributor" ones.
val META = Endpoint("meta", "Meta", "Meta", "https://api.meta.ai/v1", "muse-spark-1.3")
// Free models only, and only from companies that do not collect what is sent (decision 42).
val OPENROUTER = Endpoint(
    "openrouter",
    "OpenRouter",
    "OpenRouter",
    "https://openrouter.ai/api/v1",
    "openrouter/free",
    ""","provider":{"data_collection":"deny"}""",
)
/** The order Auto tries them in (decision 44). */
val ENDPOINTS = listOf(GROQ, GEMINI, OPENROUTER, GROK, META)

private const val NO_TOOLS = "No phone actions are available for this reply, so say you cannot do them just now."

/** The Chat Completions format, streamed. [key] is read for each call and never kept. */
class OpenAiCompatibleProvider(
    private val transport: HttpTransport,
    private val endpoint: Endpoint,
    private val key: () -> String,
) : ModelProvider {
    override fun stream(request: ChatRequest): Sequence<ChatEvent> = sequence {
        var outcome: ChatEvent = ChatEvent.Failed(ProviderFailure.Offline)
        var plain = false
        try {
            val headers = mapOf(
                "Authorization" to "Bearer ${key().trim()}",
                "Content-Type" to "application/json",
            )
            var asked = request
            do {
                plain = false
                transport.post("${endpoint.baseUrl}/chat/completions", headers, body(asked)).use { reply ->
                outcome = ChatEvent.Failed(ProviderFailure.Interrupted)
                if (reply.status !in 200..299) {
                    val error = runCatching { reply.body.readText() }.getOrDefault("")
                    val spent = "insufficient_quota" in error
                    // xAI's answer for a team that has never bought credit, as seen on a device.
                    val unpaid = reply.status == 403 && "any credits" in error
                    val failure = if (unpaid) {
                        ProviderFailure.NoCredit
                    } else if (wrongKey400(endpoint, reply.status, error)) {
                        ProviderFailure.KeyRejected
                    } else {
                        failureFor(reply.status, spent, reply.retryAfterSeconds)
                    }
                    outcome = ChatEvent.Failed(failure, detail(reply.status, error))
                    // A model or route that takes no functions refuses the whole request: ask without them.
                    plain = asked.tools.isNotEmpty() && (reply.status == 400 || reply.status == 404) &&
                        failure is ProviderFailure.Other
                    return@use
                }
                var name = ""
                val arguments = StringBuilder()
                while (true) {
                    val line = reply.body.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data == "[DONE]") {
                        outcome = ChatEvent.Done
                        break
                    }
                    val chunk = parseJson(data) as? Map<*, *> ?: continue
                    if (chunk["error"] != null) break
                    val choice = (chunk["choices"] as? List<*>)?.firstOrNull() as? Map<*, *> ?: continue
                    val delta = choice["delta"] as? Map<*, *>
                    // Only the first function asked for is taken. Its arguments come in pieces.
                    for (part in delta?.get("tool_calls") as? List<*> ?: emptyList<Any>()) {
                        val call = part as? Map<*, *> ?: continue
                        if (((call["index"] as? Double) ?: 0.0) != 0.0) continue
                        val function = call["function"] as? Map<*, *> ?: continue
                        (function["name"] as? String)?.takeIf { it.isNotEmpty() }?.let { name = it }
                        (function["arguments"] as? String)?.let { arguments.append(it) }
                    }
                    val text = delta?.get("content") as? String
                    if (!text.isNullOrEmpty()) yield(ChatEvent.Delta(text))
                    if (choice["finish_reason"] != null) {
                        outcome = ChatEvent.Done
                        break
                    }
                }
                if (outcome == ChatEvent.Done && name.isNotEmpty()) {
                    yield(ChatEvent.Called(ToolCall(name, arguments.toString())))
                }
            }
                if (plain) asked = request.copy(system = request.system + "\n" + NO_TOOLS, tools = emptyList())
            } while (plain)
        } catch (e: IOException) {
            // The outcome already says whether a reply had started.
        } catch (e: IllegalArgumentException) {
            // A reply that is not valid JSON, or a key that cannot be sent.
        }
        yield(outcome)
    }

    private fun detail(status: Int, body: String): String {
        val secret = key().trim()
        val safe = if (secret.isEmpty()) body else body.replace(secret, "••••")
        return "$status ${safe.replace(Regex("\\s+"), " ").take(300)}".trim()
    }

    private fun body(request: ChatRequest): String {
        val messages = buildList {
            add("system" to request.system)
            request.messages.forEach { add(it.role.name.lowercase() to it.text) }
        }.joinToString(",") { (role, text) -> """{"role":"$role","content":${jsonString(text)}}""" }
        val tools = request.tools.joinToString(",") {
            """{"type":"function","function":{"name":${jsonString(it.name)},""" +
                """"description":${jsonString(it.description)},"parameters":${it.parameters}}}"""
        }
        val offered = if (tools.isEmpty()) "" else ""","tools":[$tools]"""
        return """{"model":${jsonString(endpoint.model)},"stream":true,"messages":[$messages]$offered${endpoint.extra}}"""
    }
}
