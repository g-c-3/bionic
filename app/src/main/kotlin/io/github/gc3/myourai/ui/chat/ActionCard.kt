package io.github.gc3.myourai.ui.chat

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.gc3.myourai.R
import io.github.gc3.myourai.agent.Action
import io.github.gc3.myourai.tools.PhoneApp
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The action in words, with the worked-out date, so a wrong one is seen before the tap. */
internal fun actionText(context: Context, action: Action, app: PhoneApp? = null): String {
    val clock = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    return when (action) {
        is Action.Alarm -> context.getString(R.string.action_alarm, clock.format(action.time)) +
            if (action.label.isEmpty()) "" else "\n" + action.label
        is Action.Event -> {
            val day = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).format(action.day)
            val time = action.time?.let {
                context.getString(R.string.action_event_time, clock.format(it), action.minutes)
            } ?: context.getString(R.string.action_all_day)
            "${action.title}\n$day\n$time"
        }
        is Action.OpenApp -> context.getString(R.string.action_open, app?.name ?: action.name)
    }
}

/** Only these buttons, which the model cannot press, carry an action out. */
@Composable
internal fun ActionCard(waiting: ChatSession.Waiting) {
    val context = LocalContext.current.applicationContext
    val action = waiting.action
    val opening = action is Action.OpenApp
    val title = when (action) {
        is Action.Alarm -> R.string.action_ask_alarm
        is Action.Event -> R.string.action_ask_event
        is Action.OpenApp -> R.string.action_ask_open
    }
    AlertDialog(
        // A touch outside the box keeps it open.
        onDismissRequest = {},
        title = { Text(stringResource(title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (opening) {
                    for (app in waiting.apps) {
                        Button(
                            onClick = { ChatSession.answerAction(context, true, app) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(actionText(context, action, app)) }
                    }
                } else {
                    Text(actionText(context, action), style = MaterialTheme.typography.titleMedium)
                }
            }
        },
        confirmButton = {
            if (!opening) {
                Button(onClick = { ChatSession.answerAction(context, true) }) {
                    Text(stringResource(if (action is Action.Alarm) R.string.action_set else R.string.action_to_calendar))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { ChatSession.answerAction(context, false) }) { Text(stringResource(R.string.cancel)) }
        },
    )
}
