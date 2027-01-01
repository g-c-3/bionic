package io.github.gc3.myourai.ui.lock

import android.os.SystemClock
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.gc3.myourai.R
import io.github.gc3.myourai.security.AppPasscode
import io.github.gc3.myourai.security.COLOURS_IN_CODE
import io.github.gc3.myourai.security.QUESTIONS
import io.github.gc3.myourai.security.ResetWait
import io.github.gc3.myourai.security.Step
import io.github.gc3.myourai.security.ThreeStep
import io.github.gc3.myourai.security.waitSeconds
import io.github.gc3.myourai.ui.design.LOCK_COLOURS
import io.github.gc3.myourai.ui.design.Spacing
import java.security.SecureRandom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Shows [content] once the three steps are passed; until then, a button that asks them. */
@Composable
fun Guarded(content: @Composable () -> Unit) {
    val context = LocalContext.current.applicationContext
    var asking by rememberSaveable { mutableStateOf(false) }
    // With a fingerprint or face to offer, coming here is enough to ask for it.
    val activity = checkNotNull(LocalActivity.current)
    LaunchedEffect(AppLock.visit) {
        val made = runCatching { ThreeStore(context).load() != null }.getOrDefault(false)
        if (!ThreeState.open && made && PhoneCheck.hasBiometric(activity)) asking = true
    }
    if (ThreeState.open || !ThreeStore(context).needed()) {
        content()
    } else {
        Text(stringResource(R.string.three_guarded))
        Button(onClick = { asking = true }) { Text(stringResource(R.string.three_unlock)) }
    }
    if (asking) ThreeDialog(change = false) { asking = false }
}

/**
 * Asks the three steps, or makes the lock when there is none. [change] goes on to a new lock after the steps.
 * [done] closes the box; [opened] runs first when the steps were passed.
 */
@Composable
fun ThreeDialog(change: Boolean, opened: () -> Unit = {}, done: () -> Unit) {
    // Giving up also gives up the right to replace the lock.
    val cancel = {
        ThreeState.replacing = false
        done()
    }
    Dialog(
        onDismissRequest = cancel,
        properties = DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false),
    ) {
        Surface(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.large),
                verticalArrangement = Arrangement.spacedBy(Spacing.medium),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TextButton(onClick = cancel, modifier = Modifier.align(Alignment.Start)) {
                    Text(stringResource(R.string.cancel))
                }
                val context = LocalContext.current.applicationContext
                val store = remember { ThreeStore(context) }
                var loaded by remember { mutableStateOf(runCatching { store.load() }) }
                val lock = loaded.getOrNull()
                val finish = {
                    ThreeState.open()
                    opened()
                    done()
                }
                when {
                    ThreeState.replacing || (loaded.isSuccess && lock == null) -> {
                        if (PhoneCheck.hasScreenLock(context)) {
                            Make(store, finish)
                        } else {
                            Text(stringResource(R.string.three_no_screen_lock), textAlign = TextAlign.Center)
                        }
                    }
                    lock == null -> {
                        Text(stringResource(R.string.three_unreadable), textAlign = TextAlign.Center)
                        Forgot(store, null) {}
                    }
                    else -> {
                        // A fingerprint or face opens in place of the three steps; changing the lock still asks them.
                        if (!change) {
                            Biometric {
                                // The owner is here, so wrong tries and a started reset are cleared.
                                if (lock.fails != 0 || lock.reset != null) store.save(lock.copy(fails = 0, reset = null))
                                ThreeState.waitUntil = 0L
                                ThreeState.nextTry()
                                finish()
                            }
                        }
                        Ask(store, lock, { loaded = Result.success(it) }) {
                            if (change) {
                                ThreeState.replacing = true
                            } else {
                                finish()
                            }
                        }
                        Forgot(store, lock) { loaded = Result.success(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Biometric(proved: () -> Unit) {
    val activity = checkNotNull(LocalActivity.current)
    if (!PhoneCheck.hasBiometric(activity)) return
    val title = stringResource(R.string.three_biometric_prompt)
    val steps = stringResource(R.string.three_use_steps)
    val ask = { PhoneCheck.biometric(activity, title, steps, proved) }
    // Not under the app's own lock, which asks for itself.
    if (!AppLock.locked) PromptOnce(ask)
    Button(onClick = ask) {
        Text(stringResource(R.string.lock_biometric))
    }
}

@Composable
private fun Heading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun Hidden(value: String, label: Int, change: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = change,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(label)) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        // A password field, so that the keyboard does not learn the answer.
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
    )
}

/** Every colour, in a new order each time [round] changes. Nothing shows which was tapped. */
@Composable
private fun Palette(round: Int, tapped: (Int) -> Unit) {
    val order = remember(round) { LOCK_COLOURS.indices.shuffled(SecureRandom()) }
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.small, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        for (place in order) {
            val (colour, name) = LOCK_COLOURS[place]
            Column(
                Modifier.widthIn(min = Spacing.key).clickable(role = Role.Button) { tapped(place) }.padding(Spacing.small),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val ring = BorderStroke(Spacing.line, MaterialTheme.colorScheme.outline)
                Box(Modifier.size(Spacing.swatch).background(colour, CircleShape).border(ring, CircleShape))
                Text(stringResource(name), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun Ask(store: ThreeStore, lock: ThreeStep, changed: (ThreeStep) -> Unit, passed: () -> Unit) {
    var typed by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var waiting by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val turn = ThreeState.turn
    // A restart of the app does not shorten a wait.
    remember {
        if (ThreeState.waitUntil == 0L) {
            ThreeState.waitUntil = SystemClock.elapsedRealtime() + waitSeconds(lock.fails) * 1000L
        }
        true
    }

    fun check() {
        busy = true
        scope.launch {
            val right = withContext(Dispatchers.Default) {
                ThreeState.run { lock.matches(digits, question, answer, colourTurn, colour) }
            }
            busy = false
            // The right answers also call off a reset that someone started.
            val next = if (right) lock.copy(fails = 0, reset = null) else lock.copy(fails = lock.fails + 1)
            if (next.fails != lock.fails || next.reset != lock.reset) store.save(next)
            ThreeState.nextTry()
            if (right) {
                passed()
            } else {
                ThreeState.waitUntil = SystemClock.elapsedRealtime() + waitSeconds(next.fails) * 1000L
                waiting = waitSeconds(next.fails)
                wrong = true
                changed(next)
            }
        }
    }

    /** Keeps what was given and moves on; after the third, checks all of them together. */
    fun take(keep: ThreeState.() -> Unit) {
        waiting = ThreeState.secondsLeft()
        if (busy || waiting > 0) return
        ThreeState.keep()
        typed = ""
        wrong = false
        if (turn < 2) ThreeState.turn = turn + 1 else check()
    }

    Heading(stringResource(R.string.three_step, turn + 1))
    if (busy) {
        Text(stringResource(R.string.three_checking))
        return
    }
    if (waiting > 0) {
        Text(stringResource(R.string.lock_wait, waiting), color = MaterialTheme.colorScheme.error)
    } else if (wrong) {
        Text(stringResource(R.string.three_wrong), color = MaterialTheme.colorScheme.error)
    }
    when (ThreeState.order[turn]) {
        Step.PASSCODE -> {
            Text(stringResource(R.string.three_passcode), style = MaterialTheme.typography.titleMedium)
            Keypad(typed, turn) { typed = it }
            Button(onClick = { take { digits = typed } }, enabled = AppPasscode.valid(typed)) {
                Text(stringResource(R.string.lock_next))
            }
        }
        Step.QUESTION -> {
            Text(lock.questions[ThreeState.question].text, style = MaterialTheme.typography.titleMedium)
            Hidden(typed, R.string.three_answer) { typed = it }
            Button(onClick = { take { answer = typed } }, enabled = typed.isNotBlank()) {
                Text(stringResource(R.string.lock_next))
            }
        }
        Step.COLOUR -> {
            Text(stringResource(R.string.three_colour), style = MaterialTheme.typography.titleMedium)
            Palette(turn) {
                take {
                    colour = it
                    colourTurn = turn
                }
            }
        }
    }
}

/** A forgotten lock: the phone's own lock starts a 24-hour wait, and finishes it. Nothing saved is deleted. */
@Composable
private fun Forgot(store: ThreeStore, lock: ThreeStep?, changed: (ThreeStep) -> Unit) {
    val activity = checkNotNull(LocalActivity.current)
    val prompt = stringResource(R.string.three_reset_prompt)
    if (!PhoneCheck.hasScreenLock(activity)) {
        Text(stringResource(R.string.lock_forgot_no_lock), textAlign = TextAlign.Center)
        return
    }
    fun now() = SystemClock.elapsedRealtime()
    // An unreadable lock has nothing to protect but the way in: the phone's lock replaces it at once.
    val wait = lock?.reset?.advanced(now(), store.bootCount())
    if (lock != null && wait != null) {
        remember { store.save(lock.copy(reset = wait)) }
    }
    when {
        lock == null || wait?.left == 0L -> {
            TextButton(onClick = { PhoneCheck.screenLock(activity, prompt) { ThreeState.replacing = true } }) {
                Text(stringResource(R.string.three_new))
            }
        }
        wait != null -> {
            val hours = (wait.left + 3_599_999) / 3_600_000
            Text(stringResource(R.string.three_waiting, hours), textAlign = TextAlign.Center)
        }
        else -> {
            TextButton(onClick = {
                PhoneCheck.screenLock(activity, prompt) {
                    val started = lock.copy(reset = ResetWait(0, now(), store.bootCount()))
                    if (store.save(started)) changed(started)
                }
            }) { Text(stringResource(R.string.three_forgot)) }
        }
    }
}

@Composable
private fun Make(store: ThreeStore, made: () -> Unit) {
    val draft = ThreeState.draft
    var first by remember(draft.step) { mutableStateOf("") }
    var second by remember(draft.step) { mutableStateOf("") }
    var confirming by remember(draft.step) { mutableStateOf(false) }
    var problem by remember(draft.step) { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Heading(stringResource(R.string.three_make_title))
    when (val step = draft.step) {
        0 -> {
            Text(stringResource(R.string.three_make_intro), textAlign = TextAlign.Center)
            Button(onClick = { draft.step = 1 }) { Text(stringResource(R.string.lock_next)) }
        }
        1 -> {
            Text(
                stringResource(if (confirming) R.string.lock_again else R.string.three_passcode),
                style = MaterialTheme.typography.titleMedium,
            )
            Keypad(second, if (confirming) 1 else 0) { second = it; problem = null }
            problem?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            Button(
                enabled = AppPasscode.valid(second),
                onClick = {
                    if (!confirming) {
                        first = second
                        confirming = true
                    } else if (second == first) {
                        draft.passcode = second
                        draft.step = 2
                    } else {
                        problem = R.string.lock_differ
                        confirming = false
                    }
                    if (draft.step == 1) second = ""
                },
            ) { Text(stringResource(R.string.lock_next)) }
        }
        in 2 until 2 + QUESTIONS -> {
            val place = step - 2
            Text(stringResource(R.string.three_question_number, place + 1), style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = draft.questions[place],
                onValueChange = { draft.questions[place] = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.three_question)) },
            )
            Hidden(draft.answers[place], R.string.three_answer) { draft.answers[place] = it; problem = null }
            Hidden(second, R.string.three_answer_again) { second = it; problem = null }
            problem?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            Button(
                enabled = draft.questions[place].isNotBlank() && draft.answers[place].isNotBlank() && second.isNotBlank(),
                onClick = {
                    if (ThreeStep.normal(second) == ThreeStep.normal(draft.answers[place])) {
                        draft.step = step + 1
                    } else {
                        problem = R.string.lock_differ
                    }
                },
            ) { Text(stringResource(R.string.lock_next)) }
        }
        else -> {
            Text(stringResource(R.string.three_make_colours), textAlign = TextAlign.Center)
            val chosen = draft.colours.map { stringResource(LOCK_COLOURS[it].second) }
            Text(chosen.joinToString(" → "), style = MaterialTheme.typography.titleMedium)
            if (draft.colours.size < COLOURS_IN_CODE) {
                Palette(0) { if (it !in draft.colours) draft.colours.add(it) }
            } else {
                TextButton(onClick = { draft.colours.clear() }) { Text(stringResource(R.string.three_again)) }
                problem?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                Button(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            val written = withContext(Dispatchers.Default) {
                                val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
                                val asked = draft.questions.zip(draft.answers)
                                store.save(ThreeStep.make(draft.passcode, asked, draft.colours.toList(), salt))
                            }
                            busy = false
                            if (written) {
                                ThreeState.nextTry()
                                ThreeState.waitUntil = 0L
                                made()
                            } else {
                                problem = R.string.keys_save_failed
                            }
                        }
                    },
                ) { Text(stringResource(R.string.keys_save)) }
            }
        }
    }
}
