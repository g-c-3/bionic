package io.github.gc3.myourai.security

import org.junit.Assert.assertEquals
import org.junit.Test

class KeyMaskTest {
    @Test
    fun showsOnlyTheEnd() {
        assertEquals("••••mnop", maskKey("abcdefghijklmnop"))
        assertEquals("••••", maskKey("short"))
    }
}
