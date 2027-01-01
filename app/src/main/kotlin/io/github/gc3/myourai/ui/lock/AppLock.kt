package io.github.gc3.myourai.ui.lock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.gc3.myourai.security.AppPasscode
import io.github.gc3.myourai.security.LockAfter
import io.github.gc3.myourai.security.SealedFile
import java.io.File
import java.security.SecureRandom

/** Whether the app is locked. Lives as long as the process, so a new start is locked and a rotation is not. */
object AppLock {
    var locked by mutableStateOf(true)
        private set

    /** Goes up each time the app is left. */
    var visit by mutableStateOf(0)
        private set

    /** The phone's own lock proved the owner, who may now choose a new passcode. */
    var resetting by mutableStateOf(false)

    /** On the monotonic clock: no try is checked before this. */
    var waitUntil = 0L

    /** When the app was left, on the monotonic clock. */
    private var leftAt: Long? = null

    private var watching = false

    fun left(after: LockAfter) {
        resetting = false
        visit++
        leftAt = SystemClock.elapsedRealtime()
        if (after == LockAfter.AT_ONCE) lock()
    }

    fun returned(after: LockAfter) {
        leftAt?.let { if (after.locks(SystemClock.elapsedRealtime() - it)) lock() }
        leftAt = null
    }

    /** The screen turning off locks, whether or not the app is in front, when that is the choice. */
    fun watchScreen(context: Context) {
        if (watching) return
        watching = true
        val app = context.applicationContext
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (LockPrefs(app).after == LockAfter.SCREEN_OFF) lock()
            }
        }
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        if (Build.VERSION.SDK_INT >= 33) {
            app.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            app.registerReceiver(receiver, filter)
        }
    }

    fun lock() {
        locked = true
        resetting = false
    }

    fun open() {
        locked = false
        resetting = false
    }

    fun startWait(seconds: Int) {
        waitUntil = SystemClock.elapsedRealtime() + seconds * 1000L
    }

    fun secondsLeft(): Int = ((waitUntil - SystemClock.elapsedRealtime() + 999) / 1000).coerceAtLeast(0).toInt()
}

/** The chosen auto-lock time: a setting, not a record. */
class LockPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("lock", Context.MODE_PRIVATE)

    var after: LockAfter
        get() = LockAfter.from(prefs.getString("after", null))
        set(value) = prefs.edit().putString("after", value.name).apply()
}

sealed interface Saved {
    data object None : Saved
    data object Unreadable : Saved
    class Code(val code: AppPasscode) : Saved
}

class PasscodeStore(context: Context) {
    private val file = SealedFile(File(context.filesDir, "lock.sealed"), "myour_lock")

    fun load(): Saved = try {
        file.read()?.let { Saved.Code(AppPasscode.decode(it)) } ?: Saved.None
    } catch (e: Exception) {
        Log.w("MyourLock", "passcode unreadable: ${e.javaClass.simpleName}")
        Saved.Unreadable
    }

    /** False when nothing was written. */
    fun save(code: AppPasscode): Boolean = try {
        file.write(code.encode())
        true
    } catch (e: Exception) {
        Log.w("MyourLock", "passcode not saved: ${e.javaClass.simpleName}")
        false
    }

    fun make(digits: String) = AppPasscode.make(digits, ByteArray(16).also { SecureRandom().nextBytes(it) })
}
