package io.github.gc3.myourai.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class KeyBookTest {
    @Test
    fun survivesSaveAndLoad() {
        val book = KeyBook().add("a", "grok", " se\"cret ").add("b", "grok", "two").remove("b").consent("gemini")
        val loaded = KeyBook.decode(book.encode())
        assertEquals("se\"cret", loaded.secret("a"))
        assertEquals(setOf("gemini"), loaded.consented)
        assertEquals(3, loaded.add("c", "grok", "x").ring.slots.last().key.number)
    }

    @Test
    fun oldConsentCoversOnlyGrok() {
        val old = """{"consented":true,"highest":{},"keys":[]}"""
        assertEquals(setOf("grok"), KeyBook.decode(old).consented)
    }

    @Test
    fun damagedTextIsRefused() {
        assertThrows(Exception::class.java) { KeyBook.decode("""{"keys":[{}]}""") }
    }
}
