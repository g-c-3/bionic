package io.github.gc3.myourai.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.gc3.myourai.R

@Composable
fun ChatSettings() {
    val context = LocalContext.current.applicationContext
    var asking by remember { mutableStateOf(false) }
    var licences by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { ChatSession.open(context) }

    Column {
        TextButton(
            onClick = { asking = true },
            enabled = ChatSession.ready && !ChatSession.busy && ChatSession.lines.isNotEmpty(),
        ) { Text(stringResource(R.string.chats_delete)) }
        TextButton(onClick = { licences = true }) { Text(stringResource(R.string.licences)) }
    }

    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.chats_delete_title)) },
            text = { Text(stringResource(R.string.chats_delete_text)) },
            confirmButton = {
                Button(onClick = {
                    asking = false
                    ChatSession.clear(context)
                }) { Text(stringResource(R.string.keys_delete)) }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    if (licences) {
        val text = remember { context.resources.openRawResource(R.raw.sqlcipher_license).bufferedReader().use { it.readText() } }
        AlertDialog(
            onDismissRequest = { licences = false },
            title = { Text(stringResource(R.string.licences)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.licences_apache))
                    Text("SQLCipher\n\n$text")
                }
            },
            confirmButton = { TextButton(onClick = { licences = false }) { Text(stringResource(R.string.close)) } },
        )
    }
}
