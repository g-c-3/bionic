package io.github.gc3.myourai.ui.memory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.window.DialogProperties
import io.github.gc3.myourai.R
import io.github.gc3.myourai.data.MAX_ANSWER
import io.github.gc3.myourai.data.Memory
import io.github.gc3.myourai.data.aboutFacts
import io.github.gc3.myourai.ui.design.Spacing

/** A button that asks a few optional questions and adds the answers to the memory. [keep] is false when not saved. */
@Composable
fun AboutYou(memory: Memory, keep: (Memory) -> Boolean) {
    var open by rememberSaveable { mutableStateOf(false) }
    var work by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableStateOf("") }
    var help by rememberSaveable { mutableStateOf("") }
    var failed by rememberSaveable { mutableStateOf(false) }

    fun close() {
        open = false
        work = ""
        day = ""
        help = ""
        failed = false
    }

    OutlinedButton(onClick = { open = true }) { Text(stringResource(R.string.about_start)) }
    if (!open) return

    val facts = aboutFacts(work, day, help)
    val room = memory.hasRoomFor(facts.size)
    AlertDialog(
        onDismissRequest = { close() },
        // A touch beside the box must not throw away what was typed.
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(stringResource(R.string.about_title)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.medium),
            ) {
                Text(stringResource(R.string.about_note))
                Question(R.string.about_work, work) { work = it }
                Question(R.string.about_day, day) { day = it }
                Question(R.string.about_help, help) { help = it }
                Text(stringResource(R.string.memory_sent))
                if (!room) Text(stringResource(R.string.memory_full))
                if (failed) Text(stringResource(R.string.memory_failed), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(
                enabled = facts.isNotEmpty() && room,
                onClick = { if (keep(memory.addAll(facts))) close() else failed = true },
            ) { Text(stringResource(R.string.memory_save)) }
        },
        dismissButton = { TextButton(onClick = { close() }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun Question(label: Int, answer: String, change: (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        // Above the box, not inside it, so a long question wraps at large font sizes.
        Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(
            value = answer,
            onValueChange = { change(it.take(MAX_ANSWER)) },
            modifier = Modifier.fillMaxWidth(),
            maxLines = 3,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
    }
}
