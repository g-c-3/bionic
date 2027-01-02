package io.github.gc3.myourai.ui.chat

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.gc3.myourai.R
import io.github.gc3.myourai.agent.assistantName
import io.github.gc3.myourai.data.MemoryStore
import io.github.gc3.myourai.data.factToRemember
import io.github.gc3.myourai.data.pastRequest
import io.github.gc3.myourai.providers.ENDPOINTS
import io.github.gc3.myourai.providers.Endpoint
import io.github.gc3.myourai.providers.GEMINI
import io.github.gc3.myourai.providers.GROQ
import io.github.gc3.myourai.providers.META
import io.github.gc3.myourai.providers.OPENROUTER
import io.github.gc3.myourai.providers.Role
import io.github.gc3.myourai.security.KeystoreVault
import io.github.gc3.myourai.ui.design.BubbleShapes
import io.github.gc3.myourai.ui.design.Spacing
import io.github.gc3.myourai.ui.lock.ThreeDialog
import io.github.gc3.myourai.ui.lock.ThreeState
import io.github.gc3.myourai.ui.lock.ThreeStore
import io.github.gc3.myourai.ui.keys.DailyCheck
import io.github.gc3.myourai.ui.memory.AboutYou

@Composable
fun ChatScreen(onKeys: () -> Unit, onSettings: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val vault = remember { KeystoreVault(context) }
    var book by remember { mutableStateOf(runCatching { vault.load() }.getOrNull()) }
    var asking by remember { mutableStateOf(false) }
    var unlocking by remember { mutableStateOf(false) }
    val usable = ENDPOINTS.filter { e -> book?.ring?.slots?.any { it.key.providerId == e.id } == true }
    val company = remember { ScreenPrefs(context).company }
    val only = usable.firstOrNull { it.id == company }
    val targets = if (only != null) listOf(only) else usable
    val auto = targets.size > 1
    // A separate yes from the one for testing: this sends what the user writes.
    fun consent(target: Endpoint) = "chat:${target.id}"
    val missing = targets.filter { consent(it) !in book?.consented.orEmpty() }
    val list = rememberLazyListState()
    val draft = ChatSession.draft
    val count = ChatSession.lines.size + if (ChatSession.busy) 1 else 0
    // The keyboard shrinks the list, so go to the end again when it opens.
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current)
    FollowChat(list, count, keyboard)

    LaunchedEffect(Unit) { ChatSession.open(context) }

    val past = pastRequest(ChatSession.typed)
    val fact = factToRemember(ChatSession.typed)
    fun send() {
        if (fact != null) {
            ChatSession.propose(fact)
            return
        }
        if (past != null) {
            // Old chats are behind the three-step lock.
            if (ThreeState.open || !ThreeStore(context).needed()) {
                ChatSession.showPast(context, past)
            } else {
                unlocking = true
            }
            return
        }
        val current = book ?: return
        if (targets.isEmpty()) return
        if (missing.isEmpty()) ChatSession.send(context, targets, current) else asking = true
    }

    Column(Modifier.fillMaxSize().padding(horizontal = Spacing.medium)) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                assistantName(book?.assistantName.orEmpty()),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Row {
                if (ChatSession.lines.isNotEmpty()) {
                    TextButton(
                        onClick = { ChatSession.clearScreen(context) },
                        enabled = ChatSession.ready && !ChatSession.busy,
                    ) { Text(stringResource(R.string.chat_clear)) }
                }
                TextButton(onClick = onSettings) { Text(stringResource(R.string.chat_settings)) }
            }
        }
        val refused = remember(DailyCheck.changes) { DailyCheck.notice(context) }
        if (refused.isNotEmpty()) {
            Text(
                stringResource(R.string.check_notice, refused.joinToString()),
                color = MaterialTheme.colorScheme.error,
            )
            FlowRow {
                TextButton(onClick = onKeys) { Text(stringResource(R.string.check_open)) }
                TextButton(onClick = { DailyCheck.hide(context) }) { Text(stringResource(R.string.check_hide)) }
            }
        }
        if (count == 0) {
            Welcome(book?.userName.orEmpty(), usable.isEmpty(), onSettings, Modifier.weight(1f).fillMaxWidth()) {
                // Offered only while nothing is remembered.
                val store = remember { MemoryStore(context) }
                var memory by remember { mutableStateOf(runCatching { store.load() }.getOrNull()) }
                memory?.takeIf { it.facts.isEmpty() }?.let { empty ->
                    AboutYou(empty) { changed -> runCatching { store.save(changed) }.onSuccess { memory = changed }.isSuccess }
                }
            }
        } else {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(Modifier.fillMaxSize(), state = list) {
                    // Keys are places in the chat, so the answer takes over the waiting bubble without a flicker.
                    itemsIndexed(ChatSession.lines, key = { i, _ -> i }) { _, line -> Bubble(line, Modifier.animateItem()) }
                    if (ChatSession.busy) {
                        item(key = ChatSession.lines.size) {
                            Bubble(Line(unfinished(draft), Role.ASSISTANT), Modifier.animateItem())
                        }
                    }
                }
                Newest(list, count, Modifier.align(Alignment.BottomCenter))
            }
        }
        if (ChatSession.summarising) {
            Text(stringResource(R.string.summary_working), style = MaterialTheme.typography.bodySmall)
        }
        Row(
            Modifier.padding(vertical = Spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = ChatSession.typed,
                onValueChange = { ChatSession.typed = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text(stringResource(R.string.chat_hint)) },
                maxLines = 4,
                shape = MaterialTheme.shapes.extraLarge,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            Button(
                onClick = { send() },
                enabled = (targets.isNotEmpty() || past != null || fact != null) && ChatSession.ready && !ChatSession.busy &&
                    ChatSession.typed.isNotBlank(),
            ) { Text(stringResource(R.string.chat_send)) }
        }
    }

    if (unlocking) {
        ThreeDialog(change = false, opened = { past?.let { ChatSession.showPast(context, it) } }) { unlocking = false }
    }

    ChatSession.waiting?.let { ActionCard(it) }

    ChatSession.proposed?.let { proposal ->
        AlertDialog(
            onDismissRequest = { ChatSession.answerProposal(context, false) },
            title = { Text(stringResource(R.string.memory_ask)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(proposal, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.memory_sent))
                }
            },
            confirmButton = {
                Button(onClick = { ChatSession.answerProposal(context, true) }) {
                    Text(stringResource(R.string.memory_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { ChatSession.answerProposal(context, false) }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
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
private fun Welcome(
    userName: String,
    needsKey: Boolean,
    onSettings: () -> Unit,
    modifier: Modifier,
    offer: @Composable () -> Unit,
) {
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(Spacing.large),
        verticalArrangement = Arrangement.spacedBy(Spacing.medium, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            if (userName.isEmpty()) stringResource(R.string.home_hello) else stringResource(R.string.home_hello_name, userName),
            style = MaterialTheme.typography.headlineLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(if (needsKey) R.string.chat_add_key else R.string.home_ask),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (needsKey) Button(onClick = onSettings) { Text(stringResource(R.string.chat_settings)) } else offer()
    }
}

@Composable
private fun Bubble(line: Line, modifier: Modifier = Modifier) {
    val mine = line.role == Role.USER
    Column(
        modifier.fillMaxWidth().padding(
            start = if (mine) Spacing.large * 2 else 0.dp,
            end = if (mine) 0.dp else Spacing.large,
            top = Spacing.small / 2,
            bottom = Spacing.small / 2,
        ),
        horizontalAlignment = if (line.role == Role.USER) Alignment.End else Alignment.Start,
    ) {
        val colors = MaterialTheme.colorScheme
        Surface(
            color = when (line.role) {
                Role.USER -> colors.primaryContainer
                Role.ASSISTANT -> colors.surfaceVariant
                null -> if (line.note) colors.secondaryContainer else colors.errorContainer
            },
            shape = if (mine) BubbleShapes.mine else BubbleShapes.theirs,
            modifier = Modifier.animateContentSize(),
        ) {
            if (line.text.isEmpty()) {
                Thinking(Modifier.padding(Spacing.medium))
            } else {
                SelectionContainer { Text(styled(line), Modifier.padding(Spacing.medium)) }
            }
        }
        line.from?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
    }
}

/** While an answer is arriving, a bold mark still waiting for its pair is not shown. */
private fun unfinished(draft: String): String {
    val open = draft.split("**").size % 2 == 0
    return if (open) draft.substringBeforeLast("**") + draft.substringAfterLast("**") else draft
}

private fun styled(line: Line): AnnotatedString =
    if (line.role != Role.ASSISTANT) AnnotatedString(line.text) else formatted(line.text)

/** Model-written text with its bold drawn instead of shown as marks. */
internal fun formatted(source: String): AnnotatedString {
    val reply = marked(source)
    return buildAnnotatedString {
        append(reply.text)
        for (range in reply.bold) addStyle(SpanStyle(fontWeight = FontWeight.Bold), range.first, range.last + 1)
    }
}
