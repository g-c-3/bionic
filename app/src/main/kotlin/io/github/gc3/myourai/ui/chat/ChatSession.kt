package io.github.gc3.myourai.ui.chat

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.gc3.myourai.R
import io.github.gc3.myourai.agent.DEFAULT_NAME
import io.github.gc3.myourai.agent.TurnEvent
import io.github.gc3.myourai.agent.personaPrompt
import io.github.gc3.myourai.agent.takeTurn
import io.github.gc3.myourai.providers.ChatMessage
import io.github.gc3.myourai.providers.ChatRequest
import io.github.gc3.myourai.providers.Endpoint
import io.github.gc3.myourai.providers.KeyRing
import io.github.gc3.myourai.providers.OpenAiCompatibleProvider
import io.github.gc3.myourai.providers.Role
import io.github.gc3.myourai.providers.UrlTransport
import io.github.gc3.myourai.providers.keyLabel
import io.github.gc3.myourai.security.KeyBook
import io.github.gc3.myourai.ui.keys.failureMessage
import kotlin.concurrent.thread

/** Only the latest messages go out, to spare free limits. */
private const val SENT_HISTORY = 20

data class Line(val text: String, val role: Role?)

/** The chat lives in memory only until there is an encrypted database. */
object ChatSession {
    val lines = mutableStateListOf<Line>()
    var draft by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set
    var typed by mutableStateOf("")
    var chosen by mutableStateOf<String?>(null)
    private val history = mutableListOf<ChatMessage>()
    private var ring = KeyRing()

    fun send(context: Context, endpoint: Endpoint, book: KeyBook) {
        val question = typed.trim()
        if (question.isEmpty() || busy) return
        // Keys added or removed since the last turn start fresh.
        if (ring.slots.map { it.key } != book.ring.slots.map { it.key }) ring = book.ring
        typed = ""
        busy = true
        lines.add(Line(question, Role.USER))
        val messages = history.takeLast(SENT_HISTORY) + ChatMessage(Role.USER, question)
        val request = ChatRequest(personaPrompt(DEFAULT_NAME), messages)
        val main = context.mainExecutor
        val turn = takeTurn(
            ring,
            endpoint.id,
            System::currentTimeMillis,
            { key -> OpenAiCompatibleProvider(UrlTransport(), endpoint) { book.secret(key.id) }.stream(request) },
            { changed -> main.execute { ring = changed } },
        )
        thread {
            for (event in turn) main.execute { apply(context, endpoint, question, event) }
        }
    }

    private fun apply(context: Context, endpoint: Endpoint, question: String, event: TurnEvent) {
        when (event) {
            is TurnEvent.Writing -> draft = event.text
            is TurnEvent.Finished -> {
                lines.add(Line(event.text, Role.ASSISTANT))
                history.add(ChatMessage(Role.USER, question))
                history.add(ChatMessage(Role.ASSISTANT, event.text))
                end()
            }
            is TurnEvent.Switched -> {
                draft = ""
                val why = failureMessage(context, endpoint, keyLabel(endpoint.name, event.from), event.failure)
                val next = context.getString(R.string.chat_using, keyLabel(endpoint.name, event.to))
                lines.add(Line("$why $next", null))
            }
            is TurnEvent.Failed -> {
                val label = keyLabel(endpoint.name, event.key)
                val why = failureMessage(context, endpoint, label, event.failure)
                val detail = event.detail?.let { "\n" + context.getString(R.string.test_reply, endpoint.company, it) }
                lines.add(Line(why + detail.orEmpty(), null))
                giveBack(question)
            }
            TurnEvent.NoUsableKey -> {
                lines.add(Line(context.getString(R.string.chat_no_key, endpoint.name), null))
                giveBack(question)
            }
        }
    }

    /** A question that got no answer returns to the box, ready to send again. */
    private fun giveBack(question: String) {
        if (typed.isEmpty()) typed = question
        end()
    }

    private fun end() {
        draft = ""
        busy = false
    }
}
