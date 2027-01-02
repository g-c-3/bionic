package io.github.gc3.myourai.ui.chat

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.gc3.myourai.R
import io.github.gc3.myourai.agent.Action
import io.github.gc3.myourai.agent.Checked
import io.github.gc3.myourai.agent.PHONE_TOOLS
import io.github.gc3.myourai.agent.checkCall
import io.github.gc3.myourai.agent.matchingApps
import io.github.gc3.myourai.data.AuditStore
import io.github.gc3.myourai.data.LogEntry
import io.github.gc3.myourai.data.Outcome
import io.github.gc3.myourai.providers.ToolCall
import io.github.gc3.myourai.tools.AndroidActions
import io.github.gc3.myourai.tools.PhoneApp
import java.time.LocalDateTime
import io.github.gc3.myourai.agent.Conversation
import io.github.gc3.myourai.agent.SUMMARY_GAP
import io.github.gc3.myourai.agent.Summary
import io.github.gc3.myourai.agent.newNotes
import io.github.gc3.myourai.agent.replies
import io.github.gc3.myourai.agent.summaryDue
import io.github.gc3.myourai.agent.summaryRequest
import io.github.gc3.myourai.agent.summaryText
import io.github.gc3.myourai.data.ChatStore
import io.github.gc3.myourai.data.EncryptedChatStore
import io.github.gc3.myourai.data.Exchange
import io.github.gc3.myourai.data.MemoryStore
import io.github.gc3.myourai.data.PastRequest
import io.github.gc3.myourai.data.SummaryStore
import io.github.gc3.myourai.data.noteBook
import io.github.gc3.myourai.data.find
import io.github.gc3.myourai.agent.TurnEvent
import io.github.gc3.myourai.agent.takeAutoTurn
import io.github.gc3.myourai.agent.personaPrompt
import io.github.gc3.myourai.agent.takeTurn
import io.github.gc3.myourai.providers.Endpoint
import io.github.gc3.myourai.providers.KeyRing
import io.github.gc3.myourai.providers.ProviderFailure
import io.github.gc3.myourai.providers.OpenAiCompatibleProvider
import io.github.gc3.myourai.providers.Role
import io.github.gc3.myourai.providers.UrlTransport
import io.github.gc3.myourai.providers.keyLabel
import io.github.gc3.myourai.security.KeyBook
import io.github.gc3.myourai.ui.keys.failureMessage
import java.text.DateFormat
import java.time.ZoneId
import java.util.Date
import java.util.concurrent.Executors
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking

/** [from] is the small print under a bubble. A [note] comes from the app and is not a problem. */
data class Line(val text: String, val role: Role?, val from: String? = null, val note: Boolean = false, val old: Boolean = false)

private const val MAX_CHOICES = 5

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
    /** A fact waiting for the user's yes. */
    var proposed by mutableStateOf<String?>(null)
        private set
    /** An action waiting for the user's tap, with the apps it could mean. */
    data class Waiting(val question: String, val action: Action, val apps: List<PhoneApp>)

    var waiting by mutableStateOf<Waiting?>(null)
        private set
    private val conversation = Conversation()
    private var ring = KeyRing()

    /** False until the saved chat is on screen, so that nothing is added ahead of it. */
    var ready by mutableStateOf(false)
        private set
    private var store: ChatStore? = null
    private val disk = Executors.newSingleThreadExecutor()

    /** Every saved exchange; the first [hidden] are cleared from the screen but kept. */
    private val saved = mutableStateListOf<Exchange>()
    private var hidden = 0
    private var clearOnLoad = false
    val hasSaved: Boolean get() = saved.isNotEmpty()

    /** The summary of older chat, if one was made. */
    var summary by mutableStateOf<Summary?>(null)
        private set
    /** A summary is being asked for now. */
    var summarising by mutableStateOf(false)
        private set
    /** How many exchanges there were when a summary last failed, to wait before trying again. */
    private var summaryFailedAt by mutableStateOf<Int?>(null)
    val summaryFailed: Boolean get() = summaryFailedAt != null
    val savedCount: Int get() = saved.size
    /** Changes when the saved chat is deleted, so that a late summary of it is dropped. */
    private var chatNumber = 0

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
        val summaries = SummaryStore(context.applicationContext)
        disk.execute {
            val found = runCatching { summaries.load() }
            found.exceptionOrNull()?.let { Log.e("MyourStore", it.javaClass.name) }
            context.mainExecutor.execute { summary = found.getOrNull() }
        }
    }

    /** Clears what is on screen. Everything stays saved, and the assistant still has it. */
    fun clearScreen(context: Context) {
        hidden = saved.size
        ScreenPrefs(context).hidden = hidden
        lines.clear()
    }

    private fun showSaved() {
        lines.clear()
        conversation.clear()
        saved.forEachIndexed { index, exchange ->
            conversation.answered(exchange.question, exchange.answer)
            if (index >= hidden) {
                lines.add(Line(exchange.question, Role.USER))
                lines.add(Line(exchange.answer, Role.ASSISTANT))
            }
        }
    }

    fun propose(fact: String) {
        if (busy || !ready) return
        lines.add(Line(typed.trim(), Role.USER))
        typed = ""
        proposed = fact
    }

    /** Saves the proposed fact when [save] is true. Nothing is saved without it. */
    fun answerProposal(context: Context, save: Boolean) {
        val fact = proposed ?: return
        proposed = null
        val note = if (!save) {
            R.string.memory_not_saved
        } else {
            runCatching {
                val store = MemoryStore(context)
                val memory = store.load()
                if (memory.isFull) {
                    R.string.memory_full
                } else {
                    store.save(memory.add(fact))
                    R.string.memory_saved
                }
            }.getOrDefault(R.string.memory_failed)
        }
        lines.add(Line(context.getString(note), null, note = note != R.string.memory_failed))
    }

    /** Puts matching saved chats on screen. Nothing is sent or saved. */
    fun showPast(context: Context, request: PastRequest) {
        if (busy || !ready) return
        lines.add(Line(typed.trim(), Role.USER))
        typed = ""
        val found = find(saved, request, System.currentTimeMillis(), ZoneId.systemDefault())
        if (found.isEmpty()) {
            lines.add(Line(context.getString(R.string.past_none), null, note = true))
            return
        }
        lines.add(Line(context.getString(R.string.past_found), null, note = true))
        val dates = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        for (exchange in found) {
            lines.add(Line(exchange.question, Role.USER, dates.format(Date(exchange.savedAt)), old = true))
            lines.add(Line(exchange.answer, Role.ASSISTANT, old = true))
        }
    }

    /** Takes old chats that were looked up off the screen again. */
    fun hidePast() {
        lines.removeAll { it.old }
    }

    /** Removes the saved chat; the screen is cleared only once that has worked. */
    fun clear(context: Context) {
        val current = store ?: return
        ready = false
        chatNumber++
        val summaries = SummaryStore(context.applicationContext)
        // The summary goes first: it must never outlive the chat it was made from.
        // Notes not yet kept came from this chat and go with it.
        if (runCatching { noteBook(context).dropWaiting() }.isFailure) {
            lines.add(Line(context.getString(R.string.chat_delete_failed), null))
            ready = true
            return
        }
        onDisk(context, R.string.chat_delete_failed, {
            summaries.delete()
            current.clear()
        }) {
            summary = null
            summaryFailedAt = null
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
        val facts = runCatching { MemoryStore(context).load().facts }.getOrDefault(emptyList())
        val earlier = summary?.takeIf { ScreenPrefs(context).summarise && it.upTo <= saved.size }?.text
        // The question before too, so that "where does she live?" still finds her.
        val asked = listOfNotNull(saved.lastOrNull()?.question, question).joinToString(" ")
        val notes = runCatching { noteBook(context).relevant(asked) }
            .onFailure { Log.e("MyourStore", it.javaClass.name) }
            .getOrDefault(emptyList())
        val persona = personaPrompt(book.assistantName, book.userName, book.formality, facts, earlier, notes, LocalDateTime.now())
        val request = conversation.request(persona, question, PHONE_TOOLS)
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
            for ((id, event) in turn) main.execute { apply(context, endpoints, book, id, question, event) }
        }
    }

    private fun apply(context: Context, endpoints: List<Endpoint>, book: KeyBook, id: String, question: String, event: TurnEvent) {
        val endpoint = endpoints.first { it.id == id }
        when (event) {
            is TurnEvent.Writing -> draft = event.text
            is TurnEvent.Finished -> {
                val from = endpoint.name.takeIf { endpoints.size > 1 }
                val call = event.call
                if (call == null) {
                    lines.add(Line(event.text, Role.ASSISTANT, from))
                    keep(context, question, event.text)
                } else {
                    if (event.text.isNotBlank()) lines.add(Line(event.text, Role.ASSISTANT, from))
                    act(context, question, call)
                }
                end()
                summariseIfDue(context.applicationContext, endpoint, book)
            }
            is TurnEvent.Switched -> {
                draft = ""
                val why = failureMessage(context, endpoint, keyLabel(endpoint.name, event.from), event.failure)
                val next = context.getString(R.string.chat_using, keyLabel(endpoint.name, event.to))
                lines.add(Line("$why $next", null))
            }
            // Silent: the answer names the company that gave it.
            is TurnEvent.Moved -> draft = ""
            is TurnEvent.Failed -> {
                val label = keyLabel(endpoint.name, event.key)
                val why = failureMessage(context, endpoint, label, event.failure)
                val detail = event.detail?.takeIf { event.failure is ProviderFailure.Other }?.let { "\n" + context.getString(R.string.test_reply, endpoint.company, it) }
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

    private fun keep(context: Context, question: String, answer: String) {
        conversation.answered(question, answer)
        val exchange = Exchange(question, answer, System.currentTimeMillis())
        saved.add(exchange)
        store?.let { current -> onDisk(context, R.string.chat_save_failed, { current.add(exchange) }) {} }
    }

    /** Checks what the model asked for. Nothing happens on the phone before [answerAction]. */
    private fun act(context: Context, question: String, call: ToolCall) {
        when (val checked = checkCall(call.name, call.arguments, LocalDateTime.now())) {
            is Checked.Refused -> {
                lines.add(Line(context.getString(R.string.action_refused, checked.reason), null))
                if (typed.isEmpty()) typed = question
            }
            is Checked.Ok -> {
                val action = checked.action
                var apps = emptyList<PhoneApp>()
                if (action is Action.OpenApp) {
                    val all = AndroidActions(context).apps()
                    val names = matchingApps(action.name, all.map { it.name }).toSet()
                    apps = all.filter { it.name in names }.take(MAX_CHOICES)
                    if (apps.isEmpty()) {
                        lines.add(Line(context.getString(R.string.action_no_app, action.name), null))
                        return
                    }
                }
                waiting = Waiting(question, action, apps)
            }
        }
    }

    /** [app] is the one tapped, for opening an app. [yes] false means nothing is done. */
    fun answerAction(context: Context, yes: Boolean, app: PhoneApp? = null) {
        val current = waiting ?: return
        waiting = null
        if (!yes) {
            note(context, current.question, context.getString(R.string.action_cancelled), true)
            record(context, actionText(context, current.action), Outcome.CANCELLED)
            return
        }
        val phone = AndroidActions(context)
        val done = when (val action = current.action) {
            is Action.Alarm -> phone.alarm(action)
            is Action.Event -> phone.event(action)
            is Action.OpenApp -> app != null && phone.open(app)
        }
        val what = actionText(context, current.action, app)
        val text = context.getString(if (done) R.string.action_handed else R.string.action_failed, what)
        note(context, current.question, text, done)
        record(context, what, if (done) Outcome.SENT else Outcome.FAILED)
    }

    private fun record(context: Context, what: String, outcome: Outcome) {
        val entry = LogEntry(System.currentTimeMillis(), what, outcome)
        if (runCatching { AuditStore(context).add(entry) }.isFailure) {
            lines.add(Line(context.getString(R.string.activity_save_failed), null))
        }
    }

    private fun note(context: Context, question: String, text: String, good: Boolean) {
        lines.add(Line(text, null, note = good))
        keep(context, question, text)
    }

    /**
     * Sums up older messages with the company that just answered, when the user has turned this on.
     * It stays silent when it fails, and marks no key, so it never gets in the way of the chat.
     */
    private fun summariseIfDue(context: Context, endpoint: Endpoint, book: KeyBook) {
        if (summarising || !ScreenPrefs(context).summarise) return
        if (summaryFailedAt?.let { saved.size < it + SUMMARY_GAP } == true) return
        val before = summary?.takeIf { it.upTo <= saved.size }
        val due = summaryDue(saved.size, before?.upTo ?: 0) ?: return
        val key = ring.next(endpoint.id, System.currentTimeMillis()) ?: return
        val request = summaryRequest(before?.text, saved.slice(due))
        val secret = book.secret(key.id)
        val asked = chatNumber
        val main = context.mainExecutor
        summarising = true
        thread {
            val reply = runCatching {
                replies(OpenAiCompatibleProvider(UrlTransport(), endpoint) { secret }.stream(request)).last()
            }.getOrNull()
            val text = reply?.takeIf { it.finished }?.let { summaryText(it.text) }
            main.execute {
                summarising = false
                if (asked != chatNumber) return@execute
                if (text == null) {
                    summaryFailedAt = saved.size
                } else {
                    summaryFailedAt = null
                    val made = Summary(text, due.last + 1)
                    summary = made
                    // Waiting notes are only ever written on the main thread, so two changes cannot cross.
                    runCatching { noteBook(context).propose(newNotes(reply.text)) }
                        .onFailure { Log.e("MyourStore", it.javaClass.name) }
                    val summaries = SummaryStore(context)
                    disk.execute {
                        runCatching { summaries.save(made) }.onFailure { Log.e("MyourStore", it.javaClass.name) }
                    }
                }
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
