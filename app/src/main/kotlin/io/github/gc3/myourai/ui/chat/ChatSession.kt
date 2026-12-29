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
import io.github.gc3.myourai.agent.takeAutoTurn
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

/** [from] names the company that answered, when Auto chose it. */
data class Line(val text: String, val role: Role?, val from: String? = null)

/** The choice that tries each company in turn. */
const val AUTO = "auto"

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

    /** Every saved exchange; the first [hidden] are cleared from the screen but kept. */
    private val saved = mutableStateListOf<Exchange>()
    var hidden by mutableStateOf(0)
        private set
    private var clearOnLoad = false
    val hasSaved: Boolean get() = saved.isNotEmpty()

    /** The app was opened anew, not brought back to the front or turned. */
    fun startedAnew(context: Context) {
        if (!ScreenPrefs(context).clearOnClose) return
        if (store == null) clearOnLoad = true else if (ready && !busy) clearScreen(context)
    }

    fun open(context: Context) {
        if (store != null) return
        val opened = EncryptedChatStore(context.applicationContext, System::currentTimeMillis)
        val prefs = ScreenPrefs(context)
        store = opened
        onDisk(context, R.string.chat_store_unreadable, { opened.load() }) { exchanges ->
            saved.addAll(exchanges)
            hidden = if (clearOnLoad) saved.size else prefs.hidden.coerceIn(0, saved.size)
            prefs.hidden = hidden
            showSaved()
        }
    }

    /** Clears what is on screen. Nothing saved is removed, and cleared messages are not sent again. */
    fun clearScreen(context: Context) {
        hidden = saved.size
        ScreenPrefs(context).hidden = hidden
        showSaved()
    }

    fun showEarlier(context: Context) {
        hidden = 0
        ScreenPrefs(context).hidden = 0
        showSaved()
    }

    private fun showSaved() {
        lines.clear()
        conversation.clear()
        for (exchange in saved.drop(hidden)) {
            lines.add(Line(exchange.question, Role.USER))
            lines.add(Line(exchange.answer, Role.ASSISTANT))
            conversation.answered(exchange.question, exchange.answer)
        }
    }

    /** Removes the saved chat; the screen is cleared only once that has worked. */
    fun clear(context: Context) {
        val current = store ?: return
        ready = false
        onDisk(context, R.string.chat_delete_failed, { current.clear() }) {
            saved.clear()
            hidden = 0
            ScreenPrefs(context).hidden = 0
            showSaved()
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

    /** Asks the first of [endpoints]; with more than one, moves on when one fails. */
    fun send(context: Context, endpoints: List<Endpoint>, book: KeyBook) {
        val question = typed.trim()
        if (question.isEmpty() || busy || !ready || endpoints.isEmpty()) return
        // Keys added or removed since the last turn start fresh.
        if (ring.slots.map { it.key } != book.ring.slots.map { it.key }) ring = book.ring
        typed = ""
        busy = true
        lines.add(Line(question, Role.USER))
        val request = conversation.request(personaPrompt(book.assistantName, book.userName, book.formality), question)
        val main = context.mainExecutor
        // Read by the next company on the same thread that changed it.
        var latest = ring
        val turn = takeAutoTurn(endpoints.map { it.id }) { id ->
            val endpoint = endpoints.first { it.id == id }
            takeTurn(
                latest,
                id,
                System::currentTimeMillis,
                { key -> OpenAiCompatibleProvider(UrlTransport(), endpoint) { book.secret(key.id) }.stream(request) },
                { changed ->
                    latest = changed
                    main.execute { ring = changed }
                },
            )
        }
        thread {
            for ((id, event) in turn) main.execute { apply(context, endpoints, id, question, event) }
        }
    }

    private fun apply(context: Context, endpoints: List<Endpoint>, id: String, question: String, event: TurnEvent) {
        val endpoint = endpoints.first { it.id == id }
        when (event) {
            is TurnEvent.Writing -> draft = event.text
            is TurnEvent.Finished -> {
                lines.add(Line(event.text, Role.ASSISTANT, endpoint.name.takeIf { endpoints.size > 1 }))
                conversation.answered(question, event.text)
                val exchange = Exchange(question, event.text)
                saved.add(exchange)
                store?.let { current ->
                    onDisk(context, R.string.chat_save_failed, { current.add(exchange) }) {}
                }
                end()
            }
            is TurnEvent.Switched -> {
                draft = ""
                val why = failureMessage(context, endpoint, keyLabel(endpoint.name, event.from), event.failure)
                val next = context.getString(R.string.chat_using, keyLabel(endpoint.name, event.to))
                lines.add(Line("$why $next", null))
            }
            is TurnEvent.Moved -> {
                draft = ""
                val why = failureMessage(context, endpoint, keyLabel(endpoint.name, event.key), event.failure)
                val name = endpoints.first { it.id == event.to }.name
                lines.add(Line("$why ${context.getString(R.string.chat_using, name)}", null))
            }
            is TurnEvent.Failed -> {
                val label = keyLabel(endpoint.name, event.key)
                val why = failureMessage(context, endpoint, label, event.failure)
                val detail = event.detail?.let { "\n" + context.getString(R.string.test_reply, endpoint.company, it) }
                lines.add(Line(why + detail.orEmpty(), null))
                giveBack(question)
            }
            TurnEvent.NoUsableKey -> {
                val name = if (endpoints.size > 1) context.getString(R.string.chat_auto) else endpoint.name
                lines.add(Line(context.getString(R.string.chat_no_key, name), null))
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
