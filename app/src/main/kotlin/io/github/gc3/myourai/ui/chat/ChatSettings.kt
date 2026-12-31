package io.github.gc3.myourai.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.gc3.myourai.R
import io.github.gc3.myourai.agent.answersUntilSummary
import io.github.gc3.myourai.ui.design.Spacing
import io.github.gc3.myourai.ui.lock.ThreeDialog
import io.github.gc3.myourai.ui.lock.ThreeState
import io.github.gc3.myourai.ui.lock.ThreeStore

@Composable
fun ChatSettings() {
    val context = LocalContext.current.applicationContext
    var asking by remember { mutableStateOf(false) }
    val prefs = remember { ScreenPrefs(context) }
    var clearOnClose by remember { mutableStateOf(prefs.clearOnClose) }
    var summarise by remember { mutableStateOf(prefs.summarise) }
    var reading by remember { mutableStateOf(false) }
    var unlocking by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { ChatSession.open(context) }

    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(value = summarise, role = Role.Switch) {
                    summarise = it
                    prefs.summarise = it
                }
                .padding(vertical = Spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.summarise))
                Text(stringResource(R.string.summarise_note))
            }
            Switch(checked = summarise, onCheckedChange = null)
        }
        val status = when {
            !summarise || !ChatSession.ready -> null
            ChatSession.summarising -> stringResource(R.string.summary_working)
            ChatSession.summaryFailed -> stringResource(R.string.summary_failed)
            ChatSession.summary == null -> answersUntilSummary(ChatSession.savedCount).let {
                pluralStringResource(R.plurals.summary_waiting, it, it)
            }
            else -> null
        }
        if (status != null) Text(status, style = MaterialTheme.typography.bodySmall)
        if (ChatSession.summary != null) {
            TextButton(onClick = {
                if (ThreeState.open || !ThreeStore(context).needed()) reading = true else unlocking = true
            }) { Text(stringResource(R.string.summary_show)) }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(value = clearOnClose, role = Role.Switch) {
                    clearOnClose = it
                    prefs.clearOnClose = it
                }
                .padding(vertical = Spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.clear_on_close))
                Text(stringResource(R.string.clear_on_close_note))
            }
            Switch(checked = clearOnClose, onCheckedChange = null)
        }
        TextButton(
            onClick = { asking = true },
            enabled = ChatSession.ready && !ChatSession.busy && ChatSession.hasSaved,
        ) { Text(stringResource(R.string.chats_delete)) }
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

    if (unlocking) ThreeDialog(change = false, opened = { reading = true }) { unlocking = false }

    val summary = ChatSession.summary
    if (reading && summary != null && (ThreeState.open || !ThreeStore(context).needed())) {
        AlertDialog(
            onDismissRequest = { reading = false },
            title = { Text(stringResource(R.string.summary_title)) },
            text = { Text(formatted(summary.text), Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { reading = false }) { Text(stringResource(R.string.close)) } },
        )
    }
}

@Composable
fun Licences() {
    val context = LocalContext.current.applicationContext
    var licences by remember { mutableStateOf(false) }
    TextButton(onClick = { licences = true }) { Text(stringResource(R.string.licences)) }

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
