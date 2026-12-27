package io.github.gc3.myourai.providers

import org.junit.Assert.assertEquals
import org.junit.Test

class ProviderFailureTest {
    @Test
    fun sortsStatuses() {
        assertEquals(ProviderFailure.KeyRejected, failureFor(401))
        assertEquals(ProviderFailure.KeyRejected, failureFor(403))
        assertEquals(ProviderFailure.QuotaExhausted, failureFor(402))
        assertEquals(ProviderFailure.QuotaExhausted, failureFor(429, quotaExhausted = true))
        assertEquals(ProviderFailure.RateLimited(20), failureFor(429, retryAfterSeconds = 20))
        assertEquals(ProviderFailure.Outage, failureFor(529))
        assertEquals(ProviderFailure.Other(400), failureFor(400))
    }
}
