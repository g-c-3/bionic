package io.github.gc3.myourai.providers

/** One saved key, without its secret, which only the key vault holds. */
data class ApiKey(val id: String, val providerId: String, val number: Int)

sealed interface KeyState {
    data object Ready : KeyState
    data class Resting(val untilMillis: Long) : KeyState
    data object Depleted : KeyState
    data object Rejected : KeyState
}

data class KeySlot(val key: ApiKey, val state: KeyState = KeyState.Ready) {
    fun usable(nowMillis: Long): Boolean =
        state == KeyState.Ready || (state is KeyState.Resting && state.untilMillis <= nowMillis)
}

private const val DEFAULT_REST_SECONDS = 60

/** Keys take turns within one provider. Another company is never chosen here (decision 26). */
data class KeyRing(
    val slots: List<KeySlot> = emptyList(),
    val highest: Map<String, Int> = emptyMap(),
    private val lastUsed: Map<String, String> = emptyMap(),
) {
    /** A number is never reused, so "Account 2" always means the same key. */
    fun add(id: String, providerId: String): KeyRing {
        require(slots.none { it.key.id == id })
        val number = (highest[providerId] ?: 0) + 1
        return copy(
            slots = slots + KeySlot(ApiKey(id, providerId, number)),
            highest = highest + (providerId to number),
        )
    }

    fun remove(id: String): KeyRing = copy(slots = slots.filterNot { it.key.id == id })

    /** The usable key after the last one used, or null when none is usable. */
    fun next(providerId: String, nowMillis: Long): ApiKey? {
        val own = slots.filter { it.key.providerId == providerId }
        val start = own.indexOfFirst { it.key.id == lastUsed[providerId] } + 1
        return (own.drop(start) + own.take(start)).firstOrNull { it.usable(nowMillis) }?.key
    }

    fun used(key: ApiKey): KeyRing = copy(lastUsed = lastUsed + (key.providerId to key.id))

    fun failed(id: String, failure: ProviderFailure, nowMillis: Long): KeyRing {
        val state = when (failure) {
            ProviderFailure.KeyRejected -> KeyState.Rejected
            ProviderFailure.QuotaExhausted, ProviderFailure.NoCredit -> KeyState.Depleted
            is ProviderFailure.RateLimited ->
                KeyState.Resting(nowMillis + 1000L * (failure.retryAfterSeconds ?: DEFAULT_REST_SECONDS))
            // An outage or a lost connection is not the key's fault.
            else -> return this
        }
        return set(id, state)
    }

    fun reset(id: String): KeyRing = set(id, KeyState.Ready)

    private fun set(id: String, state: KeyState): KeyRing =
        copy(slots = slots.map { if (it.key.id == id) it.copy(state = state) else it })
}

fun keyLabel(providerName: String, key: ApiKey): String = "$providerName (Account ${key.number})"
