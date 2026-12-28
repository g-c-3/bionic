package io.github.gc3.myourai.ui.keys

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import io.github.gc3.myourai.R
import io.github.gc3.myourai.agent.cleanName
import io.github.gc3.myourai.security.KeyBook

@Composable
fun NamesFields(book: KeyBook, keep: (KeyBook) -> Unit) {
    var assistant by remember { mutableStateOf(book.assistantName) }
    var user by remember { mutableStateOf(book.userName) }
    val changed = cleanName(assistant) != book.assistantName || cleanName(user) != book.userName
    val words = KeyboardOptions(capitalization = KeyboardCapitalization.Words)

    Column(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = assistant,
            onValueChange = { assistant = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.name_assistant)) },
            placeholder = { Text(stringResource(R.string.app_name)) },
            singleLine = true,
            keyboardOptions = words,
        )
        OutlinedTextField(
            value = user,
            onValueChange = { user = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.name_user)) },
            singleLine = true,
            keyboardOptions = words,
        )
        Text(stringResource(R.string.name_sent), style = MaterialTheme.typography.bodySmall)
        Button(enabled = changed, onClick = { keep(book.withNames(assistant, user)) }) {
            Text(stringResource(R.string.name_save))
        }
    }
}
