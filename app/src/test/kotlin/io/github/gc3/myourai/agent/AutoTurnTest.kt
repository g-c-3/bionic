package io.github.gc3.myourai.agent

import io.github.gc3.myourai.providers.ApiKey
import io.github.gc3.myourai.providers.ProviderFailure
import org.junit.Assert.assertEquals
import org.junit.Test

class AutoTurnTest {
    private val key = ApiKey("1", "a", 1)
    private val failed = TurnEvent.Failed(key, ProviderFailure.Outage, null)
    private val done = TurnEvent.Finished("Hi")

    private fun run(vararg turns: Pair<String, List<TurnEvent>>) =
        takeAutoTurn(turns.map { it.first }) { id -> turns.first { it.first == id }.second.asSequence() }.toList()

    @Test
    fun movesOnAfterAnError() {
        val moved = TurnEvent.Moved(key, ProviderFailure.Outage, "b")
        assertEquals(listOf("a" to moved, "b" to done), run("a" to listOf(failed), "b" to listOf(done)))
    }

    @Test
    fun stopsAtTheFirstAnswer() {
        assertEquals(listOf("a" to done), run("a" to listOf(done), "b" to listOf(failed)))
    }

    @Test
    fun theLastErrorIsShownWhenNoneAnswers() {
        val skipped = listOf<TurnEvent>(TurnEvent.NoUsableKey)
        assertEquals(listOf("a" to failed), run("a" to listOf(failed), "b" to skipped))
        assertEquals(listOf("a" to TurnEvent.NoUsableKey), run("a" to skipped, "b" to skipped))
    }
}
