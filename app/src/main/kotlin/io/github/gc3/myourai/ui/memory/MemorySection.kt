package io.github.gc3.myourai.ui.memory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.gc3.myourai.R
import io.github.gc3.myourai.data.Memory
import io.github.gc3.myourai.data.MemoryStore
import io.github.gc3.myourai.ui.design.Spacing

/** Everything remembered, where it can be added, changed and deleted. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemorySection() {
    val context = LocalContext.current.applicationContext
    val store = remember { MemoryStore(context) }
    var memory by remember { mutableStateOf(runCatching { store.load() }.getOrNull()) }
    var text by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf<String?>(null) }
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    val notes = rememberNotes()

    page?.let {
        NotePage(notes, it) { page = null }
        return
    }

    /** False when the phone could not save. */
    fun keep(changed: Memory): Boolean {
        failed = runCatching { store.save(changed) }.isFailure
        if (!failed) memory = changed
        return !failed
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
        NoteHeadings(notes) { page = it }
        Text(stringResource(R.string.memory_title), style = MaterialTheme.typography.titleMedium)
        val current = memory
        if (current == null) {
            Text(stringResource(R.string.memory_unreadable), color = MaterialTheme.colorScheme.error)
            return@Column
        }
        Text(stringResource(R.string.memory_sent))
        AboutYou(current, ::keep)
        current.facts.forEach { fact ->
            Column(Modifier.fillMaxWidth()) {
                Text(fact, style = MaterialTheme.typography.bodyLarge)
                FlowRow {
                    TextButton(onClick = {
                        editing = fact
                        text = fact
                    }) { Text(stringResource(R.string.memory_edit)) }
                    TextButton(onClick = { moving = fact }) { Text(stringResource(R.string.notes_move)) }
                    TextButton(onClick = { deleting = fact }) { Text(stringResource(R.string.keys_delete)) }
                }
            }
        }
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(if (editing == null) R.string.memory_new else R.string.memory_change)) },
        )
        Button(
            enabled = text.isNotBlank() && (editing != null || !current.isFull),
            onClick = {
                val old = editing
                if (keep(if (old == null) current.add(text) else current.replace(old, text))) {
                    text = ""
                    editing = null
                }
            },
        ) { Text(stringResource(R.string.memory_save)) }
        if (current.isFull) Text(stringResource(R.string.memory_full))
        if (failed) Text(stringResource(R.string.memory_failed), color = MaterialTheme.colorScheme.error)
    }

    moving?.let { fact ->
        PickHeading({ moving = null }) { heading ->
            // Added to the notes first, so that a stop in between cannot lose it.
            if (notes.change { add(heading, fact) }) memory?.let { keep(it.remove(fact)) }
            failed = failed || notes.failed
        }
    }

    deleting?.let { fact ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.memory_delete_title)) },
            text = { Text(fact) },
            confirmButton = {
                Button(onClick = {
                    deleting = null
                    if (editing == fact) {
                        editing = null
                        text = ""
                    }
                    memory?.let { keep(it.remove(fact)) }
                }) { Text(stringResource(R.string.keys_delete)) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
