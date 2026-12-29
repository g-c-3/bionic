package io.github.gc3.myourai.ui.chat

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.gc3.myourai.R
import io.github.gc3.myourai.agent.Conversation
import io.github.gc3.myourai.data.ChatStore
import io.github.gc3.myourai.data.EncryptedChatStore
import io.github.gc3.myourai.data.Exchange
import io.github.gc3.myourai.agent.TurnEvent
import io.github.gc3.myourai.agent.personaPrompt
import io.github.gc3.myourai.agent.takeTurn
import io.github.gc3.myourai.providers.Endpoint
import io.github.gc3.myourai.providers.KeyRing
import io.github.gc3.myourai.providers.OpenAiCompatibleProvider
import io.github.gc3.myourai.providers.Role
import io.github.gc3.myourai.providers.UrlTransport
import io.github.gc3.myourai.providers.keyLabel
import io.github.gc3.myourai.security.KeyBook
import io.github.gc3.myourai.ui.keys.failureMessage
import java.util.concurrent.Executors
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking

data class Line(val text: String, val role: Role?)

/** The chat on screen. Answered questions are saved, encrypted. */
object ChatSession {
    val lines = mutableStateListOf<Line>()
    var draft by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set
    var typed by mutableStateOf("")
    var chosen by mutableStateOf<String?>(null)
    private val conversation = Conversation()
    private var ring = KeyRing()

    /** False until the saved chat is on screen, so that nothing is added ahead of it. */
    var ready by mutableStateOf(false)
        private set
    private var store: ChatStore? = null
    private val disk = Executors.newSingleThreadExecutor()

    fun open(context: Context) {
        if (store != null) return
        val opened = EncryptedChatStore(context.applicationContext, System::currentTimeMillis)
        store = opened
        onDisk(context, R.string.chat_store_unreadable, { opened.load() }) { saved ->
            for (exchange in saved) {
                lines.add(Line(exchange.question, Role.USER))
                lines.add(Line(exchange.answer, Role.ASSISTANT))
                conversation.answered(exchange.question, exchange.answer)
            }
        }
    }

    /** Removes the saved chat; the screen is cleared only once that has worked. */
    fun clear(context: Context) {
        val current = store ?: return
        ready = false
        onDisk(context, R.string.chat_delete_failed, { current.clear() }) {
            lines.clear()
            conversation.clear()
        }
    }

    private fun <T> onDisk(context: Context, problem: Int, work: suspend () -> T, done: (T) -> Unit) {
        val main = context.mainExecutor
        disk.execute {
            val result = runCatching { runBlocking { work() } }
            // Only the kind of failure is logged, never what was being stored.
            result.exceptionOrNull()?.let { Log.e("MyourStore", it.javaClass.name) }
            main.execute {
                result.onSuccess(done).onFailure { lines.add(Line(context.getString(problem), null)) }
                ready = true
            }
        }
    }

    fun send(context: Context, endpoint: Endpoint, book: KeyBook) {
        val question = typed.trim()
        if (question.isEmpty() || busy || !ready) return
        // Keys added or removed since the last turn start fresh.
        if (ring.slots.map { it.key } != book.ring.slots.map { it.key }) ring = book.ring
        typed = ""
        busy = true
        lines.add(Line(question, Role.USER))
        val request = conversation.request(personaPrompt(book.assistantName, book.userName, book.formality), question)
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
                conversation.answered(question, event.text)
                store?.let { current ->
                    onDisk(context, R.string.chat_save_failed, { current.add(Exchange(question, event.text)) }) {}
                }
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
