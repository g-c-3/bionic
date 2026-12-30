package io.github.gc3.myourai.ui.chat

import android.content.Context

/** Chat choices: a count, a switch and a company name, never any message. */
class ScreenPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("screen", Context.MODE_PRIVATE)

    /** How many saved exchanges, oldest first, are cleared from the screen. */
    var hidden: Int
        get() = prefs.getInt("hidden", 0)
        set(value) = prefs.edit().putInt("hidden", value).apply()

    /** [AUTO] or the id of the only company to use. */
    var company: String
        get() = prefs.getString("company", AUTO) ?: AUTO
        set(value) = prefs.edit().putString("company", value).apply()

    var clearOnClose: Boolean
        get() = prefs.getBoolean("clearOnClose", false)
        set(value) = prefs.edit().putBoolean("clearOnClose", value).apply()
}
