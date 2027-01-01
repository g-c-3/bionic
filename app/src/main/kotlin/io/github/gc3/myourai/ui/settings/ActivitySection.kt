package io.github.gc3.myourai.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.gc3.myourai.R
import io.github.gc3.myourai.data.AuditStore
import io.github.gc3.myourai.data.Outcome
import io.github.gc3.myourai.ui.design.Spacing
import java.text.DateFormat
import java.util.Date

/** What was asked of the phone, newest first. */
@Composable
fun ActivitySection() {
    val context = LocalContext.current.applicationContext
    val store = remember { AuditStore(context) }
    var log by remember { mutableStateOf(runCatching { store.load() }.getOrNull()) }
    var asking by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val times = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
        val current = log
        if (current == null) {
            Text(stringResource(R.string.activity_unreadable), color = MaterialTheme.colorScheme.error)
        } else if (current.entries.isEmpty()) {
            Text(stringResource(R.string.activity_empty))
        }
        current?.entries?.asReversed()?.forEach { entry ->
            Column(Modifier.fillMaxWidth()) {
                Text(times.format(Date(entry.at)), style = MaterialTheme.typography.bodySmall)
                Text(entry.what, style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(
                        when (entry.outcome) {
                            Outcome.SENT -> R.string.activity_sent
                            Outcome.FAILED -> R.string.activity_failed
                            Outcome.CANCELLED -> R.string.activity_cancelled
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            HorizontalDivider()
        }
        // A log that cannot be read can still be cleared.
        if (current == null || current.entries.isNotEmpty()) {
            TextButton(onClick = { asking = true }) { Text(stringResource(R.string.activity_clear)) }
        }
        if (failed) Text(stringResource(R.string.activity_clear_failed), color = MaterialTheme.colorScheme.error)
    }

    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.activity_clear_title)) },
            text = { Text(stringResource(R.string.activity_clear_about)) },
            confirmButton = {
                Button(onClick = {
                    asking = false
                    failed = runCatching { store.clear() }.isFailure
                    if (!failed) log = runCatching { store.load() }.getOrNull()
                }) { Text(stringResource(R.string.activity_clear)) }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
