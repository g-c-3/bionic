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
