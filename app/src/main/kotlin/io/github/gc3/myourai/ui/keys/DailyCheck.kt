package io.github.gc3.myourai.ui.keys

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.gc3.myourai.providers.ENDPOINTS
import io.github.gc3.myourai.providers.KeyHealth
import io.github.gc3.myourai.providers.UrlTransport
import io.github.gc3.myourai.providers.checkKey
import io.github.gc3.myourai.providers.keyLabel
import io.github.gc3.myourai.security.KeystoreVault
import java.time.LocalDate
import kotlin.concurrent.thread

private const val ON = "on"
private const val DAY = "day"
private const val REFUSED = "refused"
/** Refused keys whose notice on the chat screen was put away until the next check. */
private const val HIDDEN = "hidden"

/**
 * The once-a-day look at the saved keys, off until switched on. Runs only as the app opens, and only with companies
 * the user has already agreed to send to. Keeps the ids of refused keys, never a key.
 */
object DailyCheck {
    var changes by mutableStateOf(0)
        private set
    private var running = false

    private fun prefs(context: Context) = context.getSharedPreferences("key-check", Context.MODE_PRIVATE)

    fun isOn(context: Context): Boolean {
        changes
        return prefs(context).getBoolean(ON, false)
    }

    fun turn(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(ON, on).remove(DAY).apply()
        changes++
        run(context)
    }

    /** The ids of keys that a check or a test found refused. */
    fun refusedIds(context: Context): Set<String> {
        changes
        return prefs(context).getStringSet(REFUSED, null).orEmpty()
    }

    /** The names of the saved keys that the chat screen's notice is about. */
    fun notice(context: Context): List<String> {
        val ids = refusedIds(context) - prefs(context).getStringSet(HIDDEN, null).orEmpty()
        if (ids.isEmpty()) return emptyList()
        val book = runCatching { KeystoreVault(context).load() }.getOrNull() ?: return emptyList()
        return book.ring.slots.filter { it.key.id in ids }.mapNotNull { slot ->
            ENDPOINTS.firstOrNull { it.id == slot.key.providerId }?.let { keyLabel(it.name, slot.key) }
        }
    }

    fun flag(context: Context, id: String) {
        prefs(context).edit().putStringSet(REFUSED, refusedIds(context) + id).apply()
        changes++
    }

    /** Takes a key off the notice, as when a test of it has just worked. */
    fun clear(context: Context, id: String) {
        val ids = prefs(context).getStringSet(REFUSED, null).orEmpty()
        if (id in ids) {
            prefs(context).edit().putStringSet(REFUSED, ids - id).apply()
            changes++
        }
    }

    fun hide(context: Context) {
        prefs(context).edit().putStringSet(HIDDEN, refusedIds(context)).apply()
        changes++
    }

    fun run(context: Context, today: String = LocalDate.now().toString()) {
        val app = context.applicationContext
        val prefs = prefs(app)
        if (running || !prefs.getBoolean(ON, false) || prefs.getString(DAY, null) == today) return
        val book = runCatching { KeystoreVault(app).load() }.getOrNull() ?: return
        val wanted = book.ring.slots.mapNotNull { slot ->
            val endpoint = ENDPOINTS.firstOrNull { it.id == slot.key.providerId } ?: return@mapNotNull null
            if (endpoint.id !in book.consented && "chat:${endpoint.id}" !in book.consented) return@mapNotNull null
            Triple(slot.key.id, endpoint, book.secret(slot.key.id))
        }
        if (wanted.isEmpty()) return
        running = true
        thread {
            val probe = UrlTransport()
            val found = wanted.associate { (id, endpoint, secret) -> id to checkKey(probe, endpoint, secret) }
            app.mainExecutor.execute {
                running = false
                // Switched off while it ran, or nothing could be reached: try again at a later opening.
                if (!prefs.getBoolean(ON, false) || found.values.all { it == KeyHealth.UNKNOWN }) return@execute
                val refused = prefs.getStringSet(REFUSED, null).orEmpty() +
                    found.filterValues { it == KeyHealth.REJECTED }.keys -
                    found.filterValues { it == KeyHealth.FINE }.keys
                prefs.edit().putString(DAY, today).putStringSet(REFUSED, refused).remove(HIDDEN).apply()
                changes++
            }
        }
    }
}
