package io.github.gc3.myourai.ui.lock

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.gc3.myourai.R
import io.github.gc3.myourai.security.AppPasscode
import io.github.gc3.myourai.ui.design.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Covers everything, the app's own boxes included, until [AppLock] is opened. */
@Composable
fun LockScreen() {
    val activity: Activity = checkNotNull(LocalActivity.current)
    Dialog(
        onDismissRequest = { activity.moveTaskToBack(true) },
        properties = DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false),
    ) {
        Surface(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.large),
                verticalArrangement = Arrangement.spacedBy(Spacing.medium, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val store = remember { PasscodeStore(activity) }
                var saved by remember { mutableStateOf(store.load()) }
                val current = saved
                when {
                    AppLock.resetting || (current == Saved.None && PhoneCheck.hasScreenLock(activity)) ->
                        Choose(store)
                    current == Saved.None -> NoScreenLock()
                    else -> Enter(activity, store, current) { saved = Saved.Code(it) }
                }
            }
        }
    }
}

@Composable
private fun Title(text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
    )
}

/** Without a screen lock there would be no way back from a forgotten passcode, so none is made. */
@Composable
private fun NoScreenLock() {
    Title(R.string.lock_none_title)
    Text(stringResource(R.string.lock_none_text), textAlign = TextAlign.Center)
    Button(onClick = { AppLock.open() }) { Text(stringResource(R.string.lock_not_now)) }
}

@Composable
private fun Choose(store: PasscodeStore) {
    var first by remember { mutableStateOf<String?>(null) }
    var digits by remember { mutableStateOf("") }
    var round by remember { mutableStateOf(0) }
    var problem by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val chosen = first
    Title(R.string.lock_choose_title)
    Text(stringResource(R.string.lock_choose_text), textAlign = TextAlign.Center)
    Text(stringResource(if (chosen == null) R.string.lock_new else R.string.lock_again), style = MaterialTheme.typography.titleMedium)
    Keypad(digits, round) { digits = it; problem = null }
    problem?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
    Button(
        enabled = !busy && AppPasscode.valid(digits),
        onClick = {
            if (chosen == null) {
                first = digits
                digits = ""
                round++
            } else if (digits != chosen) {
                problem = R.string.lock_differ
                first = null
                digits = ""
                round++
            } else {
                busy = true
                scope.launch {
                    val written = withContext(Dispatchers.Default) { store.save(store.make(chosen)) }
                    busy = false
                    if (written) AppLock.open() else problem = R.string.keys_save_failed
                }
            }
        },
    ) { Text(stringResource(if (chosen == null) R.string.lock_next else R.string.keys_save)) }
}

@Composable
private fun Enter(activity: Activity, store: PasscodeStore, saved: Saved, changed: (AppPasscode) -> Unit) {
    val code = (saved as? Saved.Code)?.code
    var digits by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var waiting by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var round by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val title = stringResource(R.string.lock_prompt)
    val usePasscode = stringResource(R.string.lock_use_passcode)
    val resetTitle = stringResource(R.string.lock_reset_prompt)
    // A restart does not shorten a wait.
    LaunchedEffect(Unit) { if (code != null && AppLock.waitUntil == 0L) AppLock.startWait(code.waitSeconds()) }

    Title(R.string.lock_title)
    if (code == null) {
        Text(stringResource(R.string.lock_unreadable), textAlign = TextAlign.Center)
    } else {
        Keypad(digits, round) { digits = it; wrong = false; waiting = 0 }
        if (waiting > 0) {
            Text(stringResource(R.string.lock_wait, waiting), color = MaterialTheme.colorScheme.error)
        } else if (wrong) {
            Text(stringResource(R.string.lock_wrong), color = MaterialTheme.colorScheme.error)
        }
        Button(
            enabled = !busy && AppPasscode.valid(digits),
            onClick = {
                waiting = AppLock.secondsLeft()
                if (waiting == 0) {
                    busy = true
                    scope.launch {
                        val right = withContext(Dispatchers.Default) { code.matches(digits) }
                        val next = if (right) code.cleared() else code.failed()
                        // A try that cannot be counted still waits in this run.
                        if (!right || code.fails > 0) store.save(next)
                        busy = false
                        if (right) {
                            AppLock.open()
                        } else {
                            AppLock.startWait(next.waitSeconds())
                            waiting = next.waitSeconds()
                            wrong = true
                            digits = ""
                            round++
                            changed(next)
                        }
                    }
                }
            },
        ) { Text(stringResource(R.string.lock_unlock)) }
        if (PhoneCheck.hasBiometric(activity)) {
            val ask = { PhoneCheck.biometric(activity, title, usePasscode) { AppLock.open() } }
            PromptOnce(ask)
            TextButton(onClick = ask) {
                Text(stringResource(R.string.lock_biometric))
            }
        }
    }
    if (PhoneCheck.hasScreenLock(activity)) {
        TextButton(onClick = { PhoneCheck.screenLock(activity, resetTitle) { AppLock.resetting = true } }) {
            Text(stringResource(R.string.lock_forgot))
        }
    } else {
        Text(stringResource(R.string.lock_forgot_no_lock), textAlign = TextAlign.Center)
    }
}
