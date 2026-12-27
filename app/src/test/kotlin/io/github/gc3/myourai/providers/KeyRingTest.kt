package io.github.gc3.myourai.providers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KeyRingTest {
    private val ring = KeyRing().add("a", "xai").add("b", "xai").add("g", "gemini")

    private fun KeyRing.take(now: Long = 0): Pair<String?, KeyRing> {
        val key = next("xai", now) ?: return null to this
        return key.id to used(key)
    }

    @Test
    fun keysTakeTurnsWithinOneProvider() {
        val (first, one) = ring.take()
        val (second, two) = one.take()
        assertEquals(listOf("a", "b", "a"), listOf(first, second, two.take().first))
    }

    @Test
    fun skipsSpentKeysAndNeverChangesProvider() {
        val oneLeft = ring.failed("a", ProviderFailure.QuotaExhausted, 0)
        assertEquals("b", oneLeft.take().first)
        assertNull(oneLeft.failed("b", ProviderFailure.KeyRejected, 0).next("xai", 0))
        assertEquals("a", oneLeft.reset("a").take().first)
    }

    @Test
    fun rateLimitedKeyComesBack() {
        val resting = ring.failed("a", ProviderFailure.RateLimited(10), 1_000)
        assertEquals("b", resting.next("xai", 10_999)?.id)
        assertEquals("a", resting.next("xai", 11_000)?.id)
    }

    @Test
    fun outageLeavesKeyAlone() = assertEquals(ring, ring.failed("a", ProviderFailure.Outage, 0))

    @Test
    fun numbersAreNotReused() {
        val added = ring.remove("b").add("c", "xai")
        val key = added.slots.last().key
        assertEquals("Grok (Account 3)", keyLabel("Grok", key))
    }
}
