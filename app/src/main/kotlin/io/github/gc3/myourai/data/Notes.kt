package io.github.gc3.myourai.data

import io.github.gc3.myourai.providers.jsonString
import io.github.gc3.myourai.providers.parseJson

/** A part takes notes until it holds this many characters; the note that crosses the line stays whole. */
const val PART_LIMIT = 4000
/** The most note text that goes out with one message. */
private const val SENT_LIMIT = 2000

enum class Heading(val key: String, val label: String) {
    ABOUT("about", "About me"),
    PEOPLE("people", "People"),
    WORK("work", "Work and study"),
    HEALTH("health", "Health"),
    MONEY("money", "Money"),
    PLANS("plans", "Plans"),
    LIKES("likes", "Likes and dislikes"),
    OTHER("other", "Other"),
}

/** A note from a summary, waiting for the user's yes. */
data class Waiting(val heading: Heading, val text: String)

/** Where note files are kept. [read] is null when there is no file and throws when it cannot be read. */
interface NoteFiles {
    fun read(name: String): String?
    fun write(name: String, text: String)
    fun delete(name: String)
}

private const val WAITING = "waiting"
private const val MASTER = "master"

private val COMMON = ("the and for are but not you your was were with that this have has had what when where who how " +
    "why can could would should will about from they them she her his him its our out get got any some more me my " +
    "is am do does did of to in on at it a an i").split(' ').toSet()

private fun words(text: String): Set<String> =
    text.lowercase().split(Regex("[^\\p{L}\\p{M}\\p{N}]+")).filter { it.length > 1 && it !in COMMON }.toSet()

private fun same(a: String, b: String) = a.trimEnd('.').equals(b.trimEnd('.'), ignoreCase = true)

/** The master note's line for one part. */
private data class Entry(val heading: Heading, val part: Int, val words: Set<String>)

/**
 * Notes under headings, each heading in numbered parts, 1 the oldest. Nothing is copied or renamed when a part fills.
 * Every change that touches two files adds before it removes, so a stop in between loses nothing.
 */
class NoteBook(private val files: NoteFiles, private val limit: Int = PART_LIMIT) {

    /** The parts of [heading], oldest first. */
    fun parts(heading: Heading): List<List<String>> =
        generateSequence(1) { it + 1 }
            .map { files.read(name(heading, it)) }
            .takeWhile { it != null }
            .map { text -> (parseJson(text!!) as List<*>).map { it as String } }
            .toList()

    fun count(heading: Heading): Int = parts(heading).sumOf { it.size }

    fun add(heading: Heading, text: String) {
        val note = cleanFact(text)
        val parts = parts(heading)
        if (note.isEmpty() || parts.any { part -> part.any { same(it, note) } }) return
        val last = parts.lastOrNull()
        if (last == null || last.sumOf { it.length } >= limit) {
            put(heading, parts.size + 1, listOf(note))
        } else {
            put(heading, parts.size, last + note)
        }
    }

    fun replace(heading: Heading, old: String, text: String) {
        val note = cleanFact(text)
        if (note.isNotEmpty()) change(heading, old) { note }
    }

    fun remove(heading: Heading, note: String) = change(heading, note) { null }

    fun move(from: Heading, to: Heading, note: String) {
        if (from == to) return
        add(to, note)
        remove(from, note)
    }

    private fun change(heading: Heading, old: String, new: (String) -> String?) {
        parts(heading).forEachIndexed { index, part ->
            if (old in part) put(heading, index + 1, part.mapNotNull { if (it == old) new(it) else it }.distinct())
        }
    }

    // The master note goes first, so that one left behind by a stop can never be out of date.
    private fun put(heading: Heading, part: Int, notes: List<String>) {
        files.delete(MASTER)
        files.write(name(heading, part), notes.joinToString(",", "[", "]") { jsonString(it) })
    }

    fun waiting(): List<Waiting> {
        val text = files.read(WAITING) ?: return emptyList()
        return (parseJson(text) as List<*>).map { item ->
            val note = item as Map<*, *>
            Waiting(Heading.entries.firstOrNull { it.key == note["h"] } ?: Heading.OTHER, note["t"] as String)
        }
    }

    /** Puts new notes in the queue, leaving out those already kept or waiting. */
    fun propose(notes: List<Waiting>) {
        val queue = waiting().toMutableList()
        for (note in notes) {
            val text = cleanFact(note.text)
            if (text.isEmpty() || queue.any { same(it.text, text) }) continue
            if (Heading.entries.any { heading -> parts(heading).any { part -> part.any { same(it, text) } } }) continue
            queue.add(Waiting(note.heading, text))
        }
        save(queue)
    }

    fun keep(note: Waiting, heading: Heading = note.heading) {
        add(heading, note.text)
        drop(note)
    }

    fun keepAll() = waiting().forEach { keep(it) }

    fun drop(note: Waiting) = save(waiting() - note)

    fun dropWaiting() = files.delete(WAITING)

    private fun save(queue: List<Waiting>) = files.write(
        WAITING,
        queue.joinToString(",", "[", "]") { """{"h":${jsonString(it.heading.key)},"t":${jsonString(it.text)}}""" },
    )

    /** The master note: which words each part holds. Made again from the parts when it is missing or unreadable. */
    private fun master(): List<Entry> =
        runCatching { files.read(MASTER)?.let(::decodeMaster) }.getOrNull() ?: Heading.entries.flatMap { heading ->
            parts(heading).mapIndexed { index, notes -> Entry(heading, index + 1, words(notes.joinToString(" "))) }
        }.also { entries ->
            files.write(
                MASTER,
                entries.joinToString(",", "[", "]") { entry ->
                    val list = entry.words.joinToString(",", "[", "]") { jsonString(it) }
                    """{"h":${jsonString(entry.heading.key)},"n":${entry.part},"w":$list}"""
                },
            )
        }

    private fun decodeMaster(text: String): List<Entry> = (parseJson(text) as List<*>).map { item ->
        val entry = item as Map<*, *>
        Entry(
            Heading.entries.first { it.key == entry["h"] },
            (entry["n"] as Double).toInt(),
            (entry["w"] as List<*>).map { it as String }.toSet(),
        )
    }

    /**
     * The notes to send with a message: those sharing words with [asked], most shared first, then the newest about the
     * user, within the size limit. Only the parts the master note points to are opened.
     */
    fun relevant(asked: String): List<String> {
        val wanted = words(asked)
        val master = master()
        val matches = master.filter { entry -> entry.words.any { it in wanted } }
            .flatMap { entry -> parts(entry.heading).getOrNull(entry.part - 1).orEmpty() }
            .map { note -> note to words(note).count { it in wanted } }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .map { it.first }
        val about = parts(Heading.ABOUT).lastOrNull().orEmpty().asReversed()
        var room = SENT_LIMIT
        return (matches + about).distinct().takeWhile { note ->
            room -= note.length
            room >= 0
        }
    }

    private fun name(heading: Heading, part: Int) = "${heading.key}-$part"
}
