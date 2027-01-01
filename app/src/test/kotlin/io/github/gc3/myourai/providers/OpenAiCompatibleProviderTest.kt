package io.github.gc3.myourai.providers

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class OpenAiCompatibleProviderTest {
    private val request = ChatRequest("Be \"brief\"\n", listOf(ChatMessage(Role.USER, "Hi")))
    private var sent = ""
    private var closed = false

    private fun run(status: Int, body: String, retryAfter: Int? = null): List<ChatEvent> {
        val transport = HttpTransport { _, _, json ->
            sent = json
            HttpReply(status, retryAfter, body.reader().buffered()) { closed = true }
        }
        return OpenAiCompatibleProvider(transport, GROK) { "test" }.stream(request).toList()
    }

    @Test
    fun readsStreamAndCloses() {
        val body = """
            : keep alive

            data: {"choices":[{"delta":{"role":"assistant"}}]}
            data: {"choices":[{"delta":{"content":"Hel"},"finish_reason":null}]}
            data: {"choices":[{"delta":{"content":"lo \u00e9"},"finish_reason":"stop"}]}
            data: [DONE]
        """.trimIndent()
        val expected = listOf(ChatEvent.Delta("Hel"), ChatEvent.Delta("lo é"), ChatEvent.Done)
        assertEquals(expected, run(200, body))
        assertEquals(true, closed)
    }

    @Test
    fun sendsValidJson() {
        run(200, "")
        val messages = (parseJson(sent) as Map<*, *>)["messages"] as List<*>
        assertEquals("Be \"brief\"\n", (messages[0] as Map<*, *>)["content"])
        assertEquals("user", (messages[1] as Map<*, *>)["role"])
    }

    @Test
    fun joinsTheFunctionAskedFor() {
        val body = """
            data: {"choices":[{"delta":{"tool_calls":[{"index":0,"function":{"name":"set_alarm","arguments":""}}]}}]}
            data: {"choices":[{"delta":{"tool_calls":[{"index":0,"function":{"arguments":"{\"time\":"}}]}}]}
            data: {"choices":[{"delta":{"tool_calls":[{"index":1,"function":{"name":"open_app","arguments":"{}"}}]}}]}
            data: {"choices":[{"delta":{"tool_calls":[{"function":{"arguments":"\"07:00\"}"}}]},"finish_reason":"tool_calls"}]}
        """.trimIndent()
        val expected = listOf(ChatEvent.Called(ToolCall("set_alarm", """{"time":"07:00"}""")), ChatEvent.Done)
        assertEquals(expected, run(200, body))
    }

    @Test
    fun asksAgainWithoutFunctionsWhenRefused() {
        val bodies = mutableListOf<String>()
        val transport = HttpTransport { _, _, json ->
            bodies.add(json)
            val reply = if ("\"tools\"" in json) 404 to "{}" else 200 to "data: [DONE]"
            HttpReply(reply.first, null, reply.second.reader().buffered()) {}
        }
        val withTools = request.copy(tools = listOf(ToolSpec("a", "b", """{"type":"object"}""")))
        val events = OpenAiCompatibleProvider(transport, GROQ) { "test" }.stream(withTools).toList()
        assertEquals(listOf(ChatEvent.Done), events)
        assertEquals(2, bodies.size)
        assertEquals("a", ((((parseJson(bodies[0]) as Map<*, *>)["tools"] as List<*>)[0] as Map<*, *>)["function"] as Map<*, *>)["name"])
    }

    @Test
    fun sortsErrors() {
        assertEquals(ProviderFailure.RateLimited(5), failureOf(run(429, "{}", 5)))
        val spent = run(429, """{"error":{"code":"insufficient_quota"}}""")
        assertEquals(ProviderFailure.QuotaExhausted, failureOf(spent))
    }

    @Test
    fun keepsProviderWordsWithoutTheKey() {
        val event = run(403, "no credits\n for test").single() as ChatEvent.Failed
        assertEquals("403 no credits for ••••", event.detail)
        assertEquals(ProviderFailure.NoCredit, failureOf(run(403, "doesn't have any credits")))
    }

    private fun failureOf(events: List<ChatEvent>) = (events.single() as ChatEvent.Failed).failure

    @Test
    fun badOrShortStreamIsInterrupted() {
        val failed = listOf(ChatEvent.Failed(ProviderFailure.Interrupted))
        assertEquals(failed, run(200, "data: {broken"))
        assertEquals(failed, run(200, ""))
    }

    @Test
    fun noConnectionIsOffline() {
        val transport = HttpTransport { _, _, _ -> throw IOException() }
        val events = OpenAiCompatibleProvider(transport, GROK) { "test" }.stream(request).toList()
        assertEquals(listOf(ChatEvent.Failed(ProviderFailure.Offline)), events)
    }

    @Test
    fun metaUsesTheModelThatIsNotTrainedOn() {
        assertEquals("api.meta.ai", META.host)
        assertFalse(META.model.endsWith("-contributor"))
    }

    @Test
    fun openRouterStaysFreeAndRefusesDataCollection() {
        assertEquals("openrouter/free", OPENROUTER.model)
        assertEquals(mapOf("data_collection" to "deny"), (parseJson("{\"a\":0${OPENROUTER.extra}}") as Map<*, *>)["provider"])
    }
}
