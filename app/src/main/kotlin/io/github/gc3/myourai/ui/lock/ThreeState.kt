package io.github.gc3.myourai.ui.lock

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.gc3.myourai.security.QUESTIONS
import io.github.gc3.myourai.security.SealedFile
import io.github.gc3.myourai.security.Step
import io.github.gc3.myourai.security.ThreeStep
import io.github.gc3.myourai.ui.chat.ChatSession
import java.io.File
import java.security.SecureRandom
import kotlin.random.asKotlinRandom

/** What is being typed to make a new lock. Kept only while the app is in front, never saved by the system. */
class LockDraft {
    var step by mutableStateOf(0)
    var passcode by mutableStateOf("")
    val questions = mutableStateListOf(*Array(QUESTIONS) { "" })
    val answers = mutableStateListOf(*Array(QUESTIONS) { "" })
    val colours = mutableStateListOf<Int>()
}

/** Whether the browsed things are open. Leaving the app or turning the screen off closes them. */
object ThreeState {
    var open by mutableStateOf(false)
        private set

    /** The lock may be replaced: it was just passed, or the reset wait is over and the phone proved the owner. */
    var replacing by mutableStateOf(false)

    var draft by mutableStateOf(LockDraft())
        private set

    /** The order of the steps and the question stay until a try is finished, so leaving cannot draw easier ones. */
    var order by mutableStateOf(draw())
        private set
    var question by mutableStateOf(SecureRandom().nextInt(QUESTIONS))
        private set

    /** Which step is shown, and what was given so far. */
    var turn by mutableStateOf(0)
    var digits = ""
    var answer = ""
    var colour = -1
    var colourTurn = 0

    /** On the monotonic clock: no try is checked before this. */
    var waitUntil = 0L

    fun open() {
        close()
        open = true
    }

    fun close() {
        open = false
        replacing = false
        draft = LockDraft()
        clearTry()
        ChatSession.hidePast()
    }

    private fun clearTry() {
        turn = 0
        digits = ""
        answer = ""
        colour = -1
    }

    fun nextTry() {
        clearTry()
        order = draw()
        question = SecureRandom().nextInt(QUESTIONS)
    }

    fun secondsLeft(): Int = ((waitUntil - SystemClock.elapsedRealtime() + 999) / 1000).coerceAtLeast(0).toInt()

    private fun draw() = Step.entries.shuffled(SecureRandom().asKotlinRandom())
}

class ThreeStore(private val context: Context) {
    private val file = SealedFile(File(context.filesDir, "three.sealed"), "myour_three")

    /** Null when none was made. Throws when it cannot be read. */
    fun load(): ThreeStep? = file.read()?.let { ThreeStep.decode(it) }

    /** False when nothing was written. */
    fun save(lock: ThreeStep): Boolean = try {
        file.write(lock.encode())
        true
    } catch (e: Exception) {
        Log.w("MyourLock", "lock not saved: ${e.javaClass.simpleName}")
        false
    }

    /** Without a lock and without a phone screen lock there is nothing to ask and no way to make one. */
    fun needed(): Boolean = PhoneCheck.hasScreenLock(context) || runCatching { load() != null }.getOrDefault(true)

    fun bootCount() = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)
}
