package io.github.gc3.myourai.agent

import io.github.gc3.myourai.providers.ChatEvent
import io.github.gc3.myourai.providers.ChatRequest
import io.github.gc3.myourai.providers.FakeProvider
import io.github.gc3.myourai.providers.ProviderFailure
import org.junit.Assert.assertEquals
import org.junit.Test

class ReplyTest {
    private fun run(vararg events: ChatEvent) =
        replies(FakeProvider(*events).stream(ChatRequest("", emptyList()))).toList()

    @Test
    fun joinsStreamedText() {
        val states = run(ChatEvent.Delta("Hel"), ChatEvent.Delta("lo"), ChatEvent.Done, ChatEvent.Delta("late"))
        assertEquals(Reply("Hello", finished = true), states.last())
        assertEquals(3, states.size)
    }

    @Test
    fun keepsTextOnFailure() {
        val last = run(ChatEvent.Delta("Hi"), ChatEvent.Failed(ProviderFailure.Outage)).last()
        assertEquals(Reply("Hi", failure = ProviderFailure.Outage), last)
    }

    @Test
    fun cutStreamIsAFailure() =
        assertEquals(ProviderFailure.Interrupted, run(ChatEvent.Delta("Hi")).last().failure)
}
