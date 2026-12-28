package io.github.gc3.myourai.ui.design

import android.content.Context

enum class ThemeChoice {
    PHONE, LIGHT, DARK;

    fun isDark(phoneIsDark: Boolean): Boolean = when (this) {
        PHONE -> phoneIsDark
        LIGHT -> false
        DARK -> true
    }

    companion object {
        /** Anything unknown, or nothing saved, follows the phone. */
        fun named(name: String?): ThemeChoice = entries.firstOrNull { it.name == name } ?: PHONE
    }
}

/** A plain setting with nothing personal in it, so it is kept outside the key file (decision 35). */
class ThemeStore(context: Context) {
    private val preferences = context.getSharedPreferences("look", Context.MODE_PRIVATE)

    fun load(): ThemeChoice = ThemeChoice.named(preferences.getString("theme", null))

    fun save(choice: ThemeChoice) = preferences.edit().putString("theme", choice.name).apply()
}
