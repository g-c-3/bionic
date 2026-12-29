package io.github.gc3.myourai.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PatchTest {
    private val old = "The quick brown fox jumps over the lazy dog. Pack my box with five dozen jugs.".encodeToByteArray()
    private val new = "HELLO The quick brown fox jumps over the lazy dog. changed Pack my box with nine dozen jugs."

    // Made from these two texts by tools/make_patch.py, so the maker and the reader agree.
    private val patch = (
        "4d5950310000005ca1bb5139598c13742458dbdd966bfa3bd6443a497715a0c04666bbbcffdc259d1f8b08000000000002036362" +
            "606060f370f5f1f157606480005d0652001310b3276724e6a5a7a6804cd00162254c651c0c3f5005005545270a79000000"
        ).chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    @Test
    fun rebuildsTheNewFile() {
        assertEquals(new, applyPatch(old, patch).decodeToString())
    }

    @Test
    fun refusesAnotherOldFile() {
        val other = old.copyOf().also { it[10] = 'X'.code.toByte() }
        assertThrows(Exception::class.java) { applyPatch(other, patch) }
    }

    @Test
    fun refusesACutPatch() {
        assertThrows(Exception::class.java) { applyPatch(old, patch.copyOf(patch.size - 20)) }
    }
}
