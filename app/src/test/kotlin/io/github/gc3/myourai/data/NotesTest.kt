package io.github.gc3.myourai.data

import io.github.gc3.myourai.agent.newNotes
import io.github.gc3.myourai.agent.summaryText
import org.junit.Assert.assertEquals
import org.junit.Test

class NotesTest {
    private class Files : NoteFiles {
        val held = mutableMapOf<String, String>()
        val opened = mutableListOf<String>()
        override fun read(name: String): String? = held[name].also { opened.add(name) }
        override fun write(name: String, text: String) {
            held[name] = text
        }
        override fun delete(name: String) {
            held.remove(name)
        }
    }

    private val files = Files()
    private val book = NoteBook(files, limit = 20)

    @Test
    fun aFullPartIsLeftAndTheNextNumberStarts() {
        book.add(Heading.PEOPLE, "Anu is my sister")
        book.add(Heading.PEOPLE, "Ravi is my manager")
        book.add(Heading.PEOPLE, "Meera lives next door")
        assertEquals(
            listOf(listOf("Anu is my sister", "Ravi is my manager"), listOf("Meera lives next door")),
            book.parts(Heading.PEOPLE),
        )
    }

    @Test
    fun theSameNoteIsNotKeptTwice() {
        book.add(Heading.PEOPLE, "Anu is my sister")
        book.add(Heading.PEOPLE, "anu is my sister.")
        book.propose(listOf(Waiting(Heading.OTHER, "Anu is my sister")))
        assertEquals(1, book.count(Heading.PEOPLE))
        assertEquals(emptyList<Waiting>(), book.waiting())
    }

    @Test
    fun newNotesWaitUntilKept() {
        book.propose(listOf(Waiting(Heading.PLANS, "Going to Goa in March"), Waiting(Heading.LIKES, "Likes tea")))
        assertEquals(0, book.count(Heading.PLANS))
        assertEquals(emptyList<String>(), book.relevant("Goa tea"))
        book.keep(book.waiting().first())
        assertEquals(1, book.count(Heading.PLANS))
        book.keepAll()
        assertEquals(1, book.count(Heading.LIKES))
        assertEquals(emptyList<Waiting>(), book.waiting())
    }

    @Test
    fun movesEditsAndDeletes() {
        book.add(Heading.OTHER, "Allergic to nuts")
        book.move(Heading.OTHER, Heading.HEALTH, "Allergic to nuts")
        book.replace(Heading.HEALTH, "Allergic to nuts", "Allergic to peanuts")
        assertEquals(0, book.count(Heading.OTHER))
        assertEquals(listOf(listOf("Allergic to peanuts")), book.parts(Heading.HEALTH))
        book.remove(Heading.HEALTH, "Allergic to peanuts")
        assertEquals(0, book.count(Heading.HEALTH))
    }

    @Test
    fun sendsWhatMatchesAndAboutMe() {
        book.add(Heading.ABOUT, "I teach maths")
        book.add(Heading.PEOPLE, "Anu my sister lives in Pune")
        book.add(Heading.HEALTH, "Allergic to peanuts")
        assertEquals(listOf("Anu my sister lives in Pune", "I teach maths"), book.relevant("Where does my sister live?"))
    }

    @Test
    fun opensOnlyThePartsTheMasterNoteNames() {
        book.add(Heading.PEOPLE, "Anu my sister lives in Pune")
        book.add(Heading.HEALTH, "Allergic to peanuts")
        book.relevant("sister")
        files.opened.clear()
        book.relevant("sister")
        assertEquals(false, "health-1" in files.opened)
    }

    @Test
    fun theMasterNoteFollowsEveryChange() {
        book.add(Heading.PEOPLE, "Anu is my sister")
        book.relevant("sister")
        book.add(Heading.HEALTH, "Allergic to peanuts")
        assertEquals(listOf("Allergic to peanuts"), book.relevant("peanuts"))
        files.held["master"] = "broken"
        assertEquals(listOf("Anu is my sister"), book.relevant("sister"))
    }

    @Test
    fun newNotesAreReadFromASummary() {
        val answer = "Talked about a trip.\n**NEW NOTES**\n- Plans: Going to Goa in March\n- Pets: Has a cat\nnone"
        assertEquals("Talked about a trip.", summaryText(answer))
        assertEquals(
            listOf(Waiting(Heading.PLANS, "Going to Goa in March"), Waiting(Heading.OTHER, "Pets: Has a cat")),
            newNotes(answer),
        )
        assertEquals(emptyList<Waiting>(), newNotes("Only a summary."))
    }
}
