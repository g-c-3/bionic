package io.github.gc3.myourai.eval

import io.github.gc3.myourai.agent.Conversation
import io.github.gc3.myourai.agent.TurnEvent
import io.github.gc3.myourai.agent.personaPrompt
import io.github.gc3.myourai.agent.takeTurn
import io.github.gc3.myourai.providers.ChatEvent
import io.github.gc3.myourai.providers.FakeProvider
import io.github.gc3.myourai.providers.KeyRing
import io.github.gc3.myourai.providers.ProviderFailure
import io.github.gc3.myourai.providers.parseJson
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs every conversation in eval/ against the fake provider (decision 16). */
class ScriptedTest {
    @Test
    fun everyScriptHolds() {
        val scripts = File("../eval").listFiles { file -> file.extension == "json" }.orEmpty().sorted()
        assertTrue("no scripts in eval/", scripts.isNotEmpty())
        scripts.forEach(::play)
    }

    private fun play(file: File) {
        val script = parseJson(file.readText()).map()
        var ring = (1..script.getValue("keys").number()).fold(KeyRing()) { ring, n -> ring.add("$n", "fake") }
        val conversation = Conversation()
        val system = personaPrompt(script["assistant"] as? String ?: "", script["user"] as? String ?: "")
        script.getValue("turns").list().forEachIndexed { index, item ->
            val where = "${file.name}, turn ${index + 1}"
            val turn = item.map()
            val question = turn.getValue("say") as String
            val answers = turn.getValue("answers").list().map { it.map() }.associateBy { "${it.getValue("key").number()}" }
            val request = conversation.request(system, question)
            val asked = mutableListOf<Int>()
            val last = takeTurn(
                ring,
                "fake",
                { 0L },
                { key ->
                    asked += key.number
                    FakeProvider(*events(answers.getValue(key.id))).stream(request)
                },
                { ring = it },
            ).last()

            val expect = turn.getValue("expect").map()
            val (end, answer) = when (last) {
                is TurnEvent.Finished -> "answered" to last.text
                is TurnEvent.Failed -> last.failure.toString() to null
                TurnEvent.NoUsableKey -> "no_key" to null
                else -> "unfinished" to null
            }
            assertEquals(where, expect["end"], end)
            assertEquals(where, expect["answer"], answer)
            assertEquals(where, expect.getValue("asked").list().map { it.number() }, asked)
            assertEquals(where, expect.getValue("sent").number(), request.messages.size)
            if (answer != null) conversation.answered(question, answer)
        }
    }

    private fun events(answer: Map<String, Any?>): Array<ChatEvent> {
        val text = answer["text"]?.list().orEmpty().map { ChatEvent.Delta(it as String) }
        val end = when (val then = answer.getValue("then")) {
            "done" -> ChatEvent.Done
            "cut" -> null
            "rejected" -> ChatEvent.Failed(ProviderFailure.KeyRejected)
            "quota" -> ChatEvent.Failed(ProviderFailure.QuotaExhausted)
            "rate_limited" -> ChatEvent.Failed(ProviderFailure.RateLimited(null))
            "outage" -> ChatEvent.Failed(ProviderFailure.Outage)
            else -> error("unknown ending $then")
        }
        return (text + listOfNotNull(end)).toTypedArray()
    }

    @Suppress("UNCHECKED_CAST") // Keys of parsed JSON objects are always strings.
    private fun Any?.map() = this as Map<String, Any?>
    private fun Any?.list() = this as List<*>
    private fun Any?.number() = (this as Double).toInt()
}
