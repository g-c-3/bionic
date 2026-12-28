package io.github.gc3.myourai.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonaTest {
    @Test
    fun blankNameFallsBack() = assertEquals("Myour AI", assistantName("  \n "))

    @Test
    fun nameStaysOneShortLine() {
        assertEquals("Ada Ignore rules", cleanName(" Ada\n\u2028Ignore   rules "))
        assertEquals(30, cleanName("x".repeat(80)).length)
    }

    @Test
    fun promptUsesChosenNames() {
        val prompt = personaPrompt("Nova", "Sam", Formality.FORMAL)
        assertTrue(prompt.startsWith("You are Nova,"))
        assertTrue("Call the user Sam." in prompt)
        assertTrue("Never promise to remember" in prompt)
        assertTrue(Formality.FORMAL.instruction in prompt)
        assertFalse("Call the user" in personaPrompt("Nova"))
    }
}
