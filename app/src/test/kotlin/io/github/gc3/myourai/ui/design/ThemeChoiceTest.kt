package io.github.gc3.myourai.ui.design

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeChoiceTest {
    @Test
    fun onlyPhoneFollowsThePhone() {
        assertEquals(listOf(false, false, true), ThemeChoice.entries.map { it.isDark(false) })
        assertEquals(listOf(true, false, true), ThemeChoice.entries.map { it.isDark(true) })
    }

    @Test
    fun unknownSavedTextFollowsThePhone() {
        assertEquals(ThemeChoice.PHONE, ThemeChoice.named(null))
        assertEquals(ThemeChoice.PHONE, ThemeChoice.named("sepia"))
        assertEquals(ThemeChoice.DARK, ThemeChoice.named("DARK"))
    }
}
