package io.github.gc3.myourai.ui.memory

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.gc3.myourai.R
import io.github.gc3.myourai.data.Heading
import io.github.gc3.myourai.data.NoteBook
import io.github.gc3.myourai.data.noteBook
import io.github.gc3.myourai.ui.design.Spacing

/** The page that lists the new notes; any other page is a heading's key. */
const val NEW_NOTES = "new"

/** The note book with what the screen needs: it reads again after each change and says when one failed. */
class Notes(private val book: NoteBook) {
    var changes by mutableIntStateOf(0)
        private set
    var failed by mutableStateOf(false)
        private set

    fun change(work: NoteBook.() -> Unit): Boolean {
        failed = runCatching { book.work() }.isFailure
        changes++
        return !failed
    }

    /** Null when the notes could not be opened. */
    fun <T> read(work: NoteBook.() -> T): T? = runCatching { book.work() }.getOrNull()
}

@Composable
fun rememberNotes(): Notes {
    val context = LocalContext.current.applicationContext
    return remember { Notes(noteBook(context)) }
}

/** The headings, with how many notes each holds. */
@Composable
fun NoteHeadings(notes: Notes, open: (String) -> Unit) {
    val counts = remember(notes.changes) { notes.read { Heading.entries.map { it to count(it) } } }
    val waiting = remember(notes.changes) { notes.read { waiting().size } }
    if (counts == null || waiting == null) {
        Text(stringResource(R.string.notes_unreadable), color = MaterialTheme.colorScheme.error)
        return
    }
    if (waiting > 0) {
        Button(onClick = { open(NEW_NOTES) }) { Text(pluralStringResource(R.plurals.notes_new, waiting, waiting)) }
    }
    Text(stringResource(R.string.notes_title), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.notes_sent))
    counts.forEach { (heading, count) ->
        Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { open(heading.key) }.padding(vertical = Spacing.medium)) {
            Text(
                stringResource(R.string.notes_heading, heading.label, count),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        HorizontalDivider()
    }
}

/** The new notes, or one heading's notes. */
@Composable
fun NotePage(notes: Notes, page: String, back: () -> Unit) {
    BackHandler(onBack = back)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
        TextButton(onClick = back) { Text(stringResource(R.string.notes_back)) }
        val heading = Heading.entries.firstOrNull { it.key == page }
        if (heading == null) NewNotes(notes) else HeadingNotes(notes, heading)
        if (notes.failed) Text(stringResource(R.string.memory_failed), color = MaterialTheme.colorScheme.error)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewNotes(notes: Notes) {
    var moving by remember { mutableStateOf<Int?>(null) }
    var deleting by remember { mutableStateOf<Int?>(null) }
    val waiting = remember(notes.changes) { notes.read { waiting() } }
    if (waiting == null) {
        Text(stringResource(R.string.notes_unreadable), color = MaterialTheme.colorScheme.error)
        return
    }
    if (waiting.isEmpty()) {
        Text(stringResource(R.string.notes_none_new))
        return
    }
    Text(stringResource(R.string.notes_new_about))
    OutlinedButton(onClick = { notes.change { keepAll() } }) { Text(stringResource(R.string.notes_keep_all)) }
    waiting.forEachIndexed { index, note ->
        Column(Modifier.fillMaxWidth()) {
            Text(note.heading.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(note.text, style = MaterialTheme.typography.bodyLarge)
            FlowRow {
                TextButton(onClick = { notes.change { keep(note) } }) { Text(stringResource(R.string.notes_keep)) }
                TextButton(onClick = { moving = index }) { Text(stringResource(R.string.notes_keep_under)) }
                TextButton(onClick = { deleting = index }) { Text(stringResource(R.string.keys_delete)) }
            }
        }
    }
    moving?.let { waiting.getOrNull(it) }?.let { note ->
        PickHeading({ moving = null }) { heading -> notes.change { keep(note, heading) } }
    }
    deleting?.let { waiting.getOrNull(it) }?.let { note ->
        Forget(note.text, { deleting = null }) { notes.change { drop(note) } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeadingNotes(notes: Notes, heading: Heading) {
    var text by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<String?>(null) }
    var moving by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }
    val parts = remember(notes.changes) { notes.read { parts(heading) } }
    Text(heading.label, style = MaterialTheme.typography.titleLarge)
    if (parts == null) {
        Text(stringResource(R.string.notes_unreadable), color = MaterialTheme.colorScheme.error)
        return
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(if (editing == null) R.string.notes_add else R.string.memory_change)) },
    )
    Button(
        enabled = text.isNotBlank(),
        onClick = {
            val old = editing
            if (notes.change { if (old == null) add(heading, text) else replace(heading, old, text) }) {
                text = ""
                editing = null
            }
        },
    ) { Text(stringResource(R.string.memory_save)) }
    if (parts.all { it.isEmpty() }) Text(stringResource(R.string.notes_empty))
    // Newest first, so that the latest part is at hand.
    parts.indices.reversed().forEach { index ->
        if (parts.size > 1) {
            Text(stringResource(R.string.notes_part, heading.label, index + 1), style = MaterialTheme.typography.titleSmall)
        }
        parts[index].asReversed().forEach { note ->
            Column(Modifier.fillMaxWidth()) {
                Text(note, style = MaterialTheme.typography.bodyLarge)
                FlowRow {
                    TextButton(onClick = {
                        editing = note
                        text = note
                    }) { Text(stringResource(R.string.memory_edit)) }
                    TextButton(onClick = { moving = note }) { Text(stringResource(R.string.notes_move)) }
                    TextButton(onClick = { deleting = note }) { Text(stringResource(R.string.keys_delete)) }
                }
            }
        }
    }
    moving?.let { note -> PickHeading({ moving = null }) { to -> notes.change { move(heading, to, note) } } }
    deleting?.let { note ->
        Forget(note, { deleting = null }) {
            if (editing == note) {
                editing = null
                text = ""
            }
            notes.change { remove(heading, note) }
        }
    }
}

@Composable
fun PickHeading(close: () -> Unit, pick: (Heading) -> Unit) {
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.notes_pick)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Heading.entries.forEach { heading ->
                    TextButton(onClick = {
                        close()
                        pick(heading)
                    }) { Text(heading.label) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun Forget(note: String, close: () -> Unit, forget: () -> Unit) {
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.memory_delete_title)) },
        text = { Text(note, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = {
            Button(onClick = {
                close()
                forget()
            }) { Text(stringResource(R.string.keys_delete)) }
        },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.cancel)) } },
    )
}
