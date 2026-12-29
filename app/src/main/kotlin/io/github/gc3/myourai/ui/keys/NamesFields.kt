package io.github.gc3.myourai.ui.keys

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import io.github.gc3.myourai.R
import io.github.gc3.myourai.agent.cleanName
import io.github.gc3.myourai.security.KeyBook
import io.github.gc3.myourai.voice.PhoneSpeaker
import io.github.gc3.myourai.voice.Speaker
import io.github.gc3.myourai.voice.spokenName

@Composable
fun NamesFields(book: KeyBook, keep: (KeyBook) -> Unit) {
    var assistant by remember { mutableStateOf(book.assistantName) }
    var user by remember { mutableStateOf(book.userName) }
    var say by remember { mutableStateOf(book.pronunciation) }
    var silent by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val speaker: Speaker = remember { PhoneSpeaker(context) }
    DisposableEffect(speaker) { onDispose { speaker.close() } }
    val changed = cleanName(assistant) != book.assistantName || cleanName(user) != book.userName ||
        cleanName(say) != book.pronunciation
    val words = KeyboardOptions(capitalization = KeyboardCapitalization.Words)

    Column(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = assistant,
            onValueChange = {
                // A new name is not said the way the old one was.
                if (cleanName(it) != cleanName(assistant)) say = ""
                assistant = it
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.name_assistant)) },
            placeholder = { Text(stringResource(R.string.app_name)) },
            singleLine = true,
            keyboardOptions = words,
        )
        OutlinedTextField(
            value = say,
            onValueChange = { say = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.name_say)) },
            placeholder = { Text(stringResource(R.string.name_say_hint)) },
            singleLine = true,
        )
        OutlinedButton(onClick = {
            silent = false
            speaker.say(spokenName(assistant, say)) { silent = true }
        }) { Text(stringResource(R.string.name_hear)) }
        if (silent) Text(stringResource(R.string.name_no_voice), color = MaterialTheme.colorScheme.error)
        OutlinedTextField(
            value = user,
            onValueChange = { user = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.name_user)) },
            singleLine = true,
            keyboardOptions = words,
        )
        Text(stringResource(R.string.name_sent), style = MaterialTheme.typography.bodySmall)
        Button(enabled = changed, onClick = { keep(book.withNames(assistant, user, say)) }) {
            Text(stringResource(R.string.name_save))
        }
    }
}
