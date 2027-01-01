package io.github.gc3.myourai.providers

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test

class KeyCheckTest {
    @Test
    fun onlyAClearRefusalCondemnsAKey() {
        assertEquals(KeyHealth.REJECTED, keyHealth(GROQ, 401, ""))
        assertEquals(KeyHealth.REJECTED, keyHealth(GEMINI, 400, """{"reason":"API_KEY_INVALID"}"""))
        for (status in listOf(302, 400, 403, 404, 429, 500)) {
            assertEquals(KeyHealth.UNKNOWN, keyHealth(GROQ, status, ""))
        }
        assertEquals(KeyHealth.FINE, keyHealth(OPENROUTER, 200, "{}"))
    }

    @Test
    fun aBlockedXaiKeyIsRefused() {
        assertEquals(KeyHealth.REJECTED, keyHealth(GROK, 200, """{"api_key_blocked":true}"""))
        assertEquals(KeyHealth.FINE, keyHealth(GROK, 200, """{"api_key_blocked":false,"team_blocked":false}"""))
    }

    @Test
    fun asksTheDocumentedAddressWithTheKey() {
        var asked = ""
        val probe = HttpProbe { url, headers ->
            asked = "$url ${headers["Authorization"]}"
            HttpReply(200, null, "{}".reader().buffered())
        }
        assertEquals(KeyHealth.FINE, checkKey(probe, OPENROUTER, " k1 "))
        assertEquals("https://openrouter.ai/api/v1/key Bearer k1", asked)
        assertEquals(KeyHealth.UNKNOWN, checkKey({ _, _ -> throw IOException() }, GROQ, "k1"))
    }
}
