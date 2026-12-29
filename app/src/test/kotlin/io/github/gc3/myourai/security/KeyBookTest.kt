package io.github.gc3.myourai.security

import io.github.gc3.myourai.agent.Formality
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
        val loaded = KeyBook.decode(old)
        assertEquals(setOf("grok"), loaded.consented)
        assertEquals("", loaded.assistantName)
    }

    @Test
    fun namesAreKeptThroughKeyChanges() {
        val book = KeyBook().withNames(" Nova\n", "Sam").add("a", "groq", "x").remove("a")
        val loaded = KeyBook.decode(book.encode())
        assertEquals("Nova" to "Sam", loaded.assistantName to loaded.userName)
    }

    @Test
    fun pronunciationIsKeptThroughKeyChanges() {
        val book = KeyBook().withNames("Gokul", "", " Go-cool ").add("a", "groq", "x").consent("groq")
        assertEquals("Go-cool", KeyBook.decode(book.encode()).pronunciation)
    }

    @Test
    fun formalityIsKeptAndOlderRecordsAreBalanced() {
        val book = KeyBook().withFormality(Formality.FORMAL).withNames("Nova", "Sam")
        assertEquals(Formality.FORMAL, KeyBook.decode(book.encode()).formality)
        assertEquals(Formality.BALANCED, KeyBook.decode("""{"consented":[],"highest":{},"keys":[]}""").formality)
    }

    @Test
    fun damagedTextIsRefused() {
        assertThrows(Exception::class.java) { KeyBook.decode("""{"keys":[{}]}""") }
    }
}
