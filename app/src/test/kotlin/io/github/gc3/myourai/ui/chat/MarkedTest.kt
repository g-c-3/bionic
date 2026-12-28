package io.github.gc3.myourai.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class MarkedTest {
    @Test
    fun boldsTitlesAndHeadings() {
        assertEquals(Marked("A Title\nb c", listOf(0..6, 10..10)), marked("**A Title**\nb **c**"))
        assertEquals(Marked("Plan", listOf(0..3)), marked("## Plan"))
    }

    @Test
    fun leavesSumsHalfMarksAndCodeAlone() {
        for (text in listOf("2 ** 3 ** 4", "**not closed", "```\n**x**\n```")) {
            assertEquals(Marked(text, emptyList()), marked(text))
        }
    }
}
