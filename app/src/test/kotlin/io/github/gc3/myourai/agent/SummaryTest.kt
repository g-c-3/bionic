package io.github.gc3.myourai.agent

import io.github.gc3.myourai.data.Exchange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SummaryTest {
    @Test
    fun dueOnlyWhenSomethingIsAboutToDropOut() {
        assertNull(summaryDue(9, 0))
        assertEquals(0 until 5, summaryDue(10, 0))
        assertNull(summaryDue(14, 5))
        assertEquals(5 until 10, summaryDue(15, 5))
    }

    @Test
    fun countsDownToTheFirstOne() {
        assertEquals(10, answersUntilSummary(0))
        assertEquals(1, answersUntilSummary(9))
        assertEquals(1, answersUntilSummary(40))
    }

    @Test
    fun readsALimitedNumberAtOnce() {
        assertEquals(75 until 95, summaryDue(100, 0))
    }

    /** With summaries made when due, every exchange is in one or among the last ten. */
    @Test
    fun leavesNoGap() {
        var upTo = 0
        for (count in 1..60) {
            summaryDue(count, upTo)?.let {
                assertEquals(upTo, it.first)
                upTo = it.last + 1
            }
            assertEquals(true, count - upTo <= 10)
        }
    }

    @Test
    fun savesAndReadsBack() {
        val summary = Summary("Trip in \"March\".\nAsk about bags.", 7)
        assertEquals(summary, Summary.decode(summary.encode()))
    }

    @Test
    fun asksWithEarlierNotesAndCutsLongMessages() {
        val request = summaryRequest("Likes tea.", listOf(Exchange("x".repeat(5000), "ok")))
        val sent = request.messages.single().text
        assertEquals("Earlier notes:\nLikes tea.\n\nChat:\nUser: " + "x".repeat(1000) + "\nAssistant: ok", sent)
        assertNull(summaryText("  \n "))
    }

    @Test
    fun theSummaryGoesIntoThePrompt() {
        assertEquals(true, personaPrompt("", summary = "Trip in March.").endsWith("\nTrip in March."))
        assertEquals(false, personaPrompt("").contains("Summary of earlier"))
    }
}
