package io.github.gc3.myourai.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import io.github.gc3.myourai.R
import io.github.gc3.myourai.agent.assistantName
import io.github.gc3.myourai.providers.ENDPOINTS
import io.github.gc3.myourai.providers.Endpoint
import io.github.gc3.myourai.providers.GEMINI
import io.github.gc3.myourai.providers.GROQ
import io.github.gc3.myourai.providers.META
import io.github.gc3.myourai.providers.OPENROUTER
import io.github.gc3.myourai.providers.Role
import io.github.gc3.myourai.security.KeystoreVault
import io.github.gc3.myourai.ui.design.Spacing

@Composable
fun ChatScreen(onSettings: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val vault = remember { KeystoreVault(context) }
    var book by remember { mutableStateOf(runCatching { vault.load() }.getOrNull()) }
    var asking by remember { mutableStateOf(false) }
    val usable = ENDPOINTS.filter { e -> book?.ring?.slots?.any { it.key.providerId == e.id } == true }
    val auto = ChatSession.chosen == AUTO && usable.size > 1
    val endpoint = usable.firstOrNull { it.id == ChatSession.chosen } ?: usable.firstOrNull()
    val targets = if (auto) usable else listOfNotNull(endpoint)
    // A separate yes from the one for testing: this sends what the user writes.
    fun consent(target: Endpoint) = "chat:${target.id}"
    val missing = targets.filter { consent(it) !in book?.consented.orEmpty() }
    val list = rememberLazyListState()
    val draft = ChatSession.draft
    val count = ChatSession.lines.size + if (ChatSession.busy) 1 else 0
    // The keyboard shrinks the list, so go to the end again when it opens.
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(count, draft, keyboard) { if (count > 0) list.scrollToItem(count - 1 + if (ChatSession.hidden > 0) 1 else 0, Int.MAX_VALUE) }

    LaunchedEffect(Unit) { ChatSession.open(context) }

    fun send() {
        val current = book ?: return
        if (missing.isEmpty()) ChatSession.send(context, targets, current) else asking = true
    }

    Column(Modifier.fillMaxSize().padding(Spacing.medium)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                assistantName(book?.assistantName.orEmpty()),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            TextButton(
                onClick = { ChatSession.clearScreen(context) },
                enabled = ChatSession.ready && !ChatSession.busy && ChatSession.lines.isNotEmpty(),
            ) { Text(stringResource(R.string.chat_clear)) }
            TextButton(onClick = onSettings) { Text(stringResource(R.string.chat_settings)) }
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            if (usable.size > 1) Choice(stringResource(R.string.chat_auto), auto) { ChatSession.chosen = AUTO }
            for (option in usable) {
                Choice(option.name, !auto && option == endpoint) { ChatSession.chosen = option.id }
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list) {
            if (ChatSession.hidden > 0) {
                item {
                    TextButton(onClick = { ChatSession.showEarlier(context) }, enabled = !ChatSession.busy) {
                        Text(stringResource(R.string.chat_show_earlier))
                    }
                }
            }
            if (count == 0) {
                item {
                    Text(stringResource(if (endpoint == null) R.string.chat_add_key else R.string.chat_empty))
                }
            }
            items(ChatSession.lines) { Bubble(it) }
            if (ChatSession.busy) {
                item { Bubble(Line(draft.ifEmpty { stringResource(R.string.chat_thinking) }, Role.ASSISTANT)) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = ChatSession.typed,
                onValueChange = { ChatSession.typed = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text(stringResource(R.string.chat_hint)) },
                maxLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            TextButton(
                onClick = { send() },
                enabled = endpoint != null && ChatSession.ready && !ChatSession.busy && ChatSession.typed.isNotBlank(),
            ) { Text(stringResource(R.string.chat_send)) }
        }
    }

    if (asking && missing.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.consent_title, missing.joinToString { it.company })) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (auto) Text(stringResource(R.string.consent_auto))
                    for (target in missing) {
                        Text(stringResource(R.string.chat_consent, target.company, target.host))
                        Text(stringResource(consentNote(target)))
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    asking = false
                    book?.let { current ->
                        val agreed = missing.fold(current) { so, target -> so.consent(consent(target)) }
                        if (runCatching { vault.save(agreed) }.isSuccess) {
                            book = agreed
                            ChatSession.send(context, targets, agreed)
                        }
                    }
                }) { Text(stringResource(R.string.chat_agree)) }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

private fun consentNote(endpoint: Endpoint): Int = when (endpoint) {
    GEMINI -> R.string.consent_gemini_free
    GROQ -> R.string.consent_groq_data
    META -> R.string.consent_meta_data
    OPENROUTER -> R.string.consent_openrouter_data
    else -> R.string.consent_grok_data
}

@Composable
private fun Choice(name: String, chosen: Boolean, pick: () -> Unit) {
    if (chosen) {
        Button(onClick = pick) { Text(name) }
    } else {
        OutlinedButton(onClick = pick, enabled = !ChatSession.busy) { Text(name) }
    }
}

@Composable
private fun Bubble(line: Line) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = Spacing.medium / 2),
        horizontalAlignment = if (line.role == Role.USER) Alignment.End else Alignment.Start,
    ) {
        val colors = MaterialTheme.colorScheme
        Surface(
            color = when (line.role) {
                Role.USER -> colors.primaryContainer
                Role.ASSISTANT -> colors.surfaceVariant
                null -> colors.errorContainer
            },
            shape = MaterialTheme.shapes.large,
        ) {
            SelectionContainer { Text(styled(line), Modifier.padding(Spacing.medium)) }
        }
        line.from?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
    }
}

private fun styled(line: Line): AnnotatedString {
    if (line.role != Role.ASSISTANT) return AnnotatedString(line.text)
    val reply = marked(line.text)
    return buildAnnotatedString {
        append(reply.text)
        for (range in reply.bold) addStyle(SpanStyle(fontWeight = FontWeight.Bold), range.first, range.last + 1)
    }
}
