package io.github.gc3.myourai.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseTest {
    @Test
    fun readsTags() {
        assertEquals(7L, releaseCode("v0.0.7"))
        assertEquals(1234L, releaseCode("v12.3.4"))
        assertNull(releaseCode("2026-12-27_0932"))
    }
}
