package io.github.gc3.myourai.providers

import java.io.IOException

/** What a free look-up said about a key. [UNKNOWN] changes nothing. */
enum class KeyHealth { FINE, REJECTED, UNKNOWN }

/** The address each company documents for asking about a key or listing its models. No chat is sent. */
fun checkUrl(endpoint: Endpoint): String = endpoint.baseUrl + when (endpoint) {
    OPENROUTER -> "/key"
    GROK -> "/api-key"
    else -> "/models"
}

/** Only a clear refusal counts, so that an outage or a changed address never condemns a good key. */
fun keyHealth(endpoint: Endpoint, status: Int, body: String): KeyHealth = when {
    status == 401 -> KeyHealth.REJECTED
    // Gemini answers a wrong key with 400.
    status == 400 && endpoint == GEMINI && ("API_KEY_INVALID" in body || "API key not valid" in body) ->
        KeyHealth.REJECTED
    status != 200 -> KeyHealth.UNKNOWN
    endpoint == GROK && blocked(body) -> KeyHealth.REJECTED
    else -> KeyHealth.FINE
}

private fun blocked(body: String): Boolean {
    val info = runCatching { parseJson(body) as? Map<*, *> }.getOrNull() ?: return false
    return listOf("api_key_blocked", "api_key_disabled", "team_blocked").any { info[it] == true }
}

fun checkKey(probe: HttpProbe, endpoint: Endpoint, secret: String): KeyHealth = try {
    probe.get(checkUrl(endpoint), mapOf("Authorization" to "Bearer ${secret.trim()}")).use { reply ->
        keyHealth(endpoint, reply.status, reply.body.readText())
    }
} catch (e: IOException) {
    KeyHealth.UNKNOWN
} catch (e: IllegalArgumentException) {
    // A key that cannot be sent.
    KeyHealth.UNKNOWN
}
