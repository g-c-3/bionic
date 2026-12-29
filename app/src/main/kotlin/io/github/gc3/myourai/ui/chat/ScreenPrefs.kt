package io.github.gc3.myourai.ui.chat

import android.content.Context

/** What the chat screen shows. Holds a count and a switch, never any message. */
class ScreenPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("screen", Context.MODE_PRIVATE)

    /** How many saved exchanges, oldest first, are cleared from the screen. */
    var hidden: Int
        get() = prefs.getInt("hidden", 0)
        set(value) = prefs.edit().putInt("hidden", value).apply()

    var clearOnClose: Boolean
        get() = prefs.getBoolean("clearOnClose", false)
        set(value) = prefs.edit().putBoolean("clearOnClose", value).apply()
}
