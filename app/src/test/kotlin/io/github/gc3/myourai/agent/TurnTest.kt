package io.github.gc3.myourai.agent

import io.github.gc3.myourai.providers.ChatEvent
import io.github.gc3.myourai.providers.KeyRing
import io.github.gc3.myourai.providers.ProviderFailure
import org.junit.Assert.assertEquals
import org.junit.Test

class TurnTest {
    private val ring = KeyRing().add("a", "groq").add("b", "groq")

    private fun run(vararg answers: Pair<String, ChatEvent>): List<TurnEvent> {
        val by = answers.toMap()
        return takeTurn(ring, "groq", { 0L }, { sequenceOf(by.getValue(it.id), ChatEvent.Done) }, {}).toList()
    }

    @Test
    fun movesToNextKeyWhenOneIsSpent() {
        val events = run(
            "a" to ChatEvent.Failed(ProviderFailure.RateLimited(0)),
            "b" to ChatEvent.Delta("Hi"),
        )
        assertEquals("b", (events.first() as TurnEvent.Switched).to.id)
        assertEquals(TurnEvent.Finished("Hi"), events.last())
    }

    @Test
    fun stopsWhenEveryKeyWasTried() {
        val limit = ChatEvent.Failed(ProviderFailure.RateLimited(0))
        val events = run("a" to limit, "b" to limit)
        assertEquals(2, events.size)
        assertEquals("b", (events.last() as TurnEvent.Failed).key.id)
    }

    @Test
    fun outageDoesNotUseAnotherKey() {
        val events = run("a" to ChatEvent.Failed(ProviderFailure.Outage))
        assertEquals("a", (events.single() as TurnEvent.Failed).key.id)
    }
}
