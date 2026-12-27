package io.github.gc3.myourai.providers

sealed interface ProviderFailure {
    data object KeyRejected : ProviderFailure
    data object QuotaExhausted : ProviderFailure
    data object NoCredit : ProviderFailure
    data class RateLimited(val retryAfterSeconds: Int?) : ProviderFailure
    data object Outage : ProviderFailure
    data object Offline : ProviderFailure
    /** The reply stopped before the provider said it was finished. */
    data object Interrupted : ProviderFailure
    data class Other(val status: Int) : ProviderFailure
}

/**
 * Sorts an HTTP error status. Providers report spent credit in different ways,
 * so the adapter reads the error body and passes [quotaExhausted].
 */
fun failureFor(status: Int, quotaExhausted: Boolean = false, retryAfterSeconds: Int? = null): ProviderFailure =
    when {
        quotaExhausted || status == 402 -> ProviderFailure.QuotaExhausted
        status == 401 || status == 403 -> ProviderFailure.KeyRejected
        status == 429 -> ProviderFailure.RateLimited(retryAfterSeconds)
        status in 500..599 -> ProviderFailure.Outage
        else -> ProviderFailure.Other(status)
    }
