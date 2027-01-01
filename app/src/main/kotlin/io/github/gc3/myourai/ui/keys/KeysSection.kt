package io.github.gc3.myourai.ui.keys

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role as SwitchRole
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import io.github.gc3.myourai.R
import io.github.gc3.myourai.providers.ApiKey
import io.github.gc3.myourai.providers.ChatEvent
import io.github.gc3.myourai.providers.ChatMessage
import io.github.gc3.myourai.providers.ChatRequest
import io.github.gc3.myourai.providers.ENDPOINTS
import io.github.gc3.myourai.providers.Endpoint
import io.github.gc3.myourai.providers.GEMINI
import io.github.gc3.myourai.providers.META
import io.github.gc3.myourai.providers.OPENROUTER
import io.github.gc3.myourai.providers.OpenAiCompatibleProvider
import io.github.gc3.myourai.providers.ProviderFailure
import io.github.gc3.myourai.providers.Role
import io.github.gc3.myourai.providers.UrlTransport
import io.github.gc3.myourai.providers.keyLabel
import io.github.gc3.myourai.security.KeyBook
import io.github.gc3.myourai.security.KeystoreVault
import io.github.gc3.myourai.security.maskKey
import io.github.gc3.myourai.ui.design.Spacing
import java.util.UUID
import kotlin.concurrent.thread

/** What the last test of a key found; a null failure means it worked. */
private data class Result(val testing: Boolean, val failure: ProviderFailure? = null, val detail: String? = null)

@Composable
fun KeysSection(assistant: Boolean) {
    val context = LocalContext.current.applicationContext
    val vault = remember { KeystoreVault(context) }
    var book by remember { mutableStateOf(runCatching { vault.load() }.getOrNull()) }
    var saveFailed by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf<Endpoint?>(null) }
    var removing by remember { mutableStateOf<ApiKey?>(null) }
    var asking by remember { mutableStateOf<ApiKey?>(null) }
    val results = remember { mutableStateMapOf<String, Result>() }

    val current = book ?: run {
        Text(stringResource(R.string.keys_unreadable), color = MaterialTheme.colorScheme.error)
        return
    }

    fun keep(changed: KeyBook) {
        saveFailed = runCatching { vault.save(changed) }.isFailure
        if (!saveFailed) book = changed
    }

    fun endpointOf(key: ApiKey) = ENDPOINTS.first { it.id == key.providerId }

    fun test(key: ApiKey, secret: String) {
        val endpoint = endpointOf(key)
        results[key.id] = Result(testing = true)
        thread {
            val request = ChatRequest("Reply with OK.", listOf(ChatMessage(Role.USER, "Test")))
            val last = OpenAiCompatibleProvider(UrlTransport(), endpoint) { secret }.stream(request).last()
            context.mainExecutor.execute {
                val failed = last as? ChatEvent.Failed
                results[key.id] = Result(testing = false, failure = failed?.failure, detail = failed?.detail)
                if (failed == null) DailyCheck.clear(context, key.id)
                if (failed?.failure == ProviderFailure.KeyRejected) DailyCheck.flag(context, key.id)
            }
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.Top) {
        if (assistant) {
            NamesFields(current, ::keep)
            FormalityPicker(current.formality) { keep(current.withFormality(it)) }
            CompanyPicker(ENDPOINTS.filter { e -> current.ring.slots.any { it.key.providerId == e.id } })
        } else {
            val refused = DailyCheck.refusedIds(context)
            val bad = current.ring.slots.map { it.key }.filter { it.id in refused }
            if (bad.isNotEmpty()) {
                Card(
                    Modifier.fillMaxWidth().padding(bottom = Spacing.medium),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                ) {
                    Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        Text(stringResource(R.string.check_panel), style = MaterialTheme.typography.titleMedium)
                        bad.forEach { key ->
                            val endpoint = endpointOf(key)
                            val label = keyLabel(endpoint.name, key)
                            Text("$label  ${maskKey(current.secret(key.id))}", style = MaterialTheme.typography.titleSmall)
                            val result = results[key.id]
                            Text(
                                if (result == null) stringResource(R.string.check_refused) else resultText(endpoint, label, result),
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                                FilledTonalButton(
                                    enabled = result?.testing != true,
                                    onClick = {
                                        if (endpoint.id in current.consented) test(key, current.secret(key.id)) else asking = key
                                    },
                                ) { Text(stringResource(R.string.keys_test)) }
                                FilledTonalButton(onClick = { removing = key }) { Text(stringResource(R.string.keys_delete)) }
                            }
                        }
                    }
                }
            }
            DailyCheckSwitch()
        }
        if (!assistant) for (endpoint in ENDPOINTS) {
            // Wraps whole items to the next line when large text leaves no room.
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(endpoint.name, style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { adding = endpoint }) { Text(stringResource(R.string.keys_add)) }
            }
            for ((key) in current.ring.slots.filter { it.key.providerId == endpoint.id }) {
                val label = keyLabel(endpoint.name, key)
                val result = results[key.id]
                Text("$label  ${maskKey(current.secret(key.id))}")
                if (result != null) Text(resultText(endpoint, label, result))
                result?.detail?.let {
                    Text(stringResource(R.string.test_reply, endpoint.company, it), style = MaterialTheme.typography.bodySmall)
                }
                FlowRow {
                    TextButton(
                        enabled = result?.testing != true,
                        onClick = { if (endpoint.id in current.consented) test(key, current.secret(key.id)) else asking = key },
                    ) { Text(stringResource(R.string.keys_test)) }
                    TextButton(onClick = { removing = key }) { Text(stringResource(R.string.keys_delete)) }
                }
            }
        }
        if (saveFailed) Text(stringResource(R.string.keys_save_failed), color = MaterialTheme.colorScheme.error)
    }

    adding?.let { endpoint ->
        var typed by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = null },
            title = { Text(stringResource(R.string.keys_add_title)) },
            text = {
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
            },
            confirmButton = {
                Button(
                    enabled = typed.isNotBlank(),
                    onClick = {
                        keep(current.add(UUID.randomUUID().toString(), endpoint.id, typed))
                        adding = null
                    },
                ) { Text(stringResource(R.string.keys_save)) }
            },
            dismissButton = { TextButton(onClick = { adding = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    removing?.let { key ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(stringResource(R.string.keys_delete_title, keyLabel(endpointOf(key).name, key))) },
            confirmButton = {
                Button(onClick = {
                    keep(current.remove(key.id))
                    if (!saveFailed) DailyCheck.clear(context, key.id)
                    removing = null
                }) { Text(stringResource(R.string.keys_delete)) }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    asking?.let { key ->
        val endpoint = endpointOf(key)
        AlertDialog(
            onDismissRequest = { asking = null },
            title = { Text(stringResource(R.string.consent_title, endpoint.company)) },
            text = {
                Column {
                    Text(stringResource(R.string.consent_text, endpoint.company, endpoint.host))
                    if (endpoint == GEMINI) Text(stringResource(R.string.consent_gemini_free))
                    if (endpoint == META) Text(stringResource(R.string.consent_meta_data))
                    if (endpoint == OPENROUTER) Text(stringResource(R.string.consent_openrouter_data))
                }
            },
            confirmButton = {
                Button(onClick = {
                    keep(current.consent(endpoint.id))
                    asking = null
                    if (!saveFailed) test(key, current.secret(key.id))
                }) { Text(stringResource(R.string.consent_agree)) }
            },
            dismissButton = { TextButton(onClick = { asking = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun DailyCheckSwitch() {
    val context = LocalContext.current.applicationContext
    val on = DailyCheck.isOn(context)
    Row(
        Modifier.fillMaxWidth().toggleable(value = on, role = SwitchRole.Switch) { DailyCheck.turn(context, it) },
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.check_daily), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Switch(checked = on, onCheckedChange = null)
    }
    Text(stringResource(R.string.check_about), style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun resultText(endpoint: Endpoint, label: String, result: Result): String {
    if (result.testing) return stringResource(R.string.test_running)
    val failure = result.failure ?: return stringResource(R.string.test_works, label)
    return failureMessage(LocalContext.current, endpoint, label, failure)
}
