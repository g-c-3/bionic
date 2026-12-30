package io.github.gc3.myourai.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MemoryTest {
    @Test
    fun readsTheRequest() {
        assertEquals("my favourite colour is green", factToRemember("Remember my favourite colour is green"))
        assertEquals("the gate code changed", factToRemember("please remember that the gate code changed"))
        assertEquals("I'm vegetarian", factToRemember("Remember: I'm vegetarian"))
    }

    @Test
    fun otherMessagesAreLeftAlone() {
        assertNull(factToRemember("Remember to call mum"))
        assertNull(factToRemember("remember my favourite colour?"))
        assertNull(factToRemember("Do you remember my name"))
    }

    @Test
    fun keepsChangesAndRemoves() {
        val memory = Memory().add("a  \"b\"\nc").add("a \"b\" c").add("d")
        assertEquals(listOf("a \"b\" c", "d"), Memory.decode(memory.encode()).facts)
        assertEquals(listOf("e", "d"), memory.replace("a \"b\" c", "e").facts)
        assertEquals(listOf("d"), memory.remove("a \"b\" c").facts)
    }
}
