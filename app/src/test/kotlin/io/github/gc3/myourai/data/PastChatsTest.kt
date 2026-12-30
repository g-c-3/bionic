package io.github.gc3.myourai.data

import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PastChatsTest {
    private val utc = ZoneId.of("UTC")
    private val day = 86_400_000L
    private val old = Exchange("My fav colour is green", "Noted", day)
    private val new = Exchange("How do I make tea?", "Boil water", 2 * day)

    @Test
    fun readsTheRequest() {
        assertEquals(PastRequest("colour", null), pastRequest("Show me my chats about colour."))
        assertEquals(PastRequest(null, 1), pastRequest("can you show our conversation from yesterday?"))
        assertEquals(PastRequest(null, null), pastRequest("show previous chats"))
    }

    @Test
    fun ordinaryMessagesAreLeftAlone() {
        assertNull(pastRequest("Show me how to make tea"))
        assertNull(pastRequest("Why are my messages not sending?"))
        assertNull(pastRequest("Show messages in Kotlin with a toast"))
    }

    @Test
    fun findsByTopicAndByDay() {
        val saved = listOf(old, new)
        assertEquals(listOf(old), find(saved, PastRequest("the colour", null), 2 * day, utc))
        assertEquals(listOf(old), find(saved, PastRequest(null, 1), 2 * day, utc))
        assertEquals(listOf(new), find(saved, PastRequest(null, 0), 2 * day, utc))
        assertEquals(emptyList<Exchange>(), find(saved, PastRequest("cricket", null), 2 * day, utc))
    }
}
