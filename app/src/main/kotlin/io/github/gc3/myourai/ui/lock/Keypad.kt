package io.github.gc3.myourai.ui.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.gc3.myourai.R
import io.github.gc3.myourai.security.AppPasscode
import io.github.gc3.myourai.ui.design.Spacing
import java.security.SecureRandom
import kotlin.random.asKotlinRandom

/** Number keys in a new order each time [round] changes, so that taps and smudges do not give the passcode away. */
@Composable
fun Keypad(entered: String, round: Int, change: (String) -> Unit) {
    val keys = remember(round) { ('0'..'9').shuffled(SecureRandom().asKotlinRandom()) }
    val count = pluralStringResource(R.plurals.lock_entered, entered.length, entered.length)
    val delete = stringResource(R.string.lock_delete_digit)

    Column(
        Modifier.widthIn(max = Spacing.keypad).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "●".repeat(entered.length).ifEmpty { "–" },
            Modifier.semantics { contentDescription = count },
            style = MaterialTheme.typography.headlineMedium,
        )
        // Nine keys in three rows, then the tenth in the middle with delete beside it.
        for (row in keys.chunked(3)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                val last = row.size == 1
                if (last) Spacer(Modifier.weight(1f))
                for (digit in row) {
                    FilledTonalButton(
                        onClick = { if (entered.length < AppPasscode.LENGTH.last) change(entered + digit) },
                        modifier = Modifier.weight(1f).heightIn(min = Spacing.key),
                    ) { Text(digit.toString(), style = MaterialTheme.typography.headlineSmall) }
                }
                if (last) {
                    TextButton(
                        onClick = { change(entered.dropLast(1)) },
                        modifier = Modifier.weight(1f).heightIn(min = Spacing.key).semantics { contentDescription = delete },
                    ) { Text("⌫", style = MaterialTheme.typography.headlineSmall) }
                }
            }
        }
    }
}
